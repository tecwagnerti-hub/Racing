package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only rebuild of the 2005 Chevrolet Prisma 1.4 Flex 4-door compact sedan
 * modeled from the generated silver-blue 4-view reference sheet (`img_ref_prisma`).
 * Built on UnifiedHatchHull for its rounded Celta-derived nose, flanks, arched roof,
 * and smoked opaque glass, paired with a sculpted compact notchback rear trunk deck
 * and wraparound red/amber/clear Prisma taillights.
 */
object PrismaGeometry {

    private val params = HatchHullParams(
        frontAxleZ = 1.24f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.325f,
        wheelWidth = 0.220f,
        wheelTrackX = 0.765f,
        archClearance = 0.042f,

        zFront = 1.94f,
        zRear = -2.06f,
        zCowl = 0.76f,
        zMidBelt = -0.32f,

        yRocker = 0.220f,
        yNoseTop = 0.640f,
        yBeltFront = 0.870f,
        yBeltMid = 0.895f,
        yBeltRear = 0.940f,
        yBumperTopFront = 0.530f,
        yBumperTopRear = 0.520f,

        archCornerWFront = 0.822f,
        archCornerWRear = 0.826f,
        noseEdgeW = 0.688f,
        tailEdgeW = 0.716f,
        bellyMid = 0.026f,
        rearHip = 0.014f,

        flankBulgePeak = 0.032f,
        flankSillTuck = 0.020f,
        flankBeltTuck = 0.032f,

        bumperPower = 2.48f,
        noseSlopeExp = 2.15f,
        hoodCrown = 0.032f,
        hoodCenterFullness = 0.012f,
        hoodCenterEase = 0.52f,

        // Rounded 4-door notchback sedan greenhouse
        zFrontBot = 0.76f, yFrontBot = 0.870f, wFrontBot = 0.790f,
        zFrontTop = 0.16f, yFrontTop = 1.365f, wFrontTop = 0.648f,
        zMidRoof = -0.46f, yMidRoof = 1.395f, wMidRoof = 0.656f,
        zRearTop = -1.04f, yRearTop = 1.335f, wRearTop = 0.622f,
        zRearBot = -1.52f, yRearBot = 0.945f, wRearBot = 0.738f,
        roofCrownY = 0.034f, wsCrownZ = 0.044f, rgCrownZ = 0.036f,

        isFourDoor = true,
        frontDoorSeamZ = 0.62f,
        midDoorSeamZ = -0.26f,
        rearDoorSeamZ = -1.02f,
        bPillarZ = -0.26f,
        handleY = 0.745f,
        handleFrontZ = -0.10f,
        handleRearZ = -0.84f,
        mirrorZ = 0.58f,
        mirrorY = 0.905f,
        archFlare = 0.018f,
        archLipWidth = 0.036f,
        archUseDarkTrim = false,
        rubStripY = null,
        bodyHandles = false,
        bodyMirrors = false,
        fuelCapZ = -1.36f,
        fuelCapY = 0.790f
    )

    private val hull = UnifiedHatchHull(params)

    fun assemble(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        glassParts: MutableList<MeshData>,
        clearLensParts: MutableList<MeshData>
    ): CarBlueprint {
        val p = spec.primaryHex
        val c = hull.createCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            glassParts, clearLensParts, p
        )

        hull.addSealedUnderbodyAndWheelWells(c)
        hull.addFlanksAndArches(c, p)
        hull.addHoodAndCowl(c, p, apronDropToY = 0.500f)

        // Smooth rounded body-colored front bumper matching `img_ref_prisma`
        c.addBody(
            hull.buildFrontBumperMesh(
                listOf(
                    0.220f to -0.040f,
                    0.268f to 0.030f,
                    0.345f to 0.064f,
                    0.420f to 0.068f,
                    0.474f to 0.056f,
                    0.508f to 0.032f,
                    0.530f to 0.008f
                ),
                creaseRow = 4
            ), p
        )
        addFrontDetails(c, p)

        // Sculpted notchback rear trunk deck + curved trunk tail wall
        addSculptedTrunkAndRearWall(c, p)

        // Rounded body-colored rear bumper with recessed plate bay
        c.addBody(
            hull.buildRearBumperMesh(
                listOf(
                    0.220f to -0.040f,
                    0.272f to 0.038f,
                    0.360f to 0.072f,
                    0.445f to 0.072f,
                    0.498f to 0.044f,
                    0.520f to 0.012f
                ),
                creaseRow = 3,
                plateRecess = true
            ), p
        )
        addRearDetails(c, extraDecals)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.18f, cPillarSpanTop = 0.12f)

        return CarBlueprint(
            style = CarBodyStyle.SEDAN_BR,
            wheelStyle = WheelStyle.FORGED_SPOKE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yMidRoof + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 4.16f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector, bodyCol: Int) {
        val goldCol = 0xFFFACC15.toInt()
        val badgeZ = hull.frontBumperZ(0f, 0.036f)

        // Trapezoidal upper black mesh grille with body crossbar + iconic gold Chevrolet bowtie
        c.addTrim(
            hull.buildFrontCurveStrip(-0.330f, 0.330f, 0.534f, 0.612f, 0.028f, 0.018f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addBody(
            hull.buildFrontCurveStrip(-0.318f, 0.318f, 0.566f, 0.590f, 0.031f, 0.029f, steps = 8),
            bodyCol
        )
        c.addChrome(MeshBuilder.createCylinder(0.044f, 0.044f, 0.016f, 12), UnifiedHatchHull.CHROME, ty = 0.578f, tz = badgeZ + 0.002f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createBox(0.074f, 0.026f, 0.018f), UnifiedHatchHull.DARK_TRIM, ty = 0.578f, tz = badgeZ + 0.006f)
        c.addBody(MeshBuilder.createBox(0.058f, 0.018f, 0.020f), goldCol, ty = 0.578f, tz = badgeZ + 0.008f)

        // 3-section lower bumper grille matching `img_ref_prisma`
        c.addTrim(
            hull.buildFrontCurveStrip(-0.330f, 0.330f, 0.270f, 0.365f, 0.046f, 0.070f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addTrim(
            hull.buildFrontCurveStrip(-0.320f, 0.320f, 0.312f, 0.324f, 0.070f, 0.070f, steps = 8),
            UnifiedHatchHull.DARK_TRIM
        )
        for (side in floatArrayOf(-1f, 1f)) {
            val x0 = if (side > 0f) 0.415f else -0.650f
            val x1 = if (side > 0f) 0.650f else -0.415f
            c.addTrim(
                hull.buildFrontCurveStrip(x0, x1, 0.282f, 0.372f, 0.048f, 0.066f, steps = 6),
                UnifiedHatchHull.GRILLE_DARK
            )
            c.addBody(
                hull.buildFrontCurveStrip(x0 + 0.01f, x1 - 0.01f, 0.322f, 0.338f, 0.065f, 0.066f, steps = 6),
                bodyCol
            )
        }

        // Large swept teardrop Prisma headlamps with amber inner corner indicator + clear cover
        for (side in floatArrayOf(-1f, 1f)) {
            fun shape(cu: Float, cv: Float): Pair<Float, Float> {
                val xnAbs = 0.39f + 0.59f * cu
                val hT = 0.29f * (0.46f + 0.54f * sin(cu.pow(0.70f) * PI.toFloat() * 0.90f))
                val tFront = 0.986f - 0.018f * cu
                return xnAbs to (tFront - hT * cv)
            }
            c.addTrim(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.05f, liftY = 0.002f, liftZ = 0.003f, shapeFn = ::shape), UnifiedHatchHull.GRILLE_DARK)
            c.addHead(hull.addHoodLampPatch(side, 0.04f, 0.96f, 0.06f, 0.96f, scale = 0.99f, liftY = 0.006f, liftZ = 0.008f, shapeFn = ::shape), 0xFFF6F9FC.toInt())
            c.addAmber(hull.addHoodLampPatch(side, 0.72f, 0.96f, 0.14f, 0.58f, uSteps = 4, vSteps = 3, scale = 0.98f, liftY = 0.008f, liftZ = 0.011f, shapeFn = ::shape), UnifiedHatchHull.HEAD_AMBER)
            c.addClearLens(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.00f, liftY = 0.012f, liftZ = 0.015f, shapeFn = ::shape), 0xFFEEF6FF.toInt())
        }
    }

    private fun addSculptedTrunkAndRearWall(c: CarMeshCollector, bodyCol: Int) {
        val xsNorm = floatArrayOf(-1f, -0.82f, -0.58f, -0.30f, 0f, 0.30f, 0.58f, 0.82f, 1f)

        // Smooth rounded notchback trunk deck sweeping from rear glass base (zRearBot) to tail lip
        val deckRows = 5
        val deckGrid = (0..deckRows).map { ri ->
            val t = ri.toFloat() / deckRows
            xsNorm.map { xn ->
                val zEnd = hull.rearBumperZ(xn, 0.022f)
                val z = params.zRearBot + (zEnd - params.zRearBot) * t
                val hw = (hull.planformHalfW(z) - 0.010f).coerceAtLeast(0.68f)
                val yBase = params.yRearBot - 0.072f * (t * t * 0.75f + t * 0.25f)
                val crown = (1f - xn * xn) * 0.024f
                val lip = if (ri == deckRows) 0.010f else 0f
                floatArrayOf(xn * hw, yBase + crown + lip, z)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(deckGrid, outX = 0f, outY = 0.94f, outZ = -0.32f, creaseRow = -1), bodyCol)

        // Curved upright rear trunk fascia meeting top of rear bumper flush
        val wallProf = listOf(
            0.515f to 0.012f,
            0.585f to 0.042f,
            0.695f to 0.056f,
            0.800f to 0.042f,
            0.875f to 0.022f
        )
        val wallGrid = wallProf.map { (y, dz) ->
            xsNorm.map { xn ->
                val hw = (hull.planformHalfW(hull.rearBumperZ(xn, dz)) - 0.008f).coerceAtLeast(0.68f)
                val z = hull.rearBumperZ(xn, dz)
                val x = xn * hw
                val pocket = if (abs(x) < 0.44f && y in 0.56f..0.77f) 0.018f else 0f
                floatArrayOf(x, y, z + pocket)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(wallGrid, outX = 0f, outY = 0.08f, outZ = -1f, creaseRow = 2), bodyCol)
    }

    private fun rearSurfacePoint(xn: Float, y: Float, outOff: Float = 0f): FloatArray {
        val prof = listOf(
            0.515f to 0.012f,
            0.585f to 0.042f,
            0.695f to 0.056f,
            0.800f to 0.042f,
            0.875f to 0.022f
        )
        val dz = hull.sampleProfileDz(prof, y)
        val z = hull.rearBumperZ(xn, dz + outOff)
        val hw = (hull.planformHalfW(z) - 0.008f).coerceAtLeast(0.68f)
        return floatArrayOf(xn * hw, y, z)
    }

    private fun buildRearLampPatch(
        side: Float,
        uMin: Float, uMax: Float,
        yBot: Float, yTop: Float,
        outOff: Float,
        uSteps: Int = 5,
        vSteps: Int = 4
    ): MeshData {
        val grid = (0..vSteps).map { vi ->
            val v = vi.toFloat() / vSteps
            val y = yBot + (yTop - yBot) * v
            // Smooth rounded almond taper toward upper corner matching `img_ref_prisma`
            val topNarrow = 0.16f * v * v
            val xStart = (uMin + topNarrow * 0.45f).coerceAtMost(uMax - 0.04f)
            val xEnd = (uMax - topNarrow * 0.35f).coerceAtLeast(xStart + 0.04f)
            (0..uSteps).map { ui ->
                val u = ui.toFloat() / uSteps
                val xnAbs = xStart + (xEnd - xStart) * u
                val dome = sin(u * PI.toFloat()) * sin(v * PI.toFloat()) * 0.010f
                rearSurfacePoint(side * xnAbs, y, outOff + dome)
            }
        }
        return MeshBuilder.createSmoothGrid(
            if (side > 0f) grid.map { it.reversed() } else grid,
            outX = side * 0.25f, outY = 0.08f, outZ = -0.95f
        )
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        hull.addRearLowerValance(c, yBot = 0.220f, yTop = 0.264f, dzBot = -0.034f, dzTop = 0.022f)

        // Subtle trunk lid shut lines & keyhole matching `img_ref_prisma`
        val keyPt = rearSurfacePoint(0f, 0.705f, 0.008f)
        c.addTrim(MeshBuilder.createCylinder(0.016f, 0.016f, 0.016f, 10), UnifiedHatchHull.DARK_TRIM, tx = keyPt[0], ty = keyPt[1], tz = keyPt[2] - 0.006f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createCylinder(0.008f, 0.008f, 0.018f, 8), UnifiedHatchHull.CHROME, tx = keyPt[0], ty = keyPt[1], tz = keyPt[2] - 0.008f, rx = PI.toFloat() * 0.5f)

        // Wraparound Prisma red/amber/clear taillights on trunk corners
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(buildRearLampPatch(side, 0.68f, 0.99f, 0.605f, 0.865f, 0.004f), UnifiedHatchHull.TAIL_BEZEL)
            c.addTail(buildRearLampPatch(side, 0.70f, 0.97f, 0.618f, 0.852f, 0.009f), UnifiedHatchHull.TAIL_RED)
            // Upper amber turn band
            c.addAmber(buildRearLampPatch(side, 0.72f, 0.95f, 0.745f, 0.830f, 0.014f, uSteps = 4, vSteps = 2), UnifiedHatchHull.HEAD_AMBER)
            // Center-inner clear reverse window
            c.addChrome(buildRearLampPatch(side, 0.71f, 0.84f, 0.688f, 0.742f, 0.014f, uSteps = 3, vSteps = 2), UnifiedHatchHull.REV_CLEAR)
            c.addClearLens(buildRearLampPatch(side, 0.69f, 0.98f, 0.612f, 0.858f, 0.017f), 0xFFFFEAEA.toInt())
        }

        hull.addRearWiperAndThirdBrake(c, hasWiper = false, hasThirdBrake = true, thirdBrakeW = 0.28f)
        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.372f, plateZ = hull.rearBumperZ(0f, 0.056f) - 0.008f,
            exhaustX = -0.44f, exhaustY = 0.215f, exhaustRadius = 0.026f
        )
    }
}
