package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Subaru Impreza WRX STI (GC8 22B / WRC Rally Coupe) 3D geometry generator:
 * - Muscular boxer widebody blistered fenders & deep sculpted side skirts
 * - Iconic tall WRX STI hood scoop + WRC roof air vent scoop
 * - Hexagonal Subaru grille w/ STI accent, wide intercooler mouth, fog-light pods & angular lamps
 * - Signature tall curved WRC rear wing w/ endplates, wide two-tone red/clear taillights
 * - Sculpted multi-fin rear diffuser, big single left cannon exhaust & TYPR 555 plate
 * - Golden-yellow WRC lightning side livery on World Rally Blue palette
 */
object ImprezaWrxGeometry {

    private const val FRONT_AXLE_Z = 1.32f
    private const val REAR_AXLE_Z = -1.26f
    private const val WHEEL_RADIUS = 0.36f
    private const val WHEEL_WIDTH = 0.295f
    private const val WHEEL_TRACK_X = 0.91f
    private const val ROOF_Y = 1.37f

    fun assembleImprezaWrx(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        glassParts: MutableList<MeshData> = trimParts,
        clearLensParts: MutableList<MeshData> = mutableListOf()
    ): CarBlueprint {
        val p = spec.primaryHex
        val s = spec.secondaryHex
        val a = spec.accentHex
        val isBlueWrc = ((p and 0xFF) > 0xA0) && (((p shr 16) and 0xFF) < 0x55)
        val darkTrim = 0xFF141820.toInt()
        val wheelWellDark = 0xFF0A0D12.toInt()
        val grilleDark = 0xFF0C1016.toInt()
        val chrome = 0xFFD8E2EC.toInt()
        val redTail = 0xFFEF4444.toInt()
        val clearTail = 0xFFE2E8F0.toInt()
        val amber = 0xFFF59E0B.toInt()
        val stiPink = 0xFFEC4899.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Underbody Tub + Wheelhouse Arch Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.58f, yBottom = 0.23f,
                zRear = -2.02f, yRearTop = 0.80f, zRearTop = -1.62f,
                yBeltMid = 0.81f, zCowl = 0.68f, yCowlTop = 0.80f,
                zFront = 2.00f, yFrontTop = 0.58f, topTaperX = 0.12f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.365f, 0.365f, 0.17f, 14),
                    wheelWellDark,
                    tx = side * 0.63f, ty = WHEEL_RADIUS - 0.01f, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Hood + Iconic Tall WRX STI Intercooler Hood Scoop + Corner Extraction Vents
        c.addBody(buildHoodGrid(), p)
        c.addTrim(MeshBuilder.createBox(1.34f, 0.024f, 0.10f), grilleDark, ty = 0.865f, tz = 0.70f)
        // Tall sculpted hood scoop shell + recessed dark intake opening
        c.addBody(MeshBuilder.createTaperedBox(0.58f, 0.115f, 0.56f, 0.88f, 0.78f), p, ty = 0.885f, tz = 1.24f, rx = 0.10f)
        c.addTrim(MeshBuilder.createBox(0.46f, 0.068f, 0.10f), grilleDark, ty = 0.892f, tz = 1.50f, rx = 0.10f)
        // Side hood heat-extraction vents (classic GC8 STI)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.22f, 0.026f, 0.24f), grilleDark, tx = side * 0.48f, ty = 0.818f, tz = 1.26f, rx = 0.10f)
        }

        // 3. Widebody Blistered Fenders, Side Skirts, Mirrors & Optional WRC Yellow Lightning Decal
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.072f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.078f), p)

            // Boxy aggressive rally side skirts
            c.addBody(MeshBuilder.createTaperedBox(0.115f, 0.125f, 1.76f, 0.92f, 0.95f), p, tx = side * 0.92f, ty = 0.235f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.125f, 0.036f, 1.80f), darkTrim, tx = side * 0.928f, ty = 0.17f, tz = 0.02f)

            // Door shut-lines & handles
            c.addTrim(MeshBuilder.createBox(0.016f, 0.48f, 0.012f), darkTrim, tx = side * 0.915f, ty = 0.56f, tz = 0.64f)
            c.addTrim(MeshBuilder.createBox(0.016f, 0.48f, 0.012f), darkTrim, tx = side * 0.918f, ty = 0.56f, tz = -0.46f)
            c.addTrim(MeshBuilder.createBox(0.028f, 0.034f, 0.135f), darkTrim, tx = side * 0.925f, ty = 0.76f, tz = -0.26f)

            // Rally side mirrors
            c.addTrim(MeshBuilder.createBox(0.055f, 0.055f, 0.065f), darkTrim, tx = side * 0.88f, ty = 0.875f, tz = 0.54f)
            c.addBody(MeshBuilder.createTaperedBox(0.175f, 0.095f, 0.13f, 0.86f, 0.84f), p, tx = side * 0.97f, ty = 0.90f, tz = 0.53f)
        }

        // Conformal golden-yellow WRC lightning side livery on World Rally Blue palette (image 4)
        if (isBlueWrc) {
            fun makeWrcSideDecal(side: Float): MeshData {
                val x = side * 0.935f
                val yB = 0.28f; val yT = 0.78f
                val zF = 0.84f; val zB = -0.82f
                val verts = if (side > 0f) {
                    floatArrayOf(
                        x, yB, zF, side, 0f, 0f, 0f, 1f,
                        x, yB, zB, side, 0f, 0f, 1f, 1f,
                        x, yT, zB, side, 0f, 0f, 1f, 0f,
                        x, yT, zF, side, 0f, 0f, 0f, 0f
                    )
                } else {
                    floatArrayOf(
                        x, yB, zB, side, 0f, 0f, 0f, 1f,
                        x, yB, zF, side, 0f, 0f, 1f, 1f,
                        x, yT, zF, side, 0f, 0f, 1f, 0f,
                        x, yT, zB, side, 0f, 0f, 0f, 0f
                    )
                }
                return MeshData(verts, intArrayOf(0, 1, 2, 0, 2, 3))
            }
            extraDecals.add(20 to MeshBuilder.merge(listOf(makeWrcSideDecal(-1f), makeWrcSideDecal(1f))))
        }

        // 4. Upright Rally Coupe Cabin + Signature Roof Air Scoop (images 4 & 5)
        val cabinSpec = CabinSpec(
            zFrontBot = 0.70f, yFrontBot = 0.855f, wFrontBot = 0.80f,
            zFrontTop = 0.14f, yFrontTop = ROOF_Y - 0.015f, wFrontTop = 0.66f,
            zRearBot = -1.36f, yRearBot = 0.895f, wRearBot = 0.78f,
            zRearTop = -0.78f, yRearTop = ROOF_Y - 0.025f, wRearTop = 0.64f,
            midRoofZ = -0.32f, midRoofY = ROOF_Y, midRoofW = 0.66f,
            midBeltZ = -0.26f, midBeltY = 0.875f, midBeltW = 0.82f,
            roofCrownY = 0.024f,
            windshieldCrownZ = 0.028f,
            rearGlassCrownZ = 0.024f,
            aPillarWidthZ = 0.050f,
            bPillarZ = -0.30f, bPillarWidthZ = 0.055f,
            cPillarBotWidthZ = 0.130f, cPillarTopWidthZ = 0.105f,
            roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = darkTrim
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // WRC roof vent scoop
        c.addBody(MeshBuilder.createTaperedBox(0.32f, 0.092f, 0.34f, 0.86f, 0.78f), p, ty = ROOF_Y + 0.032f, tz = -0.02f)
        c.addTrim(MeshBuilder.createBox(0.24f, 0.052f, 0.06f), grilleDark, ty = ROOF_Y + 0.035f, tz = 0.14f)
        // Wipers
        for (wx in floatArrayOf(-0.22f, 0.15f)) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.016f, 0.022f), darkTrim, tx = wx, ty = 0.875f, tz = 0.69f, rz = 0.12f)
        }

        // 5. Front Fascia: Subaru Grille w/ STI Badge, Giant FMIC Mouth, Fog Covers & Angular Lamps
        c.addBody(buildFrontFasciaPanel(), p)
        // Deep WRC front splitter lip
        c.addBody(MeshBuilder.createBox(1.86f, 0.082f, 0.24f), p, ty = 0.23f, tz = 2.09f)
        c.addTrim(MeshBuilder.createBox(1.88f, 0.034f, 0.26f), darkTrim, ty = 0.175f, tz = 2.11f)

        // Upper narrow hexagonal Subaru grille + pink STI badge + silver center star emblem
        c.addTrim(MeshBuilder.createTaperedBox(0.84f, 0.12f, 0.09f, 0.90f, 1.06f), grilleDark, ty = 0.61f, tz = 2.09f)
        c.addChrome(MeshBuilder.createCylinder(0.042f, 0.042f, 0.04f, 12), chrome, ty = 0.61f, tz = 2.135f, rx = PI.toFloat() * 0.5f)
        c.addBody(MeshBuilder.createBox(0.11f, 0.044f, 0.04f), stiPink, tx = -0.26f, ty = 0.605f, tz = 2.132f)

        // Giant lower front-mount intercooler opening + horizontal intercooler core bars
        c.addTrim(MeshBuilder.createBox(0.98f, 0.22f, 0.10f), grilleDark, ty = 0.36f, tz = 2.10f)
        for (ry in floatArrayOf(0.42f, 0.36f, 0.30f)) {
            c.addChrome(MeshBuilder.createBox(0.84f, 0.016f, 0.08f), 0xFF94A3B8.toInt(), ty = ry, tz = 2.125f)
        }

        // Front plate + corner rally fog light covers + aggressive angular headlights
        extraDecals.add(
            23 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.40f, 0.125f), ty = 0.45f, tz = 2.165f)
        )
        for (side in floatArrayOf(-1f, 1f)) {
            // Iconic WRC fog light / brake duct pocket on bumper corners
            c.addTrim(MeshBuilder.createBox(0.28f, 0.20f, 0.10f), if (isBlueWrc) darkTrim else grilleDark, tx = side * 0.68f, ty = 0.37f, tz = 2.06f, ry = side * 0.14f)
            c.addHead(MeshBuilder.createCylinder(0.068f, 0.068f, 0.05f, 14), 0xFFFFFBEB.toInt(), tx = side * 0.68f, ty = 0.37f, tz = 2.10f, rx = PI.toFloat() * 0.5f, ry = side * 0.14f)

            // Angular GC8/GDB crystal headlight housings + amber corner blinkers + clear glossy glass lens cover
            val yaw = side * 0.12f
            c.addTrim(MeshBuilder.createBox(0.38f, 0.145f, 0.11f), grilleDark, tx = side * 0.63f, ty = 0.63f, tz = 2.03f, ry = yaw)
            c.addHead(MeshBuilder.createBox(0.26f, 0.102f, 0.08f), 0xFFF0F9FF.toInt(), tx = side * 0.59f, ty = 0.63f, tz = 2.055f, ry = yaw)
            c.addAmber(MeshBuilder.createBox(0.095f, 0.102f, 0.08f), amber, tx = side * 0.77f, ty = 0.63f, tz = 2.045f, ry = yaw)
            c.addClearLens(MeshBuilder.createBox(0.37f, 0.142f, 0.06f), 0xFFE6F3FF.toInt(), tx = side * 0.63f, ty = 0.63f, tz = 2.088f, ry = yaw)
        }

        // 6. Rear Fascia: Iconic Tall Curved WRC Wing, Two-Tone Taillights, Multi-Fin Diffuser & Cannon Exhaust
        c.addBody(buildRearDeckPanel(), p)

        // Massive iconic curved Subaru WRX STI WRC rear wing (images 4 & 5!)
        val wingY = 1.24f
        val wingZ = -1.94f
        c.addBody(MeshBuilder.createTaperedBox(1.76f, 0.068f, 0.36f, 0.94f, 0.88f), p, ty = wingY, tz = wingZ, rx = -0.10f)
        // Secondary dark upper Gurney flap / trim lip
        c.addTrim(MeshBuilder.createBox(1.72f, 0.026f, 0.10f), darkTrim, ty = wingY + 0.042f, tz = wingZ - 0.15f, rx = -0.10f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Swept thick painted WRC side uprights wrapping seamlessly onto trunk corners
            c.addBody(MeshBuilder.createTaperedBox(0.068f, 0.38f, 0.44f, 0.92f, 0.76f), p, tx = side * 0.82f, ty = 1.07f, tz = wingZ + 0.06f, rx = -0.16f)
            // Small STI wing endplate graphic accent
            c.addBody(MeshBuilder.createBox(0.020f, 0.14f, 0.22f), a, tx = side * 0.862f, ty = wingY - 0.02f, tz = wingZ - 0.02f)
        }

        // Two-tone horizontal red-over-clear GC8/STI taillights (image 5)
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = -side * 0.08f
            c.addTrim(MeshBuilder.createBox(0.52f, 0.19f, 0.09f), grilleDark, tx = side * 0.60f, ty = 0.765f, tz = -2.07f, ry = yaw)
            c.addTail(MeshBuilder.createBox(0.47f, 0.092f, 0.075f), redTail, tx = side * 0.60f, ty = 0.805f, tz = -2.095f, ry = yaw)
            c.addChrome(MeshBuilder.createBox(0.47f, 0.068f, 0.075f), clearTail, tx = side * 0.60f, ty = 0.725f, tz = -2.095f, ry = yaw)
        }

        // TYPR 555 rear plate (image 5)
        c.addTrim(MeshBuilder.createBox(0.46f, 0.155f, 0.04f), darkTrim, ty = 0.48f, tz = -2.10f)
        extraDecals.add(
            23 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.43f, 0.145f),
                ty = 0.48f, tz = -2.125f, ry = PI.toFloat()
            )
        )

        // Sculpted multi-strake rally rear diffuser (image 4)
        c.addTrim(MeshBuilder.createBox(1.52f, 0.14f, 0.18f), darkTrim, ty = 0.25f, tz = -2.06f)
        for (fx in floatArrayOf(-0.62f, -0.31f, 0f, 0.31f, 0.62f)) {
            c.addTrim(MeshBuilder.createBox(0.032f, 0.17f, 0.22f), darkTrim, tx = fx, ty = 0.24f, tz = -2.10f)
        }

        // Iconic huge angled single left-exit stainless cannon muffler (image 5)
        c.addChrome(MeshBuilder.createCylinder(0.088f, 0.088f, 0.28f, 16), chrome, tx = -0.48f, ty = 0.26f, tz = -2.11f, rx = PI.toFloat() * 0.5f, ry = -0.14f)
        c.addTrim(MeshBuilder.createCylinder(0.068f, 0.068f, 0.295f, 14), 0xFF07090D.toInt(), tx = -0.48f, ty = 0.26f, tz = -2.115f, rx = PI.toFloat() * 0.5f, ry = -0.14f)

        val wStyle = if (isBlueWrc) WheelStyle.BBS_GOLD_MESH else WheelStyle.OZ_RALLY_WHITE
        return CarBlueprint(
            style = CarBodyStyle.RALLY,
            wheelStyle = wStyle,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.86f,
            lengthZ = 4.30f
        )
    }

    private fun beltYAtZ(z: Float): Float = when {
        z >= 0.70f -> 0.855f - 0.145f * ((z - 0.70f) / (2.06f - 0.70f)).coerceIn(0f, 1f)
        else -> 0.855f + 0.055f * ((-z + 0.70f) / 2.78f).coerceIn(0f, 1f)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.56f -> 0.92f - 0.052f * ((z - 1.56f) / 0.52f).coerceIn(0f, 1f)
        z <= -1.52f -> 0.92f - 0.048f * ((-1.52f - z) / 0.54f).coerceIn(0f, 1f)
        else -> 0.92f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.70f) / (2.06f - 0.70f)).coerceIn(0f, 1f)
        val crown = (1f - (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f).pow(2.0f)) * 0.022f
        return beltYAtZ(z) - 0.015f * u.pow(2.0f) + crown
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.40f, 0f, 0.40f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val u = zi.toFloat() / zSteps
            val z = 0.70f + (2.06f - 0.70f) * u
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn) * 0.055f)
            })
        }
        val hwNose = halfWidthAtZ(2.06f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.06f, abs(x), hwNose) - 0.060f, 2.09f - abs(xn) * 0.065f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.90f, outZ = 0.40f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.70f, -0.35f, 0f, 0.35f, 0.70f, 1f)
        val ys = floatArrayOf(0.24f, 0.48f, 0.695f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.8f) * 0.075f
                floatArrayOf(xn * 0.87f, y, 2.10f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.045f // 0.405f -> peak y = 0.765f!
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.06f to 0.26f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = FRONT_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.24f)
            stations.add(z to y)
        }
        stations.add(0.26f to 0.23f)
        stations.add(-0.24f to 0.23f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = REAR_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.24f)
            stations.add(z to y)
        }
        stations.add(-2.06f to 0.28f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.025f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.025f)
            grid[0].add(floatArrayOf(side * (hw - 0.042f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.004f), botY + span * 0.20f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.020f), botY + span * 0.45f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.026f), botY + span * 0.70f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.008f), botY + span * 0.89f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.018f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.06f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + 0.045f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.25f)
            val oz = cz + cos(ang) * (archR + 0.056f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.056f)).coerceAtLeast(0.25f)
            val hw = halfWidthAtZ(z) + 0.016f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.010f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.12f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearDeckPanel(): MeshData {
        val xs = floatArrayOf(-0.88f, -0.54f, 0f, 0.54f, 0.88f)
        val grid = listOf(
            xs.map { x -> floatArrayOf(x * 0.98f, 0.34f, -2.05f + abs(x) * 0.04f) },
            xs.map { x -> floatArrayOf(x * 0.98f, 0.56f, -2.08f + abs(x) * 0.04f) },
            xs.map { x -> floatArrayOf(x * 0.98f, 0.78f, -2.085f + abs(x) * 0.04f) },
            xs.map { x -> floatArrayOf(x * 0.97f, 0.91f, -2.03f + abs(x) * 0.04f) },
            xs.map { x -> floatArrayOf(x * 0.96f, 0.91f, -1.36f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.42f, outZ = -0.90f, creaseRow = 3)
    }
}
