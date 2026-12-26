package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.model.CombatFeedEntry
import com.example.combatroad.model.HudPopupEvent
import com.example.combatroad.model.PowerUpType
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily

private val BlurIceBlue = Color(0xFF7DD3FC)
private val BlurDeepInk = Color(0xFF04070E)

private fun slantedShape(slantDp: Float = 10f): Shape = GenericShape { size, _ ->
    val slant = (slantDp * (size.height / 36f)).coerceIn(4f, size.width * 0.22f)
    moveTo(slant, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

private data class BlurTonePalette(
    val accent: Color,
    val accentBright: Color,
    val bgStart: Color,
    val bgEnd: Color,
    val border: Color,
    val titleColor: Color
)

private fun paletteForTone(tone: String): BlurTonePalette = when (tone) {
    "wreck" -> BlurTonePalette(
        accent = CombatColors.AmberGold,
        accentBright = CombatColors.AmberLight,
        bgStart = Color(0xE6261604),
        bgEnd = Color(0xCC090B12),
        border = CombatColors.AmberLight.copy(alpha = 0.72f),
        titleColor = CombatColors.AmberLight
    )
    "taken", "rose" -> BlurTonePalette(
        accent = CombatColors.RoseAlert,
        accentBright = Color(0xFFFF8599),
        bgStart = Color(0xEA2B0812),
        bgEnd = Color(0xCC0A0910),
        border = CombatColors.RoseAlert.copy(alpha = 0.78f),
        titleColor = Color.White
    )
    "shield" -> BlurTonePalette(
        accent = CombatColors.EmeraldGo,
        accentBright = Color(0xFF6EE7B7),
        bgStart = Color(0xE6052119),
        bgEnd = Color(0xCC070D14),
        border = CombatColors.EmeraldGo.copy(alpha = 0.72f),
        titleColor = Color(0xFFD1FAE5)
    )
    "ice" -> BlurTonePalette(
        accent = BlurIceBlue,
        accentBright = Color(0xFFBAE6FD),
        bgStart = Color(0xE6071F30),
        bgEnd = Color(0xCC070C14),
        border = BlurIceBlue.copy(alpha = 0.75f),
        titleColor = Color(0xFFE0F2FE)
    )
    "bonus", "amber" -> BlurTonePalette(
        accent = CombatColors.AmberGold,
        accentBright = CombatColors.AmberLight,
        bgStart = Color(0xE0211605),
        bgEnd = Color(0xC8080C14),
        border = CombatColors.AmberGold.copy(alpha = 0.65f),
        titleColor = Color.White
    )
    "boost", "emerald" -> BlurTonePalette(
        accent = CombatColors.EmeraldGo,
        accentBright = Color(0xFF6EE7B7),
        bgStart = Color(0xE0062118),
        bgEnd = Color(0xC8080C14),
        border = CombatColors.EmeraldGo.copy(alpha = 0.65f),
        titleColor = Color.White
    )
    else -> BlurTonePalette(
        accent = CombatColors.CyanNeon,
        accentBright = Color(0xFF7DD3FC),
        bgStart = Color(0xE2051929),
        bgEnd = Color(0xC8070B14),
        border = CombatColors.CyanNeon.copy(alpha = 0.70f),
        titleColor = Color.White
    )
}

private fun iconForKind(iconKind: String?, tone: String): ImageVector {
    val powerUp = iconKind?.let { runCatching { PowerUpType.valueOf(it) }.getOrNull() }
    if (powerUp != null) return powerUpVector(powerUp)
    return when (iconKind) {
        "POLICE" -> Icons.Filled.LocalPolice
        "TRAFFIC" -> Icons.Filled.DirectionsCar
        "JUMP" -> Icons.Filled.FlightTakeoff
        "RING" -> Icons.Filled.Stars
        "BOOST" -> Icons.Filled.Bolt
        "WARNING" -> Icons.Filled.Warning
        "WRECK" -> Icons.Filled.LocalFireDepartment
        "SHIELD" -> Icons.Filled.Shield
        else -> when (tone) {
            "wreck" -> Icons.Filled.LocalFireDepartment
            "taken", "rose" -> Icons.Filled.Warning
            "shield" -> Icons.Filled.Shield
            "boost", "emerald" -> Icons.Filled.Bolt
            "bonus", "amber" -> Icons.Filled.Stars
            else -> Icons.Filled.Bolt
        }
    }
}

/**
 * Iconic Blur-style slanted combat/action feedback stack.
 * Shows at most 2 crisp slanted strips directly relevant to the local player.
 */
@Composable
fun BlurFeedbackStack(
    entries: List<CombatFeedEntry>,
    modifier: Modifier = Modifier
) {
    val visibleEntries = entries.take(2)
    if (visibleEntries.isEmpty()) return

    Column(
        modifier = modifier.testTag("blur_feedback_stack"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        visibleEntries.forEachIndexed { idx, entry ->
            key(entry.id) {
                BlurAnimatedCalloutItem(
                    title = entry.text,
                    subject = entry.subtext,
                    points = entry.points,
                    tone = entry.tone,
                    iconKind = entry.iconKind,
                    isVictim = entry.isVictim,
                    isSecondary = idx > 0,
                    compact = false
                )
            }
        }
    }
}

/**
 * Compact per-viewport Blur callout for Split-Screen racing panes.
 */
@Composable
fun BlurSplitCallout(
    popup: HudPopupEvent?,
    modifier: Modifier = Modifier
) {
    if (popup == null) return
    val mappedTone = when (popup.tone) {
        "rose" -> "taken"
        "amber" -> "bonus"
        "emerald" -> "boost"
        "cyan" -> "hit"
        else -> popup.tone
    }
    Box(modifier = modifier.testTag("blur_split_callout")) {
        key(popup.id) {
            BlurAnimatedCalloutItem(
                title = popup.label,
                subject = popup.subject,
                points = popup.points,
                tone = mappedTone,
                iconKind = popup.iconKind,
                isVictim = popup.tone == "rose" || popup.tone == "taken",
                isSecondary = false,
                compact = true
            )
        }
    }
}

@Composable
private fun BlurAnimatedCalloutItem(
    title: String,
    subject: String?,
    points: Int,
    tone: String,
    iconKind: String?,
    isVictim: Boolean,
    isSecondary: Boolean,
    compact: Boolean
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val progressTarget = if (entered) 0f else 1f
    val lifeFraction by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(
            durationMillis = if (tone == "wreck") 2950 else if (compact) 2150 else 2450,
            easing = LinearEasing
        ),
        label = "blur_callout_life"
    )

    AnimatedVisibility(
        visible = entered,
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            initialOffsetX = { w -> if (isVictim) w / 2 else -w / 2 }
        ) + fadeIn(animationSpec = tween(140)) + scaleIn(
            initialScale = 0.88f,
            animationSpec = tween(180, easing = FastOutSlowInEasing)
        ),
        exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 160),
            targetOffsetX = { w -> if (isVictim) -w / 3 else w / 3 }
        ) + fadeOut(animationSpec = tween(140))
    ) {
        BlurFeedbackStrip(
            title = title,
            subject = subject,
            points = points,
            tone = tone,
            iconKind = iconKind,
            lifeFraction = lifeFraction,
            alphaScale = if (isSecondary) 0.80f else 1.0f,
            compact = compact
        )
    }
}

@Composable
private fun BlurFeedbackStrip(
    title: String,
    subject: String?,
    points: Int,
    tone: String,
    iconKind: String?,
    lifeFraction: Float,
    alphaScale: Float,
    compact: Boolean
) {
    val palette = paletteForTone(tone)
    val icon = iconForKind(iconKind, tone)
    val outerHeight: Dp = if (compact) 28.dp else if (tone == "wreck") 39.dp else 34.dp
    val slantPx = if (compact) 8f else 13f
    val shape = remember(slantPx) { slantedShape(slantPx) }
    val innerBadgeShape = remember { slantedShape(6f) }

    Box(
        modifier = Modifier
            .height(outerHeight)
            .widthIn(min = if (compact) 128.dp else 188.dp, max = if (compact) 240.dp else 360.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        palette.bgStart.copy(alpha = palette.bgStart.alpha * alphaScale),
                        palette.bgEnd.copy(alpha = palette.bgEnd.alpha * alphaScale)
                    )
                )
            )
            .drawBehind {
                // Thick slanted left accent rail (Blur signature chevron stripe)
                val s = (slantPx * (size.height / 36f)).coerceIn(4f, size.width * 0.22f)
                val railW = if (compact) 4.dp.toPx() else 5.5.dp.toPx()
                val railPath = Path().apply {
                    moveTo(s, 0f)
                    lineTo(s + railW, 0f)
                    lineTo(railW, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(railPath, color = palette.accent.copy(alpha = alphaScale))

                // Soft luminous radial wash behind icon badge
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = 0.36f * alphaScale),
                            Color.Transparent
                        ),
                        center = Offset(s + 18.dp.toPx(), size.height * 0.5f),
                        radius = size.height * 0.95f
                    ),
                    center = Offset(s + 18.dp.toPx(), size.height * 0.5f),
                    radius = size.height * 0.95f
                )

                // Top & bottom neon hairline bevels
                drawLine(
                    color = palette.border.copy(alpha = 0.65f * alphaScale),
                    start = Offset(s, 0.7f),
                    end = Offset(size.width, 0.7f),
                    strokeWidth = 1.4f
                )
                drawLine(
                    color = palette.accent.copy(alpha = 0.22f * alphaScale),
                    start = Offset(0f, size.height - 1f),
                    end = Offset(size.width - s, size.height - 1f),
                    strokeWidth = 1.2f
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(
                    start = if (compact) 11.dp else 16.dp,
                    end = if (compact) 10.dp else 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            // Glowing icon medallion inside a slanted frame
            Box(
                modifier = Modifier
                    .size(if (compact) 20.dp else 24.dp)
                    .background(palette.accent.copy(alpha = 0.22f * alphaScale), innerBadgeShape)
                    .border(1.dp, palette.accentBright.copy(alpha = 0.85f * alphaScale), innerBadgeShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = palette.accentBright.copy(alpha = alphaScale),
                    modifier = Modifier.size(if (compact) 12.dp else 15.dp)
                )
            }

            // Bold condensed italic uppercase action title (Blur signature typography)
            Text(
                text = title.uppercase(),
                color = palette.titleColor.copy(alpha = alphaScale),
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = if (compact) 12.sp else if (tone == "wreck") 16.sp else 14.sp,
                letterSpacing = 0.9.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )

            // Compact counterpart driver pill (victim or attacker name only)
            if (!subject.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .background(BlurDeepInk.copy(alpha = 0.72f * alphaScale), innerBadgeShape)
                        .border(1.dp, palette.accent.copy(alpha = 0.50f * alphaScale), innerBadgeShape)
                        .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = subject.uppercase(),
                        color = Color.White.copy(alpha = 0.95f * alphaScale),
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 10.sp else 11.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Golden +FANS score badge on the right when scoring
            if (points > 0) {
                Box(
                    modifier = Modifier
                        .background(Color(0xD91A1202), innerBadgeShape)
                        .border(1.dp, CombatColors.AmberLight.copy(alpha = 0.78f * alphaScale), innerBadgeShape)
                        .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "+$points",
                            color = CombatColors.AmberLight.copy(alpha = alphaScale),
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 9.sp else 10.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (!compact) {
                            Text(
                                text = "FÃS",
                                color = CombatColors.AmberGold.copy(alpha = 0.92f * alphaScale),
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.4.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Animated draining life hairline along bottom edge
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(2.dp)
        ) {
            val activeW = size.width * lifeFraction.coerceIn(0f, 1f)
            if (activeW > 1f) {
                drawLine(
                    color = palette.accentBright.copy(alpha = 0.85f * alphaScale),
                    start = Offset(0f, size.height * 0.5f),
                    end = Offset(activeW, size.height * 0.5f),
                    strokeWidth = size.height
                )
            }
        }
    }
}

/**
 * Pulsing Blur-style slanted threat strip for incoming Shunt / Bolt / projectile lock.
 */
@Composable
fun BlurIncomingThreatStrip(
    distanceMeters: Int,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "blur_threat_pulse")
    val glow by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blur_threat_alpha"
    )
    val shape = remember { slantedShape(11f) }
    val innerShape = remember { slantedShape(6f) }

    Box(
        modifier = modifier
            .height(30.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xEE3B0712).copy(alpha = 0.85f + 0.15f * glow),
                        Color(0xE07F1D1D).copy(alpha = 0.72f + 0.24f * glow)
                    )
                )
            )
            .border(1.4.dp, CombatColors.RoseAlert.copy(alpha = glow), shape)
            .padding(horizontal = 14.dp)
            .testTag("blur_incoming_threat"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = "Ameaça se aproximando",
                tint = CombatColors.AmberLight.copy(alpha = glow),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "DESCARGA ATRÁS",
                color = Color.White,
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = 13.sp,
                letterSpacing = 1.0.sp,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .background(BlurDeepInk.copy(alpha = 0.78f), innerShape)
                    .border(1.dp, CombatColors.AmberLight.copy(alpha = 0.75f * glow), innerShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "${distanceMeters}M",
                    color = CombatColors.AmberLight,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
