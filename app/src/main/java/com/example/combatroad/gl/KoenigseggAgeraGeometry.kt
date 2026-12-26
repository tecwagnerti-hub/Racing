package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Koenigsegg Agera R / RS / One:1 3D geometry generator:
 * - Smooth sculpted Swedish teardrop silhouette with wraparound fighter-helmet windshield
 * - Sweeping boomerang side air intakes & exposed carbon rocker skirts
 * - Roof air scoop, rear cooling louvers & curved top-mounted twin-strut swan-neck rear wing
 * - Iconic hollow red-ring LED taillights with horizontal silver inner dash bars
 * - Full-width carbon rear honeycomb grille & huge central trapezoidal chrome exhaust
 */
object KoenigseggAgeraGeometry {

    private const val FRONT_AXLE_Z = 1.48f
    private const val REAR_AXLE_Z = -1.42f
    private const val WHEEL_RADIUS = 0.37f
    private const val WHEEL_WIDTH = 0.32f
    private const val WHEEL_TRACK_X = 1.00f
    private const val ROOF_Y = 1.10f

    fun assembleAgera(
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
        val ledWhite = 0xFFF0F9FF.toInt()
        val redTail = 0xFFEF4444.toInt()
        val amber = 0xFFF59E0B.toInt()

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
                yBeltMid = 0.66f, zCowl = 0.74f, yCowlTop = 0.64f,
                zFront = 1.98f, yFrontTop = 0.36f, topTaperX = 0.14f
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

        // 2. Smooth Teardrop Hood + Flush Curved Center Extraction Vent + Accent Stripes
        c.addBody(buildHoodGrid(), p)
        val ageraVentGrid = (0..4).map { zi ->
            val z = 1.36f + 0.44f * (zi / 4f)
            val hw = halfWidthAtZ(z) - 0.004f
            val w = 0.16f * (1f - 0.20f * (zi / 4f))
            listOf(
                floatArrayOf(-w, hoodSurfaceY(z, w, hw) + 0.004f, z),
                floatArrayOf(0f, hoodSurfaceY(z, 0f, hw) + 0.006f, z),
                floatArrayOf(w, hoodSurfaceY(z, w, hw) + 0.004f, z)
            )
        }
        c.addTrim(MeshBuilder.createSmoothGrid(ageraVentGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), grilleDark)
        // Twin thin racing stripes hugging hood & roof (Agera R / One:1 heritage cue)
        for (side in floatArrayOf(-1f, 1f)) {
            val stripeGrid = (0..5).map { zi ->
                val z = 0.88f + 1.12f * (zi / 5f)
                val hw = halfWidthAtZ(z) - 0.004f
                val xc = side * 0.15f
                val pts = listOf(
                    floatArrayOf(xc - side * 0.018f, hoodSurfaceY(z, abs(xc - side * 0.018f), hw) + 0.006f, z),
                    floatArrayOf(xc + side * 0.018f, hoodSurfaceY(z, abs(xc + side * 0.018f), hw) + 0.006f, z)
                )
                if (side > 0f) pts else pts.reversed()
            }
            c.addBody(MeshBuilder.createSmoothGrid(stripeGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), a)
            c.addBody(
                MeshBuilder.createBox(0.036f, 0.016f, 0.72f),
                a, tx = side * 0.15f, ty = ROOF_Y + 0.025f, tz = -0.22f
            )
        }

        // 3. Smooth 6-Row Flanks, Circular Wheel Arches & Boomerang Side Air Intakes
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.068f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.084f), p)

            // Carbon lower rocker aero skirts + subtle accent pinstripe
            c.addTrim(MeshBuilder.createTaperedBox(0.15f, 0.066f, 1.94f, 0.95f, 0.92f), carbonDark, tx = side * 0.99f, ty = 0.195f, tz = 0.02f)
            c.addBody(MeshBuilder.createBox(0.018f, 0.020f, 1.88f), a, tx = side * 1.05f, ty = 0.22f, tz = 0.02f)

            // Flush Agera boomerang side air intake scoop behind door
            c.addTrim(
                MeshBuilder.createTaperedBox(0.036f, 0.28f, 0.42f, 0.86f, 0.74f),
                grilleDark, tx = side * 0.985f, ty = 0.52f, tz = -0.58f, ry = side * 0.06f
            )
            c.addBody(
                MeshBuilder.createBox(0.024f, 0.26f, 0.050f),
                a, tx = side * 1.015f, ty = 0.52f, tz = -0.44f, rx = 0.22f
            )
            // Front fender gill vent behind front wheel
            c.addTrim(MeshBuilder.createBox(0.026f, 0.18f, 0.14f), grilleDark, tx = side * 0.985f, ty = 0.48f, tz = 0.86f, ry = -side * 0.05f)

            // Aerodynamic wing mirrors on long thin stalks
            c.addTrim(MeshBuilder.createBox(0.11f, 0.030f, 0.042f), carbonDark, tx = side * 0.92f, ty = 0.77f, tz = 0.44f, rz = -side * 0.24f)
            c.addBody(MeshBuilder.createTaperedBox(0.165f, 0.068f, 0.105f, 0.78f, 0.74f), s, tx = side * 1.04f, ty = 0.80f, tz = 0.42f, ry = side * 0.14f)
        }

        // 4. Wraparound Fighter-Jet Helmet Canopy
        val cabinSpec = CabinSpec(
            zFrontBot = 0.88f, yFrontBot = 0.74f, wFrontBot = 0.76f,
            zFrontTop = 0.18f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.53f,
            zRearBot = -1.16f, yRearBot = 0.82f, wRearBot = 0.70f,
            zRearTop = -0.56f, yRearTop = ROOF_Y - 0.015f, wRearTop = 0.51f,
            midRoofZ = -0.20f, midRoofY = ROOF_Y, midRoofW = 0.54f,
            midBeltZ = -0.16f, midBeltY = 0.76f, midBeltW = 0.78f,
            roofCrownY = 0.028f,
            windshieldCrownZ = 0.072f,
            rearGlassCrownZ = 0.030f,
            aPillarWidthZ = 0.042f,
            bPillarZ = -0.32f, bPillarWidthZ = 0.038f,
            cPillarBotWidthZ = 0.14f, cPillarTopWidthZ = 0.10f,
            roofColor = p, pillarColor = carbonDark, bPillarColor = carbonDark, trimColor = carbonDark
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        CabinBuilder.addShoulderDeckBridge(
            cabinSpec, c, p,
            outerHalfWidthAtZ = ::halfWidthAtZ,
            outerBeltYAtZ = ::beltYAtZ
        )
        // Iconic center vertical Agera single wiper
        c.addTrim(MeshBuilder.createBox(0.022f, 0.018f, 0.40f), carbonDark, tx = 0f, ty = 0.88f, tz = 0.56f, rx = -0.44f)

        // 5. Rear Engine Deck + Roof Air Scoop + Carbon Cooling Louvers + Top-Mounted Curved Wing!
        c.addBody(buildRearDeckPanel(), p)
        // Roof air scoop (One:1 / Agera R inspired)
        c.addTrim(
            MeshBuilder.createTaperedBox(0.24f, 0.10f, 0.62f, 0.78f, 0.88f),
            carbonDark, ty = ROOF_Y + 0.052f, tz = -0.60f, rx = -0.05f
        )
        // Flush exposed dark carbon center engine cover with cooling louver ribs
        c.addTrim(
            MeshBuilder.createTaperedBox(0.64f, 0.018f, 0.92f, 0.88f, 0.96f),
            carbonDark, ty = 0.835f, tz = -1.26f, rx = 0.03f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (li in 0..3) {
                c.addTrim(
                    MeshBuilder.createBox(0.22f, 0.014f, 0.08f),
                    grilleDark, tx = side * 0.50f, ty = 0.825f - li * 0.006f, tz = -1.04f - li * 0.18f, rx = -0.08f
                )
            }
        }

        // Top-mounted curved swan-neck twin-strut Koenigsegg rear wing!
        c.addTrim(
            MeshBuilder.createTaperedBox(1.94f, 0.044f, 0.34f, 0.98f, 0.86f),
            carbonDark, ty = 1.15f, tz = -2.06f, rx = -0.10f
        )
        c.addBody(
            MeshBuilder.createBox(1.90f, 0.018f, 0.045f),
            a, ty = 1.175f, tz = -2.20f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            // Top-mounted curved swan-neck uprights grabbing the top surface of the wing
            c.addTrim(
                MeshBuilder.createTaperedBox(0.040f, 0.36f, 0.24f, 0.88f, 0.78f),
                carbonDark, tx = side * 0.44f, ty = 0.98f, tz = -1.86f, rx = 0.18f
            )
            c.addTrim(
                MeshBuilder.createBox(0.042f, 0.055f, 0.28f),
                carbonDark, tx = side * 0.44f, ty = 1.18f, tz = -1.98f, rx = -0.06f
            )
            // Sculpted curved wing endplates with contrast accent stripe
            c.addBody(
                MeshBuilder.createTaperedBox(0.036f, 0.24f, 0.40f, 0.88f, 0.74f),
                p, tx = side * 0.98f, ty = 1.09f, tz = -2.06f, rx = -0.08f
            )
            c.addBody(
                MeshBuilder.createBox(0.042f, 0.022f, 0.34f),
                a, tx = side * 0.98f, ty = 0.99f, tz = -2.06f, rx = -0.08f
            )
        }

        // 6. Front Fascia: Low Splitter, Canards & Swept Clear-Lens Projector Headlights
        c.addBody(buildFrontFasciaPanel(), p)
        c.addTrim(MeshBuilder.createBox(1.94f, 0.044f, 0.28f), carbonDark, ty = 0.18f, tz = 2.16f)
        c.addBody(MeshBuilder.createBox(1.90f, 0.018f, 0.04f), a, ty = 0.20f, tz = 2.29f)
        c.addTrim(MeshBuilder.createTaperedBox(1.48f, 0.18f, 0.10f, 0.90f, 0.92f), grilleDark, ty = 0.29f, tz = 2.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Side front bumper aero canard winglets
            c.addTrim(MeshBuilder.createBox(0.14f, 0.028f, 0.20f), carbonDark, tx = side * 0.96f, ty = 0.28f, tz = 2.04f, ry = side * 0.18f, rz = side * 0.14f)
            // Swept-back Koenigsegg clear-lens projector headlights
            val yaw = side * 0.14f
            c.addTrim(
                MeshBuilder.createTaperedBox(0.32f, 0.086f, 0.40f, 0.84f, 0.90f),
                grilleDark, tx = side * 0.65f, ty = 0.54f, tz = 1.94f, rx = 0.34f, ry = yaw
            )
            c.addHead(
                MeshBuilder.createBox(0.24f, 0.022f, 0.28f),
                ledWhite, tx = side * 0.65f, ty = 0.525f, tz = 1.98f, rx = 0.34f, ry = yaw
            )
            c.addHead(
                MeshBuilder.createBox(0.085f, 0.048f, 0.07f),
                ledWhite, tx = side * 0.61f, ty = 0.555f, tz = 1.99f, rx = 0.34f, ry = yaw
            )
            c.addHead(
                MeshBuilder.createBox(0.085f, 0.044f, 0.07f),
                ledWhite, tx = side * 0.72f, ty = 0.572f, tz = 1.95f, rx = 0.34f, ry = yaw
            )
            c.addClearLens(
                MeshBuilder.createTaperedBox(0.33f, 0.024f, 0.42f, 0.86f, 0.92f),
                0xFFE6F3FF.toInt(), tx = side * 0.65f, ty = 0.578f, tz = 1.975f, rx = 0.34f, ry = yaw
            )
            c.addAmber(MeshBuilder.createBox(0.024f, 0.036f, 0.09f), amber, tx = side * 0.95f, ty = 0.43f, tz = 1.88f, ry = side * 0.08f)
        }

        // 7. Rear Fascia: Full-Width Carbon Grille, Hollow Red-Ring LED Taillights + Silver Dashes & Huge Center Exhaust!
        c.addTrim(MeshBuilder.createBox(1.86f, 0.28f, 0.10f), grilleDark, ty = 0.62f, tz = -2.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Iconic Koenigsegg hollow red LED ring taillight frame
            c.addTail(MeshBuilder.createBox(0.50f, 0.024f, 0.055f), redTail, tx = side * 0.62f, ty = 0.70f, tz = -2.23f, ry = -side * 0.06f)
            c.addTail(MeshBuilder.createBox(0.50f, 0.024f, 0.055f), redTail, tx = side * 0.62f, ty = 0.58f, tz = -2.23f, ry = -side * 0.06f)
            c.addTail(MeshBuilder.createBox(0.028f, 0.14f, 0.055f), redTail, tx = side * 0.86f, ty = 0.64f, tz = -2.215f, ry = -side * 0.06f)
            c.addTail(MeshBuilder.createBox(0.028f, 0.14f, 0.055f), redTail, tx = side * 0.38f, ty = 0.64f, tz = -2.24f, ry = -side * 0.06f)
            // Horizontal silver LED inner dash bars inside hollow red ring
            c.addChrome(MeshBuilder.createBox(0.32f, 0.018f, 0.05f), 0xFFE2E8F0.toInt(), tx = side * 0.62f, ty = 0.64f, tz = -2.232f, ry = -side * 0.06f)
        }
        // Huge iconic central trapezoidal/hexagonal chrome exhaust outlet!
        c.addChrome(
            MeshBuilder.createTaperedBox(0.46f, 0.18f, 0.18f, 0.86f, 1.0f),
            chrome, ty = 0.31f, tz = -2.20f
        )
        c.addTrim(
            MeshBuilder.createTaperedBox(0.38f, 0.12f, 0.195f, 0.86f, 1.0f),
            0xFF06080C.toInt(), ty = 0.31f, tz = -2.21f
        )
        // Twin deep rear Venturi diffuser tunnels flanking the huge central exhaust
        c.addTrim(MeshBuilder.createBox(1.82f, 0.22f, 0.20f), carbonDark, ty = 0.23f, tz = -2.14f)
        for (fx in floatArrayOf(-0.72f, -0.44f, 0.44f, 0.72f)) {
            c.addTrim(MeshBuilder.createBox(0.030f, 0.22f, 0.24f), carbonDark, tx = fx, ty = 0.23f, tz = -2.20f)
        }
        c.addTrim(MeshBuilder.createBox(0.44f, 0.14f, 0.04f), carbonDark, ty = 0.48f, tz = -2.21f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.40f, 0.125f),
                ty = 0.48f, tz = -2.236f, ry = PI.toFloat()
            )
        )

        return CarBlueprint(
            style = CarBodyStyle.AGERAR,
            wheelStyle = WheelStyle.AERO_TURBINE_SPORT,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.70f,
            lengthZ = 4.46f
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.76f) 0.150f * exp(-((z - FRONT_AXLE_Z) / 0.48f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.76f -> (0.75f - 0.28f * ((z - 0.76f) / (2.16f - 0.76f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.75f + 0.08f * ((-z + 0.76f) / 2.94f).coerceIn(0f, 1f)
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
        z >= 1.62f -> 1.00f - 0.082f * ((z - 1.62f) / 0.56f).coerceIn(0f, 1f)
        z <= -1.56f -> 1.01f - 0.056f * ((-1.56f - z) / 0.62f).coerceIn(0f, 1f)
        z < -0.48f -> 1.00f + 0.016f * ((-0.48f - z) / 1.08f).coerceIn(0f, 1f)
        else -> 1.00f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.76f) / (2.16f - 0.76f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.75f - 0.28f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.35f)
        val crown = (1f - xFrac.pow(1.8f)) * 0.024f
        val base = baseBelt + haunch + crown - 0.020f * u * u
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.76f + (2.16f - 0.76f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.6f) * 0.11f)
            })
        }
        val hwNose = halfWidthAtZ(2.18f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.18f, abs(x), hwNose) - 0.055f, 2.21f - abs(xn).pow(1.6f) * 0.11f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.20f, 0.33f, 0.45f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.7f) * 0.13f
                floatArrayOf(xn * 0.92f, y, 2.20f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.045f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.12f to 0.22f)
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
        stations.add(-2.16f to 0.25f)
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
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.25f, -2.16f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.52f, -2.19f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.74f, -2.18f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.82f, -2.10f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.84f, -1.16f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.40f, outZ = -0.92f, creaseRow = 3)
    }
}
