package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.net.toUri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BookmarkKind
import com.example.data.NcertChapterItem
import com.example.data.NeetSubject
import com.example.data.PdfConceptSegment
import com.example.data.ProfessorVoiceSettings
import com.example.data.ReaderStudyMode
import com.example.data.ReaderVoiceLanguage
import com.example.data.TeachingLanguage
import com.example.ui.components.ConceptBlockCard
import com.example.ui.components.PassageStudySheet
import com.example.ui.components.PinnedPdfBookViewer
import com.example.ui.components.ProfessorSettingsSheet
import com.example.ui.components.ReaderLanguagePickerSheet
import com.example.ui.components.RevisionToolkitSheet
import com.example.util.NeetVoiceEngine
import com.example.util.PassageSelectionMode
import com.example.util.PdfLineBox
import com.example.util.ReaderVoiceCommand
import com.example.util.extractTextFromPdfPageRange
import com.example.util.parseReaderVoiceCommand
import com.example.util.renderPdfPage
import com.example.viewmodel.LineExplainUiState
import com.example.viewmodel.MasteryViewModel
import com.example.viewmodel.PageAnalysisUiState
import com.example.viewmodel.PassageExplainUiState
import com.example.viewmodel.PostQuestionUiState
import com.example.viewmodel.ProfNeetViewModel
import com.example.viewmodel.ReaderLinesUiState
import com.example.viewmodel.ToolkitTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun PdfAudioReaderScreen(
    chapter: NcertChapterItem,
    pdfUriString: String?,
    initialPageIndex: Int,
    voiceLanguage: ReaderVoiceLanguage,
    professorModeEnabled: Boolean,
    professorSettings: ProfessorVoiceSettings,
    readerStudyMode: ReaderStudyMode,
    pageAnalysisState: PageAnalysisUiState,
    activeConceptIndex: Int,
    postQuestionState: PostQuestionUiState,
    translatedLines: List<String>,
    isTranslatingLines: Boolean,
    cachedExplainIndices: Set<Int>,
    linesState: ReaderLinesUiState,
    explainState: LineExplainUiState,
    onBack: () -> Unit,
    onSelectVoiceLanguage: (ReaderVoiceLanguage) -> Unit,
    onToggleProfessorMode: () -> Unit,
    onSelectStudyMode: (ReaderStudyMode) -> Unit,
    onSelectConcept: (Int) -> Unit,
    onReanalyzePage: () -> Unit,
    onSubmitPostQuestion: (Int, String, (String, ReaderVoiceLanguage) -> Unit) -> Unit,
    onRevealPostQuestion: (Int) -> Unit,
    onBookmarkConcept: (PdfConceptSegment) -> Unit,
    onSaveProfessorSettings: (ProfessorVoiceSettings) -> Unit,
    onTranslatePage: () -> Unit,
    onAttachPdf: (String, String) -> Unit,
    onSaveLastPage: (String, Int) -> Unit,
    onExtractPdfPage: (Bitmap, String, Int) -> Unit,
    onLoadGuidedLines: (NcertChapterItem) -> Unit,
    onExplainLine: (Int, String, Boolean, (String, ReaderVoiceLanguage) -> Unit) -> Unit,
    onBookmarkExplanation: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    ocrLineBoxes: List<PdfLineBox> = emptyList(),
    activeLanguage: TeachingLanguage = TeachingLanguage.ENGLISH,
    masteryVm: MasteryViewModel? = null,
    readerVm: ProfNeetViewModel? = null,
    onSaveBookmark: (String, NeetSubject, String, BookmarkKind, String, String?) -> Unit = { _, _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val voiceEngine = remember(context) { NeetVoiceEngine(context) }
    val isSpeaking by voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val speechRate by voiceEngine.speechRate.collectAsStateWithLifecycle()
    val voiceStatus by voiceEngine.voiceStatus.collectAsStateWithLifecycle()

    var currentPageIndex by remember(chapter.id) { mutableIntStateOf(initialPageIndex) }
    var totalPages by remember(chapter.id) { mutableIntStateOf(0) }
    var renderedBitmap by remember(chapter.id) { mutableStateOf<Bitmap?>(null) }
    var isRenderingPage by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val questionFocusRequester = remember { FocusRequester() }
    var activeLineIndex by remember(linesState) { mutableIntStateOf(0) }
    var lastCompletedLineIndex by remember(linesState) { mutableStateOf<Int?>(null) }
    var lastCompletedConceptIndex by remember(pageAnalysisState) { mutableStateOf<Int?>(null) }
    var pinnedDoubtLineIndex by remember(linesState) { mutableStateOf<Int?>(null) }
    var autoPlayActive by remember { mutableStateOf(false) }
    var autoReadAfterPageLoad by remember { mutableStateOf(false) }
    var autoStartExactReadAfterLoad by remember { mutableStateOf(false) }
    var pendingExactStartNonce by remember { mutableIntStateOf(0) }
    var resumeFromLineNonce by remember { mutableIntStateOf(0) }
    var resumeFromLineTarget by remember { mutableIntStateOf(0) }
    var speakTranslatedAudio by remember { mutableStateOf(false) }
    var lastAutoSyncedKey by remember(chapter.id) { mutableStateOf("") }
    var playbackToken by remember { mutableIntStateOf(0) }
    var conceptStageLabel by remember { mutableStateOf("") }
    var lineStageLabel by remember { mutableStateOf("") }
    var pendingVoiceConceptIndex by remember { mutableIntStateOf(0) }
    var crossQuestionInput by remember { mutableStateOf("") }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var toolkitTabToOpen by remember { mutableStateOf<ToolkitTab?>(null) }

    // Manual PDF passage / paragraph / page-range selection state
    var showPassageStudySheet by remember { mutableStateOf(false) }
    var passageMode by remember { mutableStateOf(PassageSelectionMode.LINES) }
    var selStartLine by remember(chapter.id, currentPageIndex) { mutableIntStateOf(0) }
    var selEndLine by remember(chapter.id, currentPageIndex) { mutableIntStateOf(0) }
    var isRangePickMode by remember { mutableStateOf(false) }
    var rangePickStart by remember { mutableStateOf<Int?>(null) }
    var selFromPage by remember(chapter.id) { mutableIntStateOf(initialPageIndex + 1) }
    var selToPage by remember(chapter.id) { mutableIntStateOf(initialPageIndex + 1) }
    var rangeExtractedText by remember(chapter.id) { mutableStateOf("") }
    var rangeExtractedScope by remember(chapter.id) { mutableStateOf("") }
    var isExtractingRange by remember { mutableStateOf(false) }
    var extractProgressText by remember { mutableStateOf("") }

    val passageExplainState: PassageExplainUiState = if (readerVm != null) {
        readerVm.passageExplainState.collectAsStateWithLifecycle().value
    } else {
        PassageExplainUiState.Idle
    }
    val passageChatMessages = if (readerVm != null) {
        readerVm.passageChatMessages.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val passageChatBusy = if (readerVm != null) {
        readerVm.passageChatBusy.collectAsStateWithLifecycle().value
    } else {
        false
    }

    fun stopPlayback() {
        playbackToken++
        autoPlayActive = false
        autoReadAfterPageLoad = false
        autoStartExactReadAfterLoad = false
        conceptStageLabel = ""
        lineStageLabel = ""
        voiceEngine.stop()
    }

    fun pauseAndAskOnLine(lineIdx: Int, totalLines: Int, requestFocus: Boolean = true, statusNote: String? = null) {
        if (totalLines <= 0) return
        val safeIdx = lineIdx.coerceIn(0, totalLines - 1)
        stopPlayback()
        activeLineIndex = safeIdx
        pinnedDoubtLineIndex = safeIdx
        lineStageLabel = statusNote ?: "Paused on Line ${safeIdx + 1} — ask your doubt below"
        if (requestFocus) {
            scope.launch(Dispatchers.Main) {
                runCatching { questionFocusRequester.requestFocus() }
            }
        }
    }

    BackHandler {
        stopPlayback()
        onBack()
    }

    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.release() }
    }

    LaunchedEffect(voiceLanguage) {
        voiceEngine.setVoiceLanguage(voiceLanguage)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: Exception) { }
            currentPageIndex = 0
            onAttachPdf(chapter.id, uri.toString())
        }
    }

    val readyLines = (linesState as? ReaderLinesUiState.Ready)?.lines.orEmpty()
    val conceptSegments = (pageAnalysisState as? PageAnalysisUiState.Ready)?.analysis?.segments.orEmpty()
    val isConceptModeActive = readerStudyMode == ReaderStudyMode.CONCEPT_BLOCKS && conceptSegments.isNotEmpty()

    // By default ALWAYS read the exact words printed on the open book page;
    // only speak AI-translated text when the student explicitly turns on "Audio: Translated".
    fun textForRawRead(idx: Int, lines: List<String>): String =
        if (speakTranslatedAudio && idx in translatedLines.indices && translatedLines[idx].isNotBlank()) {
            translatedLines[idx]
        } else {
            lines[idx]
        }

    fun detectLineVoiceLanguage(line: String): ReaderVoiceLanguage {
        val hasDevanagari = line.any { it in '\u0900'..'\u097F' }
        return if (hasDevanagari) ReaderVoiceLanguage.HINDI else ReaderVoiceLanguage.ENGLISH
    }

    fun playRawReadFrom(idx: Int, lines: List<String>) {
        if (idx !in lines.indices) {
            if (professorSettings.autoAdvancePages && totalPages > 1 && currentPageIndex < totalPages - 1) {
                autoReadAfterPageLoad = true
                autoPlayActive = true
                currentPageIndex += 1
            } else {
                autoPlayActive = false
                autoReadAfterPageLoad = false
                lineStageLabel = ""
            }
            return
        }
        val token = ++playbackToken
        activeLineIndex = idx
        val useTranslated = speakTranslatedAudio && idx in translatedLines.indices && translatedLines[idx].isNotBlank()
        val spokenText = textForRawRead(idx, lines)
        val spokenLang = if (useTranslated) voiceLanguage else detectLineVoiceLanguage(spokenText)
        lineStageLabel = if (useTranslated) {
            "Reading translated line ${idx + 1} (${voiceLanguage.shortLabel})..."
        } else {
            "Reading exact book line ${idx + 1}..."
        }
        voiceEngine.speakLine(idx, spokenText, spokenLang) { completedIdx ->
            scope.launch(Dispatchers.Main) {
                if (token != playbackToken || !autoPlayActive) return@launch
                if (professorSettings.pauseAfterEachLine) {
                    autoPlayActive = false
                    pinnedDoubtLineIndex = completedIdx
                    lineStageLabel = "Paused on Line ${completedIdx + 1} — ask doubt or tap Continue"
                } else if (completedIdx + 1 < lines.size) {
                    playRawReadFrom(completedIdx + 1, lines)
                } else if (professorSettings.autoAdvancePages && totalPages > 1 && currentPageIndex < totalPages - 1) {
                    autoReadAfterPageLoad = true
                    onShowMessage("Continuing to Page ${currentPageIndex + 2}...")
                    currentPageIndex += 1
                } else {
                    autoPlayActive = false
                    autoReadAfterPageLoad = false
                    lineStageLabel = ""
                }
            }
        }
    }

    fun handleVoiceOrTextInput(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isBlank()) return
        crossQuestionInput = ""
        when (val cmd = parseReaderVoiceCommand(cleaned)) {
            ReaderVoiceCommand.ReadBookOnly -> {
                stopPlayback()
                speakTranslatedAudio = false
                onSelectStudyMode(ReaderStudyMode.RAW_READ)
                onSaveProfessorSettings(professorSettings.copy(voiceReadOnly = true))
                onShowMessage("Read Book Only ON — reading exact book text continuously")
                if (readyLines.isNotEmpty()) {
                    autoPlayActive = true
                    playRawReadFrom(activeLineIndex.coerceIn(0, readyLines.lastIndex), readyLines)
                }
            }
            ReaderVoiceCommand.ReadExactPage -> {
                stopPlayback()
                speakTranslatedAudio = false
                onSelectStudyMode(ReaderStudyMode.LINE_BY_LINE)
                onSaveProfessorSettings(professorSettings.copy(voiceReadOnly = false, readLineFirst = true))
                onShowMessage("Reading exact book page line-by-line + explaining each meaning")
                if (readyLines.isNotEmpty()) {
                    pendingExactStartNonce++
                } else if (renderedBitmap != null) {
                    autoStartExactReadAfterLoad = true
                    onExtractPdfPage(renderedBitmap!!, chapter.title, currentPageIndex + 1)
                }
            }
            ReaderVoiceCommand.ExplainCurrent -> {
                stopPlayback()
                onSelectStudyMode(
                    if (readerStudyMode == ReaderStudyMode.CONCEPT_BLOCKS && conceptSegments.isNotEmpty()) {
                        ReaderStudyMode.CONCEPT_BLOCKS
                    } else {
                        ReaderStudyMode.LINE_BY_LINE
                    }
                )
                onSaveProfessorSettings(professorSettings.copy(voiceReadOnly = false))
                val reqToken = playbackToken
                val safeIdx = activeLineIndex.coerceIn(0, (readyLines.size - 1).coerceAtLeast(0))
                lineStageLabel = "Explaining exact meaning of line ${safeIdx + 1}..."
                onExplainLine(safeIdx, "", false) { reply, resolvedLang ->
                    if (reqToken == playbackToken) {
                        voiceEngine.speakExplanation(reply, resolvedLang) {
                            scope.launch(Dispatchers.Main) {
                                if (reqToken == playbackToken) lineStageLabel = ""
                            }
                        }
                    }
                }
            }
            ReaderVoiceCommand.NextPage -> {
                if (currentPageIndex < totalPages - 1) {
                    stopPlayback()
                    currentPageIndex += 1
                } else {
                    onShowMessage("Already on the last page.")
                }
            }
            ReaderVoiceCommand.PreviousPage -> {
                if (currentPageIndex > 0) {
                    stopPlayback()
                    currentPageIndex -= 1
                } else {
                    onShowMessage("Already on the first page.")
                }
            }
            ReaderVoiceCommand.PauseHere -> {
                val safeIdx = activeLineIndex.coerceIn(0, (readyLines.size - 1).coerceAtLeast(0))
                if (readyLines.isNotEmpty()) {
                    pauseAndAskOnLine(safeIdx, readyLines.size, requestFocus = true)
                    onShowMessage("Stopped on Line ${safeIdx + 1}. Ask your doubt anytime!")
                } else {
                    stopPlayback()
                }
            }
            is ReaderVoiceCommand.StopAtLine -> {
                if (readyLines.isNotEmpty()) {
                    val targetIdx = (cmd.lineNumber - 1).coerceIn(0, readyLines.lastIndex)
                    pauseAndAskOnLine(targetIdx, readyLines.size, requestFocus = true)
                    onShowMessage("Stopped on Line ${targetIdx + 1}. Ask your doubt below!")
                } else {
                    onShowMessage("Please load the PDF page lines first.")
                }
            }
            ReaderVoiceCommand.ResumeReading -> {
                if (readyLines.isNotEmpty()) {
                    val baseIdx = pinnedDoubtLineIndex ?: activeLineIndex
                    val nextIdx = (baseIdx + 1).coerceAtMost(readyLines.lastIndex)
                    pinnedDoubtLineIndex = null
                    resumeFromLineTarget = nextIdx
                    resumeFromLineNonce++
                }
            }
            is ReaderVoiceCommand.CrossQuestion -> {
                stopPlayback()
                val targetLineIdx = (pinnedDoubtLineIndex ?: activeLineIndex)
                    .coerceIn(0, (readyLines.size - 1).coerceAtLeast(0))
                activeLineIndex = targetLineIdx
                pinnedDoubtLineIndex = targetLineIdx
                lineStageLabel = "Answering your doubt on Line ${targetLineIdx + 1}..."
                val reqToken = playbackToken
                onExplainLine(targetLineIdx, cmd.question, false) { reply, resolvedLang ->
                    if (reqToken == playbackToken) {
                        voiceEngine.speakExplanation(reply, resolvedLang) {
                            scope.launch(Dispatchers.Main) {
                                if (reqToken == playbackToken) {
                                    lineStageLabel = "Paused on Line ${targetLineIdx + 1} — ask follow-up or Continue"
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                handleVoiceOrTextInput(spoken)
            }
        }
    }

    val postQuestionVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                stopPlayback()
                val reqToken = playbackToken
                onSubmitPostQuestion(pendingVoiceConceptIndex, spoken) { feedbackSpoken, resolvedLang ->
                    if (reqToken == playbackToken) {
                        voiceEngine.speakExplanation(feedbackSpoken, resolvedLang)
                    }
                }
            }
        }
    }

    val passageVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty().trim()
            if (spoken.isNotBlank() && readerVm != null) {
                val activeReadyLines = (linesState as? ReaderLinesUiState.Ready)?.lines.orEmpty()
                val textToUse = when (passageMode) {
                    PassageSelectionMode.PAGE_RANGE -> rangeExtractedText
                    PassageSelectionMode.FULL_PAGE -> activeReadyLines.joinToString("\n")
                    PassageSelectionMode.LINES -> {
                        if (activeReadyLines.isEmpty()) ""
                        else activeReadyLines.subList(
                            selStartLine.coerceIn(0, activeReadyLines.lastIndex),
                            selEndLine.coerceIn(selStartLine.coerceIn(0, activeReadyLines.lastIndex), activeReadyLines.lastIndex) + 1,
                        ).joinToString("\n")
                    }
                }
                val scopeToUse = when (passageMode) {
                    PassageSelectionMode.PAGE_RANGE -> rangeExtractedScope.ifBlank { "Pages $selFromPage–$selToPage" }
                    PassageSelectionMode.FULL_PAGE -> "Full Page ${currentPageIndex + 1}"
                    PassageSelectionMode.LINES -> "Lines ${selStartLine + 1}–${selEndLine + 1} (Page ${currentPageIndex + 1})"
                }
                stopPlayback()
                val reqToken = playbackToken
                readerVm.sendPassageChatMessage(scopeToUse, textToUse, spoken) { reply, resolvedLang ->
                    if (reqToken == playbackToken) {
                        voiceEngine.speakExplanation(reply, resolvedLang)
                    }
                }
            }
        }
    }

    // Render current PDF page AND live-sync OCR + AI analysis automatically whenever page changes
    LaunchedEffect(pdfUriString, currentPageIndex) {
        if (!pdfUriString.isNullOrBlank()) {
            isRenderingPage = true
            val res = renderPdfPage(context, pdfUriString.toUri(), currentPageIndex)
            isRenderingPage = false
            if (res != null) {
                renderedBitmap = res.bitmap
                totalPages = res.pageCount
                currentPageIndex = res.pageIndex
                onSaveLastPage(chapter.id, res.pageIndex)
                val syncKey = "${pdfUriString}_${res.pageIndex}"
                if (professorSettings.autoSyncPdfPage && lastAutoSyncedKey != syncKey) {
                    lastAutoSyncedKey = syncKey
                    onExtractPdfPage(res.bitmap, chapter.title, res.pageIndex + 1)
                }
            } else {
                renderedBitmap = null
                autoReadAfterPageLoad = false
                onShowMessage("Could not open PDF page. Please re-attach the NCERT PDF.")
            }
        } else {
            renderedBitmap = null
            totalPages = 0
            lastAutoSyncedKey = ""
        }
    }

    // When continuous full-book audio advances to a new page, start reading once lines finish loading
    LaunchedEffect(linesState, autoReadAfterPageLoad) {
        if (autoReadAfterPageLoad && linesState is ReaderLinesUiState.Ready && linesState.lines.isNotEmpty()) {
            autoReadAfterPageLoad = false
            autoPlayActive = true
            playRawReadFrom(0, linesState.lines)
        }
    }

    // Mark Daily NEET Mission "Read PDF page" complete once a page loads
    LaunchedEffect(linesState) {
        if (linesState is ReaderLinesUiState.Ready && linesState.lines.isNotEmpty()) {
            masteryVm?.markPdfReadMission()
        }
    }

    // Clear stuck stage label & auto-play flag cleanly if an explanation fails
    LaunchedEffect(explainState) {
        if (explainState is LineExplainUiState.Error) {
            autoPlayActive = false
            lineStageLabel = ""
        }
    }

    // Keep the currently spoken exact line card scrolled into view right beneath the pinned book page
    LaunchedEffect(activeLineIndex, readerStudyMode) {
        if (readerStudyMode != ReaderStudyMode.CONCEPT_BLOCKS && readyLines.isNotEmpty()) {
            val targetItemIndex = (activeLineIndex + 1).coerceIn(0, readyLines.size)
            listState.animateScrollToItem(targetItemIndex)
        }
    }


    fun playConceptBlock(segIdx: Int, segments: List<PdfConceptSegment>) {
        val segment = segments.getOrNull(segIdx) ?: run {
            autoPlayActive = false
            conceptStageLabel = ""
            return
        }
        val token = ++playbackToken
        onSelectConcept(segIdx)
        activeLineIndex = segment.startLineIndex.coerceIn(0, (readyLines.size - 1).coerceAtLeast(0))
        val explainLang = ReaderVoiceLanguage.custom(
            segment.detectedLanguageName.ifBlank { voiceLanguage.displayName },
            segment.detectedBcp47Tag.ifBlank { voiceLanguage.bcp47Tag },
        )

        fun speakQuestionOrAdvance() {
            if (token != playbackToken) return
            lastCompletedConceptIndex = segIdx
            if (segment.postQuestion.isNotBlank() && professorSettings.pauseAfterEachLine) {
                // Only pause at checkpoint question when student turned on "Pause after each line"
                autoPlayActive = false
                conceptStageLabel = "Check question — speak or type your answer!"
                voiceEngine.speakExplanation(segment.postQuestion, explainLang)
            } else if (segment.postQuestion.isNotBlank() && autoPlayActive && segIdx + 1 < segments.size) {
                // Continuous mode: speak the checkpoint question briefly, then auto-continue to the next paragraph!
                conceptStageLabel = "Check question — continuing to next paragraph..."
                voiceEngine.speakExplanation(segment.postQuestion, explainLang) {
                    scope.launch(Dispatchers.Main) {
                        if (token != playbackToken) return@launch
                        if (autoPlayActive && segIdx + 1 < segments.size) {
                            playConceptBlock(segIdx + 1, segments)
                        } else {
                            autoPlayActive = false
                            conceptStageLabel = "Page complete"
                        }
                    }
                }
            } else if (autoPlayActive && segIdx + 1 < segments.size) {
                playConceptBlock(segIdx + 1, segments)
            } else {
                autoPlayActive = false
                conceptStageLabel = "Concept complete"
            }
        }

        fun speakExplanationStage() {
            if (token != playbackToken) return
            conceptStageLabel = "Explaining concept & example (${explainLang.displayName})..."
            if (segment.spokenScript.isNotBlank()) {
                voiceEngine.speakExplanation(segment.spokenScript, explainLang) {
                    scope.launch(Dispatchers.Main) { speakQuestionOrAdvance() }
                }
            } else {
                onExplainLine(segment.startLineIndex, "", true) { spokenSummary, resolvedLang ->
                    scope.launch(Dispatchers.Main) {
                        if (token != playbackToken) return@launch
                        voiceEngine.speakExplanation(spokenSummary, resolvedLang) {
                            scope.launch(Dispatchers.Main) { speakQuestionOrAdvance() }
                        }
                    }
                }
            }
        }

        if (professorSettings.readLineFirst) {
            conceptStageLabel = "Reading paragraph ${segment.lineRangeLabel}..."
            val paragraphText = segment.fullParagraphText.ifBlank { segment.title }
            voiceEngine.speakLine(segIdx, paragraphText, detectLineVoiceLanguage(paragraphText)) {
                scope.launch(Dispatchers.Main) { speakExplanationStage() }
            }
        } else {
            speakExplanationStage()
        }
    }

    fun teachOrReadSequential(idx: Int, lines: List<String>, forceReadLineFirst: Boolean = false) {
        if (idx !in lines.indices) {
            autoPlayActive = false
            lineStageLabel = ""
            return
        }
        val token = ++playbackToken
        activeLineIndex = idx
        if (professorModeEnabled || forceReadLineFirst) {
            if (professorSettings.readLineFirst || forceReadLineFirst) {
                // Step 1: Read the EXACT printed book line verbatim immediately while prefetching AI meaning in parallel.
                // Step 2: Speak the exact meaning & concept right after the full printed line finishes — zero dead air!
                var lineFinished = false
                var explanationReady: Pair<String, ReaderVoiceLanguage>? = null
                var explanationStarted = false
                lineStageLabel = "Reading exact book line ${idx + 1}..."

                fun maybeStartExplanation() {
                    val ready = explanationReady ?: return
                    if (token != playbackToken || !lineFinished || explanationStarted) return
                    explanationStarted = true
                    lineStageLabel = "Explaining exact meaning (${ready.second.shortLabel})..."
                    voiceEngine.speakExplanation(ready.first, ready.second) {
                        scope.launch(Dispatchers.Main) {
                            if (token != playbackToken) return@launch
                            lastCompletedLineIndex = idx
                            if (professorSettings.pauseAfterEachLine) {
                                autoPlayActive = false
                                pinnedDoubtLineIndex = idx
                                lineStageLabel = "Paused on Line ${idx + 1} — ask doubt or tap Play for Line ${idx + 2}"
                            } else if (autoPlayActive && idx + 1 < lines.size) {
                                teachOrReadSequential(idx + 1, lines, forceReadLineFirst)
                            } else {
                                autoPlayActive = false
                                lineStageLabel = ""
                            }
                        }
                    }
                }

                voiceEngine.speakLine(idx, lines[idx], detectLineVoiceLanguage(lines[idx])) {
                    scope.launch(Dispatchers.Main) {
                        if (token != playbackToken) return@launch
                        lineFinished = true
                        if (explanationReady == null) {
                            lineStageLabel = "Preparing meaning of line ${idx + 1}..."
                        }
                        maybeStartExplanation()
                    }
                }

                onExplainLine(idx, "", true) { spokenSummary, resolvedLang ->
                    scope.launch(Dispatchers.Main) {
                        if (token != playbackToken) return@launch
                        explanationReady = spokenSummary to resolvedLang
                        maybeStartExplanation()
                    }
                }
            } else {
                lineStageLabel = "Explaining line ${idx + 1}..."
                onExplainLine(idx, "", true) { spokenSummary, resolvedLang ->
                    if (token != playbackToken) return@onExplainLine
                    lineStageLabel = "Explaining exact meaning (${resolvedLang.shortLabel})..."
                    voiceEngine.speakExplanation(spokenSummary, resolvedLang) {
                        scope.launch(Dispatchers.Main) {
                            if (token != playbackToken) return@launch
                            lastCompletedLineIndex = idx
                            if (professorSettings.pauseAfterEachLine) {
                                autoPlayActive = false
                                pinnedDoubtLineIndex = idx
                                lineStageLabel = "Paused on Line ${idx + 1} — ask doubt or tap Play for Line ${idx + 2}"
                            } else if (autoPlayActive && idx + 1 < lines.size) {
                                teachOrReadSequential(idx + 1, lines)
                            } else {
                                autoPlayActive = false
                                lineStageLabel = ""
                            }
                        }
                    }
                }
            }
        } else {
            playRawReadFrom(idx, lines)
        }
    }

    // Auto-start verbatim line-by-line → explain right after clicking "Read Page Line-by-Line + Explain"
    LaunchedEffect(linesState, autoStartExactReadAfterLoad) {
        if (autoStartExactReadAfterLoad && linesState is ReaderLinesUiState.Ready && linesState.lines.isNotEmpty()) {
            autoStartExactReadAfterLoad = false
            autoPlayActive = true
            teachOrReadSequential(0, linesState.lines, forceReadLineFirst = true)
        }
    }

    // Start full-page Exact Line → Meaning playback when invoked by voice command ("pura page padho")
    LaunchedEffect(pendingExactStartNonce) {
        if (pendingExactStartNonce > 0 && readyLines.isNotEmpty()) {
            pinnedDoubtLineIndex = null
            autoPlayActive = true
            teachOrReadSequential(0, readyLines, forceReadLineFirst = true)
        }
    }

    // Resume sequential reading cleanly from the chosen line after a doubt ("aage badho" / "continue")
    LaunchedEffect(resumeFromLineNonce) {
        if (resumeFromLineNonce > 0 && readyLines.isNotEmpty()) {
            val target = resumeFromLineTarget.coerceIn(0, readyLines.lastIndex)
            autoPlayActive = true
            if (readerStudyMode == ReaderStudyMode.RAW_READ) {
                playRawReadFrom(target, readyLines)
            } else {
                teachOrReadSequential(target, readyLines)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Reader Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        stopPlayback()
                        onBack()
                    },
                    modifier = Modifier.testTag("reader_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chapter.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Class ${chapter.classLevel} • Ch ${chapter.chapterNo} • $voiceStatus",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier.testTag("reader_professor_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Customize AI Professor instructions",
                        tint = if (professorSettings.customInstruction.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Surface(
                    onClick = { showLanguageSheet = true },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.testTag("reader_language_picker_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = stringResource(R.string.cd_language_switch),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = voiceLanguage.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Split Body: Open Book Page stays pinned at top (phones) or left pane (tablets)
        // so the student always sees the real book page with live active-line highlight!
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val isWideScreen = maxWidth >= 700.dp

            val bookViewerContent: @Composable (Boolean, Modifier) -> Unit = { fillHeight, mod ->
                PinnedPdfBookViewer(
                    renderedBitmap = renderedBitmap,
                    isRenderingPage = isRenderingPage,
                    currentPageIndex = currentPageIndex,
                    totalPages = totalPages,
                    activeLineIndex = activeLineIndex,
                    lineBoxes = ocrLineBoxes,
                    isSpeaking = isSpeaking,
                    voiceLanguage = voiceLanguage,
                    isLoadingLines = linesState is ReaderLinesUiState.Loading,
                    fillHeightMode = fillHeight,
                    isPausedForDoubt = pinnedDoubtLineIndex != null && !isSpeaking,
                    selectedRange = if ((showPassageStudySheet || isRangePickMode) && readyLines.isNotEmpty() && passageMode != PassageSelectionMode.PAGE_RANGE) {
                        if (passageMode == PassageSelectionMode.FULL_PAGE) {
                            0..readyLines.lastIndex
                        } else {
                            val s = selStartLine.coerceIn(0, readyLines.lastIndex)
                            val e = selEndLine.coerceIn(s, readyLines.lastIndex)
                            s..e
                        }
                    } else null,
                    isRangePickMode = isRangePickMode,
                    rangePickStart = rangePickStart,
                    onOpenSelectStudy = {
                        stopPlayback()
                        if (readyLines.isNotEmpty()) {
                            val defaultEnd = (selStartLine + 3).coerceAtMost(readyLines.lastIndex)
                            if (selEndLine == 0 && readyLines.size > 1) selEndLine = defaultEnd
                            selFromPage = currentPageIndex + 1
                            selToPage = currentPageIndex + 1
                            showPassageStudySheet = true
                        } else if (renderedBitmap != null) {
                            onShowMessage("Scanning page lines first so you can select...")
                            onExtractPdfPage(renderedBitmap!!, chapter.title, currentPageIndex + 1)
                            selFromPage = currentPageIndex + 1
                            selToPage = currentPageIndex + 1
                            showPassageStudySheet = true
                        } else {
                            onShowMessage("Attach a PDF or tap Start Guide first.")
                        }
                    },
                    onTapLine = { tappedIdx ->
                        if (readyLines.isNotEmpty()) {
                            if (isRangePickMode) {
                                val start = rangePickStart
                                if (start == null) {
                                    rangePickStart = tappedIdx
                                    selStartLine = tappedIdx
                                    selEndLine = tappedIdx
                                } else {
                                    selStartLine = minOf(start, tappedIdx)
                                    selEndLine = maxOf(start, tappedIdx)
                                    rangePickStart = null
                                    isRangePickMode = false
                                    passageMode = PassageSelectionMode.LINES
                                    showPassageStudySheet = true
                                }
                            } else {
                                pauseAndAskOnLine(tappedIdx, readyLines.size, requestFocus = true)
                                onShowMessage("Stopped on Line ${tappedIdx + 1} — ask your doubt below!")
                            }
                        }
                    },
                    onPreviousPage = {
                        stopPlayback()
                        pinnedDoubtLineIndex = null
                        currentPageIndex = (currentPageIndex - 1).coerceAtLeast(0)
                    },
                    onNextPage = {
                        stopPlayback()
                        currentPageIndex = (currentPageIndex + 1).coerceAtMost((totalPages - 1).coerceAtLeast(0))
                    },
                    onReadThisPage = {
                        stopPlayback()
                        speakTranslatedAudio = false
                        onSelectStudyMode(ReaderStudyMode.LINE_BY_LINE)
                        if (professorSettings.voiceReadOnly || !professorSettings.readLineFirst) {
                            onSaveProfessorSettings(professorSettings.copy(voiceReadOnly = false, readLineFirst = true))
                        }
                        if (readyLines.isNotEmpty()) {
                            autoPlayActive = true
                            teachOrReadSequential(0, readyLines, forceReadLineFirst = true)
                        } else if (renderedBitmap != null) {
                            autoStartExactReadAfterLoad = true
                            onExtractPdfPage(renderedBitmap!!, chapter.title, currentPageIndex + 1)
                        }
                    },
                    onAttachPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                    onStartGuide = {
                        stopPlayback()
                        onLoadGuidedLines(chapter)
                    },
                    modifier = mod,
                )
            }

            val readerLinesList: @Composable (Modifier) -> Unit = { listMod ->
                LazyColumn(
                    state = listState,
                    modifier = listMod,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                // Lines status & list
                when (linesState) {
                    ReaderLinesUiState.Idle -> Unit
                    ReaderLinesUiState.Loading -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Scanning exact words from book page...",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                    is ReaderLinesUiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = linesState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }
                    is ReaderLinesUiState.Ready -> {
                        // 3-Mode Selector (Line-by-Line FIRST / Concepts / Raw Read) & Translate Page Controls
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    item {
                                        FilterChip(
                                            selected = readerStudyMode == ReaderStudyMode.LINE_BY_LINE,
                                            onClick = {
                                                stopPlayback()
                                                onSelectStudyMode(ReaderStudyMode.LINE_BY_LINE)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.Psychology,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            },
                                            label = { Text("Line-by-Line") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                            modifier = Modifier.testTag("mode_ai_professor_chip"),
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = readerStudyMode == ReaderStudyMode.CONCEPT_BLOCKS,
                                            onClick = {
                                                stopPlayback()
                                                onSelectStudyMode(ReaderStudyMode.CONCEPT_BLOCKS)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.ViewAgenda,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            },
                                            label = { Text("Concepts") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                            modifier = Modifier.testTag("mode_concepts_chip"),
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = readerStudyMode == ReaderStudyMode.RAW_READ,
                                            onClick = {
                                                stopPlayback()
                                                onSelectStudyMode(ReaderStudyMode.RAW_READ)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            },
                                            label = { Text("Raw Read") },
                                            modifier = Modifier.testTag("mode_raw_read_chip"),
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = professorSettings.pauseAfterEachLine,
                                            onClick = {
                                                val updated = !professorSettings.pauseAfterEachLine
                                                onSaveProfessorSettings(professorSettings.copy(pauseAfterEachLine = updated))
                                                onShowMessage(
                                                    if (updated) "Pause after each line ON — AI will stop on every line for doubts"
                                                    else "Pause after each line OFF — continuous reading"
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.PauseCircleOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            },
                                            label = { Text(if (professorSettings.pauseAfterEachLine) "Pause/Line ON" else "Pause/Line") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            ),
                                            modifier = Modifier.testTag("toggle_pause_after_line_chip"),
                                        )
                                    }
                                    if (readerStudyMode == ReaderStudyMode.RAW_READ && translatedLines.isNotEmpty()) {
                                        item {
                                            FilterChip(
                                                selected = speakTranslatedAudio,
                                                onClick = {
                                                    stopPlayback()
                                                    speakTranslatedAudio = !speakTranslatedAudio
                                                },
                                                label = {
                                                    Text(
                                                        if (speakTranslatedAudio) "Audio: Translated" else "Audio: Book Text"
                                                    )
                                                },
                                                modifier = Modifier.testTag("raw_audio_source_chip"),
                                            )
                                        }
                                    }
                                }

                                if (masteryVm != null) {
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val tools = listOf(
                                            Triple(ToolkitTab.FLOWCHART, "Flowchart", Icons.Rounded.AccountTree),
                                            Triple(ToolkitTab.PAGE_QUIZ, "Page Quiz", Icons.Rounded.Quiz),
                                            Triple(ToolkitTab.TRAPS, "Traps", Icons.Rounded.WarningAmber),
                                            Triple(ToolkitTab.DEPTH, "Depth", Icons.Rounded.TrendingUp),
                                            Triple(ToolkitTab.FEYNMAN, "Feynman", Icons.Rounded.RecordVoiceOver),
                                            Triple(ToolkitTab.MNEMONICS, "Tricks", Icons.Rounded.Style),
                                            Triple(ToolkitTab.CHEATSHEET, "Cheat Sheet", Icons.Rounded.AutoAwesome),
                                            Triple(ToolkitTab.PODCAST, "Audio Recap", Icons.Rounded.Headphones),
                                        )
                                        itemsIndexed(tools) { _, (tab, label, icon) ->
                                            FilterChip(
                                                selected = toolkitTabToOpen == tab,
                                                onClick = {
                                                    stopPlayback()
                                                    toolkitTabToOpen = tab
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                                label = { Text(label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                ),
                                                modifier = Modifier.testTag("reader_toolkit_${tab.name.lowercase()}_chip"),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = linesState.sourceLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = onTranslatePage,
                                        enabled = !isTranslatingLines,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("translate_page_button"),
                                    ) {
                                        if (isTranslatingLines) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Translating...")
                                        } else {
                                            Icon(
                                                Icons.Rounded.Translate,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Translate → ${voiceLanguage.shortLabel}")
                                        }
                                    }
                                }
                            }
                        }

                        if (readerStudyMode == ReaderStudyMode.CONCEPT_BLOCKS) {
                            when (pageAnalysisState) {
                                PageAnalysisUiState.Idle,
                                PageAnalysisUiState.Analyzing -> {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Analyzing page structure & concepts...",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        text = "Mapping where each paragraph starts, ends, and preparing explanations + check questions.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                is PageAnalysisUiState.Error -> {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = pageAnalysisState.message,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                OutlinedButton(
                                                    onClick = onReanalyzePage,
                                                    modifier = Modifier.height(48.dp),
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Retry")
                                                }
                                            }
                                        }
                                    }
                                }
                                is PageAnalysisUiState.Ready -> {
                                    val analysis = pageAnalysisState.analysis
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "PAGE ${analysis.pageNumber} • ${analysis.segments.size} CONCEPTS MAPPED",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                        if (analysis.pageSummary.isNotBlank()) {
                                                            Text(
                                                                text = analysis.pageSummary,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            stopPlayback()
                                                            onReanalyzePage()
                                                        },
                                                        modifier = Modifier.testTag("reanalyze_page_button"),
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Refresh,
                                                            contentDescription = "Re-analyze page concepts",
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                        )
                                                    }
                                                }

                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    itemsIndexed(analysis.segments) { segIdx, seg ->
                                                        val selected = segIdx == activeConceptIndex
                                                        FilterChip(
                                                            selected = selected,
                                                            onClick = {
                                                                autoPlayActive = true
                                                                playConceptBlock(segIdx, analysis.segments)
                                                            },
                                                            label = {
                                                                Text(
                                                                    text = "${segIdx + 1}. ${seg.title.take(18)} (L${seg.startLineIndex + 1}–${seg.endLineIndex + 1})",
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    itemsIndexed(
                                        items = analysis.segments,
                                        key = { _, seg -> "concept_${analysis.pageNumber}_${seg.index}_${seg.startLineIndex}" },
                                    ) { segIdx, seg ->
                                        val isActiveSeg = segIdx == activeConceptIndex
                                        val explainLang = ReaderVoiceLanguage.custom(
                                            seg.detectedLanguageName.ifBlank { voiceLanguage.displayName },
                                            seg.detectedBcp47Tag.ifBlank { voiceLanguage.bcp47Tag },
                                        )
                                        ConceptBlockCard(
                                            segment = seg,
                                            isActive = isActiveSeg,
                                            isSpeaking = isSpeaking,
                                            stageLabel = if (isActiveSeg) conceptStageLabel else "",
                                            translatedLines = translatedLines,
                                            hasNextConcept = segIdx + 1 < analysis.segments.size,
                                            postQuestionState = postQuestionState,
                                            onSelectAndPlay = {
                                                autoPlayActive = true
                                                playConceptBlock(segIdx, analysis.segments)
                                            },
                                            onReplayExplanation = {
                                                stopPlayback()
                                                onSelectConcept(segIdx)
                                                activeLineIndex = seg.startLineIndex.coerceIn(0, (readyLines.size - 1).coerceAtLeast(0))
                                                conceptStageLabel = "Explaining concept (${explainLang.displayName})..."
                                                voiceEngine.speakExplanation(seg.spokenScript, explainLang) {
                                                    scope.launch(Dispatchers.Main) {
                                                        conceptStageLabel = if (seg.postQuestion.isNotBlank()) {
                                                            "Check question — speak or type your answer!"
                                                        } else {
                                                            ""
                                                        }
                                                    }
                                                }
                                            },
                                            onBookmark = { onBookmarkConcept(seg) },
                                            onSubmitAnswer = { answer ->
                                                stopPlayback()
                                                val reqToken = playbackToken
                                                onSubmitPostQuestion(segIdx, answer) { spokenFeedback, resolvedLang ->
                                                    if (reqToken == playbackToken) {
                                                        voiceEngine.speakExplanation(spokenFeedback, resolvedLang)
                                                    }
                                                }
                                            },
                                            onStartVoiceAnswer = {
                                                pendingVoiceConceptIndex = segIdx
                                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguage.bcp47Tag)
                                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your answer to the check question...")
                                                }
                                                try {
                                                    postQuestionVoiceLauncher.launch(intent)
                                                } catch (_: ActivityNotFoundException) {
                                                    onShowMessage("Voice input not available on this device. Please type your answer.")
                                                }
                                            },
                                            onRevealAnswer = { onRevealPostQuestion(segIdx) },
                                            onReplayFeedback = { feedbackSpoken, langName, bcpTag ->
                                                stopPlayback()
                                                voiceEngine.speakExplanation(
                                                    feedbackSpoken,
                                                    ReaderVoiceLanguage.custom(langName, bcpTag),
                                                )
                                            },
                                            onNextConcept = {
                                                if (segIdx + 1 < analysis.segments.size) {
                                                    autoPlayActive = true
                                                    playConceptBlock(segIdx + 1, analysis.segments)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (readerStudyMode != ReaderStudyMode.CONCEPT_BLOCKS || pageAnalysisState is PageAnalysisUiState.Error) {
                            itemsIndexed(linesState.lines) { idx, line ->
                                val isActive = idx == activeLineIndex
                                val isPinnedDoubt = idx == pinnedDoubtLineIndex
                                val isCached = idx in cachedExplainIndices
                                val translated = translatedLines.getOrNull(idx).orEmpty()
                                Surface(
                                    onClick = {
                                        if (isActive && (isSpeaking || autoPlayActive)) {
                                            // Tapping the currently speaking line immediately STOPS on it for doubt!
                                            pauseAndAskOnLine(idx, linesState.lines.size, requestFocus = true)
                                            onShowMessage("Paused on Line ${idx + 1} — ask your doubt below!")
                                        } else {
                                            pinnedDoubtLineIndex = null
                                            activeLineIndex = idx
                                            autoPlayActive = true
                                            teachOrReadSequential(idx, linesState.lines)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        isPinnedDoubt -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                                        isActive -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    border = BorderStroke(
                                        width = if (isActive || isPinnedDoubt) 1.5.dp else 1.dp,
                                        color = when {
                                            isPinnedDoubt -> MaterialTheme.colorScheme.tertiary
                                            isActive -> MaterialTheme.colorScheme.secondary
                                            else -> MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reader_line_$idx"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.Top) {
                                            Text(
                                                text = "${idx + 1}.",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = when {
                                                    isPinnedDoubt -> MaterialTheme.colorScheme.tertiary
                                                    isActive -> MaterialTheme.colorScheme.secondary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.width(24.dp),
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = line,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isActive || isPinnedDoubt) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                if (translated.isNotBlank() && translated != line) {
                                                    Text(
                                                        text = translated,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                            }
                                            if (isActive && isSpeaking) {
                                                IconButton(
                                                    onClick = {
                                                        pauseAndAskOnLine(idx, linesState.lines.size, requestFocus = true)
                                                        onShowMessage("Paused on Line ${idx + 1} — ask your doubt below!")
                                                    },
                                                    modifier = Modifier.testTag("stop_and_ask_line_$idx"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PauseCircleOutline,
                                                        contentDescription = "Stop on line ${idx + 1} and ask doubt",
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                    )
                                                }
                                            } else if (!isActive) {
                                                IconButton(
                                                    onClick = {
                                                        pauseAndAskOnLine(idx, linesState.lines.size, requestFocus = true)
                                                        onShowMessage("Stopped on Line ${idx + 1} — ask your doubt below!")
                                                    },
                                                    modifier = Modifier.testTag("stop_and_ask_line_$idx"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                                        contentDescription = "Stop on line ${idx + 1} and ask doubt",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            } else if (isCached) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Psychology,
                                                    contentDescription = "Explanation cached",
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(18.dp).padding(start = 4.dp),
                                                )
                                            }
                                        }

                                        if (isActive || isPinnedDoubt) {
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                item {
                                                    OutlinedButton(
                                                        onClick = {
                                                            pauseAndAskOnLine(idx, linesState.lines.size, requestFocus = true)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                                        modifier = Modifier
                                                            .height(48.dp)
                                                            .testTag("active_ask_doubt_line_$idx"),
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isSpeaking || autoPlayActive) Icons.Rounded.PauseCircleOutline else Icons.AutoMirrored.Rounded.HelpOutline,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            if (isSpeaking || autoPlayActive) "Pause & Ask"
                                                            else "Ask Line ${idx + 1}"
                                                        )
                                                    }
                                                }
                                                item {
                                                    OutlinedButton(
                                                        onClick = {
                                                            stopPlayback()
                                                            pinnedDoubtLineIndex = idx
                                                            val reqToken = playbackToken
                                                            onExplainLine(idx, "", true) { spoken, resolvedLang ->
                                                                if (reqToken == playbackToken) {
                                                                    voiceEngine.speakExplanation(spoken, resolvedLang)
                                                                }
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                                        modifier = Modifier.height(48.dp),
                                                    ) {
                                                        Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            if (isCached) "Replay (${voiceLanguage.shortLabel})"
                                                            else "Explain (${voiceLanguage.shortLabel})"
                                                        )
                                                    }
                                                }
                                                if (isPinnedDoubt && idx + 1 < linesState.lines.size) {
                                                    item {
                                                        Button(
                                                            onClick = {
                                                                pinnedDoubtLineIndex = null
                                                                autoPlayActive = true
                                                                teachOrReadSequential(idx + 1, linesState.lines)
                                                            },
                                                            shape = RoundedCornerShape(10.dp),
                                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                                            modifier = Modifier
                                                                .height(48.dp)
                                                                .testTag("resume_after_doubt_line_$idx"),
                                                        ) {
                                                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Line ${idx + 2}")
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
                }

                // Inline Deep Explanation / Cross-Question Answer Card
                item {
                    androidx.compose.animation.AnimatedVisibility(visible = explainState !is LineExplainUiState.Idle) {
                        when (explainState) {
                            LineExplainUiState.Idle -> Unit
                            is LineExplainUiState.Loading -> {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Prof. NEET is translating & preparing Line ${explainState.lineIndex + 1} in ${voiceLanguage.displayName}...",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                            is LineExplainUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = explainState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                            is LineExplainUiState.Ready -> {
                                val r = explainState.result
                                val replyLang = ReaderVoiceLanguage.custom(
                                    r.detectedLanguageName,
                                    r.detectedBcp47Tag,
                                )
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "PROF. NEET • LINE ${explainState.lineIndex + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "Language: ${r.detectedLanguageName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            IconButton(
                                                onClick = { voiceEngine.speakExplanation(r.spokenSummary, replyLang) }
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                                    contentDescription = "Replay spoken explanation",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                )
                                            }
                                            IconButton(onClick = onBookmarkExplanation) {
                                                Icon(
                                                    imageVector = if (explainState.saved) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                                    contentDescription = stringResource(R.string.cd_bookmark),
                                                    tint = MaterialTheme.colorScheme.tertiary,
                                                )
                                            }
                                        }
                                        if (explainState.question.isNotBlank()) {
                                            ExplainSection(
                                                title = "Your Cross-Question",
                                                body = explainState.question,
                                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        if (r.directAnswer.isNotBlank()) {
                                            ExplainSection(
                                                title = "Direct Answer",
                                                body = r.directAnswer,
                                                container = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                icon = Icons.Rounded.RecordVoiceOver,
                                            )
                                        }
                                        if (r.translatedLine.isNotBlank() && r.translatedLine != explainState.lineText) {
                                            ExplainSection(
                                                title = "Line Translation (${r.detectedLanguageName})",
                                                body = r.translatedLine,
                                                container = MaterialTheme.colorScheme.surfaceContainerLow,
                                                contentColor = MaterialTheme.colorScheme.primary,
                                                icon = Icons.Rounded.Translate,
                                            )
                                        }
                                        ExplainSection("Meaning / Arth", r.meaningArth, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                                        ExplainSection("Simple Example", r.example, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
                                        ExplainSection("Deep Paragraph Concept", r.deepConcept, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), MaterialTheme.colorScheme.onPrimaryContainer)
                                        ExplainSection("Examiner Trap", r.trapNote, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Rounded.WarningAmber)
                                        ExplainSection("10-Sec Shortcut", r.shortcut, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.Bolt)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    pauseAndAskOnLine(
                                                        explainState.lineIndex,
                                                        readyLines.size,
                                                        requestFocus = true,
                                                        statusNote = "Ask follow-up doubt on Line ${explainState.lineIndex + 1}",
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("explain_ask_followup_button"),
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Ask Line ${explainState.lineIndex + 1}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (explainState.lineIndex + 1 < readyLines.size) {
                                                Button(
                                                    onClick = {
                                                        pinnedDoubtLineIndex = null
                                                        autoPlayActive = true
                                                        teachOrReadSequential(explainState.lineIndex + 1, readyLines, forceReadLineFirst = true)
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                                    modifier = Modifier
                                                        .weight(1.25f)
                                                        .height(48.dp)
                                                        .testTag("explain_next_line_button"),
                                                ) {
                                                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Next Line (${explainState.lineIndex + 2})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(10.dp)) }
                }
            }

            if (isWideScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    bookViewerContent(
                        true,
                        Modifier.weight(0.46f).fillMaxHeight(),
                    )
                    readerLinesList(
                        Modifier.weight(0.54f).fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        bookViewerContent(false, Modifier.fillMaxWidth())
                    }
                    readerLinesList(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 760.dp),
                    )
                }
            }
        }

        // Bottom Audio Player + Cross-Question Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (readyLines.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Surface(
                            onClick = { voiceEngine.cycleSpeed() },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = "Speech speed", modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${speechRate}x", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (isConceptModeActive) {
                                    val prev = (activeConceptIndex - 1).coerceAtLeast(0)
                                    lastCompletedConceptIndex = null
                                    autoPlayActive = true
                                    playConceptBlock(prev, conceptSegments)
                                } else {
                                    val prev = (activeLineIndex - 1).coerceAtLeast(0)
                                    lastCompletedLineIndex = null
                                    autoPlayActive = true
                                    teachOrReadSequential(prev, readyLines)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_voice_prev))
                        }
                        FilledIconButton(
                            onClick = {
                                if (isSpeaking || autoPlayActive || explainState is LineExplainUiState.Loading) {
                                    if (isConceptModeActive) {
                                        stopPlayback()
                                    } else {
                                        pauseAndAskOnLine(activeLineIndex, readyLines.size, requestFocus = false)
                                    }
                                } else if (isConceptModeActive) {
                                    val cur = activeConceptIndex.coerceIn(0, conceptSegments.lastIndex)
                                    // If current paragraph already finished reading/explaining, advance automatically instead of repeating!
                                    val target = if (lastCompletedConceptIndex == cur && cur + 1 < conceptSegments.size) {
                                        cur + 1
                                    } else {
                                        cur
                                    }
                                    lastCompletedConceptIndex = null
                                    autoPlayActive = true
                                    playConceptBlock(target, conceptSegments)
                                } else {
                                    val cur = activeLineIndex.coerceIn(0, readyLines.lastIndex)
                                    // If current line already finished (e.g. paused after line), Play continues to NEXT line instead of repeating!
                                    val target = if (lastCompletedLineIndex == cur && cur + 1 < readyLines.size) {
                                        cur + 1
                                    } else {
                                        cur
                                    }
                                    lastCompletedLineIndex = null
                                    pinnedDoubtLineIndex = null
                                    autoPlayActive = true
                                    teachOrReadSequential(target, readyLines)
                                }
                            },
                            modifier = Modifier.testTag("reader_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isSpeaking || autoPlayActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isSpeaking || autoPlayActive) {
                                    stringResource(R.string.cd_voice_pause)
                                } else {
                                    stringResource(R.string.cd_voice_play)
                                },
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isConceptModeActive) {
                                    val next = (activeConceptIndex + 1).coerceAtMost(conceptSegments.lastIndex)
                                    lastCompletedConceptIndex = null
                                    autoPlayActive = true
                                    playConceptBlock(next, conceptSegments)
                                } else {
                                    val next = (activeLineIndex + 1).coerceAtMost(readyLines.lastIndex)
                                    lastCompletedLineIndex = null
                                    pinnedDoubtLineIndex = null
                                    autoPlayActive = true
                                    teachOrReadSequential(next, readyLines)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_voice_next))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isConceptModeActive) {
                                "C${activeConceptIndex + 1}/${conceptSegments.size}"
                            } else {
                                "${activeLineIndex + 1}/${readyLines.size}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Text(
                        text = when {
                            lineStageLabel.isNotBlank() -> lineStageLabel
                            isConceptModeActive && conceptStageLabel.isNotBlank() -> conceptStageLabel
                            isConceptModeActive -> {
                                val seg = conceptSegments.getOrNull(activeConceptIndex)
                                val range = seg?.lineRangeLabel ?: "Concepts"
                                val lockTag = if (professorSettings.lockLanguage) " 🔒" else ""
                                "Concept ${activeConceptIndex + 1} ($range) • ${voiceLanguage.shortLabel}$lockTag • Say 'ruko' to pause"
                            }
                            professorModeEnabled -> {
                                val flow = if (professorSettings.readLineFirst) "Exact Line → Meaning" else "Meaning only"
                                val pauseTag = if (professorSettings.pauseAfterEachLine) " • Auto-Pause" else ""
                                val lockTag = if (professorSettings.lockLanguage) " 🔒" else ""
                                "$flow$pauseTag • ${voiceLanguage.shortLabel}$lockTag • Tap any line to pause"
                            }
                            else -> {
                                val src = if (speakTranslatedAudio && translatedLines.isNotEmpty()) "Translated" else "Exact Book"
                                "$src Audio • Say 'ruko' or 'line 5' to pause & ask"
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )

                    // Pinned Line Doubt Context Banner + Quick Doubt Chips
                    val doubtIdx = pinnedDoubtLineIndex
                    if (doubtIdx != null && doubtIdx in readyLines.indices) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pinned_doubt_line_banner"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "STOPPED ON LINE ${doubtIdx + 1} • ASK DOUBT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                        Text(
                                            text = readyLines[doubtIdx],
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (doubtIdx + 1 < readyLines.size) {
                                        OutlinedButton(
                                            onClick = {
                                                pinnedDoubtLineIndex = null
                                                autoPlayActive = true
                                                teachOrReadSequential(doubtIdx + 1, readyLines)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("banner_continue_next_line_button"),
                                        ) {
                                            Text("Next →", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            pinnedDoubtLineIndex = null
                                            lineStageLabel = ""
                                        },
                                        modifier = Modifier.testTag("clear_pinned_doubt_line_button"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Clear paused line",
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val quickPrompts = listOf(
                                        "Simple meaning" to "Is line ka sabse aasan matlab detail mein samjhao",
                                        "Why?" to "Is line mein jo baat kahi gayi hai woh kyu hoti hai? Step-by-step samjhao",
                                        "Real example" to "Is line ko ek daily-life ya clinical example se samjhao",
                                        "NEET trap" to "Is line se NEET mein kaunsa tricky MCQ ya Assertion-Reason trap ban sakta hai?",
                                    )
                                    itemsIndexed(quickPrompts) { _, (label, prompt) ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { handleVoiceOrTextInput(prompt) },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("quick_line_doubt_${label.lowercase().replace(" ", "_").replace("?", "")}"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Cross-Question Input + Multilingual Voice Mic + Voice Mode Commands
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguage.bcp47Tag)
                                    putExtra(
                                        RecognizerIntent.EXTRA_PROMPT,
                                        when {
                                            doubtIdx != null -> "Line ${doubtIdx + 1} par apna doubt poochhein..."
                                            voiceLanguage.id == ReaderVoiceLanguage.HINDI.id -> "डाउट पूछें या कहें 'रुको' / 'लाइन 5' / 'समझाओ'..."
                                            else -> "Ask a doubt, or say 'ruko' / 'line 5' / 'explain karo'..."
                                        }
                                    )
                                }
                                try {
                                    voiceInputLauncher.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    onShowMessage("Voice input not available on this device. Please type your question.")
                                }
                            },
                            modifier = Modifier.testTag("cross_question_mic_button"),
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = stringResource(R.string.cd_voice_mic), tint = MaterialTheme.colorScheme.secondary)
                        }
                        OutlinedTextField(
                            value = crossQuestionInput,
                            onValueChange = { crossQuestionInput = it },
                            placeholder = {
                                Text(
                                    text = when {
                                        doubtIdx != null -> "Ask doubt on Line ${doubtIdx + 1}..."
                                        voiceLanguage.id == ReaderVoiceLanguage.HINDI.id -> "डाउट पूछें या 'रुको' / 'लाइन 5' बोलें..."
                                        else -> "Ask doubt, 'ruko', or 'line 5 par ruko'..."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(questionFocusRequester)
                                .testTag("cross_question_input"),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        FilledIconButton(
                            onClick = { handleVoiceOrTextInput(crossQuestionInput) },
                            enabled = crossQuestionInput.isNotBlank() && explainState !is LineExplainUiState.Loading,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send voice command or question")
                        }
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        ReaderLanguagePickerSheet(
            activeLanguage = voiceLanguage,
            onSelectLanguage = { selected ->
                stopPlayback()
                onSelectVoiceLanguage(selected)
            },
            onDismiss = { showLanguageSheet = false },
        )
    }

    if (showSettingsSheet) {
        ProfessorSettingsSheet(
            currentSettings = professorSettings,
            onSave = { updated ->
                stopPlayback()
                onSaveProfessorSettings(updated)
            },
            onDismiss = { showSettingsSheet = false },
        )
    }

    val openTab = toolkitTabToOpen
    if (openTab != null && masteryVm != null) {
        RevisionToolkitSheet(
            topicTitle = "${chapter.title} (Page ${currentPageIndex + 1})",
            subject = chapter.subject,
            pageLines = readyLines,
            activeLineText = readyLines.getOrNull(activeLineIndex).orEmpty(),
            activeLanguage = activeLanguage,
            initialTab = openTab,
            masteryVm = masteryVm,
            onJumpToLine = { idx ->
                activeLineIndex = idx.coerceIn(0, (readyLines.size - 1).coerceAtLeast(0))
            },
            onSaveToNotebook = onSaveBookmark,
            onShowMessage = onShowMessage,
            onDismiss = { toolkitTabToOpen = null },
        )
    }

    if (showPassageStudySheet && readerVm != null) {
        val safeStart = if (readyLines.isEmpty()) 0 else selStartLine.coerceIn(0, readyLines.lastIndex)
        val safeEnd = if (readyLines.isEmpty()) 0 else selEndLine.coerceIn(safeStart, readyLines.lastIndex)
        val computedScope = when (passageMode) {
            PassageSelectionMode.PAGE_RANGE -> rangeExtractedScope.ifBlank { "Pages $selFromPage–$selToPage" }
            PassageSelectionMode.FULL_PAGE -> "Full Page ${currentPageIndex + 1}"
            PassageSelectionMode.LINES -> if (readyLines.isEmpty()) "No lines loaded" else "Lines ${safeStart + 1}–${safeEnd + 1} (Page ${currentPageIndex + 1})"
        }
        val computedText = when (passageMode) {
            PassageSelectionMode.PAGE_RANGE -> rangeExtractedText
            PassageSelectionMode.FULL_PAGE -> readyLines.joinToString("\n")
            PassageSelectionMode.LINES -> if (readyLines.isEmpty()) "" else readyLines.subList(safeStart, safeEnd + 1).joinToString("\n")
        }

        PassageStudySheet(
            mode = passageMode,
            onSelectMode = { nextMode ->
                passageMode = nextMode
                if (nextMode == PassageSelectionMode.FULL_PAGE && readyLines.isNotEmpty()) {
                    selStartLine = 0
                    selEndLine = readyLines.lastIndex
                }
            },
            hasAttachedPdf = !pdfUriString.isNullOrBlank(),
            totalLinesOnPage = readyLines.size,
            startLineIndex = safeStart,
            endLineIndex = safeEnd,
            onChangeLineRange = { s, e ->
                selStartLine = s
                selEndLine = e
            },
            onStartVisualPickOnPdf = {
                showPassageStudySheet = false
                isRangePickMode = true
                rangePickStart = null
                onShowMessage("Tap START line, then END line on the PDF page!")
            },
            currentPageNumber = currentPageIndex + 1,
            totalPages = totalPages.coerceAtLeast(1),
            fromPageNumber = selFromPage,
            toPageNumber = selToPage,
            onChangePageRange = { f, t ->
                selFromPage = f
                selToPage = t
            },
            isExtractingRange = isExtractingRange,
            extractProgressText = extractProgressText,
            onExtractPageRange = {
                val uriStr = pdfUriString
                if (!uriStr.isNullOrBlank()) {
                    scope.launch {
                        isExtractingRange = true
                        extractProgressText = "Scanning pages..."
                        try {
                            val res = extractTextFromPdfPageRange(
                                context = context,
                                uri = uriStr.toUri(),
                                fromPageIndex = (selFromPage - 1).coerceAtLeast(0),
                                toPageIndex = (selToPage - 1).coerceAtLeast(0),
                                preferHindi = voiceLanguage.bcp47Tag.startsWith("hi", ignoreCase = true),
                                onProgress = { done, total ->
                                    extractProgressText = "Scanning page $done/$total..."
                                },
                            )
                            rangeExtractedScope = res.scopeLabel
                            rangeExtractedText = res.text
                            readerVm.clearPassageStudyState()
                            if (res.text.isBlank()) {
                                onShowMessage("No readable text found in ${res.scopeLabel}.")
                            } else {
                                onShowMessage("Loaded ${res.scopeLabel} (${res.lineCount} lines) — ready to Read & Explain!")
                            }
                        } catch (e: Exception) {
                            onShowMessage("Failed to scan page range: ${e.localizedMessage ?: "error"}")
                        } finally {
                            isExtractingRange = false
                            extractProgressText = ""
                        }
                    }
                }
            },
            selectedScopeLabel = computedScope,
            selectedText = computedText,
            isSpeaking = isSpeaking,
            voiceLanguage = voiceLanguage,
            explainState = passageExplainState,
            chatMessages = passageChatMessages,
            chatBusy = passageChatBusy,
            onReadAllSelected = {
                if (computedText.isNotBlank()) {
                    stopPlayback()
                    voiceEngine.speakExplanation(computedText, voiceLanguage)
                }
            },
            onStopAudio = { stopPlayback() },
            onExplainSelected = {
                if (computedText.isNotBlank()) {
                    stopPlayback()
                    val reqToken = playbackToken
                    readerVm.explainSelectedPassage(computedScope, computedText) { spoken, resolvedLang ->
                        if (reqToken == playbackToken) {
                            voiceEngine.speakExplanation(spoken, resolvedLang)
                        }
                    }
                }
            },
            onBookmarkExplanation = { readerVm.bookmarkPassageExplanation(computedScope, computedText) },
            onSendQuestion = { q ->
                stopPlayback()
                val reqToken = playbackToken
                readerVm.sendPassageChatMessage(computedScope, computedText, q) { reply, resolvedLang ->
                    if (reqToken == playbackToken) {
                        voiceEngine.speakExplanation(reply, resolvedLang)
                    }
                }
            },
            onSpeakMessage = { msg, lang ->
                stopPlayback()
                voiceEngine.speakExplanation(msg, lang)
            },
            onLaunchVoiceMic = {
                try {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguage.bcp47Tag)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask doubt about selected passage...")
                    }
                    passageVoiceLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                    onShowMessage("Voice input unavailable on this device.")
                }
            },
            onDismiss = { showPassageStudySheet = false },
        )
    }
}

@Composable
private fun ExplainSection(
    title: String,
    body: String,
    container: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = contentColor)
        }
    }
}
