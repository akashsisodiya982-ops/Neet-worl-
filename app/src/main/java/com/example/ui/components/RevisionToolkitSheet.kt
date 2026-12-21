package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BookmarkKind
import com.example.data.DepthLadderResult
import com.example.data.FeynmanEvaluation
import com.example.data.FlashcardItem
import com.example.data.FlowchartNode
import com.example.data.MnemonicsPack
import com.example.data.NeetSubject
import com.example.data.OnePageCheatSheet
import com.example.data.PageQuizQuestion
import com.example.data.PageTrapAlert
import com.example.data.PodcastScript
import com.example.data.ReaderVoiceLanguage
import com.example.data.RevisionFlowchart
import com.example.data.TeachingLanguage
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessEmeraldContainer
import com.example.util.NeetVoiceEngine
import com.example.viewmodel.Loadable
import com.example.viewmodel.MasteryViewModel
import com.example.viewmodel.ToolkitTab

/**
 * Full-featured Mastery Toolkit Modal Sheet callable from the open PDF Reader,
 * Study Home, or Revision Notebook. Delivers all 8 interactive study engines:
 * Visual Flowchart, Mnemonics & Flip Flashcards, 1-Page Cheat Sheet, 3-Level Depth Ladder,
 * Feynman Reverse-Teaching, Exam-Day Page Traps, Page-to-Quiz, and Rapid Audio Podcast.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionToolkitSheet(
    topicTitle: String,
    subject: NeetSubject,
    pageLines: List<String>,
    activeLineText: String,
    activeLanguage: TeachingLanguage,
    initialTab: ToolkitTab = ToolkitTab.FLOWCHART,
    masteryVm: MasteryViewModel,
    onJumpToLine: ((Int) -> Unit)? = null,
    onSaveToNotebook: (String, NeetSubject, String, BookmarkKind, String, String?) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val voiceEngine = remember(context) { NeetVoiceEngine(context) }
    val isSpeaking by voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val voiceLang = remember(activeLanguage) { ReaderVoiceLanguage.fromTeachingLanguage(activeLanguage) }

    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.release() }
    }

    LaunchedEffect(topicTitle) {
        masteryVm.prepareToolkitForTopic(topicTitle)
    }

    val flowchartState by masteryVm.flowchartState.collectAsStateWithLifecycle()
    val mnemonicsState by masteryVm.mnemonicsState.collectAsStateWithLifecycle()
    val cheatSheetState by masteryVm.cheatSheetState.collectAsStateWithLifecycle()
    val depthState by masteryVm.depthState.collectAsStateWithLifecycle()
    val feynmanState by masteryVm.feynmanState.collectAsStateWithLifecycle()
    val trapsState by masteryVm.trapsState.collectAsStateWithLifecycle()
    val pageQuizState by masteryVm.pageQuizState.collectAsStateWithLifecycle()
    val podcastState by masteryVm.podcastState.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    fun triggerTabLoadIfIdle(tab: ToolkitTab, force: Boolean = false) {
        when (tab) {
            ToolkitTab.FLOWCHART -> if (force || flowchartState is Loadable.Idle) masteryVm.loadFlowchart(topicTitle, pageLines, activeLanguage)
            ToolkitTab.MNEMONICS -> if (force || mnemonicsState is Loadable.Idle) masteryVm.loadMnemonics(topicTitle, pageLines, activeLanguage)
            ToolkitTab.CHEATSHEET -> if (force || cheatSheetState is Loadable.Idle) masteryVm.loadCheatSheet(topicTitle, pageLines, activeLanguage)
            ToolkitTab.DEPTH -> if (force || depthState is Loadable.Idle) masteryVm.loadDepthLadder(topicTitle, activeLineText, activeLanguage)
            ToolkitTab.TRAPS -> if (force || trapsState is Loadable.Idle) masteryVm.loadPageTraps(topicTitle, pageLines, activeLanguage)
            ToolkitTab.PAGE_QUIZ -> if (force || pageQuizState is Loadable.Idle) masteryVm.loadPageQuiz(topicTitle, pageLines, activeLanguage)
            ToolkitTab.PODCAST -> if (force || podcastState is Loadable.Idle) masteryVm.loadPodcast(topicTitle, pageLines, activeLanguage)
            ToolkitTab.FEYNMAN -> Unit
        }
    }

    LaunchedEffect(selectedTab, topicTitle) {
        triggerTabLoadIfIdle(selectedTab)
    }

    ModalBottomSheet(
        onDismissRequest = {
            voiceEngine.stop()
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Mastery Toolkit",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$topicTitle • ${activeLanguage.displayLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isSpeaking) {
                    IconButton(onClick = { voiceEngine.stop() }) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop audio", tint = MaterialTheme.colorScheme.error)
                    }
                }
                IconButton(onClick = {
                    voiceEngine.stop()
                    onDismiss()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close toolkit")
                }
            }

            // Tab Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ToolkitTab.entries) { tab ->
                    val icon = when (tab) {
                        ToolkitTab.FLOWCHART -> Icons.Rounded.AccountTree
                        ToolkitTab.MNEMONICS -> Icons.Rounded.Style
                        ToolkitTab.CHEATSHEET -> Icons.AutoMirrored.Rounded.MenuBook
                        ToolkitTab.DEPTH -> Icons.Rounded.Stairs
                        ToolkitTab.FEYNMAN -> Icons.Rounded.RecordVoiceOver
                        ToolkitTab.TRAPS -> Icons.Rounded.WarningAmber
                        ToolkitTab.PAGE_QUIZ -> Icons.Rounded.Quiz
                        ToolkitTab.PODCAST -> Icons.Rounded.Headphones
                    }
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = {
                            voiceEngine.stop()
                            selectedTab = tab
                        },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("toolkit_tab_${tab.name.lowercase()}"),
                    )
                }
            }

            // Body Content
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    ToolkitTab.FLOWCHART -> item {
                        LoadableHost(
                            state = flowchartState,
                            loadingLabel = "Drawing visual revision flowchart...",
                            onRetry = { triggerTabLoadIfIdle(ToolkitTab.FLOWCHART, force = true) },
                        ) { chart ->
                            FlowchartView(
                                chart = chart,
                                onSpeak = { text -> voiceEngine.speakExplanation(text, voiceLang) },
                                onSave = {
                                    val body = chart.nodes.joinToString("\n\n") { n ->
                                        "${n.stepNumber}. ${n.title}: ${n.shortFact}\n${n.detailExplanation}"
                                    }
                                    onSaveToNotebook("Flowchart: ${chart.topicTitle}", subject, topicTitle, BookmarkKind.CONCEPT, body, null)
                                    onShowMessage("Flowchart saved to Notebook")
                                },
                            )
                        }
                    }

                    ToolkitTab.MNEMONICS -> item {
                        LoadableHost(
                            state = mnemonicsState,
                            loadingLabel = "Crafting sticky mnemonics & flip flashcards...",
                            onRetry = { triggerTabLoadIfIdle(ToolkitTab.MNEMONICS, force = true) },
                        ) { pack ->
                            MnemonicsAndCardsView(
                                pack = pack,
                                onSpeak = { text -> voiceEngine.speakExplanation(text, voiceLang) },
                                onQueueFlashcard = { card ->
                                    masteryVm.addFlashcardToSpacedQueue(card, subject, topicTitle)
                                    onShowMessage("Added to 1–3–7–21 Day Spaced Revision!")
                                },
                            )
                        }
                    }

                    ToolkitTab.CHEATSHEET -> item {
                        LoadableHost(
                            state = cheatSheetState,
                            loadingLabel = "Compiling 1-page NEET cheat sheet...",
                            onRetry = { triggerTabLoadIfIdle(ToolkitTab.CHEATSHEET, force = true) },
                        ) { sheet ->
                            CheatSheetView(
                                sheet = sheet,
                                onSave = {
                                    val body = buildString {
                                        appendLine(sheet.goldenSummary)
                                        sheet.formulasAndReactions.forEach { sec ->
                                            appendLine("\n${sec.heading}:")
                                            sec.bullets.forEach { appendLine("• $it") }
                                        }
                                        if (sheet.exceptionsAndNumbers.isNotEmpty()) {
                                            appendLine("\nExceptions & Values:")
                                            sheet.exceptionsAndNumbers.forEach { appendLine("• $it") }
                                        }
                                    }
                                    onSaveToNotebook("Cheat Sheet: ${sheet.topicTitle}", subject, topicTitle, BookmarkKind.SHORTCUT, body, null)
                                    onShowMessage("Cheat sheet saved to Notebook")
                                },
                            )
                        }
                    }

                    ToolkitTab.DEPTH -> item {
                        LoadableHost(
                            state = depthState,
                            loadingLabel = "Building Easy → NCERT → Ranker depth ladder...",
                            onRetry = { triggerTabLoadIfIdle(ToolkitTab.DEPTH, force = true) },
                        ) { ladder ->
                            DepthLadderView(
                                ladder = ladder,
                                onSpeak = { text -> voiceEngine.speakExplanation(text, voiceLang) },
                            )
                        }
                    }

                    ToolkitTab.FEYNMAN -> item {
                        FeynmanView(
                            topicTitle = topicTitle,
                            state = feynmanState,
                            voiceLang = voiceLang,
                            onEvaluate = { answer ->
                                masteryVm.evaluateFeynman(topicTitle, pageLines, answer, activeLanguage) { spoken ->
                                    voiceEngine.speakExplanation(spoken, voiceLang)
                                }
                            },
                            onSpeak = { text -> voiceEngine.speakExplanation(text, voiceLang) },
                            onShowMessage = onShowMessage,
                        )
                    }

                    ToolkitTab.TRAPS -> item {
                        LoadableHost(
                            state = trapsState,
                            loadingLabel = "Scanning lines for exam-day trap words...",
                            onRetry = { triggerTabLoadIfIdle(ToolkitTab.TRAPS, force = true) },
                        ) { traps ->
                            PageTrapsView(
                                traps = traps,
                                onJumpToLine = onJumpToLine?.let { cb ->
                                    { idx ->
                                        cb(idx)
                                        onDismiss()
                                    }
                                },
                                onSaveTrap = { trap ->
                                    onSaveToNotebook(
                                        "Trap (${trap.triggerWord})",
                                        subject,
                                        topicTitle,
                                        BookmarkKind.TRAP,
                                        "\"${trap.quotedExcerpt}\"\n\nWhy it traps: ${trap.whyItTraps}\n\nSafe Rule: ${trap.safeRule}",
                                        trap.safeRule,
                                    )
                                    onShowMessage("Trap added to Notebook & Spaced Revision")
                                },
                            )
                        }
                    }

                    ToolkitTab.PAGE_QUIZ -> item {
                        LoadableHost(
                            state = pageQuizState,
                            loadingLabel = "Creating 5 NEET questions from this exact page...",
                            onRetry = { triggerTabLoadIfIdle(ToolkitTab.PAGE_QUIZ, force = true) },
                        ) { questions ->
                            PageQuizView(
                                questions = questions,
                                onJumpToLine = onJumpToLine?.let { cb ->
                                    { idx ->
                                        cb(idx)
                                        onDismiss()
                                    }
                                },
                                onRegenerate = { triggerTabLoadIfIdle(ToolkitTab.PAGE_QUIZ, force = true) },
                            )
                        }
                    }

                    ToolkitTab.PODCAST -> item {
                        LoadableHost(
                            state = podcastState,
                            loadingLabel = "Writing your Rapid Audio Revision podcast...",
                            onRetry = { triggerTabLoadIfIdle(ToolkitTab.PODCAST, force = true) },
                        ) { podcast ->
                            PodcastView(
                                podcast = podcast,
                                isSpeaking = isSpeaking,
                                onTogglePlay = {
                                    if (isSpeaking) voiceEngine.stop()
                                    else voiceEngine.speakExplanation(podcast.spokenScript, voiceLang)
                                },
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(28.dp)) }
            }
        }
    }
}

@Composable
private fun <T> LoadableHost(
    state: Loadable<T>,
    loadingLabel: String,
    onRetry: () -> Unit,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        Loadable.Idle, Loadable.Loading -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(loadingLabel, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is Loadable.Error -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onRetry, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
        is Loadable.Ready -> content(state.data)
    }
}

@Composable
private fun FlowchartView(
    chart: RevisionFlowchart,
    onSpeak: (String) -> Unit,
    onSave: () -> Unit,
) {
    var expandedNode by remember { mutableIntStateOf(0) }
    val arrowColor = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(chart.topicTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (chart.overview.isNotBlank()) {
                        Text(chart.overview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                IconButton(onClick = onSave) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save flowchart")
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        chart.nodes.forEachIndexed { idx, node ->
            FlowchartNodeCard(
                node = node,
                expanded = expandedNode == idx,
                onClick = { expandedNode = if (expandedNode == idx) -1 else idx },
                onSpeak = { onSpeak("${node.title}. ${node.shortFact}. ${node.detailExplanation}") },
            )
            if (idx < chart.nodes.lastIndex) {
                FlowchartConnector(
                    label = node.connectorLabel,
                    color = arrowColor,
                )
            }
        }
    }
}

@Composable
private fun FlowchartNodeCard(
    node: FlowchartNode,
    expanded: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
) {
    val border = if (node.isTrapNode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
    val badgeBg = if (node.isTrapNode) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val badgeFg = if (node.isTrapNode) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(if (node.isTrapNode || expanded) 1.5.dp else 1.dp, border),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(30.dp).clip(CircleShape).background(badgeBg),
                ) {
                    Text(
                        text = "${node.stepNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(node.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (node.shortFact.isNotBlank()) {
                        Text(node.shortFact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                if (node.isTrapNode) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = "Exam trap node",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onSpeak) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read node aloud", modifier = Modifier.size(18.dp))
                }
            }
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = node.detailExplanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 40.dp, top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun FlowchartConnector(label: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.width(18.dp).height(26.dp)) {
            val midX = size.width / 2f
            drawLine(color = color, start = Offset(midX, 0f), end = Offset(midX, size.height - 5f), strokeWidth = 3.5f)
            val arrow = Path().apply {
                moveTo(midX - 6f, size.height - 9f)
                lineTo(midX, size.height)
                lineTo(midX + 6f, size.height - 9f)
                close()
            }
            drawPath(arrow, color = color)
        }
        if (label.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MnemonicsAndCardsView(
    pack: MnemonicsPack,
    onSpeak: (String) -> Unit,
    onQueueFlashcard: (FlashcardItem) -> Unit,
) {
    var cardIdx by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (pack.flashcards.isNotEmpty()) {
            val safeIdx = cardIdx.coerceIn(0, pack.flashcards.lastIndex)
            val card = pack.flashcards[safeIdx]
            Text(
                text = "ACTIVE RECALL FLASHCARD (${safeIdx + 1}/${pack.flashcards.size}) • Tap to flip",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Surface(
                onClick = { flipped = !flipped },
                shape = RoundedCornerShape(20.dp),
                color = if (flipped) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.5.dp, if (flipped) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().animateContentSize(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (flipped) "ANSWER" else "QUESTION",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip card", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = if (flipped) card.back else card.front,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (flipped && card.trick.isNotBlank()) {
                        Text(
                            text = "Hook: ${card.trick}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        flipped = false
                        cardIdx = (safeIdx - 1 + pack.flashcards.size) % pack.flashcards.size
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Prev") }
                OutlinedButton(
                    onClick = { onQueueFlashcard(card) },
                    modifier = Modifier.weight(1.3f).height(48.dp),
                ) { Text("+ Spaced Queue") }
                Button(
                    onClick = {
                        flipped = false
                        cardIdx = (safeIdx + 1) % pack.flashcards.size
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Next") }
            }
        }

        Text(
            text = "STICKY MNEMONICS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
            fontWeight = FontWeight.Bold,
        )
        pack.mnemonics.forEach { m ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(m.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onSpeak("${m.mnemonicLine}. ${m.decoding}") }) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read mnemonic", modifier = Modifier.size(18.dp))
                        }
                    }
                    Text("\"${m.mnemonicLine}\"", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(m.decoding, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun CheatSheetView(
    sheet: OnePageCheatSheet,
    onSave: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(sheet.topicTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(sheet.goldenSummary, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onSave) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save cheat sheet")
                }
            }
        }
        sheet.formulasAndReactions.forEach { sec ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(sec.heading.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    sec.bullets.forEach { b -> Text("• $b", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        if (sheet.exceptionsAndNumbers.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("EXCEPTIONS & EXACT VALUES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                    sheet.exceptionsAndNumbers.forEach { b -> Text("• $b", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        if (sheet.scientistsAndYears.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("SCIENTISTS & YEARS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    sheet.scientistsAndYears.forEach { b -> Text("• $b", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun DepthLadderView(
    ladder: DepthLadderResult,
    onSpeak: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ladder.topicLine, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { onSpeak(ladder.spokenScript) }, modifier = Modifier.height(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Listen")
            }
        }
        DepthStepCard("LEVEL 1 • SIMPLE STORY / ANALOGY", ladder.level1Analogy, MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface)
        DepthStepCard("LEVEL 2 • EXACT NCERT LOGIC", ladder.level2NcertLogic, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        DepthStepCard("LEVEL 3 • AIIMS / NEET RANKER TRAP", ladder.level3RankerTrap, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

@Composable
private fun DepthStepCard(label: String, body: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(16.dp), color = bg, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fg)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = fg)
        }
    }
}

@Composable
private fun FeynmanView(
    topicTitle: String,
    state: Loadable<FeynmanEvaluation>,
    voiceLang: ReaderVoiceLanguage,
    onEvaluate: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                input = spoken
                onEvaluate(spoken)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Teach \"$topicTitle\" back in your own words (voice or text). Prof. NEET will score you and spot any missed NCERT line!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("Explain what you understood in Hindi, Hinglish, or English...") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLang.bcp47Tag)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Explain this topic in your own words...")
                    }
                    try {
                        voiceLauncher.launch(intent)
                    } catch (_: ActivityNotFoundException) {
                        onShowMessage("Voice input unavailable — please type your explanation.")
                    }
                },
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Speak")
            }
            Button(
                onClick = { onEvaluate(input) },
                enabled = input.isNotBlank() && state !is Loadable.Loading,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                if (state is Loadable.Loading) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Grading...")
                } else {
                    Text("Grade My Explanation")
                }
            }
        }

        if (state is Loadable.Ready) {
            val ev = state.data
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Feynman Score: ${ev.scoreOutOf10}/10",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onSpeak(ev.spokenFeedback) }) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Replay feedback")
                        }
                    }
                    Text(ev.verdict, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    DepthStepCard("WHAT YOU GOT RIGHT", ev.whatYouGotRight, SuccessEmeraldContainer, SuccessEmerald)
                    DepthStepCard("MISSED NCERT POINTS", ev.missedNcertPoints, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    DepthStepCard("TOPPER EXAM-HALL LINE", ev.topperPolishLine, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        } else if (state is Loadable.Error) {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PageTrapsView(
    traps: List<PageTrapAlert>,
    onJumpToLine: ((Int) -> Unit)?,
    onSaveTrap: (PageTrapAlert) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        traps.forEach { trap ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LINE ${trap.lineIndex + 1} • \"${trap.triggerWord}\"",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onSaveTrap(trap) }) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save trap")
                        }
                    }
                    Text("\"${trap.quotedExcerpt}\"", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Trap: ${trap.whyItTraps}", style = MaterialTheme.typography.bodySmall)
                    Text("Safe Rule: ${trap.safeRule}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                    if (onJumpToLine != null) {
                        OutlinedButton(onClick = { onJumpToLine(trap.lineIndex) }, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Highlight Line ${trap.lineIndex + 1} in Book")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageQuizView(
    questions: List<PageQuizQuestion>,
    onJumpToLine: ((Int) -> Unit)?,
    onRegenerate: () -> Unit,
) {
    val chosen = remember(questions) { mutableStateMapOf<Int, String>() }
    val letters = listOf("A", "B", "C", "D")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        questions.forEachIndexed { qIdx, q ->
            val picked = chosen[qIdx]
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Q${qIdx + 1} • ${q.questionType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(q.questionText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    q.options.forEachIndexed { oIdx, optText ->
                        val letter = letters.getOrElse(oIdx) { "A" }
                        val isPicked = picked == letter
                        val isCorrect = q.correctOption == letter
                        val bg = when {
                            picked != null && isCorrect -> SuccessEmeraldContainer
                            picked != null && isPicked && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        Surface(
                            onClick = { if (picked == null) chosen[qIdx] = letter },
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("$letter. ", fontWeight = FontWeight.Bold)
                                Text(optText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                if (picked != null && isCorrect) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = SuccessEmerald, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    if (picked != null) {
                        Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (q.trapHint.isNotBlank()) {
                            Text("Trap: ${q.trapHint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                        if (onJumpToLine != null) {
                            OutlinedButton(onClick = { onJumpToLine(q.sourceLineIndex) }, modifier = Modifier.height(48.dp)) {
                                Text("Show Proof on Line ${q.sourceLineIndex + 1}")
                            }
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onRegenerate, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Generate 5 Fresh Questions")
        }
    }
}

@Composable
private fun PodcastView(
    podcast: PodcastScript,
    isSpeaking: Boolean,
    onTogglePlay: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "RAPID AUDIO REVISION • ${podcast.durationLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(podcast.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Button(onClick = onTogglePlay, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSpeaking) "Stop Audio Recap" else "Play Rapid Revision Audio")
                }
            }
        }
        if (podcast.keyTakeaways.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("KEY TAKEAWAYS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                    podcast.keyTakeaways.forEach { t -> Text("• $t", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = podcast.spokenScript,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp),
            )
        }
    }
}
