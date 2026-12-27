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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
        val mirrorWidth = if (isNarrow) (maxWidth * 0.48f).coerceIn(136.dp, 200.dp) else 214.dp
        val mirrorHeight = if (isNarrow) 54.dp else 68.dp
        val mirrorTopPad = if (isNarrow) 108.dp else 6.dp
        val minimapSize = if (isNarrow) 60.dp else 86.dp

        // 0. Blur-style peripheral speed lines, Nitro green/cyan warp glow & low-armor edge pulse
        if (hud.phase == GamePhase.PLAYING) {
            val hpRatio = if (hud.maxHp > 0f) (hud.hp / hud.maxHp).coerceIn(0f, 1f) else 1f
            val speedFactor = ((hud.speedKmh - 195f) / 140f).coerceIn(0f, 1f)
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

        // 3. Top-Left: Top Gear Tachometer, Speed, Gear & Blindagem HP
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = if (isNarrow) 8.dp else 12.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            TopGearClusterCard(hud = hud, compact = isNarrow)

            hud.careerMission?.let { mission ->
                CareerMissionChip(mission = mission)
            }

            if (hud.policeActive && hud.policeAlertInfo != null) {
                PolicePursuitChip(alert = hud.policeAlertInfo)
            }
        }

        // 4. Top-Center: GT3 Carbon-Fiber Panoramic Rearview Mirror (GLES FBO cutout inside!)
        if (rearviewEnabled && hud.phase == GamePhase.PLAYING) {
            val threat = hud.incomingThreat
            val mirrorFrameShape = chamferShape(cutDp = 12f, topLeftBottomRightOnly = false)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = mirrorTopPad)
                    .width(mirrorWidth + 14.dp)
                    .height(mirrorHeight + 8.dp)
                    .testTag("rearview_mirror_frame")
            ) {
                // Machined alloy mounting neck
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .width(42.dp)
                        .height(10.dp)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0A0F1A))),
                            chamferShape(4f)
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.28f), chamferShape(4f))
                )
                // Main GT3 Carbon Housing around the mirror FBO cutout (interior left transparent!)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(mirrorHeight)
                        .border(
                            width = 3.5.dp,
                            brush = Brush.verticalGradient(
                                if (threat) {
                                    listOf(CombatColors.RoseAlert, Color(0xFF7F1D1D), CombatColors.RoseAlert)
                                } else {
                                    listOf(Color(0xFFCBD5E1), Color(0xFF334155), Color(0xFF0F172A), CombatColors.CyanNeon.copy(alpha = 0.72f))
                                }
                            ),
                            shape = mirrorFrameShape
                        )
                        .padding(4.dp)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            onUpdateMirrorRect(
                                ScreenRectPx(b.left, b.top, b.width, b.height)
                            )
                        }
                ) {
                    // Subtle top optical sheen bar + side threat LED strips
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        // Faint curved glass reflection along top edge
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                                startY = 0f,
                                endY = h * 0.28f
                            )
                        )
                        // Corner optical reticle ticks
                        val tickColor = if (threat) CombatColors.RoseAlert else CombatColors.CyanNeon.copy(alpha = 0.72f)
                        val tLen = 10f
                        drawLine(tickColor, Offset(4f, 4f), Offset(4f + tLen, 4f), strokeWidth = 2f)
                        drawLine(tickColor, Offset(4f, 4f), Offset(4f, 4f + tLen), strokeWidth = 2f)
                        drawLine(tickColor, Offset(w - 4f - tLen, 4f), Offset(w - 4f, 4f), strokeWidth = 2f)
                        drawLine(tickColor, Offset(w - 4f, 4f), Offset(w - 4f, 4f + tLen), strokeWidth = 2f)
                        // Side warning LED strips
                        if (threat) {
                            drawLine(
                                color = CombatColors.RoseAlert,
                                start = Offset(3f, h * 0.22f),
                                end = Offset(3f, h * 0.78f),
                                strokeWidth = 4.5f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = CombatColors.RoseAlert,
                                start = Offset(w - 3f, h * 0.22f),
                                end = Offset(w - 3f, h * 0.78f),
                                strokeWidth = 4.5f,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Bottom micro telemetry tag embedded in mirror rim
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 1.dp)
                            .background(
                                if (threat) CombatColors.RoseAlert.copy(alpha = 0.92f)
                                else Color(0xCC060A12),
                                chamferShape(4f)
                            )
                            .border(
                                0.8.dp,
                                if (threat) Color.White.copy(alpha = 0.75f) else CombatColors.CyanNeon.copy(alpha = 0.45f),
                                chamferShape(4f)
                            )
                            .padding(horizontal = 7.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (threat) "ALERTA ATRÁS" else "CÂM. TRASEIRA",
                            color = if (threat) Color.White else CombatColors.CyanNeon,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = OrbitronFamily,
                            letterSpacing = 0.8.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 5. Top-Right: Rank, Lap/Progress, Timer, Pause, Minimap
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = if (isNarrow) 8.dp else 12.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 5.dp else 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!isUsingGamepad) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Sleek machined camera toggle button (>= 48dp touch target)
                        IconButton(
                            onClick = onCycleCamera,
                            modifier = Modifier
                                .size(48.dp)
                                .aaaCarbonGlassPanel(
                                    accent = CombatColors.CyanNeon,
                                    shape = chamferShape(10f, topLeftBottomRightOnly = false),
                                    baseAlpha = 0.78f,
                                    borderWidth = 1.1.dp,
                                    showCornerTicks = false
                                )
                                .testTag("hud_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Mudar Câmera",
                                tint = Color.White.copy(alpha = 0.94f),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Pause blade button (>= 48dp touch target)
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .size(48.dp)
                                .aaaCarbonGlassPanel(
                                    accent = CombatColors.AmberGold,
                                    shape = chamferShape(10f, topLeftBottomRightOnly = true),
                                    baseAlpha = 0.88f,
                                    borderWidth = 1.4.dp,
                                    showCornerTicks = true
                                )
                                .testTag("hud_pause_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pausar Corrida",
                                tint = CombatColors.AmberLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Rank / Lap / Time Broadcast Telemetry Tower
                Column(
                    modifier = Modifier
                        .aaaCarbonGlassPanel(
                            accent = if (hud.rank <= 3) CombatColors.AmberGold else CombatColors.CyanNeon,
                            shape = chamferShape(12f, topLeftBottomRightOnly = true),
                            baseAlpha = 0.86f,
                            borderWidth = 1.2.dp,
                            showTopAccentBar = true,
                            showCornerTicks = false
                        )
                        .padding(horizontal = if (isNarrow) 10.dp else 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 5.dp else 8.dp)
                    ) {
                        Text(
                            text = "${hud.rank}°/${hud.totalRacers}",
                            color = if (hud.rank <= 3) CombatColors.AmberLight else Color.White,
                            fontFamily = RajdhaniFamily,
                            fontSize = if (isNarrow) 19.sp else 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1
                        )
                        Text(
                            text = if (hud.isPointToPoint) "${hud.routeProgressPct}%" else "V ${hud.lap}/${hud.totalLaps}",
                            color = if (!hud.isPointToPoint && hud.lap >= hud.totalLaps) CombatColors.RoseAlert else CombatColors.CyanNeon,
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isNarrow) 9.5.sp else 11.sp,
                            modifier = Modifier.padding(bottom = 3.dp),
                            maxLines = 1
                        )
                    }
                    if (!hud.isPointToPoint) {
                        val remaining = (hud.totalLaps - hud.lap).coerceAtLeast(0)
                        Text(
                            text = when (remaining) {
                                0 -> "ÚLTIMA VOLTA!"
                                1 -> "FALTA 1 VOLTA"
                                else -> "FALTAM $remaining VOLTAS"
                            },
                            color = when (remaining) {
                                0 -> CombatColors.RoseAlert
                                1 -> CombatColors.AmberLight
                                else -> CombatColors.CyanNeon.copy(alpha = 0.88f)
                            },
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (isNarrow) 7.5.sp else 8.5.sp,
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = formatRaceTime(hud.raceTime),
                        color = CombatColors.SlateText.copy(alpha = 0.9f),
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (isNarrow) 9.5.sp else 11.sp,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                }
            }

            if (showMinimap) {
                TrackMinimapCanvas(
                    track = builtTrack,
                    racers = hud.minimapRacers,
                    accentHex = trackSpec.accentLightHex,
                    size = minimapSize
                )
            }
        }

        // 6. Race Countdown (Center only before green light)
        if (hud.countdownLabel.isNotEmpty() && hud.phase == GamePhase.PLAYING) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 48.dp)
                    .background(CombatColors.DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                    .border(2.dp, CombatColors.AmberGold, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            ) {
                Text(
                    text = hud.countdownLabel,
                    color = if (hud.countdownLabel == "JÁ!" || hud.countdownLabel == "VALENDO!") CombatColors.EmeraldGo else CombatColors.AmberLight,
                    style = MaterialTheme.typography.displayLarge,
                    fontSize = if (isNarrow) 34.sp else 44.sp
                )
            }
        }

        // 6b. Top Gear-style Lap Countdown Banner (on green flag & every lap transition)
        if (!hud.isPointToPoint && hud.phase == GamePhase.PLAYING) {
            TopGearLapBanner(
                lap = hud.lap,
                totalLaps = hud.totalLaps,
                countdownActive = hud.countdown > 0,
                raceTime = hud.raceTime,
                isNarrow = isNarrow,
                topPad = when {
                    isNarrow && rearviewEnabled -> mirrorTopPad + mirrorHeight + 10.dp
                    isNarrow -> 114.dp
                    rearviewEnabled -> 84.dp
                    else -> 22.dp
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // 7. Critical Driving Alerts + Iconic Blur-style Player-Only Feedback Stack (below mirror, max 2 strips)
        if (hud.phase == GamePhase.PLAYING && (hud.wrongWay || hud.wrecked || hud.missileWarning != null || hud.finishCountdown > 0 || hud.combatFeed.isNotEmpty())) {
            val alertTopPad = when {
                isNarrow && rearviewEnabled -> mirrorTopPad + mirrorHeight + 6.dp
                isNarrow -> 112.dp
                rearviewEnabled -> 80.dp
                else -> 14.dp
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = alertTopPad, start = 12.dp, end = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (hud.finishCountdown > 0) {
                    if (hud.finishCountdown <= 30) {
                        AlertBannerPill(
                            text = "ENCERRANDO EM ${hud.finishCountdown}s",
                            bg = CombatColors.CrimsonRed.copy(alpha = 0.94f),
                            fg = Color.White
                        )
                    } else {
                        val mins = hud.finishCountdown / 60
                        val secs = hud.finishCountdown % 60
                        AlertBannerPill(
                            text = "FINAL EM %d:%02d".format(mins, secs),
                            bg = CombatColors.AmberGold.copy(alpha = 0.92f),
                            fg = CombatColors.DeepSpace
                        )
                    }
                }
                if (hud.wrongWay) {
                    AlertBannerPill(
                        text = "SENTIDO INVERTIDO",
                        bg = CombatColors.RoseAlert.copy(alpha = 0.90f),
                        fg = Color.White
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
private fun TopGearClusterCard(hud: HudSnapshot, compact: Boolean = false) {
    val clusterAccent = when {
        hud.boostActive -> CombatColors.CyanNeon
        hud.rpmRatio > 0.85f -> CombatColors.RoseAlert
        else -> CombatColors.CyanNeon
    }
    Column(
        modifier = Modifier
            .aaaCarbonGlassPanel(
                accent = clusterAccent,
                shape = chamferShape(14f, topLeftBottomRightOnly = true),
                baseAlpha = 0.88f,
                borderWidth = 1.3.dp,
                showTopAccentBar = true,
                showCornerTicks = true
            )
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 6.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            Text(
                text = "${hud.speedKmh}",
                color = if (hud.boostActive) CombatColors.CyanNeon else Color.White,
                fontFamily = OrbitronFamily,
                fontSize = if (compact) 20.sp else 25.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                maxLines = 1
            )
            Text(
                text = "KM/H",
                color = CombatColors.SlateMuted,
                fontFamily = OrbitronFamily,
                fontSize = if (compact) 8.sp else 9.sp,
                modifier = Modifier.padding(bottom = 3.dp),
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(listOf(CombatColors.AmberLight, CombatColors.AmberGold)),
                        chamferShape(5f)
                    )
                    .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "M${hud.gear}",
                    color = CombatColors.DeepSpace,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (compact) 9.sp else 10.5.sp,
                    maxLines = 1
                )
            }
            if (hud.boostActive && !compact) {
                Text(
                    text = "NITRO",
                    color = CombatColors.DeepSpace,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp,
                    modifier = Modifier
                        .background(CombatColors.CyanNeon, chamferShape(4f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            if (hud.shieldActive && !compact) {
                Text(
                    text = "ESCUDO",
                    color = CombatColors.DeepSpace,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp,
                    modifier = Modifier
                        .background(CombatColors.EmeraldGo, chamferShape(4f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // 18-segment LED shift-light RPM tachometer
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 1.5.dp else 2.dp)) {
            val segCount = 18
            val activeSegs = (hud.rpmRatio * segCount).roundToInt().coerceIn(0, segCount)
            for (s in 0 until segCount) {
                val segColor = when {
                    s >= activeSegs -> Color.White.copy(alpha = 0.11f)
                    s >= 14 -> CombatColors.RoseAlert
                    s >= 10 -> CombatColors.AmberGold
                    else -> CombatColors.EmeraldGo
                }
                val segHeight = if (compact) (4.5f + (s / segCount.toFloat()) * 2.5f).dp else (5.5f + (s / segCount.toFloat()) * 3.5f).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.Bottom)
                        .width(if (compact) 5.dp else 7.dp)
                        .height(segHeight)
                        .background(segColor, chamferShape(2f))
                )
            }
        }

        // High-precision Armor / Integrity Bar with ghost trail
        val hpFrac = (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val ghostFrac = (hud.ghostHp / hud.maxHp.coerceAtLeast(1f)).coerceIn(hpFrac, 1f)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Blindagem",
                tint = if (hpFrac < 0.35f) CombatColors.RoseAlert else CombatColors.EmeraldGo,
                modifier = Modifier.size(12.dp)
            )
            Box(
                modifier = Modifier
                    .width(if (compact) 78.dp else 118.dp)
                    .height(6.5.dp)
                    .clip(chamferShape(3f))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(ghostFrac)
                        .background(CombatColors.AmberLight.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(hpFrac)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    if (hpFrac < 0.35f) CombatColors.RoseAlert else CombatColors.EmeraldGo,
                                    if (hpFrac < 0.35f) CombatColors.AmberGold else CombatColors.CyanNeon
                                )
                            )
                        )
                )
            }
            Text(
                text = "${hud.hp.roundToInt()}",
                color = Color.White,
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                maxLines = 1
            )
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
            .background(CombatColors.DeepSpace.copy(alpha = 0.82f), RoundedCornerShape(8.dp))
            .border(1.dp, border.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (mission.completed) Icons.Filled.CheckCircle else Icons.Filled.Flag,
            contentDescription = mission.spec.title,
            tint = border,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = mission.statusText,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun PolicePursuitChip(alert: PoliceAlertInfo) {
    Row(
        modifier = Modifier
            .background(Color(0xFF2B0A12).copy(alpha = 0.90f), RoundedCornerShape(8.dp))
            .border(1.dp, CombatColors.RoseAlert, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.LocalPolice,
            contentDescription = "Alerta Policial",
            tint = CombatColors.RoseAlert,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (alert.chasingPlayer) "PERSEGUIÇÃO! ${alert.distM.roundToInt()}m" else "${alert.name} (${alert.distM.roundToInt()}m)",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun AlertBannerPill(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(10.dp))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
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
            val intensity = if (boostActive) 1.0f else speedFactor * 0.72f
            val edgeAlpha = if (boostActive) 0.24f else speedFactor * 0.12f
            val edgeColor = if (boostActive) Color(0xFF18F268) else Color(0xFF66E4FF)

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Transparent, edgeColor.copy(alpha = edgeAlpha)),
                    center = Offset(cx, cy),
                    radius = diag * 1.02f
                )
            )

            val streakCount = if (boostActive) 22 else 14
            val baseColor = if (boostActive) Color(0xFF7CFFB2) else Color.White
            for (i in 0 until streakCount) {
                val seed = (i * 1.6180339f)
                val angle = (i.toFloat() / streakCount) * (2f * PI.toFloat()) + sin(phaseTime * 9f + seed) * 0.06f
                val pulse = ((phaseTime * (if (boostActive) 6.5f else 4.2f) + seed * 3.1f) % 1f)
                val innerR = diag * (0.52f + pulse * 0.20f)
                val outerR = innerR + diag * (0.14f + (if (boostActive) 0.16f else 0.10f) * intensity)
                val alpha = (1f - pulse) * intensity * (if (boostActive) 0.46f else 0.26f)
                val dx = cos(angle)
                val dy = sin(angle)
                drawLine(
                    color = baseColor.copy(alpha = alpha),
                    start = Offset(cx + dx * innerR, cy + dy * innerR),
                    end = Offset(cx + dx * outerR, cy + dy * outerR),
                    strokeWidth = if (boostActive) 3.2f else 2.1f,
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
        enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.82f),
        exit = fadeOut(tween(340)) + scaleOut(tween(320), targetScale = 1.08f),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = topPad)
            .testTag("top_gear_lap_banner")
    ) {
        Column(
            modifier = Modifier
                .aaaCarbonGlassPanel(
                    accent = accent.copy(alpha = pulse),
                    shape = chamferShape(12f, topLeftBottomRightOnly = true),
                    baseAlpha = 0.90f,
                    borderWidth = if (isFinalLap) 2.2.dp else 1.5.dp,
                    showTopAccentBar = true,
                    showCornerTicks = true
                )
                .padding(horizontal = if (isNarrow) 18.dp else 28.dp, vertical = if (isNarrow) 6.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isFinalLap) Icons.Filled.Flag else Icons.Filled.Speed,
                    contentDescription = null,
                    tint = accent.copy(alpha = pulse),
                    modifier = Modifier.size(if (isNarrow) 16.dp else 20.dp)
                )
                Text(
                    text = "VOLTA $lap / $totalLaps",
                    color = Color.White,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = if (isNarrow) 15.sp else 20.sp,
                    letterSpacing = 1.4.sp,
                    maxLines = 1
                )
            }
            Text(
                text = subText,
                color = if (isFinalLap) Color(0xFFFFD166) else accent,
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isNarrow) 14.sp else 17.sp,
                letterSpacing = 1.8.sp,
                maxLines = 1
            )
            // Classic Top Gear visual lap progress pips
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 2.dp)) {
                for (i in 1..totalLaps.coerceAtMost(8)) {
                    val done = i < lap
                    val current = i == lap
                    Box(
                        modifier = Modifier
                            .width(if (isNarrow) 16.dp else 22.dp)
                            .height(4.dp)
                            .background(
                                when {
                                    current -> accent.copy(alpha = pulse)
                                    done -> CombatColors.EmeraldGo
                                    else -> Color.White.copy(alpha = 0.22f)
                                },
                                chamferShape(2f)
                            )
                    )
                }
            }
        }
    }
}
