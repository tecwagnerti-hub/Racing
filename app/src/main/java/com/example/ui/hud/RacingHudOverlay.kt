package com.example.ui.hud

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.ui.theme.CombatColors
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
                        touchState = touchState,
                        testTagPrefix = "racing_touch_zones",
                        showBrakeControl = controlSettings.showBrakeControl,
                        showDriftControl = controlSettings.showDriftControl,
                        onTapNormalized = onTapBlurBag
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
                        onCalibrateHaptic = onCalibrateHaptic
                    )
                }
            }
        }

        // 1b. Persistent non-flickering floating player markers (Blur style, LAN/Split)
        if (hud.phase == GamePhase.PLAYING && hud.playerNameplates.isNotEmpty()) {
            PlayerNameplatesOverlay(nameplates = hud.playerNameplates)
        }

        // 2. Projected 3D Blur Bag Badges + Right-Side Power-Up Panel (Touch mode only while not on gamepad)
        if (touchMode == TouchControlMode.TOUCH && hud.phase == GamePhase.PLAYING && !isUsingGamepad && controlSettings.showPowerUpControls) {
            BlurBagOverlayTargets(
                slots = hud.slots,
                activeSlot = hud.activeSlot,
                onSelectSlot = onSelectPowerUpSlot,
                onFireActive = { onFirePowerUp(null) }
            )

            TouchPowerUpPanel(
                slots = hud.slots,
                activeSlot = hud.activeSlot,
                controlsLocked = hud.countdown > 0,
                onCycleSlot = onCycleSlot,
                onFirePowerUp = onFirePowerUp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp, top = 20.dp)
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

        // 4. Top-Center: Rearview Mirror Frame (Cutout populated directly by GLES FBO!)
        if (rearviewEnabled && hud.phase == GamePhase.PLAYING) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = mirrorTopPad)
                    .width(mirrorWidth)
                    .height(mirrorHeight)
                    .testTag("rearview_mirror_frame")
            ) {
                // Top rearview stem bracket
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .width(34.dp)
                        .height(6.dp)
                        .background(Color(0xFF334155), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                )
                // Main automotive mirror housing (exact cutout measured by GLES mirror blit)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(mirrorHeight - 4.dp)
                        .border(
                            width = 2.5.dp,
                            brush = Brush.verticalGradient(
                                if (hud.incomingThreat) {
                                    listOf(CombatColors.RoseAlert, Color(0xFF991B1B), CombatColors.RoseAlert)
                                } else {
                                    listOf(Color(0xFF94A3B8), Color(0xFF334155), CombatColors.CyanNeon.copy(alpha = 0.72f))
                                }
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(2.dp)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            onUpdateMirrorRect(
                                ScreenRectPx(b.left, b.top, b.width, b.height)
                            )
                        }
                ) {
                    Text(
                        text = if (hud.incomingThreat) "PERIGO ATRÁS" else "RETROVISOR",
                        color = if (hud.incomingThreat) Color.White else CombatColors.CyanNeon,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                            .background(
                                if (hud.incomingThreat) CombatColors.RoseAlert.copy(alpha = 0.88f)
                                else CombatColors.DeepSpace.copy(alpha = 0.78f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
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
                        // Sleek minimal camera toggle button (>= 48dp touch target)
                        IconButton(
                            onClick = onCycleCamera,
                            modifier = Modifier
                                .size(48.dp)
                                .background(CombatColors.DeepSpace.copy(alpha = 0.52f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .testTag("hud_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Mudar Câmera",
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Pause button (>= 48dp touch target)
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .size(48.dp)
                                .background(CombatColors.DeepSpace.copy(alpha = 0.82f), RoundedCornerShape(12.dp))
                                .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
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

                // Rank / Lap / Time Pill
                Column(
                    modifier = Modifier
                        .background(CombatColors.DeepSpace.copy(alpha = 0.82f), RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                        .padding(horizontal = if (isNarrow) 8.dp else 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 5.dp else 8.dp)
                    ) {
                        Text(
                            text = "${hud.rank}°/${hud.totalRacers}",
                            color = if (hud.rank <= 3) CombatColors.AmberLight else Color.White,
                            style = MaterialTheme.typography.headlineLarge,
                            fontSize = if (isNarrow) 18.sp else 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                        Text(
                            text = if (hud.isPointToPoint) "${hud.routeProgressPct}%" else "V ${hud.lap}/${hud.totalLaps}",
                            color = CombatColors.CyanNeon,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = if (isNarrow) 10.5.sp else 12.sp,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = formatRaceTime(hud.raceTime),
                        color = CombatColors.SlateText,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = if (isNarrow) 10.5.sp else 12.sp,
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

        // 9. Power-Up Inventory Rack (Bottom-Center in Joystick Mode or above Tilt Gauge in Tilt Mode)
        if ((touchMode == TouchControlMode.JOYSTICK || touchMode == TouchControlMode.TILT) &&
            hud.phase == GamePhase.PLAYING &&
            controlSettings.showPowerUpControls
        ) {
            val rackBottomPad = if (touchMode == TouchControlMode.TILT) 64.dp else 14.dp
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = rackBottomPad)
                    .background(CombatColors.DeepSpace.copy(alpha = 0.86f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hud.slots.forEachIndexed { idx, slot ->
                    val active = idx == hud.activeSlot
                    val meta = slot.type?.let { Catalog.POWERUP_META[it] }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) CombatColors.PanelCard else CombatColors.PanelDark
                            )
                            .border(
                                width = if (active) 2.2.dp else 1.dp,
                                color = meta?.let { Color(it.colorHex) }
                                    ?: if (active) CombatColors.CyanNeon else Color.White.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(12.dp)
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
                        } else {
                            Text(
                                text = "${idx + 1}",
                                color = CombatColors.SlateMuted.copy(alpha = 0.45f),
                                style = MaterialTheme.typography.labelSmall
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
    Column(
        modifier = Modifier
            .background(CombatColors.DeepSpace.copy(alpha = 0.82f), RoundedCornerShape(12.dp))
            .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            Text(
                text = "${hud.speedKmh}",
                color = if (hud.boostActive) CombatColors.CyanNeon else Color.White,
                style = MaterialTheme.typography.displayMedium,
                fontSize = if (compact) 21.sp else 26.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = "KM/H",
                color = CombatColors.SlateMuted,
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 8.5.sp else 10.sp,
                modifier = Modifier.padding(bottom = 2.dp),
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .background(CombatColors.AmberGold, RoundedCornerShape(6.dp))
                    .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "M${hud.gear}",
                    color = CombatColors.DeepSpace,
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = if (compact) 9.5.sp else 11.sp,
                    maxLines = 1
                )
            }
            if (hud.boostActive && !compact) {
                Text(
                    text = "NITRO",
                    color = CombatColors.DeepSpace,
                    fontSize = 9.sp,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .background(CombatColors.CyanNeon, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            if (hud.shieldActive && !compact) {
                Text(
                    text = "ESCUDO",
                    color = CombatColors.DeepSpace,
                    fontSize = 9.sp,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .background(CombatColors.EmeraldGo, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        // 16-segment RPM Tachometer Bar
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 1.5.dp else 2.dp)) {
            val activeSegs = (hud.rpmRatio * 16f).roundToInt().coerceIn(0, 16)
            for (s in 0 until 16) {
                val segColor = when {
                    s >= activeSegs -> Color.White.copy(alpha = 0.14f)
                    s >= 13 -> CombatColors.RoseAlert
                    s >= 9 -> CombatColors.AmberGold
                    else -> CombatColors.EmeraldGo
                }
                Box(
                    modifier = Modifier
                        .width(if (compact) 5.5.dp else 8.dp)
                        .height(if (compact) 5.dp else 6.dp)
                        .background(segColor, RoundedCornerShape(2.dp))
                )
            }
        }

        // Compact HP Bar without noisy label
        val hpFrac = (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val ghostFrac = (hud.ghostHp / hud.maxHp.coerceAtLeast(1f)).coerceIn(hpFrac, 1f)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Blindagem",
                tint = if (hpFrac < 0.35f) CombatColors.RoseAlert else CombatColors.EmeraldGo,
                modifier = Modifier.size(11.dp)
            )
            Box(
                modifier = Modifier
                    .width(if (compact) 76.dp else 114.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(ghostFrac)
                        .background(CombatColors.AmberLight.copy(alpha = 0.5f))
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
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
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
