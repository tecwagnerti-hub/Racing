package com.example.combatroad.gl

import com.example.combatroad.model.TrackSample
import com.example.combatroad.model.TrackSpec
import kotlin.math.*
import kotlin.random.Random

/**
 * Rich layered urban & iconic Brazilian landmark world builders following the Ipanema / RioWorldBuilder standard for:
 *  - Suzuka & Tóquio Express (`TrackTheme.NEON`)
 *  - Av. Paulista & Minhocão (`TrackTheme.PAULISTA`)
 *  - Eixão Monumental & Ponte JK (`TrackTheme.BRASILIA_EIXAO`)
 */
object UrbanAndBrazilWorldBuilder {

    // =========================================================================
    // 1. SUZUKA & TÓQUIO EXPRESS (TrackTheme.NEON)
    // =========================================================================
    fun appendSuzukaTokyoChunk(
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
        val asphaltShoulder = 0xFF1E293B.toInt()
        val acousticWall = 0xFF334155.toInt()
        val cyan = 0xFF22D3EE.toInt()
        val magenta = 0xFFF43F5E.toInt()
        val violet = 0xFFA855F7.toInt()
        val gold = 0xFFFACC15.toInt()
        val vermilion = 0xFFDC2626.toInt()

        // Continuous Shuto Expressway sidewalks & raised urban sound-barrier plinths
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 7.5f, -0.02f, -0.02f, asphaltShoulder, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 7.5f, curbOuter + 9.2f, -0.02f, 2.2f, acousticWall, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 7.5f), -0.02f, -0.02f, asphaltShoulder, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 7.5f), -(curbOuter + 9.2f), -0.02f, 2.2f, acousticWall, structs)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            val yaw = atan2(s.tx, s.tz)

            // Futuristic arched expressway streetlamps
            if (i % 7 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 2.2f), s.y, s.z + s.rz * side * (curbOuter + 2.2f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 9.0f, poleColor = acousticWall,
                        bulbColor = if (side > 0f) cyan else magenta
                    )
                }
            }

            // Iconic multi-tier Vermilion Torii Neon Gates spanning the track
            if (i % 34 == 0 && i > 6 && i < n - 6) {
                val span = halfW + 5.2f
                for (side in floatArrayOf(-1f, 1f)) {
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.58f, 0.78f, 13.4f, 8), tx = s.x + s.rx * side * span, ty = s.y + 6.7f, tz = s.z + s.rz * side * span), vermilion))
                }
                // Upper curved-feel kasagi beam + lower nuki crossbeam + neon trim
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 7.2f, 1.45f, 1.85f), tx = s.x, ty = s.y + 13.2f, tz = s.z, ry = yaw), vermilion))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 3.6f, 0.95f, 1.3f), tx = s.x, ty = s.y + 11.2f, tz = s.z, ry = yaw), vermilion))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 2.4f, 0.42f, 1.55f), tx = s.x, ty = s.y + 10.6f, tz = s.z, ry = yaw), if ((i / 34) % 2 == 0) cyan else magenta))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.2f, 2.0f, 1.6f), tx = s.x, ty = s.y + 12.2f, tz = s.z, ry = yaw), gold))
            }

            // Layered Tokyo/Shibuya neon commercial towers with vertical blade signs & setbacks
            if (i % 6 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val bw = 12f + rng.nextFloat() * 9f
                    val bd = 12f + rng.nextFloat() * 8f
                    val dist = halfW + 21f + rng.nextFloat() * 14f
                    val bx = s.x + s.rx * side * dist
                    val bz = s.z + s.rz * side * dist
                    if (!TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + max(bw, bd) * 0.72f + 6f)) continue
                    val bh = when {
                        prog < 0.25f || prog > 0.78f -> 28f + rng.nextFloat() * 42f
                        else -> 20f + rng.nextFloat() * 34f
                    }
                    val accent = when ((i / 6 + (if (side > 0f) 1 else 0)) % 4) {
                        0 -> cyan; 1 -> magenta; 2 -> violet; else -> gold
                    }
                    WorldBuilderHelpers.addGlassSkyscraper(
                        buildings, structs, emissives, bx, s.y - 0.5f, bz, yaw,
                        w = bw, d = bd, totalH = bh, trimColor = asphaltShoulder,
                        accentGlowColor = accent, hasSpire = bh > 46f
                    )
                    // Vertical neon blade sign mounted on the road-facing facade
                    val signH = (bh * 0.42f).coerceIn(8f, 22f)
                    val sx = bx - s.rx * side * (bw * 0.56f)
                    val sz = bz - s.rz * side * (bw * 0.56f)
                    emissives.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(0.6f, signH, 2.2f),
                                tx = sx, ty = s.y + 8f + signH * 0.5f, tz = sz, ry = yaw
                            ),
                            if (accent == cyan) magenta else cyan
                        )
                    )
                }
            }
            // Neon cherry-blossom / illuminated avenue trees flanking the Casio straight
            if (i % 12 == 0 && (prog < 0.20f || prog > 0.82f)) {
                val tx = s.x + s.rx * (curbOuter + 5.2f)
                val tz = s.z + s.rz * (curbOuter + 5.2f)
                if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 4.8f)) {
                    WorldBuilderHelpers.addBroadleafTree(
                        structs, tx, s.y, tz, scale = 0.82f,
                        leafMain = 0xFFF472B6.toInt(), leafAlt = 0xFFFBCFE8.toInt()
                    )
                }
            }
        }

        // Hero Landmarks: Giant Suzuka Ferris Wheel (prog ~ 0.42) + Tokyo Red Lattice Tower (prog ~ 0.72)
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (abs(progMid - 0.42f) < 0.06f) {
            val fx = sHero.x + sHero.rx * (halfW + 64f)
            val fz = sHero.z + sHero.rz * (halfW + 64f)
            if (TrackLandmarks.isPointClearOfRoad(fx, fz, samples, halfW + 30f)) {
                // Steel A-frame legs
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(3.0f, 48f, 3.0f), tx = fx + sHero.tx * 12f, ty = sHero.y + 21f, tz = fz + sHero.tz * 12f, rx = -0.25f, ry = heroYaw), 0xFFE2E8F0.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(3.0f, 48f, 3.0f), tx = fx - sHero.tx * 12f, ty = sHero.y + 21f, tz = fz - sHero.tz * 12f, rx = 0.25f, ry = heroYaw), 0xFFE2E8F0.toInt()))
                // Multi-ring glowing Ferris wheel
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(32f, 1.15f, 8, 28), tx = fx, ty = sHero.y + 44f, tz = fz, ry = heroYaw), cyan))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(23f, 0.75f, 6, 24), tx = fx, ty = sHero.y + 44f, tz = fz, ry = heroYaw), magenta))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(12f, 0.55f, 6, 20), tx = fx, ty = sHero.y + 44f, tz = fz, ry = heroYaw), gold))
                // Radial spokes
                for (si in 0 until 8) {
                    val ang = si * (PI.toFloat() / 8f)
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.55f, 62f, 0.55f), tx = fx, ty = sHero.y + 44f, tz = fz, ry = heroYaw, rx = ang), 0xFFCBD5E1.toInt()))
                }
            }
        }
        if (abs(progMid - 0.72f) < 0.06f) {
            val tx = sHero.x - sHero.rx * (halfW + 62f)
            val tz = sHero.z - sHero.rz * (halfW + 62f)
            if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 26f)) {
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(24f, 44f, 24f, 0.48f, 0.48f), tx = tx, ty = sHero.y + 22f, tz = tz), vermilion))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(15f, 5.5f, 15f), tx = tx, ty = sHero.y + 44f, tz = tz), 0xFFF8FAFC.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(11f, 38f, 11f, 0.35f, 0.35f), tx = tx, ty = sHero.y + 66f, tz = tz), vermilion))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(15.6f, 1.4f, 15.6f), tx = tx, ty = sHero.y + 44f, tz = tz), gold))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.45f, 1.8f, 32f, 6), tx = tx, ty = sHero.y + 101f, tz = tz), 0xFFF8FAFC.toInt()))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(2.0f, 8, 6), tx = tx, ty = sHero.y + 118f, tz = tz), magenta))
            }
        }
    }

    fun buildTokyoNeonHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(2099)
        // Dense glowing night Tokyo skyline ring + distant Mt. Fuji silhouette at +25°
        for (i in 0 until 40) {
            val az = i * (360f / 40f)
            val dist = 104f + (i % 3) * 4f
            val bh = 7f + rng.nextFloat() * 20f
            val bw = 4.2f + rng.nextFloat() * 3.8f
            val x = WorldBuilderHelpers.polarX(az, dist)
            val z = WorldBuilderHelpers.polarZ(az, dist)
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(bw, bh, 4.0f),
                        tx = x, ty = hY + bh * 0.45f, tz = z, ry = -az * (PI.toFloat() / 180f)
                    ),
                    when (i % 3) { 0 -> 0xFF0F172A.toInt(); 1 -> 0xFF1E1B4B.toInt(); else -> 0xFF172554.toInt() }
                )
            )
            // Subtle neon roofline rim
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(bw + 0.3f, 0.7f, 4.2f),
                        tx = x, ty = hY + bh * 0.90f, tz = z, ry = -az * (PI.toFloat() / 180f)
                    ),
                    when (i % 4) { 0 -> 0xFF22D3EE.toInt(); 1 -> 0xFFF43F5E.toInt(); 2 -> 0xFFA855F7.toInt(); else -> 0xFFFACC15.toInt() }
                )
            )
        }
        // Subtle Mt. Fuji distant cone rising behind skyline
        val fx = WorldBuilderHelpers.polarX(24f, 114f)
        val fz = WorldBuilderHelpers.polarZ(24f, 114f)
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(26f, 28f, 10), tx = fx, ty = hY + 12f, tz = fz), 0xFF1E293B.toInt()))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(10f, 10.5f, 10), tx = fx, ty = hY + 21f, tz = fz), 0xFFE2E8F0.toInt()))
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    // =========================================================================
    // 2. AV. PAULISTA & MINHOCÃO (TrackTheme.PAULISTA)
    // =========================================================================
    fun appendPaulistaChunk(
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
        val sidewalk = 0xFFCBD5E1.toInt()
        val spConcrete = 0xFF475569.toInt()
        val spRed = 0xFFDC2626.toInt()
        val warmAmber = 0xFFFACC15.toInt()

        // Continuous wide Av. Paulista granite sidewalks flanking ground stretches
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[min(n - 1, i + 1)]
            val progA = i / denom
            val progB = min(n - 1, i + 1) / denom
            if (WorldBuilderHelpers.isInZones(progA, spec.viaductZones) || WorldBuilderHelpers.isInZones(progA, spec.tunnelZones) || WorldBuilderHelpers.isInZones(progB, spec.tunnelZones)) continue
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 9.0f, -0.02f, 0.03f, sidewalk, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 9.0f), -0.02f, 0.03f, sidewalk, structs)
        }

        val groundFloorY = 0f
        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            if (WorldBuilderHelpers.isInZones(prog, spec.tunnelZones)) continue
            val yaw = atan2(s.tx, s.tz)

            // Minhocão elevated concrete viaduct columns underneath the road
            val inViaduct = WorldBuilderHelpers.isInZones(prog, spec.viaductZones)
            if (inViaduct && i % 9 == 0) {
                WorldBuilderHelpers.addViaductPier(
                    structs, s, halfW, groundFloorY,
                    stoneColor = 0xFF64748B.toInt(), trimColor = 0xFF334155.toInt()
                )
            }

            // Iconic Paulista golden streetlamps on both curbs
            if (i % 7 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 2.4f), s.y, s.z + s.rz * side * (curbOuter + 2.4f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 8.6f, poleColor = 0xFF1E293B.toInt(), bulbColor = warmAmber
                    )
                }
            }

            // Trianon Park lush trees along opening Av. Paulista stretch
            if (!inViaduct && i % 9 == 0 && prog < 0.30f) {
                val side = if ((i / 9) % 2 == 0) 1f else -1f
                val tx = s.x + s.rx * side * (curbOuter + 6.0f)
                val tz = s.z + s.rz * side * (curbOuter + 6.0f)
                if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 5.2f)) {
                    WorldBuilderHelpers.addBroadleafTree(
                        structs, tx, s.y + 0.05f, tz, scale = 0.96f,
                        leafMain = 0xFF166534.toInt(), leafAlt = 0xFF22A845.toInt()
                    )
                }
            }

            // Dense São Paulo glass office towers & Minhocão flanking residential apartment blocks with balconies
            if (i % 6 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val bw = 13f + rng.nextFloat() * 9f
                    val bd = 13f + rng.nextFloat() * 8f
                    val dist = halfW + 22f + rng.nextFloat() * 14f
                    val bx = s.x + s.rx * side * dist
                    val bz = s.z + s.rz * side * dist
                    if (!TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + max(bw, bd) * 0.72f + 6f)) continue
                    val baseY = min(s.y - 0.5f, 0f)
                    val topH = max(s.y - baseY, 16f) + 22f + rng.nextFloat() * 44f
                    if (inViaduct) {
                        // Classic Minhocão flanking apartment facades with balconies close to elevated deck
                        WorldBuilderHelpers.addLayeredBuilding(
                            structs, emissives, bx, baseY, bz, yaw,
                            width = bw, depth = bd, height = topH,
                            wallColor = when ((i / 6) % 3) { 0 -> 0xFFCBD5E1.toInt(); 1 -> 0xFFE2D4C0.toInt(); else -> 0xFF94A3B8.toInt() },
                            trimColor = spConcrete, roofColor = 0xFF334155.toInt(),
                            windowColor = 0xFFFDE68A.toInt(), floors = (topH / 4.2f).toInt().coerceIn(5, 14),
                            pitchedRoof = false, balconies = true, glowWindows = true
                        )
                    } else {
                        // Modernist Av. Paulista corporate glass towers
                        WorldBuilderHelpers.addGlassSkyscraper(
                            buildings, structs, emissives, bx, baseY, bz, yaw,
                            w = bw, d = bd, totalH = topH, trimColor = spConcrete,
                            accentGlowColor = if ((i / 6) % 3 == 0) warmAmber else 0xFF38BDF8.toInt(),
                            hasSpire = (i % 18 == 0)
                        )
                    }
                }
            }
        }

        // Hero Landmarks: Iconic MASP suspended red concrete museum (prog ~ 0.20) + TV Gazeta Antenna Tower (prog ~ 0.10)
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (abs(progMid - 0.20f) < 0.06f) {
            val mx = sHero.x + sHero.rx * (halfW + 25f)
            val mz = sHero.z + sHero.rz * (halfW + 25f)
            if (TrackLandmarks.isPointClearOfRoad(mx, mz, samples, halfW + 18f)) {
                val by = sHero.y
                // Glass gallery box suspended between giant red structural concrete trusses
                buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(18f, 11f, 38f), tx = mx, ty = by + 16f, tz = mz, ry = heroYaw))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(21f, 2.8f, 41f), tx = mx, ty = by + 23f, tz = mz, ry = heroYaw), spRed))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(21f, 2.8f, 41f), tx = mx, ty = by + 9.2f, tz = mz, ry = heroYaw), spRed))
                for (side in floatArrayOf(-1f, 1f)) {
                    for (endZ in floatArrayOf(-18.5f, 18.5f)) {
                        structs.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createBox(2.8f, 26f, 3.0f),
                                    tx = mx + sHero.rx * side * 9.8f + sHero.tx * endZ,
                                    ty = by + 12.6f,
                                    tz = mz + sHero.rz * side * 9.8f + sHero.tz * endZ,
                                    ry = heroYaw
                                ),
                                spRed
                            )
                        )
                    }
                }
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(18.6f, 0.8f, 38.6f), tx = mx, ty = by + 11.4f, tz = mz, ry = heroYaw), 0xFFFEF08A.toInt()))
            }
        }
        if (abs(progMid - 0.10f) < 0.06f) {
            val gx = sHero.x - sHero.rx * (halfW + 30f)
            val gz = sHero.z - sHero.rz * (halfW + 30f)
            if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 18f)) {
                WorldBuilderHelpers.addGlassSkyscraper(
                    buildings, structs, emissives, gx, sHero.y - 0.5f, gz, heroYaw,
                    w = 20f, d = 16f, totalH = 54f, trimColor = 0xFF334155.toInt(),
                    accentGlowColor = 0xFFEF4444.toInt(), hasSpire = true
                )
            }
        }
    }

    fun buildPaulistaHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(1100)
        // Dense endless São Paulo concrete skyline ringing 360°
        for (i in 0 until 44) {
            val az = i * (360f / 44f)
            val dist = 104f + (i % 3) * 4f
            val bh = 9f + rng.nextFloat() * 19f
            val bw = 4.2f + rng.nextFloat() * 3.5f
            val x = WorldBuilderHelpers.polarX(az, dist)
            val z = WorldBuilderHelpers.polarZ(az, dist)
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(bw, bh, 4.0f),
                        tx = x, ty = hY + bh * 0.45f, tz = z, ry = -az * (PI.toFloat() / 180f)
                    ),
                    when (i % 3) { 0 -> 0xFF1E293B.toInt(); 1 -> 0xFF334155.toInt(); else -> 0xFF475569.toInt() }
                )
            )
            if (i % 3 == 0) {
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(bw + 0.2f, 0.55f, 4.1f),
                            tx = x, ty = hY + bh * 0.88f, tz = z, ry = -az * (PI.toFloat() / 180f)
                        ),
                        if (i % 2 == 0) 0xFFFACC15.toInt() else 0xFFEF4444.toInt()
                    )
                )
            }
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    // =========================================================================
    // 3. EIXÃO MONUMENTAL & PONTE JK (TrackTheme.BRASILIA_EIXAO)
    // =========================================================================
    fun appendBrasiliaChunk(
        spec: TrackSpec,
        samples: List<TrackSample>,
        startIdx: Int,
        endIdx: Int,
        halfW: Float,
        rng: Random,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        buildings: MutableList<MeshData>,
        oceanMeshes: MutableList<MeshData>
    ) {
        val n = samples.size
        val denom = max(1, n - 1).toFloat()
        val curbOuter = halfW + 1.45f
        val whiteConc = 0xFFF8FAFC.toInt()
        val offWhite = 0xFFE2E8F0.toInt()
        val esplanadeGrass = 0xFF22A845.toInt()
        val redSoil = 0xFF9A6B3F.toInt()
        val brasiliaGold = 0xFFFACC15.toInt()
        val lakeBlue = 0xFF0284C7.toInt()

        // Continuous sweeping modernist emerald Esplanada lawns & red cerrado embankments
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[min(n - 1, i + 1)]
            val progA = i / denom
            val progB = min(n - 1, i + 1) / denom
            if (WorldBuilderHelpers.isInZones(progA, spec.viaductZones) || WorldBuilderHelpers.isInZones(progA, spec.tunnelZones) || WorldBuilderHelpers.isInZones(progB, spec.tunnelZones)) continue
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 18f, -0.02f, 0.08f, esplanadeGrass, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 18f, curbOuter + 38f, 0.08f, 0.85f, redSoil, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 18f), -0.02f, 0.08f, esplanadeGrass, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 18f), -(curbOuter + 38f), 0.08f, 0.85f, redSoil, structs)
        }

        val lakeFloorY = -0.8f
        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            if (WorldBuilderHelpers.isInZones(prog, spec.tunnelZones)) continue
            val yaw = atan2(s.tx, s.tz)

            // Under Ponte JK viaduct: vast shimmering Lago Paranoá water + clean white piers
            if (WorldBuilderHelpers.isInZones(prog, spec.viaductZones)) {
                if (i < n - 1) {
                    val b = samples[i + 1]
                    WorldBuilderHelpers.appendLateralQuad(
                        s.copy(y = lakeFloorY), b.copy(y = lakeFloorY),
                        -165f, 165f, 0f, 0f, lakeBlue, oceanMeshes
                    )
                }
                if (i % 10 == 0) {
                    WorldBuilderHelpers.addViaductPier(
                        structs, s, halfW, lakeFloorY,
                        stoneColor = offWhite, trimColor = whiteConc
                    )
                }
                continue
            }

            // Modernist curved white lamps flanking Eixão
            if (i % 9 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 3.0f), s.y, s.z + s.rz * side * (curbOuter + 3.0f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 9.0f, poleColor = offWhite, bulbColor = brasiliaGold
                    )
                }
            }

            // Esplanada dos Ministérios repeating modernist glass-and-colonnade blocks (prog < 0.56)
            if (prog < 0.56f && i % 16 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val mx = s.x + s.rx * side * (halfW + 34f)
                    val mz = s.z + s.rz * side * (halfW + 34f)
                    if (!TrackLandmarks.isPointClearOfRoad(mx, mz, samples, halfW + 22f)) continue
                    // Long sleek modernist ministry slab on white pilotis columns
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(14f, 2.2f, 34f), tx = mx, ty = s.y + 1.1f, tz = mz, ry = yaw), whiteConc))
                    buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(12.6f, 13.5f, 32f), tx = mx, ty = s.y + 9.0f, tz = mz, ry = yaw))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(14.8f, 1.4f, 34.8f), tx = mx, ty = s.y + 16.4f, tz = mz, ry = yaw), whiteConc))
                }
            }

            // Golden Ipê trees & lush cerrado palms lining the lawns
            if (i % 8 == 0) {
                val side = if ((i / 8) % 2 == 0) 1f else -1f
                val tx = s.x + s.rx * side * (curbOuter + 12f)
                val tz = s.z + s.rz * side * (curbOuter + 12f)
                if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 9f)) {
                    val isIpe = (i / 8) % 3 == 0
                    WorldBuilderHelpers.addBroadleafTree(
                        structs, tx, s.y + 0.05f, tz, scale = 1.0f,
                        leafMain = if (isIpe) 0xFFFACC15.toInt() else 0xFF15803D.toInt(),
                        leafAlt = if (isIpe) 0xFFFDE047.toInt() else 0xFF22A845.toInt()
                    )
                }
            }
        }

        // Hero Landmarks
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        // 1. Catedral Metropolitana de Brasília hyperboloid white rib crown (prog ~ 0.16)
        if (abs(progMid - 0.16f) < 0.06f) {
            val cx = sHero.x - sHero.rx * (halfW + 38f)
            val cz = sHero.z - sHero.rz * (halfW + 38f)
            if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 24f)) {
                for (ri in 0 until 12) {
                    val ang = ri * (PI.toFloat() * 2f / 12f)
                    structs.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createTaperedBox(1.8f, 24f, 4.2f, 0.55f, 1.0f),
                                tx = cx + cos(ang) * 9.5f, ty = sHero.y + 11f, tz = cz + sin(ang) * 9.5f,
                                ry = -ang, rx = 0.24f
                            ),
                            whiteConc
                        )
                    )
                }
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(6.5f, 12f, 18f, 12), tx = cx, ty = sHero.y + 9f, tz = cz), 0xFF38BDF8.toInt()))
            }
        }
        // 2. Iconic Congresso Nacional: twin H-towers + upright & inverted white concrete bowls (prog ~ 0.48)
        if (abs(progMid - 0.48f) < 0.06f) {
            val bx = sHero.x + sHero.rx * (halfW + 40f)
            val bz = sHero.z + sHero.rz * (halfW + 40f)
            if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 25f)) {
                // Wide horizontal platform
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(26f, 4.5f, 64f), tx = bx, ty = sHero.y + 2.2f, tz = bz, ry = heroYaw), whiteConc))
                // Twin thin white-clad modernist towers
                for (tOff in floatArrayOf(-5.5f, 5.5f)) {
                    buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(5.8f, 48f, 12f), tx = bx + sHero.tx * tOff, ty = sHero.y + 26f, tz = bz + sHero.tz * tOff, ry = heroYaw))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(6.4f, 1.6f, 12.6f), tx = bx + sHero.tx * tOff, ty = sHero.y + 50.5f, tz = bz + sHero.tz * tOff, ry = heroYaw), whiteConc))
                }
                // Connecting bridge bar between H-towers
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(5.0f, 3.8f, 12f), tx = bx, ty = sHero.y + 28f, tz = bz, ry = heroYaw), whiteConc))
                // Senate Dome (closed downward hemisphere)
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(10.5f, 14, 8), tx = bx - sHero.tx * 20f, ty = sHero.y + 4.5f, tz = bz - sHero.tz * 20f, sy = 0.52f), whiteConc))
                // Chamber of Deputies Bowl (inverted upward dish)
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(12f, 4.6f, 5.8f, 14), tx = bx + sHero.tx * 22f, ty = sHero.y + 7.2f, tz = bz + sHero.tz * 22f), whiteConc))
            }
        }
        // 3. Iconic Ponte JK: THREE sweeping asymmetric white diagonal steel arches over Lago Paranoá (prog ~ 0.74)
        if (abs(progMid - 0.74f) < 0.08f) {
            for (ai in -1..1) {
                val archS = samples[(startIdx + (endIdx - startIdx) / 2 + ai * 8).coerceIn(0, n - 1)]
                val aYaw = atan2(archS.tx, archS.tz) + (if (ai % 2 == 0) 0.42f else -0.42f)
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createTorus(halfW + 17f, 1.55f, 8, 30),
                            tx = archS.x, ty = archS.y - 3.0f, tz = archS.z, ry = aYaw
                        ),
                        whiteConc
                    )
                )
                emissives.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createTorus(halfW + 17f, 0.36f, 6, 30),
                            tx = archS.x, ty = archS.y - 3.0f, tz = archS.z, ry = aYaw
                        ),
                        brasiliaGold
                    )
                )
            }
        }
    }

    fun buildBrasiliaHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(1960)
        // Wide low Planalto Central golden-green cerrado ridges + soft monumental white skyline clusters
        for (i in 0 until 26) {
            val az = i * (360f / 26f)
            val dist = 108f + (i % 3) * 4f
            val h = 7f + rng.nextFloat() * 8f
            val r = 20f + rng.nextFloat() * 8f
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createSphere(r, 8, 5),
                        tx = WorldBuilderHelpers.polarX(az, dist),
                        ty = hY + h * 0.22f,
                        tz = WorldBuilderHelpers.polarZ(az, dist),
                        sy = h / r
                    ),
                    if (i % 2 == 0) 0xFF9A7B4F.toInt() else 0xFF5D8A55.toInt()
                )
            )
            if (i % 4 == 0) {
                for (b in 0..2) {
                    val baz = az + (b - 1) * 2.0f
                    val bh = 3.5f + rng.nextFloat() * 5.0f
                    parts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(2.4f, bh, 2.0f),
                                tx = WorldBuilderHelpers.polarX(baz, 102f),
                                ty = hY + bh * 0.48f,
                                tz = WorldBuilderHelpers.polarZ(baz, 102f),
                                ry = -baz * (PI.toFloat() / 180f)
                            ),
                            0xFFF8FAFC.toInt()
                        )
                    )
                }
            }
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }
}
