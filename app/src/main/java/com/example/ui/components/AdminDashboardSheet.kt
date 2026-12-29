package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.AdminAlertItem
import com.example.admin.AdminSummary
import com.example.admin.AdminUiState
import com.example.admin.AdminUserEntry
import com.example.admin.RemoteAppConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AdminTabs = listOf("Overview", "Users", "Alerts", "AI", "Controls")
private val UserFilters = listOf(
    "ALL" to "All",
    "NO_PAYMENT" to "Unpaid",
    "TRIAL_EXPIRED" to "Expired/Left",
    "REVOKED" to "Paused",
    "MONTHLY_ACTIVE" to "₹100 Paid",
    "TRIAL_ACTIVE" to "₹10 Trial",
)

@Composable
fun AdminDashboardScreen(
    state: AdminUiState,
    onRefresh: () -> Unit,
    onRefreshAi: () -> Unit = {},
    onTestAi: (String) -> Unit = {},
    onUpdateAiConfig: (Map<String, Any>) -> Unit = {},
    onRefreshAppConfig: () -> Unit = {},
    onUpdateAppConfig: (Map<String, Any>) -> Unit = {},
    onRunSelfTest: () -> Unit,
    onSendTestAlert: () -> Unit,
    onManageUser: (String, String) -> Unit,
    onResolveAlert: (String?, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var manualEmail by remember { mutableStateOf("") }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        onRefresh()
        onRefreshAi()
        onRefreshAppConfig()
    }

    val summary = state.summary
    val alertCount = state.badgeAlertCount

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("admin_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin Control Panel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Live users, ads, payments & auto-alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isLoading,
                    modifier = Modifier.testTag("admin_refresh_button"),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh admin stats")
                    }
                }
            }

            // Status / Alert Banner
            if (summary != null) {
                val hasProblem = alertCount > 0
                Surface(
                    color = if (hasProblem) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    onClick = { if (hasProblem) selectedTab = 2 else onRunSelfTest() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("admin_alert_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (hasProblem) Icons.Rounded.NotificationsActive else Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = if (hasProblem) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasProblem) "$alertCount Active Alert(s) Need Attention" else "All Systems Running Healthy",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (hasProblem) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = if (hasProblem) "Tap to inspect exact error & fix guide" else "KV, Webhook & Razorpay API active",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasProblem) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            if (!state.statusMessage.isNullOrBlank() || !state.errorMessage.isNullOrBlank()) {
                val isErr = !state.errorMessage.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isErr) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = state.errorMessage ?: state.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                AdminTabs.forEachIndexed { idx, title ->
                    val label = if (idx == 2 && alertCount > 0) "$title ($alertCount)" else title
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("admin_tab_${title.lowercase()}"),
                    )
                }
            }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (selectedTab) {
                        0 -> overviewContent(summary, state, onRunSelfTest)
                        1 -> usersContent(
                            users = summary?.users.orEmpty(),
                            selectedFilter = selectedFilter,
                            onFilterChange = { selectedFilter = it },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            isMutating = state.isMutating,
                            onManageUser = onManageUser,
                        )
                        2 -> alertsContent(
                            alerts = summary?.alerts.orEmpty(),
                            isMutating = state.isMutating,
                            onResolveAlert = onResolveAlert,
                        )
                        3 -> aiManagementContent(
                            state = state,
                            onRefreshAi = onRefreshAi,
                            onTestAi = onTestAi,
                            onUpdateAiConfig = onUpdateAiConfig,
                            onOpenUrl = { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                        )
                        4 -> controlsContent(
                            appConfig = state.appConfig,
                            onUpdateAppConfig = onUpdateAppConfig,
                            manualEmail = manualEmail,
                            onEmailChange = { manualEmail = it },
                            isMutating = state.isMutating,
                            onManageUser = onManageUser,
                            onRunSelfTest = onRunSelfTest,
                            onSendTestAlert = onSendTestAlert,
                            onOpenUrl = { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.overviewContent(
    summary: AdminSummary?,
    state: AdminUiState,
    onRunSelfTest: () -> Unit,
) {
    if (summary == null) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (state.isLoading) "Loading live analytics from server..."
                    else "Push payment-backend updates to GitHub so Cloudflare Worker enables Admin API, then tap Refresh.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        return
    }

    val s = summary.stats
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("Total Users", s.totalUsers.toString(), "Signed in / paid", Modifier.weight(1f))
            KpiCard("Active Paid", s.activePaidTotal.toString(), "Trial + Monthly", Modifier.weight(1f))
        }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("₹10 Trial Active", s.trialActiveCount.toString(), "10-day window", Modifier.weight(1f))
            KpiCard("Expired / Left", s.trialExpiredChurnedCount.toString(), "Did not renew", Modifier.weight(1f))
        }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("₹100 Monthly", s.monthlyPaidCount.toString(), "Upgraded paid", Modifier.weight(1f))
            KpiCard("Est. Revenue", "₹${s.estimatedRevenueInr}", "Based on plans", Modifier.weight(1f))
        }
    }
    item {
        UnpaidFunnelCard(summary = summary)
    }
    item {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ad Traffic Sources (Real User Attribution)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                val total = summary.trafficSources.values.sum().coerceAtLeast(1)
                val ordered = listOf(
                    "instagram" to "Instagram Ads",
                    "facebook" to "Facebook Ads",
                    "youtube" to "YouTube Ads",
                    "whatsapp" to "WhatsApp / Referral",
                    "website" to "Website / Search",
                    "other" to "Other",
                    "unknown" to "Not Reported Yet",
                )
                ordered.forEach { (key, label) ->
                    val count = summary.trafficSources[key] ?: 0
                    val fraction = count.toFloat() / total.toFloat()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text("$count", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                }
            }
        }
    }
    item {
        SelfTestCard(state = state, onRunSelfTest = onRunSelfTest)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.usersContent(
    users: List<AdminUserEntry>,
    selectedFilter: String,
    onFilterChange: (String) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    isMutating: Boolean,
    onManageUser: (String, String) -> Unit,
) {
    item {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            label = { Text("Search email, name, or pay_...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(UserFilters) { (code, label) ->
                FilterChip(
                    selected = selectedFilter == code,
                    onClick = { onFilterChange(code) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
    val q = searchQuery.trim().lowercase()
    val filtered = users.filter { u ->
        val matchesFilter = selectedFilter == "ALL" || u.status == selectedFilter
        val matchesQuery = q.isEmpty() ||
            u.email.lowercase().contains(q) ||
            u.displayName.lowercase().contains(q) ||
            u.paymentId.lowercase().contains(q) ||
            u.platform.lowercase().contains(q) ||
            u.lastScreen.lowercase().contains(q) ||
            u.lastAction.lowercase().contains(q) ||
            u.unpaidReason.lowercase().contains(q)
        matchesFilter && matchesQuery
    }
    if (filtered.isEmpty()) {
        item {
            Text(
                text = "No users match this filter yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        }
    } else {
        items(filtered, key = { it.email }) { user ->
            UserAdminCard(user = user, isMutating = isMutating, onManageUser = onManageUser)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.alertsContent(
    alerts: List<AdminAlertItem>,
    isMutating: Boolean,
    onResolveAlert: (String?, Boolean, Boolean) -> Unit,
) {
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onResolveAlert(null, true, false) },
                enabled = !isMutating && alerts.any { !it.resolved },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text("Mark All Resolved")
            }
            OutlinedButton(
                onClick = { onResolveAlert(null, false, true) },
                enabled = !isMutating && alerts.any { it.resolved },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text("Clear Resolved")
            }
        }
    }
    if (alerts.isEmpty()) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Zero errors reported! System will auto-alert you here if anything breaks.")
                }
            }
        }
    } else {
        items(alerts, key = { it.id }) { alert ->
            AlertCard(alert = alert, isMutating = isMutating) {
                onResolveAlert(alert.id, false, false)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.controlsContent(
    appConfig: RemoteAppConfig,
    onUpdateAppConfig: (Map<String, Any>) -> Unit,
    manualEmail: String,
    onEmailChange: (String) -> Unit,
    isMutating: Boolean,
    onManageUser: (String, String) -> Unit,
    onRunSelfTest: () -> Unit,
    onSendTestAlert: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    item {
        FeatureKillSwitchesCard(
            appConfig = appConfig,
            isMutating = isMutating,
            onUpdateAppConfig = onUpdateAppConfig,
        )
    }
    item {
        AppUpdatePublisherCard(
            appConfig = appConfig,
            isMutating = isMutating,
            onUpdateAppConfig = onUpdateAppConfig,
        )
    }
    item {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Manual Access Control", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = manualEmail,
                    onValueChange = onEmailChange,
                    label = { Text("Student Gmail address") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onManageUser(manualEmail, "grant_trial") },
                        enabled = !isMutating && manualEmail.contains("@"),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+10d Trial") }
                    Button(
                        onClick = { onManageUser(manualEmail, "grant_monthly") },
                        enabled = !isMutating && manualEmail.contains("@"),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+31d ₹100") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onManageUser(manualEmail, "revoke") },
                        enabled = !isMutating && manualEmail.contains("@"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Pause User") }
                    Button(
                        onClick = { onManageUser(manualEmail, "unpause") },
                        enabled = !isMutating && manualEmail.contains("@"),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_manual_unpause_button"),
                    ) { Text("Unpause") }
                }
            }
        }
    }
    item {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Diagnostics & Quick Dashboards", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onRunSelfTest, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Run Self-Test")
                    }
                    OutlinedButton(onClick = onSendTestAlert, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Test Alert")
                    }
                }
                QuickLinkRow("Firebase App Check", "https://console.firebase.google.com/project/gen-lang-client-0843910767/appcheck/apps", onOpenUrl)
                QuickLinkRow("Razorpay Dashboard", "https://dashboard.razorpay.com/", onOpenUrl)
                QuickLinkRow("GitHub Actions Builds", "https://github.com/akashsisodiya982-ops/Neet-worl-/actions", onOpenUrl)
                QuickLinkRow("Official Website", "https://akashsisodiya982-ops.github.io/Neet-worl-/", onOpenUrl)
            }
        }
    }
    item {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Super Admin Operations & Scalability Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("• Auth & Security: RS256 Firebase Admin Token + App Check active", style = MaterialTheme.typography.bodySmall)
                Text("• CI/CD & Rollback: GitHub Actions auto-builds APK + versioned Releases", style = MaterialTheme.typography.bodySmall)
                Text("• Caching & Limits: 24h KV cache + 6h device cache + per-user daily caps", style = MaterialTheme.typography.bodySmall)
                Text("• Backup: KV records retained 400d; GitHub holds full source history", style = MaterialTheme.typography.bodySmall)
                Text("• Scale Note: Edge CDN + KV ready; 1M-user load test NOT yet run (honest status)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun SelfTestCard(state: AdminUiState, onRunSelfTest: () -> Unit) {
    val st = state.selfTest
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Live System Health Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onRunSelfTest, enabled = !st.running, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (st.running) "Checking..." else "Check Now")
                }
            }
            Text("Backend: ${st.workerDetail}", style = MaterialTheme.typography.bodySmall)
            Text("App Check: ${st.appCheckDetail}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun UnpaidFunnelCard(summary: AdminSummary) {
    val f = summary.funnelStats
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Live Unpaid Funnel (App vs Website)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FunnelMiniStat("App", f.appUsers.toString(), Modifier.weight(1f))
                FunnelMiniStat("Website", f.webVisitors.toString(), Modifier.weight(1f))
                FunnelMiniStat("App+Web", f.bothPlatforms.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FunnelMiniStat("Checkout Left", f.openedCheckoutUnpaid.toString(), Modifier.weight(1f))
                FunnelMiniStat("Pricing Views", f.viewedPaywallUnpaid.toString(), Modifier.weight(1f))
                FunnelMiniStat("Paused", f.pausedUsers.toString(), Modifier.weight(1f))
            }
            if (f.topUnpaidReasons.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Why Users Haven't Paid (Real Signals)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                val maxReason = f.topUnpaidReasons.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                f.topUnpaidReasons.entries.forEach { (reason, count) ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((count.toFloat() / maxReason.toFloat()).coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.tertiary),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "No unpaid activity events tracked yet — new App & Website visits will appear here live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FunnelMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun UserAdminCard(
    user: AdminUserEntry,
    isMutating: Boolean,
    onManageUser: (String, String) -> Unit,
) {
    val statusColor = when (user.status) {
        "MONTHLY_ACTIVE" -> MaterialTheme.colorScheme.primary
        "TRIAL_ACTIVE" -> MaterialTheme.colorScheme.tertiary
        "TRIAL_EXPIRED", "REVOKED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (user.status) {
        "MONTHLY_ACTIVE" -> "₹100 MONTHLY"
        "TRIAL_ACTIVE" -> "₹10 TRIAL"
        "TRIAL_EXPIRED" -> "EXPIRED / LEFT"
        "REVOKED" -> "PAUSED"
        else -> if (user.isAnonymousVisitor) "VISITOR" else "UNPAID"
    }
    val platformColor = when (user.platform) {
        "APP+WEB" -> MaterialTheme.colorScheme.tertiary
        "WEB" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        user.displayName.ifBlank { user.email },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (user.isAnonymousVisitor) "Not signed in yet • ${user.email.removePrefix("visitor:")}" else user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = platformColor.copy(alpha = 0.14f)) {
                    Text(
                        user.platform,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = platformColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.14f)) {
                    Text(
                        statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (user.lastScreen.isNotBlank() || user.lastAction.isNotBlank()) {
                val activityParts = listOfNotNull(
                    user.lastScreen.takeIf { it.isNotBlank() }?.let { "Where: $it" },
                    user.lastAction.takeIf { it.isNotBlank() }?.let { "Activity: $it" },
                ).joinToString(" • ")
                Text(
                    text = activityParts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (user.unpaidReason.isNotBlank()) {
                val isUserFeedback = user.unpaidFeedback.isNotBlank()
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isUserFeedback) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = (if (isUserFeedback) "User reason: " else "Why unpaid: ") +
                            user.unpaidReason +
                            (if (user.checkoutAttempts > 0) " (Checkout ×${user.checkoutAttempts})" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isUserFeedback) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            Text(
                text = "Source: ${user.source} • Seen: ${formatAdminTime(user.lastSeenMs)}" +
                    (if (user.appVersion.isNotBlank()) " • v${user.appVersion}" else "") +
                    (if (user.paymentId.isNotBlank()) "\nPayment: ${user.paymentId}" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!user.isAnonymousVisitor) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onManageUser(user.email, "grant_trial") },
                        enabled = !isMutating,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+10d", style = MaterialTheme.typography.labelMedium) }
                    OutlinedButton(
                        onClick = { onManageUser(user.email, "grant_monthly") },
                        enabled = !isMutating,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+31d ₹100", style = MaterialTheme.typography.labelMedium) }
                    if (user.status == "REVOKED") {
                        Button(
                            onClick = { onManageUser(user.email, "unpause") },
                            enabled = !isMutating,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_user_unpause_button"),
                        ) {
                            Text(
                                text = if (user.pausedRemainingDays > 0) "Unpause (${user.pausedRemainingDays}d)" else "Unpause",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onManageUser(user.email, "revoke") },
                            enabled = !isMutating,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("Pause", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertCard(
    alert: AdminAlertItem,
    isMutating: Boolean,
    onResolve: () -> Unit,
) {
    val isActive = !alert.resolved
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (isActive) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline),
                )
                Icon(
                    imageVector = if (isActive) Icons.Rounded.ErrorOutline else Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text("${alert.feature} (×${alert.count})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (alert.resolved) "RESOLVED" else alert.severity, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Text(alert.message, style = MaterialTheme.typography.bodySmall)
            if (alert.suggestedFix.isNotBlank()) {
                Text("Fix: ${alert.suggestedFix}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = "Last: ${formatAdminTime(alert.lastSeenMs)}" +
                    (if (alert.appVersion.isNotBlank()) " • v${alert.appVersion}" else "") +
                    (if (alert.lastUserEmail.isNotBlank()) " • ${alert.lastUserEmail}" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isActive) {
                OutlinedButton(
                    onClick = onResolve,
                    enabled = !isMutating,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Mark Resolved") }
            }
        }
    }
}

@Composable
private fun QuickLinkRow(title: String, url: String, onOpenUrl: (String) -> Unit) {
    OutlinedButton(
        onClick = { onOpenUrl(url) },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, modifier = Modifier.weight(1f))
    }
}

private fun formatAdminTime(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(epochMs))
}
