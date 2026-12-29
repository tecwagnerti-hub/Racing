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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.SplitScreenHelper
import com.example.combatroad.model.*
import com.example.ui.theme.CombatColors
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily

@Composable
fun SplitCarSelectOverlay(
    config: SplitScreenConfig,
    focusedPlayerIndex: Int = 0,
    onFocusPlayer: (Int) -> Unit = {},
    onChangeConfig: (SplitScreenConfig) -> Unit,
    onBackToSetup: () -> Unit,
    onStartSplitRace: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToSetup)

    val classCars = remember(config.category) { Catalog.getCarsByCategory(config.category) }
    val selectedTrack = remember(config.trackId) { Catalog.findTrackById(config.trackId) }
    val glVps = remember(config.playerCount, config.mobileTabletopNoGamepad) {
        SplitScreenHelper.buildGlViewports(config.copy(mobileTabletopNoGamepad = false))
    }
    val uiVps = remember(glVps) { SplitScreenHelper.toComposeTopDown(glVps) }
    val activePlayers = config.players.take(config.playerCount.coerceIn(2, 4))
    val duplicateSchemes = remember(activePlayers) {
        activePlayers
            .map { it.controlScheme }
            .filter { it != SplitControlScheme.TOUCH }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    }
    val categoryAccent = Color(config.category.accentHex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("split_car_select_overlay")
    ) {
        val totalW = maxWidth
        val totalH = maxHeight

        uiVps.forEach { vp ->
            val idx = vp.playerIndex
            val pCfg = config.players.getOrNull(idx) ?: return@forEach
            val carIdx = classCars.indexOfFirst { it.id == pCfg.carId }.coerceAtLeast(0)
            val rawCar = classCars.getOrNull(carIdx) ?: classCars.firstOrNull() ?: return@forEach
            val painted = Catalog.applyCarColorPalette(rawCar, pCfg.paletteId)
            val palettes = Catalog.getCarColorPalettes(rawCar)
            val activePalette = palettes.firstOrNull { it.id == painted.paletteId } ?: palettes.firstOrNull()
            val accent = Color(SplitScreenHelper.SPLIT_PLAYER_ACCENTS.getOrElse(idx) { 0xFF22D3EE.toInt() })
            val isFocused = idx == focusedPlayerIndex.coerceIn(0, (config.playerCount - 1).coerceAtLeast(0))
            val isFlipped = config.playerCount == 2 && idx == 1 && config.mobileTabletopNoGamepad
            val isCompactPane = config.playerCount >= 3
            val isTopPane = vp.normTop < 0.05f
            val isBottomPane = (vp.normTop + vp.normHeight) > 0.95f
            val hasConflict = duplicateSchemes.contains(pCfg.controlScheme)

            Box(
                modifier = Modifier
                    .offset(x = totalW * vp.normLeft, y = totalH * vp.normTop)
                    .size(width = totalW * vp.normWidth, height = totalH * vp.normHeight)
                    .border(
                        width = if (isFocused) 2.5.dp else 1.dp,
                        color = if (isFocused) accent else accent.copy(alpha = 0.35f)
                    )
                    .clickable { onFocusPlayer(idx) }
                    .graphicsLayer { if (isFlipped) rotationZ = 180f }
            ) {
                // Crisp corner bracket accent lines (leaves center 100% transparent for live 3D car)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bracketLen = if (isCompactPane) 20f else 30f
                    val strokeW = if (isFocused) 5f else 2.5f
                    val col = if (isFocused) Color.White else accent.copy(alpha = 0.65f)
                    // Top-left
                    drawLine(col, Offset(0f, 0f), Offset(bracketLen, 0f), strokeW, StrokeCap.Square)
                    drawLine(col, Offset(0f, 0f), Offset(0f, bracketLen), strokeW, StrokeCap.Square)
                    // Top-right
                    drawLine(col, Offset(size.width, 0f), Offset(size.width - bracketLen, 0f), strokeW, StrokeCap.Square)
                    drawLine(col, Offset(size.width, 0f), Offset(size.width, bracketLen), strokeW, StrokeCap.Square)
                    // Bottom-left
                    drawLine(col, Offset(0f, size.height), Offset(bracketLen, size.height), strokeW, StrokeCap.Square)
                    drawLine(col, Offset(0f, size.height), Offset(0f, size.height - bracketLen), strokeW, StrokeCap.Square)
                    // Bottom-right
                    drawLine(col, Offset(size.width, size.height), Offset(size.width - bracketLen, size.height), strokeW, StrokeCap.Square)
                    drawLine(col, Offset(size.width, size.height), Offset(size.width, size.height - bracketLen), strokeW, StrokeCap.Square)
                }

                // ===== SLIM TOP GLASS BAR (Player badge + Control scheme + Conflict / 180° indicator) =====
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(
                            start = 8.dp,
                            end = 8.dp,
                            top = if (isTopPane && !isFlipped) 58.dp else 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Player ID badge
                    Box(
                        modifier = Modifier
                            .background(if (isFocused) accent else Color(0xCC070B12), RoundedCornerShape(2.dp))
                            .border(
                                width = 1.dp,
                                color = if (isFocused) Color.White else accent.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(2.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isFocused) "► P${idx + 1}" else "P${idx + 1}",
                            color = if (isFocused) CombatColors.DeepSpace else accent,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.sp,
                            letterSpacing = 0.6.sp
                        )
                    }

                    // Control scheme pill with Material icon
                    val (shortControl, controlIcon) = when (pCfg.controlScheme) {
                        SplitControlScheme.TOUCH -> "TOQUE" to Icons.Filled.TouchApp
                        SplitControlScheme.KB_WASD -> "WASD" to Icons.Filled.Keyboard
                        SplitControlScheme.KB_ARROWS -> "SETAS" to Icons.Filled.Keyboard
                        SplitControlScheme.GAMEPAD_0 -> "PAD 1" to Icons.Filled.SportsEsports
                        SplitControlScheme.GAMEPAD_1 -> "PAD 2" to Icons.Filled.SportsEsports
                        SplitControlScheme.GAMEPAD_2 -> "PAD 3" to Icons.Filled.SportsEsports
                        SplitControlScheme.GAMEPAD_3 -> "PAD 4" to Icons.Filled.SportsEsports
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(
                                if (hasConflict) Color(0xD83A1C05) else Color(0xCC070B12),
                                RoundedCornerShape(2.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (hasConflict) CombatColors.AmberGold else if (isFocused) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(2.dp)
                            )
                            .clickable {
                                onFocusPlayer(idx)
                                val schemes = SplitControlScheme.entries
                                val nextSch = schemes[(schemes.indexOf(pCfg.controlScheme) + 1) % schemes.size]
                                val updated = config.players.mapIndexed { pIdx, item ->
                                    if (pIdx == idx) item.copy(controlScheme = nextSch) else item
                                }
                                onChangeConfig(config.copy(players = updated))
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("split_p${idx}_control_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (hasConflict) Icons.Filled.WarningAmber else controlIcon,
                            contentDescription = null,
                            tint = if (hasConflict) CombatColors.AmberLight else CombatColors.CyanNeon,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (hasConflict) "$shortControl!" else shortControl,
                            color = if (hasConflict) CombatColors.AmberLight else Color.White,
                            fontFamily = OrbitronFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    if (isFlipped) {
                        Row(
                            modifier = Modifier
                                .background(CombatColors.AmberGold.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
                                .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.ScreenRotation, contentDescription = null, tint = CombatColors.AmberLight, modifier = Modifier.size(11.dp))
                            Text(
                                text = "180°",
                                color = CombatColors.AmberLight,
                                fontFamily = OrbitronFamily,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // Car index counter chip
                    Text(
                        text = "${carIdx + 1}/${classCars.size}",
                        color = Color.White.copy(alpha = 0.85f),
                        fontFamily = OrbitronFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(Color(0xA6070B12), RoundedCornerShape(2.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                // ===== SLIM BOTTOM TRANSLUCENT DOCK (Car switcher, name, stats, paint) =====
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xCC060912), Color(0xF0050810))
                            )
                        )
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 14.dp,
                            bottom = when {
                                isFlipped -> 46.dp
                                isBottomPane -> 30.dp
                                else -> 8.dp
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Main switcher row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                onFocusPlayer(idx)
                                val next = classCars[(carIdx - 1 + classCars.size) % classCars.size]
                                val updated = config.players.mapIndexed { pIdx, item ->
                                    if (pIdx == idx) item.copy(carId = next.id, paletteId = null) else item
                                }
                                onChangeConfig(config.copy(players = updated))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    if (isFocused) accent.copy(alpha = 0.2f) else Color.Transparent,
                                    RoundedCornerShape(2.dp)
                                )
                                .testTag("split_p${idx}_prev_car")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Carro anterior",
                                tint = if (isFocused) accent else Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = rawCar.name.uppercase(),
                                color = Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                                fontSize = if (isCompactPane) 13.5.sp else 16.sp,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subInfo = buildString {
                                if (rawCar.codename.isNotBlank()) {
                                    append(rawCar.codename)
                                    if (activePalette != null && isFocused) append(" · ")
                                }
                                if (activePalette != null && isFocused) {
                                    append(activePalette.name)
                                }
                            }
                            if (subInfo.isNotBlank()) {
                                Text(
                                    text = subInfo,
                                    color = accent.copy(alpha = 0.92f),
                                    fontFamily = InterFamily,
                                    fontSize = if (isCompactPane) 8.5.sp else 9.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                onFocusPlayer(idx)
                                val next = classCars[(carIdx + 1) % classCars.size]
                                val updated = config.players.mapIndexed { pIdx, item ->
                                    if (pIdx == idx) item.copy(carId = next.id, paletteId = null) else item
                                }
                                onChangeConfig(config.copy(players = updated))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    if (isFocused) accent.copy(alpha = 0.2f) else Color.Transparent,
                                    RoundedCornerShape(2.dp)
                                )
                                .testTag("split_p${idx}_next_car")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Próximo carro",
                                tint = if (isFocused) accent else Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Compact mini stat bars (VEL / ACE / DIR / BLD)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(if (isCompactPane) 0.92f else 0.72f)
                            .widthIn(max = 420.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactPane) 5.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniCarStatBar("VEL", rawCar.stats.speed, accent, isCompactPane, Modifier.weight(1f))
                        MiniCarStatBar("ACE", rawCar.stats.acceleration, CombatColors.AmberGold, isCompactPane, Modifier.weight(1f))
                        MiniCarStatBar("DIR", rawCar.stats.handling, CombatColors.EmeraldGo, isCompactPane, Modifier.weight(1f))
                        MiniCarStatBar("BLD", rawCar.stats.armor, CombatColors.RoseAlert, isCompactPane, Modifier.weight(1f))
                    }

                    // Paint picker: direct 48.dp swatches on 2P roomy panes, cycle button + dot preview on 3P/4P compact panes
                    if (palettes.isNotEmpty()) {
                        if (isCompactPane) {
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .background(Color(0x99070B12), RoundedCornerShape(2.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(2.dp))
                                    .clickable {
                                        onFocusPlayer(idx)
                                        val curPalIdx = palettes.indexOfFirst { it.id == painted.paletteId }.coerceAtLeast(0)
                                        val nextPal = palettes[(curPalIdx + 1) % palettes.size]
                                        val updated = config.players.mapIndexed { pIdx, item ->
                                            if (pIdx == idx) item.copy(paletteId = nextPal.id) else item
                                        }
                                        onChangeConfig(config.copy(players = updated))
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Filled.Palette, contentDescription = "Trocar cor", tint = accent, modifier = Modifier.size(13.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    palettes.take(6).forEach { pal ->
                                        val sel = painted.paletteId == pal.id
                                        Box(
                                            modifier = Modifier
                                                .size(if (sel) 12.dp else 8.dp)
                                                .clip(CircleShape)
                                                .background(Color(pal.primaryHex))
                                                .border(
                                                    width = if (sel) 1.5.dp else 0.8.dp,
                                                    color = if (sel) Color.White else Color.White.copy(alpha = 0.3f),
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                palettes.take(8).forEach { pal ->
                                    val sel = painted.paletteId == pal.id
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clickable {
                                                onFocusPlayer(idx)
                                                val updated = config.players.mapIndexed { pIdx, item ->
                                                    if (pIdx == idx) item.copy(paletteId = pal.id) else item
                                                }
                                                onChangeConfig(config.copy(players = updated))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(if (sel) 24.dp else 18.dp)
                                                .height(if (sel) 14.dp else 10.dp)
                                                .background(Color(pal.primaryHex), RoundedCornerShape(1.dp))
                                                .border(
                                                    width = if (sel) 2.dp else 1.dp,
                                                    color = if (sel) Color.White else Color.White.copy(alpha = 0.35f),
                                                    shape = RoundedCornerShape(1.dp)
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ===== FLOATING TOP-CENTER GRID 2 COMMAND BAR =====
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 6.dp)
                .background(Color(0xEB070B12), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(2.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBackToSetup,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("split_car_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar para regras",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${config.playerCount}P · ${if (config.category == CarCategoryId.BRAZUKA) "BR" else "CLASSE ${config.category.id}"}",
                    color = categoryAccent,
                    fontFamily = OrbitronFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = selectedTrack.name.uppercase(),
                    color = Color(0xFFF8FAFC),
                    fontFamily = RajdhaniFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
            }

            Row(
                modifier = Modifier
                    .height(48.dp)
                    .background(Color(0xFFF1F5F9), RoundedCornerShape(2.dp))
                    .clickable(onClick = onStartSplitRace)
                    .testTag("split_start_race_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(CombatColors.AmberGold)
                )
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "CORRER",
                        color = Color(0xFF070B11),
                        fontFamily = RajdhaniFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.8.sp
                    )
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF070B11),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // ===== SLEEK BOTTOM GAMEPAD HINT BAR =====
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 2.dp)
                .background(Color(0xE005080F), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                .padding(horizontal = 12.dp, vertical = 3.dp)
        ) {
            Text(
                text = "▲▼ JOGADOR · ◄► CARRO · X/Y COR · L1/R1 CONTROLE · START/A CORRER · B VOLTAR",
                color = CombatColors.SlateText,
                fontFamily = OrbitronFamily,
                fontSize = 7.5.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniCarStatBar(
    label: String,
    value: Int,
    color: Color,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val fraction = ((value - 20f) / 80f).coerceIn(0.08f, 1f)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = CombatColors.SlateMuted,
                fontFamily = OrbitronFamily,
                fontSize = if (compact) 6.5.sp else 7.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$value",
                color = Color.White,
                fontFamily = OrbitronFamily,
                fontSize = if (compact) 6.5.sp else 7.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}
