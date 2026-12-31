package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.FocusSessionLog
import com.example.data.NeetSubject
import com.example.ui.theme.SuccessEmerald
import kotlinx.coroutines.delay
import java.util.Locale

private val VivaQuestions = listOf(
    Triple("Which organelle contains 70S ribosomes and circular DNA in eukaryotic cells?", listOf("mitochondria", "chloroplast"), "Class 11 Bio Ch 8: Mitochondria and Chloroplasts both have 70S ribosomes."),
    Triple("What is the shape of BF3 according to VSEPR theory?", listOf("trigonal planar", "planar"), "Class 11 Chem Ch 4: BF3 is sp2 trigonal planar (120°)."),
    Triple("In photoelectric effect, stopping potential depends on which quantity: intensity or frequency?", listOf("frequency"), "Class 12 Phy Ch 11: Stopping potential depends only on frequency & work function."),
    Triple("How many Na+ ions does the sodium-potassium pump push OUT per ATP?", listOf("3", "three"), "Class 11 Bio Ch 21: 3 Na+ out, 2 K+ in per ATP."),
    Triple("Which enzyme performs primary CO2 fixation in mesophyll cells of C4 plants?", listOf("pep", "pepcase"), "Class 11 Bio Ch 13: PEP carboxylase (PEPcase) works in mesophyll cells."),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusAndVoiceVivaSheet(
    initialTab: Int = 0, // 0 Focus, 1 Voice Viva, 2 Photo Doubt
    focusLogs: List<FocusSessionLog>,
    onLogFocusSession: (NeetSubject, String, Int) -> Unit,
    onSolvePhotoDoubt: (String, Bitmap?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    // Focus timer state
    var selectedMinutes by remember { mutableIntStateOf(50) }
    var focusSubject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var focusChapter by remember { mutableStateOf("NCERT Revision") }
    var secondsLeft by remember { mutableIntStateOf(50 * 60) }
    var timerRunning by remember { mutableStateOf(false) }

    // Voice Viva state
    var ttsReady by remember { mutableStateOf(false) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var vivaIdx by remember { mutableIntStateOf(0) }
    var spokenAnswer by remember { mutableStateOf("") }
    var vivaFeedback by remember { mutableStateOf("") }

    // Photo doubt state (zero-permission Photo Picker per Play Policy)
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var doubtNote by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    pickedBitmap = BitmapFactory.decodeStream(stream)
                }
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val heard = matches?.firstOrNull().orEmpty()
        if (heard.isNotBlank()) {
            spokenAnswer = heard
            val (_, keywords, note) = VivaQuestions[vivaIdx]
            val ok = keywords.any { heard.lowercase().contains(it) }
            vivaFeedback = if (ok) "Sahi jawab! $note" else "Close! Correct idea — $note"
            if (ttsReady) tts?.speak(vivaFeedback, TextToSpeech.QUEUE_FLUSH, null, "viva_fb")
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your NEET answer...")
            }
            runCatching { speechLauncher.launch(intent) }
        } else {
            vivaFeedback = "Microphone permission denied — type your answer below instead!"
        }
    }

    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        engine.language = Locale("en", "IN")
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    LaunchedEffect(timerRunning) {
        if (timerRunning) {
            while (secondsLeft > 0 && timerRunning) {
                delay(1000L)
                secondsLeft--
                if (secondsLeft == 0) {
                    timerRunning = false
                    onLogFocusSession(focusSubject, focusChapter, selectedMinutes)
                }
            }
        }
    }

    val todayMinutes = remember(focusLogs) {
        val cutoff = System.currentTimeMillis() - 86_400_000L
        focusLogs.filter { it.completedAtMs >= cutoff }.sumOf { it.durationMinutes }
    }
    val weekMinutes = remember(focusLogs) {
        val cutoff = System.currentTimeMillis() - 7L * 86_400_000L
        focusLogs.filter { it.completedAtMs >= cutoff }.sumOf { it.durationMinutes }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("focus_voice_photo_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Focus • Voice Viva • Photo Doubt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close coaching studio")
                }
            }
            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Focus Timer") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Voice Viva") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Photo Snap") })
            }

            LazyColumn(
                contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                when (activeTab) {
                    0 -> {
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(25 to "25/5 Sprint", 50 to "50/10 Deep", 90 to "90/15 Marathon").forEach { (m, label) ->
                                    FilterChip(
                                        selected = selectedMinutes == m,
                                        onClick = {
                                            if (!timerRunning) {
                                                selectedMinutes = m
                                                secondsLeft = m * 60
                                            }
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                        item {
                            val progress = if (selectedMinutes > 0) secondsLeft.toFloat() / (selectedMinutes * 60f) else 0f
                            val arcColor = MaterialTheme.colorScheme.primary
                            val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                                    Canvas(modifier = Modifier.size(170.dp)) {
                                        drawArc(trackColor, 0f, 360f, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                                        drawArc(arcColor, -90f, 360f * progress, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = String.format(Locale.US, "%02d:%02d", secondsLeft / 60, secondsLeft % 60),
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(focusSubject.shortLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = focusChapter,
                                onValueChange = { focusChapter = it },
                                label = { Text("Chapter you're studying right now") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(NeetSubject.BIOLOGY, NeetSubject.CHEMISTRY, NeetSubject.PHYSICS).forEach { s ->
                                    FilterChip(selected = focusSubject == s, onClick = { focusSubject = s }, label = { Text(s.shortLabel) }, modifier = Modifier.heightIn(min = 48.dp))
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { timerRunning = !timerRunning },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Icon(if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (timerRunning) "Pause" else "Start Focus")
                                }
                                OutlinedButton(
                                    onClick = {
                                        timerRunning = false
                                        val elapsedMin = ((selectedMinutes * 60 - secondsLeft) / 60).coerceAtLeast(1)
                                        onLogFocusSession(focusSubject, focusChapter, elapsedMin)
                                        secondsLeft = selectedMinutes * 60
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Finish & Log")
                                }
                            }
                        }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Real Study Hours Logged", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Today: ${todayMinutes / 60}h ${todayMinutes % 60}m • Last 7 days: ${weekMinutes / 60}h ${weekMinutes % 60}m", style = MaterialTheme.typography.bodySmall)
                                    Text("Burnout Guard: Stand up, stretch & drink water every break.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }

                    1 -> {
                        val (qText, keywords, note) = VivaQuestions[vivaIdx]
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Rapid-Fire Voice Viva (${vivaIdx + 1}/${VivaQuestions.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(qText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { if (ttsReady) tts?.speak(qText, TextToSpeech.QUEUE_FLUSH, null, "viva_q") },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) {
                                            Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Ask Aloud")
                                        }
                                        Button(
                                            onClick = {
                                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                                                    }
                                                    runCatching { speechLauncher.launch(intent) }
                                                } else {
                                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) {
                                            Icon(Icons.Rounded.Mic, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Speak Answer")
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = spokenAnswer,
                                onValueChange = { spokenAnswer = it },
                                label = { Text("Your answer (spoken or typed)") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        val ok = keywords.any { spokenAnswer.lowercase().contains(it) }
                                        vivaFeedback = if (ok) "Sahi jawab! $note" else "Revise this: $note"
                                        if (ttsReady) tts?.speak(vivaFeedback, TextToSpeech.QUEUE_FLUSH, null, "viva_fb")
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) { Text("Check Answer") }
                                OutlinedButton(
                                    onClick = {
                                        vivaIdx = (vivaIdx + 1) % VivaQuestions.size
                                        spokenAnswer = ""
                                        vivaFeedback = ""
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) { Text("Next Viva Q →") }
                            }
                        }
                        if (vivaFeedback.isNotBlank()) {
                            item {
                                Surface(shape = RoundedCornerShape(12.dp), color = SuccessEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                                    Text(vivaFeedback, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            Text(
                                "Pick any Physics numerical, Organic mechanism, or MCQ photo (Zero-permission Android Photo Picker).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (pickedBitmap == null) "Pick Question Photo" else "Change Photo")
                            }
                        }
                        val bmp = pickedBitmap
                        if (bmp != null) {
                            item {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Selected question photo",
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                                )
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = doubtNote,
                                onValueChange = { doubtNote = it },
                                label = { Text("Optional hint (e.g., 'Solve step-by-step + give 1 similar Q')") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val prompt = doubtNote.ifBlank { "Solve this NEET question step-by-step with NCERT reference and give 1 similar practice question." }
                                    onDismiss()
                                    onSolvePhotoDoubt(prompt, pickedBitmap)
                                },
                                enabled = pickedBitmap != null || doubtNote.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text("Solve Photo Doubt Now")
                            }
                        }
                    }
                }
            }
        }
    }
}
