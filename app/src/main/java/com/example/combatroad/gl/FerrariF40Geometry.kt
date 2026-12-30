package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.FerrariF40Skin
import kotlin.math.*

/**
 * High-fidelity Ferrari F40 Twin-Turbo 3D geometry generator:
 * - Ultra-low sculpted Italian wedge silhouette with smooth 6-row flanks & circular arches
 * - Flush pop-up headlight lids + recessed clear-glass corner driving lamps
 * - Twin hood NACA ducts, iconic black mid-belt rub strip & triangular door/rocker NACA intakes
 * - Sloped dark louvered Lexan engine deck, rear fender cooling gills & integrated box rear wing
 * - 4 round taillights in full-width dark rear honeycomb grille + center triple exhaust cluster
 * - Liberty Walk (LBWK) widebody variant with carbon splitter + rods, hood louvers & tall GT wing
 */
object FerrariF40Geometry {

    private const val FRONT_AXLE_Z = 1.44f
    private const val REAR_AXLE_Z = -1.42f
    private const val WHEEL_RADIUS = 0.35f
    private const val WHEEL_WIDTH = 0.29f
    private const val REAR_WHEEL_WIDTH = 0.36f
    private const val WHEEL_TRACK_X = 0.99f
    private const val ROOF_Y = 1.12f

    fun assembleFerrariF40(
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
        val skin = Catalog.getFerrariF40Skin(spec)
        val isLbwk = skin == FerrariF40Skin.LIBERTY_WALK
        val p = spec.primaryHex
        val carbonDark = 0xFF10141C.toInt()
        val wheelWellDark = 0xFF06080C.toInt()
        val grilleDark = 0xFF090D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFFFFBEB.toInt()
        val redTail = 0xFFEF4444.toInt()
        val amber = 0xFFF59E0B.toInt()
        val ferrariYellow = 0xFFFACC15.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, carbonDark, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Low Sloped Underbody Tub (safely inset) + Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.44f, yBottom = 0.21f,
                zRear = -1.96f, yRearTop = 0.68f, zRearTop = -1.58f,
                yBeltMid = 0.66f, zCowl = 0.76f, yCowlTop = 0.65f,
                zFront = 1.96f, yFrontTop = 0.36f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.37f, 0.37f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.68f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Low Italian Wedge Hood + Twin NACA Ducts (or LBWK hood louvers)
        c.addBody(buildHoodGrid(), p)
        for (side in floatArrayOf(-1f, 1f)) {
            // Iconic twin F40 hood NACA ducts
            c.addTrim(
                MeshBuilder.createTaperedBox(0.18f, 0.036f, 0.36f, 0.52f, 0.94f),
                grilleDark, tx = side * 0.32f, ty = 0.625f, tz = 1.46f, rx = 0.20f, ry = side * 0.06f
            )
            // Classic flush pop-up headlight lid outlines on front fenders
            c.addTrim(
                MeshBuilder.createBox(0.28f, 0.016f, 0.26f),
                carbonDark, tx = side * 0.66f, ty = 0.595f, tz = 1.72f, rx = 0.24f, ry = side * 0.06f
            )
            c.addBody(
                MeshBuilder.createBox(0.255f, 0.020f, 0.235f),
                p, tx = side * 0.66f, ty = 0.600f, tz = 1.72f, rx = 0.24f, ry = side * 0.06f
            )
            // LBWK aggressive hood louvers
            if (isLbwk) {
                for (li in 0..2) {
                    c.addTrim(
                        MeshBuilder.createBox(0.24f, 0.026f, 0.065f),
                        grilleDark, tx = side * 0.36f, ty = 0.68f - li * 0.024f, tz = 1.18f + li * 0.14f, rx = 0.24f
                    )
                }
            }
        }

        // 3. Smooth 6-Row Flanks, Circular Arches, Black Mid-Belt Rub Strip & NACA Side Intakes!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            val fFlare = if (isLbwk) 0.095f else 0.064f
            val rFlare = if (isLbwk) 0.115f else 0.080f
            c.addBody(buildWheelArchLip(side, isFront = true, flare = fFlare), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = rFlare), p)

            // Signature black mid-belt rub strip running cleanly between wheel arches (classic F40!)
            if (!isLbwk) {
                c.addTrim(
                    MeshBuilder.createBox(0.024f, 0.032f, 1.98f),
                    carbonDark, tx = side * 1.008f, ty = 0.44f, tz = 0.02f
                )
            } else {
                // Aggressive LBWK carbon side rocker blade + rear flare fin
                c.addTrim(
                    MeshBuilder.createTaperedBox(0.18f, 0.060f, 1.98f, 0.96f, 0.92f),
                    carbonDark, tx = side * 1.02f, ty = 0.195f, tz = 0.02f
                )
                c.addTrim(
                    MeshBuilder.createBox(0.032f, 0.14f, 0.24f),
                    carbonDark, tx = side * 1.09f, ty = 0.26f, tz = -0.78f
                )
            }

            // Flush triangular upper door & lower rocker NACA air intakes!
            c.addTrim(
                MeshBuilder.createTaperedBox(0.038f, 0.14f, 0.46f, 0.56f, 0.92f),
                grilleDark, tx = side * 0.985f, ty = 0.61f, tz = -0.44f, ry = side * 0.05f
            )
            c.addTrim(
                MeshBuilder.createTaperedBox(0.038f, 0.12f, 0.42f, 0.56f, 0.92f),
                grilleDark, tx = side * 0.985f, ty = 0.34f, tz = -0.48f, ry = side * 0.05f
            )

            // Classic Scuderia fender badge
            c.addBody(MeshBuilder.createBox(0.016f, 0.056f, 0.044f), ferrariYellow, tx = side * 1.01f, ty = 0.62f, tz = 0.78f)

            // Slim door shut lines + recessed handle pocket
            c.addTrim(MeshBuilder.createBox(0.012f, 0.38f, 0.010f), carbonDark, tx = side * 0.998f, ty = 0.56f, tz = 0.62f)
            c.addTrim(MeshBuilder.createBox(0.012f, 0.38f, 0.010f), carbonDark, tx = side * 0.998f, ty = 0.56f, tz = -0.24f)
            c.addTrim(MeshBuilder.createBox(0.018f, 0.042f, 0.11f), 0xFF0A0D14.toInt(), tx = side * 0.995f, ty = 0.66f, tz = -0.08f)
            c.addBody(MeshBuilder.createBox(0.016f, 0.016f, 0.084f), carbonDark, tx = side * 1.005f, ty = 0.66f, tz = -0.08f)

            // Iconic F40 angular wing mirrors on twin stalks + reflective mirror glass face
            c.addTrim(MeshBuilder.createBox(0.085f, 0.030f, 0.042f), carbonDark, tx = side * 0.93f, ty = 0.78f, tz = 0.50f, rz = -side * 0.20f)
            c.addBody(MeshBuilder.createTaperedBox(0.165f, 0.072f, 0.10f, 0.80f, 0.76f), p, tx = side * 1.04f, ty = 0.81f, tz = 0.48f, ry = side * 0.10f)
            c.addTrim(MeshBuilder.createBox(0.132f, 0.052f, 0.012f), 0xFF1E293B.toInt(), tx = side * 1.04f, ty = 0.81f, tz = 0.428f, ry = side * 0.10f)
            c.addGlass(MeshBuilder.createBox(0.116f, 0.040f, 0.010f), 0xFF94A3B8.toInt(), tx = side * 1.04f, ty = 0.81f, tz = 0.422f, ry = side * 0.10f)
        }

        // 4. Crisp Classic Wedge Cabin Canopy
        val cabinSpec = CabinSpec(
            zFrontBot = 0.84f, yFrontBot = 0.745f, wFrontBot = 0.77f,
            zFrontTop = 0.20f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.57f,
            zRearBot = -1.10f, yRearBot = 0.82f, wRearBot = 0.74f,
            zRearTop = -0.54f, yRearTop = ROOF_Y - 0.01f, wRearTop = 0.56f,
            midRoofZ = -0.18f, midRoofY = ROOF_Y, midRoofW = 0.58f,
            midBeltZ = -0.16f, midBeltY = 0.775f, midBeltW = 0.79f,
            roofCrownY = 0.018f,
            windshieldCrownZ = 0.032f,
            rearGlassCrownZ = 0.016f,
            aPillarWidthZ = 0.050f,
            bPillarZ = -0.32f, bPillarWidthZ = 0.044f,
            cPillarBotWidthZ = 0.16f, cPillarTopWidthZ = 0.12f,
            roofColor = p, pillarColor = p, bPillarColor = carbonDark, trimColor = carbonDark
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Seal painted shoulder deck seamlessly between outer flanks and side windows
        CabinBuilder.addShoulderDeckBridge(
            cabinSpec, c, p,
            outerHalfWidthAtZ = ::halfWidthAtZ,
            outerBeltYAtZ = ::beltYAtZ
        )
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), carbonDark, tx = -0.08f, ty = 0.76f, tz = 0.82f, rz = 0.06f)

        // 5. Sloped Louvered Lexan Engine Deck + Rear Fender Gills + Iconic Integrated Box Wing (or LBWK Carbon GT Wing!)
        c.addBody(buildRearDeckPanel(), p)
        // Dark louvered Lexan engine cover panel
        c.addTrim(
            MeshBuilder.createTaperedBox(0.84f, 0.036f, 1.06f, 0.92f, 0.96f),
            0xFF141822.toInt(), ty = 0.86f, tz = -1.24f, rx = 0.06f
        )
        for (li in 0..5) {
            c.addTrim(
                MeshBuilder.createBox(0.76f, 0.018f, 0.055f),
                carbonDark, ty = 0.91f - li * 0.016f, tz = -0.82f - li * 0.15f, rx = -0.12f
            )
        }
        for (side in floatArrayOf(-1f, 1f)) {
            // Iconic F40 side rear quarter louver gills (vertical cooling slots flanking engine bay!)
            for (gi in 0..3) {
                c.addTrim(
                    MeshBuilder.createBox(0.14f, 0.024f, 0.048f),
                    grilleDark, tx = side * 0.62f, ty = 0.86f - gi * 0.008f, tz = -1.04f - gi * 0.12f
                )
            }
        }

        if (isLbwk) {
            // Towering LBWK carbon GT wing on sleek metallic uprights
            c.addTrim(MeshBuilder.createTaperedBox(2.02f, 0.044f, 0.34f, 0.98f, 0.86f), carbonDark, ty = 1.24f, tz = -2.08f, rx = -0.10f)
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.032f, 0.44f, 0.18f), carbonDark, tx = side * 0.56f, ty = 1.02f, tz = -2.00f, rx = -0.10f)
                c.addTrim(MeshBuilder.createTaperedBox(0.030f, 0.24f, 0.40f, 0.90f, 0.80f), carbonDark, tx = side * 1.02f, ty = 1.20f, tz = -2.08f)
            }
        } else {
            // Iconic towering integrated F40 box rear wing blending seamlessly into rear fenders!
            c.addBody(MeshBuilder.createBox(1.94f, 0.056f, 0.30f), p, ty = 1.18f, tz = -2.06f, rx = -0.04f)
            for (side in floatArrayOf(-1f, 1f)) {
                c.addBody(
                    MeshBuilder.createTaperedBox(0.072f, 0.42f, 0.46f, 0.88f, 0.78f),
                    p, tx = side * 0.935f, ty = 0.98f, tz = -1.96f, rx = -0.12f
                )
            }
        }

        // 6. Front Fascia: Recessed Clear-Glass Corner Driving Lamps & Wide Cooling Mouth!
        c.addBody(buildFrontFasciaPanel(), p)
        // Classic wide black cooling grille & lower lip (or LBWK carbon splitter + struts!)
        c.addTrim(MeshBuilder.createTaperedBox(1.24f, 0.18f, 0.10f, 0.92f, 0.94f), grilleDark, ty = 0.29f, tz = 2.18f)
        if (isLbwk) {
            c.addTrim(MeshBuilder.createBox(2.04f, 0.048f, 0.34f), carbonDark, ty = 0.175f, tz = 2.22f)
            for (sx in floatArrayOf(-0.42f, 0.42f)) {
                c.addChrome(MeshBuilder.createCylinder(0.010f, 0.010f, 0.16f, 8), chrome, tx = sx, ty = 0.25f, tz = 2.26f, rx = 0.36f)
            }
        } else {
            c.addTrim(MeshBuilder.createBox(1.92f, 0.042f, 0.22f), carbonDark, ty = 0.20f, tz = 2.14f)
            // Classic F40 black nose rub strip wrapping front edge
            c.addTrim(MeshBuilder.createBox(1.90f, 0.032f, 0.06f), carbonDark, ty = 0.44f, tz = 2.19f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            // Signature F40 recessed clear-glass corner driving lamps + amber turn signal!
            c.addTrim(MeshBuilder.createBox(0.32f, 0.105f, 0.12f), grilleDark, tx = side * 0.68f, ty = 0.355f, tz = 2.14f, ry = side * 0.12f)
            c.addHead(MeshBuilder.createBox(0.14f, 0.068f, 0.06f), ledWhite, tx = side * 0.62f, ty = 0.355f, tz = 2.17f, ry = side * 0.12f)
            c.addAmber(MeshBuilder.createBox(0.10f, 0.068f, 0.06f), amber, tx = side * 0.77f, ty = 0.355f, tz = 2.15f, ry = side * 0.12f)
            // Clear glass lamp cover over the corner driving lamps
            c.addClearLens(MeshBuilder.createBox(0.33f, 0.112f, 0.04f), 0xFFE6F3FF.toInt(), tx = side * 0.68f, ty = 0.355f, tz = 2.195f, ry = side * 0.12f)
            // Subtle lower fog/corner intake vent
            c.addTrim(MeshBuilder.createBox(0.24f, 0.065f, 0.08f), grilleDark, tx = side * 0.72f, ty = 0.245f, tz = 2.14f, ry = side * 0.12f)
        }

        // 7. Rear Fascia: Iconic 4 Round Taillights in Full-Width Dark Grille + Center Triple Exhaust!
        c.addTrim(MeshBuilder.createBox(1.86f, 0.28f, 0.10f), grilleDark, ty = 0.62f, tz = -2.14f)
        if (!isLbwk) {
            c.addTrim(MeshBuilder.createBox(1.90f, 0.032f, 0.08f), carbonDark, ty = 0.44f, tz = -2.16f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            // Iconic F40 outer red & inner amber/red round taillights!
            c.addTrim(MeshBuilder.createCylinder(0.082f, 0.082f, 0.055f, 16), carbonDark, tx = side * 0.72f, ty = 0.62f, tz = -2.17f, rx = PI.toFloat() * 0.5f)
            c.addTail(MeshBuilder.createCylinder(0.068f, 0.068f, 0.058f, 16), redTail, tx = side * 0.72f, ty = 0.62f, tz = -2.182f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.082f, 0.082f, 0.055f, 16), carbonDark, tx = side * 0.50f, ty = 0.62f, tz = -2.17f, rx = PI.toFloat() * 0.5f)
            c.addTail(MeshBuilder.createCylinder(0.068f, 0.068f, 0.058f, 16), redTail, tx = side * 0.50f, ty = 0.62f, tz = -2.182f, rx = PI.toFloat() * 0.5f)
            c.addAmber(MeshBuilder.createCylinder(0.032f, 0.032f, 0.060f, 12), amber, tx = side * 0.50f, ty = 0.62f, tz = -2.188f, rx = PI.toFloat() * 0.5f)
        }
        // Iconic F40 center triple-exit exhaust cluster with rolled chrome lips!
        for (exX in floatArrayOf(-0.11f, 0f, 0.11f)) {
            c.addChrome(MeshBuilder.createCylinder(0.044f, 0.044f, 0.18f, 14), chrome, tx = exX, ty = 0.27f, tz = -2.18f, rx = PI.toFloat() * 0.5f)
            c.addChrome(MeshBuilder.createTorus(0.042f, 0.008f, 8, 16), chrome, tx = exX, ty = 0.27f, tz = -2.27f)
            c.addTrim(MeshBuilder.createCylinder(0.032f, 0.032f, 0.195f, 12), 0xFF06080C.toInt(), tx = exX, ty = 0.27f, tz = -2.185f, rx = PI.toFloat() * 0.5f)
        }
        // Subtle lower diffuser fins (more aggressive on LBWK)
        val diffCols = if (isLbwk) floatArrayOf(-0.70f, -0.44f, -0.24f, 0.24f, 0.44f, 0.70f) else floatArrayOf(-0.62f, -0.34f, 0.34f, 0.62f)
        c.addTrim(MeshBuilder.createBox(1.80f, 0.18f, 0.16f), carbonDark, ty = 0.24f, tz = -2.10f)
        for (fx in diffCols) {
            c.addTrim(MeshBuilder.createBox(0.026f, 0.18f, 0.20f), carbonDark, tx = fx, ty = 0.24f, tz = -2.16f)
        }
        // Rear license plate
        c.addTrim(MeshBuilder.createBox(0.44f, 0.14f, 0.04f), carbonDark, ty = 0.44f, tz = -2.17f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.40f, 0.125f),
                ty = 0.44f, tz = -2.196f, ry = PI.toFloat()
            )
        )

        val wStyle = if (isLbwk) WheelStyle.FORGED_SPOKE else WheelStyle.F40_STAR
        return CarBlueprint(
            style = CarBodyStyle.SPORT,
            wheelStyle = wStyle,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.70f,
            lengthZ = 4.42f,
            rearWheelWidth = REAR_WHEEL_WIDTH
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.78f) 0.138f * exp(-((z - FRONT_AXLE_Z) / 0.46f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.78f -> (0.75f - 0.29f * ((z - 0.78f) / (2.14f - 0.78f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.75f + 0.07f * ((-z + 0.78f) / 2.92f).coerceIn(0f, 1f)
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
        z >= 1.58f -> 0.99f - 0.078f * ((z - 1.58f) / 0.56f).coerceIn(0f, 1f)
        z <= -1.52f -> 1.00f - 0.052f * ((-1.52f - z) / 0.62f).coerceIn(0f, 1f)
        z < -0.46f -> 0.99f + 0.015f * ((-0.46f - z) / 1.06f).coerceIn(0f, 1f)
        else -> 0.99f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.78f) / (2.14f - 0.78f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.75f - 0.29f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.35f)
        val crown = (1f - xFrac.pow(1.8f)) * 0.016f
        val base = baseBelt + haunch + crown - 0.018f * u * u
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.78f + (2.14f - 0.78f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.6f) * 0.095f)
            })
        }
        val hwNose = halfWidthAtZ(2.16f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.16f, abs(x), hwNose) - 0.055f, 2.19f - abs(xn).pow(1.6f) * 0.10f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.20f, 0.34f, 0.46f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.7f) * 0.11f
                floatArrayOf(xn * 0.92f, y, 2.19f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.044f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.10f to 0.22f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.22f))
        }
        stations.add(0.32f to 0.21f)
        stations.add(-0.32f to 0.21f)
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
            grid[2].add(floatArrayOf(side * (hw + 0.024f), botY + span * 0.44f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.68f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.024f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = 3)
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
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.28f, -2.12f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.52f, -2.15f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.74f, -2.14f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.82f, -2.06f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.84f, -1.10f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.40f, outZ = -0.92f, creaseRow = 3)
    }
}
