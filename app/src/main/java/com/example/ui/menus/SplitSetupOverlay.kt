package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.SplitScreenHelper
import com.example.combatroad.model.*
import com.example.ui.hud.PowerUpGlyph
import com.example.ui.hud.TrackMinimapCanvas
import com.example.ui.theme.CombatColors
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import kotlinx.coroutines.delay

@Composable
fun SplitSetupOverlay(
    config: SplitScreenConfig,
    builtTrack: BuiltTrack,
    onChangeConfig: (SplitScreenConfig) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val selectedTrack = Catalog.findTrackById(config.trackId)
    val selectedTrackIdx = remember(config.trackId) {
        Catalog.TRACKS_CATALOG.indexOfFirst { it.id == config.trackId }.coerceAtLeast(0)
    }
    val classCarsCount = remember(config.category) { Catalog.getCarsByCategory(config.category).size }
    val initialFocus = remember { FocusRequester() }
    var lastPowerUpLabel by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(80L)
        runCatching { initialFocus.requestFocus() }
    }

    val categoryAccent = Color(config.category.accentHex)
    val trackAccent = Color(selectedTrack.accentLightHex)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xF2040710),
                        Color(0xF6070B16),
                        Color(0xF804060D)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("split_setup_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1120.dp)
                .align(Alignment.Center)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xF00B111E),
                            Color(0xF4080C15)
                        )
                    ),
                    RoundedCornerShape(20.dp)
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            CombatColors.IndigoSplit.copy(alpha = 0.6f),
                            Color.White.copy(alpha = 0.14f),
                            CombatColors.CyanNeon.copy(alpha = 0.45f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ===== TOP HEADER BAR =====
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    var backFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { backFocused = it.isFocused }
                            .background(
                                if (backFocused) CombatColors.IndigoSplit else Color(0xFF131B29),
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = if (backFocused) 2.5.dp else 1.dp,
                                color = if (backFocused) Color.White else CombatColors.IndigoSplit.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("split_setup_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar ao Hub",
                            tint = if (backFocused) Color.White else CombatColors.CyanNeon
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(CombatColors.IndigoSplit.copy(alpha = 0.28f), RoundedCornerShape(4.dp))
                                    .border(1.dp, CombatColors.IndigoSplit.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "ETAPA 1/2",
                                    color = Color(0xFFC7D2FE),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            Text(
                                text = "${config.playerCount}P · CLASSE ${if (config.category == CarCategoryId.BRAZUKA) "BR" else config.category.id} · ${if (selectedTrack.isPointToPoint) "P2P" else "${config.laps.coerceIn(3, 9)} VOLTAS"}",
                                color = CombatColors.SlateMuted,
                                fontFamily = OrbitronFamily,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "TELA DIVIDIDA",
                            color = Color.White,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 22.sp,
                            letterSpacing = 1.2.sp,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                var nextFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = onNext,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (nextFocused) Color(0xFF7DD3FC) else CombatColors.CyanNeon,
                        contentColor = CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .focusRequester(initialFocus)
                        .onFocusChanged { nextFocused = it.isFocused }
                        .then(
                            if (nextFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(12.dp))
                            else Modifier
                        )
                        .testTag("split_setup_next_button")
                ) {
                    Text(
                        text = "ESCOLHER CARROS",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        fontSize = 15.sp,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            // ===== MAIN BODY (ADAPTIVE 2-COLUMN / STACKED) =====
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val useTwoColumns = maxWidth >= 600.dp
                val scrollState = rememberScrollState()

                if (useTwoColumns) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1.02f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PlayersLayoutCard(config = config, onChangeConfig = onChangeConfig)
                            ClassAndModeCard(
                                config = config,
                                categoryAccent = categoryAccent,
                                classCarsCount = classCarsCount,
                                onChangeConfig = onChangeConfig
                            )
                            RaceExtrasCard(config = config, onChangeConfig = onChangeConfig)
                        }
                        Column(
                            modifier = Modifier.weight(1.08f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TrackAndGridCard(
                                config = config,
                                builtTrack = builtTrack,
                                selectedTrack = selectedTrack,
                                selectedTrackIdx = selectedTrackIdx,
                                trackAccent = trackAccent,
                                onChangeConfig = onChangeConfig
                            )
                            PowerUpsCard(
                                config = config,
                                lastPowerUpLabel = lastPowerUpLabel,
                                onLastPowerUpLabel = { lastPowerUpLabel = it },
                                onChangeConfig = onChangeConfig
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlayersLayoutCard(config = config, onChangeConfig = onChangeConfig)
                        TrackAndGridCard(
                            config = config,
                            builtTrack = builtTrack,
                            selectedTrack = selectedTrack,
                            selectedTrackIdx = selectedTrackIdx,
                            trackAccent = trackAccent,
                            onChangeConfig = onChangeConfig
                        )
                        ClassAndModeCard(
                            config = config,
                            categoryAccent = categoryAccent,
                            classCarsCount = classCarsCount,
                            onChangeConfig = onChangeConfig
                        )
                        PowerUpsCard(
                            config = config,
                            lastPowerUpLabel = lastPowerUpLabel,
                            onLastPowerUpLabel = { lastPowerUpLabel = it },
                            onChangeConfig = onChangeConfig
                        )
                        RaceExtrasCard(config = config, onChangeConfig = onChangeConfig)
                    }
                }
            }

            // ===== FOOTER GAMEPAD LEGEND =====
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x9905080F), RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "L1/R1 CLASSE  ·  ▲▼◄► NAVEGAR / IA  ·  A ALTERAR  ·  START/Y CARROS  ·  B VOLTAR",
                    color = CombatColors.SlateMuted,
                    fontFamily = OrbitronFamily,
                    fontSize = 7.5.sp,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SplitCardContainer(
    title: String,
    accent: Color,
    icon: ImageVector,
    badge: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xCC0D1320), RoundedCornerShape(14.dp))
            .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(accent.copy(alpha = 0.18f), RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                }
                Text(
                    text = title,
                    color = accent,
                    fontFamily = OrbitronFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )
            }
            if (badge != null) {
                Text(
                    text = badge,
                    color = Color.White.copy(alpha = 0.88f),
                    fontFamily = OrbitronFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier
                        .background(accent.copy(alpha = 0.18f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        content()
    }
}

@Composable
private fun PlayersLayoutCard(
    config: SplitScreenConfig,
    onChangeConfig: (SplitScreenConfig) -> Unit
) {
    SplitCardContainer(
        title = "JOGADORES & DIVISÃO DA TELA",
        accent = CombatColors.IndigoSplit,
        icon = Icons.Filled.Groups,
        badge = if (config.playerCount == 2 && config.mobileTabletopNoGamepad) "MESA 180°" else "${config.playerCount} VIEWPORTS"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(2, 3, 4).forEach { count ->
                val act = config.playerCount == count
                var pFocused by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 68.dp)
                        .onFocusChanged { pFocused = it.isFocused }
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                pFocused -> CombatColors.IndigoSplit.copy(alpha = 0.45f)
                                act -> CombatColors.IndigoSplit.copy(alpha = 0.24f)
                                else -> Color(0xFF131B2A)
                            }
                        )
                        .border(
                            width = if (pFocused) 2.5.dp else if (act) 1.5.dp else 1.dp,
                            color = when {
                                pFocused -> Color.White
                                act -> CombatColors.IndigoSplit
                                else -> Color.White.copy(alpha = 0.10f)
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            onChangeConfig(
                                config.copy(
                                    playerCount = count,
                                    mobileTabletopNoGamepad = if (count != 2) false else config.mobileTabletopNoGamepad
                                )
                            )
                        }
                        .padding(vertical = 6.dp, horizontal = 6.dp)
                        .testTag("split_players_$count"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SplitLayoutMiniDiagram(
                        playerCount = count,
                        tabletopFlipped = count == 2 && config.mobileTabletopNoGamepad,
                        active = act,
                        modifier = Modifier.size(width = 48.dp, height = 28.dp)
                    )
                    Text(
                        text = "$count JOG.",
                        color = if (act || pFocused) Color.White else CombatColors.SlateMuted,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        if (config.playerCount == 2) {
            var tblFocused by remember { mutableStateOf(false) }
            val active = config.mobileTabletopNoGamepad
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .onFocusChanged { tblFocused = it.isFocused }
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) CombatColors.AmberGold.copy(alpha = 0.20f) else Color(0xFF131B2A))
                    .border(
                        width = if (tblFocused) 2.5.dp else 1.dp,
                        color = if (tblFocused) Color.White else if (active) CombatColors.AmberGold else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        onChangeConfig(config.copy(mobileTabletopNoGamepad = !config.mobileTabletopNoGamepad))
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenRotation,
                        contentDescription = null,
                        tint = if (active) CombatColors.AmberLight else CombatColors.SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Modo Mesa 180° (Sem Controles)",
                            color = if (active) Color.White else CombatColors.SlateText,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Inverte a tela do P2 para jogar frente a frente no mesmo aparelho.",
                            color = CombatColors.SlateMuted,
                            fontFamily = InterFamily,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .background(
                            if (active) CombatColors.AmberGold else Color.White.copy(alpha = 0.10f),
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (active) "ATIVO" else "OFF",
                        color = if (active) CombatColors.DeepSpace else CombatColors.SlateMuted,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitLayoutMiniDiagram(
    playerCount: Int,
    tabletopFlipped: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val glVps = remember(playerCount, tabletopFlipped) {
        SplitScreenHelper.buildGlViewports(
            SplitScreenConfig(playerCount = playerCount, mobileTabletopNoGamepad = tabletopFlipped)
        )
    }
    val uiVps = remember(glVps) { SplitScreenHelper.toComposeTopDown(glVps) }
    val gap = 2f

    Canvas(modifier = modifier) {
        drawRoundRect(
            color = Color(0xFF070A12),
            cornerRadius = CornerRadius(6f, 6f)
        )
        uiVps.forEach { vp ->
            val accent = Color(SplitScreenHelper.SPLIT_PLAYER_ACCENTS.getOrElse(vp.playerIndex) { 0xFF38BDF8.toInt() })
            val x = vp.normLeft * size.width + gap
            val y = vp.normTop * size.height + gap
            val w = (vp.normWidth * size.width - gap * 2f).coerceAtLeast(2f)
            val h = (vp.normHeight * size.height - gap * 2f).coerceAtLeast(2f)
            drawRoundRect(
                color = accent.copy(alpha = if (active) 0.55f else 0.25f),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = accent.copy(alpha = if (active) 0.95f else 0.55f),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(3f, 3f),
                style = Stroke(width = 1.4f)
            )
            if (vp.flipped180) {
                val cx = x + w * 0.5f
                val cy = y + h * 0.5f
                drawCircle(color = Color(0xFFFCD34D), radius = 3.2f, center = Offset(cx, cy))
            }
        }
    }
}

@Composable
private fun ClassAndModeCard(
    config: SplitScreenConfig,
    categoryAccent: Color,
    classCarsCount: Int,
    onChangeConfig: (SplitScreenConfig) -> Unit
) {
    SplitCardContainer(
        title = "CLASSE & ESTILO DA CORRIDA",
        accent = CombatColors.AmberGold,
        icon = Icons.Filled.Speed,
        badge = "$classCarsCount CARROS · L1/R1"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CarCategoryId.entries.forEach { cat ->
                val act = config.category == cat
                val accent = Color(cat.accentHex)
                val catCars = Catalog.getCarsByCategory(cat)
                var catFocused by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .onFocusChanged { catFocused = it.isFocused }
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (act) accent else Color(0xFF131B2A))
                        .border(
                            width = if (catFocused) 2.5.dp else 1.dp,
                            color = when {
                                catFocused -> Color.White
                                act -> Color.White.copy(alpha = 0.55f)
                                else -> accent.copy(alpha = 0.30f)
                            },
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            val updatedPlayers = config.players.mapIndexed { idx, p ->
                                val newCar = catCars.getOrElse(idx % catCars.size) { catCars.first() }
                                p.copy(carId = newCar.id, paletteId = null)
                            }
                            onChangeConfig(config.copy(category = cat, players = updatedPlayers))
                        }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (cat == CarCategoryId.BRAZUKA) "BR" else cat.id,
                        color = if (act) CombatColors.DeepSpace else Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "${cat.speedTierKmh}",
                        color = if (act) CombatColors.DeepSpace.copy(alpha = 0.78f) else accent.copy(alpha = 0.85f),
                        fontFamily = OrbitronFamily,
                        fontSize = 7.sp
                    )
                }
            }
        }

        Text(
            text = config.category.title,
            color = categoryAccent,
            fontFamily = InterFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Sub-mode 2x2 grid so full names + descriptions remain readable
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            SplitScreenSubMode.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { sm ->
                        val act = config.subMode == sm
                        val smIcon = when (sm) {
                            SplitScreenSubMode.CLASSIC -> Icons.Filled.SportsEsports
                            SplitScreenSubMode.CHAOS -> Icons.Filled.Whatshot
                            SplitScreenSubMode.PURE_RACE -> Icons.Filled.Speed
                            SplitScreenSubMode.TIME_ATTACK -> Icons.Filled.Timer
                        }
                        val smAccent = when (sm) {
                            SplitScreenSubMode.CLASSIC -> CombatColors.CyanNeon
                            SplitScreenSubMode.CHAOS -> CombatColors.RoseAlert
                            SplitScreenSubMode.PURE_RACE -> CombatColors.EmeraldGo
                            SplitScreenSubMode.TIME_ATTACK -> CombatColors.AmberGold
                        }
                        var smFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .onFocusChanged { smFocused = it.isFocused }
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (act) smAccent.copy(alpha = 0.20f) else Color(0xFF131B2A))
                                .border(
                                    width = if (smFocused) 2.5.dp else 1.dp,
                                    color = if (smFocused) Color.White else if (act) smAccent else Color.White.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    onChangeConfig(
                                        config.copy(
                                            subMode = sm,
                                            powerUpsEnabled = sm != SplitScreenSubMode.PURE_RACE,
                                            timeLimitSec = if (sm == SplitScreenSubMode.TIME_ATTACK && config.timeLimitSec <= 0) 120 else config.timeLimitSec
                                        )
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = smIcon,
                                contentDescription = null,
                                tint = if (act) smAccent else CombatColors.SlateMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sm.label,
                                    color = if (act) Color.White else CombatColors.SlateText,
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sm.subtitle,
                                    color = CombatColors.SlateMuted,
                                    fontFamily = InterFamily,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (config.subMode == SplitScreenSubMode.TIME_ATTACK) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "TEMPO",
                    color = CombatColors.AmberLight,
                    fontFamily = OrbitronFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
                listOf(60, 90, 120, 180, 240).forEach { sec ->
                    val act = (if (config.timeLimitSec <= 0) 120 else config.timeLimitSec) == sec
                    var tfFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .onFocusChanged { tfFocused = it.isFocused }
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (act) CombatColors.AmberGold else Color(0xFF131B2A))
                            .border(
                                width = if (tfFocused) 2.5.dp else 1.dp,
                                color = if (tfFocused) Color.White else if (act) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onChangeConfig(config.copy(timeLimitSec = sec)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (sec >= 60 && sec % 60 == 0) "${sec / 60}m" else "${sec}s",
                            color = if (act) CombatColors.DeepSpace else Color.White,
                            fontFamily = OrbitronFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackAndGridCard(
    config: SplitScreenConfig,
    builtTrack: BuiltTrack,
    selectedTrack: TrackSpec,
    selectedTrackIdx: Int,
    trackAccent: Color,
    onChangeConfig: (SplitScreenConfig) -> Unit
) {
    val tracks = Catalog.TRACKS_CATALOG
    val maxAi = (12 - config.playerCount).coerceAtLeast(0)

    SplitCardContainer(
        title = "PISTA & GRID",
        accent = CombatColors.CyanNeon,
        icon = Icons.Filled.GridView,
        badge = "${selectedTrackIdx + 1}/${tracks.size}"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackMinimapCanvas(
                track = builtTrack,
                racers = emptyList(),
                accentHex = selectedTrack.accentLightHex,
                size = 76.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(trackAccent.copy(alpha = 0.20f), RoundedCornerShape(4.dp))
                            .border(1.dp, trackAccent.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (selectedTrack.isPointToPoint) "PONTO A PONTO" else "CIRCUITO",
                            color = trackAccent,
                            fontFamily = OrbitronFamily,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = selectedTrack.location,
                        color = CombatColors.SlateMuted,
                        fontFamily = InterFamily,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = selectedTrack.name,
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    var prevFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = {
                            val next = tracks[(selectedTrackIdx - 1 + tracks.size) % tracks.size]
                            onChangeConfig(config.copy(trackId = next.id, laps = if (next.isPointToPoint) 1 else config.laps.coerceIn(3, 9)))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { prevFocused = it.isFocused }
                            .background(Color(0xFF131B2A), RoundedCornerShape(9.dp))
                            .border(
                                width = if (prevFocused) 2.5.dp else 1.dp,
                                color = if (prevFocused) Color.White else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(9.dp)
                            )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Pista anterior", tint = CombatColors.CyanNeon)
                    }
                    var nextFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = {
                            val next = tracks[(selectedTrackIdx + 1) % tracks.size]
                            onChangeConfig(config.copy(trackId = next.id, laps = if (next.isPointToPoint) 1 else config.laps.coerceIn(3, 9)))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { nextFocused = it.isFocused }
                            .background(Color(0xFF131B2A), RoundedCornerShape(9.dp))
                            .border(
                                width = if (nextFocused) 2.5.dp else 1.dp,
                                color = if (nextFocused) Color.White else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(9.dp)
                            )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próxima pista", tint = CombatColors.CyanNeon)
                    }
                    var rndFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = {
                            val pool = tracks.filter { it.id != config.trackId }.ifEmpty { tracks }
                            val pick = pool.random()
                            onChangeConfig(config.copy(trackId = pick.id, laps = if (pick.isPointToPoint) 1 else config.laps.coerceIn(3, 9)))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { rndFocused = it.isFocused }
                            .background(Color(0xFF131B2A), RoundedCornerShape(9.dp))
                            .border(
                                width = if (rndFocused) 2.5.dp else 1.dp,
                                color = if (rndFocused) Color.White else CombatColors.AmberGold.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(9.dp)
                            )
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = "Pista aleatória", tint = CombatColors.AmberLight, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Quick horizontal track chip strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            tracks.forEach { t ->
                val act = t.id == config.trackId
                val dot = Color(t.accentLightHex)
                var tFocused by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .onFocusChanged { tFocused = it.isFocused }
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (act) dot.copy(alpha = 0.24f) else Color(0xFF131B2A))
                        .border(
                            width = if (tFocused) 2.5.dp else 1.dp,
                            color = if (tFocused) Color.White else if (act) dot else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            onChangeConfig(
                                config.copy(
                                    trackId = t.id,
                                    laps = if (t.isPointToPoint) 1 else config.laps.coerceIn(3, 9)
                                )
                            )
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(dot, CircleShape)
                    )
                    Text(
                        text = t.name,
                        color = if (act) Color.White else CombatColors.SlateMuted,
                        fontFamily = RajdhaniFamily,
                        fontWeight = if (act) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.5.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // AI Count stepper + slider & Laps stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFF111827), RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                var minusFocused by remember { mutableStateOf(false) }
                IconButton(
                    onClick = { onChangeConfig(config.copy(aiCount = (config.aiCount - 1).coerceAtLeast(0))) },
                    modifier = Modifier
                        .size(48.dp)
                        .onFocusChanged { minusFocused = it.isFocused }
                        .then(
                            if (minusFocused) Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp))
                            else Modifier
                        )
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Diminuir IA", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "OPONENTES IA: ${config.aiCount}",
                        color = Color.White,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                    var sliderFocused by remember { mutableStateOf(false) }
                    Slider(
                        value = config.aiCount.coerceIn(0, maxAi).toFloat(),
                        onValueChange = { onChangeConfig(config.copy(aiCount = it.toInt().coerceIn(0, maxAi))) },
                        valueRange = 0f..maxAi.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = CombatColors.CyanNeon,
                            activeTrackColor = CombatColors.CyanNeon,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .onFocusChanged { sliderFocused = it.isFocused }
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown) {
                                    when (ev.key) {
                                        Key.DirectionLeft -> {
                                            onChangeConfig(config.copy(aiCount = (config.aiCount - 1).coerceAtLeast(0)))
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            onChangeConfig(config.copy(aiCount = (config.aiCount + 1).coerceAtMost(maxAi)))
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                            .then(
                                if (sliderFocused) Modifier.border(2.dp, CombatColors.CyanNeon, RoundedCornerShape(6.dp))
                                else Modifier
                            )
                    )
                }
                var plusFocused by remember { mutableStateOf(false) }
                IconButton(
                    onClick = { onChangeConfig(config.copy(aiCount = (config.aiCount + 1).coerceAtMost(maxAi))) },
                    modifier = Modifier
                        .size(48.dp)
                        .onFocusChanged { plusFocused = it.isFocused }
                        .then(
                            if (plusFocused) Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp))
                            else Modifier
                        )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Aumentar IA", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            var lapFocused by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .defaultMinSize(minWidth = 76.dp, minHeight = 48.dp)
                    .onFocusChanged { lapFocused = it.isFocused }
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selectedTrack.isPointToPoint) Color(0xFF131B2A) else CombatColors.AmberGold.copy(alpha = 0.16f))
                    .border(
                        width = if (lapFocused) 2.5.dp else 1.dp,
                        color = if (lapFocused) Color.White else CombatColors.AmberGold.copy(alpha = if (selectedTrack.isPointToPoint) 0.25f else 0.6f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable(enabled = !selectedTrack.isPointToPoint) {
                        val cur = config.laps.coerceIn(3, 9)
                        val nextL = if (cur >= 9) 3 else cur + 1
                        onChangeConfig(config.copy(laps = nextL))
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (selectedTrack.isPointToPoint) "TRECHO" else "VOLTAS",
                    color = CombatColors.AmberLight.copy(alpha = 0.85f),
                    fontFamily = OrbitronFamily,
                    fontSize = 7.sp
                )
                Text(
                    text = if (selectedTrack.isPointToPoint) "1 P2P" else "${config.laps.coerceIn(3, 9)}",
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }
    }
}

@Composable
private fun PowerUpsCard(
    config: SplitScreenConfig,
    lastPowerUpLabel: String?,
    onLastPowerUpLabel: (String) -> Unit,
    onChangeConfig: (SplitScreenConfig) -> Unit
) {
    SplitCardContainer(
        title = "ARSENAL · POWER-UPS",
        accent = CombatColors.PurpleCareer,
        icon = Icons.Filled.Bolt,
        badge = if (!config.powerUpsEnabled) "OFF" else "${config.allowedPowerUps.size}/${PowerUpType.ALL_STANDARD.size}"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            var puFocused by remember { mutableStateOf(false) }
            val puOn = config.powerUpsEnabled
            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .onFocusChanged { puFocused = it.isFocused }
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (puOn) CombatColors.EmeraldGo.copy(alpha = 0.22f) else CombatColors.RoseAlert.copy(alpha = 0.20f))
                    .border(
                        width = if (puFocused) 2.5.dp else 1.dp,
                        color = if (puFocused) Color.White else if (puOn) CombatColors.EmeraldGo else CombatColors.RoseAlert,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable { onChangeConfig(config.copy(powerUpsEnabled = !config.powerUpsEnabled)) }
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (puOn) Icons.Filled.Check else Icons.Filled.Close,
                    contentDescription = null,
                    tint = if (puOn) CombatColors.EmeraldGo else CombatColors.RoseAlert,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (puOn) "ATIVOS" else "DESATIVADOS",
                    color = Color.White,
                    fontFamily = OrbitronFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            var spFocused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .onFocusChanged { spFocused = it.isFocused }
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF131B2A))
                    .border(
                        width = if (spFocused) 2.5.dp else 1.dp,
                        color = if (spFocused) Color.White else CombatColors.CyanNeon.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable(enabled = puOn) {
                        onChangeConfig(config.copy(powerUpRespawnRandom = !config.powerUpRespawnRandom))
                    }
                    .alpha(if (puOn) 1f else 0.45f)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (config.powerUpRespawnRandom) Icons.Filled.Shuffle else Icons.Filled.FlashOn,
                    contentDescription = null,
                    tint = CombatColors.CyanNeon,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (config.powerUpRespawnRandom) "ALEATÓRIO" else "SPAWN FIXO",
                    color = CombatColors.CyanNeon,
                    fontFamily = OrbitronFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (config.powerUpsEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lastPowerUpLabel ?: "Toque para ativar/desativar itens:",
                    color = CombatColors.SlateMuted,
                    fontFamily = InterFamily,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                var allFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .onFocusChanged { allFocused = it.isFocused }
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1A2233))
                        .border(
                            width = if (allFocused) 2.dp else 1.dp,
                            color = if (allFocused) Color.White else CombatColors.PurpleCareer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            onChangeConfig(config.copy(allowedPowerUps = PowerUpType.ALL_STANDARD))
                            onLastPowerUpLabel("Todos os power-ups ativados.")
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "TODOS",
                        color = Color.White,
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PowerUpType.ALL_STANDARD.forEach { pup ->
                    val meta = Catalog.POWERUP_META[pup]
                    val allowed = config.allowedPowerUps.contains(pup)
                    val pupColor = Color(meta?.colorHex ?: 0xFF38BDF8.toInt())
                    var gFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { gFocused = it.isFocused }
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (allowed) pupColor.copy(alpha = 0.16f)
                                else Color(0xFF0E131D)
                            )
                            .border(
                                width = if (gFocused) 2.5.dp else if (allowed) 1.5.dp else 1.dp,
                                color = when {
                                    gFocused -> Color.White
                                    allowed -> pupColor.copy(alpha = 0.85f)
                                    else -> Color.White.copy(alpha = 0.10f)
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                val nextAllowed = if (allowed) {
                                    (config.allowedPowerUps - pup).ifEmpty { listOf(pup) }
                                } else {
                                    config.allowedPowerUps + pup
                                }
                                onChangeConfig(config.copy(allowedPowerUps = nextAllowed))
                                val nowOn = nextAllowed.contains(pup)
                                onLastPowerUpLabel("${meta?.name ?: pup.name}: ${if (nowOn) "ATIVO" else "DESATIVADO"}")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.alpha(if (allowed) 1f else 0.24f)) {
                            PowerUpGlyph(type = pup, size = 28.dp)
                        }
                        if (!allowed) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Desativado",
                                tint = CombatColors.RoseAlert.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RaceExtrasCard(
    config: SplitScreenConfig,
    onChangeConfig: (SplitScreenConfig) -> Unit
) {
    SplitCardContainer(
        title = "IA, CLIMA & AMBIENTE",
        accent = CombatColors.EmeraldGo,
        icon = Icons.Filled.WbSunny
    ) {
        // Difficulty selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DifficultyLevel.entries.forEach { diff ->
                val act = config.difficulty == diff
                val dColor = when (diff) {
                    DifficultyLevel.AMADOR -> CombatColors.EmeraldGo
                    DifficultyLevel.PRO -> CombatColors.AmberGold
                    DifficultyLevel.LENDA -> CombatColors.RoseAlert
                }
                var dFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .onFocusChanged { dFocused = it.isFocused }
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (act) dColor.copy(alpha = 0.22f) else Color(0xFF131B2A))
                        .border(
                            width = if (dFocused) 2.5.dp else 1.dp,
                            color = if (dFocused) Color.White else if (act) dColor else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onChangeConfig(config.copy(difficulty = diff)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = diff.label.uppercase(),
                        color = if (act) Color.White else CombatColors.SlateMuted,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Weather + Traffic / Police / Animals
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val weatherLabel = config.weather?.shortLabel ?: "Auto"
            var wFocused by remember { mutableStateOf(false) }
            val weatherOptions: List<WeatherType?> = listOf(null) + WeatherType.entries
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .onFocusChanged { wFocused = it.isFocused }
                    .clip(RoundedCornerShape(8.dp))
                    .background(CombatColors.CyanNeon.copy(alpha = 0.15f))
                    .border(
                        width = if (wFocused) 2.5.dp else 1.dp,
                        color = if (wFocused) Color.White else CombatColors.CyanNeon.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable {
                        val cur = weatherOptions.indexOf(config.weather).coerceAtLeast(0)
                        onChangeConfig(config.copy(weather = weatherOptions[(cur + 1) % weatherOptions.size]))
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Filled.WbSunny, contentDescription = null, tint = CombatColors.CyanNeon, modifier = Modifier.size(15.dp))
                Text(
                    text = "CLIMA: ${weatherLabel.uppercase()}",
                    color = Color.White,
                    fontFamily = OrbitronFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            ExtraToggleChip(
                label = "TRÁFEGO",
                icon = Icons.Filled.DirectionsCar,
                active = config.trafficEnabled,
                accent = CombatColors.AmberGold,
                onClick = { onChangeConfig(config.copy(trafficEnabled = !config.trafficEnabled)) }
            )
            ExtraToggleChip(
                label = "POLÍCIA",
                icon = Icons.Filled.LocalPolice,
                active = config.policeEnabled,
                accent = CombatColors.IndigoSplit,
                onClick = { onChangeConfig(config.copy(policeEnabled = !config.policeEnabled)) }
            )
            ExtraToggleChip(
                label = "ANIMAIS",
                icon = Icons.Filled.Pets,
                active = config.withAnimals,
                accent = CombatColors.EmeraldGo,
                onClick = { onChangeConfig(config.copy(withAnimals = !config.withAnimals)) }
            )
        }
    }
}

@Composable
private fun ExtraToggleChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else Color(0xFF131B2A))
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else if (active) accent else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) accent else CombatColors.SlateMuted,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = if (active) Color.White else CombatColors.SlateMuted,
            fontFamily = OrbitronFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
