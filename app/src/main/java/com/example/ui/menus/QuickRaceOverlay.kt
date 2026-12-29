package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.VehiclePhysics
import com.example.combatroad.model.QuickRacePreview
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.example.ui.theme.chamferShape
import kotlin.math.roundToInt

/**
 * Need for Speed-style Quick Race Randomizer screen.
 * Keeps the 3D showroom garage live behind sleek discreet cards showing the randomized
 * car, track, and game mode, letting the player re-roll or press START when ready.
 */
@Composable
fun QuickRaceOverlay(
    preview: QuickRacePreview,
    onOrbitShowcase: (dx: Float, dy: Float) -> Unit,
    onReroll: () -> Unit,
    onStartRace: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val metrics = remember(preview.car.id, preview.car.stats, preview.car.bodyStyle, preview.car.engineTorqueMult) {
        VehiclePhysics.computeVehicleMetrics(preview.car.stats, preview.car.bodyStyle, preview.car.engineTorqueMult)
    }
    val topSpeedKmh = remember(metrics.maxSpeedUnits) {
        (metrics.maxSpeedUnits * VehiclePhysics.DISPLAY_SPEED_UNITS_TO_KMH).roundToInt()
    }
    val weatherLabel = remember(preview.weather) {
        Catalog.WEATHER_META[preview.weather]?.shortLabel ?: preview.weather.name
    }
    val classTag = if (preview.car.category.name == "BRAZUKA") "BR · D" else "CLASSE ${preview.car.category.id}"
    val lapsLabel = if (preview.track.isPointToPoint) "PONTO A PONTO" else "${preview.laps} VOLTAS"

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("quick_race_overlay")
    ) {
        val isCompact = maxWidth < 680.dp || maxHeight > maxWidth

        // Free touch drag to orbit the 3D showcase car
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onOrbitShowcase(dragAmount.x, dragAmount.y)
                    }
                }
        )

        // Subtle bottom atmospheric gradient so the car stays brightly framed above
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(if (isCompact) 0.56f else 0.44f)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0x9905080F),
                            Color(0xE605080F)
                        )
                    )
                )
        )

        // Top-left header bar with back button
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 18.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0x700B111D), RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(12.dp))
                    .testTag("quick_race_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar ao menu principal",
                    tint = Color.White
                )
            }
            Column {
                Text(
                    text = "SORTEIO RÁPIDO",
                    color = CombatColors.AmberGold,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "CORRIDA RÁPIDA",
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    letterSpacing = 2.sp
                )
            }
        }

        // Bottom Need for Speed-style cards + actions
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .widthIn(max = 980.dp)
                .fillMaxWidth()
                .padding(horizontal = if (isCompact) 14.dp else 26.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedContent(
                targetState = preview,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "quick_race_roll_anim"
            ) { state ->
                if (isCompact) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickRollSlotCard(
                            label = "CARRO",
                            title = state.car.name,
                            subtitle = "$classTag · $topSpeedKmh KM/H",
                            icon = Icons.Filled.DirectionsCar,
                            accent = Color(state.car.category.accentHex),
                            swatchHex = state.car.primaryHex,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickRollSlotCard(
                                label = "PISTA",
                                title = state.track.name,
                                subtitle = "$lapsLabel · $weatherLabel",
                                icon = Icons.Filled.Map,
                                accent = CombatColors.CyanNeon,
                                modifier = Modifier.weight(1f)
                            )
                            QuickRollSlotCard(
                                label = "MODO",
                                title = state.modeTitle,
                                subtitle = state.difficulty.name,
                                icon = Icons.Filled.Bolt,
                                accent = CombatColors.AmberGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickRollSlotCard(
                            label = "CARRO SORTEADO",
                            title = state.car.name,
                            subtitle = "$classTag · $topSpeedKmh KM/H",
                            icon = Icons.Filled.DirectionsCar,
                            accent = Color(state.car.category.accentHex),
                            swatchHex = state.car.primaryHex,
                            modifier = Modifier.weight(1.15f)
                        )
                        QuickRollSlotCard(
                            label = "PISTA & CLIMA",
                            title = state.track.name,
                            subtitle = "${state.track.location} · $lapsLabel · $weatherLabel",
                            icon = Icons.Filled.Map,
                            accent = CombatColors.CyanNeon,
                            modifier = Modifier.weight(1.15f)
                        )
                        QuickRollSlotCard(
                            label = "MODO DE JOGO",
                            title = state.modeTitle,
                            subtitle = "${state.modeSubtitle} · ${state.difficulty.name}",
                            icon = Icons.Filled.Bolt,
                            accent = CombatColors.AmberGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Action row: Re-roll & Start Race
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(chamferShape(10f))
                        .background(Color(0x99111927))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), chamferShape(10f))
                        .clickable(onClick = onReroll)
                        .padding(horizontal = 18.dp)
                        .testTag("quick_race_reroll_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Sortear novamente",
                        tint = CombatColors.CyanNeon,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "SORTEAR NOVO",
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 1.3.sp,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onStartRace,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CombatColors.AmberGold,
                        contentColor = Color(0xFF070A11)
                    ),
                    shape = chamferShape(10f),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("quick_race_start_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "COMEÇAR CORRIDA",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        letterSpacing = 1.5.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickRollSlotCard(
    label: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    swatchHex: Int? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color(0xA60B111C), chamferShape(10f))
            .border(1.dp, accent.copy(alpha = 0.45f), chamferShape(10f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = accent,
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                letterSpacing = 1.2.sp,
                maxLines = 1
            )
            if (swatchHex != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(Color(swatchHex), CircleShape)
                        .border(0.75.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                )
            }
        }
        Text(
            text = title,
            color = Color.White,
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = Color(0xFFCBD5E1),
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
