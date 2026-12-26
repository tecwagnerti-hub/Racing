package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.FordGtSkin
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Ford GT (2005 / 2017-2021 Heritage) 3D geometry generator:
 * - Ultra-low sculpted mid-engine Le Mans silhouette with rounded 6-row flanks & circular arches
 * - Sloped twin-projector teardrop headlights under crystal-clear curved glass lenses
 * - Conformal twin Le Mans racing stripes hugging nose, hood, roof & rear deck
 * - Twin deep hood radiator nostrils, wide front intake mouth & splitter
 * - Open-air flying buttresses (modern GT) or classic snorkel intakes (Mk II / 2005)
 * - Iconic large round hollow ring LED taillights, center dual exhausts & multi-fin carbon diffuser
 */
object FordGtGeometry {

    private const val FRONT_AXLE_Z = 1.48f
    private const val REAR_AXLE_Z = -1.44f
    private const val WHEEL_RADIUS = 0.36f
    private const val WHEEL_WIDTH = 0.31f
    private const val WHEEL_TRACK_X = 0.99f
    private const val ROOF_Y = 1.11f

    fun assembleFordGt(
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
        val skin = Catalog.getFordGtSkin(spec)
        val isModern = skin == FordGtSkin.GT21_HERITAGE_98 || skin == FordGtSkin.GT21_MIDNIGHT_21
        val p = spec.primaryHex
        val s = spec.secondaryHex
        val darkTrim = 0xFF10141C.toInt()
        val wheelWellDark = 0xFF070A0F.toInt()
        val grilleDark = 0xFF0A0E14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFF0F9FF.toInt()
        val redTail = 0xFFEF4444.toInt()
        val amber = 0xFFF59E0B.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Underbody Carbon Tub (safely inset inside body shell) + Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.44f, yBottom = 0.21f,
                zRear = -1.94f, yRearTop = 0.64f, zRearTop = -1.58f,
                yBeltMid = 0.65f, zCowl = 0.76f, yCowlTop = 0.64f,
                zFront = 1.98f, yFrontTop = 0.38f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.38f, 0.38f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.68f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Smooth Sculpted Front Hood + Flush Surface-Aligned Radiator Nostrils (no protruding black bricks!)
        c.addBody(buildHoodGrid(), p)
        for (side in floatArrayOf(-1f, 1f)) {
            val nostrilGrid = (0..4).map { zi ->
                val z = 1.24f + 0.48f * (zi / 4f)
                val hw = halfWidthAtZ(z) - 0.004f
                val xc = side * (0.28f + 0.03f * (zi / 4f))
                val halfW = 0.115f * (1f - 0.18f * (zi / 4f))
                val x0 = xc - side * halfW
                val x1 = xc + side * halfW
                val pts = listOf(
                    floatArrayOf(x0, hoodSurfaceY(z, abs(x0), hw) + 0.004f, z),
                    floatArrayOf(x1, hoodSurfaceY(z, abs(x1), hw) + 0.004f, z)
                )
                if (side > 0f) pts else pts.reversed()
            }
            c.addTrim(MeshBuilder.createSmoothGrid(nostrilGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), grilleDark)
        }

        // 3. Smooth Rounded 6-Row Sides, Circular Wheel Arches & Wide Carbon Rocker Skirts
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.068f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.082f), p)

            // Carbon lower aero rocker blades
            c.addTrim(MeshBuilder.createTaperedBox(0.14f, 0.065f, 1.96f, 0.95f, 0.92f), darkTrim, tx = side * 0.985f, ty = 0.195f, tz = 0.02f)

            // Door shut-lines & deep sculpted side air intake scoop feeding rear intercoolers
            c.addTrim(MeshBuilder.createBox(0.015f, 0.42f, 0.012f), darkTrim, tx = side * 0.985f, ty = 0.48f, tz = 0.64f)
            c.addTrim(
                MeshBuilder.createTaperedBox(0.036f, 0.24f, 0.38f, 0.88f, 0.78f),
                grilleDark, tx = side * 0.968f, ty = 0.52f, tz = -0.68f, ry = side * 0.06f
            )
            // White lower rocker heritage accent stripe (2005 GT side decal cue)
            if (!isModern) {
                c.addBody(MeshBuilder.createBox(0.018f, 0.075f, 1.72f), s, tx = side * 1.008f, ty = 0.295f, tz = 0.02f)
            }

            // Sleek aerodynamic wing mirrors mounted on tapered stalks
            c.addTrim(MeshBuilder.createBox(0.08f, 0.036f, 0.048f), darkTrim, tx = side * 0.94f, ty = 0.78f, tz = 0.44f, rz = -side * 0.22f)
            c.addBody(MeshBuilder.createTaperedBox(0.175f, 0.078f, 0.115f, 0.78f, 0.76f), p, tx = side * 1.045f, ty = 0.805f, tz = 0.42f, ry = side * 0.14f)
        }

        // 4. Swept Teardrop Le Mans Cabin (wrapped fighter canopy!)
        val cabinSpec = CabinSpec(
            zFrontBot = 0.86f, yFrontBot = 0.755f, wFrontBot = 0.77f,
            zFrontTop = 0.16f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.56f,
            zRearBot = -1.16f, yRearBot = 0.825f, wRearBot = 0.72f,
            zRearTop = -0.58f, yRearTop = ROOF_Y - 0.015f, wRearTop = 0.54f,
            midRoofZ = -0.22f, midRoofY = ROOF_Y, midRoofW = 0.57f,
            midBeltZ = -0.18f, midBeltY = 0.775f, midBeltW = 0.79f,
            roofCrownY = 0.024f,
            windshieldCrownZ = 0.042f,
            rearGlassCrownZ = 0.026f,
            aPillarWidthZ = 0.048f,
            bPillarZ = -0.32f, bPillarWidthZ = 0.046f,
            cPillarBotWidthZ = 0.145f, cPillarTopWidthZ = 0.105f,
            roofColor = p, pillarColor = darkTrim, bPillarColor = darkTrim, trimColor = darkTrim
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Seal painted shoulder deck seamlessly between outer doors/flanks and recessed side windows!
        CabinBuilder.addShoulderDeckBridge(
            cabinSpec, c, p,
            outerHalfWidthAtZ = ::halfWidthAtZ,
            outerBeltYAtZ = ::beltYAtZ
        )
        // Center wiper blade resting low on windshield
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.022f), darkTrim, tx = -0.06f, ty = 0.77f, tz = 0.84f, rz = 0.06f)

        // 5. Rear Engine Deck + Iconic Open-Air Flying Buttresses (2017-2021) or Classic Snorkels
        c.addBody(buildRearDeckPanel(), p)
        // Sleek flush dark glass engine cover center bay
        c.addTrim(MeshBuilder.createTaperedBox(0.72f, 0.018f, 0.98f, 0.90f, 0.96f), 0xFF141822.toInt(), ty = 0.848f, tz = -1.26f, rx = 0.03f)
        for (side in floatArrayOf(-1f, 1f)) {
            if (isModern) {
                // Signature flying buttresses sweeping from roof sides out to rear fenders
                c.addBody(
                    MeshBuilder.createTaperedBox(0.14f, 0.062f, 1.14f, 0.92f, 0.86f),
                    p, tx = side * 0.58f, ty = 0.955f, tz = -1.18f, rx = -0.18f, ry = -side * 0.18f
                )
                c.addTrim(
                    MeshBuilder.createBox(0.18f, 0.022f, 0.72f),
                    grilleDark, tx = side * 0.62f, ty = 0.835f, tz = -1.26f, rx = -0.03f, ry = -side * 0.12f
                )
            } else {
                // Classic 2005 / 1966 flush cooling vents
                c.addTrim(MeshBuilder.createBox(0.24f, 0.018f, 0.56f), grilleDark, tx = side * 0.50f, ty = 0.848f, tz = -1.28f, rx = 0.02f)
            }
        }
        // Subtle integrated ducktail lip spoiler (or active wing on modern GT)
        c.addBody(MeshBuilder.createTaperedBox(1.68f, 0.048f, 0.24f, 0.96f, 0.82f), if (isModern) darkTrim else p, ty = 0.848f, tz = -2.10f, rx = -0.14f)
        if (isModern) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.055f, 0.14f, 0.16f), darkTrim, tx = side * 0.52f, ty = 0.785f, tz = -2.06f)
            }
        }

        // 6. Conformal Twin Le Mans Racing Stripes (hugging nose, hood, roof & rear deck!)
        if (skin == FordGtSkin.MK2_GULF_1 ||
            skin == FordGtSkin.MK2_WHITE_66 ||
            skin == FordGtSkin.GT06_GULF_01 ||
            skin == FordGtSkin.GT21_HERITAGE_98 ||
            skin == FordGtSkin.GT05_MARK4_RED
        ) {
            val stripeCol = when (skin) {
                FordGtSkin.MK2_WHITE_66 -> 0xFF1D4ED8.toInt()
                FordGtSkin.GT05_MARK4_RED -> 0xFFF8FAFC.toInt()
                else -> s
            }
            for (side in floatArrayOf(-1f, 1f)) {
                val x0 = min(side * 0.055f, side * 0.215f)
                val x1 = max(side * 0.055f, side * 0.215f)
                val hoodStripeGrid = ArrayList<List<FloatArray>>()
                for (zi in 0..8) {
                    val z = 0.80f + (2.16f - 0.80f) * (zi / 8f)
                    val hw = halfWidthAtZ(z) - 0.004f
                    val y0 = hoodSurfaceY(z, abs(x0), hw) + 0.007f
                    val y1 = hoodSurfaceY(z, abs(x1), hw) + 0.007f
                    hoodStripeGrid.add(listOf(floatArrayOf(x0, y0, z), floatArrayOf(x1, y1, z)))
                }
                c.addBody(MeshBuilder.createSmoothGrid(hoodStripeGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), stripeCol)
                val roofStripeGrid = listOf(
                    listOf(floatArrayOf(x0, ROOF_Y + 0.025f, 0.12f), floatArrayOf(x1, ROOF_Y + 0.025f, 0.12f)),
                    listOf(floatArrayOf(x0, ROOF_Y + 0.028f, -0.22f), floatArrayOf(x1, ROOF_Y + 0.028f, -0.22f)),
                    listOf(floatArrayOf(x0, ROOF_Y + 0.015f, -0.56f), floatArrayOf(x1, ROOF_Y + 0.015f, -0.56f))
                )
                c.addBody(MeshBuilder.createSmoothGrid(roofStripeGrid, outX = 0f, outY = 1f, outZ = 0f), stripeCol)
                val deckStripeGrid = listOf(
                    listOf(floatArrayOf(x0, 0.848f, -1.78f), floatArrayOf(x1, 0.848f, -1.78f)),
                    listOf(floatArrayOf(x0, 0.805f, -2.18f), floatArrayOf(x1, 0.805f, -2.18f))
                )
                c.addBody(MeshBuilder.createSmoothGrid(deckStripeGrid, outX = 0f, outY = 0.96f, outZ = -0.25f), stripeCol)
            }
        }

        // 7. Front Fascia: Wide Lower Splitter Mouth + Authentic Teardrop Glass-Covered Headlights!
        c.addBody(buildFrontFasciaPanel(), p)
        // Carbon front chin splitter & central radiator intake mouth (reference images 2, 3, 4)
        c.addTrim(MeshBuilder.createBox(1.88f, 0.044f, 0.28f), darkTrim, ty = 0.185f, tz = 2.16f)
        c.addTrim(MeshBuilder.createTaperedBox(1.12f, 0.21f, 0.10f, 0.88f, 0.94f), grilleDark, ty = 0.30f, tz = 2.19f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Side vertical bumper intake blades & corner intakes / fog lights
            c.addTrim(MeshBuilder.createBox(0.24f, 0.17f, 0.09f), grilleDark, tx = side * 0.72f, ty = 0.295f, tz = 2.14f, ry = side * 0.22f)
            c.addBody(MeshBuilder.createBox(0.085f, 0.22f, 0.10f), p, tx = side * 0.56f, ty = 0.30f, tz = 2.18f, rz = side * 0.20f)
            if (!isModern) {
                // Classic 2005 Ford GT round fog lamps tucked inside corner bumper pockets
                c.addChrome(MeshBuilder.createCylinder(0.056f, 0.056f, 0.05f, 12), chrome, tx = side * 0.72f, ty = 0.295f, tz = 2.18f, rx = PI.toFloat() * 0.5f, ry = side * 0.20f)
                c.addHead(MeshBuilder.createCylinder(0.042f, 0.042f, 0.04f, 12), ledWhite, tx = side * 0.72f, ty = 0.295f, tz = 2.195f, rx = PI.toFloat() * 0.5f, ry = side * 0.20f)
            }

            // Swept-back oval/teardrop Ford GT headlights recessed under curved clear glass lenses!
            val yaw = side * 0.14f
            c.addTrim(MeshBuilder.createTaperedBox(0.32f, 0.092f, 0.40f, 0.86f, 0.90f), grilleDark, tx = side * 0.65f, ty = 0.535f, tz = 1.94f, rx = 0.36f, ry = yaw)
            // Twin inner projector modules + sweeping LED DRL lower border
            c.addHead(MeshBuilder.createBox(0.085f, 0.052f, 0.08f), ledWhite, tx = side * 0.60f, ty = 0.545f, tz = 2.00f, rx = 0.36f, ry = yaw)
            c.addHead(MeshBuilder.createBox(0.085f, 0.046f, 0.08f), ledWhite, tx = side * 0.71f, ty = 0.562f, tz = 1.96f, rx = 0.36f, ry = yaw)
            c.addHead(MeshBuilder.createBox(0.24f, 0.020f, 0.28f), ledWhite, tx = side * 0.65f, ty = 0.518f, tz = 1.98f, rx = 0.36f, ry = yaw)
            // Curved crystal-clear headlight glass cover flush with sloping fender
            c.addClearLens(MeshBuilder.createTaperedBox(0.33f, 0.024f, 0.42f, 0.88f, 0.92f), 0xFFE6F3FF.toInt(), tx = side * 0.65f, ty = 0.574f, tz = 1.975f, rx = 0.36f, ry = yaw)
            // Amber corner side marker
            c.addAmber(MeshBuilder.createBox(0.024f, 0.042f, 0.11f), amber, tx = side * 0.94f, ty = 0.44f, tz = 1.88f, ry = side * 0.08f)
        }

        // 8. Rear Fascia: Iconic Hollow Round LED Ring Taillights + Dual Center Exhausts + Carbon Diffuser!
        c.addTrim(MeshBuilder.createBox(1.76f, 0.26f, 0.10f), grilleDark, ty = 0.61f, tz = -2.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Signature Ford GT circular glowing red LED ring taillights with recessed dark turbine core!
            c.addTrim(MeshBuilder.createCylinder(0.145f, 0.145f, 0.06f, 18), darkTrim, tx = side * 0.68f, ty = 0.61f, tz = -2.21f, rx = PI.toFloat() * 0.5f)
            c.addTail(MeshBuilder.createTorus(0.105f, 0.026f, 8, 18), redTail, tx = side * 0.68f, ty = 0.61f, tz = -2.24f)
            c.addTrim(MeshBuilder.createCylinder(0.072f, 0.072f, 0.065f, 14), 0xFF06080C.toInt(), tx = side * 0.68f, ty = 0.61f, tz = -2.235f, rx = PI.toFloat() * 0.5f)
            // Flanking vertical rear heat extraction vent slits (image 6!)
            c.addTrim(MeshBuilder.createBox(0.052f, 0.22f, 0.09f), 0xFF06080C.toInt(), tx = side * 0.45f, ty = 0.61f, tz = -2.21f)
            // Center twin large round exhaust pipes with dark inner bores
            val exY = if (isModern) 0.56f else 0.34f
            c.addChrome(MeshBuilder.createCylinder(0.068f, 0.068f, 0.24f, 16), chrome, tx = side * 0.125f, ty = exY, tz = -2.22f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.050f, 0.050f, 0.255f, 14), 0xFF07090D.toInt(), tx = side * 0.125f, ty = exY, tz = -2.225f, rx = PI.toFloat() * 0.5f)
        }
        // Massive aggressive carbon multi-fin rear Venturi diffuser + plate housing
        c.addTrim(MeshBuilder.createBox(1.74f, 0.22f, 0.18f), darkTrim, ty = 0.24f, tz = -2.14f)
        for (fx in floatArrayOf(-0.62f, -0.34f, 0f, 0.34f, 0.62f)) {
            c.addTrim(MeshBuilder.createBox(0.028f, 0.22f, 0.22f), darkTrim, tx = fx, ty = 0.24f, tz = -2.20f)
        }
        c.addTrim(MeshBuilder.createBox(0.46f, 0.145f, 0.04f), darkTrim, ty = 0.44f, tz = -2.22f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.42f, 0.13f),
                ty = 0.44f, tz = -2.248f, ry = PI.toFloat()
            )
        )

        val wStyle = when {
            isModern -> WheelStyle.TWIN_5_MACHINED
            skin == FordGtSkin.GT05_MARK4_RED || skin == FordGtSkin.GT06_GULF_01 -> WheelStyle.FORGED_SPOKE
            else -> WheelStyle.BBS_GOLD_MESH
        }
        return CarBlueprint(
            style = CarBodyStyle.FORDGT,
            wheelStyle = wStyle,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.72f,
            lengthZ = 4.46f
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.78f) 0.145f * exp(-((z - FRONT_AXLE_Z) / 0.48f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.78f -> (0.76f - 0.27f * ((z - 0.78f) / (2.16f - 0.78f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.76f + 0.06f * ((-z + 0.78f) / 2.94f).coerceIn(0f, 1f)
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
        z >= 1.62f -> 0.99f - 0.078f * ((z - 1.62f) / 0.56f).coerceIn(0f, 1f)
        z <= -1.58f -> 1.00f - 0.052f * ((-1.58f - z) / 0.62f).coerceIn(0f, 1f)
        z < -0.50f -> 0.99f + 0.015f * ((-0.50f - z) / 1.08f).coerceIn(0f, 1f)
        else -> 0.99f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.78f) / (2.16f - 0.78f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.76f - 0.27f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.35f)
        val crown = (1f - xFrac.pow(1.8f)) * 0.024f
        return baseBelt + haunch + crown - 0.020f * u * u
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.78f + (2.16f - 0.78f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.6f) * 0.095f)
            })
        }
        val hwNose = halfWidthAtZ(2.18f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.18f, abs(x), hwNose) - 0.055f, 2.21f - abs(xn).pow(1.6f) * 0.10f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.20f, 0.34f, 0.47f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.7f) * 0.12f
                floatArrayOf(xn * 0.92f, y, 2.21f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.044f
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
            grid[3].add(floatArrayOf(side * (hw + 0.030f), botY + span * 0.68f, z))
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
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.28f, -2.16f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.52f, -2.19f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.74f, -2.18f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.82f, -2.10f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.84f, -1.16f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.40f, outZ = -0.92f, creaseRow = 3)
    }
}
