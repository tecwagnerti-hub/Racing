package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Rimac Nevera EV hypercar 3D geometry generator:
 * - Smooth sculpted electric hypercar silhouette with rounded 6-row flanks & circular arches
 * - Deep front hood extraction duct, carbon bumper fangs & swept clear-lens projector headlights
 * - Iconic dark carbon side "cravat" aero blade sweeping down behind front wheels
 * - Active rear wing with accent endplates, sweeping L/J-shaped LED taillight blades
 * - Massive twin Venturi rear diffuser tunnels (pure EV — no exhaust pipes!)
 */
object RimacNeveraGeometry {

    private const val FRONT_AXLE_Z = 1.50f
    private const val REAR_AXLE_Z = -1.44f
    private const val WHEEL_RADIUS = 0.37f
    private const val WHEEL_WIDTH = 0.31f
    private const val WHEEL_TRACK_X = 1.00f
    private const val ROOF_Y = 1.12f

    fun assembleNevera(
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
        val carbonDark = 0xFF10141C.toInt()
        val wheelWellDark = 0xFF06080C.toInt()
        val grilleDark = 0xFF090D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFE0F2FE.toInt()
        val redTail = 0xFFEF4444.toInt()
        val amber = 0xFFF59E0B.toInt()
        val isTealBronze = spec.paletteId == "ciano-solaris" || (p and 0x00FFFFFF) == 0x0EA5E9

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, carbonDark, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Carbon Underbody Tub (safely inset) + Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.44f, yBottom = 0.20f,
                zRear = -1.96f, yRearTop = 0.66f, zRearTop = -1.58f,
                yBeltMid = 0.65f, zCowl = 0.76f, yCowlTop = 0.64f,
                zFront = 2.00f, yFrontTop = 0.36f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.39f, 0.39f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.68f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Smooth Sculpted Front Hood + Flush Curved Center Aero Duct
        c.addBody(buildHoodGrid(), p)
        val neveraDuctGrid = (0..4).map { zi ->
            val z = 1.40f + 0.44f * (zi / 4f)
            val hw = halfWidthAtZ(z) - 0.004f
            val w = 0.22f * (1f - 0.22f * (zi / 4f))
            listOf(
                floatArrayOf(-w, hoodSurfaceY(z, w, hw) + 0.004f, z),
                floatArrayOf(0f, hoodSurfaceY(z, 0f, hw) + 0.006f, z),
                floatArrayOf(w, hoodSurfaceY(z, w, hw) + 0.004f, z)
            )
        }
        c.addTrim(MeshBuilder.createSmoothGrid(neveraDuctGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), grilleDark)

        // 3. Smooth 6-Row Flanks, Circular Arches & Iconic Nevera Carbon "Cravat" Side Blade!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.068f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.082f), p)

            // Flush Rimac "Cravat" side blade behind front wheel arch
            c.addTrim(
                MeshBuilder.createTaperedBox(0.026f, 0.26f, 0.80f, 0.84f, 0.92f),
                carbonDark, tx = side * 0.996f, ty = 0.46f, tz = 0.36f, rx = 0.16f
            )
            // Subtle accent trim edging bottom of cravat blade
            c.addBody(
                MeshBuilder.createBox(0.016f, 0.018f, 0.78f),
                a, tx = side * 1.012f, ty = 0.33f, tz = 0.34f, rx = 0.16f
            )

            // Sculpted carbon side rocker skirt
            c.addTrim(MeshBuilder.createTaperedBox(0.15f, 0.068f, 1.98f, 0.95f, 0.92f), carbonDark, tx = side * 0.99f, ty = 0.195f, tz = 0.02f)

            // Flush rear flank intake pocket feeding battery cooling radiators
            c.addTrim(
                MeshBuilder.createTaperedBox(0.036f, 0.26f, 0.40f, 0.86f, 0.72f),
                grilleDark, tx = side * 0.985f, ty = 0.50f, tz = -0.66f, ry = side * 0.06f
            )

            // Sleek body-color aero mirrors
            c.addTrim(MeshBuilder.createBox(0.085f, 0.032f, 0.044f), carbonDark, tx = side * 0.93f, ty = 0.78f, tz = 0.46f, rz = -side * 0.22f)
            c.addBody(MeshBuilder.createTaperedBox(0.165f, 0.072f, 0.105f, 0.78f, 0.74f), p, tx = side * 1.04f, ty = 0.81f, tz = 0.44f, ry = side * 0.14f)
        }

        // 4. Compact Teardrop Bubble Canopy
        val cabinSpec = CabinSpec(
            zFrontBot = 0.90f, yFrontBot = 0.74f, wFrontBot = 0.77f,
            zFrontTop = 0.18f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.55f,
            zRearBot = -1.16f, yRearBot = 0.81f, wRearBot = 0.71f,
            zRearTop = -0.58f, yRearTop = ROOF_Y - 0.01f, wRearTop = 0.53f,
            midRoofZ = -0.22f, midRoofY = ROOF_Y, midRoofW = 0.56f,
            midBeltZ = -0.18f, midBeltY = 0.76f, midBeltW = 0.79f,
            roofCrownY = 0.026f,
            windshieldCrownZ = 0.056f,
            rearGlassCrownZ = 0.028f,
            aPillarWidthZ = 0.046f,
            bPillarZ = -0.34f, bPillarWidthZ = 0.040f,
            cPillarBotWidthZ = 0.14f, cPillarTopWidthZ = 0.10f,
            roofColor = carbonDark, pillarColor = carbonDark, bPillarColor = carbonDark, trimColor = carbonDark
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        CabinBuilder.addShoulderDeckBridge(
            cabinSpec, c, p,
            outerHalfWidthAtZ = ::halfWidthAtZ,
            outerBeltYAtZ = ::beltYAtZ
        )
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), carbonDark, tx = -0.05f, ty = 0.755f, tz = 0.88f, rz = 0.05f)

        // 5. Rear Deck + Active Wing with Signature Endplates
        c.addBody(buildRearDeckPanel(), p)
        // Flush dark gloss rear glass engine/deck surround
        c.addTrim(
            MeshBuilder.createTaperedBox(0.72f, 0.018f, 0.88f, 0.88f, 0.96f),
            0xFF141822.toInt(), ty = 0.828f, tz = -1.24f, rx = 0.03f
        )
        // Active deployed Nevera carbon wing on twin angled struts
        c.addTrim(
            MeshBuilder.createTaperedBox(1.88f, 0.042f, 0.30f, 0.98f, 0.86f),
            carbonDark, ty = 1.04f, tz = -2.08f, rx = -0.10f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                MeshBuilder.createTaperedBox(0.042f, 0.24f, 0.18f, 0.90f, 0.80f),
                carbonDark, tx = side * 0.50f, ty = 0.91f, tz = -2.00f, rx = -0.12f
            )
            // Wing endplates painted in accent/secondary (matches blue endplate on white Nevera!)
            c.addBody(
                MeshBuilder.createTaperedBox(0.036f, 0.18f, 0.34f, 0.90f, 0.78f),
                a, tx = side * 0.95f, ty = 1.01f, tz = -2.08f, rx = -0.08f
            )
        }

        // 6. Front Fascia: Aggressive Carbon Bumper Fangs & Swept Clear-Lens Projector Headlights
        c.addBody(buildFrontFasciaPanel(), p)
        c.addTrim(MeshBuilder.createBox(1.96f, 0.044f, 0.28f), carbonDark, ty = 0.18f, tz = 2.18f)
        c.addTrim(MeshBuilder.createTaperedBox(1.56f, 0.20f, 0.10f, 0.92f, 0.94f), grilleDark, ty = 0.295f, tz = 2.19f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Iconic Nevera lower bumper carbon fangs framing the outer air curtains
            c.addTrim(
                MeshBuilder.createTaperedBox(0.28f, 0.24f, 0.14f, 0.84f, 0.92f),
                carbonDark, tx = side * 0.76f, ty = 0.30f, tz = 2.14f, ry = side * 0.20f
            )
            c.addBody(
                MeshBuilder.createBox(0.055f, 0.22f, 0.12f),
                p, tx = side * 0.60f, ty = 0.30f, tz = 2.19f, rz = -side * 0.18f
            )

            // Swept sharp electric projector headlights + clear glass cover
            val yaw = side * 0.16f
            c.addTrim(
                MeshBuilder.createTaperedBox(0.36f, 0.078f, 0.38f, 0.84f, 0.92f),
                grilleDark, tx = side * 0.66f, ty = 0.52f, tz = 1.97f, rx = 0.32f, ry = yaw
            )
            c.addHead(
                MeshBuilder.createBox(0.28f, 0.020f, 0.26f),
                ledWhite, tx = side * 0.66f, ty = 0.506f, tz = 2.01f, rx = 0.32f, ry = yaw
            )
            c.addHead(
                MeshBuilder.createBox(0.080f, 0.042f, 0.065f),
                0xFFFFFFFF.toInt(), tx = side * 0.60f, ty = 0.535f, tz = 2.02f, rx = 0.32f, ry = yaw
            )
            c.addHead(
                MeshBuilder.createBox(0.080f, 0.040f, 0.065f),
                0xFFFFFFFF.toInt(), tx = side * 0.73f, ty = 0.550f, tz = 1.98f, rx = 0.32f, ry = yaw
            )
            c.addClearLens(
                MeshBuilder.createTaperedBox(0.37f, 0.024f, 0.40f, 0.86f, 0.94f),
                0xFFE0F2FE.toInt(), tx = side * 0.66f, ty = 0.556f, tz = 2.00f, rx = 0.32f, ry = yaw
            )
            c.addAmber(MeshBuilder.createBox(0.024f, 0.036f, 0.09f), amber, tx = side * 0.95f, ty = 0.43f, tz = 1.89f, ry = side * 0.08f)
        }

        // 7. Rear Fascia: Sweeping L/J-Shaped LED Taillight Blades + Massive Twin Venturi Diffuser (Pure EV!)
        c.addTrim(MeshBuilder.createBox(1.88f, 0.14f, 0.08f), carbonDark, ty = 0.70f, tz = -2.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Sweeping L/J-shaped Nevera LED taillight blade curving upward on outer corner
            c.addTrim(MeshBuilder.createBox(0.56f, 0.11f, 0.08f), grilleDark, tx = side * 0.64f, ty = 0.66f, tz = -2.20f, ry = -side * 0.08f)
            c.addTail(MeshBuilder.createBox(0.48f, 0.028f, 0.06f), redTail, tx = side * 0.62f, ty = 0.625f, tz = -2.225f, ry = -side * 0.08f)
            c.addTail(MeshBuilder.createBox(0.032f, 0.14f, 0.06f), redTail, tx = side * 0.86f, ty = 0.685f, tz = -2.205f, rz = -side * 0.14f)
            c.addTail(MeshBuilder.createBox(0.28f, 0.018f, 0.05f), 0xFFFCA5A5.toInt(), tx = side * 0.60f, ty = 0.675f, tz = -2.228f, ry = -side * 0.08f)

            // Massive twin Venturi EV rear diffuser tunnel arches (signature Nevera rear!)
            c.addTrim(
                MeshBuilder.createTaperedBox(0.54f, 0.28f, 0.26f, 0.90f, 0.88f),
                carbonDark, tx = side * 0.54f, ty = 0.25f, tz = -2.16f
            )
            c.addTrim(
                MeshBuilder.createTaperedBox(0.42f, 0.22f, 0.24f, 0.88f, 0.90f),
                0xFF06080C.toInt(), tx = side * 0.54f, ty = 0.23f, tz = -2.21f
            )
            // Vertical corner diffuser blades
            c.addTrim(MeshBuilder.createBox(0.030f, 0.28f, 0.28f), carbonDark, tx = side * 0.82f, ty = 0.25f, tz = -2.20f)
            c.addTrim(MeshBuilder.createBox(0.028f, 0.26f, 0.26f), carbonDark, tx = side * 0.28f, ty = 0.24f, tz = -2.20f)
            // Subtle rear vent slit behind rear tire
            c.addTrim(MeshBuilder.createBox(0.06f, 0.26f, 0.12f), grilleDark, tx = side * 0.94f, ty = 0.52f, tz = -2.16f)
        }
        // Central plate recess between the twin Venturi tunnels
        c.addTrim(MeshBuilder.createBox(0.48f, 0.15f, 0.04f), carbonDark, ty = 0.44f, tz = -2.22f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.44f, 0.13f),
                ty = 0.44f, tz = -2.248f, ry = PI.toFloat()
            )
        )

        val wStyle = if (isTealBronze) WheelStyle.TE37_CONCAVE_BRONZE else WheelStyle.TWIN_5_MACHINED
        return CarBlueprint(
            style = CarBodyStyle.FUTURE,
            wheelStyle = wStyle,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.68f,
            lengthZ = 4.50f
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.78f) 0.148f * exp(-((z - FRONT_AXLE_Z) / 0.48f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.78f -> (0.74f - 0.28f * ((z - 0.78f) / (2.18f - 0.78f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.74f + 0.085f * ((-z + 0.78f) / 2.96f).coerceIn(0f, 1f)
        }
        val frontArchR = WHEEL_RADIUS + 0.045f
        val dzF = abs(z - FRONT_AXLE_Z)
        val frontClear = if (dzF < frontArchR) WHEEL_RADIUS + sqrt((frontArchR * frontArchR - dzF * dzF).coerceAtLeast(0f)) + 0.027f else 0f
        val rearArchR = WHEEL_RADIUS + 0.060f
        val dzR = abs(z - REAR_AXLE_Z)
        val rearClear = if (dzR < rearArchR) WHEEL_RADIUS + sqrt((rearArchR * rearArchR - dzR * dzR).coerceAtLeast(0f)) + 0.027f else 0f
        return max(base, max(frontClear, rearClear))
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.64f -> 1.00f - 0.080f * ((z - 1.64f) / 0.56f).coerceIn(0f, 1f)
        z <= -1.58f -> 1.01f - 0.054f * ((-1.58f - z) / 0.62f).coerceIn(0f, 1f)
        z < -0.50f -> 1.00f + 0.016f * ((-0.50f - z) / 1.08f).coerceIn(0f, 1f)
        else -> 1.00f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.78f) / (2.18f - 0.78f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.74f - 0.28f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.35f)
        val crown = (1f - xFrac.pow(1.8f)) * 0.022f
        val base = baseBelt + haunch + crown - 0.020f * u * u
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.78f + (2.18f - 0.78f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.6f) * 0.105f)
            })
        }
        val hwNose = halfWidthAtZ(2.20f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.20f, abs(x), hwNose) - 0.055f, 2.23f - abs(xn).pow(1.6f) * 0.11f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.20f, 0.33f, 0.44f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.7f) * 0.13f
                floatArrayOf(xn * 0.92f, y, 2.22f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.045f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.14f to 0.22f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.22f))
        }
        stations.add(0.32f to 0.20f)
        stations.add(-0.32f to 0.20f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.015f)) to (WHEEL_RADIUS + sin(ang) * (archR + 0.015f)).coerceAtLeast(0.22f))
        }
        stations.add(-2.18f to 0.25f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.055f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.008f), botY + span * 0.20f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.026f), botY + span * 0.44f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.030f), botY + span * 0.68f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.024f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + if (isFront) 0.045f else 0.060f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.23f)
            val oz = cz + cos(ang) * (archR + 0.055f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.055f)).coerceAtLeast(0.23f)
            val hw = halfWidthAtZ(z) + 0.018f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.010f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearDeckPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.25f, -2.18f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.52f, -2.20f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.74f, -2.19f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.81f, -2.11f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.83f, -1.16f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.40f, outZ = -0.92f, creaseRow = 3)
    }
}
