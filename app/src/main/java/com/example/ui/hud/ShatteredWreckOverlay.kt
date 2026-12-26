package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private data class GlassShardRay(
    val angleRad: Float,
    val lengthFrac: Float,
    val bendFrac: Float,
    val strokeWidth: Float
)

/**
 * Full-screen Blur-style shattered-glass crash transition showing "SE FERROU"
 * whenever the local player's car is wrecked.
 */
@Composable
fun ShatteredWreckOverlay(
    wreckTimerRatio: Float,
    attackerName: String?,
    weaponName: String?,
    modifier: Modifier = Modifier
) {
    // elapsed goes 0f (just wrecked) -> 1f (just about to respawn)
    val elapsed = (1f - wreckTimerRatio.coerceIn(0f, 1f))
    val slam = (elapsed / 0.14f).coerceIn(0f, 1f)
    val flashAlpha = (1f - (elapsed / 0.18f).coerceIn(0f, 1f)).pow(2f) * 0.72f
    val masterAlpha = when {
        elapsed > 0.78f -> (1f - (elapsed - 0.78f) / 0.22f).coerceIn(0f, 1f)
        else -> 1f
    }
    val bannerScale = 1.65f - 0.65f * (1f - (1f - slam).pow(3f))
    val shakeX = if (elapsed < 0.25f) {
        (sin(elapsed * 190f) * (1f - elapsed / 0.25f) * 18f)
    } else 0f

    val rays = remember {
        val count = 18
        List(count) { i ->
            val baseAngle = (i.toFloat() / count) * (2f * PI.toFloat())
            val jitter = (((i * 37) % 11) - 5) * 0.045f
            val len = 0.45f + ((i * 19) % 7) * 0.09f
            val bend = (((i * 29) % 9) - 4) * 0.04f
            val w = if (i % 3 == 0) 3.4f else 1.8f
            GlassShardRay(baseAngle + jitter, len, bend, w)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(masterAlpha)
            .testTag("wreck_overlay_se_ferrou")
    ) {
        // Shattered-glass fracture web + crimson vignette
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.50f
            val cy = h * 0.46f
            val maxR = kotlin.math.hypot(w, h) * 0.58f

            // Subtle dark crimson vignette so the banner pops cleanly
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x380F172A),
                        Color(0x993B0712),
                        Color(0xCC090207)
                    ),
                    center = Offset(cx, cy),
                    radius = maxR * 0.92f
                )
            )

            // Impact flash
            if (flashAlpha > 0.01f) {
                drawRect(color = Color.White.copy(alpha = flashAlpha))
            }

            val crackGrow = (0.35f + elapsed * 3.8f).coerceAtMost(1f)

            // Radial primary glass fractures
            rays.forEachIndexed { idx, ray ->
                val len = maxR * ray.lengthFrac * crackGrow
                val midX = cx + cos(ray.angleRad + ray.bendFrac) * (len * 0.48f)
                val midY = cy + sin(ray.angleRad + ray.bendFrac) * (len * 0.48f)
                val endX = cx + cos(ray.angleRad) * len
                val endY = cy + sin(ray.angleRad) * len
                val p = Path().apply {
                    moveTo(cx, cy)
                    lineTo(midX, midY)
                    lineTo(endX, endY)
                }
                // Bright glass highlight edge + subtle dark inner crack
                drawPath(
                    path = p,
                    color = Color.White.copy(alpha = 0.85f * masterAlpha),
                    style = Stroke(width = ray.strokeWidth)
                )
                drawPath(
                    path = p,
                    color = Color(0x557DD3FC),
                    style = Stroke(width = ray.strokeWidth * 2.2f)
                )

                // Connecting ring shards between adjacent rays
                if (crackGrow > 0.45f) {
                    val next = rays[(idx + 1) % rays.size]
                    val ringRadii = floatArrayOf(0.14f, 0.28f, 0.46f)
                    ringRadii.forEachIndexed { rIdx, rf ->
                        val r1 = maxR * rf * crackGrow * (0.85f + ((idx + rIdx) % 3) * 0.1f)
                        val r2 = maxR * rf * crackGrow * (0.85f + ((idx + 1 + rIdx) % 3) * 0.1f)
                        val p1 = Offset(cx + cos(ray.angleRad) * r1, cy + sin(ray.angleRad) * r1)
                        val p2 = Offset(cx + cos(next.angleRad) * r2, cy + sin(next.angleRad) * r2)
                        drawLine(
                            color = Color.White.copy(alpha = if (rIdx == 0) 0.72f else 0.42f),
                            start = p1,
                            end = p2,
                            strokeWidth = if (rIdx == 0) 2.2f else 1.2f
                        )
                    }
                }
            }
        }

        // Slanted racing banner: "SE FERROU"
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-8).dp)
                .graphicsLayer {
                    scaleX = bannerScale
                    scaleY = bannerScale
                    translationX = shakeX
                }
                .rotate(-5f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0x00DC2626),
                                Color(0xE8B91C1C),
                                Color(0xF57F1D1D),
                                Color(0xE8B91C1C),
                                Color(0x00DC2626)
                            )
                        ),
                        RoundedCornerShape(4.dp)
                    )
                    .border(
                        width = 1.5.dp,
                        color = Color.White.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(4.dp)
                    )
                    .padding(horizontal = 42.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "SE FERROU",
                    color = Color.White,
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 4.sp
                )
            }

            val subtitle = when {
                !attackerName.isNullOrBlank() && !weaponName.isNullOrBlank() ->
                    "DESTRUÍDO POR ${attackerName.uppercase()} · ${weaponName.uppercase()}"
                !attackerName.isNullOrBlank() ->
                    "DESTRUÍDO POR ${attackerName.uppercase()}"
                else -> "COLISÃO FATAL · REPOSICIONANDO"
            }
            Text(
                text = subtitle,
                color = Color(0xFFFDE68A),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
                modifier = Modifier
                    .background(Color(0xD809090B), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }
    }
}
