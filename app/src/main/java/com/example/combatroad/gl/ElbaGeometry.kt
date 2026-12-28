package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Razor-sharp origami-boxy rebuild of the 1987 Fiat Elba 1.3 Perua modeled
 * directly from the user's attached blue 4-view reference sheet.
 */
object ElbaGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.28f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.325f,
        wheelWidth = 0.235f,
        wheelTrackX = 0.82f,
        archClearance = 0.042f,

        zFront = 1.98f,
        zRear = -2.04f,
        zCowl = 0.78f,

        yRocker = 0.220f,
        yFrontNose = 0.675f,
        yBeltFront = 0.855f,
        yBeltRear = 0.865f,
        yRearTop = 0.865f,

        halfWidth = 0.820f,
        noseHalfW = 0.800f,
        tailHalfW = 0.800f,
        cornerChamferZ = 0.026f,
        flankBulge = 0.008f,
        creaseRatio = 0.72f,

        // Tall crisp origami-boxy 3-window Fiat station wagon greenhouse
        zFrontBot = 0.78f, yFrontBot = 0.855f, wFrontBot = 0.778f,
        zFrontTop = 0.28f, yFrontTop = 1.400f, wFrontTop = 0.676f,
        zRearTop = -1.78f, yRearTopRoof = 1.390f, wRearTop = 0.672f,
        zRearBot = -2.01f, yRearBot = 0.865f, wRearBot = 0.776f,
        roofCrownY = 0.008f,
        wsCrownZ = 0.008f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.22f,
        extraMidPillarZ = -0.98f,
        trimIsChrome = false,
        archFlareOut = 0.008f,
        archLipWidth = 0.026f,
        cPillarBotZSpan = 0.12f,
        cPillarTopZSpan = 0.09f,
        mirrorZ = 0.62f,
        mirrorY = 0.895f,
        mirrorChrome = false,
        handleZ = -0.06f,
        handleY = 0.760f,
        handleVerticalSlot = true,
        rubStripY = 0.440f,
        rubStripH = 0.056f,
        rubStripDepth = 0.016f,
        rubStripCol = CrispBoxHull.BUMPER_PLASTIC,
        hasFuelCap = true,
        fuelCapZ = -1.24f,
        fuelCapY = 0.745f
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
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.255f, centerRidge = 0.004f)
        hull.addRearFlatFascia(c, p, yBot = 0.255f, yTop = params.yRearTop, pocketBounds = floatArrayOf(0.32f, 0.505f, 0.675f, 0.020f))

        // Chunky matte-charcoal/black wraparound Fiat Elba bumpers
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = true, yBot = 0.255f, yTop = 0.480f, dzOut = 0.070f, wrapLen = 0.34f)
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = false, yBot = 0.255f, yTop = 0.475f, dzOut = 0.070f, wrapLen = 0.36f)

        addFrontDetails(c)
        addRearDetails(c, extraDecals)
        hull.addCrispGreenhouse(c, p)
        addRoofRackRails(c)

        return CarBlueprint(
            style = CarBodyStyle.ELBA,
            wheelStyle = WheelStyle.TURBO_UNO_ALLOY,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + 0.068f,
            hoodY = params.yBeltFront,
            lengthZ = 4.12f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)
        // Lower bumper intake slots & center license plate recess
        val bZ = hull.frontZAt(0f, 0.072f)
        c.addTrim(MeshBuilder.createBox(0.56f, 0.095f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.395f, tz = bZ)
        c.addTrim(MeshBuilder.createBox(0.92f, 0.036f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.305f, tz = bZ - 0.002f)

        // Crisp rectangular black slatted Fiat grille + diagonal 5-bar chrome Fiat logo
        c.addTrim(MeshBuilder.createBox(0.84f, 0.175f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.575f, tz = zF)
        for (i in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.82f, 0.012f, 0.028f), 0xFF2B3240.toInt(), ty = 0.575f + i * 0.030f, tz = zF + 0.004f)
        }
        for (b in -2..2) {
            c.addChrome(MeshBuilder.createBox(0.018f, 0.088f, 0.020f), CrispBoxHull.CHROME, tx = b * 0.036f, ty = 0.575f, tz = zF + 0.016f, rz = -0.32f)
        }

        // Flush boxy rectangular glass headlamps + outer orange corner turn-signal lenses
        for (side in floatArrayOf(-1f, 1f)) {
            val zH = hull.frontZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.355f, 0.175f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.605f, ty = 0.575f, tz = zH)
            c.addHead(MeshBuilder.createBox(0.240f, 0.150f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.558f, ty = 0.575f, tz = zH + 0.006f)
            c.addAmber(MeshBuilder.createBox(0.082f, 0.150f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.728f, ty = 0.575f, tz = zH + 0.002f)
            c.addClearLens(MeshBuilder.createBox(0.340f, 0.156f, 0.010f), 0xFFEEF6FF.toInt(), tx = side * 0.605f, ty = 0.575f, tz = zH + 0.018f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val zR = hull.rearZAt(0f, 0.006f)

        // Small Fiat badge above plate recess + black tailgate handle bar + right keyhole slot
        c.addChrome(MeshBuilder.createBox(0.044f, 0.038f, 0.016f), CrispBoxHull.CHROME, ty = 0.715f, tz = zR - 0.006f)
        c.addTrim(MeshBuilder.createBox(0.42f, 0.024f, 0.020f), CrispBoxHull.RUBBER_BLACK, ty = 0.680f, tz = zR - 0.006f)
        c.addTrim(MeshBuilder.createBox(0.11f, 0.038f, 0.018f), CrispBoxHull.RUBBER_BLACK, tx = 0.42f, ty = 0.595f, tz = zR - 0.006f)

        // Rear window wiper
        c.addTrim(MeshBuilder.createBox(0.36f, 0.018f, 0.018f), CrispBoxHull.RUBBER_BLACK, tx = 0.14f, ty = 0.905f, tz = params.zRearBot - 0.012f, rz = 0.16f)

        // Iconic boxy vertical stacked Fiat Elba taillights (top amber, slim clear reverse, tall lower red)
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.84f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.185f, 0.285f, 0.030f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.692f, ty = 0.625f, tz = tz)
            c.addAmber(MeshBuilder.createBox(0.165f, 0.072f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.692f, ty = 0.720f, tz = tz - 0.004f)
            c.addChrome(MeshBuilder.createBox(0.165f, 0.052f, 0.034f), CrispBoxHull.REV_CLEAR, tx = side * 0.692f, ty = 0.656f, tz = tz - 0.004f)
            c.addTail(MeshBuilder.createBox(0.165f, 0.130f, 0.034f), CrispBoxHull.TAIL_RED, tx = side * 0.692f, ty = 0.562f, tz = tz - 0.004f)
            c.addClearLens(MeshBuilder.createBox(0.168f, 0.268f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.692f, ty = 0.625f, tz = tz - 0.020f)
        }

        hull.addRearPlate(c, extraDecals, y = 0.585f, z = zR + 0.010f)
        hull.addExhaust(c, x = -0.44f, y = 0.228f, zEnd = hull.rearZAt(0.55f, 0.075f), r = 0.028f)
    }

    private fun addRoofRackRails(c: CarMeshCollector) {
        // Signature twin black longitudinal roof rack rails matching the blue Elba 4-view sheet
        for (side in floatArrayOf(-1f, 1f)) {
            val rx = side * 0.545f
            val ry = params.yFrontTop + 0.062f
            val rLen = 1.62f
            val rz = -0.78f
            c.addTrim(MeshBuilder.createBox(0.032f, 0.026f, rLen), CrispBoxHull.RUBBER_BLACK, tx = rx, ty = ry, tz = rz)
            for (fz in floatArrayOf(-1.52f, -0.78f, -0.04f)) {
                c.addTrim(MeshBuilder.createBox(0.036f, 0.056f, 0.062f), CrispBoxHull.RUBBER_BLACK, tx = rx, ty = ry - 0.028f, tz = fz)
            }
        }
    }
}
