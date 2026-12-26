package com.example.ui.hud

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.ControlSettings
import com.example.combatroad.model.ControlsSideLayout
import com.example.combatroad.model.PowerUpSlotUi
import com.example.combatroad.model.PowerUpType
import com.example.combatroad.model.TouchControlState
import com.example.ui.theme.CombatColors
import kotlin.math.abs
import kotlin.math.ceil

@Composable
fun TiltControlsOverlay(
    slots: List<PowerUpSlotUi>,
    activeSlot: Int,
    autoAccelerate: Boolean,
    controlsLocked: Boolean,
    controlSettings: ControlSettings,
    touchState: TouchControlState,
    onFirePowerUp: (backward: Boolean?) -> Unit,
    onDropPowerUp: () -> Unit,
    onCycleSlot: () -> Unit,
    onCalibrateHaptic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var steerVal by remember { mutableFloatStateOf(0f) }
    var rawGravitySteer by remember { mutableFloatStateOf(0f) }
    var zeroOffset by remember { mutableFloatStateOf(0f) }
    var sensorAvailable by remember { mutableStateOf(true) }

    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var driftPressed by remember { mutableStateOf(false) }
    var lookBackPressed by remember { mutableStateOf(false) }

    val currentSettings by rememberUpdatedState(controlSettings)
    val currentZeroOffset by rememberUpdatedState(zeroOffset)

    DisposableEffect(context, touchState) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            sensorAvailable = false
            onDispose {
                touchState.steer = 0f
                touchState.throttle = false
                touchState.brake = false
                touchState.drift = false
                touchState.lookBack = false
            }
        } else {
            sensorAvailable = true
            var smoothed = 0f
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                        ?: Surface.ROTATION_0
                    val gx = event.values.getOrElse(0) { 0f }
                    val gy = event.values.getOrElse(1) { 0f }
                    val gNorm = SensorManager.GRAVITY_EARTH.coerceAtLeast(1f)

                    // Positive steer = LEFT, Negative steer = RIGHT (matches VirtualControlsOverlay / Gamepad)
                    val axis = when (rotation) {
                        Surface.ROTATION_90 -> -gy / gNorm
                        Surface.ROTATION_270 -> gy / gNorm
                        Surface.ROTATION_180 -> -gx / gNorm
                        else -> gx / gNorm
                    }
                    rawGravitySteer = axis

                    val cfg = currentSettings
                    val centered = axis - currentZeroOffset
                    val inv = if (cfg.tiltInvert) -centered else centered
                    // Map ~0.48g tilt (~28 deg) at 1.0x sensitivity to full steering lock
                    val scaled = (inv / 0.48f) * cfg.tiltSensitivity
                    val dz = cfg.tiltDeadzone.coerceIn(0f, 0.25f)
                    val magnitude = abs(scaled)
                    val deadzoned = if (magnitude <= dz) {
                        0f
                    } else {
                        val remapped = ((magnitude - dz) / (1f - dz).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                        if (scaled > 0f) remapped else -remapped
                    }
                    smoothed = smoothed * 0.72f + deadzoned * 0.28f
                    val out = if (abs(smoothed) < 0.015f) 0f else smoothed.coerceIn(-1f, 1f)
                    steerVal = out
                    touchState.steer = out
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)

            onDispose {
                sensorManager.unregisterListener(listener)
                touchState.steer = 0f
                touchState.throttle = false
                touchState.brake = false
                touchState.drift = false
                touchState.lookBack = false
            }
        }
    }

    val activeSlotUi = slots.getOrNull(activeSlot)
    val activePowerUp = activeSlotUi?.type
    val activeMeta = activePowerUp?.let { Catalog.POWERUP_META[it] }
    val activeColor = activeMeta?.let { Color(it.colorHex) } ?: CombatColors.CyanNeon
    val hasAnyPowerUp = slots.any { it.type != null }

    val drivingControls: @Composable (Alignment.Horizontal) -> Unit = { align ->
        Column(
            horizontalAlignment = align,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (controlSettings.showDriftControl) {
                    TiltHoldButton(
                        label = "DRIFT",
                        active = driftPressed,
                        activeBg = CombatColors.AmberGold,
                        activeText = CombatColors.DeepSpace,
                        idleBorder = CombatColors.AmberGold.copy(alpha = 0.62f),
                        idleText = CombatColors.AmberLight,
                        widthDp = 68,
                        heightDp = 58,
                        tag = "tilt_drift",
                        onPressedChange = { p ->
                            driftPressed = p
                            touchState.drift = p
                        }
                    )
                }
                if (controlSettings.showBrakeControl) {
                    TiltHoldButton(
                        label = "FREIO",
                        active = brakePressed,
                        activeBg = CombatColors.RoseAlert,
                        activeText = Color.White,
                        idleBorder = CombatColors.RoseAlert.copy(alpha = 0.65f),
                        idleText = Color(0xFFFDA4AF),
                        widthDp = 76,
                        heightDp = 60,
                        tag = "tilt_brake",
                        onPressedChange = { p ->
                            brakePressed = p
                            touchState.brake = p
                        }
                    )
                }
                if (!autoAccelerate) {
                    TiltHoldButton(
                        label = "ACEL",
                        active = gasPressed,
                        activeBg = CombatColors.EmeraldGo,
                        activeText = CombatColors.DeepSpace,
                        idleBorder = CombatColors.EmeraldGo.copy(alpha = 0.62f),
                        idleText = Color(0xFF6EE7B7),
                        widthDp = 78,
                        heightDp = 60,
                        tag = "tilt_gas",
                        onPressedChange = { p ->
                            gasPressed = p
                            touchState.throttle = p
                        }
                    )
                }
            }
        }
    }

    val powerUpControls: @Composable (Alignment.Horizontal) -> Unit = { align ->
        if (controlSettings.showPowerUpControls) {
            Column(
                horizontalAlignment = align,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TiltHoldIconButton(
                        icon = Icons.Filled.Visibility,
                        contentDesc = "Olhar para Trás",
                        active = lookBackPressed,
                        activeBg = CombatColors.CyanNeon,
                        activeFg = CombatColors.DeepSpace,
                        idleBorder = CombatColors.CyanNeon.copy(alpha = 0.52f),
                        idleFg = CombatColors.CyanNeon,
                        tag = "tilt_look_back",
                        onPressedChange = { p ->
                            lookBackPressed = p
                            touchState.lookBack = p
                        }
                    )
                    TiltActionButton(
                        icon = Icons.Filled.ArrowDownward,
                        label = "DROP",
                        enabled = !controlsLocked && activePowerUp != null,
                        accent = activeColor,
                        tag = "tilt_drop_powerup",
                        onClick = { if (!controlsLocked && activePowerUp != null) onDropPowerUp() }
                    )
                    TiltActionButton(
                        icon = Icons.Filled.SwapHoriz,
                        label = "TROCAR",
                        enabled = !controlsLocked && hasAnyPowerUp,
                        accent = Color.White,
                        tag = "tilt_swap_slot",
                        onClick = { if (!controlsLocked && hasAnyPowerUp) onCycleSlot() }
                    )
                }

                // Main glowing Fire button + directional arrows when supported
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val canForward = !controlsLocked && activeMeta?.canFireForward == true
                    val canBackward = !controlsLocked && activeMeta?.canFireBackward == true

                    if (canForward && canBackward) {
                        TiltActionButton(
                            icon = Icons.Filled.KeyboardArrowUp,
                            label = "FRENTE",
                            enabled = true,
                            accent = activeColor,
                            tag = "tilt_fire_forward",
                            onClick = { onFirePowerUp(false) }
                        )
                        TiltActionButton(
                            icon = Icons.Filled.KeyboardArrowDown,
                            label = "TRÁS",
                            enabled = true,
                            accent = activeColor,
                            tag = "tilt_fire_backward",
                            onClick = { onFirePowerUp(true) }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(width = 74.dp, height = 64.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                if (activePowerUp != null) activeColor.copy(alpha = 0.30f)
                                else CombatColors.DeepSpace.copy(alpha = 0.72f)
                            )
                            .border(
                                width = if (activePowerUp != null) 2.2.dp else 1.dp,
                                color = if (activePowerUp != null) activeColor else Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(15.dp)
                            )
                            .testTag("tilt_fire")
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
                            PowerUpGlyph(type = activePowerUp, size = 44.dp)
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
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("tilt_controls")
    ) {
        // Bottom-Center: Compact Live Tilt Horizon Bar + Zero/Calibrate Button
        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!sensorAvailable) {
                Row(
                    modifier = Modifier
                        .background(Color(0xD82A0E12), RoundedCornerShape(10.dp))
                        .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenRotation,
                        contentDescription = "Sensor indisponível",
                        tint = CombatColors.RoseAlert,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sensor de movimento indisponível",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                // Compact gauge showing tilt steer angle + Calibrate tap target
                Row(
                    modifier = Modifier
                        .background(CombatColors.DeepSpace.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                        .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenRotation,
                        contentDescription = "Inclinação do volante",
                        tint = if (abs(steerVal) > 0.08f) CombatColors.CyanNeon else CombatColors.SlateMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Canvas(
                        modifier = Modifier
                            .width(84.dp)
                            .height(10.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.14f),
                            cornerRadius = CornerRadius(h / 2f, h / 2f)
                        )
                        // Center notch
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(w * 0.5f, 0f),
                            end = Offset(w * 0.5f, h),
                            strokeWidth = 2f
                        )
                        // Active steer bar (left = +, right = -)
                        val barHalf = w * 0.48f
                        val mag = abs(steerVal).coerceIn(0f, 1f) * barHalf
                        if (mag > 1f) {
                            val leftX = if (steerVal > 0f) w * 0.5f - mag else w * 0.5f
                            drawRoundRect(
                                color = if (mag > barHalf * 0.75f) CombatColors.AmberGold else CombatColors.CyanNeon,
                                topLeft = Offset(leftX, 1.5f),
                                size = Size(mag, h - 3f),
                                cornerRadius = CornerRadius(h / 2f, h / 2f)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    zeroOffset = rawGravitySteer.coerceIn(-0.45f, 0.45f)
                                    onCalibrateHaptic()
                                }
                            }
                            .padding(horizontal = 8.dp)
                            .testTag("tilt_calibrate_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ZERAR",
                            color = CombatColors.CyanNeon,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        // Ergonomic side layout for Brake / Drift / Power-Ups
        when (controlSettings.tiltLayout) {
            ControlsSideLayout.SPLIT -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 8.dp)
                ) {
                    drivingControls(Alignment.Start)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 8.dp)
                ) {
                    powerUpControls(Alignment.End)
                }
            }
            ControlsSideLayout.RIGHT -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    powerUpControls(Alignment.End)
                    drivingControls(Alignment.End)
                }
            }
            ControlsSideLayout.LEFT -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    powerUpControls(Alignment.Start)
                    drivingControls(Alignment.Start)
                }
            }
        }
    }
}

@Composable
private fun TiltActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(width = 54.dp, height = 52.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(CombatColors.DeepSpace.copy(alpha = if (enabled) 0.84f else 0.45f))
            .border(
                width = 1.2.dp,
                color = if (enabled) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(13.dp)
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
            color = if (enabled) Color.White.copy(alpha = 0.90f) else CombatColors.SlateMuted.copy(alpha = 0.45f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun TiltHoldIconButton(
    icon: ImageVector,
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
            .size(width = 48.dp, height = 52.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) activeBg else CombatColors.DeepSpace.copy(alpha = 0.82f))
            .border(
                width = 1.3.dp,
                color = if (active) Color.White.copy(alpha = 0.9f) else idleBorder,
                shape = RoundedCornerShape(13.dp)
            )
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
private fun TiltHoldButton(
    label: String,
    active: Boolean,
    activeBg: Color,
    activeText: Color,
    idleBorder: Color,
    idleText: Color,
    widthDp: Int,
    heightDp: Int,
    tag: String,
    onPressedChange: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) activeBg else CombatColors.DeepSpace.copy(alpha = 0.84f))
            .border(
                width = 1.5.dp,
                color = if (active) Color.White.copy(alpha = 0.88f) else idleBorder,
                shape = RoundedCornerShape(14.dp)
            )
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
        Text(
            text = label,
            color = if (active) activeText else idleText,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
