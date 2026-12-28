package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.AdminUiState
import com.example.admin.AiProviderStatus
import com.example.admin.PaidUpgradeItem
import com.example.data.MultiAiRouterClient
import com.example.data.NcertKnowledgeEngine

private val FallbackUpgradeCatalog = listOf(
    PaidUpgradeItem("openrouter_credits", "OpenRouter $10 Credit Unlock", "Multi-Model Backup", "$10 one-time (~₹850)", "1,000 free RPD (20× upgrade)", "Best first paid step: permanently boosts rotating :free daily limits.", "https://openrouter.ai/credits"),
    PaidUpgradeItem("groq_dev", "Groq Developer Tier", "Fast LLM & Reasoning", "Pay-as-you-go (~₹4–₹50 / 1M tok)", "₹500 – ₹3,000 / mo", "Removes 100 RPD / 10 RPM caps for instant Physics & MCQ solutions.", "https://console.groq.com/settings/billing"),
    PaidUpgradeItem("gemini_blaze", "Firebase Blaze (Gemini Paid)", "Primary Multimodal AI", "Free quota first, then pay-per-token", "₹800 – ₹5,000 / mo", "Scales Gemini Vision doubt photos, PDF reader & structured MCQs.", "https://console.firebase.google.com/project/gen-lang-client-0843910767/usage/details"),
    PaidUpgradeItem("openai_api", "OpenAI API (GPT-4o / o3-mini)", "Top Reasoning & Vision", "Min $5 prepaid (~₹425)", "₹2,000 – ₹15,000 / mo", "Optional premium cross-checking for ultra-hard Physics/Chemistry.", "https://platform.openai.com/settings/organization/billing/overview"),
    PaidUpgradeItem("anthropic_claude", "Anthropic Claude API", "Deep Tutoring", "Min $5 prepaid (~₹425)", "₹2,000 – ₹15,000 / mo", "Long-form Hindi/English conceptual tutoring at scale.", "https://console.anthropic.com/settings/billing"),
    PaidUpgradeItem("cloudflare_paid", "Cloudflare Workers Paid + R2", "Backend & Storage", "$5 / mo (~₹425/mo)", "₹425 / mo fixed", "Scales past 100K daily requests & adds large RAG storage.", "https://dash.cloudflare.com/?to=/:account/workers/plans"),
    PaidUpgradeItem("pinecone_qdrant", "Vector DB (Qdrant / Pinecone)", "Semantic NCERT RAG", "Free starter → $25/mo (~₹2,100/mo)", "₹0 → ₹2,100 / mo", "Full textbook semantic search for high-precision NEET retrieval.", "https://cloud.qdrant.io/"),
    PaidUpgradeItem("elevenlabs_tts", "ElevenLabs / Sarvam Hindi Voice", "Natural Audio Professor", "$5–$22 / mo (~₹425–₹1,900/mo)", "₹425 – ₹2,500 / mo", "Upgrades Android TTS to studio-quality Hindi/Hinglish voice.", "https://elevenlabs.io/pricing"),
    PaidUpgradeItem("sentry_monitoring", "Sentry Error Monitoring", "Crash Alerts", "Free (5K events) → $26/mo (~₹2,200/mo)", "₹0 → ₹2,200 / mo", "Detailed stack traces & ANR tracking across thousands of devices.", "https://sentry.io/pricing/"),
    PaidUpgradeItem("google_play_console", "Google Play Developer Account", "Official Play Store", "$25 one-time (~₹2,100)", "One-time fee", "Removes sideload warning & enables Play Store auto-updates.", "https://play.google.com/console/signup"),
)

fun LazyListScope.aiManagementContent(
    state: AdminUiState,
    onRefreshAi: () -> Unit,
    onTestAi: (String) -> Unit,
    onUpdateAiConfig: (Map<String, Any>) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val snap = state.aiSnapshot
    val localStats = MultiAiRouterClient.snapshotStats()

    // Zero-Cost Safety Banner
    item {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Free-Only AI Lock: ON • Est. Spend ₹0.00",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Paid APIs never activate automatically. OpenRouter strictly enforces ':free' models.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }

    // Actions row
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onRefreshAi,
                enabled = !state.isAiLoading,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                if (state.isAiLoading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refresh AI")
            }
            OutlinedButton(
                onClick = { onTestAi("all") },
                enabled = !state.isAiLoading,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test Free Keys")
            }
        }
    }

    if (!snap?.lastTestDetail.isNullOrBlank()) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = snap?.lastTestDetail.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }

    // Live AI Usage KPIs (Server + Local Device + RAG Index)
    item {
        val st = snap?.stats
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Usage, Caching & NCERT RAG", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = if (st != null) {
                        "Server Total: ${st.totalRequests} • OK: ${st.successRequests} • Fail: ${st.failedRequests} • Cache Hits: ${st.cacheHits} • Today: ${st.todayRequests} • Cooldowns: ${snap.activeCooldownCount}"
                    } else {
                        "Push backend updates to load live server router stats."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Device Cache Hits: ${localStats.cacheHits} • Duplicate Blocked: ${localStats.dedupPrevented} • Verified NCERT RAG Entries: ${NcertKnowledgeEngine.totalIndexedEntries}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    // Active Free Providers
    if (snap != null) {
        item {
            Text("Connected Free AI Providers", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(snap.providers, key = { it.id }) { p ->
            ProviderStatusCard(
                provider = p,
                isMutating = state.isMutating,
                onToggle = { enabled ->
                    when (p.id) {
                        "groq" -> onUpdateAiConfig(mapOf("groqEnabled" to enabled))
                        "openrouter" -> onUpdateAiConfig(mapOf("openRouterEnabled" to enabled))
                    }
                },
            )
        }

        // Model Switchers & Cost-Saving Controls
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Smart Router & Model Selection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    if (snap.groqModels.isNotEmpty()) {
                        Text("Groq Fast/General Model", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(snap.groqModels) { m ->
                                FilterChip(
                                    selected = snap.config.groqFastModel == m,
                                    onClick = { onUpdateAiConfig(mapOf("groqFastModel" to m)) },
                                    label = { Text(m.substringAfterLast('/')) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }

                    if (snap.openRouterModels.isNotEmpty()) {
                        Text("OpenRouter Model (:free locked)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(snap.openRouterModels) { m ->
                                FilterChip(
                                    selected = snap.config.openRouterTextModel == m,
                                    onClick = { onUpdateAiConfig(mapOf("openRouterTextModel" to m)) },
                                    label = { Text(m.substringAfterLast('/')) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Response Caching (24h)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Instant ₹0 reply on repeated doubts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = snap.config.cacheEnabled,
                            onCheckedChange = { onUpdateAiConfig(mapOf("cacheEnabled" to it)) },
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("2nd-Model Cross-Check", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Extra accuracy check on hard numericals (uses 2× quota)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = snap.config.crossCheckEnabled,
                            onCheckedChange = { onUpdateAiConfig(mapOf("crossCheckEnabled" to it)) },
                        )
                    }

                    Text("Per-User Daily Free Limit: ${snap.config.dailyUserLimit}/day", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(20, 40, 80).forEach { limit ->
                            FilterChip(
                                selected = snap.config.dailyUserLimit == limit,
                                onClick = { onUpdateAiConfig(mapOf("dailyUserLimit" to limit)) },
                                label = { Text("$limit/day") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Paid Platform & API Upgrade Catalog (1-click official pricing links, AUTO-OFF)
    val catalog = snap?.paidUpgradeCatalog?.takeIf { it.isNotEmpty() } ?: FallbackUpgradeCatalog
    item {
        Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Paid API & Big-Platform Upgrade Catalog", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Locked OFF until you decide to upgrade. Tap any card to open the official billing page & see exact cost.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    items(catalog, key = { it.id }) { item ->
        PaidUpgradeCard(item = item, onOpenUrl = onOpenUrl)
    }
}

@Composable
private fun ProviderStatusCard(
    provider: AiProviderStatus,
    isMutating: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val toggleable = provider.id == "groq" || provider.id == "openrouter"
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(provider.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(provider.statusLabel, style = MaterialTheme.typography.labelSmall, color = if (provider.configured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (toggleable) {
                    Switch(
                        checked = provider.enabled,
                        enabled = !isMutating,
                        onCheckedChange = onToggle,
                    )
                }
            }
            Text("Model: ${provider.activeModel}", style = MaterialTheme.typography.bodySmall)
            Text("Free Limit: ${provider.freeLimitSummary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (provider.requests > 0) {
                Text(
                    "Calls: ${provider.requests} (OK ${provider.success} / Fail ${provider.failed}) • Avg ${provider.avgLatencyMs}ms • Cost ₹0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (provider.lastError.isNotBlank()) {
                Text("Last error: ${provider.lastError}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PaidUpgradeCard(item: PaidUpgradeItem, onOpenUrl: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(
                        "AUTO-OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text("${item.category} • ${item.estimatedCost}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text("Budget: ${item.monthlyBudgetHint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(item.whyNeeded, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = { onOpenUrl(item.url) },
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Billing / Connect API")
            }
        }
    }
}
