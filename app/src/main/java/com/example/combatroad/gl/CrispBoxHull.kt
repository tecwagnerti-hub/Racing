package com.example.combatroad.gl

import kotlin.math.*

/**
 * Parameters for crisp, square/angular 1970s–1990s Brazilian vehicles
 * (VW Brasília, Saveiro Quadrada, Corcel II, Variant, Fiat Elba, Fiat Prêmio).
 * Unlike UnifiedHatchHull (for rounded 90s jellybean hatches), every panel here
 * stays flat, taut, and planar across 90%+ of its width with only a small
 * controlled corner chamfer so boxy classics stay boxy — never egg-shaped —
 * while keeping zero protruding bumper wings or wheel clipping.
 */
data class CrispBoxParams(
    val frontAxleZ: Float,
    val rearAxleZ: Float,
    val wheelRadius: Float,
    val wheelWidth: Float,
    val wheelTrackX: Float,
    val archClearance: Float = 0.044f,

    val zFront: Float,
    val zRear: Float,
    val zCowl: Float,

    val yRocker: Float = 0.22f,
    val yFrontNose: Float,      // top edge of front fascia / grille panel
    val yBeltFront: Float,      // cowl height at A-pillar base
    val yBeltRear: Float,       // rear quarter beltline height
    val yRearTop: Float,        // top edge of rear tail/trunk/hatch fascia

    val halfWidth: Float,       // main flat flank outer half-width
    val noseHalfW: Float,       // slight front corner taper (usually halfWidth - 0.015..0.04)
    val tailHalfW: Float,       // slight rear corner taper (usually halfWidth - 0.015..0.04)
    val cornerChamferZ: Float = 0.036f, // gentle crisp corner setback (NOT egg rounding!)
    val flankBulge: Float = 0.012f,     // subtle taut curvature (0.008–0.018f)
    val creaseRatio: Float = 0.72f,     // crisp horizontal side shoulder crease position

    // Greenhouse envelope
    val zFrontBot: Float,
    val yFrontBot: Float,
    val wFrontBot: Float,
    val zFrontTop: Float,
    val yFrontTop: Float,
    val wFrontTop: Float,
    val zRearTop: Float,
    val yRearTopRoof: Float,
    val wRearTop: Float,
    val zRearBot: Float,
    val yRearBot: Float,
    val wRearBot: Float,
    val roofCrownY: Float = 0.010f,
    val wsCrownZ: Float = 0.010f,
    val rgCrownZ: Float = 0.008f,

    // Trim styling
    val bPillarZ: Float = -0.26f,
    val extraMidPillarZ: Float? = null, // for 3-window wagons (Variant, Elba)
    val hasVentWindowBar: Boolean = false,
    val ventBarZ: Float = 0.44f,
    val trimIsChrome: Boolean = false,
    val archUseDarkTrim: Boolean = false,
    val archFlareOut: Float = 0.012f,
    val archLipWidth: Float = 0.030f,
    val cPillarBotZSpan: Float = 0.14f,
    val cPillarTopZSpan: Float = 0.10f,
    val mirrorZ: Float = 0.62f,
    val mirrorY: Float = 0.88f,
    val mirrorChrome: Boolean = false,
    val handleZ: Float = -0.20f,
    val handleY: Float = 0.76f,
    val handleChrome: Boolean = false,
    val handleVerticalSlot: Boolean = false,
    val rubStripY: Float? = null,
    val rubStripH: Float = 0.044f,
    val rubStripDepth: Float = 0.014f,
    val rubStripCol: Int = 0xFF1A1E26.toInt(),
    val rockerChrome: Boolean = false,
    val hasFuelCap: Boolean = false,
    val fuelCapZ: Float = -1.16f,
    val fuelCapY: Float = 0.74f,
    val isPickupBed: Boolean = false,
    val bedFrontZ: Float = -0.44f,
    val bedFloorY: Float = 0.60f
)

class CrispBoxHull(val p: CrispBoxParams) {

    val archR: Float = p.wheelRadius + p.archClearance
    val zFrontArchEdge: Float = p.frontAxleZ + archR
    val zRearArchEdge: Float = p.rearAxleZ - archR

    companion object {
        const val DARK_TRIM = 0xFF1A1F28.toInt()
        const val BUMPER_PLASTIC = 0xFF232830.toInt()
        const val RUBBER_BLACK = 0xFF12161C.toInt()
        const val WELL_DARK = 0xFF0A0D12.toInt()
        const val GRILLE_DARK = 0xFF0B0E14.toInt()
        const val CHROME = 0xFFE2E8F0.toInt()
        const val BRUSHED_ALUM = 0xFFCFD6DF.toInt()
        const val GLASS_SMOKE = 0xFF16202C.toInt()
        const val HEAD_WHITE = 0xFFF5F8FC.toInt()
        const val HEAD_AMBER = 0xFFF59E0B.toInt()
        const val TAIL_RED = 0xFFD62424.toInt()
        const val TAIL_DARK = 0xFF3A0A0D.toInt()
        const val REV_CLEAR = 0xFFEDF2F7.toInt()
        const val FORD_BLUE = 0xFF1D4ED8.toInt()

        fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
    }

    /** Linear crisp planform half-width — stays flat along cabin, tiny controlled taper at very ends. */
    fun halfWAtZ(z: Float): Float = when {
        z > zFrontArchEdge -> {
            val t = clamp01((z - zFrontArchEdge) / max(0.05f, p.zFront - zFrontArchEdge))
            p.halfWidth + (p.noseHalfW - p.halfWidth) * t * t
        }
        z < zRearArchEdge -> {
            val t = clamp01((zRearArchEdge - z) / max(0.05f, zRearArchEdge - p.zRear))
            p.halfWidth + (p.tailHalfW - p.halfWidth) * t * t
        }
        else -> p.halfWidth
    }

    fun beltYAtZ(z: Float): Float = when {
        z >= p.zCowl -> {
            val t = clamp01((z - p.zCowl) / max(0.05f, p.zFront - p.zCowl))
            p.yBeltFront + (p.yFrontNose - p.yBeltFront) * t
        }
        p.isPickupBed && z < p.bedFrontZ -> p.yBeltRear
        else -> {
            val t = clamp01((p.zCowl - z) / max(0.05f, p.zCowl - p.zRear))
            p.yBeltFront + (p.yBeltRear - p.yBeltFront) * t
        }
    }

    /** Very crisp taut planar corner Z curve — flat across 84% of the face, gentle chamfer only at outer corners. */
    fun frontZAt(xn: Float, dzOut: Float = 0f): Float {
        val ax = abs(xn).coerceIn(0f, 1f)
        val setback = if (ax > 0.80f) {
            val u = (ax - 0.80f) / 0.20f
            p.cornerChamferZ * u * u
        } else 0f
        return p.zFront + dzOut - setback
    }

    fun rearZAt(xn: Float, dzOut: Float = 0f): Float {
        val ax = abs(xn).coerceIn(0f, 1f)
        val setback = if (ax > 0.80f) {
            val u = (ax - 0.80f) / 0.20f
            p.cornerChamferZ * u * u
        } else 0f
        return p.zRear - dzOut + setback
    }

    fun flankXAt(z: Float, y: Float): Float {
        val yTop = beltYAtZ(z)
        val span = (yTop - p.yRocker).coerceAtLeast(0.08f)
        val fy = clamp01((y - p.yRocker) / span)
        val bulge = sin(fy * PI.toFloat()) * p.flankBulge
        val sillTuck = (1f - fy) * (1f - fy) * 0.020f
        val topTuck = fy * fy * 0.022f
        return halfWAtZ(z) + bulge - sillTuck - topTuck
    }

    fun roofWAtZ(z: Float): Float {
        val u = clamp01((p.zFrontTop - z) / max(0.01f, p.zFrontTop - p.zRearTop))
        return p.wFrontTop + (p.wRearTop - p.wFrontTop) * u
    }

    fun roofYAtZ(z: Float): Float {
        val u = clamp01((p.zFrontTop - z) / max(0.01f, p.zFrontTop - p.zRearTop))
        val arch = sin(u * PI.toFloat()) * 0.010f
        return p.yFrontTop + (p.yRearTopRoof - p.yFrontTop) * u + arch
    }

    fun beltGlassWAtZ(z: Float): Float {
        val u = clamp01((p.zFrontBot - z) / max(0.01f, p.zFrontBot - p.zRearBot))
        return p.wFrontBot + (p.wRearBot - p.wFrontBot) * u
    }

    fun createCollector(
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        glassParts: MutableList<MeshData>,
        clearLensParts: MutableList<MeshData>,
        bodyCol: Int
    ): CarMeshCollector = CarMeshCollector(
        bodyParts = bodyParts,
        trimParts = trimParts,
        headParts = headParts,
        tailParts = tailParts,
        chromeParts = chromeParts,
        amberParts = amberParts,
        defaultBody = bodyCol,
        defaultTrim = DARK_TRIM,
        defaultChrome = CHROME,
        defaultHead = HEAD_WHITE,
        defaultTail = TAIL_RED,
        defaultAmber = HEAD_AMBER,
        tintedGlassParts = mutableListOf(),
        defaultGlass = GLASS_SMOKE,
        glassParts = glassParts,
        clearLensParts = clearLensParts
    )

    fun addUnderbodyAndWells(c: CarMeshCollector) {
        val yBedOrRear = if (p.isPickupBed) p.bedFloorY else (p.yBeltRear - 0.16f).coerceAtLeast(0.55f)
        val zRearTop = if (p.isPickupBed) p.bedFrontZ else (p.rearAxleZ - 0.18f)
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = (p.halfWidth * 1.48f).coerceAtLeast(1.15f),
                yBottom = p.yRocker - 0.008f,
                zRear = p.zRear + 0.08f,
                yRearTop = yBedOrRear,
                zRearTop = zRearTop,
                yBeltMid = (p.yBeltFront - 0.12f).coerceAtLeast(0.55f),
                zCowl = p.zCowl - 0.06f,
                yCowlTop = (p.yBeltFront - 0.14f).coerceAtLeast(0.55f),
                zFront = p.zFront - 0.08f,
                yFrontTop = (p.yFrontNose - 0.05f).coerceAtLeast(0.42f),
                topTaperX = 0.08f
            ),
            WELL_DARK
        )
        c.addTrim(
            MeshBuilder.createCylinder(0.028f, 0.028f, p.wheelTrackX * 1.66f, 10),
            WELL_DARK,
            tx = 0f, ty = p.wheelRadius - 0.05f, tz = p.rearAxleZ,
            rz = PI.toFloat() * 0.5f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(p.frontAxleZ, p.rearAxleZ)) {
                c.addTrim(
                    MeshBuilder.createCylinder(archR + 0.008f, archR + 0.008f, 0.28f, 20),
                    WELL_DARK,
                    tx = side * (p.wheelTrackX - 0.16f),
                    ty = p.wheelRadius + 0.008f,
                    tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }
    }

    /** Full-length crisp flat flanks running cleanly from zFront to zRear with exact circular arch cutouts! */
    fun addFlanksAndArches(c: CarMeshCollector, bodyCol: Int) {
        val archCol = if (p.archUseDarkTrim) BUMPER_PLASTIC else bodyCol
        val zFrontEnd = frontZAt(1f, 0f)
        val zRearEnd = rearZAt(1f, 0f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildFullLengthFlank(side, zFrontEnd, zRearEnd), bodyCol)
            c.addBody(buildArchLip(side, p.frontAxleZ), archCol)
            c.addBody(buildArchLip(side, p.rearAxleZ), archCol)
            c.addTrim(buildArchLiner(side, p.frontAxleZ), WELL_DARK)
            c.addTrim(buildArchLiner(side, p.rearAxleZ), WELL_DARK)
            addSideTrim(c, side, bodyCol)
        }
    }

    private fun buildFullLengthFlank(side: Float, zFrontEnd: Float, zRearEnd: Float): MeshData {
        val zList = ArrayList<Float>()
        zList.add(zFrontEnd)
        zList.add(zFrontEnd - 0.06f)
        fun addArc(cz: Float) {
            for (k in 0..14) {
                val ang = PI.toFloat() * (1f - k / 14f)
                zList.add(cz + cos(ang) * archR)
            }
        }
        addArc(p.frontAxleZ)
        val innerF = p.frontAxleZ - archR - 0.08f
        val innerR = p.rearAxleZ + archR + 0.08f
        for (i in 1..6) zList.add(innerF + (innerR - innerF) * (i / 7f))
        addArc(p.rearAxleZ)
        zList.add(zRearEnd + 0.06f)
        zList.add(zRearEnd)
        val sortedZ = zList.distinct().sortedDescending()

        val grid = ArrayList<List<FloatArray>>(sortedZ.size)
        for (z in sortedZ) {
            val yTop = beltYAtZ(z)
            val yBot = when {
                abs(z - p.frontAxleZ) < archR - 0.002f -> {
                    val dz = z - p.frontAxleZ
                    p.wheelRadius + sqrt((archR * archR - dz * dz).coerceAtLeast(0f))
                }
                abs(z - p.rearAxleZ) < archR - 0.002f -> {
                    val dz = z - p.rearAxleZ
                    p.wheelRadius + sqrt((archR * archR - dz * dz).coerceAtLeast(0f))
                }
                else -> p.yRocker
            }
            val baseW = halfWAtZ(z)
            val span = (yTop - yBot).coerceAtLeast(0.04f)
            val rows = ArrayList<FloatArray>(7)
            val fyCrease = p.creaseRatio
            val fys = floatArrayOf(0f, 0.25f, 0.50f, fyCrease, fyCrease + 0.14f, 1.0f)
            rows.add(floatArrayOf(side * (baseW - 0.055f), (yBot - 0.008f).coerceAtLeast(p.yRocker - 0.008f), z))
            for (fy in fys) {
                val y = yBot + span * fy.coerceAtMost(1f)
                val creaseBump = if (abs(fy - fyCrease) < 0.02f) 0.008f else 0f
                val x = flankXAt(z, y) + creaseBump
                rows.add(floatArrayOf(side * x, y, z))
            }
            rows.add(floatArrayOf(side * (baseW - 0.055f), yTop - 0.006f, z))
            grid.add(rows)
        }
        val main = MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.04f, outZ = 0f, creaseRow = 4)
        // End return caps closing the crisp nose and tail corners flush into front/rear fascias
        val fPts = grid.first()
        val fIn = fPts.map { floatArrayOf(it[0] - side * 0.09f, it[1], it[2] + 0.004f) }
        val rPts = grid.last()
        val rIn = rPts.map { floatArrayOf(it[0] - side * 0.09f, it[1], it[2] - 0.004f) }
        val fCap = MeshBuilder.createSmoothGrid(if (side > 0f) listOf(fIn, fPts) else listOf(fPts, fIn), outX = 0f, outY = 0f, outZ = 1f)
        val rCap = MeshBuilder.createSmoothGrid(if (side > 0f) listOf(rPts, rIn) else listOf(rIn, rPts), outX = 0f, outY = 0f, outZ = -1f)
        return MeshBuilder.merge(listOf(main, fCap, rCap))
    }

    private fun buildArchLip(side: Float, cz: Float): MeshData {
        val rIn = archR - 0.003f
        val rOut = rIn + p.archLipWidth
        val segs = 20
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val ca = cos(a); val sa = sin(a)
            val zIn = cz + ca * rIn; val yIn = (p.wheelRadius + sa * rIn).coerceAtLeast(p.yRocker)
            val zMid = cz + ca * (rIn + p.archLipWidth * 0.45f); val yMid = (p.wheelRadius + sa * (rIn + p.archLipWidth * 0.45f)).coerceAtLeast(p.yRocker)
            val zOut = cz + ca * rOut; val yOut = (p.wheelRadius + sa * rOut).coerceAtLeast(p.yRocker)
            val wIn = flankXAt(zIn, yIn) - 0.028f
            val wMid = flankXAt(zMid, yMid) + p.archFlareOut
            val wOut = flankXAt(zOut, yOut) + 0.002f
            grid.add(listOf(floatArrayOf(side * wIn, yIn, zIn), floatArrayOf(side * wMid, yMid, zMid), floatArrayOf(side * wOut, yOut, zOut)))
        }
        return MeshBuilder.createSmoothGrid(if (side > 0f) grid else grid.map { it.reversed() }, outX = side, outY = 0.25f, outZ = 0f)
    }

    private fun buildArchLiner(side: Float, cz: Float): MeshData {
        val r = archR - 0.004f
        val segs = 16
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val z = cz + cos(a) * r
            val y = (p.wheelRadius + sin(a) * r).coerceAtLeast(p.yRocker)
            val wOut = flankXAt(z, y) - 0.018f
            grid.add(listOf(floatArrayOf(side * (wOut - 0.24f), y, z), floatArrayOf(side * wOut, y, z)))
        }
        return MeshBuilder.createSmoothGrid(if (side > 0f) grid.map { it.reversed() } else grid, outX = -side * 0.2f, outY = -0.8f, outZ = 0f)
    }

    private fun addSideTrim(c: CarMeshCollector, side: Float, bodyCol: Int) {
        val midLen = (p.frontAxleZ - p.rearAxleZ) - archR * 2f + 0.02f
        val midZ = (p.frontAxleZ + p.rearAxleZ) * 0.5f

        // Optional lower chrome rocker trim (Brasília, Corcel II, Variant)
        if (p.rockerChrome) {
            c.addChrome(
                MeshBuilder.createBox(0.018f, 0.022f, midLen.coerceAtLeast(1.0f)),
                CHROME,
                tx = side * (flankXAt(midZ, p.yRocker + 0.036f) + 0.005f),
                ty = p.yRocker + 0.036f, tz = midZ
            )
        }
        // Optional plastic side rub strip (Elba, Prêmio)
        p.rubStripY?.let { ry ->
            c.addTrim(
                MeshBuilder.createBox(p.rubStripDepth, p.rubStripH, midLen.coerceAtLeast(1.0f)),
                p.rubStripCol,
                tx = side * (flankXAt(midZ, ry) + p.rubStripDepth * 0.35f),
                ty = ry, tz = midZ
            )
            // Short rear-quarter & front-fender rub strip extensions
            val fStart = p.frontAxleZ + archR + 0.02f
            val fEnd = frontZAt(1f, 0f)
            if (fEnd - fStart > 0.08f) {
                val fz = (fStart + fEnd) * 0.5f
                c.addTrim(
                    MeshBuilder.createBox(p.rubStripDepth, p.rubStripH, fEnd - fStart),
                    p.rubStripCol,
                    tx = side * (flankXAt(fz, ry) + p.rubStripDepth * 0.30f),
                    ty = ry, tz = fz
                )
            }
            val rStart = rearZAt(1f, 0f)
            val rEnd = p.rearAxleZ - archR - 0.02f
            if (rEnd - rStart > 0.08f) {
                val rz = (rStart + rEnd) * 0.5f
                c.addTrim(
                    MeshBuilder.createBox(p.rubStripDepth, p.rubStripH, rEnd - rStart),
                    p.rubStripCol,
                    tx = side * (flankXAt(rz, ry) + p.rubStripDepth * 0.30f),
                    ty = ry, tz = rz
                )
            }
        }
        // Door handle
        if (p.handleVerticalSlot) {
            c.addTrim(
                MeshBuilder.createBox(0.018f, 0.082f, 0.036f),
                DARK_TRIM,
                tx = side * (flankXAt(p.handleZ, p.handleY) + 0.004f),
                ty = p.handleY, tz = p.handleZ
            )
        } else if (p.handleChrome) {
            c.addChrome(
                MeshBuilder.createBox(0.020f, 0.026f, 0.125f),
                CHROME,
                tx = side * (flankXAt(p.handleZ, p.handleY) + 0.008f),
                ty = p.handleY, tz = p.handleZ
            )
        } else {
            c.addTrim(
                MeshBuilder.createBox(0.020f, 0.028f, 0.115f),
                DARK_TRIM,
                tx = side * (flankXAt(p.handleZ, p.handleY) + 0.008f),
                ty = p.handleY, tz = p.handleZ
            )
        }
        // Door seam lines
        for (sz in floatArrayOf(p.zCowl - 0.12f, p.bPillarZ - 0.02f)) {
            val yB = p.yRocker + 0.06f
            val yT = beltYAtZ(sz) - 0.01f
            c.addTrim(
                MeshBuilder.createBox(0.008f, yT - yB, 0.008f),
                RUBBER_BLACK,
                tx = side * (flankXAt(sz, (yB + yT) * 0.5f) + 0.004f),
                ty = (yB + yT) * 0.5f, tz = sz
            )
        }
        // Classic round fuel filler cap
        if (p.hasFuelCap && side < 0f) {
            c.addTrim(
                MeshBuilder.createCylinder(0.044f, 0.044f, 0.016f, 12),
                RUBBER_BLACK,
                tx = side * (flankXAt(p.fuelCapZ, p.fuelCapY) + 0.004f),
                ty = p.fuelCapY, tz = p.fuelCapZ, rz = PI.toFloat() * 0.5f
            )
        }
        // Side mirror
        val mxBase = side * (flankXAt(p.mirrorZ, p.mirrorY) + 0.01f)
        val mirrorCol = if (p.mirrorChrome) CHROME else DARK_TRIM
        c.addTrim(
            MeshBuilder.createBox(0.075f, 0.024f, 0.028f),
            if (p.mirrorChrome) CHROME else DARK_TRIM,
            tx = mxBase + side * 0.030f, ty = p.mirrorY, tz = p.mirrorZ
        )
        if (p.mirrorChrome) {
            c.addChrome(MeshBuilder.createBox(0.115f, 0.076f, 0.046f), mirrorCol, tx = mxBase + side * 0.088f, ty = p.mirrorY + 0.018f, tz = p.mirrorZ - 0.008f)
        } else {
            c.addBody(MeshBuilder.createTaperedBox(0.125f, 0.084f, 0.064f, 0.90f, 0.90f), if (p.archUseDarkTrim) DARK_TRIM else bodyCol, tx = mxBase + side * 0.092f, ty = p.mirrorY + 0.018f, tz = p.mirrorZ - 0.008f)
        }
    }

    /** Crisp flat wedge hood with slight subtle center ridge and flat front fascia closure. */
    fun addHoodAndFrontFascia(c: CarMeshCollector, bodyCol: Int, fasciaBotY: Float = p.yRocker, centerRidge: Float = 0.008f) {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.45f, 0f, 0.45f, 0.78f, 1f)
        val rows = 6
        val grid = (0..rows).map { ri ->
            val t = ri.toFloat() / rows
            xsNorm.map { xn ->
                val zEdge = frontZAt(xn, 0f)
                val z = p.zCowl + (zEdge - p.zCowl) * t
                val w = halfWAtZ(z) - 0.018f
                val yBase = p.yBeltFront + (p.yFrontNose - p.yBeltFront) * t
                val crown = (1f - xn * xn) * 0.009f
                val ridge = (1f - min(1f, abs(xn) * 8f)) * centerRidge
                floatArrayOf(xn * w, yBase + crown + ridge, z)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.92f, outZ = 0.32f, creaseRow = -1), bodyCol)

        // Flat upright front fascia wall closing nose from yFrontNose down to fasciaBotY
        val fGrid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * (p.noseHalfW - 0.014f), fasciaBotY, frontZAt(xn, -0.006f)) },
            xsNorm.map { xn -> floatArrayOf(xn * (p.noseHalfW - 0.016f), (fasciaBotY + p.yFrontNose) * 0.5f, frontZAt(xn, 0.002f)) },
            xsNorm.map { xn -> floatArrayOf(xn * (p.noseHalfW - 0.018f), p.yFrontNose + (1f - xn * xn) * 0.009f, frontZAt(xn, 0f)) }
        )
        c.addBody(MeshBuilder.createSmoothGrid(fGrid, outX = 0f, outY = 0.05f, outZ = 1f, creaseRow = -1), bodyCol)

        // Cowl vents & wipers
        c.addTrim(
            MeshBuilder.createBox(0.84f, 0.010f, 0.052f),
            GRILLE_DARK,
            ty = p.yBeltFront + 0.012f, tz = p.zCowl + 0.048f, rx = 0.10f
        )
        c.addTrim(MeshBuilder.createBox(0.42f, 0.014f, 0.016f), RUBBER_BLACK, tx = -0.22f, ty = p.yBeltFront + 0.022f, tz = p.zCowl - 0.01f, ry = 0.06f)
        c.addTrim(MeshBuilder.createBox(0.40f, 0.014f, 0.016f), RUBBER_BLACK, tx = 0.20f, ty = p.yBeltFront + 0.022f, tz = p.zCowl - 0.01f, ry = -0.05f)
    }

    /** Crisp flat horizontal rear deck for sedans/coupes (Corcel II, Prêmio). */
    fun addRearDeckAndFascia(c: CarMeshCollector, bodyCol: Int, deckStartZ: Float, deckStartY: Float, fasciaBotY: Float = p.yRocker) {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.45f, 0f, 0.45f, 0.78f, 1f)
        val rows = 4
        val grid = (0..rows).map { ri ->
            val t = ri.toFloat() / rows
            xsNorm.map { xn ->
                val zEnd = rearZAt(xn, 0f)
                val z = deckStartZ + (zEnd - deckStartZ) * t
                val w = halfWAtZ(z) - 0.018f
                val y = deckStartY + (p.yRearTop - deckStartY) * t + (1f - xn * xn) * 0.008f
                floatArrayOf(xn * w, y, z)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.96f, outZ = -0.20f, creaseRow = -1), bodyCol)
        addRearFlatFascia(c, bodyCol, fasciaBotY, p.yRearTop)
    }

    /** Crisp flat upright rear fascia wall sealing tail from yBot to yTop with optional license plate recess. */
    fun addRearFlatFascia(
        c: CarMeshCollector,
        bodyCol: Int,
        yBot: Float,
        yTop: Float,
        pocketBounds: FloatArray? = null // [absXMax, yB, yT, depth]
    ) {
        val xsNorm = floatArrayOf(-1f, -0.80f, -0.56f, -0.34f, 0f, 0.34f, 0.56f, 0.80f, 1f)
        val ys = listOf(yBot, yBot + (yTop - yBot) * 0.34f, yBot + (yTop - yBot) * 0.68f, yTop)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val x = xn * (p.tailHalfW - 0.016f)
                val push = if (pocketBounds != null && abs(x) < pocketBounds[0] && y in pocketBounds[1]..pocketBounds[2]) {
                    pocketBounds[3]
                } else 0f
                floatArrayOf(x, y, rearZAt(xn, 0f) + push)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = -1f, creaseRow = -1), bodyCol)
    }

    /** Crisp straight wraparound bumper strip (chrome OR chunky matte-black plastic) flush to flank corners. */
    fun addStraightBumper(
        c: CarMeshCollector,
        col: Int,
        isFront: Boolean,
        yBot: Float,
        yTop: Float,
        dzOut: Float,
        isChrome: Boolean = false,
        wrapLen: Float = 0.28f,
        insertStripCol: Int? = null
    ) {
        val wEdge = (if (isFront) p.noseHalfW else p.tailHalfW) + 0.008f
        val xsNorm = floatArrayOf(-1f, -0.86f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 0.86f, 1f)
        val zFn: (Float, Float) -> Float = if (isFront) ::frontZAt else ::rearZAt
        val yMid = (yBot + yTop) * 0.5f
        val mainGrid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * wEdge, yBot, zFn(xn, dzOut * 0.82f)) },
            xsNorm.map { xn -> floatArrayOf(xn * wEdge, yMid, zFn(xn, dzOut)) },
            xsNorm.map { xn -> floatArrayOf(xn * wEdge, yTop, zFn(xn, dzOut * 0.86f)) }
        )
        // Top & bottom bumper caps
        val topBack = xsNorm.map { xn -> floatArrayOf(xn * (wEdge - 0.02f), yTop, zFn(xn, -0.02f)) }
        val botBack = xsNorm.map { xn -> floatArrayOf(xn * (wEdge - 0.02f), yBot, zFn(xn, -0.02f)) }
        val mesh = MeshBuilder.merge(
            listOf(
                MeshBuilder.createSmoothGrid(mainGrid, outX = 0f, outY = 0f, outZ = if (isFront) 1f else -1f),
                MeshBuilder.createSmoothGrid(listOf(mainGrid.last(), topBack), outX = 0f, outY = 1f, outZ = 0f),
                MeshBuilder.createSmoothGrid(listOf(botBack, mainGrid.first()), outX = 0f, outY = -1f, outZ = 0f)
            )
        )
        if (isChrome) c.addChrome(mesh, col) else c.addTrim(mesh, col)

        // Wrap-around side returns clamping tightly onto flank without sticking out like ears
        val zCorner = zFn(1f, dzOut * 0.82f)
        val zReturn = if (isFront) (zCorner - wrapLen).coerceAtLeast(zFrontArchEdge + 0.02f) else (zCorner + wrapLen).coerceAtMost(zRearArchEdge - 0.02f)
        val rLen = abs(zCorner - zReturn)
        if (rLen > 0.04f) {
            val zMidR = (zCorner + zReturn) * 0.5f
            for (side in floatArrayOf(-1f, 1f)) {
                val sx = side * (flankXAt(zMidR, yMid) + 0.012f)
                val rMesh = MeshBuilder.createBox(0.032f, yTop - yBot, rLen)
                if (isChrome) c.addChrome(rMesh, col, tx = sx, ty = yMid, tz = zMidR)
                else c.addTrim(rMesh, col, tx = sx, ty = yMid, tz = zMidR)
            }
        }
        insertStripCol?.let { sc ->
            val sh = (yTop - yBot) * 0.34f
            val sGrid = listOf(
                xsNorm.map { xn -> floatArrayOf(xn * (wEdge + 0.002f), yMid - sh * 0.5f, zFn(xn, dzOut + 0.008f)) },
                xsNorm.map { xn -> floatArrayOf(xn * (wEdge + 0.002f), yMid + sh * 0.5f, zFn(xn, dzOut + 0.008f)) }
            )
            c.addTrim(MeshBuilder.createSmoothGrid(sGrid, outX = 0f, outY = 0f, outZ = if (isFront) 1f else -1f), sc)
        }
    }

    /** Crisp boxy upright/sloped greenhouse with thin realistic pillars and opaque smoked glass. */
    fun addCrispGreenhouse(c: CarMeshCollector, roofCol: Int) {
        val trimCol = if (p.trimIsChrome) CHROME else RUBBER_BLACK
        val xsNorm = floatArrayOf(-1f, -0.70f, -0.35f, 0f, 0.35f, 0.70f, 1f)
        val glassInset = 0.018f
        val endGlassInset = 0.032f

        // Solid dark opaque inner cabin core box recessed safely inside the glass panes
        // so zero gaps, sky leaks, or inverted faces can ever show through the greenhouse.
        val coreZMin = p.zRearTop + 0.04f
        val coreZMax = p.zFrontTop - 0.04f
        val coreYMin = max(p.yFrontBot, p.yRearBot) - 0.03f
        val coreYMax = min(p.yFrontTop, p.yRearTopRoof) - 0.04f
        if (coreZMax - coreZMin > 0.16f && coreYMax - coreYMin > 0.12f) {
            val coreW = (min(p.wFrontTop, p.wRearTop) - 0.055f).coerceAtLeast(0.45f) * 2f
            c.addTrim(
                MeshBuilder.createBox(coreW, coreYMax - coreYMin, coreZMax - coreZMin),
                WELL_DARK,
                ty = (coreYMin + coreYMax) * 0.5f,
                tz = (coreZMin + coreZMax) * 0.5f
            )
        }

        // Flat crisp roof slab
        val roofZs = (0..4).map { i -> p.zRearTop + (p.zFrontTop - p.zRearTop) * (i / 4f) }
        val roofGrid = roofZs.map { z ->
            val w = roofWAtZ(z) + 0.008f
            val yE = roofYAtZ(z) + 0.008f
            xsNorm.map { xn -> floatArrayOf(xn * w, yE + (1f - xn * xn) * p.roofCrownY, z) }
        }
        c.addBody(MeshBuilder.createSmoothGrid(roofGrid, outX = 0f, outY = 1f, outZ = 0f), roofCol)

        // Front roof brow
        val fBrow = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * (p.wFrontTop + 0.008f), p.yFrontTop + 0.008f + (1f - xn * xn) * p.roofCrownY, p.zFrontTop + 0.012f) },
            xsNorm.map { xn -> floatArrayOf(xn * (p.wFrontTop + 0.006f), p.yFrontTop - 0.026f + (1f - xn * xn) * p.roofCrownY, p.zFrontTop + 0.004f) }
        )
        c.addBody(MeshBuilder.createSmoothGrid(fBrow, outX = 0f, outY = 0.25f, outZ = 1f), roofCol)

        // Rear roof brow
        val rBrow = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * (p.wRearTop + 0.008f), p.yRearTopRoof + 0.008f + (1f - xn * xn) * p.roofCrownY, p.zRearTop - 0.012f) },
            xsNorm.map { xn -> floatArrayOf(xn * (p.wRearTop + 0.006f), p.yRearTopRoof - 0.026f + (1f - xn * xn) * p.roofCrownY, p.zRearTop - 0.004f) }
        )
        c.addBody(MeshBuilder.createSmoothGrid(rBrow, outX = 0f, outY = 0.25f, outZ = -1f), roofCol)

        // Front opaque smoked windshield (clamped cleanly inside A-pillars and roof brow)
        val frontGlass = (0..2).map { ri ->
            val t = ri / 2f
            val y = p.yFrontBot + (p.yFrontTop - p.yFrontBot) * t
            val z = p.zFrontBot + (p.zFrontTop - p.zFrontBot) * t
            val w = (p.wFrontBot + (p.wFrontTop - p.wFrontBot) * t) - endGlassInset
            xsNorm.map { xn -> floatArrayOf(xn * w, y, z + (1f - xn * xn) * p.wsCrownZ) }
        }
        c.addOpaqueGlass(MeshBuilder.createSmoothGrid(frontGlass, outX = 0f, outY = 0.55f, outZ = 0.84f), GLASS_SMOKE)

        // Rear opaque smoked window (crisp flat rectangle clamped cleanly inside C-pillars!)
        val rearGlass = (0..2).map { ri ->
            val t = ri / 2f
            val y = p.yRearBot + (p.yRearTopRoof - p.yRearBot) * t
            val z = p.zRearBot + (p.zRearTop - p.zRearBot) * t
            val w = (p.wRearBot + (p.wRearTop - p.wRearBot) * t) - endGlassInset
            xsNorm.map { xn -> floatArrayOf(xn * w, y, z - (1f - xn * xn) * p.rgCrownZ) }
        }
        c.addOpaqueGlass(MeshBuilder.createSmoothGrid(rearGlass, outX = 0f, outY = 0.45f, outZ = -0.88f), GLASS_SMOKE)

        // Thin top/bottom windshield & rear window gaskets
        c.addTrim(MeshBuilder.createBox((p.wFrontBot - 0.036f) * 2f, 0.018f, 0.018f), trimCol, ty = p.yFrontBot + 0.005f, tz = p.zFrontBot + 0.004f)
        c.addTrim(MeshBuilder.createBox((p.wFrontTop - 0.036f) * 2f, 0.018f, 0.018f), trimCol, ty = p.yFrontTop - 0.012f, tz = p.zFrontTop + 0.008f)
        c.addTrim(MeshBuilder.createBox((p.wRearBot - 0.036f) * 2f, 0.018f, 0.018f), trimCol, ty = p.yRearBot + 0.005f, tz = p.zRearBot - 0.004f)
        c.addTrim(MeshBuilder.createBox((p.wRearTop - 0.036f) * 2f, 0.018f, 0.018f), trimCol, ty = p.yRearTopRoof - 0.012f, tz = p.zRearTop - 0.008f)

        // Exact greenhouse side profile Z stops (prevents triangular diagonal cutoff on A & C pillars!)
        val sideZs = buildList {
            add(p.zRearBot + 0.015f)
            add(p.zRearTop)
            p.extraMidPillarZ?.let { add(it) }
            add(p.bPillarZ)
            add(p.zFrontTop)
            add(p.zFrontBot - 0.015f)
        }.distinct().sorted()

        fun sideTopAtZ(z: Float): Pair<Float, Float> = when {
            z > p.zFrontTop -> {
                val u = clamp01((z - p.zFrontTop) / max(0.01f, p.zFrontBot - p.zFrontTop))
                val yT = p.yFrontTop + (p.yFrontBot - p.yFrontTop) * u
                val wT = (p.wFrontTop + (p.wFrontBot - p.wFrontTop) * u) - glassInset
                yT to wT
            }
            z < p.zRearTop -> {
                val u = clamp01((p.zRearTop - z) / max(0.01f, p.zRearTop - p.zRearBot))
                val yT = p.yRearTopRoof + (p.yRearBot - p.yRearTopRoof) * u
                val wT = (p.wRearTop + (p.wRearBot - p.wRearTop) * u) - glassInset
                yT to wT
            }
            else -> roofYAtZ(z) to (roofWAtZ(z) - glassInset)
        }

        fun sideBotAtZ(z: Float): Pair<Float, Float> {
            val u = clamp01((p.zFrontBot - z) / max(0.01f, p.zFrontBot - p.zRearBot))
            val yB = p.yFrontBot + (p.yRearBot - p.yFrontBot) * u
            val wB = (p.wFrontBot + (p.wRearBot - p.wFrontBot) * u) - glassInset
            return yB to wB
        }

        // Flat side windows & crisp thin A / B / (optional mid) / C pillars
        for (side in floatArrayOf(-1f, 1f)) {
            val sGrid = (0..1).map { row ->
                val fy = row.toFloat()
                sideZs.map { z ->
                    val (yB, wB) = sideBotAtZ(z)
                    val (yT, wT) = sideTopAtZ(z)
                    val safeYT = max(yT, yB + 0.008f)
                    floatArrayOf(side * (wB + (wT - wB) * fy), yB + (safeYT - yB) * fy, z)
                }
            }
            c.addOpaqueGlass(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) sGrid else sGrid.map { it.reversed() },
                    outX = side, outY = 0.16f, outZ = 0f
                ),
                GLASS_SMOKE
            )

            // Crisp thin A-pillar (front + side face)
            addPillarPair(
                c, roofCol, side,
                zB = p.zFrontBot, yB = p.yFrontBot, wB = p.wFrontBot, spanB = 0.056f,
                zT = p.zFrontTop, yT = p.yFrontTop, wT = p.wFrontTop, spanT = 0.050f,
                isFront = true
            )
            // Crisp slim B-pillar (sits cleanly outside glassInset)
            val bz = p.bPillarZ
            val (bYB, bWB) = sideBotAtZ(bz)
            val (bYT, bWT) = sideTopAtZ(bz)
            val bGrid = listOf(
                listOf(floatArrayOf(side * (bWB + 0.014f), bYB, bz - 0.026f), floatArrayOf(side * (bWB + 0.014f), bYB, bz + 0.026f)),
                listOf(floatArrayOf(side * (bWT + 0.016f), bYT + 0.004f, bz - 0.022f), floatArrayOf(side * (bWT + 0.016f), bYT + 0.004f, bz + 0.022f))
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) bGrid else bGrid.map { it.reversed() }, outX = side, outY = 0.18f, outZ = 0f),
                if (p.trimIsChrome) CHROME else DARK_TRIM
            )

            // Optional mid pillar for 3-window station wagons (Variant, Elba)
            p.extraMidPillarZ?.let { mz ->
                val (mYB, mWB) = sideBotAtZ(mz)
                val (mYT, mWT) = sideTopAtZ(mz)
                val mGrid = listOf(
                    listOf(floatArrayOf(side * (mWB + 0.014f), mYB, mz - 0.024f), floatArrayOf(side * (mWB + 0.014f), mYB, mz + 0.024f)),
                    listOf(floatArrayOf(side * (mWT + 0.016f), mYT + 0.004f, mz - 0.022f), floatArrayOf(side * (mWT + 0.016f), mYT + 0.004f, mz + 0.022f))
                )
                c.addBody(
                    MeshBuilder.createSmoothGrid(if (side > 0f) mGrid else mGrid.map { it.reversed() }, outX = side, outY = 0.18f, outZ = 0f),
                    roofCol
                )
            }

            // Optional classic vent-window ("quebra-vento") divider
            if (p.hasVentWindowBar) {
                val vz = p.ventBarZ
                val (vYB, vWB) = sideBotAtZ(vz)
                val (vYT, vWT) = sideTopAtZ((vz - 0.06f).coerceIn(p.zRearTop, p.zFrontTop))
                val vGrid = listOf(
                    listOf(floatArrayOf(side * (vWB + 0.006f), vYB, vz - 0.007f), floatArrayOf(side * (vWB + 0.006f), vYB, vz + 0.007f)),
                    listOf(floatArrayOf(side * (vWT + 0.006f), vYT - 0.006f, vz - 0.068f), floatArrayOf(side * (vWT + 0.006f), vYT - 0.006f, vz - 0.054f))
                )
                c.addChrome(MeshBuilder.createSmoothGrid(if (side > 0f) vGrid else vGrid.map { it.reversed() }, outX = side, outY = 0.1f, outZ = 0f), CHROME)
            }

            // Crisp flat-bevel C-pillar matching the boxy greenhouse corner cleanly!
            addPillarPair(
                c, roofCol, side,
                zB = p.zRearBot, yB = p.yRearBot, wB = p.wRearBot, spanB = p.cPillarBotZSpan,
                zT = p.zRearTop, yT = p.yRearTopRoof, wT = p.wRearTop, spanT = p.cPillarTopZSpan,
                isFront = false
            )

            // Slim window sill & rain gutter trim sealing side glass bottom & top
            val sZs = listOf(p.zRearBot + 0.015f, p.bPillarZ, p.zFrontBot - 0.015f)
            val sill = listOf(
                sZs.map { z -> val (yB, wB) = sideBotAtZ(z); floatArrayOf(side * (wB + 0.018f), yB - 0.014f, z) },
                sZs.map { z -> val (yB, wB) = sideBotAtZ(z); floatArrayOf(side * (wB + 0.010f), yB + 0.010f, z) }
            )
            c.addTrim(MeshBuilder.createSmoothGrid(if (side > 0f) sill else sill.map { it.reversed() }, outX = side, outY = 0.25f, outZ = 0f), trimCol)

            val rZs = listOf(p.zRearTop, (p.zRearTop + p.zFrontTop) * 0.5f, p.zFrontTop)
            val rail = listOf(
                rZs.map { z -> val (yT, wT) = sideTopAtZ(z); floatArrayOf(side * (wT + 0.020f), yT - 0.002f, z) },
                rZs.map { z -> val (yT, wT) = sideTopAtZ(z); floatArrayOf(side * (wT + 0.026f), yT + 0.014f, z) }
            )
            c.addTrim(MeshBuilder.createSmoothGrid(if (side > 0f) rail else rail.map { it.reversed() }, outX = side, outY = 0.55f, outZ = 0f), trimCol)
        }
    }

    private fun addPillarPair(
        c: CarMeshCollector, col: Int, side: Float,
        zB: Float, yB: Float, wB: Float, spanB: Float,
        zT: Float, yT: Float, wT: Float, spanT: Float,
        isFront: Boolean
    ) {
        val dir = if (isFront) -1f else 1f
        val endZOff = if (isFront) 0.010f else -0.010f
        val sideGrid = listOf(
            listOf(floatArrayOf(side * (wB + 0.004f), yB - 0.008f, zB + endZOff), floatArrayOf(side * (wB + 0.004f), yB - 0.008f, zB + dir * spanB)),
            listOf(floatArrayOf(side * (wT + 0.004f), yT + 0.008f, zT + endZOff), floatArrayOf(side * (wT + 0.004f), yT + 0.008f, zT + dir * spanT))
        )
        c.addBody(
            MeshBuilder.createSmoothGrid(if (side > 0f) sideGrid else sideGrid.map { it.reversed() }, outX = side, outY = 0.16f, outZ = 0f),
            col
        )
        val faceGrid = listOf(
            listOf(floatArrayOf(side * (wB - 0.048f), yB - 0.008f, zB + endZOff), floatArrayOf(side * (wB + 0.004f), yB - 0.008f, zB + endZOff)),
            listOf(floatArrayOf(side * (wT - 0.044f), yT + 0.008f, zT + endZOff), floatArrayOf(side * (wT + 0.004f), yT + 0.008f, zT + endZOff))
        )
        c.addBody(
            MeshBuilder.createSmoothGrid(if (side > 0f) faceGrid else faceGrid.map { it.reversed() }, outX = side * 0.2f, outY = 0.2f, outZ = if (isFront) 1f else -1f),
            col
        )
    }

    /** Crisp box-section exhaust pipe under rear bumper. */
    fun addExhaust(c: CarMeshCollector, x: Float, y: Float, zEnd: Float, r: Float = 0.028f) {
        c.addChrome(MeshBuilder.createCylinder(r, r, 0.16f, 12), DARK_TRIM, tx = x, ty = y, tz = zEnd + 0.06f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createCylinder(r * 0.72f, r * 0.72f, 0.17f, 10), GRILLE_DARK, tx = x, ty = y, tz = zEnd + 0.052f, rx = PI.toFloat() * 0.5f)
    }

    /** Crisp license plate backing + decal on flat rear fascia or bumper. */
    fun addRearPlate(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>, y: Float, z: Float, w: Float = 0.34f, h: Float = 0.098f) {
        c.addTrim(MeshBuilder.createBox(w + 0.028f, h + 0.014f, 0.016f), RUBBER_BLACK, ty = y, tz = z)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(w, h), ty = y, tz = z - 0.011f, ry = PI.toFloat())
        )
    }

    /** Classic angled rear quarter boxer cooling louvers (Brasília & Variant). */
    fun addSideLouvers(c: CarMeshCollector, startZ: Float, count: Int, spacing: Float, y: Float, height: Float = 0.072f) {
        for (side in floatArrayOf(-1f, 1f)) {
            for (i in 0 until count) {
                val lz = startZ - i * spacing
                val lx = side * (flankXAt(lz, y) + 0.003f)
                c.addTrim(
                    MeshBuilder.createBox(0.016f, height, 0.014f),
                    GRILLE_DARK,
                    tx = lx, ty = y, tz = lz, rx = -0.34f
                )
            }
        }
    }

    /** Vertical black/chrome rubber bumper overriders (batentes). */
    fun addBumperOverriders(c: CarMeshCollector, isFront: Boolean, xOffset: Float, yCenter: Float, dzOut: Float, height: Float = 0.155f, isChrome: Boolean = false) {
        val wEdge = if (isFront) p.noseHalfW else p.tailHalfW
        for (side in floatArrayOf(-1f, 1f)) {
            val ox = side * xOffset
            val oz = if (isFront) frontZAt(ox / wEdge, dzOut) else rearZAt(ox / wEdge, dzOut)
            c.addTrim(MeshBuilder.createBox(0.052f, height, 0.062f), RUBBER_BLACK, tx = ox, ty = yCenter, tz = oz)
            if (isChrome) {
                c.addChrome(MeshBuilder.createBox(0.036f, height - 0.020f, 0.020f), CHROME, tx = ox, ty = yCenter, tz = oz + (if (isFront) 0.026f else -0.026f))
            }
        }
    }
}
