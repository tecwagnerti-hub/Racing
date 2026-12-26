package com.example.ui.hud

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.ControlSettings
import com.example.combatroad.model.PowerUpSlotUi
import com.example.combatroad.model.PowerUpType
import com.example.combatroad.model.TouchControlState
import com.example.ui.theme.AaaCompactShape
import com.example.ui.theme.AaaRacingPedal
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.chamferShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class SwipeGestureKind { FIRE_FORWARD, FIRE_BACKWARD, SWAP_NEXT, SWAP_PREV }

private data class PointerTrack(
    val startPos: Offset,
    var lastPos: Offset,
    val startTimeMs: Long,
    val side: Int, // -1 = left (DRIFT), +1 = right (BRAKE)
    var gestureFired: Boolean = false,
    var engagedHold: Boolean = false
)

private data class GestureBurst(
    val id: Long,
    val kind: SwipeGestureKind,
    val accent: Color,
    val label: String,
    val powerUpType: PowerUpType?
)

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
    onCycleSlotDir: (direction: Int) -> Unit = { onCycleSlot() },
    onCalibrateHaptic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var steerVal by remember { mutableFloatStateOf(0f) }
    var rawAngleDeg by remember { mutableFloatStateOf(0f) }
    var calibratedAngleDeg by remember { mutableFloatStateOf(0f) }
    var manualCalibDone by remember { mutableStateOf(false) }
    var sensorLabel by remember { mutableStateOf("GYRO") }
    var sensorAvailable by remember { mutableStateOf(true) }

    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var driftPressed by remember { mutableStateOf(false) }
    var brakeTouchPos by remember { mutableStateOf<Offset?>(null) }
    var driftTouchPos by remember { mutableStateOf<Offset?>(null) }
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }

    var activeBurst by remember { mutableStateOf<GestureBurst?>(null) }
    var showGestureHint by remember { mutableStateOf(true) }
    var burstSeq by remember { mutableLongStateOf(0L) }

    val burstAnim = remember { Animatable(0f) }
    LaunchedEffect(activeBurst?.id) {
        if (activeBurst != null) {
            burstAnim.snapTo(0f)
            burstAnim.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            delay(180L)
            activeBurst = null
        }
    }

    LaunchedEffect(Unit) {
        delay(5500L)
        showGestureHint = false
    }

    val currentSettings by rememberUpdatedState(controlSettings)
    val currentCalibratedDeg by rememberUpdatedState(calibratedAngleDeg)
    val currentManualCalibDone by rememberUpdatedState(manualCalibDone)
    val currentSlots by rememberUpdatedState(slots)
    val currentActiveSlot by rememberUpdatedState(activeSlot)
    val currentControlsLocked by rememberUpdatedState(controlsLocked)

    // Pro-grade sensor fusion: prefer GAME_ROTATION_VECTOR (gyro+accel, zero vibration/mag noise),
    // fallback to ROTATION_VECTOR, GRAVITY, then ACCELEROMETER with adaptive low-pass filtering.
    DisposableEffect(context, touchState) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)

        val chosenSensor: Pair<Sensor, String>? = when {
            sensorManager == null -> null
            sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null ->
                sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)!! to "GYRO"
            sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null ->
                sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)!! to "FUSÃO"
            sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY) != null ->
                sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)!! to "GRAV"
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null ->
                sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)!! to "ACCEL"
            else -> null
        }

        if (sensorManager == null || chosenSensor == null) {
            sensorAvailable = false
            onDispose {
                touchState.steer = 0f
                touchState.throttle = false
                touchState.brake = false
                touchState.drift = false
                touchState.lookBack = false
            }
        } else {
            val (sensor, label) = chosenSensor
            sensorAvailable = true
            sensorLabel = label

            val rotMatrix = FloatArray(9)
            val remappedMatrix = FloatArray(9)
            val orientation = FloatArray(3)

            var autoCalibLocked = false
            var steadyCount = 0
            var steadySum = 0f
            var steadyMin = 0f
            var steadyMax = 0f
            var filteredAngle = 0f
            var filterPrimed = false
            var lastEventNs = 0L

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                        ?: Surface.ROTATION_0

                    // Exact steering-wheel tilt angle in degrees (positive = LEFT, negative = RIGHT)
                    val angleDeg: Float = if (
                        event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR ||
                        event.sensor.type == Sensor.TYPE_ROTATION_VECTOR
                    ) {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        // Extract gravity vector in device frame (3rd row of R is world +Z = up)
                        val gzX = rotMatrix[6]
                        val gzY = rotMatrix[7]
                        val gzZ = rotMatrix[8]
                        // Project onto screen horizontal/up axes for exact steering-wheel roll regardless of pitch
                        when (rotation) {
                            Surface.ROTATION_90 -> {
                                (-atan2(gzY.toDouble(), kotlin.math.hypot(gzX.toDouble(), gzZ.toDouble())) * 180.0 / PI).toFloat()
                            }
                            Surface.ROTATION_270 -> {
                                (atan2(gzY.toDouble(), kotlin.math.hypot(gzX.toDouble(), gzZ.toDouble())) * 180.0 / PI).toFloat()
                            }
                            Surface.ROTATION_180 -> {
                                (-atan2(gzX.toDouble(), kotlin.math.hypot(gzY.toDouble(), gzZ.toDouble())) * 180.0 / PI).toFloat()
                            }
                            else -> {
                                (atan2(gzX.toDouble(), kotlin.math.hypot(gzY.toDouble(), gzZ.toDouble())) * 180.0 / PI).toFloat()
                            }
                        }
                    } else {
                        val gx = event.values.getOrElse(0) { 0f }.toDouble()
                        val gy = event.values.getOrElse(1) { 0f }.toDouble()
                        val gz = event.values.getOrElse(2) { 0f }.toDouble()
                        when (rotation) {
                            Surface.ROTATION_90 ->
                                (-atan2(gy, kotlin.math.hypot(gx, gz)) * 180.0 / PI).toFloat()
                            Surface.ROTATION_270 ->
                                (atan2(gy, kotlin.math.hypot(gx, gz)) * 180.0 / PI).toFloat()
                            Surface.ROTATION_180 ->
                                (-atan2(gx, kotlin.math.hypot(gy, gz)) * 180.0 / PI).toFloat()
                            else ->
                                (atan2(gx, kotlin.math.hypot(gy, gz)) * 180.0 / PI).toFloat()
                        }
                    }

                    if (!angleDeg.isFinite()) return
                    val clampedRaw = angleDeg.coerceIn(-70f, 70f)
                    rawAngleDeg = clampedRaw

                    val dt = if (lastEventNs == 0L) 0.016f
                    else ((event.timestamp - lastEventNs) / 1_000_000_000f).coerceIn(0.002f, 0.06f)
                    lastEventNs = event.timestamp

                    // Steady-window auto-calibration: only lock baseline once the player holds the phone steady (< 1.6° spread)
                    if (!autoCalibLocked && !currentManualCalibDone && abs(clampedRaw) < 18f) {
                        if (steadyCount == 0) {
                            steadyMin = clampedRaw
                            steadyMax = clampedRaw
                            steadySum = clampedRaw
                            steadyCount = 1
                        } else {
                            val nextMin = minOf(steadyMin, clampedRaw)
                            val nextMax = maxOf(steadyMax, clampedRaw)
                            if (nextMax - nextMin <= 1.6f) {
                                steadyMin = nextMin
                                steadyMax = nextMax
                                steadySum += clampedRaw
                                steadyCount++
                                if (steadyCount >= 12) {
                                    calibratedAngleDeg = (steadySum / steadyCount).coerceIn(-16f, 16f)
                                    autoCalibLocked = true
                                }
                            } else {
                                // Restart window from latest sample if player was still settling grip
                                steadyMin = clampedRaw
                                steadyMax = clampedRaw
                                steadySum = clampedRaw
                                steadyCount = 1
                            }
                        }
                    }

                    // Single dt-normalized adaptive low-pass filter (no rubbery multi-stage lag cascade!)
                    val isAccelOnly = event.sensor.type == Sensor.TYPE_ACCELEROMETER
                    if (!filterPrimed) {
                        filteredAngle = clampedRaw
                        filterPrimed = true
                    } else {
                        val delta = abs(clampedRaw - filteredAngle)
                        // Fast response on deliberate turns, calmer filtering near straight-line hold
                        val tau = when {
                            isAccelOnly && delta < 1.8f -> 0.078f
                            isAccelOnly && delta < 5.5f -> 0.044f
                            isAccelOnly -> 0.022f
                            delta < 1.2f -> 0.046f
                            delta < 4.5f -> 0.028f
                            else -> 0.014f
                        }
                        val alpha = (1f - kotlin.math.exp((-dt / tau).toDouble()).toFloat()).coerceIn(0.08f, 0.92f)
                        filteredAngle += (clampedRaw - filteredAngle) * alpha
                    }

                    val cfg = currentSettings
                    val centeredDeg = filteredAngle - currentCalibratedDeg
                    val invDeg = if (cfg.tiltInvert) -centeredDeg else centeredDeg

                    // Crisp, comfortable full-lock angle (~21° at 1.0x sensitivity)
                    val fullLockDeg = (21f / cfg.tiltSensitivity.coerceIn(0.45f, 2.5f)).coerceIn(9f, 44f)
                    val norm = (invDeg / fullLockDeg).coerceIn(-1.2f, 1.2f)

                    val dz = cfg.tiltDeadzone.coerceIn(0f, 0.22f).coerceAtLeast(0.018f)
                    val mag = abs(norm)
                    val out = if (mag <= dz) {
                        0f
                    } else {
                        val u = ((mag - dz) / (1f - dz).coerceAtLeast(0.18f)).coerceIn(0f, 1f)
                        // Responsive progressive curve: accurate center, direct turn-in without dead feel
                        val shaped = u.toDouble().pow(1.18).toFloat()
                        (if (norm > 0f) shaped else -shaped).coerceIn(-1f, 1f)
                    }

                    // Suppress unused-variable warning if orientation remap isn't needed on gravity path
                    @Suppress("UNUSED_VARIABLE")
                    val _unused = orientation[0] + remappedMatrix[0]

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

    val swipeThresholdPx = with(density) { 42.dp.toPx() }
    val holdCommitSlopPx = with(density) { 18.dp.toPx() }

    fun emitBurst(kind: SwipeGestureKind, type: PowerUpType?) {
        val meta = type?.let { Catalog.POWERUP_META[it] }
        val accent = meta?.let { Color(it.colorHex) } ?: CombatColors.CyanNeon
        val label = when (kind) {
            SwipeGestureKind.FIRE_FORWARD -> if (type != null) "FRENTE • ${meta?.name ?: "ATIRAR"}" else "SEM POWER-UP"
            SwipeGestureKind.FIRE_BACKWARD -> if (type != null) "TRÁS • ${meta?.name ?: "ATIRAR"}" else "SEM POWER-UP"
            SwipeGestureKind.SWAP_NEXT -> "PRÓXIMO SLOT ►"
            SwipeGestureKind.SWAP_PREV -> "◄ SLOT ANTERIOR"
        }
        burstSeq += 1L
        activeBurst = GestureBurst(burstSeq, kind, accent, label, type)
        showGestureHint = false
        onCalibrateHaptic()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .testTag("tilt_controls")
            // Full-screen multi-touch layer:
            // - Swipe LEFT/RIGHT: switch power-up slot
            // - Swipe UP: fire power-up forward
            // - Swipe DOWN: fire power-up backward
            // - Hold RIGHT side: BRAKE (with semi-transparent brake pedal)
            // - Hold LEFT side: DRIFT (with semi-transparent drift pedal)
            .pointerInput(boxSize, controlSettings.showBrakeControl, controlSettings.showDriftControl, controlSettings.showPowerUpControls) {
                awaitPointerEventScope {
                    val tracks = mutableMapOf<PointerId, PointerTrack>()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val w = boxSize.width.coerceAtLeast(1).toFloat()
                            val nowMs = SystemClock.elapsedRealtime()

                            for (change in event.changes) {
                                val id = change.id
                                if (change.pressed && !change.previousPressed) {
                                    val side = if (change.position.x < w * 0.5f) -1 else 1
                                    val track = PointerTrack(
                                        startPos = change.position,
                                        lastPos = change.position,
                                        startTimeMs = nowMs,
                                        side = side
                                    )
                                    tracks[id] = track
                                    change.consume()
                                } else if (change.pressed) {
                                    val track = tracks[id] ?: continue
                                    track.lastPos = change.position
                                    val dx = change.position.x - track.startPos.x
                                    val dy = change.position.y - track.startPos.y
                                    val dist = kotlin.math.hypot(dx, dy)
                                    val elapsed = nowMs - track.startTimeMs

                                    if (!track.gestureFired && controlSettings.showPowerUpControls && dist >= swipeThresholdPx && elapsed <= 450L) {
                                        track.gestureFired = true
                                        track.engagedHold = false
                                        val locked = currentControlsLocked
                                        val curSlotUi = currentSlots.getOrNull(currentActiveSlot)
                                        val curType = curSlotUi?.type
                                        val hasAny = currentSlots.any { it.type != null }

                                        if (abs(dx) > abs(dy) * 1.15f) {
                                            if (dx > 0f) {
                                                if (!locked && hasAny) onCycleSlotDir(1)
                                                emitBurst(SwipeGestureKind.SWAP_NEXT, currentSlots.getOrNull((currentActiveSlot + 1) % 3)?.type)
                                            } else {
                                                if (!locked && hasAny) onCycleSlotDir(-1)
                                                emitBurst(SwipeGestureKind.SWAP_PREV, currentSlots.getOrNull((currentActiveSlot + 2) % 3)?.type)
                                            }
                                        } else if (abs(dy) >= abs(dx) * 0.9f) {
                                            if (dy < 0f) {
                                                if (!locked && curType != null) onFirePowerUp(false)
                                                emitBurst(SwipeGestureKind.FIRE_FORWARD, curType)
                                            } else {
                                                if (!locked && curType != null) onFirePowerUp(true)
                                                emitBurst(SwipeGestureKind.FIRE_BACKWARD, curType)
                                            }
                                        }
                                    } else if (!track.gestureFired && dist < holdCommitSlopPx) {
                                        track.engagedHold = true
                                    }
                                    change.consume()
                                } else {
                                    tracks.remove(id)
                                }
                            }

                            // Immediately engage brake/drift on touch down as long as finger hasn't swiped
                            var anyBrake = false
                            var anyDrift = false
                            var lastBrakePos: Offset? = null
                            var lastDriftPos: Offset? = null
                            for (t in tracks.values) {
                                if (t.gestureFired) continue
                                if (t.side > 0 && controlSettings.showBrakeControl) {
                                    anyBrake = true
                                    lastBrakePos = t.startPos
                                } else if (t.side < 0 && controlSettings.showDriftControl) {
                                    anyDrift = true
                                    lastDriftPos = t.startPos
                                }
                            }
                            brakePressed = anyBrake
                            driftPressed = anyDrift
                            brakeTouchPos = lastBrakePos
                            driftTouchPos = lastDriftPos
                            touchState.brake = anyBrake
                            touchState.drift = anyDrift
                        }
                    } finally {
                        brakePressed = false
                        driftPressed = false
                        touchState.brake = false
                        touchState.drift = false
                    }
                }
            }
    ) {
        // Subtle edge ambient tint when holding Brake (right) or Drift (left)
        if (driftPressed) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.32f)
                    .background(
                        Brush.horizontalGradient(
                            listOf(CombatColors.AmberGold.copy(alpha = 0.20f), Color.Transparent)
                        )
                    )
            )
        }
        if (brakePressed) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.32f)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, CombatColors.RoseAlert.copy(alpha = 0.22f))
                        )
                    )
            )
        }

        // Semi-transparent DRIFT Pedal (appears on LEFT side when drifting!)
        AnimatedVisibility(
            visible = driftPressed && controlSettings.showDriftControl,
            enter = fadeIn(tween(80)) + scaleIn(spring(dampingRatio = 0.65f, stiffness = 900f), initialScale = 0.82f),
            exit = fadeOut(tween(150)) + scaleOut(tween(140), targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .then(
                    driftTouchPos?.let { p ->
                        val pw = with(density) { 108.dp.roundToPx() }
                        val ph = with(density) { 148.dp.roundToPx() }
                        val xOff = (p.x - pw * 0.5f).coerceIn(12f, (boxSize.width - pw - 12f).coerceAtLeast(12f))
                        val yOff = (p.y - ph * 0.55f).coerceIn(40f, (boxSize.height - ph - 12f).coerceAtLeast(40f))
                        Modifier.align(Alignment.TopStart).offset { IntOffset(xOff.roundToInt(), yOff.roundToInt()) }
                    } ?: Modifier.navigationBarsPadding().padding(start = 32.dp, bottom = 52.dp)
                )
        ) {
            AaaRacingPedal(
                label = "DRIFT",
                accent = CombatColors.AmberGold,
                pressed = true,
                semiTransparent = true,
                tiltDeg = -5f,
                modifier = Modifier
                    .size(width = 108.dp, height = 148.dp)
                    .testTag("tilt_drift_pedal")
            )
        }

        // Semi-transparent BRAKE Pedal (appears on RIGHT side when braking!)
        AnimatedVisibility(
            visible = brakePressed && controlSettings.showBrakeControl,
            enter = fadeIn(tween(80)) + scaleIn(spring(dampingRatio = 0.65f, stiffness = 900f), initialScale = 0.82f),
            exit = fadeOut(tween(150)) + scaleOut(tween(140), targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(
                    brakeTouchPos?.let { p ->
                        val pw = with(density) { 114.dp.roundToPx() }
                        val ph = with(density) { 152.dp.roundToPx() }
                        val xOff = (p.x - pw * 0.5f).coerceIn(12f, (boxSize.width - pw - 12f).coerceAtLeast(12f))
                        val yOff = (p.y - ph * 0.55f).coerceIn(40f, (boxSize.height - ph - 12f).coerceAtLeast(40f))
                        Modifier.align(Alignment.TopStart).offset { IntOffset(xOff.roundToInt(), yOff.roundToInt()) }
                    } ?: Modifier.navigationBarsPadding().padding(end = 32.dp, bottom = 52.dp)
                )
        ) {
            AaaRacingPedal(
                label = "FREIO",
                accent = CombatColors.RoseAlert,
                pressed = true,
                semiTransparent = true,
                tiltDeg = 4f,
                modifier = Modifier
                    .size(width = 114.dp, height = 152.dp)
                    .testTag("tilt_brake_pedal")
            )
        }

        // Kinetic Power-Up Gesture Burst Feedback (Center)
        activeBurst?.let { burst ->
            val t = burstAnim.value
            val alpha = (1f - t).coerceIn(0f, 1f)
            val travelPx = with(density) { 46.dp.toPx() } * t
            val tx = when (burst.kind) {
                SwipeGestureKind.SWAP_NEXT -> travelPx
                SwipeGestureKind.SWAP_PREV -> -travelPx
                else -> 0f
            }
            val ty = when (burst.kind) {
                SwipeGestureKind.FIRE_FORWARD -> -travelPx
                SwipeGestureKind.FIRE_BACKWARD -> travelPx
                else -> 0f
            }
            val icon = when (burst.kind) {
                SwipeGestureKind.FIRE_FORWARD -> Icons.Filled.KeyboardDoubleArrowUp
                SwipeGestureKind.FIRE_BACKWARD -> Icons.Filled.KeyboardDoubleArrowDown
                SwipeGestureKind.SWAP_NEXT -> Icons.Filled.KeyboardDoubleArrowRight
                SwipeGestureKind.SWAP_PREV -> Icons.Filled.KeyboardDoubleArrowLeft
            }
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        translationX = tx
                        translationY = ty
                        this.alpha = alpha
                        val sc = 0.88f + t * 0.22f
                        scaleX = sc
                        scaleY = sc
                    }
                    .aaaCarbonGlassPanel(
                        accent = burst.accent,
                        shape = AaaCompactShape,
                        baseAlpha = 0.86f,
                        showCornerTicks = true
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = burst.label,
                    tint = burst.accent,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = burst.label,
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.sp
                )
            }
        }

        // Optional manual throttle pedal ONLY when autoAccelerate is disabled
        if (!autoAccelerate) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 14.dp)
                    .size(width = 86.dp, height = 104.dp)
                    .testTag("tilt_gas")
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val down = ev.changes.any { it.pressed }
                                gasPressed = down
                                touchState.throttle = down
                                ev.changes.forEach { it.consume() }
                            }
                        }
                    }
            ) {
                AaaRacingPedal(
                    label = "ACEL",
                    accent = CombatColors.EmeraldGo,
                    pressed = gasPressed,
                    semiTransparent = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Faint side-zone tags (so players instantly see LEFT=DRIFT, RIGHT=FREIO without clutter)
        if (controlSettings.showDriftControl && !driftPressed) {
            Text(
                text = "◄ DRIFT",
                color = CombatColors.AmberLight.copy(alpha = if (showGestureHint) 0.55f else 0.18f),
                fontFamily = OrbitronFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
            )
        }
        if (controlSettings.showBrakeControl && !brakePressed) {
            Text(
                text = "FREIO ►",
                color = Color(0xFFFDA4AF).copy(alpha = if (showGestureHint) 0.55f else 0.18f),
                fontFamily = OrbitronFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
            )
        }

        // Bottom-Center: Pro Digital Inclinometer + Sensor Fusion Pill + Zero Button + Gesture Legend
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnimatedVisibility(
                visible = showGestureHint && controlSettings.showPowerUpControls,
                enter = fadeIn(),
                exit = fadeOut(tween(500))
            ) {
                Row(
                    modifier = Modifier
                        .background(Color(0xB8060B14), chamferShape(6f))
                        .border(1.dp, activeColor.copy(alpha = 0.4f), chamferShape(6f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "▲ FRENTE",
                        color = activeColor,
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "▼ TRÁS",
                        color = CombatColors.AmberLight,
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "◄► TROCAR",
                        color = Color.White.copy(alpha = 0.85f),
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!sensorAvailable) {
                Row(
                    modifier = Modifier
                        .aaaCarbonGlassPanel(accent = CombatColors.RoseAlert, shape = AaaCompactShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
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
                        fontFamily = RajdhaniFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                val degDisplay = ((rawAngleDeg - calibratedAngleDeg) * if (controlSettings.tiltInvert) -1f else 1f).roundToInt()
                Row(
                    modifier = Modifier
                        .aaaCarbonGlassPanel(
                            accent = if (abs(steerVal) > 0.72f) CombatColors.AmberGold else CombatColors.CyanNeon,
                            shape = chamferShape(10f, topLeftBottomRightOnly = true),
                            baseAlpha = 0.82f,
                            borderWidth = 1.dp,
                            showCornerTicks = false
                        )
                        .padding(start = 10.dp, end = 4.dp, top = 0.dp, bottom = 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = sensorLabel,
                        color = CombatColors.CyanNeon,
                        fontFamily = OrbitronFamily,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(CombatColors.CyanNeon.copy(alpha = 0.16f), chamferShape(3f))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    Canvas(
                        modifier = Modifier
                            .width(96.dp)
                            .height(10.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.12f),
                            cornerRadius = CornerRadius(h / 2f, h / 2f)
                        )
                        // Subtle quarter tick marks
                        for (q in listOf(0.25f, 0.5f, 0.75f)) {
                            drawLine(
                                color = Color.White.copy(alpha = if (q == 0.5f) 0.65f else 0.25f),
                                start = Offset(w * q, 0f),
                                end = Offset(w * q, h),
                                strokeWidth = if (q == 0.5f) 2.2f else 1.2f
                            )
                        }
                        val barHalf = w * 0.48f
                        val mag = abs(steerVal).coerceIn(0f, 1f) * barHalf
                        if (mag > 1f) {
                            val leftX = if (steerVal > 0f) w * 0.5f - mag else w * 0.5f
                            val barCol = if (mag > barHalf * 0.72f) CombatColors.AmberGold else CombatColors.CyanNeon
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = if (steerVal > 0f) listOf(barCol, Color.White) else listOf(Color.White, barCol)
                                ),
                                topLeft = Offset(leftX, 1.5f),
                                size = Size(mag, h - 3f),
                                cornerRadius = CornerRadius(h / 2f, h / 2f)
                            )
                        }
                    }
                    Text(
                        text = if (degDisplay > 0) "+$degDisplay°" else "$degDisplay°",
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = OrbitronFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.widthIn(min = 28.dp)
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(chamferShape(6f))
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    calibratedAngleDeg = rawAngleDeg.coerceIn(-35f, 35f)
                                    manualCalibDone = true
                                    onCalibrateHaptic()
                                }
                            }
                            .padding(horizontal = 8.dp)
                            .testTag("tilt_calibrate_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ZERAR",
                            color = CombatColors.AmberLight,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = OrbitronFamily
                        )
                    }
                }
            }
        }
    }
}
