package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.*
import com.example.ui.theme.AaaCompactShape
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.chamferShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun RacingHudOverlay(
    hud: HudSnapshot,
    builtTrack: BuiltTrack,
    trackSpec: TrackSpec,
    touchMode: TouchControlMode,
    autoAccelerate: Boolean,
    rearviewEnabled: Boolean,
    touchState: TouchControlState,
    onUpdateMirrorRect: (ScreenRectPx) -> Unit,
    onTapBlurBag: (normX: Float, normY: Float) -> Boolean,
    onSelectPowerUpSlot: (Int) -> Unit,
    onFirePowerUp: (backward: Boolean?) -> Unit,
    onDropPowerUp: () -> Unit,
    onCycleSlot: () -> Unit,
    onCycleSlotDir: (direction: Int) -> Unit = { onCycleSlot() },
    onCycleCamera: () -> Unit,
    onTogglePause: () -> Unit,
    controlSettings: ControlSettings = ControlSettings(),
    onCalibrateHaptic: () -> Unit = {},
    isUsingGamepad: Boolean = false,
    modifier: Modifier = Modifier
) {
    DisposableEffect(rearviewEnabled) {
        if (!rearviewEnabled) {
            onUpdateMirrorRect(ScreenRectPx())
        }
        onDispose {
            onUpdateMirrorRect(ScreenRectPx())
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("racing_hud")
    ) {
        val isNarrow = maxWidth < 620.dp || maxHeight > maxWidth
        val showMinimap = !isNarrow || maxWidth >= 340.dp
        val mirrorWidth = if (isNarrow) (maxWidth * 0.44f).coerceIn(136.dp, 192.dp) else 252.dp
        val mirrorHeight = if (isNarrow) 46.dp else 54.dp
        val mirrorTopPad = if (isNarrow) 96.dp else 6.dp
        val minimapSize = if (isNarrow) 60.dp else 88.dp

        // 0. Blur-style peripheral speed lines, Nitro green/cyan warp glow & low-armor edge pulse
        if (hud.phase == GamePhase.PLAYING) {
            val hpRatio = if (hud.maxHp > 0f) (hud.hp / hud.maxHp).coerceIn(0f, 1f) else 1f
            val rawSpeedNorm = ((hud.speedKmh - 115f) / 205f).coerceIn(0f, 1.15f)
            val speedFactor = (rawSpeedNorm * 0.35f + rawSpeedNorm * rawSpeedNorm * 0.65f).coerceIn(0f, 1f)
            val showSpeedFx = hud.boostActive || speedFactor > 0.02f
            val showLowHp = hpRatio < 0.34f && !hud.wrecked
            if (showSpeedFx || showLowHp) {
                BlurSpeedAndDamageVfx(
                    boostActive = hud.boostActive,
                    speedFactor = speedFactor,
                    lowHpFactor = if (showLowHp) ((0.34f - hpRatio) / 0.34f).coerceIn(0f, 1f) else 0f,
                    phaseTime = hud.raceTime
                )
            }
        }

        // 1. Touch / Virtual / Tilt Controls Layer (auto-hidden while using gamepad/joystick; restored on screen touch)
        if (hud.phase == GamePhase.PLAYING && !isUsingGamepad) {
            when (touchMode) {
                TouchControlMode.TOUCH -> {
                    ScreenTouchZonesOverlay(
                        compact = isNarrow,
                        slots = hud.slots,
                        activeSlot = hud.activeSlot,
                        controlsLocked = hud.countdown > 0,
                        touchState = touchState,
                        testTagPrefix = "racing_touch_zones",
                        showBrakeControl = controlSettings.showBrakeControl,
                        showDriftControl = controlSettings.showDriftControl,
                        showPowerUpControls = controlSettings.showPowerUpControls,
                        onTapNormalized = onTapBlurBag,
                        onFirePowerUp = onFirePowerUp,
                        onCycleSlotDir = onCycleSlotDir,
                        onCalibrateHaptic = onCalibrateHaptic
                    )
                }
                TouchControlMode.JOYSTICK -> {
                    VirtualControlsOverlay(
                        slots = hud.slots,
                        activeSlot = hud.activeSlot,
                        autoAccelerate = autoAccelerate,
                        controlsLocked = hud.countdown > 0,
                        touchState = touchState,
                        onFirePowerUp = onFirePowerUp,
                        onDropPowerUp = onDropPowerUp,
                        onCycleSlot = onCycleSlot,
                        showPowerUpControls = controlSettings.showPowerUpControls,
                        showBrakeControl = controlSettings.showBrakeControl,
                        showDriftControl = controlSettings.showDriftControl
                    )
                }
                TouchControlMode.TILT -> {
                    TiltControlsOverlay(
                        slots = hud.slots,
                        activeSlot = hud.activeSlot,
                        autoAccelerate = autoAccelerate,
                        controlsLocked = hud.countdown > 0,
                        controlSettings = controlSettings,
                        touchState = touchState,
                        onFirePowerUp = onFirePowerUp,
                        onDropPowerUp = onDropPowerUp,
                        onCycleSlot = onCycleSlot,
                        onCycleSlotDir = onCycleSlotDir,
                        onCalibrateHaptic = onCalibrateHaptic
                    )
                }
            }
        }

        // 1a. Tactical SHUNT pulsing lock-on reticle & BOLT forward plasma crosshair
        if (hud.phase == GamePhase.PLAYING && !hud.wrecked) {
            CombatReticlesOverlay(
                lockedTarget = hud.lockedTarget,
                boltSight = hud.boltSight,
                raceTime = hud.raceTime
            )
        }

        // 1b. Persistent non-flickering floating player markers (Blur style, LAN/Split)
        if (hud.phase == GamePhase.PLAYING && hud.playerNameplates.isNotEmpty()) {
            PlayerNameplatesOverlay(nameplates = hud.playerNameplates)
        }

        // 2. Projected 3D Blur Bag Badges (Touch & Tilt — both now use swipe gestures + floating bags only)
        if ((touchMode == TouchControlMode.TOUCH || touchMode == TouchControlMode.TILT) &&
            hud.phase == GamePhase.PLAYING &&
            !isUsingGamepad &&
            controlSettings.showPowerUpControls
        ) {
            BlurBagOverlayTargets(
                slots = hud.slots,
                activeSlot = hud.activeSlot,
                onSelectSlot = onSelectPowerUpSlot,
                onFireActive = { onFirePowerUp(null) }
            )
        }

        // 3. Top-Left: Floating Speedometer / Curved Arched RPM Wing / Gear Badge [5]
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = if (isNarrow) 8.dp else 16.dp, top = if (isNarrow) 8.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            TopGearClusterCard(hud = hud, compact = isNarrow)

            hud.careerMission?.let { mission ->
                CareerMissionChip(mission = mission)
            }
        }

        // 4. Top-Center Stack: [Pause] [Borderless Mirror] [Camera] + Compact Segmented INTEGRITY bar + Amber Police Pill
        if (hud.phase == GamePhase.PLAYING) {
            val hpFrac = (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val threat = hud.incomingThreat
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (rearviewEnabled) mirrorTopPad else if (isNarrow) 96.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 4.dp else 8.dp)
                ) {
                    // Pause button directly to the LEFT of the mirror
                    if (!isUsingGamepad) {
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0x660F172A), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .testTag("hud_pause_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pausar Corrida",
                                tint = Color.White,
                                modifier = Modifier.size(if (isNarrow) 20.dp else 22.dp)
                            )
                        }
                    }

                    // Clean BORDERLESS floating trapezoid rearview mirror glass
                    if (rearviewEnabled) {
                        Box(
                            modifier = Modifier
                                .width(mirrorWidth)
                                .height(mirrorHeight)
                                .testTag("rearview_mirror_frame")
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    onUpdateMirrorRect(ScreenRectPx(b.left, b.top, b.width, b.height))
                                }
                        ) {
                            // Subtle interior corner warning triangles only when threat active
                            if (threat) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = "Alerta à esquerda",
                                    tint = Color(0xFFFFF1F2),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 10.dp, bottom = 5.dp)
                                        .size(16.dp)
                                        .background(Color(0xCCDC2626), RoundedCornerShape(4.dp))
                                        .padding(2.dp)
                                )
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = "Alerta à direita",
                                    tint = Color(0xFFFFF1F2),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 10.dp, bottom = 5.dp)
                                        .size(16.dp)
                                        .background(Color(0xCCDC2626), RoundedCornerShape(4.dp))
                                        .padding(2.dp)
                                )
                            }
                        }
                    }

                    // Camera switch button directly to the RIGHT of the mirror
                    if (!isUsingGamepad) {
                        IconButton(
                            onClick = onCycleCamera,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0x660F172A), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .testTag("hud_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Mudar Câmera",
                                tint = Color.White,
                                modifier = Modifier.size(if (isNarrow) 19.dp else 21.dp)
                            )
                        }
                    }
                }

                // Compact segmented cyan-to-emerald INTEGRITY bar right beneath the mirror
                IntegrityBarHud(
                    hpFrac = hpFrac,
                    width = if (isNarrow) 128.dp else 168.dp,
                    compact = isNarrow
                )

                // Compact glowing amber/orange police pursuit pill directly below Integrity
                if (hud.policeActive && hud.policeAlertInfo != null) {
                    PolicePursuitChip(alert = hud.policeAlertInfo, compact = isNarrow)
                }
            }
        }

        // 5. Top-Right: STABLE fixed-width tabular Rank / Lap / Time / Best + Minimap + Real Top-6 Leaderboard
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = if (isNarrow) 12.dp else 20.dp, top = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(if (isNarrow) 3.dp else 4.dp)
        ) {
            // Row 1: Fixed-width tabular numerals so Rank & TIME/BEST NEVER jump or clip when numbers change!
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 6.dp else 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Fixed-width Rank block
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(if (isNarrow) 56.dp else 76.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        OutlinedArcadeText(
                            text = "${hud.rank}",
                            fontSize = if (isNarrow) 26.sp else 36.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            strokeWidth = if (isNarrow) 6f else 8f
                        )
                        Column(
                            horizontalAlignment = Alignment.Start,
                            modifier = Modifier.padding(top = if (isNarrow) 2.dp else 3.dp)
                        ) {
                            OutlinedArcadeText(
                                text = "°",
                                fontSize = if (isNarrow) 12.sp else 15.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                strokeWidth = 5f
                            )
                            OutlinedArcadeText(
                                text = "/${hud.totalRacers}",
                                fontSize = if (isNarrow) 11.sp else 15.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                strokeWidth = 5f
                            )
                        }
                    }
                    OutlinedArcadeText(
                        text = if (hud.isPointToPoint) "${hud.routeProgressPct}%" else "LAP ${hud.lap}/${hud.totalLaps}",
                        fontSize = if (isNarrow) 9.sp else 12.sp,
                        color = if (!hud.isPointToPoint && hud.lap >= hud.totalLaps) Color(0xFFFF6B7A) else Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        strokeWidth = 4.5f
                    )
                }

                // Fixed-width TIME & BEST block (eliminates horizontal jitter & edge clipping)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier
                        .width(if (isNarrow) 92.dp else 120.dp)
                        .padding(top = if (isNarrow) 2.dp else 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedArcadeText(
                            text = "TIME",
                            fontSize = if (isNarrow) 8.5.sp else 10.5.sp,
                            color = Color(0xFFE2E8F0),
                            fontWeight = FontWeight.ExtraBold,
                            strokeWidth = 4f
                        )
                        OutlinedArcadeText(
                            text = formatRaceTime(hud.raceTime),
                            fontSize = if (isNarrow) 10.5.sp else 14.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            strokeWidth = 4.5f,
                            modifier = Modifier.width(if (isNarrow) 58.dp else 78.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End
                        )
                    }
                    if (hud.bestLapTime > 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedArcadeText(
                                text = "BEST",
                                fontSize = if (isNarrow) 8.5.sp else 10.5.sp,
                                color = Color(0xFFE2E8F0),
                                fontWeight = FontWeight.ExtraBold,
                                strokeWidth = 4f
                            )
                            OutlinedArcadeText(
                                text = formatRaceTime(hud.bestLapTime),
                                fontSize = if (isNarrow) 10.5.sp else 14.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                strokeWidth = 4.5f,
                                modifier = Modifier.width(if (isNarrow) 58.dp else 78.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.End
                            )
                        }
                    }
                }
            }

            // Row 2: Floating white-outlined Minimap + REAL live Top-6 Leaderboard with checkered flags!
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (showMinimap) {
                    TrackMinimapCanvas(
                        track = builtTrack,
                        racers = hud.minimapRacers,
                        accentHex = trackSpec.accentLightHex,
                        size = minimapSize
                    )
                }
                if (!isNarrow && hud.results.isNotEmpty()) {
                    ArcadeLeaderboardStrip(entries = hud.results.take(6))
                }
            }
        }

        // 6. Race Countdown (Pure floating outlined text — zero box obstructing the starting grid)
        if (hud.countdownLabel.isNotEmpty() && hud.phase == GamePhase.PLAYING) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 52.dp)
            ) {
                OutlinedArcadeText(
                    text = hud.countdownLabel,
                    fontSize = if (isNarrow) 46.sp else 58.sp,
                    color = if (hud.countdownLabel == "JÁ!" || hud.countdownLabel == "VALENDO!") CombatColors.EmeraldGo else CombatColors.AmberLight,
                    fontWeight = FontWeight.Black,
                    strokeWidth = if (isNarrow) 8f else 11f,
                    letterSpacing = 2.sp
                )
            }
        }

        // 6b. Compact translucent Lap Banner (clean single-line ribbon, never blocks track horizon)
        if (!hud.isPointToPoint && hud.phase == GamePhase.PLAYING && !hud.localFinished) {
            TopGearLapBanner(
                lap = hud.lap,
                totalLaps = hud.totalLaps,
                countdownActive = hud.countdown > 0,
                raceTime = hud.raceTime,
                isNarrow = isNarrow,
                topPad = when {
                    isNarrow && rearviewEnabled -> mirrorTopPad + mirrorHeight + if (hud.policeActive && hud.policeAlertInfo != null) 54.dp else 30.dp
                    isNarrow -> 132.dp
                    rearviewEnabled -> 102.dp + if (hud.policeActive && hud.policeAlertInfo != null) 24.dp else 0.dp
                    else -> 38.dp
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // 6c. Blur-style local post-finish waiting overlay (when local player finishes before others in multiplayer)
        if (hud.phase == GamePhase.PLAYING && hud.localFinished) {
            val isWin = hud.rank == 1
            val isPodium = hud.rank <= 3
            val accent = when {
                isWin -> CombatColors.AmberGold
                isPodium -> CombatColors.CyanNeon
                else -> Color(0xFFE2E8F0)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp, start = 16.dp, end = 16.dp)
                    .widthIn(max = 460.dp)
                    .background(CombatColors.DeepSpace.copy(alpha = 0.86f), RoundedCornerShape(16.dp))
                    .border(1.6.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("local_finished_wait_banner"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isWin) "VITÓRIA · 1° LUGAR" else "FINALIZADO · ${hud.rank}° LUGAR",
                        color = Color.White,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        letterSpacing = 1.sp
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TEMPO", color = CombatColors.SlateMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(
                            formatRaceTime(if (hud.localFinishTime > 0f) hud.localFinishTime else hud.raceTime),
                            color = Color.White,
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("MELHOR VOLTA", color = CombatColors.SlateMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (hud.bestLapTime > 0f) formatRaceTime(hud.bestLapTime) else "--:--.-",
                            color = CombatColors.CyanNeon,
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("PONTOS", color = CombatColors.SlateMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "+${hud.fanScore}",
                            color = CombatColors.AmberGold,
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                val waitLabel = if (hud.finishCountdown > 0) {
                    if (hud.finishCountdown <= 30) {
                        "AGUARDANDO PILOTOS · ENCERRANDO EM ${hud.finishCountdown}s"
                    } else {
                        val mins = hud.finishCountdown / 60
                        val secs = hud.finishCountdown % 60
                        "AGUARDANDO PILOTOS · %d:%02d".format(mins, secs)
                    }
                } else {
                    "AGUARDANDO DEMAIS PILOTOS..."
                }
                Text(
                    text = waitLabel,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
                val topLive = hud.results.take(3)
                if (topLive.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        topLive.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .background(
                                        if (entry.isPlayer) CombatColors.CyanNeon.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${entry.rank}°", color = CombatColors.AmberLight, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                                Text(entry.name, color = Color.White, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (entry.finished && entry.finishTime > 0f) formatRaceTime(entry.finishTime) else "${entry.progressPct}%",
                                    color = if (entry.finished) CombatColors.EmeraldGo else CombatColors.SlateMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Critical Driving Alerts + Slim Translucent Feedback Stack (compact spacing below mirror/integrity/police)
        if (hud.phase == GamePhase.PLAYING && !hud.localFinished && (hud.wrongWay || hud.wrecked || hud.missileWarning != null || hud.finishCountdown > 0 || hud.combatFeed.isNotEmpty())) {
            val policeExtra = if (hud.policeActive && hud.policeAlertInfo != null) 24.dp else 0.dp
            val alertTopPad = when {
                isNarrow && rearviewEnabled -> mirrorTopPad + mirrorHeight + 30.dp + policeExtra
                isNarrow -> 132.dp + policeExtra
                rearviewEnabled -> 100.dp + policeExtra
                else -> 38.dp + policeExtra
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = alertTopPad, start = 12.dp, end = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (hud.finishCountdown > 0) {
                    if (hud.finishCountdown <= 30) {
                        AlertBannerPill(
                            text = "ENCERRANDO EM ${hud.finishCountdown}s",
                            bg = CombatColors.CrimsonRed.copy(alpha = 0.44f),
                            fg = Color.White,
                            borderColor = CombatColors.CrimsonRed.copy(alpha = 0.85f)
                        )
                    } else {
                        val mins = hud.finishCountdown / 60
                        val secs = hud.finishCountdown % 60
                        AlertBannerPill(
                            text = "FINAL EM %d:%02d".format(mins, secs),
                            bg = CombatColors.AmberGold.copy(alpha = 0.34f),
                            fg = Color(0xFFFFF7ED),
                            borderColor = CombatColors.AmberGold.copy(alpha = 0.78f)
                        )
                    }
                }
                if (hud.wrongWay) {
                    AlertBannerPill(
                        text = "SENTIDO INVERTIDO",
                        bg = CombatColors.RoseAlert.copy(alpha = 0.42f),
                        fg = Color.White,
                        borderColor = CombatColors.RoseAlert.copy(alpha = 0.88f)
                    )
                }
                hud.missileWarning?.let { mw ->
                    BlurIncomingThreatStrip(
                        distanceMeters = mw.distance.roundToInt()
                    )
                }
                if (hud.combatFeed.isNotEmpty() && !hud.wrecked) {
                    BlurFeedbackStack(entries = hud.combatFeed)
                }
            }
        }

        // 9. Power-Up Weapon Bay (Bottom-Center in Joystick Mode only; Tilt mode uses floating 3D bags only)
        if (touchMode == TouchControlMode.JOYSTICK &&
            hud.phase == GamePhase.PLAYING &&
            !hud.localFinished &&
            controlSettings.showPowerUpControls
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
                    .aaaCarbonGlassPanel(
                        accent = CombatColors.CyanNeon,
                        shape = chamferShape(12f, topLeftBottomRightOnly = true),
                        baseAlpha = 0.86f,
                        borderWidth = 1.2.dp,
                        showCornerTicks = true
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hud.slots.forEachIndexed { idx, slot ->
                    val active = idx == hud.activeSlot
                    val meta = slot.type?.let { Catalog.POWERUP_META[it] }
                    val slotAccent = meta?.let { Color(it.colorHex) } ?: CombatColors.CyanNeon
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(AaaCompactShape)
                            .background(
                                if (active) {
                                    Brush.verticalGradient(listOf(slotAccent.copy(alpha = 0.28f), Color(0xFF0A101D)))
                                } else {
                                    Brush.verticalGradient(listOf(Color(0xFF131B2A), Color(0xFF080C14)))
                                }
                            )
                            .border(
                                width = if (active) 2.2.dp else 1.dp,
                                color = if (slot.type != null) slotAccent.copy(alpha = if (active) 1f else 0.65f)
                                else if (active) CombatColors.CyanNeon else Color.White.copy(alpha = 0.14f),
                                shape = AaaCompactShape
                            )
                            .clickable(enabled = !isUsingGamepad) {
                                if (active && slot.type != null) onFirePowerUp(null)
                                else onSelectPowerUpSlot(idx)
                            }
                            .testTag("hud_powerup_slot_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (slot.type != null) {
                            PowerUpGlyph(type = slot.type, size = 38.dp)
                            if (slot.charges > 1 || slot.type == PowerUpType.BOLT) {
                                Text(
                                    text = "x${slot.charges}",
                                    color = CombatColors.DeepSpace,
                                    fontFamily = OrbitronFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp)
                                        .background(slotAccent, chamferShape(3f))
                                        .padding(horizontal = 3.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "0${idx + 1}",
                                color = CombatColors.SlateMuted.copy(alpha = 0.42f),
                                fontFamily = OrbitronFamily,
                                fontSize = 8.5.sp
                            )
                        }
                    }
                }
            }
        }

        // 10. Blur-style Shattered-Glass Wreck Scene: "SE FERROU"
        if (hud.phase == GamePhase.PLAYING && hud.wrecked && hud.wreckTimerRatio > 0f) {
            ShatteredWreckOverlay(
                wreckTimerRatio = hud.wreckTimerRatio,
                attackerName = hud.wreckAttackerName,
                weaponName = hud.wreckWeaponName
            )
        }
    }
}

@Composable
private fun OutlinedArcadeText(
    text: String,
    fontSize: TextUnit,
    color: Color = Color.White,
    fontWeight: FontWeight = FontWeight.Black,
    strokeWidth: Float = 6f,
    letterSpacing: TextUnit = 0.3.sp,
    textAlign: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Unspecified,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Text(
            text = text,
            color = Color(0xE80A1220),
            fontFamily = RajdhaniFamily,
            fontStyle = FontStyle.Italic,
            fontWeight = fontWeight,
            fontSize = fontSize,
            letterSpacing = letterSpacing,
            textAlign = textAlign,
            maxLines = 1,
            modifier = if (textAlign == androidx.compose.ui.text.style.TextAlign.End) Modifier.fillMaxWidth() else Modifier,
            style = TextStyle(
                fontFeatureSettings = "tnum",
                drawStyle = Stroke(width = strokeWidth, join = StrokeJoin.Round, cap = StrokeCap.Round)
            )
        )
        Text(
            text = text,
            color = color,
            fontFamily = RajdhaniFamily,
            fontStyle = FontStyle.Italic,
            fontWeight = fontWeight,
            fontSize = fontSize,
            letterSpacing = letterSpacing,
            textAlign = textAlign,
            maxLines = 1,
            modifier = if (textAlign == androidx.compose.ui.text.style.TextAlign.End) Modifier.fillMaxWidth() else Modifier,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun ArcadeLeaderboardStrip(entries: List<RaceResultEntry>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.width(126.dp)
    ) {
        entries.forEach { entry ->
            val badgeColor = when {
                entry.isPlayer -> Color(0xFF0EA5E9)
                entry.rank <= 3 -> Color(0xFF3B82F6)
                entry.rank == 4 -> Color(0xFFE11D48)
                else -> Color(0xFFC026D3)
            }
            val rowBg = if (entry.isPlayer) Color(0xCC1E3A5F) else Color(0x9A182230)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(17.dp)
                    .background(rowBg, RoundedCornerShape(3.dp))
                    .then(
                        if (entry.isPlayer) Modifier.border(0.9.dp, Color(0xFF7DD3FC), RoundedCornerShape(3.dp))
                        else Modifier
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Colored rank badge
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .fillMaxHeight()
                        .background(badgeColor, RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${entry.rank}",
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = entry.name.take(10),
                    color = if (entry.isPlayer) Color(0xFFE0F2FE) else Color.White,
                    fontFamily = RajdhaniFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = if (entry.isPlayer) FontWeight.ExtraBold else FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                )
                // Mini checkered flag icon drawn cleanly in Canvas
                Canvas(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(width = 11.dp, height = 8.dp)
                ) {
                    val cw = size.width / 4f
                    val ch = size.height / 3f
                    for (r in 0..2) {
                        for (c in 0..3) {
                            drawRect(
                                color = if ((r + c) % 2 == 0) Color.White else Color(0xFF0F172A),
                                topLeft = Offset(c * cw, r * ch),
                                size = Size(cw, ch)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopGearClusterCard(hud: HudSnapshot, compact: Boolean = false) {
    // PURE FLOATING top-left gauge: bold outlined tabular KM/H + original CURVED wing RPM cleanly CLIPPED inside its border + matching [gear] box!
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)
    ) {
        // Bold slanted white outlined speed readout with fixed tabular numerals (no jitter!)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedArcadeText(
                text = "${hud.speedKmh}",
                fontSize = if (compact) 30.sp else 44.sp,
                color = if (hud.boostActive) Color(0xFFCCFBF1) else Color.White,
                fontWeight = FontWeight.Black,
                strokeWidth = if (compact) 7f else 9.5f,
                modifier = Modifier.width(if (compact) 62.dp else 88.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
            OutlinedArcadeText(
                text = "KM/H",
                fontSize = if (compact) 10.sp else 14.sp,
                color = if (hud.boostActive) Color(0xFF7DD3FC) else Color.White,
                fontWeight = FontWeight.ExtraBold,
                strokeWidth = 5f,
                modifier = Modifier.padding(bottom = if (compact) 4.dp else 7.dp)
            )
        }

        // Row: Curved arched wing RPM bar (original style, zero overlap via exact clipPath!) + [gear] badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            val rpmW = if (compact) 128.dp else 178.dp
            val rpmH = if (compact) 26.dp else 34.dp
            Canvas(modifier = Modifier.width(rpmW).height(rpmH)) {
                val w = size.width
                val h = size.height
                val segCount = 14
                val activeSegs = (hud.rpmRatio * segCount).roundToInt().coerceIn(0, segCount)
                val borderW = 1.6.dp.toPx()
                val glowW = 4.0.dp.toPx()
                val edgePad = 1.2.dp.toPx() + borderW * 0.5f
                val innerPad = borderW * 0.6f + 1.0.dp.toPx()
                val rightSkew = h * 0.24f

                // Exact outer curved wing shell (sweeps gracefully down on the left, straight sleek bar on the right!)
                val outerShell = Path().apply {
                    moveTo(edgePad, h - edgePad)
                    cubicTo(w * 0.08f, h * 0.24f, w * 0.18f, edgePad, w * 0.34f, edgePad)
                    lineTo(w - edgePad, edgePad)
                    lineTo(w - edgePad - rightSkew, h * 0.66f)
                    lineTo(w * 0.32f, h * 0.66f)
                    cubicTo(w * 0.20f, h * 0.66f, w * 0.14f, h * 0.80f, edgePad + h * 0.30f, h - edgePad)
                    close()
                }

                // Exact inset curved interior path for strict hardware clipping (ZERO bars can EVER overlap border!)
                val innerClip = Path().apply {
                    moveTo(edgePad + innerPad + 1.8.dp.toPx(), h - edgePad - innerPad)
                    cubicTo(
                        w * 0.08f + innerPad, h * 0.24f + innerPad,
                        w * 0.18f + innerPad * 0.6f, edgePad + innerPad,
                        w * 0.34f, edgePad + innerPad
                    )
                    lineTo(w - edgePad - innerPad - 0.8.dp.toPx(), edgePad + innerPad)
                    lineTo(w - edgePad - rightSkew - innerPad * 0.6f, h * 0.66f - innerPad)
                    lineTo(w * 0.32f, h * 0.66f - innerPad)
                    cubicTo(
                        w * 0.20f + innerPad, h * 0.66f - innerPad * 0.4f,
                        w * 0.14f + innerPad, h * 0.80f - innerPad,
                        edgePad + h * 0.30f - innerPad * 0.6f, h - edgePad - innerPad
                    )
                    close()
                }

                // Translucent dark housing
                drawPath(outerShell, Color(0xCC071322))

                // Clip ALL segments strictly inside innerClip so they follow the curved wing flawlessly!
                drawContext.canvas.save()
                drawContext.canvas.clipPath(innerClip)

                val usableStart = edgePad + innerPad
                val usableEnd = w - edgePad - innerPad
                val stepX = (usableEnd - usableStart) / segCount
                val gap = 1.6.dp.toPx()
                val slant = h * 0.28f
                for (s in 0 until segCount) {
                    val frac = s / (segCount - 1).toFloat()
                    val isLit = s < activeSegs
                    val segColor = when {
                        !isLit -> Color.White.copy(alpha = 0.14f)
                        hud.boostActive && frac > 0.74f -> Color(0xFF7DD3FC)
                        frac < 0.28f -> Color(0xFF14B8A6) // teal
                        frac < 0.48f -> Color(0xFF22C55E) // vibrant green
                        frac < 0.66f -> Color(0xFFFACC15) // sunny yellow
                        frac < 0.84f -> Color(0xFFF97316) // sporty orange
                        else -> Color(0xFFEF4444)         // vivid red
                    }
                    val x0 = usableStart + s * stepX + gap * 0.5f
                    val x1 = x0 + (stepX - gap).coerceAtLeast(1f)
                    // Tall full-height bars inside the clip — clipPath trims top/bottom cleanly along the wing curve!
                    val segPath = Path().apply {
                        moveTo(x0 + slant, -4f)
                        lineTo(x1 + slant, -4f)
                        lineTo(x1 - slant * 0.45f, h + 4f)
                        lineTo(x0 - slant * 0.45f, h + 4f)
                        close()
                    }
                    drawPath(segPath, segColor)
                }

                // Subtle top specular glass sheen inside the curved housing
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.44f
                    )
                )
                drawContext.canvas.restore()

                // Soft outer neon rim glow + razor-sharp crisp cyan-white border ON TOP of segments
                drawPath(
                    outerShell,
                    if (hud.boostActive) Color(0x6638BDF8) else Color(0x387DD3FC),
                    style = Stroke(width = glowW, join = StrokeJoin.Round)
                )
                drawPath(
                    outerShell,
                    if (hud.boostActive) Color(0xFF7DD3FC) else Color(0xFFE0F2FE),
                    style = Stroke(width = borderW, join = StrokeJoin.Round)
                )
            }

            // Clean matching cyan-white framed gear badge [5] aligned to the right side of the wing
            Box(
                modifier = Modifier
                    .padding(bottom = if (compact) 8.dp else 10.dp)
                    .size(if (compact) 24.dp else 30.dp)
                    .background(Color(0xC0071322), RoundedCornerShape(6.dp))
                    .border(
                        width = 2.dp,
                        color = if (hud.boostActive) Color(0xFF7DD3FC) else Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(6.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                OutlinedArcadeText(
                    text = "${hud.gear}",
                    fontSize = if (compact) 14.sp else 18.sp,
                    color = if (hud.boostActive) Color(0xFFCCFBF1) else Color.White,
                    fontWeight = FontWeight.Black,
                    strokeWidth = 3f
                )
            }
        }
    }
}

@Composable
private fun CareerMissionChip(mission: CareerMissionSnapshot) {
    val border = if (mission.completed) CombatColors.EmeraldGo
    else if (mission.failed) CombatColors.RoseAlert
    else CombatColors.PurpleCareer
    Row(
        modifier = Modifier
            .background(CombatColors.DeepSpace.copy(alpha = 0.42f), RoundedCornerShape(7.dp))
            .border(0.9.dp, border.copy(alpha = 0.58f), RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (mission.completed) Icons.Filled.CheckCircle else Icons.Filled.Flag,
            contentDescription = mission.spec.title,
            tint = border,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = mission.statusText,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(
                shadow = Shadow(color = Color(0xCC000000), offset = Offset(0f, 1f), blurRadius = 3f)
            ),
            fontSize = 9.5.sp
        )
    }
}

@Composable
private fun IntegrityBarHud(
    hpFrac: Float,
    width: androidx.compose.ui.unit.Dp,
    compact: Boolean
) {
    val isLow = hpFrac < 0.35f
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = Modifier.testTag("hud_integrity_bar")
    ) {
        Canvas(
            modifier = Modifier
                .width(width)
                .height(if (compact) 9.dp else 10.dp)
        ) {
            val w = size.width
            val h = size.height
            val borderW = 1.3.dp.toPx()
            val edgePad = 0.8.dp.toPx()
            val innerPad = borderW * 0.65f + 0.7.dp.toPx()
            val inset = h * 0.55f
            val bezel = Path().apply {
                moveTo(inset, edgePad)
                lineTo(w - inset, edgePad)
                lineTo(w - edgePad, h - edgePad)
                lineTo(edgePad, h - edgePad)
                close()
            }
            val innerClip = Path().apply {
                moveTo(inset + innerPad, edgePad + innerPad)
                lineTo(w - inset - innerPad, edgePad + innerPad)
                lineTo(w - edgePad - innerPad * 1.15f, h - edgePad - innerPad)
                lineTo(edgePad + innerPad * 1.15f, h - edgePad - innerPad)
                close()
            }
            drawPath(bezel, Color(0xCC0A1624))

            drawContext.canvas.save()
            drawContext.canvas.clipPath(innerClip)
            val segCount = 4
            val activeSegs = (hpFrac * segCount).coerceIn(0f, segCount.toFloat())
            val padX = inset + innerPad
            val usableW = w - padX * 2f
            val gap = 2.0.dp.toPx()
            val segW = (usableW - gap * (segCount - 1)) / segCount
            for (i in 0 until segCount) {
                val fill = (activeSegs - i).coerceIn(0f, 1f)
                val x0 = padX + i * (segW + gap)
                val bgPath = Path().apply {
                    moveTo(x0, 0f)
                    lineTo(x0 + segW, 0f)
                    lineTo(x0 + segW - h * 0.22f, h)
                    lineTo(x0 - h * 0.22f, h)
                    close()
                }
                drawPath(bgPath, Color.White.copy(alpha = 0.14f))
                if (fill > 0.02f) {
                    val fw = segW * fill
                    val fillPath = Path().apply {
                        moveTo(x0, 0f)
                        lineTo(x0 + fw, 0f)
                        lineTo(x0 + fw - h * 0.22f, h)
                        lineTo(x0 - h * 0.22f, h)
                        close()
                    }
                    val segBrush = if (isLow) {
                        Brush.horizontalGradient(listOf(Color(0xFFEF4444), Color(0xFFFF6B7A)))
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xFF06B6D4), Color(0xFF34D399)))
                    }
                    drawPath(fillPath, segBrush)
                }
            }
            drawContext.canvas.restore()

            drawPath(
                bezel,
                if (isLow) Color(0xFFFF6B7A) else Color(0xFF7DD3FC),
                style = Stroke(width = borderW, join = StrokeJoin.Round)
            )
        }
        OutlinedArcadeText(
            text = "INTEGRITY",
            fontSize = if (compact) 7.sp else 8.sp,
            color = if (isLow) Color(0xFFFFB4C2) else Color.White,
            fontWeight = FontWeight.ExtraBold,
            strokeWidth = 3f,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun PolicePursuitChip(alert: PoliceAlertInfo, compact: Boolean = false) {
    Row(
        modifier = Modifier
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0x3CD97706), Color(0x52F59E0B), Color(0x36EA580C))
                ),
                RoundedCornerShape(10.dp)
            )
            .border(1.dp, Color(0xFFFFD8A8).copy(alpha = 0.72f), RoundedCornerShape(10.dp))
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 2.dp else 2.5.dp)
            .testTag("hud_police_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.LocalPolice,
            contentDescription = "Alerta Policial",
            tint = Color(0xFFFFEDD5),
            modifier = Modifier.size(if (compact) 11.dp else 12.dp)
        )
        Text(
            text = "Viatura a ${alert.distM.roundToInt()}m",
            color = Color.White,
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 10.sp else 11.sp,
            maxLines = 1,
            style = TextStyle(
                shadow = Shadow(color = Color(0xCC000000), offset = Offset(0f, 1f), blurRadius = 3.5f)
            )
        )
    }
}

@Composable
private fun AlertBannerPill(
    text: String,
    bg: Color,
    fg: Color,
    borderColor: Color = Color.White.copy(alpha = 0.45f)
) {
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(8.dp))
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 2.5.dp)
    ) {
        Text(
            text = text,
            color = fg,
            style = TextStyle(
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                shadow = Shadow(color = Color(0xD9000000), offset = Offset(0f, 1.5f), blurRadius = 4f)
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun BlurSpeedAndDamageVfx(
    boostActive: Boolean,
    speedFactor: Float,
    lowHpFactor: Float,
    phaseTime: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.48f
        val diag = hypot(w, h) * 0.55f

        if (boostActive || speedFactor > 0.02f) {
            val intensity = if (boostActive) 1.0f else speedFactor * 0.90f
            val edgeAlpha = if (boostActive) 0.28f else speedFactor * 0.16f
            val edgeColor = when {
                boostActive -> Color(0xFF18F268)
                speedFactor > 0.72f -> Color(0xFFFFB547)
                else -> Color(0xFF66E4FF)
            }

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Transparent, edgeColor.copy(alpha = edgeAlpha)),
                    center = Offset(cx, cy),
                    radius = diag * 1.02f
                )
            )

            val streakCount = if (boostActive) 34 else (12 + (speedFactor * 16f).toInt())
            val cycleSpeed = if (boostActive) 8.4f else (3.6f + speedFactor * 4.4f)
            val baseColor = if (boostActive) Color(0xFF7CFFB2) else Color.White
            for (i in 0 until streakCount) {
                val seed = (i * 1.6180339f)
                val angle = (i.toFloat() / streakCount) * (2f * PI.toFloat()) + sin(phaseTime * 11f + seed) * 0.05f
                val pulse = ((phaseTime * cycleSpeed + seed * 3.1f) % 1f)
                val innerR = diag * (0.48f + pulse * 0.22f)
                val outerR = innerR + diag * (0.14f + (if (boostActive) 0.22f else 0.18f) * intensity)
                val alpha = (1f - pulse) * intensity * (if (boostActive) 0.56f else (0.16f + speedFactor * 0.34f))
                val dx = cos(angle)
                val dy = sin(angle)
                drawLine(
                    color = baseColor.copy(alpha = alpha),
                    start = Offset(cx + dx * innerR, cy + dy * innerR),
                    end = Offset(cx + dx * outerR, cy + dy * outerR),
                    strokeWidth = if (boostActive) 3.4f else (1.8f + speedFactor * 1.6f),
                    cap = StrokeCap.Round
                )
            }
        }

        if (lowHpFactor > 0.01f) {
            val pulse = 0.65f + 0.35f * sin(phaseTime * 10f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        Color(0xFFFF2442).copy(alpha = lowHpFactor * 0.34f * pulse)
                    ),
                    center = Offset(cx, cy),
                    radius = diag
                )
            )
        }
    }
}

@Composable
private fun TopGearLapBanner(
    lap: Int,
    totalLaps: Int,
    countdownActive: Boolean,
    raceTime: Float,
    isNarrow: Boolean,
    topPad: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    var lastShownLap by remember { mutableIntStateOf(0) }

    LaunchedEffect(lap, totalLaps, countdownActive) {
        if (countdownActive) {
            lastShownLap = 0
            visible = false
            return@LaunchedEffect
        }
        if (lap in 1..totalLaps && lap != lastShownLap) {
            lastShownLap = lap
            visible = true
            kotlinx.coroutines.delay(if (lap == totalLaps) 3000L else 2400L)
            visible = false
        }
    }

    val remaining = (totalLaps - lap).coerceAtLeast(0)
    val isFinalLap = remaining == 0
    val isPenultimate = remaining == 1
    val accent = when {
        isFinalLap -> CombatColors.RoseAlert
        isPenultimate -> CombatColors.AmberGold
        else -> CombatColors.CyanNeon
    }
    val subText = when (remaining) {
        0 -> "ÚLTIMA VOLTA!"
        1 -> "FALTA 1 VOLTA!"
        else -> "FALTAM $remaining VOLTAS"
    }
    val pulse = if (isFinalLap) (0.72f + 0.28f * sin(raceTime * 11f)) else 1f

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.90f),
        exit = fadeOut(tween(300)) + scaleOut(tween(280), targetScale = 1.04f),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = topPad)
            .testTag("top_gear_lap_banner")
    ) {
        // Ultra-clean translucent floating ribbon — NO heavy opaque card blocking the road!
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0x52060B14),
                            Color(0x52060B14),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = if (isNarrow) 18.dp else 28.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isFinalLap) Icons.Filled.Flag else Icons.Filled.Speed,
                    contentDescription = null,
                    tint = accent.copy(alpha = pulse),
                    modifier = Modifier.size(if (isNarrow) 13.dp else 15.dp)
                )
                OutlinedArcadeText(
                    text = "VOLTA $lap/$totalLaps",
                    fontSize = if (isNarrow) 13.sp else 16.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    strokeWidth = 4.5f,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "·",
                    color = accent.copy(alpha = 0.85f * pulse),
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = if (isNarrow) 11.sp else 13.sp
                )
                OutlinedArcadeText(
                    text = subText,
                    fontSize = if (isNarrow) 11.sp else 13.sp,
                    color = if (isFinalLap) Color(0xFFFFD166) else accent.copy(alpha = pulse),
                    fontWeight = FontWeight.ExtraBold,
                    strokeWidth = 4f,
                    letterSpacing = 1.1.sp
                )
            }
            // Hairline visual lap progress pips
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 1..totalLaps.coerceAtMost(8)) {
                    val done = i < lap
                    val current = i == lap
                    Box(
                        modifier = Modifier
                            .width(if (isNarrow) 12.dp else 16.dp)
                            .height(2.5.dp)
                            .background(
                                when {
                                    current -> accent.copy(alpha = pulse)
                                    done -> CombatColors.EmeraldGo.copy(alpha = 0.85f)
                                    else -> Color.White.copy(alpha = 0.24f)
                                },
                                RoundedCornerShape(2.dp)
                            )
                    )
                }
            }
        }
    }
}
