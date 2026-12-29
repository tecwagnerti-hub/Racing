package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.EngineArchitecture
import com.example.combatroad.game.EngineSoundProfiles
import com.example.combatroad.game.VehiclePhysics
import com.example.combatroad.model.CarSpec
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import java.util.Locale
import kotlin.math.roundToInt

private enum class TitleMenuLayer { ROOT, CAREER, MULTIPLAYER }

@Composable
fun TitleMenuOverlay(
    selectedCar: CarSpec,
    cashBalance: Int,
    cheatNotice: String?,
    focusedIndex: Int = 0,
    isCarRevealed: Boolean = true,
    onFocusedIndexChange: (Int) -> Unit = {},
    onOrbitShowcase: (dx: Float, dy: Float) -> Unit,
    onQuickRace: () -> Unit,
    onOpenCareer: () -> Unit,
    onOpenStreetRace: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenLan: () -> Unit = {},
    onOpenOnline: () -> Unit = onOpenLan,
    onOpenStore: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenCloud: () -> Unit = {},
    isCloudSignedIn: Boolean = false,
    onDismissCheat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeLayer by remember { mutableStateOf(TitleMenuLayer.ROOT) }

    // Pressing Back returns to the root menu layer first before letting Activity trigger Exit confirmation
    BackHandler(enabled = activeLayer != TitleMenuLayer.ROOT) {
        activeLayer = TitleMenuLayer.ROOT
    }

    val handlingStyle = remember(selectedCar.bodyStyle) {
        VehiclePhysics.getHandlingStyle(selectedCar.bodyStyle)
    }
    val metrics = remember(selectedCar.id, selectedCar.stats, selectedCar.bodyStyle, selectedCar.engineTorqueMult) {
        VehiclePhysics.computeVehicleMetrics(selectedCar.stats, selectedCar.bodyStyle, selectedCar.engineTorqueMult)
    }
    val engineArch = remember(selectedCar.id) { EngineSoundProfiles.forCar(selectedCar).arch }
    val gearCount = remember(selectedCar.id) { VehiclePhysics.getCarGearCount(selectedCar) }
    val topSpeedKmh = remember(metrics.maxSpeedUnits) {
        (metrics.maxSpeedUnits * VehiclePhysics.DISPLAY_SPEED_UNITS_TO_KMH).roundToInt()
    }
    val zeroToHundredLabel = remember(metrics.zeroToHundredSec) {
        String.format(Locale.US, "%.1fs", metrics.zeroToHundredSec)
    }
    val engineLabel = remember(engineArch) { engineArchitectureShortLabel(engineArch) }
    val gearLabel = if (engineArch == EngineArchitecture.EV_HYPERCAR) "DIR." else "${gearCount}M"
    val codename = selectedCar.codename.ifBlank { selectedCar.tagline }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("title_menu_overlay")
    ) {
        val isCompactWindow = maxWidth < 600.dp || maxHeight > maxWidth

        // Free drag area to orbit the 3D showroom garage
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

        // Subtle left atmospheric scrim — lighter and cleaner so the garage shines through
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(min = 210.dp, max = 300.dp)
                .fillMaxWidth(0.32f)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0x9E05070C),
                            Color(0x4405070C),
                            Color.Transparent
                        )
                    )
                )
        )

        // Soft bottom vignette purely for the centered car name legibility
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(120.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x8805070C))
                    )
                )
        )

        // Top-left minimal wordmark
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = if (isCompactWindow) 18.dp else 26.dp, top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "COMBAT ROAD",
                color = Color.White.copy(alpha = 0.94f),
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (isCompactWindow) 22.sp else 26.sp,
                letterSpacing = 3.5.sp,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(2.dp)
                        .background(CombatColors.AmberGold.copy(alpha = 0.9f))
                )
                Text(
                    text = APP_VERSION_LABEL,
                    color = Color.White.copy(alpha = 0.45f),
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 7.5.sp,
                    letterSpacing = 1.6.sp
                )
            }
        }

        // Top-right discreet utility controls: semi-transparent Gear + Google Icon with bust avatar (NO Exit button!)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 14.dp, end = if (isCompactWindow) 14.dp else 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Semi-transparent flat Options gear button
            IconButton(
                onClick = onOpenOptions,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0x66090D16), RoundedCornerShape(2.dp))
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                    .testTag("title_options_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Opções",
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Google "G" + small head-and-shoulders bust avatar button
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0x66090D16))
                    .border(
                        width = 0.75.dp,
                        color = if (isCloudSignedIn) CombatColors.EmeraldGo.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(2.dp)
                    )
                    .clickable(onClick = onOpenCloud)
                    .padding(horizontal = 10.dp)
                    .testTag("title_cloud_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoogleGIcon(modifier = Modifier.size(17.dp))
                BustAvatarBadge(
                    signedIn = isCloudSignedIn,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Left sleek layered racing menu (tapping a group transitions to a dedicated sub-menu layer)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = if (isCompactWindow) 16.dp else 26.dp,
                    top = 64.dp,
                    bottom = 86.dp
                )
                .widthIn(min = 224.dp, max = 264.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedContent(
                targetState = activeLayer,
                transitionSpec = {
                    val forward = targetState != TitleMenuLayer.ROOT
                    val dir = if (forward) 1 else -1
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { dir * it / 3 })
                        .togetherWith(
                            fadeOut(tween(160)) +
                                slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -dir * it / 4 }
                        )
                },
                label = "title_menu_layer"
            ) { layer ->
                when (layer) {
                    TitleMenuLayer.ROOT -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            DiscreetMenuButton(
                                label = "CORRIDA RÁPIDA",
                                icon = Icons.Filled.Bolt,
                                accent = CombatColors.AmberGold,
                                tag = "title_quick_race_button",
                                isSelected = focusedIndex == 0,
                                onClick = {
                                    onFocusedIndexChange(0)
                                    onQuickRace()
                                }
                            )
                            DiscreetMenuButton(
                                label = "MODO CARREIRA",
                                icon = Icons.Filled.EmojiEvents,
                                accent = CombatColors.CyanNeon,
                                tag = "title_career_button",
                                isSelected = focusedIndex == 1,
                                onClick = {
                                    onFocusedIndexChange(1)
                                    activeLayer = TitleMenuLayer.CAREER
                                }
                            )
                            DiscreetMenuButton(
                                label = "MULTIPLAYER",
                                icon = Icons.Filled.Groups,
                                accent = CombatColors.IndigoSplit,
                                tag = "title_multiplayer_group_button",
                                isSelected = focusedIndex == 2,
                                onClick = {
                                    onFocusedIndexChange(2)
                                    activeLayer = TitleMenuLayer.MULTIPLAYER
                                }
                            )
                        }
                    }

                    TitleMenuLayer.CAREER -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            SubMenuLayerHeader(
                                title = "MODO CARREIRA",
                                accent = CombatColors.CyanNeon,
                                onBack = { activeLayer = TitleMenuLayer.ROOT }
                            )
                            DiscreetSubMenuItem(
                                label = "CAMPEONATO MUNDIAL",
                                accent = CombatColors.CyanNeon,
                                tag = "title_career_world_button",
                                leading = {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = CombatColors.CyanNeon,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = onOpenCareer
                            )
                            DiscreetSubMenuItem(
                                label = "RACHA DE RUA",
                                accent = CombatColors.EmeraldGo,
                                tag = "title_street_button",
                                leading = {
                                    BrazilFlagIcon(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height(15.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                },
                                onClick = onOpenStreetRace
                            )
                        }
                    }

                    TitleMenuLayer.MULTIPLAYER -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            SubMenuLayerHeader(
                                title = "MULTIPLAYER",
                                accent = CombatColors.IndigoSplit,
                                onBack = { activeLayer = TitleMenuLayer.ROOT }
                            )
                            DiscreetSubMenuItem(
                                label = "TELA DIVIDIDA",
                                accent = CombatColors.IndigoSplit,
                                tag = "title_multiplayer_button",
                                leading = {
                                    Icon(
                                        imageVector = Icons.Filled.SportsEsports,
                                        contentDescription = null,
                                        tint = CombatColors.IndigoSplit,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = onOpenMultiplayer
                            )
                            DiscreetSubMenuItem(
                                label = "REDE LOCAL",
                                accent = CombatColors.CyanNeon,
                                tag = "title_lan_button",
                                leading = {
                                    Icon(
                                        imageVector = Icons.Filled.Wifi,
                                        contentDescription = null,
                                        tint = CombatColors.CyanNeon,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = onOpenLan
                            )
                            DiscreetSubMenuItem(
                                label = "ONLINE",
                                accent = CombatColors.EmeraldGo,
                                tag = "title_online_button",
                                leading = {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = CombatColors.EmeraldGo,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = onOpenOnline
                            )
                        }
                    }
                }
            }

            cheatNotice?.let { notice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CombatColors.AmberGold.copy(alpha = 0.16f))
                        .border(0.75.dp, CombatColors.AmberGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismissCheat)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notice,
                        color = CombatColors.AmberLight,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Separate flat Grid 2 STORE strip pinned to bottom-left
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = if (isCompactWindow) 16.dp else 26.dp, bottom = 18.dp)
                .height(48.dp)
                .background(Color(0x88090E17), RoundedCornerShape(2.dp))
                .clickable(onClick = onOpenStore)
                .testTag("title_store_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(CombatColors.AmberGold)
            )
            Row(
                modifier = Modifier.padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Storefront,
                    contentDescription = "Loja",
                    tint = CombatColors.AmberGold,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "LOJA",
                    color = Color(0xFFF8FAFC),
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.8.sp
                )
                Text(
                    text = if (cashBalance > 0) "$cashBalance C" else "CASH",
                    color = Color(0xFF070B11),
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    modifier = Modifier
                        .background(CombatColors.AmberGold, RoundedCornerShape(1.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Discreet stylish centered car name at bottom-center
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = 16.dp,
                    start = if (isCompactWindow) 128.dp else 180.dp,
                    end = if (isCompactWindow) 16.dp else 180.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isCarRevealed) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Carro secreto",
                        tint = CombatColors.RoseAlert.copy(alpha = 0.9f),
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = selectedCar.name.uppercase(),
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompactWindow) 15.sp else 18.sp,
                    letterSpacing = 2.4.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                (if (isCarRevealed) CombatColors.AmberGold else CombatColors.RoseAlert).copy(alpha = 0.85f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Text(
                text = "\"$codename\" · ${handlingStyle.label} · $topSpeedKmh KM/H · 0–100 $zeroToHundredLabel · $engineLabel $gearLabel",
                color = Color.White.copy(alpha = 0.58f),
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Medium,
                fontSize = if (isCompactWindow) 9.5.sp else 10.5.sp,
                letterSpacing = 0.9.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SubMenuLayerHeader(
    title: String,
    accent: Color,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .clickable(onClick = onBack)
                .padding(horizontal = 12.dp)
                .testTag("title_submenu_back_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar ao menu principal",
                tint = Color(0xFFF8FAFC),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                color = Color(0xFFF8FAFC),
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 1.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(2.dp)
                    .background(accent)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.04f))
                    )
                )
        )
    }
}

@Composable
private fun DiscreetMenuButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    var nativeFocused by remember { mutableStateOf(false) }
    val active = isSelected || nativeFocused
    val offsetX by animateDpAsState(
        targetValue = if (active) 8.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 700f),
        label = "title_btn_shift"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .offset(x = offsetX)
            .background(
                if (active) Color(0xFFF1F5F9) else Color(0x66090E17),
                RoundedCornerShape(2.dp)
            )
            .onFocusChanged { nativeFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (active) 4.dp else 2.5.dp)
                .fillMaxHeight()
                .background(if (active) CombatColors.AmberGold else accent.copy(alpha = 0.60f))
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF070B11) else Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (active) Color(0xFF070B11) else Color(0xFFF8FAFC),
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (active) Color(0xFF070B11) else Color(0xFF94A3B8),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DiscreetSubMenuItem(
    label: String,
    accent: Color,
    tag: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val offsetX by animateDpAsState(
        targetValue = if (focused) 8.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 700f),
        label = "submenu_btn_shift"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .offset(x = offsetX)
            .background(
                if (focused) Color(0xFFF1F5F9) else Color(0x78090E17),
                RoundedCornerShape(2.dp)
            )
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (focused) 4.dp else 2.5.dp)
                .fillMaxHeight()
                .background(if (focused) CombatColors.AmberGold else accent.copy(alpha = 0.75f))
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leading()
            Text(
                text = label,
                color = if (focused) Color(0xFF070B11) else Color(0xFFF8FAFC),
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 1.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (focused) Color(0xFF070B11) else Color(0xFF94A3B8),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** Authentic minimalist Brazilian flag icon for the Racha de Rua sub-menu. */
@Composable
private fun BrazilFlagIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(color = Color(0xFF009B3A))
        val diamond = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.14f)
            lineTo(size.width * 0.88f, size.height * 0.5f)
            lineTo(size.width * 0.5f, size.height * 0.86f)
            lineTo(size.width * 0.12f, size.height * 0.5f)
            close()
        }
        drawPath(diamond, color = Color(0xFFFEDF00))
        val radius = size.height * 0.22f
        drawCircle(
            color = Color(0xFF002776),
            radius = radius,
            center = Offset(size.width * 0.5f, size.height * 0.5f)
        )
        drawLine(
            color = Color.White,
            start = Offset(size.width * 0.5f - radius * 0.9f, size.height * 0.5f + radius * 0.08f),
            end = Offset(size.width * 0.5f + radius * 0.9f, size.height * 0.5f - radius * 0.16f),
            strokeWidth = (size.height * 0.06f).coerceAtLeast(1f)
        )
    }
}

/** Clean 4-color Google "G" mark drawn procedurally for sharp resolution at all DPIs. */
@Composable
private fun GoogleGIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.21f
        val pad = stroke * 0.6f
        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
        val topLeft = Offset(pad, pad)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f, sweepAngle = 105f, useCenter = false,
            topLeft = topLeft, size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f, sweepAngle = 85f, useCenter = false,
            topLeft = topLeft, size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f, sweepAngle = 90f, useCenter = false,
            topLeft = topLeft, size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -40f, sweepAngle = 88f, useCenter = false,
            topLeft = topLeft, size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width - pad * 0.5f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt
        )
    }
}

/** Compact head-and-shoulders (bust) avatar badge with active sign-in indicator. */
@Composable
private fun BustAvatarBadge(
    signedIn: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (signedIn) Color(0xFF153129) else Color(0xFF1B2434))
                .border(
                    1.dp,
                    if (signedIn) CombatColors.EmeraldGo.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.28f),
                    CircleShape
                )
        ) {
            val fg = if (signedIn) Color(0xFFE2FCEE) else Color(0xFFCBD5E1)
            // Head
            drawCircle(
                color = fg,
                radius = size.minDimension * 0.19f,
                center = Offset(size.width * 0.5f, size.height * 0.36f)
            )
            // Torso / Shoulders bust
            drawRoundRect(
                color = fg,
                topLeft = Offset(size.width * 0.19f, size.height * 0.60f),
                size = Size(size.width * 0.62f, size.height * 0.44f),
                cornerRadius = CornerRadius(size.minDimension * 0.28f, size.minDimension * 0.28f)
            )
        }
        if (signedIn) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(8.dp)
                    .background(CombatColors.EmeraldGo, CircleShape)
                    .border(1.dp, Color(0xFF070A11), CircleShape)
            )
        }
    }
}
