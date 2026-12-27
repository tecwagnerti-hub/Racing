package com.example

import com.example.combatroad.game.*
import com.example.combatroad.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sign

class PhysicsAndAiRegressionTest {

    @Test
    fun startFinishArchPillarsClearBarrierCorridorOnAllTracks() {
        val carRadius = 0.94f
        for (spec in Catalog.TRACKS_CATALOG) {
            val built = TrackMath.buildTrackData(
                spec.controlPoints,
                spec.roadWidth,
                240,
                BuildTrackOptions(isPointToPoint = spec.isPointToPoint)
            )
            val halfRoad = built.roadWidth * 0.5f
            val barrierLimit = halfRoad + 3.65f
            val archPillars = built.gantryPillars.filter { it.baseY == null && it.topY == null }
            assertTrue("Expected arch pillars for ${spec.id}", archPillars.isNotEmpty())
            for (pillar in archPillars) {
                val proj = TrackMath.projectPointToTrack(built, pillar.x, pillar.z, 0, pillar.y ?: 0f)
                val innerReach = abs(proj.lateralOffset) - pillar.radius - carRadius
                assertTrue(
                    "Track ${spec.id} arch pillar innerReach=$innerReach overlaps barrierLimit=$barrierLimit",
                    innerReach >= barrierLimit - 0.01f
                )
            }
        }
    }

    @Test
    fun carEscapesBarrierCornerSmoothlyWithThrottleAndInwardSteer() {
        val car = Catalog.findCarById("gol-quadrado-gts")
        val spec = Catalog.findTrackById("costa-do-sol")
        val built = TrackMath.buildTrackData(spec.controlPoints, spec.roadWidth, 240)
        val metrics = VehiclePhysics.computeVehicleMetrics(car.stats, car.bodyStyle, car.engineTorqueMult)

        val s = built.samples[10]
        val halfRoad = built.roadWidth * 0.5f
        val wallLat = halfRoad + 3.60f
        val trackYaw = atan2(s.tx, s.tz)
        // Pin car nose-first at 55 degrees into the right barrier at near-zero speed
        val racer = RacerState(
            id = "p0",
            name = "Teste",
            isPlayer = true,
            carSpec = car,
            colorHex = car.primaryHex,
            x = s.x + s.rx * wallLat,
            y = s.y,
            z = s.z + s.rz * wallLat,
            vx = 0f,
            vz = 0f,
            heading = TrackMath.normalizeAngle(trackYaw + 0.95f),
            trackIndex = 10,
            hp = metrics.maxHp,
            maxHp = metrics.maxHp,
            ghostHp = metrics.maxHp,
            massKg = metrics.massKg,
            surfaceType = SurfaceType.SHOULDER
        )

        val startLat = TrackMath.projectPointToTrack(built, racer.x, racer.z, racer.trackIndex, racer.y).lateralOffset
        repeat(125) { step ->
            VehiclePhysics.stepRacerPhysics(
                racer = racer,
                input = DriverInput(throttle = 1f, brake = 0f, steer = -1f, drift = false),
                track = built,
                dt = 0.016f,
                totalLaps = 3,
                raceTime = step * 0.016f
            )
        }
        val endProj = TrackMath.projectPointToTrack(built, racer.x, racer.z, racer.trackIndex, racer.y)
        assertTrue(
            "Expected car to escape right wall (startLat=$startLat, endLat=${endProj.lateralOffset})",
            endProj.lateralOffset < startLat - 2.5f
        )
        assertTrue("Expected car to build escape speed, got ${racer.speed}", racer.speed > 12f)
    }

    @Test
    fun aiDrivesSmoothlyWithoutZigZaggingOrGettingStuck() {
        val car = Catalog.findCarById("bmw-m3-gtr")
        val spec = Catalog.findTrackById("costa-do-sol")
        val built = TrackMath.buildTrackData(spec.controlPoints, spec.roadWidth, 240)
        val metrics = VehiclePhysics.computeVehicleMetrics(car.stats, car.bodyStyle, car.engineTorqueMult)

        val s0 = built.samples[0]
        val ai = RacerState(
            id = "ai0",
            name = "IA",
            isPlayer = false,
            carSpec = car,
            colorHex = car.primaryHex,
            x = s0.x,
            y = s0.y,
            z = s0.z,
            heading = atan2(s0.tx, s0.tz),
            trackIndex = 0,
            hp = metrics.maxHp,
            maxHp = metrics.maxHp,
            ghostHp = metrics.maxHp,
            massKg = metrics.massKg
        )
        val allRacers = listOf(ai)
        val dt = 0.016f
        val totalSteps = (15f / dt).toInt()
        var steerSignFlips = 0
        var lastSignificantSign = 0f
        var maxLatAbs = 0f
        var minSpeedAfterLaunch = Float.POSITIVE_INFINITY

        for (step in 0 until totalSteps) {
            val dec = AiController.computeAiDecision(
                racer = ai,
                track = built,
                allRacers = allRacers,
                hazards = emptyList(),
                difficulty = DifficultyLevel.PRO,
                playerDistance = ai.totalDistance,
                dt = dt,
                randomFn = { 0.99f }
            )
            if (step > 180 && abs(dec.input.steer) > 0.10f) {
                val sgn = sign(dec.input.steer)
                if (lastSignificantSign != 0f && sgn != lastSignificantSign) {
                    steerSignFlips++
                }
                lastSignificantSign = sgn
            }
            VehiclePhysics.stepRacerPhysics(
                racer = ai,
                input = dec.input,
                track = built,
                dt = dt,
                totalLaps = 3,
                raceTime = step * dt
            )
            if (step > 180) {
                val proj = TrackMath.projectPointToTrack(built, ai.x, ai.z, ai.trackIndex, ai.y)
                maxLatAbs = maxOf(maxLatAbs, abs(proj.lateralOffset))
                minSpeedAfterLaunch = minOf(minSpeedAfterLaunch, ai.speed)
            }
        }

        // Over 12s after launch across straights & turns, healthy AI shouldn't oscillate rapidly
        assertTrue("Expected steady AI progress > 400m, got ${ai.totalDistance}", ai.totalDistance > 400f)
        assertTrue("Expected AI never to stall (minSpeed=$minSpeedAfterLaunch)", minSpeedAfterLaunch > 12f)
        assertTrue("Expected few steer sign flips (<= 14 in 12s), got $steerSignFlips", steerSignFlips <= 14)
        assertTrue("Expected AI to stay inside barrier corridor (maxLat=$maxLatAbs)", maxLatAbs <= built.roadWidth * 0.5f + 3.66f)
    }

    @Test
    fun allBrazukaCarsAreUnlockedByDefaultAtZeroCost() {
        val freshRecords = CareerRecords()
        val brazukas = Catalog.CARS_CATALOG.filter { it.category == CarCategoryId.BRAZUKA }
        assertTrue("Expected Brazuka cars in catalog", brazukas.isNotEmpty())
        for (car in brazukas) {
            assertTrue(
                "Expected ${car.id} to be unlocked by default",
                CareerEconomy.isCarUnlocked(car.id, freshRecords)
            )
            val cost = CareerEconomy.getUnlockCost(car.id)
            assertEquals("Expected zero pointsCost for ${car.id}", 0, cost.pointsCost)
            assertEquals("Expected zero cashCost for ${car.id}", 0, cost.cashCost)
        }
    }

    @Test
    fun chevyOmegaV6IsConfiguredInClassCWithFiveColorsAndV6Audio() {
        val omega = Catalog.CARS_CATALOG.firstOrNull { it.id == "chevy-omega-v6" }
        assertNotNull("Expected chevy-omega-v6 in catalog", omega)
        omega!!
        assertEquals(CarCategoryId.C, omega.category)
        assertEquals(CarBodyStyle.OMEGA_V6, omega.bodyStyle)
        assertEquals(EngineArchitecture.V6_EXECUTIVE, EngineSoundProfiles.forCar(omega).arch)

        val palettes = Catalog.getCarColorPalettes(omega)
        assertEquals("Expected 5 colors for Omega V6", 5, palettes.size)
        val paletteIds = palettes.map { it.id }.toSet()
        assertTrue(paletteIds.containsAll(listOf("omega-preto", "omega-branco", "omega-vermelho", "omega-prata", "omega-amarelo")))
    }

    @Test
    fun allTracksAreWideAndHaveOpenSweepingCurves() {
        for (spec in Catalog.TRACKS_CATALOG) {
            assertTrue("Expected wide track ${spec.id} (>= 28m), got ${spec.roadWidth}", spec.roadWidth >= 28f)
            val built = TrackMath.buildTrackData(
                spec.controlPoints,
                spec.roadWidth,
                360,
                BuildTrackOptions(
                    viaductZones = spec.viaductZones,
                    tunnelZones = spec.tunnelZones,
                    loopZones = spec.loopZones,
                    seedKey = spec.id,
                    isPointToPoint = spec.isPointToPoint
                )
            )
            val n = built.samples.size
            val segLen = built.totalLength / (if (spec.isPointToPoint) n - 1 else n).coerceAtLeast(1)
            var minRadius = Float.POSITIVE_INFINITY
            for (i in 0 until n) {
                val s = built.samples[i]
                if (s.inLoop) continue
                if (spec.isPointToPoint && (i == 0 || i == n - 1)) continue
                val k = abs(s.curvature) / segLen.coerceAtLeast(1e-3f)
                if (k > 1e-4f) {
                    val r = 1f / k
                    if (r < minRadius) minRadius = r
                }
            }
            assertTrue(
                "Expected open sweeping curves on ${spec.id} (minRadius >= 50m), got $minRadius",
                minRadius >= 50f
            )
        }
    }
}
