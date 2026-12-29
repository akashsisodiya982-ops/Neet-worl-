package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ChemistryAccent
import com.example.ui.theme.TrapAmberBright
import kotlin.math.cos
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class AtomNode(
    val pos: Vec3,
    val radius: Float,
    val coreColor: Color,
    val highlightColor: Color,
    val isLonePair: Boolean = false,
)

private data class Molecule3DSpec(
    val id: String,
    val formula: String,
    val name: String,
    val hybridization: String,
    val bondAngle: String,
    val geometry: String,
    val lonePairs: Int,
    val neetTrap: String,
    val centerColor: Color,
    val atoms: List<AtomNode>,
    val bonds: List<Pair<Int, Int>>,
)

private val VseprMolecules = listOf(
    Molecule3DSpec(
        id = "CH4",
        formula = "CH₄",
        name = "Methane",
        hybridization = "sp³",
        bondAngle = "109.5°",
        geometry = "Tetrahedral",
        lonePairs = 0,
        neetTrap = "Zero lone pairs → ideal bond angle 109°28′ and non-polar (μ = 0).",
        centerColor = Color(0xFF475569),
        atoms = listOf(
            AtomNode(Vec3(0f, 0f, 0f), 28f, Color(0xFF334155), Color(0xFF94A3B8)),
            AtomNode(Vec3(0.75f, 0.75f, 0.75f), 17f, Color(0xFF38BDF8), Color(0xFFE0F2FE)),
            AtomNode(Vec3(-0.75f, -0.75f, 0.75f), 17f, Color(0xFF38BDF8), Color(0xFFE0F2FE)),
            AtomNode(Vec3(-0.75f, 0.75f, -0.75f), 17f, Color(0xFF38BDF8), Color(0xFFE0F2FE)),
            AtomNode(Vec3(0.75f, -0.75f, -0.75f), 17f, Color(0xFF38BDF8), Color(0xFFE0F2FE)),
        ),
        bonds = listOf(0 to 1, 0 to 2, 0 to 3, 0 to 4),
    ),
    Molecule3DSpec(
        id = "NH3",
        formula = "NH₃",
        name = "Ammonia",
        hybridization = "sp³",
        bondAngle = "107°",
        geometry = "Trigonal Pyramidal",
        lonePairs = 1,
        neetTrap = "Electron geometry is Tetrahedral, but molecular shape is Pyramidal due to 1 lone pair compressing the angle.",
        centerColor = Color(0xFF2563EB),
        atoms = listOf(
            AtomNode(Vec3(0f, 0.1f, 0f), 28f, Color(0xFF1D4ED8), Color(0xFF93C5FD)),
            AtomNode(Vec3(0.95f, -0.45f, 0.55f), 16f, Color(0xFFE2E8F0), Color(0xFFFFFFFF)),
            AtomNode(Vec3(-0.95f, -0.45f, 0.55f), 16f, Color(0xFFE2E8F0), Color(0xFFFFFFFF)),
            AtomNode(Vec3(0f, -0.45f, -1.05f), 16f, Color(0xFFE2E8F0), Color(0xFFFFFFFF)),
            AtomNode(Vec3(0f, 1.02f, 0f), 14f, TrapAmberBright, Color(0xFFFEF08A), isLonePair = true),
        ),
        bonds = listOf(0 to 1, 0 to 2, 0 to 3),
    ),
    Molecule3DSpec(
        id = "H2O",
        formula = "H₂O",
        name = "Water",
        hybridization = "sp³",
        bondAngle = "104.5°",
        geometry = "Bent (V-Shape)",
        lonePairs = 2,
        neetTrap = "2 lone pairs give lp–lp > lp–bp > bp–bp repulsion, reducing angle from 109.5° to 104.5°.",
        centerColor = Color(0xFFDC2626),
        atoms = listOf(
            AtomNode(Vec3(0f, 0.05f, 0f), 30f, Color(0xFFDC2626), Color(0xFFFCA5A5)),
            AtomNode(Vec3(-0.92f, -0.62f, 0f), 17f, Color(0xFFE2E8F0), Color(0xFFFFFFFF)),
            AtomNode(Vec3(0.92f, -0.62f, 0f), 17f, Color(0xFFE2E8F0), Color(0xFFFFFFFF)),
            AtomNode(Vec3(0f, 0.78f, 0.68f), 13f, TrapAmberBright, Color(0xFFFEF08A), isLonePair = true),
            AtomNode(Vec3(0f, 0.78f, -0.68f), 13f, TrapAmberBright, Color(0xFFFEF08A), isLonePair = true),
        ),
        bonds = listOf(0 to 1, 0 to 2),
    ),
    Molecule3DSpec(
        id = "BF3",
        formula = "BF₃",
        name = "Boron Trifluoride",
        hybridization = "sp²",
        bondAngle = "120°",
        geometry = "Trigonal Planar",
        lonePairs = 0,
        neetTrap = "Electron-deficient Lewis acid (6 e⁻ around B) yet zero dipole moment (μ = 0) by symmetry.",
        centerColor = Color(0xFF9333EA),
        atoms = listOf(
            AtomNode(Vec3(0f, 0f, 0f), 26f, Color(0xFF7E22CE), Color(0xFFD8B4FE)),
            AtomNode(Vec3(1.1f, 0f, 0f), 19f, Color(0xFF10B981), Color(0xFFA7F3D0)),
            AtomNode(Vec3(-0.55f, 0.95f, 0f), 19f, Color(0xFF10B981), Color(0xFFA7F3D0)),
            AtomNode(Vec3(-0.55f, -0.95f, 0f), 19f, Color(0xFF10B981), Color(0xFFA7F3D0)),
        ),
        bonds = listOf(0 to 1, 0 to 2, 0 to 3),
    ),
    Molecule3DSpec(
        id = "SF6",
        formula = "SF₆",
        name = "Sulfur Hexafluoride",
        hybridization = "sp³d²",
        bondAngle = "90°",
        geometry = "Octahedral",
        lonePairs = 0,
        neetTrap = "All 6 S–F bonds are identical in length; symmetrical octahedron → non-polar & kinetically inert.",
        centerColor = Color(0xFFF59E0B),
        atoms = listOf(
            AtomNode(Vec3(0f, 0f, 0f), 27f, Color(0xFFD97706), Color(0xFFFDE68A)),
            AtomNode(Vec3(1.08f, 0f, 0f), 17f, Color(0xFF10B981), Color(0xFFA7F3D0)),
            AtomNode(Vec3(-1.08f, 0f, 0f), 17f, Color(0xFF10B981), Color(0xFFA7F3D0)),
            AtomNode(Vec3(0f, 1.08f, 0f), 17f, Color(0xFF10B981), Color(0xFFA7F3D0)),
            AtomNode(Vec3(0f, -1.08f, 0f), 17f, Color(0xFF10B981), Color(0xFFA7F3D0)),
            AtomNode(Vec3(0f, 0f, 1.08f), 17f, Color(0xFF10B981), Color(0xFFA7F3D0)),
            AtomNode(Vec3(0f, 0f, -1.08f), 17f, Color(0xFF10B981), Color(0xFFA7F3D0)),
        ),
        bonds = listOf(0 to 1, 0 to 2, 0 to 3, 0 to 4, 0 to 5, 0 to 6),
    ),
)

@Composable
internal fun VseprMolecule3DLabCard() {
    var selectedId by remember { mutableStateOf("CH4") }
    var yaw by remember { mutableFloatStateOf(0.55f) }
    var pitch by remember { mutableFloatStateOf(0.32f) }
    var autoSpin by remember { mutableStateOf(true) }

    val molecule = remember(selectedId) { VseprMolecules.first { it.id == selectedId } }

    LaunchedEffect(autoSpin) {
        if (!autoSpin) return@LaunchedEffect
        var lastMs = withFrameMillis { it }
        while (autoSpin) {
            val nowMs = withFrameMillis { it }
            val dt = ((nowMs - lastMs) / 1000f).coerceIn(0f, 0.08f)
            lastMs = nowMs
            yaw += dt * 0.85f
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("virtual_lab_chemistry_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "3D VSEPR Molecule Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Drag with finger to rotate in 3D • Amber = Lone Pairs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { autoSpin = !autoSpin },
                    modifier = Modifier.testTag("chem_autospin_toggle"),
                ) {
                    Icon(
                        imageVector = if (autoSpin) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (autoSpin) "Pause 3D rotation" else "Auto rotate 3D molecule",
                        tint = ChemistryAccent,
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VseprMolecules, key = { it.id }) { m ->
                    FilterChip(
                        selected = m.id == selectedId,
                        onClick = { selectedId = m.id },
                        label = { Text(m.formula, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChemistryAccent,
                            selectedLabelColor = Color.White,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            // Deep glossy dark-lab 3D viewport
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A1120),
                border = BorderStroke(1.dp, ChemistryAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            autoSpin = false
                            yaw += dragAmount.x * 0.011f
                            pitch = (pitch - dragAmount.y * 0.011f).coerceIn(-1.4f, 1.4f)
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val scaleUnit = size.minDimension * 0.30f
                    val camDist = 3.8f

                    // Subtle volumetric spotlight background
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(molecule.centerColor.copy(alpha = 0.25f), Color(0xFF0A1120)),
                            center = Offset(cx, cy),
                            radius = size.minDimension * 0.72f,
                        )
                    )

                    // Project all 3D atom coordinates through yaw/pitch rotation
                    val cyaw = cos(yaw)
                    val syaw = sin(yaw)
                    val cpitch = cos(pitch)
                    val spitch = sin(pitch)

                    data class Projected(val index: Int, val sx: Float, val sy: Float, val z: Float, val pScale: Float, val atom: AtomNode)

                    val projected = molecule.atoms.mapIndexed { idx, atom ->
                        val x1 = atom.pos.x * cyaw + atom.pos.z * syaw
                        val z1 = -atom.pos.x * syaw + atom.pos.z * cyaw
                        val y2 = atom.pos.y * cpitch - z1 * spitch
                        val z2 = atom.pos.y * spitch + z1 * cpitch
                        val perspective = camDist / (camDist - z2)
                        Projected(
                            index = idx,
                            sx = cx + x1 * scaleUnit * perspective,
                            sy = cy - y2 * scaleUnit * perspective,
                            z = z2,
                            pScale = perspective,
                            atom = atom,
                        )
                    }

                    // Draw shaded 3D cylinder bonds sorted back-to-front by avg Z
                    molecule.bonds
                        .sortedBy { (a, b) -> (projected[a].z + projected[b].z) * 0.5f }
                        .forEach { (aIdx, bIdx) ->
                            val a = projected[aIdx]
                            val b = projected[bIdx]
                            val avgScale = ((a.pScale + b.pScale) * 0.5f).coerceIn(0.7f, 1.4f)
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFF64748B), Color(0xFFE2E8F0), Color(0xFF475569)),
                                    start = Offset(a.sx, a.sy),
                                    end = Offset(b.sx, b.sy),
                                ),
                                start = Offset(a.sx, a.sy),
                                end = Offset(b.sx, b.sy),
                                strokeWidth = 11f * avgScale,
                                cap = StrokeCap.Round,
                            )
                        }

                    // Draw depth-sorted glossy 3D spheres / glowing lone pairs
                    projected.sortedBy { it.z }.forEach { p ->
                        val r = p.atom.radius * p.pScale
                        if (p.atom.isLonePair) {
                            // Translucent glowing electron cloud lobe
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        p.atom.highlightColor.copy(alpha = 0.85f),
                                        p.atom.coreColor.copy(alpha = 0.40f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(p.sx, p.sy),
                                    radius = r * 1.9f,
                                ),
                                radius = r * 1.9f,
                                center = Offset(p.sx, p.sy),
                            )
                            drawCircle(
                                color = Color(0xFFFEF08A),
                                radius = r * 0.30f,
                                center = Offset(p.sx - r * 0.32f, p.sy),
                            )
                            drawCircle(
                                color = Color(0xFFFEF08A),
                                radius = r * 0.30f,
                                center = Offset(p.sx + r * 0.32f, p.sy),
                            )
                        } else {
                            // Soft ambient aura
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(p.atom.coreColor.copy(alpha = 0.35f), Color.Transparent),
                                    center = Offset(p.sx, p.sy),
                                    radius = r * 1.55f,
                                ),
                                radius = r * 1.55f,
                                center = Offset(p.sx, p.sy),
                            )
                            // Glossy shaded sphere
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        p.atom.highlightColor,
                                        p.atom.coreColor,
                                        Color(0xFF0F172A),
                                    ),
                                    center = Offset(p.sx - r * 0.34f, p.sy - r * 0.34f),
                                    radius = r * 1.38f,
                                ),
                                radius = r,
                                center = Offset(p.sx, p.sy),
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("Hybrid.", molecule.hybridization, Modifier.weight(1f))
                LabMetricPill("Angle", molecule.bondAngle, Modifier.weight(1f))
                LabMetricPill("Lone Pairs", molecule.lonePairs.toString(), Modifier.weight(1f))
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ChemistryAccent.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, ChemistryAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${molecule.name} (${molecule.formula})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• ${molecule.geometry}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChemistryAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "NEET Trap: ${molecule.neetTrap}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
