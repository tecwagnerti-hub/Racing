package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only unified-hull rebuild of the 1995 Chevrolet Corsa Wind 1.0 3-door
 * hatchback (rounded jellybean silhouette, matte-charcoal wraparound bumpers and
 * wheel arch flares, side rub strip, oval black grille with gold Chevy bowtie,
 * rounded almond headlights with amber outer corners, bulbous hatch aligned flush
 * to the rear glass, surface-locked tall vertical corner taillights, rear bowtie,
 * rear wiper & high 3rd brake light).
 * Interior is intentionally empty behind glossy opaque smoked ("enfume") glass.
 */
object CorsaWindGeometry {

    private const val PLASTIC_CHARCOAL = 0xFF20252E.toInt()
    private const val GOLD_CHEVY = 0xFFFACC15.toInt()

    private val params = HatchHullParams(
        frontAxleZ = 1.22f,
        rearAxleZ = -1.20f,
        wheelRadius = 0.325f,
        wheelWidth = 0.215f,
        wheelTrackX = 0.750f,
        archClearance = 0.042f,

        zFront = 1.82f,
        zRear = -1.78f,
        zCowl = 0.76f,
        zMidBelt = -0.34f,

        yRocker = 0.220f,
        yNoseTop = 0.630f,
        yBeltFront = 0.865f,
        yBeltMid = 0.885f,
        yBeltRear = 0.925f,
        yBumperTopFront = 0.545f,
        yBumperTopRear = 0.515f,

        archCornerWFront = 0.812f,
        archCornerWRear = 0.816f,
        noseEdgeW = 0.675f,
        tailEdgeW = 0.695f,
        bellyMid = 0.030f,
        rearHip = 0.014f,

        flankBulgePeak = 0.036f,
        flankSillTuck = 0.022f,
        flankBeltTuck = 0.034f,

        bumperPower = 2.42f,
        noseSlopeExp = 2.30f,
        hoodCrown = 0.038f,
        hoodCenterFullness = 0.012f,
        hoodCenterEase = 0.54f,

        zFrontBot = 0.76f, yFrontBot = 0.865f, wFrontBot = 0.785f,
        zFrontTop = 0.18f, yFrontTop = 1.355f, wFrontTop = 0.640f,
        zMidRoof = -0.50f, yMidRoof = 1.390f, wMidRoof = 0.654f,
        zRearTop = -1.32f, yRearTop = 1.325f, wRearTop = 0.614f,
        zRearBot = -1.66f, yRearBot = 0.925f, wRearBot = 0.728f,
        roofCrownY = 0.038f, wsCrownZ = 0.048f, rgCrownZ = 0.036f,

        isFourDoor = false,
        frontDoorSeamZ = 0.62f,
        midDoorSeamZ = -0.40f,
        bPillarZ = -0.38f,
        handleY = 0.735f,
        handleFrontZ = -0.24f,
        mirrorZ = 0.60f,
        mirrorY = 0.905f,
        archFlare = 0.024f,
        archLipWidth = 0.042f,
        archUseDarkTrim = true,
        rubStripY = 0.445f,
        rubStripH = 0.048f,
        rubStripDepth = 0.016f,
        rubStripCol = PLASTIC_CHARCOAL,
        bodyHandles = false,
        bodyMirrors = true
    )

    private val hull = UnifiedHatchHull(params)

    private val rearHatchProf = listOf(
        0.495f to 0.032f,
        0.585f to 0.072f,
        0.700f to 0.082f,
        0.815f to 0.038f,
        0.925f to -0.082f
    )
    private const val REAR_TOP_NARROW = 0.086f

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

        // Iconic matte-charcoal rounded wraparound front bumper clamped strictly to front arch edge
        c.addTrim(
            hull.buildFrontBumperMesh(
                listOf(
                    0.220f to -0.042f,
                    0.268f to 0.030f,
                    0.345f to 0.066f,
                    0.422f to 0.070f,
                    0.476f to 0.058f,
                    0.515f to 0.034f,
                    0.545f to 0.008f
                ),
                creaseRow = 4
            ),
            PLASTIC_CHARCOAL
        )
        addFrontDetails(c)

        // Bulbous Corsa rear hatch aligned flush to zRearBot glass + matte-charcoal rear bumper
        c.addBody(
            hull.buildRearHatchMesh(
                rearHatchProf,
                topNarrow = REAR_TOP_NARROW,
                creaseRow = 2
            ), p
        )
        c.addTrim(
            hull.buildRearBumperMesh(
                listOf(
                    0.220f to -0.042f,
                    0.272f to 0.042f,
                    0.360f to 0.078f,
                    0.445f to 0.078f,
                    0.495f to 0.048f,
                    0.515f to 0.012f
                ),
                creaseRow = 3,
                plateRecess = true
            ),
            PLASTIC_CHARCOAL
        )
        addRearDetails(c, extraDecals)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.18f, cPillarSpanTop = 0.11f)

        return CarBlueprint(
            style = CarBodyStyle.CORSA_WIND,
            wheelStyle = WheelStyle.RACING_ALLOY,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yMidRoof + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.68f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        // Wide lower radiator cooling slot inside matte-charcoal bumper
        c.addTrim(
            hull.buildFrontCurveStrip(-0.46f, 0.46f, 0.270f, 0.358f, 0.046f, 0.072f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addTrim(
            hull.buildFrontCurveStrip(-0.44f, 0.44f, 0.308f, 0.324f, 0.070f, 0.072f, steps = 8),
            PLASTIC_CHARCOAL
        )

        // Signature Corsa Wind oval/rounded-trapezoid black grille + horizontal bar + gold Chevy bowtie
        val badgeZ = hull.frontBumperZ(0f, 0.036f)
        c.addTrim(
            hull.buildFrontCurveStrip(-0.300f, 0.300f, 0.542f, 0.606f, 0.028f, 0.014f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addTrim(
            hull.buildFrontCurveStrip(-0.290f, 0.290f, 0.568f, 0.586f, 0.030f, 0.028f, steps = 8),
            PLASTIC_CHARCOAL
        )
        c.addChrome(MeshBuilder.createBox(0.095f, 0.032f, 0.022f), UnifiedHatchHull.CHROME, ty = 0.577f, tz = badgeZ + 0.002f)
        c.addBody(MeshBuilder.createBox(0.076f, 0.020f, 0.026f), GOLD_CHEVY, ty = 0.577f, tz = badgeZ + 0.005f)
        c.addChrome(MeshBuilder.createBox(0.036f, 0.044f, 0.024f), UnifiedHatchHull.CHROME, ty = 0.577f, tz = badgeZ + 0.002f)
        c.addBody(MeshBuilder.createBox(0.024f, 0.032f, 0.028f), GOLD_CHEVY, ty = 0.577f, tz = badgeZ + 0.005f)

        // Flush rounded almond Corsa headlights with outer amber turn signals
        for (side in floatArrayOf(-1f, 1f)) {
            fun shape(cu: Float, cv: Float): Pair<Float, Float> {
                val xnAbs = 0.42f + 0.56f * cu
                val hT = 0.26f * (0.42f + 0.58f * sin(cu.pow(0.76f) * PI.toFloat()))
                val tFront = 0.986f - 0.018f * cu
                return xnAbs to (tFront - hT * cv)
            }
            c.addTrim(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.05f, liftY = 0.002f, liftZ = 0.003f, shapeFn = ::shape), UnifiedHatchHull.GRILLE_DARK)
            c.addHead(hull.addHoodLampPatch(side, 0.04f, 0.72f, 0.08f, 0.94f, scale = 0.99f, liftY = 0.006f, liftZ = 0.008f, shapeFn = ::shape), UnifiedHatchHull.HEAD_CREAM)
            c.addAmber(hull.addHoodLampPatch(side, 0.70f, 0.96f, 0.12f, 0.90f, uSteps = 4, vSteps = 3, scale = 0.98f, liftY = 0.008f, liftZ = 0.011f, shapeFn = ::shape), UnifiedHatchHull.HEAD_AMBER)
            c.addClearLens(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.00f, liftY = 0.012f, liftZ = 0.015f, shapeFn = ::shape), 0xFFEEF6FF.toInt())
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        // Lower dark shadow valance under rear bumper
        hull.addRearLowerValance(c, yBot = 0.220f, yTop = 0.264f, dzBot = -0.038f, dzTop = 0.022f)

        // Tailgate shut lines hugging the rounded Corsa hatch
        hull.addRearHatchShutLines(
            c, rearHatchProf, topNarrow = REAR_TOP_NARROW,
            sideXn = 0.62f, yBottom = 0.506f, yTop = 0.908f,
            extraHorizYs = floatArrayOf(0.755f)
        )

        // Surface-locked iconic Corsa Wind tall rounded corner taillights flanking the hatch
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.545f, xOuter = 0.770f,
                    yBot = 0.625f, yTop = 0.910f,
                    outOff = 0.005f, domePeak = 0.014f, curveTuckOuter = 0.068f, wrapOuterZ = 0.020f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            // Lower ruby brake/tail section
            c.addTail(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.558f, xOuter = 0.756f,
                    yBot = 0.638f, yTop = 0.806f,
                    outOff = 0.010f, domePeak = 0.014f, curveTuckOuter = 0.044f, wrapOuterZ = 0.020f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            // Thin middle clear reverse band
            c.addChrome(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.562f, xOuter = 0.735f,
                    yBot = 0.804f, yTop = 0.838f,
                    outOff = 0.013f, domePeak = 0.009f, curveTuckOuter = 0.028f, uSteps = 5, vSteps = 2
                ),
                UnifiedHatchHull.REV_CLEAR
            )
            // Upper rounded amber turn signal lobe
            c.addAmber(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.564f, xOuter = 0.720f,
                    yBot = 0.838f, yTop = 0.900f,
                    outOff = 0.014f, domePeak = 0.010f, curveTuckOuter = 0.036f, uSteps = 5, vSteps = 3
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            // Glossy clear outer lens cover
            c.addClearLens(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.552f, xOuter = 0.764f,
                    yBot = 0.632f, yTop = 0.904f,
                    outOff = 0.019f, domePeak = 0.016f, curveTuckOuter = 0.064f, wrapOuterZ = 0.020f
                ),
                0xFFFFE6E6.toInt()
            )
        }

        // Centered rear Chevrolet bowtie emblem mounted straight on the hatch curve
        val badgePt = hull.rearHatchPoint(rearHatchProf, 0f, 0.818f, REAR_TOP_NARROW)
        c.addChrome(MeshBuilder.createBox(0.080f, 0.026f, 0.018f), UnifiedHatchHull.CHROME, ty = badgePt[1], tz = badgePt[2] - 0.008f)
        c.addBody(MeshBuilder.createBox(0.064f, 0.016f, 0.022f), GOLD_CHEVY, ty = badgePt[1], tz = badgePt[2] - 0.011f)
        c.addChrome(MeshBuilder.createBox(0.030f, 0.038f, 0.020f), UnifiedHatchHull.CHROME, ty = badgePt[1], tz = badgePt[2] - 0.008f)
        c.addBody(MeshBuilder.createBox(0.020f, 0.028f, 0.024f), GOLD_CHEVY, ty = badgePt[1], tz = badgePt[2] - 0.011f)

        // Small black hatch lock cylinder below emblem
        val lockPt = hull.rearHatchPoint(rearHatchProf, 0f, 0.720f, REAR_TOP_NARROW)
        c.addTrim(
            MeshBuilder.createCylinder(0.016f, 0.016f, 0.018f, 10),
            UnifiedHatchHull.DARK_TRIM,
            ty = lockPt[1], tz = lockPt[2] - 0.008f, rx = PI.toFloat() * 0.5f
        )

        hull.addRearWiperAndThirdBrake(c, hasWiper = true, wiperAngle = -0.04f, wiperLen = 0.28f, wiperX = -0.05f, hasThirdBrake = true, thirdBrakeW = 0.26f)

        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.365f, plateZ = hull.rearBumperZ(0f, 0.058f) - 0.008f,
            exhaustX = -0.45f, exhaustY = 0.215f, exhaustRadius = 0.026f
        )
    }
}
