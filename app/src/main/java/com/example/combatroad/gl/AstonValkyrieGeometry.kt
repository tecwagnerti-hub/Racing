package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Aston Martin Valkyrie AMR 3D geometry generator matching user reference photos:
 * - Sculpted F1-inspired Venturi hypercar with floating sculpted front fenders & deep waist undercut
 * - Signature lime-yellow pinstripe accents tracing nose stripe, canopy arch, front wing & diffuser
 * - Recessed oval projector headlights tucked smoothly into rounded front fender noses
 * - Ultra-low black teardrop fighter canopy with dorsal roof air snorkel & center wiper
 * - Exposed twin colossal Venturi rear diffuser tunnels, central F1 rain light & dual high exhausts
 * - Stacked horizontal red LED bar taillights inside sculpted wing cutouts + arched rear wing
 */
object AstonValkyrieGeometry {

    private const val FRONT_AXLE_Z = 1.48f
    private const val REAR_AXLE_Z = -1.42f
    private const val WHEEL_RADIUS = 0.36f
    private const val WHEEL_WIDTH = 0.31f
    private const val WHEEL_TRACK_X = 1.01f
    private const val ROOF_Y = 1.12f

    fun assembleAstonValkyrie(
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
        val lime = spec.accentHex
        val darkCarbon = 0xFF0E1219.toInt()
        val wheelWellDark = 0xFF07090E.toInt()
        val grilleDark = 0xFF090C11.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFF0F9FF.toInt()
        val redTail = 0xFFEF4444.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkCarbon, chrome, defaultTail = redTail,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Ultra-Narrow F1 Carbon Monocoque Underbody (safely inset) + Wheelhouse Arch Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.32f, yBottom = 0.21f,
                zRear = -1.92f, yRearTop = 0.64f, zRearTop = -1.56f,
                yBeltMid = 0.64f, zCowl = 0.72f, yCowlTop = 0.62f,
                zFront = 2.00f, yFrontTop = 0.36f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.375f, 0.375f, 0.17f, 14),
                    wheelWellDark,
                    tx = side * 0.69f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted F1 Center Nose Cone + Lime-Yellow Center Stripe + Front Splitter Tunnels (image 10)
        c.addBody(buildHoodGrid(), p)
        // Iconic lime-yellow nose pinstripe running cleanly along center spine!
        val noseStripeGrid = ArrayList<List<FloatArray>>()
        for (zi in 0..8) {
            val z = 0.76f + (2.16f - 0.76f) * (zi / 8f)
            val hw = halfWidthAtZ(z) - 0.004f
            val y = hoodSurfaceY(z, 0f, hw) + 0.008f
            noseStripeGrid.add(listOf(floatArrayOf(-0.036f, y, z), floatArrayOf(0.036f, y, z)))
        }
        c.addBody(MeshBuilder.createSmoothGrid(noseStripeGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), lime)

        // Wide open-channel carbon F1 front wing splitter + lime-yellow upturned endplates (image 10!)
        c.addTrim(MeshBuilder.createBox(2.08f, 0.044f, 0.38f), darkCarbon, ty = 0.175f, tz = 2.16f)
        c.addBody(MeshBuilder.createBox(2.08f, 0.020f, 0.045f), lime, ty = 0.195f, tz = 2.345f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createBox(0.036f, 0.14f, 0.32f), lime, tx = side * 1.035f, ty = 0.24f, tz = 2.14f)
            // Flush front fender extraction vent over each wheel
            c.addTrim(MeshBuilder.createBox(0.20f, 0.012f, 0.22f), grilleDark, tx = side * 0.62f, ty = 0.735f, tz = 1.48f, rx = 0.08f)
        }

        // 3. Sculpted Floating Rounded Side Haunches + Deep Carbon Bargeboard Undercut + Lime Skirts!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.068f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.082f), p)

            // Flush carbon side waist panel & yellow-edged bargeboard skirts
            c.addTrim(MeshBuilder.createTaperedBox(0.06f, 0.32f, 1.32f, 0.90f, 0.88f), darkCarbon, tx = side * 0.94f, ty = 0.39f, tz = 0.02f)
            c.addBody(MeshBuilder.createBox(0.12f, 0.024f, 1.56f), lime, tx = side * 0.995f, ty = 0.195f, tz = 0.02f)
            c.addBody(MeshBuilder.createBox(0.026f, 0.16f, 0.24f), lime, tx = side * 1.03f, ty = 0.28f, tz = 0.74f)
            // Ultra-slim F1 carbon wing camera/mirror stalks
            c.addTrim(MeshBuilder.createBox(0.12f, 0.024f, 0.042f), darkCarbon, tx = side * 0.96f, ty = 0.72f, tz = 0.46f, rz = -side * 0.16f)
            c.addBody(MeshBuilder.createTaperedBox(0.14f, 0.052f, 0.095f, 0.80f, 0.78f), darkCarbon, tx = side * 1.055f, ty = 0.735f, tz = 0.44f)
        }

        // 4. Ultra-Low Black Fighter-Jet Canopy + Dorsal Roof Snorkel + Lime Canopy Arch Accents!
        val cabinSpec = CabinSpec(
            zFrontBot = 0.88f, yFrontBot = 0.72f, wFrontBot = 0.68f,
            zFrontTop = 0.16f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.50f,
            zRearBot = -1.16f, yRearBot = 0.80f, wRearBot = 0.64f,
            zRearTop = -0.52f, yRearTop = ROOF_Y - 0.015f, wRearTop = 0.48f,
            midRoofZ = -0.20f, midRoofY = ROOF_Y, midRoofW = 0.52f,
            midBeltZ = -0.18f, midBeltY = 0.76f, midBeltW = 0.70f,
            roofCrownY = 0.028f,
            windshieldCrownZ = 0.052f,
            rearGlassCrownZ = 0.028f,
            aPillarWidthZ = 0.042f,
            bPillarZ = -0.32f, bPillarWidthZ = 0.042f,
            cPillarBotWidthZ = 0.145f, cPillarTopWidthZ = 0.105f,
            roofColor = s, pillarColor = darkCarbon, bPillarColor = darkCarbon, trimColor = darkCarbon
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Seal painted shoulder deck between outer flanks and narrow fighter canopy
        CabinBuilder.addShoulderDeckBridge(
            cabinSpec, c, p,
            outerHalfWidthAtZ = ::halfWidthAtZ,
            outerBeltYAtZ = ::beltYAtZ
        )
        // Prominent vertical center Le Mans wiper blade (image 10!)
        c.addTrim(MeshBuilder.createBox(0.022f, 0.018f, 0.48f), darkCarbon, tx = 0f, ty = 0.90f, tz = 0.56f, rx = 0.52f)
        // Iconic sculpted Valkyrie dorsal air scoop snorkel + lime arch accents (image 11!)
        c.addBody(MeshBuilder.createTaperedBox(0.24f, 0.125f, 0.72f, 0.74f, 0.82f), darkCarbon, ty = ROOF_Y + 0.052f, tz = -0.62f, rx = -0.06f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createBox(0.032f, 0.032f, 0.88f), lime, tx = side * 0.48f, ty = ROOF_Y - 0.04f, tz = -0.42f, rx = -0.14f)
        }

        // 5. Front Fascia + Authentic Recessed Oval Projector Headlights in Smooth Fender Noses (image 10!)
        c.addBody(buildFrontFasciaPanel(), p)
        // Lime-yellow horizontal lip framing the nose cone mouth
        c.addBody(MeshBuilder.createBox(1.52f, 0.022f, 0.08f), lime, ty = 0.455f, tz = 2.185f)
        c.addTrim(MeshBuilder.createTaperedBox(1.02f, 0.24f, 0.12f, 0.90f, 0.94f), grilleDark, ty = 0.31f, tz = 2.16f)
        // Front plate centered on F1 nose intake
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.42f, 0.13f),
                ty = 0.38f, tz = 2.235f
            )
        )
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.12f
            // Sculpted oval Valkyrie headlight pods tucked neatly inside the rounded front fender noses (image 10!)
            c.addTrim(MeshBuilder.createCylinder(0.112f, 0.095f, 0.16f, 16), grilleDark, tx = side * 0.72f, ty = 0.56f, tz = 2.02f, rx = PI.toFloat() * 0.5f - 0.34f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.056f, 0.056f, 0.06f, 14), ledWhite, tx = side * 0.70f, ty = 0.565f, tz = 2.065f, rx = PI.toFloat() * 0.5f - 0.34f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.036f, 0.036f, 0.06f, 12), ledWhite, tx = side * 0.755f, ty = 0.580f, tz = 2.035f, rx = PI.toFloat() * 0.5f - 0.34f, ry = yaw)
            c.addClearLens(MeshBuilder.createCylinder(0.114f, 0.102f, 0.05f, 16), 0xFFE6F3FF.toInt(), tx = side * 0.72f, ty = 0.578f, tz = 2.095f, rx = PI.toFloat() * 0.5f - 0.34f, ry = yaw)
        }

        // 6. Rear Fascia: Colossal Twin Venturi Diffuser Tunnels + Stacked LED Bar Taillights + High Dual Exhausts! (image 11!)
        c.addBody(buildRearDeckPanel(), p)
        // Sculpted curved arched Valkyrie integrated rear wing spanning rear fenders (image 11)
        c.addBody(MeshBuilder.createTaperedBox(1.88f, 0.058f, 0.34f, 0.94f, 0.86f), darkCarbon, ty = 0.95f, tz = -2.06f, rx = -0.06f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createTaperedBox(0.10f, 0.18f, 0.42f, 0.92f, 0.82f), darkCarbon, tx = side * 0.88f, ty = 0.86f, tz = -2.00f, rx = -0.14f)
            // Signature Valkyrie stacked horizontal red LED taillight bars inside wing cutouts (image 11!)
            c.addTrim(MeshBuilder.createBox(0.32f, 0.18f, 0.09f), grilleDark, tx = side * 0.82f, ty = 0.72f, tz = -2.18f, ry = -side * 0.16f)
            for (row in 0..3) {
                val ty = 0.655f + row * 0.042f
                c.addTail(MeshBuilder.createBox(0.24f, 0.020f, 0.065f), redTail, tx = side * 0.82f, ty = ty, tz = -2.21f, ry = -side * 0.16f)
            }
            // Lime-yellow arch trimming around colossal rear Venturi tunnels!
            c.addBody(MeshBuilder.createBox(0.036f, 0.40f, 0.24f), lime, tx = side * 0.76f, ty = 0.40f, tz = -2.14f, rz = side * 0.14f)
            // Twin high-mounted central exhaust pipes tucked below rear wing
            c.addChrome(MeshBuilder.createCylinder(0.058f, 0.058f, 0.20f, 14), chrome, tx = side * 0.088f, ty = 0.835f, tz = -2.16f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.044f, 0.044f, 0.215f, 12), 0xFF06080C.toInt(), tx = side * 0.088f, ty = 0.835f, tz = -2.165f, rx = PI.toFloat() * 0.5f)
        }
        // Colossal dark carbon twin Venturi diffuser tunnels + central F1 rain-light vertical stack!
        c.addTrim(MeshBuilder.createBox(1.64f, 0.36f, 0.24f), darkCarbon, ty = 0.34f, tz = -2.08f)
        c.addTrim(MeshBuilder.createBox(0.18f, 0.26f, 0.26f), 0xFF141822.toInt(), ty = 0.34f, tz = -2.14f)
        c.addTail(MeshBuilder.createBox(0.048f, 0.16f, 0.06f), redTail, ty = 0.35f, tz = -2.275f)
        c.addBody(MeshBuilder.createBox(0.56f, 0.026f, 0.10f), lime, ty = 0.54f, tz = -2.21f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.46f, 0.135f),
                ty = 0.65f, tz = -2.23f, ry = PI.toFloat()
            )
        )

        return CarBlueprint(
            style = CarBodyStyle.TRACKCAR,
            wheelStyle = WheelStyle.TE37_CONCAVE_BRONZE,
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
        if (z >= 0.74f) 0.175f * exp(-((z - FRONT_AXLE_Z) / 0.48f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.74f -> (0.72f - 0.26f * ((z - 0.74f) / (2.16f - 0.74f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.72f + 0.095f * ((-z + 0.74f) / 2.90f).coerceIn(0f, 1f)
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
        z >= 1.62f -> 1.01f - 0.075f * ((z - 1.62f) / 0.56f).coerceIn(0f, 1f)
        z <= -1.56f -> 1.02f - 0.048f * ((-1.56f - z) / 0.62f).coerceIn(0f, 1f)
        z < -0.44f -> 1.01f + 0.016f * ((-0.44f - z) / 1.12f).coerceIn(0f, 1f)
        else -> 1.01f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.74f) / (2.16f - 0.74f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.72f - 0.26f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.25f)
        val noseSwoop = (1f - xFrac.pow(1.6f)) * 0.032f
        return baseBelt + haunch + noseSwoop - 0.018f * u * u
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.74f + (2.16f - 0.74f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.5f) * 0.092f)
            })
        }
        val hwNose = halfWidthAtZ(2.18f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.18f, abs(x), hwNose) - 0.055f, 2.21f - abs(xn).pow(1.5f) * 0.10f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.20f, 0.33f, 0.45f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.6f) * 0.115f
                floatArrayOf(xn * 0.94f, y, 2.20f - wrap)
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
        stations.add(-2.14f to 0.26f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.055f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.008f), botY + span * 0.20f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.44f, z))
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
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.42f, -2.14f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.62f, -2.17f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.78f, -2.16f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.84f, -2.08f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.82f, -1.16f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.40f, outZ = -0.92f, creaseRow = 3)
    }
}
