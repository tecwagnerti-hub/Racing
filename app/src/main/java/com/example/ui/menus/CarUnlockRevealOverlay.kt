package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.CareerEconomy
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarSpec
import com.example.ui.theme.CombatColors

@Composable
fun CarUnlockRevealOverlay(
    cars: List<CarSpec>,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (cars.isEmpty()) return

    var currentIndex by remember(cars) { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, cars.lastIndex)
    val isLast = safeIndex >= cars.lastIndex
    val activeCar = cars[safeIndex]
    val (_, rarityInt) = remember(activeCar.id) { CareerEconomy.getCarRarityLabel(activeCar) }
    val rarityColor = Color(rarityInt)

    BackHandler(onBack = onComplete)

    val shimmerTransition = rememberInfiniteTransition(label = "card_shimmer")
    val shimmerOffset by shimmerTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_sweep"
    )
    val glowPulse by shimmerTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        rarityColor.copy(alpha = 0.24f * glowPulse),
                        Color(0xF5040814),
                        Color(0xFA02050B)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("car_unlock_reveal_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top eyebrow bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .background(rarityColor.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                        .border(1.dp, rarityColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = rarityColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (cars.size > 1) {
                            "NOVA FIGURINHA · ${safeIndex + 1} DE ${cars.size}"
                        } else {
                            "NOVA FIGURINHA REVELADA"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (cars.size > 1 && !isLast) {
                    TextButton(
                        onClick = onComplete,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reveal_skip_all_button")
                    ) {
                        Text(
                            text = "PULAR TODAS",
                            color = CombatColors.SlateText,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Center animated collectible card ("figurinha")
            AnimatedContent(
                targetState = safeIndex,
                transitionSpec = {
                    (slideInHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f)
                    ) { it / 2 } +
                        scaleIn(
                            initialScale = 0.84f,
                            animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.68f)
                        ) +
                        fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 2 } +
                            scaleOut(targetScale = 0.88f, animationSpec = tween(220)) +
                            fadeOut(tween(180)))
                },
                label = "collectible_car_card_transition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) { idx ->
                val car = cars[idx]
                CollectibleCarStickerCard(
                    car = car,
                    shimmerOffset = shimmerOffset,
                    glowPulse = glowPulse
                )
            }

            // Bottom progress dots & CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    cars.forEachIndexed { idx, _ ->
                        val active = idx == safeIndex
                        val done = idx < safeIndex
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        active -> rarityColor
                                        done -> Color.White.copy(alpha = 0.7f)
                                        else -> Color.White.copy(alpha = 0.22f)
                                    }
                                )
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isLast) onComplete() else currentIndex = safeIndex + 1
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLast) CombatColors.AmberGold else rarityColor,
                        contentColor = CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reveal_next_card_button")
                ) {
                    Text(
                        text = if (isLast) "VER RESULTADOS" else "PRÓXIMA FIGURINHA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectibleCarStickerCard(
    car: CarSpec,
    shimmerOffset: Float,
    glowPulse: Float
) {
    val cost = remember(car.id) { CareerEconomy.getUnlockCost(car.id) }
    val (rarityLabel, rarityInt) = remember(car.id) { CareerEconomy.getCarRarityLabel(car) }
    val rarityColor = Color(rarityInt)
    val carPrimary = Color(car.primaryHex)
    val carSecondary = Color(car.secondaryHex)
    val carAccent = Color(car.accentHex)
    val palettes = remember(car.id) { Catalog.getCarColorPalettes(car) }
    val codename = car.codename.ifBlank { car.tagline }

    var entered by remember(car.id) { mutableStateOf(false) }
    LaunchedEffect(car.id) { entered = true }
    val barProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "sticker_stat_fill"
    )
    val emblemScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "sticker_emblem_pop"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 264.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0E1729),
                            Color(0xFF0A1120),
                            Color(0xFF141E33)
                        )
                    )
                )
                .border(
                    width = 2.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            rarityColor.copy(alpha = 0.95f),
                            Color.White.copy(alpha = 0.75f * glowPulse),
                            carAccent.copy(alpha = 0.85f),
                            rarityColor.copy(alpha = 0.95f)
                        )
                    ),
                    shape = RoundedCornerShape(22.dp)
                )
                .drawWithContent {
                    drawContent()
                    // Diagonal holographic foil sheen sweeping across the collectible card
                    val startX = size.width * shimmerOffset
                    val band = size.width * 0.28f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.14f),
                                rarityColor.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            start = Offset(startX - band, 0f),
                            end = Offset(startX + band, size.height)
                        )
                    )
                }
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left collectible artwork frame
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                carPrimary.copy(alpha = 0.42f),
                                Color(0xFF070C18),
                                carSecondary.copy(alpha = 0.55f)
                            )
                        )
                    )
                    .border(1.5.dp, rarityColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${cost.queuePosition.toString().padStart(2, '0')}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                    Text(
                        text = rarityLabel,
                        color = CombatColors.DeepSpace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .background(rarityColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                // Glowing circle + stylized car emblem
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(104.dp)
                        .graphicsLayer {
                            scaleX = emblemScale
                            scaleY = emblemScale
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    carPrimary.copy(alpha = 0.92f),
                                    carAccent.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsCar,
                        contentDescription = car.name,
                        tint = Color.White,
                        modifier = Modifier.size(64.dp)
                    )
                }

                // Miniature color swatch strip
                if (palettes.isNotEmpty()) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        palettes.take(5).forEach { pal ->
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(pal.primaryHex))
                                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                            )
                        }
                    }
                }
            }

            // Right collectible card specs & purchase notice
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = car.name,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "\"$codename\" · ${car.categoryLabel}",
                        color = CombatColors.AmberGold,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    StickerStatBar("VELOCIDADE", car.stats.speed, CombatColors.CyanNeon, barProgress)
                    StickerStatBar("ACELERAÇÃO", car.stats.acceleration, CombatColors.AmberGold, barProgress)
                    StickerStatBar("ADERÊNCIA", car.stats.handling, CombatColors.EmeraldGo, barProgress)
                    StickerStatBar("BLINDAGEM", car.stats.armor, Color(0xFFF472B6), barProgress)
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingCart,
                            contentDescription = null,
                            tint = CombatColors.AmberLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "COMPRE COM PONTOS OU CASH NA GARAGEM PARA CORRER",
                            color = CombatColors.AmberLight,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .background(CombatColors.CyanNeon.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = CombatColors.CyanNeon, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${cost.pointsCost} PTS",
                                color = CombatColors.CyanNeon,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .background(Color(0xFFFACC15).copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0xFFFACC15).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Diamond, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${cost.cashCost} CASH",
                                color = Color(0xFFFACC15),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerStatBar(
    label: String,
    value: Int,
    color: Color,
    progress: Float
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = CombatColors.SlateText,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$value",
                color = Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(((value / 100f) * progress).coerceIn(0.02f, 1f))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(color.copy(alpha = 0.72f), color)
                        )
                    )
            )
        }
    }
}
