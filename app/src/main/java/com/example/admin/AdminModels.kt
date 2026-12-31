package com.example.admin

data class AdminStats(
    val totalUsers: Int = 0,
    val activePaidTotal: Int = 0,
    val trialActiveCount: Int = 0,
    val trialExpiredChurnedCount: Int = 0,
    val monthlyPaidCount: Int = 0,
    val manualGrantActiveCount: Int = 0,
    val neverPaidCount: Int = 0,
    val revokedCount: Int = 0,
    val estimatedRevenueInr: Int = 0,
    val realRevenueInr: Int = 0,
)

data class RazorpaySummary(
    val synced: Boolean = false,
    val syncError: String = "",
    val capturedCount: Int = 0,
    val capturedTrialCount: Int = 0,
    val capturedMonthlyCount: Int = 0,
    val refundedCount: Int = 0,
    val capturedRevenueInr: Int = 0,
    val checkedAtMs: Long = 0L,
)

data class RazorpayPaymentEntry(
    val paymentId: String,
    val amountInr: Int,
    val netAmountInr: Int,
    val refundedInr: Int,
    val isRefunded: Boolean,
    val planLabel: String,
    val status: String,
    val method: String,
    val email: String,
    val phone: String,
    val createdAtMs: Long,
    val matchedUserEmail: String = "",
    val matchedUserName: String = "",
)

data class AdminHealth(
    val kv: Boolean = false,
    val webhookSecret: Boolean = false,
    val razorpayApi: Boolean = false,
    val allHealthy: Boolean = false,
    val checkedAtMs: Long = 0L,
)

data class AdminUserEntry(
    val email: String,
    val displayName: String,
    val source: String,
    val appVersion: String,
    val status: String, // MONTHLY_ACTIVE, TRIAL_ACTIVE, TRIAL_EXPIRED, NO_PAYMENT, REVOKED
    val plan: String,
    val expiresAtMs: Long,
    val firstSeenMs: Long = 0L,
    val lastSeenMs: Long,
    val paymentId: String,
    val subSource: String = "",
    val originalPaymentSource: String = "",
    val amountPaidInr: Int = 0,
    val isVerifiedRazorpayPayment: Boolean = false,
    val isManualGrant: Boolean = false,
    val verificationLabel: String = "UNPAID",
    val platform: String = "APP", // APP, WEB, APP+WEB
    val lastScreen: String = "",
    val lastAction: String = "",
    val unpaidReason: String = "",
    val unpaidFeedback: String = "",
    val phone: String = "",
    val phoneCapturedAtMs: Long = 0L,
    val city: String = "",
    val contactEmail: String = "",
    val checkoutAttempts: Int = 0,
    val paywallViews: Int = 0,
    val isAnonymousVisitor: Boolean = false,
    val canUnpause: Boolean = false,
    val pausedRemainingDays: Int = 0,
    val blocked: Boolean = false,
    val blockReason: String = "",
    val isOnline: Boolean = false,
    val liveStatusLabel: String = "",
    val journeyStage: String = "",
    val activeAiModel: String = "",
    val activeAiModelLabel: String = "",
    val history: List<UserJourneyStep> = emptyList(),
)

data class UserJourneyStep(
    val tsMs: Long = 0L,
    val platform: String = "APP",
    val screen: String = "",
    val action: String = "",
    val detail: String = "",
)

data class AdminActivityEvent(
    val id: String = "",
    val tsMs: Long = 0L,
    val platform: String = "APP",
    val category: String = "APP",
    val actorName: String = "Visitor",
    val actorId: String = "",
    val screen: String = "",
    val action: String = "",
    val detail: String = "",
    val source: String = "website",
    val appVersion: String = "",
)

data class WebsiteMetrics(
    val pageOpens: Int = 0,
    val formSubmissions: Int = 0,
    val pricingViews: Int = 0,
    val downloadClicks: Int = 0,
    val whatsappClicks: Int = 0,
    val callClicks: Int = 0,
    val guideStarts: Int = 0,
    val guideCompletes: Int = 0,
    val feedbackClicks: Int = 0,
    val updatedAtMs: Long = 0L,
)

data class ModelUserCount(
    val modelKey: String,
    val modelLabel: String,
    val onlineCount: Int,
    val totalUsers: Int,
)

data class UnpaidFunnelStats(
    val appUsers: Int = 0,
    val webVisitors: Int = 0,
    val bothPlatforms: Int = 0,
    val openedCheckoutUnpaid: Int = 0,
    val viewedPaywallUnpaid: Int = 0,
    val pausedUsers: Int = 0,
    val blockedUsers: Int = 0,
    val ghostAppVisitors: Int = 0,
    val webDropoffs: Int = 0,
    val realUsersCount: Int = 0,
    val onlineUsers: Int = 0,
    val onlineAppUsers: Int = 0,
    val onlineWebVisitors: Int = 0,
    val contactsCollected: Int = 0,
    val modelUsersSummary: List<ModelUserCount> = emptyList(),
    val topUnpaidReasons: Map<String, Int> = emptyMap(),
)

data class AdminAlertItem(
    val id: String,
    val feature: String,
    val severity: String, // CRITICAL, ERROR, WARNING
    val message: String,
    val suggestedFix: String,
    val count: Int,
    val firstSeenMs: Long,
    val lastSeenMs: Long,
    val appVersion: String,
    val lastUserEmail: String,
    val resolved: Boolean,
    val resolvedAtMs: Long = 0L,
    val resolvedReason: String = "",
)

data class AdminSummary(
    val generatedAtMs: Long = 0L,
    val stats: AdminStats = AdminStats(),
    val razorpaySummary: RazorpaySummary = RazorpaySummary(),
    val razorpayPayments: List<RazorpayPaymentEntry> = emptyList(),
    val funnelStats: UnpaidFunnelStats = UnpaidFunnelStats(),
    val trafficSources: Map<String, Int> = emptyMap(),
    val health: AdminHealth = AdminHealth(),
    val unresolvedAlertCount: Int = 0,
    val alerts: List<AdminAlertItem> = emptyList(),
    val webMetrics: WebsiteMetrics = WebsiteMetrics(),
    val activityFeed: List<AdminActivityEvent> = emptyList(),
    val users: List<AdminUserEntry> = emptyList(),
)

data class SelfTestResult(
    val workerHealthy: Boolean = false,
    val workerDetail: String = "Not tested",
    val appCheckHealthy: Boolean = false,
    val appCheckDetail: String = "Not tested",
    val running: Boolean = false,
)

data class AiProviderStatus(
    val id: String,
    val name: String,
    val configured: Boolean,
    val enabled: Boolean,
    val tier: String,
    val activeModel: String,
    val freeLimitSummary: String,
    val requests: Int,
    val success: Int,
    val failed: Int,
    val avgLatencyMs: Int,
    val lastError: String,
    val statusLabel: String,
    val apiKeyUrl: String = "",
    val apiSecretName: String = "",
)

data class AiRouterConfig(
    val groqEnabled: Boolean = true,
    val groqFastModel: String = "openai/gpt-oss-20b",
    val groqReasoningModel: String = "openai/gpt-oss-120b",
    val groqGeneralModel: String = "qwen/qwen3-32b",
    val openRouterEnabled: Boolean = true,
    val openRouterTextModel: String = "openrouter/free",
    val openRouterVisionModel: String = "nvidia/nemotron-3.5-super-vl:free",
    val disabledModels: List<String> = emptyList(),
    val disabledProviders: List<String> = emptyList(),
    val elevenLabsEnabled: Boolean = true,
    val elevenLabsMonthlyCharLimit: Int = 10_000,
    val cacheEnabled: Boolean = true,
    val crossCheckEnabled: Boolean = false,
    val dailyUserLimit: Int = 40,
    val monthlyUserLimit: Int = 800,
    val monthlyBudgetLimitInr: Int = 0,
    val budgetAlertPercent: Int = 80,
)

data class AiModelQuotaStatus(
    val key: String,
    val provider: String,
    val model: String,
    val displayName: String,
    val capability: String,
    val configured: Boolean,
    val enabled: Boolean,
    val isActivePrimary: Boolean,
    val usedToday: Int,
    val dailyFreeLimit: Int,
    val remainingToday: Int,
    val usedMonth: Int,
    val percentUsed: Int,
    val rpmLimit: Int,
    val tpmLimit: Int,
    val resetHint: String,
    val whenPaidStarts: String,
    val inCooldown: Boolean,
    val levelStatus: String, // OK, NEAR_LIMIT, EXHAUSTED, PAUSED, NEEDS_KEY
    val lastError: String = "",
    val bestFor: String = "",
    val taskHint: String = "",
    val apiKeyUrl: String = "",
    val apiSecretName: String = "",
    val onlineUsersCount: Int = 0,
    val activeUsersCount: Int = 0,
)

data class AiHealthDiagnosis(
    val target: String,
    val displayName: String,
    val status: String, // HEALTHY, NEEDS_KEY, PAUSED, COOLDOWN, LIMIT_HIT, ERROR
    val detail: String,
    val fix: String = "",
    val apiKeyUrl: String = "",
    val apiSecretName: String = "",
    val enabled: Boolean = true,
)

data class AiOverallHealth(
    val overallHealthy: Boolean = false,
    val workingCount: Int = 0,
    val issueCount: Int = 0,
    val needsKeyCount: Int = 0,
    val pausedCount: Int = 0,
    val summaryLine: String = "",
    val diagnoses: List<AiHealthDiagnosis> = emptyList(),
)

data class ElevenLabsStatus(
    val configured: Boolean = false,
    val enabled: Boolean = true,
    val voiceId: String = "",
    val usedMonthChars: Int = 0,
    val monthlyCharLimit: Int = 10_000,
    val remainingChars: Int = 10_000,
    val percentUsed: Int = 0,
    val requests: Int = 0,
    val lastError: String = "",
    val levelStatus: String = "NEEDS_KEY",
    val statusLabel: String = "NEEDS ELEVENLABS_API_KEY",
    val bestFor: String = "Studio Hindi Voice",
    val taskHint: String = "Strictly capped at 10,000 free chars/month; auto-falls back to Android TTS.",
    val whenPaidStarts: String = "Locked FREE: stops at 10,000 chars/month so ₹0 is ever billed.",
    val apiKeyUrl: String = "https://elevenlabs.io/app/settings/api-keys",
    val apiSecretName: String = "ELEVENLABS_API_KEY",
)

data class StudentAiModelOption(
    val id: String,
    val provider: String,
    val model: String,
    val displayName: String,
    val bestFor: String,
    val taskHint: String,
    val configured: Boolean,
    val enabled: Boolean,
    val inCooldown: Boolean,
    val remainingToday: Int,
    val dailyFreeLimit: Int,
    val statusLabel: String,
)

data class FreeServiceMeter(
    val id: String,
    val name: String,
    val category: String,
    val freeLimit: String,
    val whenPaidStarts: String,
    val url: String,
    val usedToday: Int = 0,
    val dailyLimit: Int = 0,
    val percentUsed: Int = 0,
    val status: String = "FREE_ACTIVE",
)

data class AiRouterStats(
    val totalRequests: Int = 0,
    val successRequests: Int = 0,
    val failedRequests: Int = 0,
    val cacheHits: Int = 0,
    val todayRequests: Int = 0,
    val estimatedCostInr: Int = 0,
)

data class PaidUpgradeItem(
    val id: String,
    val name: String,
    val category: String,
    val freePlan: String = "",
    val estimatedCost: String,
    val monthlyBudgetHint: String,
    val apiKeyName: String = "",
    val whyNeeded: String,
    val url: String,
)

data class AiManagementSnapshot(
    val freeOnlyLock: Boolean = true,
    val monthlyBudgetLimitInr: Int = 0,
    val budgetAlertPercent: Int = 80,
    val stats: AiRouterStats = AiRouterStats(),
    val config: AiRouterConfig = AiRouterConfig(),
    val healthSummary: AiOverallHealth = AiOverallHealth(),
    val elevenLabs: ElevenLabsStatus = ElevenLabsStatus(),
    val providers: List<AiProviderStatus> = emptyList(),
    val modelQuotas: List<AiModelQuotaStatus> = emptyList(),
    val serviceMeters: List<FreeServiceMeter> = emptyList(),
    val groqModels: List<String> = emptyList(),
    val openRouterModels: List<String> = emptyList(),
    val paidUpgradeCatalog: List<PaidUpgradeItem> = emptyList(),
    val activeCooldownCount: Int = 0,
    val cloudflareSecretsUrl: String = "https://dash.cloudflare.com/?to=/:account/workers-and-pages",
    val onlineUsersCount: Int = 0,
    val totalTrackedUsers: Int = 0,
    val modelBreakdown: List<ModelUserCount> = emptyList(),
    val lastTestDetail: String? = null,
)

data class AppFeatureFlags(
    val aiVirtualLab: Boolean = true,
    val geminiDirect: Boolean = true,
    val aiMentor: Boolean = true,
    val doubtSolver: Boolean = true,
    val pdfAiReader: Boolean = true,
    val drillGenerator: Boolean = true,
    val updateBanner: Boolean = true,
)

data class RemoteAppConfig(
    val latestVersionCode: Int = 8,
    val latestVersionName: String = "1.7",
    val updateTitle: String = "Prof. NEET v1.7 Security Update Available",
    val updateMessage: String = "Tightened security (Google Email Sign-In required), mandatory Name/Phone/Address verification, and Admin Block/Delete controls.",
    val apkDownloadUrl: String = "https://github.com/akashsisodiya982-ops/Neet-worl-/releases/latest/download/Prof-NEET.apk",
    val forceUpdate: Boolean = false,
    val aiVirtualLabDailyFreeLimit: Int = 5,
    val features: AppFeatureFlags = AppFeatureFlags(),
    val updatedAtMs: Long = 0L,
)

data class AdminUiState(
    val isVerifiedAdmin: Boolean = false,
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val summary: AdminSummary? = null,
    val selfTest: SelfTestResult = SelfTestResult(),
    val aiSnapshot: AiManagementSnapshot? = null,
    val appConfig: RemoteAppConfig = RemoteAppConfig(),
    val isAiLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val badgeAlertCount: Int
        get() {
            val s = summary ?: return 0
            val healthIssue = if (!s.health.allHealthy && s.health.checkedAtMs > 0L) 1 else 0
            return s.unresolvedAlertCount + healthIssue
        }
}
