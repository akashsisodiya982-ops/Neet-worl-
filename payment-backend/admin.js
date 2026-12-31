/**
 * Prof. NEET — Admin Control Panel, Ad Attribution & Auto-Alert Module
 *
 * Zero-dependency ES module imported by payment-backend/worker.js.
 * Security: Every /admin/* endpoint cryptographically verifies a real Google-signed
 * Firebase Auth ID token (RS256 JWT) AND enforces email == ADMIN_EMAIL + email_verified.
 * No admin password or secret is ever stored inside the Android APK.
 */

const FIREBASE_PROJECT_ID = "gen-lang-client-0843910767";
const ADMIN_EMAIL = "akashsisodiya982@gmail.com";
const GOOGLE_JWK_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

const ALERTS_KV_KEY = "admin:alerts";
const ACTIVITY_FEED_KV_KEY = "admin:activity_feed";
const WEB_METRICS_KV_KEY = "admin:web_metrics";
const MAX_ALERTS = 40;
const MAX_ACTIVITY_FEED = 80;
const MAX_USER_HISTORY = 10;
const MAX_USERS_RETURNED = 200;
const MAX_BODY_BYTES = 16384;
const USER_TTL_SECONDS = 400 * 24 * 60 * 60;
const VISITOR_TTL_SECONDS = 30 * 24 * 60 * 60;
const MAX_VISITORS_LISTED = 80;
const TRIAL_DURATION_MS = 10 * 24 * 60 * 60 * 1000;
const MONTHLY_DURATION_MS = 31 * 24 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;
const ONLINE_WINDOW_MS = 5 * 60 * 1000; // 5-minute live online indicator window
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
const PAYMENT_ID_RE = /^pay_[A-Za-z0-9]{6,32}$/;
const VISITOR_ID_RE = /^[A-Za-z0-9_-]{6,48}$/;
const VALID_SOURCES = new Set([
  "instagram",
  "facebook",
  "youtube",
  "whatsapp",
  "website",
  "other",
  "unknown",
]);

let cachedJwks = null;
let cachedJwksExpiresAtMs = 0;

export async function handleTelemetryOrAdmin(request, env, ctx, path, helpers) {
  const { jsonResponse, readBodyLimited, saveSubscriptionRecord, revokeLinkedKeys } = helpers;

  if (request.method === "POST" && path === "/telemetry/user") {
    return handleUserHeartbeat(request, env, jsonResponse, readBodyLimited);
  }

  if (request.method === "POST" && path === "/telemetry/event") {
    return handleActivityEvent(request, env, jsonResponse, readBodyLimited);
  }

  if (request.method === "POST" && path === "/telemetry/admin-check") {
    return handleAdminEmailCheck(request, env, jsonResponse, readBodyLimited);
  }

  if (request.method === "POST" && path === "/telemetry/issue") {
    return handleReportIssue(request, env, ctx, jsonResponse, readBodyLimited);
  }

  if (request.method === "GET" && path === "/auth/status") {
    return handleAuthStatus(request, env, jsonResponse);
  }

  if (path.startsWith("/admin/")) {
    const authResult = await verifyFirebaseAdmin(request);
    if (!authResult.ok) {
      return jsonResponse({ ok: false, error: authResult.error }, authResult.status);
    }

    if (request.method === "GET" && path === "/admin/ping") {
      return jsonResponse({ ok: true, admin: true, email: authResult.email }, 200);
    }

    if (request.method === "GET" && path === "/admin/summary") {
      return handleAdminSummary(env, jsonResponse);
    }

    if (request.method === "POST" && path === "/admin/manage-user") {
      return handleAdminManageUser(
        request,
        env,
        jsonResponse,
        readBodyLimited,
        saveSubscriptionRecord,
        revokeLinkedKeys
      );
    }

    if (request.method === "POST" && path === "/admin/alerts/resolve") {
      return handleResolveAlerts(request, env, jsonResponse, readBodyLimited);
    }

    return jsonResponse({ ok: false, error: "Admin endpoint not found" }, 404);
  }

  return null;
}

async function handleAuthStatus(request, env, jsonResponse) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable" }, 500);
  }
  const authResult = await verifyFirebaseUser(request);
  if (!authResult.ok) {
    return jsonResponse({ ok: false, error: authResult.error }, authResult.status);
  }
  const email = authResult.email;
  if (isAdminEmail(email)) {
    return jsonResponse({
      ok: true,
      email,
      isAdmin: true,
      blocked: false,
      blockReason: "",
      hasName: true,
      hasPhone: true,
      hasCity: true,
    }, 200);
  }
  const record = (await env.SUBSCRIPTIONS.get(`user:${email}`, "json")) || {};
  const blockInfo = await isUserBlocked(env, { email, phone: record.phone || "" });
  const hasPhone = Boolean(normalizeIndianPhone(record.phone || ""));
  const hasCity = String(record.city || "").trim().length >= 5;
  const hasName = String(record.displayName || "").trim().length >= 2;

  return jsonResponse({
    ok: true,
    email,
    isAdmin: false,
    blocked: blockInfo.blocked,
    blockReason: blockInfo.reason,
    hasName,
    hasPhone,
    hasCity,
  }, 200);
}

async function handleUserHeartbeat(request, env, jsonResponse, readBodyLimited) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable" }, 500);
  }

  const raw = await readBodyLimited(request, MAX_BODY_BYTES);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const email = normalizeEmail(body?.email);
  if (!email) return jsonResponse({ ok: false, error: "Invalid email" }, 400);

  let verifiedAuth = null;
  if ((request.headers.get("Authorization") || "").startsWith("Bearer ")) {
    const authRes = await verifyFirebaseUser(request);
    if (!authRes.ok) {
      return jsonResponse({ ok: false, error: authRes.error }, authRes.status);
    }
    if (authRes.email !== email) {
      return jsonResponse({ ok: false, error: "Authenticated account does not match email." }, 403);
    }
    verifiedAuth = authRes;
  }

  if (isAdminEmail(email)) {
    const rawLinked = typeof body?.linkedVisitorId === "string" ? body.linkedVisitorId.trim() : "";
    if (typeof env.SUBSCRIPTIONS.delete === "function") {
      await env.SUBSCRIPTIONS.delete(`user:${email}`);
      if (VISITOR_ID_RE.test(rawLinked)) {
        await env.SUBSCRIPTIONS.delete(`visitor:${rawLinked}`);
      }
    }
    return jsonResponse({ ok: true, ignored: "admin", isAdmin: true, blocked: false, hasPhone: true, hasCity: true, hasName: true }, 200);
  }

  const rawSource = String(body?.source || "").trim().toLowerCase();
  const source = VALID_SOURCES.has(rawSource) ? rawSource : "";
  const displayName = cleanString(body?.displayName, 80);
  const appVersion = cleanString(body?.appVersion, 24);
  const deviceModel = cleanString(body?.deviceModel, 60);
  const activeAiModel = cleanString(body?.activeAiModel, 100);
  const activeAiModelLabel = cleanString(body?.activeAiModelLabel, 60);
  const rawLinkedVisitor = typeof body?.linkedVisitorId === "string" ? body.linkedVisitorId.trim() : "";
  const linkedVisitorId = VISITOR_ID_RE.test(rawLinkedVisitor) ? rawLinkedVisitor : "";
  const now = Date.now();

  const key = `user:${email}`;
  const existing = (await env.SUBSCRIPTIONS.get(key, "json")) || null;
  const blockInfo = await isUserBlocked(env, { email, phone: existing?.phone || "" });
  if (blockInfo.blocked) {
    return jsonResponse({ ok: false, blocked: true, error: blockInfo.reason }, 403);
  }

  let mergedVisitor = null;
  if (linkedVisitorId) {
    mergedVisitor = (await env.SUBSCRIPTIONS.get(`visitor:${linkedVisitorId}`, "json")) || null;
  }

  const firstSeenMs =
    existing && Number.isFinite(existing.firstSeenMs)
      ? existing.firstSeenMs
      : mergedVisitor && Number.isFinite(mergedVisitor.firstSeenMs)
        ? mergedVisitor.firstSeenMs
        : now;
  const finalSource =
    existing && existing.source && existing.source !== "unknown"
      ? existing.source
      : source || mergedVisitor?.source || existing?.source || "unknown";

  const finalPhone = existing?.phone || mergedVisitor?.phone || "";

  const record = {
    ...(existing || {}),
    email,
    displayName: displayName || existing?.displayName || mergedVisitor?.displayName || "",
    source: finalSource,
    appVersion: appVersion || existing?.appVersion || "",
    deviceModel: deviceModel || existing?.deviceModel || "",
    activeAiModel: activeAiModel || existing?.activeAiModel || "",
    activeAiModelLabel: activeAiModelLabel || existing?.activeAiModelLabel || "",
    phone: finalPhone,
    phoneCapturedAtMs: Number(existing?.phoneCapturedAtMs || mergedVisitor?.phoneCapturedAtMs || 0),
    city: existing?.city || mergedVisitor?.city || "",
    platforms: mergePlatforms(
      mergePlatforms(existing?.platforms, mergedVisitor?.platforms?.includes("WEB") ? "WEB" : ""),
      "APP"
    ),
    lastPlatform: "APP",
    firstSeenMs,
    lastSeenMs: now,
  };

  await env.SUBSCRIPTIONS.put(key, JSON.stringify(record), {
    expirationTtl: USER_TTL_SECONDS,
  });

  if (linkedVisitorId && mergedVisitor && typeof env.SUBSCRIPTIONS.delete === "function") {
    await env.SUBSCRIPTIONS.delete(`visitor:${linkedVisitorId}`);
  }

  return jsonResponse(
    {
      ok: true,
      blocked: false,
      source: finalSource,
      hasName: String(record.displayName || "").trim().length >= 2,
      hasPhone: Boolean(normalizeIndianPhone(record.phone)),
      hasCity: String(record.city || "").trim().length >= 5,
    },
    200
  );
}

async function handleActivityEvent(request, env, jsonResponse, readBodyLimited) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable" }, 500);
  }

  const raw = await readBodyLimited(request, MAX_BODY_BYTES);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const email = normalizeEmail(body?.email);
  const rawVisitor = typeof body?.visitorId === "string" ? body.visitorId.trim() : "";
  const visitorId = VISITOR_ID_RE.test(rawVisitor) ? rawVisitor : "";
  const platform = String(body?.platform || "APP").toUpperCase() === "WEB" ? "WEB" : "APP";

  // Strictly block anonymous APP telemetry so no unauthenticated "App Visitor" can ever enter
  if (platform === "APP" && !email) {
    return jsonResponse(
      { ok: false, error: "Sign-in required for app activity tracking." },
      401
    );
  }
  if (!email && !visitorId) {
    return jsonResponse({ ok: false, error: "Missing email or visitorId" }, 400);
  }

  let verifiedAuth = null;
  if ((request.headers.get("Authorization") || "").startsWith("Bearer ")) {
    const authRes = await verifyFirebaseUser(request);
    if (!authRes.ok) {
      return jsonResponse({ ok: false, error: authRes.error }, authRes.status);
    }
    if (email && authRes.email !== email) {
      return jsonResponse({ ok: false, error: "Authenticated account does not match email." }, 403);
    }
    verifiedAuth = authRes;
  }

  const contactEmail = normalizeEmail(body?.contactEmail || body?.optionalEmail);
  if ((email && isAdminEmail(email)) || (contactEmail && isAdminEmail(contactEmail))) {
    if (typeof env.SUBSCRIPTIONS.delete === "function") {
      if (email) await env.SUBSCRIPTIONS.delete(`user:${email}`);
      if (contactEmail) await env.SUBSCRIPTIONS.delete(`user:${contactEmail}`);
      if (visitorId) await env.SUBSCRIPTIONS.delete(`visitor:${visitorId}`);
      const rawLinked = typeof body?.linkedVisitorId === "string" ? body.linkedVisitorId.trim() : "";
      if (VISITOR_ID_RE.test(rawLinked)) {
        await env.SUBSCRIPTIONS.delete(`visitor:${rawLinked}`);
      }
    }
    return jsonResponse(
      { ok: true, ignored: "admin", isAdmin: true, adminExcluded: true, phoneSaved: false, citySaved: false },
      200
    );
  }

  const screen = cleanString(body?.screen, 60);
  const action = cleanString(body?.action, 100);
  const unpaidReason = cleanString(body?.unpaidReason, 80);
  const studentName = cleanString(body?.studentName, 60);
  const city = cleanString(body?.city, 120);
  const normalizedPhone = normalizeIndianPhone(body?.phone);
  const rawLinkedVisitor = typeof body?.linkedVisitorId === "string" ? body.linkedVisitorId.trim() : "";
  const linkedVisitorId = VISITOR_ID_RE.test(rawLinkedVisitor) ? rawLinkedVisitor : "";
  const rawSource = String(body?.source || "").trim().toLowerCase();
  const source = VALID_SOURCES.has(rawSource) ? rawSource : platform === "WEB" ? "website" : "";
  const appVersion = cleanString(body?.appVersion, 24);
  const activeAiModel = cleanString(body?.activeAiModel, 100);
  const activeAiModelLabel = cleanString(body?.activeAiModelLabel, 60);
  const now = Date.now();

  if (screen === "Website Contact Gate") {
    if (studentName.length < 2) {
      return jsonResponse({ ok: false, error: "Full name is required." }, 400);
    }
    if (!normalizedPhone) {
      return jsonResponse({ ok: false, error: "Valid 10-digit mobile number is required." }, 400);
    }
    if (city.length < 5) {
      return jsonResponse({ ok: false, error: "Full city/address is required." }, 400);
    }
  }

  const key = email ? `user:${email}` : `visitor:${visitorId}`;
  const existing = (await env.SUBSCRIPTIONS.get(key, "json")) || null;
  const blockInfo = await isUserBlocked(env, {
    email: email || "",
    phone: normalizedPhone || existing?.phone || "",
    visitorId: email ? "" : visitorId,
  });
  if (blockInfo.blocked) {
    return jsonResponse({ ok: false, blocked: true, error: blockInfo.reason }, 403);
  }

  const lowerEvent = `${screen} ${action}`.toLowerCase();
  const isPaywallView =
    lowerEvent.includes("paywall") ||
    lowerEvent.includes("pricing") ||
    lowerEvent.includes("trial plan");
  const isCheckoutAttempt =
    lowerEvent.includes("checkout") ||
    lowerEvent.includes("start trial") ||
    lowerEvent.includes("razorpay") ||
    lowerEvent.includes("opened ₹");

  let mergedVisitor = null;
  if (email && linkedVisitorId) {
    mergedVisitor = (await env.SUBSCRIPTIONS.get(`visitor:${linkedVisitorId}`, "json")) || null;
  }

  const firstSeenMs =
    existing && Number.isFinite(existing.firstSeenMs)
      ? existing.firstSeenMs
      : mergedVisitor && Number.isFinite(mergedVisitor.firstSeenMs)
        ? mergedVisitor.firstSeenMs
        : now;
  const finalSource =
    existing && existing.source && existing.source !== "unknown"
      ? existing.source
      : source || mergedVisitor?.source || existing?.source || "unknown";

  const defaultVisitorName =
    platform === "APP" || visitorId.startsWith("app_")
      ? `App Visitor #${visitorId.slice(-4).toUpperCase()}`
      : `Website Visitor #${visitorId.slice(-4).toUpperCase()}`;

  const finalDisplayName =
    studentName ||
    existing?.displayName ||
    mergedVisitor?.displayName ||
    (email ? "" : defaultVisitorName);

  const finalPhone = normalizedPhone || existing?.phone || mergedVisitor?.phone || "";

  const existingPlatforms = existing?.platforms || mergedVisitor?.platforms;
  const mergedHistory = mergeUserHistory(existing?.history || mergedVisitor?.history, {
    tsMs: now,
    platform,
    screen,
    action,
    detail: activeAiModelLabel || unpaidReason || (normalizedPhone ? `Phone +91${normalizedPhone}` : "") || "",
  });

  const record = {
    ...(existing || {}),
    ...(email ? { email } : { visitorId, isAnonymousVisitor: true }),
    displayName: finalDisplayName,
    source: finalSource,
    appVersion: appVersion || existing?.appVersion || "",
    platforms: mergePlatforms(existingPlatforms, platform),
    lastPlatform: platform,
    lastScreen: screen || existing?.lastScreen || mergedVisitor?.lastScreen || "",
    lastAction: action || existing?.lastAction || mergedVisitor?.lastAction || "",
    activeAiModel: activeAiModel || existing?.activeAiModel || mergedVisitor?.activeAiModel || "",
    activeAiModelLabel: activeAiModelLabel || existing?.activeAiModelLabel || mergedVisitor?.activeAiModelLabel || "",
    unpaidFeedback: unpaidReason || existing?.unpaidFeedback || mergedVisitor?.unpaidFeedback || "",
    phone: finalPhone,
    phoneCapturedAtMs: finalPhone && normalizedPhone
      ? now
      : Number(existing?.phoneCapturedAtMs || mergedVisitor?.phoneCapturedAtMs || 0),
    city: city || existing?.city || mergedVisitor?.city || "",
    contactEmail: contactEmail || existing?.contactEmail || mergedVisitor?.contactEmail || "",
    paywallViews:
      Number(existing?.paywallViews || 0) +
      Number(mergedVisitor?.paywallViews || 0) +
      (isPaywallView ? 1 : 0),
    checkoutAttempts:
      Number(existing?.checkoutAttempts || 0) +
      Number(mergedVisitor?.checkoutAttempts || 0) +
      (isCheckoutAttempt ? 1 : 0),
    history: mergedHistory,
    firstSeenMs,
    lastSeenMs: now,
  };

  await env.SUBSCRIPTIONS.put(key, JSON.stringify(record), {
    expirationTtl: email ? USER_TTL_SECONDS : VISITOR_TTL_SECONDS,
  });

  // Record meaningful live events into admin:activity_feed & website metrics (skip noisy idle pings)
  const isNoisyPing = lowerEvent.includes("online on website") || lowerEvent.includes("app active") || lowerEvent.includes("live presence");
  if (!isNoisyPing && (screen || action)) {
    const category = deriveEventCategory(platform, screen, action, activeAiModelLabel, Boolean(normalizedPhone));
    await appendAdminActivityEvent(env, {
      tsMs: now,
      platform,
      category,
      actorName: finalDisplayName || email || defaultVisitorName,
      actorId: email || `visitor:${visitorId}`,
      screen: screen || (platform === "WEB" ? "Website" : "App"),
      action: action || "Activity",
      detail: [
        activeAiModelLabel ? `Model: ${activeAiModelLabel}` : "",
        unpaidReason ? `Reason: ${unpaidReason}` : "",
        normalizedPhone ? `+91${normalizedPhone}` : "",
        city ? city.slice(0, 40) : "",
      ].filter(Boolean).join(" • "),
      source: finalSource,
      appVersion: appVersion || existing?.appVersion || "",
    });
  }
  if (platform === "WEB") {
    await updateWebMetrics(env, lowerEvent, Boolean(normalizedPhone));
  }

  if (email && linkedVisitorId && mergedVisitor && typeof env.SUBSCRIPTIONS.delete === "function") {
    await env.SUBSCRIPTIONS.delete(`visitor:${linkedVisitorId}`);
  }

  return jsonResponse(
    {
      ok: true,
      isAdmin: false,
      platform,
      keyType: email ? "user" : "visitor",
      phoneSaved: Boolean(normalizedPhone),
      citySaved: Boolean(city),
      emailSaved: Boolean(contactEmail),
    },
    200
  );
}

async function handleAdminEmailCheck(request, env, jsonResponse, readBodyLimited) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable" }, 500);
  }
  const raw = await readBodyLimited(request, MAX_BODY_BYTES);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);
  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }
  const email = normalizeEmail(body?.email);
  if (!email) {
    return jsonResponse({ ok: false, error: "Enter a valid email address." }, 400);
  }
  const rawVisitor = typeof body?.visitorId === "string" ? body.visitorId.trim() : "";
  const visitorId = VISITOR_ID_RE.test(rawVisitor) ? rawVisitor : "";
  const isAdmin = isAdminEmail(email);

  if (isAdmin && typeof env.SUBSCRIPTIONS.delete === "function") {
    await env.SUBSCRIPTIONS.delete(`user:${email}`);
    if (visitorId) await env.SUBSCRIPTIONS.delete(`visitor:${visitorId}`);
  }

  return jsonResponse(
    {
      ok: true,
      isAdmin,
      adminExcluded: isAdmin,
    },
    200
  );
}

async function handleReportIssue(request, env, ctx, jsonResponse, readBodyLimited) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable" }, 500);
  }

  const raw = await readBodyLimited(request, MAX_BODY_BYTES);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const feature = cleanString(body?.feature, 60) || "App";
  const message = cleanString(body?.message, 320);
  if (!message) return jsonResponse({ ok: false, error: "Missing message" }, 400);

  const severityRaw = String(body?.severity || "ERROR").toUpperCase();
  const severity = ["CRITICAL", "ERROR", "WARNING"].includes(severityRaw)
    ? severityRaw
    : "ERROR";
  const appVersion = cleanString(body?.appVersion, 24);
  const userEmail = normalizeEmail(body?.userEmail) || "";
  const savedAlert = await recordAdminAlert(env, ctx, {
    feature,
    severity,
    message,
    appVersion,
    userEmail,
  });
  return jsonResponse({ ok: true, id: savedAlert.id }, 200);
}

export async function recordAdminAlert(env, ctx, { feature = "App", severity = "ERROR", message = "", appVersion = "", userEmail = "" } = {}) {
  const now = Date.now();
  const safeFeature = cleanString(feature, 60) || "App";
  const safeMessage = cleanString(message, 320) || "Unknown issue";
  const safeSeverity = ["CRITICAL", "ERROR", "WARNING"].includes(String(severity).toUpperCase())
    ? String(severity).toUpperCase()
    : "ERROR";
  const safeVersion = cleanString(appVersion, 24);
  const safeEmail = normalizeEmail(userEmail) || "";

  const fingerprint = `${safeFeature.toLowerCase()}::${safeMessage
    .toLowerCase()
    .replace(/\d+/g, "#")
    .slice(0, 120)}`;

  const existingList = (await env.SUBSCRIPTIONS.get(ALERTS_KV_KEY, "json")) || [];
  const alerts = Array.isArray(existingList) ? existingList : [];
  const matchIdx = alerts.findIndex((a) => a && a.fingerprint === fingerprint);

  let savedAlert;
  if (matchIdx >= 0) {
    const prev = alerts[matchIdx];
    savedAlert = {
      ...prev,
      count: Number(prev.count || 1) + 1,
      lastSeenMs: now,
      resolved: false,
      severity: safeSeverity,
      message: safeMessage,
      appVersion: safeVersion || prev.appVersion || "",
      lastUserEmail: safeEmail || prev.lastUserEmail || "",
    };
    alerts.splice(matchIdx, 1);
    alerts.unshift(savedAlert);
  } else {
    savedAlert = {
      id: `alt_${now}_${Math.random().toString(36).slice(2, 7)}`,
      fingerprint,
      feature: safeFeature,
      severity: safeSeverity,
      message: safeMessage,
      suggestedFix: suggestFix(safeFeature, safeMessage),
      count: 1,
      firstSeenMs: now,
      lastSeenMs: now,
      appVersion: safeVersion,
      lastUserEmail: safeEmail,
      resolved: false,
    };
    alerts.unshift(savedAlert);
  }

  const trimmed = alerts.slice(0, MAX_ALERTS);
  await env.SUBSCRIPTIONS.put(ALERTS_KV_KEY, JSON.stringify(trimmed), {
    expirationTtl: USER_TTL_SECONDS,
  });

  // Optional external push webhook (e.g., Discord/Telegram/Slack) if configured later
  if (env.ALERT_WEBHOOK_URL && ctx && typeof ctx.waitUntil === "function") {
    ctx.waitUntil(
      fetch(env.ALERT_WEBHOOK_URL, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          content: `[Prof. NEET ${safeSeverity}] ${safeFeature}: ${safeMessage} (x${savedAlert.count}, v${safeVersion || "?"})`,
        }),
      }).catch(() => {})
    );
  }

  return savedAlert;
}

/**
 * Automatically marks matching unresolved alerts as resolved when a real health check
 * or live provider call succeeds. Only writes to KV if at least one alert changed.
 */
export async function autoResolveAdminAlerts(
  env,
  matcherTerms = [],
  reason = "Verified healthy automatically.",
  { skipFeaturePrefixes = [] } = {}
) {
  if (!env || !env.SUBSCRIPTIONS) return 0;
  const terms = (Array.isArray(matcherTerms) ? matcherTerms : [matcherTerms])
    .map((t) => String(t || "").trim().toLowerCase())
    .filter(Boolean);
  if (terms.length === 0) return 0;

  const existingList = (await env.SUBSCRIPTIONS.get(ALERTS_KV_KEY, "json")) || [];
  const alerts = Array.isArray(existingList) ? existingList : [];
  if (alerts.length === 0) return 0;

  const now = Date.now();
  const safeReason = cleanString(reason, 220) || "Verified healthy automatically.";
  const skipPrefixes = skipFeaturePrefixes.map((p) => String(p || "").toLowerCase()).filter(Boolean);
  let resolvedCount = 0;

  const updated = alerts.map((a) => {
    if (!a || a.resolved === true) return a;
    const feat = String(a.feature || "").toLowerCase();
    if (skipPrefixes.some((p) => feat.startsWith(p))) return a;
    const haystack = `${feat} ${String(a.message || "").toLowerCase()}`;
    if (terms.some((term) => haystack.includes(term))) {
      resolvedCount += 1;
      return {
        ...a,
        resolved: true,
        resolvedAtMs: now,
        resolvedReason: safeReason,
      };
    }
    return a;
  });

  if (resolvedCount > 0) {
    await env.SUBSCRIPTIONS.put(ALERTS_KV_KEY, JSON.stringify(updated), {
      expirationTtl: USER_TTL_SECONDS,
    });
  }
  return resolvedCount;
}

async function handleAdminSummary(env, jsonResponse) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable" }, 500);
  }

  const now = Date.now();
  const [userKeys, emailKeys, visitorKeys, blockedKeys, rawAlerts, rawFeed, rawWebMetrics, rzpLive] = await Promise.all([
    listAllKeys(env.SUBSCRIPTIONS, "user:", 500),
    listAllKeys(env.SUBSCRIPTIONS, "email:", 500),
    listAllKeys(env.SUBSCRIPTIONS, "visitor:", MAX_VISITORS_LISTED),
    listAllKeys(env.SUBSCRIPTIONS, "blocked:", 500),
    env.SUBSCRIPTIONS.get(ALERTS_KV_KEY, "json"),
    env.SUBSCRIPTIONS.get(ACTIVITY_FEED_KV_KEY, "json"),
    env.SUBSCRIPTIONS.get(WEB_METRICS_KV_KEY, "json"),
    fetchRazorpayPayments(env),
  ]);

  const blockedMap = new Map();
  await Promise.all(
    blockedKeys.map(async (k) => {
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      if (data && data.blocked !== false) {
        blockedMap.set(k.name, data);
      }
    })
  );

  const rzpByPaymentId = new Map();
  const rzpByEmail = new Map();
  for (const p of rzpLive.payments) {
    if (p.paymentId) rzpByPaymentId.set(p.paymentId, p);
    if (p.email) {
      const prev = rzpByEmail.get(p.email);
      if (!prev || (!p.isRefunded && prev.isRefunded) || (p.createdAtMs > prev.createdAtMs && p.isRefunded === prev.isRefunded)) {
        rzpByEmail.set(p.email, p);
      }
    }
  }

  const userMap = new Map();

  // Load app-level user profiles (includes unpaid visitors & ad attribution)
  const userRecords = await Promise.all(
    userKeys.map(async (k) => {
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      return data ? { email: k.name.slice("user:".length), data } : null;
    })
  );
  for (const item of userRecords) {
    if (!item || !item.email || isAdminEmail(item.email)) continue;
    const d = item.data;
    const platforms = normalizePlatformArray(d.platforms, d.lastPlatform || "APP");
    userMap.set(item.email, {
      email: item.email,
      displayName: d.displayName || "",
      source: d.source || "unknown",
      appVersion: d.appVersion || "",
      firstSeenMs: Number(d.firstSeenMs || 0),
      lastSeenMs: Number(d.lastSeenMs || 0),
      status: "NO_PAYMENT",
      plan: "Not Paid",
      expiresAtMs: 0,
      paymentId: "",
      hasMonthly: false,
      hasTrial: false,
      platforms,
      platform: formatPlatformBadge(platforms),
      lastScreen: d.lastScreen || "",
      lastAction: d.lastAction || "",
      unpaidFeedback: d.unpaidFeedback || "",
      phone: d.phone || "",
      city: d.city || "",
      phoneCapturedAtMs: Number(d.phoneCapturedAtMs || 0),
      paywallViews: Number(d.paywallViews || 0),
      checkoutAttempts: Number(d.checkoutAttempts || 0),
      isAnonymousVisitor: false,
      subSource: "",
      originalPaymentSource: "",
      amountPaidInr: 0,
      isVerifiedRazorpayPayment: false,
      isManualGrant: false,
      verificationLabel: "UNPAID",
      pausedRemainingMs: 0,
      pausedPrevExpiresAtMs: 0,
      pausedPrevPlan: "",
      blocked: false,
      blockReason: "",
      activeAiModel: d.activeAiModel || "",
      activeAiModelLabel: d.activeAiModelLabel || "",
      history: Array.isArray(d.history) ? d.history.slice(0, MAX_USER_HISTORY) : [],
      isOnline: false,
    });
  }

  // Merge subscription records (email:*) and reconcile against real Razorpay payments
  const subRecords = await Promise.all(
    emailKeys.map(async (k) => {
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      return data ? { email: k.name.slice("email:".length), data } : null;
    })
  );
  for (const item of subRecords) {
    if (!item || !item.email || isAdminEmail(item.email)) continue;
    const sub = item.data;
    const expiresAtMs = Number(sub.expiresAtMs || 0);
    const active = sub.active === true && expiresAtMs > now;
    const planStr = String(sub.plan || "");
    const isMonthly =
      planStr.toLowerCase().includes("prof. neet pro") &&
      !planStr.toLowerCase().includes("trial");

    const existing = userMap.get(item.email) || {
      email: item.email,
      displayName: "",
      source: "unknown",
      appVersion: "",
      firstSeenMs: Number(sub.updatedAtMs || now),
      lastSeenMs: Number(sub.updatedAtMs || now),
      status: "NO_PAYMENT",
      plan: "Not Paid",
      expiresAtMs: 0,
      paymentId: "",
      hasMonthly: false,
      hasTrial: false,
      platforms: ["APP"],
      platform: "APP",
      lastScreen: "",
      lastAction: "",
      unpaidFeedback: "",
      phone: "",
      phoneCapturedAtMs: 0,
      city: "",
      paywallViews: 0,
      checkoutAttempts: 0,
      isAnonymousVisitor: false,
      subSource: "",
      originalPaymentSource: "",
      amountPaidInr: 0,
      isVerifiedRazorpayPayment: false,
      isManualGrant: false,
      verificationLabel: "UNPAID",
      pausedRemainingMs: 0,
      pausedPrevExpiresAtMs: 0,
      pausedPrevPlan: "",
      blocked: false,
      blockReason: "",
      activeAiModel: "",
      activeAiModelLabel: "",
      isOnline: false,
    };

    const updatedAtMs = Number(sub.updatedAtMs || 0);
    existing.lastSeenMs = Math.max(existing.lastSeenMs || 0, updatedAtMs);
    existing.firstSeenMs = existing.firstSeenMs || updatedAtMs;
    existing.expiresAtMs = expiresAtMs;
    existing.paymentId = typeof sub.paymentId === "string" ? sub.paymentId : existing.paymentId;
    existing.plan = planStr || existing.plan;
    existing.subSource = String(sub.source || "");
    existing.originalPaymentSource = String(sub.originalPaymentSource || sub.source || "");
    existing.pausedRemainingMs = Number(sub.pausedRemainingMs || 0);
    existing.pausedPrevExpiresAtMs = Number(sub.pausedPrevExpiresAtMs || 0);
    existing.pausedPrevPlan = String(sub.pausedPrevPlan || "");

    // Reconcile against live Razorpay API first, then fall back strictly to verified KV payment provenance
    const matchedRzp =
      (existing.paymentId && rzpByPaymentId.get(existing.paymentId)) ||
      rzpByEmail.get(item.email) ||
      null;

    if (matchedRzp) {
      matchedRzp.matchedUserEmail = item.email;
      matchedRzp.matchedUserName = existing.displayName || item.email;
      if (!existing.paymentId) existing.paymentId = matchedRzp.paymentId;
      if (!existing.phone && matchedRzp.phone) existing.phone = matchedRzp.phone;
    }

    const kvAmountInr =
      Number.isFinite(Number(sub.amountPaise)) && Number(sub.amountPaise) > 0
        ? Math.round(Number(sub.amountPaise) / 100)
        : 0;
    const isAdminGrantSource =
      existing.subSource.startsWith("admin_grant") ||
      existing.originalPaymentSource.startsWith("admin_grant");
    const hasRealKvProvenance =
      isRealPaymentSource(existing.originalPaymentSource) &&
      (PAYMENT_ID_RE.test(existing.paymentId || "") || Boolean(sub.subscriptionId));

    if (matchedRzp) {
      if (matchedRzp.isRefunded) {
        existing.isVerifiedRazorpayPayment = false;
        existing.isManualGrant = false;
        existing.amountPaidInr = 0;
        existing.verificationLabel = "REFUNDED";
      } else {
        existing.isVerifiedRazorpayPayment = true;
        existing.isManualGrant = false;
        existing.amountPaidInr = matchedRzp.netAmountInr;
        existing.verificationLabel = "RAZORPAY VERIFIED";
      }
    } else if (!rzpLive.synced && hasRealKvProvenance && !isAdminGrantSource) {
      // Razorpay API unreachable: trust only genuine webhook/API payment records with valid pay_/sub_ ID
      existing.isVerifiedRazorpayPayment = true;
      existing.isManualGrant = false;
      existing.amountPaidInr = kvAmountInr > 0 ? kvAmountInr : isMonthly ? 100 : 10;
      existing.verificationLabel = "KV WEBHOOK VERIFIED";
    } else if (existing.subSource === "refund.processed") {
      existing.isVerifiedRazorpayPayment = false;
      existing.isManualGrant = false;
      existing.amountPaidInr = 0;
      existing.verificationLabel = "REFUNDED";
    } else if (isAdminGrantSource || existing.subSource === "admin_unpause" || active || expiresAtMs > 0) {
      // No matching Razorpay payment found -> honestly mark as Manual / Not on Razorpay!
      existing.isVerifiedRazorpayPayment = false;
      existing.isManualGrant = true;
      existing.amountPaidInr = 0;
      existing.verificationLabel = rzpLive.synced ? "NOT ON RAZORPAY" : "MANUAL GRANT";
    }

    if (active && isMonthly) {
      existing.status = "MONTHLY_ACTIVE";
      existing.hasMonthly = true;
    } else if (active) {
      existing.status = "TRIAL_ACTIVE";
      existing.hasTrial = true;
    } else if (sub.active === false && sub.source === "refund.processed") {
      existing.status = "REVOKED";
    } else if (sub.active === false && String(sub.source || "").startsWith("admin_revoke")) {
      existing.status = "REVOKED";
    } else {
      existing.status = "TRIAL_EXPIRED";
      existing.hasTrial = true;
    }

    userMap.set(item.email, existing);
  }

  // Merge anonymous visitors cleanly — NEVER mislabel APP-only visitors as Website / APP+WEB!
  const visitorRecords = await Promise.all(
    visitorKeys.map(async (k) => {
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      return data ? { id: k.name.slice("visitor:".length), data } : null;
    })
  );
  const anonVisitors = [];
  for (const item of visitorRecords) {
    if (!item || !item.id) continue;
    const d = item.data;
    const fallbackPlatform =
      d.lastPlatform === "APP" || item.id.startsWith("app_") ? "APP" : "WEB";
    const rawPlatforms = Array.isArray(d.platforms) && d.platforms.length > 0 ? d.platforms : [fallbackPlatform];
    const platforms = normalizePlatformArray(rawPlatforms, fallbackPlatform);
    const badge = formatPlatformBadge(platforms);
    const isAppOnly = badge === "APP";
    const cleanedDisplayName =
      d.displayName && !(isAppOnly && String(d.displayName).startsWith("Website Visitor"))
        ? d.displayName
        : isAppOnly
          ? `App Visitor #${item.id.slice(-4).toUpperCase()}`
          : `Website Visitor #${item.id.slice(-4).toUpperCase()}`;

    if (isAdminEmail(d.email) || isAdminEmail(d.contactEmail)) continue;
    anonVisitors.push({
      email: `visitor:${item.id}`,
      contactEmail: d.contactEmail || "",
      displayName: cleanedDisplayName,
      source: d.source || (isAppOnly ? "unknown" : "website"),
      appVersion: d.appVersion || (isAppOnly ? "App" : "Web"),
      firstSeenMs: Number(d.firstSeenMs || 0),
      lastSeenMs: Number(d.lastSeenMs || 0),
      status: "NO_PAYMENT",
      plan: isAppOnly ? "Not Signed In (App)" : "Website Visitor",
      expiresAtMs: 0,
      paymentId: "",
      hasMonthly: false,
      hasTrial: false,
      platforms,
      platform: badge,
      lastScreen: d.lastScreen || (isAppOnly ? "App Screen" : "Website Home"),
      lastAction: d.lastAction || (isAppOnly ? "Opened app without sign-in" : "Browsing website"),
      unpaidFeedback: d.unpaidFeedback || "",
      phone: d.phone || "",
      phoneCapturedAtMs: Number(d.phoneCapturedAtMs || 0),
      city: d.city || "",
      paywallViews: Number(d.paywallViews || 0),
      checkoutAttempts: Number(d.checkoutAttempts || 0),
      isAnonymousVisitor: true,
      subSource: "",
      originalPaymentSource: "",
      amountPaidInr: 0,
      isVerifiedRazorpayPayment: false,
      isManualGrant: false,
      verificationLabel: "UNPAID",
      pausedRemainingMs: 0,
      pausedPrevExpiresAtMs: 0,
      pausedPrevPlan: "",
      blocked: false,
      blockReason: "",
      isOnline: false,
      activeAiModel: d.activeAiModel || "",
      activeAiModelLabel: d.activeAiModelLabel || "",
      history: Array.isArray(d.history) ? d.history.slice(0, MAX_USER_HISTORY) : [],
    });
  }

  const allUsers = [...userMap.values(), ...anonVisitors]
    .filter((u) => !isAdminEmail(u.email) && !isAdminEmail(u.contactEmail || ""))
    .sort((a, b) => (b.lastSeenMs || 0) - (a.lastSeenMs || 0));

  let verifiedTrialActiveCount = 0;
  let verifiedMonthlyActiveCount = 0;
  let manualGrantActiveCount = 0;
  let trialExpiredChurnedCount = 0;
  let neverPaidCount = 0;
  let revokedCount = 0;
  let verifiedKvRevenueInr = 0;
  let appUsers = 0;
  let webVisitors = 0;
  let bothPlatforms = 0;
  let openedCheckoutUnpaid = 0;
  let viewedPaywallUnpaid = 0;
  let contactsCollected = 0;
  const reasonCounts = {};
  const trafficSources = {
    instagram: 0,
    facebook: 0,
    youtube: 0,
    whatsapp: 0,
    website: 0,
    other: 0,
    unknown: 0,
  };

  let blockedUsersCount = 0;
  let ghostAppVisitorCount = 0;
  let webDropoffsCount = 0;
  let realUsersCount = 0;
  let onlineUsersCount = 0;
  let onlineAppUsersCount = 0;
  let onlineWebVisitorsCount = 0;
  const modelUsageMap = new Map();

  for (const u of allUsers) {
    const emailBlock = !u.isAnonymousVisitor ? blockedMap.get(`blocked:email:${u.email}`) : null;
    const phoneDigits = normalizeIndianPhone(u.phone || "");
    const phoneBlock = phoneDigits ? blockedMap.get(`blocked:phone:${phoneDigits}`) : null;
    const visitorBlock = u.isAnonymousVisitor ? blockedMap.get(`blocked:${u.email}`) : null;
    const activeBlock = emailBlock || phoneBlock || visitorBlock || null;
    u.blocked = Boolean(activeBlock);
    u.blockReason = activeBlock?.reason || "";
    if (u.blocked) blockedUsersCount++;
    const isGhostApp = u.isAnonymousVisitor && u.platform === "APP";
    const isWebDropoff = u.isAnonymousVisitor && u.platform === "WEB" && !phoneDigits;
    if (isGhostApp) ghostAppVisitorCount++;
    else if (isWebDropoff) webDropoffsCount++;
    else realUsersCount++;

    u.isOnline = !u.blocked && u.lastSeenMs > 0 && now - u.lastSeenMs <= ONLINE_WINDOW_MS;
    u.liveStatusLabel = formatLiveStatusLabel(u, now);
    u.journeyStage = deriveJourneyStage(u);
    if (u.isOnline) {
      onlineUsersCount++;
      if (u.platform === "WEB") onlineWebVisitorsCount++;
      else onlineAppUsersCount++;
    }

    const modelKey = u.activeAiModel || (!u.isAnonymousVisitor ? "auto" : "");
    const modelLabel =
      u.activeAiModelLabel ||
      (modelKey === "auto" ? "Auto Free AI" : modelKey.includes(":") ? modelKey.split(":").slice(1).join(":") : modelKey);
    if (modelKey) {
      const mEntry = modelUsageMap.get(modelKey) || {
        modelKey,
        modelLabel: modelLabel || modelKey,
        onlineCount: 0,
        totalUsers: 0,
      };
      mEntry.totalUsers += 1;
      if (u.isOnline) mEntry.onlineCount += 1;
      if (modelLabel && (!mEntry.modelLabel || mEntry.modelLabel === modelKey)) {
        mEntry.modelLabel = modelLabel;
      }
      modelUsageMap.set(modelKey, mEntry);
    }

    u.unpaidReason = u.blocked
      ? `Blocked by Admin${u.blockReason ? `: ${u.blockReason}` : ""}`
      : deriveUnpaidReason(u, now);
    if (u.phone) contactsCollected++;
    u.canUnpause = u.status === "REVOKED" && !u.blocked;
    u.pausedRemainingDays =
      u.status === "REVOKED" && u.pausedRemainingMs > 0
        ? Math.max(1, Math.ceil(u.pausedRemainingMs / DAY_MS))
        : 0;

    if (u.isVerifiedRazorpayPayment && u.amountPaidInr > 0) {
      verifiedKvRevenueInr += u.amountPaidInr;
    }

    if (u.status === "MONTHLY_ACTIVE") {
      if (u.isVerifiedRazorpayPayment) verifiedMonthlyActiveCount++;
      else manualGrantActiveCount++;
    } else if (u.status === "TRIAL_ACTIVE") {
      if (u.isVerifiedRazorpayPayment) verifiedTrialActiveCount++;
      else manualGrantActiveCount++;
    } else if (u.status === "TRIAL_EXPIRED") trialExpiredChurnedCount++;
    else if (u.status === "REVOKED") revokedCount++;
    else neverPaidCount++;

    if (u.platform === "APP+WEB") bothPlatforms++;
    else if (u.platform === "WEB") webVisitors++;
    else appUsers++;

    if (u.status !== "MONTHLY_ACTIVE" && u.status !== "TRIAL_ACTIVE") {
      if (u.checkoutAttempts > 0) openedCheckoutUnpaid++;
      if (u.paywallViews > 0) viewedPaywallUnpaid++;
      if (u.unpaidReason) {
        reasonCounts[u.unpaidReason] = (reasonCounts[u.unpaidReason] || 0) + 1;
      }
    }

    const src = VALID_SOURCES.has(u.source) ? u.source : "unknown";
    trafficSources[src] = (trafficSources[src] || 0) + 1;
  }

  const modelUsersSummary = Array.from(modelUsageMap.values())
    .sort((a, b) => b.onlineCount - a.onlineCount || b.totalUsers - a.totalUsers)
    .slice(0, 12);

  const topUnpaidReasons = Object.fromEntries(
    Object.entries(reasonCounts)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 6)
  );

  let alerts = Array.isArray(rawAlerts) ? rawAlerts : [];

  const health = {
    kv: Boolean(env && env.SUBSCRIPTIONS),
    webhookSecret: Boolean(env && env.RAZORPAY_WEBHOOK_SECRET),
    razorpayApi: Boolean(env && env.RAZORPAY_KEY_ID && env.RAZORPAY_KEY_SECRET),
    checkedAtMs: now,
  };
  health.allHealthy = health.kv && health.webhookSecret && health.razorpayApi;

  if (health.allHealthy && rzpLive.synced && alerts.some((a) => a && a.resolved !== true)) {
    const resolved = await autoResolveAdminAlerts(
      env,
      ["backend health", "razorpay", "webhook"],
      "Auto-resolved: KV, Webhook & Razorpay API verified healthy."
    );
    if (resolved > 0) {
      const refreshed = await env.SUBSCRIPTIONS.get(ALERTS_KV_KEY, "json");
      if (Array.isArray(refreshed)) alerts = refreshed;
    }
  }
  const unresolvedAlertCount = alerts.filter((a) => a && a.resolved !== true).length;

  const realRevenueInr = rzpLive.synced ? rzpLive.capturedRevenueInr : verifiedKvRevenueInr;
  const activePaidTotal = verifiedMonthlyActiveCount + verifiedTrialActiveCount;

  return jsonResponse(
    {
      ok: true,
      generatedAtMs: now,
      stats: {
        totalUsers: allUsers.length,
        activePaidTotal,
        trialActiveCount: verifiedTrialActiveCount,
        trialExpiredChurnedCount,
        monthlyPaidCount: verifiedMonthlyActiveCount,
        manualGrantActiveCount,
        neverPaidCount,
        revokedCount,
        estimatedRevenueInr: realRevenueInr,
        realRevenueInr,
      },
      razorpaySummary: {
        synced: rzpLive.synced,
        syncError: rzpLive.error || "",
        capturedCount: rzpLive.capturedCount,
        capturedTrialCount: rzpLive.capturedTrialCount,
        capturedMonthlyCount: rzpLive.capturedMonthlyCount,
        refundedCount: rzpLive.refundedCount,
        capturedRevenueInr: rzpLive.capturedRevenueInr,
        checkedAtMs: now,
      },
      razorpayPayments: rzpLive.payments.slice(0, 100),
      funnelStats: {
        appUsers,
        webVisitors,
        bothPlatforms,
        openedCheckoutUnpaid,
        viewedPaywallUnpaid,
        pausedUsers: revokedCount,
        blockedUsers: blockedUsersCount,
        ghostAppVisitors: ghostAppVisitorCount,
        webDropoffs: webDropoffsCount,
        realUsersCount,
        onlineUsers: onlineUsersCount,
        onlineAppUsers: onlineAppUsersCount,
        onlineWebVisitors: onlineWebVisitorsCount,
        contactsCollected,
        modelUsersSummary,
        topUnpaidReasons,
      },
      trafficSources,
      health,
      unresolvedAlertCount,
      alerts: alerts.slice(0, MAX_ALERTS),
      webMetrics: normalizeWebMetrics(rawWebMetrics),
      activityFeed: (Array.isArray(rawFeed) ? rawFeed : [])
        .filter((e) => e && !isAdminEmail(e.actorId))
        .slice(0, MAX_ACTIVITY_FEED),
      users: allUsers.slice(0, MAX_USERS_RETURNED).map((u) => ({
        email: u.email,
        displayName: u.displayName,
        source: u.source,
        appVersion: u.appVersion,
        status: u.status,
        plan: u.plan,
        expiresAtMs: u.expiresAtMs,
        firstSeenMs: u.firstSeenMs,
        lastSeenMs: u.lastSeenMs,
        paymentId: u.paymentId,
        subSource: u.subSource,
        originalPaymentSource: u.originalPaymentSource,
        amountPaidInr: u.amountPaidInr,
        isVerifiedRazorpayPayment: u.isVerifiedRazorpayPayment,
        isManualGrant: u.isManualGrant,
        verificationLabel: u.verificationLabel,
        platform: u.platform,
        lastScreen: u.lastScreen,
        lastAction: u.lastAction,
        unpaidReason: u.unpaidReason,
        unpaidFeedback: u.unpaidFeedback,
        phone: u.phone || "",
        phoneCapturedAtMs: Number(u.phoneCapturedAtMs || 0),
        city: u.city || "",
        contactEmail: u.contactEmail || "",
        checkoutAttempts: u.checkoutAttempts,
        paywallViews: u.paywallViews,
        isAnonymousVisitor: u.isAnonymousVisitor,
        canUnpause: u.canUnpause,
        pausedRemainingDays: u.pausedRemainingDays,
        blocked: Boolean(u.blocked),
        blockReason: u.blockReason || "",
        isOnline: Boolean(u.isOnline),
        liveStatusLabel: u.liveStatusLabel || "OFFLINE",
        journeyStage: u.journeyStage || "",
        activeAiModel: u.activeAiModel || "",
        activeAiModelLabel: u.activeAiModelLabel || "",
        history: Array.isArray(u.history) ? u.history.slice(0, MAX_USER_HISTORY) : [],
      })),
    },
    200
  );
}

async function handleAdminManageUser(
  request,
  env,
  jsonResponse,
  readBodyLimited,
  saveSubscriptionRecord,
  revokeLinkedKeys
) {
  const raw = await readBodyLimited(request, MAX_BODY_BYTES);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const rawIdentifier = typeof body?.identifier === "string" ? body.identifier.trim() : "";
  const action = String(body?.action || "").trim().toLowerCase();
  const now = Date.now();

  if (action === "cleanup_app_visitors") {
    const visitorKeys = await listAllKeys(env.SUBSCRIPTIONS, "visitor:", 500);
    let deletedCount = 0;
    for (const k of visitorKeys) {
      const id = k.name.slice("visitor:".length);
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      const platforms = Array.isArray(data?.platforms) ? data.platforms : [];
      const isAppGhost =
        id.startsWith("app_") ||
        (data?.lastPlatform === "APP" && !platforms.includes("WEB"));
      if (isAppGhost && typeof env.SUBSCRIPTIONS.delete === "function") {
        await env.SUBSCRIPTIONS.delete(k.name);
        deletedCount += 1;
      }
    }
    return jsonResponse({ ok: true, action, deletedCount }, 200);
  }

  if (action === "cleanup_web_dropoffs") {
    const visitorKeys = await listAllKeys(env.SUBSCRIPTIONS, "visitor:", 500);
    let deletedCount = 0;
    for (const k of visitorKeys) {
      const id = k.name.slice("visitor:".length);
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      const platforms = Array.isArray(data?.platforms) ? data.platforms : [];
      const hasValidPhone = Boolean(normalizeIndianPhone(data?.phone || ""));
      const isWebOnly =
        !id.startsWith("app_") &&
        (data?.lastPlatform === "WEB" || platforms.includes("WEB")) &&
        !platforms.includes("APP");
      if (isWebOnly && !hasValidPhone && typeof env.SUBSCRIPTIONS.delete === "function") {
        await env.SUBSCRIPTIONS.delete(k.name);
        deletedCount += 1;
      }
    }
    return jsonResponse({ ok: true, action, deletedCount }, 200);
  }

  if (action === "clear_activity_feed") {
    if (typeof env.SUBSCRIPTIONS.delete === "function") {
      await env.SUBSCRIPTIONS.delete(ACTIVITY_FEED_KV_KEY);
    } else {
      await env.SUBSCRIPTIONS.put(ACTIVITY_FEED_KV_KEY, "[]");
    }
    return jsonResponse({ ok: true, action, cleared: true }, 200);
  }

  if (action === "reset_web_metrics") {
    if (typeof env.SUBSCRIPTIONS.delete === "function") {
      await env.SUBSCRIPTIONS.delete(WEB_METRICS_KV_KEY);
    } else {
      await env.SUBSCRIPTIONS.put(WEB_METRICS_KV_KEY, "{}");
    }
    return jsonResponse({ ok: true, action, reset: true }, 200);
  }

  const isVisitorIdentifier =
    rawIdentifier.startsWith("visitor:") && VISITOR_ID_RE.test(rawIdentifier.slice("visitor:".length));
  const visitorId = isVisitorIdentifier ? rawIdentifier.slice("visitor:".length) : "";
  const email = isVisitorIdentifier ? null : normalizeEmail(rawIdentifier);

  if (!email && !isVisitorIdentifier) {
    return jsonResponse({ ok: false, error: "Enter a valid Gmail address or visitor ID." }, 400);
  }
  if (email && isAdminEmail(email) && (action === "delete" || action === "block" || action === "revoke")) {
    return jsonResponse({ ok: false, error: "Cannot block or delete the Admin account." }, 403);
  }

  if (action === "delete") {
    if (isVisitorIdentifier) {
      if (typeof env.SUBSCRIPTIONS.delete === "function") {
        await env.SUBSCRIPTIONS.delete(`visitor:${visitorId}`);
      }
      return jsonResponse({ ok: true, action, identifier: rawIdentifier }, 200);
    }
    if (typeof env.SUBSCRIPTIONS.delete === "function") {
      await env.SUBSCRIPTIONS.delete(`user:${email}`);
      await env.SUBSCRIPTIONS.delete(`email:${email}`);
    }
    return jsonResponse({ ok: true, action, email }, 200);
  }

  if (action === "block") {
    const reason = cleanString(body?.reason, 160) || "Blocked by administrator for security/policy violation.";
    if (isVisitorIdentifier) {
      const existingVisitor = (await env.SUBSCRIPTIONS.get(`visitor:${visitorId}`, "json")) || null;
      await env.SUBSCRIPTIONS.put(
        `blocked:visitor:${visitorId}`,
        JSON.stringify({ blocked: true, reason, blockedAtMs: now, target: rawIdentifier }),
        { expirationTtl: USER_TTL_SECONDS }
      );
      const vPhone = normalizeIndianPhone(existingVisitor?.phone || "");
      if (vPhone) {
        await env.SUBSCRIPTIONS.put(
          `blocked:phone:${vPhone}`,
          JSON.stringify({ blocked: true, reason, blockedAtMs: now, target: vPhone }),
          { expirationTtl: USER_TTL_SECONDS }
        );
      }
      return jsonResponse({ ok: true, action, identifier: rawIdentifier }, 200);
    }
    const existingUser = (await env.SUBSCRIPTIONS.get(`user:${email}`, "json")) || null;
    await env.SUBSCRIPTIONS.put(
      `blocked:email:${email}`,
      JSON.stringify({ blocked: true, reason, blockedAtMs: now, target: email }),
      { expirationTtl: USER_TTL_SECONDS }
    );
    const uPhone = normalizeIndianPhone(existingUser?.phone || "");
    if (uPhone) {
      await env.SUBSCRIPTIONS.put(
        `blocked:phone:${uPhone}`,
        JSON.stringify({ blocked: true, reason, blockedAtMs: now, target: uPhone }),
        { expirationTtl: USER_TTL_SECONDS }
      );
    }
    await revokeLinkedKeys(
      env.SUBSCRIPTIONS,
      `email:${email}`,
      "admin_blocked",
      reason
    );
    return jsonResponse({ ok: true, action, email }, 200);
  }

  if (action === "unblock") {
    if (isVisitorIdentifier) {
      const existingVisitor = (await env.SUBSCRIPTIONS.get(`visitor:${visitorId}`, "json")) || null;
      if (typeof env.SUBSCRIPTIONS.delete === "function") {
        await env.SUBSCRIPTIONS.delete(`blocked:visitor:${visitorId}`);
        const vPhone = normalizeIndianPhone(existingVisitor?.phone || "");
        if (vPhone) await env.SUBSCRIPTIONS.delete(`blocked:phone:${vPhone}`);
      }
      return jsonResponse({ ok: true, action, identifier: rawIdentifier }, 200);
    }
    const existingUser = (await env.SUBSCRIPTIONS.get(`user:${email}`, "json")) || null;
    if (typeof env.SUBSCRIPTIONS.delete === "function") {
      await env.SUBSCRIPTIONS.delete(`blocked:email:${email}`);
      const uPhone = normalizeIndianPhone(existingUser?.phone || "");
      if (uPhone) await env.SUBSCRIPTIONS.delete(`blocked:phone:${uPhone}`);
    }
    return jsonResponse({ ok: true, action, email }, 200);
  }

  if (!email) {
    return jsonResponse({ ok: false, error: "This action requires a signed-in Gmail user." }, 400);
  }

  const primaryKey = `email:${email}`;

  const customDaysRaw = Number(body?.days);
  const hasCustomDays = Number.isFinite(customDaysRaw) && customDaysRaw >= 1 && customDaysRaw <= 365;
  const customDays = hasCustomDays ? Math.round(customDaysRaw) : 0;
  const requestedPlanType = String(body?.planType || "").trim().toLowerCase();

  if (action === "grant_trial" || action === "grant_monthly") {
    const isMonthly = action === "grant_monthly";
    const durationMs = hasCustomDays
      ? customDays * DAY_MS
      : isMonthly
        ? MONTHLY_DURATION_MS
        : TRIAL_DURATION_MS;
    const expiresAtMs = now + durationMs;
    const plan = isMonthly ? "Prof. NEET Pro" : "Prof. NEET Pro (Trial)";
    const grantSource = isMonthly ? "admin_grant_monthly" : "admin_grant_trial";
    await saveSubscriptionRecord(
      env.SUBSCRIPTIONS,
      [primaryKey],
      {
        active: true,
        autoRenew: false,
        plan,
        expiresAtMs,
        paymentId: "",
        amountPaise: 0,
        originalPaymentSource: grantSource,
        pausedRemainingMs: 0,
        pausedPrevExpiresAtMs: 0,
        pausedPrevPlan: "",
        pausedAtMs: 0,
        updatedAtMs: now,
        source: grantSource,
        linkedKeys: [primaryKey],
      },
      false
    );
    return jsonResponse(
      { ok: true, action, email, plan, expiresAtMs, grantedDays: Math.round(durationMs / DAY_MS) },
      200
    );
  }

  if (action === "revoke") {
    await revokeLinkedKeys(
      env.SUBSCRIPTIONS,
      primaryKey,
      "admin_revoke",
      "Access paused by administrator. Contact Support (+91 88189 07515)."
    );
    return jsonResponse({ ok: true, action, email }, 200);
  }

  if (action === "unpause" || action === "resume") {
    const existing = await env.SUBSCRIPTIONS.get(primaryKey, "json");
    if (!existing && !hasCustomDays) {
      return jsonResponse(
        { ok: false, error: "No paused plan found for this user. Select Trial or Monthly days to activate." },
        404
      );
    }

    const pausedRemainingMs = Number(existing?.pausedRemainingMs || 0);
    const pausedPrevExpiresAtMs = Number(existing?.pausedPrevExpiresAtMs || 0);
    let restoredExpiresAtMs = 0;

    if (hasCustomDays) {
      restoredExpiresAtMs = now + customDays * DAY_MS;
    } else if (pausedRemainingMs > 0) {
      restoredExpiresAtMs = now + pausedRemainingMs;
    } else if (pausedPrevExpiresAtMs > now) {
      restoredExpiresAtMs = pausedPrevExpiresAtMs;
    } else {
      return jsonResponse(
        {
          ok: false,
          error: "No remaining days left on paused plan — select 10d Trial, 30d Monthly, or custom days.",
        },
        400
      );
    }

    const restoredPlan =
      requestedPlanType === "monthly"
        ? "Prof. NEET Pro"
        : requestedPlanType === "trial"
          ? "Prof. NEET Pro (Trial)"
          : existing?.pausedPrevPlan || existing?.plan || "Prof. NEET Pro (Trial)";

    const keys =
      Array.isArray(existing?.linkedKeys) && existing.linkedKeys.length > 0
        ? existing.linkedKeys
        : [primaryKey];

    const preservedOrigin =
      existing?.originalPaymentSource ||
      (isRealPaymentSource(existing?.source) ? existing.source : "") ||
      (existing ? existing.source : "admin_unpause");

    await saveSubscriptionRecord(
      env.SUBSCRIPTIONS,
      keys,
      {
        ...(existing || {}),
        active: true,
        plan: restoredPlan,
        expiresAtMs: restoredExpiresAtMs,
        originalPaymentSource: preservedOrigin,
        pausedRemainingMs: 0,
        pausedPrevExpiresAtMs: 0,
        pausedPrevPlan: "",
        pausedAtMs: 0,
        message: "",
        updatedAtMs: now,
        source: isRealPaymentSource(preservedOrigin) ? preservedOrigin : "admin_unpause",
        lastAdminAction: "admin_unpause",
        linkedKeys: keys,
      },
      false
    );

    const restoredDays = Math.max(1, Math.ceil((restoredExpiresAtMs - now) / DAY_MS));
    return jsonResponse(
      {
        ok: true,
        action: "unpause",
        email,
        plan: restoredPlan,
        expiresAtMs: restoredExpiresAtMs,
        restoredDays,
      },
      200
    );
  }

  return jsonResponse({ ok: false, error: "Invalid action" }, 400);
}

async function handleResolveAlerts(request, env, jsonResponse, readBodyLimited) {
  const raw = await readBodyLimited(request, MAX_BODY_BYTES);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const existingList = (await env.SUBSCRIPTIONS.get(ALERTS_KV_KEY, "json")) || [];
  const alerts = Array.isArray(existingList) ? existingList : [];
  const resolveAll = body?.resolveAll === true;
  const clearResolved = body?.clearResolved === true;
  const alertId = String(body?.alertId || "").trim();

  let updated;
  if (clearResolved) {
    updated = alerts.filter((a) => a && a.resolved !== true);
  } else if (resolveAll) {
    updated = alerts.map((a) => ({ ...a, resolved: true }));
  } else if (alertId) {
    updated = alerts.map((a) => (a && a.id === alertId ? { ...a, resolved: true } : a));
  } else {
    return jsonResponse({ ok: false, error: "Specify alertId, resolveAll, or clearResolved" }, 400);
  }

  await env.SUBSCRIPTIONS.put(ALERTS_KV_KEY, JSON.stringify(updated), {
    expirationTtl: USER_TTL_SECONDS,
  });

  const unresolvedAlertCount = updated.filter((a) => a && a.resolved !== true).length;
  return jsonResponse({ ok: true, unresolvedAlertCount, alerts: updated }, 200);
}

async function listAllKeys(kv, prefix, cap = 500) {
  const out = [];
  let cursor = undefined;
  while (out.length < cap) {
    const res = await kv.list({ prefix, limit: Math.min(100, cap - out.length), cursor });
    if (Array.isArray(res.keys)) out.push(...res.keys);
    if (res.list_complete || !res.cursor) break;
    cursor = res.cursor;
  }
  return out;
}

export async function verifyFirebaseUser(request) {
  const header = request.headers.get("Authorization") || "";
  if (!header.startsWith("Bearer ")) {
    return { ok: false, status: 401, error: "Missing auth token" };
  }
  const token = header.slice(7).trim();
  const parts = token.split(".");
  if (parts.length !== 3) {
    return { ok: false, status: 401, error: "Malformed JWT" };
  }

  let jwtHeader;
  let jwtPayload;
  try {
    jwtHeader = JSON.parse(decodeBase64UrlToString(parts[0]));
    jwtPayload = JSON.parse(decodeBase64UrlToString(parts[1]));
  } catch {
    return { ok: false, status: 401, error: "Invalid JWT encoding" };
  }

  if (jwtHeader?.alg !== "RS256" || typeof jwtHeader?.kid !== "string") {
    return { ok: false, status: 401, error: "Unsupported JWT algorithm" };
  }

  const nowSec = Math.floor(Date.now() / 1000);
  const expectedIss = `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`;
  if (jwtPayload?.iss !== expectedIss || jwtPayload?.aud !== FIREBASE_PROJECT_ID) {
    return { ok: false, status: 401, error: "Invalid JWT issuer/audience" };
  }
  if (!Number.isFinite(jwtPayload?.exp) || jwtPayload.exp <= nowSec) {
    return { ok: false, status: 401, error: "Auth token expired" };
  }

  const jwk = await getGoogleJwk(jwtHeader.kid);
  if (!jwk) {
    return { ok: false, status: 401, error: "Signing key not found" };
  }

  const key = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const signedData = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const sigBytes = decodeBase64UrlToBytes(parts[2]);
  const valid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, sigBytes, signedData);
  if (!valid) {
    return { ok: false, status: 401, error: "Invalid token signature" };
  }

  const email = normalizeEmail(jwtPayload?.email);
  if (!email || jwtPayload?.email_verified !== true) {
    return { ok: false, status: 403, error: "Verified email account required" };
  }

  return {
    ok: true,
    uid: String(jwtPayload?.user_id || jwtPayload?.sub || ""),
    email,
    phoneNumber: typeof jwtPayload?.phone_number === "string" ? jwtPayload.phone_number : "",
  };
}

export async function verifyFirebaseAdmin(request) {
  const userResult = await verifyFirebaseUser(request);
  if (!userResult.ok) return userResult;
  if (userResult.email !== ADMIN_EMAIL) {
    return { ok: false, status: 403, error: "Admin access restricted" };
  }
  return { ok: true, email: userResult.email };
}

export async function isUserBlocked(env, { email = "", phone = "", visitorId = "" } = {}) {
  if (!env || !env.SUBSCRIPTIONS) return { blocked: false, reason: "" };
  const cleanEmail = normalizeEmail(email);
  if (cleanEmail && isAdminEmail(cleanEmail)) return { blocked: false, reason: "" };

  const checks = [];
  if (cleanEmail) checks.push(`blocked:email:${cleanEmail}`);
  const cleanPhone = normalizeIndianPhone(String(phone || ""));
  if (cleanPhone) checks.push(`blocked:phone:${cleanPhone}`);
  const cleanVisitor = String(visitorId || "").trim().replace(/^visitor:/, "");
  if (cleanVisitor && VISITOR_ID_RE.test(cleanVisitor)) {
    checks.push(`blocked:visitor:${cleanVisitor}`);
  }

  for (const k of checks) {
    const entry = await env.SUBSCRIPTIONS.get(k, "json");
    if (entry && entry.blocked !== false) {
      return {
        blocked: true,
        reason: String(entry.reason || "Your account has been blocked by the administrator."),
      };
    }
  }
  return { blocked: false, reason: "" };
}

async function getGoogleJwk(kid) {
  const now = Date.now();
  if (!cachedJwks || now >= cachedJwksExpiresAtMs) {
    const res = await fetch(GOOGLE_JWK_URL);
    if (!res.ok) return null;
    const data = await res.json();
    if (!Array.isArray(data?.keys)) return null;
    cachedJwks = data.keys;
    cachedJwksExpiresAtMs = now + 60 * 60 * 1000;
  }
  return cachedJwks.find((k) => k && k.kid === kid) || null;
}

function suggestFix(feature, message) {
  const lower = `${feature} ${message}`.toLowerCase();
  if (lower.includes("app check") || lower.includes("attestation") || lower.includes("security verification")) {
    return "Firebase Console → App Check → Apps → Fraud Defense → App risk (0.1) aur APIs tab check karein.";
  }
  if (lower.includes("payment") || lower.includes("razorpay") || lower.includes("webhook")) {
    return "Razorpay Live Mode → Webhooks aur Cloudflare Worker /health check karein.";
  }
  if (lower.includes("crash")) {
    return "App crash hua hai — APK version check karke error message yahan se AI Studio me paste karein.";
  }
  if (lower.includes("firebaseapp") || lower.includes("google-services")) {
    return "GitHub Secrets me GOOGLE_SERVICES_JSON check karke latest APK rebuild karein.";
  }
  if (lower.includes("quota") || lower.includes("429") || lower.includes("limit")) {
    return "Firebase AI Logic quota limit check karein (Spark/Blaze usage).";
  }
  if (lower.includes("multi-ai") || lower.includes("groq") || lower.includes("openrouter")) {
    return "Admin → AI tab kholen: Groq/OpenRouter free keys aur cooldown status check karein; tab tak Firebase Gemini free tier backup active hai.";
  }
  return "Error detail aur APK version check karke affected feature test karein.";
}

function isAdminEmail(raw) {
  return normalizeEmail(raw) === ADMIN_EMAIL;
}

function normalizeEmail(raw) {
  if (typeof raw !== "string") return null;
  const cleaned = raw.trim().toLowerCase();
  if (cleaned.length > 120 || !EMAIL_RE.test(cleaned)) return null;
  return cleaned;
}

function cleanString(raw, maxLen) {
  if (typeof raw !== "string") return "";
  return raw.replace(/[\r\n\t]+/g, " ").trim().slice(0, maxLen);
}

function normalizeIndianPhone(raw) {
  if (typeof raw !== "string") return "";
  const digits = raw.replace(/[\s\-()]/g, "").replace(/^\+?91/, "").replace(/^0/, "");
  if (!/^[6-9]\d{9}$/.test(digits)) return "";
  return digits;
}

function decodeBase64UrlToBytes(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/");
  const padLen = (4 - (padded.length % 4)) % 4;
  const binary = atob(padded + "=".repeat(padLen));
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function decodeBase64UrlToString(str) {
  return new TextDecoder().decode(decodeBase64UrlToBytes(str));
}

function mergePlatforms(existingPlatforms, nextPlatform) {
  const set = new Set(Array.isArray(existingPlatforms) ? existingPlatforms : []);
  if (nextPlatform === "APP" || nextPlatform === "WEB") set.add(nextPlatform);
  return [...set];
}

function normalizePlatformArray(existingPlatforms, fallback) {
  const arr = mergePlatforms(existingPlatforms, fallback);
  return arr.length > 0 ? arr : ["APP"];
}

function formatPlatformBadge(platforms) {
  const hasApp = platforms.includes("APP");
  const hasWeb = platforms.includes("WEB");
  if (hasApp && hasWeb) return "APP+WEB";
  if (hasWeb) return "WEB";
  return "APP";
}

function formatLiveStatusLabel(u, now) {
  if (u.blocked) return "BLOCKED";
  if (u.status === "REVOKED") return "PAUSED";
  const last = Number(u.lastSeenMs || 0);
  if (last <= 0) return "OFFLINE";
  const diffMs = Math.max(0, now - last);
  if (diffMs <= ONLINE_WINDOW_MS) return "ONLINE NOW";
  const diffMin = Math.max(1, Math.floor(diffMs / 60000));
  if (diffMin < 60) return `LEFT ${diffMin}m AGO`;
  const diffHr = Math.floor(diffMin / 60);
  if (diffHr < 24) return `LEFT ${diffHr}h AGO`;
  return `LEFT ${Math.floor(diffHr / 24)}d AGO`;
}

function deriveJourneyStage(u) {
  if (u.blocked) return "BLOCKED";
  if (u.status === "REVOKED") return "PAUSED";
  if (u.status === "MONTHLY_ACTIVE") return "MONTHLY_PAID";
  if (u.status === "TRIAL_ACTIVE") return "TRIAL_ACTIVE";
  if (u.status === "TRIAL_EXPIRED") return "TRIAL_EXPIRED";
  if (!u.isAnonymousVisitor) return "SIGNED_IN_UNPAID";
  if (normalizeIndianPhone(u.phone || "")) return "FORM_SUBMITTED";
  return "FORM_DROPOFF";
}

function deriveUnpaidReason(u, now) {
  if (u.status === "MONTHLY_ACTIVE" || u.status === "TRIAL_ACTIVE") return "";
  if (u.unpaidFeedback) return u.unpaidFeedback;
  if (u.status === "REVOKED") {
    return u.subSource === "refund.processed"
      ? "Payment refunded"
      : "Access paused by Admin";
  }
  if (u.status === "TRIAL_EXPIRED") return "Trial expired — recharge due";
  if (u.checkoutAttempts > 0) return "Checkout opened, payment not completed";
  if (u.isAnonymousVisitor) {
    if (u.platform === "APP") return "Using app without sign-in";
    const hasPhone = Boolean(normalizeIndianPhone(u.phone || ""));
    if (hasPhone) return "Form submitted — not signed in / paid yet";
    const act = String(u.lastAction || "").toLowerCase();
    const scr = String(u.lastScreen || "").toLowerCase();
    if (act.includes("download apk")) return "Old cached site / bypassed form";
    if (u.paywallViews > 0 || scr.includes("pricing")) return "Background pricing hit (left before form)";
    return "Left before filling contact form";
  }
  if (u.paywallViews > 0) return "Viewed paywall / pricing";
  if (u.expiresAtMs > 0 && u.expiresAtMs <= now) return "Trial expired — recharge due";
  return "Exploring app";
}

function isRealPaymentSource(source) {
  const s = String(source || "").toLowerCase();
  return (
    s === "payment.captured" ||
    s === "subscription.activated" ||
    s === "subscription.charged" ||
    s === "razorpay_api_payment" ||
    s === "razorpay_api_subscription"
  );
}

async function fetchRazorpayPayments(env) {
  const empty = {
    synced: false,
    error: "",
    capturedCount: 0,
    capturedTrialCount: 0,
    capturedMonthlyCount: 0,
    refundedCount: 0,
    capturedRevenueInr: 0,
    payments: [],
  };
  if (!env || !env.RAZORPAY_KEY_ID || !env.RAZORPAY_KEY_SECRET) {
    return { ...empty, error: "Razorpay API keys missing" };
  }

  try {
    const auth = btoa(`${env.RAZORPAY_KEY_ID}:${env.RAZORPAY_KEY_SECRET}`);
    const res = await fetch("https://api.razorpay.com/v1/payments?count=100", {
      method: "GET",
      headers: {
        Authorization: `Basic ${auth}`,
        Accept: "application/json",
      },
    });
    if (!res.ok) {
      return { ...empty, error: `Razorpay API HTTP ${res.status}` };
    }
    const data = await res.json();
    const items = Array.isArray(data?.items) ? data.items : [];

    let capturedCount = 0;
    let capturedTrialCount = 0;
    let capturedMonthlyCount = 0;
    let refundedCount = 0;
    let capturedRevenueInr = 0;
    const payments = [];

    for (const p of items) {
      if (!p || p.status !== "captured" || p.currency !== "INR") continue;
      const amountPaise = Number(p.amount || 0);
      const refundedPaise = Number(p.amount_refunded || 0);
      if (!Number.isFinite(amountPaise) || amountPaise < 1000) continue;

      const amountInr = Math.round(amountPaise / 100);
      const refundedInr = Math.round(refundedPaise / 100);
      const isRefunded = refundedPaise >= amountPaise;
      const netAmountInr = Math.max(0, amountInr - refundedInr);
      const isMonthly = amountPaise >= 10000;

      if (isRefunded) {
        refundedCount++;
      } else {
        capturedCount++;
        capturedRevenueInr += netAmountInr;
        if (isMonthly) capturedMonthlyCount++;
        else capturedTrialCount++;
      }

      payments.push({
        paymentId: String(p.id || ""),
        amountInr,
        netAmountInr,
        refundedInr,
        isRefunded,
        planLabel: isMonthly ? "₹100 Monthly" : "₹10 Trial",
        status: isRefunded ? "refunded" : "captured",
        method: String(p.method || ""),
        email: normalizeEmail(p.email || p?.notes?.email) || "",
        phone: normalizeIndianPhone(p.contact || p?.notes?.phone) || "",
        createdAtMs: Number(p.created_at || 0) * 1000,
        matchedUserEmail: "",
        matchedUserName: "",
      });
    }

    payments.sort((a, b) => (b.createdAtMs || 0) - (a.createdAtMs || 0));

    return {
      synced: true,
      error: "",
      capturedCount,
      capturedTrialCount,
      capturedMonthlyCount,
      refundedCount,
      capturedRevenueInr,
      payments,
    };
  } catch (err) {
    return {
      ...empty,
      error: err?.message ? String(err.message).slice(0, 80) : "Razorpay API unreachable",
    };
  }
}

function mergeUserHistory(existingHistory, entry) {
  const arr = Array.isArray(existingHistory) ? existingHistory.slice(0, MAX_USER_HISTORY) : [];
  if (!entry || (!entry.screen && !entry.action)) return arr;
  const lower = `${entry.screen || ""} ${entry.action || ""}`.toLowerCase();
  if (lower.includes("online on website") || lower.includes("live presence") || lower.includes("app active")) {
    return arr;
  }
  const cleanEntry = {
    tsMs: Number(entry.tsMs || Date.now()),
    platform: entry.platform === "WEB" ? "WEB" : "APP",
    screen: cleanString(entry.screen, 50),
    action: cleanString(entry.action, 80),
    detail: cleanString(entry.detail, 90),
  };
  const top = arr[0];
  if (top && top.screen === cleanEntry.screen && top.action === cleanEntry.action && cleanEntry.tsMs - Number(top.tsMs || 0) < 60000) {
    return arr;
  }
  return [cleanEntry, ...arr].slice(0, MAX_USER_HISTORY);
}

function deriveEventCategory(platform, screen, action, activeAiModelLabel, hasPhone) {
  const lower = `${screen || ""} ${action || ""}`.toLowerCase();
  if (hasPhone || lower.includes("contact gate") || lower.includes("submitted required")) return "LEAD";
  if (lower.includes("payment") || lower.includes("checkout") || lower.includes("razorpay") || lower.includes("paywall") || lower.includes("trial")) return "PAYMENT";
  if (lower.includes("model") || lower.includes("ai ") || lower.includes("doubt") || lower.includes("mentor") || activeAiModelLabel) return "AI_MODEL";
  if (platform === "WEB") return "WEBSITE";
  return "APP";
}

function normalizeWebMetrics(raw) {
  const m = raw && typeof raw === "object" ? raw : {};
  return {
    pageOpens: Number(m.pageOpens || 0),
    formSubmissions: Number(m.formSubmissions || 0),
    pricingViews: Number(m.pricingViews || 0),
    downloadClicks: Number(m.downloadClicks || 0),
    whatsappClicks: Number(m.whatsappClicks || 0),
    callClicks: Number(m.callClicks || 0),
    guideStarts: Number(m.guideStarts || 0),
    guideCompletes: Number(m.guideCompletes || 0),
    feedbackClicks: Number(m.feedbackClicks || 0),
    updatedAtMs: Number(m.updatedAtMs || 0),
  };
}

async function updateWebMetrics(env, lowerEvent, hasPhone) {
  try {
    const existing = normalizeWebMetrics(await env.SUBSCRIPTIONS.get(WEB_METRICS_KV_KEY, "json"));
    let changed = false;
    if (lowerEvent.includes("opened website")) {
      existing.pageOpens += 1;
      changed = true;
    } else if (hasPhone && (lowerEvent.includes("contact gate") || lowerEvent.includes("submitted required"))) {
      existing.formSubmissions += 1;
      changed = true;
    } else if (lowerEvent.includes("viewed ₹10 trial pricing") || lowerEvent.includes("pricing")) {
      if (lowerEvent.includes("feedback")) existing.feedbackClicks += 1;
      else existing.pricingViews += 1;
      changed = true;
    } else if (lowerEvent.includes("download apk")) {
      existing.downloadClicks += 1;
      changed = true;
    } else if (lowerEvent.includes("whatsapp support")) {
      existing.whatsappClicks += 1;
      changed = true;
    } else if (lowerEvent.includes("call support")) {
      existing.callClicks += 1;
      changed = true;
    } else if (lowerEvent.includes("started step guide")) {
      existing.guideStarts += 1;
      changed = true;
    } else if (lowerEvent.includes("completed step guide")) {
      existing.guideCompletes += 1;
      changed = true;
    }
    if (changed) {
      existing.updatedAtMs = Date.now();
      await env.SUBSCRIPTIONS.put(WEB_METRICS_KV_KEY, JSON.stringify(existing), {
        expirationTtl: USER_TTL_SECONDS,
      });
    }
  } catch {
    // non-fatal metric write
  }
}

async function appendAdminActivityEvent(env, evt) {
  if (!evt || isAdminEmail(evt.actorId)) return;
  try {
    const existing = (await env.SUBSCRIPTIONS.get(ACTIVITY_FEED_KV_KEY, "json")) || [];
    const list = Array.isArray(existing) ? existing : [];
    const entry = {
      id: `evt_${evt.tsMs || Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
      tsMs: Number(evt.tsMs || Date.now()),
      platform: evt.platform === "WEB" ? "WEB" : "APP",
      category: cleanString(evt.category, 20) || "APP",
      actorName: cleanString(evt.actorName, 60) || "Visitor",
      actorId: cleanString(evt.actorId, 120),
      screen: cleanString(evt.screen, 50),
      action: cleanString(evt.action, 90),
      detail: cleanString(evt.detail, 140),
      source: VALID_SOURCES.has(evt.source) ? evt.source : "unknown",
      appVersion: cleanString(evt.appVersion, 24),
    };
    const next = [entry, ...list].slice(0, MAX_ACTIVITY_FEED);
    await env.SUBSCRIPTIONS.put(ACTIVITY_FEED_KV_KEY, JSON.stringify(next), {
      expirationTtl: VISITOR_TTL_SECONDS,
    });
  } catch {
    // non-fatal feed write
  }
}

export { handleAdminSummary, handleAdminManageUser, deriveUnpaidReason, fetchRazorpayPayments };
