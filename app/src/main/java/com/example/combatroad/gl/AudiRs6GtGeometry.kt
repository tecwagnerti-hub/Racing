package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.Rs6Skin
import kotlin.math.*

/**
 * High-fidelity Audi RS6 Avant GT 3D geometry generator:
 * - Muscular widebody Avant estate silhouette with smooth 6-row flanks & circular arches
 * - Black honeycomb Singleframe grille + black 4-ring Audi emblem front & rear
 * - Crisp angular Matrix LED headlights under clear glass lenses
 * - Iconic Heritage GT red/grey/black diagonal livery & two-piece red/white roof spoiler
 * - Sleek horizontal LED taillights, gloss-black multi-fin diffuser & dual oval RS exhaust tips
 */
object AudiRs6GtGeometry {

    private const val FRONT_AXLE_Z = 1.40f
    private const val REAR_AXLE_Z = -1.36f
    private const val WHEEL_RADIUS = 0.36f
    private const val WHEEL_WIDTH = 0.29f
    private const val WHEEL_TRACK_X = 0.96f
    private const val ROOF_Y = 1.42f

    fun assembleAudiRs6(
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
        val skin = Catalog.getRs6Skin(spec)
        val isHeritage = skin == Rs6Skin.HERITAGE_GT
        val p = spec.primaryHex
        val s = spec.secondaryHex
        val darkTrim = 0xFF10141C.toInt()
        val wheelWellDark = 0xFF070A0F.toInt()
        val grilleDark = 0xFF090D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFE0F2FE.toInt()
        val redTail = 0xFFEF4444.toInt()
        val amber = 0xFFF59E0B.toInt()
        val heritageRed = 0xFFDC2626.toInt()
        val heritageGrey = 0xFF64748B.toInt()
        val heritageBlack = 0xFF111827.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Wagon Underbody + Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.56f, yBottom = 0.24f,
                zRear = -2.14f, yRearTop = 0.86f, zRearTop = -1.78f,
                yBeltMid = 0.86f, zCowl = 0.88f, yCowlTop = 0.84f,
                zFront = 2.12f, yFrontTop = 0.68f, topTaperX = 0.12f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.38f, 0.38f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.66f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Hood + Heritage GT Diagonal Hood Accents
        c.addBody(buildHoodGrid(), p)
        for (side in floatArrayOf(-1f, 1f)) {
            // Subtle power-dome crease along hood
            c.addBody(
                MeshBuilder.createBox(0.024f, 0.014f, 1.02f),
                p, tx = side * 0.38f, ty = 0.785f, tz = 1.48f, rx = 0.12f, ry = side * 0.08f
            )
            if (isHeritage) {
                // Iconic Audi Sport GT diagonal hood slashes (red/grey/black)
                c.addBody(MeshBuilder.createBox(0.09f, 0.014f, 0.76f), heritageBlack, tx = side * 0.62f, ty = 0.785f, tz = 1.38f, rx = 0.13f, ry = side * 0.22f)
                c.addBody(MeshBuilder.createBox(0.08f, 0.014f, 0.68f), heritageGrey, tx = side * 0.72f, ty = 0.775f, tz = 1.42f, rx = 0.13f, ry = side * 0.22f)
                c.addBody(MeshBuilder.createBox(0.08f, 0.014f, 0.56f), heritageRed, tx = side * 0.80f, ty = 0.765f, tz = 1.48f, rx = 0.13f, ry = side * 0.22f)
            }
        }

        // 3. Smooth 6-Row Widebody Avant Flanks, Arches, Rocker Skirts & Heritage Livery!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.068f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.074f), p)

            // Gloss-black side skirt + subtle heritage red blade
            c.addTrim(MeshBuilder.createTaperedBox(0.14f, 0.068f, 1.98f, 0.96f, 0.92f), darkTrim, tx = side * 0.965f, ty = 0.23f, tz = 0.02f)
            if (isHeritage) {
                // Iconic RS6 GT red/grey/black flank stripes matching reference photos!
                c.addBody(MeshBuilder.createBox(0.018f, 0.085f, 1.88f), heritageRed, tx = side * 0.985f, ty = 0.295f, tz = 0.02f)
                // Diagonal mid-door heritage splash behind front arch & ahead of rear arch
                c.addBody(MeshBuilder.createBox(0.018f, 0.082f, 0.42f), heritageBlack, tx = side * 0.992f, ty = 0.36f, tz = -0.34f, rx = -0.58f)
                c.addBody(MeshBuilder.createBox(0.018f, 0.082f, 0.42f), heritageGrey, tx = side * 0.992f, ty = 0.36f, tz = -0.52f, rx = -0.58f)
                c.addBody(MeshBuilder.createBox(0.018f, 0.082f, 0.42f), heritageRed, tx = side * 0.992f, ty = 0.36f, tz = -0.70f, rx = -0.58f)
                // Upper rear quarter stripe sweeping from C-pillar to tailgate
                c.addBody(MeshBuilder.createBox(0.018f, 0.082f, 0.62f), heritageBlack, tx = side * 0.962f, ty = 0.875f, tz = -0.82f, rx = 0.14f)
                c.addBody(MeshBuilder.createBox(0.018f, 0.082f, 0.62f), heritageGrey, tx = side * 0.962f, ty = 0.875f, tz = -1.16f, rx = 0.14f)
                c.addBody(MeshBuilder.createBox(0.018f, 0.082f, 0.80f), heritageRed, tx = side * 0.952f, ty = 0.870f, tz = -1.64f, rx = 0.08f)
            }

            // Door handles & shut-lines
            c.addTrim(MeshBuilder.createBox(0.014f, 0.56f, 0.012f), darkTrim, tx = side * 0.978f, ty = 0.56f, tz = 0.72f)
            c.addTrim(MeshBuilder.createBox(0.014f, 0.56f, 0.012f), darkTrim, tx = side * 0.978f, ty = 0.56f, tz = -0.22f)
            c.addBody(MeshBuilder.createBox(0.024f, 0.030f, 0.16f), p, tx = side * 0.985f, ty = 0.76f, tz = 0.12f)
            c.addBody(MeshBuilder.createBox(0.024f, 0.030f, 0.16f), p, tx = side * 0.985f, ty = 0.78f, tz = -0.68f)

            // Side mirrors (gloss black on Heritage GT, satin silver on standard RS6)
            c.addTrim(MeshBuilder.createBox(0.075f, 0.034f, 0.046f), darkTrim, tx = side * 0.94f, ty = 0.88f, tz = 0.66f, rz = -side * 0.18f)
            c.addBody(MeshBuilder.createTaperedBox(0.175f, 0.082f, 0.11f, 0.80f, 0.76f), if (isHeritage) darkTrim else s, tx = side * 1.03f, ty = 0.91f, tz = 0.64f, ry = side * 0.14f)
        }

        // 4. Long Sculpted Avant Estate Cabin (sweeping D-pillar tailgate!)
        val cabinSpec = CabinSpec(
            zFrontBot = 0.94f, yFrontBot = 0.86f, wFrontBot = 0.80f,
            zFrontTop = 0.34f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.64f,
            zRearBot = -2.06f, yRearBot = 0.88f, wRearBot = 0.76f,
            zRearTop = -1.58f, yRearTop = ROOF_Y - 0.015f, wRearTop = 0.62f,
            midRoofZ = -0.62f, midRoofY = ROOF_Y, midRoofW = 0.64f,
            midBeltZ = -0.58f, midBeltY = 0.87f, midBeltW = 0.81f,
            roofCrownY = 0.022f,
            windshieldCrownZ = 0.038f,
            rearGlassCrownZ = 0.020f,
            aPillarWidthZ = 0.048f,
            bPillarZ = -0.18f, bPillarWidthZ = 0.048f,
            cPillarBotWidthZ = 0.18f, cPillarTopWidthZ = 0.14f,
            roofColor = p, pillarColor = if (isHeritage) heritageBlack else p, bPillarColor = darkTrim, trimColor = darkTrim
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Shark fin antenna
        c.addBody(MeshBuilder.createTaperedBox(0.044f, 0.075f, 0.14f, 0.55f, 0.85f), p, ty = ROOF_Y + 0.042f, tz = -1.24f)
        // Front wipers
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = -0.18f, ty = 0.875f, tz = 0.90f, rz = 0.06f)
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = 0.22f, ty = 0.875f, tz = 0.90f, rz = 0.06f)

        // Sweeping Two-Piece RS6 GT Roof Tailgate Spoiler! (Red/white on Heritage GT!)
        val spoilerMainCol = if (isHeritage) heritageRed else p
        c.addBody(MeshBuilder.createTaperedBox(1.36f, 0.056f, 0.34f, 0.94f, 0.84f), spoilerMainCol, ty = ROOF_Y - 0.01f, tz = -1.80f, rx = -0.10f)
        c.addBody(MeshBuilder.createTaperedBox(1.26f, 0.028f, 0.16f, 0.96f, 0.88f), p, ty = ROOF_Y + 0.025f, tz = -1.94f, rx = -0.06f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(MeshBuilder.createBox(0.045f, 0.12f, 0.28f), spoilerMainCol, tx = side * 0.66f, ty = ROOF_Y - 0.06f, tz = -1.82f, rx = -0.26f)
        }
        // Subtle roof rails on non-Heritage RS6
        if (!isHeritage) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.036f, 0.040f, 1.88f), chrome, tx = side * 0.59f, ty = ROOF_Y + 0.036f, tz = -0.62f)
            }
        }

        // 5. Front Fascia: Black Honeycomb Singleframe Grille, Black 4 Rings, Matrix LED Headlights & Red Splitter!
        c.addBody(buildFrontFasciaPanel(), p)
        // Massive hexagonal Singleframe black honeycomb grille
        c.addTrim(MeshBuilder.createTaperedBox(1.12f, 0.38f, 0.10f, 0.88f, 0.94f), grilleDark, ty = 0.45f, tz = 2.19f)
        // Subtle horizontal honeycomb slats
        for (gy in floatArrayOf(0.32f, 0.42f, 0.52f)) {
            c.addTrim(MeshBuilder.createBox(1.00f, 0.016f, 0.11f), darkTrim, ty = gy, tz = 2.205f)
        }
        // Signature black 4-ring Audi emblem on grille!
        addAudiFourRings(c, if (isHeritage) heritageBlack else chrome, ty = 0.56f, tz = 2.25f)

        // Front chin splitter (iconic red on Heritage GT!)
        val splitterCol = if (isHeritage) heritageRed else darkTrim
        c.addBody(MeshBuilder.createBox(1.94f, 0.046f, 0.24f), splitterCol, ty = 0.215f, tz = 2.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Bold angular corner RS side air intakes
            c.addTrim(MeshBuilder.createTaperedBox(0.34f, 0.22f, 0.12f, 0.84f, 0.92f), grilleDark, tx = side * 0.72f, ty = 0.37f, tz = 2.15f, ry = side * 0.20f)
            c.addTrim(MeshBuilder.createBox(0.032f, 0.24f, 0.12f), darkTrim, tx = side * 0.56f, ty = 0.37f, tz = 2.18f, rz = side * 0.18f)

            // Crisp angular Matrix LED headlights + DRL segments + clear glass lens
            val yaw = side * 0.14f
            c.addTrim(MeshBuilder.createTaperedBox(0.42f, 0.12f, 0.14f, 0.86f, 0.92f), grilleDark, tx = side * 0.67f, ty = 0.655f, tz = 2.12f, ry = yaw)
            c.addHead(MeshBuilder.createBox(0.36f, 0.024f, 0.08f), ledWhite, tx = side * 0.67f, ty = 0.618f, tz = 2.155f, ry = yaw)
            for (di in -1..1) {
                c.addHead(MeshBuilder.createBox(0.068f, 0.048f, 0.075f), 0xFFFFFFFF.toInt(), tx = side * (0.67f + di * 0.095f), ty = 0.665f, tz = 2.155f, ry = yaw)
            }
            c.addClearLens(MeshBuilder.createTaperedBox(0.43f, 0.128f, 0.06f, 0.88f, 0.94f), 0xFFE6F3FF.toInt(), tx = side * 0.67f, ty = 0.655f, tz = 2.19f, ry = yaw)
        }

        // 6. Rear Fascia: Solid Tailgate, Black 4 Rings, Sleek Horizontal LED Taillights, Diffuser & Dual Oval RS Exhausts!
        c.addBody(buildRearTailgatePanel(), p)
        if (isHeritage) {
            // Tailgate diagonal Heritage decal stripe
            c.addBody(MeshBuilder.createBox(0.12f, 0.24f, 0.02f), heritageBlack, tx = 0.34f, ty = 0.70f, tz = -2.205f, rz = -0.32f)
            c.addBody(MeshBuilder.createBox(0.10f, 0.24f, 0.02f), heritageGrey, tx = 0.44f, ty = 0.70f, tz = -2.205f, rz = -0.32f)
            c.addBody(MeshBuilder.createBox(0.10f, 0.24f, 0.02f), heritageRed, tx = 0.54f, ty = 0.70f, tz = -2.205f, rz = -0.32f)
        }
        addAudiFourRings(c, if (isHeritage) heritageBlack else chrome, ty = 0.82f, tz = -2.21f, ry = PI.toFloat())
        // Rear license plate
        c.addTrim(MeshBuilder.createBox(0.48f, 0.15f, 0.04f), darkTrim, ty = 0.64f, tz = -2.21f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.44f, 0.13f),
                ty = 0.64f, tz = -2.238f, ry = PI.toFloat()
            )
        )
        for (side in floatArrayOf(-1f, 1f)) {
            // Sleek angular Audi RS6 horizontal LED taillights
            c.addTrim(MeshBuilder.createTaperedBox(0.50f, 0.14f, 0.09f, 0.88f, 0.94f), grilleDark, tx = side * 0.64f, ty = 0.77f, tz = -2.18f, ry = -side * 0.08f)
            c.addTail(MeshBuilder.createBox(0.44f, 0.032f, 0.06f), redTail, tx = side * 0.64f, ty = 0.74f, tz = -2.215f, ry = -side * 0.08f)
            c.addTail(MeshBuilder.createBox(0.40f, 0.024f, 0.06f), 0xFFFCA5A5.toInt(), tx = side * 0.64f, ty = 0.795f, tz = -2.215f, ry = -side * 0.08f)

            // Huge iconic dual oval RS exhaust tips inside gloss-black rear diffuser!
            c.addTrim(MeshBuilder.createTaperedBox(0.26f, 0.14f, 0.18f, 0.92f, 1.0f), darkTrim, tx = side * 0.58f, ty = 0.285f, tz = -2.20f)
            c.addChrome(MeshBuilder.createTaperedBox(0.23f, 0.115f, 0.18f, 0.92f, 1.0f), if (isHeritage) darkTrim else chrome, tx = side * 0.58f, ty = 0.285f, tz = -2.21f)
            c.addTrim(MeshBuilder.createTaperedBox(0.18f, 0.080f, 0.19f, 0.92f, 1.0f), 0xFF06080C.toInt(), tx = side * 0.58f, ty = 0.285f, tz = -2.218f)
        }
        // Gloss-black multi-fin rear RS diffuser + red vertical center reflector
        c.addTrim(MeshBuilder.createBox(1.82f, 0.22f, 0.18f), darkTrim, ty = 0.26f, tz = -2.14f)
        for (fx in floatArrayOf(-0.34f, -0.14f, 0.14f, 0.34f)) {
            c.addTrim(MeshBuilder.createBox(0.028f, 0.20f, 0.22f), darkTrim, tx = fx, ty = 0.26f, tz = -2.19f)
        }
        c.addTail(MeshBuilder.createBox(0.026f, 0.09f, 0.04f), redTail, tx = 0f, ty = 0.26f, tz = -2.23f)

        val wStyle = if (isHeritage) WheelStyle.OZ_RALLY_WHITE else WheelStyle.TWIN_5_MACHINED
        return CarBlueprint(
            style = CarBodyStyle.WAGON,
            wheelStyle = wStyle,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.80f,
            lengthZ = 4.46f
        )
    }

    private fun addAudiFourRings(c: CarMeshCollector, color: Int, ty: Float, tz: Float, ry: Float = 0f) {
        val offsets = floatArrayOf(-0.105f, -0.035f, 0.035f, 0.105f)
        for (ox in offsets) {
            c.addChrome(MeshBuilder.createTorus(0.036f, 0.008f, 6, 14), color, tx = ox, ty = ty, tz = tz, ry = ry)
        }
    }

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.88f -> 0.86f - 0.17f * ((z - 0.88f) / (2.14f - 0.88f)).coerceIn(0f, 1f)
            else -> 0.86f + 0.04f * ((-z + 0.88f) / 3.06f).coerceIn(0f, 1f)
        }
        val archR = WHEEL_RADIUS + 0.044f
        val dz = abs(z - FRONT_AXLE_Z)
        val archClear = if (dz < archR) WHEEL_RADIUS + sqrt((archR * archR - dz * dz).coerceAtLeast(0f)) + 0.026f else 0f
        return max(base, archClear)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.62f -> 0.96f - 0.068f * ((z - 1.62f) / 0.54f).coerceIn(0f, 1f)
        z <= -1.62f -> 0.96f - 0.048f * ((-1.62f - z) / 0.56f).coerceIn(0f, 1f)
        else -> 0.96f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.88f) / (2.14f - 0.88f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.86f - 0.17f * u
        val crown = (1f - xFrac.pow(1.8f)) * 0.028f
        val base = baseBelt + crown - 0.014f * u * u
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 7
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.88f + (2.14f - 0.88f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.7f) * 0.085f)
            })
        }
        val hwNose = halfWidthAtZ(2.16f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.16f, abs(x), hwNose) - 0.055f, 2.19f - abs(xn).pow(1.7f) * 0.09f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.90f, outZ = 0.42f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.24f, 0.46f, 0.67f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.8f) * 0.11f
                floatArrayOf(xn * 0.90f, y, 2.19f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.044f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.12f to 0.25f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.25f))
        }
        stations.add(0.32f to 0.24f)
        stations.add(-0.32f to 0.24f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.008f)) to (WHEEL_RADIUS + sin(ang) * (archR + 0.008f)).coerceAtLeast(0.25f))
        }
        stations.add(-2.14f to 0.28f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.048f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.006f), botY + span * 0.22f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.024f), botY + span * 0.46f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.70f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.008f), botY + span * 0.89f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.022f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + if (isFront) 0.044f else 0.052f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.26f)
            val oz = cz + cos(ang) * (archR + 0.055f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.055f)).coerceAtLeast(0.26f)
            val hw = halfWidthAtZ(z) + 0.016f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.008f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearTailgatePanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.91f, 0.30f, -2.14f + abs(xn).pow(1.8f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.93f, 0.58f, -2.19f + abs(xn).pow(1.8f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.91f, 0.86f, -2.17f + abs(xn).pow(1.8f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.88f, 0.90f, -2.06f + abs(xn).pow(1.8f) * 0.06f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.25f, outZ = -0.96f, creaseRow = 2)
    }
}
