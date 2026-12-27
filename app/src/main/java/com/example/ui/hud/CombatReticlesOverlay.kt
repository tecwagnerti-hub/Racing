package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.model.BoltSightInfo
import com.example.combatroad.model.LockedTargetInfo
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.chamferShape
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Crisp tactical HUD targeting reticles:
 * - SHUNT (missile): pulsing crimson/amber diamond + corner lock-on brackets directly on the locked car.
 * - BOLT (plasma): sleek forward-projected plasma aiming crosshair ahead of the car.
 */
@Composable
fun CombatReticlesOverlay(
    lockedTarget: LockedTargetInfo?,
    boltSight: BoltSightInfo?,
    raceTime: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val hPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val minDim = min(wPx, hPx)

        // 1. Pulsing tactical lock-on reticle on SHUNT missile target car
        if (lockedTarget != null && lockedTarget.visible) {
            val pulse = 0.5f + 0.5f * sin(raceTime * 10.5f)
            val distFactor = (1f - (lockedTarget.distM / 170f).coerceIn(0f, 0.58f))
            val reticleDp = (64f + distFactor * 36f + pulse * 10f).dp
            val retPx = with(density) { reticleDp.toPx() }
            val cx = (lockedTarget.screenX * wPx).coerceIn(retPx * 0.55f, wPx - retPx * 0.55f)
            val cy = (lockedTarget.screenY * hPx).coerceIn(retPx * 0.55f, hPx - retPx * 0.55f)
            val primaryColor = if (lockedTarget.isRival) Color(0xFFFF2442) else Color(0xFFFF5E1A)
            val accentColor = Color(0xFFFFE066)

            Box(
                modifier = Modifier
                    .offset { IntOffset((cx - retPx * 0.5f).roundToInt(), (cy - retPx * 0.5f).roundToInt()) }
                    .size(reticleDp)
                    .testTag("shunt_lock_reticle"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val s = size.width
                    val c = Offset(s * 0.5f, s * 0.5f)
                    val bracketR = s * (0.37f + pulse * 0.045f)
                    val arm = s * 0.13f
                    val strokeMain = with(density) { 2.8.dp.toPx() }
                    val strokeGlow = with(density) { 6.dp.toPx() }

                    // Soft outer pulsing glow halo
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.18f + pulse * 0.14f),
                        radius = bracketR * 1.12f,
                        center = c,
                        style = Stroke(width = strokeGlow)
                    )

                    // Outer rotating dashed/segmented lock ring
                    val outerRingR = bracketR * (0.98f + (1f - pulse) * 0.12f)
                    rotate(degrees = raceTime * 95f, pivot = c) {
                        for (q in 0 until 4) {
                            drawArc(
                                color = primaryColor.copy(alpha = 0.55f + pulse * 0.35f),
                                startAngle = q * 90f + 16f,
                                sweepAngle = 58f,
                                useCenter = false,
                                topLeft = Offset(c.x - outerRingR, c.y - outerRingR),
                                size = Size(outerRingR * 2f, outerRingR * 2f),
                                style = Stroke(width = strokeMain * 0.65f, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Pulsing inner diamond frame
                    val dm = s * (0.20f + pulse * 0.025f)
                    val diamond = Path().apply {
                        moveTo(c.x, c.y - dm)
                        lineTo(c.x + dm, c.y)
                        lineTo(c.x, c.y + dm)
                        lineTo(c.x - dm, c.y)
                        close()
                    }
                    drawPath(
                        path = diamond,
                        color = accentColor.copy(alpha = 0.72f + pulse * 0.28f),
                        style = Stroke(width = strokeMain * 0.72f)
                    )

                    // Crisp 4-corner military lock brackets
                    val l = c.x - bracketR
                    val r = c.x + bracketR
                    val t = c.y - bracketR
                    val b = c.y + bracketR
                    val corners = listOf(
                        Offset(l, t) to Pair(Offset(l + arm, t), Offset(l, t + arm)),
                        Offset(r, t) to Pair(Offset(r - arm, t), Offset(r, t + arm)),
                        Offset(l, b) to Pair(Offset(l + arm, b), Offset(l, b - arm)),
                        Offset(r, b) to Pair(Offset(r - arm, b), Offset(r, b - arm))
                    )
                    for ((origin, legs) in corners) {
                        drawLine(primaryColor, origin, legs.first, strokeWidth = strokeMain, cap = StrokeCap.Square)
                        drawLine(primaryColor, origin, legs.second, strokeWidth = strokeMain, cap = StrokeCap.Square)
                    }

                    // Center glowing lock dot + micro ticks
                    val tickIn = s * 0.06f
                    val tickOut = s * 0.14f
                    drawLine(accentColor, Offset(c.x - tickOut, c.y), Offset(c.x - tickIn, c.y), strokeWidth = strokeMain * 0.6f)
                    drawLine(accentColor, Offset(c.x + tickIn, c.y), Offset(c.x + tickOut, c.y), strokeWidth = strokeMain * 0.6f)
                    drawLine(accentColor, Offset(c.x, c.y - tickOut), Offset(c.x, c.y - tickIn), strokeWidth = strokeMain * 0.6f)
                    drawLine(accentColor, Offset(c.x, c.y + tickIn), Offset(c.x, c.y + tickOut), strokeWidth = strokeMain * 0.6f)
                    drawCircle(color = accentColor, radius = with(density) { 2.8.dp.toPx() }, center = c)
                }

                // Compact target distance + LOCK badge below reticle
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 14.dp)
                        .background(Color(0xD80A0406), chamferShape(4f))
                        .border(1.dp, primaryColor.copy(alpha = 0.88f), chamferShape(4f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (lockedTarget.isRival) "RIVAL" else "ALVO",
                        color = accentColor,
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "${lockedTarget.distM.roundToInt()}m",
                        color = Color.White,
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. Forward plasma aiming crosshair when BOLT is selected
        if (boltSight != null && boltSight.visible) {
            val aligned = boltSight.alignedTarget
            val pulse = 0.5f + 0.5f * sin(raceTime * (if (aligned) 14f else 6f))
            val sightDp = if (aligned) (62f + pulse * 6f).dp else 56.dp
            val sightPx = with(density) { sightDp.toPx() }
            val cx = (boltSight.screenX * wPx).coerceIn(minDim * 0.08f, wPx - minDim * 0.08f)
            val cy = (boltSight.screenY * hPx).coerceIn(minDim * 0.12f, hPx - minDim * 0.18f)
            val mainColor = if (aligned) Color(0xFFE879F9) else Color(0xFFA855F7)
            val coreColor = if (aligned) Color.White else CombatColors.CyanNeon

            Box(
                modifier = Modifier
                    .offset { IntOffset((cx - sightPx * 0.5f).roundToInt(), (cy - sightPx * 0.5f).roundToInt()) }
                    .size(sightDp)
                    .testTag("bolt_aim_crosshair"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val s = size.width
                    val c = Offset(s * 0.5f, s * 0.5f)
                    val r = s * 0.34f
                    val strokeW = with(density) { (if (aligned) 2.6.dp else 2.0.dp).toPx() }

                    // Subtle plasma glow ring
                    drawCircle(
                        color = mainColor.copy(alpha = if (aligned) 0.30f + pulse * 0.20f else 0.16f),
                        radius = r * 1.05f,
                        center = c,
                        style = Stroke(width = strokeW * 2.2f)
                    )

                    // Left & right sleek curved aiming arcs
                    drawArc(
                        color = mainColor.copy(alpha = if (aligned) 0.96f else 0.78f),
                        startAngle = 140f,
                        sweepAngle = 80f,
                        useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = mainColor.copy(alpha = if (aligned) 0.96f else 0.78f),
                        startAngle = -40f,
                        sweepAngle = 80f,
                        useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    // Precision 4-way crosshair ticks
                    val gap = s * (if (aligned) 0.11f else 0.14f)
                    val outer = s * 0.44f
                    drawLine(coreColor, Offset(c.x - outer, c.y), Offset(c.x - gap, c.y), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)
                    drawLine(coreColor, Offset(c.x + gap, c.y), Offset(c.x + outer, c.y), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)
                    drawLine(coreColor, Offset(c.x, c.y - outer * 0.78f), Offset(c.x, c.y - gap), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)
                    drawLine(coreColor, Offset(c.x, c.y + gap), Offset(c.x, c.y + outer * 0.78f), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)

                    // Inner diamond when target is lined up
                    if (aligned) {
                        val dm = s * (0.12f + pulse * 0.025f)
                        val p = Path().apply {
                            moveTo(c.x, c.y - dm)
                            lineTo(c.x + dm, c.y)
                            lineTo(c.x, c.y + dm)
                            lineTo(c.x - dm, c.y)
                            close()
                        }
                        drawPath(p, color = coreColor, style = Stroke(width = strokeW * 0.7f))
                    }

                    // Glowing plasma center dot
                    drawCircle(color = mainColor.copy(alpha = 0.7f), radius = with(density) { 4.2.dp.toPx() }, center = c)
                    drawCircle(color = coreColor, radius = with(density) { 2.0.dp.toPx() }, center = c)
                }

                Text(
                    text = if (aligned) "BOLT PRONTO" else "MIRA",
                    color = coreColor.copy(alpha = if (aligned) 1f else 0.82f),
                    fontFamily = OrbitronFamily,
                    fontSize = 6.8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 11.dp)
                        .background(Color(0xBB0A0416), chamferShape(3f))
                        .border(0.8.dp, mainColor.copy(alpha = 0.75f), chamferShape(3f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}
