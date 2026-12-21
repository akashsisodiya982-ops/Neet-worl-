package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FormulaVaultData
import com.example.data.NeetSubject
import com.example.data.ReaderVoiceLanguage
import com.example.data.TeachingLanguage
import com.example.data.VaultCardItem
import com.example.data.VaultEntryKind
import com.example.ui.theme.BiologyAccent
import com.example.ui.theme.ChemistryAccent
import com.example.ui.theme.PhysicsAccent
import com.example.util.NeetVoiceEngine
import com.example.viewmodel.Loadable
import com.example.viewmodel.MasteryViewModel

/**
 * Searchable pocket vault containing curated offline-ready NCERT Physics formulas,
 * Organic/Inorganic named reactions, and Biology high-yield ratios/facts —
 * plus live AI card generation, voice audio recap, and 1-tap Spaced Queue saving.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormulaVaultSheet(
    activeLanguage: TeachingLanguage,
    masteryVm: MasteryViewModel,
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

    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf(NeetSubject.GENERAL) }
    var selectedKind by remember { mutableStateOf<VaultEntryKind?>(null) }
    var speakingCardId by remember { mutableStateOf<String?>(null) }

    val aiCards by masteryVm.vaultCustomCards.collectAsStateWithLifecycle()
    val aiLoadState by masteryVm.vaultGenerateState.collectAsStateWithLifecycle()

    val allCards = remember(aiCards) { aiCards + FormulaVaultData.builtInCards }
    val filteredCards = remember(allCards, searchQuery, selectedSubject, selectedKind) {
        val q = searchQuery.trim().lowercase()
        allCards.filter { item ->
            val matchSubj = selectedSubject == NeetSubject.GENERAL || item.subject == selectedSubject
            val matchKind = selectedKind == null || item.kind == selectedKind
            val matchQuery = q.isBlank() ||
                item.title.lowercase().contains(q) ||
                item.chapter.lowercase().contains(q) ||
                item.expression.lowercase().contains(q) ||
                item.unitsOrReagent.lowercase().contains(q) ||
                item.trick.lowercase().contains(q)
            matchSubj && matchKind && matchQuery
        }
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
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Functions,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(8.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Formula & Reaction Vault",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${filteredCards.size} pocket cards • Offline ready + AI expand",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        voiceEngine.stop()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("close_formula_vault_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Formula Vault")
                }
            }

            // Search + AI Expand row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                            text = "Search Aldol, Nernst, Ohm, ECG...",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("formula_vault_search_input"),
                )
                Button(
                    onClick = {
                        val topic = searchQuery.trim().ifBlank {
                            if (selectedSubject == NeetSubject.GENERAL) "High-yield NEET formulas and reactions"
                            else "${selectedSubject.label} high-yield formulas"
                        }
                        masteryVm.generateMoreVaultCards(topic, selectedSubject, activeLanguage)
                    },
                    enabled = aiLoadState !is Loadable.Loading,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("formula_vault_ai_generate_button"),
                ) {
                    if (aiLoadState is Loadable.Loading) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI Add")
                    }
                }
            }

            if (aiLoadState is Loadable.Error) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = (aiLoadState as Loadable.Error).message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Subject + Kind chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NeetSubject.entries) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("vault_subject_${subj.name.lowercase()}"),
                    )
                }
                items(VaultEntryKind.entries) { kind ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = { selectedKind = if (selectedKind == kind) null else kind },
                        leadingIcon = if (kind == VaultEntryKind.REACTION) {
                            { Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else null,
                        label = { Text(kind.label) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (filteredCards.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No offline card matches \"$searchQuery\".",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Tap AI Add above to generate 5 pocket cards instantly!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(filteredCards, key = { it.id }) { card ->
                        VaultCardRow(
                            card = card,
                            isSpeakingThis = isSpeaking && speakingCardId == card.id,
                            onToggleSpeak = {
                                if (isSpeaking && speakingCardId == card.id) {
                                    voiceEngine.stop()
                                    speakingCardId = null
                                } else {
                                    speakingCardId = card.id
                                    val spoken = buildString {
                                        append(card.title).append(". ")
                                        append(card.expression.replace("|", ". ").replace("→", " gives "))
                                        if (card.trick.isNotBlank()) append(". Trick: ").append(card.trick)
                                        if (card.trapNote.isNotBlank()) append(". Watch out: ").append(card.trapNote)
                                    }
                                    voiceEngine.speakExplanation(spoken, voiceLang) {
                                        speakingCardId = null
                                    }
                                }
                            },
                            onSaveToSpacedQueue = {
                                masteryVm.addVaultCardToSpacedQueue(card)
                                onShowMessage("Added \"${card.title}\" to 1–3–7–21 Revision Queue!")
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultCardRow(
    card: VaultCardItem,
    isSpeakingThis: Boolean,
    onToggleSpeak: () -> Unit,
    onSaveToSpacedQueue: () -> Unit,
) {
    val accent = when (card.subject) {
        NeetSubject.PHYSICS -> PhysicsAccent
        NeetSubject.CHEMISTRY -> ChemistryAccent
        NeetSubject.BIOLOGY -> BiologyAccent
        NeetSubject.GENERAL -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, if (isSpeakingThis) accent else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "${card.subject.shortLabel} • ${card.kind.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onToggleSpeak) {
                    Icon(
                        imageVector = if (isSpeakingThis) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isSpeakingThis) "Stop audio" else "Listen to ${card.title}",
                        tint = accent,
                    )
                }
                IconButton(onClick = onSaveToSpacedQueue) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = "Save ${card.title} to spaced repetition queue",
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = card.chapter,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = card.expression,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }

            if (card.unitsOrReagent.isNotBlank()) {
                Text(
                    text = card.unitsOrReagent,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (card.trick.isNotBlank()) {
                Text(
                    text = "Trick: ${card.trick}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium,
                )
            }

            if (card.trapNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = card.trapNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}
