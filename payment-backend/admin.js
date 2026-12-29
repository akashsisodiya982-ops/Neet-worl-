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
const MAX_ALERTS = 40;
const MAX_USERS_RETURNED = 200;
const MAX_BODY_BYTES = 16384;
const USER_TTL_SECONDS = 400 * 24 * 60 * 60;
const VISITOR_TTL_SECONDS = 30 * 24 * 60 * 60;
const MAX_VISITORS_LISTED = 80;
const TRIAL_DURATION_MS = 10 * 24 * 60 * 60 * 1000;
const MONTHLY_DURATION_MS = 31 * 24 * 60 * 60 * 1000;
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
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

  if (request.method === "POST" && path === "/telemetry/issue") {
    return handleReportIssue(request, env, ctx, jsonResponse, readBodyLimited);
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

  const rawSource = String(body?.source || "").trim().toLowerCase();
  const source = VALID_SOURCES.has(rawSource) ? rawSource : "";
  const displayName = cleanString(body?.displayName, 80);
  const appVersion = cleanString(body?.appVersion, 24);
  const deviceModel = cleanString(body?.deviceModel, 60);
  const now = Date.now();

  const key = `user:${email}`;
  const existing = (await env.SUBSCRIPTIONS.get(key, "json")) || null;
  const firstSeenMs =
    existing && Number.isFinite(existing.firstSeenMs) ? existing.firstSeenMs : now;
  const finalSource =
    existing && existing.source && existing.source !== "unknown"
      ? existing.source
      : source || existing?.source || "unknown";

  const record = {
    ...(existing || {}),
    email,
    displayName: displayName || existing?.displayName || "",
    source: finalSource,
    appVersion: appVersion || existing?.appVersion || "",
    deviceModel: deviceModel || existing?.deviceModel || "",
    platforms: mergePlatforms(existing?.platforms, "APP"),
    lastPlatform: "APP",
    firstSeenMs,
    lastSeenMs: now,
  };

  await env.SUBSCRIPTIONS.put(key, JSON.stringify(record), {
    expirationTtl: USER_TTL_SECONDS,
  });

  return jsonResponse({ ok: true, source: finalSource }, 200);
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
  if (!email && !visitorId) {
    return jsonResponse({ ok: false, error: "Missing email or visitorId" }, 400);
  }

  const platform = String(body?.platform || "APP").toUpperCase() === "WEB" ? "WEB" : "APP";
  const screen = cleanString(body?.screen, 60);
  const action = cleanString(body?.action, 100);
  const unpaidReason = cleanString(body?.unpaidReason, 80);
  const rawSource = String(body?.source || "").trim().toLowerCase();
  const source = VALID_SOURCES.has(rawSource) ? rawSource : platform === "WEB" ? "website" : "";
  const appVersion = cleanString(body?.appVersion, 24);
  const now = Date.now();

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

  const key = email ? `user:${email}` : `visitor:${visitorId}`;
  const existing = (await env.SUBSCRIPTIONS.get(key, "json")) || null;
  const firstSeenMs =
    existing && Number.isFinite(existing.firstSeenMs) ? existing.firstSeenMs : now;
  const finalSource =
    existing && existing.source && existing.source !== "unknown"
      ? existing.source
      : source || existing?.source || "unknown";

  const record = {
    ...(existing || {}),
    ...(email ? { email } : { visitorId, isAnonymousVisitor: true }),
    displayName: existing?.displayName || (email ? "" : `Website Visitor #${visitorId.slice(-4).toUpperCase()}`),
    source: finalSource,
    appVersion: appVersion || existing?.appVersion || "",
    platforms: mergePlatforms(existing?.platforms, platform),
    lastPlatform: platform,
    lastScreen: screen || existing?.lastScreen || "",
    lastAction: action || existing?.lastAction || "",
    unpaidFeedback: unpaidReason || existing?.unpaidFeedback || "",
    paywallViews: Number(existing?.paywallViews || 0) + (isPaywallView ? 1 : 0),
    checkoutAttempts: Number(existing?.checkoutAttempts || 0) + (isCheckoutAttempt ? 1 : 0),
    firstSeenMs,
    lastSeenMs: now,
  };

  await env.SUBSCRIPTIONS.put(key, JSON.stringify(record), {
    expirationTtl: email ? USER_TTL_SECONDS : VISITOR_TTL_SECONDS,
  });

  return jsonResponse({ ok: true, platform, keyType: email ? "user" : "visitor" }, 200);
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

async function handleAdminSummary(env, jsonResponse) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable" }, 500);
  }

  const now = Date.now();
  const [userKeys, emailKeys, visitorKeys, rawAlerts] = await Promise.all([
    listAllKeys(env.SUBSCRIPTIONS, "user:", 500),
    listAllKeys(env.SUBSCRIPTIONS, "email:", 500),
    listAllKeys(env.SUBSCRIPTIONS, "visitor:", MAX_VISITORS_LISTED),
    env.SUBSCRIPTIONS.get(ALERTS_KV_KEY, "json"),
  ]);

  const userMap = new Map();

  // Load app-level user profiles (includes unpaid visitors & ad attribution)
  const userRecords = await Promise.all(
    userKeys.map(async (k) => {
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      return data ? { email: k.name.slice("user:".length), data } : null;
    })
  );
  for (const item of userRecords) {
    if (!item || !item.email) continue;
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
      paywallViews: Number(d.paywallViews || 0),
      checkoutAttempts: Number(d.checkoutAttempts || 0),
      isAnonymousVisitor: false,
      subSource: "",
      pausedRemainingMs: 0,
      pausedPrevExpiresAtMs: 0,
    });
  }

  // Merge subscription records (email:*) so even users who haven't opened v1.4 appear!
  const subRecords = await Promise.all(
    emailKeys.map(async (k) => {
      const data = await env.SUBSCRIPTIONS.get(k.name, "json");
      return data ? { email: k.name.slice("email:".length), data } : null;
    })
  );
  for (const item of subRecords) {
    if (!item || !item.email) continue;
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
      paywallViews: 0,
      checkoutAttempts: 0,
      isAnonymousVisitor: false,
      subSource: "",
      pausedRemainingMs: 0,
      pausedPrevExpiresAtMs: 0,
    };

    const updatedAtMs = Number(sub.updatedAtMs || 0);
    existing.lastSeenMs = Math.max(existing.lastSeenMs || 0, updatedAtMs);
    existing.firstSeenMs = existing.firstSeenMs || updatedAtMs;
    existing.expiresAtMs = expiresAtMs;
    existing.paymentId = typeof sub.paymentId === "string" ? sub.paymentId : existing.paymentId;
    existing.plan = planStr || existing.plan;
    existing.subSource = String(sub.source || "");
    existing.pausedRemainingMs = Number(sub.pausedRemainingMs || 0);
    existing.pausedPrevExpiresAtMs = Number(sub.pausedPrevExpiresAtMs || 0);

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

  // Merge anonymous website visitors (no fake email addresses)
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
    const platforms = normalizePlatformArray(d.platforms, "WEB");
    anonVisitors.push({
      email: `visitor:${item.id}`,
      displayName: d.displayName || `Website Visitor #${item.id.slice(-4).toUpperCase()}`,
      source: d.source || "website",
      appVersion: d.appVersion || "Web",
      firstSeenMs: Number(d.firstSeenMs || 0),
      lastSeenMs: Number(d.lastSeenMs || 0),
      status: "NO_PAYMENT",
      plan: "Website Visitor",
      expiresAtMs: 0,
      paymentId: "",
      hasMonthly: false,
      hasTrial: false,
      platforms,
      platform: formatPlatformBadge(platforms),
      lastScreen: d.lastScreen || "Website Home",
      lastAction: d.lastAction || "Browsing website",
      unpaidFeedback: d.unpaidFeedback || "",
      paywallViews: Number(d.paywallViews || 0),
      checkoutAttempts: Number(d.checkoutAttempts || 0),
      isAnonymousVisitor: true,
      subSource: "",
      pausedRemainingMs: 0,
      pausedPrevExpiresAtMs: 0,
    });
  }

  const allUsers = [...userMap.values(), ...anonVisitors].sort(
    (a, b) => (b.lastSeenMs || 0) - (a.lastSeenMs || 0)
  );

  let trialActiveCount = 0;
  let trialExpiredChurnedCount = 0;
  let monthlyPaidCount = 0;
  let neverPaidCount = 0;
  let revokedCount = 0;
  let appUsers = 0;
  let webVisitors = 0;
  let bothPlatforms = 0;
  let openedCheckoutUnpaid = 0;
  let viewedPaywallUnpaid = 0;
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

  for (const u of allUsers) {
    u.unpaidReason = deriveUnpaidReason(u, now);
    u.canUnpause =
      u.status === "REVOKED" &&
      (u.pausedRemainingMs > 0 || u.pausedPrevExpiresAtMs > now);
    u.pausedRemainingDays =
      u.status === "REVOKED" && u.pausedRemainingMs > 0
        ? Math.max(1, Math.ceil(u.pausedRemainingMs / (24 * 60 * 60 * 1000)))
        : 0;

    if (u.status === "MONTHLY_ACTIVE") monthlyPaidCount++;
    else if (u.status === "TRIAL_ACTIVE") trialActiveCount++;
    else if (u.status === "TRIAL_EXPIRED") trialExpiredChurnedCount++;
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

  const topUnpaidReasons = Object.fromEntries(
    Object.entries(reasonCounts)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 6)
  );

  const alerts = Array.isArray(rawAlerts) ? rawAlerts : [];
  const unresolvedAlertCount = alerts.filter((a) => a && a.resolved !== true).length;

  const health = {
    kv: Boolean(env && env.SUBSCRIPTIONS),
    webhookSecret: Boolean(env && env.RAZORPAY_WEBHOOK_SECRET),
    razorpayApi: Boolean(env && env.RAZORPAY_KEY_ID && env.RAZORPAY_KEY_SECRET),
    checkedAtMs: now,
  };
  health.allHealthy = health.kv && health.webhookSecret && health.razorpayApi;

  const estimatedRevenueInr =
    monthlyPaidCount * 100 + (trialActiveCount + trialExpiredChurnedCount) * 10;

  return jsonResponse(
    {
      ok: true,
      generatedAtMs: now,
      stats: {
        totalUsers: allUsers.length,
        activePaidTotal: monthlyPaidCount + trialActiveCount,
        trialActiveCount,
        trialExpiredChurnedCount,
        monthlyPaidCount,
        neverPaidCount,
        revokedCount,
        estimatedRevenueInr,
      },
      funnelStats: {
        appUsers,
        webVisitors,
        bothPlatforms,
        openedCheckoutUnpaid,
        viewedPaywallUnpaid,
        pausedUsers: revokedCount,
        topUnpaidReasons,
      },
      trafficSources,
      health,
      unresolvedAlertCount,
      alerts: alerts.slice(0, MAX_ALERTS),
      users: allUsers.slice(0, MAX_USERS_RETURNED).map((u) => ({
        email: u.email,
        displayName: u.displayName,
        source: u.source,
        appVersion: u.appVersion,
        status: u.status,
        plan: u.plan,
        expiresAtMs: u.expiresAtMs,
        lastSeenMs: u.lastSeenMs,
        paymentId: u.paymentId,
        platform: u.platform,
        lastScreen: u.lastScreen,
        lastAction: u.lastAction,
        unpaidReason: u.unpaidReason,
        unpaidFeedback: u.unpaidFeedback,
        checkoutAttempts: u.checkoutAttempts,
        paywallViews: u.paywallViews,
        isAnonymousVisitor: u.isAnonymousVisitor,
        canUnpause: u.canUnpause,
        pausedRemainingDays: u.pausedRemainingDays,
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

  const email = normalizeEmail(body?.identifier);
  const action = String(body?.action || "").trim().toLowerCase();
  if (!email) {
    return jsonResponse({ ok: false, error: "Enter a valid Gmail address." }, 400);
  }

  const primaryKey = `email:${email}`;
  const now = Date.now();

  if (action === "grant_trial" || action === "grant_monthly") {
    const isMonthly = action === "grant_monthly";
    const expiresAtMs = now + (isMonthly ? MONTHLY_DURATION_MS : TRIAL_DURATION_MS);
    const plan = isMonthly ? "Prof. NEET Pro" : "Prof. NEET Pro (Trial)";
    await saveSubscriptionRecord(
      env.SUBSCRIPTIONS,
      [primaryKey],
      {
        active: true,
        autoRenew: false,
        plan,
        expiresAtMs,
        pausedRemainingMs: 0,
        pausedPrevExpiresAtMs: 0,
        pausedPrevPlan: "",
        pausedAtMs: 0,
        updatedAtMs: now,
        source: isMonthly ? "admin_grant_monthly" : "admin_grant_trial",
        linkedKeys: [primaryKey],
      },
      false
    );
    return jsonResponse(
      { ok: true, action, email, plan, expiresAtMs },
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
    if (!existing) {
      return jsonResponse(
        { ok: false, error: "No paused plan found for this user. Use +10d Trial or +31d Monthly." },
        404
      );
    }

    const pausedRemainingMs = Number(existing.pausedRemainingMs || 0);
    const pausedPrevExpiresAtMs = Number(existing.pausedPrevExpiresAtMs || 0);
    let restoredExpiresAtMs = 0;
    if (pausedRemainingMs > 0) {
      restoredExpiresAtMs = now + pausedRemainingMs;
    } else if (pausedPrevExpiresAtMs > now) {
      restoredExpiresAtMs = pausedPrevExpiresAtMs;
    } else {
      return jsonResponse(
        {
          ok: false,
          error: "No remaining days left on paused plan — use +10d Trial or +31d Monthly.",
        },
        400
      );
    }

    const restoredPlan = existing.pausedPrevPlan || existing.plan || "Prof. NEET Pro (Trial)";
    const keys =
      Array.isArray(existing.linkedKeys) && existing.linkedKeys.length > 0
        ? existing.linkedKeys
        : [primaryKey];

    await saveSubscriptionRecord(
      env.SUBSCRIPTIONS,
      keys,
      {
        ...existing,
        active: true,
        plan: restoredPlan,
        expiresAtMs: restoredExpiresAtMs,
        pausedRemainingMs: 0,
        pausedPrevExpiresAtMs: 0,
        pausedPrevPlan: "",
        pausedAtMs: 0,
        message: "",
        updatedAtMs: now,
        source: "admin_unpause",
        linkedKeys: keys,
      },
      false
    );

    const restoredDays = Math.max(1, Math.ceil((restoredExpiresAtMs - now) / (24 * 60 * 60 * 1000)));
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

export async function verifyFirebaseAdmin(request) {
  const header = request.headers.get("Authorization") || "";
  if (!header.startsWith("Bearer ")) {
    return { ok: false, status: 401, error: "Missing admin auth token" };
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
  if (email !== ADMIN_EMAIL || jwtPayload?.email_verified !== true) {
    return { ok: false, status: 403, error: "Admin access restricted" };
  }

  return { ok: true, email };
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
  if (u.paywallViews > 0) return "Viewed paywall / pricing";
  if (u.isAnonymousVisitor) return "Browsing website (not signed in)";
  if (u.expiresAtMs > 0 && u.expiresAtMs <= now) return "Trial expired — recharge due";
  return "Exploring app";
}

export { handleAdminSummary, handleAdminManageUser, deriveUnpaidReason };
