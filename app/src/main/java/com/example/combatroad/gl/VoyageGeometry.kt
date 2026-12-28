package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Razor-sharp boxy rebuild of the 1984 VW Voyage "Quadrado" 1.5 AP 2-door notchback sedan
 * modeled directly from the generated slate-blue 4-view reference sheet (`img_ref_voyage_quadrado`).
 * Uses CrispBoxHull for its authentic Gol Quadrado front fascia, black bumpers with chrome
 * top insert strip, straight beltline, crisp upright C-pillar, flat rear trunk deck, and
 * wide horizontal 3-band rectangular taillights.
 */
object VoyageGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.28f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.325f,
        wheelWidth = 0.230f,
        wheelTrackX = 0.815f,
        archClearance = 0.042f,

        zFront = 1.96f,
        zRear = -2.06f,
        zCowl = 0.76f,

        yRocker = 0.220f,
        yFrontNose = 0.680f,
        yBeltFront = 0.840f,
        yBeltRear = 0.865f,
        yRearTop = 0.855f,

        halfWidth = 0.818f,
        noseHalfW = 0.798f,
        tailHalfW = 0.798f,
        cornerChamferZ = 0.026f,
        flankBulge = 0.008f,
        creaseRatio = 0.72f,

        // Crisp 2-door notchback sedan greenhouse
        zFrontBot = 0.76f, yFrontBot = 0.840f, wFrontBot = 0.776f,
        zFrontTop = 0.24f, yFrontTop = 1.372f, wFrontTop = 0.668f,
        zRearTop = -0.82f, yRearTopRoof = 1.365f, wRearTop = 0.662f,
        zRearBot = -1.34f, yRearBot = 0.865f, wRearBot = 0.774f,
        roofCrownY = 0.008f,
        wsCrownZ = 0.010f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.24f,
        trimIsChrome = false,
        archFlareOut = 0.010f,
        archLipWidth = 0.026f,
        cPillarBotZSpan = 0.16f,
        cPillarTopZSpan = 0.11f,
        mirrorZ = 0.60f,
        mirrorY = 0.885f,
        mirrorChrome = false,
        handleZ = -0.10f,
        handleY = 0.745f,
        handleChrome = false,
        rubStripY = 0.435f,
        rubStripH = 0.048f,
        rubStripDepth = 0.014f,
        rubStripCol = CrispBoxHull.BUMPER_PLASTIC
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
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.255f, centerRidge = 0.005f)
        hull.addRearDeckAndFascia(c, p, deckStartZ = -1.32f, deckStartY = 0.868f, fasciaBotY = 0.255f)

        // Matte black wraparound bumpers with crisp chrome upper trim strip matching `img_ref_voyage_quadrado`
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = true, yBot = 0.255f, yTop = 0.478f, dzOut = 0.076f, wrapLen = 0.34f)
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = false, yBot = 0.255f, yTop = 0.478f, dzOut = 0.076f, wrapLen = 0.34f)
        c.addChrome(MeshBuilder.createBox((params.noseHalfW + 0.012f) * 2f, 0.018f, 0.022f), CrispBoxHull.CHROME, ty = 0.456f, tz = hull.frontZAt(0f, 0.076f))
        c.addChrome(MeshBuilder.createBox((params.tailHalfW + 0.012f) * 2f, 0.018f, 0.022f), CrispBoxHull.CHROME, ty = 0.456f, tz = hull.rearZAt(0f, 0.076f))

        addFrontDetails(c)
        addRearDetails(c, extraDecals)
        hull.addCrispGreenhouse(c, p)

        return CarBlueprint(
            style = CarBodyStyle.VOYAGE,
            wheelStyle = WheelStyle.STEELIE,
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

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)
        val bZ = hull.frontZAt(0f, 0.078f)

        // Lower bumper intake slot
        c.addTrim(MeshBuilder.createBox(0.90f, 0.048f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.298f, tz = bZ - 0.002f)

        // Classic black slatted VW grille with round chrome VW emblem
        c.addTrim(MeshBuilder.createBox(0.84f, 0.178f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.578f, tz = zF)
        for (i in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.82f, 0.012f, 0.028f), 0xFF282F3B.toInt(), ty = 0.578f + i * 0.028f, tz = zF + 0.004f)
        }
        c.addChrome(MeshBuilder.createCylinder(0.054f, 0.054f, 0.022f, 16), CrispBoxHull.CHROME, ty = 0.578f, tz = zF + 0.014f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createCylinder(0.040f, 0.040f, 0.024f, 16), CrispBoxHull.GRILLE_DARK, ty = 0.578f, tz = zF + 0.015f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.054f, 0.028f), CrispBoxHull.CHROME, tx = -0.014f, ty = 0.580f, tz = zF + 0.016f, rz = 0.34f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.054f, 0.028f), CrispBoxHull.CHROME, tx = 0.014f, ty = 0.580f, tz = zF + 0.016f, rz = -0.34f)

        // Rectangular headlights + outer amber turn signals
        for (side in floatArrayOf(-1f, 1f)) {
            val zH = hull.frontZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.360f, 0.178f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.600f, ty = 0.578f, tz = zH)
            c.addHead(MeshBuilder.createBox(0.242f, 0.150f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.554f, ty = 0.578f, tz = zH + 0.006f)
            c.addAmber(MeshBuilder.createBox(0.084f, 0.150f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.722f, ty = 0.578f, tz = zH + 0.002f)
            c.addClearLens(MeshBuilder.createBox(0.344f, 0.156f, 0.010f), 0xFFEEF6FF.toInt(), tx = side * 0.600f, ty = 0.578f, tz = zH + 0.018f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val zR = hull.rearZAt(0f, 0.006f)

        // Subtle recessed plate pocket & chrome trunk keyhole
        c.addTrim(MeshBuilder.createBox(0.42f, 0.145f, 0.010f), CrispBoxHull.DARK_TRIM, ty = 0.618f, tz = zR + 0.001f)
        c.addChrome(MeshBuilder.createCylinder(0.013f, 0.013f, 0.020f, 8), CrispBoxHull.CHROME, ty = 0.735f, tz = zR - 0.006f, rx = PI.toFloat() * 0.5f)

        // Wide horizontal 3-band rectangular Voyage rear taillights (amber + clear top, ruby red bottom)
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.340f, 0.210f, 0.028f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.608f, ty = 0.625f, tz = tz)
            c.addAmber(MeshBuilder.createBox(0.200f, 0.084f, 0.032f), CrispBoxHull.HEAD_AMBER, tx = side * 0.670f, ty = 0.678f, tz = tz - 0.004f)
            c.addChrome(MeshBuilder.createBox(0.112f, 0.084f, 0.032f), CrispBoxHull.REV_CLEAR, tx = side * 0.510f, ty = 0.678f, tz = tz - 0.004f)
            c.addTail(MeshBuilder.createBox(0.318f, 0.096f, 0.032f), CrispBoxHull.TAIL_RED, tx = side * 0.608f, ty = 0.578f, tz = tz - 0.004f)
            c.addTrim(MeshBuilder.createBox(0.326f, 0.010f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.608f, ty = 0.630f, tz = tz - 0.008f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.194f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.568f, ty = 0.625f, tz = tz - 0.008f)
            c.addClearLens(MeshBuilder.createBox(0.320f, 0.194f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.608f, ty = 0.625f, tz = tz - 0.018f)
        }

        hull.addRearPlate(c, extraDecals, y = 0.618f, z = zR - 0.008f, w = 0.34f, h = 0.098f)
        hull.addExhaust(c, x = -0.45f, y = 0.215f, zEnd = hull.rearZAt(0.55f, 0.070f), r = 0.025f)
    }
}
