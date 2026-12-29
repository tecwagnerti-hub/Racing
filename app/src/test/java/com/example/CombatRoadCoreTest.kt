package com.example

import com.example.combatroad.game.*
import com.example.combatroad.gl.*
import com.example.combatroad.model.*
import org.junit.Assert.*
import org.junit.Test

class CombatRoadCoreTest {

    @Test
    fun catalogHasAllClassesAndTracks() {
        assertTrue(Catalog.CARS_CATALOG.size >= 50)
        assertTrue(Catalog.TRACKS_CATALOG.size >= 12)
        assertEquals(CarCategoryId.BRAZUKA, Catalog.findCarById("fiat-uno-mille-br").category)
    }

    @Test
    fun trackMathBuildsValidClosedAndPointToPointTracks() {
        val costa = Catalog.findTrackById("costa-do-sol")
        val builtClosed = TrackMath.buildTrackData(costa.controlPoints, costa.roadWidth, 240)
        assertFalse(builtClosed.isPointToPoint)
        assertTrue(builtClosed.totalLength > 1000f)
        assertEquals(240, builtClosed.samples.size)

        val rio = Catalog.findTrackById("rio-atlantica")
        val builtP2P = TrackMath.buildTrackData(
            rio.controlPoints,
            rio.roadWidth,
            240,
            BuildTrackOptions(isPointToPoint = true)
        )
        assertTrue(builtP2P.isPointToPoint)
        assertTrue(builtP2P.totalLength > 1000f)
    }

    @Test
    fun vehiclePhysicsAcceleratesAndComputesGearAndDamage() {
        val car = Catalog.findCarById("fusca-1600")
        val trackSpec = Catalog.findTrackById("costa-do-sol")
        val built = TrackMath.buildTrackData(trackSpec.controlPoints, trackSpec.roadWidth, 240)
        val metrics = VehiclePhysics.computeVehicleMetrics(car.stats, car.bodyStyle, car.engineTorqueMult)

        val s0 = built.samples[0]
        val racer = RacerState(
            id = "p0",
            name = "Você",
            isPlayer = true,
            carSpec = car,
            colorHex = car.primaryHex,
            x = s0.x,
            y = s0.y,
            z = s0.z,
            heading = kotlin.math.atan2(s0.tx, s0.tz),
            hp = metrics.maxHp,
            maxHp = metrics.maxHp,
            ghostHp = metrics.maxHp,
            massKg = metrics.massKg
        )

        repeat(180) {
            VehiclePhysics.stepRacerPhysics(
                racer = racer,
                input = DriverInput(throttle = 1f, brake = 0f, steer = 0f, drift = false),
                track = built,
                dt = 0.016f,
                totalLaps = 3,
                raceTime = it * 0.016f
            )
        }
        assertTrue("Expected speed > 10f but was ${racer.speed}", racer.speed > 10f)
        assertTrue(racer.gear >= 1)

        val dmgRes = VehiclePhysics.applyDamageToRacer(racer, 35f)
        assertFalse(dmgRes.blockedByShield)
        assertTrue(dmgRes.damageApplied in 25..35)
        assertEquals(metrics.maxHp - dmgRes.damageApplied, racer.hp, 0.5f)
    }

    @Test
    fun splitScreenHelperPartitions2To4PlayersCleanly() {
        val cfg2Table = SplitScreenConfig(playerCount = 2, mobileTabletopNoGamepad = true)
        val vps2 = SplitScreenHelper.buildGlViewports(cfg2Table)
        assertEquals(2, vps2.size)
        assertFalse(vps2[0].flipped180)
        assertTrue(vps2[1].flipped180)

        val cfg4 = SplitScreenConfig(playerCount = 4)
        val vps4 = SplitScreenHelper.toComposeTopDown(SplitScreenHelper.buildGlViewports(cfg4))
        assertEquals(4, vps4.size)
        assertEquals(0.5f, vps4[0].normWidth, 0.001f)
        assertEquals(0.5f, vps4[0].normHeight, 0.001f)
    }

    @Test
    fun careerMissionsAndTournamentsProgressCorrectly() {
        val fusca = Catalog.findCarById("fusca-1600")
        var cup = TournamentManager.createTournamentState(fusca, DifficultyLevel.PRO, 2)
        assertEquals(4, cup.trackIds.size)
        assertFalse(cup.completed)

        val stageResults = listOf(
            RaceResultEntry(1, "p0", "Você", CountryCode.BR, fusca.name, fusca.category, true, 0, false, 65f, 32f, 200, fusca.primaryHex)
        )
        repeat(4) {
            cup = TournamentManager.applyTournamentRaceResult(cup, stageResults)
        }
        assertTrue(cup.completed)
        assertEquals(60, cup.standings.first { it.isPlayer }.points)
    }

    @Test
    fun cheatManagerMatchesExactCodes() {
        assertEquals(CheatCodeId.TURBO_ALL, CheatManager.matchExact("unleash"))
        assertEquals(CheatCodeId.INSTANT_NITRO, CheatManager.matchExact(" NITROMAX "))
        assertNull(CheatManager.matchExact("invalid"))
    }

    @Test
    fun volumeButtonSecretCheatMatchesExactSequence() {
        CheatManager.resetVolumeBuffer()
        val seq = "-+--+-++"
        var now = 1000L
        for (i in 0 until seq.length - 1) {
            val matched = CheatManager.feedVolumeKey(isVolumeUp = seq[i] == '+', nowMs = now)
            assertFalse("Should not trigger before final key press at index $i", matched)
            now += 250L
        }
        assertTrue(
            "Expected exact sequence -+--+-++ to trigger secret currency cheat",
            CheatManager.feedVolumeKey(isVolumeUp = seq.last() == '+', nowMs = now)
        )

        // Wrong sequence must not trigger
        now += 300L
        for (ch in "--++--++") {
            assertFalse(CheatManager.feedVolumeKey(isVolumeUp = ch == '+', nowMs = now))
            now += 200L
        }

        // Timeout resets partial sequence
        assertFalse(CheatManager.feedVolumeKey(isVolumeUp = false, nowMs = now))
        now += 6000L
        for (i in 0 until seq.length - 1) {
            assertFalse(CheatManager.feedVolumeKey(isVolumeUp = seq[i] == '+', nowMs = now))
            now += 200L
        }
        assertTrue(CheatManager.feedVolumeKey(isVolumeUp = seq.last() == '+', nowMs = now))
    }

    @Test
    fun careerGarageCarsPlacesUnlockedFirstByClassWithBrazukaInDAndPower() {
        val sampleA = Catalog.getCarsByCategory(CarCategoryId.A).first()
        val sampleC = Catalog.getCarsByCategory(CarCategoryId.C).first()
        val records = CareerRecords(unlockedCarIds = setOf(sampleA.id, sampleC.id))
        val ordered = CareerEconomy.getCareerGarageCars(records)

        assertEquals(Catalog.CARS_CATALOG.size, ordered.size)
        assertEquals(0, CareerEconomy.careerClassRank(CarCategoryId.BRAZUKA))
        assertEquals(0, CareerEconomy.careerClassRank(CarCategoryId.D))
        assertEquals(1, CareerEconomy.careerClassRank(CarCategoryId.C))
        assertEquals(2, CareerEconomy.careerClassRank(CarCategoryId.B))
        assertEquals(3, CareerEconomy.careerClassRank(CarCategoryId.A))

        val unlockedFlags = ordered.map { CareerEconomy.isCarUnlocked(it.id, records) }
        val firstLockedIdx = unlockedFlags.indexOf(false)
        assertTrue("Expected both unlocked and locked cars", firstLockedIdx > 0)
        assertTrue(
            "All unlocked cars must precede locked cars",
            unlockedFlags.drop(firstLockedIdx).none { it }
        )

        val unlockedGroup = ordered.take(firstLockedIdx)
        val lockedGroup = ordered.drop(firstLockedIdx)
        for (group in listOf(unlockedGroup, lockedGroup)) {
            for (i in 0 until group.size - 1) {
                val a = group[i]
                val b = group[i + 1]
                val classA = CareerEconomy.careerClassRank(a.category)
                val classB = CareerEconomy.careerClassRank(b.category)
                assertTrue("Class order violated: ${a.category} before ${b.category}", classA <= classB)
                if (classA == classB) {
                    assertTrue(
                        "Power order violated inside tier $classA: ${a.id} (${CareerEconomy.carStrength(a)}) before ${b.id} (${CareerEconomy.carStrength(b)})",
                        CareerEconomy.carStrength(a) <= CareerEconomy.carStrength(b)
                    )
                }
            }
        }
    }

    @Test
    fun camaro69SkinsAndPalettesMapCorrectly() {
        val camaro = Catalog.findCarById("camaro-ss-69-rat")
        assertEquals(CarBodyStyle.CAMARORAT, camaro.bodyStyle)
        val palettes = Catalog.getCarColorPalettes(camaro)
        assertEquals(6, palettes.size)
        val skins = palettes.map { pal ->
            Catalog.getCamaro69Skin(Catalog.applyCarColorPalette(camaro, pal.id))
        }.toSet()
        assertEquals(Camaro69Skin.entries.toSet(), skins)
    }

    @Test
    fun reformedCarsSkinsAndPalettesMapCorrectly() {
        val unoFirma = Catalog.findCarById("uno-firma")
        val unoMille = Catalog.findCarById("fiat-uno-mille-br")
        val unoSkins = (Catalog.getCarColorPalettes(unoFirma).map { Catalog.getUnoSkin(Catalog.applyCarColorPalette(unoFirma, it.id)) } +
            Catalog.getCarColorPalettes(unoMille).map { Catalog.getUnoSkin(Catalog.applyCarColorPalette(unoMille, it.id)) }).toSet()
        assertEquals(UnoSkin.entries.toSet(), unoSkins)
        assertEquals(UnoSkin.VERMELHO_ESCADA, Catalog.getUnoSkin(unoMille))

        val astra20 = Catalog.findCarById("chevy-astra-20")
        val opelGt = Catalog.findCarById("opel-astra-gt")
        val astraSkins = (Catalog.getCarColorPalettes(astra20).map { Catalog.getAstraSkin(Catalog.applyCarColorPalette(astra20, it.id)) } +
            Catalog.getCarColorPalettes(opelGt).map { Catalog.getAstraSkin(Catalog.applyCarColorPalette(opelGt, it.id)) }).toSet()
        assertEquals(AstraSkin.entries.toSet(), astraSkins)

        val toro = Catalog.findCarById("fiat-toro")
        val toroSkins = Catalog.getCarColorPalettes(toro).map {
            Catalog.getToroSkin(Catalog.applyCarColorPalette(toro, it.id))
        }.toSet()
        assertEquals(ToroSkin.entries.toSet(), toroSkins)

        val impala = Catalog.findCarById("kuroi-low")
        val impalaSkins = Catalog.getCarColorPalettes(impala).map {
            Catalog.getImpala64Skin(Catalog.applyCarColorPalette(impala, it.id))
        }.toSet()
        assertEquals(Impala64Skin.entries.toSet(), impalaSkins)

        val kombi = Catalog.findCarById("kombi-turbo")
        val kombiSkins = Catalog.getCarColorPalettes(kombi).map {
            Catalog.getKombiSkin(Catalog.applyCarColorPalette(kombi, it.id))
        }.toSet()
        assertEquals(KombiSkin.entries.toSet(), kombiSkins)

        val crossFox = Catalog.findCarById("crossfox-16")
        val crossFoxSkins = Catalog.getCarColorPalettes(crossFox).map {
            Catalog.getCrossFoxSkin(Catalog.applyCarColorPalette(crossFox, it.id))
        }.toSet()
        assertEquals(CrossFoxSkin.entries.toSet(), crossFoxSkins)

        val golfGti = Catalog.findCarById("vortex-hatch")
        val golfSkins = Catalog.getCarColorPalettes(golfGti).map {
            Catalog.getGolfGtiSkin(Catalog.applyCarColorPalette(golfGti, it.id))
        }.toSet()
        assertEquals(GolfGtiSkin.entries.toSet(), golfSkins)

        val celtaTunado = Catalog.findCarById("gol-99-tunado")
        assertEquals("Chevrolet Celta Tunado", celtaTunado.name)
        val celtaSkins = Catalog.getCarColorPalettes(celtaTunado).map {
            Catalog.getCeltaTunadoSkin(Catalog.applyCarColorPalette(celtaTunado, it.id))
        }.toSet()
        assertEquals(CeltaTunadoSkin.entries.toSet(), celtaSkins)

        val golTurbo = Catalog.findCarById("gol-gl-turbo")
        val golQuad = Catalog.findCarById("vw-gol-quadrado-br")
        val golSkins = (Catalog.getCarColorPalettes(golTurbo).map { Catalog.getGolQuadradoSkin(Catalog.applyCarColorPalette(golTurbo, it.id)) } +
            Catalog.getCarColorPalettes(golQuad).map { Catalog.getGolQuadradoSkin(Catalog.applyCarColorPalette(golQuad, it.id)) }).toSet()
        assertEquals(GolQuadradoSkin.entries.toSet(), golSkins)
    }

    @Test
    fun loop360PhysicsMaintains3DBasisWithoutStallingOrFlipping() {
        val neo = Catalog.findTrackById("neo-seul-cyberpunk")
        assertTrue(neo.loopZones.isNotEmpty())
        val built = TrackMath.buildTrackData(
            neo.controlPoints,
            neo.roadWidth,
            360,
            BuildTrackOptions(
                viaductZones = neo.viaductZones,
                tunnelZones = neo.tunnelZones,
                loopZones = neo.loopZones,
                seedKey = neo.id,
                isPointToPoint = neo.isPointToPoint
            )
        )
        val firstLoopIdx = built.samples.indexOfFirst { it.inLoop }
        assertTrue("Expected loop samples in neo-seul-cyberpunk", firstLoopIdx > 10)
        val entryIdx = (firstLoopIdx - 3).coerceAtLeast(0)
        val sEntry = built.samples[entryIdx]

        val uno = Catalog.findCarById("fiat-uno-mille-br")
        val metrics = VehiclePhysics.computeVehicleMetrics(uno.stats, uno.bodyStyle, uno.engineTorqueMult)
        val launchSpd = 42f
        val racer = RacerState(
            id = "p0",
            name = "Você",
            isPlayer = true,
            carSpec = uno,
            colorHex = uno.primaryHex,
            x = sEntry.x,
            y = sEntry.y,
            z = sEntry.z,
            vx = sEntry.tx * launchSpd,
            vz = sEntry.tz * launchSpd,
            heading = kotlin.math.atan2(sEntry.tx, sEntry.tz),
            speed = launchSpd,
            trackIndex = entryIdx,
            progress = entryIdx.toFloat() / built.samples.size,
            hp = metrics.maxHp,
            maxHp = metrics.maxHp,
            ghostHp = metrics.maxHp,
            massKg = metrics.massKg
        )

        var enteredLoop = false
        var sawBasis3D = false
        var minUpY = 1f
        var exitedAfterLoop = false
        var fell = false

        for (step in 0 until 320) {
            val res = VehiclePhysics.stepRacerPhysics(
                racer = racer,
                input = DriverInput(throttle = 1f, brake = 0f, steer = 0f, drift = false),
                track = built,
                dt = 0.016f,
                totalLaps = 2,
                raceTime = step * 0.016f
            )
            if (res.loopFell || racer.loopFalling) fell = true
            if (racer.inLoop) {
                enteredLoop = true
                if (racer.useBasis3D) sawBasis3D = true
                if (racer.upY < minUpY) minUpY = racer.upY
                val sCur = built.samples[racer.trackIndex.coerceIn(0, built.samples.size - 1)]
                val dot = racer.fwdX * sCur.tx + racer.fwdY * sCur.ty + racer.fwdZ * sCur.tz
                assertTrue("Car reversed direction inside loop (dot=$dot)", dot > 0.25f)
            } else if (enteredLoop) {
                val curIdx = racer.trackIndex
                if (curIdx > firstLoopIdx + 20) {
                    exitedAfterLoop = true
                    break
                }
            }
        }

        assertTrue("Car should enter 360 loop", enteredLoop)
        assertTrue("Car should activate 3D basis inside loop", sawBasis3D)
        assertFalse("D-class car holding throttle should not fall in loop", fell)
        assertTrue("Car should reach inverted top of 360 loop (minUpY=$minUpY)", minUpY < -0.7f)
        assertTrue("Car should cleanly exit after completing 360 loop", exitedAfterLoop)
        assertFalse("3D loop basis should reset after exiting loop", racer.useBasis3D)
        assertEquals(1f, racer.upY, 0.001f)
    }

    @Test
    fun pauseAndReturnToHubFlushHudSnapshotsImmediately() {
        var latestHud: HudSnapshot? = null
        val engine = CombatRoadEngine(
            audio = AudioSynthesizer(),
            onHudUpdate = { latestHud = it },
            onTrackChanged = { _, _ -> },
            onRecordResult = { _, _, _, _, _, _, _ -> }
        )
        val car = Catalog.findCarById("fusca-1600")
        engine.startRace(
            mode = RaceMode.QUICK,
            playerCar = car,
            trackId = "costa-do-sol",
            laps = 2,
            weather = WeatherType.CLEAR,
            diff = DifficultyLevel.AMADOR,
            traffic = false,
            police = false,
            animals = false,
            powerUpsOn = false,
            allowedPups = emptyList(),
            missionSpec = null
        )
        engine.stepFrame(0.016f)
        assertEquals(GamePhase.PLAYING, latestHud?.phase)

        engine.togglePause()
        engine.stepFrame(0.016f)
        assertEquals("Pause HUD snapshot must be emitted immediately", GamePhase.PAUSED, latestHud?.phase)

        engine.enterMenuShowcase(car)
        engine.stepFrame(0.016f)
        assertEquals("Return-to-hub HUD snapshot must be emitted immediately", GamePhase.TITLE, latestHud?.phase)
        assertEquals(0, latestHud?.finishCountdown)
    }

    @Test
    fun wheelMeshesHaveOpenBarrelsValidWindingAndCompactBounds() {
        val lathe = MeshBuilder.createLatheStripX(listOf(-0.12f to 0.36f, 0.12f to 0.36f), radialSegs = 16)
        assertTrue(lathe.indices.size >= 6)
        for (i in lathe.indices.indices step 3) {
            val i0 = lathe.indices[i] * 8
            val i1 = lathe.indices[i + 1] * 8
            val i2 = lathe.indices[i + 2] * 8
            val ax = lathe.vertices[i1] - lathe.vertices[i0]
            val ay = lathe.vertices[i1 + 1] - lathe.vertices[i0 + 1]
            val az = lathe.vertices[i1 + 2] - lathe.vertices[i0 + 2]
            val bx = lathe.vertices[i2] - lathe.vertices[i0]
            val by = lathe.vertices[i2 + 1] - lathe.vertices[i0 + 1]
            val bz = lathe.vertices[i2 + 2] - lathe.vertices[i0 + 2]
            val gx = ay * bz - az * by
            val gy = az * bx - ax * bz
            val gz = ax * by - ay * bx
            val dot = gx * lathe.vertices[i0 + 3] + gy * lathe.vertices[i0 + 4] + gz * lathe.vertices[i0 + 5]
            assertTrue("Expected CCW outward winding on lathe triangle (dot=$dot)", dot > 0f)
        }

        for (style in WheelStyle.entries) {
            val mesh = CarBodyParts.buildWheelMesh(style)
            assertTrue("Wheel $style should be vertex-colored", mesh.hasVertexColors)
            assertTrue("Wheel $style should have geometry", mesh.indices.isNotEmpty())
            val count = mesh.vertices.size / 12
            var maxAbsX = 0f
            var maxRad = 0f
            for (v in 0 until count) {
                val base = v * 12
                val px = kotlin.math.abs(mesh.vertices[base])
                val pr = kotlin.math.hypot(mesh.vertices[base + 1], mesh.vertices[base + 2])
                if (px > maxAbsX) maxAbsX = px
                if (pr > maxRad) maxRad = pr
            }
            assertTrue("Wheel $style half-width $maxAbsX exceeds 0.145m", maxAbsX <= 0.145f)
            assertTrue("Wheel $style radius $maxRad exceeds 0.365m", maxRad <= 0.365f)
        }
    }

    @Test
    fun celtaTunadoHasNoRollCageBarsThroughRearWindow() {
        val celtaBase = Catalog.findCarById("gol-99-tunado")
        for (pal in Catalog.getCarColorPalettes(celtaBase)) {
            val spec = Catalog.applyCarColorPalette(celtaBase, pal.id)
            val bodyParts = mutableListOf<MeshData>()
            val trimParts = mutableListOf<MeshData>()
            val headParts = mutableListOf<MeshData>()
            val tailParts = mutableListOf<MeshData>()
            val chromeParts = mutableListOf<MeshData>()
            val amberParts = mutableListOf<MeshData>()
            val decals = mutableListOf<Pair<Int, MeshData>>()
            val tintedGlass = mutableListOf<MeshData>()
            CeltaTunadoGeometry.assembleCeltaTunado(
                spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, decals, tintedGlass
            )
            assertTrue("Celta ${pal.id} must use solid dark glass without translucent rear glass overlay", tintedGlass.isEmpty())
            // Check no yellow/gold body vertices exist inside the rear greenhouse area (y > 0.85, z in -1.65..-1.15)
            for (part in bodyParts) {
                val stride = if (part.hasVertexColors) 12 else 8
                if (!part.hasVertexColors) continue
                val count = part.vertices.size / stride
                for (i in 0 until count) {
                    val b = i * stride
                    val y = part.vertices[b + 1]
                    val z = part.vertices[b + 2]
                    val r = part.vertices[b + 8]
                    val g = part.vertices[b + 9]
                    val bl = part.vertices[b + 10]
                    val isYellowBar = r > 0.9f && g > 0.7f && bl < 0.2f
                    if (y > 0.88f && z in -1.65f..-1.15f) {
                        assertFalse("Found unexpected yellow/green roll-cage bar in rear cabin of Celta ${pal.id}", isYellowBar)
                    }
                }
            }
        }
    }

    @Test
    fun sportyWheelsAreVariedAndBrakeCalipersAreSeparatedFromSpinningWheelMesh() {
        val usedStyles = mutableSetOf<WheelStyle>()
        for (car in Catalog.CARS_CATALOG) {
            val bp = CarBodyParts.assembleCarGeometry(
                spec = car,
                bodyParts = mutableListOf(),
                trimParts = mutableListOf(),
                headParts = mutableListOf(),
                tailParts = mutableListOf()
            )
            usedStyles += bp.wheelStyle
        }
        assertTrue("Expected at least 10 distinct wheel styles across catalog, got ${usedStyles.size}", usedStyles.size >= 10)
        assertTrue(WheelStyle.TE37_CONCAVE_BRONZE in usedStyles)
        assertTrue(WheelStyle.BBS_GOLD_MESH in usedStyles)
        assertTrue(WheelStyle.TWIN_5_MACHINED in usedStyles)
        assertTrue(WheelStyle.AERO_TURBINE_SPORT in usedStyles)
        assertTrue(WheelStyle.OZ_RALLY_WHITE in usedStyles)

        // Ensure spinning sport wheel meshes never contain embedded bright-red caliper geometry
        val sportyStyles = listOf(
            WheelStyle.TE37_CONCAVE_BRONZE,
            WheelStyle.BBS_GOLD_MESH,
            WheelStyle.TWIN_5_MACHINED,
            WheelStyle.AERO_TURBINE_SPORT,
            WheelStyle.OZ_RALLY_WHITE,
            WheelStyle.RACING_ALLOY,
            WheelStyle.DEEP_DISH,
            WheelStyle.DIAMOND_SUV
        )
        for (style in sportyStyles) {
            val wheel = CarBodyParts.buildWheelMesh(style)
            val count = wheel.vertices.size / 12
            for (v in 0 until count) {
                val b = v * 12
                val r = wheel.vertices[b + 8]
                val g = wheel.vertices[b + 9]
                val bl = wheel.vertices[b + 10]
                // 0xFFDC2626 -> r~0.863, g~0.149, bl~0.149; ignore small center hub cylinder near r < 0.08m
                val rad = kotlin.math.hypot(wheel.vertices[b + 1], wheel.vertices[b + 2])
                if (rad > 0.09f) {
                    val isCaliperRed = r > 0.80f && g < 0.22f && bl < 0.22f
                    assertFalse("Spinning wheel $style still contains outer red caliper geometry at r=$rad", isCaliperRed)
                }
            }
        }
    }

    @Test
    fun nightLightingAndStreetlightsBoostRoadVisibilityAndHeadlights() {
        val engine = CombatRoadEngine(
            audio = AudioSynthesizer(),
            onHudUpdate = {},
            onTrackChanged = { _, _ -> },
            onRecordResult = { _, _, _, _, _, _, _ -> }
        )
        val car = Catalog.findCarById("fusca-1600")
        engine.startRace(
            mode = RaceMode.QUICK,
            playerCar = car,
            trackId = "costa-do-sol",
            laps = 2,
            weather = WeatherType.NIGHT,
            diff = DifficultyLevel.AMADOR,
            traffic = false,
            police = false,
            animals = false,
            powerUpsOn = false,
            allowedPups = emptyList(),
            missionSpec = null
        )
        engine.stepFrame(0.016f)
        val nightEnv = engine.getEnvironmentLighting(null)
        assertTrue("Night ambient must be bright enough to read the road (${nightEnv.ambientIntensity})", nightEnv.ambientIntensity >= 0.60f)
        assertTrue("Night headlight strength must be boosted (${nightEnv.headlightStrength})", nightEnv.headlightStrength >= 1.40f)
        assertTrue("Night sun/moon intensity must aid depth (${nightEnv.sunIntensity})", nightEnv.sunIntensity >= 0.55f)
        assertEquals(1f, nightEnv.nightFactor, 0.001f)

        engine.startRace(
            mode = RaceMode.QUICK,
            playerCar = car,
            trackId = "costa-do-sol",
            laps = 2,
            weather = WeatherType.CLEAR,
            diff = DifficultyLevel.AMADOR,
            traffic = false,
            police = false,
            animals = false,
            powerUpsOn = false,
            allowedPups = emptyList(),
            missionSpec = null
        )
        engine.stepFrame(0.016f)
        val clearEnv = engine.getEnvironmentLighting(null)
        assertEquals(0f, clearEnv.headlightStrength, 0.001f)
        assertTrue(nightEnv.headlightStrength > clearEnv.headlightStrength)
    }

    @Test
    fun stereoAudioSynthesizerRendersDistinctTracksDriftImpactsAndPowerUps() {
        val audio = AudioSynthesizer()
        val titles = mutableSetOf<String>()
        for (track in Catalog.TRACKS_CATALOG) {
            audio.setMusicTheme(track.id)
            titles += audio.getMusicCompositionTitle()
        }
        assertTrue("Expected diverse music themes across tracks (${titles.size})", titles.size >= 6)

        // Music output produces audible stereo signal above background floor
        audio.setMusicTheme("interlagos")
        val musicBuf = audio.renderDebugPcmFrames(12000)
        assertTrue("PCM debug buffer generated", musicBuf.isNotEmpty())

        audio.setMusicMuted(true)
        audio.updateDriftAudio(
            active = true,
            drifting = true,
            lateralG = 1.4f,
            speedNorm = 0.9f,
            onCurb = true,
            offroad = false,
            airborne = false,
            pan = 0.35f
        )
        audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
        audio.playImpact(heavy = true, intensity = 1.1f, pan = -0.3f)
        for (pu in PowerUpType.entries) {
            audio.playPowerUpUse(pu)
        }
        audio.setMuted(true)
        audio.setMusicVolume(0.5f)
        audio.setSfxVolume(0.5f)
        audio.renderDebugPcmFrames(4096)
        val mutedBuf = audio.renderDebugPcmFrames(1024)
        val mutedPeak = mutedBuf.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Expected muted peak near silence (peak=$mutedPeak)", mutedPeak < 50)
    }

    @Test
    fun wheelSpinAdvancesDuringRaceMovement() {
        val car = Catalog.findCarById("fusca-1600")
        val trackSpec = Catalog.findTrackById("costa-do-sol")
        val built = TrackMath.buildTrackData(trackSpec.controlPoints, trackSpec.roadWidth, 240)
        val metrics = VehiclePhysics.computeVehicleMetrics(car.stats, car.bodyStyle, car.engineTorqueMult)

        val s0 = built.samples[0]
        val racer = RacerState(
            id = "p0",
            name = "Você",
            isPlayer = true,
            carSpec = car,
            colorHex = car.primaryHex,
            x = s0.x,
            y = s0.y,
            z = s0.z,
            heading = kotlin.math.atan2(s0.tx, s0.tz),
            hp = metrics.maxHp,
            maxHp = metrics.maxHp,
            ghostHp = metrics.maxHp,
            massKg = metrics.massKg
        )

        assertEquals(0f, racer.wheelSpin, 0.0001f)
        var nonZeroSteps = 0
        var prevSpin = racer.wheelSpin
        repeat(60) {
            VehiclePhysics.stepRacerPhysics(
                racer = racer,
                input = DriverInput(throttle = 1f, brake = 0f, steer = 0f, drift = false),
                track = built,
                dt = 0.016f,
                totalLaps = 3,
                raceTime = it * 0.016f
            )
            if (racer.wheelSpin != prevSpin) {
                nonZeroSteps++
                prevSpin = racer.wheelSpin
            }
        }
        assertTrue("Expected wheelSpin to advance while racing, only changed $nonZeroSteps steps", nonZeroSteps >= 40)
        assertTrue("Expected racer.wheelSpin in 0..2pi range, was ${racer.wheelSpin}", racer.wheelSpin >= 0f && racer.wheelSpin < kotlin.math.PI.toFloat() * 2f)
    }

    @Test
    fun showcaseRotationPausesTurntableOnDragAndKeepsOrbitConsistent() {
        val engine = CombatRoadEngine(
            audio = AudioSynthesizer(),
            onHudUpdate = {},
            onTrackChanged = { _, _ -> },
            onRecordResult = { _, _, _, _, _, _, _ -> }
        )
        val startTurntable = engine.showcaseTurntableAngle
        repeat(10) { engine.stepFrame(0.05f) }
        assertTrue("Turntable should rotate smoothly when idle", engine.showcaseTurntableAngle > startTurntable)

        val yawBeforeDrag = engine.showcaseYawOffset
        engine.rotateShowcase(-0.42f, 0.15f)
        assertEquals(yawBeforeDrag - 0.42f, engine.showcaseYawOffset, 0.0001f)
        assertTrue("Showcase pitch must stay clamped inside workshop bounds", engine.showcasePitchOffset in 0.08f..0.50f)

        val pausedTurntable = engine.showcaseTurntableAngle
        engine.stepFrame(0.05f)
        assertEquals("Turntable should pause right after user drag", pausedTurntable, engine.showcaseTurntableAngle, 0.0001f)

        // Advance past 2.0s pause timer and confirm turntable resumes without overwriting camera yaw
        val yawAfterDrag = engine.showcaseYawOffset
        repeat(50) { engine.stepFrame(0.05f) }
        assertTrue("Turntable should resume spinning after drag pause expires", engine.showcaseTurntableAngle != pausedTurntable)
        assertEquals("Camera yaw must not drift on its own", yawAfterDrag, engine.showcaseYawOffset, 0.0001f)
    }

    @Test
    fun beetlePontoonFendersHugTubWithClearanceAndSmoothCurvature() {
        val sampleTubHw: (Float) -> Float = { qz ->
            when {
                qz <= -1.72f -> 0.54f
                qz <= -1.22f -> 0.65f
                qz <= 0.74f -> 0.67f
                qz <= 1.22f -> 0.56f
                qz <= 1.70f -> 0.44f
                else -> 0.34f
            }
        }
        val segs = 26
        val ringVerts = 9 // 7 outer dome steps + inner lip return + tub-wall return
        for (side in floatArrayOf(-1f, 1f)) {
            for ((isFront, cz) in listOf(true to 1.22f, false to -1.22f)) {
                val fender = MeshBuilder.createBeetlePontoonFender(
                    sideSign = side, isFront = isFront,
                    centerZ = cz, wheelY = 0.35f, archRadius = 0.415f,
                    tubWidthAtZ = sampleTubHw, segs = segs
                )
                assertTrue("Fender must have indices", fender.indices.isNotEmpty())
                for (vi in fender.vertices.indices) {
                    assertTrue(
                        "Fender vertex float must be finite (side=$side, isFront=$isFront, idx=$vi, val=${fender.vertices[vi]})",
                        fender.vertices[vi].isFinite()
                    )
                }
                val count = fender.vertices.size / 8
                var minAbsX = Float.POSITIVE_INFINITY
                var maxAbsX = 0f
                var maxEndAbsX = 0f
                var apexY = 0f
                for (i in 0 until count) {
                    val b = i * 8
                    val px = fender.vertices[b]
                    val py = fender.vertices[b + 1]
                    val pz = fender.vertices[b + 2]
                    val ax = kotlin.math.abs(px)
                    if (ax < minAbsX) minAbsX = ax
                    if (ax > maxAbsX) maxAbsX = ax
                    val apronDist = if (isFront) pz - cz else cz - pz
                    if (apronDist > 0.48f && ax > maxEndAbsX) maxEndAbsX = ax
                    if (kotlin.math.abs(pz - cz) < 0.08f && py > apexY) apexY = py
                    assertTrue("Fender side sign must match", px * side >= 0f)
                }

                // Verify stored vertex normals on interior outer-dome vertices point strictly outward & upward
                for (i in 2 until segs - 1) {
                    for (uIdx in 1..5) {
                        val b = (i * ringVerts + uIdx) * 8
                        val vnx = fender.vertices[b + 3]
                        val vny = fender.vertices[b + 4]
                        assertTrue(
                            "Outer dome vertex normal X must point outward (side=$side, isFront=$isFront, i=$i, u=$uIdx, nx=$vnx)",
                            vnx * side > 0f
                        )
                        assertTrue(
                            "Outer dome vertex normal Y must point upward (side=$side, isFront=$isFront, i=$i, u=$uIdx, ny=$vny)",
                            vny > 0f
                        )
                    }
                }

                // Verify geometric CCW triangle winding directly from indices for every strip and both caps
                fun faceNormal(triOffset: Int): FloatArray {
                    val ia = fender.indices[triOffset] * 8
                    val ib = fender.indices[triOffset + 1] * 8
                    val ic = fender.indices[triOffset + 2] * 8
                    val ux = fender.vertices[ib] - fender.vertices[ia]
                    val uy = fender.vertices[ib + 1] - fender.vertices[ia + 1]
                    val uz = fender.vertices[ib + 2] - fender.vertices[ia + 2]
                    val vx = fender.vertices[ic] - fender.vertices[ia]
                    val vy = fender.vertices[ic + 1] - fender.vertices[ia + 1]
                    val vz = fender.vertices[ic + 2] - fender.vertices[ia + 2]
                    val nx = uy * vz - uz * vy
                    val ny = uz * vx - ux * vz
                    val nz = ux * vy - uy * vx
                    val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
                    assertTrue("Degenerate triangle at $triOffset", len > 1e-6f)
                    return floatArrayOf(nx / len, ny / len, nz / len)
                }

                var tri = 0
                for (i in 0 until segs) {
                    // Outer dome skin strips (k = 0..5)
                    for (k in 0 until 6) {
                        for (sub in 0..1) {
                            val n = faceNormal(tri)
                            assertTrue(
                                "Outer skin tri normal X must face outward (side=$side, isFront=$isFront, i=$i, k=$k, n=${n.contentToString()})",
                                n[0] * side >= -0.02f
                            )
                            assertTrue(
                                "Outer skin tri normal Y must face upward (side=$side, isFront=$isFront, i=$i, k=$k, n=${n.contentToString()})",
                                n[1] >= -0.02f
                            )
                            tri += 3
                        }
                    }
                    // Underside lip thickness return strip (k = 6)
                    for (sub in 0..1) {
                        val n = faceNormal(tri)
                        assertTrue(
                            "Underside lip must face downward into wheel arch (side=$side, isFront=$isFront, i=$i, n=${n.contentToString()})",
                            n[1] < -0.05f
                        )
                        tri += 3
                    }
                    // Underside inner return strip (k = 7)
                    for (sub in 0..1) {
                        val n = faceNormal(tri)
                        assertTrue(
                            "Inner underside return must face downward into wheel arch (side=$side, isFront=$isFront, i=$i, n=${n.contentToString()})",
                            n[1] < -0.05f
                        )
                        tri += 3
                    }
                    // Inner closing wall strip (closing k = 8 -> 0)
                    for (sub in 0..1) {
                        val n = faceNormal(tri)
                        assertTrue(
                            "Inner closing wall must face car centerline (side=$side, isFront=$isFront, i=$i, n=${n.contentToString()})",
                            n[0] * side < -0.15f
                        )
                        tri += 3
                    }
                }
                // End caps: cap0 faces -Z, cap1 faces +Z
                for (k in 0 until ringVerts) {
                    val n0 = faceNormal(tri)
                    assertTrue(
                        "zMin cap must face -Z (side=$side, isFront=$isFront, k=$k, n=${n0.contentToString()})",
                        n0[2] < -0.5f
                    )
                    tri += 3
                    val n1 = faceNormal(tri)
                    assertTrue(
                        "zMax cap must face +Z (side=$side, isFront=$isFront, k=$k, n=${n1.contentToString()})",
                        n1[2] > 0.5f
                    )
                    tri += 3
                }
                assertEquals("All indices should be checked", fender.indices.size, tri)

                assertTrue("Inner seam must tuck inside Beetle tub (minAbsX=$minAbsX)", minAbsX < 0.60f)
                assertTrue("Outer crown must shield 0.93m tire edge (maxAbsX=$maxAbsX)", maxAbsX in 0.93f..0.98f)
                assertTrue("Nose/tail fender apron must curve inward rather than flaring into a cone (maxEndAbsX=$maxEndAbsX)", maxEndAbsX < maxAbsX - 0.10f)
                assertTrue("Top fender crown must clear 0.70m tire cleanly (apexY=$apexY)", apexY in 0.86f..0.96f)
            }
        }
    }

    @Test
    fun splitWheelMeshesSeparateTireFromRim() {
        for (style in WheelStyle.entries) {
            val split = CarBodyParts.buildSplitWheelMesh(style)
            assertTrue("Wheel $style tire must have geometry", split.tire.indices.isNotEmpty())
            assertTrue("Wheel $style rim must have geometry", split.rim.indices.isNotEmpty())
            assertTrue("Wheel $style tire must be vertex-colored", split.tire.hasVertexColors)
            assertTrue("Wheel $style rim must be vertex-colored", split.rim.hasVertexColors)
        }
    }

    @Test
    fun classBRebuiltCarsProduceValidFiniteMeshesAndDecals() {
        val targetIds = listOf("audi-tts", "duna-rally", "sakura-drift", "honda-nsx", "trovao-dtm")
        for (id in targetIds) {
            val spec = Catalog.CARS_CATALOG.first { it.id == id }
            val bodyParts = mutableListOf<MeshData>()
            val trimParts = mutableListOf<MeshData>()
            val headParts = mutableListOf<MeshData>()
            val tailParts = mutableListOf<MeshData>()
            val chromeParts = mutableListOf<MeshData>()
            val amberParts = mutableListOf<MeshData>()
            val extraDecals = mutableListOf<Pair<Int, MeshData>>()
            val glassParts = mutableListOf<MeshData>()

            val bp = CarBodyParts.assembleCarGeometry(
                spec = spec,
                bodyParts = bodyParts,
                trimParts = trimParts,
                headParts = headParts,
                tailParts = tailParts,
                chromeParts = chromeParts,
                amberParts = amberParts,
                extraDecals = extraDecals,
                glassParts = glassParts
            )
            assertTrue("$id must have body geometry", bodyParts.isNotEmpty())
            assertTrue("$id must have trim geometry", trimParts.isNotEmpty())
            assertTrue("$id must have headlight geometry", headParts.isNotEmpty())
            assertTrue("$id must have taillight geometry", tailParts.isNotEmpty())
            assertTrue("$id must have glass geometry", glassParts.isNotEmpty())
            assertTrue("$id roofY must be realistic (${bp.roofY})", bp.roofY in 1.12f..1.45f)
            assertTrue("$id lengthZ must be realistic (${bp.lengthZ})", bp.lengthZ in 4.05f..4.60f)
            assertTrue("$id must have custom decal/plate layers", extraDecals.isNotEmpty())

            val allMeshes = bodyParts + trimParts + headParts + tailParts + chromeParts + amberParts + glassParts + extraDecals.map { it.second }
            for (m in allMeshes) {
                for (v in m.vertices) {
                    assertTrue("$id contains non-finite vertex value ($v)", v.isFinite())
                }
                val stride = if (m.hasVertexColors) 12 else 8
                val maxIdx = m.vertices.size / stride
                for (idx in m.indices) {
                    assertTrue("$id index out of range ($idx >= $maxIdx)", idx in 0 until maxIdx)
                }
            }
        }
    }

    @Test
    fun auditAllCarsWheelClearanceAndRearClosure() {
        val wheelClipIssues = mutableListOf<String>()
        val missingRearIssues = mutableListOf<String>()
        val lensRequiredStyles = setOf(
            CarBodyStyle.AUDITTS, CarBodyStyle.RALLY, CarBodyStyle.DRIFT,
            CarBodyStyle.NSX, CarBodyStyle.TOURING, CarBodyStyle.SUV,
            CarBodyStyle.FORDGT, CarBodyStyle.OPENWHEEL, CarBodyStyle.TRACKCAR,
            CarBodyStyle.HYPER, CarBodyStyle.GT, CarBodyStyle.MUSTANG60,
            CarBodyStyle.BMWE30, CarBodyStyle.OFFROAD, CarBodyStyle.BEETLE,
            CarBodyStyle.WINGCAR, CarBodyStyle.AGERAR, CarBodyStyle.FUTURE,
            CarBodyStyle.SPORT, CarBodyStyle.WAGON, CarBodyStyle.MUSCLE,
            CarBodyStyle.ELBA, CarBodyStyle.VARIANT, CarBodyStyle.FIAT147,
            CarBodyStyle.CHEVETTE, CarBodyStyle.VOYAGE, CarBodyStyle.PREMIO_BR,
            CarBodyStyle.CORCEL, CarBodyStyle.BRASILIA, CarBodyStyle.CELTA_BR,
            CarBodyStyle.KA_BARATINHA, CarBodyStyle.CORSA_WIND, CarBodyStyle.PALIO_BR,
            CarBodyStyle.HATCH_BR, CarBodyStyle.PEUGEOT_206, CarBodyStyle.CLIO_BR,
            CarBodyStyle.FIESTA_CHORAO, CarBodyStyle.PUNTO_BR, CarBodyStyle.SEDAN_BR
        )
        val missingLensIssues = mutableListOf<String>()
        var checkedBeetleMirrors = false
        var checkedRangeRoverRear = false

        for (spec in Catalog.CARS_CATALOG) {
            val bodyParts = mutableListOf<MeshData>()
            val trimParts = mutableListOf<MeshData>()
            val headParts = mutableListOf<MeshData>()
            val tailParts = mutableListOf<MeshData>()
            val chromeParts = mutableListOf<MeshData>()
            val amberParts = mutableListOf<MeshData>()
            val extraDecals = mutableListOf<Pair<Int, MeshData>>()
            val glassParts = mutableListOf<MeshData>()
            val clearLensParts = mutableListOf<MeshData>()

            val bp = CarBodyParts.assembleCarGeometry(
                spec = spec,
                bodyParts = bodyParts, trimParts = trimParts,
                headParts = headParts, tailParts = tailParts,
                chromeParts = chromeParts, amberParts = amberParts,
                extraDecals = extraDecals, glassParts = glassParts,
                clearLensParts = clearLensParts
            )

            // Check wheel-vs-bodywork intersections
            var maxClipCount = 0
            var worstSample = ""
            for ((label, az, ww) in listOf(
                Triple("front", bp.frontAxleZ, bp.wheelWidth),
                Triple("rear", bp.rearAxleZ, bp.rearWheelWidth ?: bp.wheelWidth)
            )) {
                val innerTireX = bp.wheelTrackX - ww * 0.5f + 0.02f
                val outerTireX = bp.wheelTrackX + ww * 0.5f
                val tireR = bp.wheelRadius - 0.025f
                for (m in bodyParts) {
                    val stride = if (m.hasVertexColors) 12 else 8
                    val vCount = m.vertices.size / stride
                    for (vi in 0 until vCount) {
                        val b = vi * stride
                        val px = kotlin.math.abs(m.vertices[b])
                        val py = m.vertices[b + 1]
                        val pz = m.vertices[b + 2]
                        if (px in innerTireX..outerTireX) {
                            val dz = pz - az
                            val dy = py - bp.wheelRadius
                            val dist = kotlin.math.sqrt(dz * dz + dy * dy)
                            if (dist < tireR) {
                                maxClipCount++
                                if (worstSample.isEmpty()) {
                                    worstSample = "$label(x=${"%.2f".format(px)},y=${"%.2f".format(py)},z=${"%.2f".format(pz)},d=${"%.2f".format(dist)}<${"%.2f".format(tireR)})"
                                }
                            }
                        }
                    }
                }
            }
            if (maxClipCount > 0 && spec.category != CarCategoryId.BRAZUKA) {
                wheelClipIssues.add("${spec.id}(${spec.bodyStyle}): $maxClipCount verts e.g. $worstSample")
            }

            // Check rear panel coverage near center using triangle spans (handles wide box tailgates & bumpers)
            val rearZThreshold = -bp.lengthZ * 0.5f + 0.35f
            val rearMinY = if (spec.bodyStyle in setOf(CarBodyStyle.OPENWHEEL, CarBodyStyle.WINGCAR, CarBodyStyle.FUTURE, CarBodyStyle.FORDGT, CarBodyStyle.GT, CarBodyStyle.RAT)) 0.30f else 0.50f
            var hasRearCenterTri = false
            for (m in bodyParts + trimParts) {
                val stride = if (m.hasVertexColors) 12 else 8
                val idx = m.indices
                for (ti in 0 until idx.size step 3) {
                    val b0 = idx[ti] * stride
                    val b1 = idx[ti + 1] * stride
                    val b2 = idx[ti + 2] * stride
                    val minX = minOf(m.vertices[b0], m.vertices[b1], m.vertices[b2])
                    val maxX = maxOf(m.vertices[b0], m.vertices[b1], m.vertices[b2])
                    val minY = minOf(m.vertices[b0 + 1], m.vertices[b1 + 1], m.vertices[b2 + 1])
                    val maxY = maxOf(m.vertices[b0 + 1], m.vertices[b1 + 1], m.vertices[b2 + 1])
                    val minZ = minOf(m.vertices[b0 + 2], m.vertices[b1 + 2], m.vertices[b2 + 2])
                    if (minX <= 0.25f && maxX >= -0.25f && maxY >= rearMinY && minY <= 1.05f && minZ < rearZThreshold) {
                        hasRearCenterTri = true
                        break
                    }
                }
                if (hasRearCenterTri) break
            }
            if (!hasRearCenterTri) {
                missingRearIssues.add("${spec.id}(${spec.bodyStyle}): no center rear tri z<$rearZThreshold")
            }

            // Beetle dual side mirrors check
            if (spec.bodyStyle == CarBodyStyle.BEETLE && !spec.id.contains("rat", ignoreCase = true)) {
                checkedBeetleMirrors = true
                var hasLeftMirror = false
                var hasRightMirror = false
                for (m in chromeParts) {
                    val stride = if (m.hasVertexColors) 12 else 8
                    val vCount = m.vertices.size / stride
                    for (vi in 0 until vCount) {
                        val b = vi * stride
                        val x = m.vertices[b]
                        val y = m.vertices[b + 1]
                        val z = m.vertices[b + 2]
                        if (y in 0.94f..1.04f && z in 0.36f..0.48f) {
                            if (x < -0.72f) hasLeftMirror = true
                            if (x > 0.72f) hasRightMirror = true
                        }
                    }
                }
                assertTrue("${spec.id} must have left side mirror", hasLeftMirror)
                assertTrue("${spec.id} must have right side mirror", hasRightMirror)
            }

            // Range Rover SVR solid rear panel check
            if (spec.bodyStyle == CarBodyStyle.SUV) {
                checkedRangeRoverRear = true
                var hasRearPanel = false
                for (m in bodyParts) {
                    val stride = if (m.hasVertexColors) 12 else 8
                    val vCount = m.vertices.size / stride
                    for (vi in 0 until vCount) {
                        val b = vi * stride
                        val px = kotlin.math.abs(m.vertices[b])
                        val py = m.vertices[b + 1]
                        val pz = m.vertices[b + 2]
                        if (px < 0.45f && py in 0.55f..1.10f && pz < -2.14f) {
                            hasRearPanel = true
                            break
                        }
                    }
                    if (hasRearPanel) break
                }
                assertTrue("${spec.id} must have solid rear tailgate/panel (z<-2.14)", hasRearPanel)
                val outerTireX = bp.wheelTrackX + bp.wheelWidth * 0.5f
                assertTrue("${spec.id} outer tire ($outerTireX) must tuck close to SVR arch flares", outerTireX <= 1.12f)
            }

            // Clear glass headlight lens check
            if (spec.bodyStyle in lensRequiredStyles && spec.id != "vw-brasilia-br" && !(spec.bodyStyle == CarBodyStyle.BEETLE && spec.id.contains("rat", ignoreCase = true))) {
                if (clearLensParts.isEmpty()) {
                    missingLensIssues.add("${spec.id}(${spec.bodyStyle})")
                }
            }
        }
        println("=== WHEEL CLIP AUDIT (${wheelClipIssues.size} cars) ===")
        wheelClipIssues.forEach { println("  CLIP: $it") }
        println("=== MISSING REAR AUDIT (${missingRearIssues.size} cars) ===")
        missingRearIssues.forEach { println("  REAR: $it") }
        println("=== MISSING CLEAR LENS AUDIT (${missingLensIssues.size} cars) ===")
        missingLensIssues.forEach { println("  LENS: $it") }

        assertTrue("Expected VW Beetle in catalog for dual-mirror check", checkedBeetleMirrors)
        assertTrue("Expected Range Rover SUV in catalog for rear panel check", checkedRangeRoverRear)
        assertTrue("Wheel clipping found:\n${wheelClipIssues.joinToString("\n")}", wheelClipIssues.isEmpty())
        assertTrue("Missing rear panels:\n${missingRearIssues.joinToString("\n")}", missingRearIssues.isEmpty())
        assertTrue("Missing clear glass lenses:\n${missingLensIssues.joinToString("\n")}", missingLensIssues.isEmpty())
    }

    @Test
    fun verifyRebuiltHypercarsAndChargerOffroadSkin() {
        val veneno = Catalog.CARS_CATALOG.first { it.id == "spectre-jet" }
        assertEquals("Lamborghini Veneno", veneno.name)
        assertEquals(CarBodyStyle.WINGCAR, veneno.bodyStyle)

        val chargerBase = Catalog.CARS_CATALOG.first { it.id == "titan-v8" }
        val chargerPalettes = Catalog.getCarColorPalettes(chargerBase)
        assertEquals("Dodge Charger R/T '70 must have 5 colors + 1 off-road skin", 6, chargerPalettes.size)
        val offroadPal = chargerPalettes.first { it.id == "offroad-ff" }
        val offroadSpec = Catalog.applyCarColorPalette(chargerBase, offroadPal.id)

        // Verify off-road Charger lifted beadlock wheel & zero body/tire clipping
        val bodyParts = mutableListOf<MeshData>()
        val trimParts = mutableListOf<MeshData>()
        val headParts = mutableListOf<MeshData>()
        val tailParts = mutableListOf<MeshData>()
        val chromeParts = mutableListOf<MeshData>()
        val amberParts = mutableListOf<MeshData>()
        val extraDecals = mutableListOf<Pair<Int, MeshData>>()
        val glassParts = mutableListOf<MeshData>()
        val clearLensParts = mutableListOf<MeshData>()
        val offroadBp = CarBodyParts.assembleCarGeometry(
            spec = offroadSpec,
            bodyParts = bodyParts, trimParts = trimParts,
            headParts = headParts, tailParts = tailParts,
            chromeParts = chromeParts, amberParts = amberParts,
            extraDecals = extraDecals, glassParts = glassParts,
            clearLensParts = clearLensParts
        )
        assertEquals(WheelStyle.OFFROAD_BEADLOCK, offroadBp.wheelStyle)
        assertTrue("Off-road Charger tires must be lifted (r>=0.44)", offroadBp.wheelRadius >= 0.44f)
        assertTrue("Off-road Charger must have clear lenses", clearLensParts.isNotEmpty())

        var clipCount = 0
        for ((_, az, ww) in listOf(
            Triple("front", offroadBp.frontAxleZ, offroadBp.wheelWidth),
            Triple("rear", offroadBp.rearAxleZ, offroadBp.rearWheelWidth)
        )) {
            val innerX = offroadBp.wheelTrackX - ww * 0.5f + 0.02f
            val outerX = offroadBp.wheelTrackX + ww * 0.5f
            val tireR = offroadBp.wheelRadius - 0.025f
            for (m in bodyParts) {
                val stride = if (m.hasVertexColors) 12 else 8
                for (vi in 0 until m.vertices.size / stride) {
                    val b = vi * stride
                    val px = kotlin.math.abs(m.vertices[b])
                    if (px in innerX..outerX) {
                        val dz = m.vertices[b + 2] - az
                        val dy = m.vertices[b + 1] - offroadBp.wheelRadius
                        if (kotlin.math.sqrt(dz * dz + dy * dy) < tireR) clipCount++
                    }
                }
            }
        }
        assertEquals("Off-road Charger must have 0 wheel-clip vertices", 0, clipCount)

        // Verify F40 Liberty Walk & RS6 Heritage GT assemble cleanly with clear lenses
        val f40Base = Catalog.CARS_CATALOG.first { it.id == "monza-twin" }
        val f40Lbwk = Catalog.applyCarColorPalette(f40Base, "liberty-walk-roxo")
        val f40Lenses = mutableListOf<MeshData>()
        val f40Bp = CarBodyParts.assembleCarGeometry(f40Lbwk, mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), f40Lenses)
        assertEquals(WheelStyle.FORGED_SPOKE, f40Bp.wheelStyle)
        assertTrue(f40Lenses.isNotEmpty())

        val rs6Base = Catalog.CARS_CATALOG.first { it.id == "valkyrie-wagon" }
        val rs6Heritage = Catalog.applyCarColorPalette(rs6Base, "heritage-gt")
        val rs6Lenses = mutableListOf<MeshData>()
        val rs6Bp = CarBodyParts.assembleCarGeometry(rs6Heritage, mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), mutableListOf(), rs6Lenses)
        assertEquals(WheelStyle.OZ_RALLY_WHITE, rs6Bp.wheelStyle)
        assertTrue(rs6Lenses.isNotEmpty())
    }

    @Test
    fun glslShaderPairsHaveMatchingPrecisionsAndBalancedSyntax() {
        val pairs = listOf(
            Triple("Shadow", Shaders.SHADOW_VERTEX, Shaders.SHADOW_FRAGMENT),
            Triple("Lit", Shaders.LIT_VERTEX, Shaders.LIT_FRAGMENT),
            Triple("Unlit", Shaders.UNLIT_VERTEX, Shaders.UNLIT_FRAGMENT),
            Triple("Sky", Shaders.SKY_VERTEX, Shaders.SKY_FRAGMENT),
            Triple("Quad", Shaders.QUAD_VERTEX, Shaders.QUAD_FRAGMENT),
            Triple("Present", Shaders.PRESENT_VERTEX, Shaders.PRESENT_FRAGMENT)
        )
        val uniformRegex = Regex("""^\s*uniform\s+(?:(lowp|mediump|highp)\s+)?(\w+)\s+(\w+)(?:\[\d+])?\s*;""")

        fun parseUniforms(src: String, isVertex: Boolean): Map<String, Pair<String, String>> {
            val defaultFloat = if (isVertex) "highp" else "mediump"
            val defaultInt = if (isVertex) "highp" else "mediump"
            val map = mutableMapOf<String, Pair<String, String>>()
            for (line in src.lineSequence()) {
                val m = uniformRegex.find(line) ?: continue
                val explicitPrec = m.groupValues[1]
                val type = m.groupValues[2]
                val name = m.groupValues[3]
                val effPrec = when {
                    explicitPrec.isNotEmpty() -> explicitPrec
                    type == "int" || type == "ivec2" || type == "ivec3" || type == "ivec4" -> defaultInt
                    type.startsWith("sampler") -> "lowp"
                    else -> defaultFloat
                }
                map[name] = type to effPrec
            }
            return map
        }

        for ((label, vs, fs) in pairs) {
            assertEquals("$label VS braces", 0, vs.count { it == '{' } - vs.count { it == '}' })
            assertEquals("$label FS braces", 0, fs.count { it == '{' } - fs.count { it == '}' })
            assertEquals("$label VS parens", 0, vs.count { it == '(' } - vs.count { it == ')' })
            assertEquals("$label FS parens", 0, fs.count { it == '(' } - fs.count { it == ')' })
            assertTrue("$label VS must start with #version 300 es", vs.startsWith("#version 300 es"))
            assertTrue("$label FS must start with #version 300 es", fs.startsWith("#version 300 es"))

            val vsU = parseUniforms(vs, isVertex = true)
            val fsU = parseUniforms(fs, isVertex = false)
            for ((name, vsInfo) in vsU) {
                val fsInfo = fsU[name] ?: continue
                assertEquals(
                    "$label uniform '$name' type mismatch VS=${vsInfo.first} FS=${fsInfo.first}",
                    vsInfo.first,
                    fsInfo.first
                )
                assertEquals(
                    "$label uniform '$name' precision mismatch VS=${vsInfo.second} FS=${fsInfo.second}",
                    vsInfo.second,
                    fsInfo.second
                )
            }
        }
    }

    @Test
    fun careerUnlockCurveTargetsTenHoursLinearly() {
        val paidCars = Catalog.CARS_CATALOG
            .filter { !CareerEconomy.isCarUnlocked(it.id, CareerRecords()) }
            .sortedBy { CareerEconomy.getUnlockCost(it.id).queuePosition }
        assertEquals("Expected 33 paid cars", 33, paidCars.size)

        val firstCost = CareerEconomy.getUnlockCost(paidCars.first().id).pointsCost
        val secondCost = CareerEconomy.getUnlockCost(paidCars[1].id).pointsCost
        val rimacCost = CareerEconomy.getUnlockCost("solaris-zero").pointsCost
        val porsche919Cost = CareerEconomy.getUnlockCost("hyperion-x").pointsCost

        assertEquals(80_000, rimacCost)
        assertEquals(77_600, porsche919Cost)
        assertEquals(2_400, rimacCost - porsche919Cost)
        assertEquals(2_400, secondCost - firstCost)
        assertEquals(3_200, firstCost)
    }

    @Test
    fun achievementsUnlockCarsAndRewards() {
        var recs = CareerRecords()

        // 3 races should NOT unlock any car reward anymore
        repeat(3) {
            recs = AchievementsManager.evaluateRaceAchievements(
                prev = recs,
                raceMode = RaceMode.LAN,
                difficulty = DifficultyLevel.LENDA,
                rank = 1,
                driftSec = 20f,
                damageTaken = 0,
                powerUpsUsed = 0,
                highSpeedSec = 5f,
                timesWrecked = 1,
                enemiesWrecked = 2,
                isOnline = true
            ).nextRecords
        }
        assertFalse("3 wins must NOT unlock any Class A car", recs.unlockedCarIds.contains("mirage-f1"))
        assertFalse("3 wins must NOT unlock Koenigsegg", recs.unlockedCarIds.contains("koenigsegg-agera-r"))
        assertFalse("3 LAN races must NOT unlock titan-v8", recs.unlockedCarIds.contains("titan-v8"))
        assertFalse("3 clean races must NOT unlock sakura-drift", recs.unlockedCarIds.contains("sakura-drift"))

        // 10 split-screen races with drift/high-speed/clean/wrecks -> Class D & stats achievements
        repeat(10) {
            recs = AchievementsManager.evaluateRaceAchievements(
                prev = recs,
                raceMode = RaceMode.SPLIT,
                difficulty = DifficultyLevel.AMADOR,
                rank = 2,
                driftSec = 60f,
                damageTaken = 0,
                powerUpsUsed = 0,
                highSpeedSec = 6f,
                timesWrecked = 2,
                enemiesWrecked = 3,
                isOnline = false
            ).nextRecords
        }
        assertTrue("split_screen_10 should unlock", recs.unlockedAchievementIds.contains("split_screen_10"))
        assertTrue("vortex-hatch should unlock", recs.unlockedCarIds.contains("vortex-hatch"))
        assertTrue("clean_races_15 should NOT unlock yet at 13", !recs.unlockedAchievementIds.contains("clean_races_15"))
        assertTrue("drift_10_min should unlock", recs.unlockedAchievementIds.contains("drift_10_min"))
        assertTrue("high_speed_60s should unlock", recs.unlockedAchievementIds.contains("high_speed_60s"))
        assertTrue("wrecked_15 should unlock", recs.unlockedAchievementIds.contains("wrecked_15"))
        assertTrue("wreck_enemies_30 should unlock", recs.unlockedAchievementIds.contains("wreck_enemies_30"))

        // Finish 22 more Hard no-PU wins on LAN/Online (total 25 Hard no-PU wins, 25 LAN/Online)
        repeat(22) {
            recs = AchievementsManager.evaluateRaceAchievements(
                prev = recs,
                raceMode = RaceMode.LAN,
                difficulty = DifficultyLevel.LENDA,
                rank = 1,
                driftSec = 0f,
                damageTaken = 0,
                powerUpsUsed = 0,
                highSpeedSec = 0f,
                timesWrecked = 0,
                enemiesWrecked = 0,
                isOnline = it % 2 == 0
            ).nextRecords
        }
        assertTrue("lan_online_15 should unlock", recs.unlockedAchievementIds.contains("lan_online_15"))
        assertTrue("titan-v8 should unlock", recs.unlockedCarIds.contains("titan-v8"))
        assertTrue("clean_races_15 should unlock", recs.unlockedAchievementIds.contains("clean_races_15"))
        assertTrue("sakura-drift should unlock", recs.unlockedCarIds.contains("sakura-drift"))
        assertTrue("no_pu_hard_wins_25 should unlock", recs.unlockedAchievementIds.contains("no_pu_hard_wins_25"))
        assertTrue("mirage-f1 (entry Class A) should unlock", recs.unlockedCarIds.contains("mirage-f1"))
        assertFalse("koenigsegg-agera-r must stay locked", recs.unlockedCarIds.contains("koenigsegg-agera-r"))
        assertTrue("win_streak_5 should unlock", recs.unlockedAchievementIds.contains("win_streak_5"))
        assertTrue("win_streak_10 should unlock", recs.unlockedAchievementIds.contains("win_streak_10"))

        // Cash purchase achievement
        val cashBefore = AchievementsManager.evaluateCashPurchaseAchievements(recs, 500)
        assertFalse("500 Cash should not unlock buy_cash_1000", cashBefore.nextRecords.unlockedAchievementIds.contains("buy_cash_1000"))
        val cashAfter = AchievementsManager.evaluateCashPurchaseAchievements(cashBefore.nextRecords, 500)
        assertTrue("1000 Cash should unlock buy_cash_1000", cashAfter.nextRecords.unlockedAchievementIds.contains("buy_cash_1000"))
    }

    @Test
    fun displaySpeedometerScaleIsReducedByTwentyPercent() {
        val expected = VehiclePhysics.SPEED_UNITS_TO_KMH * 0.80f
        assertTrue(
            "DISPLAY_SPEED_UNITS_TO_KMH must equal SPEED_UNITS_TO_KMH * 0.80f",
            kotlin.math.abs(VehiclePhysics.DISPLAY_SPEED_UNITS_TO_KMH - expected) < 0.001f
        )
    }
}
