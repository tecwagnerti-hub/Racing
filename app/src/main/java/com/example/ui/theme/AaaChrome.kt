package com.example.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Chamfered motorsport octagon/panel shape (cuts top-left and bottom-right or all 4 corners).
 */
fun chamferShape(cutDp: Float = 10f, topLeftBottomRightOnly: Boolean = false): GenericShape =
    GenericShape { size, _ ->
        val c = cutDp.coerceAtMost(minOf(size.width, size.height) * 0.34f)
        if (topLeftBottomRightOnly) {
            moveTo(c, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height)
            lineTo(0f, size.height)
            lineTo(0f, c)
            close()
        } else {
            moveTo(c, 0f)
            lineTo(size.width - c, 0f)
            lineTo(size.width, c)
            lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height)
            lineTo(c, size.height)
            lineTo(0f, size.height - c)
            lineTo(0f, c)
            close()
        }
    }

/**
 * Aggressive slanted blade shape for AAA racing menu buttons and HUD strips.
 */
fun bladeShape(slantFraction: Float = 0.16f): GenericShape = GenericShape { size, _ ->
    val s = (size.height * slantFraction).coerceAtMost(size.width * 0.18f)
    moveTo(s, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - s, size.height)
    lineTo(0f, size.height)
    close()
}

/**
 * Clean GRID 2 motorsport panel shapes (razor-sharp subtle micro-chamfer).
 */
val AaaCardShape = chamferShape(cutDp = 3f, topLeftBottomRightOnly = false)
val AaaCompactShape = chamferShape(cutDp = 2f, topLeftBottomRightOnly = false)
val AaaFullChamferShape = chamferShape(cutDp = 4f, topLeftBottomRightOnly = false)
val AaaBladeShape = bladeShape(slantFraction = 0.08f)

/**
 * Flat matte slate translucent panel in GRID 2 motorsport style:
 * clean hairline borders, subtle vertical accent edge, zero noisy neon glow.
 */
fun Modifier.aaaCarbonGlassPanel(
    accent: Color = CombatColors.AmberGold,
    shape: GenericShape = AaaCardShape,
    baseAlpha: Float = 0.86f,
    borderWidth: Dp = 1.dp,
    carbonAlpha: Float = 0.014f,
    showCornerTicks: Boolean = false,
    showTopAccentBar: Boolean = false
): Modifier = this
    .clip(shape)
    .background(
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF0A0F18).copy(alpha = (baseAlpha + 0.06f).coerceAtMost(0.95f)),
                Color(0xFF070B12).copy(alpha = baseAlpha)
            )
        )
    )
    .drawWithContent {
        if (carbonAlpha > 0.005f) {
            val step = 18f
            val lineColor = Color.White.copy(alpha = carbonAlpha.coerceAtMost(0.02f))
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = lineColor,
                    start = Offset(x, size.height),
                    end = Offset(x + size.height, 0f),
                    strokeWidth = 0.8f
                )
                x += step
            }
        }
        drawContent()
        if (showTopAccentBar) {
            drawRect(
                color = accent.copy(alpha = 0.90f),
                topLeft = Offset.Zero,
                size = Size(size.width, 2.5f)
            )
        }
        if (showCornerTicks) {
            // Subtle crisp left accent rail instead of bulky sci-fi corner brackets
            drawRect(
                color = accent.copy(alpha = 0.85f),
                topLeft = Offset.Zero,
                size = Size(3f, size.height)
            )
        }
    }
    .border(
        width = borderWidth.coerceAtMost(1.dp),
        color = Color.White.copy(alpha = 0.14f),
        shape = shape
    )

/**
 * Adds a soft ambient outer neon glow behind a panel or active button.
 */
fun Modifier.aaaGlowHalo(
    color: Color,
    alpha: Float = 0.28f,
    radiusFactor: Float = 0.75f
): Modifier = this.drawBehind {
    if (alpha <= 0.01f) return@drawBehind
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = maxOf(size.width, size.height) * radiusFactor
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
            center = Offset(cx, cy),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )
}

/**
 * Crisp flat primary CTA button in GRID 2 motorsport style (zero neon halo or plastic sheen).
 */
@Composable
fun AaaPrimaryButton(
    text: String,
    icon: ImageVector? = null,
    accent: Color = CombatColors.AmberGold,
    contentColor: Color = Color(0xFF070B11),
    enabled: Boolean = true,
    tag: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 900f),
        label = "aaa_btn_scale"
    )
    val shape = remember { chamferShape(cutDp = 2f, topLeftBottomRightOnly = false) }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                if (enabled) accent else Color(0xFF1F2735)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                enabled = enabled,
                onClick = onClick
            )
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = text,
                    tint = if (enabled) contentColor else CombatColors.SlateMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = text,
                color = if (enabled) contentColor else CombatColors.SlateMuted,
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 1.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Semi-transparent machined aluminum automotive racing pedal (for Brake, Drift/Clutch, and Throttle).
 * Animates perspective depression, hydraulic edge glow, and embossed grip grooves when pressed!
 */
@Composable
fun AaaRacingPedal(
    label: String,
    accent: Color,
    pressed: Boolean,
    semiTransparent: Boolean = false,
    tiltDeg: Float = 0f,
    modifier: Modifier = Modifier
) {
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 920f),
        label = "pedal_press"
    )
    val baseAlpha = when {
        semiTransparent && pressed -> 0.78f
        semiTransparent -> 0.42f
        pressed -> 0.94f
        else -> 0.76f
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = tiltDeg
                rotationX = pressAnim * 18f
                val s = 1f - pressAnim * 0.075f
                scaleX = s
                scaleY = s
                translationY = pressAnim * 7f
                cameraDistance = 12f * density
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = 4f
            val pedalW = w - pad * 2f
            val pedalH = h - pad * 2f
            val cr = minOf(pedalW, pedalH) * 0.16f

            // Ambient hydraulic glow behind pressed pedal
            if (pressAnim > 0.02f) {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.46f * pressAnim),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.55f),
                        radius = maxOf(w, h) * 0.76f
                    ),
                    topLeft = Offset(-w * 0.2f, -h * 0.15f),
                    size = Size(w * 1.4f, h * 1.3f),
                    cornerRadius = CornerRadius(cr * 1.5f, cr * 1.5f)
                )
            }

            // Pedal steel arm stalk at top-center
            val armW = pedalW * 0.28f
            val armH = pedalH * 0.18f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0xFF0F172A).copy(alpha = baseAlpha * 0.85f),
                        Color(0xFF475569).copy(alpha = baseAlpha * 0.95f)
                    )
                ),
                topLeft = Offset((w - armW) * 0.5f, 0f),
                size = Size(armW, armH + 6f),
                cornerRadius = CornerRadius(4f, 4f)
            )

            // Machined pedal plate body
            val plateTop = pad + armH * 0.35f
            val plateH = pedalH - armH * 0.35f
            val plateShape = Path().apply {
                val topInset = pedalW * 0.07f
                moveTo(pad + topInset + cr * 0.4f, plateTop)
                lineTo(w - pad - topInset - cr * 0.4f, plateTop)
                lineTo(w - pad, plateTop + plateH - cr * 0.6f)
                lineTo(w - pad - cr * 0.5f, plateTop + plateH)
                lineTo(pad + cr * 0.5f, plateTop + plateH)
                lineTo(pad, plateTop + plateH - cr * 0.6f)
                close()
            }

            drawPath(
                path = plateShape,
                brush = Brush.verticalGradient(
                    colors = if (pressed) {
                        listOf(
                            Color(0xFF1F2937).copy(alpha = baseAlpha),
                            accent.copy(alpha = baseAlpha * 0.55f),
                            Color(0xFF0B1120).copy(alpha = baseAlpha)
                        )
                    } else {
                        listOf(
                            Color(0xFF334155).copy(alpha = baseAlpha),
                            Color(0xFF111827).copy(alpha = baseAlpha),
                            Color(0xFF06090F).copy(alpha = baseAlpha)
                        )
                    },
                    startY = plateTop,
                    endY = plateTop + plateH
                )
            )

            // Beveled border rim
            drawPath(
                path = plateShape,
                color = if (pressed) accent.copy(alpha = 0.96f) else Color.White.copy(alpha = if (semiTransparent) 0.42f else 0.34f),
                style = Stroke(width = if (pressed) 3.4f else 2.2f)
            )

            // Brushed aluminum horizontal/angled grip slots
            val slotCount = 4
            val slotAreaTop = plateTop + plateH * 0.22f
            val slotAreaH = plateH * 0.44f
            val slotGap = slotAreaH / slotCount
            for (i in 0 until slotCount) {
                val sy = slotAreaTop + i * slotGap + slotGap * 0.35f
                val insetFactor = (1f - i.toFloat() / slotCount) * 0.04f
                val sx0 = pad + pedalW * (0.20f + insetFactor)
                val sx1 = w - pad - pedalW * (0.20f + insetFactor)
                drawLine(
                    color = Color.Black.copy(alpha = 0.62f * baseAlpha),
                    start = Offset(sx0, sy),
                    end = Offset(sx1, sy),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = (if (pressed) accent else Color.White).copy(alpha = if (pressed) 0.85f else 0.24f),
                    start = Offset(sx0 + 2f, sy - 2f),
                    end = Offset(sx1 - 2f, sy - 2f),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
            }

            // Corner hex bolts
            val boltR = 3.2f
            val boltColor = Color(0xFFCBD5E1).copy(alpha = 0.72f * baseAlpha)
            drawCircle(boltColor, boltR, Offset(pad + pedalW * 0.22f, plateTop + 12f))
            drawCircle(boltColor, boltR, Offset(w - pad - pedalW * 0.22f, plateTop + 12f))
            drawCircle(boltColor, boltR, Offset(pad + pedalW * 0.16f, plateTop + plateH - 12f))
            drawCircle(boltColor, boltR, Offset(w - pad - pedalW * 0.16f, plateTop + plateH - 12f))

            // Specular diagonal glass highlight across pedal
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f * baseAlpha), Color.Transparent)
                ),
                start = Offset(pad + pedalW * 0.14f, plateTop + 6f),
                end = Offset(w - pad - pedalW * 0.25f, plateTop + plateH * 0.55f),
                strokeWidth = pedalW * 0.14f,
                cap = StrokeCap.Round
            )
        }

        // Embossed pedal label near bottom
        Text(
            text = label,
            color = if (pressed) Color.White else accent.copy(alpha = if (semiTransparent) 0.88f else 0.96f),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .background(
                    if (pressed) accent.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.55f),
                    chamferShape(4f)
                )
                .padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
