package com.example.billing

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.example.admin.AdminMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

enum class SubscriptionPhase {
    TRIAL_OFFER,   // New user: show ₹10 for 10 days trial screen
    ACTIVE,        // Active verified trial or monthly plan
    RENEWAL_DUE,   // 10-day trial finished (or plan expired): auto-show ₹100 / month screen
}

data class SubscriptionUiState(
    val isConnected: Boolean = false,
    val isSubscribed: Boolean = false,
    val isPending: Boolean = false,
    val isLoading: Boolean = false,
    val hasUsedTrial: Boolean = false,
    val phase: SubscriptionPhase = SubscriptionPhase.TRIAL_OFFER,
    val daysRemaining: Int = 0,
    val activePlanLabel: String = "Trial Required",
    val introPriceText: String = "₹10 for 10 days",
    val recurringPriceText: String = "₹100 / month",
    val hasIntroOffer: Boolean = true,
    val checkoutConfigured: Boolean = false,
    val verifyConfigured: Boolean = false,
    val expiresAtMs: Long = 0L,
    val savedIdentifier: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Direct Website APK Subscription Manager (NO Google Play Console / NO Play Billing fee).
 *
 * Uses configurable HTTPS payment gateway URLs injected via BuildConfig (from .env / GitHub Secrets):
 * - SUBSCRIPTION_CHECKOUT_URL: Hosted Razorpay / Cashfree / PhonePe PG checkout link
 *   (₹10 for 10 days trial → ₹100/month auto-renewing via UPI AutoPay, Card, Net Banking).
 * - PAYMENT_VERIFY_URL: Server endpoint returning JSON:
 *   { "active": true|false, "plan": "...", "expiresAtMs": <epochMillis>, "trialUsed": true|false }
 *
 * Automatic phase transition:
 * - First-time user -> TRIAL_OFFER (₹10 for 10 days)
 * - Verified active payment -> ACTIVE (shows remaining days)
 * - After 10 days expire (locally or confirmed via server trialUsed=true) -> RENEWAL_DUE (₹100 / month)
 *
 * Security: No private payment secrets are ever bundled inside the APK, and there is no
 * client-side fake unlock button — entitlement is granted only when PAYMENT_VERIFY_URL
 * confirms an active, unexpired subscription.
 */
class BillingManager(context: Context) {

    private val appContext = context.applicationContext ?: context
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val checkoutUrl: String = BuildConfig.SUBSCRIPTION_CHECKOUT_URL.trim()
        .takeIf { it.startsWith("https://", ignoreCase = true) }
        .orEmpty()

    private val monthlyCheckoutUrl: String = BuildConfig.MONTHLY_CHECKOUT_URL.trim()
        .takeIf { it.startsWith("https://", ignoreCase = true) }
        ?: DEFAULT_MONTHLY_CHECKOUT_URL

    private val verifyUrl: String = BuildConfig.PAYMENT_VERIFY_URL.trim()
        .takeIf { it.startsWith("https://", ignoreCase = true) }
        .orEmpty()

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<SubscriptionUiState> = _state.asStateFlow()

    private fun computePhase(active: Boolean, trialUsed: Boolean): SubscriptionPhase = when {
        active -> SubscriptionPhase.ACTIVE
        trialUsed -> SubscriptionPhase.RENEWAL_DUE
        else -> SubscriptionPhase.TRIAL_OFFER
    }

    private fun computeDaysRemaining(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): Int {
        if (expiresAtMs <= nowMs) return 0
        val diff = expiresAtMs - nowMs
        return ceil(diff.toDouble() / DAY_MS.toDouble()).toInt().coerceAtLeast(1)
    }

    private fun loadInitialState(): SubscriptionUiState {
        val now = System.currentTimeMillis()
        val savedExpiry = prefs.getLong(KEY_EXPIRES_AT_MS, 0L)
        val savedId = prefs.getString(KEY_IDENTIFIER, "").orEmpty()
        val trialUsed = prefs.getBoolean(KEY_TRIAL_USED, false) || savedExpiry > 0L
        val active = savedExpiry > now
        val phase = computePhase(active = active, trialUsed = trialUsed)
        val daysLeft = if (active) computeDaysRemaining(savedExpiry, now) else 0
        val plan = if (active) {
            prefs.getString(KEY_PLAN_LABEL, "Prof. NEET Pro").orEmpty().ifBlank { "Prof. NEET Pro" }
        } else if (phase == SubscriptionPhase.RENEWAL_DUE) {
            "Monthly Recharge Due"
        } else {
            "Trial Required"
        }
        return SubscriptionUiState(
            isConnected = checkoutUrl.isNotEmpty() && verifyUrl.isNotEmpty(),
            isSubscribed = active,
            hasUsedTrial = trialUsed,
            phase = phase,
            daysRemaining = daysLeft,
            hasIntroOffer = phase == SubscriptionPhase.TRIAL_OFFER,
            activePlanLabel = plan,
            expiresAtMs = savedExpiry,
            savedIdentifier = savedId,
            checkoutConfigured = checkoutUrl.isNotEmpty(),
            verifyConfigured = verifyUrl.isNotEmpty(),
            statusMessage = when {
                active && daysLeft == 1 -> "$plan active • 1 day left (until ${formatDate(savedExpiry)})"
                active -> "$plan active • $daysLeft days left (until ${formatDate(savedExpiry)})"
                phase == SubscriptionPhase.RENEWAL_DUE -> "Your 10-day trial has ended. Recharge ₹100/month to continue."
                checkoutUrl.isEmpty() -> "Direct UPI / Card checkout link is not connected in this APK yet."
                else -> null
            },
        )
    }

    fun startConnection() {
        refreshCatalogAndPurchases()
    }

    /**
     * Re-checks local expiry clock immediately so the app automatically switches from
     * ACTIVE -> RENEWAL_DUE (₹100/month screen) the moment the 10-day trial finishes.
     */
    fun checkExpiryNow() {
        val now = System.currentTimeMillis()
        val savedExpiry = prefs.getLong(KEY_EXPIRES_AT_MS, 0L)
        val trialUsed = prefs.getBoolean(KEY_TRIAL_USED, false) || savedExpiry > 0L
        val active = savedExpiry > now
        val phase = computePhase(active = active, trialUsed = trialUsed)
        val daysLeft = if (active) computeDaysRemaining(savedExpiry, now) else 0
        val current = _state.value
        if (current.isSubscribed != active || current.phase != phase || current.daysRemaining != daysLeft) {
            _state.value = current.copy(
                isSubscribed = active,
                hasUsedTrial = trialUsed,
                phase = phase,
                daysRemaining = daysLeft,
                hasIntroOffer = phase == SubscriptionPhase.TRIAL_OFFER,
                expiresAtMs = savedExpiry,
                activePlanLabel = when {
                    active -> prefs.getString(KEY_PLAN_LABEL, "Prof. NEET Pro").orEmpty().ifBlank { "Prof. NEET Pro" }
                    phase == SubscriptionPhase.RENEWAL_DUE -> "Monthly Recharge Due"
                    else -> "Trial Required"
                },
                statusMessage = when {
                    active && daysLeft == 1 -> "Active • 1 day left (until ${formatDate(savedExpiry)})"
                    active -> "Active • $daysLeft days left (until ${formatDate(savedExpiry)})"
                    phase == SubscriptionPhase.RENEWAL_DUE -> "Your 10-day trial has ended. Recharge ₹100/month to continue."
                    else -> current.statusMessage
                },
            )
        }
    }

    /**
     * Called right after Google Sign-In succeeds so the user's verified email
     * auto-prefills the verification box and silently restores any active plan or expired-trial state.
     */
    fun onAccountVerified(identifier: String) {
        val cleaned = identifier.trim()
        if (cleaned.isEmpty()) return
        val existingId = prefs.getString(KEY_IDENTIFIER, "").orEmpty()
        if (existingId.isBlank()) {
            prefs.edit { putString(KEY_IDENTIFIER, cleaned) }
            _state.value = _state.value.copy(savedIdentifier = cleaned)
        }
        if (verifyUrl.isNotEmpty()) {
            verifySubscription(cleaned, silent = true)
        }
    }

    /**
     * Compatibility helper for phone-based verification.
     */
    fun onPhoneVerified(phone10Digits: String) {
        val cleaned = phone10Digits.filter { it.isDigit() }.takeLast(10)
        if (cleaned.length == 10) onAccountVerified(cleaned)
    }

    /**
     * Clears local unlocked session when the user signs out to switch phone numbers.
     * Server-side KV still enforces trialUsed per verified phone number.
     */
    fun clearOnSignOut() {
        prefs.edit {
            remove(KEY_EXPIRES_AT_MS)
            remove(KEY_PLAN_LABEL)
            remove(KEY_IDENTIFIER)
            remove(KEY_TRIAL_USED)
        }
        _state.value = loadInitialState()
    }

    fun refreshCatalogAndPurchases() {
        checkExpiryNow()
        val savedId = prefs.getString(KEY_IDENTIFIER, "").orEmpty()
        _state.value = _state.value.copy(
            isConnected = checkoutUrl.isNotEmpty() && verifyUrl.isNotEmpty(),
            checkoutConfigured = checkoutUrl.isNotEmpty(),
            verifyConfigured = verifyUrl.isNotEmpty(),
        )
        if (savedId.isNotBlank() && verifyUrl.isNotEmpty()) {
            verifySubscription(savedId, silent = true)
        }
    }

    fun restorePurchases() {
        val savedId = prefs.getString(KEY_IDENTIFIER, "").orEmpty()
        if (savedId.isBlank()) {
            _state.value = _state.value.copy(
                errorMessage = "Enter the Email, Phone, or Payment ID used during payment, then tap Verify."
            )
            return
        }
        verifySubscription(savedId, silent = false)
    }

    fun openCheckout(context: Context) {
        val isRenewal = _state.value.phase == SubscriptionPhase.RENEWAL_DUE
        val targetUrl = if (isRenewal) monthlyCheckoutUrl else checkoutUrl
        if (targetUrl.isEmpty()) {
            _state.value = _state.value.copy(
                errorMessage = "Payment link is not set yet. Add SUBSCRIPTION_CHECKOUT_URL (Razorpay/Cashfree link) in GitHub Secrets and rebuild the APK."
            )
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            _state.value = _state.value.copy(
                statusMessage = if (isRenewal) {
                    "After completing your ₹100/month recharge, return here and tap Verify Payment."
                } else {
                    "After completing your ₹10 trial payment, return here and tap Verify Payment."
                },
                errorMessage = null,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open checkout URL", e)
            _state.value = _state.value.copy(
                errorMessage = "Could not open browser for payment. Please check your device browser."
            )
        }
    }

    fun verifySubscription(rawIdentifier: String, silent: Boolean = false) {
        val identifier = rawIdentifier.trim()
        if (identifier.isEmpty()) {
            if (!silent) {
                _state.value = _state.value.copy(
                    errorMessage = "Please enter the Email, Phone number, or Payment ID used for checkout."
                )
            }
            return
        }
        if (verifyUrl.isEmpty()) {
            if (!silent) {
                _state.value = _state.value.copy(
                    errorMessage = "Payment verification server is not connected yet. Set PAYMENT_VERIFY_URL in GitHub Secrets and rebuild the APK."
                )
            }
            return
        }

        prefs.edit { putString(KEY_IDENTIFIER, identifier) }
        if (!silent) {
            _state.value = _state.value.copy(
                isLoading = true,
                savedIdentifier = identifier,
                statusMessage = null,
                errorMessage = null,
            )
        }

        scope.launch {
            var conn: HttpURLConnection? = null
            try {
                val url = URL(verifyUrl)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                }
                val payload = JSONObject().apply {
                    put("identifier", identifier)
                    put("packageName", appContext.packageName)
                }.toString()
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()

                if (code !in 200..299) {
                    AdminMonitor.reportIssue("Payment Verify", "HTTP $code while verifying payment", "ERROR")
                    if (!silent) {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            errorMessage = "Payment verification failed (HTTP $code). Please retry in a moment.",
                        )
                    }
                    return@launch
                }

                val now = System.currentTimeMillis()
                val json = JSONObject(body)
                val active = json.optBoolean("active", false)
                val expiresAtMs = json.optLong("expiresAtMs", 0L)
                val serverTrialUsed = json.optBoolean("trialUsed", false)
                val planName = json.optString("plan", "Prof. NEET Pro").ifBlank { "Prof. NEET Pro" }
                val message = json.optString("message", "").trim()

                val previouslyUsedTrial = prefs.getBoolean(KEY_TRIAL_USED, false) ||
                    prefs.getLong(KEY_EXPIRES_AT_MS, 0L) > 0L

                if (active && expiresAtMs > now) {
                    val daysLeft = computeDaysRemaining(expiresAtMs, now)
                    prefs.edit {
                        putLong(KEY_EXPIRES_AT_MS, expiresAtMs)
                        putString(KEY_PLAN_LABEL, planName)
                        putString(KEY_IDENTIFIER, identifier)
                        putBoolean(KEY_TRIAL_USED, true)
                    }
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isSubscribed = true,
                        isPending = false,
                        hasUsedTrial = true,
                        phase = SubscriptionPhase.ACTIVE,
                        daysRemaining = daysLeft,
                        hasIntroOffer = false,
                        expiresAtMs = expiresAtMs,
                        activePlanLabel = planName,
                        statusMessage = message.ifBlank { "$planName active • $daysLeft days left (until ${formatDate(expiresAtMs)})." },
                        errorMessage = null,
                    )
                } else {
                    val trialUsed = previouslyUsedTrial || serverTrialUsed
                    val nextPhase = computePhase(active = false, trialUsed = trialUsed)
                    prefs.edit {
                        putLong(KEY_EXPIRES_AT_MS, 0L)
                        putBoolean(KEY_TRIAL_USED, trialUsed)
                    }
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isSubscribed = false,
                        hasUsedTrial = trialUsed,
                        phase = nextPhase,
                        daysRemaining = 0,
                        hasIntroOffer = nextPhase == SubscriptionPhase.TRIAL_OFFER,
                        expiresAtMs = 0L,
                        activePlanLabel = if (trialUsed) "Monthly Recharge Due" else "Trial Required",
                        statusMessage = if (trialUsed) {
                            "Your 10-day trial has ended. Recharge ₹100/month to continue."
                        } else {
                            null
                        },
                        errorMessage = if (silent) null else message.ifBlank {
                            if (trialUsed) {
                                "No active monthly recharge found yet for '$identifier'. Complete ₹100/month payment to continue."
                            } else {
                                "No active subscription found for '$identifier'. Please complete payment or check your ID."
                            }
                        },
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Subscription verification failed", e)
                if (!silent) {
                    AdminMonitor.reportIssue("Payment Verify", e.localizedMessage ?: "Network error", "WARNING")
                    _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = "Could not reach payment verification server. Check your internet connection.",
                    )
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    /**
     * Strict paid-only access check (NO free plan):
     * - Active verified direct subscription passes.
     * - Debug builds stay unlocked strictly for developer testing inside AI Studio / dev preview.
     */
    fun hasProAccess(): Boolean = _state.value.isSubscribed || BuildConfig.DEBUG

    fun clearTransientMessage() {
        _state.value = _state.value.copy(statusMessage = null, errorMessage = null)
    }

    fun endConnection() {
        scope.cancel()
    }

    private fun formatDate(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochMs))
    }

    companion object {
        private const val TAG = "ProfNeetBilling"
        private const val PREFS_NAME = "prof_neet_billing_prefs"
        private const val KEY_EXPIRES_AT_MS = "verified_expires_at_ms"
        private const val KEY_PLAN_LABEL = "verified_plan_label"
        private const val KEY_IDENTIFIER = "verified_customer_identifier"
        private const val KEY_TRIAL_USED = "trial_already_used"
        private const val DAY_MS = 24L * 60L * 60L * 1000L

        const val DEFAULT_MONTHLY_CHECKOUT_URL = "https://rzp.io/rzp/qnuyJzZG"
        const val WEBSITE_URL = "https://akashsisodiya982-ops.github.io/Neet-worl-/"
        const val SUPPORT_EMAIL = "akashsisodiya982@gmail.com"
        const val SUPPORT_PHONE = "+91 88189 07515"
        const val SUPPORT_WHATSAPP_URL = "https://wa.me/918818907515"
    }
}
