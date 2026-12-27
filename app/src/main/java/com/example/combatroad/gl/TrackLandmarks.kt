package com.example.combatroad.gl

import com.example.combatroad.model.*
import kotlin.math.*
import kotlin.random.Random

data class SceneryChunkData(
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val radius: Float,
    val structMesh: Mesh?,
    val emissiveMesh: Mesh?,
    val buildingMesh: Mesh?,
    val copacabanaMesh: Mesh?,
    val oceanMesh: Mesh? = null
) {
    fun dispose() {
        structMesh?.dispose()
        emissiveMesh?.dispose()
        buildingMesh?.dispose()
        copacabanaMesh?.dispose()
        oceanMesh?.dispose()
    }
}

data class TerrainPatch(
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val radius: Float,
    val mesh: Mesh
) {
    fun dispose() = mesh.dispose()
}

object TrackLandmarks {

    /**
     * Returns true if world position (wx, wz) stays at least [minClear] meters away from
     * every sample along the road centerline (checked horizontally so tall mountains, cliffs,
     * and skyscrapers cannot pierce elevated viaducts or neighboring hairpin segments).
     */
    internal fun isPointClearOfRoad(
        wx: Float,
        wz: Float,
        samples: List<TrackSample>,
        minClear: Float
    ): Boolean {
        val c2 = minClear * minClear
        for (i in samples.indices step 2) {
            val s = samples[i]
            val dx = wx - s.x
            val dz = wz - s.z
            if (dx * dx + dz * dz < c2) return false
        }
        return true
    }

    internal fun computeTerrainHeight(
        wx: Float,
        wz: Float,
        samples: List<TrackSample>,
        roadWidth: Float,
        baseY: Float,
        hillAmp: Float,
        nearY: Float
    ): Float {
        val flatHalfCorridor = roadWidth * 0.5f + 26f
        val searchNearbyRadius = roadWidth + 32f
        val searchNearbyRadiusSq = searchNearbyRadius * searchNearbyRadius
        var dRoadSq = Float.MAX_VALUE
        var nearestRoadY = nearY
        var minNearbyRoadY = Float.POSITIVE_INFINITY
        for (i in samples.indices) {
            val s = samples[i]
            val d2 = (s.x - wx) * (s.x - wx) + (s.z - wz) * (s.z - wz)
            if (d2 < dRoadSq) {
                dRoadSq = d2
                nearestRoadY = s.y
            }
            if (d2 <= searchNearbyRadiusSq && s.y < minNearbyRoadY) {
                minNearbyRoadY = s.y
            }
        }
        val dRoad = sqrt(dRoadSq)
        val corridorFloorY = if (minNearbyRoadY.isFinite()) minNearbyRoadY - 3.2f else nearestRoadY - 3.2f
        val rawBlend = ((dRoad - flatHalfCorridor) / 55f).coerceIn(0f, 1f)
        val blend = rawBlend * rawBlend // smooth quadratic ease-in prevents sharp ridges near curbs
        val ridge = (0.5f + 0.5f * sin(wx * 0.017f) * cos(wz * 0.019f)) +
            0.35f * sin(wx * 0.033f + wz * 0.029f)
        return if (dRoad <= flatHalfCorridor) {
            corridorFloorY
        } else {
            corridorFloorY + (baseY - corridorFloorY) * (blend * 0.40f) + ridge * hillAmp * blend
        }
    }

    /**
     * Generates spatially-chunked local terrain patches bounded around the track (+/- 240m instead
     * of a single giant 2600x2600 quad), shaped with subtle off-road hills/valleys
     * while clearing the immediate road corridor.
     */
    fun buildTerrainPatches(spec: TrackSpec, track: BuiltTrack): Pair<List<TerrainPatch>, List<TerrainPatch>> {
        val samples = track.samples
        val pad = 240f
        val minX = track.bounds.minX - pad
        val maxX = track.bounds.maxX + pad
        val minZ = track.bounds.minZ - pad
        val maxZ = track.bounds.maxZ + pad
        val baseY = samples.minOf { it.y } - 3.8f
        val patchSize = 160f

        val hillAmp = when (spec.theme) {
            TrackTheme.ALPINE, TrackTheme.SERRA_RASTRO -> 36f
            TrackTheme.CANYON -> 26f
            TrackTheme.FOREST, TrackTheme.RIO_COAST, TrackTheme.FARM -> 18f
            TrackTheme.INTERLAGOS, TrackTheme.COASTAL -> 11f
            else -> 4f
        }
        val baseRgb = spec.groundHex
        val r0 = ((baseRgb ushr 16) and 0xFF) / 255f
        val g0 = ((baseRgb ushr 8) and 0xFF) / 255f
        val b0 = (baseRgb and 0xFF) / 255f

        val groundPatches = mutableListOf<TerrainPatch>()
        val waterPatches = mutableListOf<TerrainPatch>()
        val isRio = spec.theme == TrackTheme.RIO_COAST
        val hasWater = spec.theme in listOf(TrackTheme.COASTAL, TrackTheme.NATAL_BRIDGE)
        val halfW = track.roadWidth * 0.5f

        val subs = 8
        var x = minX
        while (x < maxX) {
            var z = minZ
            while (z < maxZ) {
                val x1 = (x + patchSize).coerceAtMost(maxX)
                val z1 = (z + patchSize).coerceAtMost(maxZ)
                val cx = (x + x1) * 0.5f
                val cz = (z + z1) * 0.5f

                // Compute nearest sample distance in O(n/8) coarse check so distant empty patches don't bloat memory
                var minDistSq = Float.MAX_VALUE
                var nearY = baseY
                for (i in samples.indices step 8) {
                    val s = samples[i]
                    val dx = s.x - cx; val dz = s.z - cz
                    val d2 = dx * dx + dz * dz
                    if (d2 < minDistSq) {
                        minDistSq = d2
                        nearY = s.y
                    }
                }
                if (minDistSq <= 340f * 340f) {
                    val vList = ArrayList<Float>((subs + 1) * (subs + 1) * 12)
                    val iList = ArrayList<Int>(subs * subs * 6)
                    for (iz in 0..subs) {
                        val fz = iz.toFloat() / subs
                        val wz = z + (z1 - z) * fz
                        for (ix in 0..subs) {
                            val fx = ix.toFloat() / subs
                            val wx = x + (x1 - x) * fx
                            var wy = computeTerrainHeight(wx, wz, samples, track.roadWidth, baseY, hillAmp, nearY)
                            var vr = r0; var vg = g0; var vb = b0
                            if (isRio) {
                                // Find nearest road sample to determine LEFT (ocean, +s.rx) vs RIGHT (green hills, -s.rx)
                                var dRoadSq = Float.MAX_VALUE
                                var sNear = samples[0]
                                for (si in samples.indices step 2) {
                                    val sc = samples[si]
                                    val dx = wx - sc.x; val dz = wz - sc.z
                                    val d2 = dx * dx + dz * dz
                                    if (d2 < dRoadSq) {
                                        dRoadSq = d2
                                        sNear = sc
                                    }
                                }
                                val lat = (wx - sNear.x) * sNear.rx + (wz - sNear.z) * sNear.rz
                                if (lat > -halfW) {
                                    // Sink terrain safely below Copacabana mosaic, beach, surf foam & turquoise ocean ribbon!
                                    wy = sNear.y - 10.5f
                                    vr = 0.05f; vg = 0.45f; vb = 0.65f
                                } else {
                                    // Low gentle green coastal base behind the right-side skyline (never rises over distant horizon!)
                                    wy = (sNear.y + (wy - sNear.y).coerceIn(-1.5f, 5.5f))
                                    vr = 0x2A / 255f; vg = 0x9A / 255f; vb = 0x4A / 255f
                                }
                            } else if (spec.theme == TrackTheme.FARM) {
                                // Striped plowed crop rows & golden wheat patchwork matching sunset farm hills
                                val patchId = floor(wx / 145f).toInt() + floor(wz / 135f).toInt() * 3
                                val stripe = sin((wx * 0.14f + wz * 0.08f) * (if (patchId % 2 == 0) 1f else -1f))
                                when {
                                    (patchId and 3) == 0 -> {
                                        // Warm golden wheat field rows
                                        val wMix = if (stripe > 0f) 1.0f else 0.78f
                                        vr = 0.78f * wMix; vg = 0.62f * wMix; vb = 0.25f * wMix
                                    }
                                    (patchId and 3) == 1 -> {
                                        // Plowed olive-brown & sunlit sage crop stripes
                                        if (stripe > 0f) {
                                            vr = 0.56f; vg = 0.58f; vb = 0.24f
                                        } else {
                                            vr = 0.42f; vg = 0.36f; vb = 0.19f
                                        }
                                    }
                                    else -> {
                                        // Rolling warm golden-green pasture meadow
                                        val pMix = if (stripe > 0.2f) 1.06f else 0.90f
                                        vr = 0.48f * pMix; vg = 0.56f * pMix; vb = 0.22f * pMix
                                    }
                                }
                            }
                            val ridge = (0.5f + 0.5f * sin(wx * 0.017f) * cos(wz * 0.019f)) +
                                0.35f * sin(wx * 0.033f + wz * 0.029f)
                            val shade = (0.86f + 0.24f * (ridge * 0.6f)).coerceIn(0.72f, 1.18f)
                            vList.add(wx); vList.add(wy); vList.add(wz)
                            vList.add(0f); vList.add(1f); vList.add(0f)
                            vList.add(fx * 2f); vList.add(fz * 2f)
                            vList.add((vr * shade).coerceIn(0f, 1f))
                            vList.add((vg * shade).coerceIn(0f, 1f))
                            vList.add((vb * shade).coerceIn(0f, 1f))
                            vList.add(1f)
                        }
                    }
                    val rowStride = subs + 1
                    for (iz in 0 until subs) {
                        for (ix in 0 until subs) {
                            val a = iz * rowStride + ix
                            val b = a + 1
                            val c = a + rowStride
                            val d = c + 1
                            iList.add(a); iList.add(c); iList.add(d)
                            iList.add(a); iList.add(d); iList.add(b)
                        }
                    }
                    val radius = hypot(x1 - x, z1 - z) * 0.58f
                    groundPatches.add(
                        TerrainPatch(
                            cx, baseY + hillAmp * 0.4f, cz, radius,
                            Mesh(vList.toFloatArray(), iList.toIntArray(), hasVertexColors = true)
                        )
                    )
                    if (hasWater) {
                        val waterColor = 0xFF0369A1.toInt()
                        val wMesh = MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createPlaneXZ(x1 - x, z1 - z),
                                tx = cx, ty = baseY + 0.6f, tz = cz
                            ),
                            waterColor
                        ).toMesh()
                        waterPatches.add(TerrainPatch(cx, baseY + 0.6f, cz, radius, wMesh))
                    }
                }
                z += patchSize
            }
            x += patchSize
        }
        return groundPatches to waterPatches
    }

    /**
     * Builds spatially chunked low-poly scenery & iconic track landmarks per theme.
     */
    fun buildChunkedScenery(spec: TrackSpec, track: BuiltTrack): List<SceneryChunkData> {
        val samples = track.samples
        val n = samples.size
        val halfW = track.roadWidth * 0.5f
        val rng = Random(spec.id.hashCode())
        val isUrban = spec.theme in listOf(TrackTheme.NEON, TrackTheme.CYBERPUNK, TrackTheme.PAULISTA, TrackTheme.BRASILIA_EIXAO, TrackTheme.VIADUCT)
        val isCoastal = spec.theme in listOf(TrackTheme.COASTAL, TrackTheme.RIO_COAST, TrackTheme.NATAL_BRIDGE)
        val isForest = spec.theme in listOf(TrackTheme.FOREST, TrackTheme.SERRA_RASTRO, TrackTheme.ALPINE)

        val chunkSize = 24
        val outChunks = mutableListOf<SceneryChunkData>()
        if (spec.theme == TrackTheme.FARM) {
            FarmWorldBuilder.resetSceneState()
        }

        var startIdx = 0
        while (startIdx < n) {
            val endIdx = minOf(n, startIdx + chunkSize)
            val sMid = samples[(startIdx + endIdx) / 2]
            val structs = mutableListOf<MeshData>()
            val emissives = mutableListOf<MeshData>()
            val buildings = mutableListOf<MeshData>()
            val copaWalks = mutableListOf<MeshData>()
            val oceanMeshes = mutableListOf<MeshData>()
            var hasRioHero = false

            if (spec.theme == TrackTheme.CYBERPUNK) {
                CyberShanghaiBuilder.appendCyberCityChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
            } else if (spec.theme == TrackTheme.FARM) {
                FarmWorldBuilder.appendFarmChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives
                )
            } else if (spec.theme == TrackTheme.RIO_COAST) {
                hasRioHero = RioWorldBuilder.appendRioChunk(
                    samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings, copaWalks, oceanMeshes,
                    tunnelZones = spec.tunnelZones
                )
            } else {
                // 1. Trackside scenic props within chunk
                for (i in startIdx until endIdx) {
                    val s = samples[i]
                    if (s.inLoop) {
                        if (i % 3 == 0) {
                            emissives.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMeshBasis(
                                        MeshBuilder.createTorus(halfW + 3.2f, 0.26f, 8, 22),
                                        tx = s.x + s.ux * 2.8f,
                                        ty = s.y + s.uy * 2.8f,
                                        tz = s.z + s.uz * 2.8f,
                                        rx = s.rx, ry = s.ry, rz = s.rz,
                                        ux = s.ux, uy = s.uy, uz = s.uz,
                                        fx = s.tx, fy = s.ty, fz = s.tz
                                    ),
                                    spec.accentLightHex
                                )
                            )
                        }
                        continue
                    }
                    if (i % 5 != 0) continue
                    val yaw = atan2(s.tx, s.tz)

                    // Copacabana mosaic sidewalk + beach umbrellas + kiosks on Rio Coast
                    if (spec.theme == TrackTheme.RIO_COAST) {
                        copaWalks.add(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createPlaneXZ(6.5f, 18f),
                                tx = s.x - s.rx * (halfW + 6.8f), ty = s.y + 0.06f, tz = s.z - s.rz * (halfW + 6.8f), ry = yaw
                            )
                        )
                        if (i % 15 == 0) {
                            val ux = s.x - s.rx * (halfW + 14.5f)
                            val uz = s.z - s.rz * (halfW + 14.5f)
                            val umbCol = if ((i / 15) % 2 == 0) 0xFFEF4444.toInt() else 0xFFFACC15.toInt()
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.12f, 0.14f, 3.0f, 6), tx = ux, ty = s.y + 1.5f, tz = uz), 0xFFF8FAFC.toInt()))
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(2.1f, 0.85f, 8), tx = ux, ty = s.y + 3.1f, tz = uz), umbCol))
                        }
                        if (i % 40 == 0) {
                            val kx = s.x - s.rx * (halfW + 8.5f); val kz = s.z - s.rz * (halfW + 8.5f)
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(4.2f, 2.8f, 3.2f), tx = kx, ty = s.y + 1.4f, tz = kz, ry = yaw), 0xFFE2E8F0.toInt()))
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(3.4f, 1.4f, 6), tx = kx, ty = s.y + 3.4f, tz = kz), 0xFF0284C7.toInt()))
                        }
                    }

                    // Glowing torii-inspired neon arches over Suzuka / Tokyo Express
                    if (spec.theme == TrackTheme.NEON && i % 35 == 0) {
                        val span = halfW + 5.5f
                        for (side in floatArrayOf(-1f, 1f)) {
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.55f, 0.72f, 12.5f, 8), tx = s.x + s.rx * side * span, ty = s.y + 6.2f, tz = s.z + s.rz * side * span), 0xFFDC2626.toInt()))
                        }
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 5f, 1.4f, 1.5f), tx = s.x, ty = s.y + 12.2f, tz = s.z, ry = yaw), 0xFFDC2626.toInt()))
                        emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 2f, 0.45f, 1.6f), tx = s.x, ty = s.y + 10.6f, tz = s.z, ry = yaw), 0xFF22D3EE.toInt()))
                    }

                    // Italian tricolor gantry arches along Monza
                    if (spec.theme == TrackTheme.FOREST && i % 45 == 0) {
                        val span = halfW + 5.0f
                        val cols = intArrayOf(0xFF16A34A.toInt(), 0xFFF8FAFC.toInt(), 0xFFDC2626.toInt())
                        for (side in floatArrayOf(-1f, 1f)) {
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.1f, 10f, 1.1f), tx = s.x + s.rx * side * span, ty = s.y + 5f, tz = s.z + s.rz * side * span, ry = yaw), 0xFF334155.toInt()))
                        }
                        for (ci in 0..2) {
                            val ox = (ci - 1) * (span * 0.68f)
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 0.72f, 1.1f, 1.2f), tx = s.x + s.rx * ox, ty = s.y + 9.8f, tz = s.z + s.rz * ox, ry = yaw), cols[ci]))
                        }
                    }

                    for (side in floatArrayOf(-1f, 1f)) {
                        val dist = halfW + 16.5f + rng.nextFloat() * 19f
                        val px = s.x + s.rx * side * dist
                        val pz = s.z + s.rz * side * dist
                        val py = s.y - 0.5f
                        when {
                            isUrban -> {
                                val bw = 9.0f + rng.nextFloat() * 9f
                                val bh = 22f + rng.nextFloat() * 48f
                                val bd = 9.0f + rng.nextFloat() * 9f
                                if (!isPointClearOfRoad(px, pz, samples, halfW + max(bw, bd) * 0.72f + 5.5f)) continue
                                val baseY = if (spec.theme == TrackTheme.PAULISTA) min(py, 0f) else py
                                val totalH = (py + bh - baseY).coerceAtLeast(18f)
                                buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(bw, totalH, bd), tx = px, ty = baseY + totalH * 0.5f, tz = pz, ry = yaw))
                                // Stepped upper penthouse tier
                                buildings.add(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(bw * 0.72f, 8f, bd * 0.72f, 0.85f, 0.85f), tx = px, ty = baseY + totalH + 4f, tz = pz, ry = yaw))
                                if (spec.theme == TrackTheme.NEON) {
                                    val trimCol = if (side > 0f) spec.accentLightHex else 0xFFF43F5E.toInt()
                                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(bw + 0.5f, 0.65f, bd + 0.5f), tx = px, ty = baseY + totalH + 0.3f, tz = pz, ry = yaw), trimCol))
                                } else if (spec.theme == TrackTheme.VIADUCT && i % 10 == 0) {
                                    val tx2 = px + s.rx * side * 12f
                                    val tz2 = pz + s.rz * side * 12f
                                    if (isPointClearOfRoad(tx2, tz2, samples, halfW + 9f)) {
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(4.2f, 10f, 7), tx = tx2, ty = py + 5f, tz = tz2), 0xFF14532D.toInt()))
                                    }
                                }
                            }
                            isCoastal -> {
                                if ((side > 0f || spec.theme != TrackTheme.RIO_COAST) && isPointClearOfRoad(px, pz, samples, halfW + 7.5f)) {
                                    val trunkH = 5.5f + rng.nextFloat() * 3.0f
                                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.24f, 0.42f, trunkH, 6), tx = px, ty = py + trunkH * 0.5f, tz = pz, rz = side * 0.14f), 0xFF78350F.toInt()))
                                    for (frond in 0 until 4) {
                                        val ang = frond * PI.toFloat() * 0.5f + rng.nextFloat() * 0.4f
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(1.1f, 0.22f, 3.2f, 0.4f, 0.8f), tx = px + cos(ang) * 1.1f, ty = py + trunkH, tz = pz + sin(ang) * 1.1f, ry = -ang, rx = 0.28f), 0xFF16A34A.toInt()))
                                    }
                                }
                                // Monte Carlo Mediterranean hillside villas
                                if (spec.theme == TrackTheme.COASTAL && side > 0f && i % 10 == 0) {
                                    val vw = 10f + rng.nextFloat() * 6f
                                    val vh = 10f + rng.nextFloat() * 14f
                                    val vx = px + s.rx * side * 16f
                                    val vz = pz + s.rz * side * 16f
                                    if (isPointClearOfRoad(vx, vz, samples, halfW + vw * 0.72f + 7f)) {
                                        val vCol = if ((i / 10) % 2 == 0) 0xFFFEF3C7.toInt() else 0xFFFED7AA.toInt()
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(vw, vh, 10f), tx = vx, ty = py + vh * 0.5f, tz = vz, ry = yaw), vCol))
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(vw + 0.8f, 2.2f, 10.8f, 0.65f, 0.65f), tx = vx, ty = py + vh + 1.0f, tz = vz, ry = yaw), 0xFFB45309.toInt()))
                                    }
                                }
                                // Sculpted golden sand dunes on Natal coast
                                if (spec.theme == TrackTheme.NATAL_BRIDGE && i % 15 == 0) {
                                    val dx = px + s.rx * side * 28f
                                    val dz = pz + s.rz * side * 28f
                                    if (isPointClearOfRoad(dx, dz, samples, halfW + 28f)) {
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(22f, 10, 7), tx = dx, ty = py - 2f, tz = dz, sy = 0.42f), 0xFFE6C27A.toInt()))
                                    }
                                }
                            }
                            isForest -> {
                                if (isPointClearOfRoad(px, pz, samples, halfW + 8.5f)) {
                                    val trunkH = 3.2f + rng.nextFloat() * 2.2f
                                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.32f, 0.45f, trunkH, 6), tx = px, ty = py + trunkH * 0.5f, tz = pz), 0xFF5C4033.toInt()))
                                    val crownCol = when (spec.theme) {
                                        TrackTheme.ALPINE -> 0xFF1E3A34.toInt()
                                        TrackTheme.SERRA_RASTRO -> 0xFF1A4D2E.toInt()
                                        else -> 0xFF15803D.toInt()
                                    }
                                    if (spec.theme == TrackTheme.SERRA_RASTRO) {
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(3.8f, 1.4f, 2.2f, 8), tx = px, ty = py + trunkH + 2.4f, tz = pz), crownCol))
                                    } else {
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(2.6f + rng.nextFloat(), 6.2f + rng.nextFloat() * 2.5f, 7), tx = px, ty = py + trunkH + 2.6f, tz = pz), crownCol))
                                    }
                                }
                                if (spec.theme == TrackTheme.SERRA_RASTRO && i % 10 == 0) {
                                    val cx = px + s.rx * side * 26f
                                    val cz = pz + s.rz * side * 26f
                                    if (isPointClearOfRoad(cx, cz, samples, halfW + 19f)) {
                                        val cH = 20f + rng.nextFloat() * 22f
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(16f, cH, 18f, 0.72f, 0.85f), tx = cx, ty = py + cH * 0.42f, tz = cz, ry = yaw), 0xFF334155.toInt()))
                                    }
                                }
                                if (spec.theme == TrackTheme.ALPINE && i % 15 == 0) {
                                    val pkX = px + s.rx * side * 36f
                                    val pkZ = pz + s.rz * side * 36f
                                    if (isPointClearOfRoad(pkX, pkZ, samples, halfW + 24f)) {
                                        val peakH = 30f + rng.nextFloat() * 26f
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(16f, peakH, 6), tx = pkX, ty = py + peakH * 0.5f - 2f, tz = pkZ), 0xFF475569.toInt()))
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(7.5f, peakH * 0.42f, 6), tx = pkX, ty = py + peakH * 0.80f - 2f, tz = pkZ), 0xFFF8FAFC.toInt()))
                                    }
                                    if (i % 30 == 0) {
                                        val cx = px + s.rx * side * 8f
                                        val cz = pz + s.rz * side * 8f
                                        if (isPointClearOfRoad(cx, cz, samples, halfW + 12f)) {
                                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(7f, 4.8f, 8f), tx = cx, ty = py + 2.4f, tz = cz, ry = yaw), 0xFF78350F.toInt()))
                                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(6.2f, 3.2f, 4), tx = cx, ty = py + 6.2f, tz = cz, ry = yaw + 0.78f), 0xFFF8FAFC.toInt()))
                                            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.8f, 1.4f, 0.25f), tx = cx - s.rx * side * 3.55f, ty = py + 2.8f, tz = cz - s.rz * side * 3.55f, ry = yaw), 0xFFFDE047.toInt()))
                                        }
                                    }
                                }
                            }
                            spec.theme == TrackTheme.CANYON -> {
                                if (i % 10 == 0) {
                                    val mx = px + s.rx * side * 22f
                                    val mz = pz + s.rz * side * 22f
                                    if (isPointClearOfRoad(mx, mz, samples, halfW + 22f)) {
                                        val mH = 22f + rng.nextFloat() * 28f
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(10f, 15f, mH, 7), tx = mx, ty = py + mH * 0.5f, tz = mz), 0xFFB45309.toInt()))
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(10.5f, 11.8f, mH * 0.25f, 7), tx = mx, ty = py + mH * 0.72f, tz = mz), 0xFFEA580C.toInt()))
                                    }
                                } else if (isPointClearOfRoad(px, pz, samples, halfW + 7.5f)) {
                                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.34f, 2.5f), tx = px, ty = py + 1.5f, tz = pz), 0xFF15803D.toInt()))
                                }
                            }
                            spec.theme == TrackTheme.INTERLAGOS -> {
                                if (i % 15 == 0) {
                                    val stMatX = s.x + s.rx * side * (halfW + 19f)
                                    val stMatZ = s.z + s.rz * side * (halfW + 19f)
                                    if (isPointClearOfRoad(stMatX, stMatZ, samples, halfW + 14.5f)) {
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(8.5f, 6.4f, 22f, 0.75f, 0.96f), tx = stMatX, ty = py + 3.2f, tz = stMatZ, ry = yaw), 0xFF334155.toInt()))
                                        val roofCol = when ((i / 15) % 3) {
                                            0 -> 0xFF16A34A.toInt(); 1 -> 0xFFFACC15.toInt(); else -> 0xFFF8FAFC.toInt()
                                        }
                                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(9.6f, 0.55f, 22.8f), tx = stMatX, ty = py + 7.4f, tz = stMatZ, ry = yaw), roofCol))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Signature Hero Landmarks placed accurately at milestone chunks
            val progressMid = ((startIdx + endIdx) * 0.5f) / max(1, n - 1)
            val sHero = sMid
            val heroYaw = atan2(sHero.tx, sHero.tz)
            when {
                spec.theme == TrackTheme.COASTAL && startIdx == 0 -> {
                    val cx = sHero.x + sHero.rx * 56f; val cz = sHero.z + sHero.rz * 56f
                    if (isPointClearOfRoad(cx, cz, samples, halfW + 26f)) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(38f, 16f, 22f), tx = cx, ty = sHero.y + 8f, tz = cz, ry = heroYaw), 0xFFFEF3C7.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(9f, 12, 8), tx = cx, ty = sHero.y + 18f, tz = cz, sy = 0.7f), 0xFF0D9488.toInt()))
                        for (side in floatArrayOf(-1f, 1f)) {
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(4.5f, 10, 6), tx = cx + sHero.rx * side * 15f, ty = sHero.y + 18f, tz = cz + sHero.rz * side * 15f), 0xFFD97706.toInt()))
                        }
                    }
                    for (yi in 0..2) {
                        val yx = sHero.x - sHero.rx * (68f + yi * 22f)
                        val yz = sHero.z - sHero.rz * (68f + yi * 22f) + yi * 28f
                        if (isPointClearOfRoad(yx, yz, samples, halfW + 16f)) {
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(6.5f, 2.8f, 22f, 0.45f, 0.90f), tx = yx, ty = -1.5f, tz = yz, ry = heroYaw), 0xFFF8FAFC.toInt()))
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(4.8f, 3.2f, 11f), tx = yx, ty = 1.4f, tz = yz, ry = heroYaw), 0xFFE2E8F0.toInt()))
                        }
                    }
                }
                spec.theme == TrackTheme.INTERLAGOS && startIdx == 0 -> {
                    val px = sHero.x - sHero.rx * (halfW + 22f); val pz = sHero.z - sHero.rz * (halfW + 22f)
                    if (isPointClearOfRoad(px, pz, samples, halfW + 18f)) {
                        buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(16f, 11f, 58f), tx = px, ty = sHero.y + 5.5f, tz = pz, ry = heroYaw))
                        buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(10f, 28f, 10f), tx = px, ty = sHero.y + 14f, tz = pz + 24f, ry = heroYaw))
                        emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(11f, 1.4f, 11f), tx = px, ty = sHero.y + 27f, tz = pz + 24f, ry = heroYaw), 0xFF4ADE80.toInt()))
                    }
                }
                spec.theme == TrackTheme.CANYON && abs(progressMid - 0.56f) < 0.12f -> {
                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(halfW + 7.5f, 1.3f, 8, 22), tx = sHero.x, ty = sHero.y + 1f, tz = sHero.z, ry = heroYaw), 0xFFF59E0B.toInt()))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(halfW + 7.9f, 1.8f, 8, 22), tx = sHero.x, ty = sHero.y + 1f, tz = sHero.z, ry = heroYaw), 0xFF1E293B.toInt()))
                }
                spec.theme == TrackTheme.NEON && abs(progressMid - 0.42f) < 0.14f -> {
                    val fx = sHero.x + sHero.rx * 76f; val fz = sHero.z + sHero.rz * 76f
                    if (isPointClearOfRoad(fx, fz, samples, halfW + 34f)) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.8f, 44f, 2.8f), tx = fx, ty = sHero.y + 20f, tz = fz - 12f, rx = 0.25f), 0xFFE2E8F0.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.8f, 44f, 2.8f), tx = fx, ty = sHero.y + 20f, tz = fz + 12f, rx = -0.25f), 0xFFE2E8F0.toInt()))
                        emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(30f, 1.1f, 8, 28), tx = fx, ty = sHero.y + 42f, tz = fz, ry = heroYaw), 0xFF22D3EE.toInt()))
                        emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(22f, 0.7f, 6, 24), tx = fx, ty = sHero.y + 42f, tz = fz, ry = heroYaw), 0xFFF43F5E.toInt()))
                    }
                }
                spec.theme == TrackTheme.ALPINE && abs(progressMid - 0.35f) < 0.14f -> {
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(halfW + 10f, 1.6f, 8, 24), tx = sHero.x, ty = sHero.y - 2f, tz = sHero.z, ry = heroYaw, rz = 0.18f), 0xFFDC2626.toInt()))
                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(track.roadWidth + 14f, 0.8f, 1.6f), tx = sHero.x, ty = sHero.y + 11.5f, tz = sHero.z, ry = heroYaw), 0xFFFACC15.toInt()))
                }
                spec.theme == TrackTheme.VIADUCT && abs(progressMid - 0.25f) < 0.14f -> {
                    val gx = sHero.x - sHero.rx * (halfW + 28f); val gz = sHero.z - sHero.rz * (halfW + 28f)
                    if (isPointClearOfRoad(gx, gz, samples, halfW + 18f)) {
                        buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(18f, 34f, 22f), tx = gx, ty = sHero.y + 10f, tz = gz, ry = heroYaw))
                        emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(19f, 1.2f, 23f), tx = gx, ty = sHero.y + 27f, tz = gz, ry = heroYaw), 0xFF38BDF8.toInt()))
                    }
                }
                spec.theme == TrackTheme.RIO_COAST -> Unit // Canonical 1x Cristo Redentor & 1x Pão de Açúcar live exclusively in RioWorldBuilder.buildRioHorizonPanorama()
                spec.theme == TrackTheme.PAULISTA && abs(progressMid - 0.35f) < 0.12f -> {
                    val mx = sHero.x + sHero.rx * (halfW + 24f); val mz = sHero.z + sHero.rz * (halfW + 24f)
                    if (isPointClearOfRoad(mx, mz, samples, halfW + 20f)) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(16f, 11f, 34f), tx = mx, ty = sHero.y + 16f, tz = mz, ry = heroYaw), 0xFF334155.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(19f, 2.4f, 36f), tx = mx, ty = sHero.y + 23f, tz = mz, ry = heroYaw), 0xFFDC2626.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(19f, 2.4f, 36f), tx = mx, ty = sHero.y + 9f, tz = mz, ry = heroYaw), 0xFFDC2626.toInt()))
                        for (side in floatArrayOf(-1f, 1f)) {
                            for (endZ in floatArrayOf(-16f, 16f)) {
                                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.2f, 24f, 2.6f), tx = mx + sHero.rx * side * 9f + sHero.tx * endZ, ty = sHero.y + 12f, tz = mz + sHero.rz * side * 9f + sHero.tz * endZ, ry = heroYaw), 0xFFDC2626.toInt()))
                            }
                        }
                    }
                }
                spec.theme == TrackTheme.BRASILIA_EIXAO && abs(progressMid - 0.45f) < 0.12f -> {
                    val bx = sHero.x + sHero.rx * (halfW + 38f); val bz = sHero.z + sHero.rz * (halfW + 38f)
                    if (isPointClearOfRoad(bx, bz, samples, halfW + 24f)) {
                        buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(6f, 44f, 12f), tx = bx, ty = sHero.y + 22f, tz = bz, ry = heroYaw))
                        buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(6f, 44f, 12f), tx = bx + sHero.tx * 9f, ty = sHero.y + 22f, tz = bz + sHero.tz * 9f, ry = heroYaw))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(9f, 14, 8), tx = bx - sHero.tx * 14f, ty = sHero.y + 4f, tz = bz - sHero.tz * 14f, sy = 0.55f), 0xFFF8FAFC.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(8.5f, 3.8f, 5.2f, 14), tx = bx + sHero.tx * 24f, ty = sHero.y + 3f, tz = bz + sHero.tz * 24f), 0xFFF8FAFC.toInt()))
                    }
                }
                spec.theme == TrackTheme.BRASILIA_EIXAO && abs(progressMid - 0.72f) < 0.12f -> {
                    // Iconic Ponte JK 3 sweeping white asymmetric diagonal arches over Lago Paranoá!
                    for (ai in -1..1) {
                        val archS = samples[(startIdx + (endIdx - startIdx) / 2 + ai * 7).coerceIn(0, n - 1)]
                        val ayaw = atan2(archS.tx, archS.tz) + if (ai % 2 == 0) 0.35f else -0.35f
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(halfW + 14f, 1.4f, 8, 28), tx = archS.x, ty = archS.y - 4f, tz = archS.z, ry = ayaw), 0xFFF8FAFC.toInt()))
                    }
                }
                spec.theme == TrackTheme.NATAL_BRIDGE && abs(progressMid - 0.62f) < 0.12f -> {
                    // Ponte Newton Navarro towering cable-stayed A-pylon + fanning stay cables!
                    for (side in floatArrayOf(-1f, 1f)) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(3.0f, 56f, 3.8f), tx = sHero.x + sHero.rx * side * (halfW + 3.5f), ty = sHero.y + 27f, tz = sHero.z + sHero.rz * side * (halfW + 3.5f), rz = -side * 0.14f, ry = heroYaw), 0xFFE2E8F0.toInt()))
                        // Fanning cable stays forward & aft along the deck
                        for (cIdx in 1..4) {
                            val span = cIdx * 10f
                            val hTop = 48f - cIdx * 3.5f
                            val cableLen = hypot(span, hTop)
                            val pitch = atan2(span, hTop)
                            for (dirZ in floatArrayOf(-1f, 1f)) {
                                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.16f, 0.16f, cableLen, 6), tx = sHero.x + sHero.rx * side * (halfW + 2.2f) + sHero.tx * dirZ * span * 0.5f, ty = sHero.y + hTop * 0.5f, tz = sHero.z + sHero.rz * side * (halfW + 2.2f) + sHero.tz * dirZ * span * 0.5f, ry = heroYaw, rx = dirZ * pitch), 0xFFCBD5E1.toInt()))
                            }
                        }
                    }
                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(track.roadWidth + 8f, 1.5f, 2.4f), tx = sHero.x, ty = sHero.y + 50f, tz = sHero.z, ry = heroYaw), 0xFF38BDF8.toInt()))
                }
            }

            if (structs.isNotEmpty() || emissives.isNotEmpty() || buildings.isNotEmpty() || copaWalks.isNotEmpty() || oceanMeshes.isNotEmpty()) {
                val chunkRad = when (spec.theme) {
                    TrackTheme.CYBERPUNK, TrackTheme.FARM -> 420f
                    TrackTheme.RIO_COAST -> 340f
                    else -> 155f
                }
                outChunks.add(
                    SceneryChunkData(
                        cx = sMid.x, cy = sMid.y, cz = sMid.z,
                        radius = chunkRad,
                        structMesh = if (structs.isNotEmpty()) MeshBuilder.merge(structs, forceColors = true).toMesh() else null,
                        emissiveMesh = if (emissives.isNotEmpty()) MeshBuilder.merge(emissives, forceColors = true).toMesh() else null,
                        buildingMesh = if (buildings.isNotEmpty()) MeshBuilder.merge(buildings).toMesh() else null,
                        copacabanaMesh = if (copaWalks.isNotEmpty()) MeshBuilder.merge(copaWalks).toMesh() else null,
                        oceanMesh = if (oceanMeshes.isNotEmpty()) MeshBuilder.merge(oceanMeshes).toMesh() else null
                    )
                )
            }
            startIdx = endIdx
        }
        return outChunks
    }
}
