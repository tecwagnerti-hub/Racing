package com.example.combatroad.gl

import com.example.combatroad.model.TrackSample
import com.example.combatroad.model.TrackSpec
import kotlin.math.*
import kotlin.random.Random

/**
 * Faithful low-poly 3D world builder for **Orla de Santos Out Run '86** (Santos, SP):
 * Westbound-to-Eastbound route along Av. Presidente Wilson -> Av. Vicente de Carvalho ->
 * Av. Bartolomeu de Gusmão (~5.3 km point-to-point beachfront run).
 *
 * Coordinate convention:
 *   +s.rx, +s.rz  ==  SCREEN LEFT  (Red Ciclovia, Portuguese Calçadão, Guinness Jardim da Orla, Pastel Skyline)
 *   -s.rx, -s.rz  ==  SCREEN RIGHT (Golden Beach Sand, Surf Foam, Sunset Ocean, Emissário Pier, Ilha Urubuqueçaba)
 */
object SantosOutRunWorldBuilder {

    private var canalBridgesBuilt = HashSet<Int>()
    private var landmarksBuilt = HashSet<String>()

    fun resetSceneState() {
        canalBridgesBuilt.clear()
        landmarksBuilt.clear()
    }

    fun appendSantosOutRunChunk(
        spec: TrackSpec,
        samples: List<TrackSample>,
        startIdx: Int,
        endIdx: Int,
        halfW: Float,
        rng: Random,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        buildings: MutableList<MeshData>,
        copaWalks: MutableList<MeshData>,
        oceanMeshes: MutableList<MeshData>
    ) {
        val n = samples.size
        if (n < 4) return
        val curbOuter = halfW + 1.45f

        // 1. Continuous authentic Santos beachfront cross-section ribbons
        val sandGold = 0xFFE8BE78.toInt()
        val wetSand = 0xFFC59B62.toInt()
        val foamWhite = 0xFFFDE6D2.toInt() // warm sunset-tinted surf foam
        val oceanNear = 0xFF146496.toInt()
        val oceanDeep = 0xFF1F2F6B.toInt()
        val oceanSunset = 0xFF43307A.toInt()
        val cicloviaRed = 0xFFCC2936.toInt()
        val calcadaoStone = 0xFFE3DFD3.toInt()
        val gardenGreen = 0xFF1E8E42.toInt()
        val gardenAlt = 0xFF28A44E.toInt()
        val cityPlinth = 0xFF6B6573.toInt()

        val flowerPalette = intArrayOf(
            0xFFFF2E88.toInt(),
            0xFFFACC15.toInt(),
            0xFFEC4899.toInt(),
            0xFFF97316.toInt(),
            0xFFA855F7.toInt()
        )

        for (i in startIdx until endIdx) {
            if (i + 1 >= n) break
            val a = samples[i]
            val b = samples[i + 1]
            val prog = i.toFloat() / max(1, n - 1)

            // === SCREEN LEFT (+s.rx): Ciclovia -> Calçadão -> Guinness Jardim da Orla -> City Block ===
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 3.4f, 0.08f, 0.08f, cicloviaRed, structs)
            // Subtle crisp white center dashed line hint on ciclovia
            if (i % 3 == 0) {
                WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 1.55f, curbOuter + 1.85f, 0.11f, 0.11f, 0xFFF8FAFC.toInt(), structs)
            }
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 3.4f, curbOuter + 7.2f, 0.12f, 0.12f, calcadaoStone, copaWalks)
            val lawnCol = if ((i / 6) % 2 == 0) gardenGreen else gardenAlt
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 7.2f, curbOuter + 24.5f, 0.16f, 0.20f, lawnCol, structs)
            // Famous Santos colorful floral strips inside the Jardim da Orla!
            if (i % 4 in 0..1) {
                val flCol = flowerPalette[(i / 4) % flowerPalette.size]
                WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 10.2f, curbOuter + 12.6f, 0.24f, 0.26f, flCol, structs)
                WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 17.5f, curbOuter + 19.8f, 0.25f, 0.27f, flowerPalette[((i / 4) + 2) % flowerPalette.size], structs)
            }
            // Inner city avenue pavement extending behind skyline
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 24.5f, curbOuter + 115f, 0.12f, 0.25f, cityPlinth, structs)

            // === SCREEN RIGHT (-s.rx): Promenade -> Golden Beach -> Surf Foam -> Sunset Atlantic ===
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 4.2f), 0.10f, 0.08f, calcadaoStone, copaWalks)
            // Beach seawall step lip
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 4.2f), -(curbOuter + 5.0f), 0.08f, -0.85f, 0xFFCBD5E1.toInt(), structs)
            // Wide iconic Santos beach sand (famous wide flat sands of José Menino / Gonzaga / Boqueirão!)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 5.0f), -(curbOuter + 44f), -0.85f, -1.65f, sandGold, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 44f), -(curbOuter + 54f), -1.65f, -2.05f, wetSand, structs)
            // Warm sunset surf foam waves
            val waveOsc = sin(i * 0.65f) * 1.6f
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 54f + waveOsc), -(curbOuter + 59f + waveOsc), -2.00f, -2.04f, foamWhite, oceanMeshes)
            // Shimmering layered Out Run ocean fading from teal-blue to deep indigo-violet toward sunset
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 59f), -(curbOuter + 125f), -2.06f, -2.20f, oceanNear, oceanMeshes)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 125f), -(curbOuter + 240f), -2.20f, -2.35f, oceanDeep, oceanMeshes)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 240f), -(curbOuter + 420f), -2.35f, -2.55f, oceanSunset, oceanMeshes)

            // 2. Iconic beachfront palm colonnade & glowing retro Out Run streetlamps
            if (i % 5 == 0) {
                val palmLatL = curbOuter + 15.2f + (rng.nextFloat() - 0.5f) * 2.2f
                val pxL = a.x + a.rx * palmLatL
                val pzL = a.z + a.rz * palmLatL
                if (TrackLandmarks.isPointClearOfRoad(pxL, pzL, samples, halfW + 7f)) {
                    WorldBuilderHelpers.addPalmTree(
                        structs, pxL, a.y + 0.16f, pzL,
                        height = 10.5f + rng.nextFloat() * 4.5f,
                        leanX = a.rx * -1.4f + (rng.nextFloat() - 0.5f) * 1.0f,
                        leanZ = a.rz * -1.4f + (rng.nextFloat() - 0.5f) * 1.0f,
                        rng = rng
                    )
                }
            }
            if (i % 7 == 2) {
                val palmLatR = -(curbOuter + 9.0f + rng.nextFloat() * 8.5f)
                val pxR = a.x + a.rx * palmLatR
                val pzR = a.z + a.rz * palmLatR
                if (TrackLandmarks.isPointClearOfRoad(pxR, pzR, samples, halfW + 6f)) {
                    WorldBuilderHelpers.addPalmTree(
                        structs, pxR, a.y - 0.90f, pzR,
                        height = 11.2f + rng.nextFloat() * 4.8f,
                        leanX = -a.rx * 1.8f,
                        leanZ = -a.rz * 1.8f,
                        rng = rng
                    )
                }
            }
            if (i % 6 == 0) {
                // Retro beachfront lamps with warm golden-pink glow on both edges
                val lxL = a.x + a.rx * (curbOuter + 3.0f)
                val lzL = a.z + a.rz * (curbOuter + 3.0f)
                WorldBuilderHelpers.addStreetLamp(
                    structs, emissives, lxL, a.y + 0.08f, lzL,
                    inwardX = -a.rx, inwardZ = -a.rz,
                    height = 8.6f, poleColor = 0xFF334155.toInt(), bulbColor = 0xFFFFD166.toInt()
                )
                val lxR = a.x - a.rx * (curbOuter + 2.6f)
                val lzR = a.z - a.rz * (curbOuter + 2.6f)
                WorldBuilderHelpers.addStreetLamp(
                    structs, emissives, lxR, a.y + 0.08f, lzR,
                    inwardX = a.rx, inwardZ = a.rz,
                    height = 8.2f, poleColor = 0xFF334155.toInt(), bulbColor = 0xFFFF7A9E.toInt()
                )
            }

            // 3. Beach kiosks & vibrant umbrellas along the golden sand
            if (i % 9 == 4 && prog in 0.08f..0.90f) {
                val uLat = -(curbOuter + 18f + rng.nextFloat() * 18f)
                val ux = a.x + a.rx * uLat
                val uz = a.z + a.rz * uLat
                val umbColors = intArrayOf(0xFFFF2E88.toInt(), 0xFF00E5FF.toInt(), 0xFFFACC15.toInt(), 0xFFFF6B6B.toInt(), 0xFF34D399.toInt())
                WorldBuilderHelpers.addBeachUmbrella(structs, ux, a.y - 1.15f, uz, umbColors[rng.nextInt(umbColors.size)])
                WorldBuilderHelpers.addBeachUmbrella(structs, ux + a.tx * 5.2f, a.y - 1.15f, uz + a.tz * 5.2f, umbColors[rng.nextInt(umbColors.size)])
            }
            if (i % 24 == 10 && prog in 0.14f..0.88f) {
                val kx = a.x - a.rx * (curbOuter + 7.5f)
                val kz = a.z - a.rz * (curbOuter + 7.5f)
                addBeachKiosk(structs, emissives, kx, a.y - 0.85f, kz, atan2(a.tx, a.tz), rng.nextBoolean())
            }

            // 4. Pastel mid-century Santos skyline along LEFT (+s.rx) — with famous tilted buildings at Boqueirão/Embaré!
            if (i % 10 == 0) {
                val yaw = atan2(a.tx, a.tz)
                val bDist = curbOuter + 36f + rng.nextFloat() * 18f
                val bx = a.x + a.rx * bDist
                val bz = a.z + a.rz * bDist
                if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 28f)) {
                    val isTiltedZone = prog in 0.56f..0.77f && (i / 10) % 2 == 0
                    val pastelWalls = intArrayOf(
                        0xFFF5E6D3.toInt(), // warm cream
                        0xFFF7C8B5.toInt(), // Out Run peach
                        0xFFB8E1E8.toInt(), // retro mint-cyan
                        0xFFE9D5E8.toInt(), // lavender dusk
                        0xFFE6EEF4.toInt(), // modernist white
                        0xFFFAD89A.toInt()  // sunset butter
                    )
                    val wallCol = pastelWalls[(i / 10) % pastelWalls.size]
                    val floors = 8 + rng.nextInt(10)
                    val h = floors * 3.1f
                    val w = 16f + rng.nextFloat() * 10f
                    val d = 14f + rng.nextFloat() * 7f
                    if (isTiltedZone) {
                        // Iconic "Prédios Tortos de Santos" (gently leaning seaside residential towers!)
                        val tilt = if ((i / 20) % 2 == 0) 0.068f else -0.058f
                        addTiltedBuilding(structs, emissives, bx, a.y + 0.1f, bz, yaw, w, d, h, wallCol, tilt)
                    } else {
                        WorldBuilderHelpers.addLayeredBuilding(
                            out = structs,
                            emissives = emissives,
                            cx = bx, baseY = a.y + 0.1f, cz = bz,
                            yaw = yaw, width = w, depth = d, height = h,
                            wallColor = wallCol,
                            trimColor = 0xFFF8FAFC.toInt(),
                            roofColor = 0xFF5D576B.toInt(),
                            windowColor = if (rng.nextFloat() < 0.45f) 0xFFFFD166.toInt() else 0xFF3A506B.toInt(),
                            floors = floors,
                            pitchedRoof = false,
                            balconies = true,
                            glowWindows = true
                        )
                    }
                }
                // Secondary skyline row for rich urban depth
                val b2Dist = curbOuter + 68f + rng.nextFloat() * 24f
                val b2x = a.x + a.rx * b2Dist
                val b2z = a.z + a.rz * b2Dist
                if (TrackLandmarks.isPointClearOfRoad(b2x, b2z, samples, halfW + 52f)) {
                    val h2 = 34f + rng.nextFloat() * 28f
                    WorldBuilderHelpers.addGlassSkyscraper(
                        buildings, structs, emissives,
                        b2x, a.y + 0.1f, b2z, yaw,
                        w = 20f + rng.nextFloat() * 8f,
                        d = 18f + rng.nextFloat() * 8f,
                        totalH = h2,
                        trimColor = 0xFF3B2F4A.toInt(),
                        accentGlowColor = if (rng.nextBoolean()) 0xFFFF2E88.toInt() else 0xFF00E5FF.toInt(),
                        hasSpire = rng.nextFloat() < 0.30f
                    )
                }
            }

            // 5. District-Specific Faithful Santos Google Maps Landmarks!
            // 5a. José Menino / Parque Roberto Mário Santini: Emissário Submarino Pier + 15m Red Tomie Ohtake Wave Sculpture
            if (prog in 0.04f..0.06f && landmarksBuilt.add("emissario")) {
                addEmissarioAndTomieOhtake(structs, emissives, a, curbOuter)
            }
            // 5b. Ilha Urubuqueçaba offshore island (between José Menino & Pompéia)
            if (prog in 0.14f..0.16f && landmarksBuilt.add("urubuquecaba")) {
                addIlhaUrubuquecaba(structs, oceanMeshes, a, curbOuter)
            }
            // 5c. Iconic Canais 1 through 6 pedestrian stone arch bridges cutting through the garden!
            val canalPositions = floatArrayOf(0.20f, 0.31f, 0.44f, 0.58f, 0.72f, 0.85f)
            for (ci in canalPositions.indices) {
                val cp = canalPositions[ci]
                if (abs(prog - cp) < 0.006f && canalBridgesBuilt.add(ci + 1)) {
                    addSantosCanal(structs, oceanMeshes, a, curbOuter, ci + 1)
                }
            }
            // 5d. Postos 1–6 (modernist white/cyan beach lifeguard towers; Posto 4 Cine Arte, Posto 5 Gibiteca)
            val postoPositions = floatArrayOf(0.18f, 0.29f, 0.41f, 0.56f, 0.70f, 0.83f)
            for (pi in postoPositions.indices) {
                val pp = postoPositions[pi]
                if (abs(prog - pp) < 0.006f && landmarksBuilt.add("posto_${pi + 1}")) {
                    addPostoDeSalvamento(structs, emissives, a, curbOuter, pi + 1)
                }
            }
            // 5e. Gonzaga / Canal 3: Concha Acústica Vicente de Carvalho & Praça das Bandeiras!
            if (prog in 0.42f..0.44f && landmarksBuilt.add("concha_acustica")) {
                addConchaAcustica(structs, emissives, a, curbOuter)
            }
            if (prog in 0.46f..0.48f && landmarksBuilt.add("praca_bandeiras")) {
                addPracaDasBandeiras(structs, emissives, a, curbOuter)
            }
            // 5f. Embaré: Twin Gothic Spires of Basílica de Santo Antônio do Embaré rising inland
            if (prog in 0.67f..0.69f && landmarksBuilt.add("basilica_embare")) {
                addBasilicaEmbare(structs, emissives, a, curbOuter)
            }
            // 5g. Ponta da Praia / Aparecida: Aquário Municipal de Santos Dome & Colonnade
            if (prog in 0.87f..0.89f && landmarksBuilt.add("aquario_santos")) {
                addAquarioMunicipal(structs, emissives, a, curbOuter)
            }
            // 5h. Distant sailboats & Port of Santos cargo ships shimmering in the ocean bay
            if (i % 34 == 16) {
                val shipLat = -(curbOuter + 145f + rng.nextFloat() * 110f)
                val sx = a.x + a.rx * shipLat
                val sz = a.z + a.rz * shipLat
                val shipYaw = atan2(a.tx, a.tz) + (rng.nextFloat() - 0.5f) * 0.5f
                if (prog > 0.72f) {
                    addCargoShip(structs, emissives, sx, a.y - 2.15f, sz, shipYaw)
                } else {
                    WorldBuilderHelpers.addYachtOrSailboat(
                        structs, sx, a.y - 2.1f, sz, shipYaw,
                        scale = 1.1f + rng.nextFloat() * 0.6f,
                        sailColor = if (rng.nextBoolean()) 0xFFFFE5B4.toInt() else 0xFFFFB4C8.toInt(),
                        isSuperYacht = rng.nextFloat() < 0.25f
                    )
                }
            }

            // 6. Retro Out Run 1986 Checkpoint / Start / Finish Arches!
            if (i == 4 || (prog in 0.495f..0.505f && landmarksBuilt.add("checkpoint_outrun"))) {
                WorldBuilderHelpers.addArchGantry(
                    structs, emissives, a, halfW, height = 12.2f,
                    pillarColor = 0xFF1F2937.toInt(),
                    beamColor = 0xFFFF2E88.toInt(),
                    glowColor = 0xFF00E5FF.toInt(),
                    bannerDepth = 2.6f
                )
            }
            if (i == n - 10) {
                WorldBuilderHelpers.addArchGantry(
                    structs, emissives, a, halfW, height = 13.8f,
                    pillarColor = 0xFF0F172A.toInt(),
                    beamColor = 0xFFFFD166.toInt(),
                    glowColor = 0xFFFF2E88.toInt(),
                    bannerDepth = 3.2f
                )
            }
        }
    }

    private fun addEmissarioAndTomieOhtake(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float
    ) {
        val yaw = atan2(s.tx, s.tz)
        val deckY = s.y + 1.4f
        val pierStart = curbOuter + 10f
        val pierLen = 185f
        val pierMidLat = -(pierStart + pierLen * 0.5f)
        val px = s.x + s.rx * pierMidLat
        val pz = s.z + s.rz * pierMidLat
        // Long concrete deck of Parque Roberto Mário Santini jutting into the sea
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(pierLen, 1.8f, 34f),
                    tx = px, ty = deckY - 0.5f, tz = pz, ry = yaw
                ),
                0xFFD6D3CD.toInt()
            )
        )
        // Concrete pilings down into the surf
        for (pi in 0..5) {
            val d = pierStart + 18f + pi * 30f
            for (zOff in floatArrayOf(-12f, 12f)) {
                val wx = s.x - s.rx * d + s.tx * zOff
                val wz = s.z - s.rz * d + s.tz * zOff
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createCylinder(1.2f, 1.4f, 6.2f, 7),
                            tx = wx, ty = deckY - 3.6f, tz = wz
                        ),
                        0xFF94A3B8.toInt()
                    )
                )
            }
            // Warm glowing pier lamp bollards
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(1.1f, 0.7f, 1.1f),
                        tx = s.x - s.rx * d + s.tx * 15.5f, ty = deckY + 1.2f, tz = s.z - s.rz * d + s.tz * 15.5f
                    ),
                    0xFFFFD166.toInt()
                )
            )
        }
        // Skatepark bowl deck + surf lookout tower near pier root
        val skX = s.x - s.rx * (pierStart + 28f)
        val skZ = s.z - s.rz * (pierStart + 28f)
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(9.5f, 8.2f, 1.6f, 10),
                    tx = skX, ty = deckY + 0.8f, tz = skZ
                ),
                0xFF64748B.toInt()
            )
        )
        // Iconic 15m Red Steel Wave Sculpture by Tomie Ohtake (Santos centenary monument!)
        val scX = s.x - s.rx * (pierStart + 74f)
        val scZ = s.z - s.rz * (pierStart + 74f)
        val redSteel = 0xFFE11D48.toInt()
        val redDark = 0xFFBE123C.toInt()
        for (ri in 0..7) {
            val t = ri / 7f
            val arcY = deckY + 1.5f + sin(t * PI.toFloat() * 0.92f) * 16.5f
            val arcR = (t - 0.5f) * 16f
            val tilt = (t - 0.5f) * 1.15f
            val wx = scX - s.rx * arcR
            val wz = scZ - s.rz * arcR
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(2.4f, 6.2f, 1.8f),
                        tx = wx, ty = arcY, tz = wz, ry = yaw, rz = tilt
                    ),
                    if (ri % 2 == 0) redSteel else redDark
                )
            )
        }
        // Soft spotlight glow washing the monument base
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(12f, 0.5f, 4.5f),
                    tx = scX, ty = deckY + 0.65f, tz = scZ, ry = yaw
                ),
                0xFFFF7A9E.toInt()
            )
        )
    }

    private fun addIlhaUrubuquecaba(
        structs: MutableList<MeshData>,
        oceanMeshes: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float
    ) {
        val ix = s.x - s.rx * (curbOuter + 145f)
        val iz = s.z - s.rz * (curbOuter + 145f)
        val wy = s.y - 2.15f
        // White surf foam collar around the island
        oceanMeshes.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(34f, 38f, 0.6f, 12),
                    tx = ix, ty = wy + 0.1f, tz = iz
                ),
                0xFFFDE6D2.toInt()
            )
        )
        // Granite rock base & lush green forested dome
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(26f, 32f, 7.5f, 10),
                    tx = ix, ty = wy + 3.5f, tz = iz
                ),
                0xFF6B6573.toInt()
            )
        )
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createSphere(22f, 9, 6),
                    tx = ix, ty = wy + 12f, tz = iz, sx = 1.25f, sy = 0.72f, sz = 0.92f
                ),
                0xFF1F7A3E.toInt()
            )
        )
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createSphere(15f, 8, 5),
                    tx = ix + 10f, ty = wy + 10f, tz = iz - 6f, sy = 0.78f
                ),
                0xFF28964C.toInt()
            )
        )
    }

    private fun addSantosCanal(
        structs: MutableList<MeshData>,
        oceanMeshes: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float,
        canalNumber: Int
    ) {
        val yaw = atan2(s.tx, s.tz)
        val cx = s.x + s.rx * (curbOuter + 14f)
        val cz = s.z + s.rz * (curbOuter + 14f)
        // Canal water running cleanly through Jardim da Orla to beach
        oceanMeshes.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(38f, 0.35f, 8.5f),
                    tx = cx, ty = s.y - 0.15f, tz = cz, ry = yaw
                ),
                0xFF0E7490.toInt()
            )
        )
        // Concrete stone pedestrian parapet walls flanking each side of the canal
        for (side in floatArrayOf(-1f, 1f)) {
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(38f, 1.3f, 1.0f),
                        tx = cx + s.tx * side * 4.8f, ty = s.y + 0.55f, tz = cz + s.tz * side * 4.8f, ry = yaw
                    ),
                    0xFFE2E8F0.toInt()
                )
            )
        }
        // Subtle blue-white arch plaque marking the canal number visually
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(2.2f, 2.2f, 9.6f),
                    tx = s.x + s.rx * (curbOuter + 5.2f), ty = s.y + 0.85f, tz = s.z + s.rz * (curbOuter + 5.2f), ry = yaw
                ),
                if (canalNumber % 2 == 0) 0xFF0284C7.toInt() else 0xFF334155.toInt()
            )
        )
    }

    private fun addPostoDeSalvamento(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float,
        postoNumber: Int
    ) {
        val yaw = atan2(s.tx, s.tz)
        val px = s.x - s.rx * (curbOuter + 12f)
        val pz = s.z - s.rz * (curbOuter + 12f)
        val baseY = s.y - 0.8f
        // Iconic modernist white/cyan Santos beach Posto block (larger for Posto 4 Cine Arte & Posto 5 Gibiteca)
        val wide = if (postoNumber == 4 || postoNumber == 5) 14f else 9.5f
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(7.2f, 4.6f, wide),
                    tx = px, ty = baseY + 2.3f, tz = pz, ry = yaw
                ),
                0xFFF8FAFC.toInt()
            )
        )
        // Curved modernist cyan/coral awning roof
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(8.8f, 0.7f, wide + 2.0f),
                    tx = px, ty = baseY + 5.0f, tz = pz, ry = yaw
                ),
                if (postoNumber % 2 == 0) 0xFF06B6D4.toInt() else 0xFFFF2E88.toInt()
            )
        )
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(0.5f, 1.0f, wide * 0.65f),
                    tx = px + s.rx * 3.8f, ty = baseY + 3.2f, tz = pz + s.rz * 3.8f, ry = yaw
                ),
                0xFFFFD166.toInt()
            )
        )
    }

    private fun addBeachKiosk(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        yaw: Float,
        accentPink: Boolean
    ) {
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(3.4f, 3.6f, 2.8f, 8),
                    tx = x, ty = baseY + 1.4f, tz = z
                ),
                0xFFF8FAFC.toInt()
            )
        )
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCone(4.8f, 2.0f, 8),
                    tx = x, ty = baseY + 3.8f, tz = z
                ),
                if (accentPink) 0xFFFF2E88.toInt() else 0xFF06B6D4.toInt()
            )
        )
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(3.55f, 3.55f, 0.32f, 8),
                    tx = x, ty = baseY + 2.8f, tz = z
                ),
                0xFFFFD166.toInt()
            )
        )
    }

    private fun addConchaAcustica(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float
    ) {
        val yaw = atan2(s.tx, s.tz)
        val cx = s.x + s.rx * (curbOuter + 14.5f)
        val cz = s.z + s.rz * (curbOuter + 14.5f)
        val baseY = s.y + 0.2f
        // Stage platform
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(8.5f, 9.2f, 1.4f, 10),
                    tx = cx, ty = baseY + 0.7f, tz = cz
                ),
                0xFFE2E8F0.toInt()
            )
        )
        // Iconic curved white concrete acoustic shell (Concha Acústica Vicente de Carvalho!)
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createSphere(8.2f, 10, 6),
                    tx = cx + s.rx * 2.5f, ty = baseY + 5.2f, tz = cz + s.rz * 2.5f,
                    ry = yaw, sx = 0.52f, sy = 0.92f, sz = 1.05f
                ),
                0xFFF8FAFC.toInt()
            )
        )
        // Warm sunset stage glow inside the shell
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(1.2f, 4.2f, 7.6f),
                    tx = cx - s.rx * 0.6f, ty = baseY + 3.4f, tz = cz - s.rz * 0.6f, ry = yaw
                ),
                0xFFFFB74D.toInt()
            )
        )
    }

    private fun addPracaDasBandeiras(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float
    ) {
        val flagColors = intArrayOf(0xFF16A34A.toInt(), 0xFFFACC15.toInt(), 0xFF2563EB.toInt(), 0xFFFF2E88.toInt(), 0xFF00E5FF.toInt())
        val baseX = s.x + s.rx * (curbOuter + 14.5f)
        val baseZ = s.z + s.rz * (curbOuter + 14.5f)
        val yaw = atan2(s.tx, s.tz)
        for (fi in -2..2) {
            val fx = baseX + s.tx * fi * 5.2f
            val fz = baseZ + s.tz * fi * 5.2f
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.18f, 0.24f, 13.5f, 6),
                        tx = fx, ty = s.y + 6.75f, tz = fz
                    ),
                    0xFFE2E8F0.toInt()
                )
            )
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(0.18f, 2.2f, 3.6f),
                        tx = fx + s.tx * 1.8f, ty = s.y + 11.8f, tz = fz + s.tz * 1.8f, ry = yaw
                    ),
                    flagColors[(fi + 2) % flagColors.size]
                )
            )
        }
    }

    private fun addTiltedBuilding(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        cx: Float,
        baseY: Float,
        cz: Float,
        yaw: Float,
        width: Float,
        depth: Float,
        height: Float,
        wallColor: Int,
        tiltRad: Float
    ) {
        // Plinth grounded flat
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(width + 1.2f, 2.6f, depth + 1.2f),
                    tx = cx, ty = baseY + 1.3f, tz = cz, ry = yaw
                ),
                0xFF94A3B8.toInt()
            )
        )
        // Gently leaning tower shaft — homage to Santos's famous "Prédios Tortos"!
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(width, height, depth),
                    tx = cx, ty = baseY + 2.2f + height * 0.5f, tz = cz, ry = yaw, rz = tiltRad
                ),
                wallColor
            )
        )
        // Horizontal sunlit balcony bands tilted in sync
        val bandCount = (height / 5.5f).toInt().coerceIn(3, 8)
        for (bi in 1..bandCount) {
            val frac = bi.toFloat() / (bandCount + 1)
            val dy = height * frac
            val offX = -sin(tiltRad) * (dy - height * 0.5f)
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(width + 0.9f, 0.55f, depth + 0.9f),
                        tx = cx + offX, ty = baseY + 2.2f + dy, tz = cz, ry = yaw, rz = tiltRad
                    ),
                    0xFFF8FAFC.toInt()
                )
            )
        }
        // Subtle sunset rooftop beacon
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(width * 0.7f, 0.65f, depth * 0.7f),
                    tx = cx - sin(tiltRad) * (height * 0.5f), ty = baseY + 2.6f + height, tz = cz, ry = yaw, rz = tiltRad
                ),
                0xFFFFD166.toInt()
            )
        )
    }

    private fun addBasilicaEmbare(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float
    ) {
        val yaw = atan2(s.tx, s.tz)
        val bx = s.x + s.rx * (curbOuter + 76f)
        val bz = s.z + s.rz * (curbOuter + 76f)
        val baseY = s.y + 0.2f
        val creamStone = 0xFFEFE6D5.toInt()
        val slateRoof = 0xFF3E4457.toInt()
        // Main nave body
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(26f, 22f, 38f),
                    tx = bx, ty = baseY + 11f, tz = bz, ry = yaw
                ),
                creamStone
            )
        )
        // Twin iconic Neo-Gothic bell towers + pointed spires
        for (side in floatArrayOf(-1f, 1f)) {
            val tx = bx + s.tx * side * 11f
            val tz = bz + s.tz * side * 11f
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(7.2f, 42f, 7.2f),
                        tx = tx, ty = baseY + 21f, tz = tz, ry = yaw
                    ),
                    creamStone
                )
            )
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(4.8f, 24f, 6),
                        tx = tx, ty = baseY + 54f, tz = tz
                    ),
                    slateRoof
                )
            )
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createSphere(1.0f, 6, 5),
                        tx = tx, ty = baseY + 66.5f, tz = tz
                    ),
                    0xFFFFD166.toInt()
                )
            )
        }
    }

    private fun addAquarioMunicipal(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        curbOuter: Float
    ) {
        val yaw = atan2(s.tx, s.tz)
        val ax = s.x + s.rx * (curbOuter + 18f)
        val az = s.z + s.rz * (curbOuter + 18f)
        val baseY = s.y + 0.2f
        // Iconic coastal turquoise dome & white modernist colonnade of Aquário Municipal de Santos
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(20f, 8.5f, 34f),
                    tx = ax, ty = baseY + 4.25f, tz = az, ry = yaw
                ),
                0xFFF8FAFC.toInt()
            )
        )
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createSphere(10.5f, 10, 7),
                    tx = ax, ty = baseY + 9.2f, tz = az, sy = 0.72f
                ),
                0xFF00B4D8.toInt()
            )
        )
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(0.8f, 1.2f, 28f),
                    tx = ax - s.rx * 10.2f, ty = baseY + 8.6f, tz = az - s.rz * 10.2f, ry = yaw
                ),
                0xFF00E5FF.toInt()
            )
        )
    }

    private fun addCargoShip(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        x: Float,
        waterY: Float,
        z: Float,
        yaw: Float
    ) {
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(14f, 6.2f, 62f, 0.76f, 0.94f),
                    tx = x, ty = waterY + 2.8f, tz = z, ry = yaw
                ),
                0xFF1E293B.toInt()
            )
        )
        // Colorful shipping container stacks
        val cols = intArrayOf(0xFFDC2626.toInt(), 0xFF0284C7.toInt(), 0xFFF59E0B.toInt(), 0xFF16A34A.toInt())
        for (ci in 0..3) {
            val dz = -14f + ci * 10f
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(10.5f, 4.8f, 8.2f),
                        tx = x + sin(yaw) * dz, ty = waterY + 8.2f, tz = z + cos(yaw) * dz, ry = yaw
                    ),
                    cols[ci % cols.size]
                )
            )
        }
        // White bridge superstructure + glowing bridge windows
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(11f, 10.5f, 9f),
                    tx = x - sin(yaw) * 24f, ty = waterY + 10.8f, tz = z - cos(yaw) * 24f, ry = yaw
                ),
                0xFFE2E8F0.toInt()
            )
        )
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(11.4f, 1.4f, 1.8f),
                    tx = x - sin(yaw) * 21f, ty = waterY + 14.5f, tz = z - cos(yaw) * 21f, ry = yaw
                ),
                0xFFFFD166.toInt()
            )
        )
    }

    /**
     * Closed 360° camera-centered Out Run sunset horizon panorama for Orla de Santos:
     * - Giant iconic retro Out Run **striped sunset sun disc** hovering above the Atlantic
     * - **Ilha Porchat / Morro do José Menino** cape headland on the west
     * - **Guarujá** violet-indigo coastal mountains across the bay
     * - Distant **Porto de Santos** crane silhouettes
     */
    fun buildSantosOutRunHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val dist = 104f

        // 1. Giant Iconic Out Run Striped Sunset Sun Disc (glowing gold -> orange -> hot magenta!)
        val sunAzDeg = -52f // right ahead-right over the ocean horizon as you blaze east!
        val sx = WorldBuilderHelpers.polarX(sunAzDeg, dist - 2f)
        val sz = WorldBuilderHelpers.polarZ(sunAzDeg, dist - 2f)
        val sunYaw = -sunAzDeg * (PI.toFloat() / 180f)
        val sunR = 17.5f
        val sunCy = 15.5f
        val bandColors = intArrayOf(
            0xFFFFF066.toInt(),
            0xFFFFD166.toInt(),
            0xFFFF9E44.toInt(),
            0xFFFF6B57.toInt(),
            0xFFFF427A.toInt(),
            0xFFFF2E88.toInt()
        )
        for (bi in 0 until 6) {
            val topY = sunCy + sunR - bi * (sunR * 1.85f / 6f)
            val bandH = (sunR * 1.85f / 6f) * (if (bi >= 3) 0.62f else 0.90f) // classic Out Run sliced scanlines!
            val dy = (topY - sunCy).coerceIn(-sunR * 0.95f, sunR * 0.95f)
            val halfChord = sqrt((sunR * sunR - dy * dy).coerceAtLeast(1f))
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(halfChord * 2f, bandH, 1.4f),
                        tx = sx, ty = topY - bandH * 0.5f, tz = sz, ry = sunYaw
                    ),
                    bandColors[bi]
                )
            )
        }

        // 2. Closed 360° sunset ocean horizon ring (deep twilight violet-blue)
        val ringCount = 36
        for (i in 0 until ringCount) {
            val az = (i.toFloat() / ringCount) * 360f
            val x = WorldBuilderHelpers.polarX(az, dist)
            val z = WorldBuilderHelpers.polarZ(az, dist)
            val yaw = -az * (PI.toFloat() / 180f)
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(21f, 3.2f, 4f),
                        tx = x, ty = -0.5f, tz = z, ry = yaw
                    ),
                    0xFF282056.toInt()
                )
            )
        }

        // 3. Ilha Porchat / Morro do José Menino & Guarujá coastal mountain ridges
        val peaks = listOf(
            Triple(-165f, 16f, 22f), Triple(-140f, 24f, 26f), Triple(-118f, 15f, 20f),
            Triple(18f, 18f, 24f), Triple(46f, 26f, 30f), Triple(76f, 19f, 24f),
            Triple(112f, 22f, 26f), Triple(148f, 14f, 22f)
        )
        for ((az, h, w) in peaks) {
            val x = WorldBuilderHelpers.polarX(az, dist - 1f)
            val z = WorldBuilderHelpers.polarZ(az, dist - 1f)
            val yaw = -az * (PI.toFloat() / 180f)
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(w, h, 7),
                        tx = x, ty = h * 0.42f - 1.5f, tz = z, ry = yaw
                    ),
                    if (h > 20f) 0xFF2A1D52.toInt() else 0xFF3A245C.toInt()
                )
            )
        }

        // 4. Distant Porto de Santos crane silhouettes on the far east headland
        for (crAz in floatArrayOf(8f, 14f, 22f)) {
            val cx = WorldBuilderHelpers.polarX(crAz, dist - 2f)
            val cz = WorldBuilderHelpers.polarZ(crAz, dist - 2f)
            val yaw = -crAz * (PI.toFloat() / 180f)
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(1.4f, 13f, 1.4f),
                        tx = cx, ty = 5.5f, tz = cz, ry = yaw
                    ),
                    0xFF1F163B.toInt()
                )
            )
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(7.5f, 0.9f, 1.0f),
                        tx = cx, ty = 11.2f, tz = cz, ry = yaw
                    ),
                    0xFF4C1D95.toInt()
                )
            )
        }

        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }
}
