package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.automirrored.rounded.MenuBook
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DrillQuestionType
import com.example.data.FullNtaSyllabus
import com.example.data.NeetSubject
import com.example.data.NeetSyllabus
import com.example.data.TeachingLanguage
import com.example.ui.components.DiagramQuizPanel
import com.example.ui.components.MockExamPanel
import com.example.ui.components.NumericalCoachPanel
import com.example.ui.components.PyqTestPanel
import com.example.ui.components.SyllabusPickerSection
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessEmeraldContainer
import com.example.util.loadScaledBitmap
import com.example.viewmodel.DoubtUiState
import com.example.viewmodel.DrillUiState
import com.example.viewmodel.MasteryViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun DrillScreen(
    drillState: DrillUiState,
    doubtState: DoubtUiState,
    openDoubtModeTrigger: Boolean,
    onConsumeDoubtModeTrigger: () -> Unit,
    onGenerateDrill: (NeetSubject, String, DrillQuestionType) -> Unit,
    onSubmitDrillAnswer: (String) -> Unit,
    onBookmarkDrill: () -> Unit,
    onSolveDoubt: (String, Bitmap?) -> Unit,
    onBookmarkDoubt: () -> Unit,
    modifier: Modifier = Modifier,
    activeLanguage: TeachingLanguage = TeachingLanguage.ENGLISH,
    masteryVm: MasteryViewModel? = null,
    onShowMessage: (String) -> Unit = {},
) {
    // 0 = NEET Drill, 1 = Doubt Solver, 2 = Timed Mock (+4/-1), 3 = Numerical Coach, 4 = Diagram Quiz, 5 = PYQ Test & Links
    var mode by remember { mutableIntStateOf(0) }

    LaunchedEffect(openDoubtModeTrigger) {
        if (openDoubtModeTrigger) {
            mode = 1
            onConsumeDoubtModeTrigger()
        }
    }

    val headerTitle = when (mode) {
        2 -> "Timed Mock (+4/−1)"
        5 -> "PYQ Tests & NTA Links"
        3 -> "Numerical Coach"
        4 -> "Diagram Quiz"
        1 -> "4-Part Doubt Solver"
        else -> "Exam-Hall Drill"
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tabs = listOf(
                            0 to "NEET Drill",
                            5 to "PYQ Test",
                            2 to "Mock (+4/−1)",
                            3 to "Numerical",
                            4 to "Diagram Quiz",
                            1 to "Doubt Solver",
                        )
                        items(tabs) { (id, label) ->
                            FilterChip(
                                selected = mode == id,
                                onClick = { mode = id },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.testTag("drill_mode_tab_$id"),
                            )
                        }
                    }
                }
            }

            when (mode) {
                0 -> item {
                    DrillSection(
                        drillState = drillState,
                        onGenerateDrill = onGenerateDrill,
                        onSubmitDrillAnswer = onSubmitDrillAnswer,
                        onBookmarkDrill = onBookmarkDrill,
                    )
                }
                1 -> item {
                    DoubtSolverSection(
                        doubtState = doubtState,
                        onSolveDoubt = onSolveDoubt,
                        onBookmarkDoubt = onBookmarkDoubt,
                    )
                }
                2 -> if (masteryVm != null) {
                    item {
                        val mockState by masteryVm.mockState.collectAsStateWithLifecycle()
                        val currentIdx by masteryVm.mockCurrentIndex.collectAsStateWithLifecycle()
                        val postMortem by masteryVm.mockPostMortem.collectAsStateWithLifecycle()
                        val history by masteryVm.mockHistory.collectAsStateWithLifecycle()
                        MockExamPanel(
                            mockState = mockState,
                            currentIndex = currentIdx,
                            postMortemState = postMortem,
                            history = history,
                            onStartMock = { subj, count, ch -> masteryVm.startMockTest(subj, count, ch, activeLanguage) },
                            onSelectOption = masteryVm::selectMockOption,
                            onToggleFlag = masteryVm::toggleMockFlag,
                            onJumpQuestion = masteryVm::jumpMockQuestion,
                            onSubmitMock = { masteryVm.submitMockTest(activeLanguage) },
                            onResetMock = masteryVm::resetMockTest,
                        )
                    }
                }
                3 -> if (masteryVm != null) {
                    item {
                        val numState by masteryVm.numericalState.collectAsStateWithLifecycle()
                        NumericalCoachPanel(
                            state = numState,
                            onSolve = { text, bmp -> masteryVm.solveNumericalWithHints(text, bmp, activeLanguage) },
                        )
                    }
                }
                4 -> if (masteryVm != null) {
                    item {
                        val diagState by masteryVm.diagramState.collectAsStateWithLifecycle()
                        val grades by masteryVm.diagramGrades.collectAsStateWithLifecycle()
                        val gradingIdx by masteryVm.gradingDiagramIndex.collectAsStateWithLifecycle()
                        DiagramQuizPanel(
                            state = diagState,
                            grades = grades,
                            gradingIndex = gradingIdx,
                            onCreateQuiz = { bmp, note -> masteryVm.buildDiagramQuiz(bmp, note, activeLanguage) },
                            onGradeAnswer = { idx, q, ans -> masteryVm.gradeDiagramQuestion(idx, q, ans, activeLanguage) },
                        )
                    }
                }
                5 -> if (masteryVm != null) {
                    item {
                        val mockState by masteryVm.mockState.collectAsStateWithLifecycle()
                        val currentIdx by masteryVm.mockCurrentIndex.collectAsStateWithLifecycle()
                        val postMortem by masteryVm.mockPostMortem.collectAsStateWithLifecycle()
                        val history by masteryVm.mockHistory.collectAsStateWithLifecycle()
                        PyqTestPanel(
                            mockState = mockState,
                            currentIndex = currentIdx,
                            postMortemState = postMortem,
                            history = history,
                            preferHindi = activeLanguage == TeachingLanguage.HINDI,
                            onStartPyqMock = { subj, count, ch, yr ->
                                masteryVm.startPyqMockTest(subj, count, ch, yr, activeLanguage)
                            },
                            onStartPdfPyqMock = { pdfName, text, count ->
                                masteryVm.startPdfPyqMockTest(pdfName, text, count, activeLanguage)
                            },
                            onSelectOption = masteryVm::selectMockOption,
                            onToggleFlag = masteryVm::toggleMockFlag,
                            onJumpQuestion = masteryVm::jumpMockQuestion,
                            onSubmitMock = { masteryVm.submitMockTest(activeLanguage) },
                            onResetMock = masteryVm::resetMockTest,
                            onShowMessage = onShowMessage,
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DrillSection(
    drillState: DrillUiState,
    onGenerateDrill: (NeetSubject, String, DrillQuestionType) -> Unit,
    onSubmitDrillAnswer: (String) -> Unit,
    onBookmarkDrill: () -> Unit,
) {
    var selectedSubject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var selectedClassLevel by remember { mutableStateOf<Int?>(null) }
    var selectedType by remember { mutableStateOf(DrillQuestionType.ASSERTION_REASON) }
    var selectedChapterId by remember { mutableStateOf("") }

    val selectedChapterObj = remember(selectedChapterId) {
        FullNtaSyllabus.allChapters.firstOrNull { it.id == selectedChapterId }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Generator controls card with FULL Class 11 & 12 Syllabus Selector
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("FORMAT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DrillQuestionType.entries) { qType ->
                        FilterChip(
                            selected = selectedType == qType,
                            onClick = { selectedType = qType },
                            label = { Text(qType.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                        )
                    }
                }

                SyllabusPickerSection(
                    selectedSubject = selectedSubject,
                    onSelectSubject = {
                        selectedSubject = it
                        if (selectedChapterObj != null && selectedChapterObj.subject != it) {
                            selectedChapterId = ""
                        }
                    },
                    selectedClassLevel = selectedClassLevel,
                    onSelectClassLevel = { selectedClassLevel = it },
                    selectedChapterIds = if (selectedChapterId.isBlank()) emptySet() else setOf(selectedChapterId),
                    onToggleChapter = { ch ->
                        selectedChapterId = if (selectedChapterId == ch.id) "" else ch.id
                    },
                    onClearChapters = { selectedChapterId = "" },
                    multiSelect = false,
                    allowAllSubjects = false,
                )

                Button(
                    onClick = {
                        val chText = selectedChapterObj?.let { "${it.title} (Class ${it.classLevel})" }
                            ?: if (selectedClassLevel != null) "Class $selectedClassLevel high-yield" else ""
                        onGenerateDrill(selectedSubject, chText, selectedType)
                    },
                    enabled = drillState !is DrillUiState.Loading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("generate_drill_button"),
                ) {
                    if (drillState is DrillUiState.Loading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Crafting NEET trap question...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedChapterObj != null) "Generate: ${selectedChapterObj.title}"
                            else "Generate Question",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        when (drillState) {
            DrillUiState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Pick a subject and question format above, then generate a fresh NTA-level question with instant trap analysis and 10-second elimination trick.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
            DrillUiState.Loading -> Unit
            is DrillUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = drillState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            is DrillUiState.Ready -> {
                val q = drillState.question
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${q.subject.shortLabel} • ${q.questionType.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = q.chapter,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Text(
                            text = q.questionText,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )

                        val options = listOf(
                            "A" to q.optionA,
                            "B" to q.optionB,
                            "C" to q.optionC,
                            "D" to q.optionD,
                        )

                        options.forEach { (letter, label) ->
                            val isSelected = drillState.selectedOption == letter
                            val isCorrectOpt = q.correctOption == letter
                            val container = when {
                                drillState.revealed && isCorrectOpt -> SuccessEmeraldContainer
                                drillState.revealed && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            }
                            val border = when {
                                drillState.revealed && isCorrectOpt -> SuccessEmerald
                                drillState.revealed && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Surface(
                                onClick = { if (!drillState.revealed) onSubmitDrillAnswer(letter) },
                                shape = RoundedCornerShape(14.dp),
                                color = container,
                                border = BorderStroke(if (isSelected || (drillState.revealed && isCorrectOpt)) 2.dp else 1.dp, border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("drill_option_$letter"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "$letter.",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (drillState.revealed && isCorrectOpt) SuccessEmerald else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(26.dp),
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (drillState.revealed && isCorrectOpt) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = SuccessEmerald)
                                    } else if (drillState.revealed && isSelected) {
                                        Icon(Icons.Rounded.Cancel, contentDescription = "Incorrect", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = drillState.revealed) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val won = drillState.selectedOption == q.correctOption
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (won) SuccessEmeraldContainer else MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (won) {
                                            "Sharp! Option ${q.correctOption} is correct. Streak updated."
                                        } else {
                                            "Caught in a trap! Correct answer is Option ${q.correctOption}."
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (won) SuccessEmerald else MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }

                                BreakdownBlock("(a) Core Concept", q.coreConcept, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                                BreakdownBlock("(b) Step-by-Step Solution", q.stepByStep, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                                BreakdownBlock("(c) Why Others Are Wrong", q.whyOthersWrong, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                                BreakdownBlock("(d) 10-Second Shortcut", q.shortcut, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.Bolt)
                                BreakdownBlock("Examiner Trap Alert", q.trapNote, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Rounded.WarningAmber)
                                BreakdownBlock("NCERT Anchor", q.ncertRef, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), MaterialTheme.colorScheme.onPrimaryContainer, Icons.AutoMirrored.Rounded.MenuBook)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onBookmarkDrill,
                                        enabled = !drillState.savedBookmark,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (drillState.savedBookmark) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (drillState.savedBookmark) "Saved" else "Save Trap")
                                    }
                                    Button(
                                        onClick = {
                                            val chText = selectedChapterObj?.let { "${it.title} (Class ${it.classLevel})" }
                                                ?: if (selectedClassLevel != null) "Class $selectedClassLevel high-yield" else ""
                                            onGenerateDrill(selectedSubject, chText, selectedType)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                    ) {
                                        Text("Next Q")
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
private fun DoubtSolverSection(
    doubtState: DoubtUiState,
    onSolveDoubt: (String, Bitmap?) -> Unit,
    onBookmarkDoubt: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var doubtText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch { attachedBitmap = loadScaledBitmap(context, uri) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Paste your question, coaching conflict, or upload a photo for Prof. NEET's exact (a)–(d) breakdown.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = doubtText,
                    onValueChange = { doubtText = it },
                    placeholder = { Text("Paste MCQ, options, or concept confusion...") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doubt_input_field"),
                )

                if (attachedBitmap != null) {
                    Box {
                        Image(
                            bitmap = attachedBitmap!!.asImageBitmap(),
                            contentDescription = "Attached doubt photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(110.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        IconButton(
                            onClick = { attachedBitmap = null },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_remove_image))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.height(50.dp),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Photo")
                    }
                    Button(
                        onClick = { onSolveDoubt(doubtText, attachedBitmap) },
                        enabled = doubtState !is DoubtUiState.Loading && (doubtText.isNotBlank() || attachedBitmap != null),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("solve_doubt_button"),
                    ) {
                        if (doubtState is DoubtUiState.Loading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyzing...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Text("Solve 4-Part", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        when (doubtState) {
            DoubtUiState.Idle, DoubtUiState.Loading -> Unit
            is DoubtUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = doubtState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            is DoubtUiState.Success -> {
                val r = doubtState.result
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${r.subject.label} • ${r.chapter}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = r.title,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                            IconButton(onClick = onBookmarkDoubt) {
                                Icon(
                                    imageVector = if (doubtState.savedBookmark) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                    contentDescription = stringResource(R.string.cd_bookmark),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }

                        BreakdownBlock("(a) Core Concept", r.coreConcept, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                        BreakdownBlock("(b) Step-by-Step Solution", r.stepByStep, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                        BreakdownBlock("(c) Why Others Are Wrong", r.whyOthersWrong, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                        BreakdownBlock("(d) Topper's Fast Trick", r.topperTrick, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.Bolt)
                        BreakdownBlock("Trap Warning", r.trapWarning, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Rounded.WarningAmber)
                        BreakdownBlock("NCERT Anchor", r.ncertAnchor, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), MaterialTheme.colorScheme.onPrimaryContainer, Icons.AutoMirrored.Rounded.MenuBook)
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownBlock(
    title: String,
    body: String,
    container: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = container,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
        }
    }
}
