package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Razor-sharp boxy rebuild of the 1984 Chevrolet Chevette 1.4 RWD 2-door notchback sedan
 * modeled directly from the generated burgundy 4-view reference sheet (`img_ref_chevette`).
 * Built on CrispBoxHull with its slightly raked hood, rectangular headlamps + amber corners,
 * black slatted Chevy grille with bowtie emblem, slim black bumpers with chrome upper trim,
 * chrome window surrounds, C-pillar air louver vents, flat rear trunk deck, and wide
 * horizontal segmented taillights.
 */
object ChevetteGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.28f,
        rearAxleZ = -1.24f,
        wheelRadius = 0.320f,
        wheelWidth = 0.225f,
        wheelTrackX = 0.805f,
        archClearance = 0.042f,

        zFront = 2.00f,
        zRear = -2.06f,
        zCowl = 0.72f,

        yRocker = 0.220f,
        yFrontNose = 0.650f,
        yBeltFront = 0.815f,
        yBeltRear = 0.820f,
        yRearTop = 0.810f,

        halfWidth = 0.810f,
        noseHalfW = 0.790f,
        tailHalfW = 0.790f,
        cornerChamferZ = 0.026f,
        flankBulge = 0.009f,
        creaseRatio = 0.74f,

        // Classic 1984 Chevette 2-door notchback sedan greenhouse
        zFrontBot = 0.72f, yFrontBot = 0.815f, wFrontBot = 0.768f,
        zFrontTop = 0.20f, yFrontTop = 1.320f, wFrontTop = 0.658f,
        zRearTop = -0.80f, yRearTopRoof = 1.312f, wRearTop = 0.652f,
        zRearBot = -1.32f, yRearBot = 0.820f, wRearBot = 0.766f,
        roofCrownY = 0.009f,
        wsCrownZ = 0.010f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.26f,
        trimIsChrome = true,
        archFlareOut = 0.010f,
        archLipWidth = 0.026f,
        cPillarBotZSpan = 0.16f,
        cPillarTopZSpan = 0.11f,
        mirrorZ = 0.56f,
        mirrorY = 0.860f,
        mirrorChrome = false,
        handleZ = -0.14f,
        handleY = 0.725f,
        handleChrome = false,
        rubStripY = 0.425f,
        rubStripH = 0.036f,
        rubStripDepth = 0.014f,
        rubStripCol = CrispBoxHull.RUBBER_BLACK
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
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.255f, centerRidge = 0.006f)
        hull.addRearDeckAndFascia(c, p, deckStartZ = -1.30f, deckStartY = 0.824f, fasciaBotY = 0.255f)

        // Slim matte-black metal wraparound bumpers with crisp chrome top trim strip
        hull.addStraightBumper(c, CrispBoxHull.RUBBER_BLACK, isFront = true, yBot = 0.345f, yTop = 0.445f, dzOut = 0.074f, wrapLen = 0.34f)
        hull.addStraightBumper(c, CrispBoxHull.RUBBER_BLACK, isFront = false, yBot = 0.345f, yTop = 0.445f, dzOut = 0.074f, wrapLen = 0.34f)
        c.addChrome(MeshBuilder.createBox((params.noseHalfW + 0.012f) * 2f, 0.016f, 0.024f), CrispBoxHull.CHROME, ty = 0.434f, tz = hull.frontZAt(0f, 0.074f))
        c.addChrome(MeshBuilder.createBox((params.tailHalfW + 0.012f) * 2f, 0.016f, 0.024f), CrispBoxHull.CHROME, ty = 0.434f, tz = hull.rearZAt(0f, 0.074f))

        addFrontDetails(c)
        addRearDetails(c, extraDecals)
        hull.addCrispGreenhouse(c, p)
        addCPillarVents(c)

        return CarBlueprint(
            style = CarBodyStyle.CHEVETTE,
            wheelStyle = WheelStyle.STEELIE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = params.yFrontTop + params.roofCrownY,
            hoodY = params.yBeltFront,
            lengthZ = 4.18f
        )
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)

        // Lower front valance cooling slot
        c.addTrim(MeshBuilder.createBox(0.86f, 0.044f, 0.020f), CrispBoxHull.GRILLE_DARK, ty = 0.295f, tz = zF + 0.002f)

        // Wide black slatted Chevrolet grille with chrome bowtie emblem
        c.addTrim(MeshBuilder.createBox(0.88f, 0.165f, 0.024f), CrispBoxHull.GRILLE_DARK, ty = 0.558f, tz = zF)
        for (i in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.86f, 0.012f, 0.028f), 0xFF282F3B.toInt(), ty = 0.558f + i * 0.028f, tz = zF + 0.004f)
        }
        c.addChrome(MeshBuilder.createBox(0.082f, 0.024f, 0.022f), CrispBoxHull.CHROME, ty = 0.558f, tz = zF + 0.016f)
        c.addChrome(MeshBuilder.createBox(0.036f, 0.032f, 0.022f), CrispBoxHull.CHROME, ty = 0.558f, tz = zF + 0.016f)

        // Rectangular headlamps + orange corner indicators
        for (side in floatArrayOf(-1f, 1f)) {
            val zH = hull.frontZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.320f, 0.165f, 0.024f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.605f, ty = 0.558f, tz = zH)
            c.addHead(MeshBuilder.createBox(0.215f, 0.140f, 0.026f), CrispBoxHull.HEAD_WHITE, tx = side * 0.562f, ty = 0.558f, tz = zH + 0.006f)
            c.addAmber(MeshBuilder.createBox(0.078f, 0.140f, 0.034f), CrispBoxHull.HEAD_AMBER, tx = side * 0.715f, ty = 0.558f, tz = zH + 0.002f)
            c.addClearLens(MeshBuilder.createBox(0.304f, 0.146f, 0.010f), 0xFFEEF6FF.toInt(), tx = side * 0.605f, ty = 0.558f, tz = zH + 0.018f)
        }
    }

    private fun addRearDetails(c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>) {
        val zR = hull.rearZAt(0f, 0.006f)

        // Trunk lock keyhole + subtle rear panel recess
        c.addChrome(MeshBuilder.createCylinder(0.012f, 0.012f, 0.020f, 8), CrispBoxHull.CHROME, ty = 0.720f, tz = zR - 0.006f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createBox(0.42f, 0.140f, 0.010f), CrispBoxHull.DARK_TRIM, ty = 0.595f, tz = zR + 0.001f)

        // Wide horizontal 3-band segmented Chevette rear taillights (amber top, red middle, clear bottom)
        for (side in floatArrayOf(-1f, 1f)) {
            val tz = hull.rearZAt(0.76f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.365f, 0.195f, 0.028f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.592f, ty = 0.595f, tz = tz)
            c.addAmber(MeshBuilder.createBox(0.340f, 0.052f, 0.032f), CrispBoxHull.HEAD_AMBER, tx = side * 0.592f, ty = 0.654f, tz = tz - 0.004f)
            c.addTail(MeshBuilder.createBox(0.340f, 0.062f, 0.032f), CrispBoxHull.TAIL_RED, tx = side * 0.592f, ty = 0.595f, tz = tz - 0.004f)
            c.addChrome(MeshBuilder.createBox(0.340f, 0.046f, 0.032f), CrispBoxHull.REV_CLEAR, tx = side * 0.592f, ty = 0.536f, tz = tz - 0.004f)
            c.addTrim(MeshBuilder.createBox(0.348f, 0.009f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.592f, ty = 0.626f, tz = tz - 0.008f)
            c.addTrim(MeshBuilder.createBox(0.348f, 0.009f, 0.034f), CrispBoxHull.TAIL_DARK, tx = side * 0.592f, ty = 0.562f, tz = tz - 0.008f)
            c.addClearLens(MeshBuilder.createBox(0.344f, 0.178f, 0.008f), 0xFFFFEEEE.toInt(), tx = side * 0.592f, ty = 0.595f, tz = tz - 0.018f)
        }

        hull.addRearPlate(c, extraDecals, y = 0.595f, z = zR - 0.008f, w = 0.34f, h = 0.098f)
        hull.addExhaust(c, x = 0.44f, y = 0.215f, zEnd = hull.rearZAt(0.55f, 0.070f), r = 0.025f)
    }

    private fun addCPillarVents(c: CarMeshCollector) {
        // Signature black louvered air vents tucked along Chevette C-pillars matching `img_ref_chevette`
        for (side in floatArrayOf(-1f, 1f)) {
            for (i in 0..3) {
                val t = 0.30f + i * 0.14f
                val z = params.zRearBot + (params.zRearTop - params.zRearBot) * t + 0.06f
                val y = params.yRearBot + (params.yRearTopRoof - params.yRearBot) * t
                val w = params.wRearBot + (params.wRearTop - params.wRearBot) * t
                c.addTrim(
                    MeshBuilder.createBox(0.016f, 0.018f, 0.065f),
                    CrispBoxHull.RUBBER_BLACK,
                    tx = side * (w + 0.008f), ty = y, tz = z
                )
            }
        }
    }
}
