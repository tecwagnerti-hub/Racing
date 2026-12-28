package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only unified-hull rebuild of the 2005 Fiat Punto 1.4 Italiano 4-door hatchback
 * modeled directly from the generated pearl orange-red 4-view reference sheet (`img_ref_punto`).
 * Built on UnifiedHatchHull for its smooth curvy Italian silhouette, sloped hood, tall swept
 * almond headlamps, twin dark mesh front grilles with round red Fiat emblem, arched roofline,
 * and iconic vertical high-mounted taillights flanking the rear hatch glass along the C-pillars.
 */
object PuntoGeometry {

    private val params = HatchHullParams(
        frontAxleZ = 1.26f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.330f,
        wheelWidth = 0.225f,
        wheelTrackX = 0.785f,
        archClearance = 0.042f,

        zFront = 1.92f,
        zRear = -1.86f,
        zCowl = 0.76f,
        zMidBelt = -0.34f,

        yRocker = 0.220f,
        yNoseTop = 0.650f,
        yBeltFront = 0.895f,
        yBeltMid = 0.920f,
        yBeltRear = 0.985f,
        yBumperTopFront = 0.535f,
        yBumperTopRear = 0.530f,

        archCornerWFront = 0.840f,
        archCornerWRear = 0.844f,
        noseEdgeW = 0.708f,
        tailEdgeW = 0.728f,
        bellyMid = 0.028f,
        rearHip = 0.016f,

        flankBulgePeak = 0.036f,
        flankSillTuck = 0.022f,
        flankBeltTuck = 0.036f,

        bumperPower = 2.42f,
        noseSlopeExp = 2.05f,
        hoodCrown = 0.038f,
        hoodCenterFullness = 0.014f,
        hoodCenterEase = 0.50f,

        // Sleek rounded 4-door Italian hatchback greenhouse
        zFrontBot = 0.76f, yFrontBot = 0.895f, wFrontBot = 0.808f,
        zFrontTop = 0.14f, yFrontTop = 1.385f, wFrontTop = 0.660f,
        zMidRoof = -0.56f, yMidRoof = 1.420f, wMidRoof = 0.668f,
        zRearTop = -1.36f, yRearTop = 1.355f, wRearTop = 0.628f,
        zRearBot = -1.72f, yRearBot = 0.985f, wRearBot = 0.748f,
        roofCrownY = 0.038f, wsCrownZ = 0.048f, rgCrownZ = 0.036f,

        isFourDoor = true,
        frontDoorSeamZ = 0.62f,
        midDoorSeamZ = -0.28f,
        rearDoorSeamZ = -1.04f,
        bPillarZ = -0.28f,
        handleY = 0.770f,
        handleFrontZ = -0.10f,
        handleRearZ = -0.86f,
        mirrorZ = 0.56f,
        mirrorY = 0.935f,
        archFlare = 0.020f,
        archLipWidth = 0.038f,
        archUseDarkTrim = false,
        rubStripY = null,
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
        hull.addHoodAndCowl(c, p, apronDropToY = 0.510f)

        // Smooth rounded Italian front bumper
        c.addBody(
            hull.buildFrontBumperMesh(
                listOf(
                    0.220f to -0.040f,
                    0.268f to 0.034f,
                    0.350f to 0.070f,
                    0.425f to 0.072f,
                    0.480f to 0.058f,
                    0.512f to 0.034f,
                    0.535f to 0.010f
                ),
                creaseRow = 4
            ), p
        )
        addFrontDetails(c)

        // Smooth curved hatchback tail & rounded bumper with plate bay
        c.addBody(
            hull.buildRearHatchMesh(
                rearHatchProf,
                topNarrow = REAR_TOP_NARROW,
                creaseRow = 2,
                pocketBounds = floatArrayOf(0.42f, 0.58f, 0.78f, 0.016f)
            ), p
        )
        c.addBody(
            hull.buildRearBumperMesh(
                listOf(
                    0.220f to -0.040f,
                    0.275f to 0.038f,
                    0.365f to 0.074f,
                    0.450f to 0.074f,
                    0.505f to 0.046f,
                    0.530f to 0.012f
                ),
                creaseRow = 3,
                plateRecess = true
            ), p
        )
        addRearDetails(c, extraDecals)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.21f, cPillarSpanTop = 0.14f)

        return CarBlueprint(
            style = CarBodyStyle.PUNTO_BR,
            wheelStyle = WheelStyle.FORGED_SPOKE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yMidRoof + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.92f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val badgeZ = hull.frontBumperZ(0f, 0.056f)

        // Twin Maserati-inspired dark mesh Punto grilles matching `img_ref_punto`
        c.addTrim(
            hull.buildFrontCurveStrip(-0.340f, 0.340f, 0.455f, 0.545f, 0.052f, 0.038f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addTrim(
            hull.buildFrontCurveStrip(-0.375f, 0.375f, 0.278f, 0.382f, 0.052f, 0.074f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        for (side in floatArrayOf(-1f, 1f)) {
            val x0 = if (side > 0f) 0.435f else -0.635f
            val x1 = if (side > 0f) 0.635f else -0.435f
            c.addTrim(
                hull.buildFrontCurveStrip(x0, x1, 0.285f, 0.378f, 0.052f, 0.068f, steps = 5),
                UnifiedHatchHull.GRILLE_DARK
            )
        }
        // Round red Fiat badge with chrome bezel centered in upper grille
        c.addChrome(MeshBuilder.createCylinder(0.044f, 0.044f, 0.018f, 14), UnifiedHatchHull.CHROME, ty = 0.502f, tz = badgeZ + 0.004f, rx = PI.toFloat() * 0.5f)
        c.addBody(MeshBuilder.createCylinder(0.034f, 0.034f, 0.020f, 14), 0xFFB91C1C.toInt(), ty = 0.502f, tz = badgeZ + 0.006f, rx = PI.toFloat() * 0.5f)

        // Tall swept almond/teardrop headlights hugging the sloped hood corners
        for (side in floatArrayOf(-1f, 1f)) {
            fun shape(cu: Float, cv: Float): Pair<Float, Float> {
                val xnAbs = 0.44f + 0.54f * cu
                val hT = 0.32f * (0.42f + 0.58f * sin(cu.pow(0.68f) * PI.toFloat() * 0.88f))
                val tFront = 0.986f - 0.022f * cu
                return xnAbs to (tFront - hT * cv)
            }
            c.addTrim(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.05f, liftY = 0.002f, liftZ = 0.003f, shapeFn = ::shape), UnifiedHatchHull.GRILLE_DARK)
            c.addHead(hull.addHoodLampPatch(side, 0.04f, 0.96f, 0.06f, 0.96f, scale = 0.99f, liftY = 0.006f, liftZ = 0.008f, shapeFn = ::shape), 0xFFF6F9FC.toInt())
            c.addAmber(hull.addHoodLampPatch(side, 0.72f, 0.95f, 0.14f, 0.52f, uSteps = 4, vSteps = 3, scale = 0.98f, liftY = 0.008f, liftZ = 0.011f, shapeFn = ::shape), UnifiedHatchHull.HEAD_AMBER)
            c.addClearLens(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.00f, liftY = 0.012f, liftZ = 0.015f, shapeFn = ::shape), 0xFFEEF6FF.toInt())
        }
    }

    private val rearHatchProf = listOf(
        0.510f to 0.032f,
        0.600f to 0.068f,
        0.730f to 0.074f,
        0.860f to 0.030f,
        0.985f to -0.088f
    )
    private const val REAR_TOP_NARROW = 0.092f

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        hull.addRearLowerValance(c, yBot = 0.220f, yTop = 0.264f, dzBot = -0.034f, dzTop = 0.022f)

        hull.addRearHatchShutLines(
            c, rearHatchProf, topNarrow = REAR_TOP_NARROW,
            sideXn = 0.64f, yBottom = 0.522f, yTop = 0.968f,
            extraHorizYs = floatArrayOf(0.820f)
        )

        // Centered round red Fiat badge on rear hatch
        val badgePt = hull.rearHatchPoint(rearHatchProf, 0f, 0.805f, REAR_TOP_NARROW)
        c.addChrome(MeshBuilder.createCylinder(0.044f, 0.044f, 0.018f, 14), UnifiedHatchHull.CHROME, tx = badgePt[0], ty = badgePt[1], tz = badgePt[2] - 0.006f, rx = PI.toFloat() * 0.5f)
        c.addBody(MeshBuilder.createCylinder(0.034f, 0.034f, 0.020f, 14), 0xFFB91C1C.toInt(), tx = badgePt[0], ty = badgePt[1], tz = badgePt[2] - 0.008f, rx = PI.toFloat() * 0.5f)

        // Iconic Fiat Punto vertical high-mounted C-pillar taillights flanking rear glass!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.00f, v1 = 0.88f, u0 = 0.00f, u1 = 1.00f,
                    widthBot = 0.148f, widthTop = 0.068f,
                    yStart = params.yRearBot - 0.10f, yEnd = params.yRearTop - 0.03f,
                    outOff = 0.008f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.04f, v1 = 0.84f, u0 = 0.06f, u1 = 0.94f,
                    widthBot = 0.140f, widthTop = 0.064f,
                    yStart = params.yRearBot - 0.10f, yEnd = params.yRearTop - 0.03f,
                    outOff = 0.014f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            // Clear reverse / amber turn lens stripe nestled in middle of vertical column
            c.addChrome(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.24f, v1 = 0.42f, u0 = 0.18f, u1 = 0.82f,
                    widthBot = 0.130f, widthTop = 0.062f,
                    yStart = params.yRearBot - 0.10f, yEnd = params.yRearTop - 0.03f,
                    outOff = 0.019f
                ),
                UnifiedHatchHull.REV_CLEAR
            )
            c.addClearLens(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.02f, v1 = 0.86f, u0 = 0.03f, u1 = 0.97f,
                    widthBot = 0.144f, widthTop = 0.066f,
                    yStart = params.yRearBot - 0.10f, yEnd = params.yRearTop - 0.03f,
                    outOff = 0.022f
                ),
                0xFFFFEAEA.toInt()
            )
            // Subtle lower hatch shoulder extension connecting pillar lamp into taillight pocket
            c.addTail(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.610f, xOuter = 0.770f,
                    yBot = 0.720f, yTop = 0.980f,
                    outOff = 0.010f, domePeak = 0.012f, curveTuckOuter = 0.032f, wrapOuterZ = 0.020f
                ),
                UnifiedHatchHull.TAIL_RED
            )
        }

        hull.addRearWiperAndThirdBrake(c, hasWiper = true, wiperAngle = -0.06f, wiperLen = 0.28f, wiperX = -0.02f, hasThirdBrake = true, thirdBrakeW = 0.28f)
        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.375f, plateZ = hull.rearBumperZ(0f, 0.056f) - 0.008f,
            exhaustX = -0.46f, exhaustY = 0.215f, exhaustRadius = 0.028f
        )
    }
}
