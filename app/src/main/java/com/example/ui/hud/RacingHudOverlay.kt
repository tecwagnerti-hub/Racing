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
        val mirrorWidth = if (isNarrow) (maxWidth * 0.50f).coerceIn(150.dp, 214.dp) else 274.dp
        val mirrorHeight = if (isNarrow) 54.dp else 68.dp
        val mirrorTopPad = if (isNarrow) 104.dp else 6.dp
        val minimapSize = if (isNarrow) 62.dp else 94.dp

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

        // 3. Top-Left subtle floating Pause/Camera utilities (wide landscape) + Bottom-Left floating Speedometer!
        if (isNarrow) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 8.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TopGearClusterCard(hud = hud, compact = true)

                hud.careerMission?.let { mission ->
                    CareerMissionChip(mission = mission)
                }

                if (hud.policeActive && hud.policeAlertInfo != null) {
                    PolicePursuitChip(alert = hud.policeAlertInfo)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 10.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isUsingGamepad) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0x550F172A), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .testTag("hud_pause_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pausar Corrida",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onCycleCamera,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0x440F172A), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .testTag("hud_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Mudar Câmera",
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                hud.careerMission?.let { mission ->
                    CareerMissionChip(mission = mission)
                }
                if (hud.policeActive && hud.policeAlertInfo != null) {
                    PolicePursuitChip(alert = hud.policeAlertInfo)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(
                        start = 18.dp,
                        bottom = if (touchMode == TouchControlMode.JOYSTICK) 96.dp else 14.dp
                    )
            ) {
                TopGearClusterCard(hud = hud, compact = false)
            }
        }

        // 4. Top-Center: Authentic Rounded Automotive Trapezoid Rearview Mirror (GLES FBO cutout inside!)
        if (rearviewEnabled && hud.phase == GamePhase.PLAYING) {
            val threat = hud.incomingThreat
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = mirrorTopPad)
                    .width(mirrorWidth + 46.dp)
                    .height(mirrorHeight + 12.dp)
                    .testTag("rearview_mirror_frame")
            ) {
                // Exterior angled coral-red chevron bracket ticks flanking mirror housing
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cy = h * 0.50f
                    val chevronAlpha = if (threat) 0.96f else 0.72f
                    val cColor = Color(0xFFFF6B7A).copy(alpha = chevronAlpha)
                    val sw = if (threat) 4.4f else 3.2f
                    // Left < chevron + slanted bar
                    drawLine(cColor, Offset(10f, cy - 16f), Offset(2f, cy), strokeWidth = sw, cap = StrokeCap.Round)
                    drawLine(cColor, Offset(2f, cy), Offset(10f, cy + 16f), strokeWidth = sw, cap = StrokeCap.Round)
                    drawLine(cColor, Offset(17f, cy - 17f), Offset(12f, cy + 17f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
                    // Right > chevron + slanted bar
                    drawLine(cColor, Offset(w - 10f, cy - 16f), Offset(w - 2f, cy), strokeWidth = sw, cap = StrokeCap.Round)
                    drawLine(cColor, Offset(w - 2f, cy), Offset(w - 10f, cy + 16f), strokeWidth = sw, cap = StrokeCap.Round)
                    drawLine(cColor, Offset(w - 17f, cy - 17f), Offset(w - 12f, cy + 17f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
                }

                // Trapezoid automotive bezel shell around the transparent mirror glass cutout
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(mirrorWidth)
                        .height(mirrorHeight + 6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val topInset = w * 0.046f
                        val r = 18f
                        val outerPath = Path().apply {
                            moveTo(topInset + r, 2f)
                            lineTo(w - topInset - r, 2f)
                            quadraticTo(w - topInset, 2f, w - topInset + 3f, 2f + r)
                            lineTo(w - 2f, h - 8f - r)
                            quadraticTo(w - 2f, h - 8f, w - 2f - r, h - 8f)
                            // Tiny center bottom sensor tab housing red LED dot
                            lineTo(w * 0.60f, h - 8f)
                            lineTo(w * 0.56f, h - 1f)
                            lineTo(w * 0.44f, h - 1f)
                            lineTo(w * 0.40f, h - 8f)
                            lineTo(2f + r, h - 8f)
                            quadraticTo(2f, h - 8f, 2f, h - 8f - r)
                            lineTo(topInset - 3f, 2f + r)
                            quadraticTo(topInset, 2f, topInset + r, 2f)
                            close()
                        }
                        // Dark outer molded bezel ring (hollow — keeps glass cutout completely transparent!)
                        drawPath(
                            path = outerPath,
                            color = if (threat) Color(0xFF991B1B) else Color(0xFF141D28),
                            style = Stroke(width = 11f, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = outerPath,
                            brush = Brush.verticalGradient(
                                if (threat) listOf(Color(0xFFFB7185), Color(0xFF991B1B))
                                else listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF334155))
                            ),
                            style = Stroke(width = 5f, join = StrokeJoin.Round)
                        )
                        // Single tiny center-bottom automotive sensor LED dot (red!)
                        drawCircle(
                            color = if (threat) Color(0xFFFF334B) else Color(0xFFEF4444),
                            radius = 3.2f,
                            center = Offset(w * 0.5f, h - 4.5f)
                        )
                    }

                    // Transparent cutout bounds reported to GLES FBO rearview blit
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 10.dp)
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInRoot()
                                onUpdateMirrorRect(ScreenRectPx(b.left, b.top, b.width, b.height))
                            }
                    ) {
                        // Interior corner warning triangles (subtle when threat active!)
                        if (threat) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "Alerta à esquerda",
                                tint = Color(0xFFFFF1F2),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 10.dp, bottom = 4.dp)
                                    .size(18.dp)
                                    .background(Color(0xCCDC2626), RoundedCornerShape(4.dp))
                                    .padding(2.dp)
                            )
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "Alerta à direita",
                                tint = Color(0xFFFFF1F2),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 10.dp, bottom = 4.dp)
                                    .size(18.dp)
                                    .background(Color(0xCCDC2626), RoundedCornerShape(4.dp))
                                    .padding(2.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Top-Right: PURE FLOATING arcade Rank / Lap / Time / Best + Minimap + Real Top-6 Leaderboard (NO boxes!)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = if (isNarrow) 8.dp else 14.dp, top = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(if (isNarrow) 3.dp else 4.dp)
        ) {
            if (isNarrow && !isUsingGamepad) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCycleCamera,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0x550F172A), CircleShape)
                            .testTag("hud_camera_button")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Mudar Câmera", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0x660F172A), CircleShape)
                            .testTag("hud_pause_button")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pausar Corrida", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Row 1: Huge bold italic outlined Rank (6° / 12) + LAP + TIME / BEST (zero dark card behind!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 8.dp else 14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Top) {
                        OutlinedArcadeText(
                            text = "${hud.rank}",
                            fontSize = if (isNarrow) 26.sp else 38.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            strokeWidth = if (isNarrow) 6f else 8f
                        )
                        Column(
                            horizontalAlignment = Alignment.Start,
                            modifier = Modifier.padding(top = if (isNarrow) 2.dp else 4.dp)
                        ) {
                            OutlinedArcadeText(
                                text = "°",
                                fontSize = if (isNarrow) 12.sp else 16.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                strokeWidth = 5f
                            )
                            OutlinedArcadeText(
                                text = "/${hud.totalRacers}",
                                fontSize = if (isNarrow) 11.sp else 16.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                strokeWidth = 5f
                            )
                        }
                    }
                    OutlinedArcadeText(
                        text = if (hud.isPointToPoint) "${hud.routeProgressPct}%" else "LAP ${hud.lap} / ${hud.totalLaps}",
                        fontSize = if (isNarrow) 9.sp else 12.5.sp,
                        color = if (!hud.isPointToPoint && hud.lap >= hud.totalLaps) Color(0xFFFF6B7A) else Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        strokeWidth = 4.5f
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier.padding(top = if (isNarrow) 2.dp else 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedArcadeText(
                            text = "TIME",
                            fontSize = if (isNarrow) 8.5.sp else 11.sp,
                            color = Color(0xFFE2E8F0),
                            fontWeight = FontWeight.ExtraBold,
                            strokeWidth = 4f
                        )
                        OutlinedArcadeText(
                            text = formatRaceTime(hud.raceTime),
                            fontSize = if (isNarrow) 10.5.sp else 14.5.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            strokeWidth = 4.5f
                        )
                    }
                    if (hud.bestLapTime > 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedArcadeText(
                                text = "BEST",
                                fontSize = if (isNarrow) 8.5.sp else 11.sp,
                                color = Color(0xFFE2E8F0),
                                fontWeight = FontWeight.ExtraBold,
                                strokeWidth = 4f
                            )
                            OutlinedArcadeText(
                                text = formatRaceTime(hud.bestLapTime),
                                fontSize = if (isNarrow) 10.5.sp else 14.5.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                strokeWidth = 4.5f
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
private fun OutlinedArcadeText(
    text: String,
    fontSize: TextUnit,
    color: Color = Color.White,
    fontWeight: FontWeight = FontWeight.Black,
    strokeWidth: Float = 6f,
    letterSpacing: TextUnit = 0.3.sp,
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
            maxLines = 1,
            style = TextStyle(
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
            maxLines = 1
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
    val hpFrac = (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val nitroFrac = if (hud.boostActive) (hud.boostRemaining / 3.0f).coerceIn(0.20f, 1f) else (hud.rpmRatio * 0.70f).coerceIn(0.12f, 1f)

    // PURE FLOATING arcade gauge (ZERO dark rectangle card behind it!)
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp)
    ) {
        // Big slanted white outlined speed readout: "242 KM/H"
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = if (compact) 16.dp else 36.dp)
        ) {
            OutlinedArcadeText(
                text = "${hud.speedKmh}",
                fontSize = if (compact) 28.sp else 40.sp,
                color = if (hud.boostActive) Color(0xFFE0F2FE) else Color.White,
                fontWeight = FontWeight.Black,
                strokeWidth = if (compact) 6.5f else 9f
            )
            OutlinedArcadeText(
                text = "KM/H",
                fontSize = if (compact) 10.sp else 13.5.sp,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                strokeWidth = 5f,
                modifier = Modifier.padding(bottom = if (compact) 4.dp else 6.dp)
            )
        }

        // Custom-drawn arched wing-shaped segmented RPM bar matching reference image!
        val rpmW = if (compact) 128.dp else 188.dp
        val rpmH = if (compact) 22.dp else 30.dp
        Canvas(modifier = Modifier.width(rpmW).height(rpmH)) {
            val w = size.width
            val h = size.height
            val segCount = 14
            val activeSegs = (hud.rpmRatio * segCount).roundToInt().coerceIn(0, segCount)

            // Outer arched wing shell backdrop & crisp light outline
            val shell = Path().apply {
                moveTo(2f, h - 2f)
                quadraticTo(w * 0.14f, 4f, w * 0.36f, 2f)
                lineTo(w - 2f, 2f)
                lineTo(w - 9f, h * 0.56f)
                lineTo(w * 0.34f, h * 0.56f)
                quadraticTo(w * 0.18f, h * 0.58f, 12f, h - 2f)
                close()
            }
            drawPath(shell, Color(0xAA0B1220))
            drawPath(shell, Color.White.copy(alpha = 0.85f), style = Stroke(width = 2.2f, join = StrokeJoin.Round))

            // 14 slanted parallelogram segments following the curved wing!
            val startX = w * 0.11f
            val endX = w * 0.94f
            val spanX = endX - startX
            val stepX = spanX / segCount
            for (s in 0 until segCount) {
                val frac = s / segCount.toFloat()
                val segColor = when {
                    s >= activeSegs -> Color.White.copy(alpha = 0.18f)
                    frac < 0.28f -> Color(0xFF10B981) // emerald
                    frac < 0.48f -> Color(0xFF22C55E) // bright green
                    frac < 0.64f -> Color(0xFFFACC15) // sunny yellow
                    frac < 0.82f -> Color(0xFFF97316) // sporty orange
                    else -> Color(0xFFEF4444)         // vivid red
                }
                val x0 = startX + s * stepX + 1.5f
                val x1 = x0 + stepX - 3.2f
                val archDrop = ((1f - (frac / 0.35f)).coerceIn(0f, 1f)).let { it * it } * (h * 0.44f)
                val yTop = 5f + archDrop
                val yBot = h * 0.50f + archDrop
                val slant = 4.5f
                val segPath = Path().apply {
                    moveTo(x0 + slant, yTop)
                    lineTo(x1 + slant, yTop)
                    lineTo(x1, yBot)
                    lineTo(x0, yBot)
                    close()
                }
                drawPath(segPath, segColor)
            }
        }

        // Bottom strip: NITRO label + glowing cyan white-bordered pill bar + white-framed gear box [5]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            OutlinedArcadeText(
                text = "NITRO",
                fontSize = if (compact) 9.sp else 11.5.sp,
                color = Color.White,
                fontWeight = FontWeight.Black,
                strokeWidth = 4.5f
            )
            // Slanted cyan NITRO pill bar with white rim
            Canvas(
                modifier = Modifier
                    .width(if (compact) 58.dp else 88.dp)
                    .height(if (compact) 9.dp else 11.dp)
            ) {
                val w = size.width; val h = size.height
                drawRoundRect(
                    color = Color(0xAA0B1220),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h * 0.45f, h * 0.45f)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        if (hud.boostActive) listOf(Color(0xFF06B6D4), Color(0xFF7DD3FC), Color.White)
                        else listOf(Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFFBAE6FD))
                    ),
                    topLeft = Offset(2f, 2f),
                    size = Size(((w - 4f) * nitroFrac).coerceAtLeast(6f), h - 4f),
                    cornerRadius = CornerRadius(h * 0.38f, h * 0.38f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h * 0.45f, h * 0.45f),
                    style = Stroke(width = 1.6f)
                )
            }
            // Crisp white-bordered gear badge [5] with subtle glow
            Box(
                modifier = Modifier
                    .size(if (compact) 26.dp else 32.dp)
                    .background(Color(0x880B1220), RoundedCornerShape(6.dp))
                    .border(2.2.dp, Color.White, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                OutlinedArcadeText(
                    text = "${hud.gear}",
                    fontSize = if (compact) 15.sp else 19.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    strokeWidth = 3f
                )
            }
        }

        // Ultra-slim armor bar kept cleanly below so health info stays readable
        Box(
            modifier = Modifier
                .width(if (compact) 108.dp else 156.dp)
                .height(3.5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0x660B1220))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(hpFrac)
                    .background(if (hpFrac < 0.35f) CombatColors.RoseAlert else Color(0xFF4ADE80))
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
