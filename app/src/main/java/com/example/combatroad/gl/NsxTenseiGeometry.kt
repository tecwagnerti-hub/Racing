package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Honda NSX Tensei (JAS Motorsport NA1 Heritage Restomod) 3D geometry generator:
 * - Ultra-low wide mid-engine exotic wedge silhouette
 * - Iconic blacked-out F-16 fighter-jet canopy (glossy dark roof & pillars)
 * - Sculpted low hood w/ deep center extraction duct & semi-pop-up dual-LED headlights
 * - Crisp wide front bumper mesh mouth w/ slim horizontal triple-segment LED DRL bars
 * - Deep vertical boomerang side air intakes + front fender aero gill behind front wheels
 * - Signature integrated body-color NA1/Tensei rear arch spoiler
 * - Full-width recessed red LED lightbar w/ stepped horizontal louvered tail fins
 * - Wide sculpted rear diffuser w/ dual corner trapezoidal chrome exhausts & TENSEI plate
 */
object NsxTenseiGeometry {

    private const val FRONT_AXLE_Z = 1.36f
    private const val REAR_AXLE_Z = -1.32f
    private const val WHEEL_RADIUS = 0.335f
    private const val WHEEL_WIDTH = 0.30f
    private const val WHEEL_TRACK_X = 0.96f
    private const val ROOF_Y = 1.17f

    fun assembleNsxTensei(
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
        val darkTrim = 0xFF11151D.toInt()
        val canopyBlack = 0xFF0E1219.toInt()
        val wheelWellDark = 0xFF080B10.toInt()
        val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val redTail = 0xFFEF4444.toInt()
        val drlWhite = 0xFFF0F9FF.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = 0xFFF59E0B.toInt(),
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Low Mid-Engine Underbody Tub + Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.66f, yBottom = 0.21f,
                zRear = -2.06f, yRearTop = 0.78f, zRearTop = -1.62f,
                yBeltMid = 0.72f, zCowl = 0.66f, yCowlTop = 0.68f,
                zFront = 2.02f, yFrontTop = 0.48f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.37f, 0.37f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.66f, ty = WHEEL_RADIUS - 0.01f, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Razor-Low Sculpted Hood w/ Deep Center Aero Vent + Iconic Semi-Pop-Up Headlights
        c.addBody(buildHoodGrid(), p)
        c.addTrim(MeshBuilder.createBox(1.38f, 0.020f, 0.09f), grilleDark, ty = 0.752f, tz = 0.70f)
        // Signature Tensei recessed hood duct opening (image 12)
        c.addTrim(MeshBuilder.createTaperedBox(0.56f, 0.045f, 0.48f, 0.76f, 0.92f), grilleDark, ty = 0.578f, tz = 1.54f, rx = 0.16f)

        // Iconic semi-pop-up rectangular NA1/Tensei headlight pods rising cleanly out of the hood (images 11 & 12)
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.08f
            c.addBody(MeshBuilder.createTaperedBox(0.34f, 0.095f, 0.36f, 0.94f, 0.88f), p, tx = side * 0.64f, ty = 0.652f, tz = 1.66f, rx = 0.12f, ry = yaw)
            c.addTrim(MeshBuilder.createBox(0.30f, 0.072f, 0.06f), grilleDark, tx = side * 0.64f, ty = 0.640f, tz = 1.835f, ry = yaw)
            // Crisp triple micro-LED projector dots inside each pop-up pod + clear glossy glass lens cover
            for (ox in floatArrayOf(-0.085f, 0f, 0.085f)) {
                c.addHead(MeshBuilder.createBox(0.068f, 0.036f, 0.04f), drlWhite, tx = side * 0.64f + ox, ty = 0.642f, tz = 1.862f, ry = yaw)
            }
            c.addClearLens(MeshBuilder.createBox(0.305f, 0.072f, 0.042f), 0xFFE6F3FF.toInt(), tx = side * 0.64f, ty = 0.642f, tz = 1.882f, ry = yaw)
        }

        // 3. Muscular Wide Haunches, Front Fender Vertical Vent Slash & Deep Side Air Intakes
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.068f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.082f), p)

            // Crisp dark carbon lower side skirts
            c.addTrim(MeshBuilder.createTaperedBox(0.125f, 0.068f, 1.84f, 0.95f, 0.95f), darkTrim, tx = side * 0.96f, ty = 0.195f, tz = 0.02f)

            // Front fender vertical black aero extraction louver behind front wheel (images 12 & 13)
            c.addTrim(MeshBuilder.createBox(0.062f, 0.44f, 0.085f), grilleDark, tx = side * 0.945f, ty = 0.48f, tz = 0.88f, rx = -0.06f)

            // Signature deep vertical side mid-engine intake behind door (images 11, 12, 13)
            c.addTrim(MeshBuilder.createTaperedBox(0.105f, 0.36f, 0.34f, 0.86f, 0.78f), grilleDark, tx = side * 0.955f, ty = 0.50f, tz = -0.60f, ry = side * 0.08f)
            // Body-color leading blade framing the side intake
            c.addBody(MeshBuilder.createBox(0.065f, 0.38f, 0.07f), p, tx = side * 0.985f, ty = 0.50f, tz = -0.78f, rx = 0.08f)

            // Door shut-lines & sleek aerodynamic mirrors mounted on doors
            c.addTrim(MeshBuilder.createBox(0.016f, 0.42f, 0.012f), darkTrim, tx = side * 0.96f, ty = 0.48f, tz = 0.62f)
            c.addTrim(MeshBuilder.createBox(0.055f, 0.052f, 0.06f), canopyBlack, tx = side * 0.91f, ty = 0.725f, tz = 0.48f)
            c.addBody(MeshBuilder.createTaperedBox(0.18f, 0.082f, 0.125f, 0.82f, 0.80f), canopyBlack, tx = side * 1.00f, ty = 0.748f, tz = 0.47f)
        }

        // 4. ICONIC BLACKED-OUT F-16 FIGHTER-JET CANOPY (full dark pillars & roof — images 11, 12, 13!)
        val cabinSpec = CabinSpec(
            zFrontBot = 0.74f, yFrontBot = 0.705f, wFrontBot = 0.80f,
            zFrontTop = 0.02f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.62f,
            zRearBot = -1.26f, yRearBot = 0.81f, wRearBot = 0.76f,
            zRearTop = -0.62f, yRearTop = ROOF_Y - 0.015f, wRearTop = 0.60f,
            midRoofZ = -0.28f, midRoofY = ROOF_Y, midRoofW = 0.62f,
            midBeltZ = -0.22f, midBeltY = 0.755f, midBeltW = 0.82f,
            roofCrownY = 0.022f,
            windshieldCrownZ = 0.032f,
            rearGlassCrownZ = 0.022f,
            aPillarWidthZ = 0.048f,
            bPillarZ = -0.26f, bPillarWidthZ = 0.044f,
            cPillarBotWidthZ = 0.165f, cPillarTopWidthZ = 0.115f,
            roofColor = canopyBlack, pillarColor = canopyBlack, bPillarColor = canopyBlack, trimColor = canopyBlack
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Rear mid-engine dark louver glass deck between canopy and arch spoiler
        c.addTrim(MeshBuilder.createTaperedBox(1.22f, 0.04f, 0.68f, 0.92f, 0.96f), canopyBlack, ty = 0.835f, tz = -1.38f, rx = 0.08f)

        // 5. Sharp Wide Front Fascia + Carbon Chin Splitter + Slim Horizontal Triple-LED Bumper DRLs
        c.addBody(buildFrontFasciaPanel(), p)
        // Aggressive carbon lower front splitter lip
        c.addTrim(MeshBuilder.createBox(1.96f, 0.046f, 0.28f), darkTrim, ty = 0.185f, tz = 2.08f)
        // Center wide black trapezoidal radiator intake
        c.addTrim(MeshBuilder.createTaperedBox(1.06f, 0.24f, 0.10f, 1.06f, 0.94f), grilleDark, ty = 0.31f, tz = 2.13f)
        // Side corner intake vents & slim horizontal triple-segment LED DRL bars (image 11!)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.32f, 0.19f, 0.10f), grilleDark, tx = side * 0.72f, ty = 0.305f, tz = 2.08f, ry = side * 0.18f)
            // Body-color vertical blade dividing main grille from corner intake
            c.addBody(MeshBuilder.createBox(0.11f, 0.25f, 0.11f), p, tx = side * 0.56f, ty = 0.32f, tz = 2.115f, rz = -side * 0.18f)
            // Slim crisp horizontal bumper DRL bar (3 luminous segments) + clear glass lens cover
            for (ox in floatArrayOf(-0.085f, 0f, 0.085f)) {
                c.addHead(MeshBuilder.createBox(0.068f, 0.028f, 0.06f), drlWhite, tx = side * 0.72f + ox, ty = 0.435f, tz = 2.105f, ry = side * 0.14f)
            }
            c.addClearLens(MeshBuilder.createBox(0.25f, 0.040f, 0.045f), 0xFFE6F3FF.toInt(), tx = side * 0.72f, ty = 0.435f, tz = 2.138f, ry = side * 0.14f)
        }

        // 6. Rear Fascia: Integrated NSX Arch Spoiler, Full-Width Stepped LED Lightbar & Trapezoid Exhausts
        c.addBody(buildRearDeckPanel(), p)

        // Signature integrated body-color NA1/Tensei arch wing flowing seamlessly off rear quarters (images 11, 12, 13)
        c.addBody(MeshBuilder.createTaperedBox(1.74f, 0.056f, 0.26f, 0.96f, 0.90f), p, ty = 0.965f, tz = -1.96f, rx = -0.05f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createTaperedBox(0.11f, 0.19f, 0.38f, 0.92f, 0.84f), p, tx = side * 0.84f, ty = 0.885f, tz = -1.92f, rx = -0.14f)
        }

        // Stunning Tensei full-width recessed red LED taillight bar + stepped horizontal louvered side fins (images 12 & 13!)
        c.addTrim(MeshBuilder.createBox(1.74f, 0.18f, 0.08f), grilleDark, ty = 0.755f, tz = -2.115f)
        // Continuous horizontal core lightbar
        c.addTail(MeshBuilder.createBox(1.66f, 0.028f, 0.065f), redTail, ty = 0.715f, tz = -2.135f)
        // Stepped horizontal louver bars on outer left & right ends
        for (side in floatArrayOf(-1f, 1f)) {
            for (step in 0..3) {
                val fy = 0.742f + step * 0.032f
                val fw = 0.42f - step * 0.065f
                val fx = side * (0.64f + step * 0.025f)
                c.addTail(MeshBuilder.createBox(fw, 0.018f, 0.065f), redTail, tx = fx, ty = fy, tz = -2.135f)
            }
        }

        // Dark rear "TENSEI" showplate (images 12 & 13)
        c.addTrim(MeshBuilder.createBox(0.46f, 0.145f, 0.04f), darkTrim, ty = 0.465f, tz = -2.14f)
        extraDecals.add(
            24 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.43f, 0.135f),
                ty = 0.465f, tz = -2.165f, ry = PI.toFloat()
            )
        )

        // Wide aggressive carbon rear diffuser + outer corner vertical brake vents + dual trapezoidal exhausts (image 12!)
        c.addTrim(MeshBuilder.createBox(1.56f, 0.18f, 0.18f), darkTrim, ty = 0.25f, tz = -2.10f)
        for (fx in floatArrayOf(-0.34f, 0f, 0.34f)) {
            c.addTrim(MeshBuilder.createBox(0.032f, 0.18f, 0.20f), darkTrim, tx = fx, ty = 0.24f, tz = -2.14f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            // Vertical corner rear bumper vent slats
            c.addTrim(MeshBuilder.createBox(0.055f, 0.22f, 0.08f), grilleDark, tx = side * 0.86f, ty = 0.39f, tz = -2.09f)
            // Sculpted trapezoidal chrome exhaust surround & dark hollow bore
            c.addChrome(MeshBuilder.createTaperedBox(0.18f, 0.11f, 0.14f, 0.84f, 0.90f), chrome, tx = side * 0.62f, ty = 0.275f, tz = -2.15f)
            c.addTrim(MeshBuilder.createTaperedBox(0.135f, 0.075f, 0.155f, 0.84f, 0.90f), 0xFF07090D.toInt(), tx = side * 0.62f, ty = 0.275f, tz = -2.155f)
        }

        return CarBlueprint(
            style = CarBodyStyle.NSX,
            wheelStyle = WheelStyle.TWIN_5_MACHINED,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.68f,
            lengthZ = 4.38f
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.70f) 0.092f * exp(-((z - FRONT_AXLE_Z) / 0.44f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float = when {
        z >= 0.70f -> (0.760f - 0.220f * ((z - 0.70f) / (2.06f - 0.70f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
        else -> 0.760f + 0.075f * ((-z + 0.70f) / 2.82f).coerceIn(0f, 1f)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.62f -> 0.96f - 0.068f * ((z - 1.62f) / 0.48f).coerceIn(0f, 1f)
        z <= -1.62f -> 0.97f - 0.048f * ((-1.62f - z) / 0.52f).coerceIn(0f, 1f)
        z < -0.50f -> 0.96f + 0.015f * ((-0.50f - z) / 1.12f).coerceIn(0f, 1f)
        else -> 0.96f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.70f) / (2.06f - 0.70f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.760f - 0.220f * ((z - 0.70f) / (2.06f - 0.70f)).coerceIn(0f, 1f)
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.45f)
        val centerDip = if (z in 1.24f..1.84f && xAbs < 0.30f) -0.022f else 0f
        val fenderCrown = xFrac.pow(2.0f) * 0.036f
        return baseBelt + haunch - 0.020f * u.pow(2.0f) + fenderCrown + centerDip
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val u = zi.toFloat() / zSteps
            val z = 0.70f + (2.08f - 0.70f) * u
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.6f) * 0.068f)
            })
        }
        val hwNose = halfWidthAtZ(2.08f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.08f, abs(x), hwNose) - 0.055f, 2.12f - abs(xn).pow(1.6f) * 0.078f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.45f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.195f, 0.36f, 0.50f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.8f) * 0.095f
                floatArrayOf(xn * 0.89f, y, 2.13f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.045f // 0.380f -> peak y = 0.715f (4.5cm above tire!)
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.06f to 0.22f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = FRONT_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.21f)
            stations.add(z to y)
        }
        stations.add(0.26f to 0.20f)
        stations.add(-0.26f to 0.20f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = REAR_AXLE_Z + cos(ang) * (archR + 0.015f)
            val y = (WHEEL_RADIUS + sin(ang) * (archR + 0.015f)).coerceAtLeast(0.21f)
            stations.add(z to y)
        }
        stations.add(-2.08f to 0.26f)
        val ordered = stations.sortedByDescending { it.first }
        // 6 super-smooth exotic curved rows (zero sharp boxy corners!)
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.020f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.020f)
            grid[0].add(floatArrayOf(side * (hw - 0.052f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.008f), botY + span * 0.20f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.024f), botY + span * 0.44f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.68f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.022f), beltY, z))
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
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.22f)
            val oz = cz + cos(ang) * (archR + 0.055f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.055f)).coerceAtLeast(0.22f)
            val hw = halfWidthAtZ(z) + 0.016f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.010f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearDeckPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.91f, 0.28f, -2.09f + abs(xn).pow(1.8f) * 0.06f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.56f, -2.115f + abs(xn).pow(1.8f) * 0.06f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.78f, -2.12f + abs(xn).pow(1.8f) * 0.06f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.91f, 0.855f, -2.06f + abs(xn).pow(1.8f) * 0.06f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.84f, -1.62f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.42f, outZ = -0.90f, creaseRow = 3)
    }
}
