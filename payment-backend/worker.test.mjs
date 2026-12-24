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
