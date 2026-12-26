package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Lamborghini Veneno (replaces Spectre Jet / Jesko Absolut) 3D geometry generator:
 * - Sharp stealth-wedge front nose with deep carbon splitter channels & outer aero fins
 * - Vertical swept Y-blade LED headlights recessed behind curved crystal-clear glass lenses
 * - Smooth 6-row sculpted flanks with wide stealth wheel arches & Italian tricolor rocker stripe
 * - Dorsal roof air scoop + towering central shark fin connecting to tri-strut rear GT wing
 * - Open triangular rear honeycomb cooling vents, Y-shaped LED taillights & quad central exhausts
 */
object LamborghiniVenenoGeometry {

    private const val FRONT_AXLE_Z = 1.54f
    private const val REAR_AXLE_Z = -1.46f
    private const val WHEEL_RADIUS = 0.38f
    private const val WHEEL_WIDTH = 0.34f
    private const val WHEEL_TRACK_X = 1.03f
    private const val ROOF_Y = 1.06f

    fun assembleVeneno(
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
        val itaGreen = 0xFF16A34A.toInt()
        val itaWhite = 0xFFF8FAFC.toInt()
        val itaRed = 0xFFDC2626.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, carbonDark, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Low Sloped Carbon Monocoque Underbody (safely inset inside rear/front shell) + Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.46f, yBottom = 0.19f,
                zRear = -2.02f, yRearTop = 0.64f, zRearTop = -1.60f,
                yBeltMid = 0.64f, zCowl = 0.78f, yCowlTop = 0.60f,
                zFront = 2.04f, yFrontTop = 0.34f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.40f, 0.40f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.70f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Stealth Wedge Hood + Flush Surface-Aligned Extraction Vents (zero protruding black slabs!)
        c.addBody(buildHoodGrid(), p)
        // Center curved hood extraction vent hugging exact hoodSurfaceY
        val centerVentGrid = (0..5).map { zi ->
            val z = 1.38f + 0.52f * (zi / 5f)
            val hw = halfWidthAtZ(z) - 0.004f
            val w = 0.11f * (1f - 0.25f * (zi / 5f))
            listOf(
                floatArrayOf(-w, hoodSurfaceY(z, w, hw) + 0.004f, z),
                floatArrayOf(0f, hoodSurfaceY(z, 0f, hw) + 0.006f, z),
                floatArrayOf(w, hoodSurfaceY(z, w, hw) + 0.004f, z)
            )
        }
        c.addTrim(MeshBuilder.createSmoothGrid(centerVentGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), grilleDark)
        for (side in floatArrayOf(-1f, 1f)) {
            // Side curved hood duct hugging exact hoodSurfaceY
            val sideDuctGrid = (0..4).map { zi ->
                val z = 1.28f + 0.44f * (zi / 4f)
                val hw = halfWidthAtZ(z) - 0.004f
                val xc = side * (0.34f + 0.02f * (zi / 4f))
                val x0 = xc - side * 0.072f
                val x1 = xc + side * 0.072f
                val pts = listOf(
                    floatArrayOf(x0, hoodSurfaceY(z, abs(x0), hw) + 0.004f, z),
                    floatArrayOf(x1, hoodSurfaceY(z, abs(x1), hw) + 0.004f, z)
                )
                if (side > 0f) pts else pts.reversed()
            }
            c.addTrim(MeshBuilder.createSmoothGrid(sideDuctGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), grilleDark)
            // Accent pin-stripe hugging exact hood crease
            val stripeGrid = (0..5).map { zi ->
                val z = 1.04f + 0.96f * (zi / 5f)
                val hw = halfWidthAtZ(z) - 0.004f
                val xc = side * (0.45f + 0.03f * (zi / 5f))
                val pts = listOf(
                    floatArrayOf(xc - side * 0.011f, hoodSurfaceY(z, abs(xc - side * 0.011f), hw) + 0.006f, z),
                    floatArrayOf(xc + side * 0.011f, hoodSurfaceY(z, abs(xc + side * 0.011f), hw) + 0.006f, z)
                )
                if (side > 0f) pts else pts.reversed()
            }
            c.addBody(MeshBuilder.createSmoothGrid(stripeGrid, outX = 0f, outY = 0.94f, outZ = 0.34f), a)
        }

        // 3. Sculpted 6-Row Flanks, Sharp Hex Fender Arches, Intakes & Italian Tricolor Rocker
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.072f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.090f), p)

            // Deep exposed carbon rocker aero blade + vertical splitter vane
            c.addTrim(
                MeshBuilder.createTaperedBox(0.18f, 0.068f, 2.02f, 0.96f, 0.90f),
                carbonDark, tx = side * 1.01f, ty = 0.19f, tz = 0.02f
            )
            c.addBody(
                MeshBuilder.createBox(0.024f, 0.022f, 1.98f),
                a, tx = side * 1.10f, ty = 0.215f, tz = 0.02f
            )
            c.addTrim(
                MeshBuilder.createBox(0.03f, 0.16f, 0.20f),
                carbonDark, tx = side * 1.07f, ty = 0.26f, tz = -0.82f, ry = -side * 0.14f
            )

            // Italian tricolor pinstripe along lower door blade (Veneno signature!)
            c.addBody(MeshBuilder.createBox(0.014f, 0.018f, 0.62f), itaGreen, tx = side * 1.045f, ty = 0.285f, tz = 0.26f)
            c.addBody(MeshBuilder.createBox(0.014f, 0.018f, 0.62f), itaWhite, tx = side * 1.045f, ty = 0.285f, tz = -0.02f)
            c.addBody(MeshBuilder.createBox(0.014f, 0.018f, 0.62f), itaRed, tx = side * 1.045f, ty = 0.285f, tz = -0.30f)

            // Sleek flush recessed side air intake behind door (no thick black protruding slab!)
            c.addTrim(
                MeshBuilder.createTaperedBox(0.036f, 0.26f, 0.44f, 0.88f, 0.74f),
                grilleDark, tx = side * 1.008f, ty = 0.52f, tz = -0.64f, ry = side * 0.08f
            )
            c.addBody(
                MeshBuilder.createBox(0.024f, 0.28f, 0.055f),
                p, tx = side * 1.032f, ty = 0.52f, tz = -0.44f, rx = 0.24f
            )

            // Razor-thin stealth side mirrors on swept stalks
            c.addTrim(MeshBuilder.createBox(0.10f, 0.032f, 0.044f), carbonDark, tx = side * 0.96f, ty = 0.75f, tz = 0.48f, rz = -side * 0.24f)
            c.addBody(MeshBuilder.createTaperedBox(0.175f, 0.064f, 0.105f, 0.74f, 0.72f), p, tx = side * 1.08f, ty = 0.785f, tz = 0.46f, ry = side * 0.18f)
            c.addBody(MeshBuilder.createBox(0.02f, 0.016f, 0.09f), a, tx = side * 1.15f, ty = 0.785f, tz = 0.46f, ry = side * 0.18f)
        }

        // 4. Low Stealth Fighter Cabin Canopy
        val cabinSpec = CabinSpec(
            zFrontBot = 0.90f, yFrontBot = 0.70f, wFrontBot = 0.79f,
            zFrontTop = 0.12f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.55f,
            zRearBot = -1.10f, yRearBot = 0.79f, wRearBot = 0.72f,
            zRearTop = -0.58f, yRearTop = ROOF_Y - 0.01f, wRearTop = 0.52f,
            midRoofZ = -0.24f, midRoofY = ROOF_Y, midRoofW = 0.56f,
            midBeltZ = -0.18f, midBeltY = 0.74f, midBeltW = 0.80f,
            roofCrownY = 0.020f,
            windshieldCrownZ = 0.048f,
            rearGlassCrownZ = 0.024f,
            aPillarWidthZ = 0.052f,
            bPillarZ = -0.32f, bPillarWidthZ = 0.044f,
            cPillarBotWidthZ = 0.15f, cPillarTopWidthZ = 0.11f,
            roofColor = p, pillarColor = carbonDark, bPillarColor = carbonDark, trimColor = carbonDark
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Seal painted shoulder deck seamlessly between outer doors/flanks and recessed side windows!
        CabinBuilder.addShoulderDeckBridge(
            cabinSpec, c, p,
            outerHalfWidthAtZ = ::halfWidthAtZ,
            outerBeltYAtZ = ::beltYAtZ
        )
        // Central wiper
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.022f), carbonDark, tx = -0.04f, ty = 0.715f, tz = 0.88f, rz = 0.05f)

        // 5. Rear Engine Deck + Dorsal Roof Scoop + HUGE Central Shark Fin + Tri-Strut GT Wing!
        c.addBody(buildRearDeckPanel(), p)
        // Central dorsal roof air scoop
        c.addTrim(
            MeshBuilder.createTaperedBox(0.24f, 0.115f, 0.58f, 0.78f, 0.88f),
            carbonDark, ty = ROOF_Y + 0.055f, tz = -0.62f, rx = -0.06f
        )
        c.addTrim(
            MeshBuilder.createBox(0.18f, 0.065f, 0.05f),
            grilleDark, ty = ROOF_Y + 0.055f, tz = -0.33f
        )
        // Towering Veneno dorsal shark fin joining roof scoop straight into the rear wing!
        c.addBody(
            MeshBuilder.createTaperedBox(0.052f, 0.34f, 1.38f, 0.76f, 0.90f),
            p, ty = 0.99f, tz = -1.48f, rx = -0.08f
        )
        c.addBody(
            MeshBuilder.createBox(0.058f, 0.026f, 1.24f),
            a, ty = 1.15f, tz = -1.52f, rx = -0.08f
        )
        // Flush louvered dark carbon engine deck slats flanking the shark fin
        for (side in floatArrayOf(-1f, 1f)) {
            for (li in 0..4) {
                val lz = -1.02f - li * 0.18f
                c.addTrim(
                    MeshBuilder.createBox(0.26f, 0.014f, 0.085f),
                    carbonDark, tx = side * 0.30f, ty = 0.818f - li * 0.008f, tz = lz, rx = -0.10f
                )
            }
        }

        // Giant Tri-Strut Veneno Rear Carbon GT Wing + Angular Endplates
        c.addTrim(
            MeshBuilder.createTaperedBox(2.04f, 0.048f, 0.36f, 0.98f, 0.84f),
            carbonDark, ty = 1.13f, tz = -2.14f, rx = -0.12f
        )
        c.addBody(
            MeshBuilder.createBox(2.00f, 0.020f, 0.05f),
            a, ty = 1.155f, tz = -2.28f
        )
        // Outer twin sculpted wing uprights + center fin tie
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                MeshBuilder.createTaperedBox(0.042f, 0.36f, 0.24f, 0.90f, 0.80f),
                carbonDark, tx = side * 0.56f, ty = 0.94f, tz = -2.06f, rx = -0.14f
            )
            // Swept sharp angular outer endplates
            c.addBody(
                MeshBuilder.createTaperedBox(0.038f, 0.28f, 0.44f, 0.90f, 0.72f),
                p, tx = side * 1.03f, ty = 1.06f, tz = -2.14f, rx = -0.10f
            )
            c.addBody(
                MeshBuilder.createBox(0.044f, 0.024f, 0.38f),
                a, tx = side * 1.03f, ty = 0.94f, tz = -2.14f, rx = -0.10f
            )
        }

        // 6. Sharp Stealth Front Fascia: Splitter Channels, Carbon Fangs & Vertical Y-Blade LED Headlights!
        c.addBody(buildFrontFasciaPanel(), p)
        // Aggressive projecting carbon front splitter + twin central channel fangs
        c.addTrim(MeshBuilder.createBox(2.04f, 0.046f, 0.34f), carbonDark, ty = 0.175f, tz = 2.24f)
        c.addBody(MeshBuilder.createBox(2.00f, 0.020f, 0.05f), a, ty = 0.195f, tz = 2.40f)
        c.addTrim(MeshBuilder.createTaperedBox(1.82f, 0.18f, 0.12f, 0.94f, 0.88f), grilleDark, ty = 0.275f, tz = 2.22f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Vertical stealth splitter blades separating nose intakes
            c.addBody(MeshBuilder.createBox(0.065f, 0.24f, 0.16f), p, tx = side * 0.34f, ty = 0.28f, tz = 2.26f, ry = side * 0.10f)
            c.addTrim(MeshBuilder.createBox(0.036f, 0.20f, 0.22f), carbonDark, tx = side * 0.96f, ty = 0.26f, tz = 2.20f, ry = side * 0.18f)

            // Signature Lamborghini Veneno Vertical Swept Y-Shape LED Blade Headlights!
            val yaw = side * 0.22f
            c.addTrim(
                MeshBuilder.createTaperedBox(0.16f, 0.036f, 0.50f, 0.78f, 0.90f),
                grilleDark, tx = side * 0.68f, ty = 0.515f, tz = 1.94f, rx = 0.30f, ry = yaw
            )
            // Main Y-spine LED blade + split fork prongs
            c.addHead(
                MeshBuilder.createBox(0.034f, 0.024f, 0.42f),
                ledWhite, tx = side * 0.68f, ty = 0.528f, tz = 1.97f, rx = 0.30f, ry = yaw
            )
            c.addHead(
                MeshBuilder.createBox(0.024f, 0.020f, 0.17f),
                ledWhite, tx = side * 0.64f, ty = 0.484f, tz = 2.11f, rx = 0.30f, ry = yaw - side * 0.32f
            )
            c.addHead(
                MeshBuilder.createBox(0.024f, 0.020f, 0.17f),
                ledWhite, tx = side * 0.73f, ty = 0.492f, tz = 2.09f, rx = 0.30f, ry = yaw + side * 0.32f
            )
            // Flush clear glass lens protecting the Y-blade housing
            c.addClearLens(
                MeshBuilder.createTaperedBox(0.175f, 0.022f, 0.52f, 0.80f, 0.92f),
                0xFFE6F3FF.toInt(), tx = side * 0.68f, ty = 0.538f, tz = 1.96f, rx = 0.30f, ry = yaw
            )
            // Side amber marker
            c.addAmber(MeshBuilder.createBox(0.024f, 0.038f, 0.10f), amber, tx = side * 0.97f, ty = 0.42f, tz = 1.92f, ry = side * 0.10f)
        }

        // 7. Rear Fascia: Framed Honeycomb Vents, Y-LED Taillights & Quad Central Exhaust Stack!
        c.addTrim(MeshBuilder.createBox(0.34f, 0.24f, 0.06f), grilleDark, ty = 0.50f, tz = -2.225f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Framed outer triangular rear cooling vent pocket (avoids black slab Z-fighting rear paint)
            c.addTrim(MeshBuilder.createBox(0.54f, 0.22f, 0.06f), grilleDark, tx = side * 0.64f, ty = 0.55f, tz = -2.225f)
            // Sweeping horizontal Y-tail blade glowing vivid red
            c.addTail(MeshBuilder.createBox(0.46f, 0.038f, 0.06f), redTail, tx = side * 0.64f, ty = 0.69f, tz = -2.275f, ry = -side * 0.08f)
            c.addTail(MeshBuilder.createBox(0.18f, 0.032f, 0.05f), redTail, tx = side * 0.42f, ty = 0.65f, tz = -2.28f, rz = side * 0.52f)
            c.addTail(MeshBuilder.createBox(0.18f, 0.032f, 0.05f), redTail, tx = side * 0.42f, ty = 0.72f, tz = -2.28f, rz = -side * 0.52f)
            // Flanking open triangular rear mesh accents + outer aero frame
            c.addBody(MeshBuilder.createBox(0.045f, 0.28f, 0.10f), p, tx = side * 0.94f, ty = 0.52f, tz = -2.23f, rz = -side * 0.18f)
            c.addBody(MeshBuilder.createBox(0.56f, 0.030f, 0.07f), a, tx = side * 0.64f, ty = 0.42f, tz = -2.255f)
            // Quad central stacked exhaust tips (two left, two right inside central surround)
            for (row in 0..1) {
                val exY = 0.44f + row * 0.11f
                c.addChrome(
                    MeshBuilder.createCylinder(0.048f, 0.048f, 0.18f, 14),
                    chrome, tx = side * 0.095f, ty = exY, tz = -2.26f, rx = PI.toFloat() * 0.5f
                )
                c.addTrim(
                    MeshBuilder.createCylinder(0.034f, 0.034f, 0.195f, 12),
                    0xFF06080C.toInt(), tx = side * 0.095f, ty = exY, tz = -2.265f, rx = PI.toFloat() * 0.5f
                )
            }
        }
        // Massive Veneno multi-strake rear carbon diffuser + plate housing
        c.addTrim(MeshBuilder.createBox(1.86f, 0.18f, 0.20f), carbonDark, ty = 0.21f, tz = -2.17f)
        for (fx in floatArrayOf(-0.74f, -0.44f, -0.22f, 0.22f, 0.44f, 0.74f)) {
            c.addTrim(MeshBuilder.createBox(0.030f, 0.19f, 0.24f), carbonDark, tx = fx, ty = 0.215f, tz = -2.24f)
            c.addBody(MeshBuilder.createBox(0.022f, 0.020f, 0.22f), a, tx = fx, ty = 0.125f, tz = -2.25f)
        }
        c.addTrim(MeshBuilder.createBox(0.46f, 0.14f, 0.04f), carbonDark, ty = 0.64f, tz = -2.27f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.42f, 0.125f),
                ty = 0.64f, tz = -2.296f, ry = PI.toFloat()
            )
        )

        return CarBlueprint(
            style = CarBodyStyle.WINGCAR,
            wheelStyle = WheelStyle.AERO_TURBINE_SPORT,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.66f,
            lengthZ = 4.66f
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.80f) 0.165f * exp(-((z - FRONT_AXLE_Z) / 0.48f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.80f -> (0.72f - 0.30f * ((z - 0.80f) / (2.22f - 0.80f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.72f + 0.10f * ((-z + 0.80f) / 3.04f).coerceIn(0f, 1f)
        }
        val frontArchR = WHEEL_RADIUS + 0.046f
        val dzF = abs(z - FRONT_AXLE_Z)
        val frontClear = if (dzF < frontArchR) WHEEL_RADIUS + sqrt((frontArchR * frontArchR - dzF * dzF).coerceAtLeast(0f)) + 0.028f else 0f
        val rearArchR = WHEEL_RADIUS + 0.062f
        val dzR = abs(z - REAR_AXLE_Z)
        val rearClear = if (dzR < rearArchR) WHEEL_RADIUS + sqrt((rearArchR * rearArchR - dzR * dzR).coerceAtLeast(0f)) + 0.028f else 0f
        return max(base, max(frontClear, rearClear))
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.68f -> 1.03f - 0.095f * ((z - 1.68f) / 0.56f).coerceIn(0f, 1f)
        z <= -1.60f -> 1.04f - 0.060f * ((-1.60f - z) / 0.66f).coerceIn(0f, 1f)
        z < -0.50f -> 1.03f + 0.020f * ((-0.50f - z) / 1.10f).coerceIn(0f, 1f)
        else -> 1.03f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.80f) / (2.22f - 0.80f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.72f - 0.30f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.3f)
        val crown = (1f - xFrac.pow(1.8f)) * 0.018f
        val base = baseBelt + haunch + crown - 0.018f * u * u
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.80f + (2.22f - 0.80f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.5f) * 0.092f)
            })
        }
        val hwNose = halfWidthAtZ(2.24f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.24f, abs(x), hwNose) - 0.055f, 2.28f - abs(xn).pow(1.5f) * 0.095f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.86f, outZ = 0.50f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.19f, 0.31f, 0.42f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.6f) * 0.11f
                floatArrayOf(xn * 0.94f, y, 2.26f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.046f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.18f to 0.21f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.21f))
        }
        stations.add(0.32f to 0.19f)
        stations.add(-0.32f to 0.19f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.016f)) to (WHEEL_RADIUS + sin(ang) * (archR + 0.016f)).coerceAtLeast(0.21f))
        }
        stations.add(-2.22f to 0.25f)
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
            grid[3].add(floatArrayOf(side * (hw + 0.032f), botY + span * 0.68f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.024f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + if (isFront) 0.046f else 0.062f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.22f)
            val oz = cz + cos(ang) * (archR + 0.044f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.044f)).coerceAtLeast(0.22f)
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
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.25f, -2.22f + abs(xn).pow(1.6f) * 0.09f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.98f, 0.52f, -2.24f + abs(xn).pow(1.6f) * 0.09f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.74f, -2.22f + abs(xn).pow(1.6f) * 0.09f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.93f, 0.835f, -2.14f + abs(xn).pow(1.6f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.845f, -1.10f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.38f, outZ = -0.92f, creaseRow = 3)
    }
}
