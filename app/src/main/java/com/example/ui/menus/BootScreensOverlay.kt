package com.example.ui.menus

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

const val APP_VERSION_LABEL = "BETA 0.4.0"

@Composable
fun LoadingScreenOverlay(
    onLoadingFinished: () -> Unit,
    externalProgress: Float? = null,
    modifier: Modifier = Modifier
) {
    var internalProgress by remember { mutableFloatStateOf(0f) }

    if (externalProgress == null) {
        LaunchedEffect(Unit) {
            val totalDurationMs = 1750L
            val tickMs = 16L
            var elapsed = 0L
            while (elapsed < totalDurationMs) {
                delay(tickMs)
                elapsed = (elapsed + tickMs).coerceAtMost(totalDurationMs)
                val t = elapsed.toFloat() / totalDurationMs.toFloat()
                // Fast lightweight boot loading for basic menu setup only
                val eased = when {
                    t < 0.3f -> t * 1.1f
                    t < 0.7f -> 0.33f + (t - 0.3f) * 0.9f
                    else -> 0.69f + (t - 0.7f) * 1.033f
                }.coerceIn(0f, 1f)
                internalProgress = eased
            }
            internalProgress = 1f
            delay(200L)
            onLoadingFinished()
        }
    }

    val progress = (externalProgress ?: internalProgress).coerceIn(0f, 1f)

    val infiniteTransition = rememberInfiniteTransition(label = "emblem_cycle")
    // 0f = assembled, 1f = disassembled outward
    val rawDisassemble by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emblem_disassemble"
    )
    val spinDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "emblem_spin"
    )

    // Lock the symbol tightly together as loading reaches 100%
    val lockFactor = ((1f - progress) / 0.14f).coerceIn(0f, 1f)
    val explode = rawDisassemble * lockFactor
    val pct = (progress * 100f).roundToInt().coerceIn(0, 100)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF10151E),
                        Color(0xFF06080D),
                        Color(0xFF030407)
                    )
                )
            )
            .testTag("loading_screen_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Procedural disassembling / reassembling racing emblem (no bar, no generated image)
            Canvas(
                modifier = Modifier
                    .size(132.dp)
                    .testTag("loading_symbol_canvas")
            ) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val baseR = size.minDimension * 0.31f
                val amber = CombatColors.AmberGold
                val cyan = CombatColors.CyanNeon
                val crispWhite = Color(0xFFF1F5F9)

                // Outer segmented brake-caliper arcs
                val arcCount = 4
                val arcSweep = 56f
                val outerR = baseR * (1.28f + explode * 0.42f)
                for (i in 0 until arcCount) {
                    val startAngle = i * 90f + 17f + spinDeg * (if (i % 2 == 0) 0.5f else -0.35f) +
                        explode * (if (i % 2 == 0) 28f else -28f)
                    val color = if (i % 2 == 0) amber else crispWhite.copy(alpha = 0.72f)
                    drawArc(
                        color = color.copy(alpha = (0.95f - explode * 0.35f).coerceIn(0.3f, 1f)),
                        startAngle = startAngle,
                        sweepAngle = arcSweep - explode * 10f,
                        useCenter = false,
                        topLeft = Offset(center.x - outerR, center.y - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }

                // 6 detachable turbine spokes flying outward & rotating slightly
                val spokeCount = 6
                for (i in 0 until spokeCount) {
                    val baseAngleDeg = i * (360f / spokeCount) + spinDeg * 0.25f
                    val angleRad = baseAngleDeg * (PI / 180.0)
                    val radialShift = explode * baseR * 0.55f
                    val spokeCenter = Offset(
                        center.x + (cos(angleRad) * (baseR * 0.62f + radialShift)).toFloat(),
                        center.y + (sin(angleRad) * (baseR * 0.62f + radialShift)).toFloat()
                    )
                    val spokeLen = baseR * 0.62f
                    val spokeHalfW = 4.2.dp.toPx()
                    rotate(
                        degrees = baseAngleDeg + explode * (if (i % 2 == 0) 42f else -42f),
                        pivot = spokeCenter
                    ) {
                        val blade = Path().apply {
                            moveTo(spokeCenter.x - spokeLen * 0.45f, spokeCenter.y - spokeHalfW)
                            lineTo(spokeCenter.x + spokeLen * 0.5f, spokeCenter.y - spokeHalfW * 0.45f)
                            lineTo(spokeCenter.x + spokeLen * 0.42f, spokeCenter.y + spokeHalfW)
                            lineTo(spokeCenter.x - spokeLen * 0.5f, spokeCenter.y + spokeHalfW * 0.45f)
                            close()
                        }
                        drawPath(
                            path = blade,
                            color = crispWhite.copy(alpha = (0.92f - explode * 0.30f).coerceIn(0.35f, 1f))
                        )
                    }
                }

                // Inner precision ring
                val innerR = baseR * (0.46f - explode * 0.08f)
                drawCircle(
                    color = cyan.copy(alpha = 0.78f),
                    radius = innerR,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Center-lock hex nut spinning opposite direction
                val hexR = baseR * (0.28f + explode * 0.07f)
                val hexPath = Path()
                for (i in 0 until 6) {
                    val a = ((i * 60f) - spinDeg * 0.75f) * (PI / 180.0)
                    val pt = Offset(
                        center.x + (cos(a) * hexR).toFloat(),
                        center.y + (sin(a) * hexR).toFloat()
                    )
                    if (i == 0) hexPath.moveTo(pt.x, pt.y) else hexPath.lineTo(pt.x, pt.y)
                }
                hexPath.close()
                drawPath(path = hexPath, color = amber)
            }

            // Discreet modern racing percentage (no progress bar)
            Text(
                text = "$pct%",
                color = Color(0xFFE2E8F0).copy(alpha = 0.88f),
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 3.sp,
                modifier = Modifier.testTag("loading_percentage_text")
            )
        }

        // Discreet version stamp
        Text(
            text = APP_VERSION_LABEL,
            color = CombatColors.SlateMuted.copy(alpha = 0.55f),
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.6.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 14.dp)
        )
    }
}

@Composable
fun TapToStartOverlay(
    onTapToStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "tap_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0x5504060A),
                        Color.Transparent,
                        Color(0xAA04060A)
                    )
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTapToStart
            )
            .testTag("tap_to_start_overlay")
    ) {
        // Minimalist title at top-center leaving the live 3D Skyline open in the middle
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "COMBAT ROAD",
                color = Color.White,
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 40.sp,
                letterSpacing = 6.sp
            )
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, CombatColors.AmberGold, Color.Transparent)
                        )
                    )
            )
        }

        // Discreet pulsing prompt at bottom-center
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TOQUE PARA COMEÇAR",
                color = Color.White.copy(alpha = pulseAlpha),
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = 3.2.sp,
                modifier = Modifier.testTag("tap_to_start_label")
            )
        }

        Text(
            text = APP_VERSION_LABEL,
            color = CombatColors.SlateMuted.copy(alpha = 0.65f),
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.6.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 14.dp)
        )
    }
}
