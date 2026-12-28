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
        val isSantos = spec.theme == TrackTheme.SANTOS_OUTRUN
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
                            } else if (isSantos) {
                                // Santos Out Run: RIGHT (-s.rx) is golden beach & Atlantic Ocean; LEFT (+s.rx) is Jardim da Orla & city!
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
                                if (lat < halfW) {
                                    wy = sNear.y - 10.5f
                                    vr = 0.08f; vg = 0.25f; vb = 0.48f
                                } else {
                                    wy = sNear.y + (wy - sNear.y).coerceIn(-1.2f, 2.2f)
                                    vr = 0x22 / 255f; vg = 0x8C / 255f; vb = 0x42 / 255f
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
        } else if (spec.theme == TrackTheme.SANTOS_OUTRUN) {
            SantosOutRunWorldBuilder.resetSceneState()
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

            when (spec.theme) {
                TrackTheme.CYBERPUNK -> CyberShanghaiBuilder.appendCyberCityChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.FARM -> FarmWorldBuilder.appendFarmChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives
                )
                TrackTheme.RIO_COAST -> {
                    hasRioHero = RioWorldBuilder.appendRioChunk(
                        samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings, copaWalks, oceanMeshes,
                        tunnelZones = spec.tunnelZones
                    )
                }
                TrackTheme.COASTAL -> CoastalAndCanyonWorldBuilder.appendMonteCarloChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings, oceanMeshes
                )
                TrackTheme.CANYON -> CoastalAndCanyonWorldBuilder.appendCanyonChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.NATAL_BRIDGE -> CoastalAndCanyonWorldBuilder.appendNatalChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings, oceanMeshes
                )
                TrackTheme.INTERLAGOS -> MotorsportWorldBuilder.appendInterlagosChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.FOREST -> MotorsportWorldBuilder.appendMonzaChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.VIADUCT -> MotorsportWorldBuilder.appendSpaChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.NEON -> UrbanAndBrazilWorldBuilder.appendSuzukaTokyoChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.PAULISTA -> UrbanAndBrazilWorldBuilder.appendPaulistaChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.BRASILIA_EIXAO -> UrbanAndBrazilWorldBuilder.appendBrasiliaChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings, oceanMeshes
                )
                TrackTheme.ALPINE -> MountainAndSnowWorldBuilder.appendAlpineChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.SERRA_RASTRO -> MountainAndSnowWorldBuilder.appendSerraRastroChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings
                )
                TrackTheme.SANTOS_OUTRUN -> SantosOutRunWorldBuilder.appendSantosOutRunChunk(
                    spec, samples, startIdx, endIdx, halfW, rng, structs, emissives, buildings, copaWalks, oceanMeshes
                )
            }

            if (structs.isNotEmpty() || emissives.isNotEmpty() || buildings.isNotEmpty() || copaWalks.isNotEmpty() || oceanMeshes.isNotEmpty()) {
                val chunkRad = when (spec.theme) {
                    TrackTheme.CYBERPUNK, TrackTheme.FARM -> 420f
                    TrackTheme.RIO_COAST, TrackTheme.COASTAL, TrackTheme.NATAL_BRIDGE,
                    TrackTheme.BRASILIA_EIXAO, TrackTheme.NEON, TrackTheme.PAULISTA,
                    TrackTheme.SANTOS_OUTRUN -> 340f
                    else -> 260f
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
