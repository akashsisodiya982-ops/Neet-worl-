package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PdfConceptSegment
import com.example.ui.theme.SuccessEmerald
import com.example.viewmodel.PostQuestionUiState

@Composable
fun ConceptBlockCard(
    segment: PdfConceptSegment,
    isActive: Boolean,
    isSpeaking: Boolean,
    stageLabel: String,
    translatedLines: List<String>,
    hasNextConcept: Boolean,
    postQuestionState: PostQuestionUiState,
    onSelectAndPlay: () -> Unit,
    onReplayExplanation: () -> Unit,
    onBookmark: () -> Unit,
    onSubmitAnswer: (String) -> Unit,
    onStartVoiceAnswer: () -> Unit,
    onRevealAnswer: () -> Unit,
    onReplayFeedback: (String, String, String) -> Unit,
    onNextConcept: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var answerInput by remember(segment.index) { mutableStateOf("") }

    Surface(
        onClick = onSelectAndPlay,
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("concept_block_${segment.index}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header: Concept Index + Start–End Line Range + Bookmark
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "CONCEPT ${segment.index + 1} • ${segment.lineRangeLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isActive && isSpeaking) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Speaking",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onBookmark) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = "Save concept to Notebook",
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            // Concept Title
            Text(
                text = segment.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Active Stage Pill (Reading paragraph / Explaining / Post-question)
            if (isActive && stageLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Original PDF Paragraph Lines (showing exact start..end boundary)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                segment.lines.forEachIndexed { localIdx, text ->
                    val globalIdx = segment.startLineIndex + localIdx
                    val translated = translatedLines.getOrNull(globalIdx).orEmpty()
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "L${globalIdx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (translated.isNotBlank() && translated != text) {
                                Text(
                                    text = translated,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSelectAndPlay,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("play_concept_${segment.index}"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Read & Teach",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (segment.spokenScript.isNotBlank()) {
                    OutlinedButton(
                        onClick = onReplayExplanation,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("explain_concept_${segment.index}"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Explain")
                    }
                }
            }

            // Expanded Deep Analysis & Post-Question Checkpoint when active
            if (isActive) {
                if (segment.summary.isNotBlank()) {
                    BlockNoteBox("Meaning / Summary", segment.summary, MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.onSurface)
                }
                if (segment.deepConcept.isNotBlank()) {
                    BlockNoteBox("Deep Concept", segment.deepConcept, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), MaterialTheme.colorScheme.onPrimaryContainer)
                }
                if (segment.example.isNotBlank()) {
                    BlockNoteBox("Simple Example", segment.example, MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.onSurface)
                }
                if (segment.trapNote.isNotBlank()) {
                    BlockNoteBox("Examiner Trap", segment.trapNote, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Rounded.WarningAmber)
                }
                if (segment.shortcut.isNotBlank()) {
                    BlockNoteBox("10-Sec Shortcut", segment.shortcut, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.Bolt)
                }

                // Interactive Post-Question Checkpoint
                if (segment.postQuestion.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "POST-QUESTION CHECKPOINT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Text(
                                text = segment.postQuestion,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )

                            // Student reply input + Voice Mic
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = onStartVoiceAnswer,
                                    modifier = Modifier.testTag("post_q_mic_${segment.index}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Speak answer to post-question",
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                OutlinedTextField(
                                    value = answerInput,
                                    onValueChange = { answerInput = it },
                                    placeholder = { Text("Type or speak your answer...", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("post_q_input_${segment.index}"),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                FilledIconButton(
                                    onClick = {
                                        val ans = answerInput
                                        answerInput = ""
                                        onSubmitAnswer(ans)
                                    },
                                    enabled = answerInput.isNotBlank() && postQuestionState !is PostQuestionUiState.Checking,
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Submit answer")
                                }
                            }

                            when (postQuestionState) {
                                PostQuestionUiState.Idle -> Unit
                                PostQuestionUiState.Checking -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Checking your answer...", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                is PostQuestionUiState.Revealed -> {
                                    if (postQuestionState.conceptIndex == segment.index) {
                                        BlockNoteBox(
                                            title = "Expected Answer",
                                            body = segment.postAnswer,
                                            container = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            icon = Icons.Rounded.CheckCircle,
                                        )
                                    }
                                }
                                is PostQuestionUiState.Evaluated -> {
                                    val fb = postQuestionState.feedback
                                    if (fb.conceptIndex == segment.index) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (fb.isCorrect) SuccessEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.tertiaryContainer,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = null,
                                                        tint = if (fb.isCorrect) SuccessEmerald else MaterialTheme.colorScheme.tertiary,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = fb.verdict.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (fb.isCorrect) SuccessEmerald else MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            onReplayFeedback(fb.spokenFeedback, fb.detectedLanguageName, fb.detectedBcp47Tag)
                                                        },
                                                    ) {
                                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Replay feedback", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                Text(
                                                    text = fb.feedback,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onRevealAnswer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Show Answer", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (hasNextConcept) {
                                    Button(
                                        onClick = onNextConcept,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("next_concept_button_${segment.index}"),
                                    ) {
                                        Text("Next Concept", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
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
private fun BlockNoteBox(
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
