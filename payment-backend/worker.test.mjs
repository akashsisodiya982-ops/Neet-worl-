import assert from "node:assert/strict";
import crypto from "node:crypto";
import test from "node:test";
import worker from "./worker.js";

function createMemoryKv() {
  const store = new Map();
  return {
    store,
    async get(key, type) {
      const value = store.get(key);
      if (value === undefined) return null;
      return type === "json" ? JSON.parse(value) : value;
    },
    async put(key, value) {
      store.set(key, String(value));
    },
    async delete(key) {
      store.delete(key);
    },
    async list({ prefix = "", limit = 100 } = {}) {
      const keys = [...store.keys()]
        .filter((k) => k.startsWith(prefix))
        .slice(0, limit)
        .map((name) => ({ name }));
      return { keys, list_complete: true };
    },
  };
}

function signRazorpay(secret, rawBody) {
  return crypto.createHmac("sha256", secret).update(rawBody).digest("hex");
}

function makeEnv(overrides = {}) {
  return {
    SUBSCRIPTIONS: createMemoryKv(),
    RAZORPAY_WEBHOOK_SECRET: "test_webhook_secret_1234567890",
    ...overrides,
  };
}

test("GET /health reports configured status without exposing secrets", async () => {
  const env = makeEnv({ RAZORPAY_KEY_ID: "rzp_test_abc", RAZORPAY_KEY_SECRET: "super_secret" });
  const res = await worker.fetch(new Request("https://verify.example/health"), env);
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.ok, true);
  assert.equal(body.configured.kv, true);
  assert.equal(body.configured.webhookSecret, true);
  assert.equal(body.configured.razorpayApi, true);
  const serialized = JSON.stringify(body);
  assert.equal(serialized.includes("super_secret"), false);
  assert.equal(serialized.includes("test_webhook_secret"), false);
});

test("POST /webhook rejects missing or bad HMAC signature", async () => {
  const env = makeEnv();
  const payload = JSON.stringify({ event: "payment.captured" });
  const resMissing = await worker.fetch(
    new Request("https://verify.example/webhook", { method: "POST", body: payload }),
    env
  );
  assert.equal(resMissing.status, 401);

  const resBad = await worker.fetch(
    new Request("https://verify.example/webhook", {
      method: "POST",
      headers: { "X-Razorpay-Signature": "0".repeat(64) },
      body: payload,
    }),
    env
  );
  assert.equal(resBad.status, 401);
});

test("POST /webhook captures ₹10 trial and unlocks via email, phone, and payment ID", async () => {
  const env = makeEnv();
  const rawBody = JSON.stringify({
    event: "payment.captured",
    payload: {
      payment: {
        entity: {
          id: "pay_TrialTest01",
          amount: 1000,
          currency: "INR",
          email: "Student@Example.com",
          contact: "+91 98765 43210",
        },
      },
    },
  });
  const sig = signRazorpay(env.RAZORPAY_WEBHOOK_SECRET, rawBody);
  const hookRes = await worker.fetch(
    new Request("https://verify.example/webhook", {
      method: "POST",
      headers: { "X-Razorpay-Signature": sig },
      body: rawBody,
    }),
    env
  );
  assert.equal(hookRes.status, 200);

  for (const identifier of ["student@example.com", "9876543210", "+919876543210", "pay_TrialTest01"]) {
    const verifyRes = await worker.fetch(
      new Request("https://verify.example/verify", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ identifier, packageName: "com.aistudio.profneet.kvrtxm" }),
      }),
      env
    );
    assert.equal(verifyRes.status, 200);
    const data = await verifyRes.json();
    assert.equal(data.active, true, `expected active for ${identifier}`);
    assert.equal(data.plan, "Prof. NEET Pro (Trial)");
    assert.ok(data.expiresAtMs > Date.now() + 9 * 24 * 60 * 60 * 1000);
  }
});

test("POST /webhook ignores underpaid (< ₹10) and non-INR payments", async () => {
  const env = makeEnv();
  const underpaid = JSON.stringify({
    event: "payment.captured",
    payload: { payment: { entity: { id: "pay_Small001", amount: 500, currency: "INR", email: "low@example.com" } } },
  });
  await worker.fetch(
    new Request("https://verify.example/webhook", {
      method: "POST",
      headers: { "X-Razorpay-Signature": signRazorpay(env.RAZORPAY_WEBHOOK_SECRET, underpaid) },
      body: underpaid,
    }),
    env
  );
  const check = await worker.fetch(
    new Request("https://verify.example/verify", {
      method: "POST",
      body: JSON.stringify({ identifier: "low@example.com", packageName: "com.aistudio.profneet.kvrtxm" }),
    }),
    env
  );
  assert.equal((await check.json()).active, false);
});

test("subscription.cancelled keeps paid period active; refund.processed revokes all linked keys", async () => {
  const env = makeEnv();
  const futureEndSec = Math.floor(Date.now() / 1000) + 25 * 24 * 60 * 60;
  const activated = JSON.stringify({
    event: "subscription.activated",
    payload: {
      subscription: { entity: { id: "sub_NeetSub01", current_end: futureEndSec } },
      payment: {
        entity: {
          id: "pay_NeetSubPay01",
          amount: 10000,
          currency: "INR",
          email: "neet@example.com",
          contact: "9123456789",
        },
      },
    },
  });
  await worker.fetch(
    new Request("https://verify.example/webhook", {
      method: "POST",
      headers: { "X-Razorpay-Signature": signRazorpay(env.RAZORPAY_WEBHOOK_SECRET, activated) },
      body: activated,
    }),
    env
  );

  const cancelled = JSON.stringify({
    event: "subscription.cancelled",
    payload: { subscription: { entity: { id: "sub_NeetSub01" } } },
  });
  await worker.fetch(
    new Request("https://verify.example/webhook", {
      method: "POST",
      headers: { "X-Razorpay-Signature": signRazorpay(env.RAZORPAY_WEBHOOK_SECRET, cancelled) },
      body: cancelled,
    }),
    env
  );
  const afterCancel = await worker.fetch(
    new Request("https://verify.example/verify", {
      method: "POST",
      body: JSON.stringify({ identifier: "neet@example.com", packageName: "com.aistudio.profneet.kvrtxm" }),
    }),
    env
  );
  assert.equal((await afterCancel.json()).active, true);

  const refunded = JSON.stringify({
    event: "refund.processed",
    payload: { refund: { entity: { payment_id: "pay_NeetSubPay01" } } },
  });
  await worker.fetch(
    new Request("https://verify.example/webhook", {
      method: "POST",
      headers: { "X-Razorpay-Signature": signRazorpay(env.RAZORPAY_WEBHOOK_SECRET, refunded) },
      body: refunded,
    }),
    env
  );

  for (const identifier of ["neet@example.com", "9123456789", "sub_NeetSub01", "pay_NeetSubPay01"]) {
    const afterRefund = await worker.fetch(
      new Request("https://verify.example/verify", {
        method: "POST",
        body: JSON.stringify({ identifier, packageName: "com.aistudio.profneet.kvrtxm" }),
      }),
      env
    );
    assert.equal((await afterRefund.json()).active, false, `expected revoked for ${identifier}`);
  }
});

test("POST /verify rejects wrong packageName with 403 and checks invalid identifier cleanly", async () => {
  const env = makeEnv();
  const wrongPkg = await worker.fetch(
    new Request("https://verify.example/verify", {
      method: "POST",
      body: JSON.stringify({ identifier: "student@example.com", packageName: "com.fake.app" }),
    }),
    env
  );
  assert.equal(wrongPkg.status, 403);

  const badId = await worker.fetch(
    new Request("https://verify.example/verify", {
      method: "POST",
      body: JSON.stringify({ identifier: "abc", packageName: "com.aistudio.profneet.kvrtxm" }),
    }),
    env
  );
  assert.equal(badId.status, 200);
  assert.equal((await badId.json()).active, false);
});

test("POST /verify falls back to Razorpay API for pay_ ID and blocks fully refunded payments", async () => {
  const env = makeEnv({ RAZORPAY_KEY_ID: "rzp_test_id", RAZORPAY_KEY_SECRET: "rzp_test_secret" });
  const originalFetch = globalThis.fetch;
  try {
    globalThis.fetch = async (url) => {
      if (String(url).endsWith("/pay_LivePaid01")) {
        return new Response(
          JSON.stringify({
            id: "pay_LivePaid01",
            status: "captured",
            currency: "INR",
            amount: 1000,
            amount_refunded: 0,
            created_at: Math.floor(Date.now() / 1000),
            email: "live@example.com",
            contact: "9988776655",
          }),
          { status: 200 }
        );
      }
      return new Response(
        JSON.stringify({
          id: "pay_Refunded01",
          status: "captured",
          currency: "INR",
          amount: 1000,
          amount_refunded: 1000,
          created_at: Math.floor(Date.now() / 1000),
        }),
        { status: 200 }
      );
    };

    const paidRes = await worker.fetch(
      new Request("https://verify.example/verify", {
        method: "POST",
        body: JSON.stringify({ identifier: "pay_LivePaid01", packageName: "com.aistudio.profneet.kvrtxm" }),
      }),
      env
    );
    const paid = await paidRes.json();
    assert.equal(paid.active, true);
    assert.equal(paid.plan, "Prof. NEET Pro (Trial)");

    const refundedRes = await worker.fetch(
      new Request("https://verify.example/verify", {
        method: "POST",
        body: JSON.stringify({ identifier: "pay_Refunded01", packageName: "com.aistudio.profneet.kvrtxm" }),
      }),
      env
    );
    assert.equal((await refundedRes.json()).active, false);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("POST /verify returns trialUsed=true once a 10-day trial has expired", async () => {
  const env = makeEnv();
  await env.SUBSCRIPTIONS.put(
    "phone:9876501234",
    JSON.stringify({
      active: true,
      plan: "Prof. NEET Pro (Trial)",
      expiresAtMs: Date.now() - 60_000,
      linkedKeys: ["phone:9876501234"],
    })
  );
  const res = await worker.fetch(
    new Request("https://verify.example/verify", {
      method: "POST",
      body: JSON.stringify({ identifier: "9876501234", packageName: "com.aistudio.profneet.kvrtxm" }),
    }),
    env
  );
  const body = await res.json();
  assert.equal(body.active, false);
  assert.equal(body.trialUsed, true);
  assert.equal(body.plan, "Monthly Recharge Due");
});

test("AI router blocks paid OpenRouter models, caches responses, falls back on 429, and alerts when exhausted", async () => {
  const { isAllowedFreeOpenRouterModel } = await import("./ai-router.js");
  assert.equal(isAllowedFreeOpenRouterModel("openrouter/free"), true);
  assert.equal(isAllowedFreeOpenRouterModel("nvidia/nemotron-3.5-lightning:free"), true);
  assert.equal(isAllowedFreeOpenRouterModel("openai/gpt-4o"), false);
  assert.equal(isAllowedFreeOpenRouterModel("anthropic/claude-3.5-sonnet"), false);

  const env = makeEnv({
    GROQ_API_KEY: "test_groq_key",
    OPENROUTER_API_KEY: "test_or_key",
  });

  // Security: admin AI endpoints require valid RS256 Firebase token
  const unauthRes = await worker.fetch(
    new Request("https://verify.example/admin/ai/status", { method: "GET" }),
    env
  );
  assert.equal(unauthRes.status, 401);

  const originalFetch = globalThis.fetch;
  let groqCalls = 0;
  let orCalls = 0;
  let lastGroqModel = "";

  try {
    // 1. Physics Numerical routes to Groq reasoning model and caches answer
    globalThis.fetch = async (url, init) => {
      if (String(url).includes("api.groq.com")) {
        groqCalls++;
        lastGroqModel = JSON.parse(init.body).model;
        return new Response(
          JSON.stringify({ choices: [{ message: { content: "Verified F = ma = 10 N" } }] }),
          { status: 200 }
        );
      }
      orCalls++;
      return new Response(
        JSON.stringify({ choices: [{ message: { content: "OpenRouter backup answer" } }] }),
        { status: 200 }
      );
    };

    const r1 = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "PHYSICS_NUMERICAL",
          prompt: "Calculate force for mass 2 kg and acceleration 5 m/s2",
          language: "ENGLISH",
          userEmail: "student1@example.com",
        }),
      }),
      env
    );
    const d1 = await r1.json();
    assert.equal(d1.ok, true);
    assert.equal(d1.provider, "groq");
    assert.equal(lastGroqModel, "openai/gpt-oss-120b");
    assert.equal(d1.estimatedCostInr, 0);

    // 2. Identical question hits 24h KV cache (0 new upstream calls!)
    const r2 = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "PHYSICS_NUMERICAL",
          prompt: "calculate force for mass 2 kg and acceleration 5 m/s2",
          language: "ENGLISH",
          userEmail: "student1@example.com",
        }),
      }),
      env
    );
    const d2 = await r2.json();
    assert.equal(d2.ok, true);
    assert.equal(d2.cached, true);
    assert.equal(groqCalls, 1);

    // 3. Groq 429 quota exhaustion falls back cleanly to OpenRouter :free
    globalThis.fetch = async (url) => {
      if (String(url).includes("api.groq.com")) {
        groqCalls++;
        return new Response("rate limit exceeded daily quota", { status: 429 });
      }
      orCalls++;
      return new Response(
        JSON.stringify({ choices: [{ message: { content: "OpenRouter free fallback reply" } }] }),
        { status: 200 }
      );
    };

    const r3 = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "BIOLOGY_NCERT",
          prompt: "Explain RuBisCO in C3 vs C4 plants",
          language: "ENGLISH",
          userEmail: "student2@example.com",
        }),
      }),
      env
    );
    const d3 = await r3.json();
    assert.equal(d3.ok, true);
    assert.equal(d3.provider, "openrouter");

    // 4. All free models exhausted (401 invalid key + 429) triggers CRITICAL admin alert + graceful user notice
    globalThis.fetch = async () => new Response("invalid api key", { status: 401 });
    const r4 = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "CHEMISTRY_REACTION",
          prompt: "Explain Reimer-Tiemann mechanism",
          language: "ENGLISH",
          userEmail: "student3@example.com",
        }),
      }),
      env
    );
    const d4 = await r4.json();
    assert.equal(d4.ok, false);
    assert.equal(d4.allFreeExhausted, true);
    assert.equal(d4.fallbackToClientGemini, true);
    const alerts = await env.SUBSCRIPTIONS.get("admin:alerts", "json");
    assert.ok(Array.isArray(alerts) && alerts.length >= 1);
    assert.equal(alerts[0].feature, "Multi-AI Router");
    assert.equal(alerts[0].severity, "CRITICAL");

    // 5. Daily user quota enforcement blocks abuse beyond cap
    await env.SUBSCRIPTIONS.put(
      "ai:quota:abuser@example.com",
      JSON.stringify({
        day: new Date().toISOString().slice(0, 10),
        dayCount: 40,
        month: new Date().toISOString().slice(0, 7),
        monthCount: 40,
      })
    );
    const r5 = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "FAST",
          prompt: "What is SI unit of force?",
          language: "ENGLISH",
          userEmail: "abuser@example.com",
        }),
      }),
      env
    );
    assert.equal(r5.status, 429);
    assert.equal((await r5.json()).rateLimited, true);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("Multi-AI Router skips individually paused model and records per-model daily usage", async () => {
  const env = makeEnv({ GROQ_API_KEY: "gsk_test_123", OPENROUTER_API_KEY: "sk-or-test-123" });
  const originalFetch = globalThis.fetch;
  try {
    // Pause Groq reasoning model individually while keeping Groq fast/general active
    await env.SUBSCRIPTIONS.put(
      "ai:config",
      JSON.stringify({
        freeOnlyLock: true,
        groqEnabled: true,
        groqFastModel: "openai/gpt-oss-20b",
        groqReasoningModel: "openai/gpt-oss-120b",
        groqGeneralModel: "qwen/qwen3-32b",
        openRouterEnabled: true,
        openRouterTextModel: "openrouter/free",
        disabledModels: ["groq:openai/gpt-oss-120b"],
        cacheEnabled: true,
        crossCheckEnabled: false,
        dailyUserLimit: 40,
        monthlyUserLimit: 800,
        monthlyBudgetLimitInr: 0,
        budgetAlertPercent: 80,
      })
    );

    const calledModels = [];
    globalThis.fetch = async (url, opts) => {
      const parsed = JSON.parse(opts.body);
      calledModels.push(parsed.model);
      return new Response(
        JSON.stringify({ choices: [{ message: { content: "Solved cleanly!" } }] }),
        { status: 200 }
      );
    };

    const res = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "PHYSICS_NUMERICAL",
          prompt: "Calculate kinetic energy of 2 kg mass moving at 3 m/s",
          language: "ENGLISH",
          userEmail: "modelcheck@example.com",
        }),
      }),
      env
    );
    const data = await res.json();
    assert.equal(data.ok, true);
    assert.equal(calledModels.includes("openai/gpt-oss-120b"), false);
    assert.equal(data.model, "qwen/qwen3-32b");

    const stats = await env.SUBSCRIPTIONS.get("ai:stats", "json");
    assert.equal(stats.models["groq:qwen/qwen3-32b"].dayCount, 1);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("GET /app/config returns feature switches and update metadata; admin config is protected", async () => {
  const env = makeEnv({
    GEMINI_API_KEY: "test_gemini_key",
    GROQ_API_KEY: "gsk_test_123",
  });

  const cfgRes = await worker.fetch(new Request("https://verify.example/app/config"), env);
  assert.equal(cfgRes.status, 200);
  const cfgBody = await cfgRes.json();
  assert.equal(cfgBody.ok, true);
  assert.equal(cfgBody.appConfig.features.aiVirtualLab, true);
  assert.equal(cfgBody.appConfig.features.updateBanner, true);
  assert.equal(cfgBody.appConfig.latestVersionCode, 8);
  assert.equal(cfgBody.appConfig.latestVersionName, "1.7");
  assert.equal(cfgBody.appConfig.aiVirtualLabDailyFreeLimit, 5);
  assert.ok(cfgBody.appConfig.apkDownloadUrl.startsWith("https://"));

  const unauthUpdate = await worker.fetch(
    new Request("https://verify.example/admin/app/config", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ features: { aiVirtualLab: false } }),
    }),
    env
  );
  assert.equal(unauthUpdate.status, 401);

  const originalFetch = globalThis.fetch;
  try {
    globalThis.fetch = async (url) => {
      assert.ok(String(url).includes("generativelanguage.googleapis.com"));
      return new Response(
        JSON.stringify({ choices: [{ message: { content: "Interactive Heart Workflow" } }] }),
        { status: 200 }
      );
    };
    const labRes = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "VIRTUAL_LAB",
          prompt: "Explain double circulation workflow",
          language: "ENGLISH",
          userEmail: "labstudent@example.com",
        }),
      }),
      env
    );
    const labBody = await labRes.json();
    assert.equal(labBody.ok, true);
    assert.equal(labBody.provider, "gemini");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("OPTIONS preflight and JSON responses include CORS headers for website telemetry", async () => {
  const env = makeEnv();
  const preflight = await worker.fetch(
    new Request("https://verify.example/telemetry/event", { method: "OPTIONS" }),
    env
  );
  assert.equal(preflight.status, 204);
  assert.equal(preflight.headers.get("Access-Control-Allow-Origin"), "*");
  assert.ok(preflight.headers.get("Access-Control-Allow-Methods").includes("POST"));

  const health = await worker.fetch(new Request("https://verify.example/health"), env);
  assert.equal(health.headers.get("Access-Control-Allow-Origin"), "*");
});

test("POST /telemetry/event tracks APP, WEB, anonymous visitors, checkout attempts, and unpaid reason", async () => {
  const env = makeEnv();
  const { handleAdminSummary } = await import("./admin.js");

  // App user visits paywall and opens checkout
  const r1 = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "aspirant@example.com",
        platform: "APP",
        screen: "Paywall",
        action: "Opened ₹10 Trial Checkout",
      }),
    }),
    env
  );
  assert.equal(r1.status, 200);

  // Same user visits website and selects feedback reason
  const r2 = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "aspirant@example.com",
        platform: "WEB",
        screen: "Pricing",
        action: "Shared unpaid feedback",
        unpaidReason: "UPI/Card issue",
      }),
    }),
    env
  );
  assert.equal(r2.status, 200);

  // Anonymous website visitor
  const r3 = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        visitorId: "web_abcd1234",
        platform: "WEB",
        screen: "Website Home",
        action: "Tapped Download APK",
      }),
    }),
    env
  );
  assert.equal(r3.status, 200);

  const summaryRes = await handleAdminSummary(
    env,
    (payload, status = 200) => new Response(JSON.stringify(payload), { status })
  );
  const summary = await summaryRes.json();
  assert.equal(summary.funnelStats.bothPlatforms, 1);
  assert.equal(summary.funnelStats.webVisitors, 1);
  assert.equal(summary.funnelStats.openedCheckoutUnpaid, 1);
  assert.equal(summary.funnelStats.topUnpaidReasons["UPI/Card issue"], 1);

  const known = summary.users.find((u) => u.email === "aspirant@example.com");
  assert.equal(known.platform, "APP+WEB");
  assert.equal(known.checkoutAttempts, 1);
  assert.equal(known.unpaidReason, "UPI/Card issue");

  const anon = summary.users.find((u) => u.isAnonymousVisitor === true);
  assert.ok(anon);
  assert.equal(anon.platform, "WEB");
  assert.equal(anon.lastAction, "Tapped Download APK");
});

test("Admin revoke (pause) preserves remaining trial days and unpause restores active access", async () => {
  const env = makeEnv();
  const { handleAdminManageUser } = await import("./admin.js");
  const jsonRes = (payload, status = 200) => new Response(JSON.stringify(payload), { status });

  const now = Date.now();
  const sixDaysMs = 6 * 24 * 60 * 60 * 1000;
  const originalExpiry = now + sixDaysMs;
  await env.SUBSCRIPTIONS.put(
    "email:pauseme@example.com",
    JSON.stringify({
      active: true,
      plan: "Prof. NEET Pro (Trial)",
      expiresAtMs: originalExpiry,
      linkedKeys: ["email:pauseme@example.com", "phone:9999888877"],
    })
  );

  // Use real worker revokeLinkedKeys logic via a minimal helper wrapping the webhook-compatible record
  const saveRecord = async (kv, keys, record) => {
    for (const k of keys) await kv.put(k, JSON.stringify({ ...record, linkedKeys: keys }));
  };
  const revoke = async (kv, primaryKey, source, message) => {
    const existing = await kv.get(primaryKey, "json");
    const keys = existing?.linkedKeys || [primaryKey];
    const remaining = existing.expiresAtMs > Date.now() ? existing.expiresAtMs - Date.now() : 0;
    await saveRecord(kv, keys, {
      ...existing,
      active: false,
      expiresAtMs: 0,
      pausedRemainingMs: remaining,
      pausedPrevExpiresAtMs: existing.expiresAtMs,
      pausedPrevPlan: existing.plan,
      pausedAtMs: Date.now(),
      source,
      message,
    });
  };

  // Pause user
  const pauseRes = await handleAdminManageUser(
    new Request("https://verify.example/admin/manage-user", {
      method: "POST",
      body: JSON.stringify({ identifier: "pauseme@example.com", action: "revoke" }),
    }),
    env,
    jsonRes,
    (req) => req.text(),
    saveRecord,
    revoke
  );
  assert.equal(pauseRes.status, 200);
  const paused = await env.SUBSCRIPTIONS.get("email:pauseme@example.com", "json");
  assert.equal(paused.active, false);
  assert.ok(paused.pausedRemainingMs > 5 * 24 * 60 * 60 * 1000);

  // Unpause user
  const unpauseRes = await handleAdminManageUser(
    new Request("https://verify.example/admin/manage-user", {
      method: "POST",
      body: JSON.stringify({ identifier: "pauseme@example.com", action: "unpause" }),
    }),
    env,
    jsonRes,
    (req) => req.text(),
    saveRecord,
    revoke
  );
  assert.equal(unpauseRes.status, 200);
  const unpausedBody = await unpauseRes.json();
  assert.equal(unpausedBody.ok, true);
  assert.equal(unpausedBody.plan, "Prof. NEET Pro (Trial)");
  assert.ok(unpausedBody.restoredDays >= 5 && unpausedBody.restoredDays <= 7);

  // Verify endpoint confirms access restored on both email and linked phone
  for (const id of ["pauseme@example.com", "9999888877"]) {
    const check = await worker.fetch(
      new Request("https://verify.example/verify", {
        method: "POST",
        body: JSON.stringify({ identifier: id, packageName: "com.aistudio.profneet.kvrtxm" }),
      }),
      env
    );
    const data = await check.json();
    assert.equal(data.active, true, `expected ${id} restored after unpause`);
  }
});

test("POST /telemetry/event validates and saves optional callback phone numbers for app and website visitors", async () => {
  const env = makeEnv();
  const { handleAdminSummary } = await import("./admin.js");

  // Website anonymous visitor shares +91 formatted mobile number & name
  const webRes = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        visitorId: "web_lead5678",
        platform: "WEB",
        studentName: "Rohan Sharma",
        phone: "+91 98765-43210",
        screen: "Website Popup",
        action: "Submitted callback phone",
      }),
    }),
    env
  );
  assert.equal(webRes.status, 200);
  assert.equal((await webRes.json()).phoneSaved, true);

  // Invalid phone is safely ignored without crashing
  const badRes = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "badphone@example.com",
        platform: "APP",
        phone: "12345",
        screen: "App Popup",
        action: "Invalid phone attempt",
      }),
    }),
    env
  );
  assert.equal(badRes.status, 200);
  assert.equal((await badRes.json()).phoneSaved, false);

  const summaryRes = await handleAdminSummary(
    env,
    (payload, status = 200) => new Response(JSON.stringify(payload), { status })
  );
  const summary = await summaryRes.json();
  assert.equal(summary.funnelStats.contactsCollected, 1);

  const webLead = summary.users.find((u) => u.displayName === "Rohan Sharma");
  assert.ok(webLead);
  assert.equal(webLead.phone, "9876543210");
  assert.ok(webLead.phoneCapturedAtMs > 0);
});

test("handleAdminSummary reconciles directly with Razorpay API and separates manual grants from real revenue", async () => {
  const env = makeEnv({ RAZORPAY_KEY_ID: "rzp_live_test", RAZORPAY_KEY_SECRET: "secret_test" });
  const { handleAdminSummary } = await import("./admin.js");
  const now = Date.now();
  const future = now + 9 * 24 * 60 * 60 * 1000;

  // Two real Razorpay-paid users + one manual admin grant user
  await env.SUBSCRIPTIONS.put(
    "email:real1@example.com",
    JSON.stringify({
      active: true,
      plan: "Prof. NEET Pro (Trial)",
      expiresAtMs: future,
      paymentId: "pay_RealTrial01",
      amountPaise: 1000,
      source: "payment.captured",
      originalPaymentSource: "payment.captured",
      updatedAtMs: now,
    })
  );
  await env.SUBSCRIPTIONS.put(
    "email:real2@example.com",
    JSON.stringify({
      active: true,
      plan: "Prof. NEET Pro (Trial)",
      expiresAtMs: future,
      paymentId: "pay_RealTrial02",
      amountPaise: 1000,
      source: "payment.captured",
      originalPaymentSource: "payment.captured",
      updatedAtMs: now,
    })
  );
  await env.SUBSCRIPTIONS.put(
    "email:manual3@example.com",
    JSON.stringify({
      active: true,
      plan: "Prof. NEET Pro (Trial)",
      expiresAtMs: future,
      paymentId: "",
      amountPaise: 0,
      source: "admin_grant_trial",
      originalPaymentSource: "admin_grant_trial",
      updatedAtMs: now,
    })
  );

  const originalFetch = globalThis.fetch;
  try {
    globalThis.fetch = async (url) => {
      assert.ok(String(url).includes("api.razorpay.com/v1/payments"));
      return new Response(
        JSON.stringify({
          items: [
            {
              id: "pay_RealTrial01",
              status: "captured",
              currency: "INR",
              amount: 1000,
              amount_refunded: 0,
              email: "real1@example.com",
              contact: "+919876500001",
              method: "upi",
              created_at: Math.floor(now / 1000),
            },
            {
              id: "pay_RealTrial02",
              status: "captured",
              currency: "INR",
              amount: 1000,
              amount_refunded: 0,
              email: "real2@example.com",
              contact: "+919876500002",
              method: "upi",
              created_at: Math.floor(now / 1000),
            },
          ],
        }),
        { status: 200 }
      );
    };

    const res = await handleAdminSummary(
      env,
      (payload, status = 200) => new Response(JSON.stringify(payload), { status })
    );
    const summary = await res.json();

    assert.equal(summary.razorpaySummary.synced, true);
    assert.equal(summary.razorpaySummary.capturedCount, 2);
    assert.equal(summary.razorpaySummary.capturedRevenueInr, 20);
    assert.equal(summary.stats.trialActiveCount, 2);
    assert.equal(summary.stats.activePaidTotal, 2);
    assert.equal(summary.stats.manualGrantActiveCount, 1);
    assert.equal(summary.stats.realRevenueInr, 20);
    assert.equal(summary.razorpayPayments.length, 2);

    const manual = summary.users.find((u) => u.email === "manual3@example.com");
    assert.equal(manual.isManualGrant, true);
    assert.equal(manual.isVerifiedRazorpayPayment, false);
    assert.equal(manual.amountPaidInr, 0);
    assert.equal(manual.verificationLabel, "NOT ON RAZORPAY");

    const real1 = summary.users.find((u) => u.email === "real1@example.com");
    assert.equal(real1.isVerifiedRazorpayPayment, true);
    assert.equal(real1.amountPaidInr, 10);
    assert.equal(real1.verificationLabel, "RAZORPAY VERIFIED");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("Admin unpause supports manual days and planType selection while preserving real payment provenance", async () => {
  const env = makeEnv();
  const { handleAdminManageUser } = await import("./admin.js");
  const jsonRes = (payload, status = 200) => new Response(JSON.stringify(payload), { status });

  await env.SUBSCRIPTIONS.put(
    "email:custompause@example.com",
    JSON.stringify({
      active: false,
      plan: "Prof. NEET Pro (Trial)",
      expiresAtMs: 0,
      pausedRemainingMs: 2 * 24 * 60 * 60 * 1000,
      pausedPrevPlan: "Prof. NEET Pro (Trial)",
      paymentId: "pay_Orig123456",
      amountPaise: 1000,
      originalPaymentSource: "payment.captured",
      source: "admin_revoke",
      linkedKeys: ["email:custompause@example.com"],
    })
  );

  const saveRecord = async (kv, keys, record) => {
    for (const k of keys) await kv.put(k, JSON.stringify({ ...record, linkedKeys: keys }));
  };

  const res = await handleAdminManageUser(
    new Request("https://verify.example/admin/manage-user", {
      method: "POST",
      body: JSON.stringify({
        identifier: "custompause@example.com",
        action: "unpause",
        days: 30,
        planType: "monthly",
      }),
    }),
    env,
    jsonRes,
    (req) => req.text(),
    saveRecord,
    async () => {}
  );
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.ok, true);
  assert.equal(body.plan, "Prof. NEET Pro");
  assert.equal(body.restoredDays, 30);

  const saved = await env.SUBSCRIPTIONS.get("email:custompause@example.com", "json");
  assert.equal(saved.active, true);
  assert.equal(saved.paymentId, "pay_Orig123456");
  assert.equal(saved.originalPaymentSource, "payment.captured");
  assert.equal(saved.source, "payment.captured");
  assert.equal(saved.lastAdminAction, "admin_unpause");
});

test("APP-only anonymous visitor stays APP (not APP+WEB), saves city, and merges cleanly into signed-in account", async () => {
  const env = makeEnv();
  const { handleAdminSummary } = await import("./admin.js");

  // 1. Anonymous APP event (e.g. before sign-in finishes)
  const rAnon = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        visitorId: "app_9988aabbccdd",
        platform: "APP",
        screen: "App Guide",
        action: "Tour Step 5: 3D Virtual Lab",
        phone: "9876543210",
        city: "Indore, MP",
      }),
    }),
    env
  );
  // New security lock: anonymous APP events are strictly rejected (401)
  assert.equal(rAnon.status, 401);

  // Simulate a legacy v1.5 ghost record already sitting in KV
  await env.SUBSCRIPTIONS.put(
    "visitor:app_9988aabbccdd",
    JSON.stringify({
      visitorId: "app_9988aabbccdd",
      isAnonymousVisitor: true,
      platforms: ["APP"],
      lastPlatform: "APP",
      lastScreen: "App Guide",
      lastAction: "Tour Step 5: 3D Virtual Lab",
      phone: "9876543210",
      city: "Indore, MP",
      firstSeenMs: Date.now() - 10_000,
      lastSeenMs: Date.now(),
    })
  );

  const summaryBefore = await (
    await handleAdminSummary(env, (payload, status = 200) => new Response(JSON.stringify(payload), { status }))
  ).json();
  const ghost = summaryBefore.users.find((u) => u.isAnonymousVisitor === true);
  assert.ok(ghost);
  assert.equal(ghost.platform, "APP");
  assert.ok(ghost.displayName.startsWith("App Visitor #"));
  assert.equal(ghost.unpaidReason, "Using app without sign-in");
  assert.equal(ghost.city, "Indore, MP");
  assert.equal(summaryBefore.funnelStats.bothPlatforms, 0);
  assert.equal(summaryBefore.funnelStats.appUsers, 1);

  // 2. User signs in and sends heartbeat with linkedVisitorId -> merges phone & city, deletes ghost
  const rHb = await worker.fetch(
    new Request("https://verify.example/telemetry/user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "mergedstudent@example.com",
        displayName: "Aarav Verma",
        platform: "APP",
        linkedVisitorId: "app_9988aabbccdd",
      }),
    }),
    env
  );
  assert.equal(rHb.status, 200);

  const ghostAfter = await env.SUBSCRIPTIONS.get("visitor:app_9988aabbccdd", "json");
  assert.equal(ghostAfter, null);

  const summaryAfter = await (
    await handleAdminSummary(env, (payload, status = 200) => new Response(JSON.stringify(payload), { status }))
  ).json();
  assert.equal(summaryAfter.users.some((u) => u.isAnonymousVisitor), false);
  const merged = summaryAfter.users.find((u) => u.email === "mergedstudent@example.com");
  assert.ok(merged);
  assert.equal(merged.platform, "APP");
  assert.equal(merged.phone, "9876543210");
  assert.equal(merged.city, "Indore, MP");
});

test("Admin email is excluded from all user counts/telemetry, heartbeat reports hasPhone/hasCity, and stale app:config upgrades to v1.6", async () => {
  const env = makeEnv();
  const { handleAdminSummary } = await import("./admin.js");

  // Seed legacy Admin user + subscription + stale app:config
  await env.SUBSCRIPTIONS.put(
    "user:akashsisodiya982@gmail.com",
    JSON.stringify({ email: "akashsisodiya982@gmail.com", displayName: "Admin", platforms: ["APP"], lastSeenMs: Date.now() })
  );
  await env.SUBSCRIPTIONS.put(
    "email:akashsisodiya982@gmail.com",
    JSON.stringify({ active: true, plan: "Prof. NEET Pro (Trial)", expiresAtMs: Date.now() + 86400000, updatedAtMs: Date.now() })
  );
  await env.SUBSCRIPTIONS.put(
    "app:config",
    JSON.stringify({ latestVersionCode: 6, latestVersionName: "1.5", forceUpdate: false })
  );

  // Heartbeat from Admin is ignored and deletes legacy user:admin entry
  const adminHb = await worker.fetch(
    new Request("https://verify.example/telemetry/user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "akashsisodiya982@gmail.com", displayName: "Admin" }),
    }),
    env
  );
  assert.equal((await adminHb.json()).ignored, "admin");
  assert.equal(await env.SUBSCRIPTIONS.get("user:akashsisodiya982@gmail.com", "json"), null);

  // Normal student heartbeat returns hasPhone=false, hasCity=false
  const studentHb = await worker.fetch(
    new Request("https://verify.example/telemetry/user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "realstudent@example.com", displayName: "Priya" }),
    }),
    env
  );
  const studentData = await studentHb.json();
  assert.equal(studentData.hasPhone, false);
  assert.equal(studentData.hasCity, false);

  // Admin summary excludes Admin completely from totalUsers and users[]
  const summary = await (
    await handleAdminSummary(env, (payload, status = 200) => new Response(JSON.stringify(payload), { status }))
  ).json();
  assert.equal(summary.stats.totalUsers, 1);
  assert.equal(summary.users.length, 1);
  assert.equal(summary.users[0].email, "realstudent@example.com");

  // /app/config automatically serves v1.7 (versionCode 8, forceUpdate true) over stale KV record
  const cfg = await (await worker.fetch(new Request("https://verify.example/app/config"), env)).json();
  assert.equal(cfg.appConfig.latestVersionCode, 8);
  assert.equal(cfg.appConfig.latestVersionName, "1.7");
  assert.equal(cfg.appConfig.forceUpdate, true);
});

test("GET /ai/models exposes task suggestions and respects Admin paused models", async () => {
  const env = makeEnv({ GROQ_API_KEY: "gsk_test" });
  await env.SUBSCRIPTIONS.put(
    "ai:config",
    JSON.stringify({ groqEnabled: true, disabledModels: ["groq:openai/gpt-oss-120b"], elevenLabsEnabled: false })
  );

  const res = await worker.fetch(new Request("https://verify.example/ai/models"), env);
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.ok, true);
  assert.equal(body.freeOnlyLock, true);

  const paused = body.models.find((m) => m.id === "groq:openai/gpt-oss-120b");
  assert.equal(paused.enabled, false);
  assert.equal(paused.statusLabel, "PAUSED");
  assert.equal(paused.bestFor, "Physics Numericals");

  const ready = body.models.find((m) => m.id === "groq:openai/gpt-oss-20b");
  assert.equal(ready.enabled, true);
  assert.equal(ready.configured, true);
  assert.equal(ready.statusLabel, "READY");
  assert.equal(body.elevenLabs.enabled, false);
});

test("POST /ai/route honors preferredProvider/preferredModel, enforces Admin pauses, and auto-resolves matching alerts", async () => {
  const env = makeEnv({ GROQ_API_KEY: "gsk_test" });
  const { recordAdminAlert } = await import("./admin.js");

  // Seed an active Groq outage alert + an unrelated Model Free Limit alert
  await recordAdminAlert(env, null, {
    feature: "Multi-AI Router",
    severity: "CRITICAL",
    message: "groq timeout during Physics doubt",
  });
  await recordAdminAlert(env, null, {
    feature: "Model Free Limit",
    severity: "WARNING",
    message: "groq:openai/gpt-oss-20b reached 80%",
  });

  const originalFetch = globalThis.fetch;
  try {
    globalThis.fetch = async (url, init) => {
      assert.ok(String(url).includes("api.groq.com"));
      const reqBody = JSON.parse(init.body);
      assert.equal(reqBody.model, "qwen/qwen3-32b");
      return new Response(
        JSON.stringify({ choices: [{ message: { content: "OK TEST REPLY" } }] }),
        { status: 200 }
      );
    };

    const okRes = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "FAST",
          prompt: "Reply OK",
          preferredProvider: "groq",
          preferredModel: "qwen/qwen3-32b",
          testOnly: true,
        }),
      }),
      env
    );
    const okData = await okRes.json();
    assert.equal(okData.ok, true);
    assert.equal(okData.provider, "groq");
    assert.equal(okData.model, "qwen/qwen3-32b");

    // Wait a tick for scheduleSave autoResolve promise
    await new Promise((r) => setTimeout(r, 20));
    const alerts = await env.SUBSCRIPTIONS.get("admin:alerts", "json");
    const routerAlert = alerts.find((a) => a.feature === "Multi-AI Router");
    const limitAlert = alerts.find((a) => a.feature === "Model Free Limit");
    assert.equal(routerAlert.resolved, true);
    assert.ok(routerAlert.resolvedReason.includes("Auto-resolved"));
    assert.equal(limitAlert.resolved, false);

    // Pausing that model blocks strictModel manual test cleanly
    await env.SUBSCRIPTIONS.put(
      "ai:config",
      JSON.stringify({ groqEnabled: true, disabledModels: ["groq:qwen/qwen3-32b"] })
    );
    const pausedRes = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskType: "FAST",
          prompt: "Reply OK",
          preferredProvider: "groq",
          preferredModel: "qwen/qwen3-32b",
          strictModel: true,
        }),
      }),
      env
    );
    const pausedData = await pausedRes.json();
    assert.equal(pausedData.ok, false);
    assert.equal(pausedData.pausedByAdmin, true);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("POST /ai/tts enforces ElevenLabs 10K free monthly cap, Admin toggle, and device TTS fallback", async () => {
  // 1. Missing key -> honest fallback
  const envNoKey = makeEnv();
  const rNoKey = await (
    await worker.fetch(
      new Request("https://verify.example/ai/tts", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text: "Namaste NEET aspirants" }),
      }),
      envNoKey
    )
  ).json();
  assert.equal(rNoKey.ok, false);
  assert.equal(rNoKey.fallbackToDeviceTts, true);
  assert.equal(rNoKey.needsKey, true);

  // 2. Key set, Admin OFF -> fallback
  const env = makeEnv({ ELEVENLABS_API_KEY: "el_test_key" });
  await env.SUBSCRIPTIONS.put("ai:config", JSON.stringify({ elevenLabsEnabled: false, elevenLabsMonthlyCharLimit: 10000 }));
  const rPaused = await (
    await worker.fetch(
      new Request("https://verify.example/ai/tts", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text: "Hello" }),
      }),
      env
    )
  ).json();
  assert.equal(rPaused.pausedByAdmin, true);
  assert.equal(rPaused.fallbackToDeviceTts, true);

  // 3. Key set, Admin ON, within cap -> returns audio/mpeg and tracks chars
  await env.SUBSCRIPTIONS.put("ai:config", JSON.stringify({ elevenLabsEnabled: true, elevenLabsMonthlyCharLimit: 10000 }));
  const originalFetch = globalThis.fetch;
  try {
    globalThis.fetch = async (url) => {
      assert.ok(String(url).includes("api.elevenlabs.io/v1/text-to-speech/"));
      return new Response(new Uint8Array([73, 68, 51]), {
        status: 200,
        headers: { "Content-Type": "audio/mpeg" },
      });
    };
    const rOk = await worker.fetch(
      new Request("https://verify.example/ai/tts", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text: "Ohm law" }),
      }),
      env
    );
    assert.equal(rOk.status, 200);
    assert.equal(rOk.headers.get("Content-Type"), "audio/mpeg");
    assert.equal(rOk.headers.get("X-ElevenLabs-Used-Chars"), "7");
    assert.equal(rOk.headers.get("X-ElevenLabs-Remaining-Chars"), "9993");

    // 4. Exceeding 10,000 cap -> strictly blocked, zero paid overrun!
    const month = new Date().toISOString().slice(0, 7);
    await env.SUBSCRIPTIONS.put(
      "ai:elevenlabs:quota",
      JSON.stringify({ month, usedChars: 9998, requests: 50, lastError: "" })
    );
    const rCap = await (
      await worker.fetch(
        new Request("https://verify.example/ai/tts", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ text: "Too long text" }),
        }),
        env
      )
    ).json();
    assert.equal(rCap.ok, false);
    assert.equal(rCap.limitHit, true);
    assert.equal(rCap.fallbackToDeviceTts, true);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("autoResolveAdminAlerts marks matching Razorpay/Health alert resolved in handleAdminSummary", async () => {
  const env = makeEnv({
    RAZORPAY_WEBHOOK_SECRET: "whsec_test",
    RAZORPAY_KEY_ID: "rzp_live_test",
    RAZORPAY_KEY_SECRET: "rzp_secret_test",
  });
  const { recordAdminAlert, handleAdminSummary } = await import("./admin.js");
  await recordAdminAlert(env, null, {
    feature: "Razorpay API",
    severity: "ERROR",
    message: "Razorpay webhook temporarily failed",
  });

  const originalFetch = globalThis.fetch;
  try {
    globalThis.fetch = async () =>
      new Response(JSON.stringify({ items: [] }), { status: 200 });
    const summary = await (
      await handleAdminSummary(env, (payload, status = 200) => new Response(JSON.stringify(payload), { status }))
    ).json();
    assert.equal(summary.health.allHealthy, true);
    assert.equal(summary.unresolvedAlertCount, 0);
    assert.equal(summary.alerts[0].resolved, true);
    assert.ok(summary.alerts[0].resolvedReason.includes("Auto-resolved"));
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("Admin block, unblock, delete, ghost cleanup, and Website Contact Gate enforce strict security", async () => {
  const env = makeEnv();
  const { handleAdminManageUser, handleAdminSummary } = await import("./admin.js");
  const json = (payload, status = 200) => new Response(JSON.stringify(payload), { status });

  // 1. Website Contact Gate requires Name (>=2), valid 10-digit Phone, and Address (>=5)
  const rBadName = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        visitorId: "web_gate01",
        platform: "WEB",
        screen: "Website Contact Gate",
        action: "Submitted form",
        studentName: "",
        phone: "9876543210",
        city: "Kota, Rajasthan",
      }),
    }),
    env
  );
  assert.equal(rBadName.status, 400);

  const rGoodWeb = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        visitorId: "web_gate01",
        platform: "WEB",
        screen: "Website Contact Gate",
        action: "Submitted required name, mobile & address",
        studentName: "Rohan Sharma",
        phone: "9876543210",
        city: "Vigyan Nagar, Kota, Rajasthan",
      }),
    }),
    env
  );
  assert.equal(rGoodWeb.status, 200);

  // 2. Seed an old ghost APP visitor + a signed-in user
  await env.SUBSCRIPTIONS.put(
    "visitor:app_oldghost1",
    JSON.stringify({ visitorId: "app_oldghost1", platforms: ["APP"], lastPlatform: "APP", lastSeenMs: Date.now() })
  );
  await env.SUBSCRIPTIONS.put(
    "user:badactor@example.com",
    JSON.stringify({ email: "badactor@example.com", displayName: "Bad Actor", phone: "9988776655", city: "Jaipur, RJ", platforms: ["APP"], lastSeenMs: Date.now() })
  );

  // 3. Block badactor -> /verify, /telemetry/user, /telemetry/event, /ai/route all return 403 blocked
  const noopSave = async () => {};
  const noopRevoke = async () => {};
  const callManage = (body) =>
    handleAdminManageUser(
      new Request("https://verify.example/admin/manage-user", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
      }),
      env,
      json,
      async (req) => req.text(),
      noopSave,
      noopRevoke
    );

  const rBlock = await callManage({ identifier: "badactor@example.com", action: "block" });
  assert.equal(rBlock.status, 200);

  const rVerifyBlocked = await worker.fetch(
    new Request("https://verify.example/verify", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ identifier: "badactor@example.com" }),
    }),
    env
  );
  assert.equal(rVerifyBlocked.status, 403);
  assert.equal((await rVerifyBlocked.json()).blocked, true);

  const rHbBlocked = await worker.fetch(
    new Request("https://verify.example/telemetry/user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "badactor@example.com" }),
    }),
    env
  );
  assert.equal(rHbBlocked.status, 403);

  const rAiBlocked = await worker.fetch(
    new Request("https://verify.example/ai/route", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: "hello", userEmail: "badactor@example.com" }),
    }),
    env
  );
  assert.equal(rAiBlocked.status, 403);

  // 4. Unblock -> heartbeat succeeds again
  const rUnblock = await callManage({ identifier: "badactor@example.com", action: "unblock" });
  assert.equal(rUnblock.status, 200);
  const rHbOk = await worker.fetch(
    new Request("https://verify.example/telemetry/user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "badactor@example.com" }),
    }),
    env
  );
  assert.equal(rHbOk.status, 200);

  // 5. cleanup_app_visitors removes old app ghost but KEEPS website lead intact
  const rClean = await callManage({ action: "cleanup_app_visitors" });
  assert.equal(rClean.status, 200);
  assert.equal((await rClean.json()).deletedCount, 1);
  assert.equal(await env.SUBSCRIPTIONS.get("visitor:app_oldghost1", "json"), null);
  assert.ok(await env.SUBSCRIPTIONS.get("visitor:web_gate01", "json"));

  // 6. delete removes badactor permanently
  const rDel = await callManage({ identifier: "badactor@example.com", action: "delete" });
  assert.equal(rDel.status, 200);
  const sum = await (await handleAdminSummary(env, json)).json();
  assert.equal(sum.users.some((u) => u.email === "badactor@example.com"), false);
  assert.equal(sum.users.some((u) => u.email === "visitor:web_gate01"), true);
});

test("Admin tracks live online students, per-model usage, and official provider API key links", async () => {
  const env = makeEnv();
  const { handleAdminSummary } = await import("./admin.js");
  const { handleAiRouter } = await import("./ai-router.js");
  const json = (payload, status = 200) => new Response(JSON.stringify(payload), { status });

  const hb = await worker.fetch(
    new Request("https://verify.example/telemetry/user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "live.student@example.com",
        displayName: "Live Student",
        appVersion: "1.7",
        activeAiModel: "groq:openai/gpt-oss-120b",
        activeAiModelLabel: "GPT-120B",
      }),
    }),
    env
  );
  assert.equal(hb.status, 200);

  const summary = await (await handleAdminSummary(env, json)).json();
  assert.equal(summary.funnelStats.onlineUsers, 1);
  assert.equal(summary.funnelStats.onlineAppUsers, 1);
  const liveUser = summary.users.find((u) => u.email === "live.student@example.com");
  assert.equal(liveUser.isOnline, true);
  assert.equal(liveUser.activeAiModel, "groq:openai/gpt-oss-120b");
  assert.equal(liveUser.activeAiModelLabel, "GPT-120B");
  const modelEntry = summary.funnelStats.modelUsersSummary.find(
    (m) => m.modelKey === "groq:openai/gpt-oss-120b"
  );
  assert.ok(modelEntry);
  assert.equal(modelEntry.onlineCount, 1);
  assert.equal(modelEntry.totalUsers, 1);

  const aiStatus = await (
    await handleAiRouter(
      new Request("https://verify.example/admin/ai/status", { method: "GET" }),
      env,
      null,
      "/admin/ai/status",
      {
        jsonResponse: json,
        readBodyLimited: async (req) => req.text(),
        verifyFirebaseAdmin: async () => ({ ok: true, email: "akashsisodiya982@gmail.com" }),
        verifyFirebaseUser: async () => ({ ok: true, email: "live.student@example.com" }),
        isUserBlocked: async () => ({ blocked: false }),
        recordAdminAlert: async () => {},
        autoResolveAdminAlerts: async () => 0,
      }
    )
  ).json();
  assert.equal(aiStatus.ok, true);
  assert.ok(aiStatus.cloudflareSecretsUrl.includes("dash.cloudflare.com"));
  assert.equal(aiStatus.liveUsersSummary.onlineUsersCount, 1);
  const groqModel = aiStatus.modelQuotas.find((m) => m.key === "groq:openai/gpt-oss-120b");
  assert.ok(groqModel);
  assert.equal(groqModel.apiKeyUrl, "https://console.groq.com/keys");
  assert.equal(groqModel.apiSecretName, "GROQ_API_KEY");
  assert.equal(groqModel.onlineUsersCount, 1);
  assert.equal(groqModel.activeUsersCount, 1);
  const groqDiag = aiStatus.healthSummary.diagnoses.find((d) => d.target === "groq");
  assert.equal(groqDiag.apiKeyUrl, "https://console.groq.com/keys");
  assert.equal(aiStatus.elevenLabs.apiKeyUrl, "https://elevenlabs.io/app/settings/api-keys");
});

test("Admin classifies web form drop-offs vs real leads, computes liveStatusLabel, and safely cleans drop-offs", async () => {
  const env = makeEnv();
  const { handleAdminSummary, handleAdminManageUser } = await import("./admin.js");
  const json = (payload, status = 200) => new Response(JSON.stringify(payload), { status });
  const twoHoursAgo = Date.now() - 2 * 60 * 60 * 1000;

  // 1. Old background Pricing hit (no phone, no name)
  await env.SUBSCRIPTIONS.put(
    "visitor:web_drop01",
    JSON.stringify({
      visitorId: "web_drop01",
      lastPlatform: "WEB",
      platforms: ["WEB"],
      lastScreen: "Pricing",
      lastAction: "Viewed ₹10 trial pricing",
      paywallViews: 1,
      firstSeenMs: twoHoursAgo,
      lastSeenMs: twoHoursAgo,
    })
  );

  // 2. Old cached site APK tap (no phone)
  await env.SUBSCRIPTIONS.put(
    "visitor:web_drop02",
    JSON.stringify({
      visitorId: "web_drop02",
      lastPlatform: "WEB",
      platforms: ["WEB"],
      lastScreen: "Website Home",
      lastAction: "Tapped Download APK",
      firstSeenMs: twoHoursAgo,
      lastSeenMs: twoHoursAgo,
    })
  );

  // 3. Real lead who submitted contact form
  await env.SUBSCRIPTIONS.put(
    "visitor:web_real01",
    JSON.stringify({
      visitorId: "web_real01",
      lastPlatform: "WEB",
      platforms: ["WEB"],
      displayName: "Aman Verma",
      phone: "9876543210",
      city: "Kota, Rajasthan",
      lastScreen: "Website Contact Gate",
      lastAction: "Submitted required name, mobile & address",
      firstSeenMs: Date.now(),
      lastSeenMs: Date.now(),
    })
  );

  const summary = await (await handleAdminSummary(env, json)).json();
  assert.equal(summary.stats.totalUsers, 3);
  assert.equal(summary.funnelStats.webDropoffs, 2);
  assert.equal(summary.funnelStats.realUsersCount, 1);

  const pricingDrop = summary.users.find((u) => u.email === "visitor:web_drop01");
  assert.equal(pricingDrop.journeyStage, "FORM_DROPOFF");
  assert.equal(pricingDrop.liveStatusLabel, "LEFT 2h AGO");
  assert.equal(pricingDrop.unpaidReason, "Background pricing hit (left before form)");

  const apkDrop = summary.users.find((u) => u.email === "visitor:web_drop02");
  assert.equal(apkDrop.journeyStage, "FORM_DROPOFF");
  assert.equal(apkDrop.unpaidReason, "Old cached site / bypassed form");

  const realLead = summary.users.find((u) => u.email === "visitor:web_real01");
  assert.equal(realLead.journeyStage, "FORM_SUBMITTED");
  assert.equal(realLead.liveStatusLabel, "ONLINE NOW");
  assert.equal(realLead.unpaidReason, "Form submitted — not signed in / paid yet");

  const cleanRes = await handleAdminManageUser(
    new Request("https://verify.example/admin/manage-user", {
      method: "POST",
      body: JSON.stringify({ action: "cleanup_web_dropoffs" }),
    }),
    env,
    json,
    (req) => req.text(),
    async () => {},
    async () => {}
  );
  assert.equal(cleanRes.status, 200);
  assert.equal((await cleanRes.json()).deletedCount, 2);
  assert.equal(await env.SUBSCRIPTIONS.get("visitor:web_drop01", "json"), null);
  assert.equal(await env.SUBSCRIPTIONS.get("visitor:web_drop02", "json"), null);
  assert.ok(await env.SUBSCRIPTIONS.get("visitor:web_real01", "json"));
});

test("Admin email bypass (/telemetry/admin-check and contactEmail) excludes admin from student stats and removes old visitor record", async () => {
  const env = makeEnv();
  const { handleAdminSummary } = await import("./admin.js");
  const json = (payload, status = 200) => new Response(JSON.stringify(payload), { status });

  // Pre-existing anonymous visitor from admin browser
  await env.SUBSCRIPTIONS.put(
    "visitor:web_admin_old",
    JSON.stringify({
      visitorId: "web_admin_old",
      lastPlatform: "WEB",
      platforms: ["WEB"],
      lastScreen: "Pricing",
      firstSeenMs: Date.now(),
      lastSeenMs: Date.now(),
    })
  );

  // Non-admin email check returns false
  const normalCheckRes = await worker.fetch(
    new Request("https://verify.example/telemetry/admin-check", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "student@example.com", visitorId: "web_admin_old" }),
    }),
    env
  );
  assert.equal(normalCheckRes.status, 200);
  const normalCheck = await normalCheckRes.json();
  assert.equal(normalCheck.isAdmin, false);
  assert.ok(await env.SUBSCRIPTIONS.get("visitor:web_admin_old", "json"));

  // Admin email check returns true, deletes old visitor record, and does not leak email in JSON
  const adminCheckRes = await worker.fetch(
    new Request("https://verify.example/telemetry/admin-check", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "akashsisodiya982@gmail.com", visitorId: "web_admin_old" }),
    }),
    env
  );
  assert.equal(adminCheckRes.status, 200);
  const adminCheckText = await adminCheckRes.text();
  assert.equal(adminCheckText.includes("akashsisodiya982"), false);
  const adminCheck = JSON.parse(adminCheckText);
  assert.equal(adminCheck.isAdmin, true);
  assert.equal(adminCheck.adminExcluded, true);
  assert.equal(await env.SUBSCRIPTIONS.get("visitor:web_admin_old", "json"), null);

  // Full form submit carrying admin contactEmail is never stored as student
  const adminGateRes = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        visitorId: "web_admin_gate",
        platform: "WEB",
        screen: "Website Contact Gate",
        action: "Submitted required name, mobile & address",
        studentName: "Admin Owner",
        phone: "9876543210",
        city: "Kota, Rajasthan",
        contactEmail: "akashsisodiya982@gmail.com",
      }),
    }),
    env
  );
  assert.equal(adminGateRes.status, 200);
  assert.equal((await adminGateRes.json()).isAdmin, true);
  assert.equal(await env.SUBSCRIPTIONS.get("visitor:web_admin_gate", "json"), null);

  // Normal student form submit with optional contactEmail saves cleanly
  const studentGateRes = await worker.fetch(
    new Request("https://verify.example/telemetry/event", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        visitorId: "web_student_email",
        platform: "WEB",
        screen: "Website Contact Gate",
        action: "Submitted required name, mobile & address",
        studentName: "Priya Verma",
        phone: "9876543211",
        city: "Jaipur, Rajasthan",
        contactEmail: "priya.neet@example.com",
      }),
    }),
    env
  );
  assert.equal(studentGateRes.status, 200);
  const studentGateJson = await studentGateRes.json();
  assert.equal(studentGateJson.isAdmin, false);
  assert.equal(studentGateJson.emailSaved, true);

  // Legacy visitor with admin contactEmail is excluded from summary
  await env.SUBSCRIPTIONS.put(
    "visitor:web_legacy_admin",
    JSON.stringify({
      visitorId: "web_legacy_admin",
      lastPlatform: "WEB",
      platforms: ["WEB"],
      contactEmail: "akashsisodiya982@gmail.com",
      firstSeenMs: Date.now(),
      lastSeenMs: Date.now(),
    })
  );

  const summary = await (await handleAdminSummary(env, json)).json();
  assert.equal(summary.stats.totalUsers, 1);
  assert.equal(summary.users[0].contactEmail, "priya.neet@example.com");
});

test("Admin Command Center tracks live activity feed, webMetrics funnel, UTM source, user history, excludes admin, and supports resets", async () => {
  const env = makeEnv();
  const { handleAdminSummary, handleAdminManageUser } = await import("./admin.js");
  const json = (payload, status = 200) =>
    new Response(JSON.stringify(payload), { status, headers: { "Content-Type": "application/json" } });

  const postEvent = (body) =>
    worker.fetch(
      new Request("https://verify.example/telemetry/event", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
      }),
      env
    );

  // 1. Student opens website from Instagram UTM link
  await postEvent({
    visitorId: "web_ig_1",
    platform: "WEB",
    source: "instagram",
    screen: "Website Home",
    action: "Opened website landing page",
  });

  // 2. Student submits mandatory form
  await postEvent({
    visitorId: "web_ig_1",
    platform: "WEB",
    source: "instagram",
    screen: "Website Contact Gate",
    action: "Submitted required name, mobile & address",
    studentName: "Aarav Sharma",
    phone: "9876543210",
    city: "Kota, Rajasthan",
  });

  // 3. Student views pricing & clicks APK download
  await postEvent({
    visitorId: "web_ig_1",
    platform: "WEB",
    source: "instagram",
    screen: "Pricing",
    action: "Viewed ₹10 trial pricing",
  });
  await postEvent({
    visitorId: "web_ig_1",
    platform: "WEB",
    source: "instagram",
    screen: "Download",
    action: "Clicked Download APK",
  });

  // 4. Signed-in student uses AI model on App
  await postEvent({
    email: "aarav@example.com",
    platform: "APP",
    source: "instagram",
    screen: "AI Doubt Solver",
    action: "Asked Physics doubt",
    activeAiModel: "groq:openai/gpt-oss-120b",
    activeAiModelLabel: "GPT-OSS 120B",
    appVersion: "1.7",
  });

  // 5. Admin events MUST NEVER enter feed, history, or webMetrics
  await postEvent({
    email: "akashsisodiya982@gmail.com",
    platform: "WEB",
    source: "instagram",
    screen: "Website Home",
    action: "Opened website landing page",
  });
  await postEvent({
    visitorId: "web_admin_ig",
    platform: "WEB",
    source: "instagram",
    screen: "Download",
    action: "Clicked Download APK",
    contactEmail: "akashsisodiya982@gmail.com",
  });

  const summary = await (await handleAdminSummary(env, json)).json();

  // webMetrics captured student events only (admin skipped)
  assert.equal(summary.webMetrics.pageOpens, 1);
  assert.equal(summary.webMetrics.formSubmissions, 1);
  assert.equal(summary.webMetrics.pricingViews, 1);
  assert.equal(summary.webMetrics.downloadClicks, 1);

  // activityFeed has newest first, preserves source instagram, and excludes admin
  assert.equal(summary.activityFeed.length, 5);
  assert.equal(summary.activityFeed[0].actorId, "aarav@example.com");
  assert.equal(summary.activityFeed[0].category, "AI_MODEL");
  assert.equal(summary.activityFeed[0].source, "instagram");
  assert.ok(summary.activityFeed.every((e) => !e.actorId.includes("akashsisodiya982")));

  // per-user history preserved on website visitor
  const igVisitor = summary.users.find((u) => u.email === "visitor:web_ig_1");
  assert.ok(igVisitor);
  assert.equal(igVisitor.source, "instagram");
  assert.ok(igVisitor.history.length >= 4);

  // Maintenance: clear_activity_feed & reset_web_metrics
  const clearFeedRes = await handleAdminManageUser(
    new Request("https://verify.example/admin/manage-user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ action: "clear_activity_feed", identifier: "" }),
    }),
    env,
    json,
    async (r) => r.text(),
    async () => {}
  );
  assert.equal(clearFeedRes.status, 200);

  const resetMetricsRes = await handleAdminManageUser(
    new Request("https://verify.example/admin/manage-user", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ action: "reset_web_metrics", identifier: "" }),
    }),
    env,
    json,
    async (r) => r.text(),
    async () => {}
  );
  assert.equal(resetMetricsRes.status, 200);

  const afterReset = await (await handleAdminSummary(env, json)).json();
  assert.equal(afterReset.activityFeed.length, 0);
  assert.equal(afterReset.webMetrics.pageOpens, 0);
  assert.equal(afterReset.webMetrics.downloadClicks, 0);
});

test("New free AI providers appear in /ai/models and Pollinations works keyless without Authorization header", async () => {
  const env = makeEnv({ ENABLE_POLLINATIONS: "true" });

  // 1. /ai/models exposes all 5 newly added free providers
  const modelsRes = await worker.fetch(new Request("https://verify.example/ai/models"), env);
  assert.equal(modelsRes.status, 200);
  const modelsBody = await modelsRes.json();
  const providerIds = new Set(modelsBody.models.map((m) => m.provider));
  for (const expected of ["huggingface", "sambanova", "siliconflow", "zhipu", "pollinations"]) {
    assert.ok(providerIds.has(expected), `Expected provider '${expected}' in /ai/models`);
  }
  const pollEntry = modelsBody.models.find((m) => m.id === "pollinations:openai");
  assert.ok(pollEntry);
  assert.equal(pollEntry.configured, true);
  assert.equal(pollEntry.statusLabel, "READY");

  // 2. POST /ai/route succeeds via keyless pollinations without sending a fake Bearer header
  const originalFetch = globalThis.fetch;
  let capturedUrl = "";
  let capturedAuth = undefined;
  globalThis.fetch = async (url, init = {}) => {
    capturedUrl = String(url);
    capturedAuth = init.headers?.Authorization ?? init.headers?.authorization;
    return new Response(
      JSON.stringify({
        choices: [{ message: { content: "Mitosis produces 2 diploid daughter cells." } }],
      }),
      { status: 200, headers: { "Content-Type": "application/json" } }
    );
  };
  try {
    const routeRes = await worker.fetch(
      new Request("https://verify.example/ai/route", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          taskKind: "concept_explain",
          prompt: "Explain mitosis in 1 line",
          preferredProvider: "pollinations",
          preferredModel: "openai",
          language: "english",
        }),
      }),
      env
    );
    assert.equal(routeRes.status, 200);
    const routeBody = await routeRes.json();
    assert.equal(routeBody.ok, true);
    assert.equal(routeBody.provider, "pollinations");
    assert.equal(routeBody.model, "openai");
    assert.ok(capturedUrl.includes("pollinations.ai"));
    assert.equal(capturedAuth, undefined, "Keyless Pollinations must not send Authorization header");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("Universal provider ON/OFF toggle, OpenRouter ping max_tokens>=64, and disabled model error isolation", async () => {
  const { handleAiRouter } = await import("./ai-router.js");
  const jsonResponse = (data, status = 200) =>
    new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });
  const helpers = {
    jsonResponse,
    readBodyLimited: async (r) => r.text(),
    verifyFirebaseAdmin: async () => ({ ok: true, email: "admin@example.com" }),
    verifyFirebaseUser: async () => ({ email: "admin@example.com" }),
    isUserBlocked: async () => false,
    recordAdminAlert: async () => {},
    autoResolveAdminAlerts: async () => {},
  };
  const env = makeEnv({ OPENROUTER_API_KEY: "sk-or-test", MISTRAL_API_KEY: "ms-test" });

  // 1. Toggle Mistral OFF via toggleProviderId
  const pauseRes = await handleAiRouter(
    new Request("https://verify.example/admin/ai/config", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ toggleProviderId: "mistral", toggleProviderEnabled: false }),
    }),
    env,
    null,
    "/admin/ai/config",
    helpers
  );
  assert.equal(pauseRes.status, 200);
  const pauseBody = await pauseRes.json();
  assert.ok(pauseBody.config.disabledProviders.includes("mistral"));

  // 2. Seed a stale error on a single OpenRouter model AND disable that model
  await env.SUBSCRIPTIONS.put(
    "ai:stats",
    JSON.stringify({
      providers: {},
      models: {
        "openrouter:deepseek/deepseek-r1:free": {
          day: new Date().toISOString().slice(0, 10),
          dayCount: 1,
          lastError: "HTTP 502: Empty response from provider",
        },
      },
    })
  );
  await handleAiRouter(
    new Request("https://verify.example/admin/ai/config", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        toggleModelKey: "openrouter:deepseek/deepseek-r1:free",
        toggleModelEnabled: false,
      }),
    }),
    env,
    null,
    "/admin/ai/config",
    helpers
  );

  // 3. Verify /admin/ai/status exposes ALL providers, Mistral is PAUSED (enabled=false), and OpenRouter stays HEALTHY
  const statusRes = await handleAiRouter(
    new Request("https://verify.example/admin/ai/status"),
    env,
    null,
    "/admin/ai/status",
    helpers
  );
  const statusBody = await statusRes.json();
  assert.ok(statusBody.providers.length >= 13, "Expected all free providers in status.providers");
  const mistralDiag = statusBody.healthSummary.diagnoses.find((d) => d.target === "mistral");
  assert.equal(mistralDiag.status, "PAUSED");
  assert.equal(mistralDiag.enabled, false);
  const mistralProvider = statusBody.providers.find((p) => p.id === "mistral");
  assert.equal(mistralProvider.enabled, false);
  const orDiag = statusBody.healthSummary.diagnoses.find((d) => d.target === "openrouter");
  assert.equal(orDiag.status, "HEALTHY", "Disabled errored OpenRouter model must not poison provider health");

  // 4. Verify OpenRouter ping test uses max_tokens >= 64 (so reasoning models don't falsely return empty content)
  const origFetch = globalThis.fetch;
  let capturedMaxTokens = 0;
  globalThis.fetch = async (_url, init = {}) => {
    const parsed = JSON.parse(String(init.body || "{}"));
    capturedMaxTokens = Number(parsed.max_tokens || 0);
    return new Response(
      JSON.stringify({ choices: [{ message: { content: "OK" } }] }),
      { status: 200, headers: { "Content-Type": "application/json" } }
    );
  };
  try {
    const testRes = await handleAiRouter(
      new Request("https://verify.example/admin/ai/test", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ provider: "openrouter" }),
      }),
      env,
      null,
      "/admin/ai/test",
      helpers
    );
    const testBody = await testRes.json();
    assert.equal(testBody.results.openrouter.ok, true);
    assert.ok(capturedMaxTokens >= 64, `Expected ping max_tokens >= 64, got ${capturedMaxTokens}`);
  } finally {
    globalThis.fetch = origFetch;
  }

  // 5. Verify /ai/models marks Mistral models PAUSED while enabled=false
  const pubModels = await (await worker.fetch(new Request("https://verify.example/ai/models"), env)).json();
  const mistralModel = pubModels.models.find((m) => m.provider === "mistral");
  assert.ok(mistralModel);
  assert.equal(mistralModel.enabled, false);
  assert.equal(mistralModel.statusLabel, "PAUSED");
});







