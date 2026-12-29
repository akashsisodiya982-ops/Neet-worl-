package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.RemoteAppConfig
import com.example.data.FullNtaSyllabus
import com.example.data.GeneratedLabSimulation
import com.example.data.NeetSubject
import com.example.data.VirtualLabAiEngine
import com.example.data.VirtualLabAiResult
import com.example.ui.theme.BiologyAccent
import com.example.ui.theme.ChemistryAccent
import com.example.ui.theme.PhysicsAccent
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TrapAmberBright
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VirtualLabAiPanel(
    isHindi: Boolean,
    remoteConfig: RemoteAppConfig,
    onOpenRecharge: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedSubject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var selectedClass by remember { mutableIntStateOf(11) }
    val chapters = remember(selectedSubject, selectedClass) {
        FullNtaSyllabus.allChapters.filter { it.subject == selectedSubject && it.classLevel == selectedClass }
    }
    var selectedChapterId by remember(chapters) { mutableStateOf(chapters.firstOrNull()?.id.orEmpty()) }
    val activeChapter = remember(chapters, selectedChapterId) {
        chapters.firstOrNull { it.id == selectedChapterId } ?: chapters.firstOrNull()
    }
    var topicInput by remember { mutableStateOf("") }
    var chapterDropdownOpen by remember { mutableStateOf(false) }

    var isGenerating by remember { mutableStateOf(false) }
    var usedToday by remember { mutableIntStateOf(VirtualLabAiEngine.getUsedToday(context)) }
    val dailyLimit = remoteConfig.aiVirtualLabDailyFreeLimit
    val featureEnabled = remoteConfig.features.aiVirtualLab && remoteConfig.features.geminiDirect

    var latestResult by remember { mutableStateOf<VirtualLabAiResult?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Quota & selector header card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "AI इंटरएक्टिव लैब जनरेटर" else "AI Interactive Experiment Lab",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isHindi) "Subject → Class → Chapter → Topic चुनें" else "Pick Subject, Class, Chapter & Topic for live animation",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (!featureEnabled || usedToday >= dailyLimit) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = if (!featureEnabled) "PAUSED" else "$usedToday/$dailyLimit Free",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // Subject chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(NeetSubject.BIOLOGY, NeetSubject.CHEMISTRY, NeetSubject.PHYSICS)) { subj ->
                        val col = when (subj) {
                            NeetSubject.BIOLOGY -> BiologyAccent
                            NeetSubject.CHEMISTRY -> ChemistryAccent
                            else -> PhysicsAccent
                        }
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = col,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }

                // Class chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(11, 12).forEach { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { selectedClass = cls },
                            label = { Text("Class $cls") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }

                // Chapter dropdown
                ExposedDropdownMenuBox(
                    expanded = chapterDropdownOpen,
                    onExpandedChange = { chapterDropdownOpen = !chapterDropdownOpen },
                ) {
                    OutlinedTextField(
                        value = activeChapter?.let { "Ch ${it.chapterNo}: ${it.title}" } ?: "Select chapter",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (isHindi) "अध्याय (Chapter)" else "Chapter") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = chapterDropdownOpen) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = chapterDropdownOpen,
                        onDismissRequest = { chapterDropdownOpen = false },
                    ) {
                        chapters.forEach { ch ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Ch ${ch.chapterNo}: ${ch.title}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                onClick = {
                                    selectedChapterId = ch.id
                                    chapterDropdownOpen = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = topicInput,
                    onValueChange = { topicInput = it.take(120) },
                    label = { Text(if (isHindi) "खास टॉपिक (जैसे: Action Potential, SN2, Doppler)" else "Topic (e.g., Action Potential, SN2, Doppler)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("virtual_lab_topic_input"),
                )

                Button(
                    onClick = {
                        val ch = activeChapter ?: return@Button
                        isGenerating = true
                        latestResult = null
                        scope.launch {
                            val res = VirtualLabAiEngine.generateSimulation(
                                context = context,
                                subject = selectedSubject,
                                classLevel = selectedClass,
                                chapterTitle = ch.title,
                                topic = topicInput.trim(),
                                isHindi = isHindi,
                                remoteConfig = remoteConfig,
                            )
                            latestResult = res
                            usedToday = VirtualLabAiEngine.getUsedToday(context)
                            isGenerating = false
                        }
                    },
                    enabled = !isGenerating && activeChapter != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("virtual_lab_generate_button"),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isHindi) "3D मॉडल व एनिमेशन तैयार हो रहा है..." else "Building interactive lab...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isHindi) "AI एनिमेशन व वर्कफ़्लो बनाएँ" else "Generate AI Interactive Lab")
                    }
                }
            }
        }

        // Dynamic result states
        when (val result = latestResult) {
            VirtualLabAiResult.PausedByAdmin -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isHindi) "AI लैब अभी अस्थायी रूप से बंद है" else "AI Lab Temporarily Paused",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = if (isHindi) {
                                    "Admin ने डेली कोटा सुरक्षित रखने के लिए इसे अभी पॉज़ रखा है। बाकी सभी 3D Biology, Chemistry व Physics मॉडल 100% फ्री चलते रहेंगे!"
                                } else {
                                    "Paused by Admin to protect free daily quota. All built-in 3D Biology, Chemistry & Physics models stay active!"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
            is VirtualLabAiResult.LimitReached -> {
                RechargeRequiredCard(
                    isHindi = isHindi,
                    usedToday = result.usedToday,
                    dailyLimit = result.dailyLimit,
                    onOpenRecharge = onOpenRecharge,
                )
            }
            is VirtualLabAiResult.Error -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
            is VirtualLabAiResult.Success -> {
                GeneratedSimulationCard(sim = result.simulation, isHindi = isHindi)
            }
            null -> {
                if (!featureEnabled) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isHindi) "AI लैब अभी बंद है — ऊपर Biology, Chemistry 3D और Physics टैब का उपयोग करें।" else "AI generator is currently paused by Admin. Explore the 3D Biology, Chemistry & Physics labs above!",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else if (usedToday >= dailyLimit && dailyLimit > 0) {
                    RechargeRequiredCard(
                        isHindi = isHindi,
                        usedToday = usedToday,
                        dailyLimit = dailyLimit,
                        onOpenRecharge = onOpenRecharge,
                    )
                }
            }
        }
    }
}

@Composable
private fun RechargeRequiredCard(
    isHindi: Boolean,
    usedToday: Int,
    dailyLimit: Int,
    onOpenRecharge: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = BorderStroke(1.5.dp, TrapAmberBright),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("virtual_lab_recharge_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    text = if (isHindi) "आज की फ्री लिमिट पूरी हो गई ($usedToday/$dailyLimit)" else "Daily Free Limit Reached ($usedToday/$dailyLimit)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            Text(
                text = if (isHindi) {
                    "आज का फ्री Gemini AI कोटा समाप्त हो चुका है। लगातार अनलिमिटेड AI स्टडी जारी रखने के लिए अपना रिचार्ज / Pro प्लान देखें या कल कोटा रीसेट होने का इंतज़ार करें।"
                } else {
                    "Today's free AI Lab quota is used up. Recharge / upgrade your Prof. NEET Pro plan for uninterrupted access, or come back tomorrow when the free daily quota resets."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Button(
                onClick = onOpenRecharge,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("virtual_lab_recharge_button"),
            ) {
                Text(if (isHindi) "रिचार्ज / Pro प्लान देखें" else "View Recharge / Pro Plan")
            }
        }
    }
}

@Composable
private fun GeneratedSimulationCard(
    sim: GeneratedLabSimulation,
    isHindi: Boolean,
) {
    var stepIndex by remember(sim) { mutableIntStateOf(0) }
    var autoPlay by remember(sim) { mutableStateOf(true) }
    var sliderVal by remember(sim) { mutableFloatStateOf(0.5f) }
    var pickedOption by remember(sim) { mutableStateOf<String?>(null) }

    val stepCount = sim.workflowSteps.size.coerceAtLeast(1)
    LaunchedEffect(sim, autoPlay) {
        if (!autoPlay || sim.workflowSteps.size <= 1) return@LaunchedEffect
        while (autoPlay) {
            delay(3600L)
            stepIndex = (stepIndex + 1) % stepCount
        }
    }

    val sliderState = when {
        sliderVal < 0.34f -> ("LOW" to sim.sliderLowEffect)
        sliderVal > 0.67f -> ("HIGH" to sim.sliderHighEffect)
        else -> ("OPTIMAL" to sim.sliderMidEffect)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("virtual_lab_generated_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(sim.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(sim.ncertRef, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(sim.corePrinciple, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Layered 2D/3D structure stack
            if (sim.modelLayers.isNotEmpty()) {
                Text(if (isHindi) "स्ट्रक्चर लेयर्स (3D/2D Stack)" else "Layered Structure Stack", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                sim.modelLayers.forEach { layer ->
                    val hue = layerColor(layer.colorHint)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = hue.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, hue.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(layer.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = hue)
                            Text(layer.role, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Animated Step-by-Step Workflow Player
            if (sim.workflowSteps.isNotEmpty()) {
                val safeIdx = stepIndex.coerceIn(0, sim.workflowSteps.lastIndex)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0A1120),
                    border = BorderStroke(1.dp, PhysicsAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Step ${safeIdx + 1} / $stepCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { stepIndex = if (safeIdx > 0) safeIdx - 1 else sim.workflowSteps.lastIndex }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous step", tint = Color.White)
                            }
                            IconButton(onClick = { autoPlay = !autoPlay }) {
                                Icon(if (autoPlay) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (autoPlay) "Pause workflow" else "Play workflow", tint = Color(0xFFFBBF24))
                            }
                            IconButton(onClick = { stepIndex = (safeIdx + 1) % stepCount }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next step", tint = Color.White)
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (safeIdx + 1).toFloat() / stepCount },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFF38BDF8),
                            trackColor = Color(0xFF1E293B),
                        )

                        AnimatedContent(targetState = sim.workflowSteps[safeIdx], label = "workflow_step") { st ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${st.visualCue}  ${st.stepTitle}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = st.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                )
                                if (st.metricTag.isNotBlank()) {
                                    Text(
                                        text = "Key: ${st.metricTag}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFBBF24),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Variable Slider Experiment
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Live Variable: ${sim.sliderLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(sliderState.first, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Slider(value = sliderVal, onValueChange = { sliderVal = it })
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(sliderState.second, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }

            // NEET Traps
            if (sim.neetTraps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Text("NEET Traps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                    sim.neetTraps.forEach { trap ->
                        Text("• $trap", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Quick Check MCQ
            val mcq = sim.quickMcq
            if (mcq.question.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Quick Concept Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(mcq.question, style = MaterialTheme.typography.bodySmall)
                        listOf("A" to mcq.optionA, "B" to mcq.optionB, "C" to mcq.optionC, "D" to mcq.optionD).forEach { (key, text) ->
                            val isPicked = pickedOption == key
                            val isCorrect = mcq.correctOption == key
                            val borderColor = when {
                                pickedOption == null -> MaterialTheme.colorScheme.outlineVariant
                                isCorrect -> SuccessEmerald
                                isPicked -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            OutlinedButton(
                                onClick = { pickedOption = key },
                                border = BorderStroke(1.dp, borderColor),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text("$key. $text", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            }
                        }
                        if (pickedOption != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Answer: ${mcq.correctOption} — ${mcq.explanation}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (pickedOption == mcq.correctOption) SuccessEmerald else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun layerColor(hint: String): Color = when (hint.lowercase()) {
    "red" -> Color(0xFFEF4444)
    "blue" -> PhysicsAccent
    "green" -> BiologyAccent
    "amber" -> TrapAmberBright
    "purple" -> ChemistryAccent
    else -> Color(0xFF0D9488)
}
