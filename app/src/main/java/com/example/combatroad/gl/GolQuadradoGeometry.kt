package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.GolQuadradoSkin
import kotlin.math.*

/**
 * Razor-sharp boxy rebuild of the 1991 VW Gol "Quadrado" 1.0 modeled directly
 * from the generated white 4-view reference sheet (`img_ref_gol_quadrado`).
 * Built on CrispBoxHull for its authentic flat rectangular fascia, black VW slatted
 * grille with round emblem, chunky matte dark gray bumpers, crisp angled C-pillar
 * hatch, and wide horizontal 3-band rectangular taillights.
 * Preserves tuned Gol Quadrado skin variants cleanly.
 */
object GolQuadradoGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.24f,
        rearAxleZ = -1.20f,
        wheelRadius = 0.325f,
        wheelWidth = 0.235f,
        wheelTrackX = 0.820f,
        archClearance = 0.042f,

        zFront = 1.90f,
        zRear = -1.86f,
        zCowl = 0.74f,

        yRocker = 0.220f,
        yFrontNose = 0.680f,
        yBeltFront = 0.840f,
        yBeltRear = 0.860f,
        yRearTop = 0.860f,

        halfWidth = 0.820f,
        noseHalfW = 0.800f,
        tailHalfW = 0.800f,
        cornerChamferZ = 0.026f,
        flankBulge = 0.008f,
        creaseRatio = 0.72f,

        // Classic boxy Gol Quadrado 2-door hatchback greenhouse with sloped C-pillar
        zFrontBot = 0.74f, yFrontBot = 0.840f, wFrontBot = 0.780f,
        zFrontTop = 0.22f, yFrontTop = 1.375f, wFrontTop = 0.668f,
        zRearTop = -1.16f, yRearTopRoof = 1.368f, wRearTop = 0.660f,
        zRearBot = -1.78f, yRearBot = 0.860f, wRearBot = 0.778f,
        roofCrownY = 0.008f,
        wsCrownZ = 0.010f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.30f,
        trimIsChrome = false,
        archFlareOut = 0.012f,
        archLipWidth = 0.028f,
        cPillarBotZSpan = 0.16f,
        cPillarTopZSpan = 0.12f,
        mirrorZ = 0.60f,
        mirrorY = 0.885f,
        mirrorChrome = false,
        handleZ = -0.18f,
        handleY = 0.745f,
        handleChrome = false,
        rubStripY = 0.435f,
        rubStripH = 0.052f,
        rubStripDepth = 0.015f,
        rubStripCol = CrispBoxHull.BUMPER_PLASTIC
    )

    private val hull = CrispBoxHull(params)

    fun assembleGolQuadrado(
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
        val skin = Catalog.getGolQuadradoSkin(spec)
        val isLimeTuned = skin == GolQuadradoSkin.VERDE_LIMAO_TUNADO
        val isApTurbo = skin == GolQuadradoSkin.PRATA_AP_TURBO
        val isGts = skin == GolQuadradoSkin.BRANCO_GTS
        val isGti = skin == GolQuadradoSkin.VERMELHO_GTI
        val isTuned = isLimeTuned || isApTurbo || isGts || isGti

        val p = spec.primaryHex
        val clearParts = mutableListOf<MeshData>()
        val c = hull.createCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            glassParts, clearParts, p
        )

        hull.addUnderbodyAndWells(c)
        hull.addFlanksAndArches(c, p)
        val hoodCol = if (isLimeTuned || isApTurbo) CrispBoxHull.RUBBER_BLACK else p
        hull.addHoodAndFrontFascia(c, hoodCol, fasciaBotY = 0.255f, centerRidge = 0.005f)
        // Restore body-color front lower nose panel when hood is matte black
        if (isLimeTuned || isApTurbo) {
            c.addBody(MeshBuilder.createBox((params.noseHalfW - 0.02f) * 2f, 0.21f, 0.03f), p, ty = 0.56f, tz = hull.frontZAt(0f, -0.008f))
        }
        hull.addRearFlatFascia(c, p, yBot = 0.255f, yTop = params.yRearTop, pocketBounds = floatArrayOf(0.32f, 0.56f, 0.72f, 0.014f))

        // Chunky matte dark gray wraparound bumpers (silver-gray for GTi)
        val bumperCol = when {
            isGti -> 0xFF64748B.toInt()
            isLimeTuned -> p
            else -> CrispBoxHull.BUMPER_PLASTIC
        }
        val bStrip = if (isGts || isGti) 0xFFDC2626.toInt() else CrispBoxHull.RUBBER_BLACK
        hull.addStraightBumper(c, bumperCol, isFront = true, yBot = 0.255f, yTop = 0.478f, dzOut = 0.076f, wrapLen = 0.34f, insertStripCol = bStrip)
        hull.addStraightBumper(c, bumperCol, isFront = false, yBot = 0.255f, yTop = 0.478f, dzOut = 0.076f, wrapLen = 0.34f, insertStripCol = bStrip)

        addFrontDetails(c, isTuned)
        addRearDetails(c, extraDecals, isTuned)
        hull.addCrispGreenhouse(c, p)

        if (isTuned) {
            c.addTrim(MeshBuilder.createBox(1.32f, 0.042f, 0.16f), CrispBoxHull.RUBBER_BLACK, ty = params.yRearTopRoof + 0.02f, tz = params.zRearTop - 0.05f, rx = 0.18f)
        }
        if (isLimeTuned || isApTurbo) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addChrome(MeshBuilder.createCylinder(0.022f, 0.022f, 0.016f, 10), CrispBoxHull.CHROME, tx = side * 0.52f, ty = 0.71f, tz = 1.78f)
            }
        }

        chromeParts.addAll(clearParts)

        return CarBlueprint(
            style = spec.bodyStyle,
            wheelStyle = if (isTuned) WheelStyle.FORGED_SPOKE else WheelStyle.STEELIE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 3.88f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector, isTuned: Boolean) {
        val zF = hull.frontZAt(0f, 0.008f)
        val bZ = hull.frontZAt(0f, 0.078f)

        // Lower bumper cooling slot
        c.addTrim(MeshBuilder.createBox(0.92f, 0.052f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.300f, tz = bZ - 0.002f)
        if (isTuned) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addHead(MeshBuilder.createBox(0.15f, 0.062f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.56f, ty = 0.304f, tz = bZ + 0.004f)
            }
        }

        // Classic Gol Quadrado black horizontal slatted grille + round chrome VW emblem
        c.addTrim(MeshBuilder.createBox(0.84f, 0.178f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.578f, tz = zF)
        for (i in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.82f, 0.012f, 0.028f), 0xFF282F3B.toInt(), ty = 0.578f + i * 0.028f, tz = zF + 0.004f)
        }
        c.addChrome(MeshBuilder.createCylinder(0.054f, 0.054f, 0.022f, 16), CrispBoxHull.CHROME, ty = 0.578f, tz = zF + 0.014f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createCylinder(0.040f, 0.040f, 0.024f, 16), CrispBoxHull.GRILLE_DARK, ty = 0.578f, tz = zF + 0.015f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.054f, 0.028f), CrispBoxHull.CHROME, tx = -0.014f, ty = 0.580f, tz = zF + 0.016f, rz = 0.34f)
        c.addChrome(MeshBuilder.createBox(0.010f, 0.054f, 0.028f), CrispBoxHull.CHROME, tx = 0.014f, ty = 0.580f, tz = zF + 0.016f, rz = -0.34f)

        // Rectangular headlamps + outer amber turn signals
        for (side in floatArrayOf(-1f, 1f)) {
            val zH = hull.frontZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.360f, 0.178f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.602f, ty = 0.578f, tz = zH)
            c.addHead(MeshBuilder.createBox(0.242f, 0.150f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.556f, ty = 0.578f, tz = zH + 0.006f)
            c.addAmber(MeshBuilder.createBox(0.084f, 0.150f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.724f, ty = 0.578f, tz = zH + 0.002f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>, isTuned: Boolean) {
        val zR = hull.rearZAt(0f, 0.006f)

        // Hatch keyhole + rear wiper
        c.addChrome(MeshBuilder.createCylinder(0.014f, 0.014f, 0.020f, 8), CrispBoxHull.CHROME, ty = 0.755f, tz = zR - 0.006f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createBox(0.36f, 0.016f, 0.018f), CrispBoxHull.RUBBER_BLACK, tx = 0.10f, ty = 0.885f, tz = params.zRearBot - 0.014f, rz = 0.12f)

        // Wide horizontal 3-band rectangular VW Gol Quadrado taillights (upper amber + clear reverse, lower ruby red)
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.340f, 0.210f, 0.028f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.610f, ty = 0.625f, tz = tz)
            // Upper amber turn band + inner clear reverse square
            c.addAmber(MeshBuilder.createBox(0.200f, 0.084f, 0.032f), CrispBoxHull.HEAD_AMBER, tx = side * 0.672f, ty = 0.678f, tz = tz - 0.004f)
            c.addChrome(MeshBuilder.createBox(0.112f, 0.084f, 0.032f), CrispBoxHull.REV_CLEAR, tx = side * 0.512f, ty = 0.678f, tz = tz - 0.004f)
            // Lower wide ruby brake band
            c.addTail(MeshBuilder.createBox(0.318f, 0.096f, 0.032f), CrispBoxHull.TAIL_RED, tx = side * 0.610f, ty = 0.578f, tz = tz - 0.004f)
            c.addTrim(MeshBuilder.createBox(0.326f, 0.010f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.610f, ty = 0.630f, tz = tz - 0.008f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.194f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.570f, ty = 0.625f, tz = tz - 0.008f)
        }

        hull.addRearPlate(c, extraDecals, y = 0.630f, z = zR - 0.008f, w = 0.34f, h = 0.098f)
        hull.addExhaust(c, x = -0.45f, y = 0.215f, zEnd = hull.rearZAt(0.55f, 0.070f), r = if (isTuned) 0.036f else 0.025f)
    }
}
