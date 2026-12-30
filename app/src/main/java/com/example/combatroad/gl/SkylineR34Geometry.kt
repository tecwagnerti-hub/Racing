package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Nissan Skyline GT-R R34 (V-Spec / Nismo Z-Tune) 3D geometry generator:
 * - Iconic crisp boxy-muscular JDM coupe silhouette & tall C-pillar greenhouse
 * - Carbon-vented Nismo hood w/ heat extractor louvers, sharp rectangular dual-projector lamps
 * - Signature twin-slot R34 front bumper, exposed FMIC intercooler & GT-R red badge
 * - Nismo side skirts, vertical front fender ducts, tall double-blade GT-R rear wing
 * - Legendary 4 round quad taillights recessed directly into painted tail panel
 * - Japanese "48-50" plate, flanking reverse/fog lamps, diffuser strakes & single left cannon exhaust
 */
object SkylineR34Geometry {

    private const val FRONT_AXLE_Z = 1.38f
    private const val REAR_AXLE_Z = -1.32f
    private const val WHEEL_RADIUS = 0.365f
    private const val WHEEL_WIDTH = 0.30f
    private const val WHEEL_TRACK_X = 0.92f
    private const val ROOF_Y = 1.34f

    fun assembleSkylineR34(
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
        val darkTrim = 0xFF131720.toInt()
        val carbonDark = 0xFF1A1F2A.toInt()
        val wheelWellDark = 0xFF0A0D12.toInt()
        val grilleDark = 0xFF0B0E14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val intercooler = 0xFF94A3B8.toInt()
        val redTail = 0xFFDC2626.toInt()
        val innerAmberRed = 0xFFEA580C.toInt()
        val gtrRed = 0xFFEF4444.toInt()
        val xenon = 0xFFE0F2FE.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = 0xFFF59E0B.toInt(),
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Underbody Tub + Wheelhouse Arch Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.60f, yBottom = 0.23f,
                zRear = -2.08f, yRearTop = 0.84f, zRearTop = -1.68f,
                yBeltMid = 0.84f, zCowl = 0.72f, yCowlTop = 0.82f,
                zFront = 2.08f, yFrontTop = 0.62f, topTaperX = 0.11f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.37f, 0.37f, 0.17f, 14),
                    wheelWellDark,
                    tx = side * 0.64f, ty = WHEEL_RADIUS - 0.01f, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Long Flat Muscular Hood + Optional Carbon-Fiber Louvered Nismo Vent Center (images 7 & 8)
        c.addBody(buildHoodGrid(), p)
        c.addTrim(MeshBuilder.createBox(1.36f, 0.022f, 0.10f), grilleDark, ty = 0.855f, tz = 0.72f)
        // Carbon center bonnet panel + deep recessed extractor louver slats
        c.addTrim(MeshBuilder.createTaperedBox(0.96f, 0.020f, 1.18f, 0.86f, 0.94f), carbonDark, ty = 0.808f, tz = 1.40f, rx = 0.095f)
        c.addTrim(MeshBuilder.createBox(0.62f, 0.026f, 0.58f), grilleDark, ty = 0.816f, tz = 1.42f, rx = 0.095f)
        for (li in -2..2) {
            c.addTrim(
                MeshBuilder.createBox(0.58f, 0.018f, 0.036f),
                carbonDark, ty = 0.826f - li * 0.008f, tz = 1.42f + li * 0.095f, rx = 0.24f
            )
        }
        // Subtle silver aero hood pins
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createCylinder(0.020f, 0.020f, 0.018f, 10), chrome, tx = side * 0.42f, ty = 0.752f, tz = 1.94f)
        }

        // 3. Crisp Boxy R34 Widebody Flanks, Vertical Fender Air Gills, Nismo Side Skirts & Mirrors
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.056f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.068f), p)

            // Deep sculpted Nismo side skirts (image 7)
            c.addBody(MeshBuilder.createTaperedBox(0.11f, 0.125f, 1.88f, 0.94f, 0.95f), p, tx = side * 0.93f, ty = 0.23f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.12f, 0.034f, 1.92f), darkTrim, tx = side * 0.936f, ty = 0.168f, tz = 0.02f)

            // Iconic vertical bumper corner duct behind front wheel / ahead of front wheel (image 7)
            c.addTrim(MeshBuilder.createBox(0.055f, 0.24f, 0.095f), grilleDark, tx = side * 0.90f, ty = 0.38f, tz = 1.86f)

            // Crisp slim door shut-lines, recessed pocket & flush body handles
            c.addTrim(MeshBuilder.createBox(0.010f, 0.50f, 0.008f), darkTrim, tx = side * 0.925f, ty = 0.56f, tz = 0.66f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.50f, 0.008f), darkTrim, tx = side * 0.925f, ty = 0.56f, tz = -0.48f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.044f, 0.155f), 0xFF090C11.toInt(), tx = side * 0.924f, ty = 0.77f, tz = -0.32f)
            c.addBody(MeshBuilder.createTaperedBox(0.024f, 0.026f, 0.135f, 0.86f, 0.90f), p, tx = side * 0.934f, ty = 0.77f, tz = -0.32f)

            // Sculpted R34 aero side mirrors w/ reflective glass face
            c.addTrim(MeshBuilder.createTaperedBox(0.05f, 0.048f, 0.055f, 0.80f, 0.86f), darkTrim, tx = side * 0.89f, ty = 0.865f, tz = 0.56f)
            c.addBody(MeshBuilder.createTaperedBox(0.18f, 0.092f, 0.125f, 0.84f, 0.84f), p, tx = side * 0.98f, ty = 0.89f, tz = 0.55f)
            c.addChrome(MeshBuilder.createBox(0.138f, 0.062f, 0.010f), 0xFF9FB4CC.toInt(), tx = side * 0.98f, ty = 0.892f, tz = 0.490f)
        }

        // 4. Crisp Tall-Pillar R34 Coupe Cabin + Rear Wiper (image 9!)
        val cabinSpec = CabinSpec(
            zFrontBot = 0.72f, yFrontBot = 0.85f, wFrontBot = 0.81f,
            zFrontTop = 0.12f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.66f,
            zRearBot = -1.42f, yRearBot = 0.90f, wRearBot = 0.79f,
            zRearTop = -0.82f, yRearTop = ROOF_Y - 0.02f, wRearTop = 0.64f,
            midRoofZ = -0.34f, midRoofY = ROOF_Y, midRoofW = 0.66f,
            midBeltZ = -0.28f, midBeltY = 0.875f, midBeltW = 0.83f,
            roofCrownY = 0.022f,
            windshieldCrownZ = 0.026f,
            rearGlassCrownZ = 0.022f,
            aPillarWidthZ = 0.048f,
            bPillarZ = -0.30f, bPillarWidthZ = 0.052f,
            cPillarBotWidthZ = 0.145f, cPillarTopWidthZ = 0.115f,
            roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = darkTrim
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Front wipers + signature R34 rear glass wiper (image 9)
        for (wx in floatArrayOf(-0.22f, 0.15f)) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.016f, 0.022f), darkTrim, tx = wx, ty = 0.865f, tz = 0.71f, rz = 0.11f)
        }
        c.addTrim(MeshBuilder.createBox(0.36f, 0.018f, 0.024f), darkTrim, tx = 0.16f, ty = 0.955f, tz = -1.36f, rx = 0.45f, rz = -0.06f)

        // 5. Front Fascia: Iconic R34 Twin-Slot Nose, FMIC Intercooler, GT-R Badge & Sharp Xenon Lamps
        c.addBody(buildFrontFasciaPanel(), p)
        // Deep Nismo front chin splitter lip + twin side dive-plane canards (image 8)
        c.addBody(MeshBuilder.createBox(1.88f, 0.072f, 0.25f), p, ty = 0.225f, tz = 2.13f)
        c.addTrim(MeshBuilder.createBox(1.90f, 0.032f, 0.28f), darkTrim, ty = 0.172f, tz = 2.15f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.14f, 0.024f, 0.22f), carbonDark, tx = side * 0.91f, ty = 0.29f, tz = 2.08f, ry = side * 0.28f, rz = side * 0.18f)
        }

        // Upper slim rectangular GT-R grille slot + red GT-R badge
        c.addTrim(MeshBuilder.createBox(0.84f, 0.12f, 0.08f), grilleDark, ty = 0.625f, tz = 2.135f)
        c.addBody(MeshBuilder.createBox(0.085f, 0.056f, 0.04f), gtrRed, tx = 0.0f, ty = 0.625f, tz = 2.172f)
        c.addChrome(MeshBuilder.createBox(0.035f, 0.022f, 0.045f), chrome, tx = 0.0f, ty = 0.625f, tz = 2.174f)

        // Giant lower front-mount intercooler opening + polished aluminum cooling core
        c.addTrim(MeshBuilder.createBox(1.06f, 0.26f, 0.10f), grilleDark, ty = 0.365f, tz = 2.14f)
        c.addChrome(MeshBuilder.createBox(0.92f, 0.21f, 0.05f), 0xFF334155.toInt(), ty = 0.365f, tz = 2.125f)
        for (iy in floatArrayOf(0.44f, 0.39f, 0.34f, 0.29f)) {
            c.addChrome(MeshBuilder.createBox(0.90f, 0.016f, 0.055f), intercooler, ty = iy, tz = 2.155f)
        }

        // Side corner intake ducts + sharp rectangular R34 headlights (twin xenon projectors)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.135f, 0.09f), grilleDark, tx = side * 0.70f, ty = 0.34f, tz = 2.115f, ry = side * 0.10f)
            c.addTrim(MeshBuilder.createBox(0.24f, 0.085f, 0.09f), grilleDark, tx = side * 0.70f, ty = 0.49f, tz = 2.12f, ry = side * 0.10f)

            val yaw = side * 0.08f
            c.addTrim(MeshBuilder.createBox(0.42f, 0.145f, 0.10f), grilleDark, tx = side * 0.63f, ty = 0.635f, tz = 2.09f, ry = yaw)
            // Twin crisp round xenon projectors inside rectangular housing + clear glossy glass lens cover
            c.addHead(MeshBuilder.createCylinder(0.054f, 0.054f, 0.06f, 14), xenon, tx = side * 0.56f, ty = 0.635f, tz = 2.125f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.044f, 0.044f, 0.06f, 12), 0xFFFFFFFF.toInt(), tx = side * 0.69f, ty = 0.635f, tz = 2.115f, rx = PI.toFloat() * 0.5f, ry = yaw)
            // Clear/amber slim side corner marker
            c.addAmber(MeshBuilder.createBox(0.065f, 0.09f, 0.06f), 0xFFF59E0B.toInt(), tx = side * 0.80f, ty = 0.635f, tz = 2.10f, ry = yaw)
            c.addClearLens(MeshBuilder.createBox(0.41f, 0.142f, 0.055f), 0xFFE6F3FF.toInt(), tx = side * 0.63f, ty = 0.635f, tz = 2.152f, ry = yaw)
        }

        // 6. Rear Fascia: Legendary Quad Round Taillights, High GT-R Wing, Plate & Cannon Exhaust
        c.addBody(buildRearDeckPanel(), p)

        // Tall double-blade R34 GT-R rear wing (images 8 & 9)
        val wingY = 1.18f
        val wingZ = -2.02f
        c.addBody(MeshBuilder.createTaperedBox(1.80f, 0.055f, 0.34f, 0.96f, 0.90f), carbonDark, ty = wingY, tz = wingZ, rx = -0.09f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createBox(0.065f, 0.28f, 0.24f), p, tx = side * 0.54f, ty = 1.03f, tz = wingZ + 0.04f, rx = -0.10f)
            c.addBody(MeshBuilder.createBox(0.042f, 0.16f, 0.38f), p, tx = side * 0.88f, ty = wingY, tz = wingZ)
        }

        // LEGENDARY R34 QUAD ROUND TAILLIGHTS (recessed cleanly directly into painted tail panel — image 9!)
        for (side in floatArrayOf(-1f, 1f)) {
            // Outer LARGER round lamp
            c.addTrim(MeshBuilder.createCylinder(0.112f, 0.112f, 0.045f, 18), grilleDark, tx = side * 0.68f, ty = 0.785f, tz = -2.14f, rx = PI.toFloat() * 0.5f)
            c.addTail(MeshBuilder.createCylinder(0.092f, 0.092f, 0.050f, 18), redTail, tx = side * 0.68f, ty = 0.785f, tz = -2.148f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.042f, 0.042f, 0.054f, 12), 0xFF7F1D1D.toInt(), tx = side * 0.68f, ty = 0.785f, tz = -2.150f, rx = PI.toFloat() * 0.5f)
            // Inner SMALLER round lamp (classic R34 amber-red inner ring!)
            c.addTrim(MeshBuilder.createCylinder(0.082f, 0.082f, 0.045f, 16), grilleDark, tx = side * 0.45f, ty = 0.785f, tz = -2.14f, rx = PI.toFloat() * 0.5f)
            c.addTail(MeshBuilder.createCylinder(0.066f, 0.066f, 0.050f, 16), innerAmberRed, tx = side * 0.45f, ty = 0.785f, tz = -2.148f, rx = PI.toFloat() * 0.5f)
        }
        // Center high-mount LED 3rd brake light strip
        c.addTail(MeshBuilder.createBox(0.26f, 0.024f, 0.04f), redTail, ty = 0.905f, tz = -2.09f)

        // Authentic Japanese license plate "48-50" flanked by reverse/fog lamps (image 9!)
        c.addTrim(MeshBuilder.createBox(0.42f, 0.19f, 0.04f), darkTrim, ty = 0.49f, tz = -2.14f)
        extraDecals.add(
            21 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.39f, 0.17f),
                ty = 0.49f, tz = -2.165f, ry = PI.toFloat()
            )
        )
        // Left clear reverse lamp & right red rear fog lamp
        c.addChrome(MeshBuilder.createBox(0.16f, 0.065f, 0.045f), 0xFFE2E8F0.toInt(), tx = -0.34f, ty = 0.53f, tz = -2.15f)
        c.addTail(MeshBuilder.createBox(0.16f, 0.065f, 0.045f), redTail, tx = 0.34f, ty = 0.53f, tz = -2.15f)

        // Rear diffuser valance w/ strakes + iconic big single left-exit cannon muffler (image 9!)
        c.addTrim(MeshBuilder.createBox(1.66f, 0.14f, 0.18f), darkTrim, ty = 0.245f, tz = -2.10f)
        for (fx in floatArrayOf(-0.62f, -0.22f, 0.22f, 0.62f)) {
            c.addTrim(MeshBuilder.createBox(0.032f, 0.16f, 0.22f), darkTrim, tx = fx, ty = 0.24f, tz = -2.13f)
        }
        c.addChrome(MeshBuilder.createCylinder(0.088f, 0.088f, 0.28f, 18), chrome, tx = -0.46f, ty = 0.27f, tz = -2.16f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createTorus(0.078f, 0.011f, 6, 18), chrome, tx = -0.46f, ty = 0.27f, tz = -2.30f)
        c.addTrim(MeshBuilder.createCylinder(0.068f, 0.068f, 0.295f, 14), 0xFF07090D.toInt(), tx = -0.46f, ty = 0.27f, tz = -2.165f, rx = PI.toFloat() * 0.5f)

        val wStyle = if (s == 0xFFF8FAFC.toInt() || p == 0xFFF8FAFC.toInt()) WheelStyle.TWIN_5_MACHINED else WheelStyle.TE37_CONCAVE_BRONZE
        return CarBlueprint(
            style = CarBodyStyle.DRIFT,
            wheelStyle = wStyle,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.85f,
            lengthZ = 4.42f
        )
    }

    private fun beltYAtZ(z: Float): Float = when {
        z >= 0.72f -> 0.85f - 0.155f * ((z - 0.72f) / (2.12f - 0.72f)).coerceIn(0f, 1f)
        else -> 0.85f + 0.06f * ((-z + 0.72f) / 2.86f).coerceIn(0f, 1f)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.64f -> 0.93f - 0.052f * ((z - 1.64f) / 0.50f).coerceIn(0f, 1f)
        z <= -1.62f -> 0.93f - 0.044f * ((-1.62f - z) / 0.54f).coerceIn(0f, 1f)
        else -> 0.93f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.72f) / (2.12f - 0.72f)).coerceIn(0f, 1f)
        val crown = (1f - (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f).pow(2.2f)) * 0.018f
        return beltYAtZ(z) - 0.010f * u.pow(2.0f) + crown
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.40f, 0f, 0.40f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val u = zi.toFloat() / zSteps
            val z = 0.72f + (2.12f - 0.72f) * u
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn) * 0.042f)
            })
        }
        val hwNose = halfWidthAtZ(2.12f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.12f, abs(x), hwNose) - 0.056f, 2.15f - abs(xn) * 0.050f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.90f, outZ = 0.40f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.70f, -0.35f, 0f, 0.35f, 0.70f, 1f)
        val ys = floatArrayOf(0.24f, 0.48f, 0.69f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(2.0f) * 0.060f
                floatArrayOf(xn * 0.88f, y, 2.14f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.045f // 0.410f -> peak y = 0.775f!
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.12f to 0.25f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = FRONT_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.24f)
            stations.add(z to y)
        }
        stations.add(0.28f to 0.23f)
        stations.add(-0.26f to 0.23f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = REAR_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.24f)
            stations.add(z to y)
        }
        stations.add(-2.12f to 0.28f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.025f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.025f)
            grid[0].add(floatArrayOf(side * (hw - 0.040f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.004f), botY + span * 0.20f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.018f), botY + span * 0.46f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.024f), botY + span * 0.72f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.008f), botY + span * 0.89f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.016f), beltY, z))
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
        val xs = floatArrayOf(-0.89f, -0.54f, 0f, 0.54f, 0.89f)
        val grid = listOf(
            xs.map { x -> floatArrayOf(x * 0.99f, 0.32f, -2.11f + abs(x) * 0.032f) },
            xs.map { x -> floatArrayOf(x * 0.99f, 0.58f, -2.135f + abs(x) * 0.032f) },
            xs.map { x -> floatArrayOf(x * 0.99f, 0.80f, -2.14f + abs(x) * 0.032f) },
            xs.map { x -> floatArrayOf(x * 0.98f, 0.912f, -2.10f + abs(x) * 0.032f) },
            xs.map { x -> floatArrayOf(x * 0.97f, 0.912f, -1.42f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.42f, outZ = -0.90f, creaseRow = 3)
    }
}
