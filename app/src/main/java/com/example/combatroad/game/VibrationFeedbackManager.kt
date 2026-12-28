package com.example.combatroad.game

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import com.example.combatroad.model.PowerUpType
import com.example.combatroad.model.RoadsideObstacleKind
import com.example.combatroad.model.SurfaceType
import com.example.combatroad.model.TrackTheme
import kotlin.math.max
import kotlin.random.Random

/**
 * High-fidelity vibration & haptic feedback controller for both phone vibrators
 * and external Bluetooth/USB gamepads & joysticks.
 *
 * Provides physical force feedback for:
 * - Collisions (car vs car, wall, bridge pillars, and traffic)
 * - Destruction & wrecks (player destruction, opponent knockouts)
 * - Power-up impacts received (Shunt missile, Bolt electrical zaps, Barge shockwaves,
 *   Mine explosions, Snowball frost, and Shield deflection)
 * - Terrain tires interaction (rumble strips/curbs, gravel, sand, rocks, mud)
 * - Destructible roadside signs and props (chevron curve signs, barriers, rocks)
 */
class VibrationFeedbackManager(private val appContext: Context?) {

    @Volatile
    var vibrationEnabled: Boolean = true

    @Volatile
    var vibrationStrength: Float = 1.0f

    @Volatile
    private var activeGamepadDeviceId: Int? = null

    @Volatile
    private var busyUntilMs: Long = 0L

    @Volatile
    private var lastTerrainPulseMs: Long = 0L

    @Volatile
    private var cachedControllerIds: IntArray = IntArray(0)

    @Volatile
    private var lastDeviceScanMs: Long = 0L

    private val systemVibrator: Vibrator? by lazy {
        appContext?.let { ctx ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }
    }

    fun setActiveGamepadDeviceId(deviceId: Int) {
        if (deviceId > 0) {
            if (activeGamepadDeviceId != deviceId) {
                activeGamepadDeviceId = deviceId
                lastDeviceScanMs = 0L // refresh device cache immediately on new gamepad
            }
        }
    }

    private fun refreshControllersIfNeeded() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastDeviceScanMs < 2000L && lastDeviceScanMs > 0L) return
        lastDeviceScanMs = now
        val found = mutableListOf<Int>()
        try {
            val ids = InputDevice.getDeviceIds()
            for (id in ids) {
                val dev = InputDevice.getDevice(id) ?: continue
                val src = dev.sources
                val isController = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
                if (isController) {
                    found.add(id)
                }
            }
        } catch (_: Throwable) {
            // Ignore hardware driver issues
        }
        cachedControllerIds = found.toIntArray()
    }

    /**
     * Executes vibration across the phone's internal vibrator as well as all
     * connected gamepads/joysticks that support force feedback vibration.
     */
    private fun forEachTargetVibrator(action: (Vibrator) -> Unit) {
        // 1. Phone / System vibrator
        systemVibrator?.let { v ->
            try {
                if (v.hasVibrator()) {
                    action(v)
                }
            } catch (_: Throwable) {}
        }

        // 2. Connected Gamepads / Joysticks (cached for 2s to avoid per-frame binder overhead)
        refreshControllersIfNeeded()
        val ids = cachedControllerIds
        val activeId = activeGamepadDeviceId
        try {
            val seen = if (activeId != null && activeId > 0 && !ids.contains(activeId)) {
                ids + activeId
            } else {
                ids
            }
            for (id in seen) {
                val dev = InputDevice.getDevice(id) ?: continue
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = dev.vibratorManager
                    val vIds = vm.vibratorIds
                    if (vIds.isNotEmpty()) {
                        for (vId in vIds) {
                            val v = vm.getVibrator(vId)
                            if (v.hasVibrator()) action(v)
                        }
                    } else if (dev.vibrator.hasVibrator()) {
                        action(dev.vibrator)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val v = dev.vibrator
                    if (v.hasVibrator()) {
                        action(v)
                    }
                }
            }
        } catch (_: Throwable) {
            // Ignore any hardware driver issues
        }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int = 255, priorityMs: Long = durationMs) {
        if (!vibrationEnabled || vibrationStrength <= 0.01f || durationMs <= 0L) return
        val scaledAmp = ((amplitude * vibrationStrength).toInt()).coerceIn(1, 255)
        val now = SystemClock.elapsedRealtime()
        busyUntilMs = max(busyUntilMs, now + priorityMs)

        forEachTargetVibrator { v ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(durationMs, scaledAmp))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(durationMs)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun vibrateWaveform(timings: LongArray, amplitudes: IntArray, priorityMs: Long = timings.sum()) {
        if (!vibrationEnabled || vibrationStrength <= 0.01f || timings.isEmpty()) return
        val scaledAmps = IntArray(amplitudes.size) { i ->
            ((amplitudes[i] * vibrationStrength).toInt()).coerceIn(0, 255)
        }
        val now = SystemClock.elapsedRealtime()
        busyUntilMs = max(busyUntilMs, now + priorityMs)
        val totalFallback = timings.sum()

        forEachTargetVibrator { v ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createWaveform(timings, scaledAmps, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(totalFallback)
                }
            } catch (_: Throwable) {}
        }
    }

    // =========================================================================
    // 1. BATIDAS & COLISÕES (Vehicle, Wall, Barrier, Traffic)
    // =========================================================================

    /**
     * Tactile collision response between player vehicle and opponent racers.
     */
    fun onCarCollision(impactSpeed: Float, heavy: Boolean) {
        when {
            heavy || impactSpeed >= 12.0f -> {
                // High-speed collision / t-bone pile-up
                vibrateWaveform(
                    timings = longArrayOf(70L, 25L, 100L, 30L, 60L),
                    amplitudes = intArrayOf(255, 0, 215, 0, 130),
                    priorityMs = 285L
                )
            }
            impactSpeed < 3.2f -> {
                vibrateOneShot(durationMs = 35L, amplitude = 85, priorityMs = 35L)
            }
            impactSpeed < 7.5f -> {
                vibrateOneShot(durationMs = 65L, amplitude = 150, priorityMs = 65L)
            }
            else -> {
                vibrateWaveform(
                    timings = longArrayOf(50L, 20L, 65L),
                    amplitudes = intArrayOf(220, 0, 160),
                    priorityMs = 135L
                )
            }
        }
    }

    /**
     * Tactile response for scraping or slamming into roadside barriers, walls, or bridge pillars.
     */
    fun onWallImpact(impact: Float, isPillar: Boolean, isGraze: Boolean) {
        if (isGraze) {
            vibrateOneShot(durationMs = 35L, amplitude = 95, priorityMs = 35L)
        } else if (impact > 11f || isPillar) {
            vibrateWaveform(
                timings = longArrayOf(65L, 25L, 95L),
                amplitudes = intArrayOf(255, 0, 185),
                priorityMs = 185L
            )
        } else {
            val amp = ((impact / 11f) * 160f + 65f).toInt().coerceIn(65, 220)
            vibrateOneShot(durationMs = 50L, amplitude = amp, priorityMs = 50L)
        }
    }

    /**
     * Collision with civilian street traffic.
     */
    fun onTrafficCollision(relSpeed: Float, trafficWrecked: Boolean) {
        if (trafficWrecked) {
            vibrateWaveform(
                timings = longArrayOf(80L, 30L, 120L, 35L, 70L),
                amplitudes = intArrayOf(255, 0, 230, 0, 135),
                priorityMs = 335L
            )
        } else {
            vibrateWaveform(
                timings = longArrayOf(60L, 20L, 70L),
                amplitudes = intArrayOf(230, 0, 150),
                priorityMs = 150L
            )
        }
    }

    // =========================================================================
    // 2. DESTRUIÇÃO (Player Wreck & Knockouts)
    // =========================================================================

    /**
     * Complete catastrophic destruction when the player's vehicle is wrecked.
     * Generates a multi-stage visceral explosion rumble across phone and gamepad.
     */
    fun onPlayerWrecked() {
        vibrateWaveform(
            timings = longArrayOf(120L, 30L, 95L, 35L, 90L, 40L, 80L),
            amplitudes = intArrayOf(255, 0, 240, 0, 180, 0, 110),
            priorityMs = 490L
        )
    }

    /**
     * Rewarding hit confirmation punch when the player knocks out a rival ("NOCAUTE!").
     */
    fun onPlayerKnockoutRival() {
        vibrateWaveform(
            timings = longArrayOf(55L, 30L, 80L),
            amplitudes = intArrayOf(235, 0, 255),
            priorityMs = 165L
        )
    }

    /**
     * Subtle hit confirmation when the player strikes a rival with a power-up.
     */
    fun onWeaponHitConfirmed(weapon: PowerUpType) {
        vibrateOneShot(durationMs = 45L, amplitude = 180, priorityMs = 45L)
    }

    // =========================================================================
    // 3. IMPACTO DE POWER-UPS RECEBIDO (Received Weapon Impacts)
    // =========================================================================

    /**
     * Distinct tactile signature per power-up when hit by rival weapons.
     */
    fun onPowerUpHitReceived(weapon: PowerUpType, wrecked: Boolean) {
        if (wrecked) {
            onPlayerWrecked()
            return
        }
        when (weapon) {
            PowerUpType.SHUNT -> {
                // Incoming homing missile explosion
                vibrateWaveform(
                    timings = longArrayOf(90L, 25L, 110L),
                    amplitudes = intArrayOf(255, 0, 190),
                    priorityMs = 225L
                )
            }
            PowerUpType.BOLT -> {
                // Electric discharge taser zap: rapid triple zap
                vibrateWaveform(
                    timings = longArrayOf(28L, 22L, 28L, 22L, 45L),
                    amplitudes = intArrayOf(235, 0, 255, 0, 205),
                    priorityMs = 145L
                )
            }
            PowerUpType.BARGE -> {
                // Expanding kinetic sonic wave blast
                vibrateWaveform(
                    timings = longArrayOf(100L, 20L, 50L),
                    amplitudes = intArrayOf(255, 0, 145),
                    priorityMs = 170L
                )
            }
            PowerUpType.MINE -> {
                // Instantaneous heavy mine detonation
                vibrateWaveform(
                    timings = longArrayOf(130L, 30L, 80L),
                    amplitudes = intArrayOf(255, 0, 175),
                    priorityMs = 240L
                )
            }
            PowerUpType.SNOWBALL -> {
                // Icy frost crackle & shivering tire freeze
                vibrateWaveform(
                    timings = longArrayOf(40L, 25L, 45L, 25L, 50L),
                    amplitudes = intArrayOf(190, 0, 165, 0, 125),
                    priorityMs = 185L
                )
            }
            PowerUpType.NITRO -> {
                // Rammed by opponent's nitro surge
                vibrateOneShot(durationMs = 70L, amplitude = 195, priorityMs = 70L)
            }
            PowerUpType.SHIELD -> {
                // Shield bash
                vibrateOneShot(durationMs = 45L, amplitude = 175, priorityMs = 45L)
            }
            PowerUpType.REPAIR -> {
                // Gentle diagnostic repair pulse
                vibrateWaveform(
                    timings = longArrayOf(22L, 18L, 28L),
                    amplitudes = intArrayOf(115, 0, 145),
                    priorityMs = 68L
                )
            }
        }
    }

    /**
     * Firm metallic deflection tap when the player's Shield absorbs an incoming attack.
     */
    fun onShieldDeflected() {
        vibrateWaveform(
            timings = longArrayOf(35L, 15L, 25L),
            amplitudes = intArrayOf(205, 0, 125),
            priorityMs = 75L
        )
    }

    // =========================================================================
    // 4. PLACAS E ETC. (Road signs, barriers, destructible props)
    // =========================================================================

    /**
     * Knocks down a roadside chevron curve sign ("placas").
     * Crisp, snappy crunch impulse.
     */
    fun onChevronSignKnocked() {
        vibrateOneShot(durationMs = 42L, amplitude = 195, priorityMs = 42L)
    }

    /**
     * Smashes through destructible roadside obstacles (plastic barriers, posts, rocks).
     */
    fun onRoadsideObstacleKnocked(kind: RoadsideObstacleKind) {
        when (kind) {
            RoadsideObstacleKind.ROCK -> {
                vibrateWaveform(
                    timings = longArrayOf(55L, 20L, 45L),
                    amplitudes = intArrayOf(245, 0, 175),
                    priorityMs = 120L
                )
            }
            RoadsideObstacleKind.BARRIER -> {
                vibrateOneShot(durationMs = 50L, amplitude = 185, priorityMs = 50L)
            }
            RoadsideObstacleKind.PILLAR -> {
                vibrateOneShot(durationMs = 45L, amplitude = 165, priorityMs = 45L)
            }
        }
    }

    // =========================================================================
    // 5. PNEUS EM TERRENO ARENOSO, ROCHOSO, CASCALHOS E ZEBRAS (Terrain Haptics)
    // =========================================================================

    /**
     * Evaluates tire-ground interaction each frame and emits terrain micro-haptics
     * when driving over curbs, gravel, sand, rocks, or mud.
     */
    fun updateTerrainRumble(
        surfaceType: SurfaceType,
        onCurb: Boolean,
        inGravel: Boolean,
        inMud: Boolean = false,
        trackTheme: TrackTheme,
        speedNorm: Float,
        dt: Float
    ) {
        if (!vibrationEnabled || vibrationStrength <= 0.01f) return
        val now = SystemClock.elapsedRealtime()
        if (now < busyUntilMs) return
        if (speedNorm < 0.12f) return

        val clampedSpd = speedNorm.coerceIn(0f, 1.35f)
        if (onCurb || surfaceType == SurfaceType.CURB) {
            // Zebras / Corrugated rumble strip ridges
            val interval = (66L - (clampedSpd * 26f).toLong()).coerceIn(34L, 66L)
            if (now - lastTerrainPulseMs >= interval) {
                lastTerrainPulseMs = now
                val amp = (122f + clampedSpd * 38f).toInt().coerceIn(100, 175)
                vibrateOneShot(durationMs = 18L, amplitude = amp, priorityMs = 18L)
            }
        } else if (inMud) {
            // Lama / Terra pesada
            val interval = 60L
            if (now - lastTerrainPulseMs >= interval) {
                lastTerrainPulseMs = now
                val amp = (115f + clampedSpd * 32f).toInt().coerceIn(105, 165)
                vibrateOneShot(durationMs = 32L, amplitude = amp, priorityMs = 32L)
            }
        } else if (inGravel) {
            // Cascalhos / Gravel chatter (stones pinging chassis and tires slipping)
            val interval = 42L + Random.nextLong(32L)
            if (now - lastTerrainPulseMs >= interval) {
                lastTerrainPulseMs = now
                val amp = (112 + Random.nextInt(70) + (clampedSpd * 22f).toInt()).coerceIn(100, 210)
                val dur = 20L + Random.nextLong(14L)
                vibrateOneShot(durationMs = dur, amplitude = amp, priorityMs = dur)
            }
        } else if (surfaceType == SurfaceType.SHOULDER) {
            when (trackTheme) {
                TrackTheme.COASTAL, TrackTheme.CANYON, TrackTheme.RIO_COAST, TrackTheme.NATAL_BRIDGE, TrackTheme.SANTOS_OUTRUN -> {
                    // Terreno Arenoso / Sand: soft continuous gritty resistance
                    val interval = 52L
                    if (now - lastTerrainPulseMs >= interval) {
                        lastTerrainPulseMs = now
                        val amp = (78f + clampedSpd * 38f).toInt().coerceIn(72, 125)
                        vibrateOneShot(durationMs = 30L, amplitude = amp, priorityMs = 30L)
                    }
                }
                TrackTheme.SERRA_RASTRO, TrackTheme.ALPINE -> {
                    // Terreno Rochoso / Rocky: harsh jagged uneven bumps
                    val interval = 46L + Random.nextLong(38L)
                    if (now - lastTerrainPulseMs >= interval) {
                        lastTerrainPulseMs = now
                        val amp = (155 + Random.nextInt(75)).coerceIn(145, 240)
                        val dur = 34L + Random.nextLong(18L)
                        vibrateOneShot(durationMs = dur, amplitude = amp, priorityMs = dur)
                    }
                }
                TrackTheme.FARM, TrackTheme.FOREST -> {
                    // Mud / Terreno Terroso
                    val interval = 60L
                    if (now - lastTerrainPulseMs >= interval) {
                        lastTerrainPulseMs = now
                        vibrateOneShot(durationMs = 28L, amplitude = 125, priorityMs = 28L)
                    }
                }
                else -> {
                    // General rough shoulder grass/gravel
                    val interval = 56L
                    if (now - lastTerrainPulseMs >= interval) {
                        lastTerrainPulseMs = now
                        vibrateOneShot(durationMs = 24L, amplitude = 104, priorityMs = 24L)
                    }
                }
            }
        }
    }

    // =========================================================================
    // 6. OUTROS EVENTOS DE PILOTAGEM (Landing, Nitro, Boost Pad, Animal, Pickup)
    // =========================================================================

    /**
     * Heavy suspension landing thud when car drops back to track after jump.
     */
    fun onLanding(intensity: Float) {
        val k = intensity.coerceIn(0.35f, 1.25f)
        val mainAmp = (165f + k * 75f).toInt().coerceIn(145, 255)
        val reboundAmp = (85f + k * 55f).toInt().coerceIn(75, 165)
        vibrateWaveform(
            timings = longArrayOf(42L, 26L, 58L),
            amplitudes = intArrayOf(mainAmp, 0, reboundAmp),
            priorityMs = 126L
        )
    }

    /**
     * Nitro activation surge.
     */
    fun onNitroFired() {
        vibrateWaveform(
            timings = longArrayOf(35L, 20L, 50L),
            amplitudes = intArrayOf(180, 0, 220),
            priorityMs = 105L
        )
    }

    /**
     * Boost pad surge on track arrows.
     */
    fun onBoostPad() {
        vibrateWaveform(
            timings = longArrayOf(28L, 18L, 42L),
            amplitudes = intArrayOf(155, 0, 205),
            priorityMs = 88L
        )
    }

    /**
     * Subtle confirmation pulse when collecting a power-up orb.
     */
    fun onPickupCollected() {
        vibrateOneShot(durationMs = 28L, amplitude = 120, priorityMs = 28L)
    }

    /**
     * Impact with a rural animal crossing the track.
     */
    fun onAnimalImpact() {
        vibrateWaveform(
            timings = longArrayOf(65L, 25L, 85L),
            amplitudes = intArrayOf(240, 0, 175),
            priorityMs = 175L
        )
    }

    /**
     * Test vibration pulse for the Options Menu slider/toggle.
     */
    fun previewHapticPulse(strength: Float = vibrationStrength) {
        if (!vibrationEnabled) return
        val amp = (230f * strength.coerceIn(0.2f, 1f)).toInt().coerceIn(45, 255)
        vibrateWaveform(
            timings = longArrayOf(45L, 25L, 70L),
            amplitudes = intArrayOf((amp * 0.75f).toInt().coerceIn(35, 255), 0, amp),
            priorityMs = 140L
        )
    }

    fun cancel() {
        forEachTargetVibrator { v ->
            runCatching { v.cancel() }
        }
        busyUntilMs = 0L
    }
}
