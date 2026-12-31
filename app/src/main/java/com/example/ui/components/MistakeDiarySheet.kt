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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MistakeEntry
import com.example.data.MistakeReason
import com.example.ui.theme.SuccessEmerald

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MistakeDiarySheet(
    mistakes: List<MistakeEntry>,
    isHindi: Boolean,
    onUpdateReason: (String, MistakeReason) -> Unit,
    onRecordRetest: (String, Boolean) -> Unit,
    onDeleteMistake: (String) -> Unit,
    onAskMentorFix: (MistakeEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    var filterMode by remember { mutableStateOf("DUE") } // DUE, ALL, MASTERED
    var retestItem by remember { mutableStateOf<MistakeEntry?>(null) }
    var revealAnswer by remember { mutableStateOf(false) }

    val totalMarksLost = mistakes.sumOf { it.marksLost }
    val dueCount = mistakes.count { it.isDueForRetest }
    val masteredCount = mistakes.count { it.isMastered }
    val visibleList = mistakes.filter {
        when (filterMode) {
            "DUE" -> !it.isMastered
            "MASTERED" -> it.isMastered
            else -> true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("mistake_diary_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "मिस्टेक डायरी (नेगेटिव मार्किंग रोकें)" else "Mistake Diary & Negative-Mark Fixer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "7-day & 21-day retest loop for every wrong or skipped question",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close mistake diary")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()

            LazyColumn(
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Summary metrics
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MistakeMetricTile("Marks Lost", "−$totalMarksLost", true, Modifier.weight(1f))
                        MistakeMetricTile("Due Retest", "$dueCount", false, Modifier.weight(1f))
                        MistakeMetricTile("Mastered", "$masteredCount", false, Modifier.weight(1f), emerald = true)
                    }
                }

                // Error Reason Breakdown
                if (mistakes.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Why You Lost Marks:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    MistakeReason.entries.forEach { r ->
                                        val c = mistakes.count { it.reason == r }
                                        if (c > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                            ) {
                                                Text(
                                                    "${r.shortLabel}: $c",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Inline Retest Quiz Card
                val activeRetest = retestItem
                if (activeRetest != null) {
                    item(key = "active_retest_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "RETEST QUIZ • ${activeRetest.subject.shortLabel} • ${activeRetest.chapter}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(activeRetest.questionText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (activeRetest.options.isNotEmpty()) {
                                    activeRetest.options.forEach { opt ->
                                        Text("• $opt", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (!revealAnswer) {
                                    Button(
                                        onClick = { revealAnswer = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) { Text("Reveal Correct Answer") }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = SuccessEmerald.copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                "Correct: Option ${activeRetest.correctOption}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = SuccessEmerald,
                                            )
                                            if (activeRetest.explanation.isNotBlank()) {
                                                Text(activeRetest.explanation, style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (activeRetest.ncertRef.isNotBlank()) {
                                                Text(
                                                    "Ref: ${activeRetest.ncertRef}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                )
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = {
                                                onRecordRetest(activeRetest.id, false)
                                                retestItem = null
                                                revealAnswer = false
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) { Text("Missed Again (1d)") }
                                        Button(
                                            onClick = {
                                                onRecordRetest(activeRetest.id, true)
                                                retestItem = null
                                                revealAnswer = false
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) {
                                            Text(if (activeRetest.retestStep == 0) "Got It (+7d)" else "Mastered!")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Filters
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = filterMode == "DUE", onClick = { filterMode = "DUE" }, label = { Text("Pending (${mistakes.count { !it.isMastered }})") }, modifier = Modifier.heightIn(min = 48.dp))
                        FilterChip(selected = filterMode == "ALL", onClick = { filterMode = "ALL" }, label = { Text("All (${mistakes.size})") }, modifier = Modifier.heightIn(min = 48.dp))
                        FilterChip(selected = filterMode == "MASTERED", onClick = { filterMode = "MASTERED" }, label = { Text("Mastered ($masteredCount)") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }

                if (visibleList.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessEmerald)
                                Text(
                                    "Zero pending mistakes here! Wrong answers from Drills, Trap Tests & NTA Mocks appear here automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(visibleList, key = { it.id }) { m ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${m.subject.shortLabel} • ${m.chapter} • −${m.marksLost}m",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (m.isMastered) SuccessEmerald else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { onDeleteMistake(m.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete mistake")
                                    }
                                }
                                Text(m.questionText, style = MaterialTheme.typography.bodyMedium)
                                if (m.explanation.isNotBlank()) {
                                    Text("Fix: ${m.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MistakeReason.entries.forEach { r ->
                                        FilterChip(
                                            selected = m.reason == r,
                                            onClick = { onUpdateReason(m.id, r) },
                                            label = { Text(r.shortLabel, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            retestItem = m
                                            revealAnswer = false
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) { Text("Retest Now") }
                                    OutlinedButton(
                                        onClick = {
                                            onDismiss()
                                            onAskMentorFix(m)
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                        Text("Explain")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MistakeMetricTile(
    label: String,
    value: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    emerald: Boolean = false,
) {
    val bg = when {
        isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
        emerald -> SuccessEmerald.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val fg = when {
        isError -> MaterialTheme.colorScheme.error
        emerald -> SuccessEmerald
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = fg)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
