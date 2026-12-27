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
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(11.4f, 12.0f, 9.6f, 0.42f, 0.54f), tx = paoX + 0.8f, ty = horizonY + 9.2f, tz = paoZ, ry = 0.3f),
                COL_GRANITE_DARK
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
                MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(8.2f, 11.5f, 7.0f, 0.44f, 0.42f), tx = cristoX + 1.0f, ty = horizonY + 16.5f, tz = cristoZ - 0.8f, ry = faceYaw),
                COL_GRANITE_DARK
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
        val roofHex = 0xFFB8543C.toInt()
        // Main painted colonial plaster facade
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width, height, depth), tx = bx, ty = by + height * 0.5f - 0.5f, tz = bz, ry = yaw), facadeHex))
        // White parapet cornice & terracotta pitched cap
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(width + 0.5f, 0.7f, depth + 0.5f), tx = bx, ty = by + height - 0.2f, tz = bz, ry = yaw), trimHex))
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(width + 0.3f, 2.2f, depth + 0.3f, 0.96f, 0.25f), tx = bx, ty = by + height + 1.0f, tz = bz, ry = yaw), roofHex))
        // Front shuttered arched windows facing road
        val cosY = cos(yaw); val sinY = sin(yaw)
        val floors = (height / 4.2f).toInt().coerceIn(2, 4)
        val cols = (width / 3.4f).toInt().coerceIn(2, 5)
        for (fl in 0 until floors) {
            val wy = by + 2.2f + fl * 3.8f
            for (co in 0 until cols) {
                val lat = (co - (cols - 1) * 0.5f) * 3.0f
                val frontOff = depth * 0.51f
                // Draw window recess on both front & back so orientation always reads cleanly
                for (side in floatArrayOf(-1f, 1f)) {
                    val wx = bx + cosY * lat + sinY * (frontOff * side)
                    val wz = bz - sinY * lat + cosY * (frontOff * side)
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.25f, 2.1f, 0.22f), tx = wx, ty = wy, tz = wz, ry = yaw), windowDark))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.55f, 0.24f, 0.34f), tx = wx, ty = wy - 1.08f, tz = wz, ry = yaw), trimHex))
                }
            }
        }
    }

    /**
     * Builds the iconic white double-tiered Arcos da Lapa aqueduct sweeping over the avenue
     * right past the tunnel exit (matching image_de29d80b.png)!
     */
    private fun addArcosDaLapa(
        structs: MutableList<MeshData>,
        s: TrackSample,
        halfW: Float
    ) {
        val white = 0xFFF2F0E8.toInt()
        val creamShade = 0xFFDBD6C8.toInt()
        val railMetal = 0xFF334155.toInt()
        val tramYellow = 0xFFFACC15.toInt()
        val spanHalf = halfW + 58f
        val yaw = atan2(s.tx, s.tz)

        // Heavy lower deck piers & dramatic arches clear across the road & sidewalks (clearance height = 10.6m)
        val archStep = 10.2f
        var lat = -spanHalf
        while (lat <= spanHalf) {
            val onRoad = abs(lat) < (halfW + 0.6f)
            val px = s.x + s.rx * lat
            val pz = s.z + s.rz * lat
            if (!onRoad) {
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.4f, 12.2f, 4.6f), tx = px, ty = s.y + 5.6f, tz = pz, ry = yaw), white))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.9f, 1.0f, 5.1f), tx = px, ty = s.y + 11.4f, tz = pz, ry = yaw), creamShade))
            }
            lat += archStep
        }
        // Main lower white spandrel deck spanning above the entire highway
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(spanHalf * 2f + 8f, 2.2f, 4.8f), tx = s.x, ty = s.y + 12.4f, tz = s.z, ry = yaw), white))
        // Twin flanking monumental road portal pillars cradling the highway span
        for (side in floatArrayOf(-1f, 1f)) {
            val pLat = side * (halfW + 2.8f)
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(4.2f, 13.6f, 5.2f), tx = s.x + s.rx * pLat, ty = s.y + 6.2f, tz = s.z + s.rz * pLat, ry = yaw), white))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(4.7f, 1.0f, 5.6f), tx = s.x + s.rx * pLat, ty = s.y + 12.2f, tz = s.z + s.rz * pLat, ry = yaw), creamShade))
        }
        // Upper delicate white colonial arcade (signature double-tier silhouette!)
        var uLat = -spanHalf
        val uStep = 5.4f
        while (uLat <= spanHalf) {
            val ux = s.x + s.rx * uLat
            val uz = s.z + s.rz * uLat
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.35f, 6.2f, 3.8f), tx = ux, ty = s.y + 16.5f, tz = uz, ry = yaw), white))
            // Subtle curved arch haunch blocks
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(uStep - 0.8f, 1.0f, 3.7f), tx = ux + s.rx * (uStep * 0.5f), ty = s.y + 19.4f, tz = uz + s.rz * (uStep * 0.5f), ry = yaw), creamShade))
            uLat += uStep
        }
        // Top aqueduct parapet cornice + overhead tram catenary masts & tiny yellow Santa Teresa tram!
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(spanHalf * 2f + 10f, 1.8f, 4.4f), tx = s.x, ty = s.y + 20.6f, tz = s.z, ry = yaw), white))
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(spanHalf * 2f + 8f, 0.25f, 0.25f), tx = s.x, ty = s.y + 24.4f, tz = s.z, ry = yaw), railMetal))
        var mLat = -spanHalf + 12f
        while (mLat <= spanHalf - 12f) {
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.14f, 0.16f, 3.8f, 6), tx = s.x + s.rx * mLat, ty = s.y + 23.0f, tz = s.z + s.rz * mLat), railMetal))
            mLat += 20f
        }
        // Iconic yellow Santa Teresa Bondinho crossing high above!
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(7.8f, 2.5f, 2.3f), tx = s.x + s.rx * 4.5f, ty = s.y + 22.8f, tz = s.z + s.rz * 4.5f, ry = yaw), tramYellow))
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(8.2f, 0.45f, 2.5f), tx = s.x + s.rx * 4.5f, ty = s.y + 24.2f, tz = s.z + s.rz * 4.5f, ry = yaw), white))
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
        val rockColors = intArrayOf(0xFF8C7B6B.toInt(), 0xFF7A6A5B.toInt(), 0xFF9E8D7C.toInt())

        val segStart = startIdx.coerceAtLeast(0)
        val segEnd = min(endIdx, n - 1)
        val denom = max(1, n - 1).toFloat()
        val midProg = ((segStart + segEnd) * 0.5f) / denom
        val isBeachStage = midProg < 0.34f
        val isCliffApproach = midProg in 0.31f..0.43f
        val isLapaStage = midProg > 0.57f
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
        var placedAqueduct = false
        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i / denom
            if (s.inLoop || TrackMath.isProgressInZones(prog, tunnelZones)) continue
            val yaw = atan2(s.tx, s.tz)

            // Signature Arcos da Lapa double-tiered aqueduct right after tunnel exit (~0.605)!
            if (!placedAqueduct && prog >= 0.60f && prog < 0.618f) {
                addArcosDaLapa(structs, s, halfW)
                placedAqueduct = true
            }

            when {
                // === STAGE 1: COPACABANA BEACHFRONT (image_884d42d1.png) ===
                prog < 0.34f -> {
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
                    if (i % 7 == 0) {
                        val bDist = halfW + 25f + rng.nextFloat() * 20f
                        val bx = s.x - s.rx * bDist
                        val bz = s.z - s.rz * bDist
                        val bw = 13f + rng.nextFloat() * 12f
                        val bd = 14f + rng.nextFloat() * 11f
                        val bh = 18f + rng.nextFloat() * 26f
                        if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + max(bw, bd) * 0.72f + 10f)) {
                            buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(bw, bh, bd), tx = bx, ty = s.y + bh * 0.5f - 1f, tz = bz, ry = yaw))
                            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(bw * 0.66f, 3.2f, bd * 0.66f), tx = bx, ty = s.y + bh + 0.6f, tz = bz, ry = yaw), 0xFFEAE4D8.toInt()))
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

                // === STAGE 2: ROCKY GRANITE CLIFF CUT & TUNNEL APPROACH (image_611663bc.png) ===
                prog in 0.34f..0.43f -> {
                    // Low concrete retaining wall framing the left green verge
                    if (i % 2 == 0) {
                        val wx = s.x + s.rx * (halfW + 6.4f)
                        val wz = s.z + s.rz * (halfW + 6.4f)
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.8f, 2.2f, 11.5f), tx = wx, ty = s.y + 0.9f, tz = wz, ry = yaw), 0xFFC5BEB2.toInt()))
                    }
                    // Steep faceted granite cliff blocks crowned with lush green tropical canopy
                    if (i % 3 == 0) {
                        val cDist = halfW + 17.5f + rng.nextFloat() * 9f
                        val cx = s.x + s.rx * cDist
                        val cz = s.z + s.rz * cDist
                        val ch = 15f + rng.nextFloat() * 14f
                        val cw = 12f + rng.nextFloat() * 8f
                        if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 11f)) {
                            structs.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(cw, ch, 14f, 0.55f, 0.72f), tx = cx, ty = s.y + ch * 0.42f, tz = cz, ry = yaw + (rng.nextFloat() - 0.5f) * 0.35f),
                                    rockColors[i % rockColors.size]
                                )
                            )
                            structs.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(MeshBuilder.createSphere(cw * 0.58f, 7, 5), tx = cx - s.rx * 1.2f, ty = s.y + ch * 0.88f, tz = cz - s.rz * 1.2f, sy = 0.62f),
                                    if (i % 2 == 0) COL_HILL_GREEN else COL_HILL_LIGHT
                                )
                            )
                        }
                    }
                    // Lush roadside broadleaf trees & palms along the approach
                    if (i % 4 == 0) {
                        val tx = s.x + s.rx * (halfW + 9.2f)
                        val tz = s.z + s.rz * (halfW + 9.2f)
                        if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 6.5f)) {
                            if (i % 8 == 0) addBroadleafTree(structs, tx, s.y - 0.05f, tz, 0.92f + rng.nextFloat() * 0.35f, rng)
                            else addPalmTree(structs, tx, s.y - 0.05f, tz, s.rx * 0.45f, s.rz * 0.45f, 0.95f + rng.nextFloat() * 0.25f, rng)
                        }
                    }
                    // Colorful sunlit Rio apartments on right side
                    if (i % 5 == 0) {
                        val bDist = halfW + 22f + rng.nextFloat() * 14f
                        val bx = s.x - s.rx * bDist
                        val bz = s.z - s.rz * bDist
                        val bh = 18f + rng.nextFloat() * 20f
                        if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 16f)) {
                            buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(15f, bh, 15f), tx = bx, ty = s.y + bh * 0.5f - 1f, tz = bz, ry = yaw))
                        }
                    }
                }

                // === STAGE 4: ARCOS DA LAPA & COLONIAL DISTRICT (image_de29d80b.png) ===
                else -> {
                    // Colorful historic colonial Lapa townhouses flanking BOTH sides!
                    if (i % 4 == 0) {
                        for (side in floatArrayOf(-1f, 1f)) {
                            val bDist = halfW + 16.5f + rng.nextFloat() * 5.5f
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
                    // Tall modern glass office towers rising in the background behind colonial townhouses
                    if (i % 10 == 0) {
                        for (side in floatArrayOf(-1f, 1f)) {
                            val tDist = halfW + 40f + rng.nextFloat() * 18f
                            val tx = s.x + s.rx * side * tDist
                            val tz = s.z + s.rz * side * tDist
                            val th = 32f + rng.nextFloat() * 28f
                            if (TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 28f)) {
                                buildings.add(MeshBuilder.transformMesh(MeshBuilder.createBox(16f, th, 16f), tx = tx, ty = s.y + th * 0.5f - 1f, tz = tz, ry = yaw))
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
