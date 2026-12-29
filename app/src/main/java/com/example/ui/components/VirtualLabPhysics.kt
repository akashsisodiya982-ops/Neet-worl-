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

    val transition = rememberInfiniteTransition(label = "electron_flow")
    val rawPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "flow_phase",
    )
    // Scale visual flow speed smoothly with current magnitude
    val speedFactor = (current / 2f).coerceIn(0.25f, 4f)
    val flowPhase = (rawPhase * speedFactor) % 1f

    val wireCol = MaterialTheme.colorScheme.onSurfaceVariant
    val electronCol = PhysicsAccent
    val resistorCol = TrapAmberBright

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ohm's Law & Circuit Lab", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (isParallel) "PARALLEL" else "SERIES", style = MaterialTheme.typography.labelLarge, color = PhysicsAccent, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !isParallel, onClick = { isParallel = false }, label = { Text("Series") })
                FilterChip(selected = isParallel, onClick = { isParallel = true }, label = { Text("Parallel") })
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                    val left = 24f
                    val right = size.width - 24f
                    val top = 28f
                    val bottom = size.height - 28f
                    val midY = (top + bottom) / 2f

                    // Outer loop wires
                    drawLine(wireCol, Offset(left, top), Offset(right, top), strokeWidth = 5f)
                    drawLine(wireCol, Offset(right, top), Offset(right, bottom), strokeWidth = 5f)
                    drawLine(wireCol, Offset(right, bottom), Offset(left, bottom), strokeWidth = 5f)
                    drawLine(wireCol, Offset(left, bottom), Offset(left, top), strokeWidth = 5f)

                    // Battery symbol on left
                    drawLine(Color(0xFFD9383A), Offset(left - 18f, midY - 12f), Offset(left + 18f, midY - 12f), strokeWidth = 7f, cap = StrokeCap.Round)
                    drawLine(wireCol, Offset(left - 10f, midY + 12f), Offset(left + 10f, midY + 12f), strokeWidth = 5f, cap = StrokeCap.Round)

                    if (!isParallel) {
                        // Two resistors on top branch
                        drawLine(resistorCol, Offset(left + (right - left) * 0.2f, top), Offset(left + (right - left) * 0.42f, top), strokeWidth = 14f, cap = StrokeCap.Round)
                        drawLine(resistorCol, Offset(left + (right - left) * 0.58f, top), Offset(left + (right - left) * 0.8f, top), strokeWidth = 14f, cap = StrokeCap.Round)
                    } else {
                        // Parallel inner branch
                        val branchY = top + (bottom - top) * 0.45f
                        drawLine(wireCol, Offset(left + (right - left) * 0.2f, top), Offset(left + (right - left) * 0.2f, branchY), strokeWidth = 5f)
                        drawLine(wireCol, Offset(left + (right - left) * 0.8f, top), Offset(left + (right - left) * 0.8f, branchY), strokeWidth = 5f)
                        drawLine(wireCol, Offset(left + (right - left) * 0.2f, branchY), Offset(left + (right - left) * 0.8f, branchY), strokeWidth = 5f)
                        drawLine(resistorCol, Offset(left + (right - left) * 0.36f, top), Offset(left + (right - left) * 0.64f, top), strokeWidth = 14f, cap = StrokeCap.Round)
                        drawLine(resistorCol, Offset(left + (right - left) * 0.36f, branchY), Offset(left + (right - left) * 0.64f, branchY), strokeWidth = 14f, cap = StrokeCap.Round)
                    }

                    // Animated electrons moving around the outer loop
                    val loopDots = 10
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
                        drawCircle(electronCol, radius = 6f, center = pt)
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

    val axisCol = MaterialTheme.colorScheme.onSurfaceVariant
    val rayCol = TrapAmberBright
    val objCol = SuccessEmerald
    val imgCol = Color(0xFFD9383A)
    val lensCol = PhysicsAccent

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Thin Lens Ray Diagram (1/v − 1/u = 1/f)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = isConvex, onClick = { isConvex = true }, label = { Text("Convex (+f)") })
                FilterChip(selected = !isConvex, onClick = { isConvex = false }, label = { Text("Concave (−f)") })
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val pxPerCm = (size.width * 0.44f) / 60f
                    val objH = size.height * 0.22f

                    // Principal axis
                    drawLine(axisCol, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 3f)
                    // Lens vertical line + shape cue
                    drawLine(lensCol, Offset(cx, cy - size.height * 0.42f), Offset(cx, cy + size.height * 0.42f), strokeWidth = 6f, cap = StrokeCap.Round)
                    val tipOffset = if (isConvex) 14f else -10f
                    drawLine(lensCol, Offset(cx - 10f, cy - size.height * 0.42f + tipOffset), Offset(cx, cy - size.height * 0.42f), strokeWidth = 4f)
                    drawLine(lensCol, Offset(cx + 10f, cy - size.height * 0.42f + tipOffset), Offset(cx, cy - size.height * 0.42f), strokeWidth = 4f)
                    drawLine(lensCol, Offset(cx - 10f, cy + size.height * 0.42f - tipOffset), Offset(cx, cy + size.height * 0.42f), strokeWidth = 4f)
                    drawLine(lensCol, Offset(cx + 10f, cy + size.height * 0.42f - tipOffset), Offset(cx, cy + size.height * 0.42f), strokeWidth = 4f)

                    // F & 2F dots
                    listOf(-2, -1, 1, 2).forEach { mult ->
                        val fx = cx + mult * focalLen * pxPerCm
                        if (fx in 8f..(size.width - 8f)) {
                            drawCircle(lensCol, radius = if (abs(mult) == 1) 5.5f else 4f, center = Offset(fx, cy))
                        }
                    }

                    // Object arrow
                    val objX = (cx + u * pxPerCm).coerceIn(10f, cx - 10f)
                    val objTop = Offset(objX, cy - objH)
                    drawLine(objCol, Offset(objX, cy), objTop, strokeWidth = 6f, cap = StrokeCap.Round)
                    drawCircle(objCol, radius = 6f, center = objTop)

                    // Ray 1: Parallel to axis to lens
                    drawLine(rayCol, objTop, Offset(cx, objTop.y), strokeWidth = 4f)
                    // Refracted Ray 1
                    val focusX = cx + f * pxPerCm
                    val slope1 = (cy - objTop.y) / (focusX - cx).let { if (abs(it) < 1f) 1f else it }
                    val farRightY = objTop.y + slope1 * (size.width - cx)
                    drawLine(rayCol, Offset(cx, objTop.y), Offset(size.width, farRightY), strokeWidth = 4f)
                    // Dashed backward ray when virtual
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    if (!atInfinity && v < 0f) {
                        val farLeftY = objTop.y + slope1 * (0f - cx)
                        drawLine(rayCol.copy(alpha = 0.65f), Offset(cx, objTop.y), Offset(0f, farLeftY), strokeWidth = 3f, pathEffect = dashEffect)
                    }

                    // Ray 2: Through optical center
                    val slope2 = (cy - objTop.y) / (cx - objX).let { if (abs(it) < 1f) 1f else it }
                    drawLine(rayCol, objTop, Offset(size.width, cy + slope2 * (size.width - cx)), strokeWidth = 4f)

                    // Image arrow if finite and inside diagram bounds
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
                            drawCircle(imgCol, radius = 6f, center = Offset(imgX, cy - imgH))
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
    var progressT by remember { mutableFloatStateOf(0.45f) }

    val g = 10f // NEET convention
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

    val groundCol = MaterialTheme.colorScheme.onSurfaceVariant
    val pathCol = PhysicsAccent
    val ballCol = TrapAmberBright

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Projectile Motion (g = 10 m/s²)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("θ = ${angleDeg.toInt()}°", style = MaterialTheme.typography.labelLarge, color = PhysicsAccent, fontWeight = FontWeight.Bold)
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    val groundY = size.height - 16f
                    val startX = 14f
                    val maxVisualRange = 260f // scale for up to 50 m/s @ 45° (250m)
                    val maxVisualHeight = 130f
                    val scaleX = (size.width - 28f) / maxVisualRange
                    val scaleY = (groundY - 14f) / maxVisualHeight

                    drawLine(groundCol, Offset(0f, groundY), Offset(size.width, groundY), strokeWidth = 4f)

                    val traj = Path()
                    val samples = 60
                    for (i in 0..samples) {
                        val t = (i.toFloat() / samples) * timeOfFlight
                        val x = startX + ux * t * scaleX
                        val y = groundY - ((uy * t) - 0.5f * g * t * t).coerceAtLeast(0f) * scaleY
                        if (i == 0) traj.moveTo(x, y) else traj.lineTo(x, y)
                    }
                    drawPath(traj, color = pathCol, style = Stroke(width = 5f, cap = StrokeCap.Round))

                    // Current animated projectile dot
                    val currT = progressT * timeOfFlight
                    val cx = startX + ux * currT * scaleX
                    val cy = groundY - ((uy * currT) - 0.5f * g * currT * currT).coerceAtLeast(0f) * scaleY
                    drawCircle(ballCol, radius = 10f, center = Offset(cx, cy))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabMetricPill("Range (R)", String.format(Locale.US, "%.1f m", range), Modifier.weight(1f))
                LabMetricPill("Height (H)", String.format(Locale.US, "%.1f m", maxHeight), Modifier.weight(1f))
                LabMetricPill("Time (T)", String.format(Locale.US, "%.2f s", timeOfFlight), Modifier.weight(1f))
            }

            Button(
                onClick = { launchTrigger += 1 },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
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
