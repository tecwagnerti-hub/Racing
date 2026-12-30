package com.example.combatroad.gl

import kotlin.math.*

/**
 * Shared procedural chamfered low-poly modeling helpers for the Brazuka class.
 * Never produces raw primitive cubes for bodywork: every flank, hood, and bumper
 * uses lofted/beveled smooth grids, circular carved wheel arches, and separate wraps.
 */
object BrazukaShared {

    fun addUnderbodyAndLiners(
        c: CarMeshCollector,
        bodyWidth: Float,
        yBottom: Float,
        zRear: Float,
        yRearTop: Float,
        zRearTop: Float,
        yBeltMid: Float,
        zCowl: Float,
        yCowlTop: Float,
        zFront: Float,
        yFrontTop: Float,
        topTaperX: Float,
        frontAz: Float,
        rearAz: Float,
        wheelR: Float,
        trackX: Float,
        wellColor: Int = 0xFF070A0F.toInt()
    ) {
        // Safely inset dark underbody tub strictly inside curved Brazuka body shells so it never pokes through hatches/trunks/corners
        val safeW = (bodyWidth - 0.18f).coerceAtLeast(0.84f)
        val safeZRear = zRear + 0.18f
        val safeZFront = zFront - 0.16f
        val safeYRearTop = (yRearTop - 0.08f).coerceAtLeast(yBottom + 0.10f)
        val safeYFrontTop = (yFrontTop - 0.06f).coerceAtLeast(yBottom + 0.10f)
        val safeZRearTop = zRearTop.coerceAtLeast(safeZRear + 0.06f)
        val safeZCowl = zCowl.coerceAtMost(safeZFront - 0.10f)
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = safeW, yBottom = yBottom,
                zRear = safeZRear, yRearTop = safeYRearTop, zRearTop = safeZRearTop,
                yBeltMid = (yBeltMid - 0.05f).coerceAtLeast(yBottom + 0.12f),
                zCowl = safeZCowl, yCowlTop = (yCowlTop - 0.05f).coerceAtLeast(yBottom + 0.12f),
                zFront = safeZFront, yFrontTop = safeYFrontTop, topTaperX = topTaperX
            ),
            wellColor
        )
        // Flush inner wheelhouse liners positioned directly behind each tire with zero air gap
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(frontAz, rearAz)) {
                c.addTrim(
                    MeshBuilder.createCylinder(wheelR + 0.026f, wheelR + 0.026f, 0.22f, 16),
                    wellColor,
                    tx = side * (trackX - 0.17f), ty = wheelR, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }
    }

    /**
     * 6-row chamfered flank with circular carved wheel-arch cutouts and authentic taper.
     */
    fun buildChamferedFlank(
        side: Float,
        zFront: Float,
        zRear: Float,
        frontAz: Float,
        rearAz: Float,
        wheelR: Float,
        archClearance: Float = 0.058f,
        halfW: Float,
        yRocker: Float = 0.24f,
        yBeltRear: Float,
        yBeltMid: Float,
        yBeltFront: Float,
        yNoseTop: Float,
        zCowl: Float,
        bulge: Float = 0.026f,
        noseTaper: Float = 0.082f,
        tailTaper: Float = 0.070f,
        creaseRatio: Float = 0.68f,
        creaseRow: Int = 3
    ): MeshData {
        val archR = wheelR + archClearance
        val zList = ArrayList<Float>()
        fun addArc(cz: Float) {
            for (k in 0..8) {
                val ang = PI.toFloat() * (1f - k / 8f)
                zList.add(cz + cos(ang) * archR)
            }
        }
        zList.add(zFront)
        zList.add((zFront + frontAz + archR) * 0.5f)
        addArc(frontAz)
        zList.add(frontAz - archR - 0.11f)
        zList.add((frontAz + rearAz) * 0.5f)
        zList.add(rearAz + archR + 0.11f)
        addArc(rearAz)
        zList.add((zRear + rearAz - archR) * 0.5f)
        zList.add(zRear)
        val sortedZ = zList.sortedDescending()

        val grid = ArrayList<List<FloatArray>>(sortedZ.size)
        for (z in sortedZ) {
            val yTop = when {
                z >= zCowl -> {
                    val t = ((z - zCowl) / max(0.05f, zFront - zCowl)).coerceIn(0f, 1f)
                    yBeltFront + (yNoseTop - yBeltFront) * (t * 0.78f + t * t * 0.22f)
                }
                z >= 0f -> {
                    val t = (z / max(0.05f, zCowl)).coerceIn(0f, 1f)
                    yBeltMid + (yBeltFront - yBeltMid) * t
                }
                else -> {
                    val t = (-z / max(0.05f, -zRear)).coerceIn(0f, 1f)
                    yBeltMid + (yBeltRear - yBeltMid) * t
                }
            }
            val yBot = when {
                abs(z - frontAz) < archR - 0.004f -> {
                    val dx = z - frontAz
                    wheelR + sqrt((archR * archR - dx * dx).coerceAtLeast(0f))
                }
                abs(z - rearAz) < archR - 0.004f -> {
                    val dx = z - rearAz
                    wheelR + sqrt((archR * archR - dx * dx).coerceAtLeast(0f))
                }
                else -> yRocker
            }
            val tF = ((z - frontAz) / max(0.05f, zFront - frontAz)).coerceIn(0f, 1f)
            val tR = ((rearAz - z) / max(0.05f, rearAz - zRear)).coerceIn(0f, 1f)
            val hw = halfW - noseTaper * tF * tF - tailTaper * tR * tR

            val yMidLow = yBot + (yTop - yBot) * 0.34f
            val yCrease = yBot + (yTop - yBot) * creaseRatio
            val yShoulder = yBot + (yTop - yBot) * 0.89f
            val yUnder = (yBot - 0.01f).coerceAtLeast(yRocker - 0.02f)

            grid.add(
                listOf(
                    floatArrayOf(side * (hw - 0.058f), yUnder, z),
                    floatArrayOf(side * (hw - 0.006f), yBot, z),
                    floatArrayOf(side * (hw + bulge * 0.65f), yMidLow, z),
                    floatArrayOf(side * (hw + bulge), yCrease, z),
                    floatArrayOf(side * (hw + bulge * 0.25f), yShoulder, z),
                    floatArrayOf(side * (hw - 0.068f), yTop, z),
                    // Inner horizontal fender ledge closing any seam underneath hood/trunk/window sill
                    floatArrayOf(side * (hw - 0.165f), yTop - 0.012f, z)
                )
            )
        }
        val mainFlank = MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.08f, outZ = 0f, creaseRow = creaseRow)
        // Painted vertical front & rear corner closure returns to prevent hollow gaps behind bumpers/lights
        val frontPts = grid.first()
        val rearPts = grid.last()
        val frontInner = frontPts.map { pt -> floatArrayOf(pt[0] - side * 0.14f, pt[1], pt[2] - 0.02f) }
        val rearInner = rearPts.map { pt -> floatArrayOf(pt[0] - side * 0.14f, pt[1], pt[2] + 0.02f) }
        val frontCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(frontInner, frontPts) else listOf(frontPts, frontInner),
            outX = 0f, outY = 0f, outZ = 1f
        )
        val rearCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(rearPts, rearInner) else listOf(rearInner, rearPts),
            outX = 0f, outY = 0f, outZ = -1f
        )
        return MeshBuilder.merge(listOf(mainFlank, frontCap, rearCap))
    }

    fun buildArchLip(
        side: Float,
        cz: Float,
        wheelR: Float,
        archClearance: Float = 0.055f,
        baseX: Float,
        flare: Float = 0.045f,
        yFloor: Float = 0.23f
    ): MeshData {
        val archR = wheelR + archClearance
        val rOut = archR + 0.048f
        val segs = 12
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val ca = cos(a); val sa = sin(a)
            val zIn = cz + ca * archR
            val yIn = (wheelR + sa * archR).coerceAtLeast(yFloor)
            val zOut = cz + ca * rOut
            val yOut = (wheelR + sa * rOut).coerceAtLeast(yFloor)
            grid.add(
                listOf(
                    floatArrayOf(side * (baseX - 0.014f), yIn, zIn),
                    floatArrayOf(side * (baseX + flare), (yIn + yOut) * 0.5f, (zIn + zOut) * 0.5f),
                    floatArrayOf(side * (baseX + 0.004f), yOut, zOut)
                )
            )
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.28f, outZ = 0f, creaseRow = -1)
    }

    fun buildSculptedHood(
        zCowl: Float,
        yCowl: Float,
        hwCowl: Float,
        zFront: Float,
        yFront: Float,
        hwFront: Float,
        crownY: Float = 0.032f,
        noseDropY: Float = 0.055f,
        centerRib: Float = 0f,
        wrapZ: Float = 0.055f,
        creaseAtEdge: Boolean = true
    ): MeshData {
        val effWrap = wrapZ * 0.48f
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val rows = 6
        val grid = ArrayList<List<FloatArray>>(rows + 3)
        for (ri in 0..rows) {
            val t = ri.toFloat() / rows
            val zBase = zCowl + (zFront - zCowl) * t
            val yBase = yCowl + (yFront - yCowl) * (t * 0.72f + t * t * 0.28f)
            val hw = hwCowl + (hwFront - hwCowl) * (t * t * 0.65f + t * 0.35f)
            grid.add(xsNorm.map { xn ->
                val crown = (1f - xn * xn) * crownY * (1f - 0.14f * t)
                val rib = if (centerRib > 0f) (1f - min(1f, abs(xn) * 4f)) * centerRib else 0f
                floatArrayOf(xn * hw, yBase + crown + rib, zBase - xn * xn * effWrap * t)
            })
        }
        // Downward painted front header lip + recessed fascia apron behind grille & headlamps (zero open nose gaps!)
        val apronDrop = noseDropY.coerceAtLeast(0.11f)
        grid.add(xsNorm.map { xn ->
            val crown = (1f - xn * xn) * crownY * 0.45f
            floatArrayOf(xn * (hwFront - 0.01f), yFront - apronDrop + crown, zFront + 0.012f - xn * xn * (effWrap + 0.012f))
        })
        grid.add(xsNorm.map { xn ->
            floatArrayOf(xn * (hwFront - 0.02f), (yFront - 0.34f).coerceAtLeast(0.28f), zFront - 0.04f - xn * xn * (effWrap + 0.012f))
        })
        val hoodMesh = MeshBuilder.createSmoothGrid(
            grid, outX = 0f, outY = 0.9f, outZ = 0.42f,
            creaseRow = if (creaseAtEdge) rows else -1
        )
        // Painted left/right downward side-return skirts overlapping the inner fender ledges
        val parts = ArrayList<MeshData>(3)
        parts.add(hoodMesh)
        for (side in floatArrayOf(-1f, 1f)) {
            val topPts = (0..rows).map { ri -> if (side > 0f) grid[ri].last() else grid[ri].first() }
            val botPts = topPts.map { pt -> floatArrayOf(pt[0] - side * 0.008f, pt[1] - 0.13f, pt[2]) }
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) listOf(botPts, topPts) else listOf(topPts, botPts),
                    outX = side, outY = 0.12f, outZ = 0f
                )
            )
        }
        return MeshBuilder.merge(parts)
    }

    fun buildFlatDeck(
        zStart: Float,
        yStart: Float,
        hwStart: Float,
        zEnd: Float,
        yEnd: Float,
        hwEnd: Float,
        crownY: Float = 0.022f,
        dropY: Float = 0.06f,
        dirZ: Float = -1f
    ): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = ArrayList<List<FloatArray>>(5)
        for (ri in 0..3) {
            val t = ri / 3f
            val z = zStart + (zEnd - zStart) * t
            val y = yStart + (yEnd - yStart) * t
            val hw = hwStart + (hwEnd - hwStart) * t
            grid.add(xsNorm.map { xn ->
                floatArrayOf(xn * hw, y + (1f - xn * xn) * crownY, z - dirZ * xn * xn * 0.022f)
            })
        }
        val safeDrop = dropY.coerceAtLeast(0.14f)
        grid.add(xsNorm.map { xn ->
            floatArrayOf(xn * (hwEnd - 0.012f), yEnd - safeDrop, zEnd + dirZ * 0.014f - dirZ * xn * xn * 0.026f)
        })
        val deckMesh = MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.85f, outZ = dirZ * 0.45f, creaseRow = 3)
        val parts = ArrayList<MeshData>(3)
        parts.add(deckMesh)
        for (side in floatArrayOf(-1f, 1f)) {
            val topPts = (0..3).map { ri -> if (side > 0f) grid[ri].last() else grid[ri].first() }
            val botPts = topPts.map { pt -> floatArrayOf(pt[0] - side * 0.008f, pt[1] - 0.11f, pt[2]) }
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) listOf(botPts, topPts) else listOf(topPts, botPts),
                    outX = side, outY = 0.10f, outZ = 0f
                )
            )
        }
        return MeshBuilder.merge(parts)
    }

    /**
     * Separate wraparound chamfered bumper (front or rear) with side corner returns.
     */
    fun addWraparoundBumper(
        c: CarMeshCollector,
        bumperCol: Int,
        halfW: Float,
        zCenter: Float,
        yCenter: Float,
        height: Float = 0.19f,
        depth: Float = 0.18f,
        curveWrap: Float = 0.14f,
        isFront: Boolean,
        cornerReturnLen: Float = 0.38f,
        rubStripCol: Int? = null
    ) {
        val dir = if (isFront) 1f else -1f
        val xs = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val h2 = height * 0.5f
        val prof = listOf(
            -h2 to -depth * 0.30f,
            -h2 * 0.55f to depth * 0.42f,
            h2 * 0.55f to depth * 0.46f,
            h2 to -depth * 0.18f
        )
        val grid = prof.map { (dy, dz) ->
            xs.map { xn ->
                val x = xn * (halfW + 0.03f)
                val wrap = (xn * xn) * curveWrap * dir
                floatArrayOf(x, yCenter + dy, zCenter + dir * dz - wrap)
            }
        }
        c.addBody(
            MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = dir),
            bumperCol
        )
        // Side corner return wraps
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                MeshBuilder.createTaperedBox(0.085f, height * 0.88f, cornerReturnLen, 0.88f, 0.94f),
                bumperCol,
                tx = side * (halfW + 0.01f),
                ty = yCenter,
                tz = zCenter - dir * (curveWrap + cornerReturnLen * 0.42f)
            )
        }
        if (rubStripCol != null) {
            c.addTrim(
                MeshBuilder.createBox(halfW * 1.94f, height * 0.22f, 0.045f),
                rubStripCol,
                ty = yCenter + height * 0.08f,
                tz = zCenter + dir * (depth * 0.42f)
            )
        }
    }

    fun addMirrorsAndDoors(
        c: CarMeshCollector,
        halfW: Float,
        mirrorColor: Int,
        darkTrim: Int,
        handleCol: Int,
        yMirror: Float = 0.90f,
        zMirror: Float = 0.58f,
        isFourDoor: Boolean = false,
        rubStripCol: Int? = null,
        rubStripY: Float = 0.45f
    ) {
        for (side in floatArrayOf(-1f, 1f)) {
            val mx = side * (halfW + 0.075f)
            c.addTrim(
                MeshBuilder.createTaperedBox(0.058f, 0.028f, 0.040f, 0.76f, 0.85f),
                darkTrim, tx = side * (halfW - 0.028f), ty = yMirror - 0.020f, tz = zMirror + 0.018f, rz = -side * 0.22f
            )
            c.addBody(
                MeshBuilder.createTaperedBox(0.148f, 0.080f, 0.096f, 0.80f, 0.78f),
                mirrorColor, tx = mx, ty = yMirror, tz = zMirror, ry = side * 0.14f
            )
            c.addChrome(
                MeshBuilder.createBox(0.118f, 0.054f, 0.010f),
                0xFF9FB4CC.toInt(), tx = mx, ty = yMirror + 0.002f, tz = zMirror - 0.045f, ry = side * 0.14f
            )
            // Crisp slim door shut lines & recessed handle cups
            c.addTrim(MeshBuilder.createBox(0.010f, 0.50f, 0.008f), darkTrim, tx = side * (halfW + 0.019f), ty = 0.56f, tz = zMirror + 0.06f)
            val rearShutZ = if (isFourDoor) -0.18f else -0.44f
            c.addTrim(MeshBuilder.createBox(0.010f, 0.50f, 0.008f), darkTrim, tx = side * (halfW + 0.019f), ty = 0.56f, tz = rearShutZ)
            val frontHandleZ = if (isFourDoor) -0.02f else -0.26f
            c.addTrim(MeshBuilder.createBox(0.010f, 0.044f, 0.140f), 0xFF0A0D12.toInt(), tx = side * (halfW + 0.020f), ty = 0.74f, tz = frontHandleZ)
            c.addTrim(MeshBuilder.createTaperedBox(0.022f, 0.022f, 0.120f, 0.86f, 0.90f), handleCol, tx = side * (halfW + 0.026f), ty = 0.74f, tz = frontHandleZ)
            if (isFourDoor) {
                c.addTrim(MeshBuilder.createBox(0.010f, 0.46f, 0.008f), darkTrim, tx = side * (halfW + 0.019f), ty = 0.57f, tz = -0.84f)
                c.addTrim(MeshBuilder.createBox(0.010f, 0.044f, 0.140f), 0xFF0A0D12.toInt(), tx = side * (halfW + 0.020f), ty = 0.74f, tz = -0.68f)
                c.addTrim(MeshBuilder.createTaperedBox(0.022f, 0.022f, 0.120f, 0.86f, 0.90f), handleCol, tx = side * (halfW + 0.026f), ty = 0.74f, tz = -0.68f)
            }
            if (rubStripCol != null) {
                c.addTrim(
                    MeshBuilder.createTaperedBox(0.024f, 0.044f, 1.56f, 0.98f, 0.92f),
                    rubStripCol, tx = side * (halfW + 0.020f), ty = rubStripY, tz = -0.02f
                )
            }
        }
    }

    fun addWipers(c: CarMeshCollector, y: Float, z: Float) {
        c.addTrim(MeshBuilder.createBox(0.32f, 0.015f, 0.020f), 0xFF141820.toInt(), tx = -0.18f, ty = y, tz = z, rz = 0.08f)
        c.addTrim(MeshBuilder.createBox(0.32f, 0.015f, 0.020f), 0xFF141820.toInt(), tx = 0.18f, ty = y, tz = z, rz = 0.07f)
    }

    fun addPlates(
        c: CarMeshCollector,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        frontZ: Float, frontY: Float,
        rearZ: Float, rearY: Float,
        decalId: Int = 15
    ) {
        val dark = 0xFF12161E.toInt()
        c.addTrim(MeshBuilder.createBox(0.40f, 0.125f, 0.03f), dark, ty = frontY, tz = frontZ)
        c.addTrim(MeshBuilder.createBox(0.40f, 0.125f, 0.03f), dark, ty = rearY, tz = rearZ)
        val fp = MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.36f, 0.11f), ty = frontY, tz = frontZ + 0.022f)
        val rp = MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.36f, 0.11f), ty = rearY, tz = rearZ - 0.022f, ry = PI.toFloat())
        extraDecals.add(decalId to MeshBuilder.merge(listOf(fp, rp)))
    }

    fun addExhaust(c: CarMeshCollector, x: Float, y: Float, z: Float, radius: Float = 0.042f, chromeCol: Int = 0xFFDCE4EE.toInt()) {
        c.addChrome(MeshBuilder.createCylinder(radius, radius, 0.22f, 14), chromeCol, tx = x, ty = y, tz = z, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createTorus(radius * 0.86f, radius * 0.16f, 6, 14), chromeCol, tx = x, ty = y, tz = z - 0.11f)
        c.addTrim(MeshBuilder.createCylinder(radius * 0.72f, radius * 0.72f, 0.225f, 12), 0xFF06080C.toInt(), tx = x, ty = y, tz = z - 0.005f, rx = PI.toFloat() * 0.5f)
    }

    fun addBowtieBadge(c: CarMeshCollector, y: Float, z: Float, scale: Float = 1f, chromeCol: Int = 0xFFDCE4EE.toInt(), goldCol: Int = 0xFFFACC15.toInt(), ry: Float = 0f) {
        c.addChrome(MeshBuilder.createBox(0.145f * scale, 0.046f * scale, 0.028f), chromeCol, ty = y, tz = z, ry = ry)
        c.addBody(MeshBuilder.createBox(0.124f * scale, 0.030f * scale, 0.034f), goldCol, ty = y, tz = z + if (ry == 0f) 0.003f else -0.003f, ry = ry)
        c.addChrome(MeshBuilder.createBox(0.054f * scale, 0.062f * scale, 0.030f), chromeCol, ty = y, tz = z, ry = ry)
        c.addBody(MeshBuilder.createBox(0.040f * scale, 0.046f * scale, 0.036f), goldCol, ty = y, tz = z + if (ry == 0f) 0.003f else -0.003f, ry = ry)
    }
}
