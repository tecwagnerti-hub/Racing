package com.example

import com.example.combatroad.lan.LanEntityInterpolationBuffer
import com.example.combatroad.lan.LanInterpolatedPose
import com.example.combatroad.lan.LanWorldInterpolator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class LanEntityInterpolatorTest {

    @Test
    fun rejectsOutOfOrderAndDuplicatePackets() {
        val buf = LanEntityInterpolationBuffer()
        assertTrue(
            buf.push(
                seq = 10L, serverTimeSec = 1.00f, mappedTimeMs = 1000L,
                x = 10f, y = 0f, z = 20f, vx = 5f, vz = 0f,
                heading = 0f, pitch = 0f, roll = 0f, speed = 5f, steerVisual = 0f, airHeight = 0f
            )
        )
        // Duplicate seq
        assertFalse(
            buf.push(
                seq = 10L, serverTimeSec = 1.02f, mappedTimeMs = 1020L,
                x = 11f, y = 0f, z = 20f, vx = 5f, vz = 0f,
                heading = 0f, pitch = 0f, roll = 0f, speed = 5f, steerVisual = 0f, airHeight = 0f
            )
        )
        // Older seq
        assertFalse(
            buf.push(
                seq = 9L, serverTimeSec = 1.05f, mappedTimeMs = 1050L,
                x = 12f, y = 0f, z = 20f, vx = 5f, vz = 0f,
                heading = 0f, pitch = 0f, roll = 0f, speed = 5f, steerVisual = 0f, airHeight = 0f
            )
        )
        // Older server timestamp even with newer seq
        assertFalse(
            buf.push(
                seq = 11L, serverTimeSec = 0.95f, mappedTimeMs = 1040L,
                x = 12f, y = 0f, z = 20f, vx = 5f, vz = 0f,
                heading = 0f, pitch = 0f, roll = 0f, speed = 5f, steerVisual = 0f, airHeight = 0f
            )
        )
        // Older mapped timestamp
        assertFalse(
            buf.push(
                seq = 12L, serverTimeSec = 1.02f, mappedTimeMs = 990L,
                x = 12f, y = 0f, z = 20f, vx = 5f, vz = 0f,
                heading = 0f, pitch = 0f, roll = 0f, speed = 5f, steerVisual = 0f, airHeight = 0f
            )
        )
    }

    @Test
    fun interpolatesSmoothlyBetweenBracketingSamplesAt70msDelay() {
        val world = LanWorldInterpolator(interpDelayMs = 70L)
        val t0 = world.mapServerPacketTimeMs(seq = 1L, serverTimeSec = 1.00f, arrivalNowMs = 1000L)
        val t1 = world.mapServerPacketTimeMs(seq = 2L, serverTimeSec = 1.05f, arrivalNowMs = 1050L)
        val t2 = world.mapServerPacketTimeMs(seq = 3L, serverTimeSec = 1.10f, arrivalNowMs = 1100L)
        assertNotNull(t0)
        assertNotNull(t1)
        assertNotNull(t2)

        world.pushEntityPose(
            "lan_1", 1L, 1.00f, t0!!,
            x = 0f, y = 0f, z = 0f, vx = 20f, vz = 0f,
            heading = 0f, pitch = 0f, roll = 0f, speed = 20f, steerVisual = 0f, airHeight = 0f
        )
        world.pushEntityPose(
            "lan_1", 2L, 1.05f, t1!!,
            x = 2f, y = 1f, z = 4f, vx = 20f, vz = 0f,
            heading = 0.2f, pitch = 0.1f, roll = -0.1f, speed = 22f, steerVisual = 0.3f, airHeight = 0.4f
        )
        world.pushEntityPose(
            "lan_1", 3L, 1.10f, t2!!,
            x = 4f, y = 2f, z = 8f, vx = 20f, vz = 0f,
            heading = 0.4f, pitch = 0.2f, roll = -0.2f, speed = 24f, steerVisual = 0.6f, airHeight = 0.8f
        )

        // At nowMs = 1095, renderTimeMs = 1095 - 70 = 1025 (exact midpoint between t0=1000 and t1=1050)
        val out = LanInterpolatedPose()
        assertTrue(world.sampleEntity("lan_1", nowMs = 1095L, out = out))
        assertEquals(1.0f, out.x, 0.01f)
        assertEquals(0.5f, out.y, 0.01f)
        assertEquals(2.0f, out.z, 0.01f)
        assertEquals(0.1f, out.heading, 0.01f)
        assertEquals(21.0f, out.speed, 0.01f)
        assertFalse(out.snapped)
    }

    @Test
    fun slerpAngleTakesShortestArcAcrossPiBoundary() {
        val a = (PI - 0.1).toFloat()
        val b = (-PI + 0.1).toFloat()
        val mid = LanEntityInterpolationBuffer.slerpAngle(a, b, 0.5f)
        // Shortest midpoint between +174 deg and -174 deg is +/- 180 deg (PI), not 0!
        assertTrue("Expected angle near ±PI, got $mid", abs(abs(mid) - PI.toFloat()) < 0.02f)
    }

    @Test
    fun extrapolatesMildlyAndCapsOnLatePackets() {
        val buf = LanEntityInterpolationBuffer()
        buf.push(1L, 1.00f, 1000L, 0f, 0f, 0f, 40f, 0f, 0f, 0f, 0f, 40f, 0f, 0f)
        buf.push(2L, 1.05f, 1050L, 2f, 0f, 0f, 40f, 0f, 0f, 0f, 0f, 40f, 0f, 0f)

        val out = LanInterpolatedPose()
        // 30ms late -> linear extrapolation within knee (0.03 * 40 = 1.2m)
        assertTrue(buf.sample(1080L, out))
        assertEquals(3.2f, out.x, 0.02f)

        // 500ms late -> damped cap at MAX_EXTRAPOLATION_SEC (0.095s * 40 = 3.8m)
        assertTrue(buf.sample(1550L, out))
        assertTrue(
            "Expected capped extrapolation <= 5.81m, got ${out.x}",
            out.x <= 2f + LanEntityInterpolationBuffer.MAX_EXTRAPOLATION_SEC * 40f + 0.02f
        )
        assertTrue("Expected forward extrapolation > 3.2m, got ${out.x}", out.x > 3.2f)
    }

    @Test
    fun snapsCleanlyOnLargeTeleportDisplacement() {
        val buf = LanEntityInterpolationBuffer()
        buf.push(1L, 1.00f, 1000L, 0f, 0f, 0f, 10f, 0f, 0f, 0f, 0f, 10f, 0f, 0f)
        buf.push(2L, 1.05f, 1050L, 50f, 0f, 0f, 10f, 0f, 0f, 0f, 0f, 10f, 0f, 0f)

        val out = LanInterpolatedPose()
        assertTrue(buf.sample(1050L, out))
        assertEquals(50f, out.x, 0.01f)
    }

    @Test
    fun clockOffsetMappingRejectsGlobalOutOfOrderAndSmoothsWifiSpike() {
        val world = LanWorldInterpolator(interpDelayMs = 70L)
        val m1 = world.mapServerPacketTimeMs(seq = 1L, serverTimeSec = 1.00f, arrivalNowMs = 1000L)
        val m2 = world.mapServerPacketTimeMs(seq = 2L, serverTimeSec = 1.02f, arrivalNowMs = 1020L)
        // Simulate a transient 120ms Wi-Fi jitter spike
        val m3 = world.mapServerPacketTimeMs(seq = 3L, serverTimeSec = 1.04f, arrivalNowMs = 1160L)
        val dup = world.mapServerPacketTimeMs(seq = 2L, serverTimeSec = 1.02f, arrivalNowMs = 1170L)

        assertNotNull(m1)
        assertNotNull(m2)
        assertNotNull(m3)
        assertNull(dup)
        // Because of asymmetric smoothing, m3 stays close to 1040ms instead of jumping to 1160ms!
        assertTrue("Expected smoothed timestamp near 1040ms, got $m3", m3!! < 1055L)
    }
}
