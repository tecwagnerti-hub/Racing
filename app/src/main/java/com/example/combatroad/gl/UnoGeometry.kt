package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.UnoSkin
import kotlin.math.*

/**
 * Razor-sharp boxy rebuild of the 1992 Fiat Uno Mille 1.0 modeled directly from
 * the generated red 4-view reference sheet (`img_ref_uno_mille`).
 * Built on CrispBoxHull for its authentic tall flat Giugiaro wedge silhouette,
 * slim dark side trim, diagonal 5-bar Fiat grille, square headlamps with amber corners,
 * chunky matte dark gray bumpers, and vertical stacked rear taillights.
 * Preserves Turbo i.e. and Firma/Escada skin accessories cleanly.
 */
object UnoGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.20f,
        rearAxleZ = -1.18f,
        wheelRadius = 0.320f,
        wheelWidth = 0.225f,
        wheelTrackX = 0.795f,
        archClearance = 0.042f,

        zFront = 1.80f,
        zRear = -1.78f,
        zCowl = 0.72f,

        yRocker = 0.220f,
        yFrontNose = 0.665f,
        yBeltFront = 0.855f,
        yBeltRear = 0.880f,
        yRearTop = 0.880f,

        halfWidth = 0.800f,
        noseHalfW = 0.782f,
        tailHalfW = 0.782f,
        cornerChamferZ = 0.026f,
        flankBulge = 0.008f,
        creaseRatio = 0.72f,

        // Tall upright Giugiaro boxy Uno Mille greenhouse
        zFrontBot = 0.72f, yFrontBot = 0.855f, wFrontBot = 0.762f,
        zFrontTop = 0.22f, yFrontTop = 1.430f, wFrontTop = 0.658f,
        zRearTop = -1.48f, yRearTopRoof = 1.425f, wRearTop = 0.652f,
        zRearBot = -1.75f, yRearBot = 0.880f, wRearBot = 0.760f,
        roofCrownY = 0.008f,
        wsCrownZ = 0.008f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.34f,
        trimIsChrome = false,
        archFlareOut = 0.010f,
        archLipWidth = 0.026f,
        cPillarBotZSpan = 0.14f,
        cPillarTopZSpan = 0.10f,
        mirrorZ = 0.56f,
        mirrorY = 0.900f,
        mirrorChrome = false,
        handleZ = -0.22f,
        handleY = 0.755f,
        handleVerticalSlot = false,
        rubStripY = 0.435f,
        rubStripH = 0.048f,
        rubStripDepth = 0.014f,
        rubStripCol = CrispBoxHull.BUMPER_PLASTIC,
        hasFuelCap = true,
        fuelCapZ = -1.38f,
        fuelCapY = 0.740f
    )

    private val hull = CrispBoxHull(params)

    fun assembleUno(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        glassParts: MutableList<MeshData> = trimParts
    ): CarBlueprint {
        val skin = Catalog.getUnoSkin(spec)
        val isTurbo = skin == UnoSkin.TURBO_IE
        val hasLadder = skin == UnoSkin.FIRMA_ESCADA || skin == UnoSkin.VERMELHO_ESCADA
        val p = spec.primaryHex
        val clearParts = mutableListOf<MeshData>()
        val c = hull.createCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            glassParts, clearParts, p
        )

        hull.addUnderbodyAndWells(c)
        hull.addFlanksAndArches(c, p)
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.255f, centerRidge = 0.004f)
        hull.addRearFlatFascia(c, p, yBot = 0.255f, yTop = params.yRearTop, pocketBounds = floatArrayOf(0.32f, 0.34f, 0.46f, 0.012f))

        // Chunky matte dark gray wraparound plastic Uno Mille bumpers
        val bumperStrip = if (isTurbo) 0xFFDC2626.toInt() else null
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = true, yBot = 0.255f, yTop = 0.478f, dzOut = 0.074f, wrapLen = 0.34f, insertStripCol = bumperStrip)
        hull.addStraightBumper(c, CrispBoxHull.BUMPER_PLASTIC, isFront = false, yBot = 0.255f, yTop = 0.478f, dzOut = 0.074f, wrapLen = 0.34f, insertStripCol = bumperStrip)

        addFrontDetails(c, p, isTurbo)
        addRearDetails(c, extraDecals, isTurbo)
        hull.addCrispGreenhouse(c, p)

        // Single iconic Uno windshield wiper
        c.addTrim(MeshBuilder.createBox(0.46f, 0.016f, 0.020f), CrispBoxHull.RUBBER_BLACK, tx = 0.14f, ty = 0.905f, tz = 0.70f, rz = 0.22f)

        if (isTurbo) {
            // Subtle Turbo i.e. black lower side cladding + red pinstripe + rear hatch spoiler
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.036f, 0.075f, 1.48f), CrispBoxHull.RUBBER_BLACK, tx = side * (params.halfWidth + 0.008f), ty = 0.265f, tz = 0.01f)
                c.addTrim(MeshBuilder.createBox(0.042f, 0.018f, 1.46f), 0xFFDC2626.toInt(), tx = side * (params.halfWidth + 0.010f), ty = 0.455f, tz = 0.01f)
            }
            c.addTrim(MeshBuilder.createBox(1.30f, 0.040f, 0.16f), CrispBoxHull.RUBBER_BLACK, ty = params.yRearTopRoof + 0.03f, tz = params.zRearTop - 0.06f, rx = 0.18f)
        } else if (hasLadder) {
            addRoofRackAndLadder(c)
        }

        // Merge clear lens reflections lightly into chrome list (keeps signature unchanged)
        chromeParts.addAll(clearParts)

        return CarBlueprint(
            style = CarBodyStyle.UNO,
            wheelStyle = if (isTurbo) WheelStyle.TURBO_UNO_ALLOY else WheelStyle.STEELIE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = if (hasLadder) params.yFrontTop + 0.14f else params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.72f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector, bodyCol: Int, isTurbo: Boolean) {
        val zF = hull.frontZAt(0f, 0.008f)
        val bZ = hull.frontZAt(0f, 0.076f)

        // Front bumper recess & lower cooling slot
        c.addTrim(MeshBuilder.createBox(0.56f, 0.095f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.390f, tz = bZ)
        c.addTrim(MeshBuilder.createBox(0.86f, 0.044f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.295f, tz = bZ - 0.002f)

        if (isTurbo) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addHead(MeshBuilder.createBox(0.14f, 0.060f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.56f, ty = 0.300f, tz = bZ + 0.004f)
            }
        }

        // Iconic narrow black Uno Mille grille with body-color crossbar & diagonal 5-bar Fiat emblem
        c.addTrim(MeshBuilder.createBox(0.80f, 0.165f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.570f, tz = zF)
        c.addBody(MeshBuilder.createBox(0.79f, 0.028f, 0.028f), bodyCol, ty = 0.570f, tz = zF + 0.004f)
        for (b in -2..2) {
            c.addChrome(MeshBuilder.createBox(0.017f, 0.090f, 0.020f), CrispBoxHull.CHROME, tx = b * 0.036f, ty = 0.570f, tz = zF + 0.016f, rz = -0.32f)
        }

        // Crisp rectangular headlights + amber corner blinkers
        for (side in floatArrayOf(-1f, 1f)) {
            val zH = hull.frontZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.350f, 0.168f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.585f, ty = 0.570f, tz = zH)
            c.addHead(MeshBuilder.createBox(0.232f, 0.142f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.538f, ty = 0.570f, tz = zH + 0.006f)
            c.addAmber(MeshBuilder.createBox(0.084f, 0.142f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.706f, ty = 0.570f, tz = zH + 0.002f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>, isTurbo: Boolean) {
        val zR = hull.rearZAt(0f, 0.006f)
        val bZ = hull.rearZAt(0f, 0.076f)

        // Rear hatch lock button + handle bar + rear wiper
        c.addChrome(MeshBuilder.createCylinder(0.014f, 0.014f, 0.022f, 8), CrispBoxHull.CHROME, ty = 0.620f, tz = zR - 0.006f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createBox(0.18f, 0.036f, 0.018f), CrispBoxHull.RUBBER_BLACK, tx = 0.24f, ty = 0.635f, tz = zR - 0.006f)
        c.addTrim(MeshBuilder.createBox(0.38f, 0.016f, 0.018f), CrispBoxHull.RUBBER_BLACK, tx = 0.12f, ty = 0.905f, tz = params.zRearBot - 0.014f, rz = 0.16f)

        // Iconic Uno Mille vertical stacked rear taillights (amber top, clear reverse inner-mid, red brake bottom)
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.195f, 0.265f, 0.030f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.668f, ty = 0.618f, tz = tz)
            c.addAmber(MeshBuilder.createBox(0.172f, 0.080f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.668f, ty = 0.700f, tz = tz - 0.004f)
            c.addChrome(MeshBuilder.createBox(0.078f, 0.068f, 0.034f), CrispBoxHull.REV_CLEAR, tx = side * 0.622f, ty = 0.622f, tz = tz - 0.004f)
            c.addTail(MeshBuilder.createBox(0.088f, 0.068f, 0.034f), CrispBoxHull.TAIL_RED, tx = side * 0.712f, ty = 0.622f, tz = tz - 0.004f)
            c.addTail(MeshBuilder.createBox(0.172f, 0.098f, 0.034f), CrispBoxHull.TAIL_RED, tx = side * 0.668f, ty = 0.542f, tz = tz - 0.004f)
            c.addTrim(MeshBuilder.createBox(0.180f, 0.010f, 0.036f), CrispBoxHull.TAIL_DARK, tx = side * 0.668f, ty = 0.658f, tz = tz - 0.008f)
            c.addTrim(MeshBuilder.createBox(0.180f, 0.010f, 0.036f), CrispBoxHull.TAIL_DARK, tx = side * 0.668f, ty = 0.588f, tz = tz - 0.008f)
        }

        // License plate recessed in matte bumper + single left exhaust tip
        hull.addRearPlate(c, extraDecals, y = 0.375f, z = bZ - 0.006f, w = 0.35f, h = 0.10f)
        hull.addExhaust(c, x = -0.45f, y = 0.215f, zEnd = hull.rearZAt(0.55f, 0.070f), r = if (isTurbo) 0.034f else 0.024f)
    }

    private fun addRoofRackAndLadder(c: CarMeshCollector) {
        val alum = CrispBoxHull.BRUSHED_ALUM
        val redTip = 0xFFDC2626.toInt()
        val rackY = params.yFrontTop + 0.065f
        for (cz in floatArrayOf(-0.18f, -1.04f)) {
            c.addTrim(MeshBuilder.createBox(1.18f, 0.024f, 0.032f), CrispBoxHull.RUBBER_BLACK, ty = rackY, tz = cz)
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.030f, 0.062f, 0.056f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.58f, ty = rackY - 0.032f, tz = cz)
            }
        }
        // Iconic aluminum extension ladder strapped squarely onto roof rack
        val ladY = rackY + 0.036f
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createBox(0.032f, 0.044f, 2.04f), alum, tx = side * 0.22f, ty = ladY, tz = -0.58f)
            c.addBody(MeshBuilder.createBox(0.036f, 0.048f, 0.06f), redTip, tx = side * 0.22f, ty = ladY, tz = 0.44f)
            c.addBody(MeshBuilder.createBox(0.036f, 0.048f, 0.06f), redTip, tx = side * 0.22f, ty = ladY, tz = -1.60f)
        }
        for (i in 0..7) {
            c.addChrome(MeshBuilder.createCylinder(0.012f, 0.012f, 0.42f, 8), alum, ty = ladY, tz = 0.28f - i * 0.24f, rz = PI.toFloat() * 0.5f)
        }
    }
}
