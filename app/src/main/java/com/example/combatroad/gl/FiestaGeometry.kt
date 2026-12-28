package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only unified-hull rebuild of the Ford Fiesta 5-door hatchback matching
 * the yellow 4-view reference sheet (crisp swept-back triangular headlamps, slim
 * oval black grille with blue Ford oval, wide trapezoidal lower bumper mouth with
 * slats, 4-door black handles, tall vertical ruby pillar taillights running along
 * both sides of the rear glass up to the roofline, center brake light & rear oval badge).
 * Interior is intentionally empty behind glossy opaque smoked ("enfume") glass.
 */
object FiestaGeometry {

    private val params = HatchHullParams(
        frontAxleZ = 1.24f,
        rearAxleZ = -1.22f,
        wheelRadius = 0.335f,
        wheelWidth = 0.220f,
        wheelTrackX = 0.765f,
        archClearance = 0.044f,

        zFront = 1.88f,
        zRear = -1.84f,
        zCowl = 0.80f,
        zMidBelt = -0.34f,

        yRocker = 0.225f,
        yNoseTop = 0.635f,
        yBeltFront = 0.875f,
        yBeltMid = 0.905f,
        yBeltRear = 0.960f,
        yBumperTopFront = 0.535f,
        yBumperTopRear = 0.515f,

        archCornerWFront = 0.822f,
        archCornerWRear = 0.826f,
        noseEdgeW = 0.690f,
        tailEdgeW = 0.715f,
        bellyMid = 0.025f,
        rearHip = 0.012f,

        flankBulgePeak = 0.030f,
        flankSillTuck = 0.020f,
        flankBeltTuck = 0.032f,

        bumperPower = 2.50f,
        noseSlopeExp = 2.15f,
        hoodCrown = 0.030f,
        hoodCenterFullness = 0.010f,
        hoodCenterEase = 0.52f,

        zFrontBot = 0.80f, yFrontBot = 0.875f, wFrontBot = 0.794f,
        zFrontTop = 0.18f, yFrontTop = 1.372f, wFrontTop = 0.652f,
        zMidRoof = -0.58f, yMidRoof = 1.408f, wMidRoof = 0.662f,
        zRearTop = -1.44f, yRearTop = 1.352f, wRearTop = 0.630f,
        zRearBot = -1.72f, yRearBot = 0.960f, wRearBot = 0.742f,
        roofCrownY = 0.032f, wsCrownZ = 0.044f, rgCrownZ = 0.026f,

        isFourDoor = true,
        frontDoorSeamZ = 0.68f,
        midDoorSeamZ = -0.22f,
        rearDoorSeamZ = -1.02f,
        bPillarZ = -0.24f,
        handleY = 0.750f,
        handleFrontZ = -0.05f,
        handleRearZ = -0.84f,
        mirrorZ = 0.62f,
        mirrorY = 0.920f,
        archFlare = 0.019f,
        archLipWidth = 0.038f,
        archUseDarkTrim = false,
        rubStripY = 0.455f,
        rubStripH = 0.034f,
        rubStripDepth = 0.010f,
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

        // Smooth Fiesta wraparound front bumper clamped strictly to front arch edge
        c.addBody(
            hull.buildFrontBumperMesh(
                listOf(
                    0.225f to -0.040f,
                    0.270f to 0.026f,
                    0.345f to 0.062f,
                    0.420f to 0.068f,
                    0.472f to 0.056f,
                    0.510f to 0.034f,
                    0.535f to 0.008f
                ),
                creaseRow = 4
            ), p
        )
        addFrontDetails(c, p)

        // Upright Fiesta rear hatch (aligned flush to zRearBot glass) with sculpted plate pocket
        c.addBody(
            hull.buildRearHatchMesh(
                rearHatchProf,
                topNarrow = REAR_TOP_NARROW,
                creaseRow = 2,
                pocketBounds = floatArrayOf(0.42f, 0.610f, 0.785f, 0.022f)
            ), p
        )
        c.addBody(
            hull.buildRearBumperMesh(
                listOf(
                    0.225f to -0.040f,
                    0.275f to 0.038f,
                    0.365f to 0.074f,
                    0.450f to 0.076f,
                    0.495f to 0.046f,
                    0.515f to 0.012f
                ),
                creaseRow = 3,
                plateRecess = false
            ), p
        )
        addRearDetails(c, p, extraDecals)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.15f, cPillarSpanTop = 0.09f)

        return CarBlueprint(
            style = CarBodyStyle.FIESTA_CHORAO,
            wheelStyle = WheelStyle.AERO_TURBINE_SPORT,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yMidRoof + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.80f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector, bodyCol: Int) {
        val fordBlue = 0xFF1D4ED8.toInt()
        val wArch = params.archCornerWFront

        // Signature Fiesta slim oval black upper grille + chrome surround + blue Ford oval
        val badgeZ = hull.frontBumperZ(0f, 0.036f)
        c.addTrim(
            hull.buildFrontCurveStrip(-0.315f, 0.315f, 0.542f, 0.608f, 0.026f, 0.014f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addTrim(
            hull.buildFrontCurveStrip(-0.295f, 0.295f, 0.570f, 0.580f, 0.028f, 0.026f, steps = 8),
            UnifiedHatchHull.DARK_TRIM
        )
        c.addChrome(
            MeshBuilder.createSphere(0.044f, 12, 8),
            UnifiedHatchHull.CHROME,
            ty = 0.575f, tz = badgeZ, sx = 1.65f, sy = 0.66f, sz = 0.32f
        )
        c.addBody(
            MeshBuilder.createSphere(0.036f, 12, 8),
            fordBlue,
            ty = 0.575f, tz = badgeZ + 0.005f, sx = 1.55f, sy = 0.58f, sz = 0.32f
        )

        // Wide smiling trapezoidal lower bumper mouth divided by dark vertical slats
        c.addTrim(
            hull.buildFrontCurveStrip(-0.56f, 0.56f, 0.268f, 0.362f, 0.044f, 0.070f, steps = 12),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addBody(
            hull.buildFrontCurveStrip(-0.50f, 0.50f, 0.312f, 0.326f, 0.064f, 0.067f, steps = 10),
            bodyCol
        )
        for (vx in floatArrayOf(-0.32f, 0f, 0.32f)) {
            c.addBody(
                MeshBuilder.createBox(0.034f, 0.095f, 0.022f),
                bodyCol,
                tx = vx, ty = 0.315f, tz = hull.frontBumperZ(vx / wArch, 0.064f)
            )
        }

        // Crisp swept-back triangular Fiesta headlamps hugging the hood corners
        for (side in floatArrayOf(-1f, 1f)) {
            fun shape(cu: Float, cv: Float): Pair<Float, Float> {
                val xnAbs = 0.42f + 0.56f * cu
                val hT = 0.28f * (0.28f + 0.72f * cu.pow(0.68f))
                val tFront = 0.988f - 0.018f * cu
                return xnAbs to (tFront - hT * cv)
            }
            c.addTrim(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.05f, liftY = 0.002f, liftZ = 0.003f, shapeFn = ::shape), UnifiedHatchHull.GRILLE_DARK)
            c.addHead(hull.addHoodLampPatch(side, 0.04f, 0.96f, 0.06f, 0.96f, scale = 0.99f, liftY = 0.006f, liftZ = 0.008f, shapeFn = ::shape), 0xFFF6F9FC.toInt())
            // Amber outer corner indicator
            c.addAmber(hull.addHoodLampPatch(side, 0.70f, 0.96f, 0.14f, 0.88f, uSteps = 4, vSteps = 3, scale = 0.98f, liftY = 0.008f, liftZ = 0.011f, shapeFn = ::shape), UnifiedHatchHull.HEAD_AMBER)
            c.addClearLens(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.00f, liftY = 0.012f, liftZ = 0.015f, shapeFn = ::shape), 0xFFEEF6FF.toInt())
        }
    }

    private val rearHatchProf = listOf(
        0.495f to 0.030f,
        0.590f to 0.066f,
        0.720f to 0.070f,
        0.850f to 0.028f,
        0.960f to -0.092f
    )
    private const val REAR_TOP_NARROW = 0.082f

    private fun addRearDetails(c: CarMeshCollector, bodyCol: Int, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val fordBlue = 0xFF1D4ED8.toInt()

        // Lower dark valance lip under rear bumper
        hull.addRearLowerValance(c, yBot = 0.225f, yTop = 0.268f, dzBot = -0.034f, dzTop = 0.022f)

        // Tailgate shut lines hugging the Fiesta hatch
        hull.addRearHatchShutLines(
            c, rearHatchProf, topNarrow = REAR_TOP_NARROW,
            sideXn = 0.65f, yBottom = 0.508f, yTop = 0.942f,
            extraHorizYs = floatArrayOf(0.805f)
        )

        // Sculpted body-colored handle plinth bar right above the tailgate plate pocket
        val barBot = (-4..4).map { i ->
            val pt = hull.rearHatchPoint(rearHatchProf, i * 0.085f, 0.785f, REAR_TOP_NARROW)
            floatArrayOf(pt[0], pt[1], pt[2] - 0.012f)
        }
        val barTop = (-4..4).map { i ->
            val pt = hull.rearHatchPoint(rearHatchProf, i * 0.085f, 0.822f, REAR_TOP_NARROW)
            floatArrayOf(pt[0], pt[1], pt[2] - 0.010f)
        }
        c.addBody(MeshBuilder.createSmoothGrid(listOf(barBot, barTop), outX = 0f, outY = 0.14f, outZ = -1f), bodyCol)

        // Signature tall vertical ruby Fiesta pillar taillights running ALL the way up the rear glass
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0f, v1 = 1f,
                    widthBot = 0.148f, widthTop = 0.068f,
                    yStart = 0.920f, yEnd = params.yRearTop - 0.012f, outOff = 0.012f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.02f, v1 = 0.98f, u0 = 0.08f, u1 = 0.94f,
                    widthBot = 0.138f, widthTop = 0.062f,
                    yStart = 0.922f, yEnd = params.yRearTop - 0.014f, outOff = 0.017f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            // Distinct lower clear reverse + amber turn-signal insert inside the tall pillar lamp
            c.addChrome(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.08f, v1 = 0.24f, u0 = 0.14f, u1 = 0.88f,
                    widthBot = 0.130f, widthTop = 0.060f,
                    yStart = 0.922f, yEnd = params.yRearTop - 0.014f, outOff = 0.019f
                ),
                UnifiedHatchHull.REV_CLEAR
            )
            c.addAmber(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.24f, v1 = 0.34f, u0 = 0.14f, u1 = 0.88f,
                    widthBot = 0.130f, widthTop = 0.060f,
                    yStart = 0.922f, yEnd = params.yRearTop - 0.014f, outOff = 0.019f
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            // Surface-locked lower wrap tying pillar lamp solidly into upper rear hatch corner
            c.addTrim(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.605f, xOuter = 0.768f,
                    yBot = 0.800f, yTop = 0.955f,
                    outOff = 0.005f, domePeak = 0.010f, curveTuckOuter = 0.032f, wrapOuterZ = 0.018f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.616f, xOuter = 0.758f,
                    yBot = 0.810f, yTop = 0.945f,
                    outOff = 0.010f, domePeak = 0.010f, curveTuckOuter = 0.028f, wrapOuterZ = 0.018f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            c.addClearLens(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.610f, xOuter = 0.762f,
                    yBot = 0.805f, yTop = 0.950f,
                    outOff = 0.016f, domePeak = 0.012f, curveTuckOuter = 0.030f, wrapOuterZ = 0.018f
                ),
                0xFFFFE5E5.toInt()
            )
        }

        // Center blue Ford oval emblem directly on the hatch beneath rear glass
        val badgePt = hull.rearHatchPoint(rearHatchProf, 0f, 0.880f, REAR_TOP_NARROW)
        c.addChrome(
            MeshBuilder.createSphere(0.038f, 10, 8),
            UnifiedHatchHull.CHROME,
            ty = badgePt[1], tz = badgePt[2] - 0.008f, sx = 1.65f, sy = 0.68f, sz = 0.30f
        )
        c.addBody(
            MeshBuilder.createSphere(0.031f, 10, 8),
            fordBlue,
            ty = badgePt[1], tz = badgePt[2] - 0.012f, sx = 1.55f, sy = 0.60f, sz = 0.30f
        )

        hull.addRearWiperAndThirdBrake(c, hasWiper = true, wiperAngle = -0.04f, wiperLen = 0.28f, wiperX = -0.05f, hasThirdBrake = true, thirdBrakeW = 0.30f)

        // Plate nestled inside sculpted tailgate pocket matching yellow 4-view reference!
        val platePt = hull.rearHatchPoint(rearHatchProf, 0f, 0.695f, REAR_TOP_NARROW)
        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.695f, plateZ = platePt[2] + 0.010f,
            exhaustX = -0.46f, exhaustY = 0.215f, exhaustRadius = 0.027f
        )
    }
}
