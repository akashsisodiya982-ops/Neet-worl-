/**
 * Prof. NEET — Direct Website APK Payment Verification Worker (Cloudflare Workers)
 *
 * Zero dependencies. Copy-paste directly into Cloudflare Dashboard -> Workers & Pages
 * OR deploy with `wrangler deploy`.
 *
 * Required Cloudflare Worker bindings / secrets (set in Cloudflare Dashboard -> Settings -> Variables & Secrets):
 * - KV Namespace binding: SUBSCRIPTIONS
 * - Secret: RAZORPAY_WEBHOOK_SECRET   (exact secret you set in Razorpay -> Settings -> Webhooks)
 *
 * Optional (recommended for instant verification even if webhook arrives a few seconds late):
 * - Secret: RAZORPAY_KEY_ID           (Razorpay API Key ID, e.g. rzp_live_...)
 * - Secret: RAZORPAY_KEY_SECRET       (Razorpay API Key Secret)
 *
 * Endpoints:
 * - GET  /health   -> Simple status check (no secrets exposed)
 * - POST /webhook  -> Razorpay Webhook URL (HMAC-SHA256 verified)
 * - POST /verify   -> Called by Prof. NEET Android app BillingManager.kt
 *                     Request:  { "identifier": "<email|phone|pay_...|sub_...>", "packageName": "com.aistudio.profneet.kvrtxm" }
 *                     Response: { "active": true|false, "plan": "...", "expiresAtMs": <epochMs>, "message": "..." }
 */

import {
  handleTelemetryOrAdmin,
  verifyFirebaseAdmin,
  verifyFirebaseUser,
  isUserBlocked,
  recordAdminAlert,
  autoResolveAdminAlerts,
} from "./admin.js";
import { handleAiRouter } from "./ai-router.js";

const EXPECTED_PACKAGE_NAME = "com.aistudio.profneet.kvrtxm";
const TRIAL_MIN_PAISE = 1000; // ₹10
const MONTHLY_MIN_PAISE = 10000; // ₹100
const TRIAL_DURATION_MS = 10 * 24 * 60 * 60 * 1000; // 10 days
const MONTHLY_DURATION_MS = 31 * 24 * 60 * 60 * 1000; // 31 days
const RENEWAL_GRACE_MS = 12 * 60 * 60 * 1000; // 12 hours buffer for auto-debit
const MAX_VERIFY_BODY_BYTES = 4096;
const MAX_WEBHOOK_BODY_BYTES = 262144;
const KV_TTL_SECONDS = 400 * 24 * 60 * 60; // keep records up to ~13 months

const PAYMENT_ID_RE = /^pay_[A-Za-z0-9]{6,32}$/;
const SUBSCRIPTION_ID_RE = /^sub_[A-Za-z0-9]{6,32}$/;
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    if (request.method === "GET" && (path === "/" || path === "/health")) {
      return jsonResponse(
        {
          ok: true,
          service: "prof-neet-payment-verify",
          configured: {
            kv: Boolean(env && env.SUBSCRIPTIONS),
            webhookSecret: Boolean(env && env.RAZORPAY_WEBHOOK_SECRET),
            razorpayApi: Boolean(env && env.RAZORPAY_KEY_ID && env.RAZORPAY_KEY_SECRET),
            groqFreeAi: Boolean(env && env.GROQ_API_KEY),
            openRouterFreeAi: Boolean(env && env.OPENROUTER_API_KEY),
            elevenLabsFreeTts: Boolean(env && env.ELEVENLABS_API_KEY),
            freeOnlyAiLock: true,
            appVisitorAuthLock: true,
            blocklistEnabled: true,
          },
        },
        200
      );
    }

    const aiResponse = await handleAiRouter(request, env, ctx, path, {
      jsonResponse,
      readBodyLimited,
      verifyFirebaseAdmin,
      verifyFirebaseUser,
      isUserBlocked,
      recordAdminAlert,
      autoResolveAdminAlerts,
    });
    if (aiResponse) return aiResponse;

    const adminResponse = await handleTelemetryOrAdmin(request, env, ctx, path, {
      jsonResponse,
      readBodyLimited,
      saveSubscriptionRecord,
      revokeLinkedKeys,
    });
    if (adminResponse) return adminResponse;

    if (request.method === "POST" && path === "/webhook") {
      return handleRazorpayWebhook(request, env);
    }

    if (request.method === "POST" && (path === "/verify" || path === "/")) {
      return handleVerify(request, env);
    }

    return jsonResponse({ error: "Not found" }, 404);
  },
};

async function handleRazorpayWebhook(request, env) {
  if (!env || !env.RAZORPAY_WEBHOOK_SECRET || !env.SUBSCRIPTIONS) {
    return jsonResponse({ error: "Webhook server is not configured" }, 500);
  }

  const signature = request.headers.get("X-Razorpay-Signature") || "";
  if (!signature || !/^[a-fA-F0-9]{64}$/.test(signature.trim())) {
    return jsonResponse({ error: "Missing or invalid webhook signature" }, 401);
  }

  const rawBody = await readBodyLimited(request, MAX_WEBHOOK_BODY_BYTES);
  if (rawBody === null) {
    return jsonResponse({ error: "Webhook payload too large" }, 413);
  }

  const valid = await verifyHmacSha256Hex(
    env.RAZORPAY_WEBHOOK_SECRET,
    rawBody,
    signature.trim().toLowerCase()
  );
  if (!valid) {
    return jsonResponse({ error: "Invalid webhook signature" }, 401);
  }

  let event;
  try {
    event = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ error: "Invalid JSON payload" }, 400);
  }

  const eventName = typeof event?.event === "string" ? event.event : "";
  const now = Date.now();
  const subEntity = event?.payload?.subscription?.entity || null;
  const payEntity = event?.payload?.payment?.entity || null;
  const refundEntity = event?.payload?.refund?.entity || null;

  if (eventName === "subscription.activated" || eventName === "subscription.charged") {
    if (!subEntity || typeof subEntity.id !== "string" || !SUBSCRIPTION_ID_RE.test(subEntity.id)) {
      return jsonResponse({ ok: true, ignored: "Missing valid subscription entity" }, 200);
    }
    if (payEntity && payEntity.currency && payEntity.currency !== "INR") {
      return jsonResponse({ ok: true, ignored: "Unsupported currency" }, 200);
    }

    const amountPaise = Number.isFinite(payEntity?.amount) ? Number(payEntity.amount) : 0;
    const isTrial = eventName === "subscription.activated" && amountPaise < MONTHLY_MIN_PAISE;
    const plan = isTrial ? "Prof. NEET Pro (Trial)" : "Prof. NEET Pro";

    let expiresAtMs = 0;
    if (Number.isFinite(subEntity.current_end) && subEntity.current_end > 0) {
      expiresAtMs = Number(subEntity.current_end) * 1000 + RENEWAL_GRACE_MS;
    } else if (amountPaise >= MONTHLY_MIN_PAISE) {
      expiresAtMs = now + MONTHLY_DURATION_MS;
    } else {
      expiresAtMs = now + TRIAL_DURATION_MS;
    }

    // Never shorten an existing longer paid window
    const existing = await env.SUBSCRIPTIONS.get(`id:${subEntity.id}`, "json");
    if (existing && Number.isFinite(existing.expiresAtMs) && existing.expiresAtMs > expiresAtMs) {
      expiresAtMs = existing.expiresAtMs;
    }

    const keys = collectCustomerKeys({
      subscriptionId: subEntity.id,
      paymentId: payEntity?.id,
      email: payEntity?.email || subEntity?.notes?.email || subEntity?.customer_email,
      phone: payEntity?.contact || subEntity?.notes?.phone || subEntity?.notes?.contact,
    });

    await saveSubscriptionRecord(
      env.SUBSCRIPTIONS,
      keys,
      {
        active: true,
        autoRenew: true,
        plan,
        expiresAtMs,
        subscriptionId: subEntity.id,
        paymentId: typeof payEntity?.id === "string" ? payEntity.id : undefined,
        amountPaise: amountPaise > 0 ? amountPaise : undefined,
        originalPaymentSource: eventName,
        updatedAtMs: now,
        source: eventName,
        linkedKeys: keys,
      },
      /* preserveLongerExpiry */ true
    );

    return jsonResponse({ ok: true, event: eventName, active: true }, 200);
  }

  if (eventName === "payment.captured") {
    if (!payEntity || typeof payEntity.id !== "string" || !PAYMENT_ID_RE.test(payEntity.id)) {
      return jsonResponse({ ok: true, ignored: "Missing valid payment entity" }, 200);
    }
    if (payEntity.currency !== "INR") {
      return jsonResponse({ ok: true, ignored: "Unsupported currency" }, 200);
    }
    const amountPaise = Number(payEntity.amount);
    if (!Number.isFinite(amountPaise) || amountPaise < TRIAL_MIN_PAISE) {
      return jsonResponse({ ok: true, ignored: "Amount below minimum trial price" }, 200);
    }

    const isMonthly = amountPaise >= MONTHLY_MIN_PAISE;
    const plan = isMonthly ? "Prof. NEET Pro" : "Prof. NEET Pro (Trial)";
    const durationMs = isMonthly ? MONTHLY_DURATION_MS : TRIAL_DURATION_MS;
    const expiresAtMs = now + durationMs;

    const keys = collectCustomerKeys({
      subscriptionId: payEntity.subscription_id || payEntity?.notes?.subscription_id,
      paymentId: payEntity.id,
      email: payEntity.email || payEntity?.notes?.email,
      phone: payEntity.contact || payEntity?.notes?.phone,
    });

    await saveSubscriptionRecord(env.SUBSCRIPTIONS, keys, {
      active: true,
      autoRenew: Boolean(payEntity.subscription_id),
      plan,
      expiresAtMs,
      subscriptionId:
        typeof payEntity.subscription_id === "string" ? payEntity.subscription_id : undefined,
      paymentId: payEntity.id,
      amountPaise,
      originalPaymentSource: eventName,
      updatedAtMs: now,
      source: eventName,
      linkedKeys: keys,
    }, /* preserveLongerExpiry */ true);

    return jsonResponse({ ok: true, event: eventName, active: true }, 200);
  }

  if (eventName === "subscription.cancelled" || eventName === "subscription.completed") {
    if (subEntity && typeof subEntity.id === "string" && SUBSCRIPTION_ID_RE.test(subEntity.id)) {
      const existing = await env.SUBSCRIPTIONS.get(`id:${subEntity.id}`, "json");
      if (existing && Array.isArray(existing.linkedKeys)) {
        // Fair policy: user keeps access until the already-paid period ends; only autoRenew turns off.
        await saveSubscriptionRecord(env.SUBSCRIPTIONS, existing.linkedKeys, {
          ...existing,
          autoRenew: false,
          updatedAtMs: now,
          source: eventName,
        });
      }
    }
    return jsonResponse({ ok: true, event: eventName }, 200);
  }

  if (eventName === "subscription.halted" || eventName === "subscription.paused") {
    if (subEntity && typeof subEntity.id === "string" && SUBSCRIPTION_ID_RE.test(subEntity.id)) {
      await revokeLinkedKeys(
        env.SUBSCRIPTIONS,
        `id:${subEntity.id}`,
        eventName,
        "Your subscription is paused or payment failed. Please renew to restore access."
      );
    }
    return jsonResponse({ ok: true, event: eventName, active: false }, 200);
  }

  if (eventName === "refund.processed") {
    const paymentId = refundEntity?.payment_id || payEntity?.id;
    if (typeof paymentId === "string" && PAYMENT_ID_RE.test(paymentId)) {
      await revokeLinkedKeys(
        env.SUBSCRIPTIONS,
        `id:${paymentId}`,
        eventName,
        "This payment was refunded. Start a new trial to unlock Prof. NEET."
      );
    }
    return jsonResponse({ ok: true, event: eventName, active: false }, 200);
  }

  return jsonResponse({ ok: true, ignored: eventName || "unknown" }, 200);
}

async function handleVerify(request, env) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ active: false, plan: "Trial Required", expiresAtMs: 0, message: "Server storage not configured." }, 500);
  }

  const rawBody = await readBodyLimited(request, MAX_VERIFY_BODY_BYTES);
  if (rawBody === null) {
    return jsonResponse({ active: false, plan: "Trial Required", expiresAtMs: 0, message: "Request too large." }, 413);
  }

  let body;
  try {
    body = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ active: false, plan: "Trial Required", expiresAtMs: 0, message: "Invalid JSON request." }, 400);
  }

  if (body?.packageName !== undefined && body.packageName !== EXPECTED_PACKAGE_NAME) {
    return jsonResponse({ active: false, plan: "Trial Required", expiresAtMs: 0, message: "Invalid application package." }, 403);
  }

  const rawIdentifier = typeof body?.identifier === "string" ? body.identifier.trim() : "";
  const normalized = normalizeIdentifier(rawIdentifier);
  if (!normalized) {
    return jsonResponse(
      {
        active: false,
        plan: "Trial Required",
        expiresAtMs: 0,
        message: "Enter a valid Email, 10-digit Phone number, or Razorpay ID (pay_... / sub_...).",
      },
      200
    );
  }

  const now = Date.now();
  const blockCheck = await isUserBlocked(env, {
    email: normalized.kind === "email" ? normalized.value : "",
    phone: normalized.kind === "phone" ? normalized.value : "",
  });
  if (blockCheck.blocked) {
    return jsonResponse(
      {
        active: false,
        blocked: true,
        plan: "Account Blocked",
        expiresAtMs: 0,
        message: blockCheck.reason,
      },
      403
    );
  }

  const cached = await env.SUBSCRIPTIONS.get(normalized.key, "json");
  if (cached) {
    const expiresAtMs = Number(cached.expiresAtMs || 0);
    if (cached.active === true && expiresAtMs > now) {
      return jsonResponse(
        {
          active: true,
          trialUsed: true,
          plan: typeof cached.plan === "string" && cached.plan ? cached.plan : "Prof. NEET Pro",
          expiresAtMs,
          message:
            cached.autoRenew === false
              ? "Active until period end (auto-renew off)."
              : "Subscription verified successfully.",
        },
        200
      );
    }

    // Any previous cached record (expired trial, halted, paused, cancelled, refunded) means trial is used.
    const expiredMessage =
      cached.active === false && typeof cached.message === "string" && cached.message
        ? cached.message
        : "Your 10-day trial has ended. Recharge ₹100/month to continue.";

    return jsonResponse(
      {
        active: false,
        trialUsed: true,
        plan: "Monthly Recharge Due",
        expiresAtMs: 0,
        message: expiredMessage,
      },
      200
    );
  }

  // Instant fallback: if the user pasted a pay_... or sub_... ID before the webhook arrived,
  // verify directly against Razorpay's API using server-side credentials.
  if (
    (normalized.kind === "payment_id" || normalized.kind === "subscription_id") &&
    env.RAZORPAY_KEY_ID &&
    env.RAZORPAY_KEY_SECRET
  ) {
    const liveRecord = await lookupRazorpayById(normalized.kind, normalized.value, env);
    if (liveRecord && liveRecord.active && liveRecord.expiresAtMs > now) {
      await saveSubscriptionRecord(env.SUBSCRIPTIONS, liveRecord.linkedKeys, liveRecord, true);
      return jsonResponse(
        {
          active: true,
          plan: liveRecord.plan,
          expiresAtMs: liveRecord.expiresAtMs,
          message: "Payment verified successfully.",
        },
        200
      );
    }
  }

  return jsonResponse(
    {
      active: false,
      plan: "Trial Required",
      expiresAtMs: 0,
      message: "No active subscription found for this ID yet. If you just paid, wait 15 seconds and tap Verify again.",
    },
    200
  );
}

async function lookupRazorpayById(kind, id, env) {
  const auth = btoa(`${env.RAZORPAY_KEY_ID}:${env.RAZORPAY_KEY_SECRET}`);
  const endpoint =
    kind === "payment_id"
      ? `https://api.razorpay.com/v1/payments/${id}`
      : `https://api.razorpay.com/v1/subscriptions/${id}`;

  try {
    const res = await fetch(endpoint, {
      method: "GET",
      headers: {
        Authorization: `Basic ${auth}`,
        Accept: "application/json",
      },
    });
    if (!res.ok) return null;
    const data = await res.json();
    const now = Date.now();

    if (kind === "payment_id") {
      if (data.status !== "captured" || data.currency !== "INR") return null;
      const amountPaise = Number(data.amount);
      const refundedPaise = Number(data.amount_refunded || 0);
      if (!Number.isFinite(amountPaise) || amountPaise < TRIAL_MIN_PAISE) return null;
      if (Number.isFinite(refundedPaise) && refundedPaise >= amountPaise) return null;
      const createdMs = Number.isFinite(data.created_at) ? Number(data.created_at) * 1000 : now;
      const isMonthly = amountPaise >= MONTHLY_MIN_PAISE;
      const expiresAtMs = createdMs + (isMonthly ? MONTHLY_DURATION_MS : TRIAL_DURATION_MS);
      if (expiresAtMs <= now) return null;

      const keys = collectCustomerKeys({
        paymentId: data.id,
        subscriptionId: data.subscription_id || data?.notes?.subscription_id,
        email: data.email || data?.notes?.email,
        phone: data.contact || data?.notes?.phone,
      });
      return {
        active: true,
        autoRenew: Boolean(data.subscription_id),
        plan: isMonthly ? "Prof. NEET Pro" : "Prof. NEET Pro (Trial)",
        expiresAtMs,
        paymentId: data.id,
        amountPaise,
        originalPaymentSource: "razorpay_api_payment",
        updatedAtMs: now,
        source: "razorpay_api_payment",
        linkedKeys: keys,
      };
    }

    // subscription_id
    if (data.status !== "active" && data.status !== "authenticated") return null;
    const expiresAtMs =
      Number.isFinite(data.current_end) && data.current_end > 0
        ? Number(data.current_end) * 1000 + RENEWAL_GRACE_MS
        : now + TRIAL_DURATION_MS;
    if (expiresAtMs <= now) return null;

    const keys = collectCustomerKeys({
      subscriptionId: data.id,
      email: data?.notes?.email || data.customer_email,
      phone: data?.notes?.phone || data?.notes?.contact,
    });
    return {
      active: true,
      autoRenew: true,
      plan: data.paid_count > 1 ? "Prof. NEET Pro" : "Prof. NEET Pro (Trial)",
      expiresAtMs,
      subscriptionId: data.id,
      updatedAtMs: now,
      source: "razorpay_api_subscription",
      linkedKeys: keys,
    };
  } catch {
    return null;
  }
}

async function saveSubscriptionRecord(kv, keys, record, preserveLongerExpiry = false) {
  const uniqueKeys = [...new Set(keys.filter(Boolean))];
  const value = JSON.stringify({ ...record, linkedKeys: uniqueKeys });

  await Promise.all(
    uniqueKeys.map(async (key) => {
      if (preserveLongerExpiry && record.active) {
        const existing = await kv.get(key, "json");
        if (
          existing &&
          existing.active === true &&
          Number.isFinite(existing.expiresAtMs) &&
          existing.expiresAtMs > record.expiresAtMs
        ) {
          return;
        }
      }
      await kv.put(key, value, { expirationTtl: KV_TTL_SECONDS });
    })
  );
}

async function revokeLinkedKeys(kv, primaryKey, source, message) {
  const now = Date.now();
  const existing = await kv.get(primaryKey, "json");
  const keys =
    existing && Array.isArray(existing.linkedKeys) && existing.linkedKeys.length > 0
      ? existing.linkedKeys
      : [primaryKey];

  const alreadyPaused =
    existing &&
    existing.active === false &&
    (Number(existing.pausedRemainingMs) > 0 || Number(existing.pausedPrevExpiresAtMs) > 0);

  const prevExpires = Number(existing?.expiresAtMs || 0);
  const pausedRemainingMs = alreadyPaused
    ? Number(existing.pausedRemainingMs || 0)
    : prevExpires > now
      ? prevExpires - now
      : 0;
  const pausedPrevExpiresAtMs = alreadyPaused
    ? Number(existing.pausedPrevExpiresAtMs || 0)
    : prevExpires;
  const pausedPrevPlan = alreadyPaused
    ? String(existing.pausedPrevPlan || "")
    : String(existing?.plan || "");
  const pausedAtMs = alreadyPaused ? Number(existing.pausedAtMs || now) : now;

  await saveSubscriptionRecord(kv, keys, {
    ...(existing || {}),
    active: false,
    autoRenew: false,
    expiresAtMs: 0,
    pausedRemainingMs,
    pausedPrevExpiresAtMs,
    pausedPrevPlan,
    pausedAtMs,
    updatedAtMs: now,
    source,
    message,
    linkedKeys: keys,
  });
}

function collectCustomerKeys({ subscriptionId = "", paymentId = "", email = "", phone = "" } = {}) {
  const keys = [];
  if (typeof subscriptionId === "string" && SUBSCRIPTION_ID_RE.test(subscriptionId.trim())) {
    keys.push(`id:${subscriptionId.trim()}`);
  }
  if (typeof paymentId === "string" && PAYMENT_ID_RE.test(paymentId.trim())) {
    keys.push(`id:${paymentId.trim()}`);
  }
  const normalizedEmail = normalizeEmail(email);
  if (normalizedEmail) {
    keys.push(`email:${normalizedEmail}`);
  }
  const normalizedPhone = normalizeIndianPhone(phone);
  if (normalizedPhone) {
    keys.push(`phone:${normalizedPhone}`);
  }
  return keys;
}

function normalizeIdentifier(raw) {
  if (!raw || raw.length < 3 || raw.length > 120) return null;
  if (PAYMENT_ID_RE.test(raw)) {
    return { kind: "payment_id", value: raw, key: `id:${raw}` };
  }
  if (SUBSCRIPTION_ID_RE.test(raw)) {
    return { kind: "subscription_id", value: raw, key: `id:${raw}` };
  }
  const email = normalizeEmail(raw);
  if (email) {
    return { kind: "email", value: email, key: `email:${email}` };
  }
  const phone = normalizeIndianPhone(raw);
  if (phone) {
    return { kind: "phone", value: phone, key: `phone:${phone}` };
  }
  return null;
}

function normalizeEmail(raw) {
  if (typeof raw !== "string") return null;
  const cleaned = raw.trim().toLowerCase();
  if (cleaned.length > 120 || !EMAIL_RE.test(cleaned)) return null;
  return cleaned;
}

function normalizeIndianPhone(raw) {
  if (typeof raw !== "string") return null;
  const digits = raw.replace(/[\s\-()]/g, "").replace(/^\+?91/, "").replace(/^0/, "");
  if (!/^[6-9]\d{9}$/.test(digits)) return null;
  return digits;
}

async function readBodyLimited(request, maxBytes) {
  const contentLength = Number(request.headers.get("Content-Length") || 0);
  if (Number.isFinite(contentLength) && contentLength > maxBytes) {
    return null;
  }
  const text = await request.text();
  if (new TextEncoder().encode(text).byteLength > maxBytes) {
    return null;
  }
  return text;
}

async function verifyHmacSha256Hex(secret, message, expectedHex) {
  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sigBuffer = await crypto.subtle.sign("HMAC", key, encoder.encode(message));
  const sigBytes = new Uint8Array(sigBuffer);
  const actualHex = Array.from(sigBytes, (b) => b.toString(16).padStart(2, "0")).join("");
  return timingSafeEqualStrings(actualHex, expectedHex);
}

function timingSafeEqualStrings(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
};

function jsonResponse(payload, status = 200) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=UTF-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      ...CORS_HEADERS,
    },
  });
}
