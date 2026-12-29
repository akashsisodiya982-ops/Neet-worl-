package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookmarkKind
import com.example.data.MentorNcertContext
import com.example.data.MentorNcertPrompts
import com.example.data.NcertChapterItem
import com.example.data.NeetSubject
import com.example.data.NeetSyllabus
import com.example.data.SessionMessage
import com.example.data.StudySession
import com.example.data.TeachingLanguage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MultiAiRouterClient
import com.example.ui.components.AiErrorBanner
import com.example.ui.components.AiModelSelectorSheet
import com.example.ui.components.FormattedProfessorText
import com.example.ui.components.MentorNcertConnectSheet
import com.example.util.loadScaledBitmap
import com.example.viewmodel.ChatSendState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MentorChatScreen(
    messages: List<SessionMessage>,
    sessions: List<StudySession>,
    pendingUserPrompt: Pair<String, Boolean>?,
    chatSendState: ChatSendState,
    activeLanguage: TeachingLanguage,
    activeChapter: String,
    activeSubject: NeetSubject,
    mentorNcertContext: MentorNcertContext = MentorNcertContext(),
    onConnectNcertChapter: (NcertChapterItem?, String, NeetSubject?, Int?) -> Unit = { _, _, _, _ -> },
    onPickNcertPdf: (Uri, Int, Int) -> Unit = { _, _, _ -> },
    onScanNcertPageRange: (Int, Int) -> Unit = { _, _ -> },
    onUpdateNcertTopic: (String) -> Unit = {},
    onClearNcertContext: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onToggleLanguage: () -> Unit,
    onSendMessage: (String, Bitmap?) -> Unit,
    onNewSession: () -> Unit,
    onSelectSession: (StudySession) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSaveReplyBookmark: (String, NeetSubject, String, BookmarkKind, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showNcertSheet by remember { mutableStateOf(false) }
    var showAiModelSheet by remember { mutableStateOf(false) }
    val selectedModelId by MultiAiRouterClient.selectedModelId.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        MultiAiRouterClient.ensurePrefsLoaded(context)
    }

    val listState = rememberLazyListState()
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                attachedBitmap = loadScaledBitmap(context, uri)
            }
        }
    }

    val isBusy = chatSendState is ChatSendState.Thinking || chatSendState is ChatSendState.Streaming

    LaunchedEffect(messages.size, chatSendState) {
        val total = messages.size + (if (pendingUserPrompt != null) 1 else 0) +
            (if (chatSendState !is ChatSendState.Idle) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Mentor Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_prof_avatar_1797751750553),
                    contentDescription = stringResource(R.string.cd_prof_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prof. NEET",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (activeChapter.isNotBlank()) activeChapter else "Physics • Chemistry • Biology",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    onClick = onToggleLanguage,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.testTag("mentor_language_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = stringResource(R.string.cd_language_switch),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = activeLanguage.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                IconButton(
                    onClick = { showSessionsSheet = true },
                    modifier = Modifier.testTag("sessions_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.cd_sessions_drawer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = onNewSession,
                    modifier = Modifier.testTag("new_session_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddComment,
                        contentDescription = stringResource(R.string.cd_new_session),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Messages area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (messages.isEmpty() && pendingUserPrompt == null && chatSendState is ChatSendState.Idle) {
                item {
                    MentorEmptyWelcome(
                        language = activeLanguage,
                        onPickPrompt = { prompt ->
                            onSendMessage(prompt, null)
                        },
                    )
                }
            }

            items(messages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                if (msg.role == "USER") {
                    UserBubble(text = msg.text, hasImage = msg.hasImage)
                } else {
                    ProfessorBubble(
                        text = msg.text,
                        isStreaming = false,
                        onSave = {
                            onSaveReplyBookmark(
                                activeChapter.ifBlank { "Prof. NEET Note" },
                                activeSubject,
                                activeChapter.ifBlank { "General NEET" },
                                BookmarkKind.CONCEPT,
                                msg.text,
                            )
                        },
                    )
                }
            }

            if (pendingUserPrompt != null) {
                item(key = "pending_user") {
                    UserBubble(
                        text = pendingUserPrompt.first,
                        hasImage = pendingUserPrompt.second,
                    )
                }
            }

            when (chatSendState) {
                ChatSendState.Thinking -> {
                    item(key = "thinking") {
                        ThinkingBubble()
                    }
                }
                is ChatSendState.Streaming -> {
                    item(key = "streaming") {
                        ProfessorBubble(
                            text = chatSendState.partialText,
                            isStreaming = true,
                            onSave = null,
                        )
                    }
                }
                is ChatSendState.Error -> {
                    item(key = "error") {
                        AiErrorBanner(message = chatSendState.message)
                    }
                }
                ChatSendState.Idle -> Unit
            }
        }

        // Composer bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                // Connect NCERT Chapter / PDF Page / Topic bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = { showNcertSheet = true },
                        shape = RoundedCornerShape(50),
                        color = if (mentorNcertContext.isActive) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (mentorNcertContext.isActive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .weight(1f, fill = false)
                            .testTag("connect_ncert_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = stringResource(R.string.cd_connect_ncert),
                                tint = if (mentorNcertContext.isActive) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    mentorNcertContext.isExtracting -> "Scanning NCERT page..."
                                    mentorNcertContext.isActive -> mentorNcertContext.shortBadgeLabel
                                    else -> "Connect NCERT (Chapter / PDF Page)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (mentorNcertContext.isActive) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                fontWeight = if (mentorNcertContext.isActive) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (mentorNcertContext.isActive) {
                        IconButton(
                            onClick = onClearNcertContext,
                            modifier = Modifier.testTag("clear_ncert_chip_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_ncert_context),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    // Student AI Model Selector Chip (manual pick + live test)
                    Surface(
                        onClick = { showAiModelSheet = true },
                        shape = RoundedCornerShape(50),
                        color = if (selectedModelId != "auto") {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selectedModelId != "auto") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("mentor_ai_model_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Choose and test AI model",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = MultiAiRouterClient.selectedModelShortLabel(selectedModelId),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedModelId != "auto") {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                if (mentorNcertContext.isActive && !isBusy) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MentorNcertPrompts.chips.forEach { chip ->
                            Surface(
                                onClick = { onSendMessage(chip.prompt, null) },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = chip.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (attachedBitmap != null) {
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        Image(
                            bitmap = attachedBitmap!!.asImageBitmap(),
                            contentDescription = "Attached question photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        IconButton(
                            onClick = { attachedBitmap = null },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_remove_image),
                                    modifier = Modifier.padding(4.dp).size(14.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("attach_image_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.cd_attach_image),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = when (activeLanguage) {
                                    TeachingLanguage.HINDI -> "कोई भी कॉन्सेप्ट, NCERT लाइन या डाउट पूछें..."
                                    TeachingLanguage.HINGLISH -> "Concept ya doubt poochho..."
                                    TeachingLanguage.ENGLISH -> "Ask a concept, NCERT line, or doubt..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        shape = RoundedCornerShape(22.dp),
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mentor_input_field"),
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    FilledIconButton(
                        onClick = {
                            val txt = inputText
                            val bmp = attachedBitmap
                            inputText = ""
                            attachedBitmap = null
                            onSendMessage(txt, bmp)
                        },
                        enabled = !isBusy && (inputText.isNotBlank() || attachedBitmap != null),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("send_message_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                        )
                    }
                }
            }
        }
    }

    if (showSessionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSessionsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Saved Sessions",
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (sessions.isEmpty()) {
                    Text(
                        text = "Your mentoring sessions will appear here and save locally on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                    ) {
                        items(sessions, key = { it.id }) { session ->
                            Surface(
                                onClick = {
                                    showSessionsSheet = false
                                    onSelectSession(session)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${session.subjectEnum.shortLabel} • ${session.messageCount} msgs • ${session.languageEnum.shortLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                        if (session.lastPreview.isNotBlank()) {
                                            Text(
                                                text = session.lastPreview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteSession(session.id) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNcertSheet) {
        MentorNcertConnectSheet(
            currentContext = mentorNcertContext,
            onDismiss = { showNcertSheet = false },
            onConnectChapter = onConnectNcertChapter,
            onPickPdf = onPickNcertPdf,
            onScanPageRange = onScanNcertPageRange,
            onUpdateTopic = onUpdateNcertTopic,
            onClearContext = onClearNcertContext,
            onShowMessage = onShowMessage,
        )
    }

    if (showAiModelSheet) {
        AiModelSelectorSheet(
            onDismiss = { showAiModelSheet = false },
            onModelSelected = { id ->
                val label = MultiAiRouterClient.selectedModelShortLabel(id)
                onShowMessage("AI Model set to: $label")
            },
        )
    }
}

@Composable
private fun MentorEmptyWelcome(
    language: TeachingLanguage,
    onPickPrompt: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_prof_avatar_1797751750553),
            contentDescription = stringResource(R.string.cd_prof_avatar),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape),
        )
        Text(
            text = "Ready for Class?",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = when (language) {
                TeachingLanguage.HINDI -> "कोई भी NCERT टॉपिक, अपवाद या डाउट फोटो भेजें। मैं हमेशा हिन्दी माध्यम में मूल सिद्धांत, एग्जामिनर ट्रैप, 10-सेकंड ट्रिक और 1 अभ्यास प्रश्न दूँगा!"
                TeachingLanguage.HINGLISH -> "Koi bhi NCERT topic ya tricky MCQ pucho. Main first principles, examiner traps, 10-sec trick aur end mein 1 NEET test question dunga!"
                TeachingLanguage.ENGLISH -> "Ask any NCERT topic, exception, or upload a doubt photo. I will teach from first principles, flag traps, share a 10-sec shortcut, and test you with 1 NEET question."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        NeetSyllabus.starterPrompts.forEach { prompt ->
            Surface(
                onClick = { onPickPrompt(prompt) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun UserBubble(text: String, hasImage: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (hasImage) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Photo attached",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        )
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onPrimary),
                )
            }
        }
    }
}

@Composable
private fun ProfessorBubble(
    text: String,
    isStreaming: Boolean,
    onSave: (() -> Unit)?,
) {
    Surface(
        shape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isStreaming) "PROF. NEET • TEACHING..." else "PROF. NEET",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (onSave != null) {
                    IconButton(onClick = onSave) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = stringResource(R.string.cd_bookmark),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            FormattedProfessorText(markdown = text)
        }
    }
}

@Composable
private fun ThinkingBubble() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(0.75f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Checking NCERT lines & traps...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
