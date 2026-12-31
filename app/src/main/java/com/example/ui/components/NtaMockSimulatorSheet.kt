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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MistakeEntry
import com.example.data.NcertTrapQuestion
import com.example.data.NcertTrapQuestionBank
import com.example.data.NeetSubject
import com.example.data.NtaMockResult
import com.example.ui.theme.SuccessEmerald
import kotlinx.coroutines.delay
import java.util.Locale

private enum class MockPhase { SETUP, EXAM, RESULT }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NtaMockSimulatorSheet(
    history: List<NtaMockResult>,
    onCompleteMock: (NtaMockResult, List<MistakeEntry>) -> Unit,
    onDismiss: () -> Unit,
) {
    var phase by remember { mutableStateOf(MockPhase.SETUP) }
    var paperTitle by remember { mutableStateOf("Full 180Q NTA Pattern (720 Marks)") }
    var targetCount by remember { mutableIntStateOf(45) }
    var durationSec by remember { mutableIntStateOf(50 * 60) }
    var subjectOnly by remember { mutableStateOf<NeetSubject?>(null) }

    var questions by remember { mutableStateOf<List<NcertTrapQuestion>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    val markedReview = remember { mutableStateSetOf<Int>() }
    var remainingSec by remember { mutableIntStateOf(durationSec) }
    var bioSec by remember { mutableIntStateOf(0) }
    var chemSec by remember { mutableIntStateOf(0) }
    var phySec by remember { mutableIntStateOf(0) }
    var showPalette by remember { mutableStateOf(false) }
    var finishedResult by remember { mutableStateOf<NtaMockResult?>(null) }
    val letters = listOf("A", "B", "C", "D")

    fun submitExam() {
        var correct = 0
        var wrong = 0
        var bioC = 0
        var chemC = 0
        var phyC = 0
        val wrongMistakes = mutableListOf<MistakeEntry>()
        questions.forEachIndexed { i, q ->
            val picked = answers[i]
            if (picked != null) {
                if (picked == q.correctIndex) {
                    correct++
                    when (q.subject) {
                        NeetSubject.BIOLOGY -> bioC++
                        NeetSubject.CHEMISTRY -> chemC++
                        NeetSubject.PHYSICS -> phyC++
                        else -> Unit
                    }
                } else {
                    wrong++
                    wrongMistakes += q.toMistakeEntry(letters.getOrElse(picked) { "A" })
                }
            }
        }
        val skipped = questions.size - (correct + wrong)
        val score = (correct * 4) - wrong
        val result = NtaMockResult(
            title = paperTitle,
            totalQuestions = questions.size,
            answeredCount = correct + wrong,
            correctCount = correct,
            wrongCount = wrong,
            skippedCount = skipped,
            scoreMarks = score,
            maxMarks = questions.size * 4,
            bioTimeSec = bioSec,
            chemTimeSec = chemSec,
            phyTimeSec = phySec,
            bioCorrect = bioC,
            chemCorrect = chemC,
            phyCorrect = phyC,
        )
        finishedResult = result
        phase = MockPhase.RESULT
        onCompleteMock(result, wrongMistakes)
    }

    LaunchedEffect(phase, currentIndex) {
        if (phase == MockPhase.EXAM) {
            while (remainingSec > 0 && phase == MockPhase.EXAM) {
                delay(1000L)
                remainingSec--
                when (questions.getOrNull(currentIndex)?.subject) {
                    NeetSubject.BIOLOGY -> bioSec++
                    NeetSubject.CHEMISTRY -> chemSec++
                    NeetSubject.PHYSICS -> phySec++
                    else -> Unit
                }
                if (remainingSec == 0) {
                    submitExam()
                    break
                }
            }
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
                .testTag("nta_mock_simulator_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (phase) {
                            MockPhase.SETUP -> "NTA Mock Exam Simulator"
                            MockPhase.EXAM -> formatClock(remainingSec)
                            MockPhase.RESULT -> "Mock Post-Mortem Report"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "+4 / −1 scoring • Question Palette • Subject time tracker",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close mock simulator")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()

            LazyColumn(
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                when (phase) {
                    MockPhase.SETUP -> {
                        item {
                            Text("Choose Exam Format", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            val modes = listOf(
                                Triple("Full 180Q NTA Pattern (720m)", 180, 200 * 60),
                                Triple("Mini Mock 45Q (180m)", 45, 50 * 60),
                                Triple("Speed Drill 20Q (80m)", 20, 22 * 60),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                modes.forEach { (label, count, secs) ->
                                    val selected = targetCount == count
                                    Surface(
                                        onClick = {
                                            paperTitle = label
                                            targetCount = count
                                            durationSec = secs
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(14.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${count} questions • ${secs / 60} min clock • +4 / −1",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Icon(Icons.Rounded.Timer, contentDescription = null)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text("Subject Focus", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = subjectOnly == null, onClick = { subjectOnly = null }, label = { Text("All PCB") }, modifier = Modifier.heightIn(min = 48.dp))
                                listOf(NeetSubject.BIOLOGY, NeetSubject.CHEMISTRY, NeetSubject.PHYSICS).forEach { s ->
                                    FilterChip(selected = subjectOnly == s, onClick = { subjectOnly = s }, label = { Text(s.shortLabel) }, modifier = Modifier.heightIn(min = 48.dp))
                                }
                            }
                        }

                        item {
                            Button(
                                onClick = {
                                    questions = NcertTrapQuestionBank.buildMockPaper(targetCount, subjectOnly)
                                    answers.clear()
                                    markedReview.clear()
                                    currentIndex = 0
                                    remainingSec = durationSec
                                    bioSec = 0; chemSec = 0; phySec = 0
                                    showPalette = false
                                    phase = MockPhase.EXAM
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("nta_mock_start_button"),
                            ) {
                                Text("Start Timed Mock Exam")
                            }
                        }

                        if (history.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Recent Mock Trend (${history.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        history.take(4).forEach { h ->
                                            Text(
                                                "• ${h.title}: ${h.scoreMarks}/${h.maxMarks} (${h.accuracyPercent}% acc • −${h.negativeMarksLost} neg)",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MockPhase.EXAM -> {
                        val q = questions.getOrNull(currentIndex)
                        if (q != null) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { showPalette = !showPalette },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Text("Palette (${answers.size}/${questions.size})")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (!markedReview.add(currentIndex)) markedReview.remove(currentIndex)
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                        Text(if (markedReview.contains(currentIndex)) "Marked" else "Review")
                                    }
                                }
                            }

                            if (showPalette) {
                                item {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        questions.indices.take(60).forEach { idx ->
                                            val bg = when {
                                                idx == currentIndex -> MaterialTheme.colorScheme.primary
                                                markedReview.contains(idx) -> MaterialTheme.colorScheme.tertiaryContainer
                                                answers.containsKey(idx) -> SuccessEmerald.copy(alpha = 0.25f)
                                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(bg)
                                                    .clickable { currentIndex = idx },
                                            ) {
                                                Text(
                                                    "${idx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (idx == currentIndex) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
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
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            "Q${currentIndex + 1}/${questions.size} • ${q.subject.shortLabel} • ${q.format.label}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(q.question, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                        q.options.forEachIndexed { oIdx, optText ->
                                            val picked = answers[currentIndex] == oIdx
                                            Surface(
                                                onClick = { answers[currentIndex] = oIdx },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                ),
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                            ) {
                                                Text(
                                                    "(${letters.getOrElse(oIdx) { "?" }}) $optText",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.padding(12.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { if (currentIndex > 0) currentIndex-- },
                                        enabled = currentIndex > 0,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) { Text("Previous") }
                                    OutlinedButton(
                                        onClick = { answers.remove(currentIndex) },
                                        modifier = Modifier.weight(0.9f).heightIn(min = 48.dp),
                                    ) { Text("Clear") }
                                    Button(
                                        onClick = { if (currentIndex < questions.lastIndex) currentIndex++ else submitExam() },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) { Text(if (currentIndex < questions.lastIndex) "Next" else "Submit") }
                                }
                            }

                            item {
                                Button(
                                    onClick = { submitExam() },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Text("Finish & Submit Mock Exam")
                                }
                            }
                        }
                    }

                    MockPhase.RESULT -> {
                        val r = finishedResult
                        if (r != null) {
                            val projected720 = if (r.maxMarks > 0) ((r.scoreMarks.coerceAtLeast(0) * 720f) / r.maxMarks).toInt() else 0
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Final Score: ${r.scoreMarks} / ${r.maxMarks}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                                        Text(
                                            "Projected 720-Scale Band: ~$projected720 / 720 (based solely on this attempt — not a rank guarantee)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            "Correct: ${r.correctCount} (+${r.correctCount * 4}) • Wrong: ${r.wrongCount} (−${r.negativeMarksLost}) • Skipped: ${r.skippedCount}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Time & Accuracy Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("• Biology: ${r.bioCorrect} correct • ${formatClock(r.bioTimeSec)} spent", style = MaterialTheme.typography.bodySmall)
                                        Text("• Chemistry: ${r.chemCorrect} correct • ${formatClock(r.chemTimeSec)} spent", style = MaterialTheme.typography.bodySmall)
                                        Text("• Physics: ${r.phyCorrect} correct • ${formatClock(r.phyTimeSec)} spent", style = MaterialTheme.typography.bodySmall)
                                        if (r.wrongCount > 0) {
                                            Text(
                                                "All ${r.wrongCount} wrong question(s) were automatically added to your Mistake Diary for 7-day retest!",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                Button(
                                    onClick = { phase = MockPhase.SETUP },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) { Text("Back to Mock Setup") }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val hrs = s / 3600
    val mins = (s % 3600) / 60
    val secs = s % 60
    return if (hrs > 0) String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    else String.format(Locale.US, "%02d:%02d", mins, secs)
}
