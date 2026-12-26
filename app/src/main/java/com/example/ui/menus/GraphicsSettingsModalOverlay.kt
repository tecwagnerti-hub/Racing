package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.model.AntiAliasingMode
import com.example.combatroad.model.GraphicsQuality
import com.example.combatroad.model.GraphicsSettings
import com.example.ui.theme.CombatColors
import kotlinx.coroutines.delay

@Composable
fun GraphicsSettingsModalOverlay(
    settings: GraphicsSettings,
    maxSupportedMsaa: Int,
    currentFps: Int,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onSelectAntiAliasing: (AntiAliasingMode) -> Unit,
    onToggleShowFps: () -> Unit,
    onTogglePortraitMode: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80L)
        runCatching { initialFocus.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xC8040814))
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clickable(onClick = onDismiss)
            .testTag("graphics_settings_modal"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(18.dp))
                .background(CombatColors.DeepSpace.copy(alpha = 0.97f))
                .border(1.5.dp, CombatColors.CyanNeon.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
                .clickable(enabled = false, onClick = {})
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(CombatColors.CyanNeon.copy(alpha = 0.16f), RoundedCornerShape(9.dp))
                            .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = CombatColors.CyanNeon,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "GRÁFICOS & PERFORMANCE",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (currentFps > 0) "Taxa atual: $currentFps FPS" else "Ajuste ao seu aparelho",
                            color = CombatColors.EmeraldGo,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                var closeFocused by remember { mutableStateOf(false) }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .onFocusChanged { closeFocused = it.isFocused }
                        .background(
                            if (closeFocused) CombatColors.CyanNeon.copy(alpha = 0.25f) else Color.Transparent,
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            width = if (closeFocused) 2.dp else 0.dp,
                            color = if (closeFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .testTag("graphics_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar configurações gráficas",
                        tint = if (closeFocused) Color.White else CombatColors.SlateText
                    )
                }
            }

            // Quality presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "NÍVEL GRÁFICO  (◄ ►)",
                    color = CombatColors.AmberLight,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GraphicsQuality.entries.forEach { preset ->
                        val selected = settings.quality == preset
                        val accent = when (preset) {
                            GraphicsQuality.LOW -> CombatColors.EmeraldGo
                            GraphicsQuality.MEDIUM -> CombatColors.CyanNeon
                            GraphicsQuality.HIGH -> CombatColors.AmberGold
                            GraphicsQuality.ULTRA -> CombatColors.PurpleCareer
                        }
                        var focused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .let { if (preset == settings.quality) it.focusRequester(initialFocus) else it }
                                .onFocusChanged { focused = it.isFocused }
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        val items = GraphicsQuality.entries
                                        val cur = items.indexOf(settings.quality).coerceAtLeast(0)
                                        when (ev.key) {
                                            Key.DirectionLeft -> {
                                                if (cur > 0) onSelectQuality(items[cur - 1])
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                if (cur < items.lastIndex) onSelectQuality(items[cur + 1])
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    when {
                                        focused -> accent.copy(alpha = 0.42f)
                                        selected -> accent.copy(alpha = 0.22f)
                                        else -> CombatColors.PanelCard
                                    }
                                )
                                .border(
                                    width = if (focused) 2.5.dp else if (selected) 1.5.dp else 1.dp,
                                    color = when {
                                        focused -> Color.White
                                        selected -> accent
                                        else -> Color.White.copy(alpha = 0.14f)
                                    },
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clickable { onSelectQuality(preset) }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("gfx_quality_${preset.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = preset.label,
                                    color = if (selected) Color.White else CombatColors.SlateText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${(preset.resolutionScale * 100).toInt()}%",
                                    color = if (selected) accent else CombatColors.SlateMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
                Text(
                    text = settings.quality.subtitle,
                    color = CombatColors.SlateMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.sp
                )
            }

            // Anti-Aliasing selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ANTI-SERRILHADO  (◄ ►)",
                    color = CombatColors.CyanNeon,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val supportedAa = AntiAliasingMode.entries.filter {
                        it.msaaSamples == 0 || maxSupportedMsaa == 0 || maxSupportedMsaa >= it.msaaSamples
                    }
                    AntiAliasingMode.entries.forEach { mode ->
                        val supported = mode.msaaSamples == 0 || maxSupportedMsaa == 0 || maxSupportedMsaa >= mode.msaaSamples
                        val selected = settings.antiAliasing == mode
                        var focused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .onFocusChanged { focused = it.isFocused }
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown && supportedAa.isNotEmpty()) {
                                        val cur = supportedAa.indexOf(settings.antiAliasing).coerceAtLeast(0)
                                        when (ev.key) {
                                            Key.DirectionLeft -> {
                                                if (cur > 0) onSelectAntiAliasing(supportedAa[cur - 1])
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                if (cur < supportedAa.lastIndex) onSelectAntiAliasing(supportedAa[cur + 1])
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    when {
                                        focused -> CombatColors.CyanNeon.copy(alpha = 0.42f)
                                        selected -> CombatColors.CyanNeon.copy(alpha = 0.22f)
                                        !supported -> CombatColors.PanelCard.copy(alpha = 0.45f)
                                        else -> CombatColors.PanelCard
                                    }
                                )
                                .border(
                                    width = if (focused) 2.5.dp else if (selected) 1.5.dp else 1.dp,
                                    color = when {
                                        focused -> Color.White
                                        selected -> CombatColors.CyanNeon
                                        !supported -> Color.White.copy(alpha = 0.06f)
                                        else -> Color.White.copy(alpha = 0.14f)
                                    },
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clickable(enabled = supported) { onSelectAntiAliasing(mode) }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("gfx_aa_${mode.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = mode.label,
                                    color = when {
                                        selected -> Color.White
                                        !supported -> CombatColors.SlateMuted.copy(alpha = 0.5f)
                                        else -> CombatColors.SlateText
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                if (mode.msaaSamples > 0) {
                                    Text(
                                        text = if (supported) "MSAA" else "Indisp.",
                                        color = if (selected) CombatColors.CyanNeon else CombatColors.SlateMuted.copy(alpha = if (supported) 0.85f else 0.45f),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live summary specs + FPS counter toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CombatColors.PanelCard)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GfxSpecChip("Alcance", "${(settings.quality.drawDistScale * 100).toInt()}%")
                GfxSpecChip("Luzes", "${settings.quality.maxTunnelLights}")
                GfxSpecChip("Espelho", "${settings.quality.mirrorWidth}px")
                GfxSpecChip("Clima", "${settings.quality.maxWeatherFlakes}")
            }

            var fpsFocused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .onFocusChanged { fpsFocused = it.isFocused }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)
                        ) {
                            onToggleShowFps()
                            true
                        } else false
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            fpsFocused -> CombatColors.EmeraldGo.copy(alpha = 0.28f)
                            settings.showFps -> CombatColors.EmeraldGo.copy(alpha = 0.14f)
                            else -> CombatColors.PanelCard
                        }
                    )
                    .border(
                        width = if (fpsFocused) 2.5.dp else 1.dp,
                        color = when {
                            fpsFocused -> Color.White
                            settings.showFps -> CombatColors.EmeraldGo.copy(alpha = 0.45f)
                            else -> Color.White.copy(alpha = 0.12f)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable(onClick = onToggleShowFps)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("gfx_show_fps_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = if (settings.showFps) CombatColors.EmeraldGo else CombatColors.SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Mostrar contador de FPS",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Text(
                    text = if (settings.showFps) "ON" else "OFF",
                    color = if (settings.showFps) CombatColors.EmeraldGo else CombatColors.SlateMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Portrait Mode (Tela em Pé) toggle
            var portraitFocused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .onFocusChanged { portraitFocused = it.isFocused }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)
                        ) {
                            onTogglePortraitMode()
                            true
                        } else false
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            portraitFocused -> CombatColors.CyanNeon.copy(alpha = 0.28f)
                            settings.portraitMode -> CombatColors.CyanNeon.copy(alpha = 0.14f)
                            else -> CombatColors.PanelCard
                        }
                    )
                    .border(
                        width = if (portraitFocused) 2.5.dp else 1.dp,
                        color = when {
                            portraitFocused -> Color.White
                            settings.portraitMode -> CombatColors.CyanNeon.copy(alpha = 0.5f)
                            else -> Color.White.copy(alpha = 0.12f)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable(onClick = onTogglePortraitMode)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("gfx_portrait_mode_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenRotation,
                        contentDescription = null,
                        tint = if (settings.portraitMode) CombatColors.CyanNeon else CombatColors.SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Modo Retrato (Tela em Pé)",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (settings.portraitMode) "Vertical ativado" else "Horizontal (padrão)",
                            color = CombatColors.SlateMuted,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = if (settings.portraitMode) "ON" else "OFF",
                    color = if (settings.portraitMode) CombatColors.CyanNeon else CombatColors.SlateMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            var doneFocused by remember { mutableStateOf(false) }
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (doneFocused) Color(0xFFFFD54F) else CombatColors.AmberGold,
                    contentColor = CombatColors.DeepSpace
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .onFocusChanged { doneFocused = it.isFocused }
                    .border(
                        width = if (doneFocused) 2.5.dp else 0.dp,
                        color = if (doneFocused) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .testTag("gfx_done_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "APLICAR & FECHAR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun GfxSpecChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = CombatColors.SlateMuted,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp
        )
        Text(
            text = value,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}
