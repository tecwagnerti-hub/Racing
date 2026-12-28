package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Crisp boxy rebuild of the 1980 VW Variant 1.3 Perua modeled directly from
 * the user's attached orange 4-view reference sheet.
 */
object VariantGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.32f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.330f,
        wheelWidth = 0.240f,
        wheelTrackX = 0.83f,
        archClearance = 0.044f,

        zFront = 2.08f,
        zRear = -2.14f,
        zCowl = 0.78f,

        yRocker = 0.220f,
        yFrontNose = 0.650f,
        yBeltFront = 0.835f,
        yBeltRear = 0.855f,
        yRearTop = 0.855f,

        halfWidth = 0.835f,
        noseHalfW = 0.810f,
        tailHalfW = 0.810f,
        cornerChamferZ = 0.030f,
        flankBulge = 0.012f,
        creaseRatio = 0.75f,

        // Long flat boxy 3-window wagon greenhouse
        zFrontBot = 0.78f, yFrontBot = 0.835f, wFrontBot = 0.785f,
        zFrontTop = 0.28f, yFrontTop = 1.350f, wFrontTop = 0.680f,
        zRearTop = -1.86f, yRearTopRoof = 1.340f, wRearTop = 0.672f,
        zRearBot = -2.10f, yRearBot = 0.855f, wRearBot = 0.782f,
        roofCrownY = 0.010f,
        wsCrownZ = 0.010f,
        rgCrownZ = 0.008f,

        bPillarZ = -0.22f,
        extraMidPillarZ = -1.04f,
        hasVentWindowBar = true,
        ventBarZ = 0.44f,
        trimIsChrome = true,
        archFlareOut = 0.010f,
        archLipWidth = 0.028f,
        cPillarBotZSpan = 0.14f,
        cPillarTopZSpan = 0.11f,
        mirrorZ = 0.64f,
        mirrorY = 0.885f,
        mirrorChrome = true,
        handleZ = -0.10f,
        handleY = 0.770f,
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
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.255f, centerRidge = 0.010f)
        hull.addRearFlatFascia(c, p, yBot = 0.255f, yTop = params.yRearTop, pocketBounds = floatArrayOf(0.34f, 0.455f, 0.615f, 0.020f))

        // Thin chrome wraparound bumpers with black rubber strip & vertical chrome-capped overriders
        hull.addStraightBumper(c, CrispBoxHull.CHROME, isFront = true, yBot = 0.340f, yTop = 0.402f, dzOut = 0.072f, isChrome = true, wrapLen = 0.28f, insertStripCol = CrispBoxHull.RUBBER_BLACK)
        hull.addStraightBumper(c, CrispBoxHull.CHROME, isFront = false, yBot = 0.340f, yTop = 0.402f, dzOut = 0.072f, isChrome = true, wrapLen = 0.28f, insertStripCol = CrispBoxHull.RUBBER_BLACK)
        hull.addBumperOverriders(c, isFront = true, xOffset = 0.42f, yCenter = 0.375f, dzOut = 0.082f, height = 0.160f, isChrome = true)
        hull.addBumperOverriders(c, isFront = false, xOffset = 0.42f, yCenter = 0.375f, dzOut = 0.082f, height = 0.160f, isChrome = true)

        addFrontDetails(c)
        addRearDetails(c, extraDecals)
        hull.addSideLouvers(c, startZ = -1.26f, count = 13, spacing = 0.044f, y = 0.728f, height = 0.068f)

        hull.addCrispGreenhouse(c, p)

        return CarBlueprint(
            style = CarBodyStyle.VARIANT,
            wheelStyle = WheelStyle.MUSCLE_5SPOKE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 4.30f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)
        // Black horizontal slatted center VW grille between the twin headlight bezels
        c.addTrim(MeshBuilder.createBox(0.70f, 0.150f, 0.022f), CrispBoxHull.GRILLE_DARK, ty = 0.530f, tz = zF)
        for (i in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.68f, 0.010f, 0.026f), 0xFF2B3240.toInt(), ty = 0.530f + i * 0.026f, tz = zF + 0.004f)
        }
        // Round chrome VW badge
        c.addTrim(MeshBuilder.createCylinder(0.050f, 0.050f, 0.020f, 16), CrispBoxHull.RUBBER_BLACK, ty = 0.530f, tz = zF + 0.008f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createTorus(0.046f, 0.006f, 6, 16), CrispBoxHull.CHROME, ty = 0.530f, tz = zF + 0.016f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.052f, 0.010f), CrispBoxHull.CHROME, tx = -0.011f, ty = 0.530f, tz = zF + 0.016f, rz = 0.36f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.052f, 0.010f), CrispBoxHull.CHROME, tx = 0.011f, ty = 0.530f, tz = zF + 0.016f, rz = -0.36f)

        // Brushed-silver dual headlight bezels housing twin round headlights per side
        for (side in floatArrayOf(-1f, 1f)) {
            val bx = side * 0.552f
            val bz = hull.frontZAt(0.68f, 0.008f)
            c.addChrome(MeshBuilder.createBox(0.38f, 0.156f, 0.024f), CrispBoxHull.BRUSHED_ALUM, tx = bx, ty = 0.530f, tz = bz)
            c.addTrim(MeshBuilder.createBox(0.345f, 0.122f, 0.024f), 0xFF28313E.toInt(), tx = bx, ty = 0.530f, tz = bz + 0.004f)
            for (hx in floatArrayOf(0.464f, 0.640f)) {
                c.addChrome(MeshBuilder.createTorus(0.054f, 0.007f, 6, 16), CrispBoxHull.CHROME, tx = side * hx, ty = 0.530f, tz = bz + 0.018f)
                c.addHead(MeshBuilder.createCylinder(0.050f, 0.050f, 0.020f, 16), CrispBoxHull.HEAD_WHITE, tx = side * hx, ty = 0.530f, tz = bz + 0.012f, rx = PI.toFloat() * 0.5f)
                c.addClearLens(MeshBuilder.createCylinder(0.051f, 0.051f, 0.008f, 16), 0xFFEEF6FF.toInt(), tx = side * hx, ty = 0.530f, tz = bz + 0.020f, rx = PI.toFloat() * 0.5f)
            }
            // Slim orange rectangular turn signals tucked under the front bumper corners
            val sx = side * 0.630f
            val sz = hull.frontZAt(0.78f, 0.036f)
            c.addTrim(MeshBuilder.createBox(0.165f, 0.038f, 0.028f), CrispBoxHull.RUBBER_BLACK, tx = sx, ty = 0.312f, tz = sz)
            c.addAmber(MeshBuilder.createBox(0.148f, 0.028f, 0.032f), CrispBoxHull.HEAD_AMBER, tx = sx, ty = 0.312f, tz = sz + 0.002f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val zR = hull.rearZAt(0f, 0.006f)

        // Small chrome VW emblem / lock + wide chrome tailgate handle lip above plate recess
        c.addChrome(MeshBuilder.createBox(0.044f, 0.058f, 0.020f), CrispBoxHull.CHROME, ty = 0.728f, tz = zR - 0.006f)
        c.addChrome(MeshBuilder.createBox(0.24f, 0.020f, 0.024f), CrispBoxHull.CHROME, ty = 0.628f, tz = zR - 0.006f)

        // Wide crisp horizontal 3-segment VW Variant taillights
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.72f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.415f, 0.142f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.562f, ty = 0.542f, tz = tz)
            c.addChrome(MeshBuilder.createBox(0.088f, 0.122f, 0.024f), CrispBoxHull.REV_CLEAR, tx = side * 0.408f, ty = 0.542f, tz = tz - 0.006f)
            c.addTail(MeshBuilder.createBox(0.188f, 0.122f, 0.024f), CrispBoxHull.TAIL_RED, tx = side * 0.550f, ty = 0.542f, tz = tz - 0.006f)
            c.addAmber(MeshBuilder.createBox(0.112f, 0.122f, 0.036f), CrispBoxHull.HEAD_AMBER, tx = side * 0.706f, ty = 0.542f, tz = tz - 0.002f)
            c.addClearLens(MeshBuilder.createBox(0.402f, 0.126f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.562f, ty = 0.542f, tz = tz - 0.018f)
        }

        // Split twin slatted lower rear cooling grilles below chrome bumper
        val lowZ = hull.rearZAt(0f, 0.010f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.32f, 0.068f, 0.028f), CrispBoxHull.GRILLE_DARK, tx = side * 0.21f, ty = 0.280f, tz = lowZ)
            for (i in 0..6) {
                c.addTrim(MeshBuilder.createBox(0.012f, 0.056f, 0.032f), CrispBoxHull.RUBBER_BLACK, tx = side * (0.08f + i * 0.042f), ty = 0.280f, tz = lowZ - 0.004f)
            }
        }

        hull.addRearPlate(c, extraDecals, y = 0.535f, z = zR + 0.010f)
        hull.addExhaust(c, x = -0.44f, y = 0.228f, zEnd = hull.rearZAt(0.55f, 0.075f), r = 0.028f)
    }
}
