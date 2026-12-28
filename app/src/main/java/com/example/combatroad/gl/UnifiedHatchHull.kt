package com.example.combatroad.gl

import kotlin.math.*

/**
 * Parameters describing a single unified exterior envelope for compact hatchbacks.
 * Every panel (flanks, arches, hood, bumpers, grilles, lights, hatch, roof & glass)
 * samples the exact same math functions so edges meet flush with zero protruding
 * bumper wings, floating wheel arch strips, or detached lamp bezels.
 */
data class HatchHullParams(
    val frontAxleZ: Float,
    val rearAxleZ: Float,
    val wheelRadius: Float,
    val wheelWidth: Float,
    val wheelTrackX: Float,
    val archClearance: Float = 0.044f,

    val zFront: Float,
    val zRear: Float,
    val zCowl: Float,
    val zMidBelt: Float = -0.35f,

    val yRocker: Float = 0.22f,
    val yNoseTop: Float,
    val yBeltFront: Float,
    val yBeltMid: Float,
    val yBeltRear: Float,
    val yBumperTopFront: Float,
    val yBumperTopRear: Float,

    val archCornerWFront: Float,
    val archCornerWRear: Float,
    val noseEdgeW: Float,
    val tailEdgeW: Float,
    val bellyMid: Float = 0.028f,
    val rearHip: Float = 0.014f,

    val flankBulgePeak: Float = 0.032f,
    val flankSillTuck: Float = 0.022f,
    val flankBeltTuck: Float = 0.034f,

    val bumperPower: Float = 2.40f,
    val noseSlopeExp: Float = 2.4f,
    val hoodCrown: Float = 0.036f,
    val hoodCenterFullness: Float = 0.010f,
    val hoodCenterEase: Float = 0.54f,

    // Greenhouse envelope
    val zFrontBot: Float,
    val yFrontBot: Float,
    val wFrontBot: Float,
    val zFrontTop: Float,
    val yFrontTop: Float,
    val wFrontTop: Float,
    val zMidRoof: Float,
    val yMidRoof: Float,
    val wMidRoof: Float,
    val zRearTop: Float,
    val yRearTop: Float,
    val wRearTop: Float,
    val zRearBot: Float,
    val yRearBot: Float,
    val wRearBot: Float,
    val roofCrownY: Float = 0.038f,
    val wsCrownZ: Float = 0.048f,
    val rgCrownZ: Float = 0.034f,

    // Trim & exterior styling
    val isFourDoor: Boolean = false,
    val frontDoorSeamZ: Float = 0.62f,
    val midDoorSeamZ: Float = -0.22f,
    val rearDoorSeamZ: Float = -0.94f,
    val bPillarZ: Float = -0.26f,
    val handleY: Float = 0.74f,
    val handleFrontZ: Float = -0.06f,
    val handleRearZ: Float = -0.78f,
    val mirrorZ: Float = 0.58f,
    val mirrorY: Float = 0.90f,
    val archFlare: Float = 0.020f,
    val archLipWidth: Float = 0.038f,
    val archUseDarkTrim: Boolean = false,
    val rubStripY: Float? = null,
    val rubStripH: Float = 0.042f,
    val rubStripDepth: Float = 0.014f,
    val rubStripCol: Int = 0xFF1A1E26.toInt(),
    val bodyHandles: Boolean = false,
    val bodyMirrors: Boolean = true,
    val hasFuelCap: Boolean = true,
    val fuelCapZ: Float = -1.10f,
    val fuelCapY: Float = 0.78f
)

/**
 * Shared single-envelope exterior geometry builder matching the corner-clean
 * method established in FordKaGeometry.kt.
 * Interior is intentionally left empty behind glossy opaque smoked ("enfume") glass.
 */
class UnifiedHatchHull(val p: HatchHullParams) {

    val archR: Float = p.wheelRadius + p.archClearance
    val zFrontArchEdge: Float = p.frontAxleZ + archR
    val zRearArchEdge: Float = p.rearAxleZ - archR

    companion object {
        const val DARK_TRIM = 0xFF181C24.toInt()
        const val RUBBER_DARK = 0xFF101319.toInt()
        const val WELL_DARK = 0xFF0A0D12.toInt()
        const val GRILLE_DARK = 0xFF0B0F15.toInt()
        const val CHROME = 0xFFE2E8F0.toInt()
        const val GLASS_SMOKE = 0xFF16202C.toInt()
        const val MIRROR_GLASS = 0xFF283444.toInt()
        const val HEAD_CREAM = 0xFFF9F1CC.toInt()
        const val HEAD_AMBER = 0xFFF59E0B.toInt()
        const val TAIL_RED = 0xFFD92626.toInt()
        const val TAIL_BEZEL = 0xFF3A0A0D.toInt()
        const val REV_CLEAR = 0xFFEDF2F7.toInt()

        fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

        fun smoothstep01(t: Float): Float {
            val u = clamp01(t)
            return u * u * (3f - 2f * u)
        }
    }

    /** Exact horizontal planform half-width at any longitudinal Z coordinate. */
    fun planformHalfW(z: Float): Float = when {
        z > zFrontArchEdge -> {
            val t = clamp01((z - zFrontArchEdge) / max(0.04f, p.zFront - zFrontArchEdge))
            p.archCornerWFront + (p.noseEdgeW - p.archCornerWFront) * t * t
        }
        z < zRearArchEdge -> {
            val t = clamp01((zRearArchEdge - z) / max(0.04f, zRearArchEdge - p.zRear))
            p.archCornerWRear + (p.tailEdgeW - p.archCornerWRear) * t * t
        }
        else -> {
            val u = clamp01((z - zRearArchEdge) / max(0.10f, zFrontArchEdge - zRearArchEdge))
            val belly = sin(u * PI.toFloat()) * p.bellyMid
            val hipWindow = (zRearArchEdge + 0.04f)..(zRearArchEdge + 0.92f)
            val rearHip = if (z in hipWindow) {
                p.rearHip * sin(clamp01((z - (zRearArchEdge + 0.04f)) / 0.88f) * PI.toFloat())
            } else 0f
            val base = p.archCornerWRear + (p.archCornerWFront - p.archCornerWRear) * u
            base + belly + rearHip
        }
    }

    /** Exact beltline / hood top height along the outer flank. */
    fun beltYAtZ(z: Float): Float = when {
        z >= p.zCowl -> {
            val u = clamp01((z - p.zCowl) / max(0.05f, zFrontArchEdge - p.zCowl))
            val ease = u.pow(p.noseSlopeExp)
            p.yBeltFront + (p.yBumperTopFront - p.yBeltFront) * ease
        }
        z >= p.zMidBelt -> {
            val t = clamp01((z - p.zMidBelt) / max(0.05f, p.zCowl - p.zMidBelt))
            p.yBeltMid + (p.yBeltFront - p.yBeltMid) * t
        }
        else -> {
            val t = clamp01((p.zMidBelt - z) / max(0.05f, p.zMidBelt - p.zRear))
            p.yBeltMid + (p.yBeltRear - p.yBeltMid) * (t * 0.82f + t * t * 0.18f)
        }
    }

    /** Exact outer X bulge offset of the curved flank at (y, yBot, yTop). */
    fun flankBulgeAt(y: Float, yBot: Float, yTop: Float): Float {
        val span = (yTop - yBot).coerceAtLeast(0.05f)
        val fy = clamp01((y - yBot) / span)
        return sin(fy * PI.toFloat()) * p.flankBulgePeak -
            (1f - fy) * (1f - fy) * p.flankSillTuck -
            fy * fy * p.flankBeltTuck
    }

    fun flankXAt(z: Float, y: Float): Float =
        planformHalfW(z) + flankBulgeAt(y, p.yRocker, beltYAtZ(z))

    /**
     * Exact front nose/bumper Z curve for xNorm in [-1, 1].
     * Strictly >= zFrontArchEdge at |xNorm| = 1 so corners NEVER cut across front wheel arches.
     */
    fun frontBumperZ(xNorm: Float, dzCenter: Float): Float {
        val ax = abs(xNorm).coerceIn(0f, 1f)
        val zCenter = p.zFront + dzCenter
        val drop = (zCenter - zFrontArchEdge).coerceAtLeast(0f)
        return zCenter - drop * ax.pow(p.bumperPower)
    }

    /**
     * Exact rear bumper Z curve for xNorm in [-1, 1].
     * Strictly <= zRearArchEdge at |xNorm| = 1 so corners NEVER cut across rear wheel arches.
     */
    fun rearBumperZ(xNorm: Float, dzBack: Float): Float {
        val ax = abs(xNorm).coerceIn(0f, 1f)
        val zCenter = p.zRear - dzBack
        val pullForward = (zRearArchEdge - zCenter).coerceAtLeast(0f)
        return zCenter + pullForward * ax.pow(p.bumperPower)
    }

    /**
     * Exact hood/fender-top surface point for normalized lateral xn in [-1, 1] and forward t in [0, 1].
     * Matches flank top edge (planformHalfW(z) - flankBeltTuck, beltYAtZ(z)) continuously at |xn|=1
     * and matches frontBumperZ(xn, 0f) seamlessly at t=1.
     */
    fun hoodSurfacePoint(xn: Float, t: Float): FloatArray {
        val ax = abs(xn).coerceIn(0f, 1f)
        val zFrontEdge = frontBumperZ(xn, 0f)
        val z = p.zCowl + (zFrontEdge - p.zCowl) * t
        val hw = planformHalfW(z) - p.flankBeltTuck
        val x = xn * hw
        val yEdge = beltYAtZ(z)
        val centerT = clamp01((z - p.zCowl) / max(0.05f, p.zFront - p.zCowl))
        val yCenterBase = p.yBeltFront + (p.yNoseTop - p.yBeltFront) *
            (centerT * centerT * p.hoodCenterEase + centerT * (1f - p.hoodCenterEase))
        val bow = 1f - ax * ax
        val yBase = yEdge + (yCenterBase - yEdge) * bow
        val crown = p.hoodCrown * (1f - 0.36f * t) * bow
        val centerFull = (1f - min(1f, ax * 1.45f)).pow(2f) * p.hoodCenterFullness * sin(t * PI.toFloat())
        return floatArrayOf(x, yBase + crown + centerFull, z)
    }

    fun roofWAtZ(z: Float): Float = if (z >= p.zMidRoof) {
        val u = smoothstep01((z - p.zMidRoof) / max(0.01f, p.zFrontTop - p.zMidRoof))
        p.wMidRoof + (p.wFrontTop - p.wMidRoof) * u
    } else {
        val u = smoothstep01((p.zMidRoof - z) / max(0.01f, p.zMidRoof - p.zRearTop))
        p.wMidRoof + (p.wRearTop - p.wMidRoof) * u
    }

    fun roofEdgeYAtZ(z: Float): Float = if (z >= p.zMidRoof) {
        val u = clamp01((z - p.zMidRoof) / max(0.01f, p.zFrontTop - p.zMidRoof))
        p.yMidRoof + (p.yFrontTop - p.yMidRoof) * u * u
    } else {
        val u = clamp01((p.zMidRoof - z) / max(0.01f, p.zMidRoof - p.zRearTop))
        p.yMidRoof + (p.yRearTop - p.yMidRoof) * u * u
    }

    fun beltWAtZ(z: Float): Float {
        val midW = (p.wFrontBot + p.wRearBot) * 0.5f + 0.046f
        return if (z >= p.zMidBelt) {
            val u = clamp01((z - p.zMidBelt) / max(0.01f, p.zFrontBot - p.zMidBelt))
            midW + (p.wFrontBot - midW) * u
        } else {
            val u = clamp01((p.zMidBelt - z) / max(0.01f, p.zMidBelt - p.zRearBot))
            midW + (p.wRearBot - midW) * u
        }
    }

    /** Creates collector configured with opaque dark smoked ("enfume") glass and no interior clutter. */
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
        defaultHead = HEAD_CREAM,
        defaultTail = TAIL_RED,
        defaultAmber = HEAD_AMBER,
        tintedGlassParts = mutableListOf(),
        defaultGlass = GLASS_SMOKE,
        glassParts = glassParts,
        clearLensParts = clearLensParts
    )

    fun addSealedUnderbodyAndWheelWells(c: CarMeshCollector) {
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = (p.archCornerWFront * 1.46f).coerceAtLeast(1.10f),
                yBottom = p.yRocker - 0.008f,
                zRear = zRearArchEdge + 0.06f,
                yRearTop = (p.yBeltRear - 0.22f).coerceAtLeast(0.55f),
                zRearTop = p.rearAxleZ - 0.14f,
                yBeltMid = (p.yBeltMid - 0.16f).coerceAtLeast(0.55f),
                zCowl = p.zCowl - 0.08f,
                yCowlTop = (p.yBeltFront - 0.16f).coerceAtLeast(0.55f),
                zFront = zFrontArchEdge - 0.06f,
                yFrontTop = (p.yBumperTopFront - 0.06f).coerceAtLeast(0.42f),
                topTaperX = 0.14f
            ),
            WELL_DARK
        )
        c.addTrim(
            MeshBuilder.createCylinder(0.030f, 0.030f, p.wheelTrackX * 1.66f, 10),
            WELL_DARK,
            tx = 0f, ty = p.wheelRadius - 0.06f, tz = p.rearAxleZ,
            rz = PI.toFloat() * 0.5f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(p.frontAxleZ, p.rearAxleZ)) {
                c.addTrim(
                    MeshBuilder.createCylinder(archR + 0.010f, archR + 0.010f, 0.28f, 20),
                    WELL_DARK,
                    tx = side * (p.wheelTrackX - 0.17f),
                    ty = p.wheelRadius + 0.008f,
                    tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }
    }

    fun addFlanksAndArches(c: CarMeshCollector, bodyCol: Int) {
        val archCol = if (p.archUseDarkTrim) DARK_TRIM else bodyCol
        val handleCol = if (p.bodyHandles) bodyCol else DARK_TRIM
        val mirrorCol = if (p.bodyMirrors) bodyCol else DARK_TRIM

        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildFlank(side), bodyCol)
            c.addBody(buildMatchedArchLip(side, p.frontAxleZ, isFront = true), archCol)
            c.addBody(buildMatchedArchLip(side, p.rearAxleZ, isFront = false), archCol)
            c.addTrim(buildArchInnerLiner(side, p.frontAxleZ), WELL_DARK)
            c.addTrim(buildArchInnerLiner(side, p.rearAxleZ), WELL_DARK)

            // Tucked under-sill shadow strip between wheel arches
            val sillLen = (p.frontAxleZ - p.rearAxleZ) - archR * 2f + 0.06f
            c.addTrim(
                MeshBuilder.createBox(0.07f, 0.026f, sillLen.coerceAtLeast(0.8f)),
                RUBBER_DARK,
                tx = side * (planformHalfW(0f) - 0.088f),
                ty = p.yRocker - 0.006f,
                tz = (p.frontAxleZ + p.rearAxleZ) * 0.5f
            )

            addExteriorDoorDetails(c, side, bodyCol, handleCol)
            addSculptedSideMirror(c, side, mirrorCol)
        }
    }

    private fun buildFlank(side: Float): MeshData {
        val zList = ArrayList<Float>()
        fun addArc(cz: Float) {
            for (k in 0..14) {
                val ang = PI.toFloat() * (1f - k / 14f)
                zList.add(cz + cos(ang) * archR)
            }
        }
        addArc(p.frontAxleZ)
        val innerFront = p.frontAxleZ - archR - 0.08f
        val innerRear = p.rearAxleZ + archR + 0.08f
        for (i in 1..6) {
            zList.add(innerFront + (innerRear - innerFront) * (i / 7f))
        }
        addArc(p.rearAxleZ)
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
            val baseW = planformHalfW(z)
            val span = (yTop - yBot).coerceAtLeast(0.05f)
            val rows = ArrayList<FloatArray>(9)
            rows.add(floatArrayOf(side * (baseW - 0.068f), (yBot - 0.010f).coerceAtLeast(p.yRocker - 0.008f), z))
            for (fy in floatArrayOf(0f, 0.16f, 0.36f, 0.56f, 0.76f, 0.90f, 1.0f)) {
                val y = yBot + span * fy
                val x = baseW + flankBulgeAt(y, yBot, yTop)
                rows.add(floatArrayOf(side * x, y, z))
            }
            rows.add(floatArrayOf(side * (baseW - 0.095f), yTop - 0.010f, z))
            grid.add(rows)
        }

        val main = MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
        val frontPts = grid.first()
        val rearPts = grid.last()
        val frontIn = frontPts.map { pt -> floatArrayOf(pt[0] - side * 0.14f, pt[1], pt[2] - 0.02f) }
        val rearIn = rearPts.map { pt -> floatArrayOf(pt[0] - side * 0.14f, pt[1], pt[2] + 0.02f) }
        val fCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(frontIn, frontPts) else listOf(frontPts, frontIn),
            outX = 0f, outY = 0f, outZ = 1f
        )
        val rCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(rearPts, rearIn) else listOf(rearIn, rearPts),
            outX = 0f, outY = 0f, outZ = -1f
        )
        return MeshBuilder.merge(listOf(main, fCap, rCap))
    }

    private fun buildMatchedArchLip(side: Float, cz: Float, isFront: Boolean): MeshData {
        val rIn = archR - 0.003f
        val rOut = rIn + p.archLipWidth
        val segs = 22
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val ca = cos(a)
            val sa = sin(a)
            fun clampArchZ(z: Float): Float =
                if (isFront) z.coerceAtMost(zFrontArchEdge) else z.coerceAtLeast(zRearArchEdge)

            val zIn = clampArchZ(cz + ca * rIn)
            val yIn = (p.wheelRadius + sa * rIn).coerceAtLeast(p.yRocker)
            val zMid = clampArchZ(cz + ca * (rIn + p.archLipWidth * 0.45f))
            val yMid = (p.wheelRadius + sa * (rIn + p.archLipWidth * 0.45f)).coerceAtLeast(p.yRocker)
            val zOut = clampArchZ(cz + ca * rOut)
            val yOut = (p.wheelRadius + sa * rOut).coerceAtLeast(p.yRocker)

            val topIn = beltYAtZ(zIn)
            val topMid = beltYAtZ(zMid)
            val topOut = beltYAtZ(zOut)
            val xFlankIn = planformHalfW(zIn) + flankBulgeAt(yIn.coerceAtMost(topIn), yIn, topIn)
            val xFlankMid = planformHalfW(zMid) + flankBulgeAt(yMid.coerceAtMost(topMid), yIn, topMid)
            val xFlankOut = planformHalfW(zOut) + flankBulgeAt(yOut.coerceAtMost(topOut), yIn, topOut)

            val env = sin(a).pow(0.85f)
            val boost = p.archFlare * env
            grid.add(
                listOf(
                    floatArrayOf(side * (xFlankIn - 0.022f), yIn, zIn),
                    floatArrayOf(side * (xFlankMid + boost), yMid.coerceAtMost(topMid - 0.004f), zMid),
                    floatArrayOf(side * (xFlankOut + 0.001f), yOut.coerceAtMost(topOut - 0.002f), zOut)
                )
            )
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.25f, outZ = 0f, creaseRow = 1)
    }

    private fun buildArchInnerLiner(side: Float, cz: Float): MeshData {
        val r = archR - 0.004f
        val segs = 18
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val z = cz + cos(a) * r
            val y = (p.wheelRadius + sin(a) * r).coerceAtLeast(p.yRocker)
            val baseW = planformHalfW(z) - 0.015f
            grid.add(
                listOf(
                    floatArrayOf(side * (baseW - 0.14f), y, z),
                    floatArrayOf(side * baseW, y, z)
                )
            )
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = -0.6f, outZ = 0f)
    }

    private fun addExteriorDoorDetails(
        c: CarMeshCollector,
        side: Float,
        bodyCol: Int,
        handleCol: Int
    ) {
        fun doorXAt(z: Float, y: Float): Float = flankXAt(z, y) + 0.004f

        fun addVertSeam(zBase: Float, yTopMax: Float, slantTop: Float = 0f) {
            val pts = listOf(0.30f, 0.48f, 0.66f, yTopMax).map { y ->
                val f = (y - 0.30f) / (yTopMax - 0.30f).coerceAtLeast(0.1f)
                val z = zBase + slantTop * f
                floatArrayOf(side * doorXAt(z, y), y, z)
            }
            val sGrid = listOf(
                pts.map { pt -> floatArrayOf(pt[0], pt[1], pt[2] + 0.0045f) },
                pts.map { pt -> floatArrayOf(pt[0], pt[1], pt[2] - 0.0045f) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sGrid else sGrid.map { it.reversed() }, outX = side, outY = 0f, outZ = 0f),
                RUBBER_DARK
            )
        }

        addVertSeam(p.frontDoorSeamZ, beltYAtZ(p.frontDoorSeamZ) - 0.03f, slantTop = -0.042f)
        addVertSeam(p.midDoorSeamZ, beltYAtZ(p.midDoorSeamZ) - 0.01f)
        if (p.isFourDoor) {
            addVertSeam(p.rearDoorSeamZ, beltYAtZ(p.rearDoorSeamZ) - 0.04f, slantTop = 0.03f)
        }

        // Lower horizontal door shut line
        val zEnd = if (p.isFourDoor) p.rearDoorSeamZ else p.midDoorSeamZ
        val lZs = floatArrayOf(zEnd, (zEnd + p.frontDoorSeamZ) * 0.5f, p.frontDoorSeamZ)
        val lGrid = listOf(
            lZs.map { z -> floatArrayOf(side * doorXAt(z, 0.30f), 0.296f, z) },
            lZs.map { z -> floatArrayOf(side * doorXAt(z, 0.31f), 0.306f, z) }
        )
        c.addTrim(
            MeshBuilder.createSmoothGrid(if (side > 0f) lGrid else lGrid.map { it.reversed() }, outX = side, outY = 0f, outZ = 0f),
            RUBBER_DARK
        )

        // Optional contoured side molding / rub strip strictly between the wheel arches
        p.rubStripY?.let { ry ->
            val zMin = p.rearAxleZ + archR + 0.03f
            val zMax = p.frontAxleZ - archR - 0.03f
            val steps = 8
            val stripZs = (0..steps).map { zMin + (zMax - zMin) * (it.toFloat() / steps) }
            val h2 = p.rubStripH * 0.5f
            val sGrid = listOf(
                stripZs.map { z -> floatArrayOf(side * (flankXAt(z, ry - h2) + 0.002f), ry - h2, z) },
                stripZs.map { z -> floatArrayOf(side * (flankXAt(z, ry - h2 * 0.4f) + p.rubStripDepth), ry - h2 * 0.5f, z) },
                stripZs.map { z -> floatArrayOf(side * (flankXAt(z, ry + h2 * 0.4f) + p.rubStripDepth), ry + h2 * 0.5f, z) },
                stripZs.map { z -> floatArrayOf(side * (flankXAt(z, ry + h2) + 0.002f), ry + h2, z) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sGrid else sGrid.map { it.reversed() }, outX = side, outY = 0f, outZ = 0f),
                p.rubStripCol
            )
        }

        // Front & optional rear door handles
        fun addHandle(hz: Float) {
            val hx = side * (doorXAt(hz, p.handleY) + 0.008f)
            c.addTrim(
                MeshBuilder.createCapsule(0.016f, 0.105f),
                handleCol,
                tx = hx, ty = p.handleY, tz = hz,
                rx = PI.toFloat() * 0.5f, sz = 0.58f
            )
            c.addTrim(
                MeshBuilder.createCylinder(0.008f, 0.008f, 0.012f, 8),
                RUBBER_DARK,
                tx = hx + side * 0.002f, ty = p.handleY - 0.028f, tz = hz - 0.036f,
                rz = PI.toFloat() * 0.5f
            )
        }
        addHandle(p.handleFrontZ)
        if (p.isFourDoor) addHandle(p.handleRearZ)

        // Flush round fuel door seam on right rear quarter
        if (p.hasFuelCap && side > 0f) {
            val fx = doorXAt(p.fuelCapZ, p.fuelCapY)
            c.addTrim(
                MeshBuilder.createCylinder(0.048f, 0.048f, 0.009f, 16),
                RUBBER_DARK,
                tx = side * fx, ty = p.fuelCapY, tz = p.fuelCapZ,
                rz = PI.toFloat() * 0.5f
            )
            c.addBody(
                MeshBuilder.createCylinder(0.042f, 0.042f, 0.012f, 16),
                bodyCol,
                tx = side * (fx + 0.001f), ty = p.fuelCapY, tz = p.fuelCapZ,
                rz = PI.toFloat() * 0.5f
            )
        }
    }

    private fun addSculptedSideMirror(c: CarMeshCollector, side: Float, mirrorCol: Int) {
        val baseW = p.wFrontBot
        c.addTrim(
            MeshBuilder.createTaperedBox(0.050f, 0.088f, 0.118f, 0.50f, 0.80f),
            RUBBER_DARK,
            tx = side * (baseW - 0.010f), ty = p.mirrorY - 0.012f, tz = p.mirrorZ + 0.018f,
            ry = side * 0.22f
        )
        c.addTrim(
            MeshBuilder.createBox(0.088f, 0.028f, 0.042f),
            DARK_TRIM,
            tx = side * (baseW + 0.048f), ty = p.mirrorY - 0.012f, tz = p.mirrorZ + 0.008f,
            rz = side * 0.12f
        )
        c.addBody(
            MeshBuilder.createSphere(0.068f, 14, 10),
            mirrorCol,
            tx = side * (p.archCornerWFront + 0.122f), ty = p.mirrorY + 0.006f, tz = p.mirrorZ - 0.006f,
            sx = 1.24f, sy = 0.68f, sz = 0.84f,
            ry = side * 0.18f
        )
        c.addTrim(
            MeshBuilder.createSphere(0.062f, 12, 8),
            DARK_TRIM,
            tx = side * (p.archCornerWFront + 0.122f), ty = p.mirrorY + 0.006f, tz = p.mirrorZ - 0.046f,
            sx = 1.16f, sy = 0.60f, sz = 0.24f,
            ry = side * 0.18f
        )
        c.addOpaqueGlass(
            MeshBuilder.createSphere(0.052f, 10, 8),
            MIRROR_GLASS,
            tx = side * (p.archCornerWFront + 0.122f), ty = p.mirrorY + 0.006f, tz = p.mirrorZ - 0.056f,
            sx = 1.10f, sy = 0.54f, sz = 0.16f,
            ry = side * 0.18f
        )
    }

    /** Continuous rounded hood curving down into the bumper upper seam with inner tucked skirts. */
    fun addHoodAndCowl(c: CarMeshCollector, bodyCol: Int, apronDropToY: Float? = null) {
        val xsNorm = floatArrayOf(-1f, -0.82f, -0.60f, -0.34f, 0f, 0.34f, 0.60f, 0.82f, 1f)
        val rows = 10
        val grid = ArrayList<List<FloatArray>>(rows + 3)
        for (ri in 0..rows) {
            val t = ri.toFloat() / rows
            grid.add(xsNorm.map { xn -> hoodSurfacePoint(xn, t) })
        }
        val topEdgeX = p.archCornerWFront + flankBulgeAt(p.yBumperTopFront, p.yRocker, beltYAtZ(zFrontArchEdge))
        val noseDropY = apronDropToY ?: p.yBumperTopFront
        grid.add(
            xsNorm.map { xn ->
                val x = xn * topEdgeX
                val bow = 1f - xn * xn
                floatArrayOf(x, p.yBumperTopFront + bow * 0.006f, frontBumperZ(xn, 0.008f))
            }
        )
        if (noseDropY < p.yBumperTopFront - 0.01f) {
            grid.add(
                xsNorm.map { xn ->
                    val x = xn * (topEdgeX - 0.004f)
                    floatArrayOf(x, noseDropY, frontBumperZ(xn, 0.014f))
                }
            )
        }
        val parts = ArrayList<MeshData>(3)
        parts.add(MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.86f, outZ = 0.50f, creaseRow = -1))
        for (side in floatArrayOf(-1f, 1f)) {
            val topEdge = (0..rows).map { ri -> if (side > 0f) grid[ri].last() else grid[ri].first() }
            val botEdge = topEdge.map { pt -> floatArrayOf(pt[0] - side * 0.024f, pt[1] - 0.064f, pt[2]) }
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) listOf(botEdge, topEdge) else listOf(topEdge, botEdge),
                    outX = side, outY = 0.25f, outZ = 0f
                )
            )
        }
        c.addBody(MeshBuilder.merge(parts), bodyCol)

        // Contoured dark cowl tray at windshield base
        val cowlHw = p.wFrontBot - 0.02f
        val cowlXs = floatArrayOf(-cowlHw, -cowlHw * 0.6f, -cowlHw * 0.2f, cowlHw * 0.2f, cowlHw * 0.6f, cowlHw)
        val cowlGrid = listOf(
            cowlXs.map { x ->
                val bow = 1f - (x / cowlHw).pow(2)
                floatArrayOf(x, p.yBeltFront + 0.010f + bow * 0.022f, p.zCowl + 0.028f + bow * 0.028f)
            },
            cowlXs.map { x ->
                val bow = 1f - (x / cowlHw).pow(2)
                floatArrayOf(x, p.yBeltFront + 0.024f + bow * 0.022f, p.zCowl - 0.064f + bow * 0.028f)
            }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(cowlGrid, outX = 0f, outY = 0.90f, outZ = 0.35f), RUBBER_DARK)

        // Subtle hood shut lines sampled directly along hoodSurfacePoint
        for (side in floatArrayOf(-1f, 1f)) {
            val seamPts = (0..7).map { i ->
                val t = 0.04f + 0.80f * (i / 7f)
                val xn = side * (0.86f - 0.24f * (i / 7f))
                val pt = hoodSurfacePoint(xn, t)
                floatArrayOf(pt[0], pt[1] + 0.004f, pt[2] + 0.002f)
            }
            val sGrid = listOf(
                seamPts.map { pt -> floatArrayOf(pt[0] - side * 0.004f, pt[1], pt[2]) },
                seamPts.map { pt -> floatArrayOf(pt[0] + side * 0.004f, pt[1], pt[2]) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sGrid else sGrid.map { it.reversed() }, outX = 0f, outY = 0.88f, outZ = 0.45f),
                RUBBER_DARK
            )
        }

        // Dual wipers resting at lower windshield edge
        c.addTrim(MeshBuilder.createBox(0.40f, 0.014f, 0.016f), RUBBER_DARK, tx = -0.22f, ty = p.yBeltFront + 0.036f, tz = p.zCowl - 0.01f, rz = 0.05f, ry = 0.08f)
        c.addTrim(MeshBuilder.createBox(0.38f, 0.014f, 0.016f), RUBBER_DARK, tx = 0.20f, ty = p.yBeltFront + 0.036f, tz = p.zCowl - 0.01f, rz = 0.04f, ry = -0.06f)
    }

    /** Wraparound front bumper strictly clamped to zFrontArchEdge at |xn|=1 (zero wing ears). */
    fun buildFrontBumperMesh(prof: List<Pair<Float, Float>>, creaseRow: Int = 4): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.84f, -0.66f, -0.44f, -0.20f, 0f, 0.20f, 0.44f, 0.66f, 0.84f, 1f)
        val grid = prof.map { (y, dz) ->
            val edgeX = p.archCornerWFront + flankBulgeAt(y, p.yRocker, beltYAtZ(zFrontArchEdge))
            xsNorm.map { xn -> floatArrayOf(xn * edgeX, y, frontBumperZ(xn, dz)) }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.06f, outZ = 1f, creaseRow = creaseRow)
    }

    /** Wraparound rear bumper strictly clamped to zRearArchEdge at |xn|=1 (zero wing ears). */
    fun buildRearBumperMesh(
        prof: List<Pair<Float, Float>>,
        creaseRow: Int = 3,
        plateRecess: Boolean = false
    ): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.84f, -0.66f, -0.44f, -0.20f, 0f, 0.20f, 0.44f, 0.66f, 0.84f, 1f)
        val grid = prof.map { (y, dzBack) ->
            val edgeX = p.archCornerWRear + flankBulgeAt(y, p.yRocker, beltYAtZ(zRearArchEdge))
            xsNorm.map { xn ->
                val ax = abs(xn)
                val push = if (plateRecess && ax < 0.34f && y in (p.yRocker + 0.06f)..(p.yRocker + 0.22f)) 0.022f else 0f
                floatArrayOf(xn * edgeX, y, rearBumperZ(xn, dzBack) + push)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.08f, outZ = -1f, creaseRow = creaseRow)
    }

    /** Exact interpolated dzBack along a rear hatch profile at height y (single source of truth). */
    fun sampleProfileDz(prof: List<Pair<Float, Float>>, y: Float): Float {
        if (prof.isEmpty()) return 0f
        if (y <= prof.first().first) return prof.first().second
        if (y >= prof.last().first) return prof.last().second
        for (i in 0 until prof.size - 1) {
            val (y0, z0) = prof[i]
            val (y1, z1) = prof[i + 1]
            if (y in y0..y1) {
                val t = ((y - y0) / (y1 - y0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
                return z0 + (z1 - z0) * t
            }
        }
        return prof.last().second
    }

    /** Exact rear hatch surface point matching side flanks at bottom and rear glass at top. */
    fun rearHatchPoint(
        prof: List<Pair<Float, Float>>,
        xn: Float,
        y: Float,
        topNarrow: Float,
        pocketBounds: FloatArray? = null // [absXnMax, yBot, yTop, depthPush]
    ): FloatArray {
        val yMin = prof.first().first
        val ySpan = (prof.last().first - yMin).coerceAtLeast(0.10f)
        val f = ((y - yMin) / ySpan).coerceIn(0f, 1f)
        val hw = p.archCornerWRear - f * topNarrow
        val dzBack = sampleProfileDz(prof, y)
        var push = 0f
        if (pocketBounds != null) {
            val maxXn = pocketBounds[0]
            val yB = pocketBounds[1]
            val yT = pocketBounds[2]
            val depth = pocketBounds[3]
            val ax = abs(xn)
            if (ax < maxXn && y in yB..yT) {
                val ex = (1f - ax / maxXn).coerceIn(0f, 1f)
                val ey = min((y - yB) / 0.03f, (yT - y) / 0.03f).coerceIn(0f, 1f)
                push = depth * min(1f, ex * 4.5f) * ey
            }
        }
        return floatArrayOf(xn * hw, y, rearBumperZ(xn, dzBack) + push)
    }

    /** Curved rear hatch panel with seamless side return cheeks and optional sculpted plate pocket. */
    fun buildRearHatchMesh(
        prof: List<Pair<Float, Float>>,
        topNarrow: Float = 0.085f,
        creaseRow: Int = 2,
        pocketBounds: FloatArray? = null
    ): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.82f, -0.60f, -0.38f, -0.18f, 0f, 0.18f, 0.38f, 0.60f, 0.82f, 1f)
        // Subdivide vertical rows tightly around profile knots + plate pocket edges for crisp shading
        val ys = ArrayList<Float>()
        prof.forEach { ys.add(it.first) }
        for (i in 0 until prof.size - 1) {
            ys.add((prof[i].first + prof[i + 1].first) * 0.5f)
        }
        if (pocketBounds != null) {
            ys.add(pocketBounds[1]); ys.add(pocketBounds[1] + 0.028f)
            ys.add(pocketBounds[2] - 0.028f); ys.add(pocketBounds[2])
        }
        val sortedYs = ys.distinct().sorted()
        val grid = sortedYs.map { y ->
            xsNorm.map { xn -> rearHatchPoint(prof, xn, y, topNarrow, pocketBounds) }
        }
        val creaseIdx = (creaseRow * 2).coerceIn(-1, grid.size - 2)
        val main = MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.16f, outZ = -1f, creaseRow = creaseIdx)

        // Side & top return cheeks sealing the hatch flush into the rear quarters and glass gasket
        val parts = ArrayList<MeshData>(4)
        parts.add(main)
        for (side in floatArrayOf(-1f, 1f)) {
            val edge = grid.map { row -> if (side > 0f) row.last() else row.first() }
            val inner = edge.map { pt -> floatArrayOf(pt[0] - side * 0.045f, pt[1], pt[2] + 0.075f) }
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) listOf(edge, inner) else listOf(inner, edge),
                    outX = side, outY = 0.12f, outZ = -0.35f
                )
            )
        }
        // Top shelf sealing hatch upper edge straight back under the rear window rubber seal
        val topRow = grid.last()
        val topBack = topRow.map { pt -> floatArrayOf(pt[0] * 0.985f, pt[1] + 0.008f, pt[2] + 0.090f) }
        parts.add(MeshBuilder.createSmoothGrid(listOf(topRow, topBack), outX = 0f, outY = 0.92f, outZ = -0.30f))
        return MeshBuilder.merge(parts)
    }

    /** Crisp tailgate shut lines & optional horizontal crease sampled directly along the hatch profile. */
    fun addRearHatchShutLines(
        c: CarMeshCollector,
        prof: List<Pair<Float, Float>>,
        topNarrow: Float = 0.085f,
        sideXn: Float = 0.62f,
        yBottom: Float = prof.first().first + 0.01f,
        yTop: Float = prof.last().first - 0.02f,
        extraHorizYs: FloatArray = floatArrayOf()
    ) {
        // Bottom horizontal tailgate shut line
        val xs = floatArrayOf(-sideXn, -sideXn * 0.5f, 0f, sideXn * 0.5f, sideXn)
        val botLine = listOf(
            xs.map { xn ->
                val pt = rearHatchPoint(prof, xn, yBottom, topNarrow)
                floatArrayOf(pt[0], pt[1] - 0.004f, pt[2] - 0.005f)
            },
            xs.map { xn ->
                val pt = rearHatchPoint(prof, xn, yBottom, topNarrow)
                floatArrayOf(pt[0], pt[1] + 0.005f, pt[2] - 0.005f)
            }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(botLine, outX = 0f, outY = 0.1f, outZ = -1f), RUBBER_DARK)

        for (hy in extraHorizYs) {
            val hLine = listOf(
                xs.map { xn ->
                    val pt = rearHatchPoint(prof, xn * 0.92f, hy, topNarrow)
                    floatArrayOf(pt[0], pt[1] - 0.004f, pt[2] - 0.006f)
                },
                xs.map { xn ->
                    val pt = rearHatchPoint(prof, xn * 0.92f, hy, topNarrow)
                    floatArrayOf(pt[0], pt[1] + 0.004f, pt[2] - 0.006f)
                }
            )
            c.addTrim(MeshBuilder.createSmoothGrid(hLine, outX = 0f, outY = 0.1f, outZ = -1f), RUBBER_DARK)
        }

        // Left & right angled tailgate shut lines rising up toward rear glass corners
        val steps = 6
        for (side in floatArrayOf(-1f, 1f)) {
            val pts = (0..steps).map { i ->
                val t = i.toFloat() / steps
                val y = yBottom + (yTop - yBottom) * t
                val xn = side * (sideXn * (0.94f + 0.06f * t))
                val pt = rearHatchPoint(prof, xn, y, topNarrow)
                floatArrayOf(pt[0], pt[1], pt[2] - 0.005f)
            }
            val sGrid = listOf(
                pts.map { pt -> floatArrayOf(pt[0] - side * 0.005f, pt[1], pt[2]) },
                pts.map { pt -> floatArrayOf(pt[0] + side * 0.005f, pt[1], pt[2]) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sGrid else sGrid.map { it.reversed() }, outX = 0f, outY = 0.12f, outZ = -1f),
                RUBBER_DARK
            )
        }
    }

    /** Tucked dark lower valance/diffuser strip along the bottom edge of the rear bumper. */
    fun addRearLowerValance(c: CarMeshCollector, yBot: Float = p.yRocker, yTop: Float = p.yRocker + 0.042f, dzBot: Float = -0.042f, dzTop: Float = 0.018f) {
        val hw = p.archCornerWRear * 0.94f
        c.addTrim(buildRearCurveStrip(-hw, hw, yBot, yTop, dzBot, dzTop, steps = 12, outY = -0.25f), RUBBER_DARK)
    }

    /** Rear wiper + center pivot hub + high-mounted 3rd brake light tucked against the rear glass. */
    fun addRearWiperAndThirdBrake(
        c: CarMeshCollector,
        hasWiper: Boolean = true,
        wiperAngle: Float = -0.05f,
        wiperLen: Float = 0.30f,
        wiperX: Float = -0.06f,
        hasThirdBrake: Boolean = true,
        thirdBrakeW: Float = 0.28f
    ) {
        if (hasThirdBrake) {
            c.addTrim(
                MeshBuilder.createBox(thirdBrakeW + 0.03f, 0.028f, 0.026f),
                DARK_TRIM,
                ty = p.yRearTop - 0.004f, tz = p.zRearTop - p.rgCrownZ - 0.016f
            )
            c.addTail(
                MeshBuilder.createBox(thirdBrakeW, 0.018f, 0.028f),
                TAIL_RED,
                ty = p.yRearTop - 0.004f, tz = p.zRearTop - p.rgCrownZ - 0.020f
            )
        }
        if (hasWiper) {
            val wy = p.yRearBot + 0.036f
            val wz = p.zRearBot - p.rgCrownZ - 0.008f
            c.addTrim(
                MeshBuilder.createCylinder(0.018f, 0.018f, 0.022f, 10),
                DARK_TRIM,
                tx = wiperX + wiperLen * 0.42f, ty = wy, tz = wz, rx = PI.toFloat() * 0.5f
            )
            c.addTrim(
                MeshBuilder.createBox(wiperLen, 0.014f, 0.016f),
                RUBBER_DARK,
                tx = wiperX, ty = wy + 0.004f, tz = wz - 0.008f, rz = wiperAngle
            )
        }
    }

    /** Helper to place any curved strip (grille, rub strip, slot) flush along frontBumperZ. */
    fun buildFrontCurveStrip(
        xMin: Float, xMax: Float,
        yBot: Float, yTop: Float,
        dzBot: Float, dzTop: Float,
        steps: Int = 8,
        outY: Float = 0.08f
    ): MeshData {
        val wRef = p.archCornerWFront
        val rowBot = ArrayList<FloatArray>(steps + 1)
        val rowTop = ArrayList<FloatArray>(steps + 1)
        for (i in 0..steps) {
            val x = xMin + (xMax - xMin) * (i.toFloat() / steps)
            val xn = (x / wRef).coerceIn(-1f, 1f)
            rowBot.add(floatArrayOf(x, yBot, frontBumperZ(xn, dzBot)))
            rowTop.add(floatArrayOf(x, yTop, frontBumperZ(xn, dzTop)))
        }
        return MeshBuilder.createSmoothGrid(listOf(rowBot, rowTop), outX = 0f, outY = outY, outZ = 1f)
    }

    /** Helper to place any curved strip (rub strip, hatch seam, ribbed panel) flush along rearBumperZ. */
    fun buildRearCurveStrip(
        xMin: Float, xMax: Float,
        yBot: Float, yTop: Float,
        dzBot: Float, dzTop: Float,
        steps: Int = 8,
        outY: Float = 0.08f
    ): MeshData {
        val wRef = p.archCornerWRear
        val rowBot = ArrayList<FloatArray>(steps + 1)
        val rowTop = ArrayList<FloatArray>(steps + 1)
        for (i in 0..steps) {
            val x = xMin + (xMax - xMin) * (i.toFloat() / steps)
            val xn = (x / wRef).coerceIn(-1f, 1f)
            rowBot.add(floatArrayOf(x, yBot, rearBumperZ(xn, dzBot)))
            rowTop.add(floatArrayOf(x, yTop, rearBumperZ(xn, dzTop)))
        }
        return MeshBuilder.createSmoothGrid(listOf(rowBot, rowTop), outX = 0f, outY = outY, outZ = -1f)
    }

    /** Builds a flush curved patch directly onto hoodSurfacePoint(xn, t) for sleek wraparound headlamps. */
    fun addHoodLampPatch(
        side: Float,
        u0: Float, u1: Float, v0: Float, v1: Float,
        uSteps: Int = 8, vSteps: Int = 4,
        scale: Float = 1f,
        liftY: Float = 0.004f,
        liftZ: Float = 0.006f,
        shapeFn: (cu: Float, cv: Float) -> Pair<Float, Float>
    ): MeshData {
        val g = ArrayList<List<FloatArray>>(vSteps + 1)
        for (vi in 0..vSteps) {
            val v = v0 + (v1 - v0) * (vi.toFloat() / vSteps)
            val row = ArrayList<FloatArray>(uSteps + 1)
            for (ui in 0..uSteps) {
                val u = u0 + (u1 - u0) * (ui.toFloat() / uSteps)
                val cu = ((u - 0.5f) * scale + 0.5f).coerceIn(0f, 1f)
                val cv = ((v - 0.5f) * scale + 0.5f).coerceIn(0f, 1f)
                val (xnAbs, t) = shapeFn(cu, cv)
                val base = hoodSurfacePoint(side * xnAbs, t)
                val dome = sin(cu * PI.toFloat()) * sin(cv * PI.toFloat()) * 0.010f
                row.add(floatArrayOf(base[0], base[1] + liftY + dome * 0.6f, base[2] + liftZ + dome * 0.85f))
            }
            g.add(if (side > 0f) row else row.reversed())
        }
        return MeshBuilder.createSmoothGrid(g, outX = side * 0.30f, outY = 0.62f, outZ = 0.72f)
    }

    /** Builds a flush upright headlamp patch hugging frontBumperZ (for upright/80s/modern fascias). */
    fun buildFrontFasciaLampPatch(
        side: Float,
        xInner: Float, xOuter: Float,
        yBot: Float, yTop: Float,
        dzBot: Float, dzTop: Float,
        u0: Float = 0f, u1: Float = 1f,
        v0: Float = 0f, v1: Float = 1f,
        outOff: Float = 0.004f,
        topSlopeInner: Float = 0f,
        topSlopeOuter: Float = 0f,
        botSlopeInner: Float = 0f,
        botSlopeOuter: Float = 0f,
        uSteps: Int = 8, vSteps: Int = 4
    ): MeshData {
        val wRef = p.archCornerWFront
        val g = ArrayList<List<FloatArray>>(vSteps + 1)
        for (vi in 0..vSteps) {
            val v = v0 + (v1 - v0) * (vi.toFloat() / vSteps)
            val row = ArrayList<FloatArray>(uSteps + 1)
            for (ui in 0..uSteps) {
                val u = u0 + (u1 - u0) * (ui.toFloat() / uSteps)
                val ax = xInner + (xOuter - xInner) * u
                val yb = yBot + botSlopeInner * (1f - u) + botSlopeOuter * u
                val yt = yTop + topSlopeInner * (1f - u) + topSlopeOuter * u
                val y = yb + (yt - yb) * v
                val dz = dzBot + (dzTop - dzBot) * v
                val dome = sin(u * PI.toFloat()) * sin(v * PI.toFloat()) * 0.008f
                val xn = (ax / wRef).coerceIn(-1f, 1f)
                row.add(floatArrayOf(side * ax, y, frontBumperZ(xn, dz) + dome + outOff))
            }
            g.add(if (side > 0f) row else row.reversed())
        }
        return MeshBuilder.createSmoothGrid(g, outX = side * 0.28f, outY = 0.14f, outZ = 0.94f)
    }

    /**
     * Surface-locked rear corner taillight patch sampling the EXACT curved hatch profile
     * `sampleProfileDz(hatchProf, y)` at every vertex so lenses never sink inside or float off!
     */
    fun buildRearLampOnHatch(
        side: Float,
        hatchProf: List<Pair<Float, Float>>,
        topNarrow: Float,
        xInner: Float, xOuter: Float,
        yBot: Float, yTop: Float,
        u0: Float = 0f, u1: Float = 1f,
        v0: Float = 0f, v1: Float = 1f,
        outOff: Float = 0.006f,
        domePeak: Float = 0.012f,
        curveTuckOuter: Float = 0f,
        uSteps: Int = 8, vSteps: Int = 5,
        wrapOuterZ: Float = 0.0f
    ): MeshData {
        val yMin = hatchProf.first().first
        val ySpan = (hatchProf.last().first - yMin).coerceAtLeast(0.10f)
        val g = ArrayList<List<FloatArray>>(vSteps + 1)
        for (vi in 0..vSteps) {
            val v = v0 + (v1 - v0) * (vi.toFloat() / vSteps)
            val y = yBot + (yTop - yBot) * v
            val f = ((y - yMin) / ySpan).coerceIn(0f, 1f)
            val hwAtY = p.archCornerWRear - f * topNarrow
            val dzAtY = sampleProfileDz(hatchProf, y)
            val row = ArrayList<FloatArray>(uSteps + 1)
            for (ui in 0..uSteps) {
                val u = u0 + (u1 - u0) * (ui.toFloat() / uSteps)
                val ax = (xInner + (xOuter - xInner) * u - curveTuckOuter * v * u).coerceAtMost(hwAtY + 0.014f)
                val xn = (ax / hwAtY).coerceIn(0f, 1f)
                val dome = sin(u * PI.toFloat()) * sin(v * PI.toFloat()) * domePeak
                val wrapForward = wrapOuterZ * u * u
                val z = rearBumperZ(xn, dzAtY) - dome - outOff + wrapForward
                row.add(floatArrayOf(side * (ax + outOff * u * 0.45f), y, z))
            }
            g.add(if (side > 0f) row.reversed() else row)
        }
        return MeshBuilder.createSmoothGrid(g, outX = side * 0.42f, outY = 0.16f, outZ = -0.88f)
    }

    /**
     * Exact curved Z coordinate across the rear greenhouse glass & C-pillar corner.
     * Matches rearHatch top center at xn=0 and pulls smoothly forward to zRearArchEdge
     * at |xn|=1 so neither the rear glass nor the C-pillar ever juts past the curved hatch.
     */
    fun rearGreenhouseZ(t: Float, xn: Float): Float {
        val ax = abs(xn).coerceIn(0f, 1f)
        val zCenter = p.zRearBot + (p.zRearTop - p.zRearBot) * t + 0.014f - p.rgCrownZ
        val pullBot = (zRearArchEdge - zCenter).coerceAtLeast(p.rgCrownZ)
        val pullTop = p.rgCrownZ + 0.022f
        val pull = pullBot + (pullTop - pullBot) * t
        return zCenter + pull * ax.pow(2.2f)
    }

    /** Tall C-pillar taillight locked precisely to the curved rear glass/C-pillar outer edge. */
    fun buildRearPillarLampPatch(
        side: Float,
        v0: Float = 0f, v1: Float = 1f,
        u0: Float = 0f, u1: Float = 1f,
        widthBot: Float = 0.130f,
        widthTop: Float = 0.060f,
        yStart: Float = p.yRearBot - 0.02f,
        yEnd: Float = p.yRearTop - 0.02f,
        outOff: Float = 0.010f,
        vSteps: Int = 9, uSteps: Int = 5
    ): MeshData {
        val g = ArrayList<List<FloatArray>>(vSteps + 1)
        for (vi in 0..vSteps) {
            val v = v0 + (v1 - v0) * (vi.toFloat() / vSteps)
            val y = yStart + (yEnd - yStart) * v
            val ty = ((y - p.yRearBot) / max(0.05f, p.yRearTop - p.yRearBot)).coerceIn(0f, 1f)
            val wOuter = p.wRearBot + (p.wRearTop - p.wRearBot) * ty - 0.002f
            val lw = widthBot + (widthTop - widthBot) * v
            val row = ArrayList<FloatArray>(uSteps + 1)
            for (ui in 0..uSteps) {
                val u = u0 + (u1 - u0) * (ui.toFloat() / uSteps)
                val absX = wOuter - lw * (1f - u)
                val xn = (absX / max(0.2f, wOuter)).coerceIn(0f, 1f)
                val dome = sin(u * PI.toFloat()) * sin(v * PI.toFloat()) * 0.008f
                val wrap = 0.014f * u * u
                val z = rearGreenhouseZ(ty, xn) - outOff - dome + wrap
                row.add(floatArrayOf(side * (absX + outOff * u * 0.35f), y, z))
            }
            g.add(if (side > 0f) row.reversed() else row)
        }
        return MeshBuilder.createSmoothGrid(g, outX = side * 0.48f, outY = 0.22f, outZ = -0.84f)
    }

    /** Glossy opaque dark smoked ("enfume") glazing completely concealing the empty interior. */
    fun addSmokedGreenhouseGlass(c: CarMeshCollector) {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.40f, 0f, 0.40f, 0.72f, 1f)
        val inset = 0.028f

        val frontGrid = (0..4).map { ri ->
            val t = ri / 4f
            val zBase = p.zFrontBot + (p.zFrontTop - p.zFrontBot) * t - 0.010f
            val yBase = p.yFrontBot + (p.yFrontTop - p.yFrontBot) * t - 0.006f * (1f - t)
            val wBase = (p.wFrontBot + (p.wFrontTop - p.wFrontBot) * t) - inset
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * wBase, yBase + p.roofCrownY * 0.40f * bow * t, zBase + p.wsCrownZ * bow)
            }
        }
        c.addOpaqueGlass(MeshBuilder.createSmoothGrid(frontGrid, outX = 0f, outY = 0.62f, outZ = 0.78f), GLASS_SMOKE)

        // Rear smoked glass curving smoothly forward with rearGreenhouseZ to match hatch & C-pillar
        val rearGrid = (0..4).map { ri ->
            val t = ri / 4f
            val yBase = p.yRearBot + (p.yRearTop - p.yRearBot) * t - 0.006f * (1f - t)
            val wBase = (p.wRearBot + (p.wRearTop - p.wRearBot) * t) - inset - 0.022f
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * wBase, yBase + p.roofCrownY * 0.36f * bow * t, rearGreenhouseZ(t, xn))
            }
        }
        c.addOpaqueGlass(MeshBuilder.createSmoothGrid(rearGrid, outX = 0f, outY = 0.54f, outZ = -0.84f), GLASS_SMOKE)

        // Curved bottom & top rubber rear-glass gaskets hugging the exact glass edge
        val botGasketW = p.wRearBot - inset - 0.018f
        val botGasket = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * botGasketW, p.yRearBot - 0.008f, rearGreenhouseZ(0f, xn) - 0.004f) },
            xsNorm.map { xn -> floatArrayOf(xn * botGasketW, p.yRearBot + 0.014f, rearGreenhouseZ(0f, xn) - 0.003f) }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(botGasket, outX = 0f, outY = 0.25f, outZ = -1f), RUBBER_DARK)

        val topGasketW = p.wRearTop - inset - 0.018f
        val topGasket = listOf(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * topGasketW, p.yRearTop - 0.018f + p.roofCrownY * 0.36f * bow, rearGreenhouseZ(1f, xn) - 0.003f)
            },
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * topGasketW, p.yRearTop + 0.004f + p.roofCrownY * 0.36f * bow, rearGreenhouseZ(1f, xn) - 0.004f)
            }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(topGasket, outX = 0f, outY = 0.30f, outZ = -1f), RUBBER_DARK)

        val zSideRear = max(p.zRearBot + 0.14f, zRearArchEdge + 0.05f)
        val zSideTopRear = rearGreenhouseZ(1f, 1f) + 0.03f
        val sideZs = (0..8).map { i -> zSideRear + ((p.zFrontBot - 0.04f) - zSideRear) * (i / 8f) }
        for (side in floatArrayOf(-1f, 1f)) {
            val sGrid = (0..3).map { row ->
                val fy = row / 3f
                sideZs.map { z ->
                    val yBot = beltYAtZ(z)
                    val wBot = beltWAtZ(z) - inset
                    val (yTop, wTop) = when {
                        z > p.zFrontTop -> {
                            val u = clamp01((z - p.zFrontTop) / max(0.01f, p.zFrontBot - p.zFrontTop))
                            (p.yFrontTop + (p.yFrontBot - p.yFrontTop) * u) to
                                ((p.wFrontTop + (p.wFrontBot - p.wFrontTop) * u) - inset)
                        }
                        z < zSideTopRear -> {
                            val u = clamp01((zSideTopRear - z) / max(0.01f, zSideTopRear - zSideRear))
                            (p.yRearTop + (p.yRearBot - p.yRearTop) * u) to
                                ((p.wRearTop + (p.wRearBot - p.wRearTop) * u) - inset)
                        }
                        else -> roofEdgeYAtZ(z) to (roofWAtZ(z) - inset)
                    }
                    val y = yBot + (yTop - yBot) * fy - 0.008f * fy
                    val w = wBot + (wTop - wBot) * fy
                    floatArrayOf(side * w, y, z)
                }
            }
            c.addOpaqueGlass(MeshBuilder.createSmoothGrid(sGrid, outX = side, outY = 0.25f, outZ = 0f), GLASS_SMOKE)
        }
    }

    fun addRoofAndPillars(c: CarMeshCollector, roofCol: Int, cPillarSpanBot: Float = 0.17f, cPillarSpanTop: Float = 0.10f) {
        val xsNorm = floatArrayOf(-1f, -0.70f, -0.35f, 0f, 0.35f, 0.70f, 1f)
        val zRoofRearCenter = rearGreenhouseZ(1f, 0f) - 0.004f
        val zRoofRearSide = rearGreenhouseZ(1f, 1f) + 0.012f
        val roofZs = (0..5).map { i -> p.zRearTop + ((p.zFrontTop + 0.020f) - p.zRearTop) * (i / 5f) }
        val roofGrid = roofZs.mapIndexed { ri, z ->
            val w = roofWAtZ(z) + 0.004f
            val yEdge = roofEdgeYAtZ(z) + 0.010f
            xsNorm.map { xn ->
                val zAdj = if (ri == 0) {
                    val ax = abs(xn)
                    zRoofRearCenter + (zRoofRearSide - zRoofRearCenter) * ax.pow(2.2f)
                } else z
                floatArrayOf(xn * w, yEdge + (1f - xn * xn) * p.roofCrownY, zAdj)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(roofGrid, outX = 0f, outY = 1f, outZ = 0f), roofCol)

        val frontRim = listOf(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (p.wFrontTop + 0.006f), p.yFrontTop + 0.010f + bow * p.roofCrownY, p.zFrontTop + 0.020f + p.wsCrownZ * 0.72f * bow)
            },
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (p.wFrontTop + 0.002f), p.yFrontTop - 0.024f + bow * p.roofCrownY, p.zFrontTop + 0.010f + p.wsCrownZ * 0.72f * bow)
            }
        )
        c.addBody(MeshBuilder.createSmoothGrid(frontRim, outX = 0f, outY = 0.25f, outZ = 1f), roofCol)

        // Rear roof brow curving smoothly right into the tops of both C-pillars (zero protruding ears)
        val rearRimTop = xsNorm.map { xn ->
            val bow = 1f - xn * xn
            floatArrayOf(xn * (p.wRearTop - 0.002f), p.yRearTop + 0.010f + bow * p.roofCrownY, rearGreenhouseZ(1f, xn) - 0.006f)
        }
        val rearRimBot = xsNorm.map { xn ->
            val bow = 1f - xn * xn
            floatArrayOf(xn * (p.wRearTop - 0.006f), p.yRearTop - 0.020f + bow * p.roofCrownY, rearGreenhouseZ(1f, xn) - 0.002f)
        }
        c.addBody(MeshBuilder.createSmoothGrid(listOf(rearRimTop, rearRimBot), outX = 0f, outY = 0.25f, outZ = -1f), roofCol)

        for (side in floatArrayOf(-1f, 1f)) {
            fun addPillarQuad(
                zB1: Float, yB1: Float, wB1: Float,
                zB2: Float, yB2: Float, wB2: Float,
                zT1: Float, yT1: Float, wT1: Float,
                zT2: Float, yT2: Float, wT2: Float,
                outX: Float, outZ: Float, depthOut: Float
            ) {
                val g = listOf(
                    listOf(floatArrayOf(side * (wB1 + depthOut), yB1, zB1), floatArrayOf(side * (wB2 + depthOut), yB2, zB2)),
                    listOf(floatArrayOf(side * (wT1 + depthOut), yT1, zT1), floatArrayOf(side * (wT2 + depthOut), yT2, zT2))
                )
                c.addBody(
                    MeshBuilder.createSmoothGrid(if (side > 0f) g else g.map { it.reversed() }, outX = outX, outY = 0.22f, outZ = outZ),
                    roofCol
                )
            }

            // A-pillar outer cheek + front windshield frame face
            val aBot = p.zFrontBot + 0.012f
            val aTop = p.zFrontTop + 0.020f
            addPillarQuad(
                aBot - 0.062f, p.yFrontBot - 0.010f, p.wFrontBot - 0.010f,
                aBot + 0.020f, p.yFrontBot - 0.010f, p.wFrontBot - 0.018f,
                aTop - 0.056f, p.yFrontTop + 0.008f, p.wFrontTop + 0.002f,
                aTop + 0.016f, p.yFrontTop + 0.008f, p.wFrontTop - 0.006f,
                side, 0.25f, 0.012f
            )
            addPillarQuad(
                aBot + 0.020f, p.yFrontBot - 0.010f, p.wFrontBot - 0.010f,
                aBot + 0.020f, p.yFrontBot - 0.010f, p.wFrontBot - 0.080f,
                aTop + 0.016f, p.yFrontTop + 0.008f, p.wFrontTop + 0.002f,
                aTop + 0.016f, p.yFrontTop + 0.008f, p.wFrontTop - 0.066f,
                side * 0.22f, 0.94f, 0.006f
            )

            // Dark B-pillar
            val bz = p.bPillarZ
            val bGrid = listOf(
                listOf(
                    floatArrayOf(side * (beltWAtZ(bz - 0.036f) - 0.004f), beltYAtZ(bz - 0.036f) - 0.004f, bz - 0.036f),
                    floatArrayOf(side * (beltWAtZ(bz + 0.034f) - 0.004f), beltYAtZ(bz + 0.034f) - 0.004f, bz + 0.034f)
                ),
                listOf(
                    floatArrayOf(side * (roofWAtZ(bz - 0.030f) + 0.002f), roofEdgeYAtZ(bz - 0.030f) + 0.006f, bz - 0.030f),
                    floatArrayOf(side * (roofWAtZ(bz + 0.028f) + 0.002f), roofEdgeYAtZ(bz + 0.028f) + 0.006f, bz + 0.028f)
                )
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) bGrid else bGrid.map { it.reversed() }, outX = side, outY = 0.2f, outZ = 0f),
                DARK_TRIM
            )

            // Single continuous, slim, rounded wrap-around C-pillar hugging the rear glass edge & hatch corner
            val cRows = (0..5).map { ri ->
                val t = ri / 5f
                val y = (p.yRearBot - 0.008f) + (p.yRearTop + 0.010f - (p.yRearBot - 0.008f)) * t
                val wGlass = (p.wRearBot + (p.wRearTop - p.wRearBot) * t) - 0.050f
                val zGlass = rearGreenhouseZ(t, 1f)
                val wOuter = (p.wRearBot + (p.wRearTop - p.wRearBot) * t) - 0.004f
                val zOuter = zGlass + 0.018f * (1f - 0.25f * t)
                val span = cPillarSpanBot + (cPillarSpanTop - cPillarSpanBot) * t
                val zFront = zOuter + span
                val wFrontBase = beltWAtZ(zFront) + (roofWAtZ(zFront) - beltWAtZ(zFront)) * t
                val wFront = (wFrontBase - 0.004f).coerceAtLeast(wOuter - 0.006f)

                val p0 = floatArrayOf(side * (wGlass - 0.002f), y, zGlass - 0.003f)
                val p1 = floatArrayOf(side * (wGlass + (wOuter - wGlass) * 0.54f), y, zGlass + 0.001f)
                val p2 = floatArrayOf(side * wOuter, y, zOuter)
                val p3 = floatArrayOf(side * wFront, y, zFront)
                if (side > 0f) listOf(p3, p2, p1, p0) else listOf(p0, p1, p2, p3)
            }
            c.addBody(
                MeshBuilder.createSmoothGrid(cRows, outX = side * 0.58f, outY = 0.22f, outZ = -0.78f),
                roofCol
            )

            // Crisp rubber window sill trim & roof rain channel clamped flush inside C-pillar
            val sillStart = zRearArchEdge + 0.08f
            val sillZs = (0..4).map { i -> sillStart + ((p.zFrontBot - 0.04f) - sillStart) * (i / 4f) }
            val sillGrid = listOf(
                sillZs.map { z -> floatArrayOf(side * (beltWAtZ(z) + 0.001f), beltYAtZ(z) - 0.015f, z) },
                sillZs.map { z -> floatArrayOf(side * (beltWAtZ(z) - 0.010f), beltYAtZ(z) + 0.012f, z) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sillGrid else sillGrid.map { it.reversed() }, outX = side, outY = 0.3f, outZ = 0f),
                RUBBER_DARK
            )

            val railStart = zRoofRearSide + 0.02f
            val railZs = (0..4).map { i -> railStart + ((p.zFrontTop - 0.02f) - railStart) * (i / 4f) }
            val railGrid = listOf(
                railZs.map { z -> floatArrayOf(side * (roofWAtZ(z) + 0.002f), roofEdgeYAtZ(z) + 0.004f, z) },
                railZs.map { z -> floatArrayOf(side * (roofWAtZ(z) + 0.008f), roofEdgeYAtZ(z) + 0.014f, z) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) railGrid else railGrid.map { it.reversed() }, outX = side, outY = 0.6f, outZ = 0f),
                RUBBER_DARK
            )
        }
    }

    /** Convenience license plate + recess + single tucked left exhaust tip. */
    fun addRearPlateAndExhaust(
        c: CarMeshCollector,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        plateY: Float,
        plateZ: Float,
        plateW: Float = 0.34f,
        plateH: Float = 0.098f,
        exhaustX: Float = -0.46f,
        exhaustY: Float = 0.215f,
        exhaustRadius: Float = 0.028f
    ) {
        c.addTrim(MeshBuilder.createBox(plateW + 0.03f, plateH + 0.014f, 0.018f), RUBBER_DARK, ty = plateY, tz = plateZ)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(plateW, plateH),
                ty = plateY, tz = plateZ - 0.012f, ry = PI.toFloat()
            )
        )
        c.addChrome(
            MeshBuilder.createCylinder(exhaustRadius, exhaustRadius, 0.16f, 10),
            DARK_TRIM,
            tx = exhaustX, ty = exhaustY, tz = p.zRear - 0.012f,
            rx = PI.toFloat() * 0.5f
        )
        c.addTrim(
            MeshBuilder.createCylinder(exhaustRadius * 0.70f, exhaustRadius * 0.70f, 0.17f, 8),
            GRILLE_DARK,
            tx = exhaustX, ty = exhaustY, tz = p.zRear - 0.018f,
            rx = PI.toFloat() * 0.5f
        )
    }
}
