package com.example.combatroad.gl

import com.example.combatroad.model.TrackSample
import com.example.combatroad.model.TrackSpec
import kotlin.math.*
import kotlin.random.Random

/**
 * Rich layered highland & alpine world builders following the Ipanema / RioWorldBuilder standard for:
 *  - Red Bull Ring Alpino (`TrackTheme.ALPINE`)
 *  - Serra do Rio do Rastro (`TrackTheme.SERRA_RASTRO`)
 */
object MountainAndSnowWorldBuilder {

    // =========================================================================
    // 1. RED BULL RING ALPINO (TrackTheme.ALPINE)
    // =========================================================================
    fun appendAlpineChunk(
        spec: TrackSpec,
        samples: List<TrackSample>,
        startIdx: Int,
        endIdx: Int,
        halfW: Float,
        rng: Random,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        buildings: MutableList<MeshData>
    ) {
        val n = samples.size
        val denom = max(1, n - 1).toFloat()
        val curbOuter = halfW + 1.45f
        val snowWhite = 0xFFF1F5F9.toInt()
        val snowShade = 0xFFCBD5E1.toInt()
        val timber = 0xFF78350F.toInt()
        val rbRed = 0xFFDC2626.toInt()
        val rbBlue = 0xFF1D4ED8.toInt()
        val rbGold = 0xFFFACC15.toInt()
        val pineDark = 0xFF133A32.toInt()
        val pineLight = 0xFF1F5447.toInt()
        val iceGlow = 0xFF7DD3FC.toInt()

        // Continuous sculpted snowbanks flanking both sides of the Alpine circuit
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 10f, -0.02f, 0.85f, snowWhite, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 10f, curbOuter + 28f, 0.85f, 3.6f, snowShade, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 10f), -0.02f, 0.85f, snowWhite, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 10f), -(curbOuter + 28f), 0.85f, 3.6f, snowShade, structs)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            val yaw = atan2(s.tx, s.tz)

            // Frost-blue trackside racing floodlights
            if (i % 9 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 2.8f), s.y + 0.1f, s.z + s.rz * side * (curbOuter + 2.8f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 8.8f, poleColor = 0xFF334155.toInt(), bulbColor = iceGlow
                    )
                }
            }

            // Frosted multi-tier alpine spruces flanking both snowbanks
            for (side in floatArrayOf(-1f, 1f)) {
                if (i % 5 == 0) {
                    val dist = halfW + 15f + rng.nextFloat() * 19f
                    val tx = s.x + s.rx * side * dist
                    val tz = s.z + s.rz * side * dist
                    if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 10.5f)) {
                        WorldBuilderHelpers.addPineTree(
                            structs, tx, s.y + 0.7f, tz,
                            scale = 1.05f + rng.nextFloat() * 0.55f,
                            foliageDark = pineDark, foliageLight = pineLight, snowCap = true
                        )
                    }
                }
                // Towering snow-capped Styrian Alpine crags
                if (i % 16 == 0) {
                    val r = 16f + rng.nextFloat() * 10f
                    val dist = halfW + 46f + rng.nextFloat() * 20f
                    val pkX = s.x + s.rx * side * dist
                    val pkZ = s.z + s.rz * side * dist
                    if (TrackLandmarks.isPointClearOfRoad(pkX, pkZ, samples, halfW + r + 12f)) {
                        val peakH = 34f + rng.nextFloat() * 28f
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(r, peakH, 6), tx = pkX, ty = s.y + peakH * 0.45f - 2f, tz = pkZ, ry = yaw), 0xFF475569.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(r * 0.48f, peakH * 0.44f, 6), tx = pkX, ty = s.y + peakH * 0.78f - 2f, tz = pkZ, ry = yaw), snowWhite))
                    }
                }
            }

            // Traditional Austrian timber chalets with warm glowing windows & snow roofs
            if (i % 20 == 0) {
                val side = if ((i / 20) % 2 == 0) 1f else -1f
                val cx = s.x + s.rx * side * (halfW + 28f)
                val cz = s.z + s.rz * side * (halfW + 28f)
                if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 17f)) {
                    WorldBuilderHelpers.addLayeredBuilding(
                        structs, emissives, cx, s.y + 0.9f, cz, yaw,
                        width = 10f, depth = 12f, height = 8.5f,
                        wallColor = timber, trimColor = 0xFF92400E.toInt(),
                        roofColor = snowWhite, windowColor = 0xFFFDE047.toInt(),
                        floors = 2, pitchedRoof = true, balconies = true, glowWindows = true
                    )
                }
            }

            // Ski-lift pylon & dangling gondola near mid-climb (prog in 0.45..0.68)
            if (prog in 0.45f..0.68f && i % 22 == 0) {
                val gx = s.x + s.rx * (halfW + 22f)
                val gz = s.z + s.rz * (halfW + 22f)
                if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 12f)) {
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.42f, 0.65f, 22f, 6), tx = gx, ty = s.y + 11f, tz = gz), 0xFF334155.toInt()))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(9f, 0.8f, 0.9f), tx = gx, ty = s.y + 21.6f, tz = gz, ry = yaw), 0xFF334155.toInt()))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.6f, 2.4f, 3.2f), tx = gx + s.rx * 3.8f, ty = s.y + 18.2f, tz = gz + s.rz * 3.8f, ry = yaw), rbRed))
                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.75f, 0.85f, 3.3f), tx = gx + s.rx * 3.8f, ty = s.y + 18.5f, tz = gz + s.rz * 3.8f, ry = yaw), 0xFFFDE68A.toInt()))
                }
            }

            // Red Bull grandstands on start/finish straight
            if ((prog < 0.16f || prog > 0.85f) && i % 15 == 0) {
                val gx = s.x - s.rx * (halfW + 25f)
                val gz = s.z - s.rz * (halfW + 25f)
                if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 17f)) {
                    WorldBuilderHelpers.addGrandstand(
                        structs, emissives, gx, s.y + 0.3f, gz, yaw,
                        length = 26f, depth = 11f, tiers = 5,
                        seatPrimary = rbBlue, seatSecondary = rbRed,
                        roofColor = snowWhite, frameColor = 0xFF1E293B.toInt(), faceSign = -1f
                    )
                }
            }
        }

        // Hero Landmarks: Red Bull Pit Complex (start) + Iconic Giant Angled Steel Arch (prog ~ 0.34)
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (startIdx == 0) {
            val px = sHero.x + sHero.rx * (halfW + 26f)
            val pz = sHero.z + sHero.rz * (halfW + 26f)
            if (TrackLandmarks.isPointClearOfRoad(px, pz, samples, halfW + 18f)) {
                WorldBuilderHelpers.addPitBuilding(
                    structs, buildings, emissives, px, sHero.y, pz, heroYaw,
                    length = 56f, wallColor = rbBlue, accentColor = rbRed
                )
            }
        }
        if (abs(progMid - 0.34f) < 0.06f) {
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(halfW + 10.5f, 1.65f, 8, 28), tx = sHero.x, ty = sHero.y - 2f, tz = sHero.z, ry = heroYaw, rz = 0.22f), rbRed))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(halfW * 2f + 16f, 1.0f, 1.9f), tx = sHero.x, ty = sHero.y + 11.8f, tz = sHero.z, ry = heroYaw), rbGold))
        }
    }

    fun buildAlpineHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(9910)
        // Dramatic 360° jagged snow-capped Austrian Alps panorama
        for (i in 0 until 32) {
            val az = i * (360f / 32f)
            val dist = 104f + (i % 3) * 4f
            val h = 18f + rng.nextFloat() * 24f
            val r = 13f + rng.nextFloat() * 7f
            val x = WorldBuilderHelpers.polarX(az, dist)
            val z = WorldBuilderHelpers.polarZ(az, dist)
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r, h, 6),
                        tx = x, ty = hY + h * 0.44f, tz = z, ry = az * 0.1f
                    ),
                    if (i % 2 == 0) 0xFF475569.toInt() else 0xFF64748B.toInt()
                )
            )
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r * 0.52f, h * 0.48f, 6),
                        tx = x, ty = hY + h * 0.72f, tz = z, ry = az * 0.1f
                    ),
                    0xFFF8FAFC.toInt()
                )
            )
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    // =========================================================================
    // 2. SERRA DO RIO DO RASTRO (TrackTheme.SERRA_RASTRO)
    // =========================================================================
    fun appendSerraRastroChunk(
        spec: TrackSpec,
        samples: List<TrackSample>,
        startIdx: Int,
        endIdx: Int,
        halfW: Float,
        rng: Random,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        buildings: MutableList<MeshData>
    ) {
        val n = samples.size
        val denom = max(1, n - 1).toFloat()
        val curbOuter = halfW + 1.45f
        val basalt = 0xFF334155.toInt()
        val basaltDark = 0xFF1E293B.toInt()
        val concrete = 0xFF94A3B8.toInt()
        val greenSlope = 0xFF365314.toInt()
        val warmLamp = 0xFFFDE047.toInt()

        // Continuous Serra stone parapet curbs & grassy escarpment ledges (skip viaduct drops)
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[min(n - 1, i + 1)]
            if (WorldBuilderHelpers.isInZones(i / denom, spec.viaductZones)) continue
            // LEFT (+rx): Rising carved basalt cliff wall shoulder
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 9f, -0.02f, 2.8f, basalt, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 9f, curbOuter + 24f, 2.8f, 11.5f, greenSlope, structs)
            // RIGHT (-rx): Stone guardrail terrace dropping into scenic valley
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 6.5f), -0.02f, -0.25f, concrete, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 6.5f), -(curbOuter + 20f), -0.25f, -7.8f, greenSlope, structs)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            val yaw = atan2(s.tx, s.tz)

            // Monumental tall concrete/stone viaduct piers over deep valley chasms
            if (WorldBuilderHelpers.isInZones(prog, spec.viaductZones)) {
                if (i % 8 == 0) {
                    val floorY = (s.y - 34f).coerceAtLeast(0f)
                    WorldBuilderHelpers.addViaductPier(
                        structs, s, halfW, floorY,
                        stoneColor = concrete, trimColor = basalt
                    )
                }
                if (i % 6 == 0) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        WorldBuilderHelpers.addStreetLamp(
                            structs, emissives,
                            s.x + s.rx * side * (halfW + 1.8f), s.y, s.z + s.rz * side * (halfW + 1.8f),
                            inwardX = -s.rx * side, inwardZ = -s.rz * side,
                            height = 7.4f, poleColor = basaltDark, bulbColor = warmLamp
                        )
                    }
                }
                continue
            }

            // Iconic Serra do Rio do Rastro illuminated yellow ridge poles winding up the cliff
            if (i % 6 == 0) {
                val side = -1f // valley-side edge lights guiding hairpins
                WorldBuilderHelpers.addStreetLamp(
                    structs, emissives,
                    s.x + s.rx * side * (curbOuter + 2.2f), s.y, s.z + s.rz * side * (curbOuter + 2.2f),
                    inwardX = -s.rx * side, inwardZ = -s.rz * side,
                    height = 7.6f, poleColor = basaltDark, bulbColor = warmLamp
                )
            }

            // Iconic Brazilian Araucária candelabra pine groves + basalt rock faces
            if (i % 5 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val dist = halfW + 16f + rng.nextFloat() * 18f
                    val tx = s.x + s.rx * side * dist
                    val tz = s.z + s.rz * side * dist
                    if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 11f)) {
                        if ((i + (if (side > 0) 1 else 0)) % 2 == 0) {
                            WorldBuilderHelpers.addAraucariaTree(structs, tx, s.y + (if (side > 0f) 2.8f else -2.2f), tz, height = 8.5f + rng.nextFloat() * 4.5f)
                        } else {
                            WorldBuilderHelpers.addPineTree(structs, tx, s.y + (if (side > 0f) 2.5f else -2.0f), tz, 1.05f, 0xFF1A4D2E.toInt(), 0xFF23663B.toInt())
                        }
                    }
                }
            }

            // Dramatic stratified basalt cliff monoliths on the mountain side (+rx)
            if (i % 12 == 0) {
                val cx = s.x + s.rx * (halfW + 30f)
                val cz = s.z + s.rz * (halfW + 30f)
                if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 20f)) {
                    val cH = 26f + rng.nextFloat() * 24f
                    WorldBuilderHelpers.addStratifiedMesa(
                        structs, cx, s.y + 0.5f, cz, radius = 14f, height = cH,
                        lowColor = basaltDark, midColor = basalt, capColor = 0xFF4B6B28.toInt(), yaw = yaw
                    )
                }
            }

            // Rustic highland chalets & Bom Jardim wind turbines along upper ridge (prog > 0.65)
            if (i % 24 == 0 && prog > 0.62f) {
                val wx = s.x + s.rx * (halfW + 26f)
                val wz = s.z + s.rz * (halfW + 26f)
                if (TrackLandmarks.isPointClearOfRoad(wx, wz, samples, halfW + 15f)) {
                    // Clean white Serra wind turbine
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.45f, 0.95f, 30f, 7), tx = wx, ty = s.y + 16f, tz = wz), 0xFFF8FAFC.toInt()))
                    for (bi in 0 until 3) {
                        val bAng = bi * (PI.toFloat() * 2f / 3f) + i * 0.2f
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.9f, 11f, 0.35f), tx = wx + cos(bAng) * 5.0f, ty = s.y + 31f + sin(bAng) * 5.0f, tz = wz + 1.0f, rz = bAng - PI.toFloat() * 0.5f), 0xFFF8FAFC.toInt()))
                    }
                }
            }
        }

        // Hero Landmarks: Cantilevered Mirante da Serra Lookout Pavilions (prog ~ 0.28 and ~ 0.88)
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (abs(progMid - 0.28f) < 0.06f || abs(progMid - 0.88f) < 0.06f) {
            val mx = sHero.x - sHero.rx * (halfW + 18f)
            val mz = sHero.z - sHero.rz * (halfW + 18f)
            if (TrackLandmarks.isPointClearOfRoad(mx, mz, samples, halfW + 12f)) {
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(18f, 2.2f, 26f), tx = mx, ty = sHero.y - 0.6f, tz = mz, ry = heroYaw), concrete))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(11f, 6.2f, 14f), tx = mx + sHero.rx * 3f, ty = sHero.y + 3.4f, tz = mz + sHero.rz * 3f, ry = heroYaw), 0xFF78350F.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(13f, 3.0f, 16f, 0.35f, 0.85f), tx = mx + sHero.rx * 3f, ty = sHero.y + 8.0f, tz = mz + sHero.rz * 3f, ry = heroYaw), 0xFF1E293B.toInt()))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.8f, 2.0f, 10f), tx = mx - sHero.rx * 2.6f, ty = sHero.y + 3.8f, tz = mz - sHero.rz * 2.6f, ry = heroYaw), warmLamp))
            }
        }
    }

    fun buildSerraRastroHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.4f
        val rng = Random(4920)
        // Dramatic layered Serra Geral canyon escarpment walls & misty distant blue ridges
        for (i in 0 until 28) {
            val az = i * (360f / 28f)
            val dist = 104f + (i % 3) * 5f
            val h = 15f + rng.nextFloat() * 20f
            val r = 16f + rng.nextFloat() * 7f
            WorldBuilderHelpers.addStratifiedMesa(
                parts,
                WorldBuilderHelpers.polarX(az, dist),
                hY,
                WorldBuilderHelpers.polarZ(az, dist),
                r, h,
                lowColor = 0xFF334155.toInt(),
                midColor = 0xFF365314.toInt(),
                capColor = if (i % 2 == 0) 0xFF475569.toInt() else 0xFF4D7C0F.toInt(),
                yaw = az * (PI.toFloat() / 180f)
            )
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }
}
