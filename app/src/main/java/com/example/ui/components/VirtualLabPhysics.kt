package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PhysicsAccent
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TrapAmberBright
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal enum class PhysicsLabKind(val label: String) {
    OHMS_LAW("Ohm's Law"),
    OPTICS("Thin Lens Optics"),
    PROJECTILE("Projectile Motion"),
}

@Composable
internal fun OhmsLawLabCard() {
    var voltage by remember { mutableFloatStateOf(12f) }
    var r1 by remember { mutableFloatStateOf(4f) }
    var r2 by remember { mutableFloatStateOf(8f) }
    var isParallel by remember { mutableStateOf(false) }

    val rEq = if (isParallel) (r1 * r2) / (r1 + r2) else r1 + r2
    val current = voltage / rEq
    val power = voltage * current
    val glowStrength = (power / 80f).coerceIn(0.12f, 1f)

    val transition = rememberInfiniteTransition(label = "electron_flow")
    val rawPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "flow_phase",
    )
    val speedFactor = (current / 2f).coerceIn(0.25f, 4f)
    val flowPhase = (rawPhase * speedFactor) % 1f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ohm's Law & Glowing Circuit Lab", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (isParallel) "PARALLEL" else "SERIES", style = MaterialTheme.typography.labelLarge, color = PhysicsAccent, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !isParallel, onClick = { isParallel = false }, label = { Text("Series") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = isParallel, onClick = { isParallel = true }, label = { Text("Parallel") }, modifier = Modifier.heightIn(min = 48.dp))
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A1120),
                border = BorderStroke(1.dp, PhysicsAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                    val left = 24f
                    val right = size.width - 24f
                    val top = 30f
                    val bottom = size.height - 26f
                    val midY = (top + bottom) / 2f
                    val midX = (left + right) / 2f

                    // Glowing wires
                    val wireCol = Color(0xFF64748B)
                    drawLine(wireCol, Offset(left, top), Offset(right, top), strokeWidth = 5.5f)
                    drawLine(wireCol, Offset(right, top), Offset(right, bottom), strokeWidth = 5.5f)
                    drawLine(wireCol, Offset(right, bottom), Offset(left, bottom), strokeWidth = 5.5f)
                    drawLine(wireCol, Offset(left, bottom), Offset(left, top), strokeWidth = 5.5f)

                    // Shaded glowing bulb on bottom wire whose brightness scales with Power
                    val bulbCenter = Offset(midX, bottom)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFEF08A).copy(alpha = 0.9f * glowStrength),
                                TrapAmberBright.copy(alpha = 0.45f * glowStrength),
                                Color.Transparent,
                            ),
                            center = bulbCenter,
                            radius = 34f + 46f * glowStrength,
                        ),
                        radius = 34f + 46f * glowStrength,
                        center = bulbCenter,
                    )
                    drawCircle(
                        color = Color(0xFFE2E8F0).copy(alpha = 0.45f),
                        radius = 20f,
                        center = bulbCenter,
                        style = Stroke(width = 3f),
                    )
                    drawCircle(Color(0xFFFEF08A).copy(alpha = 0.4f + 0.6f * glowStrength), radius = 10f, center = bulbCenter)

                    // Metallic Battery terminals on left
                    drawLine(Color(0xFFEF4444), Offset(left - 22f, midY - 12f), Offset(left + 22f, midY - 12f), strokeWidth = 8f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF94A3B8), Offset(left - 12f, midY + 12f), Offset(left + 12f, midY + 12f), strokeWidth = 5f, cap = StrokeCap.Round)

                    // Glowing Resistors
                    val resBrush = Brush.horizontalGradient(listOf(Color(0xFFD97706), Color(0xFFFDE68A), Color(0xFFD97706)))
                    if (!isParallel) {
                        drawLine(resBrush, Offset(left + (right - left) * 0.18f, top), Offset(left + (right - left) * 0.42f, top), strokeWidth = 16f, cap = StrokeCap.Round)
                        drawLine(resBrush, Offset(left + (right - left) * 0.58f, top), Offset(left + (right - left) * 0.82f, top), strokeWidth = 16f, cap = StrokeCap.Round)
                    } else {
                        val branchY = top + (bottom - top) * 0.45f
                        drawLine(wireCol, Offset(left + (right - left) * 0.2f, top), Offset(left + (right - left) * 0.2f, branchY), strokeWidth = 5.5f)
                        drawLine(wireCol, Offset(left + (right - left) * 0.8f, top), Offset(left + (right - left) * 0.8f, branchY), strokeWidth = 5.5f)
                        drawLine(wireCol, Offset(left + (right - left) * 0.2f, branchY), Offset(left + (right - left) * 0.8f, branchY), strokeWidth = 5.5f)
                        drawLine(resBrush, Offset(left + (right - left) * 0.35f, top), Offset(left + (right - left) * 0.65f, top), strokeWidth = 16f, cap = StrokeCap.Round)
                        drawLine(resBrush, Offset(left + (right - left) * 0.35f, branchY), Offset(left + (right - left) * 0.65f, branchY), strokeWidth = 16f, cap = StrokeCap.Round)
                    }

                    // Glowing moving electrons
                    val loopDots = 12
                    val w = right - left
                    val h = bottom - top
                    val perim = 2f * (w + h)
                    repeat(loopDots) { idx ->
                        val d = ((idx.toFloat() / loopDots) + flowPhase) % 1f * perim
                        val pt = when {
                            d < w -> Offset(left + d, top)
                            d < w + h -> Offset(right, top + (d - w))
                            d < 2f * w + h -> Offset(right - (d - w - h), bottom)
                            else -> Offset(left, bottom - (d - 2f * w - h))
                        }
                        drawCircle(Color(0xFF38BDF8).copy(alpha = 0.35f), radius = 10f, center = pt)
                        drawCircle(Color(0xFFE0F2FE), radius = 4.5f, center = pt)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("R_eq", String.format(Locale.US, "%.2f Ω", rEq), Modifier.weight(1f))
                LabMetricPill("Current (I)", String.format(Locale.US, "%.2f A", current), Modifier.weight(1f))
                LabMetricPill("Power (P)", String.format(Locale.US, "%.1f W", power), Modifier.weight(1f))
            }

            Text("Voltage (V): ${voltage.toInt()} V", style = MaterialTheme.typography.labelMedium)
            Slider(value = voltage, onValueChange = { voltage = it }, valueRange = 2f..24f)

            Text("Resistor R₁: ${r1.toInt()} Ω", style = MaterialTheme.typography.labelMedium)
            Slider(value = r1, onValueChange = { r1 = it }, valueRange = 2f..20f)

            Text("Resistor R₂: ${r2.toInt()} Ω", style = MaterialTheme.typography.labelMedium)
            Slider(value = r2, onValueChange = { r2 = it }, valueRange = 2f..20f)

            val branchDetail = if (isParallel) {
                String.format(Locale.US, "Parallel: Same V across both • I₁ = %.2f A, I₂ = %.2f A", voltage / r1, voltage / r2)
            } else {
                String.format(Locale.US, "Series: Same I through both • V₁ = %.1f V, V₂ = %.1f V", current * r1, current * r2)
            }
            Text(branchDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ThinLensOpticsLabCard() {
    var isConvex by remember { mutableStateOf(true) }
    var focalLen by remember { mutableFloatStateOf(12f) }
    var objDist by remember { mutableFloatStateOf(28f) }

    val f = if (isConvex) focalLen else -focalLen
    val u = -objDist
    val invV = (1f / f) + (1f / u)
    val atInfinity = abs(invV) < 0.002f
    val v = if (atInfinity) Float.POSITIVE_INFINITY else 1f / invV
    val m = if (atInfinity) Float.POSITIVE_INFINITY else v / u

    val natureText = when {
        atInfinity -> "Image at Infinity (Parallel refracted rays)"
        v > 0f -> {
            val sizeLabel = if (abs(m) > 1.05f) "Magnified" else if (abs(m) < 0.95f) "Diminished" else "Same size"
            "Real • Inverted • $sizeLabel"
        }
        else -> {
            val sizeLabel = if (abs(m) > 1.05f) "Magnified" else "Diminished"
            "Virtual • Erect • $sizeLabel"
        }
    }

    val rayCol = Color(0xFFFBBF24)
    val objCol = Color(0xFF34D399)
    val imgCol = Color(0xFFF87171)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Glass Thin Lens Ray Lab (1/v − 1/u = 1/f)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = isConvex, onClick = { isConvex = true }, label = { Text("Convex (+f)") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = !isConvex, onClick = { isConvex = false }, label = { Text("Concave (−f)") }, modifier = Modifier.heightIn(min = 48.dp))
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A1120),
                border = BorderStroke(1.dp, PhysicsAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val pxPerCm = (size.width * 0.44f) / 60f
                    val objH = size.height * 0.24f
                    val lensHalfH = size.height * 0.43f

                    // Subtle optical bench principal axis
                    drawLine(Color(0xFF475569), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 3f)

                    // Shaded curved glass lens body
                    val bulge = if (isConvex) 22f else -14f
                    val lensPath = Path().apply {
                        moveTo(cx, cy - lensHalfH)
                        quadraticTo(cx + bulge, cy, cx, cy + lensHalfH)
                        quadraticTo(cx - bulge, cy, cx, cy - lensHalfH)
                        close()
                    }
                    drawPath(
                        lensPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF0EA5E9).copy(alpha = 0.22f), Color(0xFFE0F2FE).copy(alpha = 0.55f), Color(0xFF0284C7).copy(alpha = 0.22f)),
                            startX = cx - 22f,
                            endX = cx + 22f,
                        ),
                    )
                    drawPath(lensPath, color = Color(0xFF7DD3FC), style = Stroke(width = 3.5f))

                    // Glowing F & 2F dots
                    listOf(-2, -1, 1, 2).forEach { mult ->
                        val fx = cx + mult * focalLen * pxPerCm
                        if (fx in 8f..(size.width - 8f)) {
                            drawCircle(Color(0xFF38BDF8), radius = if (abs(mult) == 1) 6f else 4f, center = Offset(fx, cy))
                        }
                    }

                    // Object arrow
                    val objX = (cx + u * pxPerCm).coerceIn(10f, cx - 10f)
                    val objTop = Offset(objX, cy - objH)
                    drawLine(objCol, Offset(objX, cy), objTop, strokeWidth = 6f, cap = StrokeCap.Round)
                    drawCircle(objCol, radius = 6.5f, center = objTop)

                    // Glowing Ray 1 (parallel → refracted through F)
                    drawLine(rayCol.copy(alpha = 0.35f), objTop, Offset(cx, objTop.y), strokeWidth = 8f)
                    drawLine(rayCol, objTop, Offset(cx, objTop.y), strokeWidth = 3.5f)
                    val focusX = cx + f * pxPerCm
                    val slope1 = (cy - objTop.y) / (focusX - cx).let { if (abs(it) < 1f) 1f else it }
                    val farRightY = objTop.y + slope1 * (size.width - cx)
                    drawLine(rayCol.copy(alpha = 0.35f), Offset(cx, objTop.y), Offset(size.width, farRightY), strokeWidth = 8f)
                    drawLine(rayCol, Offset(cx, objTop.y), Offset(size.width, farRightY), strokeWidth = 3.5f)

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    if (!atInfinity && v < 0f) {
                        val farLeftY = objTop.y + slope1 * (0f - cx)
                        drawLine(rayCol.copy(alpha = 0.65f), Offset(cx, objTop.y), Offset(0f, farLeftY), strokeWidth = 3f, pathEffect = dashEffect)
                    }

                    // Ray 2 (optical center)
                    val slope2 = (cy - objTop.y) / (cx - objX).let { if (abs(it) < 1f) 1f else it }
                    drawLine(rayCol.copy(alpha = 0.3f), objTop, Offset(size.width, cy + slope2 * (size.width - cx)), strokeWidth = 7f)
                    drawLine(rayCol, objTop, Offset(size.width, cy + slope2 * (size.width - cx)), strokeWidth = 3f)

                    // Image arrow
                    if (!atInfinity) {
                        val imgX = cx + v * pxPerCm
                        val imgH = (objH * m).coerceIn(-size.height * 0.44f, size.height * 0.44f)
                        if (imgX in 8f..(size.width - 8f)) {
                            drawLine(
                                color = imgCol,
                                start = Offset(imgX, cy),
                                end = Offset(imgX, cy - imgH),
                                strokeWidth = 6f,
                                cap = StrokeCap.Round,
                                pathEffect = if (v < 0f) dashEffect else null,
                            )
                            drawCircle(imgCol, radius = 6.5f, center = Offset(imgX, cy - imgH))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("Image (v)", if (atInfinity) "∞" else String.format(Locale.US, "%.1f cm", v), Modifier.weight(1f))
                LabMetricPill("Mag (m)", if (atInfinity) "∞" else String.format(Locale.US, "%.2f×", m), Modifier.weight(1f))
                LabMetricPill("f", String.format(Locale.US, "%+.0f cm", f), Modifier.weight(1f))
            }

            Text(natureText, style = MaterialTheme.typography.titleSmall, color = imgCol, fontWeight = FontWeight.Bold)

            Text("Object Distance |u|: ${objDist.toInt()} cm", style = MaterialTheme.typography.labelMedium)
            Slider(value = objDist, onValueChange = { objDist = it }, valueRange = 8f..58f)

            Text("Focal Length |f|: ${focalLen.toInt()} cm", style = MaterialTheme.typography.labelMedium)
            Slider(value = focalLen, onValueChange = { focalLen = it }, valueRange = 6f..24f)
        }
    }
}

@Composable
internal fun ProjectileMotionLabCard() {
    var speed by remember { mutableFloatStateOf(30f) }
    var angleDeg by remember { mutableFloatStateOf(45f) }
    var launchTrigger by remember { mutableIntStateOf(0) }
    var progressT by remember { mutableFloatStateOf(0.38f) }

    val g = 10f
    val thetaRad = (angleDeg * PI / 180.0).toFloat()
    val ux = speed * cos(thetaRad)
    val uy = speed * sin(thetaRad)
    val timeOfFlight = (2f * uy) / g
    val maxHeight = (uy * uy) / (2f * g)
    val range = (speed * speed * sin(2f * thetaRad)) / g

    LaunchedEffect(launchTrigger, speed, angleDeg) {
        if (launchTrigger == 0) return@LaunchedEffect
        val startMs = withFrameMillis { it }
        val durationMs = (timeOfFlight * 550f).coerceIn(900f, 3500f)
        while (true) {
            val nowMs = withFrameMillis { it }
            val frac = ((nowMs - startMs) / durationMs).coerceIn(0f, 1f)
            progressT = frac
            if (frac >= 1f) break
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Projectile Vector Lab (g = 10 m/s²)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("θ = ${angleDeg.toInt()}°", style = MaterialTheme.typography.labelLarge, color = PhysicsAccent, fontWeight = FontWeight.Bold)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A1120),
                border = BorderStroke(1.dp, PhysicsAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    val groundY = size.height - 16f
                    val startX = 16f
                    val maxVisualRange = 260f
                    val maxVisualHeight = 130f
                    val scaleX = (size.width - 32f) / maxVisualRange
                    val scaleY = (groundY - 22f) / maxVisualHeight

                    // Subtle coordinate grid
                    repeat(4) { i ->
                        val gy = groundY - (i + 1) * (groundY - 22f) / 4f
                        drawLine(Color(0xFF1E293B), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.5f)
                    }
                    // Ground surface
                    drawLine(Color(0xFF64748B), Offset(0f, groundY), Offset(size.width, groundY), strokeWidth = 5f)

                    // Trajectory curve
                    val traj = Path()
                    val samples = 60
                    for (i in 0..samples) {
                        val t = (i.toFloat() / samples) * timeOfFlight
                        val x = startX + ux * t * scaleX
                        val y = groundY - ((uy * t) - 0.5f * g * t * t).coerceAtLeast(0f) * scaleY
                        if (i == 0) traj.moveTo(x, y) else traj.lineTo(x, y)
                    }
                    drawPath(traj, color = Color(0xFF38BDF8).copy(alpha = 0.25f), style = Stroke(width = 10f, cap = StrokeCap.Round))
                    drawPath(traj, color = Color(0xFF38BDF8), style = Stroke(width = 4f, cap = StrokeCap.Round))

                    // Apex height marker
                    val apexX = startX + (range * 0.5f) * scaleX
                    val apexY = groundY - maxHeight * scaleY
                    drawLine(
                        Color(0xFF94A3B8).copy(alpha = 0.5f),
                        Offset(apexX, groundY),
                        Offset(apexX, apexY),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                    )
                    drawCircle(Color(0xFFE2E8F0), radius = 4.5f, center = Offset(apexX, apexY))

                    // Current ball + velocity vectors vx (green) and vy (coral)
                    val currT = progressT * timeOfFlight
                    val cx = startX + ux * currT * scaleX
                    val cy = groundY - ((uy * currT) - 0.5f * g * currT * currT).coerceAtLeast(0f) * scaleY
                    val vyNow = uy - g * currT
                    // Ground shadow ellipse cue
                    drawOval(
                        color = Color.Black.copy(alpha = 0.45f),
                        topLeft = Offset(cx - 12f, groundY - 4f),
                        size = androidx.compose.ui.geometry.Size(24f, 8f),
                    )
                    // vx vector
                    drawLine(SuccessEmerald, Offset(cx, cy), Offset(cx + ux * 1.15f, cy), strokeWidth = 5f, cap = StrokeCap.Round)
                    // vy vector
                    drawLine(Color(0xFFF87171), Offset(cx, cy), Offset(cx, cy - vyNow * 1.15f), strokeWidth = 5f, cap = StrokeCap.Round)
                    // Glossy ball
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFFEF08A), TrapAmberBright, Color(0xFF92400E)), center = Offset(cx - 4f, cy - 4f)),
                        radius = 12f,
                        center = Offset(cx, cy),
                    )
                }
            }

            Text(
                text = "Vector Key: Green = vₓ (constant u·cosθ) • Coral = vᵧ (zero at apex!)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("Range (R)", String.format(Locale.US, "%.1f m", range), Modifier.weight(1f))
                LabMetricPill("Height (H)", String.format(Locale.US, "%.1f m", maxHeight), Modifier.weight(1f))
                LabMetricPill("Time (T)", String.format(Locale.US, "%.2f s", timeOfFlight), Modifier.weight(1f))
            }

            Button(
                onClick = { launchTrigger += 1 },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Launch Projectile")
            }

            Text("Initial Speed (u): ${speed.toInt()} m/s", style = MaterialTheme.typography.labelMedium)
            Slider(value = speed, onValueChange = { speed = it }, valueRange = 10f..50f)

            Text("Launch Angle (θ): ${angleDeg.toInt()}° (Max Range at 45°)", style = MaterialTheme.typography.labelMedium)
            Slider(value = angleDeg, onValueChange = { angleDeg = it }, valueRange = 15f..75f)
        }
    }
}
