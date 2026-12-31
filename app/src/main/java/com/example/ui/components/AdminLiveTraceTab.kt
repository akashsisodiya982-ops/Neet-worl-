package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.AdminActivityEvent
import com.example.admin.AdminUserEntry
import com.example.admin.WebsiteMetrics
import com.example.ui.theme.SuccessEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LiveTraceCategories = listOf(
    "ALL" to "All",
    "WEBSITE" to "Website",
    "APP" to "App",
    "AI_MODEL" to "AI Model",
    "LEAD" to "Leads",
    "PAYMENT" to "Payments",
)

private const val WEBSITE_BASE_URL = "https://akashsisodiya982-ops.github.io/Neet-worl-/"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCommandCenterBanner(
    onlineCount: Int,
    feedCount: Int,
    realLeadsCount: Int,
    onJumpToLive: () -> Unit,
    onJumpToUsers: () -> Unit,
    onJumpToAi: () -> Unit,
    onJumpToControls: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_command_center_banner"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Admin verified shield",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome, Admin Command Center",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "You are excluded from all student counts, leads & AI metrics",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onJumpToLive,
                    label = { Text("Live Trace ($feedCount)") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_cc_live_chip"),
                )
                FilterChip(
                    selected = false,
                    onClick = onJumpToUsers,
                    label = { Text("Leads ($realLeadsCount) • Online ($onlineCount)") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_cc_users_chip"),
                )
                FilterChip(
                    selected = false,
                    onClick = onJumpToAi,
                    label = { Text("AI Hub") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_cc_ai_chip"),
                )
                FilterChip(
                    selected = false,
                    onClick = onJumpToControls,
                    label = { Text("Controls") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_cc_controls_chip"),
                )
            }
        }
    }
}

@Composable
fun WebsiteAnalyticsFunnelCard(
    metrics: WebsiteMetrics,
    realPaidCount: Int,
    onOpenLiveFeed: () -> Unit,
    onResetMetrics: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_web_funnel_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timeline,
                    contentDescription = "Website funnel analytics",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Website Conversion Funnel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (metrics.updatedAtMs > 0L) {
                            "Updated ${formatTraceTime(metrics.updatedAtMs)} • Admin clicks excluded"
                        } else {
                            "Tracks every visitor click after you push & redeploy"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val rows = listOf(
                Triple("Page Opens" to metrics.pageOpens, "Forms" to metrics.formSubmissions, "Pricing" to metrics.pricingViews),
                Triple("APK Taps" to metrics.downloadClicks, "WhatsApp" to metrics.whatsappClicks, "Calls" to metrics.callClicks),
                Triple("Guide" to metrics.guideStarts, "Feedback" to metrics.feedbackClicks, "Paid" to realPaidCount),
            )
            rows.forEach { (a, b, c) ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FunnelStatTile(label = a.first, value = a.second, modifier = Modifier.weight(1f))
                    FunnelStatTile(label = b.first, value = b.second, modifier = Modifier.weight(1f))
                    FunnelStatTile(
                        label = c.first,
                        value = c.second,
                        highlight = c.first == "Paid" && c.second > 0,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onOpenLiveFeed,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_funnel_open_live"),
                ) {
                    Text("Open Live Trace")
                }
                OutlinedButton(
                    onClick = onResetMetrics,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_funnel_reset_metrics"),
                ) {
                    Text("Reset Stats")
                }
            }
        }
    }
}

@Composable
private fun FunnelStatTile(
    label: String,
    value: Int,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlight) SuccessEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (highlight) SuccessEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) SuccessEmerald else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LatestEventsPreviewCard(
    events: List<AdminActivityEvent>,
    onViewAll: () -> Unit,
    onInspectEvent: (AdminActivityEvent) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_latest_events_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = "Latest activity events",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Latest Live Events",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onViewAll,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_latest_events_view_all"),
                ) {
                    Text("View All (${events.size})", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (events.isEmpty()) {
                Text(
                    text = "No events recorded yet. Once students open the website or use the app, every click appears here in real time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                events.take(5).forEachIndexed { index, evt ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ActivityEventRow(event = evt, onClick = { onInspectEvent(evt) })
                }
            }
        }
    }
}

fun LazyListScope.liveTraceContent(
    events: List<AdminActivityEvent>,
    users: List<AdminUserEntry>,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    isMutating: Boolean,
    onInspectUser: (AdminUserEntry) -> Unit,
    onClearFeed: () -> Unit,
) {
    item(key = "live_trace_header") {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timeline,
                    contentDescription = "Live trace feed",
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Platform Trace (${events.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Every website click, lead, payment & AI action • Tap any row to trace user",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onClearFeed,
                    enabled = !isMutating && events.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_live_clear_feed_button"),
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear feed", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    item(key = "live_trace_search") {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            label = { Text("Filter by student, screen, action, source...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_live_search_input"),
        )
    }

    item(key = "live_trace_categories") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LiveTraceCategories) { (code, label) ->
                FilterChip(
                    selected = selectedCategory == code,
                    onClick = { onCategoryChange(code) },
                    label = { Text(label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_live_cat_${code.lowercase()}"),
                )
            }
        }
    }

    val q = searchQuery.trim().lowercase()
    val filtered = events.filter { evt ->
        val matchesCategory = when (selectedCategory) {
            "ALL" -> true
            "WEBSITE" -> evt.platform.equals("WEB", ignoreCase = true)
            "APP" -> evt.platform.equals("APP", ignoreCase = true)
            else -> evt.category.equals(selectedCategory, ignoreCase = true)
        }
        val matchesQuery = q.isEmpty() ||
            evt.actorName.lowercase().contains(q) ||
            evt.actorId.lowercase().contains(q) ||
            evt.screen.lowercase().contains(q) ||
            evt.action.lowercase().contains(q) ||
            evt.detail.lowercase().contains(q) ||
            evt.source.lowercase().contains(q)
        matchesCategory && matchesQuery
    }

    if (filtered.isEmpty()) {
        item(key = "live_trace_empty") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (events.isEmpty()) {
                        "No live events recorded yet. Open your website with a UTM link or use the app as a student to see real-time tracing."
                    } else {
                        "No events match this filter."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    } else {
        items(filtered, key = { it.id.ifBlank { "${it.tsMs}_${it.actorId}_${it.action}" } }) { evt ->
            val matchedUser = findMatchingUser(users, evt.actorId)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = { if (matchedUser != null) onInspectUser(matchedUser) },
                enabled = matchedUser != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ActivityEventRow(
                    event = evt,
                    hasProfileMatch = matchedUser != null,
                    modifier = Modifier.padding(12.dp),
                    onClick = if (matchedUser != null) ({ onInspectUser(matchedUser) }) else null,
                )
            }
        }
    }
}

@Composable
private fun ActivityEventRow(
    event: AdminActivityEvent,
    hasProfileMatch: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val isWeb = event.platform.equals("WEB", ignoreCase = true)
    val platformColor = if (isWeb) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val catColor = when (event.category.uppercase(Locale.US)) {
        "LEAD" -> SuccessEmerald
        "PAYMENT" -> MaterialTheme.colorScheme.primary
        "AI_MODEL" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(shape = RoundedCornerShape(6.dp), color = platformColor.copy(alpha = 0.14f)) {
                    Text(
                        text = if (isWeb) "WEB" else "APP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = platformColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Surface(shape = RoundedCornerShape(6.dp), color = catColor.copy(alpha = 0.12f)) {
                    Text(
                        text = event.category.replace('_', ' '),
                        style = MaterialTheme.typography.labelSmall,
                        color = catColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.actorName.ifBlank { "Visitor" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatTraceTime(event.tsMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = listOf(event.screen, event.action).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val metaParts = buildList {
                    if (event.detail.isNotBlank()) add(event.detail)
                    if (event.source.isNotBlank()) add("via ${event.source}")
                    if (event.appVersion.isNotBlank()) add("v${event.appVersion}")
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (hasProfileMatch) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Inspect user journey",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
fun CampaignLinksCard(
    onCopyLink: (label: String, url: String) -> Unit,
) {
    val links = listOf(
        Triple("Instagram Bio / Reels", "Tracks clicks as instagram", "${WEBSITE_BASE_URL}?utm_source=instagram"),
        Triple("Facebook Page / Groups", "Tracks clicks as facebook", "${WEBSITE_BASE_URL}?utm_source=facebook"),
        Triple("YouTube Description", "Tracks clicks as youtube", "${WEBSITE_BASE_URL}?utm_source=youtube"),
        Triple("WhatsApp Broadcast", "Tracks clicks as whatsapp", "${WEBSITE_BASE_URL}?utm_source=whatsapp"),
        Triple("Admin Test Form Preview", "Force-opens student form", "${WEBSITE_BASE_URL}?showform=1"),
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_campaign_links_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = "Campaign tracking links",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Campaign Tracking Links (UTM)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Copy & share these links so Admin shows exact traffic source",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            links.forEach { (label, hint, url) ->
                OutlinedButton(
                    onClick = { onCopyLink(label, url) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_copy_utm_${label.lowercase().substringBefore(' ')}"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label link", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Copy", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun PlatformMaintenanceCard(
    ghostAppCount: Int,
    webDropoffCount: Int,
    resolvedAlertCount: Int,
    feedCount: Int,
    isMutating: Boolean,
    onManageUser: (String, String, Int?, String?) -> Unit,
    onClearResolvedAlerts: () -> Unit,
    onRunSelfTest: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_maintenance_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = "Platform maintenance",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Platform Maintenance Console",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Safe 1-tap cleanups — real students & payments are untouched",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onManageUser("", "cleanup_app_visitors", null, null) },
                    enabled = !isMutating && ghostAppCount > 0,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_maint_clean_ghosts"),
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ghosts ($ghostAppCount)", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onManageUser("", "cleanup_web_dropoffs", null, null) },
                    enabled = !isMutating && webDropoffCount > 0,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_maint_clean_dropoffs"),
                ) {
                    Text("Drop-offs ($webDropoffCount)", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onClearResolvedAlerts,
                    enabled = !isMutating && resolvedAlertCount > 0,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_maint_clear_alerts"),
                ) {
                    Text("Alerts ($resolvedAlertCount)", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onManageUser("", "clear_activity_feed", null, null) },
                    enabled = !isMutating && feedCount > 0,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_maint_clear_feed"),
                ) {
                    Text("Clear Feed ($feedCount)", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onManageUser("", "reset_web_metrics", null, null) },
                    enabled = !isMutating,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_maint_reset_web_stats"),
                ) {
                    Text("Reset Web Stats", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                Button(
                    onClick = onRunSelfTest,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_maint_self_test"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Run Self-Test", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

fun findMatchingUser(users: List<AdminUserEntry>, actorId: String): AdminUserEntry? {
    val clean = actorId.trim().lowercase()
    if (clean.isBlank()) return null
    return users.firstOrNull { u ->
        u.email.equals(clean, ignoreCase = true) ||
            (clean.startsWith("visitor:") && u.email.equals(clean, ignoreCase = true)) ||
            ("visitor:${u.email.removePrefix("visitor:")}".equals(clean, ignoreCase = true))
    }
}

private fun formatTraceTime(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(epochMs))
}
