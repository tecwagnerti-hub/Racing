package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Rebuilt-from-scratch Ford Ka 2-door hatchback 3D geometry matching the 4-view reference sheet:
 * - Short-overhang egg/bubble silhouette with fully body-colored bumpers, flared arches & mirrors
 * - Smooth steeply sloped rounded hood dipping into almond/teardrop dual-tone headlights
 * - Slim smiling upper oval grille + wide lower slatted bumper air intake (clean front fascia)
 * - Domed roofline with crisp A-pillars, dark B-pillars, triangular rear quarter glass,
 *   and translucent tinted glazing revealing sculpted dashboard, steering wheel, seats & parcel shelf
 * - Sculpted wide rear haunches, recessed tailgate/bumper contour, roof brake light,
 *   and high-mounted teardrop/angular red-amber-clear corner taillights
 * - Crisp 5-spoke silver alloy wheels (WheelStyle.FORGED_SPOKE)
 */
object FordKaGeometry {

    private const val FRONT_AXLE_Z = 1.24f
    private const val REAR_AXLE_Z = -1.20f
    private const val WHEEL_RADIUS = 0.335f
    private const val WHEEL_WIDTH = 0.235f
    private const val WHEEL_TRACK_X = 0.805f

    private const val HALF_W = 0.865f
    private const val Z_FRONT = 1.72f
    private const val Z_REAR = -1.70f
    private const val Z_COWL = 0.72f
    private const val Y_ROCKER = 0.22f
    private const val Y_BELT_FRONT = 0.83f
    private const val Y_BELT_MID = 0.87f
    private const val Y_BELT_REAR = 0.96f
    private const val Y_NOSE_TOP = 0.56f
    private const val ROOF_Y = 1.43f

    private const val Z_FRONT_TOP = 0.14f
    private const val Y_FRONT_TOP = 1.375f
    private const val W_FRONT_TOP = 0.605f

    private const val Z_MID_ROOF = -0.34f
    private const val Y_MID_ROOF = 1.425f
    private const val W_MID_ROOF = 0.618f

    private const val Z_REAR_TOP = -1.20f
    private const val Y_REAR_TOP = 1.355f
    private const val W_REAR_TOP = 0.578f

    private const val Z_FRONT_BOT = 0.74f
    private const val Y_FRONT_BOT = 0.84f
    private const val W_FRONT_BOT = 0.775f

    private const val Z_REAR_BOT = -1.56f
    private const val Y_REAR_BOT = 0.965f
    private const val W_REAR_BOT = 0.705f

    private const val Z_MID_BELT = -0.32f
    private const val W_MID_BELT = 0.800f

    private const val ROOF_CROWN_Y = 0.044f
    private const val WS_CROWN_Z = 0.064f
    private const val RG_CROWN_Z = 0.048f

    fun assembleFordKa(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        tintedGlassParts: MutableList<MeshData>,
        glassParts: MutableList<MeshData>,
        clearLensParts: MutableList<MeshData>
    ): CarBlueprint {
        val p = spec.primaryHex
        val darkTrim = 0xFF1A1F28.toInt()
        val rubberDark = 0xFF12161E.toInt()
        val wellDark = 0xFF0A0D12.toInt()
        val grilleDark = 0xFF0E1218.toInt()
        val interiorDark = 0xFF202630.toInt()
        val seatDark = 0xFF2D3542.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val glassTint = 0xFF2E3B4A.toInt()
        val headCream = 0xFFFFF6CF.toInt()
        val headAmber = 0xFFF59E0B.toInt()
        val tailRed = 0xFFD92626.toInt()
        val tailHousing = 0xFF561014.toInt()
        val revClear = 0xFFE8EEF5.toInt()

        val c = CarMeshCollector(
            bodyParts = bodyParts,
            trimParts = trimParts,
            headParts = headParts,
            tailParts = tailParts,
            chromeParts = chromeParts,
            amberParts = amberParts,
            defaultBody = p,
            defaultTrim = darkTrim,
            defaultChrome = chrome,
            defaultHead = headCream,
            defaultTail = tailRed,
            defaultAmber = headAmber,
            tintedGlassParts = tintedGlassParts,
            defaultGlass = glassTint,
            glassParts = glassParts,
            clearLensParts = clearLensParts
        )

        // 1. Inset underbody floorpan & closed dark wheelhouse liners
        addUnderbodyAndWheelWells(c, wellDark)

        // 2. Sculpted egg-profile flanks with body-colored rounded arches & rocker sills
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildFlank(side), p)
            c.addBody(buildArchFlare(side, FRONT_AXLE_Z, flare = 0.044f), p)
            c.addBody(buildArchFlare(side, REAR_AXLE_Z, flare = 0.048f), p)
            // Smooth body-colored rocker sill beam linking both wheel arches
            c.addBody(
                MeshBuilder.createTaperedBox(0.115f, 0.095f, 1.66f, 0.88f, 0.96f),
                p,
                tx = side * (HALF_W - 0.056f),
                ty = Y_ROCKER + 0.042f,
                tz = (FRONT_AXLE_Z + REAR_AXLE_Z) * 0.5f
            )
            // Subtle lower dark under-sill shadow lip
            c.addTrim(
                MeshBuilder.createBox(0.08f, 0.032f, 1.56f),
                rubberDark,
                tx = side * (HALF_W - 0.095f),
                ty = Y_ROCKER - 0.008f,
                tz = (FRONT_AXLE_Z + REAR_AXLE_Z) * 0.5f
            )
            addDoorDetails(c, side, p, darkTrim, rubberDark)
            addSideMirror(c, side, p, darkTrim, rubberDark)
        }

        // 3. Steeply sloped rounded Ka hood + black cowl + twin windshield wipers
        c.addBody(buildHood(), p)
        addHoodSeamsAndCowl(c, rubberDark)

        // 4. Sculpted body-colored wraparound front bumper + smiling dual grilles + headlights
        c.addBody(buildFrontBumper(), p)
        addFrontGrilles(c, grilleDark, darkTrim)
        addFrontHeadlights(c, grilleDark, headCream, headAmber)

        // 5. Rounded curved rear hatch, sculpted rear bumper, corner taillights & 3rd brake light
        c.addBody(buildRearHatchPanel(), p)
        c.addBody(buildRearBumper(), p)
        addRearDetails(c, darkTrim, rubberDark, grilleDark, chrome, tailRed, tailHousing, headAmber, revClear, extraDecals)

        // 6. Full egg-domed greenhouse: interior + tinted glass + painted roof & A/B/C pillars
        addInterior(c, interiorDark, seatDark, rubberDark, chrome)
        addGreenhouseGlass(c, glassTint, rubberDark)
        addRoofAndPillars(c, p, darkTrim, rubberDark)

        return CarBlueprint(
            style = CarBodyStyle.KA_BARATINHA,
            wheelStyle = WheelStyle.FORGED_SPOKE,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y + 0.04f,
            hoodY = 0.85f,
            lengthZ = 3.56f
        )
    }

    private fun addUnderbodyAndWheelWells(c: CarMeshCollector, wellDark: Int) {
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.24f,
                yBottom = Y_ROCKER - 0.01f,
                zRear = -1.46f,
                yRearTop = 0.72f,
                zRearTop = -1.26f,
                yBeltMid = 0.74f,
                zCowl = 0.60f,
                yCowlTop = 0.73f,
                zFront = 1.48f,
                yFrontTop = 0.48f,
                topTaperX = 0.14f
            ),
            wellDark
        )
        // Rear axle beam tucked underneath for authentic rear view silhouette
        c.addTrim(
            MeshBuilder.createCylinder(0.036f, 0.036f, 1.32f, 8),
            wellDark,
            tx = 0f,
            ty = WHEEL_RADIUS - 0.05f,
            tz = REAR_AXLE_Z,
            rz = PI.toFloat() * 0.5f
        )
        // Closed inner cylindrical wheelhouse liners hugging behind every tire
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(WHEEL_RADIUS + 0.048f, WHEEL_RADIUS + 0.048f, 0.28f, 18),
                    wellDark,
                    tx = side * (WHEEL_TRACK_X - 0.20f),
                    ty = WHEEL_RADIUS + 0.01f,
                    tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }
    }

    private fun buildFlank(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.052f
        val zList = ArrayList<Float>()
        fun addArc(cz: Float) {
            for (k in 0..10) {
                val ang = PI.toFloat() * (1f - k / 10f)
                zList.add(cz + cos(ang) * archR)
            }
        }
        zList.add(Z_FRONT)
        zList.add((Z_FRONT + FRONT_AXLE_Z + archR) * 0.5f)
        addArc(FRONT_AXLE_Z)
        zList.add(FRONT_AXLE_Z - archR - 0.14f)
        zList.add(0.45f)
        zList.add(-0.08f)
        zList.add(-0.56f)
        zList.add(REAR_AXLE_Z + archR + 0.14f)
        addArc(REAR_AXLE_Z)
        zList.add((Z_REAR + REAR_AXLE_Z - archR) * 0.5f)
        zList.add(Z_REAR)
        val sortedZ = zList.sortedDescending()

        val grid = ArrayList<List<FloatArray>>(sortedZ.size)
        for (z in sortedZ) {
            val yTop = when {
                z >= Z_COWL -> {
                    val t = ((z - Z_COWL) / max(0.05f, Z_FRONT - Z_COWL)).coerceIn(0f, 1f)
                    Y_BELT_FRONT + (Y_NOSE_TOP - Y_BELT_FRONT) * (t * 0.72f + t * t * 0.28f)
                }
                z >= Z_MID_BELT -> {
                    val t = ((z - Z_MID_BELT) / max(0.05f, Z_COWL - Z_MID_BELT)).coerceIn(0f, 1f)
                    Y_BELT_MID + (Y_BELT_FRONT - Y_BELT_MID) * t
                }
                else -> {
                    val t = ((Z_MID_BELT - z) / max(0.05f, Z_MID_BELT - Z_REAR)).coerceIn(0f, 1f)
                    Y_BELT_MID + (Y_BELT_REAR - Y_BELT_MID) * (t * 0.85f + t * t * 0.15f)
                }
            }
            val yBot = when {
                abs(z - FRONT_AXLE_Z) < archR - 0.004f -> {
                    val dz = z - FRONT_AXLE_Z
                    WHEEL_RADIUS + sqrt((archR * archR - dz * dz).coerceAtLeast(0f))
                }
                abs(z - REAR_AXLE_Z) < archR - 0.004f -> {
                    val dz = z - REAR_AXLE_Z
                    WHEEL_RADIUS + sqrt((archR * archR - dz * dz).coerceAtLeast(0f))
                }
                else -> Y_ROCKER
            }
            val tF = ((z - FRONT_AXLE_Z) / max(0.05f, Z_FRONT - FRONT_AXLE_Z)).coerceIn(0f, 1f)
            val tR = ((REAR_AXLE_Z - z) / max(0.05f, REAR_AXLE_Z - Z_REAR)).coerceIn(0f, 1f)
            // Classic Ka egg planform: wider across the hips/doors, softly rounded nose & tail
            val doorCurve = sin(((z - Z_REAR) / (Z_FRONT - Z_REAR)).coerceIn(0f, 1f) * PI.toFloat())
            val hw = HALF_W - 0.018f * (1f - doorCurve) - 0.175f * tF * tF - 0.155f * tR * tR
            val rearHipBonus = if (z < -0.60f && z > -1.52f) {
                0.016f * sin(((z + 1.52f) / 0.92f).coerceIn(0f, 1f) * PI.toFloat())
            } else 0f

            val span = (yTop - yBot).coerceAtLeast(0.06f)
            val yLow = yBot + span * 0.28f
            val yMid = yBot + span * 0.56f
            val yShoulder = yBot + span * 0.84f
            val yUnder = (yBot - 0.012f).coerceAtLeast(Y_ROCKER - 0.01f)

            grid.add(
                listOf(
                    floatArrayOf(side * (hw - 0.068f), yUnder, z),
                    floatArrayOf(side * (hw - 0.010f), yBot, z),
                    floatArrayOf(side * (hw + 0.036f + rearHipBonus), yLow, z),
                    floatArrayOf(side * (hw + 0.058f + rearHipBonus * 1.15f), yMid, z),
                    floatArrayOf(side * (hw + 0.020f + rearHipBonus * 0.6f), yShoulder, z),
                    floatArrayOf(side * (hw - 0.072f), yTop, z),
                    floatArrayOf(side * (hw - 0.165f), yTop - 0.014f, z)
                )
            )
        }
        val mainFlank = MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
        val frontPts = grid.first()
        val rearPts = grid.last()
        val frontInner = frontPts.map { pt -> floatArrayOf(pt[0] - side * 0.16f, pt[1], pt[2] - 0.03f) }
        val rearInner = rearPts.map { pt -> floatArrayOf(pt[0] - side * 0.16f, pt[1], pt[2] + 0.03f) }
        val frontCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(frontInner, frontPts) else listOf(frontPts, frontInner),
            outX = 0f, outY = 0f, outZ = 1f
        )
        val rearCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(rearPts, rearInner) else listOf(rearInner, rearPts),
            outX = 0f, outY = 0f, outZ = -1f
        )
        return MeshBuilder.merge(listOf(mainFlank, frontCap, rearCap))
    }

    private fun buildArchFlare(side: Float, cz: Float, flare: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.049f
        val rOut = archR + 0.052f
        val segs = 16
        val baseX = HALF_W - 0.004f
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val ca = cos(a)
            val sa = sin(a)
            val zIn = cz + ca * archR
            val yIn = (WHEEL_RADIUS + sa * archR).coerceAtLeast(Y_ROCKER)
            val zOut = cz + ca * rOut
            val yOut = (WHEEL_RADIUS + sa * rOut).coerceAtLeast(Y_ROCKER)
            val flareT = 0.70f + 0.30f * sa
            grid.add(
                listOf(
                    floatArrayOf(side * (baseX - 0.024f), yIn, zIn),
                    floatArrayOf(side * (baseX + flare * flareT), (yIn + yOut) * 0.5f, (zIn + zOut) * 0.5f),
                    floatArrayOf(side * (baseX + 0.006f), yOut, zOut)
                )
            )
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.28f, outZ = 0f, creaseRow = -1)
    }

    private fun addDoorDetails(c: CarMeshCollector, side: Float, bodyCol: Int, darkTrim: Int, rubberDark: Int) {
        val doorX = HALF_W + 0.056f
        // Front vertical door shut line flush on curved front door belly
        c.addTrim(MeshBuilder.createBox(0.012f, 0.54f, 0.011f), rubberDark, tx = side * (HALF_W + 0.048f), ty = 0.55f, tz = 0.62f, rx = 0.03f)
        // Rear vertical door shut line aligned cleanly under B-pillar
        c.addTrim(MeshBuilder.createBox(0.012f, 0.57f, 0.011f), rubberDark, tx = side * (HALF_W + 0.056f), ty = 0.56f, tz = -0.36f, rx = -0.02f)
        // Lower horizontal door sill seam
        c.addTrim(MeshBuilder.createBox(0.012f, 0.011f, 0.98f), rubberDark, tx = side * (HALF_W + 0.034f), ty = 0.30f, tz = 0.13f)

        // Signature black rounded-oval Ford Ka door handle on upper-mid door
        c.addTrim(
            MeshBuilder.createCapsule(0.019f, 0.098f),
            darkTrim,
            tx = side * doorX,
            ty = 0.72f,
            tz = -0.22f,
            rx = PI.toFloat() * 0.5f,
            sz = 0.64f
        )
        // Subtle small round key lock dot right below handle
        c.addTrim(
            MeshBuilder.createCylinder(0.011f, 0.011f, 0.016f, 8),
            rubberDark,
            tx = side * (doorX + 0.002f),
            ty = 0.680f,
            tz = -0.258f,
            rz = PI.toFloat() * 0.5f
        )
        // Flush round fuel filler door seam on right rear quarter
        if (side > 0f) {
            c.addTrim(
                MeshBuilder.createCylinder(0.052f, 0.052f, 0.012f, 14),
                rubberDark,
                tx = side * (HALF_W + 0.018f),
                ty = 0.78f,
                tz = -1.16f,
                rz = PI.toFloat() * 0.5f
            )
            c.addBody(
                MeshBuilder.createCylinder(0.044f, 0.044f, 0.016f, 14),
                bodyCol,
                tx = side * (HALF_W + 0.020f),
                ty = 0.78f,
                tz = -1.16f,
                rz = PI.toFloat() * 0.5f
            )
        }
    }

    private fun addSideMirror(c: CarMeshCollector, side: Float, bodyCol: Int, darkTrim: Int, rubberDark: Int) {
        // Black triangular mounting gusset at A-pillar corner
        c.addTrim(
            MeshBuilder.createTaperedBox(0.055f, 0.088f, 0.115f, 0.55f, 0.85f),
            rubberDark,
            tx = side * (W_FRONT_BOT - 0.012f),
            ty = 0.905f,
            tz = 0.57f,
            ry = side * 0.22f
        )
        // Short black mirror arm
        c.addTrim(
            MeshBuilder.createBox(0.085f, 0.032f, 0.042f),
            darkTrim,
            tx = side * (W_FRONT_BOT + 0.045f),
            ty = 0.90f,
            tz = 0.56f,
            rz = side * 0.10f
        )
        // Rounded oval body-colored mirror housing
        c.addBody(
            MeshBuilder.createSphere(0.072f, 14, 10),
            bodyCol,
            tx = side * (HALF_W + 0.095f),
            ty = 0.915f,
            tz = 0.545f,
            sx = 1.24f,
            sy = 0.72f,
            sz = 0.90f,
            ry = side * 0.18f
        )
        // Rearward mirror glass pane
        c.addTrim(
            MeshBuilder.createSphere(0.056f, 10, 8),
            0xFF64748B.toInt(),
            tx = side * (HALF_W + 0.095f),
            ty = 0.915f,
            tz = 0.502f,
            sx = 1.15f,
            sy = 0.62f,
            sz = 0.22f,
            ry = side * 0.18f
        )
    }

    private fun buildHood(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.75f, -0.45f, -0.18f, 0.18f, 0.45f, 0.75f, 1f)
        val rows = 8
        val grid = ArrayList<List<FloatArray>>(rows + 3)
        for (ri in 0..rows) {
            val t = ri.toFloat() / rows
            val zBase = Z_COWL + (Z_FRONT - Z_COWL - 0.02f) * t
            val yBase = Y_BELT_FRONT + (Y_NOSE_TOP - Y_BELT_FRONT) * (t * 0.66f + t * t * 0.34f)
            val hw = 0.785f + (0.625f - 0.785f) * (t * 0.36f + t * t * 0.64f)
            val crownY = 0.056f * (1f - 0.18f * t)
            val wrapZ = 0.175f * t * (0.45f + 0.55f * t)
            grid.add(
                xsNorm.map { xn ->
                    val bow = 1f - xn * xn
                    val hoodBulge = (1f - min(1f, abs(xn) * 1.6f)).pow(2f) * 0.016f * sin(t * PI.toFloat())
                    floatArrayOf(xn * hw, yBase + bow * crownY + hoodBulge, zBase - xn * xn * wrapZ)
                }
            )
        }
        // Smooth curved nose brow wrapping down to meet upper oval grille & headlights
        grid.add(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                val zNose = Z_FRONT + 0.032f - xn * xn * 0.185f
                floatArrayOf(xn * 0.618f, Y_NOSE_TOP - 0.068f + bow * 0.026f, zNose)
            }
        )
        grid.add(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                val zApron = Z_FRONT + 0.010f - xn * xn * 0.185f
                floatArrayOf(xn * 0.610f, Y_NOSE_TOP - 0.175f + bow * 0.015f, zApron)
            }
        )
        val hoodMesh = MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.48f, creaseRow = -1)
        val parts = ArrayList<MeshData>(3)
        parts.add(hoodMesh)
        // Side return skirts tucking flush under the fender crowns (zero gaps)
        for (side in floatArrayOf(-1f, 1f)) {
            val topPts = (0..rows).map { ri -> if (side > 0f) grid[ri].last() else grid[ri].first() }
            val botPts = topPts.map { pt -> floatArrayOf(pt[0] - side * 0.012f, pt[1] - 0.11f, pt[2]) }
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) listOf(botPts, topPts) else listOf(topPts, botPts),
                    outX = side, outY = 0.12f, outZ = 0f
                )
            )
        }
        return MeshBuilder.merge(parts)
    }

    private fun addHoodSeamsAndCowl(c: CarMeshCollector, rubberDark: Int) {
        // Dark cowl tray at base of windshield
        val cowlXs = floatArrayOf(-0.74f, -0.40f, 0f, 0.40f, 0.74f)
        val cowlGrid = listOf(
            cowlXs.map { x -> floatArrayOf(x, Y_BELT_FRONT + 0.014f + (1f - (x / 0.74f).pow(2)) * 0.025f, Z_COWL + 0.03f - x * x * 0.05f) },
            cowlXs.map { x -> floatArrayOf(x, Y_BELT_FRONT + 0.032f + (1f - (x / 0.74f).pow(2)) * 0.025f, Z_COWL - 0.08f - x * x * 0.05f) }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(cowlGrid, outX = 0f, outY = 0.92f, outZ = 0.35f), rubberDark)

        // Subtle curved hood panel seams flush on the curved hood surface leading toward inner headlight edges
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                MeshBuilder.createBox(0.011f, 0.010f, 0.78f),
                rubberDark,
                tx = side * 0.56f,
                ty = 0.758f,
                tz = 1.14f,
                rx = 0.29f,
                ry = -side * 0.22f
            )
        }
        // Dual windshield wipers resting cleanly over cowl glass edge
        c.addTrim(MeshBuilder.createBox(0.36f, 0.014f, 0.018f), rubberDark, tx = -0.20f, ty = 0.885f, tz = 0.725f, rz = 0.06f, ry = 0.08f)
        c.addTrim(MeshBuilder.createBox(0.34f, 0.014f, 0.018f), rubberDark, tx = 0.22f, ty = 0.885f, tz = 0.725f, rz = 0.05f, ry = -0.06f)
    }

    private fun buildFrontBumper(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.52f, -0.25f, 0f, 0.25f, 0.52f, 0.78f, 1f)
        // Cross-section from lower chin tucked under → rounded belly → upper fascia seam
        val prof = listOf(
            0.21f to -0.08f,
            0.25f to 0.035f,
            0.33f to 0.082f,
            0.42f to 0.092f,
            0.49f to 0.068f,
            0.545f to 0.018f
        )
        val grid = prof.map { (y, dz) ->
            xsNorm.map { xn ->
                val ax = abs(xn)
                val x = xn * (HALF_W - 0.025f - 0.035f * (1f - ax))
                val wrap = xn * xn * 0.265f
                val cornerPinch = (ax * ax * ax) * 0.06f
                floatArrayOf(x, y, Z_FRONT + dz - wrap - cornerPinch)
            }
        }
        val main = MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.06f, outZ = 1f, creaseRow = -1)
        val parts = ArrayList<MeshData>(3)
        parts.add(main)
        // Smooth painted side returns joining seamlessly to front wheel arches
        for (side in floatArrayOf(-1f, 1f)) {
            val zFrontEdge = Z_FRONT - 0.265f - 0.06f
            val zArchEdge = FRONT_AXLE_Z + WHEEL_RADIUS + 0.02f
            val rGrid = listOf(
                listOf(floatArrayOf(side * (HALF_W - 0.055f), 0.215f, zFrontEdge), floatArrayOf(side * (HALF_W - 0.038f), 0.215f, zArchEdge)),
                listOf(floatArrayOf(side * (HALF_W + 0.018f), 0.34f, zFrontEdge + 0.04f), floatArrayOf(side * (HALF_W + 0.015f), 0.34f, zArchEdge)),
                listOf(floatArrayOf(side * (HALF_W + 0.004f), 0.49f, zFrontEdge + 0.02f), floatArrayOf(side * (HALF_W - 0.006f), 0.50f, zArchEdge))
            )
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) rGrid else rGrid.map { it.reversed() },
                    outX = side, outY = 0.05f, outZ = 0.1f
                )
            )
        }
        return MeshBuilder.merge(parts)
    }

    private fun addFrontGrilles(c: CarMeshCollector, grilleDark: Int, darkTrim: Int) {
        // Slim smiling upper oval grille nestled between the teardrop headlights
        c.addTrim(
            MeshBuilder.createCapsule(0.042f, 0.44f),
            grilleDark,
            ty = 0.492f,
            tz = Z_FRONT + 0.068f,
            rz = PI.toFloat() * 0.5f,
            sz = 0.62f
        )
        // Upper grille thin horizontal slats
        for (sy in floatArrayOf(-0.016f, 0.006f, 0.026f)) {
            c.addTrim(
                MeshBuilder.createBox(0.42f, 0.007f, 0.026f),
                darkTrim,
                ty = 0.492f + sy,
                tz = Z_FRONT + 0.084f
            )
        }
        // Wide smiling lower bumper air intake contoured smoothly to the curved bumper fascia
        val intakeXs = floatArrayOf(-0.46f, -0.32f, -0.16f, 0f, 0.16f, 0.32f, 0.46f)
        fun bumperZAt(x: Float): Float {
            val xn = (x / (HALF_W - 0.025f)).coerceIn(-1f, 1f)
            return Z_FRONT + 0.072f - xn * xn * 0.265f
        }
        val intakeGrid = listOf(
            intakeXs.map { x -> floatArrayOf(x * 0.90f, 0.245f, bumperZAt(x * 0.90f) - 0.008f) },
            intakeXs.map { x -> floatArrayOf(x, 0.295f, bumperZAt(x) + 0.014f) },
            intakeXs.map { x -> floatArrayOf(x * 0.98f, 0.345f, bumperZAt(x * 0.98f) + 0.012f) }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(intakeGrid, outX = 0f, outY = 0.05f, outZ = 1f), grilleDark)
        // Contoured horizontal louver slats following the lower bumper curve
        for (sy in floatArrayOf(0.266f, 0.295f, 0.324f)) {
            val slatGrid = listOf(
                intakeXs.map { x -> floatArrayOf(x * 0.94f, sy - 0.005f, bumperZAt(x * 0.94f) + 0.020f) },
                intakeXs.map { x -> floatArrayOf(x * 0.94f, sy + 0.005f, bumperZAt(x * 0.94f) + 0.020f) }
            )
            c.addTrim(MeshBuilder.createSmoothGrid(slatGrid, outX = 0f, outY = 0.05f, outZ = 1f), darkTrim)
        }
    }

    private fun addFrontHeadlights(
        c: CarMeshCollector,
        grilleDark: Int,
        headCream: Int,
        headAmber: Int
    ) {
        // Signature almond/teardrop Ford Ka headlights nestled flush into the rounded front corners
        for (side in floatArrayOf(-1f, 1f)) {
            val hx = side * 0.50f
            val hy = 0.558f
            val hz = Z_FRONT - 0.088f
            val rx = 0.26f
            val ry = side * 0.38f
            val rz = -side * 0.22f

            // Dark recessed perimeter bezel
            c.addTrim(
                MeshBuilder.createSphere(0.145f, 14, 10),
                grilleDark,
                tx = hx, ty = hy, tz = hz - 0.012f,
                sx = 1.44f, sy = 0.80f, sz = 0.46f,
                rx = rx, ry = ry, rz = rz
            )
            // Warm cream-white main headlamp reflector (inner/upper dominant portion)
            c.addHead(
                MeshBuilder.createSphere(0.122f, 14, 10),
                headCream,
                tx = hx - side * 0.016f, ty = hy + 0.014f, tz = hz + 0.014f,
                sx = 1.28f, sy = 0.72f, sz = 0.36f,
                rx = rx, ry = ry, rz = rz
            )
            // Bright inner bulb core
            c.addHead(
                MeshBuilder.createSphere(0.058f, 10, 8),
                0xFFFFFFFF.toInt(),
                tx = hx - side * 0.025f, ty = hy + 0.018f, tz = hz + 0.036f,
                sx = 1.15f, sy = 0.82f, sz = 0.30f,
                rx = rx, ry = ry, rz = rz
            )
            // Amber lower-outer corner turn signal section
            c.addAmber(
                MeshBuilder.createSphere(0.068f, 10, 8),
                headAmber,
                tx = hx + side * 0.068f, ty = hy - 0.036f, tz = hz - 0.014f,
                sx = 1.18f, sy = 0.56f, sz = 0.38f,
                rx = rx, ry = ry + side * 0.08f, rz = rz
            )
            // Smooth flush clear lens cover sealing the teardrop housing
            c.addClearLens(
                MeshBuilder.createSphere(0.140f, 14, 10),
                0xFFEAF3FF.toInt(),
                tx = hx, ty = hy, tz = hz + 0.028f,
                sx = 1.40f, sy = 0.78f, sz = 0.30f,
                rx = rx, ry = ry, rz = rz
            )
        }
    }

    private fun buildRearHatchPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.74f, -0.42f, 0f, 0.42f, 0.74f, 1f)
        val prof = listOf(
            0.46f to 0.04f,
            0.54f to 0.085f,
            0.66f to 0.105f,
            0.79f to 0.095f,
            0.90f to 0.035f,
            0.965f to -0.055f
        )
        val grid = prof.map { (y, dzBack) ->
            val hw = 0.755f - ((y - 0.46f) / 0.505f) * 0.052f
            xsNorm.map { xn ->
                val x = xn * hw
                val bow = xn * xn * 0.165f
                // Subtle sculpted center tailgate plate indent between y=0.60..0.79
                val inIndent = (abs(xn) < 0.44f && y in 0.56f..0.79f)
                val indentPush = if (inIndent) 0.022f else 0f
                floatArrayOf(x, y, Z_REAR - dzBack + bow + indentPush)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.18f, outZ = -1f, creaseRow = -1)
    }

    private fun buildRearBumper(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.50f, -0.25f, 0f, 0.25f, 0.50f, 0.78f, 1f)
        val prof = listOf(
            0.22f to -0.06f,
            0.27f to 0.06f,
            0.35f to 0.105f,
            0.44f to 0.102f,
            0.495f to 0.055f
        )
        val grid = prof.map { (y, dzBack) ->
            xsNorm.map { xn ->
                val ax = abs(xn)
                val x = xn * (HALF_W - 0.022f - 0.028f * (1f - ax))
                val wrap = xn * xn * 0.22f
                val cornerPinch = (ax * ax * ax) * 0.05f
                // Subtle sculpted trapezoidal license plate recess on center rear bumper
                val inPlatePocket = (ax < 0.36f && y in 0.28f..0.41f)
                val pocketPush = if (inPlatePocket) 0.026f else 0f
                floatArrayOf(x, y, Z_REAR - dzBack + wrap + cornerPinch + pocketPush)
            }
        }
        val main = MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.08f, outZ = -1f, creaseRow = -1)
        val parts = ArrayList<MeshData>(3)
        parts.add(main)
        for (side in floatArrayOf(-1f, 1f)) {
            val zRearEdge = Z_REAR + 0.22f + 0.05f
            val zArchEdge = REAR_AXLE_Z - WHEEL_RADIUS - 0.02f
            val rGrid = listOf(
                listOf(floatArrayOf(side * (HALF_W - 0.042f), 0.225f, zArchEdge), floatArrayOf(side * (HALF_W - 0.056f), 0.225f, zRearEdge)),
                listOf(floatArrayOf(side * (HALF_W + 0.015f), 0.35f, zArchEdge), floatArrayOf(side * (HALF_W + 0.016f), 0.35f, zRearEdge - 0.04f)),
                listOf(floatArrayOf(side * (HALF_W - 0.004f), 0.495f, zArchEdge), floatArrayOf(side * (HALF_W + 0.004f), 0.495f, zRearEdge - 0.02f))
            )
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) rGrid else rGrid.map { it.reversed() },
                    outX = side, outY = 0.05f, outZ = -0.1f
                )
            )
        }
        return MeshBuilder.merge(parts)
    }

    private fun addRearDetails(
        c: CarMeshCollector,
        darkTrim: Int,
        rubberDark: Int,
        grilleDark: Int,
        chrome: Int,
        tailRed: Int,
        tailHousing: Int,
        amber: Int,
        revClear: Int,
        extraDecals: MutableList<Pair<Int, MeshData>>
    ) {
        // Horizontal hatch-to-bumper seam & subtle tailgate handle crease
        c.addTrim(MeshBuilder.createBox(0.92f, 0.010f, 0.018f), rubberDark, ty = 0.50f, tz = Z_REAR - 0.095f)
        c.addTrim(MeshBuilder.createBox(0.56f, 0.010f, 0.018f), rubberDark, ty = 0.81f, tz = Z_REAR - 0.090f)

        // Signature sculpted high-mounted corner taillights (red main + amber top + clear reverse bar)
        for (side in floatArrayOf(-1f, 1f)) {
            val tx = side * 0.618f
            val ty = 0.895f
            val tz = Z_REAR + 0.068f
            val ry = -side * 0.32f
            val rx = -0.20f
            val rz = side * 0.14f

            // Dark contoured bezel housing
            c.addTrim(
                MeshBuilder.createSphere(0.145f, 12, 10),
                tailHousing,
                tx = tx, ty = ty, tz = tz + 0.012f,
                sx = 1.02f, sy = 1.24f, sz = 0.52f,
                rx = rx, ry = ry, rz = rz
            )
            // Main red lower/outer brake & tail lens
            c.addTail(
                MeshBuilder.createSphere(0.125f, 12, 10),
                tailRed,
                tx = tx - side * 0.008f, ty = ty - 0.025f, tz = tz - 0.012f,
                sx = 0.94f, sy = 1.02f, sz = 0.42f,
                rx = rx, ry = ry, rz = rz
            )
            // Amber upper turn-signal wedge
            c.addAmber(
                MeshBuilder.createSphere(0.068f, 10, 8),
                amber,
                tx = tx - side * 0.005f, ty = ty + 0.088f, tz = tz + 0.010f,
                sx = 1.02f, sy = 0.64f, sz = 0.44f,
                rx = rx, ry = ry, rz = rz
            )
            // Clear/white horizontal reverse strip nestled inside middle of cluster
            c.addChrome(
                MeshBuilder.createBox(0.105f, 0.026f, 0.028f),
                revClear,
                tx = tx - side * 0.016f, ty = ty + 0.036f, tz = tz - 0.044f,
                rx = rx, ry = ry, rz = rz * 0.5f
            )
            // Glossy clear overlay sealing the corner taillight
            c.addClearLens(
                MeshBuilder.createSphere(0.136f, 12, 10),
                0xFFFFD8D8.toInt(),
                tx = tx, ty = ty, tz = tz - 0.024f,
                sx = 0.98f, sy = 1.18f, sz = 0.28f,
                rx = rx, ry = ry, rz = rz
            )
        }

        // High-mounted compact center 3rd brake light strip on upper rear roof brow
        c.addTail(
            MeshBuilder.createBox(0.28f, 0.024f, 0.032f),
            tailRed,
            ty = Y_REAR_TOP + 0.002f,
            tz = Z_REAR_TOP - 0.060f
        )

        // Subtle tucked rear exhaust tip on left side underneath bumper
        c.addChrome(
            MeshBuilder.createCylinder(0.032f, 0.032f, 0.18f, 10),
            darkTrim,
            tx = -0.44f,
            ty = 0.215f,
            tz = Z_REAR - 0.025f,
            rx = PI.toFloat() * 0.5f
        )
        c.addTrim(
            MeshBuilder.createCylinder(0.023f, 0.023f, 0.19f, 8),
            grilleDark,
            tx = -0.44f,
            ty = 0.215f,
            tz = Z_REAR - 0.030f,
            rx = PI.toFloat() * 0.5f
        )

        // Compact rear license plate tucked cleanly inside sculpted bumper recess
        c.addTrim(
            MeshBuilder.createBox(0.36f, 0.105f, 0.020f),
            rubberDark,
            ty = 0.348f,
            tz = Z_REAR - 0.088f
        )
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.33f, 0.092f),
                ty = 0.348f,
                tz = Z_REAR - 0.102f,
                ry = PI.toFloat()
            )
        )
        // Tiny subtle chrome hatch badge seam
        c.addChrome(
            MeshBuilder.createSphere(0.024f, 8, 6),
            chrome,
            ty = 0.875f,
            tz = Z_REAR - 0.056f,
            sx = 1.65f,
            sy = 0.72f,
            sz = 0.30f
        )
    }

    private fun addInterior(
        c: CarMeshCollector,
        interiorDark: Int,
        seatDark: Int,
        rubberDark: Int,
        chrome: Int
    ) {
        // Cabin floor & rear cargo parcel shelf
        c.addTrim(MeshBuilder.createBox(1.22f, 0.06f, 1.85f), interiorDark, ty = 0.48f, tz = -0.25f)
        c.addTrim(MeshBuilder.createBox(1.18f, 0.05f, 0.48f), interiorDark, ty = 0.86f, tz = -1.24f)

        // Rounded dashboard cowl & instrument cluster pod
        c.addTrim(MeshBuilder.createTaperedBox(1.28f, 0.24f, 0.38f, 0.90f, 0.85f), interiorDark, ty = 0.80f, tz = 0.48f)
        c.addTrim(MeshBuilder.createTaperedBox(0.38f, 0.12f, 0.20f, 0.85f, 0.80f), rubberDark, tx = -0.34f, ty = 0.92f, tz = 0.46f)

        // Steering wheel (left-hand drive, visible through front windshield just like reference!)
        c.addTrim(
            MeshBuilder.createTorus(0.145f, 0.020f, 8, 16),
            rubberDark,
            tx = -0.34f,
            ty = 0.94f,
            tz = 0.26f,
            rx = -0.45f
        )
        c.addTrim(
            MeshBuilder.createCylinder(0.036f, 0.036f, 0.16f, 8),
            interiorDark,
            tx = -0.34f,
            ty = 0.92f,
            tz = 0.33f,
            rx = PI.toFloat() * 0.5f - 0.45f
        )

        // Twin front seats + rounded headrests
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.36f, 0.10f, 0.40f), seatDark, tx = side * 0.31f, ty = 0.56f, tz = -0.02f)
            c.addTrim(MeshBuilder.createBox(0.34f, 0.48f, 0.12f), seatDark, tx = side * 0.31f, ty = 0.84f, tz = -0.22f, rx = -0.20f)
            c.addTrim(
                MeshBuilder.createSphere(0.105f, 10, 8),
                seatDark,
                tx = side * 0.31f,
                ty = 1.15f,
                tz = -0.28f,
                sx = 1.05f,
                sy = 0.88f,
                sz = 0.62f
            )
            // Twin chrome headrest posts
            for (px in floatArrayOf(-0.045f, 0.045f)) {
                c.addChrome(
                    MeshBuilder.createCylinder(0.008f, 0.008f, 0.09f, 6),
                    chrome,
                    tx = side * 0.31f + px,
                    ty = 1.07f,
                    tz = -0.26f
                )
            }
        }
        // Rear bench seat & twin low headrests
        c.addTrim(MeshBuilder.createBox(1.10f, 0.10f, 0.34f), seatDark, ty = 0.58f, tz = -0.78f)
        c.addTrim(MeshBuilder.createBox(1.08f, 0.36f, 0.12f), seatDark, ty = 0.78f, tz = -0.96f, rx = -0.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                MeshBuilder.createSphere(0.092f, 8, 6),
                seatDark,
                tx = side * 0.32f,
                ty = 1.02f,
                tz = -1.00f,
                sx = 1.18f,
                sy = 0.72f,
                sz = 0.56f
            )
        }
        // Interior rearview mirror suspended cleanly under front windshield top
        c.addTrim(MeshBuilder.createBox(0.16f, 0.042f, 0.030f), rubberDark, ty = 1.245f, tz = 0.24f)
        c.addTrim(MeshBuilder.createBox(0.018f, 0.095f, 0.018f), rubberDark, ty = 1.295f, tz = 0.22f)
    }

    private fun roofWAtZ(z: Float): Float = if (z >= Z_MID_ROOF) {
        val u = ((z - Z_MID_ROOF) / max(0.01f, Z_FRONT_TOP - Z_MID_ROOF)).coerceIn(0f, 1f)
        W_MID_ROOF + (W_FRONT_TOP - W_MID_ROOF) * u
    } else {
        val u = ((Z_MID_ROOF - z) / max(0.01f, Z_MID_ROOF - Z_REAR_TOP)).coerceIn(0f, 1f)
        W_MID_ROOF + (W_REAR_TOP - W_MID_ROOF) * u
    }

    private fun roofEdgeYAtZ(z: Float): Float = if (z >= Z_MID_ROOF) {
        val u = ((z - Z_MID_ROOF) / max(0.01f, Z_FRONT_TOP - Z_MID_ROOF)).coerceIn(0f, 1f)
        Y_MID_ROOF + (Y_FRONT_TOP - Y_MID_ROOF) * u * u
    } else {
        val u = ((Z_MID_ROOF - z) / max(0.01f, Z_MID_ROOF - Z_REAR_TOP)).coerceIn(0f, 1f)
        Y_MID_ROOF + (Y_REAR_TOP - Y_MID_ROOF) * u * u
    }

    private fun beltWAtZ(z: Float): Float = if (z >= Z_MID_BELT) {
        val u = ((z - Z_MID_BELT) / max(0.01f, Z_FRONT_BOT - Z_MID_BELT)).coerceIn(0f, 1f)
        W_MID_BELT + (W_FRONT_BOT - W_MID_BELT) * u
    } else {
        val u = ((Z_MID_BELT - z) / max(0.01f, Z_MID_BELT - Z_REAR_BOT)).coerceIn(0f, 1f)
        W_MID_BELT + (W_REAR_BOT - W_MID_BELT) * u
    }

    private fun beltYAtZ(z: Float): Float = if (z >= Z_MID_BELT) {
        val u = ((z - Z_MID_BELT) / max(0.01f, Z_FRONT_BOT - Z_MID_BELT)).coerceIn(0f, 1f)
        Y_BELT_MID + (Y_FRONT_BOT - Y_BELT_MID) * u
    } else {
        val u = ((Z_MID_BELT - z) / max(0.01f, Z_MID_BELT - Z_REAR_BOT)).coerceIn(0f, 1f)
        Y_BELT_MID + (Y_REAR_BOT - Y_BELT_MID) * u
    }

    private fun addGreenhouseGlass(c: CarMeshCollector, glassTint: Int, rubberDark: Int) {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val inset = 0.022f

        // Curved front windshield (translucent tinted glass)
        val frontGrid = ArrayList<List<FloatArray>>(4)
        for (ri in 0..3) {
            val t = ri / 3f
            val zBase = Z_FRONT_BOT + (Z_FRONT_TOP - Z_FRONT_BOT) * t - 0.014f
            val yBase = Y_FRONT_BOT + (Y_FRONT_TOP - Y_FRONT_BOT) * t - 0.010f * (1f - t)
            val wBase = (W_FRONT_BOT + (W_FRONT_TOP - W_FRONT_BOT) * t) - inset
            frontGrid.add(
                xsNorm.map { xn ->
                    val bow = 1f - xn * xn
                    floatArrayOf(xn * wBase, yBase + ROOF_CROWN_Y * 0.42f * bow * t, zBase + WS_CROWN_Z * bow)
                }
            )
        }
        c.addGlass(MeshBuilder.createSmoothGrid(frontGrid, outX = 0f, outY = 0.62f, outZ = 0.78f), glassTint)

        // Curved rear hatch window (translucent tinted glass)
        val rearGrid = ArrayList<List<FloatArray>>(4)
        for (ri in 0..3) {
            val t = ri / 3f
            val zBase = Z_REAR_BOT + (Z_REAR_TOP - Z_REAR_BOT) * t + 0.018f
            val yBase = Y_REAR_BOT + (Y_REAR_TOP - Y_REAR_BOT) * t - 0.008f * (1f - t)
            val wBase = (W_REAR_BOT + (W_REAR_TOP - W_REAR_BOT) * t) - inset - 0.024f
            rearGrid.add(
                xsNorm.map { xn ->
                    val bow = 1f - xn * xn
                    floatArrayOf(xn * wBase, yBase + ROOF_CROWN_Y * 0.40f * bow * t, zBase - RG_CROWN_Z * bow)
                }
            )
        }
        c.addGlass(MeshBuilder.createSmoothGrid(rearGrid, outX = 0f, outY = 0.56f, outZ = -0.82f), glassTint)

        // Thin dark rubber gasket frame around rear hatch glass edge
        c.addTrim(MeshBuilder.createBox(1.10f, 0.020f, 0.024f), rubberDark, ty = Y_REAR_BOT + 0.010f, tz = Z_REAR_BOT + 0.010f)
        c.addTrim(MeshBuilder.createBox(0.96f, 0.020f, 0.024f), rubberDark, ty = Y_REAR_TOP - 0.014f, tz = Z_REAR_TOP - 0.022f)

        // Side glazing (door window + rear quarter triangular window seamlessly behind B-pillar)
        val sideZs = listOf(-1.42f, -1.24f, -1.04f, -0.70f, -0.34f, -0.05f, 0.14f, 0.42f, 0.66f)
        for (side in floatArrayOf(-1f, 1f)) {
            val sGrid = ArrayList<List<FloatArray>>(3)
            for (row in 0..2) {
                val fy = row / 2f
                val pts = sideZs.map { z ->
                    val yBot = beltYAtZ(z)
                    val wBot = beltWAtZ(z) - inset
                    val (yTop, wTop) = when {
                        z > Z_FRONT_TOP -> {
                            val u = ((z - Z_FRONT_TOP) / max(0.01f, Z_FRONT_BOT - Z_FRONT_TOP)).coerceIn(0f, 1f)
                            (Y_FRONT_TOP + (Y_FRONT_BOT - Y_FRONT_TOP) * u) to
                                ((W_FRONT_TOP + (W_FRONT_BOT - W_FRONT_TOP) * u) - inset)
                        }
                        z < Z_REAR_TOP -> {
                            val u = ((Z_REAR_TOP - z) / max(0.01f, Z_REAR_TOP - Z_REAR_BOT)).coerceIn(0f, 1f)
                            (Y_REAR_TOP + (Y_REAR_BOT - Y_REAR_TOP) * u) to
                                ((W_REAR_TOP + (W_REAR_BOT - W_REAR_TOP) * u) - inset)
                        }
                        else -> roofEdgeYAtZ(z) to (roofWAtZ(z) - inset)
                    }
                    val y = yBot + (yTop - yBot) * fy - 0.01f * fy
                    val w = wBot + (wTop - wBot) * fy
                    floatArrayOf(side * w, y, z)
                }
                sGrid.add(pts)
            }
            c.addGlass(MeshBuilder.createSmoothGrid(sGrid, outX = side, outY = 0.25f, outZ = 0f), glassTint)
        }
    }

    private fun addRoofAndPillars(
        c: CarMeshCollector,
        roofCol: Int,
        darkTrim: Int,
        rubberDark: Int
    ) {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val roofZs = floatArrayOf(
            Z_REAR_TOP - 0.03f,
            (Z_REAR_TOP + Z_MID_ROOF) * 0.5f,
            Z_MID_ROOF,
            (Z_MID_ROOF + Z_FRONT_TOP) * 0.5f,
            Z_FRONT_TOP + 0.02f
        )
        val roofGrid = roofZs.map { z ->
            val w = roofWAtZ(z) + 0.012f
            val yEdge = roofEdgeYAtZ(z) + 0.010f
            xsNorm.map { xn ->
                val crown = (1f - xn * xn) * ROOF_CROWN_Y
                floatArrayOf(xn * w, yEdge + crown, z)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(roofGrid, outX = 0f, outY = 1f, outZ = 0f), roofCol)

        // Front roof header brow
        val frontRimGrid = listOf(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_FRONT_TOP + 0.012f), Y_FRONT_TOP + 0.010f + bow * ROOF_CROWN_Y, Z_FRONT_TOP + 0.02f + WS_CROWN_Z * 0.65f * bow)
            },
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_FRONT_TOP + 0.004f), Y_FRONT_TOP - 0.024f + bow * ROOF_CROWN_Y, Z_FRONT_TOP + 0.01f + WS_CROWN_Z * 0.65f * bow)
            }
        )
        c.addBody(MeshBuilder.createSmoothGrid(frontRimGrid, outX = 0f, outY = 0.2f, outZ = 1f), roofCol)

        // Rear roof spoiler lip / curved header brow
        val rearRimGrid = listOf(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_REAR_TOP + 0.012f), Y_REAR_TOP + 0.014f + bow * ROOF_CROWN_Y, Z_REAR_TOP - 0.032f - RG_CROWN_Z * 0.58f * bow)
            },
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_REAR_TOP + 0.005f), Y_REAR_TOP - 0.026f + bow * ROOF_CROWN_Y, Z_REAR_TOP - 0.024f - RG_CROWN_Z * 0.58f * bow)
            }
        )
        c.addBody(MeshBuilder.createSmoothGrid(rearRimGrid, outX = 0f, outY = 0.24f, outZ = -1f), roofCol)

        // Symmetrical painted A-pillars, dark B-pillars, wide painted curved C-pillars & rain rails
        for (side in floatArrayOf(-1f, 1f)) {
            fun addPillarQuad(
                zB1: Float, yB1: Float, wB1: Float,
                zB2: Float, yB2: Float, wB2: Float,
                zT1: Float, yT1: Float, wT1: Float,
                zT2: Float, yT2: Float, wT2: Float,
                col: Int,
                outX: Float = side,
                outZ: Float = 0f,
                depthOut: Float = 0.012f
            ) {
                val pGrid = listOf(
                    listOf(
                        floatArrayOf(side * (wB1 + depthOut), yB1, zB1),
                        floatArrayOf(side * (wB2 + depthOut), yB2, zB2)
                    ),
                    listOf(
                        floatArrayOf(side * (wT1 + depthOut), yT1, zT1),
                        floatArrayOf(side * (wT2 + depthOut), yT2, zT2)
                    )
                )
                c.addBody(
                    MeshBuilder.createSmoothGrid(
                        if (side > 0f) pGrid else pGrid.map { it.reversed() },
                        outX = outX, outY = 0.22f, outZ = outZ
                    ),
                    col
                )
            }

            // Painted A-pillar (front windshield side post)
            val aBot = Z_FRONT_BOT + 0.01f
            val aTop = Z_FRONT_TOP + 0.02f
            addPillarQuad(
                aBot - 0.056f, Y_FRONT_BOT - 0.01f, W_FRONT_BOT - 0.008f,
                aBot + 0.016f, Y_FRONT_BOT - 0.01f, W_FRONT_BOT - 0.016f,
                aTop - 0.050f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP + 0.004f,
                aTop + 0.012f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP - 0.004f,
                roofCol, outX = side, outZ = 0.25f, depthOut = 0.014f
            )
            // Front-facing inner strip of A-pillar closing seam beside windshield
            addPillarQuad(
                aBot + 0.016f, Y_FRONT_BOT - 0.01f, W_FRONT_BOT - 0.016f,
                aBot + 0.016f, Y_FRONT_BOT - 0.01f, W_FRONT_BOT - 0.048f,
                aTop + 0.012f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP - 0.004f,
                aTop + 0.012f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP - 0.036f,
                roofCol, outX = side * 0.2f, outZ = 0.9f, depthOut = 0.008f
            )

            // Crisp dark flush B-pillar dividing front door window & triangular rear quarter window
            val bZ = -0.34f
            val bGrid = listOf(
                listOf(
                    floatArrayOf(side * (beltWAtZ(bZ - 0.034f) - 0.004f), beltYAtZ(bZ - 0.034f) - 0.005f, bZ - 0.034f),
                    floatArrayOf(side * (beltWAtZ(bZ + 0.032f) - 0.004f), beltYAtZ(bZ + 0.032f) - 0.005f, bZ + 0.032f)
                ),
                listOf(
                    floatArrayOf(side * (roofWAtZ(bZ - 0.028f) + 0.002f), roofEdgeYAtZ(bZ - 0.028f) + 0.006f, bZ - 0.028f),
                    floatArrayOf(side * (roofWAtZ(bZ + 0.026f) + 0.002f), roofEdgeYAtZ(bZ + 0.026f) + 0.006f, bZ + 0.026f)
                )
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) bGrid else bGrid.map { it.reversed() },
                    outX = side, outY = 0.2f, outZ = 0f
                ),
                darkTrim
            )

            // Wide curved iconic Ford Ka C-pillar framing rear quarter glass & hatch window
            addPillarQuad(
                Z_REAR_BOT - 0.02f, Y_REAR_BOT - 0.01f, W_REAR_BOT - 0.008f,
                Z_REAR_BOT + 0.26f, beltYAtZ(Z_REAR_BOT + 0.26f) - 0.01f, beltWAtZ(Z_REAR_BOT + 0.26f) - 0.008f,
                Z_REAR_TOP - 0.02f, Y_REAR_TOP + 0.008f, W_REAR_TOP + 0.004f,
                Z_REAR_TOP + 0.16f, roofEdgeYAtZ(Z_REAR_TOP + 0.16f) + 0.008f, roofWAtZ(Z_REAR_TOP + 0.16f) + 0.004f,
                roofCol, outX = side, outZ = -0.35f, depthOut = 0.016f
            )
            // Rear-facing painted bevel on C-pillar flanking the rear hatch glass
            addPillarQuad(
                Z_REAR_BOT - 0.02f, Y_REAR_BOT - 0.01f, W_REAR_BOT - 0.056f,
                Z_REAR_BOT - 0.02f, Y_REAR_BOT - 0.01f, W_REAR_BOT - 0.008f,
                Z_REAR_TOP - 0.02f, Y_REAR_TOP + 0.008f, W_REAR_TOP - 0.044f,
                Z_REAR_TOP - 0.02f, Y_REAR_TOP + 0.008f, W_REAR_TOP + 0.004f,
                roofCol, outX = side * 0.25f, outZ = -0.92f, depthOut = 0.014f
            )

            // Dark thin side window sill trim strip along bottom edge of glass
            val sillZs = listOf(-1.32f, -0.82f, -0.34f, 0.18f, 0.68f)
            val sillGrid = listOf(
                sillZs.map { z -> floatArrayOf(side * (beltWAtZ(z) - 0.002f), beltYAtZ(z) - 0.018f, z) },
                sillZs.map { z -> floatArrayOf(side * (beltWAtZ(z) - 0.010f), beltYAtZ(z) + 0.014f, z) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) sillGrid else sillGrid.map { it.reversed() },
                    outX = side, outY = 0.3f, outZ = 0f
                ),
                rubberDark
            )

            // Subtle dark rain gutter channel along curved roof edge
            val railZs = listOf(Z_REAR_TOP + 0.04f, -0.78f, Z_MID_ROOF, -0.06f, Z_FRONT_TOP - 0.02f)
            val railGrid = listOf(
                railZs.map { z -> floatArrayOf(side * (roofWAtZ(z) + 0.010f), roofEdgeYAtZ(z) + 0.002f, z) },
                railZs.map { z -> floatArrayOf(side * (roofWAtZ(z) + 0.016f), roofEdgeYAtZ(z) + 0.018f, z) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) railGrid else railGrid.map { it.reversed() },
                    outX = side, outY = 0.6f, outZ = 0f
                ),
                rubberDark
            )
        }
    }
}
