package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookmarkKind
import com.example.data.DrillAttempt
import com.example.data.ErrorCategory
import com.example.data.NeetSubject
import com.example.data.RevisionBookmark
import com.example.data.SpacedReviewItem
import com.example.ui.components.FormattedProfessorText
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessEmeraldContainer

@Composable
fun NotebookScreen(
    bookmarks: List<RevisionBookmark>,
    drillAttempts: List<DrillAttempt>,
    onToggleMastered: (RevisionBookmark) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onAddCustomBookmark: (String, NeetSubject, String, BookmarkKind, String, String?, String?) -> Unit,
    modifier: Modifier = Modifier,
    spacedReviews: List<SpacedReviewItem> = emptyList(),
    onGradeSpacedReview: (String, Int) -> Unit = { _, _ -> },
    onTagErrorCategory: (String, ErrorCategory) -> Unit = { _, _ -> },
) {
    var selectedKind by remember { mutableStateOf<BookmarkKind?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var mistakeSearchQuery by remember { mutableStateOf("") }
    var mistakeSubjectFilter by remember { mutableStateOf<NeetSubject?>(null) }
    var mistakeCategoryFilter by remember { mutableStateOf<ErrorCategory?>(null) }
    var mistakesOnly by remember { mutableStateOf(false) }
    var showAllLogs by remember { mutableStateOf(false) }

    val filtered = remember(bookmarks, selectedKind) {
        if (selectedKind == null) bookmarks else bookmarks.filter { it.kindEnum == selectedKind }
    }
    val dueReviews = remember(spacedReviews) {
        spacedReviews.filter { it.isDue }
    }
    val wrongAttempts = remember(drillAttempts) {
        drillAttempts.filter { !it.correct }
    }
    val hasActiveLogFilter = mistakeSearchQuery.isNotBlank() ||
        mistakeSubjectFilter != null ||
        mistakeCategoryFilter != null ||
        mistakesOnly
    val filteredAttempts = remember(
        drillAttempts,
        mistakeSearchQuery,
        mistakeSubjectFilter,
        mistakeCategoryFilter,
        mistakesOnly,
    ) {
        val q = mistakeSearchQuery.trim()
        drillAttempts.filter { att ->
            if (mistakesOnly && att.correct) return@filter false
            if (mistakeSubjectFilter != null && att.subjectEnum != mistakeSubjectFilter) return@filter false
            if (mistakeCategoryFilter != null) {
                if (att.correct) return@filter false
                val cat = att.errorCategoryEnum ?: ErrorCategory.CONCEPT_GAP
                if (cat != mistakeCategoryFilter) return@filter false
            }
            if (q.isNotEmpty()) {
                val matches = att.questionText.contains(q, ignoreCase = true) ||
                    att.chapter.contains(q, ignoreCase = true) ||
                    att.subjectEnum.label.contains(q, ignoreCase = true) ||
                    (att.errorCategoryEnum?.label?.contains(q, ignoreCase = true) == true)
                if (!matches) return@filter false
            }
            true
        }
    }
    val displayedAttempts = remember(filteredAttempts, hasActiveLogFilter, showAllLogs) {
        when {
            showAllLogs -> filteredAttempts
            hasActiveLogFilter -> filteredAttempts.take(40)
            else -> filteredAttempts.take(12)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Revision Notebook",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = "${bookmarks.count { it.mastered }} of ${bookmarks.size} items mastered • Saved locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedKind == null,
                                onClick = { selectedKind = null },
                                label = { Text("All (${bookmarks.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                        items(BookmarkKind.entries) { kind ->
                            FilterChip(
                                selected = selectedKind == kind,
                                onClick = { selectedKind = kind },
                                label = { Text(kind.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                            )
                        }
                    }
                }
            }

            // 1-3-7-21 Day Spaced Repetition Queue
            if (dueReviews.isNotEmpty()) {
                item {
                    SpacedReviewQueueCard(
                        item = dueReviews.first(),
                        totalDue = dueReviews.size,
                        onGrade = { quality -> onGradeSpacedReview(dueReviews.first().id, quality) },
                    )
                }
            }

            // Mistake Bank Error Category Analytics
            if (wrongAttempts.isNotEmpty()) {
                item {
                    ErrorAnalyticsCard(wrongAttempts = wrongAttempts)
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_notebook_1797751754277),
                                contentDescription = stringResource(R.string.cd_empty_notebook),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(160.dp)
                                    .clip(RoundedCornerShape(18.dp)),
                            )
                            Text(
                                text = "Your NCERT Vault is Empty",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "Bookmark tricky traps, 10-second shortcuts, and solved doubts from Mentor or Drill — or tap + to add your own.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    BookmarkCard(
                        bookmark = item,
                        onToggleMastered = { onToggleMastered(item) },
                        onDelete = { onDeleteBookmark(item.id) },
                    )
                }
            }

            if (drillAttempts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Mistake & Drill Log",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${filteredAttempts.size} / ${drillAttempts.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        OutlinedTextField(
                            value = mistakeSearchQuery,
                            onValueChange = { mistakeSearchQuery = it },
                            placeholder = { Text("Search chapter, question, error…") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search mistakes",
                                )
                            },
                            trailingIcon = {
                                if (mistakeSearchQuery.isNotBlank()) {
                                    IconButton(onClick = { mistakeSearchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Clear search",
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mistake_search_input"),
                        )

                        // Subject + Mistakes-only filter row
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = mistakesOnly,
                                    onClick = { mistakesOnly = !mistakesOnly },
                                    label = { Text("Wrong Only (${wrongAttempts.size})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                    ),
                                    modifier = Modifier.testTag("mistake_filter_wrong_only"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = mistakeSubjectFilter == null,
                                    onClick = { mistakeSubjectFilter = null },
                                    label = { Text("All Subj") },
                                )
                            }
                            items(NeetSubject.coreSubjects) { subj ->
                                FilterChip(
                                    selected = mistakeSubjectFilter == subj,
                                    onClick = {
                                        mistakeSubjectFilter = if (mistakeSubjectFilter == subj) null else subj
                                    },
                                    label = { Text(subj.shortLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            }
                        }

                        // Error Category filter row
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = mistakeCategoryFilter == null,
                                    onClick = { mistakeCategoryFilter = null },
                                    label = { Text("All Errors") },
                                )
                            }
                            items(ErrorCategory.entries) { cat ->
                                FilterChip(
                                    selected = mistakeCategoryFilter == cat,
                                    onClick = {
                                        mistakeCategoryFilter = if (mistakeCategoryFilter == cat) null else cat
                                    },
                                    label = { Text(cat.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    ),
                                )
                            }
                        }
                    }
                }
                if (displayedAttempts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "No matching attempts found",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                TextButton(
                                    onClick = {
                                        mistakeSearchQuery = ""
                                        mistakeSubjectFilter = null
                                        mistakeCategoryFilter = null
                                        mistakesOnly = false
                                    },
                                ) {
                                    Text("Reset Filters")
                                }
                            }
                        }
                    }
                }
                items(displayedAttempts, key = { it.id }) { att ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (att.correct) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                    contentDescription = if (att.correct) "Correct" else "Incorrect",
                                    tint = if (att.correct) SuccessEmerald else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${att.subjectEnum.shortLabel} • ${att.chapter}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = att.questionText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${att.selectedOption}/${att.correctOption}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (att.correct) SuccessEmerald else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (!att.correct) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(ErrorCategory.entries) { cat ->
                                        val selected = att.errorCategoryEnum == cat
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onTagErrorCategory(att.id, cat) },
                                            label = { Text(cat.shortLabel) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (filteredAttempts.size > displayedAttempts.size) {
                    item {
                        TextButton(
                            onClick = { showAllLogs = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Show all ${filteredAttempts.size} attempts")
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_note_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add revision note")
        }
    }

    if (showAddDialog) {
        AddNoteDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, subject, chapter, kind, content, ncertRef, trick ->
                onAddCustomBookmark(title, subject, chapter, kind, content, ncertRef, trick)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun BookmarkCard(
    bookmark: RevisionBookmark,
    onToggleMastered: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        onClick = { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (bookmark.mastered) SuccessEmerald.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleMastered) {
                    Icon(
                        imageVector = if (bookmark.mastered) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = stringResource(R.string.cd_toggle_mastered),
                        tint = if (bookmark.mastered) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${bookmark.subjectEnum.shortLabel} • ${bookmark.kindEnum.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = bookmark.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!bookmark.trick.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp).padding(top = 1.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = bookmark.trick,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    if (!bookmark.ncertRef.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = bookmark.ncertRef,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    FormattedProfessorText(markdown = bookmark.content)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddNoteDialog(
    onDismiss: () -> Unit,
    onSave: (String, NeetSubject, String, BookmarkKind, String, String?, String?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var trick by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var kind by remember { mutableStateOf(BookmarkKind.TRAP) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Revision Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NeetSubject.coreSubjects) { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = s },
                            label = { Text(s.shortLabel) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BookmarkKind.entries) { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("NCERT Chapter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Concept / Trap Detail") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = trick,
                    onValueChange = { trick = it },
                    label = { Text("10-Sec Trick (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title.ifBlank { "Untitled Note" },
                        subject,
                        chapter.ifBlank { "NCERT" },
                        kind,
                        content.ifBlank { title },
                        null,
                        trick.takeIf { it.isNotBlank() },
                    )
                },
                enabled = title.isNotBlank() || content.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SpacedReviewQueueCard(
    item: SpacedReviewItem,
    totalDue: Int,
    onGrade: (Int) -> Unit,
) {
    var revealed by remember(item.id) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SPACED REVISION DUE • $totalDue LEFT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Step ${item.intervalDays}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(item.prompt, style = MaterialTheme.typography.bodyMedium)
            if (revealed) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.answer, style = MaterialTheme.typography.bodySmall)
                        if (item.trick.isNotBlank()) {
                            Text("Trick: ${item.trick}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onGrade(0) }, modifier = Modifier.weight(1f)) {
                        Text("Again (1d)", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { onGrade(1) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Good")
                    }
                    Button(onClick = { onGrade(2) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Easy")
                    }
                }
            } else {
                Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Show Answer")
                }
            }
        }
    }
}

@Composable
private fun ErrorAnalyticsCard(wrongAttempts: List<DrillAttempt>) {
    val counts = remember(wrongAttempts) {
        ErrorCategory.entries.associateWith { cat ->
            wrongAttempts.count { (it.errorCategoryEnum ?: ErrorCategory.CONCEPT_GAP) == cat }
        }
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "MISTAKE BANK • ${wrongAttempts.size} ERRORS ANALYZED",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                counts.forEach { (cat, count) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (count > 0) SuccessEmeraldContainer.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
