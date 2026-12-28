package com.example.combatroad.gl

import com.example.combatroad.model.TrackSample
import com.example.combatroad.model.TrackSpec
import kotlin.math.*
import kotlin.random.Random

/**
 * Rich layered motorsport circuit world builders following the Ipanema / RioWorldBuilder standard for:
 *  - Autódromo de Interlagos (`TrackTheme.INTERLAGOS`)
 *  - Autódromo de Monza (`TrackTheme.FOREST`)
 *  - Spa-Francorchamps Viaduto (`TrackTheme.VIADUCT`)
 */
object MotorsportWorldBuilder {

    // =========================================================================
    // 1. AUTÓDROMO DE INTERLAGOS (TrackTheme.INTERLAGOS)
    // =========================================================================
    fun appendInterlagosChunk(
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
        val greenBR = 0xFF16A34A.toInt()
        val yellowBR = 0xFFFACC15.toInt()
        val whiteBR = 0xFFF8FAFC.toInt()
        val concrete = 0xFF64748B.toInt()
        val steelDark = 0xFF1E293B.toInt()
        val grass = 0xFF3F8F45.toInt()
        val runoff = 0xFFCBD5E1.toInt()

        // Continuous runoff asphalt aprons + grassy bowl embankments flanking Interlagos
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 8.5f, -0.02f, -0.18f, runoff, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 8.5f, curbOuter + 24f, -0.18f, 1.4f, grass, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 8.5f), -0.02f, -0.18f, runoff, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 8.5f), -(curbOuter + 24f), -0.18f, 1.4f, grass, structs)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            val yaw = atan2(s.tx, s.tz)

            // Green/yellow circuit barrier bollards & floodlight towers
            if (i % 10 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 5.8f), s.y - 0.1f, s.z + s.rz * side * (curbOuter + 5.8f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 10.2f, poleColor = steelDark, bulbColor = whiteBR
                    )
                }
            }

            // Iconic Interlagos multi-tier colored grandstands (Subida dos Boxes, Arquibancada A/B/G)
            if (i % 14 == 0 && (prog < 0.22f || prog in 0.38f..0.52f || prog > 0.80f)) {
                val side = if (prog in 0.38f..0.52f) 1f else -1f
                val gx = s.x + s.rx * side * (halfW + 24f)
                val gz = s.z + s.rz * side * (halfW + 24f)
                if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 17f)) {
                    val cIdx = (i / 14) % 3
                    WorldBuilderHelpers.addGrandstand(
                        structs, emissives, gx, s.y + 0.2f, gz, yaw,
                        length = 28f, depth = 12f, tiers = 6,
                        seatPrimary = when (cIdx) { 0 -> greenBR; 1 -> yellowBR; else -> concrete },
                        seatSecondary = when (cIdx) { 0 -> yellowBR; 1 -> whiteBR; else -> greenBR },
                        roofColor = whiteBR, frameColor = steelDark, faceSign = side
                    )
                }
            }

            // Brazilian tropical broadleaf park trees & São Paulo distant residential towers beyond the bowl
            if (i % 7 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val tx = s.x + s.rx * side * (halfW + 19f + rng.nextFloat() * 14f)
                    val tz = s.z + s.rz * side * (halfW + 19f + rng.nextFloat() * 14f)
                    if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 13f)) {
                        WorldBuilderHelpers.addBroadleafTree(
                            structs, tx, s.y + 0.4f, tz,
                            scale = 0.95f + rng.nextFloat() * 0.45f,
                            leafMain = 0xFF15803D.toInt(), leafAlt = 0xFF22C55E.toInt()
                        )
                    }
                }
            }
            if (i % 18 == 0) {
                val side = if ((i / 18) % 2 == 0) 1f else -1f
                val bx = s.x + s.rx * side * (halfW + 58f + rng.nextFloat() * 22f)
                val bz = s.z + s.rz * side * (halfW + 58f + rng.nextFloat() * 22f)
                if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 24f)) {
                    WorldBuilderHelpers.addGlassSkyscraper(
                        buildings, structs, emissives, bx, s.y - 1.5f, bz, yaw,
                        w = 14f + rng.nextFloat() * 8f, d = 14f + rng.nextFloat() * 6f,
                        totalH = 26f + rng.nextFloat() * 34f,
                        trimColor = 0xFFCBD5E1.toInt(),
                        accentGlowColor = if ((i / 18) % 2 == 0) 0xFF4ADE80.toInt() else yellowBR,
                        hasSpire = false
                    )
                }
            }

            // Iconic Interlagos S-do-Senna / Reta Oposta steel sponsor gantries
            if (i % 46 == 0 && i > 6 && i < n - 6) {
                WorldBuilderHelpers.addArchGantry(
                    structs, emissives, s, halfW, height = 11.4f,
                    pillarColor = steelDark,
                    beamColor = if ((i / 46) % 2 == 0) greenBR else yellowBR,
                    glowColor = whiteBR
                )
            }
        }

        // Hero Landmark: Interlagos Paddock, Pit Lane Garages & Control Tower on start/finish straight
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (startIdx == 0) {
            val px = sHero.x + sHero.rx * (halfW + 24f)
            val pz = sHero.z + sHero.rz * (halfW + 24f)
            if (TrackLandmarks.isPointClearOfRoad(px, pz, samples, halfW + 17f)) {
                WorldBuilderHelpers.addPitBuilding(
                    structs, buildings, emissives, px, sHero.y, pz, heroYaw,
                    length = 64f, wallColor = 0xFFF1F5F9.toInt(), accentColor = greenBR
                )
                // Race Control Glass Tower rising beside pits
                val tx = px + sHero.tx * 28f
                val tz = pz + sHero.tz * 28f
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(10f, 30f, 10f), tx = tx, ty = sHero.y + 15f, tz = tz, ry = heroYaw), whiteBR))
                buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(12.6f, 6.5f, 12.6f), tx = tx, ty = sHero.y + 31f, tz = tz, ry = heroYaw))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(13.2f, 1.3f, 13.2f), tx = tx, ty = sHero.y + 34.5f, tz = tz, ry = heroYaw), 0xFF4ADE80.toInt()))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(13.2f, 0.9f, 13.2f), tx = tx, ty = sHero.y + 27.6f, tz = tz, ry = heroYaw), yellowBR))
            }
        }
    }

    fun buildInterlagosHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(1940)
        // Rolling São Paulo green southern hills + clusters of distant Interlagos/Zona Sul towers
        for (i in 0 until 28) {
            val az = i * (360f / 28f)
            val dist = 108f + (i % 3) * 4f
            val h = 9f + rng.nextFloat() * 11f
            val r = 16f + rng.nextFloat() * 7f
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r, h, 8),
                        tx = WorldBuilderHelpers.polarX(az, dist),
                        ty = hY + h * 0.36f,
                        tz = WorldBuilderHelpers.polarZ(az, dist)
                    ),
                    if (i % 2 == 0) 0xFF3E8E5A.toInt() else 0xFF4FA26D.toInt()
                )
            )
            // Dense distant São Paulo skyline clusters along the horizon crest
            if (i % 2 == 0) {
                for (b in 0..2) {
                    val baz = az + (b - 1) * 2.1f
                    val bh = 5f + rng.nextFloat() * 9.5f
                    parts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(2.2f, bh, 2.2f),
                                tx = WorldBuilderHelpers.polarX(baz, 102f),
                                ty = hY + bh * 0.48f,
                                tz = WorldBuilderHelpers.polarZ(baz, 102f),
                                ry = -baz * (PI.toFloat() / 180f)
                            ),
                            if (b == 1) 0xFFE2E8F0.toInt() else 0xFFCBD5E1.toInt()
                        )
                    )
                }
            }
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    // =========================================================================
    // 2. AUTÓDROMO DE MONZA (TrackTheme.FOREST)
    // =========================================================================
    fun appendMonzaChunk(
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
        val parkWall = 0xFFD6C7B2.toInt()
        val mossGreen = 0xFF2D5A36.toInt()
        val gravelTrap = 0xFFCBD5E1.toInt()
        val itGreen = 0xFF16A34A.toInt()
        val itWhite = 0xFFF8FAFC.toInt()
        val itRed = 0xFFDC2626.toInt()

        // Continuous Monza gravel runoff strips & lush royal park ground verges
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 9.0f, -0.02f, -0.16f, gravelTrap, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 9.0f, curbOuter + 28f, -0.16f, 0.85f, mossGreen, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 9.0f), -0.02f, -0.16f, gravelTrap, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 9.0f), -(curbOuter + 28f), -0.16f, 0.85f, mossGreen, structs)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            val yaw = atan2(s.tx, s.tz)

            // Italian Tricolor gantry arches over Monza straights
            if (i % 42 == 0 && i > 6 && i < n - 6) {
                val span = halfW + 4.8f
                val cols = intArrayOf(itGreen, itWhite, itRed)
                for (side in floatArrayOf(-1f, 1f)) {
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.55f, 0.75f, 11f, 7), tx = s.x + s.rx * side * span, ty = s.y + 5.5f, tz = s.z + s.rz * side * span), 0xFF334155.toInt()))
                }
                for (ci in 0..2) {
                    val ox = (ci - 1) * (span * 0.68f)
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 0.74f, 1.8f, 1.6f), tx = s.x + s.rx * ox, ty = s.y + 10.6f, tz = s.z + s.rz * ox, ry = yaw), cols[ci]))
                }
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 1.5f, 0.42f, 1.85f), tx = s.x, ty = s.y + 9.5f, tz = s.z, ry = yaw), 0xFFFEF08A.toInt()))
            }

            // Warm vintage park lamps
            if (i % 10 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 3.2f), s.y - 0.1f, s.z + s.rz * side * (curbOuter + 3.2f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 8.0f, poleColor = 0xFF1F2937.toInt(), bulbColor = 0xFFFDE68A.toInt()
                    )
                }
            }

            // Dense centenary Italian Cypress avenues, layered pine groves & broadleaf oaks
            for (side in floatArrayOf(-1f, 1f)) {
                if (i % 4 == 0) {
                    val dist = halfW + 14.5f + rng.nextFloat() * 18f
                    val tx = s.x + s.rx * side * dist
                    val tz = s.z + s.rz * side * dist
                    if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 10f)) {
                        when ((i / 4 + (if (side > 0f) 1 else 0)) % 3) {
                            0 -> WorldBuilderHelpers.addCypressTree(structs, tx, s.y + 0.1f, tz, 11f + rng.nextFloat() * 3.5f)
                            1 -> WorldBuilderHelpers.addPineTree(structs, tx, s.y + 0.1f, tz, 1.15f + rng.nextFloat() * 0.4f, 0xFF14532D.toInt(), 0xFF15803D.toInt())
                            else -> WorldBuilderHelpers.addBroadleafTree(structs, tx, s.y + 0.1f, tz, 1.1f + rng.nextFloat() * 0.35f, 0xFF166534.toInt(), 0xFF22A845.toInt())
                        }
                    }
                }
            }

            // Historic Italian park stone walls & classic red/white grandstands on Rettifilo & Parabolica
            if ((prog < 0.18f || prog > 0.84f) && i % 15 == 0) {
                val gx = s.x - s.rx * (halfW + 25f)
                val gz = s.z - s.rz * (halfW + 25f)
                if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 17f)) {
                    WorldBuilderHelpers.addGrandstand(
                        structs, emissives, gx, s.y, gz, yaw,
                        length = 28f, depth = 11f, tiers = 5,
                        seatPrimary = itRed, seatSecondary = itWhite,
                        roofColor = 0xFFE2E8F0.toInt(), frameColor = 0xFF334155.toInt(), faceSign = -1f
                    )
                }
            }
            if (prog in 0.25f..0.75f && i % 20 == 0) {
                // Historic stone park pavilion wall segment
                val wx = s.x + s.rx * (halfW + 28f)
                val wz = s.z + s.rz * (halfW + 28f)
                if (TrackLandmarks.isPointClearOfRoad(wx, wz, samples, halfW + 18f)) {
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(3.0f, 5.2f, 22f), tx = wx, ty = s.y + 2.6f, tz = wz, ry = yaw), parkWall))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(3.8f, 0.8f, 22.8f), tx = wx, ty = s.y + 5.4f, tz = wz, ry = yaw), 0xFF9CA3AF.toInt()))
                }
            }
        }

        // Hero Landmarks: Monza Pit Complex + Historic Banked Concrete Sopraelevata Oval Ruin!
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (startIdx == 0) {
            val px = sHero.x + sHero.rx * (halfW + 26f)
            val pz = sHero.z + sHero.rz * (halfW + 26f)
            if (TrackLandmarks.isPointClearOfRoad(px, pz, samples, halfW + 18f)) {
                WorldBuilderHelpers.addPitBuilding(
                    structs, buildings, emissives, px, sHero.y, pz, heroYaw,
                    length = 56f, wallColor = 0xFFF8FAFC.toInt(), accentColor = itRed
                )
            }
        }
        // Iconic steep banked concrete oval ruin rising beside the forest (prog ~ 0.62)
        if (abs(progMid - 0.62f) < 0.06f) {
            val ox = sHero.x + sHero.rx * (halfW + 34f)
            val oz = sHero.z + sHero.rz * (halfW + 34f)
            if (TrackLandmarks.isPointClearOfRoad(ox, oz, samples, halfW + 20f)) {
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(18f, 1.8f, 52f),
                            tx = ox, ty = sHero.y + 6.5f, tz = oz, ry = heroYaw, rz = 0.56f
                        ),
                        0xFF9CA3AF.toInt()
                    )
                )
                for (pi in -2..2) {
                    structs.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(2.0f, 12f, 2.0f),
                                tx = ox + sHero.rx * 6.2f + sHero.tx * pi * 10f,
                                ty = sHero.y + 5.8f,
                                tz = oz + sHero.rz * 6.2f + sHero.tz * pi * 10f,
                                ry = heroYaw
                            ),
                            0xFF6B7280.toInt()
                        )
                    )
                }
            }
        }
    }

    fun buildMonzaHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.0f
        val rng = Random(19220)
        // Misty Lombard forest ridges + distant Italian Pre-Alps
        for (i in 0 until 28) {
            val az = i * (360f / 28f)
            val dist = 104f + (i % 3) * 5f
            val h = 10f + rng.nextFloat() * 17f
            val r = 15f + rng.nextFloat() * 8f
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r, h, 7),
                        tx = WorldBuilderHelpers.polarX(az, dist),
                        ty = hY + h * 0.42f,
                        tz = WorldBuilderHelpers.polarZ(az, dist)
                    ),
                    when (i % 3) { 0 -> 0xFF1F4E3D.toInt(); 1 -> 0xFF2B6B54.toInt(); else -> 0xFF477A6C.toInt() }
                )
            )
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    // =========================================================================
    // 3. SPA-FRANCORCHAMPS VIADUTO (TrackTheme.VIADUCT)
    // =========================================================================
    fun appendSpaChunk(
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
        val slateWall = 0xFF334155.toInt()
        val stoneGrey = 0xFF64748B.toInt()
        val pineDark = 0xFF0F3D2E.toInt()
        val pineLight = 0xFF1B5E3F.toInt()
        val belgianGold = 0xFFFACC15.toInt()
        val cyanGlow = 0xFF38BDF8.toInt()

        // Continuous Ardennes embankment slopes & wet stone drainage channels (skip viaduct & tunnel)
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            val progA = i / denom
            val progB = ((i + 1) % n) / denom
            if (WorldBuilderHelpers.isInZones(progA, spec.viaductZones) || WorldBuilderHelpers.isInZones(progA, spec.tunnelZones) || WorldBuilderHelpers.isInZones(progB, spec.tunnelZones)) continue
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 10f, -0.02f, -0.2f, 0xFF475569.toInt(), structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 10f, curbOuter + 30f, -0.2f, 3.4f, 0xFF1E3A2F.toInt(), structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 10f), -0.02f, -0.2f, 0xFF475569.toInt(), structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 10f), -(curbOuter + 30f), -0.2f, 3.4f, 0xFF1E3A2F.toInt(), structs)
        }

        val valleyFloorY = samples.minOf { it.y } - 4.0f
        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            if (WorldBuilderHelpers.isInZones(prog, spec.tunnelZones)) continue
            val yaw = atan2(s.tx, s.tz)

            // Monumental stone viaduct piers underneath Eau Rouge climb viaduct
            if (WorldBuilderHelpers.isInZones(prog, spec.viaductZones)) {
                if (i % 8 == 0) {
                    WorldBuilderHelpers.addViaductPier(
                        structs, s, halfW, valleyFloorY,
                        stoneColor = stoneGrey, trimColor = slateWall
                    )
                }
                if (i % 6 == 0) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        WorldBuilderHelpers.addStreetLamp(
                            structs, emissives,
                            s.x + s.rx * side * (halfW + 1.8f), s.y, s.z + s.rz * side * (halfW + 1.8f),
                            inwardX = -s.rx * side, inwardZ = -s.rz * side,
                            height = 7.8f, poleColor = slateWall, bulbColor = cyanGlow
                        )
                    }
                }
                continue
            }

            // Road lighting poles
            if (i % 8 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 3.0f), s.y - 0.1f, s.z + s.rz * side * (curbOuter + 3.0f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 8.5f, poleColor = slateWall, bulbColor = if ((i / 8) % 2 == 0) cyanGlow else belgianGold
                    )
                }
            }

            // Dense Ardennes spruce forests & slate hillside cliffs
            for (side in floatArrayOf(-1f, 1f)) {
                if (i % 5 == 0) {
                    val dist = halfW + 15f + rng.nextFloat() * 20f
                    val tx = s.x + s.rx * side * dist
                    val tz = s.z + s.rz * side * dist
                    if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 10.5f)) {
                        WorldBuilderHelpers.addPineTree(
                            structs, tx, s.y + 0.3f, tz,
                            scale = 1.15f + rng.nextFloat() * 0.55f,
                            foliageDark = pineDark, foliageLight = pineLight
                        )
                    }
                }
            }

            // Belgian slate-and-timber race chalets & Eau Rouge hillside grandstands
            if (i % 16 == 0) {
                if (prog < 0.16f || prog in 0.36f..0.52f) {
                    val gx = s.x - s.rx * (halfW + 25f)
                    val gz = s.z - s.rz * (halfW + 25f)
                    if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 17f)) {
                        WorldBuilderHelpers.addGrandstand(
                            structs, emissives, gx, s.y + 0.2f, gz, yaw,
                            length = 28f, depth = 11f, tiers = 6,
                            seatPrimary = slateWall, seatSecondary = belgianGold,
                            roofColor = 0xFFCBD5E1.toInt(), frameColor = 0xFF0F172A.toInt(), faceSign = -1f
                        )
                    }
                } else {
                    val cx = s.x + s.rx * (halfW + 30f)
                    val cz = s.z + s.rz * (halfW + 30f)
                    if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 16f)) {
                        WorldBuilderHelpers.addLayeredBuilding(
                            structs, emissives, cx, s.y + 0.8f, cz, yaw,
                            width = 13f, depth = 14f, height = 10f + rng.nextFloat() * 8f,
                            wallColor = 0xFFCBD5E1.toInt(), trimColor = slateWall,
                            roofColor = 0xFF1E293B.toInt(), windowColor = 0xFFFDE047.toInt(),
                            floors = 3, pitchedRoof = true, balconies = true, glowWindows = true
                        )
                    }
                }
            }

            // Steel Endurance overhead gantries
            if (i % 44 == 0 && i > 6 && i < n - 6) {
                WorldBuilderHelpers.addArchGantry(
                    structs, emissives, s, halfW, height = 11.2f,
                    pillarColor = slateWall, beamColor = 0xFF0F172A.toInt(), glowColor = cyanGlow
                )
            }
        }

        // Hero Landmark: Spa Endurance Paddock Tower (start) + Eau Rouge Timber-Glass Pavilion (prog ~ 0.25)
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (startIdx == 0) {
            val px = sHero.x + sHero.rx * (halfW + 25f)
            val pz = sHero.z + sHero.rz * (halfW + 25f)
            if (TrackLandmarks.isPointClearOfRoad(px, pz, samples, halfW + 17f)) {
                WorldBuilderHelpers.addPitBuilding(
                    structs, buildings, emissives, px, sHero.y, pz, heroYaw,
                    length = 58f, wallColor = slateWall, accentColor = belgianGold
                )
            }
        }
        if (abs(progMid - 0.25f) < 0.06f) {
            val gx = sHero.x - sHero.rx * (halfW + 30f)
            val gz = sHero.z - sHero.rz * (halfW + 30f)
            if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 19f)) {
                WorldBuilderHelpers.addGlassSkyscraper(
                    buildings, structs, emissives, gx, valleyFloorY, gz, heroYaw,
                    w = 18f, d = 22f, totalH = (sHero.y - valleyFloorY) + 32f,
                    trimColor = slateWall, accentGlowColor = cyanGlow, hasSpire = true
                )
            }
        }
    }

    fun buildSpaHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.4f
        val rng = Random(3050)
        // Layered misty dark Ardennes forest ridges
        for (i in 0 until 28) {
            val az = i * (360f / 28f)
            val dist = 104f + (i % 3) * 4f
            val h = 13f + rng.nextFloat() * 19f
            val r = 15f + rng.nextFloat() * 8f
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r, h, 7),
                        tx = WorldBuilderHelpers.polarX(az, dist),
                        ty = hY + h * 0.42f,
                        tz = WorldBuilderHelpers.polarZ(az, dist)
                    ),
                    when (i % 3) { 0 -> 0xFF1E293B.toInt(); 1 -> 0xFF263B38.toInt(); else -> 0xFF334155.toInt() }
                )
            )
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }
}
