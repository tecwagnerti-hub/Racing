package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Razor-sharp origami-boxy rebuild of the 1988 Fiat Prêmio 1.3 Sedã modeled
 * directly from the user's attached red 4-view reference sheet.
 */
object PremioGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.28f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.325f,
        wheelWidth = 0.235f,
        wheelTrackX = 0.82f,
        archClearance = 0.042f,

        zFront = 1.98f,
        zRear = -2.06f,
        zCowl = 0.78f,

        yRocker = 0.220f,
        yFrontNose = 0.675f,
        yBeltFront = 0.855f,
        yBeltRear = 0.875f,
        yRearTop = 0.855f,

        halfWidth = 0.820f,
        noseHalfW = 0.800f,
        tailHalfW = 0.800f,
        cornerChamferZ = 0.026f,
        flankBulge = 0.008f,
        creaseRatio = 0.72f,

        // Crisp 2-door notchback sedan greenhouse
        zFrontBot = 0.78f, yFrontBot = 0.855f, wFrontBot = 0.778f,
        zFrontTop = 0.28f, yFrontTop = 1.390f, wFrontTop = 0.672f,
        zRearTop = -0.84f, yRearTopRoof = 1.382f, wRearTop = 0.668f,
        zRearBot = -1.36f, yRearBot = 0.865f, wRearBot = 0.776f,
        roofCrownY = 0.008f,
        wsCrownZ = 0.008f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.22f,
        trimIsChrome = false,
        archFlareOut = 0.008f,
        archLipWidth = 0.026f,
        cPillarBotZSpan = 0.16f,
        cPillarTopZSpan = 0.11f,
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
        hull.addRearDeckAndFascia(c, p, deckStartZ = -1.34f, deckStartY = 0.870f, fasciaBotY = 0.255f)

        // Chunky matte-charcoal/black wraparound Fiat Prêmio bumpers
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = true, yBot = 0.255f, yTop = 0.480f, dzOut = 0.072f, wrapLen = 0.34f)
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = false, yBot = 0.255f, yTop = 0.475f, dzOut = 0.072f, wrapLen = 0.36f)

        addFrontDetails(c, p)
        addRearDetails(c, extraDecals)
        hull.addCrispGreenhouse(c, p)

        return CarBlueprint(
            style = CarBodyStyle.PREMIO_BR,
            wheelStyle = WheelStyle.TURBO_UNO_ALLOY,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 4.14f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector, bodyCol: Int) {
        val zF = hull.frontZAt(0f, 0.008f)
        val bZ = hull.frontZAt(0f, 0.074f)
        // Front bumper recess & lower intake slots
        c.addTrim(MeshBuilder.createBox(0.56f, 0.095f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.395f, tz = bZ)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.036f, 0.020f), CrispBoxHull.GRILLE_DARK, tx = side * 0.44f, ty = 0.305f, tz = bZ - 0.002f)
        }

        // Crisp rectangular Fiat grille with body-colored center crossbar + diagonal 5-bar chrome emblem
        c.addTrim(MeshBuilder.createBox(0.84f, 0.175f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.575f, tz = zF)
        c.addBody(MeshBuilder.createBox(0.83f, 0.028f, 0.028f), bodyCol, ty = 0.575f, tz = zF + 0.004f)
        for (b in -2..2) {
            c.addChrome(MeshBuilder.createBox(0.018f, 0.088f, 0.020f), CrispBoxHull.CHROME, tx = b * 0.036f, ty = 0.575f, tz = zF + 0.016f, rz = -0.32f)
        }

        // Flush rectangular headlamps + outer orange corner turn-signal lenses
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
        // Black horizontal trunk handle/lock bar directly above recessed license plate
        c.addTrim(MeshBuilder.createBox(0.42f, 0.036f, 0.020f), CrispBoxHull.RUBBER_BLACK, ty = 0.678f, tz = zR - 0.006f)
        c.addChrome(MeshBuilder.createCylinder(0.012f, 0.012f, 0.024f, 8), CrispBoxHull.CHROME, ty = 0.678f, tz = zR - 0.008f, rx = PI.toFloat() * 0.5f)
        // Subtle recessed plate pocket backdrop
        c.addTrim(MeshBuilder.createBox(0.42f, 0.152f, 0.010f), CrispBoxHull.DARK_TRIM, ty = 0.580f, tz = zR + 0.001f)

        // Iconic wide boxy Fiat Prêmio square-grid taillights (upper amber + clear reverse, lower ruby red)
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.315f, 0.238f, 0.028f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.625f, ty = 0.612f, tz = tz)
            // Upper outer amber turn signal
            c.addAmber(MeshBuilder.createBox(0.150f, 0.095f, 0.032f), CrispBoxHull.HEAD_AMBER, tx = side * 0.695f, ty = 0.676f, tz = tz - 0.004f)
            // Upper inner clear reverse lamp
            c.addChrome(MeshBuilder.createBox(0.130f, 0.095f, 0.032f), CrispBoxHull.REV_CLEAR, tx = side * 0.548f, ty = 0.676f, tz = tz - 0.004f)
            // Lower wide ruby-red brake/tail grid
            c.addTail(MeshBuilder.createBox(0.292f, 0.112f, 0.032f), CrispBoxHull.TAIL_RED, tx = side * 0.625f, ty = 0.562f, tz = tz - 0.004f)
            // Crisp dark grid divider bars
            c.addTrim(MeshBuilder.createBox(0.300f, 0.010f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.625f, ty = 0.622f, tz = tz - 0.008f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.224f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.618f, ty = 0.612f, tz = tz - 0.008f)
            c.addClearLens(MeshBuilder.createBox(0.296f, 0.222f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.625f, ty = 0.612f, tz = tz - 0.018f)
        }

        hull.addRearPlate(c, extraDecals, y = 0.580f, z = zR - 0.010f)
        hull.addExhaust(c, x = -0.44f, y = 0.228f, zEnd = hull.rearZAt(0.55f, 0.075f), r = 0.028f)
    }
}
