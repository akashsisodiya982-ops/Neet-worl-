package com.example.admin

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.example.util.testLiveAppCheckToken
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight Telemetry, Crash Alerting & Admin Control Client.
 *
 * Security:
 * - Zero admin passwords or API secrets are bundled in the APK.
 * - Admin actions attach a live RS256 Firebase Auth ID token; Cloudflare Worker
 *   cryptographically verifies Google's signature and enforces email == ADMIN_EMAIL.
 */
object AdminMonitor {
    private const val TAG = "AdminMonitor"
    const val ADMIN_EMAIL = "akashsisodiya982@gmail.com"
    const val DEFAULT_BACKEND_BASE_URL = "https://payment-backend.akashsisodiya982.workers.dev"

    private const val PREFS_NAME = "prof_neet_telemetry_prefs"
    private const val KEY_SOURCE = "acquisition_source"
    private const val KEY_SOURCE_PROMPT_DISMISSED = "source_prompt_dismissed"
    private const val KEY_LAST_HEARTBEAT_MS = "last_heartbeat_ms"
    private const val KEY_PENDING_CRASH_MSG = "pending_crash_msg"
    private const val KEY_PENDING_CRASH_TIME = "pending_crash_time"

    private const val HEARTBEAT_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val ISSUE_DEDUP_MS = 15L * 60L * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentIssueTimestamps = ConcurrentHashMap<String, Long>()
    private var appContextRef: Context? = null
    private var crashHandlerInstalled = false

    private val _state = MutableStateFlow(AdminUiState())
    val state: StateFlow<AdminUiState> = _state.asStateFlow()

    private val _contactGateRequired = MutableStateFlow(false)
    val contactGateRequired: StateFlow<Boolean> = _contactGateRequired.asStateFlow()

    private val _isAccountBlocked = MutableStateFlow(false)
    val isAccountBlocked: StateFlow<Boolean> = _isAccountBlocked.asStateFlow()

    private val _blockReason = MutableStateFlow("")
    val blockReason: StateFlow<String> = _blockReason.asStateFlow()

    fun syncLocalContactGate(context: Context) {
        _contactGateRequired.value = shouldShowMandatoryContactGate(context)
    }

    fun clearBlockedState() {
        _isAccountBlocked.value = false
        _blockReason.value = ""
    }

    private fun backendBaseUrl(): String {
        val rawVerify = BuildConfig.PAYMENT_VERIFY_URL.trim()
        if (rawVerify.startsWith("https://", ignoreCase = true)) {
            return rawVerify
                .removeSuffix("/")
                .removeSuffix("/verify")
        }
        return DEFAULT_BACKEND_BASE_URL
    }

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true

    fun init(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        installCrashReporter(appCtx)
        flushPendingCrash(appCtx)
    }

    fun installCrashReporter(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val summary = "${throwable::class.java.simpleName}: ${throwable.message.orEmpty()}"
                    .take(280)
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit(commit = true) {
                    putString(KEY_PENDING_CRASH_MSG, summary)
                    putLong(KEY_PENDING_CRASH_TIME, System.currentTimeMillis())
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun flushPendingCrash(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pending = prefs.getString(KEY_PENDING_CRASH_MSG, null)?.trim().orEmpty()
        if (pending.isEmpty()) return
        prefs.edit {
            remove(KEY_PENDING_CRASH_MSG)
            remove(KEY_PENDING_CRASH_TIME)
        }
        reportIssue(feature = "App Crash", message = pending, severity = "CRITICAL")
    }

    fun getSavedSource(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SOURCE, "")
            .orEmpty()
    }

    fun shouldShowSourcePrompt(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_SOURCE, "").orEmpty()
        val dismissed = prefs.getBoolean(KEY_SOURCE_PROMPT_DISMISSED, false)
        return saved.isBlank() && !dismissed
    }

    fun dismissSourcePrompt(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_SOURCE_PROMPT_DISMISSED, true) }
    }

    fun saveSourceAndSync(context: Context, source: String, email: String, displayName: String) {
        val clean = source.trim().lowercase()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_SOURCE, clean)
            putBoolean(KEY_SOURCE_PROMPT_DISMISSED, true)
            putLong(KEY_LAST_HEARTBEAT_MS, 0L) // Force immediate heartbeat sync
        }
        if (email.isNotBlank()) {
            reportUserHeartbeat(context, email, displayName, force = true)
        }
    }

    fun reportUserHeartbeat(
        context: Context,
        email: String,
        displayName: String = "",
        force: Boolean = false,
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || isAdminEmail(cleanEmail)) return
        val appCtx = context.applicationContext ?: context
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_LAST_HEARTBEAT_MS, 0L)
        if (!force && now - last < HEARTBEAT_INTERVAL_MS) return

        val source = prefs.getString(KEY_SOURCE, "").orEmpty().ifBlank { "unknown" }
        val pendingVisitorId = prefs.getString("anon_app_visitor_id", null)?.trim().orEmpty()
        prefs.edit { putLong(KEY_LAST_HEARTBEAT_MS, now) }

        scope.launch {
            runCatching {
                val idToken = runCatching {
                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                }.getOrNull()
                val activeModel = com.example.data.MultiAiRouterClient.selectedModelId.value
                val activeModelLabel = com.example.data.MultiAiRouterClient.selectedModelShortLabel(activeModel)
                val payload = JSONObject().apply {
                    put("email", cleanEmail)
                    put("displayName", displayName.take(80))
                    put("source", source)
                    put("appVersion", BuildConfig.VERSION_NAME)
                    put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
                    put("activeAiModel", activeModel)
                    put("activeAiModelLabel", activeModelLabel)
                    if (pendingVisitorId.isNotBlank()) put("linkedVisitorId", pendingVisitorId)
                }
                val (code, respBody) = httpRequest(
                    urlStr = "${backendBaseUrl()}/telemetry/user",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = idToken,
                )
                if (code == 403 && respBody.contains("\"blocked\":true")) {
                    val reason = runCatching { JSONObject(respBody).optString("error") }
                        .getOrDefault("Your account has been blocked by the administrator.")
                    _isAccountBlocked.value = true
                    _blockReason.value = reason.ifBlank { "Your account has been blocked by the administrator." }
                    return@launch
                }
                if (code in 200..299) {
                    _isAccountBlocked.value = false
                    _blockReason.value = ""
                    if (pendingVisitorId.isNotBlank()) {
                        prefs.edit { remove("anon_app_visitor_id") }
                    }
                    runCatching {
                        val obj = JSONObject(respBody)
                        if (obj.has("hasPhone") || obj.has("hasCity") || obj.has("hasName")) {
                            val hasPhone = obj.optBoolean("hasPhone", false)
                            val hasCity = obj.optBoolean("hasCity", false)
                            val hasName = obj.optBoolean("hasName", false)
                            if (!hasPhone || !hasCity || !hasName) {
                                prefs.edit { putBoolean(KEY_CONTACT_REQUIRED_V3_DONE, false) }
                                _contactGateRequired.value = true
                            }
                        }
                    }
                }
            }.onFailure { Log.w(TAG, "Heartbeat skipped: ${it.message}") }
        }
    }

    private var lastActivityKey: String = ""
    private var lastActivityTimeMs: Long = 0L

    private const val KEY_PHONE_SAVED = "callback_phone_saved"
    private const val KEY_CITY_SAVED = "callback_city_saved"
    private const val KEY_NAME_SAVED = "callback_name_saved"
    private const val KEY_CONTACT_REQUIRED_V3_DONE = "contact_required_v3_done"
    private val IndianMobilePattern = Regex("^[6-9]\\d{9}$")

    fun getSavedPhone(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PHONE_SAVED, "")
            .orEmpty()
    }

    fun getSavedCity(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CITY_SAVED, "")
            .orEmpty()
    }

    fun getSavedName(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NAME_SAVED, "")
            .orEmpty()
    }

    /**
     * Mandatory gate for BOTH new and existing users.
     * Forces completion if Full Name, valid 10-digit Indian mobile, OR City/Address is missing.
     */
    fun shouldShowMandatoryContactGate(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedName = prefs.getString(KEY_NAME_SAVED, "").orEmpty().trim()
        val savedPhone = prefs.getString(KEY_PHONE_SAVED, "").orEmpty()
        val savedCity = prefs.getString(KEY_CITY_SAVED, "").orEmpty().trim()
        val v3Done = prefs.getBoolean(KEY_CONTACT_REQUIRED_V3_DONE, false)
        return !v3Done || savedName.length < 2 || !IndianMobilePattern.matches(savedPhone) || savedCity.length < 5
    }

    fun saveContactAndSync(
        context: Context,
        email: String,
        phoneDigits: String,
        city: String,
        studentName: String = "",
    ) {
        val cleanName = studentName.trim().take(60)
        val cleanDigits = phoneDigits.filter { it.isDigit() }
            .removePrefix("91")
            .takeLast(10)
        val cleanCity = city.trim().take(120)
        if (cleanName.length < 2 || !IndianMobilePattern.matches(cleanDigits) || cleanCity.length < 5) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString(KEY_NAME_SAVED, cleanName)
                putString(KEY_PHONE_SAVED, cleanDigits)
                putString(KEY_CITY_SAVED, cleanCity)
                putBoolean(KEY_CONTACT_REQUIRED_V3_DONE, true)
            }
        _contactGateRequired.value = false
        reportActivity(
            context = context,
            email = email,
            screen = "App Contact Gate",
            action = "Submitted required name, mobile & address",
            phone = cleanDigits,
            city = cleanCity,
            studentName = cleanName,
            force = true,
        )
    }

    fun reportActivity(
        context: Context,
        email: String,
        screen: String,
        action: String,
        unpaidReason: String = "",
        phone: String = "",
        city: String = "",
        studentName: String = "",
        force: Boolean = false,
    ) {
        val cleanEmail = email.trim().lowercase()
        // Never send anonymous APP activity — prevents unauthenticated "App Visitor" ghost records
        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || isAdminEmail(cleanEmail)) return

        val appCtx = context.applicationContext ?: context
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val source = prefs.getString(KEY_SOURCE, "").orEmpty().ifBlank { "unknown" }

        val now = System.currentTimeMillis()
        val key = "$screen::$action::$unpaidReason"
        if (!force && unpaidReason.isBlank() && key == lastActivityKey && now - lastActivityTimeMs < 30_000L) {
            return
        }
        lastActivityKey = key
        lastActivityTimeMs = now

        val pendingLinkedVisitor = prefs.getString("anon_app_visitor_id", null)?.trim().orEmpty()

        scope.launch {
            runCatching {
                val idToken = runCatching {
                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                }.getOrNull()
                val activeModel = com.example.data.MultiAiRouterClient.selectedModelId.value
                val activeModelLabel = com.example.data.MultiAiRouterClient.selectedModelShortLabel(activeModel)
                val payload = JSONObject().apply {
                    put("email", cleanEmail)
                    if (pendingLinkedVisitor.isNotBlank()) put("linkedVisitorId", pendingLinkedVisitor)
                    put("platform", "APP")
                    put("screen", screen.take(60))
                    put("action", action.take(100))
                    put("source", source)
                    put("appVersion", BuildConfig.VERSION_NAME)
                    put("activeAiModel", activeModel)
                    put("activeAiModelLabel", activeModelLabel)
                    if (unpaidReason.isNotBlank()) put("unpaidReason", unpaidReason.take(80))
                    if (phone.isNotBlank()) put("phone", phone.take(15))
                    if (city.isNotBlank()) put("city", city.take(120))
                    if (studentName.isNotBlank()) put("studentName", studentName.take(60))
                }
                val (code, respBody) = httpRequest(
                    urlStr = "${backendBaseUrl()}/telemetry/event",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = idToken,
                )
                if (code == 403 && respBody.contains("\"blocked\":true")) {
                    val reason = runCatching { JSONObject(respBody).optString("error") }
                        .getOrDefault("Your account has been blocked by the administrator.")
                    _isAccountBlocked.value = true
                    _blockReason.value = reason.ifBlank { "Your account has been blocked by the administrator." }
                    return@launch
                }
                if (code in 200..299 && pendingLinkedVisitor.isNotBlank()) {
                    prefs.edit { remove("anon_app_visitor_id") }
                }
            }.onFailure { Log.w(TAG, "Activity report skipped: ${it.message}") }
        }
    }

    fun reportLivePresence(
        context: Context,
        email: String,
        screen: String,
    ) {
        reportActivity(
            context = context,
            email = email,
            screen = screen,
            action = "Active on $screen",
            force = true,
        )
    }

    fun reportIssue(
        feature: String,
        message: String,
        severity: String = "ERROR",
    ) {
        val cleanMsg = message.trim().take(320)
        if (cleanMsg.isBlank()) return
        val dedupKey = "${feature.lowercase()}::${cleanMsg.lowercase().take(80)}"
        val now = System.currentTimeMillis()
        val prev = recentIssueTimestamps[dedupKey] ?: 0L
        if (now - prev < ISSUE_DEDUP_MS) return
        recentIssueTimestamps[dedupKey] = now

        val userEmail = runCatching { Firebase.auth.currentUser?.email.orEmpty() }.getOrDefault("")
        scope.launch {
            runCatching {
                val payload = JSONObject().apply {
                    put("feature", feature.take(60))
                    put("message", cleanMsg)
                    put("severity", severity)
                    put("appVersion", BuildConfig.VERSION_NAME)
                    if (userEmail.isNotBlank()) put("userEmail", userEmail)
                }
                httpRequest(
                    urlStr = "${backendBaseUrl()}/telemetry/issue",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = null,
                )
            }.onFailure { Log.w(TAG, "Issue report skipped: ${it.message}") }
        }
    }

    fun resetAdminState() {
        _state.value = AdminUiState()
    }

    fun refreshAdminSummary(silent: Boolean = false) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val email = currentUser?.email
        if (currentUser == null || !isAdminEmail(email)) {
            _state.value = AdminUiState()
            return
        }

        if (!silent) {
            _state.value = _state.value.copy(
                isLoading = true,
                errorMessage = null,
                statusMessage = null,
            )
        }

        scope.launch {
            try {
                val token = currentUser.getIdToken(false).await().token
                    ?: throw IllegalStateException("Could not get Firebase auth token.")

                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/admin/summary",
                    method = "GET",
                    bodyJson = null,
                    bearerToken = token,
                )

                if (code !in 200..299) {
                    val errText = runCatching { JSONObject(body).optString("error") }
                        .getOrDefault("")
                        .ifBlank { "HTTP $code" }
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isVerifiedAdmin = if (code == 401 || code == 403) false else _state.value.isVerifiedAdmin,
                        errorMessage = if (silent) null else "Admin sync failed: $errText",
                    )
                    return@launch
                }

                val summary = parseSummary(JSONObject(body))
                _state.value = _state.value.copy(
                    isVerifiedAdmin = true,
                    isLoading = false,
                    summary = summary,
                    errorMessage = null,
                )
            } catch (e: Exception) {
                Log.w(TAG, "Admin summary fetch failed", e)
                if (!silent) {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = "Could not load Admin Panel: ${e.localizedMessage ?: "Network error"}",
                    )
                }
            }
        }
    }

    fun manageUser(
        identifier: String,
        action: String,
        days: Int? = null,
        planType: String? = null,
    ) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (!isAdminEmail(currentUser.email)) return

        _state.value = _state.value.copy(isMutating = true, errorMessage = null, statusMessage = null)
        scope.launch {
            try {
                val token = currentUser.getIdToken(false).await().token
                    ?: throw IllegalStateException("Missing auth token.")
                val payload = JSONObject().apply {
                    put("identifier", identifier.trim())
                    put("action", action)
                    if (days != null && days in 1..365) put("days", days)
                    if (!planType.isNullOrBlank()) put("planType", planType.trim().lowercase())
                }
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/admin/manage-user",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = token,
                )
                if (code !in 200..299) {
                    val errText = runCatching { JSONObject(body).optString("error") }
                        .getOrDefault("")
                        .ifBlank { "HTTP $code" }
                    _state.value = _state.value.copy(
                        isMutating = false,
                        errorMessage = "Action failed: $errText",
                    )
                    return@launch
                }

                val label = when (action) {
                    "grant_trial" -> {
                        val d = days ?: 10
                        "Granted $d-day Trial to ${identifier.trim()}"
                    }
                    "grant_monthly" -> {
                        val d = days ?: 31
                        "Granted $d-day ₹100 Monthly Plan to ${identifier.trim()}"
                    }
                    "unpause", "resume" -> {
                        val restoredDays = runCatching { JSONObject(body).optInt("restoredDays", 0) }.getOrDefault(0)
                        val planLabel = runCatching { JSONObject(body).optString("plan") }.getOrDefault("")
                        if (restoredDays > 0) "Unpaused ${identifier.trim()} → $restoredDays day(s) ($planLabel)"
                        else "Unpaused & reactivated ${identifier.trim()}"
                    }
                    "block" -> "Blocked ${identifier.trim()} from entering app/website"
                    "unblock" -> "Unblocked ${identifier.trim()}"
                    "delete" -> "Removed ${identifier.trim()} permanently"
                    "cleanup_app_visitors" -> {
                        val count = runCatching { JSONObject(body).optInt("deletedCount", 0) }.getOrDefault(0)
                        "Cleaned $count ghost unauthenticated app visitor record(s)"
                    }
                    "cleanup_web_dropoffs" -> {
                        val count = runCatching { JSONObject(body).optInt("deletedCount", 0) }.getOrDefault(0)
                        "Cleaned $count unsubmitted web drop-off record(s)"
                    }
                    "clear_activity_feed" -> "Live Activity Feed cleared."
                    "reset_web_metrics" -> "Website conversion counters reset to 0."
                    else -> "Access paused for ${identifier.trim()}"
                }
                _state.value = _state.value.copy(isMutating = false, statusMessage = label)
                refreshAdminSummary(silent = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isMutating = false,
                    errorMessage = "Action failed: ${e.localizedMessage ?: "Network error"}",
                )
            }
        }
    }

    fun resolveAlerts(
        alertId: String? = null,
        resolveAll: Boolean = false,
        clearResolved: Boolean = false,
    ) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (!isAdminEmail(currentUser.email)) return

        _state.value = _state.value.copy(isMutating = true, errorMessage = null, statusMessage = null)
        scope.launch {
            try {
                val token = currentUser.getIdToken(false).await().token
                    ?: throw IllegalStateException("Missing auth token.")
                val payload = JSONObject().apply {
                    if (!alertId.isNullOrBlank()) put("alertId", alertId)
                    if (resolveAll) put("resolveAll", true)
                    if (clearResolved) put("clearResolved", true)
                }
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/admin/alerts/resolve",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = token,
                )
                if (code !in 200..299) {
                    _state.value = _state.value.copy(
                        isMutating = false,
                        errorMessage = "Could not update alerts (HTTP $code).",
                    )
                    return@launch
                }
                _state.value = _state.value.copy(
                    isMutating = false,
                    statusMessage = when {
                        clearResolved -> "Cleared resolved alerts."
                        resolveAll -> "All alerts marked resolved."
                        else -> "Alert marked resolved."
                    },
                )
                refreshAdminSummary(silent = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isMutating = false,
                    errorMessage = "Alert update failed: ${e.localizedMessage ?: "Network error"}",
                )
            }
        }
    }

    fun runLiveSelfTest() {
        _state.value = _state.value.copy(
            selfTest = SelfTestResult(running = true),
            statusMessage = null,
            errorMessage = null,
        )
        scope.launch {
            var workerOk = false
            var workerDetail = "Unreachable"
            runCatching {
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/health",
                    method = "GET",
                    bodyJson = null,
                    bearerToken = null,
                )
                if (code in 200..299) {
                    val cfg = JSONObject(body).optJSONObject("configured")
                    val kv = cfg?.optBoolean("kv", false) == true
                    val wh = cfg?.optBoolean("webhookSecret", false) == true
                    val rz = cfg?.optBoolean("razorpayApi", false) == true
                    workerOk = kv && wh && rz
                    workerDetail = if (workerOk) {
                        "OK (KV, Webhook & Razorpay active)"
                    } else {
                        "Missing: ${listOfNotNull("KV".takeIf { !kv }, "Webhook".takeIf { !wh }, "Razorpay".takeIf { !rz }).joinToString()}"
                    }
                } else {
                    workerDetail = "HTTP $code"
                }
            }.onFailure { workerDetail = it.localizedMessage ?: "Network error" }

            testLiveAppCheckToken(forceRefresh = true) { result ->
                val ok = result.isSuccess
                val detail = result.fold(
                    onSuccess = { it },
                    onFailure = { it.localizedMessage ?: "App Check failed" },
                )
                _state.value = _state.value.copy(
                    selfTest = SelfTestResult(
                        workerHealthy = workerOk,
                        workerDetail = workerDetail,
                        appCheckHealthy = ok,
                        appCheckDetail = detail,
                        running = false,
                    ),
                )
                if (!workerOk) {
                    reportIssue("Backend Health", workerDetail, "CRITICAL")
                }
                if (!ok) {
                    reportIssue("App Check", detail, "CRITICAL")
                }
            }
        }
    }

    fun sendTestAlert() {
        recentIssueTimestamps.clear()
        reportIssue(
            feature = "Test Alert",
            message = "Admin self-check alert triggered manually (safe to resolve).",
            severity = "WARNING",
        )
        _state.value = _state.value.copy(statusMessage = "Test alert sent! Refreshing in 2 seconds...")
        scope.launch {
            kotlinx.coroutines.delay(1_800L)
            refreshAdminSummary(silent = true)
        }
    }

    fun refreshAiManagement(silent: Boolean = false) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (!isAdminEmail(currentUser.email)) return
        if (!silent) {
            _state.value = _state.value.copy(isAiLoading = true, errorMessage = null)
        }
        scope.launch {
            try {
                val token = currentUser.getIdToken(false).await().token
                    ?: throw IllegalStateException("Missing auth token.")
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/admin/ai/status",
                    method = "GET",
                    bodyJson = null,
                    bearerToken = token,
                )
                if (code !in 200..299) {
                    if (!silent) {
                        _state.value = _state.value.copy(
                            isAiLoading = false,
                            errorMessage = "AI status load failed (HTTP $code). Push payment-backend/ai-router.js to deploy.",
                        )
                    }
                    return@launch
                }
                val snap = parseAiSnapshot(JSONObject(body))
                val prevDetail = _state.value.aiSnapshot?.lastTestDetail
                _state.value = _state.value.copy(
                    isAiLoading = false,
                    aiSnapshot = if (silent && !prevDetail.isNullOrBlank()) {
                        snap.copy(lastTestDetail = prevDetail)
                    } else {
                        snap
                    },
                )
            } catch (e: Exception) {
                if (!silent) {
                    _state.value = _state.value.copy(
                        isAiLoading = false,
                        errorMessage = "AI status error: ${e.localizedMessage ?: "Network error"}",
                    )
                }
            }
        }
    }

    fun updateAiConfig(patch: Map<String, Any>) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (!isAdminEmail(currentUser.email)) return
        _state.value = _state.value.copy(isMutating = true, errorMessage = null, statusMessage = null)
        scope.launch {
            try {
                val token = currentUser.getIdToken(false).await().token
                    ?: throw IllegalStateException("Missing auth token.")
                val payload = JSONObject().apply {
                    patch.forEach { (k, v) -> put(k, v) }
                }
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/admin/ai/config",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = token,
                )
                if (code !in 200..299) {
                    val err = runCatching { JSONObject(body).optString("error") }.getOrDefault("HTTP $code")
                    _state.value = _state.value.copy(isMutating = false, errorMessage = "Config update blocked: $err")
                    return@launch
                }
                _state.value = _state.value.copy(isMutating = false, statusMessage = "AI router setting updated (Free-Only Lock ON).")
                refreshAiManagement(silent = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isMutating = false,
                    errorMessage = "Update failed: ${e.localizedMessage ?: "Network error"}",
                )
            }
        }
    }

    fun testAiProviders(provider: String = "all") {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (!isAdminEmail(currentUser.email)) return
        _state.value = _state.value.copy(isAiLoading = true, statusMessage = null, errorMessage = null)
        scope.launch {
            try {
                val token = currentUser.getIdToken(false).await().token
                    ?: throw IllegalStateException("Missing auth token.")
                val payload = JSONObject().apply { put("provider", provider) }
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/admin/ai/test",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = token,
                )
                if (code !in 200..299) {
                    _state.value = _state.value.copy(isAiLoading = false, errorMessage = "AI connectivity test failed (HTTP $code).")
                    return@launch
                }
                val root = JSONObject(body)
                val resObj = root.optJSONObject("results") ?: JSONObject()
                val autoResolved = root.optInt("autoResolvedCount", 0)
                val detail = buildList {
                    resObj.keys().forEach { key ->
                        val item = resObj.optJSONObject(key)
                        val ok = item?.optBoolean("ok", false) == true
                        val status = item?.optString("status").orEmpty()
                        val msg = item?.optString("detail").orEmpty()
                        val tag = if (ok) "OK" else if (status == "NEEDS_KEY") "NEEDS KEY" else "FAIL"
                        add("${key.uppercase()}: $tag — $msg")
                    }
                    if (autoResolved > 0) {
                        add("Auto-resolved $autoResolved old alert(s) after passing health check.")
                    }
                }.joinToString("\n")
                _state.value = _state.value.copy(
                    isAiLoading = false,
                    aiSnapshot = _state.value.aiSnapshot?.copy(lastTestDetail = detail),
                    statusMessage = if (autoResolved > 0) {
                        "Health check done • $autoResolved alert(s) auto-resolved."
                    } else {
                        "AI health check finished."
                    },
                )
                refreshAiManagement(silent = true)
                refreshAdminSummary(silent = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isAiLoading = false,
                    errorMessage = "AI test error: ${e.localizedMessage ?: "Network error"}",
                )
            }
        }
    }

    fun refreshAppConfig(silent: Boolean = false) {
        scope.launch {
            try {
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/app/config",
                    method = "GET",
                    bodyJson = null,
                    bearerToken = null,
                )
                if (code !in 200..299 || body.isBlank()) {
                    if (!silent) {
                        _state.value = _state.value.copy(
                            errorMessage = "App config fetch failed (HTTP $code).",
                        )
                    }
                    return@launch
                }
                val obj = JSONObject(body)
                val cfgObj = obj.optJSONObject("appConfig") ?: obj
                val cfg = com.example.data.AppUpdateManager.parseConfig(cfgObj)
                com.example.data.AppUpdateManager.applyRemoteConfig(appContextRef, cfg)
                _state.value = _state.value.copy(appConfig = cfg)
            } catch (e: Exception) {
                if (!silent) {
                    _state.value = _state.value.copy(
                        errorMessage = "App config error: ${e.localizedMessage ?: "Network error"}",
                    )
                }
            }
        }
    }

    fun updateAppConfig(patch: Map<String, Any>) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (!isAdminEmail(currentUser.email)) return
        _state.value = _state.value.copy(isMutating = true, errorMessage = null, statusMessage = null)
        scope.launch {
            try {
                val token = currentUser.getIdToken(false).await().token
                    ?: throw IllegalStateException("Missing auth token.")
                val payload = JSONObject()
                patch.forEach { (k, v) ->
                    if (v is Map<*, *>) {
                        val nested = JSONObject()
                        v.forEach { (nk, nv) ->
                            if (nk != null && nv != null) nested.put(nk.toString(), nv)
                        }
                        payload.put(k, nested)
                    } else {
                        payload.put(k, v)
                    }
                }
                val (code, body) = httpRequest(
                    urlStr = "${backendBaseUrl()}/admin/app/config",
                    method = "POST",
                    bodyJson = payload.toString(),
                    bearerToken = token,
                )
                if (code !in 200..299) {
                    val err = runCatching { JSONObject(body).optString("error") }.getOrDefault("HTTP $code")
                    _state.value = _state.value.copy(isMutating = false, errorMessage = "App config update failed: $err")
                    return@launch
                }
                val obj = JSONObject(body)
                val cfgObj = obj.optJSONObject("appConfig") ?: obj
                val updated = com.example.data.AppUpdateManager.parseConfig(cfgObj)
                com.example.data.AppUpdateManager.applyRemoteConfig(appContextRef, updated)
                _state.value = _state.value.copy(
                    isMutating = false,
                    appConfig = updated,
                    statusMessage = "App settings & update alert saved live.",
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isMutating = false,
                    errorMessage = "App config update error: ${e.localizedMessage ?: "Network error"}",
                )
            }
        }
    }

    private fun parseAiSnapshot(json: JSONObject): AiManagementSnapshot {
        val statsObj = json.optJSONObject("stats") ?: JSONObject()
        val cfgObj = json.optJSONObject("config") ?: JSONObject()
        val providersArr = json.optJSONArray("providers")
        val modelsObj = json.optJSONObject("availableModels") ?: JSONObject()
        val catalogArr = json.optJSONArray("paidUpgradeCatalog")
        val cdObj = json.optJSONObject("activeCooldowns") ?: JSONObject()

        val providers = buildList {
            if (providersArr != null) {
                for (i in 0 until providersArr.length()) {
                    val o = providersArr.optJSONObject(i) ?: continue
                    add(
                        AiProviderStatus(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            configured = o.optBoolean("configured", false),
                            enabled = o.optBoolean("enabled", false),
                            tier = o.optString("tier"),
                            activeModel = o.optString("activeModel"),
                            freeLimitSummary = o.optString("freeLimitSummary"),
                            requests = o.optInt("requests", 0),
                            success = o.optInt("success", 0),
                            failed = o.optInt("failed", 0),
                            avgLatencyMs = o.optInt("avgLatencyMs", 0),
                            lastError = o.optString("lastError"),
                            statusLabel = o.optString("statusLabel"),
                            apiKeyUrl = o.optString("apiKeyUrl"),
                            apiSecretName = o.optString("apiSecretName"),
                        )
                    )
                }
            }
        }

        val groqModels = buildList {
            val arr = modelsObj.optJSONArray("groq")
            if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
        }
        val openRouterModels = buildList {
            val arr = modelsObj.optJSONArray("openrouter")
            if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
        }
        val modelQuotasArr = json.optJSONArray("modelQuotas")
        val serviceMetersArr = json.optJSONArray("serviceMeters")
        val disabledModelsArr = cfgObj.optJSONArray("disabledModels")
        val disabledProvidersArr = cfgObj.optJSONArray("disabledProviders")
        val disabledProviders = buildList {
            if (disabledProvidersArr != null) {
                for (i in 0 until disabledProvidersArr.length()) {
                    val s = disabledProvidersArr.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }
        }

        val modelQuotas = buildList {
            if (modelQuotasArr != null) {
                for (i in 0 until modelQuotasArr.length()) {
                    val o = modelQuotasArr.optJSONObject(i) ?: continue
                    add(
                        AiModelQuotaStatus(
                            key = o.optString("key"),
                            provider = o.optString("provider"),
                            model = o.optString("model"),
                            displayName = o.optString("displayName"),
                            capability = o.optString("capability"),
                            configured = o.optBoolean("configured", false),
                            enabled = o.optBoolean("enabled", true),
                            isActivePrimary = o.optBoolean("isActivePrimary", false),
                            usedToday = o.optInt("usedToday", 0),
                            dailyFreeLimit = o.optInt("dailyFreeLimit", 0),
                            remainingToday = o.optInt("remainingToday", 0),
                            usedMonth = o.optInt("usedMonth", 0),
                            percentUsed = o.optInt("percentUsed", 0),
                            rpmLimit = o.optInt("rpmLimit", 0),
                            tpmLimit = o.optInt("tpmLimit", 0),
                            resetHint = o.optString("resetHint"),
                            whenPaidStarts = o.optString("whenPaidStarts"),
                            inCooldown = o.optBoolean("inCooldown", false),
                            levelStatus = o.optString("levelStatus", "OK"),
                            lastError = o.optString("lastError"),
                            bestFor = o.optString("bestFor"),
                            taskHint = o.optString("taskHint"),
                            apiKeyUrl = o.optString("apiKeyUrl"),
                            apiSecretName = o.optString("apiSecretName"),
                            onlineUsersCount = o.optInt("onlineUsersCount", 0),
                            activeUsersCount = o.optInt("activeUsersCount", 0),
                        )
                    )
                }
            }
        }

        val serviceMeters = buildList {
            if (serviceMetersArr != null) {
                for (i in 0 until serviceMetersArr.length()) {
                    val o = serviceMetersArr.optJSONObject(i) ?: continue
                    add(
                        FreeServiceMeter(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            category = o.optString("category"),
                            freeLimit = o.optString("freeLimit"),
                            whenPaidStarts = o.optString("whenPaidStarts"),
                            url = o.optString("url"),
                            usedToday = o.optInt("usedToday", 0),
                            dailyLimit = o.optInt("dailyLimit", 0),
                            percentUsed = o.optInt("percentUsed", 0),
                            status = o.optString("status", "FREE_ACTIVE"),
                        )
                    )
                }
            }
        }

        val disabledModels = buildList {
            if (disabledModelsArr != null) {
                for (i in 0 until disabledModelsArr.length()) add(disabledModelsArr.optString(i))
            }
        }

        val catalog = buildList {
            if (catalogArr != null) {
                for (i in 0 until catalogArr.length()) {
                    val o = catalogArr.optJSONObject(i) ?: continue
                    add(
                        PaidUpgradeItem(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            category = o.optString("category"),
                            freePlan = o.optString("freePlan"),
                            estimatedCost = o.optString("estimatedCost"),
                            monthlyBudgetHint = o.optString("monthlyBudgetHint"),
                            apiKeyName = o.optString("apiKeyName"),
                            whyNeeded = o.optString("whyNeeded"),
                            url = o.optString("url"),
                        )
                    )
                }
            }
        }

        val healthSummaryObj = json.optJSONObject("healthSummary") ?: JSONObject()
        val diagArr = healthSummaryObj.optJSONArray("diagnoses")
        val diagnoses = buildList {
            if (diagArr != null) {
                for (i in 0 until diagArr.length()) {
                    val o = diagArr.optJSONObject(i) ?: continue
                    add(
                        AiHealthDiagnosis(
                            target = o.optString("target"),
                            displayName = o.optString("displayName"),
                            status = o.optString("status", "NEEDS_KEY"),
                            detail = o.optString("detail"),
                            fix = o.optString("fix"),
                            apiKeyUrl = o.optString("apiKeyUrl"),
                            apiSecretName = o.optString("apiSecretName"),
                            enabled = o.optBoolean("enabled", o.optString("status") != "PAUSED"),
                        )
                    )
                }
            }
        }
        val healthSummary = AiOverallHealth(
            overallHealthy = healthSummaryObj.optBoolean("overallHealthy", false),
            workingCount = healthSummaryObj.optInt("workingCount", 0),
            issueCount = healthSummaryObj.optInt("issueCount", 0),
            needsKeyCount = healthSummaryObj.optInt("needsKeyCount", 0),
            pausedCount = healthSummaryObj.optInt("pausedCount", 0),
            summaryLine = healthSummaryObj.optString("summaryLine"),
            diagnoses = diagnoses,
        )

        val elObj = json.optJSONObject("elevenLabs") ?: JSONObject()
        val elevenLabs = ElevenLabsStatus(
            configured = elObj.optBoolean("configured", false),
            enabled = elObj.optBoolean("enabled", cfgObj.optBoolean("elevenLabsEnabled", true)),
            voiceId = elObj.optString("voiceId"),
            usedMonthChars = elObj.optInt("usedMonthChars", 0),
            monthlyCharLimit = elObj.optInt("monthlyCharLimit", cfgObj.optInt("elevenLabsMonthlyCharLimit", 10_000)),
            remainingChars = elObj.optInt("remainingChars", 10_000),
            percentUsed = elObj.optInt("percentUsed", 0),
            requests = elObj.optInt("requests", 0),
            lastError = elObj.optString("lastError"),
            levelStatus = elObj.optString("levelStatus", "NEEDS_KEY"),
            statusLabel = elObj.optString("statusLabel", "NEEDS ELEVENLABS_API_KEY"),
            bestFor = elObj.optString("bestFor", "Studio Hindi Voice"),
            taskHint = elObj.optString("taskHint", "Strictly capped at 10,000 free chars/month; falls back to Android TTS."),
            whenPaidStarts = elObj.optString("whenPaidStarts", "Locked FREE: stops at 10,000 chars/month so ₹0 is ever billed."),
            apiKeyUrl = elObj.optString("apiKeyUrl", "https://elevenlabs.io/app/settings/api-keys"),
            apiSecretName = elObj.optString("apiSecretName", "ELEVENLABS_API_KEY"),
        )

        val liveSummaryObj = json.optJSONObject("liveUsersSummary") ?: JSONObject()
        val liveBreakdown = parseModelBreakdown(liveSummaryObj.optJSONArray("modelBreakdown"))

        return AiManagementSnapshot(
            freeOnlyLock = json.optBoolean("freeOnlyLock", true),
            monthlyBudgetLimitInr = json.optInt("monthlyBudgetLimitInr", cfgObj.optInt("monthlyBudgetLimitInr", 0)),
            budgetAlertPercent = json.optInt("budgetAlertPercent", cfgObj.optInt("budgetAlertPercent", 80)),
            stats = AiRouterStats(
                totalRequests = statsObj.optInt("totalRequests", 0),
                successRequests = statsObj.optInt("successRequests", 0),
                failedRequests = statsObj.optInt("failedRequests", 0),
                cacheHits = statsObj.optInt("cacheHits", 0),
                todayRequests = statsObj.optInt("todayRequests", 0),
                estimatedCostInr = json.optInt("estimatedCostInr", 0),
            ),
            config = AiRouterConfig(
                groqEnabled = cfgObj.optBoolean("groqEnabled", true),
                groqFastModel = cfgObj.optString("groqFastModel", "openai/gpt-oss-20b"),
                groqReasoningModel = cfgObj.optString("groqReasoningModel", "openai/gpt-oss-120b"),
                groqGeneralModel = cfgObj.optString("groqGeneralModel", "qwen/qwen3-32b"),
                openRouterEnabled = cfgObj.optBoolean("openRouterEnabled", true),
                openRouterTextModel = cfgObj.optString("openRouterTextModel", "openrouter/free"),
                openRouterVisionModel = cfgObj.optString("openRouterVisionModel", "nvidia/nemotron-3.5-super-vl:free"),
                disabledModels = disabledModels,
                disabledProviders = disabledProviders,
                elevenLabsEnabled = cfgObj.optBoolean("elevenLabsEnabled", true),
                elevenLabsMonthlyCharLimit = cfgObj.optInt("elevenLabsMonthlyCharLimit", 10_000),
                cacheEnabled = cfgObj.optBoolean("cacheEnabled", true),
                crossCheckEnabled = cfgObj.optBoolean("crossCheckEnabled", false),
                dailyUserLimit = cfgObj.optInt("dailyUserLimit", 40),
                monthlyUserLimit = cfgObj.optInt("monthlyUserLimit", 800),
                monthlyBudgetLimitInr = cfgObj.optInt("monthlyBudgetLimitInr", 0),
                budgetAlertPercent = cfgObj.optInt("budgetAlertPercent", 80),
            ),
            healthSummary = healthSummary,
            elevenLabs = elevenLabs,
            providers = providers,
            modelQuotas = modelQuotas,
            serviceMeters = serviceMeters,
            groqModels = groqModels,
            openRouterModels = openRouterModels,
            paidUpgradeCatalog = catalog,
            activeCooldownCount = cdObj.length(),
            cloudflareSecretsUrl = json.optString("cloudflareSecretsUrl", "https://dash.cloudflare.com/?to=/:account/workers-and-pages"),
            onlineUsersCount = liveSummaryObj.optInt("onlineUsersCount", 0),
            totalTrackedUsers = liveSummaryObj.optInt("totalTrackedUsers", 0),
            modelBreakdown = liveBreakdown,
        )
    }

    private fun parseModelBreakdown(arr: org.json.JSONArray?): List<ModelUserCount> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("modelKey")
                if (key.isBlank()) continue
                add(
                    ModelUserCount(
                        modelKey = key,
                        modelLabel = o.optString("modelLabel", key),
                        onlineCount = o.optInt("onlineCount", 0),
                        totalUsers = o.optInt("totalUsers", 0),
                    ),
                )
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(statusMessage = null, errorMessage = null)
    }

    private fun httpRequest(
        urlStr: String,
        method: String,
        bodyJson: String?,
        bearerToken: String?,
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (bodyJson != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
            return code to body
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseSummary(json: JSONObject): AdminSummary {
        val statsObj = json.optJSONObject("stats") ?: JSONObject()
        val rzpObj = json.optJSONObject("razorpaySummary") ?: JSONObject()
        val rzpArr = json.optJSONArray("razorpayPayments")
        val funnelObj = json.optJSONObject("funnelStats") ?: JSONObject()
        val reasonsObj = funnelObj.optJSONObject("topUnpaidReasons") ?: JSONObject()
        val healthObj = json.optJSONObject("health") ?: JSONObject()
        val srcObj = json.optJSONObject("trafficSources") ?: JSONObject()
        val alertsArr = json.optJSONArray("alerts")
        val usersArr = json.optJSONArray("users")
        val webMetricsObj = json.optJSONObject("webMetrics") ?: JSONObject()
        val activityFeedArr = json.optJSONArray("activityFeed")

        val webMetrics = WebsiteMetrics(
            pageOpens = webMetricsObj.optInt("pageOpens", 0),
            formSubmissions = webMetricsObj.optInt("formSubmissions", 0),
            pricingViews = webMetricsObj.optInt("pricingViews", 0),
            downloadClicks = webMetricsObj.optInt("downloadClicks", 0),
            whatsappClicks = webMetricsObj.optInt("whatsappClicks", 0),
            callClicks = webMetricsObj.optInt("callClicks", 0),
            guideStarts = webMetricsObj.optInt("guideStarts", 0),
            guideCompletes = webMetricsObj.optInt("guideCompletes", 0),
            feedbackClicks = webMetricsObj.optInt("feedbackClicks", 0),
            updatedAtMs = webMetricsObj.optLong("updatedAtMs", 0L),
        )

        val activityFeed = buildList {
            if (activityFeedArr != null) {
                for (i in 0 until activityFeedArr.length()) {
                    val o = activityFeedArr.optJSONObject(i) ?: continue
                    add(
                        AdminActivityEvent(
                            id = o.optString("id"),
                            tsMs = o.optLong("tsMs", 0L),
                            platform = o.optString("platform", "APP"),
                            category = o.optString("category", "APP"),
                            actorName = o.optString("actorName", "Visitor"),
                            actorId = o.optString("actorId"),
                            screen = o.optString("screen"),
                            action = o.optString("action"),
                            detail = o.optString("detail"),
                            source = o.optString("source", "website"),
                            appVersion = o.optString("appVersion"),
                        )
                    )
                }
            }
        }

        val sourcesMap = buildMap<String, Int> {
            val keys = srcObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, srcObj.optInt(k, 0))
            }
        }

        val topReasonsMap = buildMap<String, Int> {
            val keys = reasonsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, reasonsObj.optInt(k, 0))
            }
        }

        val alerts = buildList {
            if (alertsArr != null) {
                for (i in 0 until alertsArr.length()) {
                    val o = alertsArr.optJSONObject(i) ?: continue
                    add(
                        AdminAlertItem(
                            id = o.optString("id"),
                            feature = o.optString("feature", "App"),
                            severity = o.optString("severity", "ERROR"),
                            message = o.optString("message"),
                            suggestedFix = o.optString("suggestedFix"),
                            count = o.optInt("count", 1),
                            firstSeenMs = o.optLong("firstSeenMs", 0L),
                            lastSeenMs = o.optLong("lastSeenMs", 0L),
                            appVersion = o.optString("appVersion"),
                            lastUserEmail = o.optString("lastUserEmail"),
                            resolved = o.optBoolean("resolved", false),
                            resolvedAtMs = o.optLong("resolvedAtMs", 0L),
                            resolvedReason = o.optString("resolvedReason"),
                        )
                    )
                }
            }
        }

        val razorpayPayments = buildList {
            if (rzpArr != null) {
                for (i in 0 until rzpArr.length()) {
                    val o = rzpArr.optJSONObject(i) ?: continue
                    add(
                        RazorpayPaymentEntry(
                            paymentId = o.optString("paymentId"),
                            amountInr = o.optInt("amountInr", 0),
                            netAmountInr = o.optInt("netAmountInr", o.optInt("amountInr", 0)),
                            refundedInr = o.optInt("refundedInr", 0),
                            isRefunded = o.optBoolean("isRefunded", false),
                            planLabel = o.optString("planLabel"),
                            status = o.optString("status", "captured"),
                            method = o.optString("method"),
                            email = o.optString("email"),
                            phone = o.optString("phone"),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                            matchedUserEmail = o.optString("matchedUserEmail"),
                            matchedUserName = o.optString("matchedUserName"),
                        )
                    )
                }
            }
        }

        val users = buildList {
            if (usersArr != null) {
                for (i in 0 until usersArr.length()) {
                    val o = usersArr.optJSONObject(i) ?: continue
                    add(
                        AdminUserEntry(
                            email = o.optString("email"),
                            displayName = o.optString("displayName"),
                            source = o.optString("source", "unknown"),
                            appVersion = o.optString("appVersion"),
                            status = o.optString("status", "NO_PAYMENT"),
                            plan = o.optString("plan", "Not Paid"),
                            expiresAtMs = o.optLong("expiresAtMs", 0L),
                            firstSeenMs = o.optLong("firstSeenMs", 0L),
                            lastSeenMs = o.optLong("lastSeenMs", 0L),
                            paymentId = o.optString("paymentId"),
                            subSource = o.optString("subSource"),
                            originalPaymentSource = o.optString("originalPaymentSource"),
                            amountPaidInr = o.optInt("amountPaidInr", 0),
                            isVerifiedRazorpayPayment = o.optBoolean("isVerifiedRazorpayPayment", false),
                            isManualGrant = o.optBoolean("isManualGrant", false),
                            verificationLabel = o.optString("verificationLabel", "UNPAID"),
                            platform = o.optString("platform", "APP"),
                            lastScreen = o.optString("lastScreen"),
                            lastAction = o.optString("lastAction"),
                            unpaidReason = o.optString("unpaidReason"),
                            unpaidFeedback = o.optString("unpaidFeedback"),
                            phone = o.optString("phone"),
                            phoneCapturedAtMs = o.optLong("phoneCapturedAtMs", 0L),
                            city = o.optString("city"),
                            contactEmail = o.optString("contactEmail"),
                            checkoutAttempts = o.optInt("checkoutAttempts", 0),
                            paywallViews = o.optInt("paywallViews", 0),
                            isAnonymousVisitor = o.optBoolean("isAnonymousVisitor", false),
                            canUnpause = o.optBoolean("canUnpause", false),
                            pausedRemainingDays = o.optInt("pausedRemainingDays", 0),
                            blocked = o.optBoolean("blocked", false),
                            blockReason = o.optString("blockReason"),
                            isOnline = o.optBoolean("isOnline", false),
                            liveStatusLabel = o.optString("liveStatusLabel"),
                            journeyStage = o.optString("journeyStage"),
                            activeAiModel = o.optString("activeAiModel"),
                            activeAiModelLabel = o.optString("activeAiModelLabel"),
                            history = buildList {
                                val hArr = o.optJSONArray("history")
                                if (hArr != null) {
                                    for (j in 0 until hArr.length()) {
                                        val h = hArr.optJSONObject(j) ?: continue
                                        add(
                                            UserJourneyStep(
                                                tsMs = h.optLong("tsMs", 0L),
                                                platform = h.optString("platform", "APP"),
                                                screen = h.optString("screen"),
                                                action = h.optString("action"),
                                                detail = h.optString("detail"),
                                            )
                                        )
                                    }
                                }
                            },
                        )
                    )
                }
            }
        }

        val realRev = statsObj.optInt("realRevenueInr", statsObj.optInt("estimatedRevenueInr", 0))
        return AdminSummary(
            generatedAtMs = json.optLong("generatedAtMs", 0L),
            stats = AdminStats(
                totalUsers = statsObj.optInt("totalUsers", 0),
                activePaidTotal = statsObj.optInt("activePaidTotal", 0),
                trialActiveCount = statsObj.optInt("trialActiveCount", 0),
                trialExpiredChurnedCount = statsObj.optInt("trialExpiredChurnedCount", 0),
                monthlyPaidCount = statsObj.optInt("monthlyPaidCount", 0),
                manualGrantActiveCount = statsObj.optInt("manualGrantActiveCount", 0),
                neverPaidCount = statsObj.optInt("neverPaidCount", 0),
                revokedCount = statsObj.optInt("revokedCount", 0),
                estimatedRevenueInr = realRev,
                realRevenueInr = realRev,
            ),
            razorpaySummary = RazorpaySummary(
                synced = rzpObj.optBoolean("synced", false),
                syncError = rzpObj.optString("syncError"),
                capturedCount = rzpObj.optInt("capturedCount", 0),
                capturedTrialCount = rzpObj.optInt("capturedTrialCount", 0),
                capturedMonthlyCount = rzpObj.optInt("capturedMonthlyCount", 0),
                refundedCount = rzpObj.optInt("refundedCount", 0),
                capturedRevenueInr = rzpObj.optInt("capturedRevenueInr", 0),
                checkedAtMs = rzpObj.optLong("checkedAtMs", 0L),
            ),
            razorpayPayments = razorpayPayments,
            funnelStats = UnpaidFunnelStats(
                appUsers = funnelObj.optInt("appUsers", 0),
                webVisitors = funnelObj.optInt("webVisitors", 0),
                bothPlatforms = funnelObj.optInt("bothPlatforms", 0),
                openedCheckoutUnpaid = funnelObj.optInt("openedCheckoutUnpaid", 0),
                viewedPaywallUnpaid = funnelObj.optInt("viewedPaywallUnpaid", 0),
                pausedUsers = funnelObj.optInt("pausedUsers", statsObj.optInt("revokedCount", 0)),
                blockedUsers = funnelObj.optInt("blockedUsers", 0),
                ghostAppVisitors = funnelObj.optInt("ghostAppVisitors", 0),
                webDropoffs = funnelObj.optInt("webDropoffs", 0),
                realUsersCount = funnelObj.optInt("realUsersCount", 0),
                onlineUsers = funnelObj.optInt("onlineUsers", 0),
                onlineAppUsers = funnelObj.optInt("onlineAppUsers", 0),
                onlineWebVisitors = funnelObj.optInt("onlineWebVisitors", 0),
                contactsCollected = funnelObj.optInt("contactsCollected", 0),
                modelUsersSummary = parseModelBreakdown(funnelObj.optJSONArray("modelUsersSummary")),
                topUnpaidReasons = topReasonsMap,
            ),
            trafficSources = sourcesMap,
            health = AdminHealth(
                kv = healthObj.optBoolean("kv", false),
                webhookSecret = healthObj.optBoolean("webhookSecret", false),
                razorpayApi = healthObj.optBoolean("razorpayApi", false),
                allHealthy = healthObj.optBoolean("allHealthy", false),
                checkedAtMs = healthObj.optLong("checkedAtMs", 0L),
            ),
            unresolvedAlertCount = json.optInt("unresolvedAlertCount", 0),
            alerts = alerts,
            webMetrics = webMetrics,
            activityFeed = activityFeed,
            users = users,
        )
    }
}
