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
