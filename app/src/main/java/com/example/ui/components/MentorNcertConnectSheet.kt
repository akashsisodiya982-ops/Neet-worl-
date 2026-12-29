package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.R
import com.example.data.FullNtaSyllabus
import com.example.data.MentorNcertContext
import com.example.data.NcertChapterItem
import com.example.data.NeetSubject

private const val MAX_CHAT_PDF_RANGE = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MentorNcertConnectSheet(
    currentContext: MentorNcertContext,
    onDismiss: () -> Unit,
    onConnectChapter: (NcertChapterItem?, String, NeetSubject?, Int?) -> Unit,
    onPickPdf: (Uri, Int, Int) -> Unit,
    onScanPageRange: (Int, Int) -> Unit,
    onUpdateTopic: (String) -> Unit,
    onClearContext: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableIntStateOf(if (currentContext.pdfUri != null && currentContext.chapter == null && currentContext.subject == null) 1 else 0) }
    var selectedSubject by remember {
        mutableStateOf(
            currentContext.chapter?.subject?.takeIf { it != NeetSubject.GENERAL }
                ?: currentContext.subject?.takeIf { it != NeetSubject.GENERAL }
                ?: NeetSubject.BIOLOGY
        )
    }
    var selectedClass by remember {
        mutableIntStateOf(currentContext.chapter?.classLevel ?: currentContext.classLevel ?: 0)
    }
    var searchQuery by remember { mutableStateOf("") }
    var pickedChapter by remember { mutableStateOf(currentContext.chapter) }
    var topicDraft by remember { mutableStateOf(currentContext.topic) }
    var hasUserEdited by remember { mutableStateOf(false) }

    var startPageDraft by remember { mutableIntStateOf(currentContext.pageNumber.coerceAtLeast(1)) }
    var endPageDraft by remember { mutableIntStateOf(currentContext.endPageNumber.coerceAtLeast(startPageDraft)) }

    fun saveAndDismiss(force: Boolean = false) {
        if (force || hasUserEdited) {
            onConnectChapter(
                pickedChapter,
                topicDraft.trim(),
                selectedSubject,
                selectedClass.takeIf { it == 11 || it == 12 },
            )
        }
        onDismiss()
    }

    LaunchedEffect(currentContext.pageNumber, currentContext.endPageNumber) {
        startPageDraft = currentContext.pageNumber.coerceAtLeast(1)
        endPageDraft = currentContext.endPageNumber.coerceAtLeast(startPageDraft)
    }
    LaunchedEffect(currentContext.topic) {
        if (topicDraft.isBlank() && currentContext.topic.isNotBlank()) {
            topicDraft = currentContext.topic
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedTab = 1
            startPageDraft = 1
            endPageDraft = 1
            onPickPdf(uri, 1, 1)
        }
    }

    val filteredChapters = remember(selectedSubject, selectedClass, searchQuery) {
        val q = searchQuery.trim().lowercase()
        FullNtaSyllabus.allChapters.filter { ch ->
            ch.subject == selectedSubject &&
                (selectedClass == 0 || ch.classLevel == selectedClass) &&
                (q.isEmpty() ||
                    ch.title.lowercase().contains(q) ||
                    ch.unitName.lowercase().contains(q) ||
                    "ch ${ch.chapterNo}".contains(q))
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            context.startActivity(intent)
        }.onFailure {
            onShowMessage("Could not open browser for NCERT PDF.")
        }
    }

    ModalBottomSheet(
        onDismissRequest = { saveAndDismiss(force = false) },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Connect NCERT to Chat",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Set Subject, Class, Chapter or PDF page for Prof. NEET",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (currentContext.isActive) {
                    IconButton(
                        onClick = {
                            hasUserEdited = false
                            pickedChapter = null
                            topicDraft = ""
                            selectedClass = 0
                            onClearContext()
                        },
                        modifier = Modifier.testTag("ncert_sheet_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_clear_ncert_context),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                IconButton(onClick = { saveAndDismiss(force = false) }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                    )
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Chapter & Topic") },
                    modifier = Modifier.testTag("ncert_tab_chapter"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("PDF Page Scan") },
                    modifier = Modifier.testTag("ncert_tab_pdf"),
                )
            }

            if (selectedTab == 0) {
                // Scrollable upper selection section so the Set button ALWAYS stays visible
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Subject filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(NeetSubject.BIOLOGY, NeetSubject.PHYSICS, NeetSubject.CHEMISTRY).forEach { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = {
                                    selectedSubject = subj
                                    if (pickedChapter?.subject != subj) pickedChapter = null
                                    hasUserEdited = true
                                },
                                label = { Text(subj.label) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }

                    // Class filter chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0 to "All Classes", 11 to "Class 11", 12 to "Class 12").forEach { (cls, label) ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = {
                                    selectedClass = cls
                                    if (cls != 0 && pickedChapter?.classLevel != cls) pickedChapter = null
                                    hasUserEdited = true
                                },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search chapter (e.g. Anatomy, Thermodynamics)") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ncert_chapter_search"),
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(filteredChapters, key = { it.id }) { chapter ->
                            val isSelected = pickedChapter?.id == chapter.id
                            Surface(
                                onClick = {
                                    pickedChapter = if (isSelected) null else chapter
                                    selectedSubject = chapter.subject
                                    selectedClass = chapter.classLevel
                                    hasUserEdited = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Ch ${chapter.chapterNo}: ${chapter.title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Class ${chapter.classLevel} • ${chapter.unitName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected chapter",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (pickedChapter != null) {
                        val ch = pickedChapter!!
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { openExternalUrl(ch.directPdfUrl) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("NCERT EN", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(ch.directHindiPdfUrl) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("NCERT HI", maxLines = 1)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = topicDraft,
                        onValueChange = {
                            topicDraft = it
                            hasUserEdited = true
                        },
                        label = { Text("Topic / focus instruction (optional)") },
                        placeholder = { Text("e.g. Meristematic tissue location & NEET traps") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ncert_topic_input"),
                    )
                }

                // Always-visible sticky Set summary + button (never hidden below chapter list!)
                val selectionSummary = buildString {
                    if (selectedClass == 11 || selectedClass == 12) {
                        append("Class $selectedClass • ")
                    } else {
                        append("Class 11 & 12 • ")
                    }
                    append(selectedSubject.label)
                    pickedChapter?.let { append(" • Ch ${it.chapterNo}: ${it.title}") }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = selectionSummary,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Button(
                    onClick = { saveAndDismiss(force = true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("ncert_connect_chapter_button"),
                ) {
                    Text(
                        text = if (pickedChapter != null) {
                            "Set Chapter in AI Mentor"
                        } else {
                            "Set Subject & Class in AI Mentor"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                // Tab 2: Attach downloaded NCERT PDF and extract page text on-device
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                        enabled = !currentContext.isExtracting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ncert_pick_pdf_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (currentContext.pdfUri == null) {
                                "Pick Downloaded NCERT PDF"
                            } else {
                                "Change PDF (${currentContext.pdfName ?: "Selected"})"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = "Tip: Download any free official PDF from ncert.nic.in (or tap NCERT EN/HI in Chapter tab), then pick it here. Text is scanned privately on your phone (English & Hindi).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (currentContext.pdfUri != null) {
                        val maxPage = currentContext.totalPages.coerceAtLeast(1)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Select Page Range (max $MAX_CHAT_PDF_RANGE pages • Total: $maxPage)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Start Page", style = MaterialTheme.typography.bodyMedium)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val next = (startPageDraft - 1).coerceAtLeast(1)
                                                startPageDraft = next
                                                if (endPageDraft < next) endPageDraft = next
                                            },
                                            enabled = startPageDraft > 1 && !currentContext.isExtracting,
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease start page")
                                        }
                                        Text(
                                            text = "$startPageDraft",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp),
                                        )
                                        IconButton(
                                            onClick = {
                                                val next = (startPageDraft + 1).coerceAtMost(maxPage)
                                                startPageDraft = next
                                                if (endPageDraft < next) endPageDraft = next
                                                if (endPageDraft > next + MAX_CHAT_PDF_RANGE - 1) {
                                                    endPageDraft = next + MAX_CHAT_PDF_RANGE - 1
                                                }
                                            },
                                            enabled = startPageDraft < maxPage && !currentContext.isExtracting,
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase start page")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("End Page", style = MaterialTheme.typography.bodyMedium)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                endPageDraft = (endPageDraft - 1).coerceAtLeast(startPageDraft)
                                            },
                                            enabled = endPageDraft > startPageDraft && !currentContext.isExtracting,
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease end page")
                                        }
                                        Text(
                                            text = "$endPageDraft",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp),
                                        )
                                        IconButton(
                                            onClick = {
                                                val limit = minOf(maxPage, startPageDraft + MAX_CHAT_PDF_RANGE - 1)
                                                endPageDraft = (endPageDraft + 1).coerceAtMost(limit)
                                            },
                                            enabled = endPageDraft < minOf(maxPage, startPageDraft + MAX_CHAT_PDF_RANGE - 1) && !currentContext.isExtracting,
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase end page")
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onScanPageRange(startPageDraft, endPageDraft) },
                                    enabled = !currentContext.isExtracting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ncert_scan_page_button"),
                                ) {
                                    if (currentContext.isExtracting) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Scanning page text on phone...")
                                    } else {
                                        val label = if (startPageDraft == endPageDraft) {
                                            "Scan Page $startPageDraft"
                                        } else {
                                            "Scan Pages $startPageDraft–$endPageDraft"
                                        }
                                        Text(label)
                                    }
                                }
                            }
                        }

                        if (!currentContext.extractionError.isNullOrBlank()) {
                            Text(
                                text = currentContext.extractionError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        if (currentContext.hasPdfText) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Connected: ${currentContext.pageLabel} • ${currentContext.lineCount} lines${if (currentContext.detectedHindi) " (Hindi OCR)" else ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = currentContext.extractedText.take(320) +
                                            if (currentContext.extractedText.length > 320) "..." else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = topicDraft,
                            onValueChange = { topicDraft = it },
                            label = { Text("Focus prompt / topic (optional)") },
                            placeholder = { Text("e.g. Only explain Fig 6.2 or quiz me line by line") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Button(
                            onClick = {
                                onUpdateTopic(topicDraft.trim())
                                onDismiss()
                            },
                            enabled = !currentContext.isExtracting && (currentContext.hasPdfText || topicDraft.isNotBlank()),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ncert_use_pdf_in_chat_button"),
                        ) {
                            Text("Start Studying in Chat")
                        }
                    }
                }
            }

            if (currentContext.isActive) {
                TextButton(
                    onClick = {
                        hasUserEdited = false
                        onClearContext()
                        onDismiss()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp),
                ) {
                    Text("Disconnect NCERT from Chat", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
