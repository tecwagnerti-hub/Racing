package com.example.ui.hud

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.PowerUpSlotUi
import com.example.combatroad.model.PowerUpType
import com.example.combatroad.model.TouchControlState
import com.example.ui.theme.AaaCompactShape
import com.example.ui.theme.AaaRacingPedal
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.aaaGlowHalo
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil

@Composable
fun VirtualControlsOverlay(
    slots: List<PowerUpSlotUi>,
    activeSlot: Int,
    autoAccelerate: Boolean,
    controlsLocked: Boolean,
    touchState: TouchControlState,
    onFirePowerUp: (backward: Boolean?) -> Unit,
    onDropPowerUp: () -> Unit,
    onCycleSlot: () -> Unit,
    showPowerUpControls: Boolean = true,
    showBrakeControl: Boolean = true,
    showDriftControl: Boolean = true,
    modifier: Modifier = Modifier
) {
    var steerVal by remember { mutableFloatStateOf(0f) } // +1 = left, -1 = right
    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var driftPressed by remember { mutableStateOf(false) }
    var lookBackPressed by remember { mutableStateOf(false) }

    val activeSlotUi = slots.getOrNull(activeSlot)
    val activePowerUp = activeSlotUi?.type
    val activeMeta = activePowerUp?.let { Catalog.POWERUP_META[it] }
    val activeColor = activeMeta?.let { Color(it.colorHex) } ?: CombatColors.CyanNeon
    val hasAnyPowerUp = slots.any { it.type != null }

    DisposableEffect(touchState) {
        onDispose {
            touchState.steer = 0f
            touchState.throttle = false
            touchState.brake = false
            touchState.drift = false
            touchState.lookBack = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("virtual_controls")
    ) {
        // Left: Tactile Virtual Analog Stick (Analógico Virtual)
        VirtualAnalogStick(
            steerVal = steerVal,
            onSteerChange = { next ->
                steerVal = next
                touchState.steer = next
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 4.dp, start = 4.dp)
        )

        // Right: Sleek Power-Up Actions + Look Back + Drift + Brake + Accel
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Action Row: Look Back (Hold) | Drop Power-Up | Cycle/Select Power-Up | Use Power-Up
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Olhar para trás (hold)
                HoldIconButton(
                    icon = Icons.Filled.Visibility,
                    contentDesc = "Olhar para Trás",
                    active = lookBackPressed,
                    activeBg = CombatColors.CyanNeon,
                    activeFg = CombatColors.DeepSpace,
                    idleBorder = CombatColors.CyanNeon.copy(alpha = 0.48f),
                    idleFg = CombatColors.CyanNeon,
                    tag = "virtual_look_back",
                    onPressedChange = { p ->
                        lookBackPressed = p
                        touchState.lookBack = p
                    }
                )

                // Dropar power-up na pista
                if (showPowerUpControls) {
                    ActionIconButton(
                        icon = Icons.Filled.ArrowDownward,
                        label = "DROP",
                        enabled = !controlsLocked && activePowerUp != null,
                        accent = activeColor,
                        tag = "virtual_drop_powerup",
                        onClick = { if (!controlsLocked && activePowerUp != null) onDropPowerUp() }
                    )

                    // Selecionar / trocar power-up
                    ActionIconButton(
                        icon = Icons.Filled.SwapHoriz,
                        label = "TROCAR",
                        enabled = !controlsLocked && hasAnyPowerUp,
                        accent = Color.White,
                        tag = "virtual_swap_slot",
                        onClick = { if (!controlsLocked && hasAnyPowerUp) onCycleSlot() }
                    )

                    // Usar power-up (primary chamfered carbon-glass trigger with reactive aura)
                    Box(
                        modifier = Modifier
                            .size(width = 72.dp, height = 62.dp)
                            .aaaGlowHalo(activeColor, alpha = if (activePowerUp != null) 0.34f else 0f)
                            .aaaCarbonGlassPanel(
                                accent = if (activePowerUp != null) activeColor else Color.White.copy(alpha = 0.28f),
                                shape = AaaCompactShape,
                                baseAlpha = 0.88f,
                                borderWidth = if (activePowerUp != null) 2.2.dp else 1.1.dp,
                                showCornerTicks = true
                            )
                            .testTag("virtual_fire")
                            .pointerInput(controlsLocked, activePowerUp, lookBackPressed) {
                                detectTapGestures {
                                    if (!controlsLocked && activePowerUp != null) {
                                        onFirePowerUp(if (lookBackPressed) true else null)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (activePowerUp != null) {
                            PowerUpGlyph(type = activePowerUp, size = 42.dp)
                            if (activeMeta?.canFireBackward == true && (lookBackPressed || activeMeta.defaultBackward)) {
                                Text(
                                    text = "TRÁS",
                                    color = CombatColors.DeepSpace,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(2.dp)
                                        .background(if (lookBackPressed) CombatColors.CyanNeon else activeColor, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 3.dp)
                                )
                            }
                            val charges = activeSlotUi.charges
                            if (charges > 1 || activePowerUp == PowerUpType.BOLT) {
                                Text(
                                    text = "x$charges",
                                    color = CombatColors.DeepSpace,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp)
                                        .background(activeColor, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 3.dp)
                                )
                            }
                            if (activeSlotUi.expireTimer > 0f) {
                                Text(
                                    text = "${ceil(activeSlotUi.expireTimer).toInt()}s",
                                    color = CombatColors.DeepSpace,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 3.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = "Usar Power-Up",
                                tint = CombatColors.SlateMuted.copy(alpha = 0.65f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Driving Row: Machined Aluminum Pedals (Drift | Freiar | Acelerar)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (showDriftControl) {
                    HoldPedalButton(
                        label = "DRIFT",
                        active = driftPressed,
                        accent = CombatColors.AmberGold,
                        widthDp = 66,
                        heightDp = 76,
                        tiltDeg = -4f,
                        tag = "virtual_drift",
                        onPressedChange = { p ->
                            driftPressed = p
                            touchState.drift = p
                        }
                    )
                }
                if (showBrakeControl) {
                    HoldPedalButton(
                        label = "FREIO",
                        active = brakePressed,
                        accent = CombatColors.RoseAlert,
                        widthDp = 76,
                        heightDp = 86,
                        tiltDeg = 0f,
                        tag = "virtual_brake",
                        onPressedChange = { p ->
                            brakePressed = p
                            touchState.brake = p
                        }
                    )
                }
                HoldPedalButton(
                    label = if (autoAccelerate) "AUTO" else "ACEL",
                    active = gasPressed || autoAccelerate,
                    accent = CombatColors.EmeraldGo,
                    widthDp = if (autoAccelerate) 60 else 74,
                    heightDp = if (autoAccelerate) 72 else 98,
                    tiltDeg = 3f,
                    tag = "virtual_gas",
                    onPressedChange = { p ->
                        gasPressed = p
                        touchState.throttle = p
                    }
                )
            }
        }
    }
}

/**
 * Smooth tactile virtual analog stick (thumbstick): drag left/right to steer.
 * Returns automatically to center with a snappy spring when released.
 * Convention: positive steer = LEFT, negative steer = RIGHT (exact parity with touch/keyboard/gamepad).
 */
@Composable
private fun VirtualAnalogStick(
    steerVal: Float,
    onSteerChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var stickSize by remember { mutableStateOf(IntSize(1, 1)) }
    val currentOnSteerChange by rememberUpdatedState(onSteerChange)

    var touchOffsetX by remember { mutableFloatStateOf(0f) }
    var touchOffsetY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val animatedKnobX by animateFloatAsState(
        targetValue = if (isDragging) touchOffsetX else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = if (isDragging) 2500f else 620f),
        label = "stick_knob_x"
    )
    val animatedKnobY by animateFloatAsState(
        targetValue = if (isDragging) touchOffsetY else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = if (isDragging) 2500f else 620f),
        label = "stick_knob_y"
    )

    DisposableEffect(Unit) {
        onDispose { currentOnSteerChange(0f) }
    }

    Box(
        modifier = modifier
            .size(136.dp)
            .clip(CircleShape)
            .onSizeChanged { stickSize = it }
            .testTag("virtual_analog_stick")
            .pointerInput(stickSize) {
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    var lastEmitted = 0f
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val activePtr = activePointerId?.let { id ->
                                ev.changes.firstOrNull { it.id == id && it.pressed }
                            } ?: ev.changes.firstOrNull { it.pressed && !it.previousPressed }

                            if (activePtr != null) {
                                activePointerId = activePtr.id
                                isDragging = true
                                val cx = (stickSize.width * 0.5f).coerceAtLeast(1f)
                                val cy = (stickSize.height * 0.5f).coerceAtLeast(1f)
                                val maxRadius = cx * 0.62f
                                val dx = activePtr.position.x - cx
                                val dy = activePtr.position.y - cy
                                val dist = kotlin.math.hypot(dx, dy)
                                val clampedDist = kotlin.math.min(dist, maxRadius)
                                val angle = atan2(dy, dx)
                                val clampedX = if (dist > 0.001f) kotlin.math.cos(angle) * clampedDist else 0f
                                val clampedY = if (dist > 0.001f) kotlin.math.sin(angle) * clampedDist else 0f
                                touchOffsetX = clampedX
                                touchOffsetY = clampedY

                                // Steering: left is positive, right is negative
                                val normX = -(clampedX / maxRadius).coerceIn(-1f, 1f)
                                val nextSteer = if (abs(normX) < 0.05f) 0f else normX
                                if (nextSteer != lastEmitted) {
                                    lastEmitted = nextSteer
                                    currentOnSteerChange(nextSteer)
                                }
                                activePtr.consume()
                            } else {
                                // Finger lifted or cancelled
                                activePointerId = null
                                isDragging = false
                                touchOffsetX = 0f
                                touchOffsetY = 0f
                                if (lastEmitted != 0f) {
                                    lastEmitted = 0f
                                    currentOnSteerChange(0f)
                                }
                            }
                        }
                    } finally {
                        isDragging = false
                        touchOffsetX = 0f
                        touchOffsetY = 0f
                        if (lastEmitted != 0f) {
                            currentOnSteerChange(0f)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = Offset(w * 0.5f, h * 0.5f)
            val baseRadius = size.minDimension * 0.46f
            val maxTravel = baseRadius * 0.62f
            val knobRadius = size.minDimension * 0.22f

            // 1. Translucent frosted dark backing disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x770F172A), Color(0xAA020617), Color(0x55000000)),
                    center = c,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = c
            )

            // Outer metallic rim
            drawCircle(
                color = Color.White.copy(alpha = 0.24f),
                radius = baseRadius,
                center = c,
                style = Stroke(width = 2.5f)
            )

            // Outer glow ring & active steering sweep arc when steering
            if (abs(steerVal) > 0.04f) {
                val arcColor = if (abs(steerVal) > 0.78f) CombatColors.AmberGold else CombatColors.CyanNeon
                drawCircle(
                    color = arcColor.copy(alpha = 0.34f * abs(steerVal)),
                    radius = baseRadius - 2f,
                    center = c,
                    style = Stroke(width = 6f)
                )
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = -steerVal * 82f,
                    useCenter = false,
                    topLeft = Offset(c.x - baseRadius + 4f, c.y - baseRadius + 4f),
                    size = Size((baseRadius - 4f) * 2f, (baseRadius - 4f) * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }

            // Travel limit guide track ring
            drawCircle(
                color = Color(0x3364748B),
                radius = maxTravel,
                center = c,
                style = Stroke(width = 1.5f)
            )

            // Directional crosshair ticks (Left, Right, Up, Down)
            val tickColor = Color.White.copy(alpha = 0.35f)
            val leftActiveColor = if (steerVal > 0.08f) CombatColors.CyanNeon else tickColor
            val rightActiveColor = if (steerVal < -0.08f) CombatColors.CyanNeon else tickColor

            // Left tick / indicator
            drawLine(leftActiveColor, Offset(c.x - baseRadius + 6f, c.y), Offset(c.x - maxTravel - 4f, c.y), strokeWidth = if (steerVal > 0.08f) 3.5f else 2f)
            // Right tick / indicator
            drawLine(rightActiveColor, Offset(c.x + maxTravel + 4f, c.y), Offset(c.x + baseRadius - 6f, c.y), strokeWidth = if (steerVal < -0.08f) 3.5f else 2f)
            // Top and bottom ticks
            drawLine(tickColor, Offset(c.x, c.y - baseRadius + 6f), Offset(c.x, c.y - maxTravel - 4f), strokeWidth = 2f)
            drawLine(tickColor, Offset(c.x, c.y + maxTravel + 4f), Offset(c.x, c.y + baseRadius - 6f), strokeWidth = 2f)

            // 2. Elastic neon tether from center to knob
            val knobCenter = Offset(c.x + animatedKnobX, c.y + animatedKnobY)
            val tetherDist = kotlin.math.hypot(animatedKnobX, animatedKnobY)
            if (tetherDist > 4f) {
                drawLine(
                    color = CombatColors.CyanNeon.copy(alpha = (tetherDist / maxTravel).coerceIn(0.2f, 0.75f)),
                    start = c,
                    end = knobCenter,
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round
                )
            }

            // 3. Center base socket indentation
            drawCircle(color = Color(0xAA020617), radius = knobRadius * 0.55f, center = c)

            // 4. Analog Knob (Manopla do Analógico)
            // Shadow behind knob
            drawCircle(
                color = Color(0x88000000),
                radius = knobRadius + 3f,
                center = Offset(knobCenter.x + 2f, knobCenter.y + 3f)
            )
            // Main knob body (radial gradient)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)),
                    center = knobCenter,
                    radius = knobRadius
                ),
                radius = knobRadius,
                center = knobCenter
            )
            // Tactile grip ridge
            drawCircle(
                color = if (isDragging) CombatColors.CyanNeon else Color.White.copy(alpha = 0.35f),
                radius = knobRadius,
                center = knobCenter,
                style = Stroke(width = 2.5f)
            )
            // Inner concentric texture grip
            drawCircle(
                color = Color.White.copy(alpha = 0.15f),
                radius = knobRadius * 0.65f,
                center = knobCenter,
                style = Stroke(width = 1.5f)
            )
            // Center neon gem / LED
            drawCircle(
                color = if (isDragging || abs(steerVal) > 0.05f) CombatColors.CyanNeon else CombatColors.CyanNeon.copy(alpha = 0.45f),
                radius = knobRadius * 0.24f,
                center = knobCenter
            )
            drawCircle(
                color = Color.White,
                radius = knobRadius * 0.10f,
                center = knobCenter
            )
        }
    }
}

@Composable
private fun ActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(width = 54.dp, height = 52.dp)
            .aaaCarbonGlassPanel(
                accent = if (enabled) accent else Color.White.copy(alpha = 0.16f),
                shape = AaaCompactShape,
                baseAlpha = if (enabled) 0.86f else 0.50f,
                borderWidth = 1.2.dp,
                showCornerTicks = enabled
            )
            .testTag(tag)
            .pointerInput(enabled) {
                detectTapGestures { if (enabled) onClick() }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) accent else CombatColors.SlateMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = if (enabled) Color.White.copy(alpha = 0.94f) else CombatColors.SlateMuted.copy(alpha = 0.45f),
            fontFamily = OrbitronFamily,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HoldIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    active: Boolean,
    activeBg: Color,
    activeFg: Color,
    idleBorder: Color,
    idleFg: Color,
    tag: String,
    onPressedChange: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 50.dp, height = 52.dp)
            .aaaCarbonGlassPanel(
                accent = if (active) Color.White else idleBorder,
                shape = AaaCompactShape,
                baseAlpha = if (active) 0.95f else 0.84f,
                borderWidth = if (active) 1.8.dp else 1.2.dp,
                showCornerTicks = active
            )
            .then(if (active) Modifier.background(activeBg.copy(alpha = 0.88f), AaaCompactShape) else Modifier)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val down = ev.changes.any { it.pressed }
                        onPressedChange(down)
                        ev.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (active) activeFg else idleFg,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun HoldPedalButton(
    label: String,
    active: Boolean,
    accent: Color,
    widthDp: Int,
    heightDp: Int,
    tiltDeg: Float,
    tag: String,
    onPressedChange: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val down = ev.changes.any { it.pressed }
                        onPressedChange(down)
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        AaaRacingPedal(
            label = label,
            accent = accent,
            pressed = active,
            semiTransparent = false,
            tiltDeg = tiltDeg,
            modifier = Modifier.fillMaxSize()
        )
    }
}
