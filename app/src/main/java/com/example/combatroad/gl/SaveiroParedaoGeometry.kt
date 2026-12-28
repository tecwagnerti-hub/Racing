package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Crisp slammed boxy rebuild of the VW Saveiro Quadrada 1.8 "Paredão"
 * modeled directly from the user's attached cyan 4-view reference sheet.
 * Rear 2x2 color-framed woofer wall aligns cleanly with CarBuilder's animated bass rig.
 */
object SaveiroParedaoGeometry {

    private val params = CrispBoxParams(
        frontAxleZ = 1.34f,
        rearAxleZ = -1.32f,
        wheelRadius = 0.335f,
        wheelWidth = 0.250f,
        wheelTrackX = 0.845f,
        archClearance = 0.036f,

        zFront = 2.04f,
        zRear = -2.06f,
        zCowl = 0.80f,

        yRocker = 0.195f,
        yFrontNose = 0.695f,
        yBeltFront = 0.835f,
        yBeltRear = 0.855f,
        yRearTop = 0.855f,

        halfWidth = 0.845f,
        noseHalfW = 0.822f,
        tailHalfW = 0.822f,
        cornerChamferZ = 0.026f,
        flankBulge = 0.010f,
        creaseRatio = 0.72f,

        // Single 2-door boxy Saveiro Quadrada cab
        zFrontBot = 0.80f, yFrontBot = 0.835f, wFrontBot = 0.795f,
        zFrontTop = 0.28f, yFrontTop = 1.345f, wFrontTop = 0.675f,
        zRearTop = -0.34f, yRearTopRoof = 1.340f, wRearTop = 0.675f,
        zRearBot = -0.44f, yRearBot = 0.855f, wRearBot = 0.795f,
        roofCrownY = 0.008f,
        wsCrownZ = 0.010f,
        rgCrownZ = 0.006f,

        bPillarZ = -0.36f,
        trimIsChrome = false,
        archFlareOut = 0.014f,
        archLipWidth = 0.028f,
        cPillarBotZSpan = 0.14f,
        cPillarTopZSpan = 0.10f,
        mirrorZ = 0.62f,
        mirrorY = 0.880f,
        mirrorChrome = false,
        handleZ = -0.18f,
        handleY = 0.745f,
        handleChrome = false,
        isPickupBed = true,
        bedFrontZ = -0.44f,
        bedFloorY = 0.58f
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
        hull.addHoodAndFrontFascia(c, p, fasciaBotY = 0.245f, centerRidge = 0.008f)

        addBodyColorBumpers(c, p)
        addFrontDetails(c)
        addPickupBedAndRearDetails(c, p, extraDecals)
        addParedaoSpeakerWall(c)
        hull.addCrispGreenhouse(c, p)

        // Subtle side horizontal lower door crease molding line
        for (side in floatArrayOf(-1f, 1f)) {
            val midZ = 0.12f
            val sx = side * (hull.flankXAt(midZ, 0.44f) + 0.006f)
            c.addBody(MeshBuilder.createBox(0.016f, 0.024f, 1.32f), p, tx = sx, ty = 0.44f, tz = midZ)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.010f, 1.30f), CrispBoxHull.DARK_TRIM, tx = sx + side * 0.004f, ty = 0.44f, tz = midZ)
        }

        return CarBlueprint(
            style = CarBodyStyle.SAVEIRO_PAREDAO,
            wheelStyle = WheelStyle.MUSCLE_5SPOKE,
            wheelRadius = params.wheelRadius,
            wheelWidth = params.wheelWidth,
            wheelTrackX = params.wheelTrackX,
            frontAxleZ = params.frontAxleZ,
            rearAxleZ = params.rearAxleZ,
            roofY = 1.94f,
            hoodY = params.yBeltFront,
            lengthZ = 4.20f
        )
    }

    private fun addBodyColorBumpers(c: CarMeshCollector, bodyCol: Int) {
        val wF = params.noseHalfW + 0.014f
        val zF = hull.frontZAt(0f, 0.072f)
        // Boxy painted wraparound front bumper + sharp horizontal groove + lower chin lip spoiler
        c.addBody(MeshBuilder.createBox(wF * 2f, 0.215f, 0.140f), bodyCol, ty = 0.345f, tz = zF - 0.028f)
        c.addTrim(MeshBuilder.createBox(wF * 2f + 0.008f, 0.018f, 0.024f), CrispBoxHull.DARK_TRIM, ty = 0.422f, tz = zF + 0.036f)
        c.addTrim(MeshBuilder.createBox(wF * 2f - 0.04f, 0.012f, 0.020f), CrispBoxHull.DARK_TRIM, ty = 0.352f, tz = zF + 0.038f)
        // Low slammed chin lip spoiler
        c.addBody(MeshBuilder.createBox(wF * 2f - 0.02f, 0.068f, 0.130f), bodyCol, ty = 0.220f, tz = zF - 0.018f)
        // Wide black lower intake slot
        c.addTrim(MeshBuilder.createBox(0.92f, 0.074f, 0.028f), CrispBoxHull.GRILLE_DARK, ty = 0.292f, tz = zF + 0.038f)
        c.addBody(MeshBuilder.createBox(0.94f, 0.014f, 0.028f), bodyCol, ty = 0.292f, tz = zF + 0.040f)
        // Twin rectangular clear fog lamps + painted bumper wrap returns
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.165f, 0.064f, 0.028f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.56f, ty = 0.292f, tz = zF + 0.038f)
            c.addHead(MeshBuilder.createBox(0.145f, 0.048f, 0.028f), CrispBoxHull.HEAD_WHITE, tx = side * 0.56f, ty = 0.292f, tz = zF + 0.042f)
            c.addClearLens(MeshBuilder.createBox(0.150f, 0.052f, 0.008f), 0xFFEEF6FF.toInt(), tx = side * 0.56f, ty = 0.292f, tz = zF + 0.054f)
            // Front bumper wrap return flush against flank
            c.addBody(MeshBuilder.createBox(0.032f, 0.215f, 0.34f), bodyCol, tx = side * (params.noseHalfW + 0.006f), ty = 0.345f, tz = zF - 0.22f)
            c.addBody(MeshBuilder.createBox(0.028f, 0.068f, 0.32f), bodyCol, tx = side * (params.noseHalfW + 0.004f), ty = 0.220f, tz = zF - 0.21f)
        }

        // Boxy painted wraparound rear bumper with recessed plate bay
        val wR = params.tailHalfW + 0.014f
        val zR = hull.rearZAt(0f, 0.068f)
        c.addBody(MeshBuilder.createBox(wR * 2f, 0.215f, 0.130f), bodyCol, ty = 0.345f, tz = zR + 0.026f)
        c.addTrim(MeshBuilder.createBox(wR * 2f + 0.008f, 0.018f, 0.022f), CrispBoxHull.DARK_TRIM, ty = 0.422f, tz = zR - 0.032f)
        c.addBody(MeshBuilder.createBox(wR * 2f - 0.04f, 0.048f, 0.112f), bodyCol, ty = 0.228f, tz = zR + 0.034f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createBox(0.032f, 0.215f, 0.36f), bodyCol, tx = side * (params.tailHalfW + 0.006f), ty = 0.345f, tz = zR + 0.23f)
        }
    }

    private fun addFrontDetails(c: CarMeshCollector) {
        val zF = hull.frontZAt(0f, 0.008f)
        // Black horizontal slatted VW Quadrado grille
        c.addTrim(MeshBuilder.createBox(0.84f, 0.145f, 0.026f), CrispBoxHull.GRILLE_DARK, ty = 0.562f, tz = zF)
        for (i in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.82f, 0.012f, 0.030f), 0xFF28303D.toInt(), ty = 0.562f + i * 0.026f, tz = zF + 0.004f)
        }
        // Round chrome VW badge
        c.addTrim(MeshBuilder.createCylinder(0.056f, 0.056f, 0.020f, 16), CrispBoxHull.RUBBER_BLACK, ty = 0.562f, tz = zF + 0.010f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createTorus(0.051f, 0.006f, 6, 16), CrispBoxHull.CHROME, ty = 0.562f, tz = zF + 0.018f)
        c.addChrome(MeshBuilder.createBox(0.011f, 0.056f, 0.010f), CrispBoxHull.CHROME, tx = -0.012f, ty = 0.562f, tz = zF + 0.018f, rz = 0.36f)
        c.addChrome(MeshBuilder.createBox(0.011f, 0.056f, 0.010f), CrispBoxHull.CHROME, tx = 0.012f, ty = 0.562f, tz = zF + 0.018f, rz = -0.36f)

        // Flush rectangular headlamps + outer orange corner turn signals
        for (side in floatArrayOf(-1f, 1f)) {
            val hz = hull.frontZAt(0.74f, 0.008f)
            c.addTrim(MeshBuilder.createBox(0.285f, 0.145f, 0.028f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.575f, ty = 0.562f, tz = hz)
            c.addHead(MeshBuilder.createBox(0.258f, 0.122f, 0.028f), CrispBoxHull.HEAD_WHITE, tx = side * 0.575f, ty = 0.562f, tz = hz + 0.006f)
            c.addClearLens(MeshBuilder.createBox(0.264f, 0.126f, 0.008f), 0xFFEEF6FF.toInt(), tx = side * 0.575f, ty = 0.562f, tz = hz + 0.020f)

            val sz = hull.frontZAt(0.94f, 0.006f)
            c.addTrim(MeshBuilder.createBox(0.095f, 0.145f, 0.044f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.768f, ty = 0.562f, tz = sz - 0.008f)
            c.addAmber(MeshBuilder.createBox(0.082f, 0.122f, 0.044f), CrispBoxHull.HEAD_AMBER, tx = side * 0.768f, ty = 0.562f, tz = sz - 0.004f)
        }
    }

    private fun addPickupBedAndRearDetails(
        c: CarMeshCollector,
        bodyCol: Int,
        extraDecals: MutableList<Pair<Int, MeshData>>
    ) {
        val bedLen = params.bedFrontZ - params.zRear
        val bedMidZ = (params.bedFrontZ + params.zRear) * 0.5f

        // Dark painted pickup bed floor + inner bed wall panels + bulkhead behind cab
        c.addTrim(MeshBuilder.createBox(params.halfWidth * 1.88f, 0.06f, bedLen), CrispBoxHull.WELL_DARK, ty = params.bedFloorY - 0.02f, tz = bedMidZ)
        c.addBody(MeshBuilder.createBox(params.halfWidth * 1.92f, 0.28f, 0.08f), bodyCol, ty = params.bedFloorY + 0.14f, tz = params.bedFrontZ - 0.02f)
        for (side in floatArrayOf(-1f, 1f)) {
            val ix = side * (params.halfWidth - 0.065f)
            c.addTrim(MeshBuilder.createBox(0.06f, 0.29f, bedLen - 0.06f), CrispBoxHull.DARK_TRIM, tx = ix, ty = 0.715f, tz = bedMidZ)
            // Top bed rail cap
            c.addTrim(MeshBuilder.createBox(0.072f, 0.024f, bedLen + 0.02f), CrispBoxHull.RUBBER_BLACK, tx = side * (params.halfWidth - 0.048f), ty = params.yBeltRear + 0.008f, tz = bedMidZ)
            // Cab-rear vertical rollbar frame hugging the B/C cab pillar
            c.addTrim(MeshBuilder.createBox(0.036f, 0.50f, 0.036f), CrispBoxHull.RUBBER_BLACK, tx = side * 0.705f, ty = 1.09f, tz = params.bedFrontZ - 0.02f)
        }
        // Horizontal rollbar top bar just above cab roof
        c.addTrim(MeshBuilder.createBox(1.42f, 0.034f, 0.034f), CrispBoxHull.RUBBER_BLACK, ty = 1.355f, tz = params.bedFrontZ - 0.02f)

        // Low painted tailgate sill framing the bottom of the speaker wall + outer corner columns
        val zRear = hull.rearZAt(0f, 0.004f)
        c.addBody(MeshBuilder.createBox(params.tailHalfW * 1.94f, 0.12f, 0.09f), bodyCol, ty = 0.515f, tz = zRear + 0.04f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createBox(0.115f, 0.34f, 0.10f), bodyCol, tx = side * (params.tailHalfW - 0.055f), ty = 0.690f, tz = zRear + 0.042f)
            // Tall vertical Saveiro Quadrada taillights (top amber, mid clear reverse, lower red)
            val tx = side * (params.tailHalfW - 0.055f)
            val tz = hull.rearZAt(0.92f, 0.010f)
            c.addTrim(MeshBuilder.createBox(0.105f, 0.310f, 0.036f), CrispBoxHull.RUBBER_BLACK, tx = tx, ty = 0.685f, tz = tz)
            c.addAmber(MeshBuilder.createBox(0.082f, 0.088f, 0.036f), CrispBoxHull.HEAD_AMBER, tx = tx, ty = 0.785f, tz = tz - 0.006f)
            c.addChrome(MeshBuilder.createBox(0.082f, 0.048f, 0.036f), CrispBoxHull.REV_CLEAR, tx = tx, ty = 0.710f, tz = tz - 0.006f)
            c.addTail(MeshBuilder.createBox(0.082f, 0.145f, 0.036f), CrispBoxHull.TAIL_RED, tx = tx, ty = 0.612f, tz = tz - 0.006f)
            c.addClearLens(MeshBuilder.createBox(0.088f, 0.292f, 0.008f), 0xFFFFEEEE.toInt(), tx = tx, ty = 0.685f, tz = tz - 0.024f)
        }

        // License plate recessed into rear bumper + left exhaust pipe
        val zBumperFace = hull.rearZAt(0f, 0.102f)
        hull.addRearPlate(c, extraDecals, y = 0.352f, z = zBumperFace, w = 0.32f, h = 0.095f)
        hull.addExhaust(c, x = -0.44f, y = 0.205f, zEnd = hull.rearZAt(0.54f, 0.085f), r = 0.028f)
    }

    /**
     * Massive tall matte-charcoal Paredão speaker cabinet with vertical tie-down straps,
     * 2x2 color-framed giant woofer compartments (Blue, Yellow, Cyan, Red), and
     * top horn tweeter/corneta bar matching the attached reference sheet.
     */
    private fun addParedaoSpeakerWall(c: CarMeshCollector) {
        val cabW = 1.42f
        val cabH = 1.34f
        val cabD = 1.24f
        val cabY = 0.60f + cabH * 0.5f   // y in [0.60, 1.94]
        val cabZ = -1.24f                // z in [-1.86, -0.62]
        val zRearWall = cabZ - cabD * 0.5f // -1.86f
        val cabCol = 0xFF282E36.toInt()
        val innerCol = 0xFF0E1217.toInt()
        val strapCol = 0xFF14181F.toInt()

        // Main dark matte cabinet shell
        c.addTrim(MeshBuilder.createBox(cabW, cabH, cabD), cabCol, ty = cabY, tz = cabZ)
        // Subtle front center seam visible from front 3/4 view
        c.addTrim(MeshBuilder.createBox(0.016f, cabH + 0.004f, 0.020f), strapCol, ty = cabY, tz = cabZ + cabD * 0.5f + 0.002f)
        // Vertical dark tie-down straps down both sides and over top
        for (side in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-0.96f, -1.52f)) {
                c.addTrim(MeshBuilder.createBox(0.026f, cabH + 0.016f, 0.064f), strapCol, tx = side * (cabW * 0.5f + 0.008f), ty = cabY, tz = sz)
                c.addTrim(MeshBuilder.createBox(cabW * 0.5f + 0.02f, 0.022f, 0.064f), strapCol, tx = side * cabW * 0.25f, ty = cabY + cabH * 0.5f + 0.008f, tz = sz)
            }
        }

        // 2x2 Giant Color-Framed Woofer Baffles on rear wall (centers align with CarBuilder animated cones!)
        data class Baffle(val cx: Float, val cy: Float, val color: Int)
        val baffles = listOf(
            Baffle(-0.35f, 1.44f, 0xFF2B79B8.toInt()), // Top-left: Blue
            Baffle(0.35f, 1.44f, 0xFFF2C94C.toInt()),  // Top-right: Yellow
            Baffle(-0.35f, 0.92f, 0xFF2D9CDB.toInt()), // Bottom-left: Cyan-Blue
            Baffle(0.35f, 0.92f, 0xFFEB5757.toInt())   // Bottom-right: Crimson Red
        )
        val bSize = 0.64f
        val barT = 0.056f
        for (b in baffles) {
            // Colored outer frame bars (top, bottom, left, right)
            c.addTrim(MeshBuilder.createBox(bSize, barT, 0.036f), b.color, tx = b.cx, ty = b.cy + bSize * 0.5f - barT * 0.5f, tz = zRearWall - 0.014f)
            c.addTrim(MeshBuilder.createBox(bSize, barT, 0.036f), b.color, tx = b.cx, ty = b.cy - bSize * 0.5f + barT * 0.5f, tz = zRearWall - 0.014f)
            c.addTrim(MeshBuilder.createBox(barT, bSize, 0.036f), b.color, tx = b.cx - bSize * 0.5f + barT * 0.5f, ty = b.cy, tz = zRearWall - 0.014f)
            c.addTrim(MeshBuilder.createBox(barT, bSize, 0.036f), b.color, tx = b.cx + bSize * 0.5f - barT * 0.5f, ty = b.cy, tz = zRearWall - 0.014f)
            // 4 diagonal colored corner gussets matching the chamfered square frame in the reference
            for (sx in floatArrayOf(-1f, 1f)) {
                for (sy in floatArrayOf(-1f, 1f)) {
                    c.addTrim(
                        MeshBuilder.createBox(0.18f, 0.072f, 0.036f),
                        b.color,
                        tx = b.cx + sx * 0.22f,
                        ty = b.cy + sy * 0.22f,
                        tz = zRearWall - 0.014f,
                        rz = (if (sx * sy > 0f) -0.785f else 0.785f)
                    )
                }
            }
            // Deep recessed dark backing cavity behind animated woofer cone
            c.addTrim(MeshBuilder.createBox(bSize - barT * 1.4f, bSize - barT * 1.4f, 0.022f), innerCol, tx = b.cx, ty = b.cy, tz = zRearWall - 0.004f)
            c.addChrome(MeshBuilder.createTorus(0.245f, 0.016f, 6, 18), 0xFF475569.toInt(), tx = b.cx, ty = b.cy, tz = zRearWall - 0.020f)
        }

        // Top colorful horn tweeter / corneta rack bar (y = 1.77..1.93f)
        val rackY = 1.855f
        c.addTrim(MeshBuilder.createBox(cabW, 0.165f, 0.032f), innerCol, ty = rackY, tz = zRearWall - 0.010f)
        val cellCols = intArrayOf(
            0xFFEB5757.toInt(), // Red
            0xFF2D9CDB.toInt(), // Blue
            0xFF3A414C.toInt(), // Dark horn
            0xFF3A414C.toInt(), // Dark horn
            0xFF2D9CDB.toInt(), // Blue
            0xFFF2C94C.toInt()  // Yellow
        )
        val cellW = 0.224f
        for (i in cellCols.indices) {
            val cx = -0.56f + i * cellW
            val col = cellCols[i]
            // Cell colored frame
            c.addTrim(MeshBuilder.createBox(cellW - 0.014f, 0.142f, 0.024f), col, tx = cx, ty = rackY, tz = zRearWall - 0.016f)
            if (i == 2 || i == 3) {
                // Center twin square cornetas
                c.addTrim(MeshBuilder.createBox(0.155f, 0.105f, 0.028f), innerCol, tx = cx, ty = rackY, tz = zRearWall - 0.022f)
                c.addChrome(MeshBuilder.createBox(0.050f, 0.044f, 0.028f), 0xFF64748B.toInt(), tx = cx, ty = rackY, tz = zRearWall - 0.024f)
            } else {
                // Round tweeter horn with chrome phase plug
                c.addTrim(MeshBuilder.createCylinder(0.056f, 0.056f, 0.026f, 12), innerCol, tx = cx, ty = rackY, tz = zRearWall - 0.020f, rx = PI.toFloat() * 0.5f)
                c.addChrome(MeshBuilder.createCylinder(0.022f, 0.022f, 0.028f, 10), CrispBoxHull.CHROME, tx = cx, ty = rackY, tz = zRearWall - 0.024f, rx = PI.toFloat() * 0.5f)
            }
        }
    }
}
