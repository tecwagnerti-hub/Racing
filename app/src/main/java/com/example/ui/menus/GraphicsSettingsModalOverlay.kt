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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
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
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xEB05080F),
                        Color(0xBA060A12),
                        Color(0x6605080F),
                        Color(0x3805080F)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .clickable(onClick = onDismiss)
            .testTag("graphics_settings_modal"),
        contentAlignment = Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xE8070B12), Color(0xB80A1019))
                    ),
                    RoundedCornerShape(2.dp)
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                .clickable(enabled = false, onClick = {})
        ) {
            // Top bar matching PauseModalOverlay SETTINGS layer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 12.dp)
                    .testTag("graphics_close_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Fechar configurações gráficas",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GRÁFICOS & PERFORMANCE",
                        color = Color(0xFFF8FAFC),
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (currentFps > 0) "TAXA ATUAL: $currentFps FPS" else "AJUSTE AO SEU APARELHO",
                        color = if (currentFps > 0) CombatColors.EmeraldGo else Color(0xFF94A3B8),
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        letterSpacing = 1.2.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(2.dp)
                        .background(CombatColors.AmberGold)
                )
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quality presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "NÍVEL GRÁFICO",
                        color = CombatColors.AmberGold,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        letterSpacing = 1.4.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GraphicsQuality.entries.forEach { preset ->
                            val selected = settings.quality == preset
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
                                    .background(
                                        when {
                                            selected -> if (focused) Color.White else Color(0xFFF1F5F9)
                                            focused -> Color(0xB81E293B)
                                            else -> Color(0x66090E17)
                                        },
                                        RoundedCornerShape(2.dp)
                                    )
                                    .border(
                                        width = if (focused && !selected) 1.5.dp else 1.dp,
                                        color = if (focused) Color.White else if (selected) CombatColors.AmberGold else Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(2.dp)
                                    )
                                    .clickable { onSelectQuality(preset) }
                                    .testTag("gfx_quality_${preset.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(3.dp)
                                            .fillMaxHeight()
                                            .background(CombatColors.AmberGold)
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = preset.label.uppercase(),
                                        color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        letterSpacing = 1.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(preset.resolutionScale * 100).toInt()}%",
                                        color = if (selected) Color(0xFF475569) else Color(0xFF94A3B8),
                                        fontFamily = OrbitronFamily,
                                        fontSize = 7.5.sp
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = settings.quality.subtitle,
                        color = Color(0xFF94A3B8),
                        fontFamily = InterFamily,
                        fontSize = 10.5.sp
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                // Anti-Aliasing selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ANTI-SERRILHADO",
                        color = Color(0xFF94A3B8),
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        letterSpacing = 1.4.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                    .background(
                                        when {
                                            selected -> if (focused) Color.White else Color(0xFFF1F5F9)
                                            focused -> Color(0xB81E293B)
                                            !supported -> Color(0x33090E17)
                                            else -> Color(0x66090E17)
                                        },
                                        RoundedCornerShape(2.dp)
                                    )
                                    .border(
                                        width = if (focused && !selected) 1.5.dp else 1.dp,
                                        color = when {
                                            focused -> Color.White
                                            selected -> CombatColors.AmberGold
                                            !supported -> Color.White.copy(alpha = 0.05f)
                                            else -> Color.White.copy(alpha = 0.12f)
                                        },
                                        shape = RoundedCornerShape(2.dp)
                                    )
                                    .clickable(enabled = supported) { onSelectAntiAliasing(mode) }
                                    .testTag("gfx_aa_${mode.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(3.dp)
                                            .fillMaxHeight()
                                            .background(CombatColors.AmberGold)
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = mode.label.uppercase(),
                                        color = when {
                                            selected -> Color(0xFF070B11)
                                            !supported -> Color(0xFF64748B).copy(alpha = 0.55f)
                                            else -> Color(0xFFF8FAFC)
                                        },
                                        fontFamily = OrbitronFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        maxLines = 1
                                    )
                                    if (mode.msaaSamples > 0) {
                                        Text(
                                            text = if (supported) "MSAA" else "INDISP.",
                                            color = if (selected) Color(0xFF475569) else Color(0xFF64748B),
                                            fontFamily = OrbitronFamily,
                                            fontSize = 7.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Live summary specs hairline strip
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GfxSpecChip("ALCANCE", "${(settings.quality.drawDistScale * 100).toInt()}%")
                    GfxSpecChip("LUZES", "${settings.quality.maxTunnelLights}")
                    GfxSpecChip("ESPELHO", "${settings.quality.mirrorWidth}px")
                    GfxSpecChip("CLIMA", "${settings.quality.maxWeatherFlakes}")
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

            // Clean key–value toggle rows (matching PauseSettingRow)
            GfxModalSettingRow(
                label = "CONTADOR DE FPS",
                value = if (settings.showFps) "ON" else "OFF",
                active = settings.showFps,
                tag = "gfx_show_fps_toggle",
                onClick = onToggleShowFps
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            GfxModalSettingRow(
                label = "MODO RETRATO (TELA EM PÉ)",
                value = if (settings.portraitMode) "ON" else "OFF",
                active = settings.portraitMode,
                tag = "gfx_portrait_mode_toggle",
                onClick = onTogglePortraitMode
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

            // Stark off-white GRID 2 primary confirm strip
            var doneFocused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .onFocusChanged { doneFocused = it.isFocused }
                    .background(if (doneFocused) Color.White else Color(0xFFF1F5F9))
                    .clickable(onClick = onDismiss)
                    .testTag("gfx_done_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(CombatColors.AmberGold)
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "APLICAR & FECHAR",
                        color = Color(0xFF070B11),
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 2.sp
                    )
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color(0xFF070B11),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GfxModalSettingRow(
    label: String,
    value: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown &&
                    (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)
                ) {
                    onClick()
                    true
                } else false
            }
            .background(if (focused) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (focused) Color.White else Color(0xFFCBD5E1),
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            letterSpacing = 1.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = if (active) CombatColors.AmberGold else Color(0xFF64748B),
            fontFamily = OrbitronFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun GfxSpecChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            color = Color(0xFF64748B),
            fontFamily = OrbitronFamily,
            fontSize = 7.sp,
            letterSpacing = 1.sp
        )
        Text(
            text = value,
            color = Color(0xFFF8FAFC),
            fontFamily = RajdhaniFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
