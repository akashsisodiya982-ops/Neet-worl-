package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.theme.SuccessEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AdminTabs = listOf("Overview", "Live", "Users", "Alerts", "AI", "Controls")
private val UserFilters = listOf(
    "ALL" to "All",
    "LEADS_ONLY" to "Real Leads/Users",
    "FORM_DROPOFF" to "Form Drop-offs",
    "ONLINE" to "Online Now",
    "VERIFIED_PAID" to "Razorpay Paid",
    "MANUAL_GRANT" to "Manual/Free",
    "HAS_PHONE" to "With Phone",
    "NO_PAYMENT" to "Unpaid",
    "TRIAL_EXPIRED" to "Expired/Left",
    "REVOKED" to "Paused",
    "BLOCKED" to "Blocked",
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
    onManageUser: (String, String, Int?, String?) -> Unit,
    onResolveAlert: (String?, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var liveCategory by remember { mutableStateOf("ALL") }
    var liveSearchQuery by remember { mutableStateOf("") }
    var globalSearchQuery by remember { mutableStateOf("") }
    var manualEmail by remember { mutableStateOf("") }
    var drillDownTarget by remember { mutableStateOf<AdminDrillDownTarget?>(null) }
    var unpauseRequest by remember { mutableStateOf<UnpauseRequest?>(null) }
    var pendingDeleteUser by remember { mutableStateOf<AdminUserEntry?>(null) }
    var pendingBlockUser by remember { mutableStateOf<AdminUserEntry?>(null) }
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
                        text = "Admin Panel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Real Razorpay sync, users & controls",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                    onClick = { if (hasProblem) selectedTab = 3 else onRunSelfTest() },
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

            // Live All-AI Health Summary Banner
            val aiHealth = state.aiSnapshot?.healthSummary
            if (aiHealth != null && aiHealth.diagnoses.isNotEmpty()) {
                val aiHasIssue = !aiHealth.overallHealthy || aiHealth.issueCount > 0
                Surface(
                    color = if (aiHasIssue) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    },
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        globalSearchQuery = ""
                        selectedTab = 4
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .testTag("admin_ai_health_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (aiHasIssue) Icons.Rounded.WarningAmber else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (aiHasIssue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (aiHasIssue) "AI Health: ${aiHealth.issueCount} Stuck / Limited" else "All Active AI Models Healthy",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (aiHasIssue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = aiHealth.summaryLine.ifBlank { "${aiHealth.workingCount} working • Tap to check all & limits" },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (aiHasIssue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open AI health details",
                            tint = if (aiHasIssue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Global Search Bar — find any AI model, error/alert, setting, or user instantly
            OutlinedTextField(
                value = globalSearchQuery,
                onValueChange = { globalSearchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (globalSearchQuery.isNotBlank()) {
                        IconButton(onClick = { globalSearchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = { Text("Search AI model, error, setting, or user...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("admin_global_search_bar"),
            )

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

            if (globalSearchQuery.isBlank()) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 8.dp,
                ) {
                AdminTabs.forEachIndexed { idx, title ->
                    val label = if (idx == 3 && alertCount > 0) "$title ($alertCount)" else title
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        modifier = Modifier.testTag("admin_tab_${title.lowercase()}"),
                    )
                }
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
                    val gq = globalSearchQuery.trim().lowercase()
                    if (gq.isNotEmpty()) {
                        globalAdminSearchContent(
                            query = gq,
                            state = state,
                            summary = summary,
                            onJumpToTab = { tabIdx ->
                                globalSearchQuery = ""
                                selectedTab = tabIdx
                            },
                            onResolveAlert = onResolveAlert,
                            onTestAi = onTestAi,
                            onInspectUser = { u ->
                                drillDownTarget = AdminDrillDownTarget.UsersList(
                                    title = u.displayName.ifBlank { u.email },
                                    subtitle = "Complete student profile & Razorpay status",
                                    users = listOf(u),
                                )
                            },
                        )
                    } else when (selectedTab) {
                        0 -> overviewContent(
                            summary = summary,
                            state = state,
                            onRunSelfTest = onRunSelfTest,
                            onOpenDrillDown = { drillDownTarget = it },
                            onJumpToTab = { selectedTab = it },
                            onManageUser = onManageUser,
                            onInspectUser = { u ->
                                drillDownTarget = AdminDrillDownTarget.UsersList(
                                    title = u.displayName.ifBlank { u.email },
                                    subtitle = "Complete student profile & Razorpay status",
                                    users = listOf(u),
                                )
                            },
                        )
                        1 -> liveTraceContent(
                            events = summary?.activityFeed.orEmpty(),
                            users = summary?.users.orEmpty(),
                            selectedCategory = liveCategory,
                            onCategoryChange = { liveCategory = it },
                            searchQuery = liveSearchQuery,
                            onSearchChange = { liveSearchQuery = it },
                            isMutating = state.isMutating,
                            onInspectUser = { u ->
                                drillDownTarget = AdminDrillDownTarget.UsersList(
                                    title = u.displayName.ifBlank { u.email },
                                    subtitle = "Complete student profile & journey trace",
                                    users = listOf(u),
                                )
                            },
                            onClearFeed = { onManageUser("", "clear_activity_feed", null, null) },
                        )
                        2 -> usersContent(
                            users = summary?.users.orEmpty(),
                            selectedFilter = selectedFilter,
                            onFilterChange = { selectedFilter = it },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            isMutating = state.isMutating,
                            onManageUser = onManageUser,
                            onRequestUnpause = { unpauseRequest = it },
                            onRequestDelete = { pendingDeleteUser = it },
                            onRequestBlock = { pendingBlockUser = it },
                            onInspectUser = { u ->
                                drillDownTarget = AdminDrillDownTarget.UsersList(
                                    title = u.displayName.ifBlank { u.email },
                                    subtitle = "Complete student profile & Razorpay status",
                                    users = listOf(u),
                                )
                            },
                        )
                        3 -> alertsContent(
                            alerts = summary?.alerts.orEmpty(),
                            isMutating = state.isMutating,
                            onResolveAlert = onResolveAlert,
                        )
                        4 -> aiManagementContent(
                            state = state,
                            onRefreshAi = onRefreshAi,
                            onTestAi = onTestAi,
                            onUpdateAiConfig = onUpdateAiConfig,
                            onOpenUrl = { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                        )
                        5 -> controlsContent(
                            summary = summary,
                            appConfig = state.appConfig,
                            onUpdateAppConfig = onUpdateAppConfig,
                            manualEmail = manualEmail,
                            onEmailChange = { manualEmail = it },
                            isMutating = state.isMutating,
                            onManageUser = onManageUser,
                            onRequestUnpauseEmail = { email ->
                                val clean = email.trim().lowercase()
                                val match = summary?.users?.firstOrNull { it.email.equals(clean, ignoreCase = true) }
                                unpauseRequest = UnpauseRequest(
                                    email = clean,
                                    displayName = match?.displayName.orEmpty(),
                                    pausedRemainingDays = match?.pausedRemainingDays ?: 0,
                                )
                            },
                            onClearResolvedAlerts = { onResolveAlert(null, false, true) },
                            onRunSelfTest = onRunSelfTest,
                            onSendTestAlert = onSendTestAlert,
                            onCopyLink = { label, url ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText(label, url))
                                Toast.makeText(context, "Copied $label link", Toast.LENGTH_SHORT).show()
                            },
                            onOpenUrl = { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                        )
                    }
                }
            }
        }
    }

    val activeDrillDown = drillDownTarget
    if (activeDrillDown != null) {
        AdminDrillDownSheet(
            target = activeDrillDown,
            isMutating = state.isMutating,
            onManageUser = onManageUser,
            onRequestUnpause = { req ->
                drillDownTarget = null
                unpauseRequest = req
            },
            onDismiss = { drillDownTarget = null },
        )
    }

    val activeUnpause = unpauseRequest
    if (activeUnpause != null) {
        UnpauseUserDialog(
            request = activeUnpause,
            isMutating = state.isMutating,
            onConfirm = { days, planType ->
                unpauseRequest = null
                onManageUser(activeUnpause.email, "unpause", days, planType)
            },
            onDismiss = { unpauseRequest = null },
        )
    }

    val deleteTarget = pendingDeleteUser
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteUser = null },
            title = { Text("Remove User Permanently?") },
            text = {
                Text(
                    "Remove ${deleteTarget.displayName.ifBlank { deleteTarget.email }} (${deleteTarget.email}) from Admin Panel and revoke stored profile access? To stop them from signing back in, use Block first.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteUser = null
                        onManageUser(deleteTarget.email, "delete", null, null)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteUser = null }) { Text("Cancel") }
            },
        )
    }

    val blockTarget = pendingBlockUser
    if (blockTarget != null) {
        val willUnblock = blockTarget.blocked
        AlertDialog(
            onDismissRequest = { pendingBlockUser = null },
            title = { Text(if (willUnblock) "Unblock User?" else "Block User From App & Web?") },
            text = {
                Text(
                    if (willUnblock) {
                        "Allow ${blockTarget.displayName.ifBlank { blockTarget.email }} to access Prof. NEET again?"
                    } else {
                        "Block ${blockTarget.displayName.ifBlank { blockTarget.email }} (email, phone, and/or visitor ID)? They will be locked out immediately and cannot re-enter without your unblock."
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingBlockUser = null
                        onManageUser(blockTarget.email, if (willUnblock) "unblock" else "block", null, null)
                    },
                    colors = if (willUnblock) ButtonDefaults.buttonColors()
                    else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(if (willUnblock) "Unblock" else "Block Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingBlockUser = null }) { Text("Cancel") }
            },
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.overviewContent(
    summary: AdminSummary?,
    state: AdminUiState,
    onRunSelfTest: () -> Unit,
    onOpenDrillDown: (AdminDrillDownTarget) -> Unit,
    onJumpToTab: (Int) -> Unit = {},
    onManageUser: (String, String, Int?, String?) -> Unit = { _, _, _, _ -> },
    onInspectUser: (AdminUserEntry) -> Unit = {},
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
    val rzp = summary.razorpaySummary
    val allUsers = summary.users
    val verifiedActiveUsers = allUsers.filter {
        (it.status == "TRIAL_ACTIVE" || it.status == "MONTHLY_ACTIVE") && it.isVerifiedRazorpayPayment
    }
    val verifiedTrialUsers = allUsers.filter { it.status == "TRIAL_ACTIVE" && it.isVerifiedRazorpayPayment }
    val verifiedMonthlyUsers = allUsers.filter { it.status == "MONTHLY_ACTIVE" && it.isVerifiedRazorpayPayment }
    val manualGrantUsers = allUsers.filter {
        (it.status == "TRIAL_ACTIVE" || it.status == "MONTHLY_ACTIVE") && !it.isVerifiedRazorpayPayment
    }
    val expiredUsers = allUsers.filter { it.status == "TRIAL_EXPIRED" }

    val onlineUsersList = allUsers.filter { it.isOnline }
    val funnel = summary.funnelStats

    item(key = "admin_cc_banner") {
        AdminCommandCenterBanner(
            onlineCount = funnel.onlineUsers,
            feedCount = summary.activityFeed.size,
            realLeadsCount = funnel.realUsersCount,
            onJumpToLive = { onJumpToTab(1) },
            onJumpToUsers = { onJumpToTab(2) },
            onJumpToAi = { onJumpToTab(4) },
            onJumpToControls = { onJumpToTab(5) },
        )
    }

    item(key = "admin_web_funnel") {
        WebsiteAnalyticsFunnelCard(
            metrics = summary.webMetrics,
            realPaidCount = verifiedActiveUsers.size,
            onOpenLiveFeed = { onJumpToTab(1) },
            onResetMetrics = { onManageUser("", "reset_web_metrics", null, null) },
        )
    }

    item(key = "admin_latest_events") {
        LatestEventsPreviewCard(
            events = summary.activityFeed,
            onViewAll = { onJumpToTab(1) },
            onInspectEvent = { evt ->
                val matched = findMatchingUser(allUsers, evt.actorId)
                if (matched != null) onInspectUser(matched) else onJumpToTab(1)
            },
        )
    }

    item {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SuccessEmerald.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, SuccessEmerald.copy(alpha = 0.45f)),
            onClick = {
                onOpenDrillDown(
                    AdminDrillDownTarget.UsersList(
                        title = "Online Right Now (${funnel.onlineUsers})",
                        subtitle = "Active in last 5 min • App: ${funnel.onlineAppUsers} • Web: ${funnel.onlineWebVisitors}",
                        users = onlineUsersList,
                        emptyMessage = "No student active in the last 5 minutes yet.",
                    ),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_live_online_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(SuccessEmerald),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live Online Now: ${funnel.onlineUsers} Student(s)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "App: ${funnel.onlineAppUsers} • Website: ${funnel.onlineWebVisitors} • Tap to see who is online",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "View online students")
                }

                if (funnel.modelUsersSummary.isNotEmpty()) {
                    Text(
                        text = "AI Models Being Used (Tap any row for students)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    funnel.modelUsersSummary.take(6).forEach { mc ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val matching = allUsers.filter { u ->
                                        val effectiveKey = u.activeAiModel.ifBlank { if (!u.isAnonymousVisitor) "auto" else "" }
                                        effectiveKey == mc.modelKey
                                    }
                                    onOpenDrillDown(
                                        AdminDrillDownTarget.UsersList(
                                            title = "${mc.modelLabel} (${mc.totalUsers})",
                                            subtitle = "Online now: ${mc.onlineCount} • Total users: ${mc.totalUsers}",
                                            users = matching,
                                        ),
                                    )
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                text = mc.modelLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Online ${mc.onlineCount} • Users ${mc.totalUsers}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mc.onlineCount > 0) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                            )
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Inspect model users", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    item {
        val synced = rzp.synced
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (synced) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
            },
            onClick = {
                onOpenDrillDown(
                    AdminDrillDownTarget.RazorpayPaymentsList(
                        title = "Razorpay Captured Payments",
                        subtitle = if (synced) {
                            "${rzp.capturedCount} captured • ₹${rzp.capturedRevenueInr} net (${rzp.refundedCount} refunded)"
                        } else {
                            "Offline mode — check Razorpay API keys"
                        },
                        payments = summary.razorpayPayments,
                        synced = rzp.synced,
                        syncError = rzp.syncError,
                    ),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_razorpay_sync_banner"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (synced) Icons.Rounded.Verified else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (synced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onErrorContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (synced) {
                            "Live Razorpay Synced: ${rzp.capturedCount} Paid • ₹${rzp.capturedRevenueInr}"
                        } else {
                            "Razorpay Live Sync Pending"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (synced) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = if (synced) {
                            "₹10 Trial: ${rzp.capturedTrialCount} • ₹100 Monthly: ${rzp.capturedMonthlyCount} • Tap for IDs"
                        } else {
                            "${rzp.syncError.ifBlank { "Deploy latest payment-backend" }} • Tap for details"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (synced) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Open Razorpay payments")
            }
        }
    }

    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            val realCount = if (funnel.realUsersCount > 0 || funnel.webDropoffs > 0) funnel.realUsersCount else s.totalUsers
            KpiCard(
                title = "Total Users",
                value = s.totalUsers.toString(),
                subtitle = if (funnel.webDropoffs > 0) {
                    "Real: $realCount • Drop-offs: ${funnel.webDropoffs}"
                } else {
                    "Tap for all profiles"
                },
                modifier = Modifier.weight(1f).testTag("kpi_total_users"),
                onClick = {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "All Users (${allUsers.size})",
                            subtitle = "Real Users/Leads: $realCount • Web Drop-offs: ${funnel.webDropoffs}",
                            users = allUsers,
                        ),
                    )
                },
            )
            KpiCard(
                title = "Active Paid (Real)",
                value = s.activePaidTotal.toString(),
                subtitle = "Verified on Razorpay",
                modifier = Modifier.weight(1f).testTag("kpi_active_paid"),
                onClick = {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Verified Paid Users (${verifiedActiveUsers.size})",
                            subtitle = "Matched directly with Razorpay payments",
                            users = verifiedActiveUsers,
                        ),
                    )
                },
            )
        }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard(
                title = "₹10 Trial (Real)",
                value = s.trialActiveCount.toString(),
                subtitle = "Razorpay verified",
                modifier = Modifier.weight(1f).testTag("kpi_trial_active"),
                onClick = {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "₹10 Trial — Razorpay Verified (${verifiedTrialUsers.size})",
                            subtitle = "Only real ₹10 payments are counted here",
                            users = verifiedTrialUsers,
                        ),
                    )
                },
            )
            KpiCard(
                title = "Manual / Free",
                value = s.manualGrantActiveCount.toString(),
                subtitle = "₹0 on Razorpay",
                highlightError = s.manualGrantActiveCount > 0,
                modifier = Modifier.weight(1f).testTag("kpi_manual_grants"),
                onClick = {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Manual / Unverified Access (${manualGrantUsers.size})",
                            subtitle = "Active in app but NOT matched to a Razorpay payment",
                            users = manualGrantUsers,
                            emptyMessage = "Zero manual/unverified grants — 100% matched with Razorpay!",
                        ),
                    )
                },
            )
        }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard(
                title = "₹100 Monthly",
                value = s.monthlyPaidCount.toString(),
                subtitle = "Razorpay verified",
                modifier = Modifier.weight(1f).testTag("kpi_monthly_paid"),
                onClick = {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "₹100 Monthly — Verified (${verifiedMonthlyUsers.size})",
                            subtitle = "Upgraded monthly students",
                            users = verifiedMonthlyUsers,
                        ),
                    )
                },
            )
            KpiCard(
                title = "Expired / Left",
                value = s.trialExpiredChurnedCount.toString(),
                subtitle = "Tap to follow up",
                modifier = Modifier.weight(1f).testTag("kpi_expired"),
                onClick = {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Expired / Left (${expiredUsers.size})",
                            subtitle = "Trial ended — recharge due",
                            users = expiredUsers,
                        ),
                    )
                },
            )
        }
    }
    item {
        KpiCard(
            title = if (rzp.synced) "Real Razorpay Revenue" else "Verified Revenue (KV)",
            value = "₹${s.realRevenueInr}",
            subtitle = if (rzp.synced) {
                "Exact sum of ${rzp.capturedCount} captured payment(s) • Tap to see all IDs"
            } else {
                "Verified webhook payments only • Tap to inspect"
            },
            modifier = Modifier.fillMaxWidth().testTag("kpi_real_revenue"),
            onClick = {
                onOpenDrillDown(
                    AdminDrillDownTarget.RazorpayPaymentsList(
                        title = "Real Razorpay Payments",
                        subtitle = if (rzp.synced) {
                            "Exact live match: ${rzp.capturedCount} captured • ₹${rzp.capturedRevenueInr}"
                        } else {
                            "Razorpay API offline — ${rzp.syncError}"
                        },
                        payments = summary.razorpayPayments,
                        synced = rzp.synced,
                        syncError = rzp.syncError,
                    ),
                )
            },
        )
    }
    item {
        UnpaidFunnelCard(
            summary = summary,
            onOpenDrillDown = onOpenDrillDown,
        )
    }
    item {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ad Traffic Sources (Tap any row for names & IDs)",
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
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = count > 0) {
                                val matching = allUsers.filter { u ->
                                    val src = u.source.lowercase().ifBlank { "unknown" }
                                    src == key
                                }
                                onOpenDrillDown(
                                    AdminDrillDownTarget.UsersList(
                                        title = "$label ($count)",
                                        subtitle = "Users attributed to $label",
                                        users = matching,
                                    ),
                                )
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text("$count", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            if (count > 0) {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = "View $label users",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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
    onManageUser: (String, String, Int?, String?) -> Unit,
    onRequestUnpause: (UnpauseRequest) -> Unit,
    onRequestDelete: (AdminUserEntry) -> Unit = {},
    onRequestBlock: (AdminUserEntry) -> Unit = {},
    onInspectUser: (AdminUserEntry) -> Unit,
) {
    val ghostAppCount = users.count { it.isAnonymousVisitor && it.platform == "APP" }
    val webDropoffCount = users.count { it.isAnonymousVisitor && it.platform == "WEB" && it.phone.isBlank() }
    if (ghostAppCount > 0) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "$ghostAppCount Old Ghost App Visitor(s)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            "Leftover from older v1.5 app before sign-in lock. Remove all in one tap.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    Button(
                        onClick = { onManageUser("", "cleanup_app_visitors", null, null) },
                        enabled = !isMutating,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_cleanup_ghost_visitors_button"),
                    ) { Text("Clean All") }
                }
            }
        }
    }
    if (webDropoffCount > 0) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "$webDropoffCount Web Form Drop-off(s)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            "Unsubmitted web hits (no phone/name). Safe cleanup — keeps all submitted leads.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    Button(
                        onClick = { onManageUser("", "cleanup_web_dropoffs", null, null) },
                        enabled = !isMutating,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_cleanup_web_dropoffs_button"),
                    ) { Text("Clean") }
                }
            }
        }
    }
    item {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            label = { Text("Search email, phone, city, name, or pay_...") },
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
        val matchesFilter = when (selectedFilter) {
            "ALL" -> true
            "LEADS_ONLY" -> !u.isAnonymousVisitor || u.phone.isNotBlank()
            "FORM_DROPOFF" -> u.isAnonymousVisitor && u.platform == "WEB" && u.phone.isBlank()
            "ONLINE" -> u.isOnline
            "VERIFIED_PAID" -> u.isVerifiedRazorpayPayment && (u.status == "TRIAL_ACTIVE" || u.status == "MONTHLY_ACTIVE")
            "MANUAL_GRANT" -> u.isManualGrant
            "HAS_PHONE" -> u.phone.isNotBlank()
            "BLOCKED" -> u.blocked
            else -> u.status == selectedFilter
        }
        val matchesQuery = q.isEmpty() ||
            u.email.lowercase().contains(q) ||
            u.contactEmail.lowercase().contains(q) ||
            u.phone.lowercase().contains(q) ||
            u.city.lowercase().contains(q) ||
            u.displayName.lowercase().contains(q) ||
            u.paymentId.lowercase().contains(q) ||
            u.verificationLabel.lowercase().contains(q) ||
            u.platform.lowercase().contains(q) ||
            u.activeAiModel.lowercase().contains(q) ||
            u.activeAiModelLabel.lowercase().contains(q) ||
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
            UserAdminCard(
                user = user,
                isMutating = isMutating,
                onManageUser = onManageUser,
                onRequestUnpause = onRequestUnpause,
                onRequestDelete = onRequestDelete,
                onRequestBlock = onRequestBlock,
                onInspectUser = onInspectUser,
            )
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
    summary: AdminSummary?,
    appConfig: RemoteAppConfig,
    onUpdateAppConfig: (Map<String, Any>) -> Unit,
    manualEmail: String,
    onEmailChange: (String) -> Unit,
    isMutating: Boolean,
    onManageUser: (String, String, Int?, String?) -> Unit,
    onRequestUnpauseEmail: (String) -> Unit,
    onClearResolvedAlerts: () -> Unit,
    onRunSelfTest: () -> Unit,
    onSendTestAlert: () -> Unit,
    onCopyLink: (String, String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val allUsers = summary?.users.orEmpty()
    val ghostAppCount = allUsers.count { it.isAnonymousVisitor && it.platform == "APP" }
    val webDropoffCount = allUsers.count { it.isAnonymousVisitor && it.platform == "WEB" && it.phone.isBlank() }
    val resolvedAlertCount = summary?.alerts?.count { it.resolved } ?: 0
    val feedCount = summary?.activityFeed?.size ?: 0
    item(key = "ctrl_campaign_links") {
        CampaignLinksCard(onCopyLink = onCopyLink)
    }
    item(key = "ctrl_maintenance_console") {
        PlatformMaintenanceCard(
            ghostAppCount = ghostAppCount,
            webDropoffCount = webDropoffCount,
            resolvedAlertCount = resolvedAlertCount,
            feedCount = feedCount,
            isMutating = isMutating,
            onManageUser = onManageUser,
            onClearResolvedAlerts = onClearResolvedAlerts,
            onRunSelfTest = onRunSelfTest,
        )
    }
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
                        onClick = { onManageUser(manualEmail, "grant_trial", 10, "trial") },
                        enabled = !isMutating && manualEmail.contains("@"),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+10d Trial") }
                    Button(
                        onClick = { onManageUser(manualEmail, "grant_monthly", 31, "monthly") },
                        enabled = !isMutating && manualEmail.contains("@"),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+31d ₹100") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onManageUser(manualEmail, "revoke", null, null) },
                        enabled = !isMutating && manualEmail.contains("@"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Pause User") }
                    Button(
                        onClick = { onRequestUnpauseEmail(manualEmail) },
                        enabled = !isMutating && manualEmail.contains("@"),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_manual_unpause_button"),
                    ) { Text("Unpause...") }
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
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    highlightError: Boolean = false,
    onClick: () -> Unit = {},
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlightError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (highlightError) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (highlightError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open $title details",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlightError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
private fun UnpaidFunnelCard(
    summary: AdminSummary,
    onOpenDrillDown: (AdminDrillDownTarget) -> Unit,
) {
    val f = summary.funnelStats
    val allUsers = summary.users
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Live Unpaid Funnel (Tap any box for details)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FunnelMiniStat("App", f.appUsers.toString(), Modifier.weight(1f)) {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "App Users (${f.appUsers})",
                            subtitle = "Users active inside Android App",
                            users = allUsers.filter { it.platform == "APP" },
                        ),
                    )
                }
                FunnelMiniStat("Website", f.webVisitors.toString(), Modifier.weight(1f)) {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Website Visitors (${f.webVisitors})",
                            subtitle = "Visitors browsing website",
                            users = allUsers.filter { it.platform == "WEB" },
                        ),
                    )
                }
                FunnelMiniStat("App+Web", f.bothPlatforms.toString(), Modifier.weight(1f)) {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "App + Website Users (${f.bothPlatforms})",
                            subtitle = "Active on both Android & Web",
                            users = allUsers.filter { it.platform == "APP+WEB" },
                        ),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FunnelMiniStat("Checkout Left", f.openedCheckoutUnpaid.toString(), Modifier.weight(1f)) {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Checkout Left (${f.openedCheckoutUnpaid})",
                            subtitle = "Opened Razorpay checkout but did not complete",
                            users = allUsers.filter {
                                it.status != "MONTHLY_ACTIVE" && it.status != "TRIAL_ACTIVE" && it.checkoutAttempts > 0
                            },
                        ),
                    )
                }
                FunnelMiniStat("Pricing Views", f.viewedPaywallUnpaid.toString(), Modifier.weight(1f)) {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Pricing Views (${f.viewedPaywallUnpaid})",
                            subtitle = "Viewed paywall / pricing without paying",
                            users = allUsers.filter {
                                it.status != "MONTHLY_ACTIVE" && it.status != "TRIAL_ACTIVE" && it.paywallViews > 0
                            },
                        ),
                    )
                }
                FunnelMiniStat("Paused", f.pausedUsers.toString(), Modifier.weight(1f)) {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Paused Users (${f.pausedUsers})",
                            subtitle = "Tap Unpause to restore with custom days",
                            users = allUsers.filter { it.status == "REVOKED" },
                        ),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                onClick = {
                    onOpenDrillDown(
                        AdminDrillDownTarget.UsersList(
                            title = "Callback Phones (${f.contactsCollected})",
                            subtitle = "Students & visitors who shared their phone number",
                            users = allUsers.filter { it.phone.isNotBlank() },
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("funnel_callback_phones_row"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Callback Phones Collected",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = f.contactsCollected.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Open phone list", modifier = Modifier.size(18.dp))
                }
            }
            if (f.topUnpaidReasons.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Why Users Haven't Paid (Tap for names)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                val maxReason = f.topUnpaidReasons.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                f.topUnpaidReasons.entries.forEach { (reason, count) ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onOpenDrillDown(
                                    AdminDrillDownTarget.UsersList(
                                        title = reason,
                                        subtitle = "$count unpaid user(s)",
                                        users = allUsers.filter { it.unpaidReason == reason },
                                    ),
                                )
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "View users", modifier = Modifier.size(16.dp))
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
private fun FunnelMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UserAdminCard(
    user: AdminUserEntry,
    isMutating: Boolean,
    onManageUser: (String, String, Int?, String?) -> Unit,
    onRequestUnpause: (UnpauseRequest) -> Unit,
    onRequestDelete: (AdminUserEntry) -> Unit = {},
    onRequestBlock: (AdminUserEntry) -> Unit = {},
    onInspectUser: (AdminUserEntry) -> Unit,
) {
    val context = LocalContext.current
    val statusColor = when {
        user.blocked -> MaterialTheme.colorScheme.error
        user.isManualGrant && (user.status == "TRIAL_ACTIVE" || user.status == "MONTHLY_ACTIVE") -> MaterialTheme.colorScheme.error
        user.status == "MONTHLY_ACTIVE" -> MaterialTheme.colorScheme.primary
        user.status == "TRIAL_ACTIVE" -> MaterialTheme.colorScheme.tertiary
        user.status == "TRIAL_EXPIRED" || user.status == "REVOKED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when {
        user.blocked -> "BLOCKED"
        user.isManualGrant && (user.status == "TRIAL_ACTIVE" || user.status == "MONTHLY_ACTIVE") -> "MANUAL GRANT"
        user.status == "MONTHLY_ACTIVE" -> "₹100 MONTHLY"
        user.status == "TRIAL_ACTIVE" -> "₹10 TRIAL"
        user.status == "TRIAL_EXPIRED" -> "EXPIRED / LEFT"
        user.status == "REVOKED" -> "PAUSED"
        user.journeyStage == "FORM_SUBMITTED" -> "FORM SUBMITTED"
        user.journeyStage == "FORM_DROPOFF" -> "FORM DROPOFF"
        user.journeyStage == "SIGNED_IN_UNPAID" -> "SIGNED IN"
        else -> if (user.isAnonymousVisitor) {
            if (user.phone.isNotBlank()) "FORM SUBMITTED" else "FORM DROPOFF"
        } else "UNPAID"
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
        onClick = { onInspectUser(user) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (user.isOnline) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SuccessEmerald),
                        )
                    }
                    Text(
                        user.displayName.ifBlank { user.email },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    if (user.isAnonymousVisitor) "Not signed in yet • ${user.email.removePrefix("visitor:")}" else user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val liveText = user.liveStatusLabel.ifBlank { if (user.isOnline) "ONLINE NOW" else "" }
                if (liveText.isNotBlank()) {
                    val liveColor = when {
                        user.isOnline -> SuccessEmerald
                        user.blocked || user.status == "REVOKED" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(shape = RoundedCornerShape(50), color = liveColor.copy(alpha = 0.14f)) {
                        Text(
                            liveText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = liveColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = platformColor.copy(alpha = 0.14f)) {
                    Text(
                        user.platform,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = platformColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.14f)) {
                    Text(
                        statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (user.activeAiModelLabel.isNotBlank() || user.activeAiModel.isNotBlank()) {
                val aiLabel = user.activeAiModelLabel.ifBlank { user.activeAiModel }
                Text(
                    text = "AI Model: $aiLabel",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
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
                text = "Verification: ${user.verificationLabel}" +
                    (if (user.isVerifiedRazorpayPayment) " (₹${user.amountPaidInr})" else "") +
                    " • Source: ${user.source} • Seen: ${formatAdminTime(user.lastSeenMs)}" +
                    (if (user.appVersion.isNotBlank()) " • v${user.appVersion}" else "") +
                    (if (user.paymentId.isNotBlank()) "\nPayment ID: ${user.paymentId}" else "") +
                    (if (user.expiresAtMs > 0L) "\nExpires: ${formatAdminTime(user.expiresAtMs)}" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = if (user.isManualGrant) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (user.phone.isNotBlank()) {
                val safePhone = user.phone.filter { it.isDigit() }.takeLast(10)
                val greetingName = user.displayName.takeIf { it.isNotBlank() && !it.startsWith("Visitor", ignoreCase = true) } ?: "ji"
                val waMessage = "Namaste $greetingName, main Prof. NEET team se baat kar raha hoon. Kya aapko ₹10 trial ya app use karne me koi help chahiye?"
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "+91 $safePhone",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            if (user.phoneCapturedAtMs > 0L) {
                                Text(
                                    text = formatAdminTime(user.phoneCapturedAtMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (user.city.isNotBlank()) {
                            Text(
                                text = "City / Address: ${user.city}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        if (user.contactEmail.isNotBlank()) {
                            Text(
                                text = "Email: ${user.contactEmail}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:+91$safePhone")),
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_user_call_button"),
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call student", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val encoded = Uri.encode(waMessage)
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$safePhone?text=$encoded")),
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_user_whatsapp_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "WhatsApp student", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (!user.isAnonymousVisitor) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onManageUser(user.email, "grant_trial", 10, "trial") },
                        enabled = !isMutating,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+10d", style = MaterialTheme.typography.labelMedium) }
                    OutlinedButton(
                        onClick = { onManageUser(user.email, "grant_monthly", 31, "monthly") },
                        enabled = !isMutating,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("+31d ₹100", style = MaterialTheme.typography.labelMedium) }
                    if (user.status == "REVOKED") {
                        Button(
                            onClick = {
                                onRequestUnpause(
                                    UnpauseRequest(
                                        email = user.email,
                                        displayName = user.displayName,
                                        pausedRemainingDays = user.pausedRemainingDays,
                                    ),
                                )
                            },
                            enabled = !isMutating,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_user_unpause_button"),
                        ) {
                            Text(
                                text = "Unpause...",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onManageUser(user.email, "revoke", null, null) },
                            enabled = !isMutating,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("Pause", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = { onRequestBlock(user) },
                    enabled = !isMutating,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (user.blocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_user_block_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = if (user.blocked) "Unblock user" else "Block user",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (user.blocked) "Unblock" else "Block",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = { onRequestDelete(user) },
                    enabled = !isMutating,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_user_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete user",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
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
            if (alert.resolved && alert.resolvedReason.isNotBlank()) {
                Text(
                    text = alert.resolvedReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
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

private fun androidx.compose.foundation.lazy.LazyListScope.globalAdminSearchContent(
    query: String,
    state: AdminUiState,
    summary: AdminSummary?,
    onJumpToTab: (Int) -> Unit,
    onResolveAlert: (String?, Boolean, Boolean) -> Unit,
    onTestAi: (String) -> Unit,
    onInspectUser: (AdminUserEntry) -> Unit,
) {
    val snap = state.aiSnapshot
    val matchingDiagnoses = snap?.healthSummary?.diagnoses.orEmpty().filter {
        it.displayName.lowercase().contains(query) ||
            it.target.lowercase().contains(query) ||
            it.status.lowercase().contains(query) ||
            it.detail.lowercase().contains(query) ||
            it.fix.lowercase().contains(query)
    }
    val matchingModels = snap?.modelQuotas.orEmpty().filter {
        it.displayName.lowercase().contains(query) ||
            it.model.lowercase().contains(query) ||
            it.provider.lowercase().contains(query) ||
            it.bestFor.lowercase().contains(query) ||
            it.levelStatus.lowercase().contains(query) ||
            it.lastError.lowercase().contains(query)
    }
    val matchingAlerts = summary?.alerts.orEmpty().filter {
        it.feature.lowercase().contains(query) ||
            it.message.lowercase().contains(query) ||
            it.suggestedFix.lowercase().contains(query) ||
            it.severity.lowercase().contains(query) ||
            it.resolvedReason.lowercase().contains(query)
    }
    val matchingUsers = summary?.users.orEmpty().filter {
        it.email.lowercase().contains(query) ||
            it.displayName.lowercase().contains(query) ||
            it.phone.lowercase().contains(query) ||
            it.city.lowercase().contains(query) ||
            it.paymentId.lowercase().contains(query) ||
            it.status.lowercase().contains(query) ||
            it.lastAction.lowercase().contains(query)
    }.take(10)

    val settingIndex = listOf(
        Triple("Live Trace Feed & Click History", "Inspect every website click, lead, payment & AI event live", 1),
        Triple("UTM Campaign Links & Maintenance Console", "Copy Instagram/YouTube/WhatsApp links & 1-tap cleanups", 5),
        Triple("ElevenLabs Free Voice (10K Cap)", "Toggle ON/OFF, free monthly quota, API key check", 4),
        Triple("All AI Health Check & Auto-Resolve", "Test Groq, OpenRouter, Gemini, Cerebras, Mistral, Cohere, NVIDIA, GitHub", 4),
        Triple("Feature Kill Switches", "Pause/enable Virtual Lab, Mentor, Doubt Solver, PDF Reader, Drills", 5),
        Triple("App Update Notification (APK Link)", "Push new versionCode & force-update notification to existing apps", 5),
        Triple("Manual User Pause / Unpause", "Grant 10d trial, 31d monthly, pause or restore custom days", 5),
        Triple("Razorpay Live Sync & Revenue", "Inspect exact captured payment IDs & refunds", 0),
        Triple("Backend Self-Test & Test Alert", "Check KV, Webhook, App Check & Firebase health", 5),
    ).filter { (title, desc, _) ->
        title.lowercase().contains(query) || desc.lowercase().contains(query)
    }

    val totalHits = matchingDiagnoses.size + matchingModels.size + matchingAlerts.size + matchingUsers.size + settingIndex.size
    item(key = "global_search_header") {
        Text(
            text = "Found $totalHits match(es) for \"$query\"",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }

    if (totalHits == 0) {
        item(key = "global_search_empty") {
            Text(
                text = "No matching AI model, error, setting, or user found. Try words like \"groq\", \"elevenlabs\", \"error\", \"update\", or a phone number.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    if (matchingAlerts.isNotEmpty()) {
        item(key = "gs_alerts_hdr") {
            Text("Errors & Alerts (${matchingAlerts.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(matchingAlerts, key = { "gs_alt_${it.id}" }) { alert ->
            AlertCard(alert = alert, isMutating = state.isMutating) {
                onResolveAlert(alert.id, false, false)
            }
        }
    }

    if (matchingDiagnoses.isNotEmpty()) {
        item(key = "gs_diag_hdr") {
            Text("AI Provider Health (${matchingDiagnoses.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(matchingDiagnoses, key = { "gs_diag_${it.target}" }) { d ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = { onJumpToTab(4) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${d.displayName} • ${d.status}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(d.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (d.target != "gemini_firebase" && d.status != "NEEDS_KEY") {
                        OutlinedButton(onClick = { onTestAi(d.target) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Test")
                        }
                    }
                }
            }
        }
    }

    if (matchingModels.isNotEmpty()) {
        item(key = "gs_models_hdr") {
            Text("AI Models (${matchingModels.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(matchingModels, key = { "gs_mq_${it.key}" }) { mq ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = { onJumpToTab(4) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mq.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Left: ${mq.remainingToday}/${mq.dailyFreeLimit} • ${mq.levelStatus}" +
                                (if (mq.bestFor.isNotBlank()) " • ${mq.bestFor}" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Open AI tab")
                }
            }
        }
    }

    if (settingIndex.isNotEmpty()) {
        item(key = "gs_settings_hdr") {
            Text("Settings & Controls (${settingIndex.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(settingIndex, key = { "gs_set_${it.first}" }) { (title, desc, tabIdx) ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = { onJumpToTab(tabIdx) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Jump to setting")
                }
            }
        }
    }

    if (matchingUsers.isNotEmpty()) {
        item(key = "gs_users_hdr") {
            Text("Users (${matchingUsers.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(matchingUsers, key = { "gs_usr_${it.email}" }) { u ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = { onInspectUser(u) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.displayName.ifBlank { u.email }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${u.status}${if (u.phone.isNotBlank()) " • +91 ${u.phone}" else ""}${if (u.city.isNotBlank()) " • ${u.city}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Inspect user")
                }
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
