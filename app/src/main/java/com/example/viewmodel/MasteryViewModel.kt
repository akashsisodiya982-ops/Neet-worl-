package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailyMissionState
import com.example.data.DepthLadderResult
import com.example.data.DiagramGradeResult
import com.example.data.DiagramQuizPack
import com.example.data.DiagramQuizQuestion
import com.example.data.ErrorCategory
import com.example.data.FeynmanEvaluation
import com.example.data.FlashcardItem
import com.example.data.LocalStudyStore
import com.example.data.MasteryAiService
import com.example.data.MnemonicsPack
import com.example.data.MockHistorySummary
import com.example.data.MockPostMortem
import com.example.data.MockTestSession
import com.example.data.NeetSubject
import com.example.data.NumericalCoachResult
import com.example.data.OnePageCheatSheet
import com.example.data.PageQuizQuestion
import com.example.data.PageTrapAlert
import com.example.data.PodcastScript
import com.example.data.RevisionFlowchart
import com.example.data.SpacedReviewItem
import com.example.data.TeachingLanguage
import com.example.data.VaultCardItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.example.util.formatFriendlyAiError
import java.util.UUID

sealed interface Loadable<out T> {
    data object Idle : Loadable<Nothing>
    data object Loading : Loadable<Nothing>
    data class Ready<T>(val data: T) : Loadable<T>
    data class Error(val message: String) : Loadable<Nothing>
}

enum class ToolkitTab(val label: String) {
    FLOWCHART("Flowchart"),
    MNEMONICS("Tricks & Cards"),
    CHEATSHEET("Cheat Sheet"),
    DEPTH("3-Level Depth"),
    FEYNMAN("Feynman"),
    TRAPS("Page Traps"),
    PAGE_QUIZ("Page Quiz"),
    PODCAST("Audio Recap"),
}

class MasteryViewModel(
    private val localStore: LocalStudyStore,
    private val ai: MasteryAiService = MasteryAiService(),
) : ViewModel() {

    private companion object {
        const val TAG = "MasteryVM"
    }

    // Shared local flows
    val spacedReviews: StateFlow<List<SpacedReviewItem>> = localStore.spacedReviewFlow
    val dailyMission: StateFlow<DailyMissionState> = localStore.dailyMissionFlow
    val mockHistory: StateFlow<List<MockHistorySummary>> = localStore.mockHistoryFlow

    // Active Revision Toolkit states
    private val _flowchartState = MutableStateFlow<Loadable<RevisionFlowchart>>(Loadable.Idle)
    val flowchartState: StateFlow<Loadable<RevisionFlowchart>> = _flowchartState.asStateFlow()

    private val _mnemonicsState = MutableStateFlow<Loadable<MnemonicsPack>>(Loadable.Idle)
    val mnemonicsState: StateFlow<Loadable<MnemonicsPack>> = _mnemonicsState.asStateFlow()

    private val _cheatSheetState = MutableStateFlow<Loadable<OnePageCheatSheet>>(Loadable.Idle)
    val cheatSheetState: StateFlow<Loadable<OnePageCheatSheet>> = _cheatSheetState.asStateFlow()

    private val _depthState = MutableStateFlow<Loadable<DepthLadderResult>>(Loadable.Idle)
    val depthState: StateFlow<Loadable<DepthLadderResult>> = _depthState.asStateFlow()

    private val _feynmanState = MutableStateFlow<Loadable<FeynmanEvaluation>>(Loadable.Idle)
    val feynmanState: StateFlow<Loadable<FeynmanEvaluation>> = _feynmanState.asStateFlow()

    private val _trapsState = MutableStateFlow<Loadable<List<PageTrapAlert>>>(Loadable.Idle)
    val trapsState: StateFlow<Loadable<List<PageTrapAlert>>> = _trapsState.asStateFlow()

    private val _pageQuizState = MutableStateFlow<Loadable<List<PageQuizQuestion>>>(Loadable.Idle)
    val pageQuizState: StateFlow<Loadable<List<PageQuizQuestion>>> = _pageQuizState.asStateFlow()

    private val _podcastState = MutableStateFlow<Loadable<PodcastScript>>(Loadable.Idle)
    val podcastState: StateFlow<Loadable<PodcastScript>> = _podcastState.asStateFlow()

    // Mock Test Simulator (+4 / -1)
    private val _mockState = MutableStateFlow<Loadable<MockTestSession>>(Loadable.Idle)
    val mockState: StateFlow<Loadable<MockTestSession>> = _mockState.asStateFlow()

    private val _mockCurrentIndex = MutableStateFlow(0)
    val mockCurrentIndex: StateFlow<Int> = _mockCurrentIndex.asStateFlow()

    private val _mockPostMortem = MutableStateFlow<Loadable<MockPostMortem>>(Loadable.Idle)
    val mockPostMortem: StateFlow<Loadable<MockPostMortem>> = _mockPostMortem.asStateFlow()

    private var mockTimerJob: Job? = null

    // Numerical Coach
    private val _numericalState = MutableStateFlow<Loadable<NumericalCoachResult>>(Loadable.Idle)
    val numericalState: StateFlow<Loadable<NumericalCoachResult>> = _numericalState.asStateFlow()

    // Diagram Labeling Quiz
    private val _diagramState = MutableStateFlow<Loadable<DiagramQuizPack>>(Loadable.Idle)
    val diagramState: StateFlow<Loadable<DiagramQuizPack>> = _diagramState.asStateFlow()

    private val _diagramGrades = MutableStateFlow<Map<Int, DiagramGradeResult>>(emptyMap())
    val diagramGrades: StateFlow<Map<Int, DiagramGradeResult>> = _diagramGrades.asStateFlow()

    private val _gradingDiagramIndex = MutableStateFlow<Int?>(null)
    val gradingDiagramIndex: StateFlow<Int?> = _gradingDiagramIndex.asStateFlow()

    // Formula & Named Reaction Pocket Vault AI additions
    private val _vaultCustomCards = MutableStateFlow<List<VaultCardItem>>(emptyList())
    val vaultCustomCards: StateFlow<List<VaultCardItem>> = _vaultCustomCards.asStateFlow()

    private val _vaultGenerateState = MutableStateFlow<Loadable<Int>>(Loadable.Idle)
    val vaultGenerateState: StateFlow<Loadable<Int>> = _vaultGenerateState.asStateFlow()

    // Cached topic key so switching tabs in the toolkit keeps generated content unless topic changes
    private var lastTopicKey: String = ""

    fun prepareToolkitForTopic(topicTitle: String) {
        val key = topicTitle.trim().lowercase()
        if (key != lastTopicKey && key.isNotBlank()) {
            lastTopicKey = key
            _flowchartState.value = Loadable.Idle
            _mnemonicsState.value = Loadable.Idle
            _cheatSheetState.value = Loadable.Idle
            _depthState.value = Loadable.Idle
            _feynmanState.value = Loadable.Idle
            _trapsState.value = Loadable.Idle
            _pageQuizState.value = Loadable.Idle
            _podcastState.value = Loadable.Idle
        }
    }

    var onRequireProAccess: (() -> Boolean)? = null

    fun loadFlowchart(topicTitle: String, pageLines: List<String>, language: TeachingLanguage) {
        if (onRequireProAccess?.invoke() == false) return
        _flowchartState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.generateFlowchart(topicTitle, pageLines, language)
                _flowchartState.value = Loadable.Ready(res)
                localStore.markMissionStep(flowchartOrTrick = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Flowchart failed", e)
                _flowchartState.value = Loadable.Error(formatFriendlyAiError(e, "Could not generate flowchart."))
            }
        }
    }

    fun loadMnemonics(topicTitle: String, pageLines: List<String>, language: TeachingLanguage) {
        if (onRequireProAccess?.invoke() == false) return
        _mnemonicsState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.generateMnemonicsAndFlashcards(topicTitle, pageLines, language)
                _mnemonicsState.value = Loadable.Ready(res)
                localStore.markMissionStep(flowchartOrTrick = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mnemonics failed", e)
                _mnemonicsState.value = Loadable.Error(formatFriendlyAiError(e, "Could not generate mnemonics."))
            }
        }
    }

    fun loadCheatSheet(topicTitle: String, pageLines: List<String>, language: TeachingLanguage) {
        if (onRequireProAccess?.invoke() == false) return
        _cheatSheetState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.generateCheatSheet(topicTitle, pageLines, language)
                _cheatSheetState.value = Loadable.Ready(res)
                localStore.markMissionStep(flowchartOrTrick = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Cheat sheet failed", e)
                _cheatSheetState.value = Loadable.Error(formatFriendlyAiError(e, "Could not generate cheat sheet."))
            }
        }
    }

    fun loadDepthLadder(topicTitle: String, activeLine: String, language: TeachingLanguage) {
        if (onRequireProAccess?.invoke() == false) return
        val focus = activeLine.ifBlank { topicTitle }
        _depthState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.generateDepthLadder(topicTitle, focus, language)
                _depthState.value = Loadable.Ready(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Depth ladder failed", e)
                _depthState.value = Loadable.Error(formatFriendlyAiError(e, "Could not generate 3-level breakdown."))
            }
        }
    }

    fun evaluateFeynman(
        topicTitle: String,
        sourceLines: List<String>,
        studentExplanation: String,
        language: TeachingLanguage,
        onSpokenReady: (String) -> Unit = {},
    ) {
        if (studentExplanation.isBlank()) return
        if (onRequireProAccess?.invoke() == false) return
        _feynmanState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.evaluateFeynman(topicTitle, sourceLines, studentExplanation, language)
                _feynmanState.value = Loadable.Ready(res)
                if (res.spokenFeedback.isNotBlank()) onSpokenReady(res.spokenFeedback)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Feynman check failed", e)
                _feynmanState.value = Loadable.Error(formatFriendlyAiError(e, "Could not grade explanation."))
            }
        }
    }

    fun loadPageTraps(topicTitle: String, pageLines: List<String>, language: TeachingLanguage) {
        if (onRequireProAccess?.invoke() == false) return
        _trapsState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.detectPageTraps(topicTitle, pageLines, language)
                _trapsState.value = Loadable.Ready(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Trap detection failed", e)
                _trapsState.value = Loadable.Error(formatFriendlyAiError(e, "Could not scan traps."))
            }
        }
    }

    fun loadPageQuiz(topicTitle: String, pageLines: List<String>, language: TeachingLanguage) {
        if (onRequireProAccess?.invoke() == false) return
        _pageQuizState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.generatePageQuiz(topicTitle, pageLines, language)
                _pageQuizState.value = Loadable.Ready(res)
                localStore.markMissionStep(practiceMcqs = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Page quiz failed", e)
                _pageQuizState.value = Loadable.Error(formatFriendlyAiError(e, "Could not build page quiz."))
            }
        }
    }

    fun loadPodcast(topicTitle: String, pageLines: List<String>, language: TeachingLanguage) {
        if (onRequireProAccess?.invoke() == false) return
        _podcastState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.generatePodcastScript(topicTitle, pageLines, language)
                _podcastState.value = Loadable.Ready(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Podcast failed", e)
                _podcastState.value = Loadable.Error(formatFriendlyAiError(e, "Could not prepare audio recap."))
            }
        }
    }

    // Spaced Repetition + Error Tagging + Daily Mission
    fun addFlashcardToSpacedQueue(card: FlashcardItem, subject: NeetSubject, chapter: String) {
        localStore.addSpacedReviewItem(
            title = chapter.ifBlank { "Flashcard" },
            subject = subject,
            chapter = chapter,
            prompt = card.front,
            answer = card.back,
            trick = card.trick,
            dueInDays = 0, // immediately available in Due Today if student wants to drill
        )
    }

    fun gradeSpacedItem(itemId: String, quality: Int) {
        localStore.gradeSpacedReview(itemId, quality)
    }

    fun deleteSpacedItem(itemId: String) {
        localStore.deleteSpacedReviewItem(itemId)
    }

    fun tagErrorCategory(attemptId: String, category: ErrorCategory) {
        localStore.tagAttemptErrorCategory(attemptId, category)
    }

    fun toggleMissionStep(step: String) {
        val m = localStore.dailyMissionFlow.value
        when (step) {
            "read" -> localStore.markMissionStep(readPdf = !m.readPdfDone)
            "mcq" -> localStore.markMissionStep(practiceMcqs = !m.practiceMcqsDone)
            "rev" -> localStore.markMissionStep(spacedReview = !m.spacedReviewDone)
            "flow" -> localStore.markMissionStep(flowchartOrTrick = !m.flowchartOrTrickDone)
        }
    }

    fun markPdfReadMission() {
        localStore.markMissionStep(readPdf = true)
    }

    // Timed NEET Mock Simulator (+4 / -1)
    fun startMockTest(
        subject: NeetSubject,
        questionCount: Int,
        chapterFocus: String,
        language: TeachingLanguage,
    ) {
        if (onRequireProAccess?.invoke() == false) return
        mockTimerJob?.cancel()
        _mockPostMortem.value = Loadable.Idle
        _mockState.value = Loadable.Loading
        _mockCurrentIndex.value = 0
        viewModelScope.launch {
            try {
                val questions = ai.generateMockTest(subject, questionCount, chapterFocus, language)
                if (questions.isEmpty()) {
                    _mockState.value = Loadable.Error("Could not build mock paper. Please retry.")
                    return@launch
                }
                val mins = (questions.size * 1.2f).toInt().coerceAtLeast(5)
                val title = if (chapterFocus.isNotBlank()) {
                    "$chapterFocus (${questions.size}Q)"
                } else {
                    "${subject.label} Mini-Mock (${questions.size}Q)"
                }
                val session = MockTestSession(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    totalMinutes = mins,
                    questions = questions,
                    remainingSeconds = mins * 60L,
                )
                _mockState.value = Loadable.Ready(session)
                startMockCountdown()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mock test failed", e)
                _mockState.value = Loadable.Error(formatFriendlyAiError(e, "Failed to generate mock test."))
            }
        }
    }

    fun startPyqMockTest(
        subject: NeetSubject,
        questionCount: Int,
        chapterFocus: String,
        pyqYearLabel: String,
        language: TeachingLanguage,
    ) {
        if (onRequireProAccess?.invoke() == false) return
        mockTimerJob?.cancel()
        _mockPostMortem.value = Loadable.Idle
        _mockState.value = Loadable.Loading
        _mockCurrentIndex.value = 0
        viewModelScope.launch {
            try {
                val questions = ai.generatePyqMockTest(subject, questionCount, chapterFocus, pyqYearLabel, language)
                if (questions.isEmpty()) {
                    _mockState.value = Loadable.Error("Could not build PYQ test. Please retry.")
                    return@launch
                }
                val mins = (questions.size * 1.2f).toInt().coerceAtLeast(5)
                val title = "PYQ $pyqYearLabel • ${subject.shortLabel} (${questions.size}Q)"
                _mockState.value = Loadable.Ready(
                    MockTestSession(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        totalMinutes = mins,
                        questions = questions,
                        remainingSeconds = mins * 60L,
                    )
                )
                startMockCountdown()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PYQ mock failed", e)
                _mockState.value = Loadable.Error(formatFriendlyAiError(e, "Failed to generate PYQ test."))
            }
        }
    }

    fun startPdfPyqMockTest(
        pdfName: String,
        extractedPdfText: String,
        questionCount: Int,
        language: TeachingLanguage,
    ) {
        if (onRequireProAccess?.invoke() == false) return
        mockTimerJob?.cancel()
        _mockPostMortem.value = Loadable.Idle
        _mockState.value = Loadable.Loading
        _mockCurrentIndex.value = 0
        viewModelScope.launch {
            try {
                val questions = ai.generateMockFromPdfText(pdfName, extractedPdfText, questionCount, language)
                if (questions.isEmpty()) {
                    _mockState.value = Loadable.Error("No complete MCQs found on those PDF pages. Try selecting a question page.")
                    return@launch
                }
                val mins = (questions.size * 1.2f).toInt().coerceAtLeast(5)
                _mockState.value = Loadable.Ready(
                    MockTestSession(
                        id = UUID.randomUUID().toString(),
                        title = "PDF PYQ • ${pdfName.take(22)} (${questions.size}Q)",
                        totalMinutes = mins,
                        questions = questions,
                        remainingSeconds = mins * 60L,
                    )
                )
                startMockCountdown()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF PYQ mock failed", e)
                _mockState.value = Loadable.Error(formatFriendlyAiError(e, "Failed to convert PYQ PDF."))
            }
        }
    }

    private fun startMockCountdown() {
        mockTimerJob?.cancel()
        mockTimerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val current = (_mockState.value as? Loadable.Ready)?.data ?: break
                if (current.submitted) break
                val activeQ = current.questions.getOrNull(_mockCurrentIndex.value)
                val nextSubjTime = current.timeSpentPerSubjectSec.toMutableMap()
                if (activeQ != null) {
                    nextSubjTime[activeQ.subject] = (nextSubjTime[activeQ.subject] ?: 0L) + 1L
                }
                val nextRem = (current.remainingSeconds - 1L).coerceAtLeast(0L)
                val updated = current.copy(
                    remainingSeconds = nextRem,
                    timeSpentPerSubjectSec = nextSubjTime,
                )
                _mockState.value = Loadable.Ready(updated)
                if (nextRem == 0L) {
                    submitMockTest(TeachingLanguage.ENGLISH)
                    break
                }
            }
        }
    }

    fun selectMockOption(questionIndex: Int, optionLetter: String) {
        val current = (_mockState.value as? Loadable.Ready)?.data ?: return
        if (current.submitted) return
        val next = current.selectedAnswers.toMutableMap()
        if (next[questionIndex] == optionLetter) {
            next.remove(questionIndex)
        } else {
            next[questionIndex] = optionLetter
        }
        _mockState.value = Loadable.Ready(current.copy(selectedAnswers = next))
    }

    fun toggleMockFlag(questionIndex: Int) {
        val current = (_mockState.value as? Loadable.Ready)?.data ?: return
        if (current.submitted) return
        val next = current.flaggedIndices.toMutableSet()
        if (!next.add(questionIndex)) next.remove(questionIndex)
        _mockState.value = Loadable.Ready(current.copy(flaggedIndices = next))
    }

    fun jumpMockQuestion(index: Int) {
        val current = (_mockState.value as? Loadable.Ready)?.data ?: return
        _mockCurrentIndex.value = index.coerceIn(0, current.questions.lastIndex)
    }

    fun submitMockTest(language: TeachingLanguage) {
        val current = (_mockState.value as? Loadable.Ready)?.data ?: return
        if (current.submitted) return
        mockTimerJob?.cancel()
        val finalized = current.copy(submitted = true)
        _mockState.value = Loadable.Ready(finalized)
        localStore.recordMockHistory(finalized)

        // Automatically queue wrong questions into the 1-3-7-21 Spaced Repetition deck!
        finalized.questions.forEach { q ->
            val ans = finalized.selectedAnswers[q.index]
            if (ans != null && ans != q.correctOption) {
                localStore.addSpacedReviewItem(
                    title = "Mock Mistake: ${q.chapter}",
                    subject = q.subject,
                    chapter = q.chapter,
                    prompt = q.questionText.take(400),
                    answer = "Correct: ${q.correctOption}. ${q.explanation.take(350)}",
                    trick = q.trapNote,
                    dueInDays = 0,
                )
            }
        }

        if (onRequireProAccess?.invoke() == false) return
        _mockPostMortem.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val report = ai.generateMockPostMortem(finalized, language)
                _mockPostMortem.value = Loadable.Ready(report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Post-mortem failed", e)
                _mockPostMortem.value = Loadable.Error(formatFriendlyAiError(e, "Could not generate report."))
            }
        }
    }

    fun resetMockTest() {
        mockTimerJob?.cancel()
        _mockState.value = Loadable.Idle
        _mockPostMortem.value = Loadable.Idle
        _mockCurrentIndex.value = 0
    }

    // Numerical Coach
    fun solveNumericalWithHints(
        problemText: String,
        attachedBitmap: Bitmap?,
        language: TeachingLanguage,
    ) {
        if (problemText.isBlank() && attachedBitmap == null) return
        if (onRequireProAccess?.invoke() == false) return
        _numericalState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val res = ai.coachNumerical(problemText, attachedBitmap, language)
                _numericalState.value = Loadable.Ready(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Numerical coach failed", e)
                _numericalState.value = Loadable.Error(formatFriendlyAiError(e, "Could not analyze numerical."))
            }
        }
    }

    // Diagram Labeling Quiz
    fun buildDiagramQuiz(
        bitmap: Bitmap,
        userNote: String,
        language: TeachingLanguage,
    ) {
        if (onRequireProAccess?.invoke() == false) return
        _diagramGrades.value = emptyMap()
        _diagramState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val pack = ai.createDiagramQuiz(bitmap, userNote, language)
                _diagramState.value = Loadable.Ready(pack)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagram quiz failed", e)
                _diagramState.value = Loadable.Error(formatFriendlyAiError(e, "Could not create diagram quiz."))
            }
        }
    }

    fun gradeDiagramQuestion(
        index: Int,
        question: DiagramQuizQuestion,
        studentAnswer: String,
        language: TeachingLanguage,
    ) {
        if (studentAnswer.isBlank()) return
        if (onRequireProAccess?.invoke() == false) return
        _gradingDiagramIndex.value = index
        viewModelScope.launch {
            try {
                val grade = ai.gradeDiagramAnswer(question, studentAnswer, language)
                _diagramGrades.value = _diagramGrades.value + (index to grade)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagram grading failed", e)
            } finally {
                _gradingDiagramIndex.value = null
            }
        }
    }

    // Formula & Named Reaction Pocket Vault
    fun generateMoreVaultCards(query: String, subject: NeetSubject, language: TeachingLanguage) {
        if (query.isBlank()) return
        if (onRequireProAccess?.invoke() == false) return
        _vaultGenerateState.value = Loadable.Loading
        viewModelScope.launch {
            try {
                val created = ai.generateVaultCards(query, subject, language)
                if (created.isNotEmpty()) {
                    _vaultCustomCards.value = created + _vaultCustomCards.value
                    _vaultGenerateState.value = Loadable.Ready(created.size)
                } else {
                    _vaultGenerateState.value = Loadable.Error("No cards returned. Try another topic.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vault generation failed", e)
                _vaultGenerateState.value = Loadable.Error(formatFriendlyAiError(e, "Could not generate vault cards."))
            }
        }
    }

    fun addVaultCardToSpacedQueue(card: VaultCardItem) {
        localStore.addSpacedReviewItem(
            title = card.title,
            subject = card.subject,
            chapter = card.chapter,
            prompt = "${card.title} (${card.kind.label}) — Formula/Equation?",
            answer = buildString {
                append(card.expression)
                if (card.unitsOrReagent.isNotBlank()) append("\n").append(card.unitsOrReagent)
                if (card.trapNote.isNotBlank()) append("\nTrap: ").append(card.trapNote)
            },
            trick = card.trick,
            dueInDays = 0,
        )
    }

    override fun onCleared() {
        mockTimerJob?.cancel()
        super.onCleared()
    }
}
