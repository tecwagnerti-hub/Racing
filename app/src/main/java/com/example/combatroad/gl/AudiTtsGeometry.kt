package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Audi TTS Quattro (Mk3 8S/FV Coupe) 3D geometry generator:
 * - Sculpted low fastback coupe silhouette with circular TT fender arches
 * - Iconic hexagonal Singleframe front grille w/ chrome surround & horizontal slats
 * - Four-ring chrome emblems (hood nose & rear deck), angular LED DRL headlights
 * - Aggressive corner bumper intakes, brushed aluminum TTS mirror caps
 * - Signature round aluminum fuel filler cap on right rear quarter
 * - Swept slim rear deck, fixed lip spoiler, stepped LED taillights & quad oval diffuser exhausts
 */
object AudiTtsGeometry {

    private const val FRONT_AXLE_Z = 1.28f
    private const val REAR_AXLE_Z = -1.24f
    private const val WHEEL_RADIUS = 0.36f
    private const val WHEEL_WIDTH = 0.285f
    private const val WHEEL_TRACK_X = 0.90f
    private const val ROOF_Y = 1.30f

    fun assembleAudiTts(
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
        val darkTrim = 0xFF141820.toInt()
        val wheelWellDark = 0xFF0A0D12.toInt()
        val grilleDark = 0xFF0C1016.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val brushedAlu = 0xFFCBD5E1.toInt()
        val redTail = 0xFFEF4444.toInt()
        val ledWhite = 0xFFF0F9FF.toInt()
        val amber = 0xFFF59E0B.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Underbody Tub + Wheelhouse Arch Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.56f, yBottom = 0.23f,
                zRear = -1.96f, yRearTop = 0.80f, zRearTop = -1.58f,
                yBeltMid = 0.80f, zCowl = 0.66f, yCowlTop = 0.78f,
                zFront = 1.94f, yFrontTop = 0.56f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.365f, 0.365f, 0.17f, 14),
                    wheelWellDark,
                    tx = side * 0.62f, ty = WHEEL_RADIUS - 0.01f, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Mk3 Hood w/ Twin Sharp Character Creases + Clamshell Front Edge
        c.addBody(buildHoodGrid(), p)
        c.addTrim(MeshBuilder.createBox(1.30f, 0.022f, 0.10f), grilleDark, ty = 0.818f, tz = 0.68f)
        // Hood twin crisp aerodynamic crease strakes
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                MeshBuilder.createTaperedBox(0.032f, 0.018f, 1.06f, 0.55f, 0.82f),
                p, tx = side * 0.39f, ty = 0.745f, tz = 1.32f, rx = 0.145f, ry = -side * 0.055f
            )
        }

        // 3. Sculpted Muscular Sides, Signature Circular TT Fender Flares, Side Skirts & Mirrors
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.062f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.068f), p)

            // Crisp rocker sill skirt
            c.addBody(MeshBuilder.createTaperedBox(0.095f, 0.115f, 1.72f, 0.92f, 0.95f), p, tx = side * 0.905f, ty = 0.24f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.11f, 0.034f, 1.76f), darkTrim, tx = side * 0.912f, ty = 0.175f, tz = 0.02f)

            // Door shut-lines & sculpted flush handle
            c.addTrim(MeshBuilder.createBox(0.016f, 0.48f, 0.012f), darkTrim, tx = side * 0.91f, ty = 0.54f, tz = 0.62f)
            c.addTrim(MeshBuilder.createBox(0.016f, 0.48f, 0.012f), darkTrim, tx = side * 0.915f, ty = 0.54f, tz = -0.44f, rx = -0.05f)
            c.addBody(MeshBuilder.createBox(0.032f, 0.032f, 0.145f), p, tx = side * 0.92f, ty = 0.72f, tz = -0.24f)

            // Brushed aluminum TTS side mirror caps on angled door stalks
            c.addTrim(MeshBuilder.createBox(0.05f, 0.07f, 0.06f), darkTrim, tx = side * 0.875f, ty = 0.835f, tz = 0.48f, rz = -side * 0.22f)
            c.addChrome(MeshBuilder.createTaperedBox(0.175f, 0.090f, 0.130f, 0.82f, 0.80f), brushedAlu, tx = side * 0.965f, ty = 0.875f, tz = 0.46f, ry = side * 0.10f)
        }

        // Signature round brushed-aluminum TT fuel filler cap (right rear quarter +X)
        c.addTrim(MeshBuilder.createCylinder(0.088f, 0.088f, 0.024f, 16), darkTrim, tx = 0.902f, ty = 0.825f, tz = -1.24f, rz = PI.toFloat() * 0.5f - 0.12f)
        c.addChrome(MeshBuilder.createCylinder(0.074f, 0.074f, 0.028f, 16), brushedAlu, tx = 0.908f, ty = 0.825f, tz = -1.24f, rz = PI.toFloat() * 0.5f - 0.12f)

        // 4. Swept Teardrop Fastback Cabin + Shark-Fin Roof Antenna
        val cabinSpec = CabinSpec(
            zFrontBot = 0.72f, yFrontBot = 0.825f, wFrontBot = 0.78f,
            zFrontTop = 0.04f, yFrontTop = ROOF_Y - 0.02f, wFrontTop = 0.62f,
            zRearBot = -1.48f, yRearBot = 0.875f, wRearBot = 0.72f,
            zRearTop = -0.78f, yRearTop = ROOF_Y - 0.04f, wRearTop = 0.58f,
            midRoofZ = -0.28f, midRoofY = ROOF_Y, midRoofW = 0.62f,
            midBeltZ = -0.24f, midBeltY = 0.855f, midBeltW = 0.80f,
            roofCrownY = 0.026f,
            windshieldCrownZ = 0.036f,
            rearGlassCrownZ = 0.030f,
            aPillarWidthZ = 0.052f,
            bPillarZ = -0.28f, bPillarWidthZ = 0.050f,
            cPillarBotWidthZ = 0.145f, cPillarTopWidthZ = 0.115f,
            roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = darkTrim
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Shark-fin antenna on rear roof
        c.addBody(MeshBuilder.createTaperedBox(0.055f, 0.088f, 0.16f, 0.45f, 0.35f), p, ty = ROOF_Y + 0.015f, tz = -0.84f, rx = -0.22f)
        // Windshield wipers
        for (wx in floatArrayOf(-0.22f, 0.14f)) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.016f, 0.022f), darkTrim, tx = wx, ty = 0.845f, tz = 0.69f, rz = 0.10f)
        }

        // 5. Front Fascia: Iconic Hexagonal Singleframe Grille + Corner Intakes + Sharp LED Headlights
        c.addBody(buildFrontFasciaPanel(), p)
        // Lower carbon/matte front splitter lip
        c.addTrim(MeshBuilder.createBox(1.74f, 0.048f, 0.22f), darkTrim, ty = 0.20f, tz = 2.04f)
        c.addChrome(MeshBuilder.createBox(1.10f, 0.020f, 0.06f), brushedAlu, ty = 0.22f, tz = 2.13f)

        // Hexagonal Singleframe recessed dark cavity + brushed chrome outer frame
        c.addTrim(MeshBuilder.createTaperedBox(1.00f, 0.39f, 0.09f, 1.12f, 0.90f), grilleDark, ty = 0.43f, tz = 2.075f)
        // Chrome Singleframe perimeter bezel bars (top, bottom, angled sides)
        c.addChrome(MeshBuilder.createBox(1.04f, 0.024f, 0.098f), chrome, ty = 0.625f, tz = 2.085f)
        c.addChrome(MeshBuilder.createBox(0.92f, 0.022f, 0.098f), chrome, ty = 0.238f, tz = 2.092f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createBox(0.024f, 0.40f, 0.098f), chrome, tx = side * 0.495f, ty = 0.43f, tz = 2.086f, rz = side * 0.16f)
        }
        // Horizontal double aluminum slats across Singleframe grille
        for (sy in floatArrayOf(0.55f, 0.47f, 0.39f, 0.31f)) {
            val w = 0.92f + ((sy - 0.31f) / 0.24f) * 0.06f
            c.addChrome(MeshBuilder.createBox(w, 0.015f, 0.08f), brushedAlu, ty = sy, tz = 2.118f)
        }
        // Front plate backing inside grille
        c.addTrim(MeshBuilder.createBox(0.46f, 0.135f, 0.04f), darkTrim, ty = 0.42f, tz = 2.125f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.42f, 0.125f), ty = 0.42f, tz = 2.150f)
        )

        // Four interlocking chrome rings emblem on front edge of hood (image 1)
        extraDecals.add(
            22 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.32f, 0.12f),
                ty = 0.689f, tz = 1.94f, rx = -1.26f
            )
        )

        // Aggressive side corner air intakes with horizontal aluminum blade
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.36f, 0.17f, 0.08f), grilleDark, tx = side * 0.69f, ty = 0.33f, tz = 1.99f, ry = side * 0.24f)
            c.addChrome(MeshBuilder.createBox(0.34f, 0.018f, 0.09f), brushedAlu, tx = side * 0.69f, ty = 0.31f, tz = 2.005f, ry = side * 0.24f)

            // Sharp angular Mk3 Audi Matrix LED headlights w/ DRL strip & crystal-clear glossy glass lens cover
            val yaw = side * 0.22f
            c.addTrim(MeshBuilder.createBox(0.40f, 0.115f, 0.14f), grilleDark, tx = side * 0.65f, ty = 0.59f, tz = 1.94f, rx = 0.18f, ry = yaw, rz = -side * 0.08f)
            c.addHead(MeshBuilder.createBox(0.34f, 0.036f, 0.12f), ledWhite, tx = side * 0.65f, ty = 0.568f, tz = 1.965f, rx = 0.18f, ry = yaw, rz = -side * 0.08f)
            c.addHead(MeshBuilder.createBox(0.28f, 0.030f, 0.11f), ledWhite, tx = side * 0.61f, ty = 0.612f, tz = 1.958f, rx = 0.18f, ry = yaw, rz = -side * 0.08f)
            c.addClearLens(MeshBuilder.createBox(0.39f, 0.115f, 0.026f), 0xFFE6F3FF.toInt(), tx = side * 0.65f, ty = 0.592f, tz = 2.035f, rx = 0.18f, ry = yaw, rz = -side * 0.08f)
            // Amber US-spec corner side marker bar
            c.addAmber(MeshBuilder.createBox(0.025f, 0.095f, 0.06f), amber, tx = side * 0.875f, ty = 0.49f, tz = 1.78f, ry = side * 0.08f)
        }

        // 6. Rear Fascia: Decklid + Fixed Rear Lip Spoiler + Wide Stepped LED Taillights + Diffuser w/ Oval Exhausts
        c.addBody(buildRearDeckPanel(), p)
        // Subtle sporty black/body-color fixed rear lip spoiler (images 2 & 3)
        c.addBody(MeshBuilder.createTaperedBox(1.36f, 0.042f, 0.18f, 0.94f, 0.82f), darkTrim, ty = 0.918f, tz = -1.94f, rx = -0.10f)
        // Rear four-ring chrome emblem centered on trunk face (image 2)
        extraDecals.add(
            22 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.28f, 0.10f),
                ty = 0.805f, tz = -2.055f, ry = PI.toFloat(), rx = 0.06f
            )
        )
        // Rear license plate
        c.addTrim(MeshBuilder.createBox(0.46f, 0.14f, 0.04f), darkTrim, ty = 0.625f, tz = -2.055f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.42f, 0.125f),
                ty = 0.625f, tz = -2.080f, ry = PI.toFloat()
            )
        )

        // Wide slim Audi LED taillights with stepped inner lightbars (images 2 & 3)
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = -side * 0.14f
            c.addTrim(MeshBuilder.createBox(0.48f, 0.125f, 0.09f), grilleDark, tx = side * 0.62f, ty = 0.775f, tz = -2.01f, ry = yaw)
            c.addTail(MeshBuilder.createBox(0.44f, 0.032f, 0.08f), redTail, tx = side * 0.62f, ty = 0.812f, tz = -2.03f, ry = yaw)
            c.addTail(MeshBuilder.createBox(0.42f, 0.032f, 0.08f), redTail, tx = side * 0.62f, ty = 0.742f, tz = -2.03f, ry = yaw)
            // Vertical inner stepped segments
            for (vx in floatArrayOf(0.46f, 0.60f, 0.74f)) {
                c.addTail(MeshBuilder.createBox(0.028f, 0.085f, 0.085f), redTail, tx = side * vx, ty = 0.775f, tz = -2.025f, ry = yaw)
            }
        }

        // Sculpted dark rear diffuser valance w/ horizontal aluminum trim & large oval chrome exhausts
        c.addTrim(MeshBuilder.createBox(1.52f, 0.17f, 0.14f), darkTrim, ty = 0.30f, tz = -2.02f)
        c.addChrome(MeshBuilder.createBox(1.38f, 0.022f, 0.12f), brushedAlu, ty = 0.255f, tz = -2.055f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Wide oval chrome exhaust tip + dark hollow bore
            c.addChrome(MeshBuilder.createCylinder(0.068f, 0.068f, 0.20f, 16), chrome, tx = side * 0.50f, ty = 0.30f, tz = -2.06f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.052f, 0.052f, 0.215f, 14), 0xFF07090D.toInt(), tx = side * 0.50f, ty = 0.30f, tz = -2.065f, rx = PI.toFloat() * 0.5f)
            // Secondary inner TTS subtle tip shadow for sporty quad look if accent matches dark
            if (s != p) {
                c.addChrome(MeshBuilder.createCylinder(0.052f, 0.052f, 0.18f, 14), chrome, tx = side * 0.36f, ty = 0.30f, tz = -2.05f, rx = PI.toFloat() * 0.5f)
                c.addTrim(MeshBuilder.createCylinder(0.038f, 0.038f, 0.195f, 12), 0xFF07090D.toInt(), tx = side * 0.36f, ty = 0.30f, tz = -2.055f, rx = PI.toFloat() * 0.5f)
            }
        }

        return CarBlueprint(
            style = CarBodyStyle.AUDITTS,
            wheelStyle = WheelStyle.TWIN_5_MACHINED,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.80f,
            lengthZ = 4.19f
        )
    }

    private fun beltYAtZ(z: Float): Float = when {
        z >= 0.68f -> 0.845f - 0.185f * ((z - 0.68f) / (2.02f - 0.68f)).coerceIn(0f, 1f)
        else -> 0.845f + 0.060f * ((-z + 0.68f) / 2.72f).coerceIn(0f, 1f)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.54f -> 0.91f - 0.075f * ((z - 1.54f) / 0.52f).coerceIn(0f, 1f)
        z <= -1.52f -> 0.91f - 0.062f * ((-1.52f - z) / 0.54f).coerceIn(0f, 1f)
        else -> 0.91f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.68f) / (2.04f - 0.68f)).coerceIn(0f, 1f)
        val crown = (1f - (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f).pow(1.8f)) * 0.036f
        return beltYAtZ(z) - 0.028f * u.pow(2.0f) + crown
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val u = zi.toFloat() / zSteps
            val z = 0.68f + (2.03f - 0.68f) * u
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.6f) * 0.08f)
            })
        }
        val hwNose = halfWidthAtZ(2.04f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.04f, abs(x), hwNose) - 0.055f, 2.07f - abs(xn).pow(1.6f) * 0.09f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.22f, 0.44f, 0.64f)
        val grid = ys.map { y ->
            val hw = 0.84f
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.7f) * 0.115f
                floatArrayOf(xn * hw, y, 2.08f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.045f // 0.405f -> peak y = 0.765f!
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.01f to 0.24f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = FRONT_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.23f)
            stations.add(z to y)
        }
        stations.add(0.24f to 0.22f)
        stations.add(-0.24f to 0.22f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = REAR_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.23f)
            stations.add(z to y)
        }
        stations.add(-2.02f to 0.28f)
        val ordered = stations.sortedByDescending { it.first }
        // 6 smooth rounded vertical rows (zero sharp boxy crease on sculpted Mk3 Audi TT!)
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.025f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.025f)
            grid[0].add(floatArrayOf(side * (hw - 0.050f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.008f), botY + span * 0.20f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.022f), botY + span * 0.44f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.68f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.008f), botY + span * 0.88f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.022f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + 0.045f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.24f)
            val oz = cz + cos(ang) * (archR + 0.058f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.058f)).coerceAtLeast(0.24f)
            val hw = halfWidthAtZ(z) + 0.016f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.010f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.12f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearDeckPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.85f, 0.32f, -2.02f + abs(xn).pow(1.6f) * 0.09f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.86f, 0.56f, -2.045f + abs(xn).pow(1.6f) * 0.09f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.86f, 0.77f, -2.05f + abs(xn).pow(1.6f) * 0.09f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.84f, 0.895f, -1.99f + abs(xn).pow(1.6f) * 0.09f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.84f, 0.895f, -1.48f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.42f, outZ = -0.90f, creaseRow = 3)
    }
}
