package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SavedCustomTopicTest
import com.example.data.TopicTestAngle
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TrapAmberBright

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomTopicTestPlayerContent(
    test: SavedCustomTopicTest,
    currentIndex: Int,
    answers: Map<Int, Int>,
    markedReview: Set<Int>,
    elapsedSec: Int,
    onSelectIndex: (Int) -> Unit,
    onPickOption: (Int, Int) -> Unit,
    onClearOption: (Int) -> Unit,
    onToggleReview: (Int) -> Unit,
    onSubmit: () -> Unit,
) {
    val safeIdx = currentIndex.coerceIn(0, (test.questions.size - 1).coerceAtLeast(0))
    val q = test.questions[safeIdx]
    val picked = answers[safeIdx]
    val isMarked = safeIdx in markedReview
    val letters = listOf("A", "B", "C", "D")
    val mm = elapsedSec / 60
    val ss = elapsedSec % 60

    LazyColumn(
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Timer & progress bar
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "%02d:%02d".format(mm, ss),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Q ${safeIdx + 1}/${test.questions.size} • ${answers.size} answered",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onSubmit,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Submit", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Question card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                q.angle.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                            Text(
                                q.difficulty.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        if (q.subTopic.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Text(
                                    q.subTopic,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = q.questionText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Options A-D
        itemsIndexed(q.options) { optIdx, optText ->
            val selected = picked == optIdx
            Surface(
                onClick = { onPickOption(safeIdx, optIdx) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "${letters.getOrElse(optIdx) { "A" }}.",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = optText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Navigation & review actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onToggleReview(safeIdx) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(
                        Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = if (isMarked) TrapAmberBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isMarked) "Flagged" else "Review", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onClearOption(safeIdx) },
                    enabled = picked != null,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { if (safeIdx > 0) onSelectIndex(safeIdx - 1) },
                    enabled = safeIdx > 0,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text("Previous")
                }
                Button(
                    onClick = {
                        if (safeIdx < test.questions.size - 1) onSelectIndex(safeIdx + 1) else onSubmit()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(if (safeIdx < test.questions.size - 1) "Next" else "Finish & Score")
                }
            }
        }

        // Question palette
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "Question Palette (${test.questions.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                test.questions.indices.forEach { idx ->
                    val bg = when {
                        idx == safeIdx -> MaterialTheme.colorScheme.primary
                        idx in markedReview -> TrapAmberBright.copy(alpha = 0.35f)
                        answers.containsKey(idx) -> SuccessEmerald.copy(alpha = 0.28f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .clickable { onSelectIndex(idx) },
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == safeIdx) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomTopicTestResultContent(
    test: SavedCustomTopicTest,
    isHindi: Boolean,
    onRetryWrongOnly: () -> Unit,
    onNewTest: () -> Unit,
) {
    var reviewFilter by remember { mutableStateOf("ALL") } // ALL, WRONG, SKIPPED, CORRECT
    val letters = listOf("A", "B", "C", "D")

    val masteryBand = when {
        test.answeredCount == 0 -> "Not Attempted"
        test.accuracyPercent >= 85 -> if (isHindi) "कॉन्सेप्ट पक्का (Strong)" else "Strong Concept Mastery"
        test.accuracyPercent >= 70 -> if (isHindi) "अच्छा — ट्रैप सुधारें" else "Good — Polish Tricky Angles"
        test.accuracyPercent >= 50 -> if (isHindi) "रिवीज़न ज़रूरी" else "Needs Targeted Revision"
        else -> if (isHindi) "बेसिक फिर से पढ़ें" else "Rebuild Core Foundation"
    }
    val bandColor = when {
        test.accuracyPercent >= 85 -> SuccessEmerald
        test.accuracyPercent >= 70 -> MaterialTheme.colorScheme.primary
        test.accuracyPercent >= 50 -> TrapAmberBright
        else -> MaterialTheme.colorScheme.error
    }

    val angleStats = remember(test) {
        val grouped = test.questions.mapIndexed { idx, q -> idx to q }.groupBy { it.second.angle }
        TopicTestAngle.entries.mapNotNull { ang ->
            val items = grouped[ang] ?: return@mapNotNull null
            val attempted = items.count { test.answers.containsKey(it.first) }
            val right = items.count { test.answers[it.first] == it.second.correctIndex }
            val pct = if (attempted == 0) 0 else ((right * 100f) / attempted).toInt()
            Triple(ang, "$right/${items.size}", pct)
        }
    }

    val filtered = remember(test, reviewFilter) {
        test.questions.mapIndexed { idx, q -> idx to q }.filter { (idx, q) ->
            val picked = test.answers[idx]
            when (reviewFilter) {
                "WRONG" -> picked != null && picked != q.correctIndex
                "SKIPPED" -> picked == null
                "CORRECT" -> picked == q.correctIndex
                else -> true
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Score banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bandColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, bandColor.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = masteryBand,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = bandColor,
                    )
                    Text(
                        text = "Score: ${test.score} / ${test.maxScore}  •  Accuracy: ${test.accuracyPercent}%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Correct: ${test.correctCount} (+${test.correctCount * 4}) • Wrong: ${test.wrongCount} (−${test.wrongCount}) • Skipped: ${test.skippedCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Time: ${test.elapsedSeconds / 60}m ${test.elapsedSeconds % 60}s • Wrong questions auto-saved to Mistake Diary",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (test.engineSummary.isNotBlank()) {
                        Text(
                            text = "Generated by: ${test.engineSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (test.wrongCount + test.skippedCount > 0) {
                    Button(
                        onClick = onRetryWrongOnly,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry ${test.wrongCount + test.skippedCount} Weak")
                    }
                }
                OutlinedButton(
                    onClick = onNewTest,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text("New Test")
                }
            }
        }

        // Angle-wise mastery breakdown
        if (angleStats.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Angle-Wise Concept Strength",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        angleStats.forEach { (ang, ratio, pct) ->
                            val c = when {
                                pct >= 80 -> SuccessEmerald
                                pct >= 55 -> TrapAmberBright
                                else -> MaterialTheme.colorScheme.error
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(ang.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                    Text("$ratio ($pct%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c)
                                }
                                LinearProgressIndicator(
                                    progress = { (pct / 100f).coerceIn(0f, 1f) },
                                    color = c,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Review filters
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All (${test.questions.size})", "WRONG" to "Wrong (${test.wrongCount})", "SKIPPED" to "Skipped (${test.skippedCount})", "CORRECT" to "Right (${test.correctCount})").forEach { (k, lbl) ->
                    FilterChip(
                        selected = reviewFilter == k,
                        onClick = { reviewFilter = k },
                        label = { Text(lbl) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }

        // Question-by-question explanations
        itemsIndexed(filtered, key = { _, pair -> pair.second.id }) { _, (idx, q) ->
            val picked = test.answers[idx]
            val isRight = picked == q.correctIndex
            val borderColor = when {
                picked == null -> MaterialTheme.colorScheme.outlineVariant
                isRight -> SuccessEmerald.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (isRight) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (isRight) SuccessEmerald else if (picked == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Q${idx + 1} • ${q.angle.shortLabel} • ${q.subTopic}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(q.questionText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        text = "Correct: ${letters.getOrElse(q.correctIndex) { "A" }}) ${q.options.getOrElse(q.correctIndex) { "" }}" +
                            if (picked != null && !isRight) "  |  Your pick: ${letters.getOrElse(picked) { "?" }}" else "",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isRight) SuccessEmerald else MaterialTheme.colorScheme.error,
                    )
                    if (q.explanation.isNotBlank()) {
                        Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (q.trapNote.isNotBlank()) {
                        Text("Trap: ${q.trapNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                    }
                    if (q.shortcut.isNotBlank()) {
                        Text("Fast Trick: ${q.shortcut}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (q.ncertRef.isNotBlank()) {
                        Text("NCERT: ${q.ncertRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}
