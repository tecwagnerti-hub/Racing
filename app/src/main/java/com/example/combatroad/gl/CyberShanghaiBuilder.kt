package com.example.combatroad.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.combatroad.model.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Futuristic Cyberpunk Shanghai megacity builder for Neo-Seul ("neo-seul-cyberpunk"):
 * - Multi-tier stepped/chamfered skyscrapers & supertalls anchored to ground level so the road
 *   genuinely weaves *through* the city and climbs up to rooftop heights (56m+).
 * - Iconic Shanghai-inspired mega-landmarks: Oriental Pearl tripod sphere tower, twisted Shanghai
 *   super-tower, Bottle-Opener Financial Center with sky portal, and glowing Expo Megadome.
 * - Neon skybridges crossing over the track + giant multi-story ad screen frames.
 * - Real-time animated tech events: flying hover-traffic drones, sweeping laser searchlights,
 *   and rotating holographic sky rings.
 */
object CyberShanghaiBuilder {

    private var droneMesh: Mesh? = null
    private var beamMesh: Mesh? = null
    private var holoRingMesh: Mesh? = null

    fun ensureEventMeshes() {
        if (droneMesh == null) {
            droneMesh = MeshBuilder.colorize(
                MeshBuilder.createTaperedBox(1.8f, 0.55f, 4.8f, 0.55f, 0.85f),
                0xFFFFFFFF.toInt()
            ).toMesh()
        }
        if (beamMesh == null) {
            beamMesh = MeshBuilder.colorize(
                MeshBuilder.createCylinder(1.2f, 8.5f, 190f, 8),
                0xFFFFFFFF.toInt()
            ).toMesh()
        }
        if (holoRingMesh == null) {
            holoRingMesh = MeshBuilder.colorize(
                MeshBuilder.createTorus(22f, 0.55f, 8, 36),
                0xFFFFFFFF.toInt()
            ).toMesh()
        }
    }

    fun disposeEventMeshes() {
        droneMesh?.dispose(); droneMesh = null
        beamMesh?.dispose(); beamMesh = null
        holoRingMesh?.dispose(); holoRingMesh = null
    }

    fun appendCyberCityChunk(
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
        val cyan = 0xFF22D3EE.toInt()
        val magenta = 0xFFEC4899.toInt()
        val purple = 0xFFA855F7.toInt()
        val gold = 0xFFFACC15.toInt()
        val darkSteel = 0xFF0F172A.toInt()
        val frameSteel = 0xFF1E293B.toInt()
        val groundY = -6f
        val n = samples.size
        val curbOuter = halfW + 1.45f

        val denom = max(1, n - 1).toFloat()

        // Continuous glowing neon sidewalk decks along ground/non-tunnel/non-loop sections
        for (i in startIdx until endIdx) {
            val a = samples[i]
            val b = samples[(i + 1) % n]
            val progA = i / denom
            val progB = ((i + 1) % n) / denom
            if (a.inLoop || WorldBuilderHelpers.isInZones(progA, spec.tunnelZones) || WorldBuilderHelpers.isInZones(progB, spec.tunnelZones)) continue
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter, curbOuter + 6.5f, -0.02f, -0.02f, frameSteel, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, -curbOuter, -(curbOuter + 6.5f), -0.02f, -0.02f, frameSteel, structs)
            WorldBuilderHelpers.appendLateralQuad(a, b, curbOuter + 6.5f, curbOuter + 7.2f, -0.02f, 0.85f, if ((i / 4) % 2 == 0) cyan else magenta, emissives)
            WorldBuilderHelpers.appendLateralQuad(a, b, -(curbOuter + 6.5f), -(curbOuter + 7.2f), -0.02f, 0.85f, if ((i / 4) % 2 == 0) magenta else cyan, emissives)
        }

        for (i in startIdx until endIdx) {
            val s = samples[i]
            if (s.inLoop) {
                if (i % 2 == 0) {
                    val ringCol = if ((i / 2) % 2 == 0) cyan else magenta
                    emissives.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMeshBasis(
                                MeshBuilder.createTorus(halfW + 3.6f, 0.30f, 8, 24),
                                tx = s.x + s.ux * 2.8f, ty = s.y + s.uy * 2.8f, tz = s.z + s.uz * 2.8f,
                                rx = s.rx, ry = s.ry, rz = s.rz,
                                ux = s.ux, uy = s.uy, uz = s.uz,
                                fx = s.tx, fy = s.ty, fz = s.tz
                            ),
                            ringCol
                        )
                    )
                }
                continue
            }
            val progS = i / denom
            if (WorldBuilderHelpers.isInZones(progS, spec.viaductZones) && i % 10 == 0) {
                WorldBuilderHelpers.addViaductPier(structs, s, halfW, groundY, stoneColor = frameSteel, trimColor = darkSteel)
            }
            if (!WorldBuilderHelpers.isInZones(progS, spec.tunnelZones) && i % 8 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    WorldBuilderHelpers.addStreetLamp(
                        structs, emissives,
                        s.x + s.rx * side * (curbOuter + 2.0f), s.y, s.z + s.rz * side * (curbOuter + 2.0f),
                        inwardX = -s.rx * side, inwardZ = -s.rz * side,
                        height = 9.2f, poleColor = darkSteel,
                        bulbColor = if (side > 0f) cyan else magenta
                    )
                }
            }
            if (i % 4 != 0) continue
            val yaw = atan2(s.tx, s.tz)

            // Dense multi-tier skyscrapers flanking BOTH sides, anchored to groundY so elevated road crosses between them
            for (side in floatArrayOf(-1f, 1f)) {
                val tierDist = halfW + 19f + rng.nextFloat() * 14f
                val px = s.x + s.rx * side * tierDist
                val pz = s.z + s.rz * side * tierDist
                val bw = 11f + rng.nextFloat() * 10f
                val bd = 11f + rng.nextFloat() * 10f
                if (!TrackLandmarks.isPointClearOfRoad(px, pz, samples, halfW + max(bw, bd) * 0.72f + 6f)) continue
                val topY = max(s.y + 18f, 36f) + rng.nextFloat() * 88f
                val totalH = (topY - groundY).coerceAtLeast(36f)
                val baseH = totalH * 0.68f
                val crownH = totalH * 0.32f
                val neonCol = when ((i / 4 + if (side > 0f) 1 else 0) % 4) {
                    0 -> cyan; 1 -> magenta; 2 -> purple; else -> gold
                }

                // Main glass tower shaft
                buildings.add(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(bw, baseH, bd),
                        tx = px, ty = groundY + baseH * 0.5f, tz = pz, ry = yaw
                    )
                )
                // Tapered upper tier / futuristic crown
                buildings.add(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(bw * 0.80f, crownH, bd * 0.80f, 0.72f, 0.72f),
                        tx = px, ty = groundY + baseH + crownH * 0.5f, tz = pz, ry = yaw
                    )
                )
                // Glowing neon roof ring + vertical corner edge strip facing the road
                emissives.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(bw * 0.84f, 0.9f, bd * 0.84f),
                            tx = px, ty = groundY + baseH, tz = pz, ry = yaw
                        ),
                        neonCol
                    )
                )
                emissives.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(0.65f, totalH * 0.92f, 0.65f),
                            tx = px - s.rx * side * (bw * 0.48f), ty = groundY + totalH * 0.46f, tz = pz - s.rz * side * (bw * 0.48f), ry = yaw
                        ),
                        neonCol
                    )
                )
                // Grounded podium apron + vertical holographic blade sign facing road
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(bw + 2.6f, 9.0f, bd + 2.6f),
                            tx = px, ty = groundY + 4.5f, tz = pz, ry = yaw
                        ),
                        frameSteel
                    )
                )
                if (i % 8 == 0) {
                    val bladeCol = when (neonCol) { cyan -> magenta; magenta -> gold; else -> cyan }
                    val bladeH = (totalH * 0.38f).coerceIn(10f, 28f)
                    emissives.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(0.75f, bladeH, 2.8f),
                                tx = px - s.rx * side * (bw * 0.60f), ty = max(s.y + 10f, 18f) + bladeH * 0.4f, tz = pz - s.rz * side * (bw * 0.60f), ry = yaw
                            ),
                            bladeCol
                        )
                    )
                }
                // Rooftop antenna spire on taller towers
                if (topY > 86f) {
                    val spireH = 18f + rng.nextFloat() * 18f
                    structs.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createCylinder(0.28f, 0.95f, spireH, 6),
                                tx = px, ty = topY + spireH * 0.5f, tz = pz
                            ),
                            0xFF475569.toInt()
                        )
                    )
                    emissives.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createSphere(1.25f, 8, 6),
                                tx = px, ty = topY + spireH + 0.5f, tz = pz
                            ),
                            if (side > 0f) magenta else cyan
                        )
                    )
                }

                // Second-row supertall skyline tower for deep parallax density
                if (i % 8 == 0) {
                    val bgDist = halfW + 54f + rng.nextFloat() * 34f
                    val gx = s.x + s.rx * side * bgDist
                    val gz = s.z + s.rz * side * bgDist
                    val gw = 18f + rng.nextFloat() * 14f
                    if (TrackLandmarks.isPointClearOfRoad(gx, gz, samples, halfW + gw * 0.72f + 7f)) {
                        val gTop = 95f + rng.nextFloat() * 90f
                        val gH = gTop - groundY
                        buildings.add(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(gw, gH, gw),
                                tx = gx, ty = groundY + gH * 0.5f, tz = gz, ry = yaw + 0.25f
                            )
                        )
                        emissives.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createBox(gw + 0.8f, 1.5f, gw + 0.8f),
                                    tx = gx, ty = gTop - 2f, tz = gz, ry = yaw + 0.25f
                                ),
                                if ((i / 8) % 2 == 0) cyan else magenta
                            )
                        )
                    }
                }
            }

            // Dramatic illuminated skybridges spanning overhead between skyscrapers
            if (i % 20 == 0 && i > 8 && i < samples.size - 12 && !samples[i].inLoop) {
                val bridgeY = s.y + 13.5f
                val spanW = halfW * 2f + 34f
                val bCol = if ((i / 20) % 2 == 0) cyan else magenta
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(spanW, 2.8f, 4.6f),
                            tx = s.x, ty = bridgeY, tz = s.z, ry = yaw
                        ),
                        darkSteel
                    )
                )
                emissives.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(spanW, 0.55f, 5.1f),
                            tx = s.x, ty = bridgeY - 1.3f, tz = s.z, ry = yaw
                        ),
                        bCol
                    )
                )
                emissives.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(spanW, 0.45f, 5.1f),
                            tx = s.x, ty = bridgeY + 1.3f, tz = s.z, ry = yaw
                        ),
                        bCol
                    )
                )
            }
        }

        // Giant Iconic Shanghai Mega-Landmarks (built once on chunk startIdx == 0)
        if (startIdx == 0) {
            buildShanghaiMegaLandmarks(samples, halfW, structs, emissives, buildings, darkSteel, frameSteel, cyan, magenta, purple, gold)
        }
    }

    private fun buildShanghaiMegaLandmarks(
        samples: List<TrackSample>,
        halfW: Float,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        buildings: MutableList<MeshData>,
        darkSteel: Int,
        frameSteel: Int,
        cyan: Int,
        magenta: Int,
        purple: Int,
        gold: Int
    ) {
        // 1. Oriental Pearl-inspired Spire Tower
        val px = 215f; val pz = 52f
        if (TrackLandmarks.isPointClearOfRoad(px, pz, samples, halfW + 30f)) {
            val pearlCol = 0xFF94A3B8.toInt()
            for (k in 0 until 3) {
                val ang = k * (2f * PI.toFloat() / 3f)
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createCylinder(3.2f, 5.4f, 96f, 8),
                            tx = px + cos(ang) * 20f, ty = 34f, tz = pz + sin(ang) * 20f,
                            rx = sin(ang) * 0.34f, rz = -cos(ang) * 0.34f
                        ),
                        pearlCol
                    )
                )
            }
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(5.2f, 7.2f, 182f, 12), tx = px, ty = 86f, tz = pz), pearlCol))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(22f, 16, 12), tx = px, ty = 64f, tz = pz), magenta))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(16f, 14, 10), tx = px, ty = 132f, tz = pz), cyan))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(8.5f, 12, 8), tx = px, ty = 176f, tz = pz), gold))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.8f, 3.2f, 58f, 8), tx = px, ty = 207f, tz = pz), 0xFFE2E8F0.toInt()))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(2.8f, 10, 8), tx = px, ty = 238f, tz = pz), magenta))
        }

        // 2. Twisted/Stepped Shanghai Super-Tower
        val sx = -200f; val sz = 550f
        if (TrackLandmarks.isPointClearOfRoad(sx, sz, samples, halfW + 26f)) {
            for (tier in 0 until 6) {
                val w = 36f - tier * 3.8f
                val h = 38f
                val ty = tier * 37f + 12f
                val rot = tier * 0.22f
                buildings.add(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(w, h, w, 0.90f, 0.90f), tx = sx, ty = ty, tz = sz, ry = rot))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(w * 0.95f, 1.3f, w * 0.95f), tx = sx, ty = ty + h * 0.48f, tz = sz, ry = rot), if (tier % 2 == 0) cyan else purple))
            }
        }

        // 3. Bottle-Opener Financial Center
        val fx = 635f; val fz = 120f
        if (TrackLandmarks.isPointClearOfRoad(fx, fz, samples, halfW + 30f)) {
            buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(26f, 175f, 44f), tx = fx, ty = 80f, tz = fz, ry = -0.3f))
            for (side in floatArrayOf(-1f, 1f)) {
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(26f, 46f, 10f), tx = fx + sin(-0.3f) * side * 17f, ty = 188f, tz = fz + cos(-0.3f) * side * 17f, ry = -0.3f), frameSteel))
            }
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(27f, 9f, 46f), tx = fx, ty = 214f, tz = fz, ry = -0.3f), darkSteel))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(28f, 2.2f, 26f), tx = fx, ty = 208f, tz = fz, ry = -0.3f), cyan))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(28f, 2.2f, 26f), tx = fx, ty = 168f, tz = fz, ry = -0.3f), magenta))
        }

        // 4. Futuristic Cyber Expo Megadome
        val mx = -245f; val mz = -145f
        if (TrackLandmarks.isPointClearOfRoad(mx, mz, samples, halfW + 52f)) {
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(48f, 16, 10), tx = mx, ty = -4f, tz = mz, sy = 0.56f), frameSteel))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(47f, 1.4f, 8, 28), tx = mx, ty = 3f, tz = mz, rx = PI.toFloat() * 0.5f), cyan))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(34f, 1.1f, 8, 24), tx = mx, ty = 16f, tz = mz, rx = PI.toFloat() * 0.5f), magenta))
        }
    }

    /**
     * Real-time animated cyberpunk Shanghai events rendered each frame from TrackBuilder.drawTrack:
     * - Hover-traffic / flying cyber drones zipping along elevated sky corridors
     * - Sweeping volumetric-style skyscraper searchlights scanning the night sky
     * - Giant rotating holographic sky rings hovering over the high viaduct peak & city
     */
    fun drawAnimatedEvents(
        unlit: ShaderProgram,
        viewProj: FloatArray,
        raceTime: Float
    ) {
        ensureEventMeshes()
        val m = FloatArray(16)
        val mvp = FloatArray(16)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        unlit.use()
        unlit.setInt("uUseTexture", 0)
        unlit.setInt("uUseVertexColor", 0)
        unlit.setVec2("uUvScale", 1f, 1f)

        // 1. Flying hover-traffic / cyber drones gliding around the high city skyline
        droneMesh?.let { dm ->
            for (i in 0 until 18) {
                val lane = i % 3
                val radius = 170f + lane * 125f
                val speed = (0.11f + lane * 0.035f) * (if (i % 2 == 0) 1f else -1f)
                val ang = raceTime * speed + i * (2f * PI.toFloat() / 18f)
                val cx = 25f + cos(ang) * radius
                val cz = 240f + sin(ang) * radius
                val cy = 38f + lane * 26f + sin(raceTime * 1.4f + i) * 5f
                val yaw = atan2(-sin(ang) * speed, cos(ang) * speed) * 57.29578f
                Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, cx, cy, cz)
                Matrix.rotateM(m, 0, yaw, 0f, 1f, 0f)
                Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
                unlit.setMat4("uMvpMatrix", mvp)
                when (i % 3) {
                    0 -> unlit.setVec4("uColor", 0.13f, 0.85f, 0.96f, 0.92f)
                    1 -> unlit.setVec4("uColor", 0.95f, 0.30f, 0.65f, 0.92f)
                    else -> unlit.setVec4("uColor", 0.98f, 0.80f, 0.15f, 0.92f)
                }
                dm.draw()
            }
        }

        // 2. Sweeping skyscraper laser searchlights scanning the Shanghai night sky
        beamMesh?.let { bm ->
            val origins = arrayOf(
                floatArrayOf(215f, 64f, 52f),
                floatArrayOf(-200f, 120f, 550f),
                floatArrayOf(635f, 165f, 120f),
                floatArrayOf(-245f, 20f, -145f)
            )
            origins.forEachIndexed { idx, o ->
                val swayX = sin(raceTime * 0.45f + idx * 1.7f) * 26f
                val swayZ = cos(raceTime * 0.37f + idx * 2.1f) * 22f
                Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, o[0], o[1], o[2])
                Matrix.rotateM(m, 0, swayX, 1f, 0f, 0f)
                Matrix.rotateM(m, 0, swayZ, 0f, 0f, 1f)
                Matrix.translateM(m, 0, 0f, 92f, 0f)
                Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
                unlit.setMat4("uMvpMatrix", mvp)
                if (idx % 2 == 0) {
                    unlit.setVec4("uColor", 0.12f, 0.82f, 0.98f, 0.13f)
                } else {
                    unlit.setVec4("uColor", 0.95f, 0.28f, 0.62f, 0.13f)
                }
                bm.draw()
            }
        }

        // 3. Giant rotating holographic sky rings suspended above the 56m viaduct & Pearl Tower
        holoRingMesh?.let { rm ->
            val ringDefs = arrayOf(
                floatArrayOf(0f, 68f, 260f, 1.35f),     // High skyscraper crossing portal ring
                floatArrayOf(215f, 98f, 52f, 1.85f),    // Pearl Tower halo
                floatArrayOf(-200f, 148f, 550f, 1.6f)   // Shanghai Super-Tower crown halo
            )
            ringDefs.forEachIndexed { idx, rd ->
                val pulse = 0.55f + 0.30f * sin(raceTime * 2.4f + idx)
                Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, rd[0], rd[1], rd[2])
                Matrix.rotateM(m, 0, raceTime * (16f + idx * 5f), 0f, 1f, 0f)
                Matrix.rotateM(m, 0, if (idx == 0) 0f else 18f, 1f, 0f, 0f)
                Matrix.scaleM(m, 0, rd[3], rd[3], rd[3])
                Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
                unlit.setMat4("uMvpMatrix", mvp)
                if (idx % 2 == 0) {
                    unlit.setVec4("uColor", 0.14f, 0.88f, 1.0f, pulse)
                } else {
                    unlit.setVec4("uColor", 0.96f, 0.32f, 0.68f, pulse)
                }
                rm.draw()
            }
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    /**
     * Closed 360° camera-centered cyberpunk Pudong megacity skyline horizon panorama.
     */
    fun buildCyberHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val hY = -2.2f
        val rng = Random(2077)
        for (i in 0 until 44) {
            val az = i * (360f / 44f)
            val dist = 104f + (i % 3) * 4f
            val bh = 10f + rng.nextFloat() * 24f
            val bw = 4.0f + rng.nextFloat() * 4.2f
            val x = WorldBuilderHelpers.polarX(az, dist)
            val z = WorldBuilderHelpers.polarZ(az, dist)
            val bodyCol = when (i % 3) { 0 -> 0xFF0A0F24.toInt(); 1 -> 0xFF150E33.toInt(); else -> 0xFF0E1730.toInt() }
            val glowCol = when (i % 4) { 0 -> 0xFF22D3EE.toInt(); 1 -> 0xFFEC4899.toInt(); 2 -> 0xFFA855F7.toInt(); else -> 0xFFFACC15.toInt() }
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(bw, bh, 4.0f),
                        tx = x, ty = hY + bh * 0.45f, tz = z, ry = -az * (PI.toFloat() / 180f)
                    ),
                    bodyCol
                )
            )
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(bw + 0.35f, 0.75f, 4.2f),
                        tx = x, ty = hY + bh * 0.90f, tz = z, ry = -az * (PI.toFloat() / 180f)
                    ),
                    glowCol
                )
            )
            if (i % 5 == 0) {
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createCylinder(0.28f, 0.55f, 9f, 5),
                            tx = x, ty = hY + bh + 3.5f, tz = z
                        ),
                        glowCol
                    )
                )
            }
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }
}
