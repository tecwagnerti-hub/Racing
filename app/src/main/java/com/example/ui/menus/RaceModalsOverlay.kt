package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.CareerMissions
import com.example.combatroad.game.SplitScreenHelper
import com.example.combatroad.game.TournamentManager
import com.example.combatroad.model.*
import com.example.combatroad.viewmodel.CareerStageResultInfo
import com.example.ui.hud.CareerMedalBadge
import com.example.ui.hud.CountryFlagChip
import com.example.ui.hud.formatRaceTime
import com.example.ui.theme.AaaCardShape
import com.example.ui.theme.AaaCompactShape
import com.example.ui.theme.AaaPrimaryButton
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.chamferShape
import kotlin.math.max

@Composable
fun PauseModalOverlay(
    cameraMode: CameraMode,
    muted: Boolean,
    musicMuted: Boolean,
    musicVolume: Float = 0.88f,
    sfxVolume: Float = 0.96f,
    touchMode: TouchControlMode,
    autoAccelerate: Boolean,
    rearviewEnabled: Boolean,
    vibrationEnabled: Boolean = true,
    isSplitScreen: Boolean,
    graphicsSummary: String = "Alto · FXAA",
    powerUpSfxPack: PowerUpSfxPack = PowerUpSfxPack.CINEMA,
    collisionSfxPack: CollisionSfxPack = CollisionSfxPack.CINEMA,
    onCycleCamera: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleMusicMute: () -> Unit,
    onMusicVolumeChange: (Float) -> Unit = {},
    onSfxVolumeChange: (Float) -> Unit = {},
    onCyclePowerUpPack: () -> Unit = {},
    onCycleCollisionPack: () -> Unit = {},
    onCycleTouchMode: () -> Unit,
    onToggleAutoAccelerate: () -> Unit,
    onToggleRearview: () -> Unit,
    onToggleVibration: () -> Unit = {},
    onOpenGraphics: () -> Unit = {},
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onBackToHub: () -> Unit,
    modifier: Modifier = Modifier,
    isLanMode: Boolean = false,
    isLanHost: Boolean = false,
    pausedByName: String? = null,
    onDisbandLanRoom: () -> Unit = {},
    onLeaveLanRace: () -> Unit = {}
) {
    BackHandler(onBack = onResume)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xD803060C))
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("pause_modal_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .aaaCarbonGlassPanel(
                    accent = CombatColors.AmberGold,
                    shape = AaaCardShape,
                    baseAlpha = 0.94f,
                    borderWidth = 1.6.dp,
                    showTopAccentBar = true,
                    showCornerTicks = true
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                            .background(CombatColors.AmberGold.copy(alpha = 0.18f), chamferShape(7f))
                            .border(1.2.dp, CombatColors.AmberGold.copy(alpha = 0.7f), chamferShape(7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Pause,
                            contentDescription = null,
                            tint = CombatColors.AmberGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            "PAUSADO",
                            color = Color.White,
                            fontFamily = RajdhaniFamily,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "TELEMETRIA & AJUSTES",
                            color = CombatColors.AmberGold.copy(alpha = 0.85f),
                            fontFamily = OrbitronFamily,
                            fontSize = 7.5.sp,
                            letterSpacing = 1.2.sp
                        )
                    }
                }
                IconButton(onClick = onResume) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Continuar corrida",
                        tint = CombatColors.SlateText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (isLanMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CombatColors.CyanNeon.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = CombatColors.CyanNeon, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (!pausedByName.isNullOrBlank()) {
                            "Pausado para todos por $pausedByName"
                        } else {
                            "Corrida pausada para todos na Rede Local"
                        },
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Compact Quick Settings Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PauseSettingTile(
                    icon = Icons.Filled.CameraAlt,
                    label = "Câmera",
                    value = cameraMode.label,
                    active = true,
                    accent = CombatColors.CyanNeon,
                    modifier = Modifier.weight(1f),
                    onClick = onCycleCamera
                )
                PauseSettingTile(
                    icon = when (touchMode) {
                        TouchControlMode.TOUCH -> Icons.Filled.TouchApp
                        TouchControlMode.JOYSTICK -> Icons.Filled.SportsEsports
                        TouchControlMode.TILT -> Icons.Filled.ScreenRotation
                    },
                    label = "Controle",
                    value = touchMode.label,
                    active = true,
                    accent = CombatColors.EmeraldGo,
                    modifier = Modifier.weight(1f),
                    onClick = onCycleTouchMode
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PauseSettingTile(
                    icon = Icons.Filled.Speed,
                    label = "Auto-Acel",
                    value = if (autoAccelerate) "On" else "Off",
                    active = autoAccelerate,
                    accent = CombatColors.EmeraldGo,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleAutoAccelerate
                )
                PauseSettingTile(
                    icon = Icons.Filled.Vibration,
                    label = "Vibração",
                    value = if (vibrationEnabled) "On" else "Off",
                    active = vibrationEnabled,
                    accent = CombatColors.AmberGold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pause_vibration_toggle"),
                    onClick = onToggleVibration
                )
                if (!isSplitScreen) {
                    PauseSettingTile(
                        icon = Icons.Filled.Visibility,
                        label = "Retrovisor",
                        value = if (rearviewEnabled) "On" else "Off",
                        active = rearviewEnabled,
                        accent = CombatColors.CyanNeon,
                        modifier = Modifier.weight(1f),
                        onClick = onToggleRearview
                    )
                }
            }

            PauseSettingTile(
                icon = Icons.Filled.Tune,
                label = "Gráficos & Anti-Serrilhado",
                value = graphicsSummary,
                active = true,
                accent = CombatColors.PurpleCareer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pause_graphics_button"),
                onClick = onOpenGraphics
            )

            // Combined Audio Card (2 compact inline rows)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .aaaCarbonGlassPanel(
                        accent = CombatColors.CyanNeon,
                        shape = AaaCompactShape,
                        baseAlpha = 0.80f,
                        borderWidth = 1.dp,
                        carbonAlpha = 0.025f,
                        showCornerTicks = false
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                PauseAudioRow(
                    icon = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    label = "Efeitos",
                    muted = muted,
                    volume = sfxVolume,
                    accent = CombatColors.EmeraldGo,
                    sliderTag = "pause_sfx_slider",
                    onToggleMute = onToggleMute,
                    onVolumeChange = onSfxVolumeChange
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(horizontal = 10.dp))
                PauseAudioRow(
                    icon = if (musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                    label = "Música",
                    muted = musicMuted,
                    volume = musicVolume,
                    accent = CombatColors.AmberLight,
                    sliderTag = "pause_music_slider",
                    onToggleMute = onToggleMusicMute,
                    onVolumeChange = onMusicVolumeChange
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PauseSettingTile(
                    icon = Icons.Filled.AutoAwesome,
                    label = "Power-Ups",
                    value = powerUpSfxPack.label,
                    active = powerUpSfxPack != PowerUpSfxPack.OFF,
                    accent = CombatColors.CyanNeon,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pause_powerup_sfx_pack"),
                    onClick = onCyclePowerUpPack
                )
                PauseSettingTile(
                    icon = Icons.Filled.CarCrash,
                    label = "Colisões",
                    value = collisionSfxPack.label,
                    active = collisionSfxPack != CollisionSfxPack.OFF,
                    accent = CombatColors.AmberGold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pause_collision_sfx_pack"),
                    onClick = onCycleCollisionPack
                )
            }

            // Primary & Secondary Actions
            var resumeFocused by remember { mutableStateOf(false) }
            val resumeFocusReq = remember { androidx.compose.ui.focus.FocusRequester() }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(80L)
                runCatching { resumeFocusReq.requestFocus() }
            }
            AaaPrimaryButton(
                text = "CONTINUAR CORRIDA",
                icon = Icons.Filled.PlayArrow,
                accent = if (resumeFocused) Color(0xFFFFD54F) else CombatColors.AmberGold,
                tag = "pause_resume_button",
                onClick = onResume,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(resumeFocusReq)
                    .onFocusChanged { resumeFocused = it.isFocused }
            )

            if (isLanMode) {
                if (isLanHost) {
                    OutlinedButton(
                        onClick = onDisbandLanRoom,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pause_lan_disband_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = CombatColors.RoseAlert, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("DESFAZER SALA (ENCERRAR PARA TODOS)", color = CombatColors.RoseAlert, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    OutlinedButton(
                        onClick = onLeaveLanRace,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pause_lan_leave_button")
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SAIR (IA ASSUME MEU CARRO)", color = CombatColors.AmberGold, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRestart,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_restart_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = CombatColors.CyanNeon, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("REINICIAR", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onBackToHub,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_hub_button")
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, tint = CombatColors.SlateMuted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SAIR", color = CombatColors.SlateText, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseAudioRow(
    icon: ImageVector,
    label: String,
    muted: Boolean,
    volume: Float,
    accent: Color,
    sliderTag: String,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    var rowFocused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { rowFocused = it.hasFocus }
            .onPreviewKeyEvent { ev ->
                if (ev.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                    when (ev.key) {
                        androidx.compose.ui.input.key.Key.DirectionLeft -> {
                            onVolumeChange((volume - 0.08f).coerceIn(0f, 1.2f))
                            true
                        }
                        androidx.compose.ui.input.key.Key.DirectionRight -> {
                            onVolumeChange((volume + 0.08f).coerceIn(0f, 1.2f))
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .clip(RoundedCornerShape(10.dp))
            .background(if (rowFocused) accent.copy(alpha = 0.14f) else Color.Transparent)
            .border(
                width = if (rowFocused) 2.dp else 0.dp,
                color = if (rowFocused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onToggleMute) {
            Icon(
                icon,
                contentDescription = if (muted) "Ativar $label" else "Silenciar $label",
                tint = if (muted) CombatColors.SlateMuted else accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            label,
            color = if (muted) CombatColors.SlateMuted else Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 48.dp)
        )
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1.2f,
            colors = SliderDefaults.colors(
                thumbColor = if (muted) CombatColors.SlateMuted else accent,
                activeTrackColor = if (muted) CombatColors.SlateMuted else accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(sliderTag)
        )
        Text(
            if (muted) "0%" else "${(volume * 100f).toInt()}%",
            color = if (muted) CombatColors.SlateMuted else accent,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(end = 8.dp).widthIn(min = 34.dp)
        )
    }
}

@Composable
private fun PauseSettingTile(
    icon: ImageVector,
    label: String,
    value: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(AaaCompactShape)
            .background(
                when {
                    focused -> accent.copy(alpha = 0.30f)
                    active -> accent.copy(alpha = 0.14f)
                    else -> Color(0xFF0E1420)
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    active -> accent.copy(alpha = 0.52f)
                    else -> Color.White.copy(alpha = 0.14f)
                },
                shape = AaaCompactShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) accent else CombatColors.SlateMuted, modifier = Modifier.size(16.dp))
            Text(
                label,
                color = Color.White,
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            value,
            color = if (active) accent else CombatColors.SlateMuted,
            fontFamily = OrbitronFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FinishCelebrationOverlay(
    hud: HudSnapshot,
    trackName: String,
    onSkipToResults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVictory = hud.rank == 1
    val isPodium = hud.rank <= 3
    val finishTimeShown = if (hud.localFinishTime > 0f) hud.localFinishTime else hud.raceTime

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(20.dp)
            .testTag("finish_celebration_overlay")
    ) {
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(
                        if (isVictory) CombatColors.AmberGold else if (isPodium) CombatColors.CyanNeon else CombatColors.DeepSpace,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$trackName · BANDEIRA QUADRICULADA",
                    color = if (isVictory || isPodium) CombatColors.DeepSpace else Color.White,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Text(
                text = when {
                    hud.isSplitScreen -> "TELA DIVIDIDA FINALIZADA!"
                    isVictory -> "1° LUGAR · VITÓRIA!"
                    isPodium -> "PÓDIO · ${hud.rank}° LUGAR!"
                    else -> "FINALIZOU EM ${hud.rank}°"
                },
                color = Color.White,
                style = MaterialTheme.typography.displayMedium
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(CombatColors.DeepSpace.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                    .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                BonusMiniChip("TEMPO", formatRaceTime(finishTimeShown), Color.White)
                BonusMiniChip(
                    "MELHOR VOLTA",
                    if (hud.bestLapTime > 0f) formatRaceTime(hud.bestLapTime) else "--:--.-",
                    CombatColors.CyanNeon
                )
                if (hud.localTopSpeedKmh > 0) {
                    BonusMiniChip("MÁX", "${hud.localTopSpeedKmh} km/h", CombatColors.AmberLight)
                }
                BonusMiniChip("FÃS", "+${hud.fanScore}", CombatColors.AmberGold)
                if (hud.localKills > 0) {
                    BonusMiniChip("KOs", "${hud.localKills}", CombatColors.RoseAlert)
                }
            }
        }

        Button(
            onClick = onSkipToResults,
            colors = ButtonDefaults.buttonColors(
                containerColor = CombatColors.AmberGold,
                contentColor = CombatColors.DeepSpace
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .height(48.dp)
                .testTag("skip_celebration_button")
        ) {
            Text(
                text = "VER TELEMETRIA & PLACAR (${max(1, hud.finishCountdown)}s)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        }
    }
}

private enum class ResultsTab { STANDINGS, TELEMETRY }

@Composable
fun ResultsModalOverlay(
    hud: HudSnapshot,
    trackName: String,
    raceMode: RaceMode,
    earnedCareerPoints: Int,
    newlyUnlockedCarNames: List<String>,
    careerStageResult: CareerStageResultInfo?,
    nextCareerTrackName: String?,
    tournament: TournamentState?,
    onNextCupStage: () -> Unit,
    onNextCareerStage: () -> Unit,
    onRestart: () -> Unit,
    onBackToHub: () -> Unit,
    modifier: Modifier = Modifier,
    bonusBreakdown: RaceBonusBreakdown? = null,
    isLanHost: Boolean = false,
    onReturnLanToLobby: () -> Unit = {},
    onLeaveLanRoom: () -> Unit = {}
) {
    BackHandler(onBack = onBackToHub)

    val isSplit = hud.isSplitScreen || raceMode == RaceMode.SPLIT
    val playerCupRank = tournament?.standings?.indexOfFirst { it.isPlayer }?.plus(1) ?: 0
    val stageNum = tournament?.let { if (it.completed) it.trackIds.size else it.stageIndex } ?: 0

    var activeTab by remember { mutableStateOf(ResultsTab.STANDINGS) }
    val defaultRacerId = remember(hud.results) {
        hud.results.firstOrNull { it.isPlayer && it.playerIndex == 0 }?.id
            ?: hud.results.firstOrNull { it.isPlayer }?.id
            ?: hud.results.firstOrNull()?.id
    }
    var selectedRacerId by remember(defaultRacerId) { mutableStateOf(defaultRacerId) }
    val selectedRacer = hud.results.firstOrNull { it.id == selectedRacerId } ?: hud.results.firstOrNull()

    // Compute leader reference time and interesting race awards
    val leaderFinishTime = remember(hud.results) {
        hud.results.firstOrNull { it.finished && it.finishTime > 0f }?.finishTime ?: 0f
    }
    val fastestLapEntry = remember(hud.results) {
        hud.results.filter { it.bestLapTime > 0f }.minByOrNull { it.bestLapTime }
    }
    val topSpeedEntry = remember(hud.results) {
        hud.results.filter { it.topSpeedKmh > 0 }.maxByOrNull { it.topSpeedKmh }
    }
    val topAggressorEntry = remember(hud.results) {
        hud.results.filter { it.kills > 0 || it.weaponHits > 0 }
            .maxByOrNull { it.kills * 100 + it.weaponHits }
    }
    val driftKingEntry = remember(hud.results) {
        hud.results.filter { it.totalDriftTime >= 1.0f }.maxByOrNull { it.totalDriftTime }
    }
    val bestGlobalLap = fastestLapEntry?.bestLapTime ?: hud.bestLapTime

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xE6040814))
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("results_modal_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1080.dp)
                .fillMaxSize()
                .background(CombatColors.DeepSpace, RoundedCornerShape(20.dp))
                .border(2.dp, CombatColors.CyanNeon.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(
                                if (hud.rank <= 3) CombatColors.AmberGold else CombatColors.PanelCard,
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Resultado",
                            tint = if (hud.rank <= 3) CombatColors.DeepSpace else CombatColors.CyanNeon
                        )
                    }
                    Column {
                        if (tournament != null) {
                            Text(
                                text = "${tournament.cupName} · ETAPA $stageNum/${tournament.trackIds.size}",
                                color = CombatColors.CyanNeon,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Text(
                            text = when {
                                tournament?.completed == true -> if (playerCupRank == 1) "CAMPEÃO DA COPA!" else "COPA ENCERRADA · ${playerCupRank}°"
                                isSplit -> "TELA DIVIDIDA FINALIZADA!"
                                hud.rank == 1 -> "VITÓRIA ABSOLUTA!"
                                hud.rank <= 3 -> "PÓDIO CONQUISTADO (${hud.rank}°)"
                                else -> "FIM DE CORRIDA · ${hud.rank}° LUGAR"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$trackName · ${hud.totalRacers} Pilotos",
                            color = CombatColors.SlateMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 11.sp
                        )
                    }
                }

                val awardsPoints = raceMode == RaceMode.CAREER || raceMode == RaceMode.STREET
                val shownTime = if (hud.localFinishTime > 0f) hud.localFinishTime else hud.raceTime
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ResultStatCol("TEMPO", formatRaceTime(shownTime), Color.White)
                    ResultStatCol("MELHOR VOLTA", if (hud.bestLapTime > 0f) formatRaceTime(hud.bestLapTime) else "--:--.-", CombatColors.CyanNeon)
                    if (awardsPoints) {
                        ResultStatCol("CARREIRA", "+$earnedCareerPoints PTS", CombatColors.AmberGold)
                    } else {
                        ResultStatCol("FÃS / PTS", "+${hud.fanScore}", CombatColors.AmberGold)
                    }
                }
            }

            // Tab Switcher + Compact Race Awards Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResultsTabButton(
                        label = "PLACAR",
                        selected = activeTab == ResultsTab.STANDINGS,
                        accent = CombatColors.AmberGold,
                        testTag = "results_tab_standings",
                        onClick = { activeTab = ResultsTab.STANDINGS }
                    )
                    ResultsTabButton(
                        label = "VOLTAS & DADOS",
                        selected = activeTab == ResultsTab.TELEMETRY,
                        accent = CombatColors.CyanNeon,
                        testTag = "results_tab_telemetry",
                        onClick = { activeTab = ResultsTab.TELEMETRY }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    fastestLapEntry?.let {
                        BonusMiniChip("RECORDE", "${it.name.take(8)} ${formatRaceTime(it.bestLapTime)}", CombatColors.CyanNeon)
                    }
                    topSpeedEntry?.let {
                        BonusMiniChip("VEL. MÁX", "${it.topSpeedKmh} km/h", CombatColors.AmberLight)
                    }
                    topAggressorEntry?.let {
                        val txt = if (it.kills > 0) "${it.kills} KO" else "${it.weaponHits} hits"
                        BonusMiniChip("COMBATE", "${it.name.take(8)} $txt", CombatColors.RoseAlert)
                    }
                }
            }

            val awardsPoints = raceMode == RaceMode.CAREER || raceMode == RaceMode.STREET
            // Race Stars & Bonus Breakdown Banner (Career / Street only)
            if (awardsPoints && (bonusBreakdown != null || earnedCareerPoints > 0 || newlyUnlockedCarNames.isNotEmpty() || careerStageResult != null)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CombatColors.PurpleCareer.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                        .border(1.dp, CombatColors.PurpleCareer.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (bonusBreakdown != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    for (s in 1..3) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = if (s <= bonusBreakdown.earnedStars) "Estrela conquistada" else "Estrela não conquistada",
                                            tint = if (s <= bonusBreakdown.earnedStars) Color(0xFFFACC15) else Color.White.copy(alpha = 0.2f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = bonusBreakdown.starReason,
                                        color = Color(0xFFFACC15),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            if (careerStageResult != null && careerStageResult.earnedMedal != CareerMedal.NONE) {
                                CareerMedalBadge(medal = careerStageResult.earnedMedal)
                            }
                            if (careerStageResult?.missionResult != null) {
                                Text(
                                    text = "${careerStageResult.missionResult.spec.title}: ${if (careerStageResult.missionResult.completed) "OK" else "PEND."}",
                                    color = if (careerStageResult.missionResult.completed) CombatColors.EmeraldGo else CombatColors.SlateText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (newlyUnlockedCarNames.isNotEmpty()) {
                            Text(
                                text = "FIGURINHA(S): ${newlyUnlockedCarNames.joinToString()}",
                                color = CombatColors.DeepSpace,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .background(CombatColors.AmberGold, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (bonusBreakdown != null && bonusBreakdown.totalPoints > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BonusMiniChip("BASE", "+${bonusBreakdown.baseRankPoints}", Color.White)
                            BonusMiniChip("ESTRELAS", "+${bonusBreakdown.starBonusPoints}", Color(0xFFFACC15))
                            if (bonusBreakdown.rivalBonusPoints > 0) BonusMiniChip("RIVAL", "+${bonusBreakdown.rivalBonusPoints}", CombatColors.CyanNeon)
                            if (bonusBreakdown.medalBonusPoints > 0) BonusMiniChip("MEDALHA", "+${bonusBreakdown.medalBonusPoints}", CombatColors.AmberGold)
                            if (bonusBreakdown.missionBonusPoints > 0) BonusMiniChip("MISSÃO", "+${bonusBreakdown.missionBonusPoints}", CombatColors.EmeraldGo)
                        }
                    }
                }
            }

            // Tab Body
            if (activeTab == ResultsTab.STANDINGS) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Rich Stage Standings
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                            .background(CombatColors.PanelDark, RoundedCornerShape(12.dp))
                            .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CLASSIFICAÇÃO FINAL", color = CombatColors.AmberLight, style = MaterialTheme.typography.labelMedium)
                            Text("Toque em um piloto para ver voltas", color = CombatColors.SlateMuted, fontSize = 9.5.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        // Column headers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("POS", color = CombatColors.SlateMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                            Spacer(Modifier.width(20.dp))
                            Text("PILOTO / CARRO", color = CombatColors.SlateMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                            Text("MELHOR VOLTA", color = CombatColors.SlateMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(74.dp))
                            Text("DIF.", color = CombatColors.SlateMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(62.dp))
                            Text("PTS / KO", color = CombatColors.SlateMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(62.dp))
                            Text(if (tournament != null) "COPA" else "TEMPO", color = CombatColors.SlateMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(68.dp))
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            itemsIndexed(hud.results) { _, r ->
                                val pAccent = Color(SplitScreenHelper.SPLIT_PLAYER_ACCENTS.getOrElse(r.playerIndex) { 0xFF22D3EE.toInt() })
                                val rankColor = when (r.rank) {
                                    1 -> CombatColors.AmberGold
                                    2 -> Color(0xFFE2E8F0)
                                    3 -> Color(0xFFF59E0B)
                                    else -> Color.White
                                }
                                val isFastestOverall = r.bestLapTime > 0f && bestGlobalLap > 0f && kotlin.math.abs(r.bestLapTime - bestGlobalLap) < 0.005f
                                val gapLabel = when {
                                    !r.finished -> "DNF ${r.progressPct}%"
                                    r.rank == 1 -> "LÍDER"
                                    leaderFinishTime > 0f && r.finishTime > leaderFinishTime -> "+%.2fs".format(r.finishTime - leaderFinishTime)
                                    else -> "--"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (r.isPlayer) pAccent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.03f))
                                        .border(
                                            width = if (r.isPlayer) 1.dp else 0.dp,
                                            color = if (r.isPlayer) pAccent.copy(alpha = 0.45f) else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedRacerId = r.id
                                            activeTab = ResultsTab.TELEMETRY
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        "${r.rank}°",
                                        color = rankColor,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.width(28.dp)
                                    )
                                    CountryFlagChip(r.countryCode)
                                    Column(modifier = Modifier.weight(1.2f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                r.name,
                                                color = Color.White,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (r.isPlayer) {
                                                Text(
                                                    "P${r.playerIndex + 1}",
                                                    color = CombatColors.DeepSpace,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier
                                                        .background(pAccent, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            r.carName,
                                            color = CombatColors.SlateMuted,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (r.bestLapTime > 0f) formatRaceTime(r.bestLapTime) else "--:--.-",
                                        color = if (isFastestOverall) Color(0xFFD8B4FE) else CombatColors.CyanNeon,
                                        fontWeight = if (isFastestOverall) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.width(74.dp)
                                    )
                                    Text(
                                        text = gapLabel,
                                        color = when {
                                            !r.finished -> CombatColors.RoseAlert
                                            r.rank == 1 -> CombatColors.EmeraldGo
                                            else -> CombatColors.SlateText
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(62.dp)
                                    )
                                    Text(
                                        text = "${r.fanScore} / ${r.kills}",
                                        color = CombatColors.AmberLight,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(62.dp)
                                    )
                                    Text(
                                        text = when {
                                            tournament != null -> "+${TournamentManager.getPointsForRank(r.rank)}"
                                            r.finished && r.finishTime > 0f -> formatRaceTime(r.finishTime)
                                            else -> "DNF"
                                        },
                                        color = if (r.finished) CombatColors.AmberGold else CombatColors.RoseAlert,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.width(68.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Cup Standings (when tournament active)
                    if (tournament != null) {
                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                                .background(CombatColors.PanelDark, RoundedCornerShape(12.dp))
                                .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Text("CLASSIFICAÇÃO DA COPA", color = CombatColors.CyanNeon, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                itemsIndexed(tournament.standings) { idx, d ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (d.isPlayer) CombatColors.CyanNeon.copy(alpha = 0.16f) else Color.Transparent,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("${idx + 1}°", color = Color.White, style = MaterialTheme.typography.titleMedium, fontSize = 13.sp, modifier = Modifier.width(28.dp))
                                        CountryFlagChip(d.countryCode)
                                        Text(d.name, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("+${d.lastStagePoints}", color = CombatColors.EmeraldGo, style = MaterialTheme.typography.labelSmall)
                                        Text("${d.points} pts", color = CombatColors.AmberGold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // TELEMETRY & LAPS TAB
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Racer selector strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        hud.results.take(6).forEach { r ->
                            val selected = r.id == selectedRacer?.id
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) CombatColors.CyanNeon else CombatColors.PanelCard)
                                    .border(1.dp, if (selected) CombatColors.CyanNeon else Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                                    .clickable { selectedRacerId = r.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${r.rank}° ${r.name.take(10)}",
                                    color = if (selected) CombatColors.DeepSpace else Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Left: Per-lap split breakdown
                        Column(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                                .background(CombatColors.PanelDark, RoundedCornerShape(12.dp))
                                .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "TEMPOS POR VOLTA · ${selectedRacer?.name ?: "-"}",
                                color = CombatColors.CyanNeon,
                                style = MaterialTheme.typography.labelMedium
                            )
                            val laps = selectedRacer?.lapTimes ?: emptyList()
                            val myBestLap = laps.minOrNull() ?: selectedRacer?.bestLapTime ?: 0f
                            val avgLap = if (laps.isNotEmpty()) laps.average().toFloat() else 0f
                            if (laps.isEmpty()) {
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (selectedRacer?.finished == true && selectedRacer.finishTime > 0f) {
                                            "Tempo total: ${formatRaceTime(selectedRacer.finishTime)}"
                                        } else {
                                            "Nenhuma volta completa registrada"
                                        },
                                        color = CombatColors.SlateMuted,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    itemsIndexed(laps) { idx, lapSec ->
                                        val isBest = myBestLap > 0f && kotlin.math.abs(lapSec - myBestLap) < 0.005f
                                        val isRecord = bestGlobalLap > 0f && kotlin.math.abs(lapSec - bestGlobalLap) < 0.005f
                                        val delta = if (myBestLap > 0f) lapSec - myBestLap else 0f
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    when {
                                                        isRecord -> Color(0xFF7E22CE).copy(alpha = 0.25f)
                                                        isBest -> CombatColors.CyanNeon.copy(alpha = 0.16f)
                                                        else -> Color.White.copy(alpha = 0.04f)
                                                    },
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .border(
                                                    width = if (isBest) 1.dp else 0.dp,
                                                    color = if (isRecord) Color(0xFFC084FC) else CombatColors.CyanNeon.copy(alpha = 0.55f),
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "VOLTA ${idx + 1}",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                                if (isRecord) {
                                                    Text(
                                                        "RECORDE",
                                                        color = Color(0xFFE9D5FF),
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .background(Color(0xFF7E22CE), RoundedCornerShape(4.dp))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                } else if (isBest) {
                                                    Text(
                                                        "MELHOR",
                                                        color = CombatColors.DeepSpace,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .background(CombatColors.CyanNeon, RoundedCornerShape(4.dp))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (isBest) "BASE" else "+%.2fs".format(delta),
                                                    color = if (isBest) CombatColors.EmeraldGo else CombatColors.SlateMuted,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = formatRaceTime(lapSec),
                                                    color = Color.White,
                                                    fontFamily = OrbitronFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (avgLap > 0f) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("MÉDIA POR VOLTA", color = CombatColors.SlateMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(formatRaceTime(avgLap), color = CombatColors.AmberLight, fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }
                        }

                        // Right: Telemetry stats grid & race highlights
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            selectedRacer?.let { r ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CombatColors.PanelDark, RoundedCornerShape(12.dp))
                                        .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "ESTATÍSTICAS · ${r.carName.uppercase()}",
                                        color = CombatColors.AmberLight,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        TelemetryStatBox("VEL. MÁXIMA", if (r.topSpeedKmh > 0) "${r.topSpeedKmh} km/h" else "--", CombatColors.CyanNeon, Modifier.weight(1f))
                                        TelemetryStatBox("PONTUAÇÃO", "${r.fanScore} pts", CombatColors.AmberGold, Modifier.weight(1f))
                                        TelemetryStatBox("DRIFT TOTAL", "%.1fs".format(r.totalDriftTime), Color(0xFF38BDF8), Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        TelemetryStatBox("NOCAUTES (KO)", "${r.kills}", CombatColors.RoseAlert, Modifier.weight(1f))
                                        TelemetryStatBox("ACERTOS", "${r.weaponHits}", CombatColors.EmeraldGo, Modifier.weight(1f))
                                        TelemetryStatBox("POWER-UPS", "${r.powerUpsUsed}", Color(0xFFC084FC), Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        TelemetryStatBox("DANO SOFRIDO", "${r.damageTaken} HP", Color(0xFFFB923C), Modifier.weight(1f))
                                        TelemetryStatBox("DESTRUIÇÕES", "${r.wrecks}", CombatColors.RoseAlert, Modifier.weight(1f))
                                        TelemetryStatBox("STATUS", if (r.finished) "${r.rank}° LUGAR" else "DNF ${r.progressPct}%", if (r.finished) CombatColors.EmeraldGo else CombatColors.RoseAlert, Modifier.weight(1f))
                                    }
                                }
                            }

                            // Race Highlights / Awards
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CombatColors.PanelDark, RoundedCornerShape(12.dp))
                                    .border(1.dp, Color(0xFFC084FC).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("DESTAQUES DA CORRIDA", color = Color(0xFFD8B4FE), style = MaterialTheme.typography.labelMedium)
                                HighlightAwardRow("Volta Mais Rápida", fastestLapEntry?.let { "${it.name} · ${formatRaceTime(it.bestLapTime)}" } ?: "--", CombatColors.CyanNeon)
                                HighlightAwardRow("Velocidade Máxima", topSpeedEntry?.let { "${it.name} · ${it.topSpeedKmh} km/h" } ?: "--", CombatColors.AmberGold)
                                HighlightAwardRow("Mais Agressivo", topAggressorEntry?.let { "${it.name} · ${it.kills} KO / ${it.weaponHits} acertos" } ?: "--", CombatColors.RoseAlert)
                                HighlightAwardRow("Rei do Drift", driftKingEntry?.let { "${it.name} · %.1fs".format(it.totalDriftTime) } ?: "--", Color(0xFF38BDF8))
                            }
                        }
                    }
                }
            }

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (raceMode == RaceMode.LAN) {
                    OutlinedButton(
                        onClick = onLeaveLanRoom,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("results_lan_leave_button")
                    ) {
                        Text(if (isLanHost) "ENCERRAR SALA" else "SAIR DA SALA", color = CombatColors.RoseAlert, style = MaterialTheme.typography.titleMedium)
                    }
                    if (isLanHost) {
                        Button(
                            onClick = onReturnLanToLobby,
                            colors = ButtonDefaults.buttonColors(containerColor = CombatColors.CyanNeon, contentColor = CombatColors.DeepSpace),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("results_lan_return_lobby_button")
                        ) {
                            Text("VOLTAR PARA A SALA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Text(
                            text = "Aguardando líder voltar para a sala...",
                            color = CombatColors.CyanNeon,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onBackToHub,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("results_hub_button")
                    ) {
                        Text("HUB DE MODOS", color = CombatColors.SlateText, style = MaterialTheme.typography.titleMedium)
                    }

                    if (tournament != null && !tournament.completed) {
                        if (raceMode == RaceMode.STREET) {
                            OutlinedButton(
                                onClick = onRestart,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("results_repeat_street_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = CombatColors.AmberGold)
                                Spacer(Modifier.width(4.dp))
                                Text("REPETIR PISTA", color = Color.White, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        Button(
                            onClick = onNextCupStage,
                            colors = ButtonDefaults.buttonColors(containerColor = CombatColors.CyanNeon, contentColor = CombatColors.DeepSpace),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("results_next_cup_button")
                        ) {
                            Text("PRÓXIMA ETAPA (${tournament.stageIndex + 1}/${tournament.trackIds.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    } else if (raceMode == RaceMode.CAREER && careerStageResult != null && CareerMissions.medalPassesTrack(careerStageResult.earnedMedal) && nextCareerTrackName != null) {
                        OutlinedButton(
                            onClick = onRestart,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("REPETIR PISTA", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = onNextCareerStage,
                            colors = ButtonDefaults.buttonColors(containerColor = CombatColors.AmberGold, contentColor = CombatColors.DeepSpace),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("results_next_career_button")
                        ) {
                            Text("ESCOLHER CARRO · ${nextCareerTrackName.uppercase()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Button(
                            onClick = onRestart,
                            colors = ButtonDefaults.buttonColors(containerColor = CombatColors.AmberGold, contentColor = CombatColors.DeepSpace),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("results_restart_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (tournament != null) "NOVA COPA" else "CORRER NOVAMENTE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else CombatColors.PanelCard)
            .border(1.2.dp, if (selected) accent else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) CombatColors.DeepSpace else Color.White,
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.5.sp,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun TelemetryStatBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(8.dp))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(label, color = CombatColors.SlateMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(value, color = color, fontFamily = OrbitronFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HighlightAwardRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(accent.copy(alpha = 0.08f), RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = CombatColors.SlateText, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BonusMiniChip(label: String, value: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(label, color = CombatColors.SlateText, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun ResultStatCol(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.End) {
        Text(label, color = CombatColors.SlateMuted, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
        Text(value, color = valueColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}
