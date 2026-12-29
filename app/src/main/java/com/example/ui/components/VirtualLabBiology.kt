package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BiologyAccent
import com.example.ui.theme.ChemistryAccent
import com.example.ui.theme.PhysicsAccent
import com.example.ui.theme.TrapAmberBright
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class HeartPartInfo(
    val id: String,
    val shortLabel: String,
    val title: String,
    val bloodType: String,
    val valveAndPath: String,
    val neetTrap: String,
    val oxygenated: Boolean,
)

internal val HeartParts = listOf(
    HeartPartInfo("RA", "RA", "Right Atrium", "Deoxygenated", "Receives blood via Superior/Inferior Vena Cava & Coronary Sinus → pumps to RV through Tricuspid Valve.", "SA node (pacemaker) sits in the upper right corner of RA.", false),
    HeartPartInfo("RV", "RV", "Right Ventricle", "Deoxygenated", "Pumps blood through Pulmonary Semilunar Valve → Pulmonary Artery → Lungs.", "Pulmonary Artery is the ONLY artery carrying deoxygenated blood in adults.", false),
    HeartPartInfo("LA", "LA", "Left Atrium", "Oxygenated", "Receives oxygenated blood via 4 Pulmonary Veins → pumps to LV through Bicuspid (Mitral) Valve.", "Pulmonary Vein is the ONLY vein carrying oxygenated blood.", true),
    HeartPartInfo("LV", "LV", "Left Ventricle", "Oxygenated", "Thickest muscular myocardium; pumps through Aortic Semilunar Valve → Aorta → Systemic Circulation.", "LV wall is ~3× thicker than RV because it pumps to the entire body.", true),
    HeartPartInfo("PA", "Pulm. Art.", "Pulmonary Artery", "Deoxygenated", "Originates from RV; guarded by semilunar valve; branches to right & left lungs.", "Second heart sound 'DUB' comes from closure of semilunar valves.", false),
    HeartPartInfo("AO", "Aorta", "Systemic Aorta", "Oxygenated", "Largest artery; arches from LV and distributes oxygenated blood to body tissues.", "Coronary arteries branch directly from the base of the aorta.", true),
)

internal data class OrganelleInfo(
    val id: String,
    val label: String,
    val membrane: String,
    val functionText: String,
    val neetTrap: String,
    val color: Color,
)

internal val CellOrganelles = listOf(
    OrganelleInfo("NUCLEUS", "Nucleus", "Double Membrane (with pores)", "Stores chromatin/DNA, directs cell metabolism & rRNA synthesis in nucleolus.", "Nuclear envelope is absent in prokaryotes; nucleolus is non-membranous.", Color(0xFF7C3AED)),
    OrganelleInfo("MITO", "Mitochondria", "Double Membrane (Cristae)", "Site of aerobic respiration (Krebs cycle, ETS) & ATP generation.", "Semi-autonomous: owns circular dsDNA & 70S ribosomes; divides by fission.", Color(0xFFEF4444)),
    OrganelleInfo("ER", "ER", "Single Membrane", "RER synthesizes proteins (ribosome-studded); SER makes lipids & steroid hormones.", "In muscle cells SER is called sarcoplasmic reticulum (Ca²⁺ store).", Color(0xFF06B6D4)),
    OrganelleInfo("GOLGI", "Golgi", "Single Membrane", "Packages materials, forms glycoproteins & glycolipids; cis (forming) → trans (maturing).", "Discovered by Camillo Golgi (1898); forms acrosome of sperm.", Color(0xFFF59E0B)),
    OrganelleInfo("RIBO", "Ribosome", "Non-membranous", "Protein factories composed of rRNA & proteins (George Palade, 1953).", "Eukaryotic cytoplasm = 80S (60S+40S); mitochondria/chloroplast = 70S.", Color(0xFF10B981)),
    OrganelleInfo("LYSO", "Lysosome", "Single Membrane", "Hydrolytic enzymes (lipases, proteases, carbohydrases) active at acidic pH.", "Formed by packaging process in the Golgi apparatus.", Color(0xFFEC4899)),
)

@Composable
internal fun HeartLabCard() {
    var bpm by remember { mutableFloatStateOf(72f) }
    var selectedPartId by remember { mutableStateOf("LV") }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val activePart = remember(selectedPartId) { HeartParts.first { it.id == selectedPartId } }
    val cardiacOutputMl = (bpm.toInt() * 70)

    val pulseDuration = (60000f / bpm.coerceIn(50f, 160f)).toInt().coerceIn(360, 1200)
    val transition = rememberInfiniteTransition(label = "heart_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(pulseDuration / 2, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_scale",
    )
    val flowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(pulseDuration * 2, easing = LinearEasing)),
        label = "rbc_flow",
    )

    val oxyDeep = Color(0xFF991B1B)
    val oxyBright = Color(0xFFF87171)
    val deoxyDeep = Color(0xFF1E3A8A)
    val deoxyBright = Color(0xFF38BDF8)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("virtual_lab_heart_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("3D Shaded Human Heart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Tilt with finger • Live RBC double-circulation flow", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${bpm.toInt()} BPM", style = MaterialTheme.typography.labelLarge, color = oxyBright, fontWeight = FontWeight.Bold)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A101D),
                border = BorderStroke(1.dp, oxyBright.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(265.dp)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { tiltX = 0f; tiltY = 0f },
                        ) { change, drag ->
                            change.consume()
                            tiltX = (tiltX + drag.x * 0.14f).coerceIn(-18f, 18f)
                            tiltY = (tiltY + drag.y * 0.14f).coerceIn(-14f, 14f)
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    val cx = size.width / 2f + tiltX
                    val cy = size.height / 2f + 16f + tiltY
                    val u = size.minDimension * 0.36f * pulse

                    // Ambient volumetric glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFEF4444).copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(cx + u * 0.1f, cy),
                            radius = u * 2.1f,
                        ),
                        radius = u * 2.1f,
                        center = Offset(cx + u * 0.1f, cy),
                    )

                    // Superior Vena Cava (top-left vessel entering RA)
                    val svcPath = Path().apply {
                        moveTo(cx - u * 0.88f, cy - u * 1.18f)
                        lineTo(cx - u * 0.56f, cy - u * 1.18f)
                        lineTo(cx - u * 0.50f, cy - u * 0.45f)
                        lineTo(cx - u * 0.85f, cy - u * 0.45f)
                        close()
                    }
                    drawPath(svcPath, Brush.horizontalGradient(listOf(deoxyDeep, deoxyBright, deoxyDeep), cx - u * 0.9f, cx - u * 0.45f))

                    // Pulmonary Artery trunk arching from RV
                    val paPath = Path().apply {
                        moveTo(cx - u * 0.28f, cy - u * 0.22f)
                        cubicTo(cx - u * 0.38f, cy - u * 0.88f, cx - u * 0.25f, cy - u * 1.24f, cx + u * 0.52f, cy - u * 1.15f)
                        lineTo(cx + u * 0.52f, cy - u * 0.88f)
                        cubicTo(cx - u * 0.02f, cy - u * 0.95f, cx - u * 0.08f, cy - u * 0.65f, cx + u * 0.04f, cy - u * 0.20f)
                        close()
                    }
                    drawPath(
                        paPath,
                        brush = if (selectedPartId == "PA") Brush.linearGradient(listOf(TrapAmberBright, Color(0xFFD97706)))
                        else Brush.linearGradient(listOf(deoxyBright, deoxyDeep)),
                    )

                    // Systemic Aorta arch from LV
                    val aoPath = Path().apply {
                        moveTo(cx + u * 0.12f, cy - u * 0.26f)
                        cubicTo(cx + u * 0.08f, cy - u * 1.15f, cx - u * 0.12f, cy - u * 1.44f, cx + u * 0.55f, cy - u * 1.32f)
                        cubicTo(cx + u * 0.88f, cy - u * 1.26f, cx + u * 0.94f, cy - u * 0.92f, cx + u * 0.90f, cy - u * 0.62f)
                        lineTo(cx + u * 0.64f, cy - u * 0.64f)
                        cubicTo(cx + u * 0.66f, cy - u * 0.88f, cx + u * 0.62f, cy - u * 1.06f, cx + u * 0.38f, cy - u * 1.06f)
                        cubicTo(cx + u * 0.24f, cy - u * 1.06f, cx + u * 0.36f, cy - u * 0.65f, cx + u * 0.42f, cy - u * 0.26f)
                        close()
                    }
                    drawPath(
                        aoPath,
                        brush = if (selectedPartId == "AO") Brush.linearGradient(listOf(TrapAmberBright, Color(0xFFD97706)))
                        else Brush.linearGradient(listOf(oxyBright, oxyDeep)),
                    )

                    // Right Atrium (anatomical right = screen left)
                    val raPath = Path().apply {
                        moveTo(cx - u * 0.05f, cy - u * 0.55f)
                        cubicTo(cx - u * 0.88f, cy - u * 0.72f, cx - u * 1.08f, cy - u * 0.15f, cx - u * 0.86f, cy + u * 0.10f)
                        lineTo(cx - u * 0.04f, cy + u * 0.08f)
                        close()
                    }
                    drawPath(
                        raPath,
                        brush = if (selectedPartId == "RA") Brush.radialGradient(listOf(Color(0xFFFEF08A), TrapAmberBright))
                        else Brush.radialGradient(listOf(deoxyBright, deoxyDeep), center = Offset(cx - u * 0.55f, cy - u * 0.32f), radius = u * 0.85f),
                    )

                    // Left Atrium
                    val laPath = Path().apply {
                        moveTo(cx + u * 0.04f, cy - u * 0.55f)
                        cubicTo(cx + u * 0.88f, cy - u * 0.72f, cx + u * 1.08f, cy - u * 0.15f, cx + u * 0.86f, cy + u * 0.10f)
                        lineTo(cx + u * 0.04f, cy + u * 0.08f)
                        close()
                    }
                    drawPath(
                        laPath,
                        brush = if (selectedPartId == "LA") Brush.radialGradient(listOf(Color(0xFFFEF08A), TrapAmberBright))
                        else Brush.radialGradient(listOf(oxyBright, oxyDeep), center = Offset(cx + u * 0.55f, cy - u * 0.32f), radius = u * 0.85f),
                    )

                    // Right Ventricle (curved apex)
                    val rvPath = Path().apply {
                        moveTo(cx - u * 0.88f, cy + u * 0.08f)
                        cubicTo(cx - u * 0.96f, cy + u * 0.72f, cx - u * 0.42f, cy + u * 1.08f, cx - u * 0.04f, cy + u * 1.12f)
                        lineTo(cx - u * 0.04f, cy + u * 0.08f)
                        close()
                    }
                    drawPath(
                        rvPath,
                        brush = if (selectedPartId == "RV") Brush.radialGradient(listOf(Color(0xFFFEF08A), TrapAmberBright))
                        else Brush.radialGradient(listOf(deoxyBright, deoxyDeep), center = Offset(cx - u * 0.52f, cy + u * 0.45f), radius = u * 1.05f),
                    )

                    // Left Ventricle (thick muscular wall)
                    val lvPath = Path().apply {
                        moveTo(cx + u * 0.04f, cy + u * 0.08f)
                        lineTo(cx + u * 0.88f, cy + u * 0.08f)
                        cubicTo(cx + u * 1.02f, cy + u * 0.78f, cx + u * 0.46f, cy + u * 1.14f, cx + u * 0.02f, cy + u * 1.16f)
                        close()
                    }
                    drawPath(
                        lvPath,
                        brush = if (selectedPartId == "LV") Brush.radialGradient(listOf(Color(0xFFFEF08A), TrapAmberBright))
                        else Brush.radialGradient(listOf(oxyBright, oxyDeep), center = Offset(cx + u * 0.48f, cy + u * 0.45f), radius = u * 1.15f),
                    )
                    // Thick LV myocardium highlight stroke
                    drawPath(lvPath, color = Color(0xFF7F1D1D).copy(alpha = 0.85f), style = Stroke(width = 8f, cap = StrokeCap.Round))

                    // Interventricular Septum
                    drawLine(
                        color = Color(0xFFFEE2E2).copy(alpha = 0.9f),
                        start = Offset(cx, cy - u * 0.50f),
                        end = Offset(cx - u * 0.01f, cy + u * 1.12f),
                        strokeWidth = 7f,
                        cap = StrokeCap.Round,
                    )

                    // Pulsing Tricuspid & Bicuspid valves
                    val valveOpen = (pulse - 0.94f) / 0.12f
                    drawLine(Color.White, Offset(cx - u * 0.62f, cy + u * 0.08f), Offset(cx - u * 0.36f, cy + u * (0.14f + 0.14f * valveOpen)), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(cx + u * 0.62f, cy + u * 0.08f), Offset(cx + u * 0.36f, cy + u * (0.14f + 0.14f * valveOpen)), strokeWidth = 5f, cap = StrokeCap.Round)

                    // Animated Deoxygenated blood droplets (SVC → RA → RV → PA)
                    repeat(5) { idx ->
                        val t = (flowPhase + idx * 0.2f) % 1f
                        val pt = when {
                            t < 0.33f -> Offset(cx - u * 0.70f, cy - u * (1.12f - (t / 0.33f) * 0.80f))
                            t < 0.66f -> Offset(cx - u * (0.68f - ((t - 0.33f) / 0.33f) * 0.22f), cy - u * 0.28f + ((t - 0.33f) / 0.33f) * u * 0.92f)
                            else -> Offset(cx - u * (0.45f - ((t - 0.66f) / 0.34f) * 0.35f), cy + u * (0.60f - ((t - 0.66f) / 0.34f) * 1.48f))
                        }
                        drawCircle(Color(0xFFBAE6FD), radius = 5.5f, center = pt)
                    }
                    // Animated Oxygenated blood droplets (LA → LV → Aorta)
                    repeat(5) { idx ->
                        val t = (flowPhase + idx * 0.2f + 0.1f) % 1f
                        val pt = when {
                            t < 0.35f -> Offset(cx + u * 0.56f, cy - u * 0.38f + (t / 0.35f) * u * 0.98f)
                            t < 0.70f -> Offset(cx + u * (0.52f - ((t - 0.35f) / 0.35f) * 0.24f), cy + u * (0.60f - ((t - 0.35f) / 0.35f) * 1.38f))
                            else -> Offset(cx + u * (0.28f + ((t - 0.70f) / 0.30f) * 0.52f), cy - u * 1.18f + ((t - 0.70f) / 0.30f) * u * 0.36f)
                        }
                        drawCircle(Color(0xFFFECACA), radius = 5.5f, center = pt)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("Heart Rate", "${bpm.toInt()} bpm", Modifier.weight(1f))
                LabMetricPill("Stroke Vol", "70 mL", Modifier.weight(1f))
                LabMetricPill("Cardiac Out", String.format(Locale.US, "%.2f L/m", cardiacOutputMl / 1000f), Modifier.weight(1f))
            }

            Text("Heart Rate (50–160 BPM)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value = bpm, onValueChange = { bpm = it }, valueRange = 50f..160f)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(HeartParts) { part ->
                    FilterChip(
                        selected = selectedPartId == part.id,
                        onClick = { selectedPartId = part.id },
                        label = { Text(part.shortLabel) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            val badgeCol = if (activePart.oxygenated) oxyBright else deoxyBright
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = badgeCol.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, badgeCol.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${activePart.title} • ${activePart.bloodType}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(activePart.valveAndPath, style = MaterialTheme.typography.bodySmall)
                    Text("NEET Trap: ${activePart.neetTrap}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun CellLabCard() {
    var selectedId by remember { mutableStateOf("MITO") }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val active = remember(selectedId) { CellOrganelles.first { it.id == selectedId } }

    val transition = rememberInfiniteTransition(label = "cell_motion")
    val vesicleT by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "vesicle_t",
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("virtual_lab_cell_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text("2.5D Layered Eukaryotic Cell", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Drag to tilt parallax layers • Tap chips to inspect organelles", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF06161C),
                border = BorderStroke(1.dp, BiologyAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(265.dp)
                    .pointerInput(Unit) {
                        detectDragGestures(onDragEnd = { tiltX = 0f; tiltY = 0f }) { change, drag ->
                            change.consume()
                            tiltX = (tiltX + drag.x * 0.16f).coerceIn(-18f, 18f)
                            tiltY = (tiltY + drag.y * 0.16f).coerceIn(-14f, 14f)
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension * 0.45f

                    // Cytoplasm volumetric dome
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF0D9488).copy(alpha = 0.45f), Color(0xFF0F2933), Color(0xFF042F2E)),
                            center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                            radius = r * 1.35f,
                        ),
                        radius = r,
                        center = Offset(cx, cy),
                    )
                    // Lipid bilayer double ring
                    drawCircle(color = Color(0xFF5EEAD4).copy(alpha = 0.6f), radius = r, center = Offset(cx, cy), style = Stroke(width = 7f))
                    drawCircle(color = Color(0xFF14B8A6).copy(alpha = 0.35f), radius = r * 0.94f, center = Offset(cx, cy), style = Stroke(width = 3f))

                    // Endoplasmic Reticulum wavy cisternae around nucleus
                    val erCenter = Offset(cx - r * 0.08f + tiltX * 0.45f, cy - r * 0.08f + tiltY * 0.45f)
                    listOf(0.45f, 0.54f).forEachIndexed { i, mult ->
                        drawArc(
                            color = if (selectedId == "ER") TrapAmberBright else Color(0xFF22D3EE),
                            startAngle = 115f + i * 10f,
                            sweepAngle = 155f,
                            useCenter = false,
                            topLeft = Offset(erCenter.x - r * mult, erCenter.y - r * mult),
                            size = Size(r * mult * 2f, r * mult * 2f),
                            style = Stroke(width = if (selectedId == "ER") 11f else 7f, cap = StrokeCap.Round),
                        )
                    }

                    // 3D Nucleus with glossy specular + nuclear pores + nucleolus
                    val nucPos = Offset(cx - r * 0.08f + tiltX * 0.9f, cy - r * 0.08f + tiltY * 0.9f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFC4B5FD), Color(0xFF6D28D9), Color(0xFF2E1065)),
                            center = Offset(nucPos.x - r * 0.1f, nucPos.y - r * 0.1f),
                            radius = r * 0.42f,
                        ),
                        radius = r * 0.33f,
                        center = nucPos,
                    )
                    // Nuclear pores
                    repeat(8) { idx ->
                        val ang = idx * (2f * PI / 8f).toFloat()
                        drawCircle(Color(0xFF0F172A), radius = 3.5f, center = Offset(nucPos.x + cos(ang) * r * 0.31f, nucPos.y + sin(ang) * r * 0.31f))
                    }
                    // Nucleolus
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFFDE68A), Color(0xFF9333EA))),
                        radius = r * 0.12f,
                        center = Offset(nucPos.x + r * 0.04f, nucPos.y - r * 0.03f),
                    )
                    if (selectedId == "NUCLEUS") drawCircle(TrapAmberBright, radius = r * 0.37f, center = nucPos, style = Stroke(width = 6f))

                    // Mitochondria with detailed wavy cristae
                    val mitoCx = cx + r * 0.44f + tiltX * 0.7f
                    val mitoCy = cy - r * 0.34f + tiltY * 0.7f
                    val mitoW = r * 0.56f
                    val mitoH = r * 0.28f
                    drawOval(
                        brush = Brush.radialGradient(listOf(Color(0xFFFCA5A5), Color(0xFFDC2626), Color(0xFF7F1D1D))),
                        topLeft = Offset(mitoCx - mitoW / 2f, mitoCy - mitoH / 2f),
                        size = Size(mitoW, mitoH),
                    )
                    val cristae = Path().apply {
                        moveTo(mitoCx - mitoW * 0.34f, mitoCy)
                        lineTo(mitoCx - mitoW * 0.22f, mitoCy - mitoH * 0.26f)
                        lineTo(mitoCx - mitoW * 0.08f, mitoCy + mitoH * 0.26f)
                        lineTo(mitoCx + mitoW * 0.08f, mitoCy - mitoH * 0.26f)
                        lineTo(mitoCx + mitoW * 0.22f, mitoCy + mitoH * 0.26f)
                        lineTo(mitoCx + mitoW * 0.34f, mitoCy)
                    }
                    drawPath(cristae, color = Color(0xFFFECACA), style = Stroke(width = 4f, cap = StrokeCap.Round))
                    if (selectedId == "MITO") {
                        drawOval(TrapAmberBright, topLeft = Offset(mitoCx - mitoW / 2f - 6f, mitoCy - mitoH / 2f - 6f), size = Size(mitoW + 12f, mitoH + 12f), style = Stroke(width = 5f))
                    }

                    // Stacked curved Golgi cisternae + animated budding vesicle
                    val gx = cx - r * 0.22f + tiltX * 0.6f
                    val gy = cy + r * 0.48f + tiltY * 0.6f
                    repeat(3) { i ->
                        val w = r * (0.56f - i * 0.08f)
                        val p = Path().apply {
                            moveTo(gx - w / 2f, gy + i * 14f)
                            quadraticTo(gx, gy + i * 14f + 12f, gx + w / 2f, gy + i * 14f)
                        }
                        drawPath(p, color = if (selectedId == "GOLGI") TrapAmberBright else Color(0xFFFBBF24), style = Stroke(width = if (selectedId == "GOLGI") 10f else 7f, cap = StrokeCap.Round))
                    }
                    // Animated vesicle drifting from Golgi → Plasma Membrane
                    val vx = gx + r * (0.28f + vesicleT * 0.42f)
                    val vy = gy + 12f + sin(vesicleT * 6f) * 8f
                    drawCircle(Color(0xFFFDE68A), radius = 6.5f, center = Offset(vx, vy))

                    // Glossy Ribosomes
                    val ribos = listOf(
                        Offset(cx - r * 0.56f, cy - r * 0.38f),
                        Offset(cx - r * 0.66f, cy - r * 0.14f),
                        Offset(cx + r * 0.54f, cy + r * 0.10f),
                        Offset(cx + r * 0.18f, cy + r * 0.58f),
                        Offset(cx - r * 0.50f, cy + r * 0.28f),
                    )
                    ribos.forEach { pt ->
                        val p = Offset(pt.x + tiltX * 0.5f, pt.y + tiltY * 0.5f)
                        drawCircle(if (selectedId == "RIBO") TrapAmberBright else Color(0xFF34D399), radius = if (selectedId == "RIBO") 10f else 6.5f, center = p)
                    }

                    // Glossy Lysosome sphere
                    val lysoPos = Offset(cx + r * 0.50f + tiltX * 0.8f, cy + r * 0.42f + tiltY * 0.8f)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFFBCFE8), Color(0xFFDB2777), Color(0xFF831843)), center = Offset(lysoPos.x - 5f, lysoPos.y - 5f)),
                        radius = r * 0.13f,
                        center = lysoPos,
                    )
                    if (selectedId == "LYSO") drawCircle(TrapAmberBright, radius = r * 0.17f, center = lysoPos, style = Stroke(width = 5f))
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CellOrganelles) { org ->
                    FilterChip(
                        selected = selectedId == org.id,
                        onClick = { selectedId = org.id },
                        label = { Text(org.label) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = active.color.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, active.color.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(active.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Membrane: ${active.membrane}", style = MaterialTheme.typography.labelSmall, color = active.color, fontWeight = FontWeight.SemiBold)
                    Text(active.functionText, style = MaterialTheme.typography.bodySmall)
                    Text("NEET Trap: ${active.neetTrap}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun DnaLabCard() {
    var gcPercent by remember { mutableFloatStateOf(40f) }
    var dragPhase by remember { mutableFloatStateOf(0f) }
    val gc = gcPercent.toInt()
    val gPct = gc / 2f
    val aPct = (100 - gc) / 2f
    val hBondsPer100 = 200 + gc

    val transition = rememberInfiniteTransition(label = "dna_spin")
    val autoPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "helix_phase",
    )
    val phase = autoPhase + dragPhase

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("virtual_lab_dna_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text("3D Depth-Sorted DNA Double Helix", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Drag horizontally to spin • Purple = G≡C (3 H-bonds) • Amber = A=T (2 H-bonds)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A1120),
                border = BorderStroke(1.dp, BiologyAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            dragPhase += drag.x * 0.015f
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp)) {
                    val count = 16
                    val stepY = size.height / (count - 1).coerceAtLeast(1)
                    val cx = size.width / 2f
                    val amp = size.width * 0.36f
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

                    data class SphereNode(val x: Float, val y: Float, val z: Float, val isStrandA: Boolean)
                    val nodes = mutableListOf<SphereNode>()

                    for (i in 0 until count) {
                        val angle = phase + i * 0.48f
                        val y = i * stepY
                        val x1 = cx + sin(angle) * amp
                        val z1 = cos(angle)
                        val x2 = cx - sin(angle) * amp
                        val z2 = -cos(angle)
                        val isGc = (i * 100 / count) < gc
                        val rungColor = if (isGc) ChemistryAccent else TrapAmberBright

                        // Base-pair rung with dotted H-bond indicator
                        drawLine(
                            color = rungColor.copy(alpha = 0.85f),
                            start = Offset(x1, y),
                            end = Offset(x2, y),
                            strokeWidth = if (isGc) 7.5f else 4.5f,
                            cap = StrokeCap.Round,
                            pathEffect = if (isGc) null else dash,
                        )
                        nodes.add(SphereNode(x1, y, z1, true))
                        nodes.add(SphereNode(x2, y, z2, false))
                    }

                    // Draw back-to-front sorted glossy nucleotide spheres
                    nodes.sortedBy { it.z }.forEach { n ->
                        val depth = (0.72f + 0.38f * n.z).coerceIn(0.45f, 1.25f)
                        val r = 10.5f * depth
                        val hi = if (n.isStrandA) Color(0xFF6EE7B7) else Color(0xFF93C5FD)
                        val core = if (n.isStrandA) BiologyAccent else PhysicsAccent
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(hi, core, Color(0xFF0F172A)),
                                center = Offset(n.x - r * 0.3f, n.y - r * 0.3f),
                                radius = r * 1.4f,
                            ),
                            radius = r,
                            center = Offset(n.x, n.y),
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("A = T", "${aPct.toInt()}% each", Modifier.weight(1f))
                LabMetricPill("G = C", "${gPct.toInt()}% each", Modifier.weight(1f))
                LabMetricPill("H-Bonds/100bp", "$hBondsPer100", Modifier.weight(1f))
            }

            Text("GC Content: $gc% (Higher GC → Higher Tm melting temperature)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Slider(value = gcPercent, onValueChange = { gcPercent = it }, valueRange = 20f..80f)

            Text(
                text = "NCERT B-DNA facts: Pitch = 3.4 nm (10 bp/turn) • Rise = 0.34 nm/bp • Diameter = 2.0 nm • Chargaff: (A+G)/(T+C) = 1.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
