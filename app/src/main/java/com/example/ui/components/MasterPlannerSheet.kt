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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.NeetSubject
import com.example.data.PlannerConfig
import com.example.data.PlannerSlot
import com.example.data.StudentTrack
import com.example.data.SyllabusChapter
import com.example.data.defaultExamDateMs
import com.example.ui.theme.SuccessEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MasterPlannerSheet(
    config: PlannerConfig,
    daysRemaining: Int,
    todaySlots: List<PlannerSlot>,
    allChapters: List<SyllabusChapter>,
    isHindi: Boolean,
    onUpdateConfig: (PlannerConfig) -> Unit,
    onToggleChapterComplete: (String) -> Unit,
    onAutoRebalance: () -> Unit,
    onOpenChapterMentor: (SyllabusChapter) -> Unit,
    onDismiss: () -> Unit,
) {
    val totalCount = allChapters.size.coerceAtLeast(1)
    val doneCount = config.completedChapterIds.size.coerceAtMost(totalCount)
    val progress = doneCount.toFloat() / totalCount.toFloat()
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("master_planner_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "मास्टर स्टडी प्लानर (ऑटो-टाइमटेबल)" else "Master Study Planner",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$daysRemaining days left • Exam: ${dateFmt.format(Date(config.examDateEpochMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close planner")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()

            LazyColumn(
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Countdown & Progress Card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$daysRemaining DAYS TO NEET",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "$doneCount/$totalCount chapters (${(progress * 100).roundToInt()}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                            Text(
                                text = if (config.missedDaysCount > 0) {
                                    "Backlog: ${config.missedDaysCount} missed day(s) — tap Auto-Rebalance to redistribute safely."
                                } else {
                                    "On Track! Follow the 4 daily slots below for balanced Phy + Chem + Bio mastery."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        onUpdateConfig(config.copy(missedDaysCount = (config.missedDaysCount + 1).coerceAtMost(30)))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("planner_mark_missed_day"),
                                ) {
                                    Text(if (isHindi) "1 दिन छूट गया" else "Missed a Day?")
                                }
                                Button(
                                    onClick = onAutoRebalance,
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 48.dp)
                                        .testTag("planner_auto_rebalance"),
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Auto-Rebalance")
                                }
                            }
                        }
                    }
                }

                // Track + Exam Year + Daily Hours
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isHindi) "आपका बैच और टारगेट" else "Your Track & Target Year",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StudentTrack.entries.forEach { t ->
                                    FilterChip(
                                        selected = config.track == t,
                                        onClick = {
                                            onUpdateConfig(config.copy(track = t, dailyTargetHours = t.recommendedHours))
                                        },
                                        label = { Text(if (isHindi) t.hindiLabel else t.label) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2026, 2027, 2028).forEach { yr ->
                                    val yrEpoch = defaultExamDateMs(yr)
                                    val selected = dateFmt.format(Date(config.examDateEpochMs)).endsWith(yr.toString())
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onUpdateConfig(config.copy(examDateEpochMs = yrEpoch)) },
                                        label = { Text("NEET $yr") },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Daily Focus Target: ${config.dailyTargetHours} hrs/day",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Slider(
                                value = config.dailyTargetHours.toFloat(),
                                onValueChange = { onUpdateConfig(config.copy(dailyTargetHours = it.roundToInt())) },
                                valueRange = 2f..14f,
                                steps = 11,
                            )
                        }
                    }
                }

                // Today's Adaptive Timetable
                item {
                    Text(
                        text = if (isHindi) "आज का ऑटो-टाइमटेबल" else "Today's Adaptive Timetable",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(todaySlots, key = { it.slotTitle }) { slot ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (slot.isCompleted) SuccessEmerald.copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (slot.isCompleted) SuccessEmerald.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(12.dp),
                        ) {
                            if (slot.chapterId != "__night_recall__") {
                                IconButton(onClick = { onToggleChapterComplete(slot.chapterId) }) {
                                    Icon(
                                        imageVector = if (slot.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (slot.isCompleted) "Mark incomplete" else "Mark chapter done",
                                        tint = if (slot.isCompleted) SuccessEmerald else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${slot.slotTitle} • ${slot.timeRange}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = slot.chapterTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = slot.taskFocus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (slot.subject != NeetSubject.GENERAL) {
                                val ch = allChapters.firstOrNull { it.id == slot.chapterId }
                                if (ch != null) {
                                    OutlinedButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenChapterMentor(ch)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Study")
                                    }
                                }
                            }
                        }
                    }
                }

                // Full Chapter Completion Checklist
                item {
                    Text(
                        text = if (isHindi) "हाई-यील्ड सिलेबस चेकलिस्ट" else "High-Yield Syllabus Checklist",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(allChapters, key = { it.id }) { ch ->
                    val done = config.completedChapterIds.contains(ch.id)
                    Surface(
                        onClick = { onToggleChapterComplete(ch.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (done) SuccessEmerald.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (done) "Completed" else "Pending",
                                tint = if (done) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${ch.subject.shortLabel} • ${ch.ncertRef} • ${ch.weightage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
