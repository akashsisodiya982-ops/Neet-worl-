package com.example.ui.components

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FullNtaSyllabus
import com.example.data.NcertChapterItem
import com.example.data.NeetSubject
import com.example.ui.theme.BiologyAccent
import com.example.ui.theme.ChemistryAccent
import com.example.ui.theme.PhysicsAccent

/**
 * Reusable full Class 11 & 12 NTA/NCERT syllabus selector supporting Subject filter,
 * Class 11 / Class 12 filter, live search, and single or multi-chapter selection.
 */
@Composable
fun SyllabusPickerSection(
    selectedSubject: NeetSubject,
    onSelectSubject: (NeetSubject) -> Unit,
    selectedClassLevel: Int?,
    onSelectClassLevel: (Int?) -> Unit,
    selectedChapterIds: Set<String>,
    onToggleChapter: (NcertChapterItem) -> Unit,
    onClearChapters: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectAllVisible: (List<NcertChapterItem>) -> Unit = {},
    multiSelect: Boolean = true,
    allowAllSubjects: Boolean = true,
) {
    var searchQuery by remember { mutableStateOf("") }

    val subjectOptions = remember(allowAllSubjects) {
        if (allowAllSubjects) {
            listOf(NeetSubject.GENERAL, NeetSubject.PHYSICS, NeetSubject.CHEMISTRY, NeetSubject.BIOLOGY)
        } else {
            NeetSubject.coreSubjects
        }
    }

    val visibleChapters = remember(selectedSubject, selectedClassLevel, searchQuery) {
        val q = searchQuery.trim().lowercase()
        FullNtaSyllabus.allChapters.filter { ch ->
            val matchSubj = selectedSubject == NeetSubject.GENERAL || ch.subject == selectedSubject
            val matchClass = selectedClassLevel == null || ch.classLevel == selectedClassLevel
            val matchQuery = q.isBlank() ||
                ch.title.lowercase().contains(q) ||
                ch.unitName.lowercase().contains(q) ||
                ch.subject.label.lowercase().contains(q)
            matchSubj && matchClass && matchQuery
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Subject chips
        Text(
            text = "SUBJECT",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(subjectOptions) { subj ->
                FilterChip(
                    selected = selectedSubject == subj,
                    onClick = { onSelectSubject(subj) },
                    label = { Text(if (subj == NeetSubject.GENERAL) "Full PCB (All)" else subj.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("syllabus_subject_${subj.name.lowercase()}"),
                )
            }
        }

        // Class 11 / 12 filter row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(null to "Class 11 & 12", 11 to "Class 11", 12 to "Class 12").forEach { (lvl, label) ->
                FilterChip(
                    selected = selectedClassLevel == lvl,
                    onClick = { onSelectClassLevel(lvl) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.testTag("syllabus_class_${lvl ?: "all"}"),
                )
            }
        }

        // Search input across all Class 11 & 12 chapters
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                    }
                }
            },
            placeholder = {
                Text(
                    text = "Search all ${FullNtaSyllabus.allChapters.size} Class 11 & 12 chapters...",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("syllabus_search_input"),
        )

        // Count + Quick actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (selectedChapterIds.isEmpty()) {
                    "Showing ${visibleChapters.size} chapters • All high-yield (no filter)"
                } else {
                    "${selectedChapterIds.size} chapter${if (selectedChapterIds.size > 1) "s" else ""} selected (${visibleChapters.size} shown)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (multiSelect && visibleChapters.isNotEmpty()) {
                TextButton(
                    onClick = { onSelectAllVisible(visibleChapters) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("All", style = MaterialTheme.typography.labelSmall)
                }
            }
            if (selectedChapterIds.isNotEmpty()) {
                TextButton(
                    onClick = onClearChapters,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Scrollable compact checklist of Class 11 & 12 chapters
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
        ) {
            if (visibleChapters.isEmpty()) {
                Text(
                    text = "No chapter matches \"$searchQuery\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(visibleChapters, key = { it.id }) { ch ->
                        val selected = ch.id in selectedChapterIds
                        val subjAccent = when (ch.subject) {
                            NeetSubject.PHYSICS -> PhysicsAccent
                            NeetSubject.CHEMISTRY -> ChemistryAccent
                            NeetSubject.BIOLOGY -> BiologyAccent
                            NeetSubject.GENERAL -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            onClick = { onToggleChapter(ch) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                width = if (selected) 1.2.dp else 0.5.dp,
                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chapter_pick_${ch.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (selected) "Selected" else "Select chapter",
                                    tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${ch.subject.shortLabel} • Class ${ch.classLevel} • Ch ${ch.chapterNo} • ${ch.unitName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subjAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
