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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BulkTestProgress
import com.example.data.CustomTopicQuestion
import com.example.data.CustomTopicTestGenerator
import com.example.data.CustomTopicTestStore
import com.example.data.MistakeEntry
import com.example.data.MistakeReason
import com.example.data.NeetSubject
import com.example.data.NeetSyllabus
import com.example.data.SavedCustomTopicTest
import com.example.data.TeachingLanguage
import com.example.data.TopicSubtopicsCatalog
import com.example.data.TopicTestAngle
import com.example.data.TopicTestDifficulty
import com.example.ui.theme.SuccessEmerald
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class BulkTestPhase { SETUP, TAKING, RESULT }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomTopicTestSheet(
    store: CustomTopicTestStore,
    activeLanguage: TeachingLanguage,
    onAddMistake: (MistakeEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val savedTests by store.savedTests.collectAsStateWithLifecycle()
    val isHindi = activeLanguage == TeachingLanguage.HINDI

    var phase by remember { mutableStateOf(BulkTestPhase.SETUP) }

    // Builder state
    var selectedSubject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var selectedClass by remember { mutableIntStateOf(0) } // 0 = Both, 11, 12
    var selectedChapterId by remember { mutableStateOf("") }
    var selectedSubTopicChip by remember { mutableStateOf("") }
    var customMicroTopic by remember { mutableStateOf("") }
    var questionCount by remember { mutableIntStateOf(30) }
    var difficulty by remember { mutableStateOf(TopicTestDifficulty.AIIMS_ABOVE_NEET) }
    var selectedAngles by remember { mutableStateOf(TopicTestAngle.entries.toSet()) }

    // Generation state
    var genJob by remember { mutableStateOf<Job?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<BulkTestProgress?>(null) }
    var genError by remember { mutableStateOf("") }

    // Active test state
    var activeTest by remember { mutableStateOf<SavedCustomTopicTest?>(null) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var answers by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var markedReview by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    val availableChapters = remember(selectedSubject, selectedClass) {
        NeetSyllabus.chapters.filter { ch ->
            (selectedSubject == NeetSubject.GENERAL || ch.subject == selectedSubject) &&
                (selectedClass == 0 || ch.classLevel == selectedClass)
        }
    }
    val chosenChapter = remember(availableChapters, selectedChapterId) {
        availableChapters.firstOrNull { it.id == selectedChapterId } ?: availableChapters.firstOrNull()
    }
    val microTopicChips = remember(chosenChapter?.id) {
        chosenChapter?.let { TopicSubtopicsCatalog.subTopicsFor(it.id) }.orEmpty()
    }

    LaunchedEffect(availableChapters) {
        if (availableChapters.none { it.id == selectedChapterId }) {
            selectedChapterId = availableChapters.firstOrNull()?.id.orEmpty()
            selectedSubTopicChip = ""
        }
    }

    // Live stopwatch while taking test
    LaunchedEffect(phase, activeTest?.id) {
        if (phase == BulkTestPhase.TAKING && activeTest != null) {
            while (true) {
                delay(1000L)
                elapsedSec += 1
            }
        }
    }

    fun launchTest(test: SavedCustomTopicTest, startAtResult: Boolean = false) {
        activeTest = test
        answers = test.answers
        markedReview = test.markedReview
        elapsedSec = test.elapsedSeconds
        currentIndex = 0
        phase = if (startAtResult) BulkTestPhase.RESULT else BulkTestPhase.TAKING
    }

    fun persistProgress(submitted: Boolean = false) {
        val current = activeTest ?: return
        val updated = current.copy(
            answers = answers,
            markedReview = markedReview,
            elapsedSeconds = elapsedSec,
            submitted = submitted || current.submitted,
        )
        activeTest = updated
        store.saveTest(updated)
    }

    fun startWithGenerated(
        questions: List<CustomTopicQuestion>,
        engineSummary: String,
    ) {
        if (questions.isEmpty()) return
        val chapterTitle = chosenChapter?.title ?: "Full ${selectedSubject.label}"
        val microTopic = customMicroTopic.trim().ifBlank { selectedSubTopicChip }
        val title = if (microTopic.isNotBlank()) microTopic else chapterTitle
        val test = SavedCustomTopicTest(
            title = title,
            subject = selectedSubject,
            classLevelFilter = selectedClass,
            chapterTitle = chapterTitle,
            microTopic = microTopic,
            difficulty = difficulty,
            selectedAngles = selectedAngles.toList().ifEmpty { TopicTestAngle.entries.toList() },
            requestedCount = questionCount,
            questions = questions,
            engineSummary = engineSummary,
        )
        store.saveTest(test)
        launchTest(test)
    }

    fun submitActiveTest() {
        val t = activeTest ?: return
        persistProgress(submitted = true)
        // Auto-sync wrong questions directly into Mistake Diary
        t.questions.forEachIndexed { idx, q ->
            val picked = answers[idx]
            if (picked != null && picked != q.correctIndex) {
                val letters = listOf("A", "B", "C", "D")
                val reason = when (q.angle) {
                    TopicTestAngle.NUMERICAL_GRAPH -> MistakeReason.SILLY_CALC
                    TopicTestAngle.CHOOSE_INCORRECT, TopicTestAngle.STATEMENT_1_2 -> MistakeReason.MISREAD_TRAP
                    else -> MistakeReason.CONCEPT_GAP
                }
                onAddMistake(
                    MistakeEntry(
                        subject = t.subject,
                        chapter = q.subTopic.ifBlank { t.chapterTitle },
                        questionText = q.questionText,
                        options = q.options,
                        selectedOption = letters.getOrElse(picked) { "" },
                        correctOption = letters.getOrElse(q.correctIndex) { "A" },
                        explanation = listOf(q.explanation, q.trapNote).filter { it.isNotBlank() }.joinToString("\nTrap: "),
                        ncertRef = q.ncertRef.ifBlank { t.chapterTitle },
                        reason = reason,
                        marksLost = 5,
                    )
                )
            }
        }
        phase = BulkTestPhase.RESULT
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (phase == BulkTestPhase.TAKING) persistProgress(submitted = false)
            genJob?.cancel()
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("custom_topic_test_sheet"),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "कस्टम बल्क टॉपिक टेस्ट" else "Custom Bulk Topic Test",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isHindi) "एक क्लिक में 10–50 हाई-लेवल / AIIMS प्रश्न"
                        else "Generate 10–50 multi-angle NEET / AIIMS+ questions at once",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        if (phase == BulkTestPhase.TAKING) persistProgress(submitted = false)
                        genJob?.cancel()
                        onDismiss()
                    },
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close custom topic test")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider()

            when (phase) {
                BulkTestPhase.SETUP -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // 1. Subject
                        item {
                            Text(
                                text = if (isHindi) "1. सब्जेक्ट चुनें" else "1. Select Subject",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    NeetSubject.BIOLOGY,
                                    NeetSubject.CHEMISTRY,
                                    NeetSubject.PHYSICS,
                                    NeetSubject.GENERAL,
                                ).forEach { subj ->
                                    FilterChip(
                                        selected = selectedSubject == subj,
                                        enabled = !isGenerating,
                                        onClick = { selectedSubject = subj },
                                        label = { Text(if (subj == NeetSubject.GENERAL) "All Mixed" else subj.label) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        // 2. Class
                        item {
                            Text(
                                text = if (isHindi) "2. क्लास चुनें" else "2. Select Class",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(11 to "Class 11", 12 to "Class 12", 0 to "11 + 12").forEach { (cls, lbl) ->
                                    FilterChip(
                                        selected = selectedClass == cls,
                                        enabled = !isGenerating,
                                        onClick = { selectedClass = cls },
                                        label = { Text(lbl) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        // 3. Chapter
                        item {
                            Text(
                                text = if (isHindi) "3. अध्याय (Chapter)" else "3. Select Chapter",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(availableChapters, key = { it.id }) { ch ->
                                    FilterChip(
                                        selected = chosenChapter?.id == ch.id,
                                        enabled = !isGenerating,
                                        onClick = {
                                            selectedChapterId = ch.id
                                            selectedSubTopicChip = ""
                                        },
                                        label = { Text(ch.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        // 4. Micro-Topic (chips + custom text)
                        item {
                            Text(
                                text = if (isHindi) "4. छोटा से छोटा टॉपिक (Micro-Topic)" else "4. Specific Sub-Topic / Micro-Topic",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (microTopicChips.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    FilterChip(
                                        selected = selectedSubTopicChip.isBlank() && customMicroTopic.isBlank(),
                                        enabled = !isGenerating,
                                        onClick = {
                                            selectedSubTopicChip = ""
                                            customMicroTopic = ""
                                        },
                                        label = { Text("Full Chapter") },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                    microTopicChips.forEach { st ->
                                        FilterChip(
                                            selected = selectedSubTopicChip == st && customMicroTopic.isBlank(),
                                            enabled = !isGenerating,
                                            onClick = {
                                                selectedSubTopicChip = st
                                                customMicroTopic = ""
                                            },
                                            label = { Text(st, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customMicroTopic,
                                onValueChange = { customMicroTopic = it },
                                enabled = !isGenerating,
                                label = {
                                    Text(
                                        if (isHindi) "या कोई भी छोटा टॉपिक लिखें (Optional)"
                                        else "Or type ANY exact micro-topic (Optional)"
                                    )
                                },
                                placeholder = { Text("e.g. pBR322 BamHI site, pH of 10^-8 M HCl") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_micro_topic_input"),
                            )
                        }

                        // 5. Question Count (10–50 at once!)
                        item {
                            Text(
                                text = if (isHindi) "5. कितने प्रश्न एक साथ? ($questionCount Qs)"
                                else "5. Number of Questions at Once ($questionCount Qs)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(10, 20, 30, 40, 50).forEach { cnt ->
                                    FilterChip(
                                        selected = questionCount == cnt,
                                        enabled = !isGenerating,
                                        onClick = { questionCount = cnt },
                                        label = { Text("$cnt Qs") },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        // 6. Difficulty Level
                        item {
                            Text(
                                text = if (isHindi) "6. कठिनता स्तर (Difficulty Level)" else "6. Difficulty Level",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TopicTestDifficulty.entries.forEach { d ->
                                    FilterChip(
                                        selected = difficulty == d,
                                        enabled = !isGenerating,
                                        onClick = { difficulty = d },
                                        label = { Text(if (isHindi) d.hindiLabel else d.label) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        // 7. Question Angles (multi-angle mastery)
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (isHindi) "7. प्रश्न के एंगल (${selectedAngles.size})"
                                    else "7. Question Angles (${selectedAngles.size} selected)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = selectedAngles.size == TopicTestAngle.entries.size,
                                    enabled = !isGenerating,
                                    onClick = { selectedAngles = TopicTestAngle.entries.toSet() },
                                    label = { Text("All Angles") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TopicTestAngle.entries.forEach { ang ->
                                    val isSel = ang in selectedAngles
                                    FilterChip(
                                        selected = isSel,
                                        enabled = !isGenerating,
                                        onClick = {
                                            selectedAngles = if (isSel && selectedAngles.size > 1) {
                                                selectedAngles - ang
                                            } else {
                                                selectedAngles + ang
                                            }
                                        },
                                        label = { Text(ang.shortLabel) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        // Live generation progress card
                        if (isGenerating && progress != null) {
                            item {
                                val p = progress!!
                                val frac = (p.generatedCount.toFloat() / p.totalRequested.coerceAtLeast(1)).coerceIn(0f, 1f)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Batch ${p.currentBatch}/${p.totalBatches} • ${p.generatedCount}/${p.totalRequested} ready",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { frac },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(50)),
                                        )
                                        Text(
                                            text = "Engine: ${p.activeEngine} • Zero duplicates check ON",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (p.partialQuestions.isNotEmpty()) {
                                                Button(
                                                    onClick = {
                                                        val ready = p.partialQuestions
                                                        genJob?.cancel()
                                                        isGenerating = false
                                                        startWithGenerated(ready, p.activeEngine)
                                                    },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                ) {
                                                    Text("Start with ${p.partialQuestions.size} Qs")
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    genJob?.cancel()
                                                    isGenerating = false
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                Text("Cancel")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (genError.isNotBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = genError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }

                        // Generate CTA
                        item {
                            Button(
                                onClick = {
                                    genError = ""
                                    isGenerating = true
                                    val chapterName = chosenChapter?.title ?: "High-Yield ${selectedSubject.label}"
                                    val micro = customMicroTopic.trim().ifBlank { selectedSubTopicChip }
                                    genJob = scope.launch {
                                        val res = CustomTopicTestGenerator.generateBulkTest(
                                            subject = selectedSubject,
                                            classLevelFilter = selectedClass,
                                            chapterTitle = chapterName,
                                            microTopic = micro,
                                            totalQuestions = questionCount,
                                            difficulty = difficulty,
                                            selectedAngles = selectedAngles.toList(),
                                            language = activeLanguage,
                                            onProgress = { progress = it },
                                        )
                                        isGenerating = false
                                        if (res.questions.isNotEmpty()) {
                                            startWithGenerated(res.questions, res.engineSummary)
                                        } else {
                                            genError = res.errorMessage
                                        }
                                    }
                                },
                                enabled = !isGenerating,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("generate_bulk_topic_test_button"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isHindi) "$questionCount प्रश्न एक साथ बनाएं (${difficulty.badge})"
                                    else "Generate $questionCount-Q Test (${difficulty.badge})",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        // Saved / Recent Custom Tests
                        if (savedTests.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                HorizontalDivider()
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isHindi) "सेव किए गए टेस्ट (${savedTests.size})"
                                    else "Recent Saved Tests (${savedTests.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            items(savedTests, key = { it.id }) { t ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = t.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${t.subject.label} • ${t.questions.size} Qs • ${t.difficulty.badge}" +
                                                    if (t.submitted) " • Score ${t.score}/${t.maxScore} (${t.accuracyPercent}%)"
                                                    else " • ${t.answeredCount}/${t.questions.size} answered",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (t.submitted && t.accuracyPercent >= 75) SuccessEmerald
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { launchTest(t, startAtResult = t.submitted) },
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text(if (t.submitted) "Review" else "Resume", style = MaterialTheme.typography.labelSmall)
                                        }
                                        IconButton(onClick = { store.deleteTest(t.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete saved test",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                BulkTestPhase.TAKING -> {
                    val t = activeTest
                    if (t != null) {
                        CustomTopicTestPlayerContent(
                            test = t,
                            currentIndex = currentIndex,
                            answers = answers,
                            markedReview = markedReview,
                            elapsedSec = elapsedSec,
                            onSelectIndex = { currentIndex = it },
                            onPickOption = { idx, opt ->
                                answers = answers.toMutableMap().apply { put(idx, opt) }
                                persistProgress(submitted = false)
                            },
                            onClearOption = { idx ->
                                answers = answers.toMutableMap().apply { remove(idx) }
                                persistProgress(submitted = false)
                            },
                            onToggleReview = { idx ->
                                markedReview = if (idx in markedReview) markedReview - idx else markedReview + idx
                                persistProgress(submitted = false)
                            },
                            onSubmit = { submitActiveTest() },
                        )
                    }
                }

                BulkTestPhase.RESULT -> {
                    val t = activeTest
                    if (t != null) {
                        CustomTopicTestResultContent(
                            test = t.copy(
                                answers = answers,
                                markedReview = markedReview,
                                elapsedSeconds = elapsedSec,
                                submitted = true,
                            ),
                            isHindi = isHindi,
                            onRetryWrongOnly = {
                                val wrongQs = t.questions.filterIndexed { i, q ->
                                    answers[i] != q.correctIndex
                                }.mapIndexed { i, q -> q.copy(index = i) }
                                if (wrongQs.isNotEmpty()) {
                                    val retryTest = t.copy(
                                        id = java.util.UUID.randomUUID().toString(),
                                        title = "Retry: ${t.title}",
                                        questions = wrongQs,
                                        answers = emptyMap(),
                                        markedReview = emptySet(),
                                        elapsedSeconds = 0,
                                        submitted = false,
                                        createdAtMs = System.currentTimeMillis(),
                                    )
                                    store.saveTest(retryTest)
                                    launchTest(retryTest)
                                }
                            },
                            onNewTest = {
                                activeTest = null
                                phase = BulkTestPhase.SETUP
                            },
                        )
                    }
                }
            }
        }
    }
}
