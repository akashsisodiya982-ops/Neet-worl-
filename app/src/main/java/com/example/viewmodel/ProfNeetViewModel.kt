package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookmarkKind
import com.example.data.DoubtBreakdownResult
import com.example.data.DrillAttempt
import com.example.data.DrillQuestionType
import com.example.data.GeneratedDrillQuestion
import com.example.data.LineExplanationResult
import com.example.data.LocalStudyStore
import com.example.data.MentorNcertContext
import com.example.data.NcertChapterItem
import com.example.data.NeetSubject
import com.example.data.PdfConceptSegment
import com.example.data.PdfIntelligenceEngine
import com.example.data.PdfPageAnalysis
import com.example.data.PostQuestionFeedback
import com.example.data.ProfNeetAiService
import com.example.data.ProfessorVoiceSettings
import com.example.data.ReaderStudyMode
import com.example.data.ReaderVoiceLanguage
import com.example.data.RevisionBookmark
import com.example.data.SessionMessage
import com.example.data.StudySession
import com.example.data.SyllabusChapter
import com.example.data.TeachingLanguage
import com.example.data.UserProfile
import com.example.util.PassageChatMessage
import com.example.util.PdfLineBox
import com.example.util.extractPageOcrOnDevice
import com.example.util.extractTextFromPdfPageRange
import com.example.util.getPdfPageCount
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface ChatSendState {
    data object Idle : ChatSendState
    data object Thinking : ChatSendState
    data class Streaming(val partialText: String) : ChatSendState
    data class Error(val message: String) : ChatSendState
}

sealed interface DrillUiState {
    data object Idle : DrillUiState
    data object Loading : DrillUiState
    data class Ready(
        val question: GeneratedDrillQuestion,
        val selectedOption: String? = null,
        val revealed: Boolean = false,
        val savedBookmark: Boolean = false,
        val questionNumber: Int = 1,
        val sessionSubject: NeetSubject = question.subject,
        val sessionChapter: String = question.chapter,
        val isMixedTypes: Boolean = true,
    ) : DrillUiState
    data class Error(val message: String) : DrillUiState
}

sealed interface DoubtUiState {
    data object Idle : DoubtUiState
    data object Loading : DoubtUiState
    data class Success(
        val result: DoubtBreakdownResult,
        val savedBookmark: Boolean = false,
    ) : DoubtUiState
    data class Error(val message: String) : DoubtUiState
}

sealed interface ReaderLinesUiState {
    data object Idle : ReaderLinesUiState
    data object Loading : ReaderLinesUiState
    data class Ready(val lines: List<String>, val sourceLabel: String) : ReaderLinesUiState
    data class Error(val message: String) : ReaderLinesUiState
}

sealed interface LineExplainUiState {
    data object Idle : LineExplainUiState
    data class Loading(val lineIndex: Int) : LineExplainUiState
    data class Ready(
        val lineIndex: Int,
        val lineText: String,
        val question: String,
        val result: LineExplanationResult,
        val saved: Boolean = false,
    ) : LineExplainUiState
    data class Error(val message: String) : LineExplainUiState
}

sealed interface PageAnalysisUiState {
    data object Idle : PageAnalysisUiState
    data object Analyzing : PageAnalysisUiState
    data class Ready(val analysis: PdfPageAnalysis) : PageAnalysisUiState
    data class Error(val message: String) : PageAnalysisUiState
}

sealed interface PostQuestionUiState {
    data object Idle : PostQuestionUiState
    data object Checking : PostQuestionUiState
    data class Evaluated(val feedback: PostQuestionFeedback) : PostQuestionUiState
    data class Revealed(val conceptIndex: Int) : PostQuestionUiState
}

sealed interface PassageExplainUiState {
    data object Idle : PassageExplainUiState
    data object Loading : PassageExplainUiState
    data class Ready(
        val scopeLabel: String,
        val result: LineExplanationResult,
        val saved: Boolean = false,
    ) : PassageExplainUiState
    data class Error(val message: String) : PassageExplainUiState
}

enum class MainTab {
    STUDY,
    BOOKS,
    MENTOR,
    DRILL,
    NOTEBOOK,
}

class ProfNeetViewModel(
    private val localStore: LocalStudyStore,
    private val aiService: ProfNeetAiService,
    private val pdfIntelligence: PdfIntelligenceEngine = PdfIntelligenceEngine(),
) : ViewModel() {

    private companion object {
        const val TAG = "ProfNeetVM"
        const val STOP_TIMEOUT_MS = 5_000L
    }

    /** Optional subscription gate hooked up by ProfNeetApp using Google Play Billing. */
    var onRequireProAccess: (() -> Boolean)? = null

    // Navigation state
    private val _selectedTab = MutableStateFlow(MainTab.STUDY)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _openDoubtModeTrigger = MutableStateFlow(false)
    val openDoubtModeTrigger: StateFlow<Boolean> = _openDoubtModeTrigger.asStateFlow()

    // Active session & language
    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _activeLanguage = MutableStateFlow(localStore.profileFlow.value.languageEnum)
    val activeLanguage: StateFlow<TeachingLanguage> = _activeLanguage.asStateFlow()

    private val _activeSubject = MutableStateFlow(NeetSubject.GENERAL)
    val activeSubject: StateFlow<NeetSubject> = _activeSubject.asStateFlow()

    private val _activeChapter = MutableStateFlow("")
    val activeChapter: StateFlow<String> = _activeChapter.asStateFlow()

    // Optimistic pending user message during streaming so UX is instant
    private val _pendingUserPrompt = MutableStateFlow<Pair<String, Boolean>?>(null)
    val pendingUserPrompt: StateFlow<Pair<String, Boolean>?> = _pendingUserPrompt.asStateFlow()

    private val _chatSendState = MutableStateFlow<ChatSendState>(ChatSendState.Idle)
    val chatSendState: StateFlow<ChatSendState> = _chatSendState.asStateFlow()

    private val _messages = MutableStateFlow<List<SessionMessage>>(emptyList())
    val messages: StateFlow<List<SessionMessage>> = _messages.asStateFlow()

    private val _mentorNcertContext = MutableStateFlow(MentorNcertContext())
    val mentorNcertContext: StateFlow<MentorNcertContext> = _mentorNcertContext.asStateFlow()

    private var mentorPdfJob: Job? = null
    private var messagesJob: Job? = null

    // Drill & Doubt states
    private val _drillState = MutableStateFlow<DrillUiState>(DrillUiState.Idle)
    val drillState: StateFlow<DrillUiState> = _drillState.asStateFlow()

    private val _doubtState = MutableStateFlow<DoubtUiState>(DoubtUiState.Idle)
    val doubtState: StateFlow<DoubtUiState> = _doubtState.asStateFlow()

    // Transient feedback snackbar message
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // NCERT Books & Audio Reader states
    val chapterPdfs: StateFlow<Map<String, String>> = localStore.chapterPdfsFlow

    private val _activeReaderChapter = MutableStateFlow<NcertChapterItem?>(null)
    val activeReaderChapter: StateFlow<NcertChapterItem?> = _activeReaderChapter.asStateFlow()

    private val _readerLinesState = MutableStateFlow<ReaderLinesUiState>(ReaderLinesUiState.Idle)
    val readerLinesState: StateFlow<ReaderLinesUiState> = _readerLinesState.asStateFlow()

    private val _lineExplainState = MutableStateFlow<LineExplainUiState>(LineExplainUiState.Idle)
    val lineExplainState: StateFlow<LineExplainUiState> = _lineExplainState.asStateFlow()

    private val _readerVoiceLanguage = MutableStateFlow(
        ReaderVoiceLanguage.fromTeachingLanguage(_activeLanguage.value)
    )
    val readerVoiceLanguage: StateFlow<ReaderVoiceLanguage> = _readerVoiceLanguage.asStateFlow()

    private val _professorModeEnabled = MutableStateFlow(true)
    val professorModeEnabled: StateFlow<Boolean> = _professorModeEnabled.asStateFlow()

    val professorSettings: StateFlow<ProfessorVoiceSettings> = localStore.professorSettingsFlow

    private val _translatedLines = MutableStateFlow<List<String>>(emptyList())
    val translatedLines: StateFlow<List<String>> = _translatedLines.asStateFlow()

    private val _isTranslatingLines = MutableStateFlow(false)
    val isTranslatingLines: StateFlow<Boolean> = _isTranslatingLines.asStateFlow()

    private val _cachedExplainIndices = MutableStateFlow<Set<Int>>(emptySet())
    val cachedExplainIndices: StateFlow<Set<Int>> = _cachedExplainIndices.asStateFlow()

    private val _readerStudyMode = MutableStateFlow(ReaderStudyMode.LINE_BY_LINE)
    val readerStudyMode: StateFlow<ReaderStudyMode> = _readerStudyMode.asStateFlow()

    private val _ocrLineBoxes = MutableStateFlow<List<PdfLineBox>>(emptyList())
    val ocrLineBoxes: StateFlow<List<PdfLineBox>> = _ocrLineBoxes.asStateFlow()

    private val _pageAnalysisState = MutableStateFlow<PageAnalysisUiState>(PageAnalysisUiState.Idle)
    val pageAnalysisState: StateFlow<PageAnalysisUiState> = _pageAnalysisState.asStateFlow()

    private val _activeConceptIndex = MutableStateFlow(0)
    val activeConceptIndex: StateFlow<Int> = _activeConceptIndex.asStateFlow()

    private val _postQuestionState = MutableStateFlow<PostQuestionUiState>(PostQuestionUiState.Idle)
    val postQuestionState: StateFlow<PostQuestionUiState> = _postQuestionState.asStateFlow()

    private var lastAnalyzedPageNumber: Int = 1
    private var lineExplainJob: Job? = null

    private val explainCache = mutableMapOf<String, LineExplanationResult>()
    private val readerQaHistory = mutableListOf<Pair<String, String>>()

    // Local real-time flows
    // Manual PDF Passage Selection (Read All + Detailed Explain + Student Conversation)
    private val _passageExplainState = MutableStateFlow<PassageExplainUiState>(PassageExplainUiState.Idle)
    val passageExplainState: StateFlow<PassageExplainUiState> = _passageExplainState.asStateFlow()

    private val _passageChatMessages = MutableStateFlow<List<PassageChatMessage>>(emptyList())
    val passageChatMessages: StateFlow<List<PassageChatMessage>> = _passageChatMessages.asStateFlow()

    private val _passageChatBusy = MutableStateFlow(false)
    val passageChatBusy: StateFlow<Boolean> = _passageChatBusy.asStateFlow()

    private var passageExplainJob: Job? = null
    private var passageChatJob: Job? = null
    private var prefetchExplainJob: Job? = null

    private fun friendlyAiError(e: Exception, fallback: String): String =
        com.example.util.formatFriendlyAiError(e, fallback)

    val profileState: StateFlow<DataUiState<UserProfile?>> = localStore.profileFlow
        .map<UserProfile, DataUiState<UserProfile?>> { profile ->
            _activeLanguage.value = profile.languageEnum
            DataUiState.Success(profile)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            DataUiState.Success(localStore.profileFlow.value),
        )

    val sessionsState: StateFlow<DataUiState<List<StudySession>>> = localStore.sessionsFlow
        .map<List<StudySession>, DataUiState<List<StudySession>>> { DataUiState.Success(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            DataUiState.Success(localStore.sessionsFlow.value),
        )

    val bookmarksState: StateFlow<DataUiState<List<RevisionBookmark>>> = localStore.bookmarksFlow
        .map<List<RevisionBookmark>, DataUiState<List<RevisionBookmark>>> { DataUiState.Success(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            DataUiState.Success(localStore.bookmarksFlow.value),
        )

    val drillHistoryState: StateFlow<DataUiState<List<DrillAttempt>>> = localStore.drillAttemptsFlow
        .map<List<DrillAttempt>, DataUiState<List<DrillAttempt>>> { DataUiState.Success(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            DataUiState.Success(localStore.drillAttemptsFlow.value),
        )

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun openDoubtSolver() {
        _openDoubtModeTrigger.value = true
        _selectedTab.value = MainTab.DRILL
    }

    fun consumeDoubtModeTrigger() {
        _openDoubtModeTrigger.value = false
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun toggleLanguage() {
        val next = when (_activeLanguage.value) {
            TeachingLanguage.ENGLISH -> TeachingLanguage.HINDI
            TeachingLanguage.HINDI -> TeachingLanguage.HINGLISH
            TeachingLanguage.HINGLISH -> TeachingLanguage.ENGLISH
        }
        setLanguage(next)
    }

    fun setLanguage(language: TeachingLanguage) {
        _activeLanguage.value = language
        localStore.updateLanguage(language)
        _readerVoiceLanguage.value = ReaderVoiceLanguage.fromTeachingLanguage(language)
        _translatedLines.value = emptyList()
        explainCache.clear()
        _cachedExplainIndices.value = emptySet()
        // Re-analyze currently open PDF page in the newly locked language so study material matches immediately
        if (_activeReaderChapter.value != null && _readerLinesState.value is ReaderLinesUiState.Ready) {
            val lines = (_readerLinesState.value as ReaderLinesUiState.Ready).lines
            if (lines.isNotEmpty()) {
                maybeAutoTranslateLines(lines, _readerVoiceLanguage.value)
                analyzeCurrentPageStructure()
            }
        }
    }

    fun updateTargetYear(year: Long) {
        localStore.updateTargetYear(year)
        _snackbarMessage.value = "Target updated to NEET ${year.coerceIn(2025L, 2035L)}"
    }

    fun clearAllTestData() {
        messagesJob?.cancel()
        _activeSessionId.value = null
        _messages.value = emptyList()
        _pendingUserPrompt.value = null
        _chatSendState.value = ChatSendState.Idle
        _drillState.value = DrillUiState.Idle
        _doubtState.value = DoubtUiState.Idle
        localStore.clearAllLocalData()
        _snackbarMessage.value = "Local test data cleared"
    }

    fun startNewSession(
        subject: NeetSubject = NeetSubject.GENERAL,
        chapter: String = "",
    ) {
        messagesJob?.cancel()
        _activeSessionId.value = null
        _activeSubject.value = subject
        _activeChapter.value = chapter
        _messages.value = emptyList()
        _pendingUserPrompt.value = null
        _chatSendState.value = ChatSendState.Idle
    }

    fun openSession(session: StudySession) {
        _activeSessionId.value = session.id
        _activeSubject.value = session.subjectEnum
        _activeChapter.value = session.chapter
        _pendingUserPrompt.value = null
        _chatSendState.value = ChatSendState.Idle
        _selectedTab.value = MainTab.MENTOR
        observeSessionMessages(session.id)
    }

    private fun observeSessionMessages(sessionId: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            localStore.observeMessages(sessionId).collect { list ->
                _messages.value = list
            }
        }
    }

    fun teachChapter(chapter: SyllabusChapter) {
        startNewSession(subject = chapter.subject, chapter = chapter.title)
        _selectedTab.value = MainTab.MENTOR
        val prompt = "Teach me '${chapter.title}' (${chapter.ncertRef}) using the High-Professor Method: " +
            "First principles intuition, concept interlinking, key NEET examiner traps, a 10-second shortcut, " +
            "and finish with 1 NEET-level test question (wait for my answer before revealing the solution)."
        sendMentorMessage(prompt, null)
    }

    fun sendMentorMessage(rawText: String, attachedBitmap: Bitmap?) {
        val text = rawText.trim()
        if (text.isEmpty() && attachedBitmap == null) return
        if (_chatSendState.value is ChatSendState.Thinking ||
            _chatSendState.value is ChatSendState.Streaming
        ) return
        if (onRequireProAccess?.invoke() == false) return

        val promptForModel = text.ifEmpty {
            "Analyze this NEET-UG question/diagram image carefully using the Prof. NEET 4-Part Method."
        }
        val currentHistory: List<Content> = _messages.value.takeLast(14).map { msg ->
            content(role = if (msg.role == "MODEL") "model" else "user") {
                text(msg.text)
            }
        }
        val lang = _activeLanguage.value
        val subject = _activeSubject.value
        val chapter = _activeChapter.value
        val hasImage = attachedBitmap != null

        _pendingUserPrompt.value = promptForModel to hasImage
        _chatSendState.value = ChatSendState.Thinking

        viewModelScope.launch {
            try {
                var sessionId = _activeSessionId.value
                var isNewSession = false
                if (sessionId == null) {
                    isNewSession = true
                    val title = if (chapter.isNotBlank()) {
                        chapter.take(64)
                    } else {
                        promptForModel.replace("\n", " ").take(48)
                    }
                    sessionId = localStore.createSession(
                        title = title,
                        subject = subject,
                        chapter = chapter,
                        language = lang,
                        preview = promptForModel,
                    )
                    _activeSessionId.value = sessionId
                    observeSessionMessages(sessionId)
                }

                localStore.appendMessage(
                    sessionId = sessionId,
                    role = "USER",
                    text = promptForModel,
                    hasImage = hasImage,
                    updatedTitle = if (isNewSession && chapter.isBlank()) {
                        promptForModel.replace("\n", " ").take(48)
                    } else null,
                )
                _pendingUserPrompt.value = null

                val ncertContextBlock = _mentorNcertContext.value.promptContextBlock()
                val reply = aiService.streamMentorReply(
                    history = currentHistory,
                    userPrompt = promptForModel,
                    language = lang,
                    attachedBitmap = attachedBitmap,
                    ncertContextBlock = ncertContextBlock,
                ) { partial ->
                    _chatSendState.value = ChatSendState.Streaming(partial)
                }

                if (reply.isBlank()) {
                    _chatSendState.value = ChatSendState.Error("Prof. NEET returned an empty reply. Please try again.")
                    return@launch
                }

                localStore.appendMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = reply,
                    hasImage = false,
                )
                _pendingUserPrompt.value = null
                _chatSendState.value = ChatSendState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Mentor chat timed out", e)
                _chatSendState.value = ChatSendState.Error("Response timed out. Please retry with a shorter prompt.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mentor chat failed", e)
                _chatSendState.value = ChatSendState.Error(
                    friendlyAiError(e, "Failed to reach Prof. NEET. Please check your connection and try again.")
                )
            }
        }
    }

    fun deleteSession(sessionId: String) {
        localStore.deleteSession(sessionId)
        if (_activeSessionId.value == sessionId) {
            startNewSession()
        }
        _snackbarMessage.value = "Session deleted"
    }

    // --- Mentor Chat: Connect NCERT Chapter / PDF Page / Topic ---

    fun attachMentorNcertChapter(
        chapter: NcertChapterItem?,
        topic: String,
        subject: NeetSubject? = chapter?.subject,
        classLevel: Int? = chapter?.classLevel,
    ) {
        val cleanedTopic = topic.trim()
        val resolvedSubject = chapter?.subject?.takeIf { it != NeetSubject.GENERAL }
            ?: subject?.takeIf { it != NeetSubject.GENERAL }
        val resolvedClass = chapter?.classLevel ?: classLevel?.takeIf { it == 11 || it == 12 }

        if (resolvedSubject != null) {
            _activeSubject.value = resolvedSubject
        }
        _activeChapter.value = when {
            chapter != null -> "Class ${chapter.classLevel} ${chapter.subject.shortLabel} • Ch ${chapter.chapterNo}: ${chapter.title}"
            resolvedSubject != null && resolvedClass != null -> "Class $resolvedClass • ${resolvedSubject.label}"
            resolvedSubject != null -> resolvedSubject.label
            resolvedClass != null -> "Class $resolvedClass NCERT"
            cleanedTopic.isNotBlank() -> cleanedTopic.take(40)
            else -> ""
        }
        _mentorNcertContext.value = _mentorNcertContext.value.copy(
            subject = resolvedSubject,
            classLevel = resolvedClass,
            chapter = chapter,
            topic = cleanedTopic,
            extractionError = null,
        )
        val label = when {
            chapter != null -> "Class ${chapter.classLevel} ${chapter.subject.shortLabel} • Ch ${chapter.chapterNo}"
            resolvedSubject != null && resolvedClass != null -> "Class $resolvedClass • ${resolvedSubject.label}"
            resolvedSubject != null -> resolvedSubject.label
            resolvedClass != null -> "Class $resolvedClass NCERT"
            cleanedTopic.isNotBlank() -> cleanedTopic
            else -> "NCERT context"
        }
        _snackbarMessage.value = "Set in AI Mentor: $label"
    }

    fun updateMentorNcertTopic(topic: String) {
        _mentorNcertContext.value = _mentorNcertContext.value.copy(
            topic = topic.trim(),
        )
        _snackbarMessage.value = "NCERT focus updated for chat"
    }

    fun attachMentorNcertPdf(
        context: Context,
        uri: Uri,
        startPage: Int = 1,
        endPage: Int = startPage,
    ) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val appCtx = context.applicationContext ?: context
        val displayName = resolveDisplayName(appCtx, uri) ?: "NCERT.pdf"
        _mentorNcertContext.value = _mentorNcertContext.value.copy(
            pdfUri = uri.toString(),
            pdfName = displayName,
            pageNumber = startPage.coerceAtLeast(1),
            endPageNumber = endPage.coerceAtLeast(startPage.coerceAtLeast(1)),
            isExtracting = true,
            extractionError = null,
        )
        scanMentorPdfPages(appCtx, uri, startPage, endPage)
    }

    fun scanMentorNcertPageRange(
        context: Context,
        startPage: Int,
        endPage: Int,
    ) {
        val uriStr = _mentorNcertContext.value.pdfUri ?: return
        val appCtx = context.applicationContext ?: context
        val uri = uriStr.toUri()
        scanMentorPdfPages(appCtx, uri, startPage, endPage)
    }

    private fun scanMentorPdfPages(
        context: Context,
        uri: Uri,
        startPage: Int,
        endPage: Int,
    ) {
        mentorPdfJob?.cancel()
        val preferHindi = _activeLanguage.value == TeachingLanguage.HINDI
        mentorPdfJob = viewModelScope.launch {
            try {
                val totalPages = getPdfPageCount(context, uri)
                if (totalPages <= 0) {
                    _mentorNcertContext.value = _mentorNcertContext.value.copy(
                        isExtracting = false,
                        totalPages = 0,
                        extractionError = "Could not open this PDF. Please try another downloaded NCERT PDF.",
                    )
                    return@launch
                }
                val safeStart = startPage.coerceIn(1, totalPages)
                val safeEnd = endPage.coerceIn(safeStart, minOf(totalPages, safeStart + 2))
                _mentorNcertContext.value = _mentorNcertContext.value.copy(
                    totalPages = totalPages,
                    pageNumber = safeStart,
                    endPageNumber = safeEnd,
                    isExtracting = true,
                    extractionError = null,
                )
                val result = extractTextFromPdfPageRange(
                    context = context,
                    uri = uri,
                    fromPageIndex = safeStart - 1,
                    toPageIndex = safeEnd - 1,
                    preferHindi = preferHindi,
                )
                if (result.text.isBlank()) {
                    _mentorNcertContext.value = _mentorNcertContext.value.copy(
                        isExtracting = false,
                        extractedText = "",
                        lineCount = 0,
                        extractionError = "No readable text found on ${result.scopeLabel}. Try another page with printed text.",
                    )
                } else {
                    _mentorNcertContext.value = _mentorNcertContext.value.copy(
                        isExtracting = false,
                        extractedText = result.text,
                        lineCount = result.lineCount,
                        detectedHindi = result.detectedHindi,
                        extractionError = null,
                    )
                    _snackbarMessage.value = "NCERT ${result.scopeLabel} connected (${result.lineCount} lines)"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mentor NCERT PDF scan failed", e)
                _mentorNcertContext.value = _mentorNcertContext.value.copy(
                    isExtracting = false,
                    extractionError = "Could not scan PDF page right now. Please retry.",
                )
            }
        }
    }

    fun clearMentorNcertContext() {
        mentorPdfJob?.cancel()
        _mentorNcertContext.value = MentorNcertContext()
        _activeChapter.value = ""
        _snackbarMessage.value = "Disconnected NCERT from chat"
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    // --- Drill Lab (continuous same-topic varied NEET MCQ session) ---

    private val seenDrillQuestionStems = mutableListOf<String>()
    private var drillVariationIndex = 0
    private var activeDrillSubject: NeetSubject? = null
    private var activeDrillChapter: String = ""
    private var activeDrillType: DrillQuestionType = DrillQuestionType.MCQ
    private var activeDrillMixedTypes: Boolean = true

    fun generateDrill(
        subject: NeetSubject,
        chapter: String,
        questionType: DrillQuestionType,
        mixedTypes: Boolean = false,
        isNextInSession: Boolean = false,
    ) {
        if (onRequireProAccess?.invoke() == false) return

        val chapterCleaned = chapter.trim()
        val sameTopicAsActive = activeDrillSubject == subject && activeDrillChapter == chapterCleaned
        if (!isNextInSession && !sameTopicAsActive) {
            seenDrillQuestionStems.clear()
            drillVariationIndex = 0
        } else if (isNextInSession) {
            drillVariationIndex += 1
        } else if (seenDrillQuestionStems.isNotEmpty()) {
            drillVariationIndex += 1
        }

        activeDrillSubject = subject
        activeDrillChapter = chapterCleaned
        activeDrillType = questionType
        activeDrillMixedTypes = mixedTypes

        val typeForThisQuestion = if (mixedTypes) {
            val cycle = listOf(
                DrillQuestionType.MCQ,
                DrillQuestionType.ASSERTION_REASON,
                DrillQuestionType.STATEMENT,
            )
            cycle[drillVariationIndex % cycle.size]
        } else {
            questionType
        }

        val currentNumber = drillVariationIndex + 1
        val avoidList = seenDrillQuestionStems.toList()
        val lang = _activeLanguage.value

        _drillState.value = DrillUiState.Loading
        viewModelScope.launch {
            try {
                val question = aiService.generateDrillQuestion(
                    subject = subject,
                    chapter = chapterCleaned,
                    questionType = typeForThisQuestion,
                    language = lang,
                    avoidConcepts = avoidList,
                    variationIndex = drillVariationIndex,
                )
                seenDrillQuestionStems.add(question.questionText.take(120))
                if (seenDrillQuestionStems.size > 16) {
                    seenDrillQuestionStems.removeAt(0)
                }
                _drillState.value = DrillUiState.Ready(
                    question = question,
                    questionNumber = currentNumber,
                    sessionSubject = subject,
                    sessionChapter = chapterCleaned.ifBlank { question.chapter },
                    isMixedTypes = mixedTypes,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Drill generation timed out", e)
                _drillState.value = DrillUiState.Error("Drill generation timed out. Tap Next MCQ to retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Drill generation failed", e)
                _drillState.value = DrillUiState.Error(
                    friendlyAiError(e, "Could not generate a NEET question right now.")
                )
            }
        }
    }

    fun nextDrillQuestion() {
        val subj = activeDrillSubject ?: return
        generateDrill(
            subject = subj,
            chapter = activeDrillChapter,
            questionType = activeDrillType,
            mixedTypes = activeDrillMixedTypes,
            isNextInSession = true,
        )
    }

    fun resetDrillToPicker() {
        _drillState.value = DrillUiState.Idle
        seenDrillQuestionStems.clear()
        drillVariationIndex = 0
    }

    fun submitDrillAnswer(optionLetter: String) {
        val current = _drillState.value as? DrillUiState.Ready ?: return
        if (current.revealed) return
        val normalized = optionLetter.trim().uppercase().take(1)
        val isCorrect = normalized == current.question.correctOption
        _drillState.value = current.copy(
            selectedOption = normalized,
            revealed = true,
        )
        localStore.recordDrillAttempt(
            question = current.question,
            selectedOption = normalized,
            correct = isCorrect,
        )
    }

    fun bookmarkCurrentDrill() {
        val current = _drillState.value as? DrillUiState.Ready ?: return
        if (current.savedBookmark) return
        val q = current.question
        val content = buildString {
            appendLine("Q: ${q.questionText}")
            appendLine()
            appendLine("Answer: Option ${q.correctOption}")
            appendLine()
            appendLine("(a) Core Concept: ${q.coreConcept}")
            appendLine("(b) Step-by-Step: ${q.stepByStep}")
            appendLine("(c) Why others fail: ${q.whyOthersWrong}")
            appendLine()
            appendLine("Examiner Trap: ${q.trapNote}")
        }
        localStore.saveBookmark(
            title = "${q.chapter} (${q.questionType.label})",
            subject = q.subject,
            chapter = q.chapter,
            kind = BookmarkKind.TRAP,
            content = content,
            ncertRef = q.ncertRef,
            trick = q.shortcut,
        )
        _drillState.value = current.copy(savedBookmark = true)
        _snackbarMessage.value = "Saved trap & trick to Notebook"
    }

    // --- 4-Part Doubt Solver ---

    fun solveDoubt(doubtText: String, attachedBitmap: Bitmap?) {
        val cleaned = doubtText.trim()
        if (cleaned.isEmpty() && attachedBitmap == null) {
            _snackbarMessage.value = "Enter a question or attach a photo first."
            return
        }
        if (onRequireProAccess?.invoke() == false) return
        _doubtState.value = DoubtUiState.Loading
        val lang = _activeLanguage.value
        viewModelScope.launch {
            try {
                val result = aiService.solveDoubtStructured(
                    doubtText = cleaned,
                    language = lang,
                    attachedBitmap = attachedBitmap,
                )
                _doubtState.value = DoubtUiState.Success(result = result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Doubt solver timed out", e)
                _doubtState.value = DoubtUiState.Error("Doubt breakdown timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Doubt solver failed", e)
                _doubtState.value = DoubtUiState.Error(
                    friendlyAiError(e, "Failed to solve doubt. Please try again.")
                )
            }
        }
    }

    fun bookmarkDoubtResult() {
        val current = _doubtState.value as? DoubtUiState.Success ?: return
        if (current.savedBookmark) return
        val r = current.result
        val body = buildString {
            appendLine("(a) Core Concept:\n${r.coreConcept}")
            appendLine()
            appendLine("(b) Step-by-Step Solution:\n${r.stepByStep}")
            appendLine()
            appendLine("(c) Why Others Are Wrong:\n${r.whyOthersWrong}")
            appendLine()
            appendLine("Examiner Trap:\n${r.trapWarning}")
        }
        localStore.saveBookmark(
            title = r.title,
            subject = r.subject,
            chapter = r.chapter,
            kind = BookmarkKind.DOUBT,
            content = body,
            ncertRef = r.ncertAnchor,
            trick = r.topperTrick,
        )
        _doubtState.value = current.copy(savedBookmark = true)
        _snackbarMessage.value = "4-Part Doubt saved to Notebook"
    }

    // --- Revision Notebook ---

    fun saveCustomBookmark(
        title: String,
        subject: NeetSubject,
        chapter: String,
        kind: BookmarkKind,
        content: String,
        ncertRef: String?,
        trick: String?,
    ) {
        localStore.saveBookmark(
            title = title,
            subject = subject,
            chapter = chapter,
            kind = kind,
            content = content,
            ncertRef = ncertRef,
            trick = trick,
        )
        _snackbarMessage.value = "Saved to Revision Notebook"
    }

    fun toggleBookmarkMastered(bookmark: RevisionBookmark) {
        localStore.toggleBookmarkMastered(bookmark.id, !bookmark.mastered)
    }

    fun deleteBookmark(bookmarkId: String) {
        localStore.deleteBookmark(bookmarkId)
        _snackbarMessage.value = "Removed from Notebook"
    }

    // --- NCERT Books & Line-by-Line Voice Reader ---

    fun attachPdfToChapter(chapterId: String, uriString: String) {
        localStore.attachPdfToChapter(chapterId, uriString)
        _snackbarMessage.value = "NCERT PDF linked to chapter!"
    }

    fun removePdfFromChapter(chapterId: String) {
        localStore.removeChapterPdf(chapterId)
        _snackbarMessage.value = "PDF unlinked"
    }

    fun getLastPageForChapter(chapterId: String): Int = localStore.getLastPage(chapterId)

    fun saveLastPageForChapter(chapterId: String, pageIndex: Int) {
        localStore.saveLastPage(chapterId, pageIndex)
    }

    fun openChapterReader(chapter: NcertChapterItem) {
        val readOnly = professorSettings.value.voiceReadOnly
        _activeReaderChapter.value = chapter
        _readerLinesState.value = ReaderLinesUiState.Idle
        _lineExplainState.value = LineExplainUiState.Idle
        _pageAnalysisState.value = PageAnalysisUiState.Idle
        _postQuestionState.value = PostQuestionUiState.Idle
        _activeConceptIndex.value = 0
        _translatedLines.value = emptyList()
        _isTranslatingLines.value = false
        _cachedExplainIndices.value = emptySet()
        explainCache.clear()
        readerQaHistory.clear()
        _readerStudyMode.value = if (readOnly) ReaderStudyMode.RAW_READ else ReaderStudyMode.LINE_BY_LINE
        _ocrLineBoxes.value = emptyList()
        _professorModeEnabled.value = !readOnly
        _readerVoiceLanguage.value = ReaderVoiceLanguage.fromTeachingLanguage(_activeLanguage.value)
        _selectedTab.value = MainTab.BOOKS
    }

    fun closeChapterReader() {
        lineExplainJob?.cancel()
        prefetchExplainJob?.cancel()
        passageExplainJob?.cancel()
        passageChatJob?.cancel()
        _activeReaderChapter.value = null
        _readerLinesState.value = ReaderLinesUiState.Idle
        _lineExplainState.value = LineExplainUiState.Idle
        _pageAnalysisState.value = PageAnalysisUiState.Idle
        _postQuestionState.value = PostQuestionUiState.Idle
        _activeConceptIndex.value = 0
        _ocrLineBoxes.value = emptyList()
        _translatedLines.value = emptyList()
        _isTranslatingLines.value = false
        _cachedExplainIndices.value = emptySet()
        explainCache.clear()
        readerQaHistory.clear()
    }

    fun setReaderStudyMode(mode: ReaderStudyMode) {
        _readerStudyMode.value = mode
        _professorModeEnabled.value = (mode != ReaderStudyMode.RAW_READ)
    }

    fun selectConcept(index: Int) {
        _activeConceptIndex.value = index.coerceAtLeast(0)
        _postQuestionState.value = PostQuestionUiState.Idle
    }

    fun setReaderVoiceLanguage(language: ReaderVoiceLanguage) {
        _readerVoiceLanguage.value = language
        _translatedLines.value = emptyList()
        refreshCachedIndices()
        when (language.id) {
            ReaderVoiceLanguage.ENGLISH.id -> {
                _activeLanguage.value = TeachingLanguage.ENGLISH
                localStore.updateLanguage(TeachingLanguage.ENGLISH)
            }
            ReaderVoiceLanguage.HINDI.id -> {
                _activeLanguage.value = TeachingLanguage.HINDI
                localStore.updateLanguage(TeachingLanguage.HINDI)
            }
            ReaderVoiceLanguage.HINGLISH.id -> {
                _activeLanguage.value = TeachingLanguage.HINGLISH
                localStore.updateLanguage(TeachingLanguage.HINGLISH)
            }
        }
        val lines = (_readerLinesState.value as? ReaderLinesUiState.Ready)?.lines.orEmpty()
        if (lines.isNotEmpty()) {
            maybeAutoTranslateLines(lines, language)
            if (_readerStudyMode.value == ReaderStudyMode.CONCEPT_BLOCKS) {
                analyzeCurrentPageStructure()
            }
        }
        _snackbarMessage.value = "Locked study language: ${language.displayName}"
    }

    fun toggleProfessorMode() {
        _professorModeEnabled.value = !_professorModeEnabled.value
        _readerStudyMode.value = if (_professorModeEnabled.value) {
            ReaderStudyMode.LINE_BY_LINE
        } else {
            ReaderStudyMode.RAW_READ
        }
    }

    fun updateProfessorSettings(settings: ProfessorVoiceSettings) {
        val prev = professorSettings.value
        localStore.updateProfessorSettings(settings)
        if (prev.voiceReadOnly != settings.voiceReadOnly) {
            val targetMode = if (settings.voiceReadOnly) ReaderStudyMode.RAW_READ else ReaderStudyMode.LINE_BY_LINE
            _readerStudyMode.value = targetMode
            _professorModeEnabled.value = !settings.voiceReadOnly
        }
        explainCache.clear()
        _cachedExplainIndices.value = emptySet()
        _snackbarMessage.value = "AI Professor settings saved"
    }

    private fun explainCacheKey(lineIndex: Int, langId: String): String {
        val chId = _activeReaderChapter.value?.id.orEmpty()
        val src = (_readerLinesState.value as? ReaderLinesUiState.Ready)?.sourceLabel.orEmpty()
        return "${chId}_${src}_${lineIndex}_$langId"
    }

    private fun refreshCachedIndices() {
        val chId = _activeReaderChapter.value?.id ?: return
        val src = (_readerLinesState.value as? ReaderLinesUiState.Ready)?.sourceLabel ?: return
        val langId = _readerVoiceLanguage.value.id
        val prefix = "${chId}_${src}_"
        val suffix = "_$langId"
        _cachedExplainIndices.value = explainCache.keys
            .filter { it.startsWith(prefix) && it.endsWith(suffix) }
            .mapNotNull { it.removePrefix(prefix).removeSuffix(suffix).toIntOrNull() }
            .toSet()
    }

    private fun maybeAutoTranslateLines(lines: List<String>, targetLang: ReaderVoiceLanguage) {
        if (lines.isEmpty()) return
        val hasDevanagari = lines.take(5).any { line -> line.any { it in '\u0900'..'\u097F' } }
        val wantsHindi = targetLang.id == ReaderVoiceLanguage.HINDI.id
        val wantsEnglish = targetLang.id == ReaderVoiceLanguage.ENGLISH.id
        val shouldTranslate = (wantsHindi && !hasDevanagari) || (wantsEnglish && hasDevanagari)
        if (!shouldTranslate || _isTranslatingLines.value) return
        translateCurrentLines(silent = true)
    }

    fun loadLinesFromPdfPage(pageBitmap: Bitmap, chapterTitle: String, pageNumber: Int) {
        lastAnalyzedPageNumber = pageNumber
        _readerLinesState.value = ReaderLinesUiState.Loading
        _lineExplainState.value = LineExplainUiState.Idle
        _pageAnalysisState.value = PageAnalysisUiState.Idle
        _postQuestionState.value = PostQuestionUiState.Idle
        _activeConceptIndex.value = 0
        _translatedLines.value = emptyList()
        _ocrLineBoxes.value = emptyList()
        _cachedExplainIndices.value = emptySet()
        explainCache.clear()
        val preferHindi = _activeLanguage.value == TeachingLanguage.HINDI ||
            _readerVoiceLanguage.value.id == ReaderVoiceLanguage.HINDI.id
        viewModelScope.launch {
            try {
                // Step 1: Fast, offline, zero-RECITATION dual English + Devanagari ML Kit OCR
                val ocr = extractPageOcrOnDevice(pageBitmap, preferHindi = preferHindi)
                if (ocr.lines.size >= 2) {
                    _ocrLineBoxes.value = ocr.lineBoxes
                    val scriptTag = if (ocr.detectedHindi) "Hindi Book Text" else "Exact Book Text"
                    _readerLinesState.value = ReaderLinesUiState.Ready(
                        lines = ocr.lines,
                        sourceLabel = "Page $pageNumber • ${ocr.lines.size} lines ($scriptTag)",
                    )
                    // Auto-translate open PDF page when locked study medium differs from the PDF script
                    maybeAutoTranslateLines(ocr.lines, _readerVoiceLanguage.value)
                    // Step 2: Run Concept & Paragraph Boundary Intelligence Engine in background
                    runPageStructureAnalysis(chapterTitle, pageNumber, ocr.lines)
                    return@launch
                }

                // Pure diagram/photo page fallback — ask Prof. NEET for original paraphrased notes
                if (onRequireProAccess?.invoke() == false) {
                    _readerLinesState.value = ReaderLinesUiState.Error("Active Prof. NEET subscription required for AI diagram reading.")
                    return@launch
                }
                _ocrLineBoxes.value = emptyList()
                val aiLines = aiService.extractLinesFromPdfPage(pageBitmap, chapterTitle)
                if (aiLines.isEmpty()) {
                    _readerLinesState.value = ReaderLinesUiState.Error(
                        "No readable body lines found on page $pageNumber. Try another page or tap 'Start Guide'."
                    )
                } else {
                    _readerLinesState.value = ReaderLinesUiState.Ready(
                        lines = aiLines,
                        sourceLabel = "Page $pageNumber • ${aiLines.size} diagram notes (no printed text found)",
                    )
                    maybeAutoTranslateLines(aiLines, _readerVoiceLanguage.value)
                    runPageStructureAnalysis(chapterTitle, pageNumber, aiLines)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "PDF line extraction timed out", e)
                _readerLinesState.value = ReaderLinesUiState.Error("Timed out reading page. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: ResponseStoppedException) {
                Log.w(TAG, "PDF line extraction stopped by AI filter", e)
                _readerLinesState.value = ReaderLinesUiState.Error(
                    "Could not summarize this page directly. Try another page or tap 'Start Guide' for AI-taught lines."
                )
            } catch (e: Exception) {
                Log.e(TAG, "PDF line extraction failed", e)
                _readerLinesState.value = ReaderLinesUiState.Error(
                    friendlyAiError(e, "Failed to read lines from PDF page.")
                )
            }
        }
    }

    fun analyzeCurrentPageStructure() {
        val chapter = _activeReaderChapter.value ?: return
        val lines = (_readerLinesState.value as? ReaderLinesUiState.Ready)?.lines ?: return
        if (lines.isEmpty()) return
        val title = "Class ${chapter.classLevel} ${chapter.subject.label} - ${chapter.title}"
        viewModelScope.launch {
            runPageStructureAnalysis(title, lastAnalyzedPageNumber, lines)
        }
    }

    private suspend fun runPageStructureAnalysis(
        chapterTitle: String,
        pageNumber: Int,
        lines: List<String>,
    ) {
        _pageAnalysisState.value = PageAnalysisUiState.Analyzing
        _postQuestionState.value = PostQuestionUiState.Idle
        try {
            val analysis = pdfIntelligence.analyzePageStructure(
                chapterTitle = chapterTitle,
                pageNumber = pageNumber,
                lines = lines,
                targetLanguage = _readerVoiceLanguage.value,
                settings = professorSettings.value,
            )
            _activeConceptIndex.value = 0
            _pageAnalysisState.value = PageAnalysisUiState.Ready(analysis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structure analysis failed", e)
            _pageAnalysisState.value = PageAnalysisUiState.Error(
                friendlyAiError(e, "Could not analyze page concepts.")
            )
        }
    }

    fun submitPostQuestionAnswer(
        conceptIndex: Int,
        studentAnswer: String,
        onSpokenReady: (String, ReaderVoiceLanguage) -> Unit = { _, _ -> },
    ) {
        val chapter = _activeReaderChapter.value ?: return
        val seg = (_pageAnalysisState.value as? PageAnalysisUiState.Ready)
            ?.analysis?.segments?.getOrNull(conceptIndex) ?: return
        val cleanAnswer = studentAnswer.trim()
        if (cleanAnswer.isBlank()) return

        _postQuestionState.value = PostQuestionUiState.Checking
        val requestedLang = _readerVoiceLanguage.value
        viewModelScope.launch {
            try {
                val feedback = pdfIntelligence.evaluatePostQuestion(
                    chapterTitle = "Class ${chapter.classLevel} ${chapter.subject.label} - ${chapter.title}",
                    segment = seg,
                    studentAnswer = cleanAnswer,
                    targetLanguage = requestedLang,
                    settings = professorSettings.value,
                )
                val resolvedLang = ReaderVoiceLanguage.custom(
                    feedback.detectedLanguageName,
                    feedback.detectedBcp47Tag,
                )
                _postQuestionState.value = PostQuestionUiState.Evaluated(feedback)
                onSpokenReady(feedback.spokenFeedback, resolvedLang)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Post-question evaluation failed", e)
                _postQuestionState.value = PostQuestionUiState.Revealed(conceptIndex)
                _snackbarMessage.value = "Could not check answer right now — showing expected answer."
            }
        }
    }

    fun revealPostQuestionAnswer(conceptIndex: Int) {
        _postQuestionState.value = PostQuestionUiState.Revealed(conceptIndex)
    }

    fun bookmarkConceptSegment(segment: PdfConceptSegment) {
        val chapter = _activeReaderChapter.value ?: return
        val body = buildString {
            appendLine("${segment.title} (${segment.lineRangeLabel})")
            appendLine()
            appendLine(segment.fullParagraphText)
            if (segment.summary.isNotBlank()) {
                appendLine()
                appendLine("Summary: ${segment.summary}")
            }
            if (segment.deepConcept.isNotBlank()) {
                appendLine()
                appendLine("Deep Concept: ${segment.deepConcept}")
            }
            if (segment.example.isNotBlank()) {
                appendLine()
                appendLine("Example: ${segment.example}")
            }
            if (segment.trapNote.isNotBlank()) {
                appendLine()
                appendLine("Examiner Trap: ${segment.trapNote}")
            }
            if (segment.postQuestion.isNotBlank()) {
                appendLine()
                appendLine("Check Q: ${segment.postQuestion}")
                appendLine("Answer: ${segment.postAnswer}")
            }
        }
        localStore.saveBookmark(
            title = "${chapter.title}: ${segment.title}",
            subject = chapter.subject,
            chapter = chapter.title,
            kind = BookmarkKind.CONCEPT,
            content = body,
            ncertRef = "Class ${chapter.classLevel} ${chapter.subject.label}, Ch ${chapter.chapterNo} (${segment.lineRangeLabel})",
            trick = segment.shortcut.takeIf { it.isNotBlank() },
        )
        _snackbarMessage.value = "Concept '${segment.title}' saved to Notebook"
    }

    fun loadGuidedChapterLines(chapter: NcertChapterItem) {
        if (onRequireProAccess?.invoke() == false) return
        lastAnalyzedPageNumber = 1
        _readerLinesState.value = ReaderLinesUiState.Loading
        _lineExplainState.value = LineExplainUiState.Idle
        _pageAnalysisState.value = PageAnalysisUiState.Idle
        _postQuestionState.value = PostQuestionUiState.Idle
        _activeConceptIndex.value = 0
        _ocrLineBoxes.value = emptyList()
        _translatedLines.value = emptyList()
        _cachedExplainIndices.value = emptySet()
        explainCache.clear()
        val lang = _readerVoiceLanguage.value
        viewModelScope.launch {
            try {
                val lines = aiService.generateChapterConceptLines(chapter, lang)
                if (lines.isEmpty()) {
                    _readerLinesState.value = ReaderLinesUiState.Error("Could not generate chapter lines. Please retry.")
                } else {
                    _readerLinesState.value = ReaderLinesUiState.Ready(
                        lines = lines,
                        sourceLabel = "NCERT High-Yield Guide • ${lines.size} lines",
                    )
                    runPageStructureAnalysis(
                        "Class ${chapter.classLevel} ${chapter.subject.label} - ${chapter.title}",
                        1,
                        lines,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Guided lines timed out", e)
                _readerLinesState.value = ReaderLinesUiState.Error("Timed out preparing lines. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Guided lines failed", e)
                _readerLinesState.value = ReaderLinesUiState.Error(
                    friendlyAiError(e, "Failed to prepare NCERT lines.")
                )
            }
        }
    }

    fun translateCurrentLines(silent: Boolean = false) {
        val lines = (_readerLinesState.value as? ReaderLinesUiState.Ready)?.lines ?: return
        if (lines.isEmpty() || _isTranslatingLines.value) return
        if (onRequireProAccess?.invoke() == false) return
        val lang = _readerVoiceLanguage.value
        _isTranslatingLines.value = true
        viewModelScope.launch {
            try {
                val translated = aiService.translateReaderLines(lines, lang)
                if (translated.isNotEmpty()) {
                    _translatedLines.value = translated
                    if (!silent) {
                        _snackbarMessage.value = "Page translated to ${lang.displayName}"
                    }
                } else if (!silent) {
                    _snackbarMessage.value = "Translation returned empty. Please retry."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Translation timed out", e)
                if (!silent) _snackbarMessage.value = "Translation timed out. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                if (!silent) _snackbarMessage.value = friendlyAiError(e, "Could not translate page.")
            } finally {
                _isTranslatingLines.value = false
            }
        }
    }

    fun explainReaderLine(
        lineIndex: Int,
        crossQuestion: String = "",
        isAutoTeach: Boolean = false,
        onSpokenReady: (String, ReaderVoiceLanguage) -> Unit = { _, _ -> },
    ) {
        val chapter = _activeReaderChapter.value ?: return
        val lines = (_readerLinesState.value as? ReaderLinesUiState.Ready)?.lines ?: return
        val safeIdx = lineIndex.coerceIn(0, lines.lastIndex)
        val lineText = lines[safeIdx]
        val startCtx = (safeIdx - 1).coerceAtLeast(0)
        val endCtx = (safeIdx + 1).coerceAtMost(lines.lastIndex)
        val surrounding = lines.subList(startCtx, endCtx + 1).joinToString(" ")
        val requestedLang = _readerVoiceLanguage.value
        val trimmedQ = crossQuestion.trim()

        // Instant replay from cache when there is no new cross-question
        if (trimmedQ.isEmpty()) {
            val cached = explainCache[explainCacheKey(safeIdx, requestedLang.id)]
            if (cached != null) {
                val resolvedLang = ReaderVoiceLanguage.custom(
                    cached.detectedLanguageName,
                    cached.detectedBcp47Tag,
                )
                _lineExplainState.value = LineExplainUiState.Ready(
                    lineIndex = safeIdx,
                    lineText = lineText,
                    question = "",
                    result = cached,
                )
                onSpokenReady(cached.spokenSummary, resolvedLang)
                prefetchNextLineExplanation(safeIdx + 1)
                return
            }
        }
        if (onRequireProAccess?.invoke() == false) return

        lineExplainJob?.cancel()
        _lineExplainState.value = LineExplainUiState.Loading(safeIdx)
        lineExplainJob = viewModelScope.launch {
            try {
                val result = aiService.explainLineDeeply(
                    chapterTitle = "Class ${chapter.classLevel} ${chapter.subject.label} - ${chapter.title}",
                    lineText = lineText,
                    surroundingContext = surrounding,
                    crossQuestion = trimmedQ,
                    targetLanguage = requestedLang,
                    conversationHistory = readerQaHistory.toList(),
                    isAutoTeachMode = isAutoTeach,
                    lineNumber = safeIdx + 1,
                    professorSettings = professorSettings.value,
                )

                val resolvedLang = if (professorSettings.value.lockLanguage) {
                    requestedLang
                } else {
                    ReaderVoiceLanguage.custom(
                        result.detectedLanguageName,
                        result.detectedBcp47Tag,
                    )
                }

                // Only auto-switch reader voice language when Language Lock is OFF
                if (!professorSettings.value.lockLanguage &&
                    (resolvedLang.bcp47Tag != requestedLang.bcp47Tag ||
                        (!resolvedLang.displayName.equals(requestedLang.displayName, ignoreCase = true) && trimmedQ.isNotBlank()))
                ) {
                    _readerVoiceLanguage.value = resolvedLang
                    _translatedLines.value = emptyList()
                }

                if (trimmedQ.isEmpty()) {
                    explainCache[explainCacheKey(safeIdx, resolvedLang.id)] = result
                    refreshCachedIndices()
                } else {
                    readerQaHistory.add(trimmedQ to result.spokenSummary.take(400))
                    if (readerQaHistory.size > 6) {
                        readerQaHistory.removeAt(0)
                    }
                }

                _lineExplainState.value = LineExplainUiState.Ready(
                    lineIndex = safeIdx,
                    lineText = lineText,
                    question = trimmedQ,
                    result = result,
                )
                onSpokenReady(result.spokenSummary, resolvedLang)
                if (trimmedQ.isEmpty()) {
                    prefetchNextLineExplanation(safeIdx + 1)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Line explanation timed out", e)
                _lineExplainState.value = LineExplainUiState.Error("Explanation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Line explanation failed (cause=${e.cause?.javaClass?.simpleName}: ${e.cause?.message})", e)
                _lineExplainState.value = LineExplainUiState.Error(
                    friendlyAiError(e, "Failed to explain this line.")
                )
            }
        }
    }

    /**
     * Silently prepares the NEXT book line's explanation while the current line is being read aloud,
     * eliminating the preparing wait gap between consecutive lines.
     */
    private fun prefetchNextLineExplanation(nextIndex: Int) {
        if (onRequireProAccess?.invoke() == false) return
        val chapter = _activeReaderChapter.value ?: return
        val lines = (_readerLinesState.value as? ReaderLinesUiState.Ready)?.lines ?: return
        if (nextIndex !in lines.indices) return
        val lang = _readerVoiceLanguage.value
        val cacheKey = explainCacheKey(nextIndex, lang.id)
        if (explainCache.containsKey(cacheKey)) return

        val startCtx = (nextIndex - 1).coerceAtLeast(0)
        val endCtx = (nextIndex + 1).coerceAtMost(lines.lastIndex)
        val surrounding = lines.subList(startCtx, endCtx + 1).joinToString(" ")
        val lineText = lines[nextIndex]

        prefetchExplainJob?.cancel()
        prefetchExplainJob = viewModelScope.launch {
            try {
                val res = aiService.explainLineDeeply(
                    chapterTitle = "Class ${chapter.classLevel} ${chapter.subject.label} - ${chapter.title}",
                    lineText = lineText,
                    surroundingContext = surrounding,
                    crossQuestion = "",
                    targetLanguage = lang,
                    conversationHistory = emptyList(),
                    isAutoTeachMode = true,
                    lineNumber = nextIndex + 1,
                    professorSettings = professorSettings.value,
                )
                explainCache[cacheKey] = res
                refreshCachedIndices()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Prefetch skipped for line ${nextIndex + 1}: ${e.message}")
            }
        }
    }

    fun bookmarkLineExplanation() {
        val current = _lineExplainState.value as? LineExplainUiState.Ready ?: return
        val chapter = _activeReaderChapter.value ?: return
        if (current.saved) return
        val r = current.result
        val body = buildString {
            appendLine("Line: \"${current.lineText}\"")
            if (r.translatedLine.isNotBlank() && r.translatedLine != current.lineText) {
                appendLine("Translation (${r.detectedLanguageName}): ${r.translatedLine}")
            }
            if (current.question.isNotBlank()) {
                appendLine()
                appendLine("Question: ${current.question}")
                if (r.directAnswer.isNotBlank()) {
                    appendLine("Direct Answer: ${r.directAnswer}")
                }
            }
            appendLine()
            appendLine("Meaning / Arth: ${r.meaningArth}")
            appendLine()
            appendLine("Example: ${r.example}")
            appendLine()
            appendLine("Deep Concept: ${r.deepConcept}")
            appendLine()
            appendLine("Examiner Trap: ${r.trapNote}")
        }
        localStore.saveBookmark(
            title = "${chapter.title} (Ch ${chapter.chapterNo})",
            subject = chapter.subject,
            chapter = chapter.title,
            kind = BookmarkKind.CONCEPT,
            content = body,
            ncertRef = "Class ${chapter.classLevel} ${chapter.subject.label}, Ch ${chapter.chapterNo}",
            trick = r.shortcut,
        )
        _lineExplainState.value = current.copy(saved = true)
        _snackbarMessage.value = "Line & deep concept saved to Notebook"
    }

    fun explainSelectedPassage(
        scopeLabel: String,
        selectedText: String,
        onSpokenReady: (String, ReaderVoiceLanguage) -> Unit = { _, _ -> },
    ) {
        val chapter = _activeReaderChapter.value ?: return
        val cleaned = selectedText.trim()
        if (cleaned.isEmpty()) {
            _passageExplainState.value = PassageExplainUiState.Error("Please select some text or pages first.")
            return
        }
        if (onRequireProAccess?.invoke() == false) return
        val requestedLang = _readerVoiceLanguage.value
        passageExplainJob?.cancel()
        _passageExplainState.value = PassageExplainUiState.Loading
        passageExplainJob = viewModelScope.launch {
            try {
                val result = aiService.explainSelectedPassage(
                    chapterTitle = "Class ${chapter.classLevel} ${chapter.subject.label} - ${chapter.title}",
                    scopeLabel = scopeLabel,
                    selectedText = cleaned,
                    targetLanguage = requestedLang,
                    professorSettings = professorSettings.value,
                )
                val resolvedLang = if (professorSettings.value.lockLanguage) {
                    requestedLang
                } else {
                    ReaderVoiceLanguage.custom(result.detectedLanguageName, result.detectedBcp47Tag)
                }
                _passageExplainState.value = PassageExplainUiState.Ready(
                    scopeLabel = scopeLabel,
                    result = result,
                )
                onSpokenReady(result.spokenSummary, resolvedLang)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Passage explanation timed out", e)
                _passageExplainState.value = PassageExplainUiState.Error("Explanation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Passage explanation failed", e)
                _passageExplainState.value = PassageExplainUiState.Error(
                    friendlyAiError(e, "Failed to explain this selection. Please retry.")
                )
            }
        }
    }

    fun sendPassageChatMessage(
        scopeLabel: String,
        selectedText: String,
        question: String,
        onSpokenReady: (String, ReaderVoiceLanguage) -> Unit = { _, _ -> },
    ) {
        val chapter = _activeReaderChapter.value ?: return
        val q = question.trim()
        if (q.isEmpty() || _passageChatBusy.value) return
        if (onRequireProAccess?.invoke() == false) return
        val requestedLang = _readerVoiceLanguage.value
        val currentHistory = _passageChatMessages.value
        val userMsg = PassageChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = q,
        )
        _passageChatMessages.value = currentHistory + userMsg
        _passageChatBusy.value = true

        val summaryText = (_passageExplainState.value as? PassageExplainUiState.Ready)?.result?.meaningArth.orEmpty()
        passageChatJob?.cancel()
        passageChatJob = viewModelScope.launch {
            try {
                val reply = aiService.replyToPassageConversation(
                    chapterTitle = "Class ${chapter.classLevel} ${chapter.subject.label} - ${chapter.title}",
                    scopeLabel = scopeLabel,
                    selectedText = selectedText,
                    explanationSummary = summaryText,
                    history = currentHistory.map { it.isUser to it.text },
                    studentQuestion = q,
                    targetLanguage = requestedLang,
                    professorSettings = professorSettings.value,
                )
                val aiMsg = PassageChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply,
                    languageName = requestedLang.displayName,
                    bcp47Tag = requestedLang.bcp47Tag,
                )
                _passageChatMessages.value = _passageChatMessages.value + aiMsg
                onSpokenReady(reply, requestedLang)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Passage chat failed", e)
                val errMsg = PassageChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    isUser = false,
                    text = friendlyAiError(e, "Connection issue — please try asking again."),
                )
                _passageChatMessages.value = _passageChatMessages.value + errMsg
            } finally {
                _passageChatBusy.value = false
            }
        }
    }

    fun clearPassageStudyState() {
        passageExplainJob?.cancel()
        passageChatJob?.cancel()
        _passageExplainState.value = PassageExplainUiState.Idle
        _passageChatMessages.value = emptyList()
        _passageChatBusy.value = false
    }

    fun bookmarkPassageExplanation(scopeLabel: String, selectedText: String) {
        val current = _passageExplainState.value as? PassageExplainUiState.Ready ?: return
        val chapter = _activeReaderChapter.value ?: return
        if (current.saved) return
        val r = current.result
        val body = buildString {
            appendLine("Scope: $scopeLabel")
            appendLine("Selected Text:\n${selectedText.take(600)}${if (selectedText.length > 600) "..." else ""}")
            appendLine()
            appendLine("Meaning / Arth: ${r.meaningArth}")
            if (r.example.isNotBlank()) {
                appendLine()
                appendLine("Example: ${r.example}")
            }
            if (r.deepConcept.isNotBlank()) {
                appendLine()
                appendLine("Deep Concept: ${r.deepConcept}")
            }
            if (r.trapNote.isNotBlank()) {
                appendLine()
                appendLine("Examiner Trap: ${r.trapNote}")
            }
        }
        localStore.saveBookmark(
            title = "${chapter.title} • $scopeLabel",
            subject = chapter.subject,
            chapter = chapter.title,
            kind = BookmarkKind.CONCEPT,
            content = body,
            ncertRef = "Class ${chapter.classLevel} ${chapter.subject.label}, Ch ${chapter.chapterNo} ($scopeLabel)",
            trick = r.shortcut,
        )
        _passageExplainState.value = current.copy(saved = true)
        _snackbarMessage.value = "Selected passage & notes saved to Notebook"
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }
}
