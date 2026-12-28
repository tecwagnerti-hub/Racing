package com.example.combatroad.lan

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToLong

/**
 * Timestamped 3D network pose sample used by the LAN Guest entity interpolation buffer.
 */
data class LanPoseSample(
    val sampleTimeMs: Long,
    val serverTimeSec: Float,
    val seq: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vz: Float,
    val heading: Float,
    val pitch: Float,
    val roll: Float,
    val speed: Float,
    val steerVisual: Float,
    val airHeight: Float
)

/**
 * Reusable zero-allocation output struct for interpolated 3D poses.
 */
data class LanInterpolatedPose(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vz: Float = 0f,
    var heading: Float = 0f,
    var pitch: Float = 0f,
    var roll: Float = 0f,
    var speed: Float = 0f,
    var steerVisual: Float = 0f,
    var airHeight: Float = 0f,
    var snapped: Boolean = false
)

/**
 * Thread-safe timestamped ring/history buffer for a single remote entity.
 * - Strictly discards out-of-order packets (older timestamp or seq).
 * - Interpolates smoothly (lerp + shortest-angle heading slerp) at a fixed visual delay (~70ms).
 * - Applies mild velocity-based damped extrapolation if a Wi-Fi packet arrives late.
 */
class LanEntityInterpolationBuffer(
    private val capacity: Int = 20
) {
    private val lock = Any()
    private val samples = ArrayDeque<LanPoseSample>(capacity)
    private var lastSeq: Long = -1L
    private var lastServerTimeSec: Float = -1f
    private var lastSampleTimeMs: Long = -1L

    fun clear() = synchronized(lock) {
        samples.clear()
        lastSeq = -1L
        lastServerTimeSec = -1f
        lastSampleTimeMs = -1L
    }

    /**
     * Pushes a received pose sample into the buffer.
     * Returns true if accepted, false if rejected as out-of-order/duplicate.
     */
    fun push(
        seq: Long,
        serverTimeSec: Float,
        mappedTimeMs: Long,
        x: Float,
        y: Float,
        z: Float,
        vx: Float,
        vz: Float,
        heading: Float,
        pitch: Float,
        roll: Float,
        speed: Float,
        steerVisual: Float,
        airHeight: Float
    ): Boolean = synchronized(lock) {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite() || !heading.isFinite()) {
            return false
        }
        val seqReset = lastSeq >= 0L && (lastSeq - seq > SEQ_RESET_THRESHOLD)
        val timeReset = lastServerTimeSec > 0f && serverTimeSec > 0f && (lastServerTimeSec - serverTimeSec > 5.0f)
        if (seqReset || timeReset) {
            samples.clear()
            lastSeq = -1L
            lastServerTimeSec = -1f
            lastSampleTimeMs = -1L
        }

        // Strict out-of-order / duplicate rejection
        if (lastSeq >= 0L && seq <= lastSeq) return false
        if (lastServerTimeSec >= 0f && serverTimeSec > 0f && serverTimeSec < lastServerTimeSec - 0.0005f) {
            return false
        }
        if (lastSampleTimeMs >= 0L && mappedTimeMs < lastSampleTimeMs) {
            return false
        }

        // Guarantee strictly monotonic sample timestamps for clean division during lerp
        val safeTimeMs = if (lastSampleTimeMs >= 0L && mappedTimeMs <= lastSampleTimeMs) {
            lastSampleTimeMs + 1L
        } else {
            mappedTimeMs
        }

        // If the car jumped huge distance (respawn / race restart), drop stale history so it snaps cleanly
        val newest = samples.lastOrNull()
        if (newest != null && hypot(x - newest.x, z - newest.z) > SNAP_DISTANCE_M) {
            samples.clear()
        }

        while (samples.size >= capacity) {
            samples.removeFirst()
        }
        samples.addLast(
            LanPoseSample(
                sampleTimeMs = safeTimeMs,
                serverTimeSec = serverTimeSec,
                seq = seq,
                x = x,
                y = y,
                z = z,
                vx = vx,
                vz = vz,
                heading = heading,
                pitch = pitch,
                roll = roll,
                speed = speed,
                steerVisual = steerVisual,
                airHeight = airHeight
            )
        )
        lastSeq = seq
        lastServerTimeSec = serverTimeSec
        lastSampleTimeMs = safeTimeMs
        return true
    }

    /**
     * Evaluates the interpolated pose at [renderTimeMs] (typically `nowMs - 70L`).
     */
    fun sample(renderTimeMs: Long, out: LanInterpolatedPose): Boolean = synchronized(lock) {
        if (samples.isEmpty()) return false
        out.snapped = false

        val first = samples.first()
        val last = samples.last()

        if (samples.size == 1 || renderTimeMs <= first.sampleTimeMs) {
            // If we only have one sample and renderTime is slightly ahead, gently extrapolate from it
            val target = first
            val ageSec = if (samples.size == 1 && renderTimeMs > target.sampleTimeMs) {
                computeDampedExtrapolationSec((renderTimeMs - target.sampleTimeMs) / 1000f)
            } else {
                0f
            }
            out.x = target.x + target.vx * ageSec
            out.y = target.y
            out.z = target.z + target.vz * ageSec
            out.vx = target.vx
            out.vz = target.vz
            out.heading = target.heading
            out.pitch = target.pitch
            out.roll = target.roll
            out.speed = target.speed
            out.steerVisual = target.steerVisual
            out.airHeight = target.airHeight
            return true
        }

        if (renderTimeMs >= last.sampleTimeMs) {
            val rawLateSec = ((renderTimeMs - last.sampleTimeMs) / 1000f).coerceAtLeast(0f)
            val leadSec = computeDampedExtrapolationSec(rawLateSec)
            out.x = last.x + last.vx * leadSec
            out.y = last.y
            out.z = last.z + last.vz * leadSec
            out.vx = last.vx
            out.vz = last.vz
            // Slight heading prediction based on turn velocity isn't in packet; hold crisp last heading
            out.heading = last.heading
            out.pitch = last.pitch
            out.roll = last.roll
            out.speed = last.speed
            out.steerVisual = last.steerVisual
            out.airHeight = last.airHeight
            return true
        }

        // Find the two bracketing samples: a.sampleTimeMs <= renderTimeMs <= b.sampleTimeMs
        var a = first
        var b = last
        for (i in 0 until samples.size - 1) {
            val cur = samples[i]
            val nxt = samples[i + 1]
            if (renderTimeMs in cur.sampleTimeMs..nxt.sampleTimeMs) {
                a = cur
                b = nxt
                break
            }
        }

        val span = (b.sampleTimeMs - a.sampleTimeMs).coerceAtLeast(1L).toFloat()
        val u = ((renderTimeMs - a.sampleTimeMs) / span).coerceIn(0f, 1f)

        // Snap on discontinuous teleport between consecutive samples
        if (hypot(b.x - a.x, b.z - a.z) > SNAP_DISTANCE_M) {
            out.x = b.x
            out.y = b.y
            out.z = b.z
            out.vx = b.vx
            out.vz = b.vz
            out.heading = b.heading
            out.pitch = b.pitch
            out.roll = b.roll
            out.speed = b.speed
            out.steerVisual = b.steerVisual
            out.airHeight = b.airHeight
            out.snapped = true
            return true
        }

        out.x = a.x + (b.x - a.x) * u
        out.y = a.y + (b.y - a.y) * u
        out.z = a.z + (b.z - a.z) * u
        out.vx = a.vx + (b.vx - a.vx) * u
        out.vz = a.vz + (b.vz - a.vz) * u
        out.heading = slerpAngle(a.heading, b.heading, u)
        out.pitch = a.pitch + (b.pitch - a.pitch) * u
        out.roll = a.roll + (b.roll - a.roll) * u
        out.speed = a.speed + (b.speed - a.speed) * u
        out.steerVisual = a.steerVisual + (b.steerVisual - a.steerVisual) * u
        out.airHeight = a.airHeight + (b.airHeight - a.airHeight) * u
        return true
    }

    companion object {
        const val DEFAULT_INTERP_DELAY_MS: Long = 70L
        const val MAX_EXTRAPOLATION_SEC: Float = 0.095f
        const val SOFT_EXTRAPOLATION_KNEE_SEC: Float = 0.040f
        const val SNAP_DISTANCE_M: Float = 22f
        private const val SEQ_RESET_THRESHOLD: Long = 10_000L

        /**
         * Mild damped velocity extrapolation for late Wi-Fi packets:
         * linear for the first 40ms, exponentially damped toward MAX_EXTRAPOLATION_SEC.
         */
        fun computeDampedExtrapolationSec(rawLateSec: Float): Float {
            if (rawLateSec <= 0f) return 0f
            return if (rawLateSec <= SOFT_EXTRAPOLATION_KNEE_SEC) {
                rawLateSec
            } else {
                val excess = rawLateSec - SOFT_EXTRAPOLATION_KNEE_SEC
                val maxTail = MAX_EXTRAPOLATION_SEC - SOFT_EXTRAPOLATION_KNEE_SEC
                SOFT_EXTRAPOLATION_KNEE_SEC + maxTail * (1f - exp(-excess * 14f))
            }.coerceIn(0f, MAX_EXTRAPOLATION_SEC)
        }

        /**
         * Shortest-arc angular interpolation (radians) avoiding ±PI wrap pops.
         */
        fun slerpAngle(a: Float, b: Float, t: Float): Float {
            var delta = (b - a) % (2f * PI.toFloat())
            if (delta > PI.toFloat()) delta -= 2f * PI.toFloat()
            if (delta < -PI.toFloat()) delta += 2f * PI.toFloat()
            return a + delta * t
        }
    }
}

/**
 * Coordinates entity interpolation buffers and host-clock mapping across all racers
 * for smooth jitter-free LAN Wi-Fi rendering (60-80ms interpolation window).
 */
class LanWorldInterpolator(
    val interpDelayMs: Long = LanEntityInterpolationBuffer.DEFAULT_INTERP_DELAY_MS
) {
    private val entityBuffers = ConcurrentHashMap<String, LanEntityInterpolationBuffer>()
    private val clockLock = Any()
    private var hasClockOffset = false
    private var clockOffsetMs = 0.0
    private var lastServerRaceTimeSec = -1f
    private var lastAcceptedGlobalSeq = -1L

    fun clear() {
        entityBuffers.clear()
        synchronized(clockLock) {
            hasClockOffset = false
            clockOffsetMs = 0.0
            lastServerRaceTimeSec = -1f
            lastAcceptedGlobalSeq = -1L
        }
    }

    /**
     * Maps host server `raceTime` onto local monotonic `elapsedRealtime()` clock with
     * low-latency smoothing so Wi-Fi packet arrival bunching never warps sample spacing.
     */
    fun mapServerPacketTimeMs(seq: Long, serverTimeSec: Float, arrivalNowMs: Long): Long? = synchronized(clockLock) {
        val seqReset = lastAcceptedGlobalSeq >= 0L && (lastAcceptedGlobalSeq - seq > 10_000L)
        val timeReset = lastServerRaceTimeSec > 0f && serverTimeSec > 0f && (lastServerRaceTimeSec - serverTimeSec > 5.0f)
        if (seqReset || timeReset) {
            entityBuffers.values.forEach { it.clear() }
            hasClockOffset = false
            lastServerRaceTimeSec = -1f
            lastAcceptedGlobalSeq = -1L
        }

        // Global out-of-order rejection
        if (lastAcceptedGlobalSeq >= 0L && seq <= lastAcceptedGlobalSeq) {
            return null
        }

        val serverMs = (serverTimeSec.toDouble() * 1000.0)
        val mapped = if (serverTimeSec > 0f) {
            val measuredOffset = arrivalNowMs.toDouble() - serverMs
            if (!hasClockOffset) {
                clockOffsetMs = measuredOffset
                hasClockOffset = true
            } else {
                val delta = measuredOffset - clockOffsetMs
                when {
                    kotlin.math.abs(delta) > 600.0 -> {
                        // Large pause/resume jump — re-lock immediately
                        clockOffsetMs = measuredOffset
                    }
                    delta < 0.0 -> {
                        // Packet arrived faster than baseline -> follow quickly downward to keep delay tight
                        clockOffsetMs += delta * 0.20
                    }
                    else -> {
                        // Packet arrived slower (Wi-Fi jitter spike) -> drift very gently upward
                        clockOffsetMs += delta * 0.025
                    }
                }
            }
            (serverMs + clockOffsetMs).roundToLong()
        } else {
            arrivalNowMs
        }

        lastAcceptedGlobalSeq = seq
        if (serverTimeSec > 0f) lastServerRaceTimeSec = serverTimeSec
        return mapped
    }

    fun pushEntityPose(
        entityId: String,
        seq: Long,
        serverTimeSec: Float,
        mappedTimeMs: Long,
        x: Float,
        y: Float,
        z: Float,
        vx: Float,
        vz: Float,
        heading: Float,
        pitch: Float,
        roll: Float,
        speed: Float,
        steerVisual: Float,
        airHeight: Float
    ): Boolean {
        val buf = entityBuffers.getOrPut(entityId) { LanEntityInterpolationBuffer() }
        return buf.push(
            seq = seq,
            serverTimeSec = serverTimeSec,
            mappedTimeMs = mappedTimeMs,
            x = x,
            y = y,
            z = z,
            vx = vx,
            vz = vz,
            heading = heading,
            pitch = pitch,
            roll = roll,
            speed = speed,
            steerVisual = steerVisual,
            airHeight = airHeight
        )
    }

    fun sampleEntity(entityId: String, nowMs: Long, out: LanInterpolatedPose): Boolean {
        val buf = entityBuffers[entityId] ?: return false
        return buf.sample(nowMs - interpDelayMs, out)
    }
}
