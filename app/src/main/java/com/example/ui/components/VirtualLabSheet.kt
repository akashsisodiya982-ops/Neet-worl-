package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

private enum class BioLabKind(val label: String) {
    HEART("Human Heart"),
    CELL("Cell Structure"),
    DNA("DNA Helix"),
}

private data class HeartPartInfo(
    val id: String,
    val shortLabel: String,
    val title: String,
    val bloodType: String,
    val valveAndPath: String,
    val neetTrap: String,
    val oxygenated: Boolean,
)

private val HeartParts = listOf(
    HeartPartInfo(
        id = "RA",
        shortLabel = "RA",
        title = "Right Atrium",
        bloodType = "Deoxygenated",
        valveAndPath = "Receives blood via Superior/Inferior Vena Cava & Coronary Sinus → pumps to RV through Tricuspid Valve.",
        neetTrap = "SA node (pacemaker) sits in the upper right corner of RA.",
        oxygenated = false,
    ),
    HeartPartInfo(
        id = "RV",
        shortLabel = "RV",
        title = "Right Ventricle",
        bloodType = "Deoxygenated",
        valveAndPath = "Pumps blood through Pulmonary Semilunar Valve → Pulmonary Artery → Lungs.",
        neetTrap = "Pulmonary Artery is the ONLY artery carrying deoxygenated blood in adults.",
        oxygenated = false,
    ),
    HeartPartInfo(
        id = "LA",
        shortLabel = "LA",
        title = "Left Atrium",
        bloodType = "Oxygenated",
        valveAndPath = "Receives oxygenated blood via 4 Pulmonary Veins → pumps to LV through Bicuspid (Mitral) Valve.",
        neetTrap = "Pulmonary Vein is the ONLY vein carrying oxygenated blood.",
        oxygenated = true,
    ),
    HeartPartInfo(
        id = "LV",
        shortLabel = "LV",
        title = "Left Ventricle",
        bloodType = "Oxygenated",
        valveAndPath = "Thickest muscular wall; pumps through Aortic Semilunar Valve → Aorta → Systemic Circulation.",
        neetTrap = "LV wall is ~3× thicker than RV because it pumps to the entire body.",
        oxygenated = true,
    ),
    HeartPartInfo(
        id = "PA",
        shortLabel = "Pulm. Art.",
        title = "Pulmonary Artery",
        bloodType = "Deoxygenated",
        valveAndPath = "Originates from RV; guarded by semilunar valve; branches to right & left lungs.",
        neetTrap = "Second heart sound 'DUB' comes from closure of semilunar valves (aortic + pulmonary).",
        oxygenated = false,
    ),
    HeartPartInfo(
        id = "AO",
        shortLabel = "Aorta",
        title = "Systemic Aorta",
        bloodType = "Oxygenated",
        valveAndPath = "Largest artery; emerges from LV and distributes oxygenated blood to body tissues.",
        neetTrap = "Coronary arteries branch directly from the base of the aorta.",
        oxygenated = true,
    ),
)

private data class OrganelleInfo(
    val id: String,
    val label: String,
    val membrane: String,
    val functionText: String,
    val neetTrap: String,
    val color: Color,
)

private val CellOrganelles = listOf(
    OrganelleInfo("NUCLEUS", "Nucleus", "Double Membrane (with pores)", "Stores chromatin/DNA, directs cell metabolism & rRNA synthesis in nucleolus.", "Nuclear envelope is absent in prokaryotes; nucleolus is non-membranous.", Color(0xFF5B4BDB)),
    OrganelleInfo("MITO", "Mitochondria", "Double Membrane", "Site of aerobic respiration (Krebs cycle, ETS) & ATP generation.", "Semi-autonomous: owns circular dsDNA & 70S ribosomes; divides by fission.", Color(0xFFE0533C)),
    OrganelleInfo("ER", "ER", "Single Membrane", "RER synthesizes proteins (ribosome-studded); SER makes lipids & steroid hormones.", "In muscle cells SER is called sarcoplasmic reticulum (Ca²⁺ store).", Color(0xFF0E9AA7)),
    OrganelleInfo("GOLGI", "Golgi", "Single Membrane", "Packages materials, forms glycoproteins & glycolipids; cis (forming) → trans (maturing).", "Discovered by Camillo Golgi (1898); forms acrosome of sperm.", Color(0xFFF5A623)),
    OrganelleInfo("RIBO", "Ribosome", "Non-membranous", "Protein factories composed of rRNA & proteins (George Palade, 1953).", "Eukaryotic cytoplasm = 80S (60S+40S); mitochondria/chloroplast = 70S.", Color(0xFF2E9E5B)),
    OrganelleInfo("LYSO", "Lysosome", "Single Membrane", "Hydrolytic enzymes (lipases, proteases, carbohydrases) active at acidic pH.", "Formed by packaging process in the Golgi apparatus.", Color(0xFFD63384)),
)

@Composable
fun VirtualLabScreen(
    isHindi: Boolean,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Biology, 1 = Physics
    var bioLab by remember { mutableStateOf(BioLabKind.HEART) }
    var physicsLab by remember { mutableStateOf(PhysicsLabKind.OHMS_LAW) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("virtual_lab_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("virtual_lab_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Close Virtual Lab",
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "इंटरएक्टिव वर्चुअल लैब" else "Interactive Virtual Lab",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isHindi) "लाइव Biology & Physics सिमुलेशन" else "Live Biology & Physics simulations • Touch & tune",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Subject Tabs
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Biology (3)") },
                    icon = { Icon(Icons.Rounded.Biotech, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("virtual_lab_tab_biology"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Physics (3)") },
                    icon = { Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("virtual_lab_tab_physics"),
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedTab == 0) {
                            items(BioLabKind.entries) { kind ->
                                FilterChip(
                                    selected = bioLab == kind,
                                    onClick = { bioLab = kind },
                                    label = { Text(kind.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BiologyAccent,
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                        } else {
                            items(PhysicsLabKind.entries) { kind ->
                                FilterChip(
                                    selected = physicsLab == kind,
                                    onClick = { physicsLab = kind },
                                    label = { Text(kind.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PhysicsAccent,
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                        }
                    }
                }

                item {
                    if (selectedTab == 0) {
                        when (bioLab) {
                            BioLabKind.HEART -> HeartLabCard()
                            BioLabKind.CELL -> CellLabCard()
                            BioLabKind.DNA -> DnaLabCard()
                        }
                    } else {
                        when (physicsLab) {
                            PhysicsLabKind.OHMS_LAW -> OhmsLawLabCard()
                            PhysicsLabKind.OPTICS -> ThinLensOpticsLabCard()
                            PhysicsLabKind.PROJECTILE -> ProjectileMotionLabCard()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeartLabCard() {
    var bpm by remember { mutableFloatStateOf(72f) }
    var selectedPartId by remember { mutableStateOf("LV") }
    val activePart = remember(selectedPartId) { HeartParts.first { it.id == selectedPartId } }
    val cardiacOutputMl = (bpm.toInt() * 70)

    val pulseDuration = (60000f / bpm.coerceIn(50f, 160f)).toInt().coerceIn(350, 1200)
    val transition = rememberInfiniteTransition(label = "heart_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(pulseDuration / 2, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    val oxyColor = Color(0xFFD9383A)
    val deoxyColor = Color(0xFF2B6CB0)
    val highlightColor = TrapAmberBright
    val outlineCol = MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Human Heart & Cardiac Output", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${bpm.toInt()} BPM", style = MaterialTheme.typography.labelLarge, color = oxyColor, fontWeight = FontWeight.Bold)
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f + 12f
                    val unit = size.minDimension * 0.36f * pulse

                    // Pulmonary Artery (top-left, deoxygenated)
                    drawRoundRect(
                        color = if (selectedPartId == "PA") highlightColor else deoxyColor,
                        topLeft = Offset(cx - unit * 0.65f, cy - unit * 1.18f),
                        size = Size(unit * 0.48f, unit * 0.72f),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    // Aorta (top-right arch, oxygenated)
                    drawRoundRect(
                        color = if (selectedPartId == "AO") highlightColor else oxyColor,
                        topLeft = Offset(cx + unit * 0.14f, cy - unit * 1.25f),
                        size = Size(unit * 0.52f, unit * 0.78f),
                        cornerRadius = CornerRadius(18f, 18f),
                    )
                    // RA (screen-left upper = anatomical right atrium)
                    drawRoundRect(
                        color = if (selectedPartId == "RA") highlightColor else deoxyColor.copy(alpha = 0.85f),
                        topLeft = Offset(cx - unit * 0.95f, cy - unit * 0.62f),
                        size = Size(unit * 0.9f, unit * 0.62f),
                        cornerRadius = CornerRadius(24f, 24f),
                    )
                    // LA (screen-right upper = anatomical left atrium)
                    drawRoundRect(
                        color = if (selectedPartId == "LA") highlightColor else oxyColor.copy(alpha = 0.85f),
                        topLeft = Offset(cx + unit * 0.05f, cy - unit * 0.62f),
                        size = Size(unit * 0.9f, unit * 0.62f),
                        cornerRadius = CornerRadius(24f, 24f),
                    )
                    // RV (screen-left lower)
                    drawRoundRect(
                        color = if (selectedPartId == "RV") highlightColor else deoxyColor,
                        topLeft = Offset(cx - unit * 0.92f, cy + unit * 0.06f),
                        size = Size(unit * 0.86f, unit * 0.86f),
                        cornerRadius = CornerRadius(28f, 28f),
                    )
                    // LV (screen-right lower, thicker wall stroke)
                    drawRoundRect(
                        color = if (selectedPartId == "LV") highlightColor else oxyColor,
                        topLeft = Offset(cx + unit * 0.05f, cy + unit * 0.06f),
                        size = Size(unit * 0.94f, unit * 0.94f),
                        cornerRadius = CornerRadius(32f, 32f),
                    )
                    drawRoundRect(
                        color = outlineCol.copy(alpha = 0.35f),
                        topLeft = Offset(cx + unit * 0.05f, cy + unit * 0.06f),
                        size = Size(unit * 0.94f, unit * 0.94f),
                        cornerRadius = CornerRadius(32f, 32f),
                        style = Stroke(width = 7f),
                    )
                    // Septum divider line
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f),
                        start = Offset(cx, cy - unit * 0.58f),
                        end = Offset(cx, cy + unit * 0.96f),
                        strokeWidth = 6f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("Heart Rate", "${bpm.toInt()} bpm", Modifier.weight(1f))
                LabMetricPill("Stroke Vol", "70 mL", Modifier.weight(1f))
                LabMetricPill("Cardiac Output", String.format(Locale.US, "%.2f L/m", cardiacOutputMl / 1000f), Modifier.weight(1f))
            }

            Text("Tap to adjust Heart Rate (50–160 BPM)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value = bpm, onValueChange = { bpm = it }, valueRange = 50f..160f)

            Text("Tap a chamber / vessel to inspect", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(HeartParts) { part ->
                    FilterChip(
                        selected = selectedPartId == part.id,
                        onClick = { selectedPartId = part.id },
                        label = { Text(part.shortLabel) },
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = (if (activePart.oxygenated) oxyColor else deoxyColor).copy(alpha = 0.1f),
                border = BorderStroke(1.dp, (if (activePart.oxygenated) oxyColor else deoxyColor).copy(alpha = 0.35f)),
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
private fun CellLabCard() {
    var selectedId by remember { mutableStateOf("MITO") }
    val active = remember(selectedId) { CellOrganelles.first { it.id == selectedId } }
    val ringColor = TrapAmberBright
    val membraneCol = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Eukaryotic Cell Organelle Inspector", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension * 0.45f

                    // Plasma membrane + cytoplasm
                    drawCircle(color = membraneCol.copy(alpha = 0.08f), radius = r, center = Offset(cx, cy))
                    drawCircle(color = membraneCol.copy(alpha = 0.55f), radius = r, center = Offset(cx, cy), style = Stroke(width = 6f))

                    // Nucleus
                    val nucPos = Offset(cx - r * 0.08f, cy - r * 0.08f)
                    drawCircle(color = Color(0xFF5B4BDB).copy(alpha = 0.78f), radius = r * 0.34f, center = nucPos)
                    drawCircle(color = Color.White.copy(alpha = 0.55f), radius = r * 0.12f, center = nucPos)
                    if (selectedId == "NUCLEUS") drawCircle(ringColor, radius = r * 0.38f, center = nucPos, style = Stroke(width = 7f))

                    // ER arcs around nucleus
                    drawArc(
                        color = if (selectedId == "ER") ringColor else Color(0xFF0E9AA7),
                        startAngle = 120f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(nucPos.x - r * 0.52f, nucPos.y - r * 0.52f),
                        size = Size(r * 1.04f, r * 1.04f),
                        style = Stroke(width = if (selectedId == "ER") 14f else 9f, cap = StrokeCap.Round),
                    )

                    // Mitochondria
                    val mitoTL = Offset(cx + r * 0.36f, cy - r * 0.42f)
                    drawRoundRect(
                        color = Color(0xFFE0533C),
                        topLeft = mitoTL,
                        size = Size(r * 0.46f, r * 0.24f),
                        cornerRadius = CornerRadius(24f, 24f),
                    )
                    if (selectedId == "MITO") {
                        drawRoundRect(ringColor, topLeft = Offset(mitoTL.x - 6f, mitoTL.y - 6f), size = Size(r * 0.46f + 12f, r * 0.24f + 12f), cornerRadius = CornerRadius(26f, 26f), style = Stroke(width = 6f))
                    }

                    // Golgi
                    val golgiY = cy + r * 0.44f
                    repeat(3) { idx ->
                        drawLine(
                            color = if (selectedId == "GOLGI") ringColor else Color(0xFFF5A623),
                            start = Offset(cx - r * 0.36f, golgiY + idx * 14f),
                            end = Offset(cx + r * 0.16f, golgiY + idx * 14f),
                            strokeWidth = if (selectedId == "GOLGI") 10f else 7f,
                            cap = StrokeCap.Round,
                        )
                    }

                    // Ribosomes
                    val riboPoints = listOf(
                        Offset(cx - r * 0.56f, cy - r * 0.48f),
                        Offset(cx - r * 0.64f, cy - r * 0.24f),
                        Offset(cx + r * 0.54f, cy + r * 0.12f),
                        Offset(cx + r * 0.42f, cy + r * 0.38f),
                    )
                    riboPoints.forEach { pt ->
                        drawCircle(
                            color = if (selectedId == "RIBO") ringColor else Color(0xFF2E9E5B),
                            radius = if (selectedId == "RIBO") 11f else 7f,
                            center = pt,
                        )
                    }

                    // Lysosome
                    val lysoPos = Offset(cx + r * 0.48f, cy + r * 0.48f)
                    drawCircle(color = Color(0xFFD63384), radius = r * 0.12f, center = lysoPos)
                    if (selectedId == "LYSO") drawCircle(ringColor, radius = r * 0.16f, center = lysoPos, style = Stroke(width = 6f))
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CellOrganelles) { org ->
                    FilterChip(
                        selected = selectedId == org.id,
                        onClick = { selectedId = org.id },
                        label = { Text(org.label) },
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
private fun DnaLabCard() {
    var gcPercent by remember { mutableFloatStateOf(40f) }
    val gc = gcPercent.toInt()
    val gPct = gc / 2f
    val cPct = gc / 2f
    val aPct = (100 - gc) / 2f
    val tPct = (100 - gc) / 2f
    val hBondsPer100 = 200 + gc // 2*(100-gc) + 3*gc

    val transition = rememberInfiniteTransition(label = "dna_spin")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "helix_phase",
    )

    val backboneA = BiologyAccent
    val backboneB = PhysicsAccent
    val gcColor = ChemistryAccent
    val atColor = TrapAmberBright

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("DNA Double Helix & Chargaff's Rule", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp)) {
                    val count = 14
                    val stepY = size.height / (count - 1).coerceAtLeast(1)
                    val cx = size.width / 2f
                    val amp = size.width * 0.34f
                    val path1 = Path()
                    val path2 = Path()

                    for (i in 0 until count) {
                        val angle = phase + i * 0.55f
                        val y = i * stepY
                        val x1 = cx + sin(angle) * amp
                        val x2 = cx - sin(angle) * amp
                        val isGcRung = (i * 100 / count) < gc
                        drawLine(
                            color = if (isGcRung) gcColor else atColor,
                            start = Offset(x1, y),
                            end = Offset(x2, y),
                            strokeWidth = if (isGcRung) 7f else 4.5f,
                            cap = StrokeCap.Round,
                        )
                        val depth1 = 0.7f + 0.3f * cos(angle)
                        val depth2 = 0.7f - 0.3f * cos(angle)
                        drawCircle(backboneA, radius = 9f * depth1, center = Offset(x1, y))
                        drawCircle(backboneB, radius = 9f * depth2, center = Offset(x2, y))
                        if (i == 0) {
                            path1.moveTo(x1, y)
                            path2.moveTo(x2, y)
                        } else {
                            path1.lineTo(x1, y)
                            path2.lineTo(x2, y)
                        }
                    }
                    drawPath(path1, color = backboneA.copy(alpha = 0.65f), style = Stroke(width = 4f))
                    drawPath(path2, color = backboneB.copy(alpha = 0.65f), style = Stroke(width = 4f))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("A = T", "${aPct.toInt()}% each", Modifier.weight(1f))
                LabMetricPill("G = C", "${gPct.toInt()}% each", Modifier.weight(1f))
                LabMetricPill("H-Bonds/100bp", "$hBondsPer100", Modifier.weight(1f))
            }

            Text("GC Content: $gc% (Higher GC → Higher Tm melting temp)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Slider(value = gcPercent, onValueChange = { gcPercent = it }, valueRange = 20f..80f)

            Text(
                text = "Legend: Purple rungs = G≡C (3 H-bonds) • Amber rungs = A=T (2 H-bonds)\nNCERT B-DNA facts: Pitch = 3.4 nm (10 bp/turn) • Rise = 0.34 nm/bp • Diameter = 2.0 nm • Chargaff: (A+G)/(T+C) = 1.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun LabMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
