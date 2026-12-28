package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Crisp boxy rebuild of the 1981 Ford Corcel II 1.4 Cupê modeled directly from
 * the user's attached amber/gold 4-view reference sheet.
 */
object CorcelIIGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.36f,
        rearAxleZ = -1.28f,
        wheelRadius = 0.335f,
        wheelWidth = 0.245f,
        wheelTrackX = 0.86f,
        archClearance = 0.044f,

        zFront = 2.18f,
        zRear = -2.18f,
        zCowl = 0.72f,

        yRocker = 0.220f,
        yFrontNose = 0.695f,
        yBeltFront = 0.835f,
        yBeltRear = 0.805f,
        yRearTop = 0.745f,

        halfWidth = 0.865f,
        noseHalfW = 0.840f,
        tailHalfW = 0.835f,
        cornerChamferZ = 0.032f,
        flankBulge = 0.014f,
        creaseRatio = 0.74f,

        // Sleek low fastback 2-door coupe greenhouse matching the Corcel II side profile
        zFrontBot = 0.72f, yFrontBot = 0.835f, wFrontBot = 0.795f,
        zFrontTop = 0.16f, yFrontTop = 1.300f, wFrontTop = 0.662f,
        zRearTop = -0.64f, yRearTopRoof = 1.292f, wRearTop = 0.654f,
        zRearBot = -1.42f, yRearBot = 0.818f, wRearBot = 0.778f,
        roofCrownY = 0.012f,
        wsCrownZ = 0.014f,
        rgCrownZ = 0.012f,

        bPillarZ = -0.34f,
        trimIsChrome = true,
        archFlareOut = 0.010f,
        archLipWidth = 0.030f,
        cPillarBotZSpan = 0.16f,
        cPillarTopZSpan = 0.11f,
        mirrorZ = 0.56f,
        mirrorY = 0.870f,
        mirrorChrome = false,
        handleZ = -0.22f,
        handleY = 0.730f,
        handleChrome = true,
        rockerChrome = true
    )

    private val hull = CrispBoxHull(params)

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

        hull.addUnderbodyAndWells(c)
        hull.addFlanksAndArches(c, p)
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.265f, centerRidge = 0.010f)
        hull.addRearDeckAndFascia(c, p, deckStartZ = -1.40f, deckStartY = 0.815f, fasciaBotY = 0.265f)

        // Straight chrome wraparound bumpers with black rubber strip & vertical overriders (batentes)
        hull.addStraightBumper(c, CrispBoxHull.CHROME, isFront = true, yBot = 0.345f, yTop = 0.415f, dzOut = 0.078f, isChrome = true, wrapLen = 0.30f, insertStripCol = CrispBoxHull.RUBBER_BLACK)
        hull.addStraightBumper(c, CrispBoxHull.CHROME, isFront = false, yBot = 0.345f, yTop = 0.415f, dzOut = 0.078f, isChrome = true, wrapLen = 0.30f, insertStripCol = CrispBoxHull.RUBBER_BLACK)
        hull.addBumperOverriders(c, isFront = true, xOffset = 0.44f, yCenter = 0.382f, dzOut = 0.088f, height = 0.148f)
        hull.addBumperOverriders(c, isFront = false, xOffset = 0.44f, yCenter = 0.382f, dzOut = 0.088f, height = 0.148f)

        addFrontDetails(c)
        addRearDetails(c, extraDecals)
        hull.addCrispGreenhouse(c, p)

        return CarBlueprint(
            style = CarBodyStyle.CORCEL,
            wheelStyle = WheelStyle.MUSCLE_5SPOKE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 4.44f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)
        // Wide black horizontal slatted Corcel II grille + blue Ford oval badge
        c.addTrim(MeshBuilder.createBox(0.92f, 0.195f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.548f, tz = zF)
        for (i in -3..3) {
            c.addTrim(MeshBuilder.createBox(0.90f, 0.012f, 0.028f), 0xFF2B3240.toInt(), ty = 0.548f + i * 0.024f, tz = zF + 0.004f)
        }
        // Subtle chrome grille outer border
        c.addChrome(MeshBuilder.createBox(0.94f, 0.014f, 0.026f), CrispBoxHull.CHROME, ty = 0.648f, tz = zF + 0.003f)
        c.addChrome(MeshBuilder.createBox(0.94f, 0.014f, 0.026f), CrispBoxHull.CHROME, ty = 0.448f, tz = zF + 0.003f)
        // Blue Ford oval centered on grille
        c.addChrome(MeshBuilder.createSphere(0.056f, 12, 8), CrispBoxHull.CHROME, ty = 0.548f, tz = zF + 0.020f, sx = 1.45f, sy = 0.68f, sz = 0.30f)
        c.addBody(MeshBuilder.createSphere(0.046f, 12, 8), CrispBoxHull.FORD_BLUE, ty = 0.548f, tz = zF + 0.024f, sx = 1.38f, sy = 0.60f, sz = 0.30f)

        // Large rectangular headlamps with outer orange corner turn-signal lenses
        for (side in floatArrayOf(-1f, 1f)) {
            val zH = hull.frontZAt(0.76f, 0.010f)
            c.addChrome(MeshBuilder.createBox(0.35f, 0.195f, 0.024f), CrispBoxHull.BRUSHED_ALUM, tx = side * 0.635f, ty = 0.548f, tz = zH)
            c.addHead(MeshBuilder.createBox(0.24f, 0.160f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.595f, ty = 0.548f, tz = zH + 0.006f)
            c.addAmber(MeshBuilder.createBox(0.072f, 0.160f, 0.032f), CrispBoxHull.HEAD_AMBER, tx = side * 0.758f, ty = 0.548f, tz = zH + 0.002f)
            c.addClearLens(MeshBuilder.createBox(0.33f, 0.168f, 0.010f), 0xFFEEF6FF.toInt(), tx = side * 0.635f, ty = 0.548f, tz = zH + 0.018f)
        }
        // Subtle lower black front chin valance
        c.addTrim(MeshBuilder.createBox(1.48f, 0.038f, 0.06f), CrispBoxHull.RUBBER_BLACK, ty = 0.258f, tz = zF - 0.015f)
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val zR = hull.rearZAt(0f, 0.006f)
        // Small round chrome trunk lock button centered above plate recess
        c.addChrome(MeshBuilder.createCylinder(0.020f, 0.020f, 0.018f, 12), CrispBoxHull.CHROME, ty = 0.688f, tz = zR - 0.006f, rx = PI.toFloat() * 0.5f)
        // Subtle sculpted rectangular trunk license plate recess backing
        c.addTrim(MeshBuilder.createBox(0.46f, 0.165f, 0.012f), 0xFF000000.toInt().let { CrispBoxHull.DARK_TRIM }, ty = 0.545f, tz = zR + 0.002f)

        // Wide horizontal 3-band Corcel II taillights with dark horizontal dividers
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.70f, 0.008f)
            c.addChrome(MeshBuilder.createBox(0.495f, 0.155f, 0.024f), CrispBoxHull.CHROME, tx = side * 0.555f, ty = 0.550f, tz = tz)
            // Inner clear reverse section
            c.addChrome(MeshBuilder.createBox(0.112f, 0.132f, 0.024f), CrispBoxHull.REV_CLEAR, tx = side * 0.372f, ty = 0.550f, tz = tz - 0.006f)
            // Lower & mid wide ruby-red brake/tail segments
            c.addTail(MeshBuilder.createBox(0.355f, 0.072f, 0.024f), CrispBoxHull.TAIL_RED, tx = side * 0.610f, ty = 0.520f, tz = tz - 0.006f)
            // Upper outer amber turn-signal band
            c.addAmber(MeshBuilder.createBox(0.355f, 0.056f, 0.024f), CrispBoxHull.HEAD_AMBER, tx = side * 0.610f, ty = 0.586f, tz = tz - 0.006f)
            // Crisp dark horizontal divider lines
            for (dy in floatArrayOf(0.518f, 0.554f)) {
                c.addTrim(MeshBuilder.createBox(0.480f, 0.008f, 0.026f), CrispBoxHull.TAIL_DARK, tx = side * 0.555f, ty = dy, tz = tz - 0.010f)
            }
            c.addClearLens(MeshBuilder.createBox(0.480f, 0.138f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.555f, ty = 0.550f, tz = tz - 0.018f)
        }

        hull.addRearPlate(c, extraDecals, y = 0.545f, z = zR - 0.010f)
        hull.addExhaust(c, x = -0.46f, y = 0.228f, zEnd = hull.rearZAt(0.54f, 0.080f), r = 0.030f)
    }
}
