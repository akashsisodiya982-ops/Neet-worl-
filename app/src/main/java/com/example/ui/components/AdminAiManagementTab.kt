package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.AdminUiState
import com.example.admin.AiHealthDiagnosis
import com.example.admin.AiModelQuotaStatus
import com.example.admin.AiOverallHealth
import com.example.admin.AiProviderStatus
import com.example.admin.ElevenLabsStatus
import com.example.admin.FreeServiceMeter
import com.example.admin.PaidUpgradeItem
import com.example.data.MultiAiRouterClient
import com.example.data.NcertKnowledgeEngine
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TrapAmberBright

private const val DEFAULT_CLOUDFLARE_SECRETS_URL =
    "https://dash.cloudflare.com/?to=/:account/workers-and-pages"

private fun defaultApiKeyUrlForProvider(provider: String): String = when (provider.lowercase()) {
    "gemini_firebase" -> "https://console.firebase.google.com/project/gen-lang-client-0843910767/genai"
    "groq" -> "https://console.groq.com/keys"
    "openrouter" -> "https://openrouter.ai/settings/keys"
    "gemini" -> "https://aistudio.google.com/apikey"
    "cerebras" -> "https://cloud.cerebras.ai/"
    "github" -> "https://github.com/settings/tokens"
    "mistral" -> "https://console.mistral.ai/api-keys"
    "nvidia" -> "https://build.nvidia.com/explore/discover"
    "cohere" -> "https://dashboard.cohere.com/api-keys"
    "huggingface" -> "https://huggingface.co/settings/tokens"
    "sambanova" -> "https://cloud.sambanova.ai/apis"
    "siliconflow" -> "https://cloud.siliconflow.cn/account/ak"
    "zhipu" -> "https://open.bigmodel.cn/usercenter/apikeys"
    "pollinations" -> "https://text.pollinations.ai/"
    "elevenlabs" -> "https://elevenlabs.io/app/settings/api-keys"
    "workers_ai" -> DEFAULT_CLOUDFLARE_SECRETS_URL
    else -> DEFAULT_CLOUDFLARE_SECRETS_URL
}

private fun defaultSecretNameForProvider(provider: String): String = when (provider.lowercase()) {
    "groq" -> "GROQ_API_KEY"
    "openrouter" -> "OPENROUTER_API_KEY"
    "gemini" -> "GEMINI_API_KEY"
    "cerebras" -> "CEREBRAS_API_KEY"
    "github" -> "GITHUB_MODELS_TOKEN"
    "mistral" -> "MISTRAL_API_KEY"
    "nvidia" -> "NVIDIA_API_KEY"
    "cohere" -> "COHERE_API_KEY"
    "huggingface" -> "HF_TOKEN"
    "sambanova" -> "SAMBANOVA_API_KEY"
    "siliconflow" -> "SILICONFLOW_API_KEY"
    "zhipu" -> "ZHIPU_API_KEY"
    "pollinations" -> "ENABLE_POLLINATIONS"
    "elevenlabs" -> "ELEVENLABS_API_KEY"
    else -> ""
}

private val FallbackServiceMeters = listOf(
    FreeServiceMeter("firebase_ai_spark", "Firebase AI Logic (Gemini Client)", "Primary AI & Vision", "Spark free tier quotas (App Check protected)", "When upgrading Firebase to Blaze pay-as-you-go", "https://console.firebase.google.com/project/gen-lang-client-0843910767/usage/details"),
    FreeServiceMeter("firebase_auth", "Firebase Auth (Google Sign-In)", "Authentication", "50,000 MAU free", "Beyond 50K monthly active users (Blaze plan)", "https://console.firebase.google.com/project/gen-lang-client-0843910767/authentication/users"),
    FreeServiceMeter("cf_workers_free", "Cloudflare Workers (Payment & AI API)", "Backend & Edge", "100,000 requests / day free", "Above 100K req/day ($5/mo Workers Paid)", "https://dash.cloudflare.com/?to=/:account/workers/plans"),
    FreeServiceMeter("cf_kv_free", "Cloudflare KV Storage", "Database / Cache", "100K reads/day • 1K writes/day • 1 GB free", "Above free write/read caps ($5/mo Workers Paid)", "https://dash.cloudflare.com/?to=/:account/workers/kv/namespaces"),
    FreeServiceMeter("github_pages_actions", "GitHub Pages + Actions APK Builds", "Hosting & CI/CD", "Unlimited static pages + 2,000 CI min/mo", "Private repo heavy CI builds ($4+/mo)", "https://github.com/akashsisodiya982-ops/Neet-worl-/actions"),
    FreeServiceMeter("android_tts_mlkit", "Android TTS + ML Kit OCR", "Voice & PDF Scanning", "Unlimited (100% on-device ₹0)", "Never — optional cloud TTS only if enabled", "https://developers.google.com/ml-kit"),
)

private val FallbackUpgradeCatalog = listOf(
    PaidUpgradeItem("openrouter_credits", "OpenRouter $10 Credit Unlock", "Multi-Model Backup", "50 RPD free (:free models)", "$10 one-time (~₹850)", "1,000 free RPD (20× upgrade)", "OPENROUTER_API_KEY", "Best first paid step: permanently boosts rotating :free daily limits.", "https://openrouter.ai/credits"),
    PaidUpgradeItem("groq_dev", "Groq Developer Tier", "Fast LLM & Reasoning", "~100 RPD/model • ~10 RPM • ~8K TPM", "Pay-as-you-go (~₹4–₹50 / 1M tok)", "₹500 – ₹3,000 / mo", "GROQ_API_KEY", "Removes 100 RPD / 10 RPM caps for instant Physics & MCQ solutions.", "https://console.groq.com/settings/billing"),
    PaidUpgradeItem("gemini_blaze", "Firebase Blaze (Gemini Paid)", "Primary Multimodal AI", "Spark free tier limits", "Free quota first, then pay-per-token", "₹800 – ₹5,000 / mo", "Firebase Project Billing", "Scales Gemini Vision doubt photos, PDF reader & structured MCQs.", "https://console.firebase.google.com/project/gen-lang-client-0843910767/usage/details"),
    PaidUpgradeItem("openai_api", "OpenAI API (GPT-4o / o3-mini)", "Top Reasoning & Vision", "No permanent free tier", "Min $5 prepaid (~₹425)", "₹2,000 – ₹15,000 / mo", "OPENAI_API_KEY", "Optional premium cross-checking for ultra-hard Physics/Chemistry.", "https://platform.openai.com/settings/organization/billing/overview"),
    PaidUpgradeItem("anthropic_claude", "Anthropic Claude API", "Deep Tutoring", "No permanent free tier", "Min $5 prepaid (~₹425)", "₹2,000 – ₹15,000 / mo", "ANTHROPIC_API_KEY", "Long-form Hindi/English conceptual tutoring at scale.", "https://console.anthropic.com/settings/billing"),
    PaidUpgradeItem("mistral_api", "Mistral AI API", "Multilingual Fallback", "Experiment free rate limit", "Pay-as-you-go (~₹20–₹180 / 1M tok)", "₹300 – ₹2,000 / mo", "MISTRAL_API_KEY", "Independent provider for answer cross-verification.", "https://console.mistral.ai/billing"),
    PaidUpgradeItem("cloudflare_paid", "Cloudflare Workers Paid + R2", "Backend & Storage", "100K req/day • 1K KV writes/day", "$5 / mo (~₹425/mo)", "₹425 / mo fixed", "Cloudflare Dashboard", "Scales past 100K daily requests & adds large RAG storage.", "https://dash.cloudflare.com/?to=/:account/workers/plans"),
    PaidUpgradeItem("pinecone_qdrant", "Vector DB (Qdrant / Pinecone)", "Semantic NCERT RAG", "Free starter cluster", "Free starter → $25/mo (~₹2,100/mo)", "₹0 → ₹2,100 / mo", "QDRANT_API_KEY", "Full textbook semantic search for high-precision NEET retrieval.", "https://cloud.qdrant.io/"),
    PaidUpgradeItem("elevenlabs_tts", "ElevenLabs / Sarvam Hindi Voice", "Natural Audio Professor", "Small monthly free quota", "$5–$22 / mo (~₹425–₹1,900/mo)", "₹425 – ₹2,500 / mo", "ELEVENLABS_API_KEY", "Upgrades Android TTS to studio-quality Hindi/Hinglish voice.", "https://elevenlabs.io/pricing"),
    PaidUpgradeItem("stt_whisper", "Cloud Speech-to-Text (Whisper)", "Voice Doubt STT", "On-device Android STT free", "~$0.006/min (~₹0.50/min)", "₹0 → ₹500+/mo", "GROQ_API_KEY / OPENAI_API_KEY", "High-accuracy Hinglish/Hindi voice transcription backup.", "https://console.groq.com/docs/speech-text"),
    PaidUpgradeItem("resend_email_sms", "Email & SMS Alerts (Resend / MSG91)", "OTP & Outage Alerts", "Resend 3,000 emails/mo free", "Free → ₹500–₹2,000 / mo", "₹0 → ₹1,200 / mo", "RESEND_API_KEY / MSG91_KEY", "Automated payment receipts, streak reminders & outage alerts.", "https://resend.com/pricing"),
    PaidUpgradeItem("sentry_monitoring", "Sentry Error Monitoring", "Crash Alerts", "Free (5K events/mo)", "Free → $26/mo (~₹2,200/mo)", "₹0 → ₹2,200 / mo", "SENTRY_DSN", "Detailed stack traces & ANR tracking across thousands of devices.", "https://sentry.io/pricing/"),
    PaidUpgradeItem("google_play_console", "Google Play Developer Account", "Official Play Store", "Direct APK on GitHub free", "$25 one-time (~₹2,100)", "One-time fee", "Play Console Account", "Removes sideload warning & enables Play Store auto-updates.", "https://play.google.com/console/signup"),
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
    val cfSecretsUrl = snap?.cloudflareSecretsUrl?.takeIf { it.isNotBlank() } ?: DEFAULT_CLOUDFLARE_SECRETS_URL

    // 0. Live Online Students & Active AI Models Breakdown
    if (snap != null) {
        item(key = "ai_live_online_users") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SuccessEmerald.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, SuccessEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Live Online: ${snap.onlineUsersCount} Student(s) • Tracked: ${snap.totalTrackedUsers}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (snap.modelBreakdown.isEmpty()) {
                        Text(
                            text = "Students selecting or using an AI model will appear here live.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        snap.modelBreakdown.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.modelLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Online: ${item.onlineCount} • Users: ${item.totalUsers}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.onlineCount > 0) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 1. Zero-Cost Safety Banner & Financial Control Summary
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
                        text = "Free-Only AI Lock: ON • Est. Monthly Spend ₹0.00",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Paid APIs stay strictly AUTO-OFF. Tap 'Get API Key' under any model to generate a key, then tap 'Cloudflare' to connect it.",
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
                Text("Refresh Quotas")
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

    if (snap != null && snap.healthSummary.diagnoses.isNotEmpty()) {
        item(key = "ai_health_summary_card") {
            AiHealthSummaryCard(
                health = snap.healthSummary,
                isLoading = state.isAiLoading,
                isMutating = state.isMutating,
                cloudflareSecretsUrl = cfSecretsUrl,
                onCheckAll = { onTestAi("all") },
                onCheckTarget = { onTestAi(it) },
                onToggleProvider = { providerId, enabled ->
                    onUpdateAiConfig(
                        mapOf(
                            "toggleProviderId" to providerId,
                            "toggleProviderEnabled" to enabled,
                        )
                    )
                },
                onOpenUrl = onOpenUrl,
            )
        }
    }

    // ElevenLabs Free-Tier Voice Control Card (Hard 10,000 chars/month cap + ON/OFF toggle)
    item(key = "elevenlabs_free_card") {
        val el = snap?.elevenLabs ?: ElevenLabsStatus()
        ElevenLabsFreeControlCard(
            status = el,
            isMutating = state.isMutating,
            isLoading = state.isAiLoading,
            cloudflareSecretsUrl = cfSecretsUrl,
            onToggle = { enabled -> onUpdateAiConfig(mapOf("elevenLabsEnabled" to enabled)) },
            onTest = { onTestAi("elevenlabs") },
            onOpenUrl = onOpenUrl,
        )
    }

    if (!snap?.lastTestDetail.isNullOrBlank()) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = snap.lastTestDetail,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }

    // 2. Live Financial Control Center & Budget Alerts
    item {
        val currentBudget = snap?.monthlyBudgetLimitInr ?: 0
        val alertPct = snap?.budgetAlertPercent ?: 80
        val st = snap?.stats
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Financial Control Center", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Current Spend: ₹${st?.estimatedCostInr ?: 0} / Budget Cap: ₹$currentBudget • Alert at $alertPct% limit",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "API: ₹0 • Hosting (GH Pages): ₹0 • Backend/KV (CF Free): ₹0 • Voice/OCR (On-Device): ₹0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (snap != null) {
                    Text("Monthly Budget Alert Cap", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(0, 500, 1500, 3000)) { amt ->
                            FilterChip(
                                selected = currentBudget == amt,
                                onClick = { onUpdateAiConfig(mapOf("monthlyBudgetLimitInr" to amt)) },
                                label = { Text(if (amt == 0) "₹0 Lock" else "₹$amt") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    Text("Warn Before Free Limit Ends At", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(70, 80, 90).forEach { pct ->
                            FilterChip(
                                selected = alertPct == pct,
                                onClick = { onUpdateAiConfig(mapOf("budgetAlertPercent" to pct)) },
                                label = { Text("$pct%") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // 3. Live AI Usage KPIs (Server + Local Device + RAG Index)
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
                        "Push payment-backend updates to load live per-model quota bars from Cloudflare."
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

    // 4. Per-Model Free Limit Level Bars + ON/OFF Switch + Quick Switch Primary
    if (snap != null && snap.modelQuotas.isNotEmpty()) {
        item {
            Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Live Model Limit Levels (Used vs Free Cap)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Covers Groq, OpenRouter (:free), Gemini, Mistral, Cerebras, GitHub, NVIDIA, Cohere, Hugging Face, SambaNova, SiliconFlow, Zhipu & Pollinations. Toggle any provider or model ON/OFF anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(snap.modelQuotas, key = { it.key }) { mq ->
            ModelQuotaLevelCard(
                quota = mq,
                isMutating = state.isMutating,
                cloudflareSecretsUrl = cfSecretsUrl,
                onOpenUrl = onOpenUrl,
                onToggleModel = { enabled ->
                    onUpdateAiConfig(
                        mapOf(
                            "toggleModelKey" to mq.key,
                            "toggleModelEnabled" to enabled,
                        )
                    )
                },
                onMakePrimary = {
                    val patch = when (mq.provider) {
                        "groq" -> when {
                            mq.model.contains("120b") -> mapOf("groqReasoningModel" to mq.model, "groqEnabled" to true)
                            mq.model.contains("20b") -> mapOf("groqFastModel" to mq.model, "groqEnabled" to true)
                            else -> mapOf("groqGeneralModel" to mq.model, "groqEnabled" to true)
                        }
                        "openrouter" -> if (mq.model.contains("-vl")) {
                            mapOf("openRouterVisionModel" to mq.model, "openRouterEnabled" to true)
                        } else {
                            mapOf("openRouterTextModel" to mq.model, "openRouterEnabled" to true)
                        }
                        else -> emptyMap()
                    }
                    if (patch.isNotEmpty()) {
                        onUpdateAiConfig(patch + mapOf("toggleModelKey" to mq.key, "toggleModelEnabled" to true))
                    }
                },
            )
        }
    }

    // 5. Active Free Providers Master Switches
    if (snap != null) {
        item {
            Text("Provider Master Switches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(snap.providers, key = { it.id }) { p ->
            ProviderStatusCard(
                provider = p,
                isMutating = state.isMutating,
                cloudflareSecretsUrl = cfSecretsUrl,
                onOpenUrl = onOpenUrl,
                onToggle = { enabled ->
                    onUpdateAiConfig(
                        mapOf(
                            "toggleProviderId" to p.id,
                            "toggleProviderEnabled" to enabled,
                        )
                    )
                },
            )
        }

        // Router Controls & Quota Protection
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Smart Router & Quota Protection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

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

    // 6. All Running Free Services Limit Meters
    val meters = snap?.serviceMeters?.takeIf { it.isNotEmpty() } ?: FallbackServiceMeters
    item {
        Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("All Free Services & When Paid Starts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Track every free infrastructure service so you know exactly when paid billing would start.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    items(meters, key = { it.id }) { svc ->
        FreeServiceMeterCard(meter = svc, onOpenUrl = onOpenUrl)
    }

    // 7. Paid Services Future Marketplace (1-click official pricing links, AUTO-OFF)
    val catalog = snap?.paidUpgradeCatalog?.takeIf { it.isNotEmpty() } ?: FallbackUpgradeCatalog
    item {
        Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Paid Services Future Marketplace", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Locked AUTO-OFF until you approve budget & add keys. Shows Free Plan, Paid Cost, API Key & Billing Link.",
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
private fun ModelQuotaLevelCard(
    quota: AiModelQuotaStatus,
    isMutating: Boolean,
    cloudflareSecretsUrl: String,
    onOpenUrl: (String) -> Unit,
    onToggleModel: (Boolean) -> Unit,
    onMakePrimary: () -> Unit,
) {
    val barColor = when (quota.levelStatus) {
        "EXHAUSTED" -> MaterialTheme.colorScheme.error
        "NEAR_LIMIT" -> TrapAmberBright
        "PAUSED", "NEEDS_KEY" -> MaterialTheme.colorScheme.outline
        else -> SuccessEmerald
    }
    val statusBadge = when (quota.levelStatus) {
        "EXHAUSTED" -> "LIMIT HIT"
        "NEAR_LIMIT" -> "NEAR LIMIT"
        "PAUSED" -> "PAUSED"
        "NEEDS_KEY" -> "NEEDS KEY"
        else -> "HEALTHY"
    }
    val fraction = (quota.percentUsed / 100f).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (quota.levelStatus == "EXHAUSTED" || quota.levelStatus == "NEAR_LIMIT") 1.5.dp else 1.dp,
            color = if (quota.levelStatus == "EXHAUSTED") MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            else if (quota.levelStatus == "NEAR_LIMIT") TrapAmberBright.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = quota.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (quota.isActivePrimary) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                Text(
                                    "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${quota.capability} • ${quota.model}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (quota.bestFor.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = "Best for: ${quota.bestFor}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Switch(
                    checked = quota.enabled,
                    enabled = !isMutating,
                    onCheckedChange = onToggleModel,
                )
            }

            // Visual Free Quota Level Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (quota.levelStatus == "NEAR_LIMIT" || quota.levelStatus == "EXHAUSTED") {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = barColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = "Used: ${quota.usedToday} / ${quota.dailyFreeLimit} RPD (${quota.percentUsed}%) • Left: ${quota.remainingToday}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(shape = RoundedCornerShape(50), color = barColor.copy(alpha = 0.16f)) {
                        Text(
                            statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = barColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                )
            }

            Text(
                text = "Online Now: ${quota.onlineUsersCount} • Students Using: ${quota.activeUsersCount} • Month: ${quota.usedMonth} • ${quota.rpmLimit} RPM${if (quota.tpmLimit > 0) " • ${quota.tpmLimit} TPM" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = if (quota.onlineUsersCount > 0) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (quota.onlineUsersCount > 0) FontWeight.SemiBold else FontWeight.Normal,
            )
            Text(
                text = "Reset: ${quota.resetHint} • Paid starts: ${quota.whenPaidStarts}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (!quota.isActivePrimary && quota.configured) {
                OutlinedButton(
                    onClick = onMakePrimary,
                    enabled = !isMutating,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Switch Active Routing to This Model")
                }
            }
            val apiUrl = quota.apiKeyUrl.ifBlank { defaultApiKeyUrlForProvider(quota.provider) }
            val secretName = quota.apiSecretName.ifBlank { defaultSecretNameForProvider(quota.provider) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onOpenUrl(apiUrl) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (secretName.isNotBlank()) "Get API Key" else "Official Site",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = { onOpenUrl(cloudflareSecretsUrl) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (secretName.isNotBlank()) "Connect CF ($secretName)" else "Connect CF",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (quota.lastError.isNotBlank()) {
                Text(
                    text = "Last error: ${quota.lastError}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FreeServiceMeterCard(
    meter: FreeServiceMeter,
    onOpenUrl: (String) -> Unit,
) {
    val barColor = if (meter.status == "NEAR_LIMIT") TrapAmberBright else SuccessEmerald
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(meter.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(meter.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(50), color = barColor.copy(alpha = 0.16f)) {
                    Text(
                        if (meter.status == "NEAR_LIMIT") "NEAR CAP" else "FREE ₹0",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = barColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text("Free Limit: ${meter.freeLimit}", style = MaterialTheme.typography.bodySmall)
            if (meter.dailyLimit > 0) {
                val frac = (meter.percentUsed / 100f).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { frac },
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                )
                Text(
                    text = "Today: ${meter.usedToday} / ${meter.dailyLimit} (${meter.percentUsed}%) • Left: ${(meter.dailyLimit - meter.usedToday).coerceAtLeast(0)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("Paid starts: ${meter.whenPaidStarts}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            OutlinedButton(
                onClick = { onOpenUrl(meter.url) },
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("View Live Quota Console")
            }
        }
    }
}

@Composable
private fun ProviderStatusCard(
    provider: AiProviderStatus,
    isMutating: Boolean,
    cloudflareSecretsUrl: String,
    onOpenUrl: (String) -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val toggleable = provider.id != "gemini_firebase" && provider.id != "workers_ai"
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
                } else if (provider.id == "gemini_firebase") {
                    Surface(shape = RoundedCornerShape(50), color = SuccessEmerald.copy(alpha = 0.16f)) {
                        Text(
                            "PRIMARY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SuccessEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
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
            val apiUrl = provider.apiKeyUrl.ifBlank { defaultApiKeyUrlForProvider(provider.id) }
            val secretName = provider.apiSecretName.ifBlank { defaultSecretNameForProvider(provider.id) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                OutlinedButton(
                    onClick = { onOpenUrl(apiUrl) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (secretName.isNotBlank()) "Generate Key ($secretName)" else "Open Console",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = { onOpenUrl(cloudflareSecretsUrl) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(0.85f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cloudflare Secrets", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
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
            if (item.freePlan.isNotBlank()) {
                Text("Free Plan: ${item.freePlan}", style = MaterialTheme.typography.labelSmall, color = SuccessEmerald)
            }
            Text(
                text = "Budget: ${item.monthlyBudgetHint}" +
                    (if (item.apiKeyName.isNotBlank()) " • Key: ${item.apiKeyName}" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

@Composable
private fun AiHealthSummaryCard(
    health: AiOverallHealth,
    isLoading: Boolean,
    isMutating: Boolean,
    cloudflareSecretsUrl: String,
    onCheckAll: () -> Unit,
    onCheckTarget: (String) -> Unit,
    onToggleProvider: (String, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val headerColor = if (health.overallHealthy) SuccessEmerald else MaterialTheme.colorScheme.error
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (health.overallHealthy) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        },
        border = BorderStroke(1.dp, headerColor.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (health.overallHealthy) Icons.Rounded.HealthAndSafety else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = headerColor,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (health.overallHealthy) "AI Health Check: Healthy" else "AI Health Check: Needs Attention",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = health.summaryLine.ifBlank { "${health.workingCount} working • ${health.issueCount} stuck • ${health.needsKeyCount} missing keys" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            health.diagnoses.forEach { d ->
                AiHealthDiagnosisRow(
                    diagnosis = d,
                    isLoading = isLoading,
                    isMutating = isMutating,
                    cloudflareSecretsUrl = cloudflareSecretsUrl,
                    onCheck = { onCheckTarget(d.target) },
                    onToggle = { enabled -> onToggleProvider(d.target, enabled) },
                    onOpenUrl = onOpenUrl,
                )
            }

            OutlinedButton(
                onClick = onCheckAll,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Check All AI Health & Auto-Resolve Alerts")
            }
        }
    }
}

@Composable
private fun AiHealthDiagnosisRow(
    diagnosis: AiHealthDiagnosis,
    isLoading: Boolean,
    isMutating: Boolean,
    cloudflareSecretsUrl: String,
    onCheck: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val badgeColor = when (diagnosis.status) {
        "HEALTHY" -> SuccessEmerald
        "ERROR", "LIMIT_HIT" -> MaterialTheme.colorScheme.error
        "COOLDOWN" -> TrapAmberBright
        else -> MaterialTheme.colorScheme.outline
    }
    val apiUrl = diagnosis.apiKeyUrl.ifBlank { defaultApiKeyUrlForProvider(diagnosis.target) }
    val secretName = diagnosis.apiSecretName.ifBlank { defaultSecretNameForProvider(diagnosis.target) }
    val isToggleable = diagnosis.target != "gemini_firebase"
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = when (diagnosis.status) {
                        "HEALTHY" -> Icons.Rounded.CheckCircle
                        "ERROR", "LIMIT_HIT", "COOLDOWN" -> Icons.Rounded.ErrorOutline
                        else -> Icons.Rounded.Lock
                    },
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "${diagnosis.displayName} • ${diagnosis.status.replace('_', ' ')}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = diagnosis.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (diagnosis.fix.isNotBlank()) {
                        Text(
                            text = "Fix: ${diagnosis.fix}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isToggleable) {
                    Switch(
                        checked = diagnosis.enabled,
                        enabled = !isMutating,
                        onCheckedChange = onToggle,
                    )
                } else {
                    Surface(shape = RoundedCornerShape(50), color = SuccessEmerald.copy(alpha = 0.16f)) {
                        Text(
                            "PRIMARY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SuccessEmerald,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            if (diagnosis.target != "gemini_firebase" && diagnosis.status != "NEEDS_KEY" && diagnosis.enabled) {
                OutlinedButton(
                    onClick = onCheck,
                    enabled = !isLoading,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test ${diagnosis.displayName}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onOpenUrl(apiUrl) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (secretName.isNotBlank()) "Get API Key" else "Open Console",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (diagnosis.target != "gemini_firebase") {
                    OutlinedButton(
                        onClick = { onOpenUrl(cloudflareSecretsUrl) },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CF Secrets", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ElevenLabsFreeControlCard(
    status: ElevenLabsStatus,
    isMutating: Boolean,
    isLoading: Boolean,
    cloudflareSecretsUrl: String,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val barColor = when (status.levelStatus) {
        "EXHAUSTED" -> MaterialTheme.colorScheme.error
        "NEAR_LIMIT" -> TrapAmberBright
        "PAUSED", "NEEDS_KEY" -> MaterialTheme.colorScheme.outline
        else -> SuccessEmerald
    }
    val fraction = (status.percentUsed / 100f).coerceIn(0f, 1f)
    val apiUrl = status.apiKeyUrl.ifBlank { defaultApiKeyUrlForProvider("elevenlabs") }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, barColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = barColor)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ElevenLabs Free Voice (10K Cap)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = status.statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Switch(
                    checked = status.enabled,
                    enabled = !isMutating,
                    onCheckedChange = onToggle,
                )
            }

            Text(
                text = "Used: ${status.usedMonthChars} / ${status.monthlyCharLimit} chars (${status.percentUsed}%) • Left: ${status.remainingChars}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            LinearProgressIndicator(
                progress = { fraction },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
            )
            Text(
                text = status.whenPaidStarts,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (status.lastError.isNotBlank()) {
                Text(
                    text = "Last error: ${status.lastError}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onTest,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Check Free Quota")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onOpenUrl(apiUrl) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Get ElevenLabs Key", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onOpenUrl(cloudflareSecretsUrl) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cloudflare Secrets", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

