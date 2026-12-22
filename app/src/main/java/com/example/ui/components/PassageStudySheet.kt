package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ReaderVoiceLanguage
import com.example.util.PassageChatMessage
import com.example.util.PassageSelectionMode
import com.example.viewmodel.PassageExplainUiState

/**
 * Manual PDF Selection Studio:
 * Pick a paragraph (Start -> End line), the whole open page, or a multi-page book range (up to 6 pages),
 * then Read All continuously in one go, get a Detailed Explanation, and hold a live student-adaptive conversation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassageStudySheet(
    mode: PassageSelectionMode,
    onSelectMode: (PassageSelectionMode) -> Unit,
    hasAttachedPdf: Boolean,
    totalLinesOnPage: Int,
    startLineIndex: Int,
    endLineIndex: Int,
    onChangeLineRange: (Int, Int) -> Unit,
    onStartVisualPickOnPdf: () -> Unit,
    currentPageNumber: Int,
    totalPages: Int,
    fromPageNumber: Int,
    toPageNumber: Int,
    onChangePageRange: (Int, Int) -> Unit,
    isExtractingRange: Boolean,
    extractProgressText: String,
    onExtractPageRange: () -> Unit,
    selectedScopeLabel: String,
    selectedText: String,
    isSpeaking: Boolean,
    voiceLanguage: ReaderVoiceLanguage,
    explainState: PassageExplainUiState,
    chatMessages: List<PassageChatMessage>,
    chatBusy: Boolean,
    onReadAllSelected: () -> Unit,
    onStopAudio: () -> Unit,
    onExplainSelected: () -> Unit,
    onBookmarkExplanation: () -> Unit,
    onSendQuestion: (String) -> Unit,
    onSpeakMessage: (String, ReaderVoiceLanguage) -> Unit,
    onLaunchVoiceMic: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullTextPreview by remember { mutableStateOf(false) }
    var questionInput by remember { mutableStateOf("") }

    val wordCount = remember(selectedText) {
        if (selectedText.isBlank()) 0
        else selectedText.trim().split(Regex("\\s+")).size
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SelectAll,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Select & Study",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Choose from here → here, read aloud, explain & chat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close selection studio")
                    }
                }
            }

            // Mode selector chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PassageSelectionMode.entries) { entry ->
                        FilterChip(
                            selected = mode == entry,
                            onClick = { onSelectMode(entry) },
                            label = { Text(entry.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("selection_mode_${entry.name.lowercase()}"),
                        )
                    }
                }
            }

            // Range Picker Controls Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (mode) {
                            PassageSelectionMode.LINES -> {
                                if (totalLinesOnPage <= 0) {
                                    Text(
                                        text = "Pehle page ki lines load karein ('Read & Explain' ya 'Start Guide' dabakar), phir Start aur End line select karein.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        RangeStepper(
                                            label = "Start Line",
                                            value = startLineIndex + 1,
                                            min = 1,
                                            max = totalLinesOnPage,
                                            onValueChange = { next ->
                                                val s = (next - 1).coerceIn(0, totalLinesOnPage - 1)
                                                onChangeLineRange(s, maxOf(s, endLineIndex))
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        RangeStepper(
                                            label = "End Line",
                                            value = endLineIndex + 1,
                                            min = 1,
                                            max = totalLinesOnPage,
                                            onValueChange = { next ->
                                                val e = (next - 1).coerceIn(0, totalLinesOnPage - 1)
                                                onChangeLineRange(minOf(startLineIndex, e), e)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (hasAttachedPdf) {
                                        OutlinedButton(
                                            onClick = onStartVisualPickOnPdf,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("pick_range_on_pdf_button"),
                                        ) {
                                            Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tap Start → End directly on PDF page")
                                        }
                                    }
                                }
                            }
                            PassageSelectionMode.FULL_PAGE -> {
                                Text(
                                    text = "Page $currentPageNumber ka poora text (${totalLinesOnPage} lines) ek saath select hai — niche se direct Read All ya Explain Detail karein.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PassageSelectionMode.PAGE_RANGE -> {
                                if (!hasAttachedPdf) {
                                    Text(
                                        text = "Multi-page selection ke liye pehle apni NCERT/book PDF attach karein.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        RangeStepper(
                                            label = "From Page",
                                            value = fromPageNumber,
                                            min = 1,
                                            max = totalPages.coerceAtLeast(1),
                                            onValueChange = { next ->
                                                val clampedEnd = maxOf(next, toPageNumber).coerceAtMost(minOf(totalPages.coerceAtLeast(1), next + 5))
                                                onChangePageRange(next, clampedEnd)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        RangeStepper(
                                            label = "To Page",
                                            value = toPageNumber,
                                            min = 1,
                                            max = totalPages.coerceAtLeast(1),
                                            onValueChange = { next ->
                                                val clampedStart = minOf(next, fromPageNumber)
                                                val safeEnd = next.coerceAtMost(clampedStart + 5)
                                                onChangePageRange(clampedStart, safeEnd)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Text(
                                        text = "Tip: Fast mobile speed ke liye ek baar me maximum 6 pages scan hote hain.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(
                                        onClick = onExtractPageRange,
                                        enabled = !isExtractingRange,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("extract_page_range_button"),
                                    ) {
                                        if (isExtractingRange) {
                                            CircularProgressIndicator(
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(extractProgressText.ifBlank { "Scanning pages..." })
                                        } else {
                                            Text("Load Pages $fromPageNumber–$toPageNumber")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected Text Preview + Scope Summary
            if (selectedText.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$selectedScopeLabel • $wordCount words",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { showFullTextPreview = !showFullTextPreview }) {
                                    Text(if (showFullTextPreview) "Less" else "Preview")
                                    Icon(
                                        imageVector = if (showFullTextPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = selectedText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = if (showFullTextPreview) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 3 Primary Action Buttons: Read All | Stop | Explain in Detail
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = if (isSpeaking) onStopAudio else onReadAllSelected,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("read_selected_passage_button"),
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSpeaking) "Stop Audio" else "Read All")
                        }
                        Button(
                            onClick = onExplainSelected,
                            enabled = explainState !is PassageExplainUiState.Loading,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("explain_selected_passage_button"),
                        ) {
                            if (explainState is PassageExplainUiState.Loading) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Explain Detail")
                        }
                    }
                }
            }

            // Detailed AI Explanation Display
            when (explainState) {
                PassageExplainUiState.Idle -> Unit
                PassageExplainUiState.Loading -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Prof. NEET poore selected passage ko ${voiceLanguage.displayName} me detail me samjha rahe hain...",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                is PassageExplainUiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = explainState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
                is PassageExplainUiState.Ready -> {
                    val r = explainState.result
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Detailed Explanation (${r.detectedLanguageName})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            onSpeakMessage(
                                                r.spokenSummary,
                                                ReaderVoiceLanguage.custom(r.detectedLanguageName, r.detectedBcp47Tag),
                                            )
                                        },
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Listen to explanation",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(
                                        onClick = onBookmarkExplanation,
                                        enabled = !explainState.saved,
                                    ) {
                                        Icon(
                                            imageVector = if (explainState.saved) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                            contentDescription = "Save explanation to Notebook",
                                        )
                                    }
                                }
                                if (r.translatedLine.isNotBlank()) {
                                    PassageInfoBlock("Quick Gist", r.translatedLine)
                                }
                                PassageInfoBlock("Simple Meaning (Step-by-Step)", r.meaningArth)
                                if (r.example.isNotBlank()) PassageInfoBlock("Real Example", r.example)
                                if (r.deepConcept.isNotBlank()) PassageInfoBlock("Deep Concept & Why", r.deepConcept)
                                if (r.trapNote.isNotBlank()) PassageInfoBlock("NEET Examiner Trap", r.trapNote)
                                if (r.shortcut.isNotBlank()) PassageInfoBlock("10-Second Trick", r.shortcut)
                            }
                        }
                    }
                }
            }

            // Dedicated Interactive Conversation Section
            if (selectedText.isNotBlank()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Conversation on Selection",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Smart quick-ask chips
                item {
                    val chips = listOf(
                        "Aur simple bhasha me samjhao",
                        "Is paragraph se 1 NEET MCQ pucho",
                        "Exam trap kya hai isme?",
                        "Yad rakhne ki short trick do",
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(chips) { chip ->
                            SuggestionChip(
                                onClick = { if (!chatBusy) onSendQuestion(chip) },
                                label = { Text(chip, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }

                // Chat Messages
                items(chatMessages, key = { it.id }) { msg ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (msg.isUser) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = if (msg.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (msg.isUser) "You" else "Prof. NEET",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (msg.isUser) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (!msg.isUser && msg.text.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            val lang = if (msg.bcp47Tag.isNotBlank()) {
                                                ReaderVoiceLanguage.custom(msg.languageName, msg.bcp47Tag)
                                            } else {
                                                voiceLanguage
                                            }
                                            onSpeakMessage(msg.text, lang)
                                        },
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Read reply aloud",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                item {
                    AnimatedVisibility(visible = chatBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Prof. NEET jawab likh rahe hain...", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Composer Row (text + voice mic + send)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            placeholder = { Text("Ask doubt about this passage...") },
                            singleLine = false,
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("passage_chat_input"),
                        )
                        IconButton(
                            onClick = onLaunchVoiceMic,
                            modifier = Modifier.testTag("passage_chat_mic_button"),
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Speak question")
                        }
                        IconButton(
                            onClick = {
                                val text = questionInput.trim()
                                if (text.isNotEmpty() && !chatBusy) {
                                    questionInput = ""
                                    onSendQuestion(text)
                                }
                            },
                            enabled = questionInput.isNotBlank() && !chatBusy,
                            modifier = Modifier.testTag("passage_chat_send_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send question")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onValueChange((value - 1).coerceAtLeast(min)) },
                    enabled = value > min,
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(
                    onClick = { onValueChange((value + 1).coerceAtMost(max)) },
                    enabled = value < max,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
                }
            }
        }
    }
}

@Composable
private fun PassageInfoBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
