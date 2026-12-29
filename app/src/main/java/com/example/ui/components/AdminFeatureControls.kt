package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.admin.RemoteAppConfig

@Composable
internal fun FeatureKillSwitchesCard(
    appConfig: RemoteAppConfig,
    isMutating: Boolean,
    onUpdateAppConfig: (Map<String, Any>) -> Unit,
) {
    val f = appConfig.features
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_feature_switches_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Manual Feature ON/OFF Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Limit puri hone se pehle kisi bhi feature ko manually OFF rakhein",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FeatureToggleRow(
                label = "AI Virtual Lab (Interactive Workflows)",
                subtitle = "Topic-based AI 3D/2D experiment generator",
                checked = f.aiVirtualLab,
                enabled = !isMutating,
                testTag = "admin_toggle_ai_virtual_lab",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("aiVirtualLab" to it))) },
            )
            HorizontalDivider()
            FeatureToggleRow(
                label = "Gemini Direct (Firebase AI Free Tier)",
                subtitle = "Master kill-switch before daily quota expires",
                checked = f.geminiDirect,
                enabled = !isMutating,
                testTag = "admin_toggle_gemini_direct",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("geminiDirect" to it))) },
            )
            HorizontalDivider()
            FeatureToggleRow(
                label = "AI Mentor Chat",
                subtitle = "NCERT-anchored mentor conversation",
                checked = f.aiMentor,
                enabled = !isMutating,
                testTag = "admin_toggle_ai_mentor",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("aiMentor" to it))) },
            )
            HorizontalDivider()
            FeatureToggleRow(
                label = "Doubt Solver (Text & Photo)",
                subtitle = "4-part doubt explanations",
                checked = f.doubtSolver,
                enabled = !isMutating,
                testTag = "admin_toggle_doubt_solver",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("doubtSolver" to it))) },
            )
            HorizontalDivider()
            FeatureToggleRow(
                label = "PDF Audio Reader AI",
                subtitle = "Line explanation & live translation",
                checked = f.pdfAiReader,
                enabled = !isMutating,
                testTag = "admin_toggle_pdf_ai_reader",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("pdfAiReader" to it))) },
            )
            HorizontalDivider()
            FeatureToggleRow(
                label = "AI Drill MCQ Generator",
                subtitle = "Fresh NCERT & Assertion-Reason questions",
                checked = f.drillGenerator,
                enabled = !isMutating,
                testTag = "admin_toggle_drill_generator",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("drillGenerator" to it))) },
            )
            HorizontalDivider()
            FeatureToggleRow(
                label = "In-App Update Notification Banner",
                subtitle = "Show APK update alert to existing users",
                checked = f.updateBanner,
                enabled = !isMutating,
                testTag = "admin_toggle_update_banner",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("updateBanner" to it))) },
            )
            HorizontalDivider()
            FeatureToggleRow(
                label = "Require Mobile SMS OTP Verification",
                subtitle = "Turn ON only after enabling Phone Auth + Blaze SMS in Firebase Console",
                checked = f.requirePhoneOtp,
                enabled = !isMutating,
                testTag = "admin_toggle_require_phone_otp",
                onToggle = { onUpdateAppConfig(mapOf("features" to mapOf("requirePhoneOtp" to it))) },
            )

            HorizontalDivider()
            Text(
                text = "Virtual Lab Free Daily Limit: ${appConfig.aiVirtualLabDailyFreeLimit}/day per device",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Limit hit hone par students ko Recharge / Pro Upgrade card dikhega.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0, 3, 5, 10, 20)) { limit ->
                    FilterChip(
                        selected = appConfig.aiVirtualLabDailyFreeLimit == limit,
                        onClick = { onUpdateAppConfig(mapOf("aiVirtualLabDailyFreeLimit" to limit)) },
                        label = { Text(if (limit == 0) "0 (Pause)" else "$limit/day") },
                        enabled = !isMutating,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
internal fun AppUpdatePublisherCard(
    appConfig: RemoteAppConfig,
    isMutating: Boolean,
    onUpdateAppConfig: (Map<String, Any>) -> Unit,
) {
    var versionCodeStr by remember(appConfig.latestVersionCode) { mutableStateOf(appConfig.latestVersionCode.toString()) }
    var versionName by remember(appConfig.latestVersionName) { mutableStateOf(appConfig.latestVersionName) }
    var title by remember(appConfig.updateTitle) { mutableStateOf(appConfig.updateTitle) }
    var message by remember(appConfig.updateMessage) { mutableStateOf(appConfig.updateMessage) }
    var apkUrl by remember(appConfig.apkDownloadUrl) { mutableStateOf(appConfig.apkDownloadUrl) }
    var forceUpdate by remember(appConfig.forceUpdate) { mutableStateOf(appConfig.forceUpdate) }

    LaunchedEffect(appConfig.updatedAtMs) {
        versionCodeStr = appConfig.latestVersionCode.toString()
        versionName = appConfig.latestVersionName
        title = appConfig.updateTitle
        message = appConfig.updateMessage
        apkUrl = appConfig.apkDownloadUrl
        forceUpdate = appConfig.forceUpdate
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_update_publisher_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("App Update & APK Publisher", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Current APK: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = versionCodeStr,
                    onValueChange = { versionCodeStr = it.filter(Char::isDigit).take(5) },
                    label = { Text("Version Code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = versionName,
                    onValueChange = { versionName = it.take(20) },
                    label = { Text("Version Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Notification Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = message,
                onValueChange = { message = it.take(400) },
                label = { Text("What's New / Update Steps") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = apkUrl,
                onValueChange = { apkUrl = it.take(300) },
                label = { Text("Direct APK Download URL (https://...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Force Update Alert", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Disables 'Later' button until user updates", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = forceUpdate, onCheckedChange = { forceUpdate = it })
            }

            Button(
                onClick = {
                    val codeNum = versionCodeStr.toIntOrNull()?.coerceAtLeast(1) ?: BuildConfig.VERSION_CODE
                    onUpdateAppConfig(
                        mapOf(
                            "latestVersionCode" to codeNum,
                            "latestVersionName" to versionName.trim().ifBlank { BuildConfig.VERSION_NAME },
                            "updateTitle" to title.trim().ifBlank { "Prof. NEET Update Available" },
                            "updateMessage" to message.trim(),
                            "apkDownloadUrl" to apkUrl.trim(),
                            "forceUpdate" to forceUpdate,
                        )
                    )
                },
                enabled = !isMutating && apkUrl.trim().startsWith("https://"),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("admin_publish_update_button"),
            ) {
                Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Publish Update Alert")
            }
        }
    }
}
