package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExplanationDepth
import com.example.data.ProfessorVoiceSettings

private val InstructionPresets = listOf(
    "Calm & Zero Fluff" to "No greetings or filler. Explain calmly directly from the point, give one simple daily-life example, and note the NEET trap.",
    "Easy Hindi Style" to "Ekdam aasan rozmarra ki Hindi mein matlab samjhao, heavy shabd avoid karo, sirf clear concept aur example do.",
    "NCERT Exam Focus" to "Focus strictly on NCERT facts, exceptions, and Assertion-Reason traps. Skip extra stories.",
    "Quick Revision" to "Keep it crisp: direct 1-line meaning, key fact or formula, and 1 fast recall trick.",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfessorSettingsSheet(
    currentSettings: ProfessorVoiceSettings,
    onSave: (ProfessorVoiceSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    var readLineFirst by remember(currentSettings) { mutableStateOf(currentSettings.readLineFirst) }
    var avoidGreetings by remember(currentSettings) { mutableStateOf(currentSettings.avoidGreetings) }
    var lockLanguage by remember(currentSettings) { mutableStateOf(currentSettings.lockLanguage) }
    var voiceReadOnly by remember(currentSettings) { mutableStateOf(currentSettings.voiceReadOnly) }
    var autoSyncPdfPage by remember(currentSettings) { mutableStateOf(currentSettings.autoSyncPdfPage) }
    var autoAdvancePages by remember(currentSettings) { mutableStateOf(currentSettings.autoAdvancePages) }
    var pauseAfterEachLine by remember(currentSettings) { mutableStateOf(currentSettings.pauseAfterEachLine) }
    var depth by remember(currentSettings) { mutableStateOf(currentSettings.explanationDepth) }
    var customInstruction by remember(currentSettings) { mutableStateOf(currentSettings.customInstruction) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AI Professor Customization",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Playback & Language Lock toggles
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Lock AI language always",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Always teaches in your chosen Hindi / English medium without needing to ask again.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = lockLanguage,
                            onCheckedChange = { lockLanguage = it },
                            modifier = Modifier.testTag("switch_lock_language"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Read book only (No explain)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Reads full book pages continuously as audio. Cross-questions still work anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = voiceReadOnly,
                            onCheckedChange = { voiceReadOnly = it },
                            modifier = Modifier.testTag("switch_voice_read_only"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Auto-sync with open PDF page",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Automatically reads & analyzes each page as soon as you open or flip it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoSyncPdfPage,
                            onCheckedChange = { autoSyncPdfPage = it },
                            modifier = Modifier.testTag("switch_auto_sync_pdf"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Auto-advance to next page",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Flips to the next PDF page automatically when continuous book reading finishes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoAdvancePages,
                            onCheckedChange = { autoAdvancePages = it },
                            modifier = Modifier.testTag("switch_auto_advance_pages"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Pause after each line (for doubts)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Stops Audio AI on every line so you can ask doubts & cross-questions before moving ahead.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = pauseAfterEachLine,
                            onCheckedChange = { pauseAfterEachLine = it },
                            modifier = Modifier.testTag("switch_pause_after_each_line"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Read full book line first",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Speaks the complete NCERT sentence first, then explains its meaning.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = readLineFirst,
                            onCheckedChange = { readLineFirst = it },
                            modifier = Modifier.testTag("switch_read_line_first"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "No repetitive greetings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Skips \"Hello bacche / Namaste / Aaj hum padhenge\" and jumps straight to the concept.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = avoidGreetings,
                            onCheckedChange = { avoidGreetings = it },
                            modifier = Modifier.testTag("switch_avoid_greetings"),
                        )
                    }
                }
            }

            // Explanation depth
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "EXPLANATION LENGTH & DEPTH",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExplanationDepth.entries.forEach { d ->
                        FilterChip(
                            selected = depth == d,
                            onClick = { depth = d },
                            label = { Text(d.label) },
                            modifier = Modifier.testTag("depth_chip_${d.name.lowercase()}"),
                        )
                    }
                }
            }

            // Quick style presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text(
                        text = "QUICK STYLE PRESETS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InstructionPresets.forEach { (label, prompt) ->
                        FilterChip(
                            selected = customInstruction.trim() == prompt,
                            onClick = { customInstruction = prompt },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // Custom instruction text box
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "YOUR CUSTOM AI INSTRUCTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = customInstruction,
                    onValueChange = { if (it.length <= 600) customInstruction = it },
                    placeholder = {
                        Text("Example: Explain calmly without greetings, give 1 daily life example, highlight NEET traps clearly...")
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_ai_instruction_input"),
                )
                Text(
                    text = "${customInstruction.length}/600 • Voice tip: say \"sirf read karo\" or \"explain karo\" anytime!",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        readLineFirst = true
                        avoidGreetings = true
                        lockLanguage = true
                        voiceReadOnly = false
                        autoSyncPdfPage = true
                        autoAdvancePages = true
                        pauseAfterEachLine = false
                        depth = ExplanationDepth.BALANCED
                        customInstruction = ""
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reset_professor_settings_button"),
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = {
                        onSave(
                            ProfessorVoiceSettings(
                                readLineFirst = readLineFirst,
                                avoidGreetings = avoidGreetings,
                                explanationDepth = depth,
                                customInstruction = customInstruction,
                                lockLanguage = lockLanguage,
                                voiceReadOnly = voiceReadOnly,
                                autoSyncPdfPage = autoSyncPdfPage,
                                autoAdvancePages = autoAdvancePages,
                                pauseAfterEachLine = pauseAfterEachLine,
                            )
                        )
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("save_professor_settings_button"),
                ) {
                    Text("Save Instructions")
                }
            }
        }
    }
}
