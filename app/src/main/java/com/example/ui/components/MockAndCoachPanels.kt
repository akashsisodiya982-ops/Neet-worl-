package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DiagramGradeResult
import com.example.data.DiagramQuizPack
import com.example.data.DiagramQuizQuestion
import com.example.data.FullNtaSyllabus
import com.example.data.MockHistorySummary
import com.example.data.MockPostMortem
import com.example.data.MockTestSession
import com.example.data.NeetSubject
import com.example.data.NumericalCoachResult
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessEmeraldContainer
import com.example.util.loadScaledBitmap
import com.example.viewmodel.Loadable
import kotlinx.coroutines.launch

@Composable
fun MockExamPanel(
    mockState: Loadable<MockTestSession>,
    currentIndex: Int,
    postMortemState: Loadable<MockPostMortem>,
    history: List<MockHistorySummary>,
    onStartMock: (NeetSubject, Int, String) -> Unit,
    onSelectOption: (Int, String) -> Unit,
    onToggleFlag: (Int) -> Unit,
    onJumpQuestion: (Int) -> Unit,
    onSubmitMock: () -> Unit,
    onResetMock: () -> Unit,
) {
    var selectedSubject by remember { mutableStateOf(NeetSubject.GENERAL) }
    var selectedClassLevel by remember { mutableStateOf<Int?>(null) }
    var selectedChapterIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var questionCount by remember { mutableIntStateOf(10) }

    val selectedChaptersSummary = remember(selectedChapterIds) {
        if (selectedChapterIds.isEmpty()) ""
        else FullNtaSyllabus.allChapters
            .filter { it.id in selectedChapterIds }
            .joinToString(", ") { "${it.title} (Cl ${it.classLevel})" }
    }

    when (mockState) {
        Loadable.Idle, Loadable.Loading, is Loadable.Error -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Timed NEET Mini-Mock (+4 / −1)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Select Class 11 & 12 subjects and exact chapters below to build your NTA-style timed mock exam with negative marking and AI post-mortem report.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SyllabusPickerSection(
                            selectedSubject = selectedSubject,
                            onSelectSubject = {
                                selectedSubject = it
                                selectedChapterIds = selectedChapterIds.filter { id ->
                                    val ch = FullNtaSyllabus.allChapters.firstOrNull { c -> c.id == id }
                                    ch != null && (it == NeetSubject.GENERAL || ch.subject == it)
                                }.toSet()
                            },
                            selectedClassLevel = selectedClassLevel,
                            onSelectClassLevel = { selectedClassLevel = it },
                            selectedChapterIds = selectedChapterIds,
                            onToggleChapter = { ch ->
                                selectedChapterIds = if (ch.id in selectedChapterIds) {
                                    selectedChapterIds - ch.id
                                } else {
                                    selectedChapterIds + ch.id
                                }
                            },
                            onSelectAllVisible = { visible ->
                                selectedChapterIds = selectedChapterIds + visible.map { it.id }
                            },
                            onClearChapters = { selectedChapterIds = emptySet() },
                            multiSelect = true,
                            allowAllSubjects = true,
                        )
                        Text("QUESTIONS & TIME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15).forEach { count ->
                                FilterChip(
                                    selected = questionCount == count,
                                    onClick = { questionCount = count },
                                    label = { Text("$count Qs (${count * 4}m)") },
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val scopeText = buildString {
                                    append(selectedChaptersSummary)
                                    if (selectedChapterIds.isEmpty() && selectedClassLevel != null) {
                                        append("Class $selectedClassLevel full syllabus")
                                    }
                                }
                                onStartMock(selectedSubject, questionCount, scopeText)
                            },
                            enabled = mockState !is Loadable.Loading,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_mock_button"),
                        ) {
                            if (mockState is Loadable.Loading) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Preparing exam paper...")
                            } else {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (selectedChapterIds.isEmpty()) "Start Timed Mock"
                                    else "Start Mock (${selectedChapterIds.size} Ch)"
                                )
                            }
                        }
                        if (mockState is Loadable.Error) {
                            Text(mockState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (history.isNotEmpty()) {
                    Text("RECENT MOCK SCORES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    history.take(5).forEach { h ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(h.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("✓ ${h.correctCount}  ✗ ${h.wrongCount}  − ${h.skippedCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${h.scoreMarks}/${h.maxMarks}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        is Loadable.Ready -> {
            val session = mockState.data
            if (session.submitted) {
                MockResultsView(session, postMortemState, onResetMock)
            } else {
                val safeIdx = currentIndex.coerceIn(0, session.questions.lastIndex)
                val q = session.questions[safeIdx]
                val mins = session.remainingSeconds / 60
                val secs = session.remainingSeconds % 60
                val isFlagged = safeIdx in session.flaggedIndices
                val picked = session.selectedAnswers[q.index]

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Timer + Submit Header
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (session.remainingSeconds < 60) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text("Answered ${session.selectedAnswers.size}/${session.questions.size}", style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = onSubmitMock, modifier = Modifier.height(48.dp)) {
                                Text("Submit")
                            }
                        }
                    }

                    // Palette Strip
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(session.questions) { idx, item ->
                            val answered = session.selectedAnswers.containsKey(item.index)
                            val flagged = idx in session.flaggedIndices
                            val isCurrent = idx == safeIdx
                            Surface(
                                onClick = { onJumpQuestion(idx) },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.primary
                                    flagged -> MaterialTheme.colorScheme.tertiaryContainer
                                    answered -> SuccessEmeraldContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                },
                            ) {
                                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    // Active Question Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Q${safeIdx + 1} • ${q.subject.shortLabel} • ${q.chapter}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onToggleFlag(safeIdx) }) {
                                    Icon(
                                        imageVector = if (isFlagged) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
                                        contentDescription = "Flag question",
                                        tint = if (isFlagged) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(q.questionText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            listOf("A" to q.optionA, "B" to q.optionB, "C" to q.optionC, "D" to q.optionD).forEach { (letter, label) ->
                                val selected = picked == letter
                                Surface(
                                    onClick = { onSelectOption(q.index, letter) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("$letter. ", fontWeight = FontWeight.Bold)
                                        Text(label, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onJumpQuestion((safeIdx - 1).coerceAtLeast(0)) },
                                    enabled = safeIdx > 0,
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text("Prev") }
                                Button(
                                    onClick = {
                                        if (safeIdx < session.questions.lastIndex) onJumpQuestion(safeIdx + 1)
                                        else onSubmitMock()
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text(if (safeIdx < session.questions.lastIndex) "Next" else "Finish") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MockResultsView(
    session: MockTestSession,
    postMortemState: Loadable<MockPostMortem>,
    onResetMock: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("MOCK RESULT (+4 / −1)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("${session.scoreMarks} / ${session.maxMarks} Marks", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Correct: ${session.correctCount}  •  Wrong: ${session.wrongCount}  •  Skipped: ${session.skippedCount}", style = MaterialTheme.typography.bodyMedium)
                Text("Wrong questions were auto-added to your Spaced Revision Queue!", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }

        when (postMortemState) {
            Loadable.Idle, Loadable.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Generating AI post-mortem report...", style = MaterialTheme.typography.bodySmall)
                }
            }
            is Loadable.Error -> Text(postMortemState.message, color = MaterialTheme.colorScheme.error)
            is Loadable.Ready -> {
                val r = postMortemState.data
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("AI POST-MORTEM REPORT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        Text(r.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Strongest: ${r.strongestArea}", style = MaterialTheme.typography.bodySmall, color = SuccessEmerald)
                        Text("Fix First: ${r.weakestArea}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Text("Next 48h Plan: ${r.next48HourPlan}", style = MaterialTheme.typography.bodySmall)
                        Text("Exam Tip: ${r.examTemperamentTip}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        session.questions.forEach { q ->
            val ans = session.selectedAnswers[q.index]
            val ok = ans == q.correctOption
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, if (ok) SuccessEmerald else if (ans == null) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Q${q.index + 1} • Your: ${ans ?: "Skip"} | Correct: ${q.correctOption}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(q.questionText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Button(onClick = onResetMock, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Take Another Mock")
        }
    }
}

@Composable
fun NumericalCoachPanel(
    state: Loadable<NumericalCoachResult>,
    onSolve: (String, Bitmap?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var hintStage by remember(state) { mutableIntStateOf(0) } // 0=hidden, 1=hint1, 2=hint2, 3=full derivation

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch { bitmap = loadScaledBitmap(context, uri) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Step-by-Step Numerical Coach", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Trains your Physics & Physical Chem speed: reveals Formula Hint → Unit/Sign Trap → Full Derivation instead of spoiling the answer!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Paste numerical problem or attach a photo...") },
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (bitmap != null) {
                    Box {
                        Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = "Numerical photo", contentScale = ContentScale.Crop, modifier = Modifier.size(100.dp).clip(RoundedCornerShape(12.dp)))
                        IconButton(onClick = { bitmap = null }, modifier = Modifier.align(Alignment.TopEnd)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Photo")
                    }
                    Button(
                        onClick = { onSolve(input, bitmap) },
                        enabled = (input.isNotBlank() || bitmap != null) && state !is Loadable.Loading,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        if (state is Loadable.Loading) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Preparing hints...")
                        } else {
                            Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Coach Me Step-by-Step")
                        }
                    }
                }
            }
        }

        if (state is Loadable.Ready) {
            val r = state.data
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(r.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Given: ${r.givenData}", style = MaterialTheme.typography.bodySmall)

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { hintStage = maxOf(hintStage, 1) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Hint 1")
                        }
                        OutlinedButton(onClick = { hintStage = maxOf(hintStage, 2) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Trap Hint")
                        }
                        Button(onClick = { hintStage = 3 }, modifier = Modifier.weight(1.2f).height(48.dp)) {
                            Text("Full Solve")
                        }
                    }

                    AnimatedVisibility(visible = hintStage >= 1) {
                        CoachCard("HINT 1 • CORE FORMULA", r.hint1Formula, Icons.Rounded.Lightbulb, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    AnimatedVisibility(visible = hintStage >= 2) {
                        CoachCard("HINT 2 • UNIT / SIGN TRAP", r.hint2UnitSignTrap, Icons.Rounded.WarningAmber, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    AnimatedVisibility(visible = hintStage >= 3) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CoachCard("STEP-BY-STEP DERIVATION", r.stepByStepDerivation, Icons.Rounded.Calculate, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                            CoachCard("FINAL ANSWER", "${r.finalAnswer}\n\nSanity Check: ${r.quickSanityCheck}", Icons.Rounded.CheckCircle, SuccessEmeraldContainer, SuccessEmerald)
                        }
                    }
                }
            }
        } else if (state is Loadable.Error) {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CoachCard(title: String, body: String, icon: androidx.compose.ui.graphics.vector.ImageVector, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) {
    Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fg)
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = fg)
        }
    }
}

@Composable
fun DiagramQuizPanel(
    state: Loadable<DiagramQuizPack>,
    grades: Map<Int, DiagramGradeResult>,
    gradingIndex: Int?,
    onCreateQuiz: (Bitmap, String) -> Unit,
    onGradeAnswer: (Int, DiagramQuizQuestion, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    val answers = remember(state) { mutableStateMapOf<Int, String>() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch { bitmap = loadScaledBitmap(context, uri) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("NCERT Diagram Labeling Quiz", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Upload any Biology, Heart, Nephron, Brain, Cell, or Chemistry diagram photo — AI turns it into an interactive labeling & function quiz!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (bitmap != null) {
                    Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = "Uploaded diagram", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)))
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Optional chapter/diagram name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (bitmap == null) "Pick Diagram" else "Change")
                    }
                    Button(
                        onClick = { bitmap?.let { onCreateQuiz(it, note) } },
                        enabled = bitmap != null && state !is Loadable.Loading,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        if (state is Loadable.Loading) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scanning...")
                        } else {
                            Icon(Icons.Rounded.Biotech, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Quiz")
                        }
                    }
                }
            }
        }

        if (state is Loadable.Ready) {
            val pack = state.data
            Text(pack.diagramTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(pack.overview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            pack.questions.forEachIndexed { idx, q ->
                val grade = grades[idx]
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, if (grade?.isCorrect == true) SuccessEmerald else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Q${idx + 1}: ${q.partPrompt}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        OutlinedTextField(
                            value = answers[idx].orEmpty(),
                            onValueChange = { answers[idx] = it },
                            placeholder = { Text("Type label / function...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { onGradeAnswer(idx, q, answers[idx].orEmpty()) },
                            enabled = answers[idx].orEmpty().isNotBlank() && gradingIndex != idx,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            if (gradingIndex == idx) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            else Text("Check Answer")
                        }
                        if (grade != null) {
                            Surface(shape = RoundedCornerShape(12.dp), color = if (grade.isCorrect) SuccessEmeraldContainer else MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(grade.scoreText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(grade.feedback, style = MaterialTheme.typography.bodySmall)
                                    Text("NCERT: ${q.expectedLabelOrFunction} — ${q.neetFact}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        } else if (state is Loadable.Error) {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
