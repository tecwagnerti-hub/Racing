package com.example.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.example.combatroad.model.PowerUpSlotUi
import com.example.combatroad.model.TouchControlState
import com.example.ui.theme.AaaRacingPedal
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.chamferShape
import kotlin.math.hypot

private enum class TouchZoneKind { LEFT, RIGHT, BRAKE, DRIFT }

private fun classifyTouchZone(
    u: Float,
    v: Float,
    showBrake: Boolean,
    showDrift: Boolean
): TouchZoneKind {
    if (u < 0.34f) return TouchZoneKind.LEFT
    if (u > 0.66f) return TouchZoneKind.RIGHT
    if (showBrake && showDrift) return if (v < 0.48f) TouchZoneKind.BRAKE else TouchZoneKind.DRIFT
    if (showBrake) return TouchZoneKind.BRAKE
    if (showDrift) return TouchZoneKind.DRIFT
    return if (u < 0.5f) TouchZoneKind.LEFT else TouchZoneKind.RIGHT
}

@Composable
fun ScreenTouchZonesOverlay(
    flipped180: Boolean = false,
    compact: Boolean = false,
    slots: List<PowerUpSlotUi> = emptyList(),
    touchState: TouchControlState,
    testTagPrefix: String = "touch_zones",
    showBrakeControl: Boolean = true,
    showDriftControl: Boolean = true,
    onTapNormalized: ((normX: Float, normY: Float) -> Boolean)? = null,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    val activePointers = remember { mutableStateMapOf<PointerId, TouchZoneKind>() }

    var leftOn by remember { mutableStateOf(false) }
    var rightOn by remember { mutableStateOf(false) }
    var brakeOn by remember { mutableStateOf(false) }
    var driftOn by remember { mutableStateOf(false) }

    fun syncState() {
        var l = false
        var r = false
        var b = false
        var d = false
        for (kind in activePointers.values) {
            when (kind) {
                TouchZoneKind.LEFT -> l = true
                TouchZoneKind.RIGHT -> r = true
                TouchZoneKind.BRAKE -> b = true
                TouchZoneKind.DRIFT -> d = true
            }
        }
        leftOn = l
        rightOn = r
        brakeOn = b
        driftOn = d
        touchState.steer = (if (l) 1f else 0f) + (if (r) -1f else 0f)
        touchState.brake = b
        touchState.drift = d
    }

    DisposableEffect(touchState) {
        onDispose {
            activePointers.clear()
            touchState.steer = 0f
            touchState.brake = false
            touchState.drift = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(testTagPrefix)
            .onSizeChanged { boxSize = it }
            .pointerInput(flipped180, boxSize, slots) {
                awaitPointerEventScope {
                    val bagCapturedIds = mutableSetOf<PointerId>()
                    while (true) {
                        val event = awaitPointerEvent()
                        val w = boxSize.width.coerceAtLeast(1).toFloat()
                        val h = boxSize.height.coerceAtLeast(1).toFloat()
                        for (change in event.changes) {
                            if (change.pressed && !change.previousPressed) {
                                val nx = (change.position.x / w).coerceIn(0f, 1f)
                                val ny = (change.position.y / h).coerceIn(0f, 1f)
                                // If flipped180 by parent graphicsLayer, event.position is already in local layout coordinates
                                val minDim = kotlin.math.min(w, h)
                                val bagHitRadius = kotlin.math.max(72f, minDim * 0.082f)
                                val tappedBag = slots.any { s ->
                                    if (!s.visible || s.type == null) false
                                    else {
                                        val sx = if (flipped180) 1f - s.normX else s.normX
                                        val sy = if (flipped180) 1f - s.normY else s.normY
                                        hypot((nx - sx) * w, (ny - sy) * h) <= bagHitRadius
                                    }
                                }
                                if (tappedBag && onTapNormalized?.invoke(nx, ny) == true) {
                                    bagCapturedIds.add(change.id)
                                    change.consume()
                                    continue
                                }
                                activePointers[change.id] = classifyTouchZone(nx, ny, showBrakeControl, showDriftControl)
                                change.consume()
                            } else if (change.pressed) {
                                if (!bagCapturedIds.contains(change.id)) {
                                    val nx = (change.position.x / w).coerceIn(0f, 1f)
                                    val ny = (change.position.y / h).coerceIn(0f, 1f)
                                    activePointers[change.id] = classifyTouchZone(nx, ny, showBrakeControl, showDriftControl)
                                    change.consume()
                                }
                            } else {
                                bagCapturedIds.remove(change.id)
                                activePointers.remove(change.id)
                            }
                        }
                        syncState()
                    }
                }
            }
    ) {
        val circleSize = if (compact) 28.dp else 40.dp
        val steerAlignStart = if (compact) Alignment.CenterStart else Alignment.BottomStart
        val steerAlignEnd = if (compact) Alignment.CenterEnd else Alignment.BottomEnd
        val steerBottomPad = if (compact) 0.dp else 36.dp
        // Left Steer indicator
        Box(
            modifier = Modifier
                .align(steerAlignStart)
                .padding(start = if (compact) 8.dp else 16.dp, bottom = steerBottomPad)
                .size(if (compact) 34.dp else 46.dp)
                .aaaCarbonGlassPanel(
                    accent = if (leftOn) CombatColors.CyanNeon else Color.White.copy(alpha = 0.25f),
                    shape = chamferShape(9f, topLeftBottomRightOnly = false),
                    baseAlpha = if (leftOn) 0.85f else 0.38f,
                    borderWidth = if (leftOn) 1.8.dp else 1.dp,
                    showCornerTicks = leftOn
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Virar à Esquerda",
                tint = if (leftOn) CombatColors.CyanNeon else Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(if (compact) 20.dp else 26.dp)
            )
        }

        // Right Steer indicator
        Box(
            modifier = Modifier
                .align(steerAlignEnd)
                .padding(end = if (compact) 8.dp else 16.dp, bottom = steerBottomPad)
                .size(if (compact) 34.dp else 46.dp)
                .aaaCarbonGlassPanel(
                    accent = if (rightOn) CombatColors.CyanNeon else Color.White.copy(alpha = 0.25f),
                    shape = chamferShape(9f, topLeftBottomRightOnly = false),
                    baseAlpha = if (rightOn) 0.85f else 0.38f,
                    borderWidth = if (rightOn) 1.8.dp else 1.dp,
                    showCornerTicks = rightOn
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Virar à Direita",
                tint = if (rightOn) CombatColors.CyanNeon else Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(if (compact) 20.dp else 26.dp)
            )
        }

        // Semi-transparent Brake pedal feedback in center when braking
        AnimatedVisibility(
            visible = showBrakeControl && brakeOn,
            enter = fadeIn(tween(80)) + scaleIn(spring(dampingRatio = 0.65f, stiffness = 900f), initialScale = 0.82f),
            exit = fadeOut(tween(150)) + scaleOut(tween(140), targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = if (compact) 60.dp else 80.dp)
        ) {
            AaaRacingPedal(
                label = "FREIO",
                accent = CombatColors.RoseAlert,
                pressed = true,
                semiTransparent = true,
                modifier = Modifier.size(width = 96.dp, height = 128.dp)
            )
        }

        // Top Center Brake chip
        if (showBrakeControl) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (compact) 28.dp else 54.dp)
                    .background(
                        if (brakeOn) CombatColors.RoseAlert.copy(alpha = 0.72f) else CombatColors.DeepSpace.copy(alpha = 0.32f),
                        chamferShape(6f)
                    )
                    .border(
                        1.dp,
                        if (brakeOn) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f),
                        chamferShape(6f)
                    )
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "FREAR",
                    color = Color.White.copy(alpha = if (brakeOn) 1f else 0.45f),
                    fontFamily = OrbitronFamily,
                    fontSize = if (compact) 7.5.sp else 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Semi-transparent Drift pedal feedback when drifting
        AnimatedVisibility(
            visible = showDriftControl && driftOn,
            enter = fadeIn(tween(80)) + scaleIn(spring(dampingRatio = 0.65f, stiffness = 900f), initialScale = 0.82f),
            exit = fadeOut(tween(150)) + scaleOut(tween(140), targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (compact) 30.dp else 44.dp)
        ) {
            AaaRacingPedal(
                label = "DRIFT",
                accent = CombatColors.AmberGold,
                pressed = true,
                semiTransparent = true,
                tiltDeg = -4f,
                modifier = Modifier.size(width = 96.dp, height = 126.dp)
            )
        }

        // Bottom Center Drift chip
        if (showDriftControl) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (compact) 6.dp else 14.dp)
                    .background(
                        if (driftOn) CombatColors.AmberGold.copy(alpha = 0.78f) else CombatColors.DeepSpace.copy(alpha = 0.32f),
                        chamferShape(6f)
                    )
                    .border(
                        1.dp,
                        if (driftOn) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f),
                        chamferShape(6f)
                    )
                    .padding(horizontal = 12.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "DRIFT",
                    color = if (driftOn) CombatColors.DeepSpace else Color.White.copy(alpha = 0.45f),
                    fontFamily = OrbitronFamily,
                    fontSize = if (compact) 7.5.sp else 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
