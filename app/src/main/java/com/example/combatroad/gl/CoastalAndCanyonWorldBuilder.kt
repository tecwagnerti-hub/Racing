package com.example.combatroad.gl

import com.example.combatroad.model.TrackSample
import com.example.combatroad.model.TrackSpec
import kotlin.math.*
import kotlin.random.Random

/**
 * Rich layered low-poly builders inspired by the Ipanema / RioWorldBuilder architectural standard for:
 *  - Monte Carlo Costa (`TrackTheme.COASTAL`)
 *  - Laguna Seca Canyon (`TrackTheme.CANYON`)
 *  - Via Costeira & Ponte Navarro (`TrackTheme.NATAL_BRIDGE`)
 */
object CoastalAndCanyonWorldBuilder {

    // =========================================================================
    // 1. MONTE CARLO COSTA (TrackTheme.COASTAL)
    // =========================================================================
    fun appendMonteCarloChunk(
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
        val cream = 0xFFFEF3C7.toInt()
        val peach = 0xFFFED7AA.toInt()
        val terracotta = 0xFFC2410C.toInt()
        val sandstone = 0xFFE7D3B7.toInt()
        val marble = 0xFFF1F5F9.toInt()
        val slateBlue = 0xFF334155.toInt()
        val hedgeGreen = 0xFF15803D.toInt()
        val lampWarm = 0xFFFEF08A.toInt()

        // Continuous lateral promenade, marina sea wall, Mediterranean hillside terrace & turquoise bay
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            if (WorldBuilderHelpers.isInZones(i / denom, spec.tunnelZones) || WorldBuilderHelpers.isInZones(((i + 1) % n) / denom, spec.tunnelZones)) continue
            // RIGHT (-rx): Marina quay / promenade -> sea wall -> turquoise Mediterranean harbor
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 9.5f), -0.02f, -0.04f, marble, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 9.5f), -(curbOuter + 12.0f), -0.04f, -3.2f, 0xFFCBD5E1.toInt(), structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 12.0f), -(curbOuter + 110f), -3.2f, -3.6f, 0xFF0284C7.toInt(), oceanMeshes)
            // LEFT (+rx): Limestone promenade -> stepped terraced garden wall
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 8.5f, -0.02f, 0.04f, sandstone, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 8.5f, curbOuter + 16.5f, 0.04f, 3.8f, hedgeGreen, structs)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            if (WorldBuilderHelpers.isInZones(prog, spec.tunnelZones)) continue
            val yaw = atan2(s.tx, s.tz)

            // Ornamental Riviera streetlamps on both sides + harbor bollards on right
            if (i % 7 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val lx = s.x + s.rx * side * (curbOuter + 2.4f)
                    val lz = s.z + s.rz * side * (curbOuter + 2.4f)
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives, lx, s.y, lz,
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 8.2f, poleColor = 0xFF1E3A5F.toInt(), bulbColor = lampWarm
                    )
                }
            }

            // Palms & clipped Mediterranean hedges along the promenade
            if (i % 6 == 0) {
                val pxL = s.x + s.rx * (curbOuter + 6.2f)
                val pzL = s.z + s.rz * (curbOuter + 6.2f)
                if (TrackLandmarks.isPointClearOfRoad(pxL, pzL, samples, halfW + 5.2f)) {
                    if (i % 12 == 0) {
                        WorldBuilderHelpers.addPalmTree(
                            structs, pxL, s.y + 0.05f, pzL,
                            height = 6.8f + rng.nextFloat() * 2.4f,
                            leanX = s.rx * -1.1f, leanZ = s.rz * -1.1f, rng = rng
                        )
                    } else {
                        WorldBuilderHelpers.addCypressTree(structs, pxL, s.y + 0.05f, pzL, 8.5f + rng.nextFloat() * 2.5f)
                    }
                }
                // Harbourfront umbrellas / Riviera cafe kiosks near harbor zone (prog > 0.65 or < 0.25)
                if (i % 18 == 0 && (prog < 0.28f || prog > 0.66f)) {
                    val ux = s.x - s.rx * (curbOuter + 5.8f)
                    val uz = s.z - s.rz * (curbOuter + 5.8f)
                    if (TrackLandmarks.isPointClearOfRoad(ux, uz, samples, halfW + 4.8f)) {
                        WorldBuilderHelpers.addBeachUmbrella(
                            structs, ux, s.y + 0.04f, uz,
                            if ((i / 18) % 2 == 0) 0xFFDC2626.toInt() else 0xFF0EA5E9.toInt()
                        )
                    }
                }
            }

            // Tiered Monaco hillside villas & Belle Époque hotels on LEFT (+rx)
            if (i % 8 == 0) {
                val vw = 12f + rng.nextFloat() * 7f
                val vd = 12f + rng.nextFloat() * 6f
                val distL = halfW + 27f + rng.nextFloat() * 8f
                val vx = s.x + s.rx * distL
                val vz = s.z + s.rz * distL
                if (TrackLandmarks.isPointClearOfRoad(vx, vz, samples, halfW + max(vw, vd) * 0.7f + 7f)) {
                    val vh = when {
                        prog < 0.35f -> 18f + rng.nextFloat() * 22f // Casino luxury hotels
                        prog < 0.68f -> 12f + rng.nextFloat() * 14f // Cliffside terraced villas
                        else -> 16f + rng.nextFloat() * 18f         // Port Hercule residences
                    }
                    val wallCol = when ((i / 8) % 3) {
                        0 -> cream; 1 -> peach; else -> 0xFFFDE68A.toInt()
                    }
                    WorldBuilderHelpers.addLayeredBuilding(
                        structs, emissives, vx, s.y + 3.2f, vz, yaw,
                        width = vw, depth = vd, height = vh,
                        wallColor = wallCol, trimColor = 0xFFFFFFFF.toInt(),
                        roofColor = terracotta, windowColor = 0xFF38BDF8.toInt(),
                        floors = (vh / 4.2f).toInt().coerceIn(3, 8),
                        pitchedRoof = true, balconies = true, glowWindows = false
                    )
                }

                // Second-row steep Principality apartment tier behind the first row
                if (i % 16 == 0) {
                    val bw = 15f + rng.nextFloat() * 8f
                    val bx = s.x + s.rx * (halfW + 56f + rng.nextFloat() * 14f)
                    val bz = s.z + s.rz * (halfW + 56f + rng.nextFloat() * 14f)
                    if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + bw * 0.72f + 10f)) {
                        val bh = 28f + rng.nextFloat() * 26f
                        WorldBuilderHelpers.addGlassSkyscraper(
                            buildings, structs, emissives, bx, s.y + 6.0f, bz, yaw + 0.1f,
                            w = bw, d = 14f, totalH = bh, trimColor = sandstone,
                            accentGlowColor = lampWarm, hasSpire = false
                        )
                    }
                }
            }

            // Port Hercule yachts, sailboats & wooden floating piers on RIGHT (-rx)
            if (i % 22 == 0) {
                val waterY = s.y - 3.3f
                val isSuper = (i / 22) % 2 == 0
                val yDist = curbOuter + if (isSuper) 34f else 54f
                val yx = s.x - s.rx * yDist
                val yz = s.z - s.rz * yDist
                if (TrackLandmarks.isPointClearOfRoad(yx, yz, samples, halfW + 18f)) {
                    WorldBuilderHelpers.addYachtOrSailboat(
                        structs, yx, waterY, yz, yaw + (rng.nextFloat() - 0.5f) * 0.35f,
                        scale = if (isSuper) 1.05f else 1.25f,
                        sailColor = if ((i / 22) % 3 == 0) 0xFFFEF08A.toInt() else 0xFFFFFFFF.toInt(),
                        hullColor = 0xFFF8FAFC.toInt(),
                        isSuperYacht = isSuper
                    )
                    if (isSuper) {
                        // Marina wooden jetty extending out toward yacht
                        structs.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createBox(18f, 0.7f, 3.2f),
                                    tx = s.x - s.rx * (curbOuter + 19.5f), ty = s.y - 2.6f, tz = s.z - s.rz * (curbOuter + 19.5f), ry = yaw
                                ),
                                0xFF92400E.toInt()
                            )
                        )
                    }
                }
            }

            // Sainte-Dévote & Monaco Grand Prix overhead banners
            if (i % 48 == 0 && i > 6 && i < n - 6) {
                WorldBuilderHelpers.addArchGantry(
                    structs, emissives, s, halfW, height = 10.6f,
                    pillarColor = slateBlue, beamColor = 0xFFDC2626.toInt(), glowColor = 0xFFFFFFFF.toInt()
                )
            }
        }

        // Hero Landmark: Grand Casino de Monte-Carlo palace + manicured plaza on opening chunk
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (startIdx == 0) {
            val cx = sHero.x + sHero.rx * (halfW + 42f)
            val cz = sHero.z + sHero.rz * (halfW + 42f)
            if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 24f)) {
                val baseY = sHero.y + 0.5f
                // Stepped Beaux-Arts base terrace & palace facade
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(26f, 3.2f, 44f), tx = cx, ty = baseY + 1.6f, tz = cz, ry = heroYaw), sandstone))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(22f, 14f, 38f), tx = cx, ty = baseY + 10.2f, tz = cz, ry = heroYaw), cream))
                // Verdigris copper central dome & twin golden-capped side bell towers
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(9.2f, 12, 8), tx = cx, ty = baseY + 19.5f, tz = cz, sy = 0.72f), 0xFF0D9488.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(23.2f, 1.3f, 39.2f), tx = cx, ty = baseY + 17.5f, tz = cz, ry = heroYaw), 0xFFD97706.toInt()))
                for (endSign in floatArrayOf(-1f, 1f)) {
                    val tx = cx + sHero.tx * endSign * 16f
                    val tz = cz + sHero.tz * endSign * 16f
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(8f, 19f, 8f), tx = tx, ty = baseY + 11.5f, tz = tz, ry = heroYaw), cream))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(4.6f, 10, 6), tx = tx, ty = baseY + 22f, tz = tz), 0xFF0F766E.toInt()))
                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(1.4f, 8, 6), tx = tx, ty = baseY + 26.8f, tz = tz), lampWarm))
                }
                // Warm colonnade entrance glow
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.2f, 4.5f, 18f), tx = cx - sHero.rx * 11.2f, ty = baseY + 6.2f, tz = cz - sHero.rz * 11.2f, ry = heroYaw), 0xFFFDE68A.toInt()))
            }
        }
        // Cliffside limestone fortress bastion near tunnel exit (prog ~ 0.68)
        if (abs(progMid - 0.68f) < 0.06f) {
            val fx = sHero.x + sHero.rx * (halfW + 36f)
            val fz = sHero.z + sHero.rz * (halfW + 36f)
            if (TrackLandmarks.isPointClearOfRoad(fx, fz, samples, halfW + 22f)) {
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(24f, 26f, 28f, 0.72f, 0.85f), tx = fx, ty = sHero.y + 8f, tz = fz, ry = heroYaw), 0xFF94A3B8.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(18f, 8f, 22f), tx = fx, ty = sHero.y + 24f, tz = fz, ry = heroYaw), cream))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(19f, 3.2f, 23f, 0.5f, 0.85f), tx = fx, ty = sHero.y + 29.5f, tz = fz, ry = heroYaw), terracotta))
            }
        }
    }

    fun buildMonteCarloHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(3777)
        // 360° Maritime Alps limestone ridges behind Monaco + soft Mediterranean cape silhouettes over sea
        for (i in 0 until 28) {
            val az = i * (360f / 28f)
            val isSeaSide = az in 180f..340f
            val dist = if (isSeaSide) 114f else 102f + (i % 3) * 4f
            val h = if (isSeaSide) 4.2f + rng.nextFloat() * 6.5f else 14f + rng.nextFloat() * 20f
            val r = if (isSeaSide) 18f + rng.nextFloat() * 10f else 14f + rng.nextFloat() * 8f
            val col = when {
                isSeaSide -> if (i % 2 == 0) 0xFF5FA8B8.toInt() else 0xFF70BAC9.toInt()
                i % 3 == 0 -> 0xFF6B8E7A.toInt()
                i % 3 == 1 -> 0xFF839C89.toInt()
                else -> 0xFF94A3B8.toInt()
            }
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r, h, 7),
                        tx = WorldBuilderHelpers.polarX(az, dist),
                        ty = hY + h * 0.42f,
                        tz = WorldBuilderHelpers.polarZ(az, dist)
                    ),
                    col
                )
            )
            // Tiny cream coastal hillside town clusters perched along the Riviera ridge
            if (!isSeaSide && i % 2 == 0) {
                for (b in 0..2) {
                    val baz = az + (b - 1) * 2.4f
                    val bh = 2.6f + rng.nextFloat() * 3.8f
                    parts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(2.2f, bh, 2.0f),
                                tx = WorldBuilderHelpers.polarX(baz, 98f),
                                ty = hY + bh * 0.5f,
                                tz = WorldBuilderHelpers.polarZ(baz, 98f),
                                ry = -baz * (PI.toFloat() / 180f)
                            ),
                            if (b == 1) 0xFFFDE68A.toInt() else 0xFFFEF3C7.toInt()
                        )
                    )
                }
            }
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    // =========================================================================
    // 2. LAGUNA SECA CANYON (TrackTheme.CANYON)
    // =========================================================================
    fun appendCanyonChunk(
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
        val sandLight = 0xFFD97706.toInt()
        val mesaLow = 0xFF7C2D12.toInt()
        val mesaMid = 0xFFB45309.toInt()
        val mesaCap = 0xFFEA580C.toInt()
        val cactusCol = 0xFF166534.toInt()
        val steelDark = 0xFF1E293B.toInt()
        val amberGlow = 0xFFF59E0B.toInt()

        // Continuous golden desert runoff gravel aprons & embankment slopes flanking BOTH sides
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 12f, -0.02f, -0.35f, 0xFFD69E52.toInt(), structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 12f, curbOuter + 28f, -0.35f, 2.2f, 0xFFC2722B.toInt(), structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 12f), -0.02f, -0.35f, 0xFFD69E52.toInt(), structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 12f), -(curbOuter + 28f), -0.35f, 2.2f, 0xFFC2722B.toInt(), structs)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            val yaw = atan2(s.tx, s.tz)

            // Desert solar lighting poles & sponsor boards along pit/corkscrew sections
            if (i % 9 == 0) {
                val side = if ((i / 9) % 2 == 0) 1f else -1f
                val lx = s.x + s.rx * side * (curbOuter + 3.2f)
                val lz = s.z + s.rz * side * (curbOuter + 3.2f)
                WorldBuilderHelpers.addStreetLamp(
                    structs, emissives, lx, s.y - 0.1f, lz,
                    inwardX = -s.rx * side, inwardZ = -s.rz * side,
                    height = 8.8f, poleColor = steelDark, bulbColor = 0xFFFDBA74.toInt()
                )
            }

            // Tire wall clusters outside sharp corners (red/yellow/black racing barriers)
            if (i % 4 == 0 && (prog in 0.10f..0.28f || prog in 0.48f..0.68f)) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val tx = s.x + s.rx * side * (curbOuter + 2.1f)
                    val tz = s.z + s.rz * side * (curbOuter + 2.1f)
                    structs.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(1.4f, 1.35f, 4.6f),
                                tx = tx, ty = s.y + 0.65f, tz = tz, ry = yaw
                            ),
                            if ((i / 4) % 2 == 0) 0xFFDC2626.toInt() else 0xFFFACC15.toInt()
                        )
                    )
                }
            }

            // Layered red-rock canyon mesas & Joshua/saguaro desert flora
            for (side in floatArrayOf(-1f, 1f)) {
                if (i % 10 == 0) {
                    val r = 11f + rng.nextFloat() * 8f
                    val dist = halfW + 36f + rng.nextFloat() * 20f
                    val mx = s.x + s.rx * side * dist
                    val mz = s.z + s.rz * side * dist
                    if (TrackLandmarks.isPointClearOfRoad(mx, mz, samples, halfW + r + 10f)) {
                        val mH = 20f + rng.nextFloat() * 34f
                        WorldBuilderHelpers.addStratifiedMesa(
                            structs, mx, s.y - 2.0f, mz, r, mH,
                            lowColor = mesaLow, midColor = mesaMid, capColor = mesaCap, yaw = yaw + rng.nextFloat()
                        )
                    }
                } else if (i % 5 == 0) {
                    val dist = halfW + 15f + rng.nextFloat() * 14f
                    val cx = s.x + s.rx * side * dist
                    val cz = s.z + s.rz * side * dist
                    if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 8.5f)) {
                        if ((i + (if (side > 0) 1 else 0)) % 3 == 0) {
                            // Saguaro cactus with twin upward arms
                            val h = 4.2f + rng.nextFloat() * 2.2f
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.36f, h), tx = cx, ty = s.y + h * 0.5f, tz = cz), cactusCol))
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.24f, 1.8f), tx = cx + 0.72f, ty = s.y + h * 0.55f, tz = cz), cactusCol))
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.24f, 1.4f), tx = cx - 0.68f, ty = s.y + h * 0.42f, tz = cz), cactusCol))
                        } else {
                            // Desert sandstone boulder cluster
                            val br = 1.6f + rng.nextFloat() * 2.4f
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createIcosahedron(br), tx = cx, ty = s.y + br * 0.4f, tz = cz, sy = 0.72f), sandLight))
                        }
                    }
                }
            }

            // California paddock grandstands flanking start/finish straight (prog < 0.14 or > 0.88)
            if ((prog < 0.14f || prog > 0.88f) && i % 14 == 0) {
                val gx = s.x - s.rx * (halfW + 24f)
                val gz = s.z - s.rz * (halfW + 24f)
                if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + 16f)) {
                    WorldBuilderHelpers.addGrandstand(
                        structs, emissives, gx, s.y - 0.1f, gz, yaw,
                        length = 26f, depth = 11f, tiers = 5,
                        seatPrimary = 0xFF78350F.toInt(), seatSecondary = amberGlow,
                        roofColor = 0xFFF8FAFC.toInt(), frameColor = steelDark, faceSign = -1f
                    )
                }
            }
        }

        // Hero Landmarks
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (startIdx == 0) {
            val px = sHero.x + sHero.rx * (halfW + 26f)
            val pz = sHero.z + sHero.rz * (halfW + 26f)
            if (TrackLandmarks.isPointClearOfRoad(px, pz, samples, halfW + 18f)) {
                WorldBuilderHelpers.addPitBuilding(
                    structs, buildings, emissives, px, sHero.y, pz, heroYaw,
                    length = 54f, wallColor = 0xFF451A03.toInt(), accentColor = amberGlow
                )
            }
        }
        // Iconic Corkscrew steel ring bridge gantry + desert radar observation tower (prog ~ 0.52)
        if (abs(progMid - 0.52f) < 0.06f) {
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(halfW + 7.2f, 1.15f, 8, 24), tx = sHero.x, ty = sHero.y + 1.2f, tz = sHero.z, ry = heroYaw), amberGlow))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(halfW + 7.8f, 1.75f, 8, 24), tx = sHero.x, ty = sHero.y + 1.2f, tz = sHero.z, ry = heroYaw), steelDark))
            val ox = sHero.x + sHero.rx * (halfW + 24f)
            val oz = sHero.z + sHero.rz * (halfW + 24f)
            if (TrackLandmarks.isPointClearOfRoad(ox, oz, samples, halfW + 14f)) {
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(9f, 22f, 9f, 0.65f, 0.95f), tx = ox, ty = sHero.y + 11f, tz = oz, ry = heroYaw), 0xFF78350F.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(14f, 4.5f, 14f), tx = ox, ty = sHero.y + 23.5f, tz = oz, ry = heroYaw), steelDark))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(14.6f, 1.6f, 14.6f), tx = ox, ty = sHero.y + 23.8f, tz = oz, ry = heroYaw), amberGlow))
            }
        }
    }

    fun buildCanyonHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.4f
        val rng = Random(4411)
        // Monument Valley style stratified flat-top red mesas ringing all 360°
        for (i in 0 until 26) {
            val az = i * (360f / 26f)
            val dist = 104f + (i % 3) * 5f
            val h = 11f + rng.nextFloat() * 19f
            val r = 10f + rng.nextFloat() * 9f
            val x = WorldBuilderHelpers.polarX(az, dist)
            val z = WorldBuilderHelpers.polarZ(az, dist)
            WorldBuilderHelpers.addStratifiedMesa(
                parts, x, hY, z, r, h,
                lowColor = 0xFF7C2D12.toInt(),
                midColor = 0xFFB45309.toInt(),
                capColor = if (i % 2 == 0) 0xFFEA580C.toInt() else 0xFFD97706.toInt(),
                yaw = az * (PI.toFloat() / 180f)
            )
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    // =========================================================================
    // 3. VIA COSTEIRA & PONTE NAVARRO (TrackTheme.NATAL_BRIDGE)
    // =========================================================================
    fun appendNatalChunk(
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
        val boardwalk = 0xFFE2E8F0.toInt()
        val duneGold = 0xFFE6C27A.toInt()
        val duneShade = 0xFFD4A359.toInt()
        val cyanGlow = 0xFF22D3EE.toInt()
        val pylonWhite = 0xFFF1F5F9.toInt()

        // Continuous lateral coastal promenade, golden beach, dunes & Potengi river / Atlantic ocean
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[min(n - 1, i + 1)]
            if (WorldBuilderHelpers.isInZones(i / denom, spec.viaductZones)) continue
            // RIGHT (-rx): Coastal boardwalk -> golden sand beach -> turquoise ocean
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 7.5f), -0.02f, -0.05f, boardwalk, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 7.5f), -(curbOuter + 28f), -0.05f, -2.4f, duneGold, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 28f), -(curbOuter + 120f), -2.4f, -2.8f, 0xFF0284C7.toInt(), oceanMeshes)
            // LEFT (+rx): Tropical curb walk -> sweeping Morro do Careca style sand dunes
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 7.0f, -0.02f, 0.04f, boardwalk, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 7.0f, curbOuter + 36f, 0.04f, 6.2f, duneShade, structs)
        }

        val riverFloorY = -2.2f
        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            val yaw = atan2(s.tx, s.tz)

            // Under the long Ponte Newton Navarro bridge viaduct, render wide river water + tall white piers
            if (WorldBuilderHelpers.isInZones(prog, spec.viaductZones)) {
                if (i < n - 1) {
                    val b = samples[i + 1]
                    val flatA = s.copy(y = riverFloorY)
                    val flatB = b.copy(y = riverFloorY)
                    WorldBuilderHelpers.appendLateralQuad(flatA, flatB, -160f, 160f, 0f, 0f, 0xFF0369A1.toInt(), oceanMeshes)
                }
                if (i % 10 == 0) {
                    WorldBuilderHelpers.addViaductPier(
                        structs, s, halfW, riverFloorY,
                        stoneColor = 0xFFCBD5E1.toInt(), trimColor = 0xFF94A3B8.toInt()
                    )
                }
                if (i % 8 == 0) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        WorldBuilderHelpers.addStreetLamp(
                            structs, emissives,
                            s.x + s.rx * side * (halfW + 1.8f), s.y, s.z + s.rz * side * (halfW + 1.8f),
                            inwardX = -s.rx * side, inwardZ = -s.rz * side,
                            height = 7.6f, poleColor = 0xFFE2E8F0.toInt(), bulbColor = cyanGlow
                        )
                    }
                }
                continue
            }

            // Via Costeira boardwalk lamps, coconut palms, beach kiosks & colorful umbrellas
            if (i % 8 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 2.5f), s.y, s.z + s.rz * side * (curbOuter + 2.5f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 8.4f, poleColor = 0xFF0E7490.toInt(), bulbColor = 0xFFFEF08A.toInt()
                    )
                }
            }

            if (i % 6 == 0) {
                val pxL = s.x + s.rx * (curbOuter + 6.5f)
                val pzL = s.z + s.rz * (curbOuter + 6.5f)
                if (TrackLandmarks.isPointClearOfRoad(pxL, pzL, samples, halfW + 5.5f)) {
                    WorldBuilderHelpers.addPalmTree(
                        structs, pxL, s.y + 0.05f, pzL,
                        height = 7.4f + rng.nextFloat() * 2.8f,
                        leanX = s.rx * -1.4f, leanZ = s.rz * -1.4f, rng = rng
                    )
                }
                val pxR = s.x - s.rx * (curbOuter + 6.8f)
                val pzR = s.z - s.rz * (curbOuter + 6.8f)
                if (TrackLandmarks.isPointClearOfRoad(pxR, pzR, samples, halfW + 5.5f) && i % 12 == 0) {
                    WorldBuilderHelpers.addPalmTree(
                        structs, pxR, s.y - 0.1f, pzR,
                        height = 6.8f + rng.nextFloat() * 2.5f,
                        leanX = s.rx * 1.3f, leanZ = s.rz * 1.3f, rng = rng
                    )
                }
            }

            // Beach umbrellas & tropical thatched kiosks on RIGHT beach side
            if (i % 14 == 0) {
                val ux = s.x - s.rx * (curbOuter + 14f)
                val uz = s.z - s.rz * (curbOuter + 14f)
                if (TrackLandmarks.isPointClearOfRoad(ux, uz, samples, halfW + 8f)) {
                    WorldBuilderHelpers.addBeachUmbrella(
                        structs, ux, s.y - 0.9f, uz,
                        when ((i / 14) % 3) { 0 -> 0xFF06B6D4.toInt(); 1 -> 0xFFFACC15.toInt(); else -> 0xFFEF4444.toInt() }
                    )
                }
            }

            // Sculpted golden sand dunes + luxury Via Costeira beachfront resorts (LEFT +rx)
            if (i % 16 == 0) {
                val rx = s.x + s.rx * (halfW + 34f)
                val rz = s.z + s.rz * (halfW + 34f)
                if (TrackLandmarks.isPointClearOfRoad(rx, rz, samples, halfW + 20f)) {
                    if (prog < 0.45f) {
                        WorldBuilderHelpers.addLayeredBuilding(
                            structs, emissives, rx, s.y + 1.2f, rz, yaw,
                            width = 16f, depth = 24f, height = 18f + rng.nextFloat() * 14f,
                            wallColor = 0xFFF8FAFC.toInt(), trimColor = 0xFF0284C7.toInt(),
                            roofColor = 0xFF0E7490.toInt(), windowColor = 0xFF38BDF8.toInt(),
                            floors = 6, pitchedRoof = false, balconies = true
                        )
                    } else {
                        // Rolling coastal dune mound topped with tropical shrubs
                        structs.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createSphere(20f, 10, 7),
                                    tx = rx, ty = s.y - 1.0f, tz = rz, sy = 0.48f
                                ),
                                duneGold
                            )
                        )
                    }
                }
            }

            // Coastal sailboats on ocean side
            if (i % 26 == 0) {
                val bx = s.x - s.rx * (curbOuter + 56f)
                val bz = s.z - s.rz * (curbOuter + 56f)
                if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 22f)) {
                    WorldBuilderHelpers.addYachtOrSailboat(
                        structs, bx, s.y - 2.6f, bz, yaw + 0.3f, scale = 1.25f,
                        sailColor = if ((i / 26) % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFFDE047.toInt(),
                        hullColor = 0xFFF8FAFC.toInt(), isSuperYacht = false
                    )
                }
            }
        }

        // Hero Landmark: Iconic Ponte Newton Navarro twin towering cable-stayed A-pylons + fanning stays!
        val progMid = ((startIdx + endIdx) * 0.5f) / denom
        val sHero = samples[(startIdx + endIdx) / 2]
        val heroYaw = atan2(sHero.tx, sHero.tz)
        if (abs(progMid - 0.62f) < 0.06f) {
            for (side in floatArrayOf(-1f, 1f)) {
                val px = sHero.x + sHero.rx * side * (halfW + 3.8f)
                val pz = sHero.z + sHero.rz * side * (halfW + 3.8f)
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(3.4f, 64f, 4.2f),
                            tx = px, ty = sHero.y + 30f, tz = pz, rz = -side * 0.14f, ry = heroYaw
                        ),
                        pylonWhite
                    )
                )
                for (cIdx in 1..6) {
                    val span = cIdx * 10.5f
                    val hTop = 55f - cIdx * 3.8f
                    val cableLen = hypot(span, hTop)
                    val pitch = atan2(span, hTop)
                    for (dirZ in floatArrayOf(-1f, 1f)) {
                        structs.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createCylinder(0.18f, 0.18f, cableLen, 6),
                                    tx = px + sHero.tx * dirZ * span * 0.5f,
                                    ty = sHero.y + hTop * 0.5f,
                                    tz = pz + sHero.tz * dirZ * span * 0.5f,
                                    ry = heroYaw, rx = dirZ * pitch
                                ),
                                0xFFCBD5E1.toInt()
                            )
                        )
                    }
                }
            }
            // Cross-beams + glowing turquoise architectural crown
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(halfW * 2f + 10f, 3.2f, 4.0f), tx = sHero.x, ty = sHero.y + 58f, tz = sHero.z, ry = heroYaw), pylonWhite))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(halfW * 2f + 10.6f, 1.4f, 4.5f), tx = sHero.x, ty = sHero.y + 58f, tz = sHero.z, ry = heroYaw), cyanGlow))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(halfW * 2f + 13f, 2.4f, 3.6f), tx = sHero.x, ty = sHero.y + 38f, tz = sHero.z, ry = heroYaw), pylonWhite))
        }
    }

    fun buildNatalHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(8400)
        // Sweeping coastal dune ridges (Morro do Careca silhouette) + distant sea horizon islands
        for (i in 0 until 26) {
            val az = i * (360f / 26f)
            val isOcean = az in 175f..350f
            val dist = if (isOcean) 115f else 104f
            val h = if (isOcean) 3.5f + rng.nextFloat() * 4.5f else 9f + rng.nextFloat() * 14f
            val r = if (isOcean) 19f else 17f + rng.nextFloat() * 7f
            val col = when {
                isOcean -> 0xFF67B9C9.toInt()
                i % 3 == 0 -> 0xFFE6C27A.toInt()
                i % 3 == 1 -> 0xFF4CA66B.toInt()
                else -> 0xFFD4A359.toInt()
            }
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createSphere(r, 8, 5),
                        tx = WorldBuilderHelpers.polarX(az, dist),
                        ty = hY + h * 0.25f,
                        tz = WorldBuilderHelpers.polarZ(az, dist),
                        sy = h / r
                    ),
                    col
                )
            )
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }
}
