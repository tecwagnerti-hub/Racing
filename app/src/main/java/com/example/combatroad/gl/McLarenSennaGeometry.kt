package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity McLaren Senna 3D geometry generator matching user reference photos:
 * - Sculpted low-drag aero coupe with deep curved hood extraction nostrils & carbon spine
 * - Signature recessed "eye-socket" horizontal blade LED headlights under clear glass covers
 * - Iconic translucent lower door glass panels feeding into colossal side radiator intakes
 * - Carbon roof snorkel airbox & towering swan-neck active rear wing with wide curved endplates
 * - High-mounted center triple-outlet exhaust cluster & razor-thin horizontal LED tailblades
 * - Wide honeycomb rear bumper mesh grille & multi-fin carbon Venturi diffuser
 */
object McLarenSennaGeometry {

    private const val FRONT_AXLE_Z = 1.44f
    private const val REAR_AXLE_Z = -1.40f
    private const val WHEEL_RADIUS = 0.365f
    private const val WHEEL_WIDTH = 0.31f
    private const val WHEEL_TRACK_X = 1.00f
    private const val ROOF_Y = 1.18f

    fun assembleMcLarenSenna(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        glassParts: MutableList<MeshData> = trimParts,
        clearLensParts: MutableList<MeshData> = mutableListOf(),
        tintedGlassParts: MutableList<MeshData> = mutableListOf()
    ): CarBlueprint {
        val p = spec.primaryHex
        val s = spec.secondaryHex
        val a = spec.accentHex
        val darkCarbon = 0xFF12161E.toInt()
        val wheelWellDark = 0xFF070A0F.toInt()
        val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFF0F9FF.toInt()
        val redTail = 0xFFEF4444.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkCarbon, chrome, defaultTail = redTail,
            glassParts = glassParts, tintedGlassParts = tintedGlassParts, clearLensParts = clearLensParts
        )

        // 1. Low Carbon MonoCage II Underbody Tub (safely inset) + Wheelhouse Arch Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.44f, yBottom = 0.20f,
                zRear = -1.96f, yRearTop = 0.68f, zRearTop = -1.58f,
                yBeltMid = 0.68f, zCowl = 0.76f, yCowlTop = 0.66f,
                zFront = 1.98f, yFrontTop = 0.36f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.385f, 0.385f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.69f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Deeply-Vented Front Hood w/ Flush Surface-Aligned Twin Aero Nostrils
        c.addBody(buildHoodGrid(), p)
        for (side in floatArrayOf(-1f, 1f)) {
            val sennaDuctGrid = (0..5).map { zi ->
                val z = 1.00f + 0.76f * (zi / 5f)
                val hw = halfWidthAtZ(z) - 0.004f
                val xIn = side * 0.08f
                val xOut = side * (0.36f - 0.08f * (zi / 5f))
                val pts = listOf(
                    floatArrayOf(xIn, hoodSurfaceY(z, abs(xIn), hw) + 0.004f, z),
                    floatArrayOf(xOut, hoodSurfaceY(z, abs(xOut), hw) + 0.004f, z)
                )
                if (side > 0f) pts else pts.reversed()
            }
            c.addTrim(MeshBuilder.createSmoothGrid(sennaDuctGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), darkCarbon)
        }

        // 3. Sculpted Muscular 6-Row Sides, Deep Side Intakes & Iconic Glass Lower Door Panels!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.070f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.084f), p)

            // Aggressive extended carbon aero side skirt blade with vertical bargeboard fin
            c.addTrim(MeshBuilder.createTaperedBox(0.16f, 0.062f, 1.98f, 0.94f, 0.90f), darkCarbon, tx = side * 1.00f, ty = 0.195f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.035f, 0.24f, 0.24f), darkCarbon, tx = side * 1.03f, ty = 0.30f, tz = 0.88f)

            // Iconic translucent tinted lower door window panel
            c.addGlass(
                MeshBuilder.createTaperedBox(0.024f, 0.24f, 0.86f, 0.90f, 0.82f),
                0xFF1F2937.toInt(), tx = side * 0.985f, ty = 0.485f, tz = 0.16f, ry = -side * 0.03f
            )
            // Flush boomerang side radiator intake feeding rear engine bay
            c.addTrim(
                MeshBuilder.createTaperedBox(0.036f, 0.34f, 0.40f, 0.88f, 0.78f),
                grilleDark, tx = side * 0.985f, ty = 0.56f, tz = -0.58f, ry = side * 0.07f
            )
            // Rear wheel carbon aero arch trim blade
            c.addTrim(
                MeshBuilder.createBox(0.028f, 0.32f, 0.14f),
                darkCarbon, tx = side * 1.005f, ty = 0.54f, tz = -1.94f, rx = 0.14f
            )

            // Curved aerodynamic carbon wing mirrors on floating door stalks + reflective mirror glass
            c.addTrim(MeshBuilder.createTaperedBox(0.095f, 0.032f, 0.048f, 0.78f, 0.85f), darkCarbon, tx = side * 0.95f, ty = 0.80f, tz = 0.48f, rz = -side * 0.24f)
            c.addBody(MeshBuilder.createTaperedBox(0.18f, 0.082f, 0.12f, 0.78f, 0.76f), darkCarbon, tx = side * 1.06f, ty = 0.825f, tz = 0.46f, ry = side * 0.14f)
            c.addChrome(MeshBuilder.createBox(0.135f, 0.056f, 0.010f), 0xFF9FB4CC.toInt(), tx = side * 1.06f, ty = 0.827f, tz = 0.402f, ry = side * 0.14f)
        }

        // 4. Carbon Teardrop Canopy + Roof-Mounted Intake Snorkel (images 7, 8, 9!)
        val cabinSpec = CabinSpec(
            zFrontBot = 0.88f, yFrontBot = 0.765f, wFrontBot = 0.78f,
            zFrontTop = 0.18f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.56f,
            zRearBot = -1.10f, yRearBot = 0.86f, wRearBot = 0.72f,
            zRearTop = -0.48f, yRearTop = ROOF_Y - 0.01f, wRearTop = 0.54f,
            midRoofZ = -0.18f, midRoofY = ROOF_Y, midRoofW = 0.57f,
            midBeltZ = -0.14f, midBeltY = 0.795f, midBeltW = 0.80f,
            roofCrownY = 0.025f,
            windshieldCrownZ = 0.045f,
            rearGlassCrownZ = 0.028f,
            aPillarWidthZ = 0.046f,
            bPillarZ = -0.34f, bPillarWidthZ = 0.044f,
            cPillarBotWidthZ = 0.15f, cPillarTopWidthZ = 0.11f,
            roofColor = darkCarbon, pillarColor = darkCarbon, bPillarColor = darkCarbon, trimColor = darkCarbon
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        CabinBuilder.addShoulderDeckBridge(
            cabinSpec, c, p,
            outerHalfWidthAtZ = ::halfWidthAtZ,
            outerBeltYAtZ = ::beltYAtZ
        )
        // Prominent roof snorkel airbox (images 8 & 9!)
        c.addBody(MeshBuilder.createTaperedBox(0.24f, 0.11f, 0.48f, 0.76f, 0.78f), darkCarbon, ty = ROOF_Y + 0.048f, tz = -0.48f, rx = -0.06f)
        c.addTrim(MeshBuilder.createBox(0.18f, 0.072f, 0.06f), 0xFF06080C.toInt(), ty = ROOF_Y + 0.052f, tz = -0.24f)
        // Single central racing wiper blade
        c.addTrim(MeshBuilder.createBox(0.36f, 0.016f, 0.022f), darkCarbon, tx = -0.04f, ty = 0.785f, tz = 0.85f, rz = 0.08f)

        // 5. Front Fascia: Deep Eye-Socket Horizontal LED Blade Headlights + Massive Front Carbon Splitter!
        c.addBody(buildFrontFasciaPanel(), p)
        // Wide race-spec protruding carbon front splitter + side vertical dive-plane flicks
        c.addTrim(MeshBuilder.createBox(2.06f, 0.048f, 0.36f), darkCarbon, ty = 0.18f, tz = 2.18f)
        c.addTrim(MeshBuilder.createTaperedBox(1.24f, 0.22f, 0.12f, 0.90f, 0.92f), grilleDark, ty = 0.31f, tz = 2.16f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Swept-back carbon front fender end-flicks
            c.addTrim(MeshBuilder.createBox(0.042f, 0.22f, 0.34f), darkCarbon, tx = side * 1.015f, ty = 0.30f, tz = 2.04f, ry = side * 0.12f)
            // Deep recessed triangular McLaren "eye-socket" housing with razor-slim horizontal LED blade (image 7!)
            val yaw = side * 0.20f
            c.addTrim(MeshBuilder.createTaperedBox(0.46f, 0.155f, 0.26f, 0.82f, 0.88f), grilleDark, tx = side * 0.66f, ty = 0.505f, tz = 1.98f, rx = 0.22f, ry = yaw, rz = -side * 0.10f)
            c.addHead(MeshBuilder.createBox(0.40f, 0.028f, 0.14f), ledWhite, tx = side * 0.66f, ty = 0.495f, tz = 2.055f, rx = 0.22f, ry = yaw, rz = -side * 0.10f)
            c.addHead(MeshBuilder.createBox(0.18f, 0.024f, 0.10f), ledWhite, tx = side * 0.72f, ty = 0.525f, tz = 2.02f, rx = 0.22f, ry = yaw, rz = -side * 0.10f)
            c.addClearLens(MeshBuilder.createTaperedBox(0.44f, 0.145f, 0.026f, 0.84f, 0.90f), 0xFFE6F3FF.toInt(), tx = side * 0.66f, ty = 0.508f, tz = 2.11f, rx = 0.22f, ry = yaw, rz = -side * 0.10f)
        }

        // 6. Rear Fascia: Colossal Swan-Neck Rear Wing + High Center Triple Exhaust + Slim LED Tailblades!
        c.addBody(buildRearDeckPanel(), p)
        // Flush exposed dark carbon louvered rear deck heat extractor bay
        c.addTrim(MeshBuilder.createTaperedBox(1.42f, 0.020f, 0.78f, 0.92f, 0.94f), darkCarbon, ty = 0.850f, tz = -1.48f, rx = 0.03f)

        // Massive high-mounted dual-plane carbon swan-neck rear wing with huge body-color curved endplates (image 9!)
        c.addBody(MeshBuilder.createTaperedBox(1.96f, 0.068f, 0.44f, 0.98f, 0.88f), darkCarbon, ty = 1.24f, tz = -1.98f, rx = -0.10f)
        c.addBody(MeshBuilder.createTaperedBox(1.90f, 0.045f, 0.24f, 0.98f, 0.84f), darkCarbon, ty = 1.32f, tz = -2.14f, rx = -0.22f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Sweeping swan-neck vertical carbon pylons dropping down onto rear deck
            c.addTrim(MeshBuilder.createBox(0.058f, 0.44f, 0.24f), darkCarbon, tx = side * 0.48f, ty = 1.05f, tz = -1.86f, rx = -0.20f)
            // Huge signature sculpted McLaren Senna outer wing endplates
            c.addBody(MeshBuilder.createTaperedBox(0.052f, 0.38f, 0.56f, 0.96f, 0.82f), p, tx = side * 0.98f, ty = 1.19f, tz = -2.02f, rx = -0.12f)
        }

        // High center-mounted carbon exhaust surround with iconic triple exhaust outlets (image 9!)
        c.addTrim(MeshBuilder.createTaperedBox(0.42f, 0.16f, 0.18f, 0.80f, 0.86f), darkCarbon, ty = 0.88f, tz = -1.84f, rx = 0.28f)
        for (ex in floatArrayOf(-0.088f, 0.088f)) {
            c.addChrome(MeshBuilder.createCylinder(0.046f, 0.046f, 0.14f, 14), chrome, tx = ex, ty = 0.91f, tz = -1.85f, rx = 1.15f)
            c.addChrome(MeshBuilder.createTorus(0.040f, 0.007f, 6, 14), chrome, tx = ex, ty = 0.938f, tz = -1.914f, rx = -0.42f)
            c.addTrim(MeshBuilder.createCylinder(0.033f, 0.033f, 0.15f, 12), 0xFF06080C.toInt(), tx = ex, ty = 0.915f, tz = -1.855f, rx = 1.15f)
        }
        c.addChrome(MeshBuilder.createCylinder(0.046f, 0.046f, 0.14f, 14), chrome, tx = 0f, ty = 0.865f, tz = -1.89f, rx = 1.15f)
        c.addChrome(MeshBuilder.createTorus(0.040f, 0.007f, 6, 14), chrome, tx = 0f, ty = 0.893f, tz = -1.954f, rx = -0.42f)
        c.addTrim(MeshBuilder.createCylinder(0.033f, 0.033f, 0.15f, 12), 0xFF06080C.toInt(), tx = 0f, ty = 0.870f, tz = -1.895f, rx = 1.15f)

        // Wide honeycomb rear mesh bumper fascia + razor-thin horizontal LED taillight blades!
        c.addTrim(MeshBuilder.createBox(1.88f, 0.30f, 0.12f), grilleDark, ty = 0.56f, tz = -2.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTail(MeshBuilder.createBox(0.56f, 0.030f, 0.075f), redTail, tx = side * 0.66f, ty = 0.72f, tz = -2.21f, ry = -side * 0.10f)
            c.addTrim(MeshBuilder.createBox(0.028f, 0.16f, 0.06f), darkCarbon, tx = side * 0.88f, ty = 0.56f, tz = -2.21f)
        }
        // Subtle lower diffuser blades & center plate
        c.addTrim(MeshBuilder.createBox(1.86f, 0.22f, 0.20f), darkCarbon, ty = 0.24f, tz = -2.15f)
        for (fx in floatArrayOf(-0.68f, -0.38f, 0f, 0.38f, 0.68f)) {
            c.addTrim(MeshBuilder.createBox(0.032f, 0.24f, 0.24f), darkCarbon, tx = fx, ty = 0.24f, tz = -2.22f)
        }
        c.addTrim(MeshBuilder.createBox(0.46f, 0.145f, 0.04f), darkCarbon, ty = 0.44f, tz = -2.22f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.42f, 0.13f),
                ty = 0.44f, tz = -2.248f, ry = PI.toFloat()
            )
        )
        // Optional subtle accent pin-line on front splitter edge
        c.addBody(MeshBuilder.createBox(1.82f, 0.018f, 0.04f), a, ty = 0.195f, tz = 2.345f)

        return CarBlueprint(
            style = CarBodyStyle.OPENWHEEL,
            wheelStyle = WheelStyle.FORGED_SPOKE,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.72f,
            lengthZ = 4.50f
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.78f) 0.155f * exp(-((z - FRONT_AXLE_Z) / 0.48f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.78f -> (0.76f - 0.30f * ((z - 0.78f) / (2.18f - 0.78f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.76f + 0.08f * ((-z + 0.78f) / 2.94f).coerceIn(0f, 1f)
        }
        val frontArchR = WHEEL_RADIUS + 0.044f
        val dzF = abs(z - FRONT_AXLE_Z)
        val frontClear = if (dzF < frontArchR) WHEEL_RADIUS + sqrt((frontArchR * frontArchR - dzF * dzF).coerceAtLeast(0f)) + 0.026f else 0f
        val rearArchR = WHEEL_RADIUS + 0.059f
        val dzR = abs(z - REAR_AXLE_Z)
        val rearClear = if (dzR < rearArchR) WHEEL_RADIUS + sqrt((rearArchR * rearArchR - dzR * dzR).coerceAtLeast(0f)) + 0.026f else 0f
        return max(base, max(frontClear, rearClear))
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.62f -> 1.00f - 0.070f * ((z - 1.62f) / 0.58f).coerceIn(0f, 1f)
        z <= -1.58f -> 1.01f - 0.045f * ((-1.58f - z) / 0.62f).coerceIn(0f, 1f)
        z < -0.46f -> 1.00f + 0.018f * ((-0.46f - z) / 1.12f).coerceIn(0f, 1f)
        else -> 1.00f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.78f) / (2.18f - 0.78f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.76f - 0.30f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.30f)
        val noseDip = if (xAbs < 0.34f && z in 1.10f..1.86f) -0.025f else 0f
        return baseBelt + haunch + (1f - xFrac.pow(1.8f)) * 0.018f + noseDip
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
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.6f) * 0.088f)
            })
        }
        val hwNose = halfWidthAtZ(2.20f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.20f, abs(x), hwNose) - 0.055f, 2.23f - abs(xn).pow(1.6f) * 0.095f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.20f, 0.33f, 0.44f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.7f) * 0.115f
                floatArrayOf(xn * 0.94f, y, 2.22f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.044f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.14f to 0.22f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.22f))
        }
        stations.add(0.30f to 0.20f)
        stations.add(-0.30f to 0.20f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.015f)) to (WHEEL_RADIUS + sin(ang) * (archR + 0.015f)).coerceAtLeast(0.22f))
        }
        stations.add(-2.16f to 0.26f)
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
            grid[3].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.68f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.024f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + if (isFront) 0.044f else 0.059f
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
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.28f, -2.16f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.97f, 0.52f, -2.19f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.72f, -2.18f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.85f, -2.08f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.86f, -1.10f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.40f, outZ = -0.92f, creaseRow = 3)
    }
}
