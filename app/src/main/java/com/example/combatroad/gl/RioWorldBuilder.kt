package com.example.combatroad.gl

import com.example.combatroad.game.TrackMath
import com.example.combatroad.model.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Dedicated sunlit low-poly Rio de Janeiro (Av. Atlântica / Copacabana) scenery builder.
 *
 * Coordinate convention verified against TrackMath.kt (rx = htz, rz = -htx):
 *   +s.rx, +s.rz  ==  SCREEN LEFT  (oceanfront: red-white curb -> Copacabana mosaic -> sand -> foam -> turquoise ocean -> sailboats)
 *   -s.rx, -s.rz  ==  SCREEN RIGHT (landward: red-white curb -> sage-green guardrail -> lamps -> palms -> apartment skyline -> low green slope)
 *
 * Distant horizon icons (1x Pão de Açúcar + Morro da Urca + Bondinho, 1x Corcovado + Cristo Redentor,
 * and distant coastal headlands) live EXCLUSIVELY in [buildRioHorizonPanorama], rendered inside the
 * camera-centered skybox pass so they NEVER enter the track, NEVER repeat, and stay majestically on the horizon!
 */
object RioWorldBuilder {

    private const val COL_TRUNK = 0xFF8D5B34.toInt()
    private const val COL_TRUNK_TOP = 0xFF7A4D2A.toInt()
    private const val COL_FROND_MAIN = 0xFF28B44B.toInt()
    private const val COL_FROND_BRIGHT = 0xFF42CE5C.toInt()
    private const val COL_FROND_DARK = 0xFF1A8C3B.toInt()
    private const val COL_SAND = 0xFFF4E09F.toInt()
    private const val COL_SAND_WET = 0xFFE6CD86.toInt()
    private const val COL_FOAM = 0xFFF0FCFF.toInt()
    private const val COL_BOULEVARD = 0xFFCAD2DB.toInt()
    private const val COL_HILL_GREEN = 0xFF2F9D54.toInt()
    private const val COL_HILL_LIGHT = 0xFF48BA62.toInt()
    private const val COL_HILL_DEEP = 0xFF217A42.toInt()
    private const val COL_HILL_HAZE = 0xFF3E9176.toInt()
    private const val COL_HILL_FAR = 0xFF4FA296.toInt()
    private const val COL_GRANITE = 0xFF797D84.toInt()
    private const val COL_GRANITE_DARK = 0xFF565B63.toInt()
    private const val COL_STATUE_WHITE = 0xFFFCFDFF.toInt()
    private const val COL_PEDESTAL = 0xFFDFE4EA.toInt()
    private const val COL_CABLE = 0xFF334155.toInt()
    private const val COL_POLE = 0xFF758599.toInt()

    private fun unpackR(c: Int) = ((c ushr 16) and 0xFF) / 255f
    private fun unpackG(c: Int) = ((c ushr 8) and 0xFF) / 255f
    private fun unpackB(c: Int) = (c and 0xFF) / 255f

    /**
     * Converts polar skybox azimuth/elevation to world-space coordinates at [dist].
     * At azimuth = 0°, direction is +Z (race start direction on rio-atlantica).
     * Positive azimuth rotates toward +X (SCREEN LEFT / oceanfront side).
     * Negative azimuth rotates toward -X (SCREEN RIGHT / city/Corcovado side).
     */
    private fun polarX(azDeg: Float, dist: Float): Float = sin(azDeg * (PI.toFloat() / 180f)) * dist
    private fun polarZ(azDeg: Float, dist: Float): Float = cos(azDeg * (PI.toFloat() / 180f)) * dist

    /**
     * Builds the SINGLE camera-locked far-horizon Rio de Janeiro panorama drawn inside `drawSky()`.
     * Contains literally:
     *   - 1 Pão de Açúcar + 1 Morro da Urca + 1 Bondinho cable car (LEFT-CENTER horizon, +12°..+21°)
     *   - 1 Corcovado peak + 1 crisp white Cristo Redentor statue (RIGHT-CENTER horizon, -13°)
     *   - Layered distant green bay headlands & far blue-green ridges around the horizon
     *   - Delicate sunlit distant skyline silhouettes across the far bay shore
     * Never collides with the road, never repeats, and stays permanently at the horizon!
     */
    fun buildRioHorizonPanorama(): Mesh {
        val parts = mutableListOf<MeshData>()
        val dist = 104f
        val horizonY = -1.6f

        // 1. Far misty blue-green island capes framing the LEFT ocean horizon (+28° to +102°)
        val farCapes = arrayOf(
            floatArrayOf(36f, 114f, 11.5f, 8.5f),
            floatArrayOf(48f, 112f, 14.0f, 11.2f),
            floatArrayOf(64f, 114f, 16.5f, 9.0f),
            floatArrayOf(82f, 115f, 18.0f, 6.2f),
            floatArrayOf(100f, 116f, 16.0f, 4.4f)
        )
        for ((idx, fc) in farCapes.withIndex()) {
            val az = fc[0]; val d = fc[1]; val r = fc[2]; val h = fc[3]
            val col = if (idx % 2 == 0) COL_HILL_FAR else COL_HILL_HAZE
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r, h, 8),
                        tx = polarX(az, d), ty = horizonY + h * 0.42f, tz = polarZ(az, d)
                    ),
                    col
                )
            )
        }

        // 2. Tiny sunlit white/cream beachfront skyline tucked across the far bay shore (+18° to +48°)
        val rng = Random(1922)
        for (bi in 0..16) {
            val az = 17f + bi * 1.95f
            val bd = 106f + rng.nextFloat() * 4f
            val bw = 1.6f + rng.nextFloat() * 1.4f
            val bh = 2.0f + rng.nextFloat() * 3.4f
            val col = when (bi % 3) {
                0 -> 0xFFF4F1E8.toInt()
                1 -> 0xFFE6EDF4.toInt()
                else -> 0xFFEDE7DC.toInt()
            }
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(bw, bh, 1.8f),
                        tx = polarX(az, bd), ty = horizonY + bh * 0.46f, tz = polarZ(az, bd),
                        ry = -az * (PI.toFloat() / 180f)
                    ),
                    col
                )
            )
        }

        // 3. ONE Morro da Urca (lower rounded green dome) at azimuth +10.5°
        val urcaAz = 10.5f
        val urcaD = 100f
        val urcaX = polarX(urcaAz, urcaD)
        val urcaZ = polarZ(urcaAz, urcaD)
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createSphere(9.4f, 10, 7), tx = urcaX, ty = horizonY + 1.4f, tz = urcaZ, sy = 1.18f),
                COL_HILL_GREEN
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCone(8.2f, 12.2f, 8), tx = urcaX, ty = horizonY + 5.6f, tz = urcaZ),
                COL_HILL_LIGHT
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createBox(2.2f, 1.1f, 2.6f), tx = urcaX, ty = horizonY + 11.4f, tz = urcaZ),
                COL_PEDESTAL
            )
        )

        // 4. ONE Pão de Açúcar (iconic tall granite monolith) at azimuth +20.0°
        val paoAz = 20.0f
        val paoD = 101f
        val paoX = polarX(paoAz, paoD)
        val paoZ = polarZ(paoAz, paoD)
        val paoYaw = -paoAz * (PI.toFloat() / 180f)
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createSphere(10.8f, 10, 7), tx = paoX, ty = horizonY + 2.0f, tz = paoZ, sy = 1.05f),
                COL_HILL_DEEP
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCapsule(6.5f, 15.2f), tx = paoX, ty = horizonY + 10.6f, tz = paoZ, rz = 0.06f),
                COL_GRANITE
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(11.6f, 13.4f, 9.6f, 0.42f, 0.56f), tx = paoX + 0.9f, ty = horizonY + 9.4f, tz = paoZ, ry = paoYaw + 0.35f),
                COL_GRANITE_DARK
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(7.2f, 10.8f, 8.2f, 0.34f, 0.48f), tx = paoX - 2.6f, ty = horizonY + 8.6f, tz = paoZ + 0.6f, ry = paoYaw - 0.25f),
                0xFF93908A.toInt()
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createSphere(5.8f, 8, 6), tx = paoX - 1.4f, ty = horizonY + 17.6f, tz = paoZ, sy = 0.52f),
                COL_HILL_GREEN
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createBox(1.8f, 0.9f, 2.2f), tx = paoX, ty = horizonY + 20.8f, tz = paoZ),
                COL_PEDESTAL
            )
        )

        // 5. ONE Bondinho aerial cable car line + tiny red/white cabin connecting Morro da Urca & Pão de Açúcar!
        val cX0 = urcaX; val cY0 = horizonY + 11.6f; val cZ0 = urcaZ
        val cX1 = paoX; val cY1 = horizonY + 20.8f; val cZ1 = paoZ
        val dx = cX1 - cX0; val dy = cY1 - cY0; val dz = cZ1 - cZ0
        val horiz = hypot(dx, dz).coerceAtLeast(0.1f)
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        val midX = (cX0 + cX1) * 0.5f; val midY = (cY0 + cY1) * 0.5f; val midZ = (cZ0 + cZ1) * 0.5f
        val cableYaw = atan2(dx, dz)
        val cablePitch = -atan2(dy, horiz) + PI.toFloat() * 0.5f
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.12f, 0.12f, len, 5), tx = midX, ty = midY, tz = midZ, ry = cableYaw, rx = cablePitch),
                COL_CABLE
            )
        )
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.25f, 0.95f, 1.55f), tx = midX, ty = midY - 0.95f, tz = midZ, ry = cableYaw), 0xFFF8FAFC.toInt()))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.30f, 0.36f, 1.60f), tx = midX, ty = midY - 1.28f, tz = midZ, ry = cableYaw), 0xFFDC2626.toInt()))

        // 6. Gentle low distant hills connecting the center horizon behind the city (between +4° and -8°)
        for ((az, d, r, h, col) in listOf(
            arrayOf(2.5f, 108f, 13.5f, 10.5f, COL_HILL_HAZE.toFloat()),
            arrayOf(-4.5f, 107f, 14.0f, 12.0f, COL_HILL_GREEN.toFloat())
        )) {
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createCone(r, h, 8), tx = polarX(az, d), ty = horizonY + h * 0.44f, tz = polarZ(az, d)),
                    col.toInt()
                )
            )
        }

        // 7. ONE Corcovado peak + ONE crisp white Cristo Redentor statue at RIGHT-CENTER horizon (-13.5°)!
        val cristoAz = -13.5f
        val cristoD = dist
        val cristoX = polarX(cristoAz, cristoD)
        val cristoZ = polarZ(cristoAz, cristoD)
        val faceYaw = cristoAz * (PI.toFloat() / 180f)
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCone(16.5f, 22.8f, 9), tx = cristoX, ty = horizonY + 10.6f, tz = cristoZ),
                COL_HILL_GREEN
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCone(11.5f, 18.8f, 7), tx = cristoX - 4.2f, ty = horizonY + 8.6f, tz = cristoZ + 2.5f),
                COL_HILL_DEEP
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(8.6f, 12.8f, 7.2f, 0.42f, 0.44f), tx = cristoX + 1.0f, ty = horizonY + 16.5f, tz = cristoZ - 0.8f, ry = faceYaw),
                COL_GRANITE_DARK
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(6.8f, 10.2f, 6.2f, 0.46f, 0.50f), tx = cristoX - 1.5f, ty = horizonY + 15.8f, tz = cristoZ + 0.5f, ry = faceYaw + 0.45f),
                COL_GRANITE
            )
        )
        // Summit pedestal + Cristo Redentor silhouette facing the avenue!
        val sumY = horizonY + 21.8f
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.8f, 1.8f, 2.8f), tx = cristoX, ty = sumY + 0.8f, tz = cristoZ, ry = faceYaw), COL_PEDESTAL))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(1.35f, 4.9f, 1.0f, 0.78f, 0.86f), tx = cristoX, ty = sumY + 4.1f, tz = cristoZ, ry = faceYaw), COL_STATUE_WHITE))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(6.2f, 0.78f, 0.68f), tx = cristoX, ty = sumY + 5.6f, tz = cristoZ, ry = faceYaw), COL_STATUE_WHITE))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.72f, 8, 6), tx = cristoX, ty = sumY + 7.0f, tz = cristoZ), COL_STATUE_WHITE))

        // 8. Soft lush rolling hills wrapping along the RIGHT landward horizon (-24° to -150°)
        val rightHills = arrayOf(
            floatArrayOf(-28f, 108f, 18f, 16.5f),
            floatArrayOf(-45f, 110f, 22f, 14.2f),
            floatArrayOf(-65f, 112f, 24f, 12.8f),
            floatArrayOf(-88f, 112f, 25f, 11.4f),
            floatArrayOf(-112f, 112f, 24f, 9.8f),
            floatArrayOf(-136f, 114f, 22f, 8.6f)
        )
        for ((idx, rh) in rightHills.withIndex()) {
            val az = rh[0]; val d = rh[1]; val r = rh[2]; val h = rh[3]
            val col = when (idx % 3) {
                0 -> COL_HILL_LIGHT
                1 -> COL_HILL_GREEN
                else -> COL_HILL_DEEP
            }
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(r, h, 8),
                        tx = polarX(az, d), ty = horizonY + h * 0.42f, tz = polarZ(az, d)
                    ),
                    col
                )
            )
        }

        // 9. Low distant coastal headland behind start (155° to -160°) for natural rearview mirror backdrop
        for ((idx, az) in floatArrayOf(140f, 165f, -168f).withIndex()) {
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCone(20f, 9.5f + idx * 1.4f, 8),
                        tx = polarX(az, 114f), ty = horizonY + 4.0f, tz = polarZ(az, 114f)
                    ),
                    if (idx % 2 == 0) COL_HILL_FAR else COL_HILL_HAZE
                )
            )
        }

        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    /**
     * Appends a continuous lofted ribbon along track samples [startIdx..endIdx] using signed
     * lateral offsets along +s.rx (SCREEN LEFT is positive!).
     * Guarantees outward UP normal (+Y) under GL_CULL_FACE because dLow < dHigh.
     */
    private fun buildLateralRibbon(
        samples: List<TrackSample>,
        startIdx: Int,
        endIdx: Int,
        dLow: Float,
        dHigh: Float,
        yOffLow: Float,
        yOffHigh: Float,
        colorLow: Int,
        colorHigh: Int,
        uScale: Float = 1f,
        vTileMeters: Float = 12f,
        waveAmpLow: Float = 0f,
        waveAmpHigh: Float = 0f,
        waveFreq: Float = 0.14f,
        includeColors: Boolean = true,
        normalSlopeUpX: Float = 0f
    ): MeshData? {
        val last = min(samples.lastIndex, endIdx)
        val first = max(0, startIdx)
        if (last <= first) return null

        val count = last - first + 1
        val stride = if (includeColors) 12 else 8
        val verts = FloatArray(count * 2 * stride)
        val indices = IntArray((count - 1) * 6)

        val rL = unpackR(colorLow); val gL = unpackG(colorLow); val bL = unpackB(colorLow)
        val rH = unpackR(colorHigh); val gH = unpackG(colorHigh); val bH = unpackB(colorHigh)

        var vPtr = 0
        var iPtr = 0
        for (k in 0 until count) {
            val s = samples[first + k]
            val wave = if (waveAmpLow != 0f || waveAmpHigh != 0f) sin(s.arcLength * waveFreq) else 0f
            val offL = dLow + wave * waveAmpLow
            val offH = dHigh + wave * waveAmpHigh
            val v = s.arcLength / vTileMeters

            val ny = if (normalSlopeUpX != 0f) 1f / hypot(1f, normalSlopeUpX) else 1f
            val nxLat = if (normalSlopeUpX != 0f) normalSlopeUpX * ny else 0f
            val nx = s.rx * nxLat
            val nz = s.rz * nxLat

            verts[vPtr++] = s.x + s.rx * offL
            verts[vPtr++] = s.y + yOffLow
            verts[vPtr++] = s.z + s.rz * offL
            verts[vPtr++] = nx; verts[vPtr++] = ny; verts[vPtr++] = nz
            verts[vPtr++] = 0f; verts[vPtr++] = v
            if (includeColors) {
                verts[vPtr++] = rL; verts[vPtr++] = gL; verts[vPtr++] = bL; verts[vPtr++] = 1f
            }

            verts[vPtr++] = s.x + s.rx * offH
            verts[vPtr++] = s.y + yOffHigh
            verts[vPtr++] = s.z + s.rz * offH
            verts[vPtr++] = nx; verts[vPtr++] = ny; verts[vPtr++] = nz
            verts[vPtr++] = uScale; verts[vPtr++] = v
            if (includeColors) {
                verts[vPtr++] = rH; verts[vPtr++] = gH; verts[vPtr++] = bH; verts[vPtr++] = 1f
            }

            if (k < count - 1) {
                val a = k * 2
                val b = a + 1
                val c = a + 2
                val d = a + 3
                indices[iPtr++] = a; indices[iPtr++] = c; indices[iPtr++] = d
                indices[iPtr++] = a; indices[iPtr++] = d; indices[iPtr++] = b
            }
        }
        return MeshData(verts, indices, includeColors)
    }

    private fun addPalmTree(
        structs: MutableList<MeshData>,
        px: Float,
        py: Float,
        pz: Float,
        leanX: Float,
        leanZ: Float,
        scale: Float,
        rng: Random
    ) {
        val h1 = 2.8f * scale
        val h2 = 3.0f * scale
        val h3 = 2.4f * scale
        val totalH = h1 + h2 + h3

        val leanAng = atan2(leanX, leanZ)
        val seg1 = MeshBuilder.createCylinder(0.28f * scale, 0.38f * scale, h1, 6)
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(seg1, tx = px, ty = py + h1 * 0.5f, tz = pz, rz = leanX * 0.14f, rx = leanZ * 0.10f), COL_TRUNK))

        val midX = px + leanX * 0.36f * scale
        val midZ = pz + leanZ * 0.36f * scale
        val seg2 = MeshBuilder.createCylinder(0.22f * scale, 0.28f * scale, h2, 6)
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(seg2, tx = midX, ty = py + h1 + h2 * 0.45f, tz = midZ, rz = leanX * 0.20f, rx = leanZ * 0.14f), COL_TRUNK))

        val topX = px + leanX * 0.88f * scale
        val topZ = pz + leanZ * 0.88f * scale
        val crownY = py + totalH * 0.92f
        val seg3 = MeshBuilder.createCylinder(0.16f * scale, 0.22f * scale, h3, 6)
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(seg3, tx = topX, ty = py + h1 + h2 + h3 * 0.38f, tz = topZ, rz = leanX * 0.16f, rx = leanZ * 0.10f), COL_TRUNK_TOP))

        for (cIdx in 0 until 3) {
            val cAng = cIdx * 2.09f + leanAng
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createSphere(0.20f * scale, 5, 4),
                        tx = topX + cos(cAng) * 0.25f * scale,
                        ty = crownY - 0.18f * scale,
                        tz = topZ + sin(cAng) * 0.25f * scale
                    ),
                    0xFF5C3A21.toInt()
                )
            )
        }

        val baseYaw = rng.nextFloat() * PI.toFloat() * 2f
        for (f in 0 until 7) {
            val ang = baseYaw + f * (PI.toFloat() * 2f / 7f) + (rng.nextFloat() - 0.5f) * 0.14f
            val fCol = if (f % 2 == 0) COL_FROND_MAIN else COL_FROND_DARK
            val frondLen = (3.1f + (f % 3) * 0.42f) * scale
            val innerLen = frondLen * 0.55f
            val outerLen = frondLen * 0.60f
            val tiltUp = 0.34f - (f % 2) * 0.18f

            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(1.08f * scale, 0.16f * scale, innerLen, 0.58f, 1.0f),
                        tx = topX + cos(ang) * (innerLen * 0.46f),
                        ty = crownY + tiltUp * scale,
                        tz = topZ + sin(ang) * (innerLen * 0.46f),
                        ry = -ang + PI.toFloat() * 0.5f,
                        rx = -0.22f
                    ),
                    fCol
                )
            )
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(0.84f * scale, 0.11f * scale, outerLen, 0.16f, 1.0f),
                        tx = topX + cos(ang) * (innerLen * 0.92f + outerLen * 0.36f),
                        ty = crownY + (tiltUp - 0.44f) * scale,
                        tz = topZ + sin(ang) * (innerLen * 0.92f + outerLen * 0.36f),
                        ry = -ang + PI.toFloat() * 0.5f,
                        rx = 0.50f
                    ),
                    if (f % 2 == 0) COL_FROND_BRIGHT else fCol
                )
            )
        }
    }

    private fun addBeachUmbrellaAndChairs(
        structs: MutableList<MeshData>,
        ux: Float,
        uy: Float,
        uz: Float,
        yaw: Float,
        colorHex: Int
    ) {
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.09f, 0.12f, 3.2f, 6), tx = ux, ty = uy + 1.6f, tz = uz),
                0xFFF8FAFC.toInt()
            )
        )
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCone(2.65f, 1.02f, 8), tx = ux, ty = uy + 3.25f, tz = uz, ry = yaw),
                colorHex
            )
        )
        val rx = cos(yaw); val rz = -sin(yaw)
        val chairCol = if (colorHex == 0xFFFACC15.toInt()) 0xFF0284C7.toInt() else 0xFFD97706.toInt()
        for (side in floatArrayOf(-1.35f, 1.35f)) {
            val cx = ux + rx * side
            val cz = uz + rz * side
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.9f, 0.18f, 2.0f), tx = cx, ty = uy + 0.32f, tz = cz, ry = yaw),
                    chairCol
                )
            )
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.9f, 0.15f, 0.85f), tx = cx - sin(yaw) * 0.72f, ty = uy + 0.64f, tz = cz - cos(yaw) * 0.72f, ry = yaw, rx = -0.58f),
                    chairCol
                )
            )
        }
    }

    private fun addSailboat(
        structs: MutableList<MeshData>,
        bx: Float,
        waterY: Float,
        bz: Float,
        yaw: Float,
        scale: Float,
        hullHex: Int
    ) {
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(3.8f * scale, 1.8f * scale, 13.0f * scale, 0.56f, 0.92f), tx = bx, ty = waterY + 0.6f * scale, tz = bz, ry = yaw),
                hullHex
            )
        )
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(2.5f * scale, 1.3f * scale, 4.8f * scale, 0.75f, 0.85f), tx = bx, ty = waterY + 2.0f * scale, tz = bz, ry = yaw),
                0xFFFCFDFF.toInt()
            )
        )
        val mastH = 13.5f * scale
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.16f * scale, 0.20f * scale, mastH, 6), tx = bx, ty = waterY + 1.8f * scale + mastH * 0.5f, tz = bz),
                0xFFE2E8F0.toInt()
            )
        )
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.20f * scale, mastH * 0.84f, 6.0f * scale, 0.12f, 0.08f), tx = bx + sin(yaw) * 2.1f * scale, ty = waterY + 2.6f * scale + mastH * 0.38f, tz = bz + cos(yaw) * 2.1f * scale, ry = yaw),
                0xFFFFFFFF.toInt()
            )
        )
    }

    private fun addBroadleafTree(
        structs: MutableList<MeshData>,
        tx: Float,
        ty: Float,
        tz: Float,
        scale: Float,
        rng: Random
    ) {
        val h = 4.2f * scale
        // Tapered curved trunk + two forks
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.26f * scale, 0.42f * scale, h, 7), tx = tx, ty = ty + h * 0.48f, tz = tz, rz = (rng.nextFloat() - 0.5f) * 0.16f),
                0xFF6B472B.toInt()
            )
        )
        // Lush multi-cluster low-poly faceted green canopy matching images 2 & 4
        val greens = intArrayOf(0xFF2FA346.toInt(), 0xFF3FB852.toInt(), 0xFF24853B.toInt(), 0xFF53C962.toInt())
        val puffs = arrayOf(
            floatArrayOf(0f, h + 1.4f * scale, 0f, 2.75f * scale, 0.72f),
            floatArrayOf(-1.65f * scale, h + 0.8f * scale, 0.9f * scale, 2.0f * scale, 0.76f),
            floatArrayOf(1.6f * scale, h + 0.9f * scale, -0.7f * scale, 2.15f * scale, 0.74f),
            floatArrayOf(0.5f * scale, h + 2.35f * scale, 0.6f * scale, 1.8f * scale, 0.78f),
            floatArrayOf(-0.8f * scale, h + 1.95f * scale, -1.1f * scale, 1.65f * scale, 0.75f)
        )
        for ((idx, pf) in puffs.withIndex()) {
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createSphere(pf[3], 7, 5),
                        tx = tx + pf[0], ty = ty + pf[1], tz = tz + pf[2], sy = pf[4]
                    ),
                    greens[(idx + rng.nextInt(greens.size)) % greens.size]
                )
            )
        }
    }

    private fun addRioApartmentBuilding(
        structs: MutableList<MeshData>,
        bx: Float,
        by: Float,
        bz: Float,
        yaw: Float,
        width: Float,
        height: Float,
        depth: Float,
        facadeHex: Int,
        accentHex: Int
    ) {
        val windowDark = 0xFF334C61.toInt()
        val balconyWhite = 0xFFF3EFE6.toInt()
        // Core sunlit facade block
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width, height, depth), tx = bx, ty = by + height * 0.5f - 1.0f, tz = bz, ry = yaw), facadeHex))
        // Ground-floor commercial podium trim
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.45f, 2.8f, depth + 0.45f), tx = bx, ty = by + 0.5f, tz = bz, ry = yaw), accentHex))
        // Protruding horizontal balcony slab bands + recessed window ribbons wrapping every side!
        val floors = ((height - 3.6f) / 3.4f).toInt().coerceIn(3, 10)
        for (fl in 0 until floors) {
            val fy = by + 3.2f + fl * 3.4f
            // Dark recessed window band wrapping around facade
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.14f, 1.55f, depth + 0.14f), tx = bx, ty = fy + 0.7f, tz = bz, ry = yaw), windowDark))
            // Crisp white horizontal balcony slab ledge casting strong Brazilian sunlight lines
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.65f, 0.46f, depth + 0.65f), tx = bx, ty = fy - 0.18f, tz = bz, ry = yaw), balconyWhite))
        }
        // Rooftop parapet cornice, penthouse mechanical box & Brazilian rooftop water tank
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.55f, 0.9f, depth + 0.55f), tx = bx, ty = by + height - 0.6f, tz = bz, ry = yaw), balconyWhite))
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width * 0.58f, 3.0f, depth * 0.58f), tx = bx, ty = by + height + 1.0f, tz = bz, ry = yaw), accentHex))
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width * 0.28f, 2.1f, depth * 0.28f), tx = bx, ty = by + height + 3.2f, tz = bz, ry = yaw), balconyWhite))
    }

    private fun addGlassTower(
        structs: MutableList<MeshData>,
        tx: Float,
        ty: Float,
        tz: Float,
        yaw: Float,
        width: Float,
        height: Float,
        depth: Float,
        tintHex: Int
    ) {
        val mullionHex = 0xFFD9E6F2.toInt()
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width, height, depth), tx = tx, ty = ty + height * 0.5f - 1.0f, tz = tz, ry = yaw), tintHex))
        val bands = (height / 5.5f).toInt().coerceIn(4, 12)
        for (b in 1..bands) {
            val fy = ty + b * 5.2f
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.35f, 0.48f, depth + 0.35f), tx = tx, ty = fy, tz = tz, ry = yaw), mullionHex))
        }
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width * 0.72f, 2.6f, depth * 0.72f), tx = tx, ty = ty + height + 0.3f, tz = tz, ry = yaw), mullionHex))
    }

    private fun addColonialTownhouse(
        structs: MutableList<MeshData>,
        bx: Float,
        by: Float,
        bz: Float,
        yaw: Float,
        width: Float,
        height: Float,
        depth: Float,
        facadeHex: Int
    ) {
        val trimHex = 0xFFF8F4EC.toInt()
        val windowDark = 0xFF2A3B4C.toInt()
        val shutterHex = 0xFF3E635A.toInt()
        val roofHex = 0xFFBE583C.toInt()
        val ironHex = 0xFF25303A.toInt()
        val cosY = cos(yaw); val sinY = sin(yaw)

        // Main painted colonial plaster facade
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width, height, depth), tx = bx, ty = by + height * 0.5f - 0.5f, tz = bz, ry = yaw), facadeHex))
        // White corner pilasters & ground plinth
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.22f, 0.85f, depth + 0.22f), tx = bx, ty = by + 0.05f, tz = bz, ry = yaw), trimHex))
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                val lx = sx * (width * 0.5f)
                val lz = sz * (depth * 0.5f)
                val px = bx + cosY * lx + sinY * lz
                val pz = bz - sinY * lx + cosY * lz
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.46f, height + 0.1f, 0.46f), tx = px, ty = by + height * 0.5f - 0.5f, tz = pz, ry = yaw), trimHex))
            }
        }
        // Molded white parapet cornice & sloped terracotta clay-tile roof
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.7f, 0.72f, depth + 0.7f), tx = bx, ty = by + height - 0.25f, tz = bz, ry = yaw), trimHex))
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(width + 0.8f, 2.35f, depth + 0.8f, 0.96f, 0.22f), tx = bx, ty = by + height + 1.15f, tz = bz, ry = yaw), roofHex))
        // Front/back arched shuttered windows with wrought-iron balconies + side windows facing oncoming traffic
        val floors = (height / 4.0f).toInt().coerceIn(2, 4)
        val frontCols = (width / 3.3f).toInt().coerceIn(2, 5)
        for (fl in 0 until floors) {
            val wy = by + 2.3f + fl * 3.7f
            // Front & back faces (along local Z)
            for (co in 0 until frontCols) {
                val lat = (co - (frontCols - 1) * 0.5f) * 2.9f
                val frontOff = depth * 0.51f
                for (side in floatArrayOf(-1f, 1f)) {
                    val wx = bx + cosY * lat + sinY * (frontOff * side)
                    val wz = bz - sinY * lat + cosY * (frontOff * side)
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.58f, 2.35f, 0.16f), tx = wx, ty = wy, tz = wz, ry = yaw), trimHex))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.18f, 2.02f, 0.22f), tx = wx, ty = wy - 0.04f, tz = wz, ry = yaw), windowDark))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.62f, 0.22f, 0.42f), tx = wx, ty = wy - 1.12f, tz = wz, ry = yaw), trimHex))
                    if (fl > 0) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.52f, 0.42f, 0.08f), tx = wx + sinY * side * 0.18f, ty = wy - 0.80f, tz = wz + cosY * side * 0.18f, ry = yaw), ironHex))
                    }
                }
            }
            // Side faces facing the avenue (along local X — crucial for street-level views!)
            val sideCols = (depth / 3.4f).toInt().coerceIn(2, 4)
            for (co in 0 until sideCols) {
                val lat = (co - (sideCols - 1) * 0.5f) * 2.9f
                val sideOff = width * 0.51f
                for (side in floatArrayOf(-1f, 1f)) {
                    val wx = bx + cosY * (sideOff * side) + sinY * lat
                    val wz = bz - sinY * (sideOff * side) + cosY * lat
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.16f, 2.32f, 1.56f), tx = wx, ty = wy, tz = wz, ry = yaw), trimHex))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.22f, 1.98f, 1.14f), tx = wx, ty = wy - 0.04f, tz = wz, ry = yaw), shutterHex))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.42f, 0.20f, 1.62f), tx = wx, ty = wy - 1.10f, tz = wz, ry = yaw), trimHex))
                }
            }
        }
    }

    /**
     * Emits ONE real curved semicircular white masonry arch bay (piers + curved arch ring + solid spandrel walls
     * up to [topY] + warm cream inner soffit lining) along sample basis [s].
     */
    private fun addCurvedArchBay(
        structs: MutableList<MeshData>,
        s: TrackSample,
        centerLat: Float,
        baseY: Float,
        bayWidth: Float,
        pierWidth: Float,
        springY: Float,
        archRadius: Float,
        topY: Float,
        depth: Float,
        segs: Int,
        mainHex: Int,
        soffitHex: Int
    ) {
        val halfBay = bayWidth * 0.5f
        val clearHalf = (halfBay - pierWidth * 0.5f).coerceAtLeast(1.0f)
        val rxArch = clearHalf.coerceAtMost(archRadius)
        val ryArch = (topY - springY - 0.9f).coerceAtLeast(1.2f).coerceAtMost(archRadius * 1.18f)

        fun placeBox(w: Float, h: Float, d: Float, lat: Float, up: Float, col: Int, rz: Float = 0f) {
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMeshBasis(
                        MeshBuilder.transformMesh(MeshBuilder.createBox(w, h, d), rz = rz),
                        tx = s.x + s.rx * (centerLat + lat),
                        ty = baseY + up,
                        tz = s.z + s.rz * (centerLat + lat),
                        rx = s.rx, ry = s.ry, rz = s.rz,
                        ux = s.ux, uy = s.uy, uz = s.uz,
                        fx = s.tx, fy = s.ty, fz = s.tz
                    ),
                    col
                )
            )
        }

        // Left & right vertical pier legs below the arch spring line
        val pierH = (springY + 0.25f).coerceAtLeast(0.6f)
        for (side in floatArrayOf(-1f, 1f)) {
            placeBox(pierWidth, pierH, depth, side * halfBay, pierH * 0.5f - 0.1f, mainHex)
            // Subtle molded stone impost cap right where the arch curves begin
            placeBox(pierWidth + 0.42f, 0.46f, depth + 0.36f, side * halfBay, springY, soffitHex)
        }

        // Curved semicircular arch voussoir segments + solid vertical spandrel fill blocks up to topY!
        for (k in 0 until segs) {
            val a0 = PI.toFloat() * (1f - k.toFloat() / segs)
            val a1 = PI.toFloat() * (1f - (k + 1).toFloat() / segs)
            val x0 = cos(a0) * rxArch
            val y0 = springY + sin(a0) * ryArch
            val x1 = cos(a1) * rxArch
            val y1 = springY + sin(a1) * ryArch
            val mx = (x0 + x1) * 0.5f
            val my = (y0 + y1) * 0.5f
            val segW = hypot(x1 - x0, y1 - y0) + 0.16f
            val ang = atan2(y1 - y0, x1 - x0)

            // Recessed shadow inner arch soffit ring
            placeBox(segW, 0.58f, depth + 0.04f, mx, my, soffitHex, rz = ang)

            // Solid vertical spandrel column filling cleanly from arch curve up to deck cornice!
            val spTop = topY
            val spBot = min(y0, y1) + 0.18f
            val spH = (spTop - spBot).coerceAtLeast(0.35f)
            val colW = abs(x1 - x0) + 0.22f
            placeBox(colW, spH, depth, mx, spBot + spH * 0.5f, mainHex)
        }
    }

    /**
     * Builds the iconic white double-tiered curved Arcos da Lapa aqueduct sweeping all the way across
     * the highway valley right after the tunnel exit (matching Reference Image 5)!
     */
    private fun addArcosDaLapa(
        structs: MutableList<MeshData>,
        s: TrackSample,
        halfW: Float
    ) {
        val white = 0xFFF4F1E8.toInt()
        val creamShade = 0xFFD9D3C3.toInt()
        val railMetal = 0xFF334155.toInt()
        val tramYellow = 0xFFFACC15.toInt()
        val tramDark = 0xFF1F2937.toInt()

        val lowerTopY = 13.8f
        val upperBaseY = 14.4f
        val upperTopY = 21.6f
        val lowerDepth = 4.6f
        val upperDepth = 3.8f

        fun placeSpanBox(w: Float, h: Float, d: Float, lat: Float, up: Float, col: Int) {
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMeshBasis(
                        MeshBuilder.createBox(w, h, d),
                        tx = s.x + s.rx * lat, ty = s.y + up, tz = s.z + s.rz * lat,
                        rx = s.rx, ry = s.ry, rz = s.rz,
                        ux = s.ux, uy = s.uy, uz = s.uz,
                        fx = s.tx, fy = s.ty, fz = s.tz
                    ),
                    col
                )
            )
        }

        // 1. GRAND LOWER HIGHWAY ARCH spanning completely clear over the roadway (no center obstacle!)
        val roadArchHalf = halfW + 2.6f
        addCurvedArchBay(
            structs, s, centerLat = 0f, baseY = s.y - 0.5f,
            bayWidth = roadArchHalf * 2f + 3.2f, pierWidth = 3.8f,
            springY = 6.2f, archRadius = roadArchHalf, topY = lowerTopY,
            depth = lowerDepth + 0.5f, segs = 12,
            mainHex = white, soffitHex = creamShade
        )

        // 2. FLANKING LOWER CLASSIC CURVED ARCHES stretching across both sides of the valley!
        val sideBay = 9.4f
        val sideCount = 7
        for (side in floatArrayOf(-1f, 1f)) {
            val anchorLat = side * (roadArchHalf + 1.6f + sideBay * 0.5f)
            for (bi in 0 until sideCount) {
                val cLat = anchorLat + side * bi * sideBay
                addCurvedArchBay(
                    structs, s, centerLat = cLat, baseY = s.y - 0.5f,
                    bayWidth = sideBay, pierWidth = 1.9f,
                    springY = 7.4f, archRadius = 4.0f, topY = lowerTopY,
                    depth = lowerDepth, segs = 8,
                    mainHex = white, soffitHex = creamShade
                )
            }
        }

        val totalSpan = (roadArchHalf + 1.6f + sideCount * sideBay) * 2f + 6f

        // 3. Thick molded white horizontal cornice deck separating lower and upper arcades
        placeSpanBox(totalSpan, 1.35f, lowerDepth + 0.8f, 0f, lowerTopY + 0.25f, white)
        placeSpanBox(totalSpan, 0.35f, lowerDepth + 1.1f, 0f, lowerTopY + 0.92f, creamShade)

        // 4. UPPER SIGNATURE CURVED ARCADE (rhythmic smaller semicircular white arches all the way across!)
        val uBay = 5.4f
        val uHalfCount = (totalSpan * 0.5f / uBay).toInt()
        for (ui in -uHalfCount..uHalfCount) {
            addCurvedArchBay(
                structs, s, centerLat = ui * uBay, baseY = s.y + upperBaseY,
                bayWidth = uBay, pierWidth = 1.25f,
                springY = 3.2f, archRadius = 2.2f, topY = upperTopY - upperBaseY,
                depth = upperDepth, segs = 6,
                mainHex = white, soffitHex = creamShade
            )
        }

        // 5. Top aqueduct parapet cornice + subtle cream shadow band
        placeSpanBox(totalSpan, 1.35f, upperDepth + 0.65f, 0f, upperTopY + 0.55f, white)
        placeSpanBox(totalSpan, 0.35f, upperDepth + 0.88f, 0f, upperTopY - 0.02f, creamShade)

        // 6. Overhead Santa Teresa tram catenary poles & wire!
        placeSpanBox(totalSpan, 0.16f, 0.16f, 0f, upperTopY + 5.2f, railMetal)
        var mLat = -totalSpan * 0.45f
        while (mLat <= totalSpan * 0.45f) {
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMeshBasis(
                        MeshBuilder.createCylinder(0.12f, 0.16f, 4.4f, 6),
                        tx = s.x + s.rx * mLat, ty = s.y + upperTopY + 3.2f, tz = s.z + s.rz * mLat,
                        rx = s.rx, ry = s.ry, rz = s.rz, ux = s.ux, uy = s.uy, uz = s.uz, fx = s.tx, fy = s.ty, fz = s.tz
                    ),
                    railMetal
                )
            )
            mLat += 16f
        }

        // 7. Classic YELLOW Santa Teresa Bondinho tram crossing high atop the arches!
        val tramLat = 3.5f
        val tramY = upperTopY + 2.25f
        placeSpanBox(8.6f, 2.3f, 2.35f, tramLat, tramY, tramYellow)
        placeSpanBox(8.8f, 0.92f, 2.42f, tramLat, tramY + 0.38f, tramDark) // open side window band
        placeSpanBox(8.9f, 0.45f, 2.55f, tramLat, tramY + 1.32f, white)    // classic white tram roof
        placeSpanBox(7.2f, 0.45f, 1.85f, tramLat, tramY - 1.15f, tramDark) // bogie undercarriage
        placeSpanBox(0.14f, 1.8f, 0.14f, tramLat, tramY + 2.25f, railMetal)// trolley pole touching catenary wire
    }

    fun appendRioChunk(
        samples: List<TrackSample>,
        startIdx: Int,
        endIdx: Int,
        halfW: Float,
        rng: Random,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        buildings: MutableList<MeshData>,
        copaWalks: MutableList<MeshData>,
        oceanMeshes: MutableList<MeshData>,
        tunnelZones: List<TrackZoneRange> = emptyList()
    ): Boolean {
        val n = samples.size
        val beachColors = intArrayOf(
            0xFFFACC15.toInt(), // sunny yellow
            0xFF38BDF8.toInt(), // sky blue
            0xFFEF4444.toInt(), // coral red
            0xFFFCFDFF.toInt()  // crisp white
        )
        val colonialColors = intArrayOf(
            0xFFE7A977.toInt(), // warm ochre
            0xFFD97C6A.toInt(), // coral terracotta
            0xFF7CB7AD.toInt(), // soft coastal teal
            0xFFEDE2C8.toInt(), // cream limewash
            0xFFE6C275.toInt(), // golden colonial
            0xFFCC9999.toInt()  // dusty rose
        )
        val aptFacades = intArrayOf(
            0xFFF1EAE0.toInt(), // crisp warm cream
            0xFFE9DEC9.toInt(), // sunlit coastal sand
            0xFFE3D2C4.toInt(), // soft peach stucco
            0xFFDCE6EC.toInt(), // pale sea-breeze blue-white
            0xFFE8D8CE.toInt()  // warm plaster blush
        )
        val aptAccents = intArrayOf(
            0xFFCBBBA9.toInt(),
            0xFFB8A392.toInt(),
            0xFFC4927B.toInt(),
            0xFFA6B9C7.toInt(),
            0xFF9FB0A4.toInt()
        )
        val glassTints = intArrayOf(0xFF7CA4C4.toInt(), 0xFF6B8FB0.toInt(), 0xFF8FB4CE.toInt())
        val rockColors = intArrayOf(0xFF8C7B6B.toInt(), 0xFF736455.toInt(), 0xFF9E8D7C.toInt(), 0xFF6B655D.toInt(), 0xFF847260.toInt())

        val firstTun = tunnelZones.firstOrNull()
        val tunStart = firstTun?.start ?: 0.44f
        val tunEnd = firstTun?.end ?: 0.60f
        val beachEnd = (tunStart - 0.12f).coerceIn(0.28f, 0.36f)
        val cliffStart = (beachEnd - 0.02f).coerceAtLeast(0.24f)

        val segStart = startIdx.coerceAtLeast(0)
        val segEnd = min(endIdx, n - 1)
        val denom = max(1, n - 1).toFloat()
        val midProg = ((segStart + segEnd) * 0.5f) / denom
        val isBeachStage = midProg < beachEnd
        val isCliffApproach = midProg in cliffStart..(tunStart + 0.01f)
        val chunkHasOpenRoad = (segStart..segEnd).any { idx ->
            !samples[idx].inLoop && !TrackMath.isProgressInZones(idx / denom, tunnelZones)
        }

        // 1. CONTINUOUS LOFTED RIBBONS (Beachfront -> Cliff Sidewalk -> Lapa Colonial Avenue)
        if (chunkHasOpenRoad && segEnd > segStart) {
            if (isBeachStage) {
                // LEFT (+s.rx): Wide iconic wavy black-and-white Copacabana mosaic sidewalk
                buildLateralRibbon(
                    samples, segStart, segEnd,
                    dLow = halfW + 1.42f, dHigh = halfW + 10.6f,
                    yOffLow = 0.05f, yOffHigh = 0.05f,
                    colorLow = 0xFFFFFFFF.toInt(), colorHigh = 0xFFFFFFFF.toInt(),
                    uScale = 1.0f, vTileMeters = 16.0f,
                    includeColors = false
                )?.let { copaWalks.add(it) }

                // LEFT (+s.rx): Wide golden sandy beach sloping gently toward turquoise surf
                buildLateralRibbon(
                    samples, segStart, segEnd,
                    dLow = halfW + 10.55f, dHigh = halfW + 52.0f,
                    yOffLow = -0.02f, yOffHigh = -0.42f,
                    colorLow = COL_SAND, colorHigh = COL_SAND_WET,
                    includeColors = true, normalSlopeUpX = 0.01f
                )?.let { structs.add(it) }

                // LEFT (+s.rx): Scalloped crisp white surf foam stripe
                buildLateralRibbon(
                    samples, segStart, segEnd,
                    dLow = halfW + 49.0f, dHigh = halfW + 58.0f,
                    yOffLow = -0.34f, yOffHigh = -0.36f,
                    colorLow = COL_FOAM, colorHigh = 0xFFB8ECFA.toInt(),
                    waveAmpLow = 2.6f, waveAmpHigh = 3.2f, waveFreq = 0.11f,
                    includeColors = true
                )?.let { structs.add(it) }

                // LEFT (+s.rx): Vast continuous vivid turquoise ocean surface extending 620m offshore
                buildLateralRibbon(
                    samples, segStart, segEnd,
                    dLow = halfW + 53.0f, dHigh = halfW + 620.0f,
                    yOffLow = -0.44f, yOffHigh = -0.48f,
                    colorLow = 0xFFFFFFFF.toInt(), colorHigh = 0xFFFFFFFF.toInt(),
                    uScale = 5.5f, vTileMeters = 90.0f,
                    includeColors = false
                )?.let { oceanMeshes.add(it) }
            } else {
                // LEFT (+s.rx): Clean wide sunlit concrete sidewalk/boulevard apron for Cliff & Lapa zones
                buildLateralRibbon(
                    samples, segStart, segEnd,
                    dLow = halfW + 1.42f, dHigh = halfW + 14.2f,
                    yOffLow = 0.04f, yOffHigh = 0.02f,
                    colorLow = 0xFFD9D5C9.toInt(), colorHigh = COL_BOULEVARD,
                    includeColors = true
                )?.let { structs.add(it) }

                buildLateralRibbon(
                    samples, segStart, segEnd,
                    dLow = halfW + 14.2f, dHigh = halfW + 84f,
                    yOffLow = 0.02f, yOffHigh = if (isCliffApproach) 2.8f else 0.4f,
                    colorLow = COL_HILL_GREEN, colorHigh = COL_HILL_DEEP,
                    includeColors = true
                )?.let { structs.add(it) }
            }

            // RIGHT (-s.rx): Clean sunlit boulevard sidewalk apron beneath guardrail & buildings
            buildLateralRibbon(
                samples, segStart, segEnd,
                dLow = -(halfW + 12.6f), dHigh = -(halfW + 1.42f),
                yOffLow = 0.01f, yOffHigh = 0.03f,
                colorLow = COL_BOULEVARD, colorHigh = 0xFFDFDACE.toInt(),
                includeColors = true
            )?.let { structs.add(it) }

            // RIGHT (-s.rx): Low flat lush green coastal verge behind the avenue buildings
            buildLateralRibbon(
                samples, segStart, segEnd,
                dLow = -(halfW + 96f), dHigh = -(halfW + 12.6f),
                yOffLow = 2.0f, yOffHigh = -0.04f,
                colorLow = COL_HILL_GREEN, colorHigh = COL_HILL_LIGHT,
                includeColors = true
            )?.let { structs.add(it) }
        }

        // 2. TRACKSIDE SCENERY PER STAGE
        val aqueductIdx = ((tunEnd + 0.018f) * denom).toInt().coerceIn(0, n - 1)
        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            if (s.inLoop || TrackMath.isProgressInZones(prog, tunnelZones)) continue
            val yaw = atan2(s.tx, s.tz)

            // Signature Arcos da Lapa double-tiered curved aqueduct placed ONCE right after tunnel exit!
            if (i == aqueductIdx) {
                addArcosDaLapa(structs, s, halfW)
            }

            when {
                // === STAGE 1: COPACABANA BEACHFRONT (Reference Images 1 & 2) ===
                prog < beachEnd -> {
                    if (i % 5 == 0) {
                        val lx = s.x + s.rx * (halfW + 11.4f)
                        val lz = s.z + s.rz * (halfW + 11.4f)
                        if (TrackLandmarks.isPointClearOfRoad(lx, lz, samples, halfW + 8.5f)) {
                            addPalmTree(structs, lx, s.y - 0.06f, lz, s.rx * 0.72f, s.rz * 0.72f, 0.96f + rng.nextFloat() * 0.34f, rng)
                        }
                    }
                    if (i % 8 == 0) {
                        val rx = s.x - s.rx * (halfW + 9.4f)
                        val rz = s.z - s.rz * (halfW + 9.4f)
                        if (TrackLandmarks.isPointClearOfRoad(rx, rz, samples, halfW + 6.5f)) {
                            addPalmTree(structs, rx, s.y - 0.04f, rz, -s.rx * 0.45f, -s.rz * 0.45f, 0.88f + rng.nextFloat() * 0.30f, rng)
                        }
                    }
                    if (i % 7 == 0) {
                        val dist = halfW + 19.0f + rng.nextFloat() * 18f
                        val ux = s.x + s.rx * dist
                        val uz = s.z + s.rz * dist
                        if (TrackLandmarks.isPointClearOfRoad(ux, uz, samples, halfW + 14f)) {
                            addBeachUmbrellaAndChairs(structs, ux, s.y - 0.14f, uz, yaw + rng.nextFloat() * 0.5f, beachColors[(i / 7) % beachColors.size])
                        }
                    }
                    if (i % 11 == 0) {
                        val bx = s.x + s.rx * (halfW + 11.2f)
                        val bz = s.z + s.rz * (halfW + 11.2f)
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.42f, 0.36f, 1.2f, 6), tx = bx, ty = s.y + 0.6f, tz = bz), 0xFF0284C7.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.42f, 0.36f, 1.2f, 6), tx = bx + s.tx * 1.15f, ty = s.y + 0.6f, tz = bz + s.tz * 1.15f), 0xFFFACC15.toInt()))
                    }
                    // Detailed coastal Copacabana apartment skyline with protruding balcony slabs
                    if (i % 6 == 0) {
                        val bDist = halfW + 24f + rng.nextFloat() * 14f
                        val bx = s.x - s.rx * bDist
                        val bz = s.z - s.rz * bDist
                        val bw = 13.5f + rng.nextFloat() * 10f
                        val bd = 13.5f + rng.nextFloat() * 9f
                        val bh = 18f + rng.nextFloat() * 22f
                        if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + max(bw, bd) * 0.68f + 9f)) {
                            val idxC = (i / 6) % aptFacades.size
                            addRioApartmentBuilding(structs, bx, s.y, bz, yaw, bw, bh, bd, aptFacades[idxC], aptAccents[idxC])
                        }
                    }
                    if (i % 16 == 0) {
                        val boatDist = halfW + 84f + rng.nextFloat() * 78f
                        val bx = s.x + s.rx * boatDist
                        val bz = s.z + s.rz * boatDist
                        if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 56f)) {
                            val hullCol = if ((i / 16) % 3 == 0) 0xFFDC2626.toInt() else 0xFFFCFDFF.toInt()
                            addSailboat(structs, bx, s.y - 0.55f, bz, yaw + (rng.nextFloat() - 0.5f) * 1.5f, 1.0f + rng.nextFloat() * 0.65f, hullCol)
                        }
                    }
                }

                // === STAGE 2: TOWERING LAYERED GRANITE CLIFF WALL & TUNNEL APPROACH (Reference Image 3) ===
                prog in beachEnd..tunStart -> {
                    // Continuous sculpted concrete retaining wall along left verge
                    val wx = s.x + s.rx * (halfW + 6.2f)
                    val wz = s.z + s.rz * (halfW + 6.2f)
                    if (i % 2 == 0) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.8f, 2.8f, 14.5f), tx = wx, ty = s.y + 1.0f, tz = wz, ry = yaw), 0xFFCBC4B7.toInt()))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.15f, 0.38f, 14.6f), tx = wx, ty = s.y + 2.45f, tz = wz, ry = yaw), 0xFFE0DAD0.toInt()))
                    }
                    // Towering multi-layered faceted granite cliff wall rising steeply on the LEFT (+s.rx)!
                    if (i % 2 == 0) {
                        val baseDist = halfW + 17.5f + rng.nextFloat() * 4.5f
                        val cx = s.x + s.rx * baseDist
                        val cz = s.z + s.rz * baseDist
                        val ch = 22f + rng.nextFloat() * 14f
                        val cw = 15f + rng.nextFloat() * 8f
                        if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 10f)) {
                            // Front lower cliff crag
                            structs.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(
                                        MeshBuilder.createTaperedBox(cw, ch, 19f, 0.56f, 0.72f),
                                        tx = cx, ty = s.y + ch * 0.42f - 1.0f, tz = cz,
                                        ry = yaw + (rng.nextFloat() - 0.5f) * 0.28f,
                                        rz = (rng.nextFloat() - 0.5f) * 0.14f
                                    ),
                                    rockColors[i % rockColors.size]
                                )
                            )
                            // Angled secondary granite buttress protruding toward road for rich low-poly facets!
                            structs.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(
                                        MeshBuilder.createTaperedBox(cw * 0.76f, ch * 0.68f, 14f, 0.42f, 0.62f),
                                        tx = cx - s.rx * 3.8f, ty = s.y + ch * 0.28f, tz = cz - s.rz * 3.8f,
                                        ry = yaw + 0.35f + rng.nextFloat() * 0.3f,
                                        rx = 0.08f
                                    ),
                                    rockColors[(i + 2) % rockColors.size]
                                )
                            )
                            // Upper mountain ridge tier towering behind
                            val ux = cx + s.rx * 16f
                            val uz = cz + s.rz * 16f
                            val uh = ch + 14f + rng.nextFloat() * 10f
                            structs.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(
                                        MeshBuilder.createTaperedBox(cw * 1.4f, uh, 24f, 0.50f, 0.68f),
                                        tx = ux, ty = s.y + uh * 0.44f, tz = uz,
                                        ry = yaw - 0.18f + rng.nextFloat() * 0.25f
                                    ),
                                    if (i % 4 == 0) COL_HILL_DEEP else rockColors[(i + 1) % rockColors.size]
                                )
                            )
                            // Dense lush multi-puff tropical green canopy crowning cliff ledges & summit ridge!
                            val greens = intArrayOf(COL_HILL_GREEN, COL_HILL_LIGHT, COL_HILL_DEEP)
                            for (ci in 0..2) {
                                val gLat = -2.2f + ci * 7.8f
                                val gH = if (ci == 2) s.y + uh * 0.86f else s.y + ch * (0.78f + ci * 0.12f)
                                structs.add(
                                    MeshBuilder.colorize(
                                        MeshBuilder.transformMesh(
                                            MeshBuilder.createSphere(6.8f + ci * 2.2f, 7, 5),
                                            tx = cx + s.rx * gLat, ty = gH, tz = cz + s.rz * gLat,
                                            sy = 0.64f
                                        ),
                                        greens[(i + ci) % greens.size]
                                    )
                                )
                            }
                        }
                    }
                    // Lush roadside broadleaf canopy trees & palms above the retaining wall
                    if (i % 4 == 0) {
                        val tx = s.x + s.rx * (halfW + 9.2f)
                        val tz = s.z + s.rz * (halfW + 9.2f)
                        if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 6.5f)) {
                            if (i % 8 == 0) addBroadleafTree(structs, tx, s.y + 0.15f, tz, 0.96f + rng.nextFloat() * 0.32f, rng)
                            else addPalmTree(structs, tx, s.y + 0.15f, tz, s.rx * 0.42f, s.rz * 0.42f, 0.98f + rng.nextFloat() * 0.25f, rng)
                        }
                    }
                    // Detailed sunlit Rio apartment buildings on RIGHT side (-s.rx) with balcony slabs!
                    if (i % 5 == 0) {
                        val bDist = halfW + 22f + rng.nextFloat() * 12f
                        val bx = s.x - s.rx * bDist
                        val bz = s.z - s.rz * bDist
                        val bh = 20f + rng.nextFloat() * 18f
                        if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 15f)) {
                            val idxC = (i / 5) % aptFacades.size
                            addRioApartmentBuilding(structs, bx, s.y, bz, yaw, 14.5f, bh, 14.5f, aptFacades[idxC], aptAccents[idxC])
                        }
                    }
                    // Framing palms right behind the sage-green guardrail on right side
                    if (i % 7 == 0) {
                        val rx = s.x - s.rx * (halfW + 8.6f)
                        val rz = s.z - s.rz * (halfW + 8.6f)
                        if (TrackLandmarks.isPointClearOfRoad(rx, rz, samples, halfW + 6.2f)) {
                            addPalmTree(structs, rx, s.y - 0.04f, rz, -s.rx * 0.38f, -s.rz * 0.38f, 0.92f + rng.nextFloat() * 0.28f, rng)
                        }
                    }
                }

                // === STAGE 4: ARCOS DA LAPA & COLONIAL LAPA DISTRICT (Reference Image 5) ===
                else -> {
                    // Colorful historic colonial Lapa sobrados flanking BOTH sides!
                    if (i % 4 == 0) {
                        for (side in floatArrayOf(-1f, 1f)) {
                            val bDist = halfW + 16.5f + rng.nextFloat() * 4.5f
                            val bx = s.x + s.rx * side * bDist
                            val bz = s.z + s.rz * side * bDist
                            if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 11f)) {
                                addColonialTownhouse(
                                    structs, bx, s.y, bz, yaw,
                                    width = 11.5f + rng.nextFloat() * 4f,
                                    height = 9.5f + rng.nextFloat() * 6.5f,
                                    depth = 10.5f,
                                    facadeHex = colonialColors[((i / 4) + if (side > 0f) 0 else 3) % colonialColors.size]
                                )
                            }
                        }
                    }
                    // Sleek blue-gray glass office towers rising in the background behind colonial townhouses
                    if (i % 9 == 0) {
                        for (side in floatArrayOf(-1f, 1f)) {
                            val tDist = halfW + 42f + rng.nextFloat() * 18f
                            val tx = s.x + s.rx * side * tDist
                            val tz = s.z + s.rz * side * tDist
                            val th = 34f + rng.nextFloat() * 28f
                            if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 28f)) {
                                addGlassTower(structs, tx, s.y, tz, yaw, 15.5f, th, 15.5f, glassTints[(i / 9) % glassTints.size])
                            }
                        }
                    }
                    // Rich broadleaf canopy trees & palms lining the wide sidewalks
                    if (i % 5 == 0) {
                        val side = if ((i / 5) % 2 == 0) 1f else -1f
                        val lx = s.x + s.rx * side * (halfW + 7.2f)
                        val lz = s.z + s.rz * side * (halfW + 7.2f)
                        if (TrackLandmarks.isPointClearOfRoad(lx, lz, samples, halfW + 5.2f)) {
                            if ((i / 5) % 3 == 0) addPalmTree(structs, lx, s.y - 0.04f, lz, side * s.rx * 0.3f, side * s.rz * 0.3f, 0.96f + rng.nextFloat() * 0.28f, rng)
                            else addBroadleafTree(structs, lx, s.y - 0.04f, lz, 0.88f + rng.nextFloat() * 0.28f, rng)
                        }
                    }
                }
            }

            // Sleek curved coastal streetlamp poles overhanging along open sections
            if (i % 10 == 0) {
                val lx = s.x - s.rx * (halfW + 5.1f)
                val lz = s.z - s.rz * (halfW + 5.1f)
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.17f, 0.24f, 9.8f, 6), tx = lx, ty = s.y + 4.8f, tz = lz), COL_POLE))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.5f, 0.22f, 0.36f), tx = lx + s.rx * 1.15f, ty = s.y + 9.6f, tz = lz + s.rz * 1.15f, ry = yaw), COL_POLE))
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.0f, 0.16f, 0.44f), tx = lx + s.rx * 1.9f, ty = s.y + 9.45f, tz = lz + s.rz * 1.9f, ry = yaw), 0xFFFFF8DC.toInt()))
            }
        }
        return false
    }
}
