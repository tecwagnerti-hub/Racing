package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only unified-hull rebuild of the Chevrolet Celta 3-door hatchback
 * matching the blue 4-view reference sheet (compact rounded flanks without
 * side rub strips, black mirrors & handles, split-bar horizontal front grille
 * with chrome/gold Chevy bowtie, large rounded pentagon headlamps with amber
 * corners, 3-section lower bumper intake, upright rounded hatch & vertical
 * triangular ruby/amber corner taillights).
 * Interior is intentionally empty behind glossy opaque smoked ("enfume") glass.
 */
object CeltaGeometry {

    private val params = HatchHullParams(
        frontAxleZ = 1.20f,
        rearAxleZ = -1.20f,
        wheelRadius = 0.325f,
        wheelWidth = 0.215f,
        wheelTrackX = 0.750f,
        archClearance = 0.042f,

        zFront = 1.80f,
        zRear = -1.76f,
        zCowl = 0.74f,
        zMidBelt = -0.34f,

        yRocker = 0.220f,
        yNoseTop = 0.635f,
        yBeltFront = 0.865f,
        yBeltMid = 0.885f,
        yBeltRear = 0.945f,
        yBumperTopFront = 0.530f,
        yBumperTopRear = 0.515f,

        archCornerWFront = 0.812f,
        archCornerWRear = 0.816f,
        noseEdgeW = 0.678f,
        tailEdgeW = 0.700f,
        bellyMid = 0.026f,
        rearHip = 0.012f,

        flankBulgePeak = 0.032f,
        flankSillTuck = 0.020f,
        flankBeltTuck = 0.032f,

        bumperPower = 2.48f,
        noseSlopeExp = 2.20f,
        hoodCrown = 0.032f,
        hoodCenterFullness = 0.010f,
        hoodCenterEase = 0.52f,

        zFrontBot = 0.74f, yFrontBot = 0.865f, wFrontBot = 0.785f,
        zFrontTop = 0.16f, yFrontTop = 1.352f, wFrontTop = 0.642f,
        zMidRoof = -0.50f, yMidRoof = 1.388f, wMidRoof = 0.654f,
        zRearTop = -1.30f, yRearTop = 1.330f, wRearTop = 0.616f,
        zRearBot = -1.64f, yRearBot = 0.945f, wRearBot = 0.728f,
        roofCrownY = 0.034f, wsCrownZ = 0.044f, rgCrownZ = 0.034f,

        isFourDoor = false,
        frontDoorSeamZ = 0.62f,
        midDoorSeamZ = -0.44f,
        bPillarZ = -0.42f,
        handleY = 0.735f,
        handleFrontZ = -0.26f,
        mirrorZ = 0.58f,
        mirrorY = 0.905f,
        archFlare = 0.018f,
        archLipWidth = 0.036f,
        archUseDarkTrim = false,
        rubStripY = null,
        bodyHandles = false,
        bodyMirrors = false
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

        // Smooth body-colored wraparound front bumper clamped strictly to front arch edge
        c.addBody(
            hull.buildFrontBumperMesh(
                listOf(
                    0.220f to -0.040f,
                    0.265f to 0.026f,
                    0.340f to 0.060f,
                    0.415f to 0.066f,
                    0.470f to 0.056f,
                    0.505f to 0.032f,
                    0.530f to 0.008f
                ),
                creaseRow = 4
            ), p
        )
        addFrontDetails(c, p)

        // Compact upright rounded hatch (aligned flush to zRearBot) & clamped rear bumper
        c.addBody(
            hull.buildRearHatchMesh(
                rearHatchProf,
                topNarrow = REAR_TOP_NARROW,
                creaseRow = 2,
                pocketBounds = floatArrayOf(0.44f, 0.595f, 0.770f, 0.020f)
            ), p
        )
        c.addBody(
            hull.buildRearBumperMesh(
                listOf(
                    0.220f to -0.040f,
                    0.270f to 0.036f,
                    0.355f to 0.070f,
                    0.440f to 0.072f,
                    0.495f to 0.044f,
                    0.515f to 0.012f
                ),
                creaseRow = 3,
                plateRecess = true
            ), p
        )
        addRearDetails(c, extraDecals)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.19f, cPillarSpanTop = 0.12f)

        return CarBlueprint(
            style = CarBodyStyle.CELTA_BR,
            wheelStyle = WheelStyle.STEELIE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yMidRoof + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.66f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector, bodyCol: Int) {
        val goldCol = 0xFFFACC15.toInt()

        // Signature Celta split horizontal grille bar + chrome/gold Chevrolet bowtie
        val badgeZ = hull.frontBumperZ(0f, 0.032f)
        c.addTrim(
            hull.buildFrontCurveStrip(-0.310f, 0.310f, 0.534f, 0.606f, 0.026f, 0.016f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addBody(
            hull.buildFrontCurveStrip(-0.300f, 0.300f, 0.562f, 0.584f, 0.029f, 0.027f, steps = 8),
            bodyCol
        )
        // Bowtie badge framed in chrome with gold fill
        c.addChrome(MeshBuilder.createCylinder(0.044f, 0.044f, 0.018f, 12), UnifiedHatchHull.CHROME, ty = 0.573f, tz = badgeZ + 0.002f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createBox(0.072f, 0.026f, 0.020f), UnifiedHatchHull.DARK_TRIM, ty = 0.573f, tz = badgeZ + 0.006f)
        c.addBody(MeshBuilder.createBox(0.056f, 0.018f, 0.022f), goldCol, ty = 0.573f, tz = badgeZ + 0.008f)

        // Signature 3-section lower bumper intake: wide center mouth + left/right corner slots
        c.addTrim(
            hull.buildFrontCurveStrip(-0.315f, 0.315f, 0.270f, 0.362f, 0.044f, 0.068f, steps = 8),
            UnifiedHatchHull.GRILLE_DARK
        )
        for (sy in floatArrayOf(0.296f, 0.330f)) {
            c.addTrim(
                hull.buildFrontCurveStrip(-0.305f, 0.305f, sy - 0.006f, sy + 0.006f, 0.068f, 0.068f, steps = 8),
                UnifiedHatchHull.DARK_TRIM
            )
        }
        for (side in floatArrayOf(-1f, 1f)) {
            val x0 = if (side > 0f) 0.405f else -0.640f
            val x1 = if (side > 0f) 0.640f else -0.405f
            c.addTrim(
                hull.buildFrontCurveStrip(x0, x1, 0.280f, 0.365f, 0.046f, 0.064f, steps = 6),
                UnifiedHatchHull.GRILLE_DARK
            )
            c.addBody(
                hull.buildFrontCurveStrip(x0 + 0.01f, x1 - 0.01f, 0.316f, 0.332f, 0.064f, 0.065f, steps = 6),
                bodyCol
            )
        }

        // Large rounded pentagon/teardrop Celta headlamps hugging hood front corners
        for (side in floatArrayOf(-1f, 1f)) {
            fun shape(cu: Float, cv: Float): Pair<Float, Float> {
                val xnAbs = 0.40f + 0.58f * cu
                val hT = 0.28f * (0.48f + 0.52f * sin(cu.pow(0.72f) * PI.toFloat() * 0.90f))
                val tFront = 0.986f - 0.016f * cu
                return xnAbs to (tFront - hT * cv)
            }
            c.addTrim(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.05f, liftY = 0.002f, liftZ = 0.003f, shapeFn = ::shape), UnifiedHatchHull.GRILLE_DARK)
            c.addHead(hull.addHoodLampPatch(side, 0.04f, 0.96f, 0.06f, 0.96f, scale = 0.99f, liftY = 0.006f, liftZ = 0.008f, shapeFn = ::shape), 0xFFF6F9FC.toInt())
            // Distinct inner-lower amber corner signal matching the blue Celta reference
            c.addAmber(hull.addHoodLampPatch(side, 0.05f, 0.34f, 0.08f, 0.56f, uSteps = 4, vSteps = 3, scale = 0.98f, liftY = 0.008f, liftZ = 0.011f, shapeFn = ::shape), UnifiedHatchHull.HEAD_AMBER)
            c.addClearLens(hull.addHoodLampPatch(side, 0f, 1f, 0f, 1f, scale = 1.00f, liftY = 0.012f, liftZ = 0.015f, shapeFn = ::shape), 0xFFEEF6FF.toInt())
        }
    }

    private val rearHatchProf = listOf(
        0.495f to 0.030f,
        0.585f to 0.066f,
        0.710f to 0.072f,
        0.835f to 0.030f,
        0.945f to -0.084f
    )
    private const val REAR_TOP_NARROW = 0.088f

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        // Lower dark valance lip under rear bumper
        hull.addRearLowerValance(c, yBot = 0.220f, yTop = 0.262f, dzBot = -0.034f, dzTop = 0.022f)

        // Tailgate shut lines hugging the curved Celta hatch & pocket brow
        hull.addRearHatchShutLines(
            c, rearHatchProf, topNarrow = REAR_TOP_NARROW,
            sideXn = 0.62f, yBottom = 0.506f, yTop = 0.928f,
            extraHorizYs = floatArrayOf(0.772f)
        )

        // Signature Celta vertical triangular corner taillights (ruby lower/outer + upper amber + clear reverse + glossy clear cover)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.520f, xOuter = 0.772f,
                    yBot = 0.650f, yTop = 0.930f,
                    outOff = 0.004f, domePeak = 0.012f, curveTuckOuter = 0.034f, wrapOuterZ = 0.022f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.532f, xOuter = 0.760f,
                    yBot = 0.662f, yTop = 0.918f,
                    outOff = 0.009f, domePeak = 0.013f, curveTuckOuter = 0.030f, wrapOuterZ = 0.022f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            // Prominent upper amber/orange turn signal oval inside Celta lamp
            c.addAmber(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.558f, xOuter = 0.728f,
                    yBot = 0.790f, yTop = 0.892f,
                    outOff = 0.013f, domePeak = 0.012f, curveTuckOuter = 0.024f, uSteps = 5, vSteps = 3, wrapOuterZ = 0.016f
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            // Compact center clear reverse lens
            c.addChrome(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.576f, xOuter = 0.700f,
                    yBot = 0.740f, yTop = 0.790f,
                    outOff = 0.013f, domePeak = 0.011f, curveTuckOuter = 0.018f, uSteps = 4, vSteps = 2, wrapOuterZ = 0.012f
                ),
                UnifiedHatchHull.REV_CLEAR
            )
            c.addClearLens(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.526f, xOuter = 0.766f,
                    yBot = 0.656f, yTop = 0.924f,
                    outOff = 0.016f, domePeak = 0.014f, curveTuckOuter = 0.032f, wrapOuterZ = 0.022f
                ),
                0xFFFFEAEA.toInt()
            )
        }

        // Small black tailgate lock keyhole with chrome core on right side of hatch matching blue 4-view reference
        val lockPt = hull.rearHatchPoint(rearHatchProf, 0.44f, 0.778f, REAR_TOP_NARROW)
        c.addTrim(
            MeshBuilder.createCylinder(0.016f, 0.016f, 0.016f, 10),
            UnifiedHatchHull.DARK_TRIM,
            tx = lockPt[0], ty = lockPt[1], tz = lockPt[2] - 0.008f, rx = PI.toFloat() * 0.5f
        )
        c.addChrome(
            MeshBuilder.createCylinder(0.009f, 0.009f, 0.018f, 8),
            UnifiedHatchHull.CHROME,
            tx = lockPt[0], ty = lockPt[1], tz = lockPt[2] - 0.010f, rx = PI.toFloat() * 0.5f
        )

        hull.addRearWiperAndThirdBrake(c, hasWiper = true, wiperAngle = -0.05f, wiperLen = 0.27f, wiperX = -0.04f, hasThirdBrake = true, thirdBrakeW = 0.26f)

        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.370f, plateZ = hull.rearBumperZ(0f, 0.054f) - 0.008f,
            exhaustX = -0.45f, exhaustY = 0.215f, exhaustRadius = 0.026f
        )
    }
}
