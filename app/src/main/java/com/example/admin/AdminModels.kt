package com.example.admin

data class AdminStats(
    val totalUsers: Int = 0,
    val activePaidTotal: Int = 0,
    val trialActiveCount: Int = 0,
    val trialExpiredChurnedCount: Int = 0,
    val monthlyPaidCount: Int = 0,
    val neverPaidCount: Int = 0,
    val revokedCount: Int = 0,
    val estimatedRevenueInr: Int = 0,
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
    val lastSeenMs: Long,
    val paymentId: String,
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
)

data class AdminSummary(
    val generatedAtMs: Long = 0L,
    val stats: AdminStats = AdminStats(),
    val trafficSources: Map<String, Int> = emptyMap(),
    val health: AdminHealth = AdminHealth(),
    val unresolvedAlertCount: Int = 0,
    val alerts: List<AdminAlertItem> = emptyList(),
    val users: List<AdminUserEntry> = emptyList(),
)

data class SelfTestResult(
    val workerHealthy: Boolean = false,
    val workerDetail: String = "Not tested",
    val appCheckHealthy: Boolean = false,
    val appCheckDetail: String = "Not tested",
    val running: Boolean = false,
)

data class AdminUiState(
    val isVerifiedAdmin: Boolean = false,
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val summary: AdminSummary? = null,
    val selfTest: SelfTestResult = SelfTestResult(),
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
