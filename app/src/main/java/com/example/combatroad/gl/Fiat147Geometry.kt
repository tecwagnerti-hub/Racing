package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Razor-sharp boxy rebuild of the 1982 Fiat 147 1.3 Alcool 2-door compact hatchback
 * modeled directly from the generated mustard-yellow 4-view reference sheet (`img_ref_fiat_147`).
 * Built on CrispBoxHull for its authentic short flat hood, matte black narrow grille with
 * small red Fiat emblem, slim black metal bumpers, boxy greenhouse with thin pillars,
 * angled flat rear hatch, and rectangular amber/clear/red taillights.
 */
object Fiat147Geometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.18f,
        rearAxleZ = -1.16f,
        wheelRadius = 0.305f,
        wheelWidth = 0.215f,
        wheelTrackX = 0.775f,
        archClearance = 0.042f,

        zFront = 1.74f,
        zRear = -1.72f,
        zCowl = 0.68f,

        yRocker = 0.220f,
        yFrontNose = 0.625f,
        yBeltFront = 0.805f,
        yBeltRear = 0.820f,
        yRearTop = 0.820f,

        halfWidth = 0.780f,
        noseHalfW = 0.762f,
        tailHalfW = 0.762f,
        cornerChamferZ = 0.024f,
        flankBulge = 0.008f,
        creaseRatio = 0.72f,

        // Compact upright boxy 2-door Fiat 147 greenhouse with slightly angled hatch
        zFrontBot = 0.68f, yFrontBot = 0.805f, wFrontBot = 0.742f,
        zFrontTop = 0.24f, yFrontTop = 1.335f, wFrontTop = 0.644f,
        zRearTop = -1.18f, yRearTopRoof = 1.330f, wRearTop = 0.638f,
        zRearBot = -1.68f, yRearBot = 0.820f, wRearBot = 0.740f,
        roofCrownY = 0.008f,
        wsCrownZ = 0.008f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.32f,
        trimIsChrome = false,
        archFlareOut = 0.008f,
        archLipWidth = 0.024f,
        cPillarBotZSpan = 0.15f,
        cPillarTopZSpan = 0.11f,
        mirrorZ = 0.54f,
        mirrorY = 0.845f,
        mirrorChrome = false,
        handleZ = -0.22f,
        handleY = 0.710f,
        handleChrome = false,
        hasFuelCap = true,
        fuelCapZ = -1.42f,
        fuelCapY = 0.690f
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
        hull.addRearFlatFascia(c, p, yBot = 0.255f, yTop = params.yRearTop, pocketBounds = floatArrayOf(0.32f, 0.44f, 0.58f, 0.012f))

        // Slim matte-black metal wraparound Fiat 147 bumpers matching `img_ref_fiat_147`
        hull.addStraightBumper(c, CrispBoxHull.RUBBER_BLACK, isFront = true, yBot = 0.345f, yTop = 0.435f, dzOut = 0.072f, wrapLen = 0.26f)
        hull.addStraightBumper(c, CrispBoxHull.RUBBER_BLACK, isFront = false, yBot = 0.345f, yTop = 0.435f, dzOut = 0.072f, wrapLen = 0.26f)

        addFrontDetails(c)
        addRearDetails(c, extraDecals)
        hull.addCrispGreenhouse(c, p)

        return CarBlueprint(
            style = CarBodyStyle.FIAT147,
            wheelStyle = WheelStyle.STEELIE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.58f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)

        // Narrow matte black grille with small centered red/silver Fiat badge
        c.addTrim(MeshBuilder.createBox(0.84f, 0.145f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.545f, tz = zF)
        for (i in -1..1) {
            c.addTrim(MeshBuilder.createBox(0.82f, 0.010f, 0.028f), 0xFF282F3B.toInt(), ty = 0.545f + i * 0.032f, tz = zF + 0.004f)
        }
        c.addChrome(MeshBuilder.createBox(0.088f, 0.034f, 0.026f), CrispBoxHull.CHROME, ty = 0.545f, tz = zF + 0.010f)
        c.addBody(MeshBuilder.createBox(0.074f, 0.024f, 0.028f), 0xFFB91C1C.toInt(), ty = 0.545f, tz = zF + 0.012f)

        // Single square/rectangular glass headlights flanked by small orange corner blinkers
        for (side in floatArrayOf(-1f, 1f)) {
            val zH = hull.frontZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.280f, 0.145f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.595f, ty = 0.545f, tz = zH)
            c.addHead(MeshBuilder.createBox(0.175f, 0.122f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.556f, ty = 0.545f, tz = zH + 0.006f)
            c.addAmber(MeshBuilder.createBox(0.074f, 0.118f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.692f, ty = 0.545f, tz = zH + 0.002f)
            c.addClearLens(MeshBuilder.createBox(0.264f, 0.126f, 0.010f), 0xFFEEF6FF.toInt(), tx = side * 0.595f, ty = 0.545f, tz = zH + 0.018f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val zR = hull.rearZAt(0f, 0.006f)

        // Small round chrome hatch keyhole & matte rear plate pocket
        c.addChrome(MeshBuilder.createCylinder(0.012f, 0.012f, 0.018f, 8), CrispBoxHull.CHROME, ty = 0.665f, tz = zR - 0.006f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createBox(0.40f, 0.130f, 0.010f), CrispBoxHull.DARK_TRIM, ty = 0.510f, tz = zR + 0.001f)

        // Rectangular classic Fiat 147 rear taillights (amber outer, ruby center, clear inner)
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.285f, 0.132f, 0.026f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.568f, ty = 0.515f, tz = tz)
            c.addAmber(MeshBuilder.createBox(0.092f, 0.108f, 0.030f), CrispBoxHull.HEAD_AMBER, tx = side * 0.656f, ty = 0.515f, tz = tz - 0.004f)
            c.addTail(MeshBuilder.createBox(0.112f, 0.108f, 0.030f), CrispBoxHull.TAIL_RED, tx = side * 0.556f, ty = 0.515f, tz = tz - 0.004f)
            c.addChrome(MeshBuilder.createBox(0.056f, 0.108f, 0.030f), CrispBoxHull.REV_CLEAR, tx = side * 0.472f, ty = 0.515f, tz = tz - 0.004f)
            c.addClearLens(MeshBuilder.createBox(0.270f, 0.112f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.568f, ty = 0.515f, tz = tz - 0.018f)
        }

        hull.addRearPlate(c, extraDecals, y = 0.510f, z = zR - 0.008f, w = 0.34f, h = 0.098f)
        hull.addExhaust(c, x = 0.42f, y = 0.215f, zEnd = hull.rearZAt(0.55f, 0.068f), r = 0.023f)
    }
}
