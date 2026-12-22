package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SubscriptionUiState(
    val isConnected: Boolean = false,
    val isSubscribed: Boolean = false,
    val isPending: Boolean = false,
    val isLoading: Boolean = false,
    val activePlanLabel: String = "Trial Required",
    val introPriceText: String = "₹10 for 10 days",
    val recurringPriceText: String = "₹100 / month",
    val hasIntroOffer: Boolean = true,
    val productReady: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Real Google Play Billing subscription manager for Prof. NEET Pro.
 *
 * Paid-only model (no free tier):
 * - Subscription Product ID: prof_neet_pro_monthly
 * - Base Plan ID: monthly-100 (₹100/month, auto-renewing)
 * - Intro Offer ID: intro-10-for-10days (Single payment, ₹10 for 10 days — unlocks all features)
 *
 * Payments collected via Google Play Billing (UPI AutoPay, Cards, Net Banking in India)
 * are automatically paid out to the developer's linked bank account in Play Console.
 */
class BillingManager(context: Context) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext ?: context
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        SubscriptionUiState(
            isSubscribed = prefs.getBoolean(KEY_LAST_VERIFIED_ACTIVE, false),
            activePlanLabel = if (prefs.getBoolean(KEY_LAST_VERIFIED_ACTIVE, false)) {
                "Prof. NEET Pro"
            } else {
                "Trial Required"
            },
        )
    )
    val state: StateFlow<SubscriptionUiState> = _state.asStateFlow()

    private var cachedProductDetails: ProductDetails? = null
    private var selectedOfferToken: String? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            refreshCatalogAndPurchases()
            return
        }
        _state.value = _state.value.copy(isLoading = true, errorMessage = null)
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.value = _state.value.copy(
                            isConnected = true,
                            isLoading = false,
                            errorMessage = null,
                        )
                        refreshCatalogAndPurchases()
                    } else {
                        Log.w(TAG, "Billing setup unavailable: ${result.responseCode} ${result.debugMessage}")
                        _state.value = _state.value.copy(
                            isConnected = false,
                            isLoading = false,
                            productReady = false,
                            statusMessage = "Google Play Billing is unavailable on this install. Please install Prof. NEET from Google Play Store.",
                        )
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.value = _state.value.copy(isConnected = false)
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "BillingClient startConnection failed", e)
            _state.value = _state.value.copy(
                isConnected = false,
                isLoading = false,
                productReady = false,
                statusMessage = "Google Play Billing could not connect on this device.",
            )
        }
    }

    fun refreshCatalogAndPurchases() {
        if (!billingClient.isReady) {
            startConnection()
            return
        }
        querySubscriptionDetails()
        queryActivePurchases(userTriggered = false)
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            _state.value = _state.value.copy(
                statusMessage = "Connecting to Google Play Store to verify your subscription..."
            )
            startConnection()
            return
        }
        queryActivePurchases(userTriggered = true)
    }

    private fun querySubscriptionDetails() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_PRO_MONTHLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryResult ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "queryProductDetails failed: ${billingResult.responseCode} ${billingResult.debugMessage}")
                _state.value = _state.value.copy(
                    productReady = false,
                    statusMessage = "Plan details will load once '$PRODUCT_ID_PRO_MONTHLY' is active in Google Play Console.",
                )
                return@queryProductDetailsAsync
            }

            val details = queryResult.productDetailsList.firstOrNull {
                it.productId == PRODUCT_ID_PRO_MONTHLY
            }
            if (details == null) {
                _state.value = _state.value.copy(
                    productReady = false,
                    statusMessage = "Subscription '$PRODUCT_ID_PRO_MONTHLY' is not yet active in Google Play Console.",
                )
                return@queryProductDetailsAsync
            }

            cachedProductDetails = details
            val offers = details.subscriptionOfferDetails.orEmpty()

            // Prefer the intro trial offer (₹10 for 10 days), otherwise fall back to base plan (₹100/month).
            val preferredOffer = offers.firstOrNull { it.offerId == OFFER_ID_INTRO_10D }
                ?: offers.firstOrNull { it.pricingPhases.pricingPhaseList.size >= 2 }
                ?: offers.firstOrNull { it.basePlanId == BASE_PLAN_MONTHLY }
                ?: offers.firstOrNull()

            selectedOfferToken = preferredOffer?.offerToken

            val phases = preferredOffer?.pricingPhases?.pricingPhaseList.orEmpty()
            val introPhase = if (phases.size >= 2) phases.first() else null
            val recurringPhase = phases.lastOrNull()

            val introLabel = introPhase?.let {
                "${it.formattedPrice} for ${humanPeriod(it.billingPeriod)}"
            } ?: "₹10 for 10 days"

            val recurringLabel = recurringPhase?.let {
                "${it.formattedPrice} / ${humanPeriod(it.billingPeriod)}"
            } ?: "₹100 / month"

            _state.value = _state.value.copy(
                productReady = selectedOfferToken != null,
                hasIntroOffer = introPhase != null,
                introPriceText = introLabel,
                recurringPriceText = recurringLabel,
                statusMessage = null,
                errorMessage = null,
            )
        }
    }

    private fun queryActivePurchases(userTriggered: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                if (userTriggered) {
                    _state.value = _state.value.copy(
                        errorMessage = "Could not verify subscriptions with Google Play (${billingResult.responseCode})."
                    )
                }
                return@queryPurchasesAsync
            }

            val activeSub = purchases.firstOrNull { purchase ->
                purchase.products.contains(PRODUCT_ID_PRO_MONTHLY) &&
                    purchase.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            val pendingSub = purchases.firstOrNull { purchase ->
                purchase.products.contains(PRODUCT_ID_PRO_MONTHLY) &&
                    purchase.purchaseState == Purchase.PurchaseState.PENDING
            }

            if (activeSub != null) {
                handlePurchasedSubscription(activeSub)
                if (userTriggered) {
                    _state.value = _state.value.copy(
                        statusMessage = "Active Prof. NEET Pro subscription restored!",
                        errorMessage = null,
                    )
                }
            } else if (pendingSub != null) {
                _state.value = _state.value.copy(
                    isPending = true,
                    statusMessage = "Your payment is pending confirmation in Google Play.",
                )
            } else {
                saveVerifiedActive(false)
                _state.value = _state.value.copy(
                    isSubscribed = false,
                    isPending = false,
                    activePlanLabel = "Trial Required",
                    statusMessage = if (userTriggered) {
                        "No active subscription found on this Google account."
                    } else {
                        _state.value.statusMessage
                    },
                )
            }
        }
    }

    fun launchSubscriptionFlow(activity: Activity) {
        val details = cachedProductDetails
        val offerToken = selectedOfferToken

        if (!billingClient.isReady || details == null || offerToken.isNullOrBlank()) {
            _state.value = _state.value.copy(
                errorMessage = "Google Play checkout is unavailable on this build. Install from Google Play Store after activating '$PRODUCT_ID_PRO_MONTHLY' in Play Console."
            )
            refreshCatalogAndPurchases()
            return
        }

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()

        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()

        val result = billingClient.launchBillingFlow(activity, billingFlowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK &&
            result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED
        ) {
            _state.value = _state.value.copy(
                errorMessage = "Could not open Google Play checkout (${result.responseCode}). Please retry."
            )
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases.orEmpty().forEach { purchase ->
                    if (purchase.products.contains(PRODUCT_ID_PRO_MONTHLY)) {
                        when (purchase.purchaseState) {
                            Purchase.PurchaseState.PURCHASED -> handlePurchasedSubscription(purchase)
                            Purchase.PurchaseState.PENDING -> {
                                _state.value = _state.value.copy(
                                    isPending = true,
                                    statusMessage = "Payment pending. All features unlock automatically once Google Play confirms payment.",
                                    errorMessage = null,
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.value = _state.value.copy(statusMessage = "Checkout canceled.")
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryActivePurchases(userTriggered = true)
            }

            else -> {
                _state.value = _state.value.copy(
                    errorMessage = "Payment error (${billingResult.responseCode}): ${billingResult.debugMessage.ifBlank { "Please try again." }}"
                )
            }
        }
    }

    private fun handlePurchasedSubscription(purchase: Purchase) {
        if (!purchase.isAcknowledged) {
            val acknowledgeParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(acknowledgeParams) { ackResult ->
                if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    grantProEntitlement("Prof. NEET Pro activated! All features unlocked.")
                } else {
                    Log.w(TAG, "acknowledgePurchase failed: ${ackResult.responseCode} ${ackResult.debugMessage}")
                    _state.value = _state.value.copy(
                        errorMessage = "Payment received, finalizing activation. Tap Restore in a moment."
                    )
                }
            }
        } else {
            grantProEntitlement(null)
        }
    }

    private fun grantProEntitlement(message: String?) {
        saveVerifiedActive(true)
        _state.value = _state.value.copy(
            isSubscribed = true,
            isPending = false,
            activePlanLabel = "Prof. NEET Pro",
            statusMessage = message,
            errorMessage = null,
        )
    }

    private fun saveVerifiedActive(active: Boolean) {
        prefs.edit { putBoolean(KEY_LAST_VERIFIED_ACTIVE, active) }
    }

    /**
     * Strict paid-only access check (NO free plan):
     * - Active Play Store subscribers (₹10 / 10-day trial or ₹100/month plan) pass.
     * - Debug builds stay unlocked strictly for developer testing inside AI Studio / local dev APK.
     * - Release builds strictly require an active Play Store subscription.
     */
    fun hasProAccess(): Boolean = _state.value.isSubscribed || BuildConfig.DEBUG

    fun clearTransientMessage() {
        _state.value = _state.value.copy(statusMessage = null, errorMessage = null)
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }

    private fun humanPeriod(isoPeriod: String): String {
        val match = Regex("P(\\d+)([DWMY])").matchEntire(isoPeriod) ?: return isoPeriod
        val count = match.groupValues[1].toIntOrNull() ?: 1
        val unit = match.groupValues[2]
        return when (unit) {
            "D" -> if (count == 1) "day" else "$count days"
            "W" -> if (count == 1) "week" else "$count weeks"
            "M" -> if (count == 1) "month" else "$count months"
            "Y" -> if (count == 1) "year" else "$count years"
            else -> isoPeriod
        }
    }

    companion object {
        private const val TAG = "ProfNeetBilling"
        private const val PREFS_NAME = "prof_neet_billing_prefs"
        private const val KEY_LAST_VERIFIED_ACTIVE = "last_verified_pro_active"

        const val PRODUCT_ID_PRO_MONTHLY = "prof_neet_pro_monthly"
        const val BASE_PLAN_MONTHLY = "monthly-100"
        const val OFFER_ID_INTRO_10D = "intro-10-for-10days"
        const val MANAGE_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions"
    }
}
