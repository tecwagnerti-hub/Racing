package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only unified-hull rebuild of the Renault Clio II 4-door hatchback
 * matching the 4-view reference sheet (twin-nostril grille, chrome diamond badge,
 * triangular swept headlights, full-width black bumper rub strips, 4-door black
 * side moldings, bulbous hatch & stepped triangular corner taillights).
 * Interior is intentionally empty behind glossy opaque smoked ("enfume") glass.
 */
object ClioGeometry {

    private val params = HatchHullParams(
        frontAxleZ = 1.22f,
        rearAxleZ = -1.20f,
        wheelRadius = 0.330f,
        wheelWidth = 0.220f,
        wheelTrackX = 0.760f,
        archClearance = 0.042f,

        zFront = 1.84f,
        zRear = -1.80f,
        zCowl = 0.78f,
        zMidBelt = -0.34f,

        yRocker = 0.220f,
        yNoseTop = 0.625f,
        yBeltFront = 0.870f,
        yBeltMid = 0.895f,
        yBeltRear = 0.945f,
        yBumperTopFront = 0.540f,
        yBumperTopRear = 0.515f,

        archCornerWFront = 0.818f,
        archCornerWRear = 0.822f,
        noseEdgeW = 0.675f,
        tailEdgeW = 0.690f,
        bellyMid = 0.028f,
        rearHip = 0.015f,

        flankBulgePeak = 0.036f,
        flankSillTuck = 0.020f,
        flankBeltTuck = 0.034f,

        bumperPower = 2.45f,
        noseSlopeExp = 2.25f,
        hoodCrown = 0.036f,
        hoodCenterFullness = 0.012f,
        hoodCenterEase = 0.52f,

        zFrontBot = 0.78f, yFrontBot = 0.870f, wFrontBot = 0.790f,
        zFrontTop = 0.16f, yFrontTop = 1.360f, wFrontTop = 0.648f,
        zMidRoof = -0.52f, yMidRoof = 1.398f, wMidRoof = 0.662f,
        zRearTop = -1.32f, yRearTop = 1.335f, wRearTop = 0.618f,
        zRearBot = -1.66f, yRearBot = 0.945f, wRearBot = 0.732f,
        roofCrownY = 0.038f, wsCrownZ = 0.052f, rgCrownZ = 0.044f,

        isFourDoor = true,
        frontDoorSeamZ = 0.68f,
        midDoorSeamZ = -0.22f,
        rearDoorSeamZ = -0.98f,
        bPillarZ = -0.24f,
        handleY = 0.745f,
        handleFrontZ = -0.04f,
        handleRearZ = -0.80f,
        mirrorZ = 0.62f,
        mirrorY = 0.915f,
        archFlare = 0.018f,
        archLipWidth = 0.036f,
        archUseDarkTrim = false,
        rubStripY = 0.455f,
        rubStripH = 0.046f,
        rubStripDepth = 0.015f,
        rubStripCol = 0xFF1A1E26.toInt(),
        bodyHandles = false,
        bodyMirrors = true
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
        hull.addHoodAndCowl(c, p, apronDropToY = 0.505f)

        // Wraparound front bumper clamped strictly to front arch edge
        c.addBody(
            hull.buildFrontBumperMesh(
                listOf(
                    0.220f to -0.045f,
                    0.265f to 0.028f,
                    0.340f to 0.062f,
                    0.415f to 0.066f,
                    0.468f to 0.056f,
                    0.508f to 0.034f,
                    0.540f to 0.008f
                ),
                creaseRow = 4
            ), p
        )
        addFrontDetails(c, p)

        // Bulbous rear hatch & clamped wraparound rear bumper (top aligned flush to zRearBot glass)
        c.addBody(
            hull.buildRearHatchMesh(
                rearHatchProf,
                topNarrow = REAR_TOP_NARROW,
                creaseRow = 2,
                pocketBounds = floatArrayOf(0.46f, 0.565f, 0.725f, 0.016f)
            ), p
        )
        c.addBody(
            hull.buildRearBumperMesh(
                listOf(
                    0.220f to -0.045f,
                    0.270f to 0.042f,
                    0.355f to 0.076f,
                    0.440f to 0.076f,
                    0.495f to 0.046f,
                    0.515f to 0.012f
                ),
                creaseRow = 3,
                plateRecess = true
            ), p
        )
        addRearDetails(c, p, extraDecals)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.16f, cPillarSpanTop = 0.10f)

        return CarBlueprint(
            style = CarBodyStyle.CLIO_BR,
            wheelStyle = WheelStyle.FORGED_SPOKE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yMidRoof + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.74f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector, bodyCol: Int) {
        val rubCol = 0xFF1A1E26.toInt()
        val wArch = params.archCornerWFront

        // Iconic full-width black front bumper rub strip
        c.addTrim(
            hull.buildFrontCurveStrip(-wArch * 0.96f, wArch * 0.96f, 0.432f, 0.478f, 0.068f, 0.060f, steps = 12),
            rubCol
        )

        // Wide lower horizontal bumper intake + thin horizontal body-colored divider
        c.addTrim(
            hull.buildFrontCurveStrip(-0.46f, 0.46f, 0.268f, 0.352f, 0.046f, 0.070f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addBody(
            hull.buildFrontCurveStrip(-0.44f, 0.44f, 0.304f, 0.320f, 0.064f, 0.066f, steps = 8),
            bodyCol
        )
        // Lower outer fog-lamp recesses matching the Clio II bumper
        for (side in floatArrayOf(-1f, 1f)) {
            val fx = side * 0.56f
            val fz = hull.frontBumperZ(fx / wArch, 0.056f)
            c.addTrim(
                MeshBuilder.createCylinder(0.050f, 0.050f, 0.032f, 12),
                UnifiedHatchHull.GRILLE_DARK,
                tx = fx, ty = 0.308f, tz = fz, rx = PI.toFloat() * 0.5f, ry = side * 0.22f
            )
            c.addTrim(
                MeshBuilder.createCylinder(0.036f, 0.036f, 0.036f, 12),
                rubCol,
                tx = fx, ty = 0.308f, tz = fz + 0.004f, rx = PI.toFloat() * 0.5f, ry = side * 0.22f
            )
        }

        // Twin-nostril upper black grilles divided by painted center Renault nose
        for (side in floatArrayOf(-1f, 1f)) {
            val x0 = if (side > 0f) 0.078f else -0.355f
            val x1 = if (side > 0f) 0.355f else -0.078f
            c.addTrim(
                hull.buildFrontCurveStrip(x0, x1, 0.542f, 0.598f, 0.030f, 0.016f, steps = 6),
                UnifiedHatchHull.GRILLE_DARK
            )
            c.addTrim(
                hull.buildFrontCurveStrip(x0 + 0.01f, x1 - 0.01f, 0.566f, 0.578f, 0.030f, 0.024f, steps = 6),
                UnifiedHatchHull.DARK_TRIM
            )
        }
        // Center body nose shield + chrome Renault diamond emblem
        val badgeZ = hull.frontBumperZ(0f, 0.032f)
        c.addBody(
            MeshBuilder.createTaperedBox(0.145f, 0.095f, 0.038f, 0.72f, 0.90f),
            bodyCol, ty = 0.575f, tz = badgeZ - 0.006f
        )
        c.addChrome(
            MeshBuilder.createBox(0.068f, 0.068f, 0.020f),
            UnifiedHatchHull.CHROME, ty = 0.576f, tz = badgeZ + 0.016f, rz = PI.toFloat() * 0.25f
        )
        c.addTrim(
            MeshBuilder.createBox(0.034f, 0.034f, 0.024f),
            UnifiedHatchHull.DARK_TRIM, ty = 0.576f, tz = badgeZ + 0.018f, rz = PI.toFloat() * 0.25f
        )

        // Flush swept rounded-triangular Clio II headlights wrapping onto hood corner
        for (side in floatArrayOf(-1f, 1f)) {
            fun shape(cu: Float, cv: Float): Pair<Float, Float> {
                val xnAbs = 0.45f + 0.53f * cu
                val hT = 0.29f * (0.38f + 0.62f * sin(cu.pow(0.75f) * PI.toFloat() * 0.92f))
                val tFront = 0.988f - 0.020f * cu
                return xnAbs to (tFront - hT * cv)
            }
            c.addTrim(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.05f, liftY = 0.002f, liftZ = 0.003f, shapeFn = ::shape), UnifiedHatchHull.GRILLE_DARK)
            c.addHead(hull.addHoodLampPatch(side, 0.04f, 0.96f, 0.06f, 0.96f, scale = 0.99f, liftY = 0.006f, liftZ = 0.008f, shapeFn = ::shape), UnifiedHatchHull.HEAD_CREAM)
            c.addAmber(hull.addHoodLampPatch(side, 0.66f, 0.96f, 0.50f, 0.94f, uSteps = 4, vSteps = 3, scale = 0.98f, liftY = 0.008f, liftZ = 0.011f, shapeFn = ::shape), UnifiedHatchHull.HEAD_AMBER)
            c.addClearLens(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.00f, liftY = 0.012f, liftZ = 0.015f, shapeFn = ::shape), 0xFFEEF6FF.toInt())
        }
    }

    private val rearHatchProf = listOf(
        0.495f to 0.034f,
        0.585f to 0.074f,
        0.700f to 0.086f,
        0.825f to 0.048f,
        0.945f to -0.092f
    )
    private const val REAR_TOP_NARROW = 0.086f

    private fun addRearDetails(c: CarMeshCollector, bodyCol: Int, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val rubCol = 0xFF1A1E26.toInt()
        val wArch = params.archCornerWRear

        // Full-width black rub strip across upper rear bumper + tucked lower valance
        c.addTrim(
            hull.buildRearCurveStrip(-wArch * 0.96f, wArch * 0.96f, 0.448f, 0.490f, 0.074f, 0.056f, steps = 12),
            rubCol
        )
        hull.addRearLowerValance(c, yBot = 0.220f, yTop = 0.268f, dzBot = -0.040f, dzTop = 0.022f)

        // Exact tailgate shut lines hugging the curved hatch surface
        hull.addRearHatchShutLines(
            c, rearHatchProf, topNarrow = REAR_TOP_NARROW,
            sideXn = 0.59f, yBottom = 0.506f, yTop = 0.925f,
            extraHorizYs = floatArrayOf(0.735f)
        )

        // Raised sculpted tailgate grip bar above license recess pocket
        val barPts = (-4..4).map { i ->
            val xn = i * 0.085f
            val pt = hull.rearHatchPoint(rearHatchProf, xn, 0.742f, REAR_TOP_NARROW)
            floatArrayOf(pt[0], pt[1], pt[2] - 0.010f)
        }
        val barTop = (-4..4).map { i ->
            val xn = i * 0.085f
            val pt = hull.rearHatchPoint(rearHatchProf, xn, 0.778f, REAR_TOP_NARROW)
            floatArrayOf(pt[0], pt[1], pt[2] - 0.012f)
        }
        c.addBody(MeshBuilder.createSmoothGrid(listOf(barPts, barTop), outX = 0f, outY = 0.15f, outZ = -1f), bodyCol)

        // Surface-locked stepped triangular Clio II ruby corner taillights (never sunk inside hatch!)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.492f, xOuter = 0.778f,
                    yBot = 0.678f, yTop = 0.922f,
                    outOff = 0.005f, domePeak = 0.014f, curveTuckOuter = 0.086f, wrapOuterZ = 0.020f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.505f, xOuter = 0.764f,
                    yBot = 0.690f, yTop = 0.910f,
                    outOff = 0.010f, domePeak = 0.014f, curveTuckOuter = 0.080f, wrapOuterZ = 0.020f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            // Signature Clio II clear/amber circular double-lens cluster inside upper half
            c.addChrome(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.548f, xOuter = 0.715f,
                    yBot = 0.752f, yTop = 0.858f,
                    outOff = 0.014f, domePeak = 0.010f, curveTuckOuter = 0.042f, uSteps = 5, vSteps = 4
                ),
                UnifiedHatchHull.REV_CLEAR
            )
            c.addAmber(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.562f, xOuter = 0.700f,
                    yBot = 0.806f, yTop = 0.854f,
                    outOff = 0.016f, domePeak = 0.009f, curveTuckOuter = 0.032f, uSteps = 5, vSteps = 2
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            // Glossy clear outer lens cover catching specular highlights
            c.addClearLens(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.498f, xOuter = 0.770f,
                    yBot = 0.684f, yTop = 0.916f,
                    outOff = 0.020f, domePeak = 0.016f, curveTuckOuter = 0.082f, wrapOuterZ = 0.020f
                ),
                0xFFFFE5E5.toInt()
            )
        }

        // Centered chrome Renault diamond emblem mounted straight on the hatch curve
        val badgePt = hull.rearHatchPoint(rearHatchProf, 0f, 0.855f, REAR_TOP_NARROW)
        c.addChrome(
            MeshBuilder.createBox(0.064f, 0.064f, 0.018f),
            UnifiedHatchHull.CHROME,
            tx = 0f, ty = badgePt[1], tz = badgePt[2] - 0.008f, rz = PI.toFloat() * 0.25f
        )
        c.addTrim(
            MeshBuilder.createBox(0.032f, 0.032f, 0.022f),
            UnifiedHatchHull.DARK_TRIM,
            tx = 0f, ty = badgePt[1], tz = badgePt[2] - 0.010f, rz = PI.toFloat() * 0.25f
        )

        hull.addRearWiperAndThirdBrake(c, hasWiper = true, wiperAngle = -0.04f, wiperLen = 0.30f, wiperX = -0.06f, hasThirdBrake = true)

        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.362f, plateZ = hull.rearBumperZ(0f, 0.056f) - 0.008f,
            exhaustX = -0.45f, exhaustY = 0.215f, exhaustRadius = 0.027f
        )
    }
}
