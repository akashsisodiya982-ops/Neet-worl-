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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.admin.StudentAiModelOption
import com.example.data.MultiAiRouterClient
import com.example.data.StudentAiCatalogResult
import com.example.data.StudentModelTestResult
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TrapAmberBright
import kotlinx.coroutines.launch

private val TaskFilterOptions = listOf(
    "ALL" to "All Tasks",
    "Physics" to "Physics Numericals",
    "Hindi" to "Hindi & Chem",
    "Fast" to "Fast Doubts",
    "Photos" to "Photos/Diagrams",
    "Deep" to "Deep Concepts",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiModelSelectorSheet(
    onDismiss: () -> Unit,
    onModelSelected: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedId by MultiAiRouterClient.selectedModelId.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var loadingCatalog by remember { mutableStateOf(true) }
    var catalog by remember { mutableStateOf<StudentAiCatalogResult?>(null) }
    var selectedTaskFilter by remember { mutableStateOf("ALL") }
    var testingModelId by remember { mutableStateOf<String?>(null) }
    val testResults = remember { mutableStateMapOf<String, StudentModelTestResult>() }

    fun loadCatalog() {
        loadingCatalog = true
        scope.launch {
            catalog = MultiAiRouterClient.fetchStudentModels()
            loadingCatalog = false
        }
    }

    LaunchedEffect(Unit) {
        MultiAiRouterClient.ensurePrefsLoaded(context)
        loadCatalog()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Choose & Test AI Model",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Pick manually or keep Auto • Only free models allowed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { loadCatalog() },
                    enabled = !loadingCatalog,
                    modifier = Modifier.testTag("ai_selector_refresh_button"),
                ) {
                    if (loadingCatalog) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh AI models")
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ai_selector_close_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close model selector")
                }
            }

            // Quick task guide filter chips so students don't get confused
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TaskFilterOptions) { (key, label) ->
                    FilterChip(
                        selected = selectedTaskFilter == key,
                        onClick = { selectedTaskFilter = key },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            val allModels = catalog?.models.orEmpty()
            val filteredModels = remember(allModels, selectedTaskFilter) {
                val base = if (selectedTaskFilter == "ALL") {
                    allModels
                } else {
                    allModels.filter {
                        it.bestFor.contains(selectedTaskFilter, ignoreCase = true) ||
                            it.taskHint.contains(selectedTaskFilter, ignoreCase = true)
                    }
                }
                // Put READY/configured models first so students immediately see working choices
                base.sortedWith(
                    compareByDescending<StudentAiModelOption> { it.configured && it.enabled && !it.inCooldown }
                        .thenByDescending { it.enabled }
                        .thenBy { it.displayName }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Recommended Auto Mode Card
                item(key = "auto_mode") {
                    val isAuto = selectedId == "auto" || selectedId.isBlank()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAuto) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (isAuto) 1.5.dp else 1.dp,
                            color = if (isAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        onClick = {
                            MultiAiRouterClient.selectModel(context, "auto")
                            onModelSelected("auto")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_model_auto_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isAuto) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Auto Free AI (Recommended)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = SuccessEmerald.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "BEST PICK",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Best for all NEET tasks: automatically picks the fastest live model (Gemini, Groq, OpenRouter :free) and switches instantly if one hits its daily limit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // ElevenLabs Free Voice Status Row
                catalog?.let { cat ->
                    item(key = "elevenlabs_status") {
                        val active = cat.elevenLabsConfigured && cat.elevenLabsEnabled && cat.elevenLabsRemainingChars > 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Voice: ElevenLabs Free Tier",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (active) {
                                            "Ready • ${cat.elevenLabsRemainingChars} / ${cat.elevenLabsMonthlyLimit} free chars left this month"
                                        } else {
                                            "${cat.elevenLabsStatusLabel} • Using free built-in Android voice"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (loadingCatalog && allModels.isEmpty()) {
                    item(key = "loading_models") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Loading live models & task tips...")
                        }
                    }
                } else if (catalog?.ok == false) {
                    item(key = "catalog_error") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = catalog?.error.orEmpty().ifBlank { "Unable to fetch live model list right now. Auto Free AI & Gemini remain active." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                items(filteredModels, key = { it.id }) { option ->
                    StudentModelOptionCard(
                        option = option,
                        isSelected = selectedId == option.id,
                        isTesting = testingModelId == option.id,
                        testResult = testResults[option.id],
                        onSelect = {
                            MultiAiRouterClient.selectModel(context, option.id)
                            onModelSelected(option.id)
                        },
                        onTest = {
                            testingModelId = option.id
                            scope.launch {
                                val res = MultiAiRouterClient.testStudentModel(option.provider, option.model)
                                testResults[option.id] = res
                                testingModelId = null
                            }
                        },
                    )
                }

                if (!loadingCatalog && filteredModels.isEmpty() && allModels.isNotEmpty()) {
                    item(key = "empty_filter") {
                        Text(
                            text = "No models match this task filter. Tap 'All Tasks' above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentModelOptionCard(
    option: StudentAiModelOption,
    isSelected: Boolean,
    isTesting: Boolean,
    testResult: StudentModelTestResult?,
    onSelect: () -> Unit,
    onTest: () -> Unit,
) {
    val statusColor = when (option.statusLabel) {
        "READY" -> SuccessEmerald
        "LIMIT WAIT" -> TrapAmberBright
        "PAUSED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    val canUse = option.configured && option.enabled && !option.inCooldown && option.remainingToday > 0

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = option.model,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.16f)) {
                    Text(
                        text = option.statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // Smart Task Recommendation Chip so student isn't confused
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                ) {
                    Text(
                        text = "Best for: ${option.bestFor}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                if (option.dailyFreeLimit > 0) {
                    Text(
                        text = "${option.remainingToday}/${option.dailyFreeLimit} free left",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (option.taskHint.isNotBlank()) {
                Text(
                    text = option.taskHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (testResult != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (testResult.ok) SuccessEmerald.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (testResult.ok) {
                            "Live test OK (${testResult.latencyMs}ms): \"${testResult.replyPreview}\""
                        } else {
                            "Test failed: ${testResult.errorMessage}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (testResult.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onTest,
                    enabled = !isTesting,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_model_test_${option.provider}"),
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isTesting) "Testing..." else "Test Model")
                }

                Button(
                    onClick = onSelect,
                    enabled = isSelected || canUse,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_model_select_${option.provider}"),
                ) {
                    Text(
                        text = when {
                            isSelected -> "Selected"
                            canUse -> "Use Model"
                            option.statusLabel == "PAUSED" -> "Paused"
                            option.statusLabel == "NEEDS KEY" -> "Not Active"
                            else -> "Wait Reset"
                        }
                    )
                }
            }
        }
    }
}
