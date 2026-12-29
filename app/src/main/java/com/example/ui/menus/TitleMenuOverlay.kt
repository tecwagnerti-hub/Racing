package com.example.ui.menus

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.EngineArchitecture
import com.example.combatroad.game.EngineSoundProfiles
import com.example.combatroad.game.VehiclePhysics
import com.example.combatroad.model.CarSpec
import com.example.ui.theme.AaaCompactShape
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.aaaGlowHalo
import com.example.ui.theme.chamferShape
import java.util.Locale
import kotlin.math.roundToInt

private val SlantedMenuShape = GenericShape { size, _ ->
    val slant = size.height * 0.22f
    moveTo(slant, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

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
    onOpenStore: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenCloud: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    isCloudSignedIn: Boolean = false,
    onDismissCheat: () -> Unit,
    modifier: Modifier = Modifier
) {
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
    val massKg = remember(metrics.massKg) { metrics.massKg.roundToInt() }
    val codename = selectedCar.codename.ifBlank { selectedCar.tagline }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("title_menu_overlay")
    ) {
        val isCompactWindow = maxWidth < 600.dp || maxHeight > maxWidth

        // Free drag area to orbit the 3D Skyline garage showcase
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

        // Subtle left atmospheric scrim (NFS Most Wanted feel — keeps garage bright & open)
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(
                    if (isCompactWindow) Modifier.fillMaxWidth(0.92f)
                    else Modifier.widthIn(min = 240.dp, max = 340.dp).fillMaxWidth(0.38f)
                )
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xD805070C),
                            Color(0x8805070C),
                            Color.Transparent
                        )
                    )
                )
        )

        // Left sleek vertical racing menu
        Column(
            modifier = Modifier
                .align(if (isCompactWindow) Alignment.BottomStart else Alignment.CenterStart)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = if (isCompactWindow) 16.dp else 26.dp,
                    end = if (isCompactWindow) 16.dp else 0.dp,
                    top = if (isCompactWindow) 68.dp else 8.dp,
                    bottom = if (isCompactWindow) 16.dp else 8.dp
                )
                .then(
                    if (isCompactWindow) Modifier.fillMaxWidth().widthIn(max = 360.dp)
                    else Modifier.widthIn(min = 220.dp, max = 268.dp)
                ),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Minimal wordmark
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "COMBAT ROAD",
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompactWindow) 26.sp else 30.sp,
                    letterSpacing = 3.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(2.5.dp)
                            .background(CombatColors.AmberGold)
                    )
                    Text(
                        text = APP_VERSION_LABEL,
                        color = CombatColors.SlateMuted.copy(alpha = 0.8f),
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 8.5.sp,
                        letterSpacing = 1.4.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            MwMenuItem(
                label = "CORRIDA RÁPIDA",
                icon = Icons.Filled.Bolt,
                accent = CombatColors.AmberGold,
                tag = "title_quick_race_button",
                isSelected = focusedIndex == 0,
                onClick = { onFocusedIndexChange(0); onQuickRace() }
            )

            MwMenuItem(
                label = "MODO CARREIRA",
                icon = Icons.Filled.EmojiEvents,
                accent = CombatColors.CyanNeon,
                tag = "title_career_button",
                isSelected = focusedIndex == 1,
                onClick = { onFocusedIndexChange(1); onOpenCareer() }
            )

            MwMenuItem(
                label = "RACHA DE RUA",
                icon = Icons.Filled.Whatshot,
                accent = CombatColors.EmeraldGo,
                tag = "title_street_button",
                isSelected = focusedIndex == 2,
                onClick = { onFocusedIndexChange(2); onOpenStreetRace() }
            )

            MwMenuItem(
                label = "REDE / ONLINE",
                icon = Icons.Filled.Wifi,
                accent = CombatColors.CyanNeon,
                tag = "title_lan_button",
                badge = "P2P",
                isSelected = focusedIndex == 3,
                onClick = { onFocusedIndexChange(3); onOpenLan() }
            )

            MwMenuItem(
                label = "TELA DIVIDIDA",
                icon = Icons.Filled.SportsEsports,
                accent = CombatColors.IndigoSplit,
                tag = "title_multiplayer_button",
                isSelected = focusedIndex == 4,
                onClick = { onFocusedIndexChange(4); onOpenMultiplayer() }
            )

            MwMenuItem(
                label = "LOJA",
                icon = Icons.Filled.Storefront,
                accent = Color(0xFFFACC15),
                tag = "title_store_button",
                badge = if (cashBalance > 0) "$cashBalance C" else "CASH",
                isSelected = focusedIndex == 5,
                onClick = { onFocusedIndexChange(5); onOpenStore() }
            )

            MwMenuItem(
                label = "OPÇÕES",
                icon = Icons.Filled.Settings,
                accent = Color(0xFFCBD5E1),
                tag = "title_options_button",
                isSelected = focusedIndex == 6,
                onClick = { onFocusedIndexChange(6); onOpenOptions() }
            )

            cheatNotice?.let { notice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .background(CombatColors.AmberGold.copy(alpha = 0.16f))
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

        // Top-right Google Cloud Sync + Exit pills (non-blocking, preserves offline play)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = if (isCompactWindow) 14.dp else 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .aaaCarbonGlassPanel(
                        accent = if (isCloudSignedIn) CombatColors.EmeraldGo else CombatColors.CyanNeon,
                        shape = AaaCompactShape,
                        baseAlpha = 0.86f,
                        borderWidth = 1.2.dp,
                        showCornerTicks = true
                    )
                    .clickable(onClick = onOpenCloud)
                    .padding(horizontal = if (isCompactWindow) 12.dp else 14.dp, vertical = 8.dp)
                    .testTag("title_cloud_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isCloudSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = "Nuvem e conta Google",
                    tint = if (isCloudSignedIn) CombatColors.EmeraldGo else CombatColors.CyanNeon,
                    modifier = Modifier.size(19.dp)
                )
                Column {
                    Text(
                        text = if (isCloudSignedIn) "NUVEM ATIVA" else "CONTA GOOGLE",
                        color = Color.White,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                    Text(
                        text = if (isCloudSignedIn) "Sincronizar backup" else "Salvar progresso",
                        color = if (isCloudSignedIn) CombatColors.EmeraldGo else CombatColors.SlateMuted,
                        fontFamily = RajdhaniFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .aaaCarbonGlassPanel(
                        accent = CombatColors.RoseAlert,
                        shape = AaaCompactShape,
                        baseAlpha = 0.86f,
                        borderWidth = 1.1.dp,
                        showCornerTicks = true
                    )
                    .clickable(onClick = onRequestExit)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("title_exit_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Sair do jogo",
                    tint = CombatColors.RoseAlert,
                    modifier = Modifier.size(18.dp)
                )
                if (!isCompactWindow) {
                    Text(
                        text = "SAIR",
                        color = Color.White,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // Bottom-Right AAA Car Telemetry Signature Card
        if (!isCompactWindow) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 18.dp)
                    .aaaCarbonGlassPanel(
                        accent = if (isCarRevealed) CombatColors.AmberGold else CombatColors.RoseAlert,
                        shape = chamferShape(14f, topLeftBottomRightOnly = true),
                        baseAlpha = 0.80f,
                        borderWidth = 1.1.dp,
                        showTopAccentBar = true,
                        showCornerTicks = true
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isCarRevealed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .background(CombatColors.RoseAlert.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                                .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Secreto",
                                tint = CombatColors.RoseAlert,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "SECRETO",
                                color = CombatColors.RoseAlert,
                                fontFamily = OrbitronFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 7.5.sp,
                                letterSpacing = 0.9.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = selectedCar.name.uppercase(),
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "\"$codename\"",
                        color = CombatColors.AmberGold,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(10.dp)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Text(
                        text = handlingStyle.label,
                        color = CombatColors.CyanNeon,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        letterSpacing = 1.1.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = "$topSpeedKmh KM/H · 0–100 $zeroToHundredLabel · $engineLabel · $massKg KG · $gearLabel",
                    color = Color(0xFFCBD5E1),
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.6.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MwMenuItem(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    badge: String? = null,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    var nativeFocused by remember { mutableStateOf(false) }
    val isFocused = isSelected || nativeFocused
    val offsetX by animateDpAsState(
        targetValue = if (isFocused) 12.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 750f),
        label = "menu_item_shift"
    )
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 750f),
        label = "menu_item_scale"
    )
    val bgBrush = if (isFocused) {
        Brush.horizontalGradient(
            listOf(
                accent,
                Color(
                    red = (accent.red * 1.14f).coerceAtMost(1f),
                    green = (accent.green * 1.10f).coerceAtMost(1f),
                    blue = (accent.blue * 1.08f).coerceAtMost(1f)
                ),
                accent.copy(alpha = 0.92f)
            )
        )
    } else {
        Brush.horizontalGradient(listOf(Color(0xE0131C2E), Color(0xCC0A0F1A), Color(0xB805080F)))
    }
    val textColor = if (isFocused) Color(0xFF06080C) else Color(0xFFF1F5F9)
    val iconColor = if (isFocused) Color(0xFF06080C) else accent
    val arrowTint = if (isFocused) Color(0xFF06080C) else accent.copy(alpha = 0.65f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .offset(x = offsetX)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aaaGlowHalo(accent, alpha = if (isFocused) 0.34f else 0f, radiusFactor = 0.85f)
            .clip(SlantedMenuShape)
            .background(bgBrush)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                brush = Brush.horizontalGradient(
                    if (isFocused) listOf(Color.White, Color.White.copy(alpha = 0.65f))
                    else listOf(accent.copy(alpha = 0.45f), Color.White.copy(alpha = 0.12f))
                ),
                shape = SlantedMenuShape
            )
            .onFocusChanged { nativeFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Sharp left accent bar — widens to bright white on the active focused item
        Box(
            modifier = Modifier
                .width(if (isFocused) 8.dp else 4.dp)
                .fillMaxHeight()
                .background(if (isFocused) Color.White else accent)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                color = textColor,
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 1.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badge != null) {
                Text(
                    text = badge,
                    color = if (isFocused) accent else Color(0xFF06080C),
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    modifier = Modifier
                        .background(
                            if (isFocused) Color(0xFF06080C) else accent,
                            chamferShape(4f)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = arrowTint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
