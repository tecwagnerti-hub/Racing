package com.example.ui.hud

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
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
import com.example.ui.theme.RajdhaniFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.chamferShape
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class TouchZoneKind { LEFT, RIGHT, BRAKE }

private enum class TouchSwipeKind { FIRE_FORWARD, FIRE_BACKWARD, SWAP_NEXT, SWAP_PREV }

private data class TouchPointerTrack(
    val startPos: Offset,
    val startTimeMs: Long,
    var zone: TouchZoneKind,
    val doubleTapDrift: Boolean,
    var gestureFired: Boolean = false
)

private data class TouchGestureBurst(
    val id: Long,
    val kind: TouchSwipeKind,
    val accent: Color,
    val label: String
)

private fun classifyTouchZone(u: Float, showBrake: Boolean): TouchZoneKind {
    if (u < 0.34f) return TouchZoneKind.LEFT
    if (u > 0.66f) return TouchZoneKind.RIGHT
    return if (showBrake) TouchZoneKind.BRAKE else if (u < 0.5f) TouchZoneKind.LEFT else TouchZoneKind.RIGHT
}

@Composable
fun ScreenTouchZonesOverlay(
    flipped180: Boolean = false,
    compact: Boolean = false,
    slots: List<PowerUpSlotUi> = emptyList(),
    activeSlot: Int = 0,
    controlsLocked: Boolean = false,
    touchState: TouchControlState,
    testTagPrefix: String = "touch_zones",
    showBrakeControl: Boolean = true,
    showDriftControl: Boolean = true,
    showPowerUpControls: Boolean = true,
    onTapNormalized: ((normX: Float, normY: Float) -> Boolean)? = null,
    onFirePowerUp: ((backward: Boolean?) -> Unit)? = null,
    onCycleSlotDir: ((direction: Int) -> Unit)? = null,
    onCalibrateHaptic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }

    var leftOn by remember { mutableStateOf(false) }
    var rightOn by remember { mutableStateOf(false) }
    var brakeOn by remember { mutableStateOf(false) }
    var driftOn by remember { mutableStateOf(false) }
    var brakeTouchPos by remember { mutableStateOf<Offset?>(null) }
    var driftTouchPos by remember { mutableStateOf<Offset?>(null) }

    var activeBurst by remember { mutableStateOf<TouchGestureBurst?>(null) }
    var burstSeq by remember { mutableLongStateOf(0L) }
    var showGestureHint by remember { mutableStateOf(!compact) }

    val burstAnim = remember { Animatable(0f) }
    LaunchedEffect(activeBurst?.id) {
        if (activeBurst != null) {
            burstAnim.snapTo(0f)
            burstAnim.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            delay(180L)
            activeBurst = null
        }
    }

    LaunchedEffect(compact) {
        if (!compact) {
            delay(5800L)
            showGestureHint = false
        }
    }

    val currentSlots by rememberUpdatedState(slots)
    val currentActiveSlot by rememberUpdatedState(activeSlot)
    val currentControlsLocked by rememberUpdatedState(controlsLocked)
    val currentShowPowerUp by rememberUpdatedState(showPowerUpControls)
    val currentShowBrake by rememberUpdatedState(showBrakeControl)
    val currentShowDrift by rememberUpdatedState(showDriftControl)
    val currentOnFire by rememberUpdatedState(onFirePowerUp)
    val currentOnCycleDir by rememberUpdatedState(onCycleSlotDir)
    val currentOnHaptic by rememberUpdatedState(onCalibrateHaptic)

    val swipeThresholdPx = with(density) { (if (compact) 34.dp else 42.dp).toPx() }
    val doubleTapWindowMs = 360L

    fun emitBurst(kind: TouchSwipeKind, type: PowerUpType?) {
        val meta = type?.let { Catalog.POWERUP_META[it] }
        val accent = meta?.let { Color(it.colorHex) } ?: CombatColors.CyanNeon
        val label = when (kind) {
            TouchSwipeKind.FIRE_FORWARD -> if (type != null) "FRENTE • ${meta?.name ?: "ATIRAR"}" else "SEM POWER-UP"
            TouchSwipeKind.FIRE_BACKWARD -> if (type != null) "TRÁS • ${meta?.name ?: "ATIRAR"}" else "SEM POWER-UP"
            TouchSwipeKind.SWAP_NEXT -> "PRÓXIMO SLOT ►"
            TouchSwipeKind.SWAP_PREV -> "◄ SLOT ANTERIOR"
        }
        burstSeq += 1L
        activeBurst = TouchGestureBurst(burstSeq, kind, accent, label)
        showGestureHint = false
        currentOnHaptic()
    }

    DisposableEffect(touchState) {
        onDispose {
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
            .pointerInput(flipped180, boxSize) {
                awaitPointerEventScope {
                    val tracks = mutableMapOf<PointerId, TouchPointerTrack>()
                    val bagCapturedIds = mutableSetOf<PointerId>()
                    var lastLeftDownMs = 0L
                    var lastRightDownMs = 0L
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val w = boxSize.width.coerceAtLeast(1).toFloat()
                            val h = boxSize.height.coerceAtLeast(1).toFloat()
                            val nowMs = SystemClock.elapsedRealtime()

                            for (change in event.changes) {
                                val id = change.id
                                if (change.pressed && !change.previousPressed) {
                                    val nx = (change.position.x / w).coerceIn(0f, 1f)
                                    val ny = (change.position.y / h).coerceIn(0f, 1f)
                                    val minDim = kotlin.math.min(w, h)
                                    val bagHitRadius = kotlin.math.max(72f, minDim * 0.082f)
                                    val tappedBag = currentSlots.any { s ->
                                        if (!s.visible || s.type == null) false
                                        else {
                                            val sx = if (flipped180) 1f - s.normX else s.normX
                                            val sy = if (flipped180) 1f - s.normY else s.normY
                                            hypot((nx - sx) * w, (ny - sy) * h) <= bagHitRadius
                                        }
                                    }
                                    if (tappedBag && onTapNormalized?.invoke(nx, ny) == true) {
                                        bagCapturedIds.add(id)
                                        change.consume()
                                        continue
                                    }
                                    val zone = classifyTouchZone(nx, currentShowBrake)
                                    val isDoubleDrift = when {
                                        !currentShowDrift -> false
                                        zone == TouchZoneKind.LEFT -> {
                                            val isDouble = (nowMs - lastLeftDownMs) in 45L..doubleTapWindowMs
                                            lastLeftDownMs = if (isDouble) 0L else nowMs
                                            isDouble
                                        }
                                        zone == TouchZoneKind.RIGHT -> {
                                            val isDouble = (nowMs - lastRightDownMs) in 45L..doubleTapWindowMs
                                            lastRightDownMs = if (isDouble) 0L else nowMs
                                            isDouble
                                        }
                                        else -> false
                                    }
                                    if (isDoubleDrift) {
                                        showGestureHint = false
                                        currentOnHaptic()
                                    }
                                    tracks[id] = TouchPointerTrack(
                                        startPos = change.position,
                                        startTimeMs = nowMs,
                                        zone = zone,
                                        doubleTapDrift = isDoubleDrift
                                    )
                                    change.consume()
                                } else if (change.pressed) {
                                    if (bagCapturedIds.contains(id)) continue
                                    val track = tracks[id] ?: continue
                                    val dx = change.position.x - track.startPos.x
                                    val dy = change.position.y - track.startPos.y
                                    val dist = hypot(dx, dy)
                                    val elapsed = nowMs - track.startTimeMs

                                    if (!track.gestureFired && currentShowPowerUp &&
                                        (currentOnFire != null || currentOnCycleDir != null) &&
                                        dist >= swipeThresholdPx && elapsed <= 450L
                                    ) {
                                        track.gestureFired = true
                                        // Undo double-tap arming if this pointer turned out to be a swipe
                                        val locked = currentControlsLocked
                                        val curSlotsList = currentSlots
                                        val curIdx = currentActiveSlot
                                        val curType = curSlotsList.getOrNull(curIdx)?.type
                                        val hasAny = curSlotsList.any { it.type != null }

                                        if (abs(dx) > abs(dy) * 1.15f) {
                                            if (dx > 0f) {
                                                if (!locked && hasAny) currentOnCycleDir?.invoke(1)
                                                emitBurst(
                                                    TouchSwipeKind.SWAP_NEXT,
                                                    curSlotsList.getOrNull((curIdx + 1) % 3)?.type
                                                )
                                            } else {
                                                if (!locked && hasAny) currentOnCycleDir?.invoke(-1)
                                                emitBurst(
                                                    TouchSwipeKind.SWAP_PREV,
                                                    curSlotsList.getOrNull((curIdx + 2) % 3)?.type
                                                )
                                            }
                                        } else if (abs(dy) >= abs(dx) * 0.9f) {
                                            if (dy < 0f) {
                                                if (!locked && curType != null) currentOnFire?.invoke(false)
                                                emitBurst(TouchSwipeKind.FIRE_FORWARD, curType)
                                            } else {
                                                if (!locked && curType != null) currentOnFire?.invoke(true)
                                                emitBurst(TouchSwipeKind.FIRE_BACKWARD, curType)
                                            }
                                        }
                                    } else if (!track.gestureFired) {
                                        val nx = (change.position.x / w).coerceIn(0f, 1f)
                                        track.zone = classifyTouchZone(nx, currentShowBrake)
                                    }
                                    change.consume()
                                } else {
                                    val ended = tracks.remove(id)
                                    if (ended?.gestureFired == true) {
                                        if (ended.zone == TouchZoneKind.LEFT) lastLeftDownMs = 0L
                                        if (ended.zone == TouchZoneKind.RIGHT) lastRightDownMs = 0L
                                    }
                                    bagCapturedIds.remove(id)
                                }
                            }

                            var l = false
                            var r = false
                            var b = false
                            var d = false
                            var lastBrakePos: Offset? = null
                            var lastDriftPos: Offset? = null
                            for (t in tracks.values) {
                                if (t.gestureFired) continue
                                when (t.zone) {
                                    TouchZoneKind.LEFT -> {
                                        l = true
                                        if (t.doubleTapDrift && currentShowDrift) {
                                            d = true
                                            lastDriftPos = t.startPos
                                        }
                                    }
                                    TouchZoneKind.RIGHT -> {
                                        r = true
                                        if (t.doubleTapDrift && currentShowDrift) {
                                            d = true
                                            lastDriftPos = t.startPos
                                        }
                                    }
                                    TouchZoneKind.BRAKE -> {
                                        b = true
                                        lastBrakePos = t.startPos
                                    }
                                }
                            }
                            leftOn = l
                            rightOn = r
                            brakeOn = b
                            driftOn = d
                            brakeTouchPos = lastBrakePos
                            driftTouchPos = lastDriftPos
                            touchState.steer = (if (l) 1f else 0f) + (if (r) -1f else 0f)
                            touchState.brake = b
                            touchState.drift = d
                        }
                    } finally {
                        leftOn = false
                        rightOn = false
                        brakeOn = false
                        driftOn = false
                        touchState.steer = 0f
                        touchState.brake = false
                        touchState.drift = false
                    }
                }
            }
    ) {
        // Ambient edge tint feedback when steering / drifting / braking
        if (leftOn) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.24f)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                (if (driftOn) CombatColors.AmberGold else CombatColors.CyanNeon).copy(alpha = if (driftOn) 0.22f else 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        if (rightOn) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.24f)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                (if (driftOn) CombatColors.AmberGold else CombatColors.CyanNeon).copy(alpha = if (driftOn) 0.22f else 0.14f)
                            )
                        )
                    )
            )
        }

        // Minimalist edge steering chevrons (no bulky buttons)
        val steerBottomPad = if (compact) 0.dp else 30.dp
        val steerAlignStart = if (compact) Alignment.CenterStart else Alignment.BottomStart
        val steerAlignEnd = if (compact) Alignment.CenterEnd else Alignment.BottomEnd

        Box(
            modifier = Modifier
                .align(steerAlignStart)
                .padding(start = if (compact) 8.dp else 16.dp, bottom = steerBottomPad)
                .size(if (compact) 32.dp else 44.dp)
                .aaaCarbonGlassPanel(
                    accent = when {
                        leftOn && driftOn -> CombatColors.AmberGold
                        leftOn -> CombatColors.CyanNeon
                        else -> Color.White.copy(alpha = 0.22f)
                    },
                    shape = chamferShape(9f, topLeftBottomRightOnly = false),
                    baseAlpha = if (leftOn) 0.80f else 0.28f,
                    borderWidth = if (leftOn) 1.8.dp else 1.dp,
                    showCornerTicks = leftOn
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Virar à Esquerda",
                tint = when {
                    leftOn && driftOn -> CombatColors.AmberLight
                    leftOn -> CombatColors.CyanNeon
                    else -> Color.White.copy(alpha = 0.45f)
                },
                modifier = Modifier.size(if (compact) 18.dp else 24.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(steerAlignEnd)
                .padding(end = if (compact) 8.dp else 16.dp, bottom = steerBottomPad)
                .size(if (compact) 32.dp else 44.dp)
                .aaaCarbonGlassPanel(
                    accent = when {
                        rightOn && driftOn -> CombatColors.AmberGold
                        rightOn -> CombatColors.CyanNeon
                        else -> Color.White.copy(alpha = 0.22f)
                    },
                    shape = chamferShape(9f, topLeftBottomRightOnly = false),
                    baseAlpha = if (rightOn) 0.80f else 0.28f,
                    borderWidth = if (rightOn) 1.8.dp else 1.dp,
                    showCornerTicks = rightOn
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Virar à Direita",
                tint = when {
                    rightOn && driftOn -> CombatColors.AmberLight
                    rightOn -> CombatColors.CyanNeon
                    else -> Color.White.copy(alpha = 0.45f)
                },
                modifier = Modifier.size(if (compact) 18.dp else 24.dp)
            )
        }

        // Semi-transparent BRAKE Pedal (appears on center touch!)
        AnimatedVisibility(
            visible = showBrakeControl && brakeOn,
            enter = fadeIn(tween(80)) + scaleIn(spring(dampingRatio = 0.65f, stiffness = 900f), initialScale = 0.82f),
            exit = fadeOut(tween(150)) + scaleOut(tween(140), targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.Center)
                .then(
                    brakeTouchPos?.let { p ->
                        val pw = with(density) { (if (compact) 86.dp else 108.dp).roundToPx() }
                        val ph = with(density) { (if (compact) 114.dp else 142.dp).roundToPx() }
                        val xOff = (p.x - pw * 0.5f).coerceIn(12f, (boxSize.width - pw - 12f).coerceAtLeast(12f))
                        val yOff = (p.y - ph * 0.55f).coerceIn(36f, (boxSize.height - ph - 12f).coerceAtLeast(36f))
                        Modifier.align(Alignment.TopStart).offset { IntOffset(xOff.roundToInt(), yOff.roundToInt()) }
                    } ?: Modifier
                )
        ) {
            AaaRacingPedal(
                label = "FREIO",
                accent = CombatColors.RoseAlert,
                pressed = true,
                semiTransparent = true,
                modifier = Modifier
                    .size(width = if (compact) 86.dp else 108.dp, height = if (compact) 114.dp else 142.dp)
                    .testTag("${testTagPrefix}_brake_pedal")
            )
        }

        // Semi-transparent DRIFT Pedal (appears on double-tap steering!)
        AnimatedVisibility(
            visible = showDriftControl && driftOn,
            enter = fadeIn(tween(80)) + scaleIn(spring(dampingRatio = 0.65f, stiffness = 900f), initialScale = 0.82f),
            exit = fadeOut(tween(150)) + scaleOut(tween(140), targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    driftTouchPos?.let { p ->
                        val pw = with(density) { (if (compact) 84.dp else 102.dp).roundToPx() }
                        val ph = with(density) { (if (compact) 112.dp else 136.dp).roundToPx() }
                        val xOff = (p.x - pw * 0.5f).coerceIn(12f, (boxSize.width - pw - 12f).coerceAtLeast(12f))
                        val yOff = (p.y - ph * 0.55f).coerceIn(36f, (boxSize.height - ph - 12f).coerceAtLeast(36f))
                        Modifier.align(Alignment.TopStart).offset { IntOffset(xOff.roundToInt(), yOff.roundToInt()) }
                    } ?: Modifier.padding(bottom = 44.dp)
                )
        ) {
            AaaRacingPedal(
                label = "DRIFT",
                accent = CombatColors.AmberGold,
                pressed = true,
                semiTransparent = true,
                tiltDeg = if (rightOn) 5f else -5f,
                modifier = Modifier
                    .size(width = if (compact) 84.dp else 102.dp, height = if (compact) 112.dp else 136.dp)
                    .testTag("${testTagPrefix}_drift_pedal")
            )
        }

        // Kinetic Power-Up Gesture Burst Feedback (Center)
        activeBurst?.let { burst ->
            val t = burstAnim.value
            val alpha = (1f - t).coerceIn(0f, 1f)
            val travelPx = with(density) { 46.dp.toPx() } * t
            val tx = when (burst.kind) {
                TouchSwipeKind.SWAP_NEXT -> travelPx
                TouchSwipeKind.SWAP_PREV -> -travelPx
                else -> 0f
            }
            val ty = when (burst.kind) {
                TouchSwipeKind.FIRE_FORWARD -> -travelPx
                TouchSwipeKind.FIRE_BACKWARD -> travelPx
                else -> 0f
            }
            val icon = when (burst.kind) {
                TouchSwipeKind.FIRE_FORWARD -> Icons.Filled.KeyboardDoubleArrowUp
                TouchSwipeKind.FIRE_BACKWARD -> Icons.Filled.KeyboardDoubleArrowDown
                TouchSwipeKind.SWAP_NEXT -> Icons.Filled.KeyboardDoubleArrowRight
                TouchSwipeKind.SWAP_PREV -> Icons.Filled.KeyboardDoubleArrowLeft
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
                        baseAlpha = 0.88f,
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

        // Fading minimal gesture guide at bottom-center on race start
        AnimatedVisibility(
            visible = showGestureHint && !compact,
            enter = fadeIn(),
            exit = fadeOut(tween(500)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(Color(0xB8060B14), chamferShape(6f))
                    .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.38f), chamferShape(6f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showPowerUpControls) {
                    Text("▲ FRENTE", color = CombatColors.CyanNeon, fontFamily = OrbitronFamily, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    Text("▼ TRÁS", color = CombatColors.AmberLight, fontFamily = OrbitronFamily, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    Text("◄► TROCAR", color = Color.White.copy(alpha = 0.85f), fontFamily = OrbitronFamily, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                }
                if (showDriftControl) {
                    Text("2× VIRAR = DRIFT", color = CombatColors.AmberGold, fontFamily = OrbitronFamily, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                }
                if (showBrakeControl) {
                    Text("MEIO = FREIO", color = CombatColors.RoseAlert, fontFamily = OrbitronFamily, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
