package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Crisp boxy rebuild of the 1980 VW Brasília 1.3 Boxer modeled directly from the
 * user's attached yellow 4-view reference sheet. Uses CrispBoxHull so corners stay
 * taut and square (authentic 70s/80s VW silhouette — zero jellybean rounding).
 */
object BrasiliaGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.24f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.325f,
        wheelWidth = 0.240f,
        wheelTrackX = 0.82f,
        archClearance = 0.044f,

        zFront = 1.94f,
        zRear = -1.94f,
        zCowl = 0.78f,

        yRocker = 0.220f,
        yFrontNose = 0.650f,
        yBeltFront = 0.835f,
        yBeltRear = 0.855f,
        yRearTop = 0.855f,

        halfWidth = 0.825f,
        noseHalfW = 0.805f,
        tailHalfW = 0.805f,
        cornerChamferZ = 0.028f,
        flankBulge = 0.012f,
        creaseRatio = 0.76f,

        // Tall crisp upright panoramic Brasília greenhouse
        zFrontBot = 0.78f, yFrontBot = 0.835f, wFrontBot = 0.780f,
        zFrontTop = 0.30f, yFrontTop = 1.345f, wFrontTop = 0.678f,
        zRearTop = -1.56f, yRearTopRoof = 1.335f, wRearTop = 0.668f,
        zRearBot = -1.91f, yRearBot = 0.855f, wRearBot = 0.778f,
        roofCrownY = 0.010f,
        wsCrownZ = 0.010f,
        rgCrownZ = 0.008f,

        bPillarZ = -0.34f,
        hasVentWindowBar = true,
        ventBarZ = 0.44f,
        trimIsChrome = true,
        archFlareOut = 0.010f,
        archLipWidth = 0.028f,
        cPillarBotZSpan = 0.14f,
        cPillarTopZSpan = 0.10f,
        mirrorZ = 0.64f,
        mirrorY = 0.885f,
        mirrorChrome = true,
        handleZ = -0.22f,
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
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.255f, centerRidge = 0.008f)
        hull.addRearFlatFascia(c, p, yBot = 0.255f, yTop = params.yRearTop, pocketBounds = floatArrayOf(0.32f, 0.445f, 0.605f, 0.020f))

        // Crisp straight chrome wraparound bumpers with black rubber insert strip (no overriders)
        hull.addStraightBumper(c, CrispBoxHull.CHROME, isFront = true, yBot = 0.340f, yTop = 0.402f, dzOut = 0.072f, isChrome = true, wrapLen = 0.26f, insertStripCol = CrispBoxHull.RUBBER_BLACK)
        hull.addStraightBumper(c, CrispBoxHull.CHROME, isFront = false, yBot = 0.340f, yTop = 0.402f, dzOut = 0.072f, isChrome = true, wrapLen = 0.26f, insertStripCol = CrispBoxHull.RUBBER_BLACK)

        addFrontDetails(c)
        addRearDetails(c, extraDecals)
        hull.addSideLouvers(c, startZ = -1.16f, count = 13, spacing = 0.044f, y = 0.728f, height = 0.068f)

        hull.addCrispGreenhouse(c, p)
        addCPillarIntakeSlots(c)

        return CarBlueprint(
            style = CarBodyStyle.BRASILIA,
            wheelStyle = WheelStyle.MUSCLE_5SPOKE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.98f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)
        // Thin horizontal chrome front molding line connecting headlight bezels + round chrome VW badge
        c.addChrome(MeshBuilder.createBox(0.72f, 0.016f, 0.018f), CrispBoxHull.CHROME, ty = 0.528f, tz = zF)
        c.addTrim(MeshBuilder.createCylinder(0.050f, 0.050f, 0.018f, 16), CrispBoxHull.RUBBER_BLACK, ty = 0.528f, tz = zF + 0.002f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createTorus(0.045f, 0.006f, 6, 16), CrispBoxHull.CHROME, ty = 0.528f, tz = zF + 0.012f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.052f, 0.010f), CrispBoxHull.CHROME, tx = -0.011f, ty = 0.528f, tz = zF + 0.012f, rz = 0.36f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.052f, 0.010f), CrispBoxHull.CHROME, tx = 0.011f, ty = 0.528f, tz = zF + 0.012f, rz = -0.36f)

        // Crisp rectangular dark-silver headlight bezels housing twin round headlights each
        for (side in floatArrayOf(-1f, 1f)) {
            val bx = side * 0.545f
            val bz = hull.frontZAt(0.68f, 0.006f)
            c.addTrim(MeshBuilder.createBox(0.39f, 0.160f, 0.022f), CrispBoxHull.RUBBER_BLACK, tx = bx, ty = 0.528f, tz = bz)
            c.addChrome(MeshBuilder.createBox(0.37f, 0.142f, 0.024f), CrispBoxHull.BRUSHED_ALUM, tx = bx, ty = 0.528f, tz = bz + 0.004f)
            c.addTrim(MeshBuilder.createBox(0.335f, 0.112f, 0.024f), 0xFF28313E.toInt(), tx = bx, ty = 0.528f, tz = bz + 0.008f)
            for (hx in floatArrayOf(0.458f, 0.632f)) {
                c.addChrome(MeshBuilder.createTorus(0.054f, 0.007f, 6, 16), CrispBoxHull.CHROME, tx = side * hx, ty = 0.528f, tz = bz + 0.022f)
                c.addHead(MeshBuilder.createCylinder(0.050f, 0.050f, 0.020f, 16), CrispBoxHull.HEAD_WHITE, tx = side * hx, ty = 0.528f, tz = bz + 0.016f, rx = PI.toFloat() * 0.5f)
                c.addClearLens(MeshBuilder.createCylinder(0.051f, 0.051f, 0.008f, 16), 0xFFEEF6FF.toInt(), tx = side * hx, ty = 0.528f, tz = bz + 0.024f, rx = PI.toFloat() * 0.5f)
            }
            // Orange rectangular front turn signal tucked right beneath the chrome bumper corner
            val sx = side * 0.625f
            val sz = hull.frontZAt(0.78f, 0.036f)
            c.addTrim(MeshBuilder.createBox(0.165f, 0.044f, 0.030f), CrispBoxHull.RUBBER_BLACK, tx = sx, ty = 0.308f, tz = sz)
            c.addAmber(MeshBuilder.createBox(0.148f, 0.032f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = sx, ty = 0.308f, tz = sz + 0.002f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val zR = hull.rearZAt(0f, 0.006f)

        // Iconic full-width row of vertical black boxer cooling slots right below rear window
        val ventY = 0.768f
        for (i in -16..16) {
            if (abs(i) <= 1) continue // leave space for centered chrome VW emblem/latch
            c.addTrim(MeshBuilder.createBox(0.016f, 0.072f, 0.016f), CrispBoxHull.GRILLE_DARK, tx = i * 0.040f, ty = ventY, tz = zR)
        }
        // Small chrome tailgate latch / VW emblem in center of cooling slots
        c.addChrome(MeshBuilder.createBox(0.042f, 0.056f, 0.020f), CrispBoxHull.CHROME, ty = ventY, tz = zR - 0.004f)

        // Wide crisp horizontal rectangular ribbed VW Brasília taillights
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.72f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.415f, 0.148f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.562f, ty = 0.530f, tz = tz)
            // Inner white reverse lamp
            c.addChrome(MeshBuilder.createBox(0.088f, 0.128f, 0.024f), CrispBoxHull.REV_CLEAR, tx = side * 0.408f, ty = 0.530f, tz = tz - 0.006f)
            // Wide ruby-red center brake/tail band
            c.addTail(MeshBuilder.createBox(0.188f, 0.128f, 0.024f), CrispBoxHull.TAIL_RED, tx = side * 0.550f, ty = 0.530f, tz = tz - 0.006f)
            // Outer amber turn signal wrapping slightly to rear corner
            c.addAmber(MeshBuilder.createBox(0.112f, 0.128f, 0.036f), CrispBoxHull.HEAD_AMBER, tx = side * 0.706f, ty = 0.530f, tz = tz - 0.002f)
            // Subtle crisp horizontal ribbed lens divider lines
            for (ry in floatArrayOf(0.496f, 0.530f, 0.564f)) {
                c.addTrim(MeshBuilder.createBox(0.408f, 0.008f, 0.026f), CrispBoxHull.TAIL_DARK, tx = side * 0.562f, ty = ry, tz = tz - 0.010f)
            }
            c.addClearLens(MeshBuilder.createBox(0.402f, 0.132f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.562f, ty = 0.530f, tz = tz - 0.018f)
        }

        // Slatted dark lower rear boxer cooling grille below rear bumper
        val lowZ = hull.rearZAt(0f, 0.012f)
        c.addTrim(MeshBuilder.createBox(0.84f, 0.072f, 0.032f), CrispBoxHull.GRILLE_DARK, ty = 0.278f, tz = lowZ)
        for (i in -9..9) {
            c.addTrim(MeshBuilder.createBox(0.014f, 0.060f, 0.036f), CrispBoxHull.RUBBER_BLACK, tx = i * 0.042f, ty = 0.278f, tz = lowZ - 0.004f)
        }

        // License plate inside rear recess + left-side chrome pea-shooter exhaust tip
        hull.addRearPlate(c, extraDecals, y = 0.525f, z = zR + 0.010f)
        hull.addExhaust(c, x = -0.44f, y = 0.228f, zEnd = hull.rearZAt(0.55f, 0.075f), r = 0.028f)
    }

    private fun addCPillarIntakeSlots(c: CarMeshCollector) {
        // Authentic twin angled cooling intake slots on the upright C-pillars
        for (side in floatArrayOf(-1f, 1f)) {
            for (slot in 0..1) {
                val t = 0.36f + slot * 0.26f
                val sy = params.yRearBot + (params.yRearTopRoof - params.yRearBot) * t
                val sz = params.zRearBot + (params.zRearTop - params.zRearBot) * t + 0.062f
                val sx = side * (params.wRearBot + (params.wRearTop - params.wRearBot) * t + 0.004f)
                c.addTrim(MeshBuilder.createBox(0.016f, 0.026f, 0.088f), CrispBoxHull.GRILLE_DARK, tx = sx, ty = sy, tz = sz, rx = 0.14f)
            }
        }
    }
}
