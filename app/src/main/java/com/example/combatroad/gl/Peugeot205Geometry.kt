package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only unified-hull rebuild of the classic Peugeot 205 3-door hatchback
 * matching the red 4-view reference sheet (straight sloped hood, rectangular headlamps
 * with amber outer corners, 3-slat horizontal grille with chrome lion emblem, matte
 * black arch flares & side molding strips, lower square fog lights, dual C-pillar
 * louvered vents, full-width dark ribbed rear panel & square corner taillights).
 * Interior is intentionally empty behind glossy opaque smoked ("enfume") glass.
 */
object Peugeot205Geometry {

    private val params = HatchHullParams(
        frontAxleZ = 1.24f,
        rearAxleZ = -1.21f,
        wheelRadius = 0.325f,
        wheelWidth = 0.215f,
        wheelTrackX = 0.750f,
        archClearance = 0.044f,

        zFront = 1.80f,
        zRear = -1.78f,
        zCowl = 0.76f,
        zMidBelt = -0.30f,

        yRocker = 0.220f,
        yNoseTop = 0.680f,
        yBeltFront = 0.870f,
        yBeltMid = 0.875f,
        yBeltRear = 0.895f,
        yBumperTopFront = 0.645f,
        yBumperTopRear = 0.505f,

        archCornerWFront = 0.818f,
        archCornerWRear = 0.818f,
        noseEdgeW = 0.765f,
        tailEdgeW = 0.770f,
        bellyMid = 0.012f,
        rearHip = 0.008f,

        flankBulgePeak = 0.020f,
        flankSillTuck = 0.018f,
        flankBeltTuck = 0.026f,

        // Crisper 80s hatchback corners while strictly clamped inside arch boundaries
        bumperPower = 3.30f,
        noseSlopeExp = 1.38f,
        hoodCrown = 0.018f,
        hoodCenterFullness = 0.004f,
        hoodCenterEase = 0.45f,

        zFrontBot = 0.76f, yFrontBot = 0.870f, wFrontBot = 0.790f,
        zFrontTop = 0.22f, yFrontTop = 1.345f, wFrontTop = 0.658f,
        zMidRoof = -0.50f, yMidRoof = 1.365f, wMidRoof = 0.665f,
        zRearTop = -1.36f, yRearTop = 1.325f, wRearTop = 0.635f,
        zRearBot = -1.68f, yRearBot = 0.895f, wRearBot = 0.745f,
        roofCrownY = 0.024f, wsCrownZ = 0.028f, rgCrownZ = 0.020f,

        isFourDoor = false,
        frontDoorSeamZ = 0.64f,
        midDoorSeamZ = -0.44f,
        bPillarZ = -0.42f,
        handleY = 0.725f,
        handleFrontZ = -0.28f,
        mirrorZ = 0.60f,
        mirrorY = 0.905f,
        archFlare = 0.026f,
        archLipWidth = 0.044f,
        archUseDarkTrim = true,
        rubStripY = 0.440f,
        rubStripH = 0.072f,
        rubStripDepth = 0.018f,
        rubStripCol = 0xFF1A1E26.toInt(),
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
        hull.addHoodAndCowl(c, p, apronDropToY = 0.495f)

        // Crisp 80s wraparound front bumper with lower valance & square fog lights
        c.addBody(
            hull.buildFrontBumperMesh(
                listOf(
                    0.220f to -0.020f,
                    0.265f to 0.028f,
                    0.355f to 0.042f,
                    0.415f to 0.068f,
                    0.478f to 0.070f,
                    0.505f to 0.026f
                ),
                creaseRow = 3
            ), p
        )
        addFrontDetails(c)

        // Flat upright classic Peugeot 205 hatch (top aligned flush to zRearBot) & crisp rear bumper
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
                    0.220f to -0.020f,
                    0.275f to 0.038f,
                    0.365f to 0.066f,
                    0.460f to 0.070f,
                    0.505f to 0.026f
                ),
                creaseRow = 3,
                plateRecess = true
            ), p
        )
        addRearDetails(c, extraDecals)
        addCPillarVents(c)

        hull.addSmokedGreenhouseGlass(c)
        hull.addRoofAndPillars(c, p, cPillarSpanBot = 0.20f, cPillarSpanTop = 0.13f)

        return CarBlueprint(
            style = CarBodyStyle.PEUGEOT_206,
            wheelStyle = WheelStyle.OZ_RALLY_WHITE,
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
        val trimBlack = 0xFF1A1E26.toInt()
        val wArch = params.archCornerWFront

        // Iconic matte black upper bumper band wrapping tightly corner-to-corner
        c.addTrim(
            hull.buildFrontCurveStrip(-wArch * 0.98f, wArch * 0.98f, 0.415f, 0.486f, 0.072f, 0.072f, steps = 12),
            trimBlack
        )

        // Recessed lower cooling intake slot between square fog lamps
        c.addTrim(
            hull.buildFrontCurveStrip(-0.36f, 0.36f, 0.295f, 0.355f, 0.044f, 0.048f, steps = 8),
            UnifiedHatchHull.GRILLE_DARK
        )
        c.addTrim(
            hull.buildFrontCurveStrip(-0.35f, 0.35f, 0.320f, 0.332f, 0.049f, 0.050f, steps = 8),
            trimBlack
        )

        // Signature square white fog lights recessed in outer lower red valance
        for (side in floatArrayOf(-1f, 1f)) {
            val x0 = if (side > 0f) 0.435f else -0.585f
            val x1 = if (side > 0f) 0.585f else -0.435f
            c.addTrim(
                hull.buildFrontCurveStrip(x0 - 0.012f, x1 + 0.012f, 0.278f, 0.358f, 0.040f, 0.044f, steps = 4),
                UnifiedHatchHull.GRILLE_DARK
            )
            c.addHead(
                hull.buildFrontCurveStrip(x0, x1, 0.289f, 0.347f, 0.045f, 0.049f, steps = 4),
                0xFFF1F5F9.toInt()
            )
            c.addClearLens(
                hull.buildFrontCurveStrip(x0, x1, 0.289f, 0.347f, 0.048f, 0.052f, steps = 4),
                0xFFEEF6FF.toInt()
            )
        }

        // Classic Peugeot 205 narrow 3-slat horizontal grille + central chrome lion emblem
        c.addTrim(
            hull.buildFrontCurveStrip(-0.355f, 0.355f, 0.522f, 0.638f, 0.022f, 0.016f, steps = 8),
            UnifiedHatchHull.GRILLE_DARK
        )
        for (sy in floatArrayOf(0.546f, 0.580f, 0.614f)) {
            c.addTrim(
                hull.buildFrontCurveStrip(-0.345f, 0.345f, sy - 0.008f, sy + 0.008f, 0.028f, 0.026f, steps = 8),
                0xFF282E38.toInt()
            )
        }
        val emblemZ = hull.frontBumperZ(0f, 0.032f)
        c.addTrim(MeshBuilder.createBox(0.115f, 0.104f, 0.022f), UnifiedHatchHull.GRILLE_DARK, ty = 0.580f, tz = emblemZ - 0.002f)
        c.addChrome(MeshBuilder.createBox(0.068f, 0.072f, 0.022f), UnifiedHatchHull.CHROME, ty = 0.580f, tz = emblemZ + 0.006f)

        // Classic rectangular Peugeot 205 headlights with vertical outer amber turn signals
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.365f, xOuter = 0.745f,
                    yBot = 0.518f, yTop = 0.640f, dzBot = 0.020f, dzTop = 0.014f,
                    outOff = 0.003f
                ),
                UnifiedHatchHull.GRILLE_DARK
            )
            // Main rectangular clear reflector
            c.addHead(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.376f, xOuter = 0.635f,
                    yBot = 0.526f, yTop = 0.630f, dzBot = 0.022f, dzTop = 0.016f,
                    outOff = 0.008f
                ),
                0xFFF5F7FA.toInt()
            )
            // Crisp vertical amber corner blinker
            c.addAmber(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.640f, xOuter = 0.735f,
                    yBot = 0.526f, yTop = 0.630f, dzBot = 0.020f, dzTop = 0.014f,
                    outOff = 0.008f
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            c.addClearLens(
                hull.buildFrontFasciaLampPatch(
                    side, xInner = 0.372f, xOuter = 0.738f,
                    yBot = 0.524f, yTop = 0.632f, dzBot = 0.025f, dzTop = 0.019f,
                    outOff = 0.013f
                ),
                0xFFEEF6FF.toInt()
            )
        }
    }

    private fun addCPillarVents(c: CarMeshCollector) {
        // Signature Peugeot 205 dual black louvered vent trim sitting flush on the slimmed C-pillar
        for (side in floatArrayOf(-1f, 1f)) {
            val t = 0.28f
            val vy = (params.yRearBot - 0.008f) + (params.yRearTop + 0.010f - (params.yRearBot - 0.008f)) * t
            val zOuter = hull.rearGreenhouseZ(t, 1f) + 0.018f * (1f - 0.25f * t)
            val span = 0.20f + (0.13f - 0.20f) * t
            val vz = zOuter + span * 0.50f
            val vx = side * (hull.beltWAtZ(vz) + (hull.roofWAtZ(vz) - hull.beltWAtZ(vz)) * t - 0.001f)
            c.addTrim(
                MeshBuilder.createTaperedBox(0.018f, 0.088f, span * 0.86f, 0.85f, 0.88f),
                0xFF1A1E26.toInt(),
                tx = vx, ty = vy, tz = vz, rx = 0.08f
            )
            c.addTrim(
                MeshBuilder.createBox(0.022f, 0.014f, span * 0.78f),
                UnifiedHatchHull.GRILLE_DARK,
                tx = vx + side * 0.002f, ty = vy, tz = vz, rx = 0.08f
            )
        }
    }

    private val rearHatchProf = listOf(
        0.495f to 0.030f,
        0.575f to 0.058f,
        0.705f to 0.062f,
        0.825f to 0.024f,
        0.895f to -0.078f
    )
    private const val REAR_TOP_NARROW = 0.068f

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val trimBlack = 0xFF1A1E26.toInt()
        val wArch = params.archCornerWRear

        // Subtle classic Peugeot 205 black roof edge spoiler lip
        c.addTrim(
            MeshBuilder.createTaperedBox(params.wRearTop * 1.98f, 0.034f, 0.11f, 0.94f, 0.85f),
            trimBlack,
            ty = params.yRearTop + 0.008f, tz = params.zRearTop - 0.048f, rx = -0.10f
        )

        // Tailgate shut lines hugging the upright 205 hatch
        hull.addRearHatchShutLines(
            c, rearHatchProf, topNarrow = REAR_TOP_NARROW,
            sideXn = 0.65f, yBottom = 0.508f, yTop = 0.880f,
            extraHorizYs = floatArrayOf(0.702f)
        )

        // Signature full-width dark matte horizontally-ribbed panel connecting both taillights
        c.addTrim(
            hull.buildRearLampOnHatch(
                1f, rearHatchProf, REAR_TOP_NARROW,
                xInner = 0f, xOuter = 0.548f,
                yBot = 0.556f, yTop = 0.696f, outOff = 0.004f, domePeak = 0.0f
            ),
            trimBlack
        )
        c.addTrim(
            hull.buildRearLampOnHatch(
                -1f, rearHatchProf, REAR_TOP_NARROW,
                xInner = 0f, xOuter = 0.548f,
                yBot = 0.556f, yTop = 0.696f, outOff = 0.004f, domePeak = 0.0f
            ),
            trimBlack
        )
        for (gy in floatArrayOf(0.578f, 0.606f, 0.634f, 0.662f)) {
            c.addTrim(
                hull.buildRearCurveStrip(-0.540f, 0.540f, gy - 0.005f, gy + 0.005f, hull.sampleProfileDz(rearHatchProf, gy) + 0.008f, hull.sampleProfileDz(rearHatchProf, gy) + 0.008f, steps = 10),
                UnifiedHatchHull.GRILLE_DARK
            )
        }
        // Central round black tailgate lock button
        val lockPt = hull.rearHatchPoint(rearHatchProf, 0f, 0.626f, REAR_TOP_NARROW)
        c.addTrim(
            MeshBuilder.createCylinder(0.022f, 0.022f, 0.022f, 12),
            UnifiedHatchHull.GRILLE_DARK,
            ty = lockPt[1], tz = lockPt[2] - 0.008f, rx = PI.toFloat() * 0.5f
        )
        c.addChrome(
            MeshBuilder.createCylinder(0.011f, 0.011f, 0.024f, 10),
            0xFF64748B.toInt(),
            ty = lockPt[1], tz = lockPt[2] - 0.010f, rx = PI.toFloat() * 0.5f
        )

        // Full-width black rear bumper molding strip & dark lower valance
        c.addTrim(
            hull.buildRearCurveStrip(-wArch * 0.98f, wArch * 0.98f, 0.422f, 0.488f, 0.072f, 0.072f, steps = 12),
            trimBlack
        )
        hull.addRearLowerValance(c, yBot = 0.220f, yTop = 0.264f, dzBot = -0.022f, dzTop = 0.028f)

        // Twin rectangular lower bumper rear fog / reflector lenses flanking the plate recess
        for (side in floatArrayOf(-1f, 1f)) {
            val x0 = if (side > 0f) 0.34f else -0.50f
            val x1 = if (side > 0f) 0.50f else -0.34f
            c.addTrim(
                hull.buildRearCurveStrip(x0 - 0.01f, x1 + 0.01f, 0.312f, 0.368f, 0.056f, 0.068f, steps = 4),
                UnifiedHatchHull.TAIL_BEZEL
            )
            c.addTail(
                hull.buildRearCurveStrip(x0, x1, 0.320f, 0.360f, 0.060f, 0.072f, steps = 4),
                0xFFB91C1C.toInt()
            )
        }

        // Classic Peugeot 205 square corner taillights flush on hatch surface
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.546f, xOuter = 0.752f,
                    yBot = 0.556f, yTop = 0.696f, outOff = 0.005f, domePeak = 0.006f, wrapOuterZ = 0.016f
                ),
                UnifiedHatchHull.TAIL_BEZEL
            )
            // Upper ruby brake band
            c.addTail(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.556f, xOuter = 0.742f,
                    yBot = 0.626f, yTop = 0.688f, outOff = 0.010f, domePeak = 0.006f, wrapOuterZ = 0.016f
                ),
                UnifiedHatchHull.TAIL_RED
            )
            // Lower outer amber turn signal
            c.addAmber(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.644f, xOuter = 0.742f,
                    yBot = 0.564f, yTop = 0.622f, outOff = 0.010f, domePeak = 0.005f, wrapOuterZ = 0.016f
                ),
                UnifiedHatchHull.HEAD_AMBER
            )
            // Lower inner pale reverse lamp
            c.addChrome(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.556f, xOuter = 0.640f,
                    yBot = 0.564f, yTop = 0.622f, outOff = 0.010f, domePeak = 0.005f
                ),
                0xFFDFD6D6.toInt()
            )
            // Glossy outer lens cover
            c.addClearLens(
                hull.buildRearLampOnHatch(
                    side, rearHatchProf, REAR_TOP_NARROW,
                    xInner = 0.552f, xOuter = 0.746f,
                    yBot = 0.562f, yTop = 0.690f, outOff = 0.015f, domePeak = 0.008f, wrapOuterZ = 0.016f
                ),
                0xFFFFEEEE.toInt()
            )
        }

        hull.addRearWiperAndThirdBrake(c, hasWiper = true, wiperAngle = 0.14f, wiperLen = 0.36f, wiperX = 0.08f, hasThirdBrake = false)

        hull.addRearPlateAndExhaust(
            c, extraDecals,
            plateY = 0.345f, plateZ = hull.rearBumperZ(0f, 0.052f) - 0.008f,
            exhaustX = -0.46f, exhaustY = 0.215f, exhaustRadius = 0.032f
        )
    }
}
