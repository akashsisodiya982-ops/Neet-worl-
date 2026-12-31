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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiTaskKind
import com.example.data.MistakeEntry
import com.example.data.MistakeReason
import com.example.data.MultiAiRouterClient
import com.example.data.NcertTrapQuestion
import com.example.data.NcertTrapQuestionBank
import com.example.data.NeetSubject
import com.example.data.TeachingLanguage
import com.example.data.TrapFormat
import com.example.ui.theme.SuccessEmerald
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NcertTrapDrillSheet(
    activeLanguage: TeachingLanguage,
    userEmail: String,
    onAddMistake: (MistakeEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subjectFilter by remember { mutableStateOf<NeetSubject?>(null) }
    var formatFilter by remember { mutableStateOf<TrapFormat?>(null) }
    var currentIdx by remember { mutableIntStateOf(0) }
    var selectedOpt by remember { mutableStateOf<Int?>(null) }
    var aiTrapText by remember { mutableStateOf<String?>(null) }
    var aiLoading by remember { mutableStateOf(false) }

    val pool = remember(subjectFilter, formatFilter) {
        NcertTrapQuestionBank.questions.filter { q ->
            (subjectFilter == null || q.subject == subjectFilter) &&
                (formatFilter == null || q.format == formatFilter)
        }.ifEmpty { NcertTrapQuestionBank.questions }
    }
    val safeIdx = currentIdx.coerceIn(0, (pool.size - 1).coerceAtLeast(0))
    val current = pool[safeIdx]
    val answered = selectedOpt != null
    val isCorrect = selectedOpt == current.correctIndex
    val optionLetters = listOf("A", "B", "C", "D")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("ncert_trap_drill_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NCERT 2025+ Trap Drills",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Statement I/II, Assertion–Reason & NCERT Exceptions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close trap drills")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()

            LazyColumn(
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = subjectFilter == null,
                            onClick = { subjectFilter = null; currentIdx = 0; selectedOpt = null },
                            label = { Text("All") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        listOf(NeetSubject.BIOLOGY, NeetSubject.CHEMISTRY, NeetSubject.PHYSICS).forEach { s ->
                            FilterChip(
                                selected = subjectFilter == s,
                                onClick = { subjectFilter = s; currentIdx = 0; selectedOpt = null },
                                label = { Text(s.shortLabel) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = formatFilter == null,
                            onClick = { formatFilter = null; currentIdx = 0; selectedOpt = null },
                            label = { Text("All Formats") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        TrapFormat.entries.forEach { f ->
                            FilterChip(
                                selected = formatFilter == f,
                                onClick = { formatFilter = f; currentIdx = 0; selectedOpt = null },
                                label = { Text(f.label) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }

                // Active Question Card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text(
                                        text = "${current.subject.shortLabel} • ${current.format.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Text("${safeIdx + 1}/${pool.size}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = current.question,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "NCERT Ref: ${current.ncertRef}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )

                            current.options.forEachIndexed { idx, optText ->
                                val isPicked = selectedOpt == idx
                                val isRightOpt = idx == current.correctIndex
                                val bg = when {
                                    !answered -> MaterialTheme.colorScheme.surfaceContainer
                                    isRightOpt -> SuccessEmerald.copy(alpha = 0.16f)
                                    isPicked && !isRightOpt -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                }
                                val borderCol = when {
                                    !answered -> MaterialTheme.colorScheme.outlineVariant
                                    isRightOpt -> SuccessEmerald
                                    isPicked && !isRightOpt -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                }
                                Surface(
                                    onClick = {
                                        if (!answered) {
                                            selectedOpt = idx
                                            if (idx != current.correctIndex) {
                                                onAddMistake(current.toMistakeEntry(optionLetters.getOrElse(idx) { "A" }))
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg,
                                    border = BorderStroke(1.dp, borderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("trap_option_$idx"),
                                ) {
                                    Text(
                                        text = "(${optionLetters.getOrElse(idx) { "?" }}) $optText",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }

                            if (answered) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isCorrect) SuccessEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(
                                                imageVector = if (isCorrect) Icons.Rounded.Verified else Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = if (isCorrect) SuccessEmerald else MaterialTheme.colorScheme.error,
                                            )
                                            Text(
                                                text = if (isCorrect) "+4 Marks! Trap Beat!" else "−1 Mark (Added to Mistake Diary)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isCorrect) SuccessEmerald else MaterialTheme.colorScheme.error,
                                            )
                                        }
                                        Text("Trap Alert: ${current.trapAlert}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(current.explanation, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        onAddMistake(current.toMistakeEntry(selectedOpt?.let { optionLetters.getOrElse(it) { "A" } } ?: "Flagged"))
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                    Text("Save Trap")
                                }
                                Button(
                                    onClick = {
                                        currentIdx = (safeIdx + 1) % pool.size
                                        selectedOpt = null
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Text("Next Trap →")
                                }
                            }
                        }
                    }
                }

                // AI Fresh Trap Generator (uses free-locked multi-AI router!)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Generate Fresh Trap (Free Multi-AI Router)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = {
                                    aiLoading = true
                                    aiTrapText = null
                                    val subj = current.subject
                                    val taskKind = when (subj) {
                                        NeetSubject.PHYSICS -> AiTaskKind.PHYSICS_NUMERICAL
                                        NeetSubject.CHEMISTRY -> AiTaskKind.CHEMISTRY_REACTION
                                        else -> AiTaskKind.BIOLOGY_NCERT
                                    }
                                    scope.launch {
                                        val res = MultiAiRouterClient.tryRouteViaServerFree(
                                            taskKind = taskKind,
                                            prompt = "Create 1 tricky NEET-UG 2025+ style ${current.format.label} question from '${current.chapter}' (${subj.shortLabel}). Include: Question, Options (A)-(D), Correct Option, exact NCERT Chapter Ref (do NOT invent page numbers), and 1-line Trap Alert.",
                                            language = activeLanguage,
                                        )
                                        aiLoading = false
                                        aiTrapText = if (res.ok && res.text.isNotBlank()) {
                                            "[${res.provider.uppercase()} • ${res.model}]\n\n${res.text}"
                                        } else {
                                            "Free AI router busy: ${res.fallbackMessage.ifBlank { "Add a free provider key in Cloudflare Worker Secrets" }}"
                                        }
                                    }
                                },
                                enabled = !aiLoading,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                if (aiLoading) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.padding(end = 8.dp))
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                                }
                                Text(if (aiLoading) "Generating..." else "Generate New NCERT Trap")
                            }
                            if (!aiTrapText.isNullOrBlank()) {
                                Text(aiTrapText.orEmpty(), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun NcertTrapQuestion.toMistakeEntry(selectedLetter: String): MistakeEntry {
    val letters = listOf("A", "B", "C", "D")
    return MistakeEntry(
        subject = subject,
        chapter = chapter,
        questionText = question,
        options = options.mapIndexed { i, o -> "(${letters.getOrElse(i) { "?" }}) $o" },
        selectedOption = selectedLetter,
        correctOption = letters.getOrElse(correctIndex) { "A" },
        explanation = "$trapAlert $explanation",
        ncertRef = ncertRef,
        reason = MistakeReason.MISREAD_TRAP,
        marksLost = 5,
    )
}
