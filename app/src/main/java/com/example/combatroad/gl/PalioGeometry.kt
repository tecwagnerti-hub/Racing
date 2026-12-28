package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only unified-hull rebuild of the Fiat Palio G1 5-door hatchback
 * matching the orange 4-view reference sheet (Giugiaro rising-beltline wedge,
 * slim horizontal twin grille with 5 slanted silver Fiat bars, horizontal
 * trapezoidal headlamps, full-width black bumper rub strips, lower grille with
 * round corner fog lights, body-colored handles & side moldings, curved high
 * teardrop vertical ruby taillights flanking the rear hatch glass).
 * Interior is intentionally empty behind glossy opaque smoked ("enfume") glass.
 */
object PalioGeometry {

    private fun buildParams(bodyCol: Int) = HatchHullParams(
        frontAxleZ = 1.25f,
        rearAxleZ = -1.23f,
        wheelRadius = 0.335f,
        wheelWidth = 0.220f,
        wheelTrackX = 0.765f,
        archClearance = 0.044f,

        zFront = 1.88f,
        zRear = -1.84f,
        zCowl = 0.80f,
        zMidBelt = -0.34f,

        yRocker = 0.225f,
        yNoseTop = 0.655f,
        yBeltFront = 0.875f,
        yBeltMid = 0.905f,
        yBeltRear = 0.965f,
        yBumperTopFront = 0.625f,
        yBumperTopRear = 0.515f,

        archCornerWFront = 0.822f,
        archCornerWRear = 0.826f,
        noseEdgeW = 0.695f,
        tailEdgeW = 0.710f,
        bellyMid = 0.026f,
        rearHip = 0.014f,

        flankBulgePeak = 0.032f,
        flankSillTuck = 0.020f,
        flankBeltTuck = 0.032f,

        bumperPower = 2.55f,
        noseSlopeExp = 2.10f,
        hoodCrown = 0.032f,
        hoodCenterFullness = 0.008f,
        hoodCenterEase = 0.52f,

        zFrontBot = 0.80f, yFrontBot = 0.875f, wFrontBot = 0.794f,
        zFrontTop = 0.20f, yFrontTop = 1.365f, wFrontTop = 0.654f,
        zMidRoof = -0.56f, yMidRoof = 1.402f, wMidRoof = 0.665f,
        zRearTop = -1.40f, yRearTop = 1.340f, wRearTop = 0.625f,
        zRearBot = -1.72f, yRearBot = 0.965f, wRearBot = 0.742f,
        roofCrownY = 0.032f, wsCrownZ = 0.044f, rgCrownZ = 0.030f,

        isFourDoor = true,
        frontDoorSeamZ = 0.68f,
        midDoorSeamZ = -0.22f,
        rearDoorSeamZ = -1.00f,
        bPillarZ = -0.24f,
        handleY = 0.755f,
        handleFrontZ = -0.04f,
        handleRearZ = -0.82f,
        mirrorZ = 0.62f,
        mirrorY = 0.918f,
        archFlare = 0.019f,
        archLipWidth = 0.038f,
        archUseDarkTrim = false,
        rubStripY = 0.470f,
        rubStripH = 0.042f,
        rubStripDepth = 0.012f,
        rubStripCol = bodyCol,
        bodyHandles = true,
        bodyMirrors = true
    )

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
        val params = buildParams(p)
        val hull = UnifiedHatchHull(params)
        val c = hull.createCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            glassParts, clearLensParts, p
        )

        hull.addSealedUnderbodyAndWheelWells(c)
        hull.addFlanksAndArches(c, p)
        hull.addHoodAndCowl(c, p, apronDropToY = 0.515f)

        // Smooth body-colored wraparound front bumper clamped strictly to front arch edge
        c.addBody(
            hull.buildFrontBumperMesh(
                listOf(
                    0.225f to -0.040f,
                    0.270f to 0.028f,
                    0.345f to 0.062f,
                    0.420f to 0.068f,
                    0.472f to 0.056f,
                    0.508f to 0.034f,
                    0.530f to 0.008f
                ),
                creaseRow = 4
            ), p
        )
        addFrontDetails(hull, params, c, p)

        // Rounded Palio G1 hatch (aligned flush to zRearBot glass) & clamped wraparound rear bumper
        c.addBody(
            hull.buildRearHatchMesh(
                rearHatchProf,
                topNarrow = REAR_TOP_NARROW,
                creaseRow = 2
            ), p
        )
        c.addBody(
            hull.buildRearBumperMesh(
                listOf(
                    0.225f to -0.040f,
                    0.275f to 0.038f,
                    0.360f to 0.074f,
                    0.445f to 0.076f,
                    0.495f to 0.046f,
                    0.515f to 0.012f
                ),
                creaseRow = 3,
                plateRecess = true
            ), p
        )
        addRearDetails(hull, params, c, extraDecals)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.16f, cPillarSpanTop = 0.10f)

        return CarBlueprint(
            style = CarBodyStyle.PALIO_BR,
            wheelStyle = WheelStyle.RACING_ALLOY,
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

    private fun addFrontDetails(hull: UnifiedHatchHull, params: HatchHullParams, c: CarMeshCollector, bodyCol: Int) {
        val rubCol = 0xFF1A1E26.toInt()
        val wArch = params.archCornerWFront

        // Crisp full-width black front bumper rub strip
        c.addTrim(
            hull.buildFrontCurveStrip(-wArch * 0.96f, wArch * 0.96f, 0.442f, 0.478f, 0.068f, 0.060f, steps = 12),
            rubCol
        )

        // Wide lower grille opening + horizontal slats + round outer fog lights
        c.addTrim(
            hull.buildFrontCurveStrip(-0.56f, 0.56f, 0.265f, 0.358f, 0.044f, 0.068f, steps = 10),
            UnifiedHatchHull.GRILLE_DARK
        )
        for (sy in floatArrayOf(0.292f, 0.324f)) {
            c.addTrim(
                hull.buildFrontCurveStrip(-0.46f, 0.46f, sy - 0.006f, sy + 0.006f, 0.066f, 0.068f, steps = 8),
                rubCol
            )
        }
        for (side in floatArrayOf(-1f, 1f)) {
            val fx = side * 0.515f
            val fz = hull.frontBumperZ(fx / wArch, 0.060f)
            c.addTrim(
                MeshBuilder.createCylinder(0.040f, 0.040f, 0.030f, 12),
                UnifiedHatchHull.GRILLE_DARK,
                tx = fx, ty = 0.308f, tz = fz, rx = PI.toFloat() * 0.5f, ry = side * 0.18f
            )
            c.addHead(
                MeshBuilder.createCylinder(0.028f, 0.028f, 0.034f, 12),
                UnifiedHatchHull.HEAD_CREAM,
                tx = fx, ty = 0.308f, tz = fz + 0.004f, rx = PI.toFloat() * 0.5f, ry = side * 0.18f
            )
        }

        // Signature Palio G1 slender twin grille + 5 slanted silver Fiat bars emblem
        c.addTrim(
            hull.buildFrontCurveStrip(-0.340f, 0.340f, 0.542f, 0.618f, 0.024f, 0.012f, steps = 8),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addBody(
            hull.buildFrontCurveStrip(-0.33f, 0.33f, 0.576f, 0.592f, 0.026f, 0.024f, steps = 6),
            bodyCol
        )
        val badgeZ = hull.frontBumperZ(0f, 0.028f)
        c.addTrim(MeshBuilder.createBox(0.140f, 0.068f, 0.022f), UnifiedHatchHull.DARK_TRIM, ty = 0.580f, tz = badgeZ - 0.002f)
        for (i in -2..2) {
            c.addChrome(
                MeshBuilder.createBox(0.014f, 0.046f, 0.020f),
                UnifiedHatchHull.CHROME,
                tx = i * 0.024f, ty = 0.580f, tz = badgeZ + 0.006f, rz = -0.32f
            )
        }

        // Horizontal rounded-trapezoidal Palio headlamps + subtle amber outer corners
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.355f, xOuter = 0.745f,
                    yBot = 0.532f, yTop = 0.624f, dzBot = 0.024f, dzTop = 0.014f,
                    topSlopeInner = -0.008f, topSlopeOuter = 0.004f, outOff = 0.004f
                ),
                UnifiedHatchHull.GRILLE_DARK
            )
            c.addHead(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.366f, xOuter = 0.655f,
                    yBot = 0.542f, yTop = 0.614f, dzBot = 0.026f, dzTop = 0.016f,
                    topSlopeInner = -0.006f, topSlopeOuter = 0.003f, outOff = 0.009f
                ),
                0xFFF5F7FA.toInt()
            )
            c.addAmber(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.658f, xOuter = 0.736f,
                    yBot = 0.542f, yTop = 0.612f, dzBot = 0.024f, dzTop = 0.014f,
                    outOff = 0.009f
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            c.addClearLens(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.362f, xOuter = 0.738f,
                    yBot = 0.540f, yTop = 0.618f, dzBot = 0.029f, dzTop = 0.019f,
                    topSlopeInner = -0.006f, topSlopeOuter = 0.003f, outOff = 0.014f
                ),
                0xFFEEF6FF.toInt()
            )
        }
    }

    private val rearHatchProf = listOf(
        0.500f to 0.032f,
        0.595f to 0.068f,
        0.715f to 0.074f,
        0.840f to 0.034f,
        0.965f to -0.088f
    )
    private const val REAR_TOP_NARROW = 0.084f

    private fun addRearDetails(
        hull: UnifiedHatchHull,
        params: HatchHullParams,
        c: CarMeshCollector,
        extraDecals: MutableList<Pair<Int, MeshData>>
    ) {
        val rubCol = 0xFF1A1E26.toInt()
        val wArch = params.archCornerWRear

        // Full-width black rear bumper rub strip + tucked lower diffuser lip
        c.addTrim(
            hull.buildRearCurveStrip(-wArch * 0.96f, wArch * 0.96f, 0.452f, 0.488f, 0.074f, 0.058f, steps = 12),
            rubCol
        )
        hull.addRearLowerValance(c, yBot = 0.225f, yTop = 0.268f, dzBot = -0.032f, dzTop = 0.022f)

        // Crisp tailgate shut lines hugging the Palio curved hatch
        hull.addRearHatchShutLines(
            c, rearHatchProf, topNarrow = REAR_TOP_NARROW,
            sideXn = 0.62f, yBottom = 0.512f, yTop = 0.942f,
            extraHorizYs = floatArrayOf(0.840f)
        )

        // Iconic Palio G1 curved high teardrop vertical ruby taillights flanking the rear glass
        for (side in floatArrayOf(-1f, 1f)) {
            // Lower hatch/quarter rounded teardrop base locked to exact hatch curvature
            c.addTrim(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.545f, xOuter = 0.768f,
                    yBot = 0.720f, yTop = 0.962f,
                    outOff = 0.005f, domePeak = 0.014f, curveTuckOuter = 0.055f, wrapOuterZ = 0.020f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.558f, xOuter = 0.754f,
                    yBot = 0.732f, yTop = 0.950f,
                    outOff = 0.010f, domePeak = 0.014f, curveTuckOuter = 0.050f, wrapOuterZ = 0.020f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            // Upper amber & clear reverse wedge rising seamlessly up alongside rear glass
            c.addTrim(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0f, v1 = 0.68f,
                    widthBot = 0.165f, widthTop = 0.088f,
                    yStart = 0.925f, yEnd = 1.245f, outOff = 0.012f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.02f, v1 = 0.34f, u0 = 0.06f, u1 = 0.94f,
                    widthBot = 0.155f, widthTop = 0.082f,
                    yStart = 0.928f, yEnd = 1.240f, outOff = 0.017f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            c.addAmber(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.34f, v1 = 0.56f, u0 = 0.10f, u1 = 0.90f,
                    widthBot = 0.145f, widthTop = 0.078f,
                    yStart = 0.928f, yEnd = 1.240f, outOff = 0.018f
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            c.addChrome(
                hull.buildRearPillarLampPatch(
                    side, v0 = 0.54f, v1 = 0.65f, u0 = 0.14f, u1 = 0.86f,
                    widthBot = 0.135f, widthTop = 0.076f,
                    yStart = 0.928f, yEnd = 1.240f, outOff = 0.019f
                ),
                UnifiedHatchHull.REV_CLEAR
            )
            c.addClearLens(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.550f, xOuter = 0.760f,
                    yBot = 0.726f, yTop = 0.956f,
                    outOff = 0.018f, domePeak = 0.016f, curveTuckOuter = 0.052f, wrapOuterZ = 0.020f
                ),
                0xFFFFE6E6.toInt()
            )
        }

        // Small silver Fiat badge on left side of hatch + black lock cylinder near bottom center
        val badgePt = hull.rearHatchPoint(rearHatchProf, -0.44f, 0.840f, REAR_TOP_NARROW)
        c.addChrome(
            MeshBuilder.createBox(0.088f, 0.024f, 0.016f),
            UnifiedHatchHull.CHROME,
            tx = badgePt[0], ty = badgePt[1], tz = badgePt[2] - 0.008f
        )
        val lockPt = hull.rearHatchPoint(rearHatchProf, 0f, 0.585f, REAR_TOP_NARROW)
        c.addTrim(
            MeshBuilder.createCylinder(0.018f, 0.018f, 0.018f, 10),
            UnifiedHatchHull.DARK_TRIM,
            ty = lockPt[1], tz = lockPt[2] - 0.008f, rx = PI.toFloat() * 0.5f
        )

        hull.addRearWiperAndThirdBrake(c, hasWiper = true, wiperAngle = -0.04f, wiperLen = 0.30f, wiperX = -0.05f, hasThirdBrake = true)

        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.365f, plateZ = hull.rearBumperZ(0f, 0.056f) - 0.008f,
            exhaustX = -0.45f, exhaustY = 0.215f, exhaustRadius = 0.026f
        )
    }
}
