package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Procedural chamfered low-poly Ford Mustang 1960s Fastback geometry generator:
 * - Sculpted 6-row beveled flanks with rear haunch flare & carved circular wheel arches
 * - Separate wraparound chrome front & rear bumpers with black rubber overriders & front valance
 * - Sloping hood with conformal twin Le Mans racing stripes & recessed honeycomb grille
 * - Fastback roofline via CabinBuilder with flying sail panels & ducktail deck lip
 * - Recessed round halo headlamps behind clear glass lenses & triple-bar Mustang taillights
 */
object Mustang60Geometry {

    private const val FRONT_AXLE_Z = 1.44f
    private const val REAR_AXLE_Z = -1.38f
    private const val WHEEL_RADIUS = 0.38f
    private const val WHEEL_WIDTH = 0.32f
    private const val WHEEL_TRACK_X = 0.99f
    private const val ROOF_Y = 1.28f

    fun assembleMustang60(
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
        val darkTrim = 0xFF11151E.toInt()
        val wheelWellDark = 0xFF06080C.toInt()
        val grilleDark = 0xFF090D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val amber = 0xFFF59E0B.toInt()
        val redTail = 0xFFEF4444.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Underbody Tub & Dark Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.58f, yBottom = 0.27f,
                zRear = -2.16f, yRearTop = 0.78f, zRearTop = -1.78f,
                yBeltMid = 0.82f, zCowl = 0.78f, yCowlTop = 0.83f,
                zFront = 2.16f, yFrontTop = 0.69f, topTaperX = 0.12f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(WHEEL_RADIUS + 0.02f, WHEEL_RADIUS + 0.02f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * (WHEEL_TRACK_X - 0.30f), ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Hood + Conformal Twin Le Mans Racing Stripes
        c.addBody(buildHoodGrid(), p)
        // Subtle center hood power-bulge crease
        c.addBody(MeshBuilder.createTaperedBox(0.46f, 0.024f, 1.06f, 0.76f, 0.94f), p, ty = 0.79f, tz = 1.38f, rx = 0.085f)

        // 3. Chamfered 6-Row Flanks, Carved Circular Wheel Arches, Chrome Trim & Classic Door Coves
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.056f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.068f), p)

            // Rocker chrome strip & lower GT stripe
            c.addChrome(MeshBuilder.createBox(0.022f, 0.026f, 1.88f), chrome, tx = side * 0.965f, ty = 0.285f, tz = 0.02f)
            c.addBody(MeshBuilder.createBox(0.018f, 0.064f, 1.84f), s, tx = side * 0.980f, ty = 0.355f, tz = 0.02f)

            // Sculpted Mustang side cove accent behind front wheel & chrome rear quarter louver slots
            c.addTrim(MeshBuilder.createBox(0.016f, 0.46f, 0.012f), darkTrim, tx = side * 0.988f, ty = 0.56f, tz = 0.62f)
            c.addTrim(MeshBuilder.createBox(0.016f, 0.46f, 0.012f), darkTrim, tx = side * 0.988f, ty = 0.56f, tz = -0.34f)
            c.addChrome(MeshBuilder.createBox(0.024f, 0.024f, 0.14f), chrome, tx = side * 0.996f, ty = 0.73f, tz = -0.22f)
            // Classic triple side cove gills ahead of rear wheel arch
            for (gi in -1..1) {
                c.addTrim(MeshBuilder.createBox(0.020f, 0.16f, 0.022f), darkTrim, tx = side * 0.986f, ty = 0.56f, tz = -0.68f + gi * 0.075f, rx = 0.14f)
            }

            // Round vintage chrome side mirrors
            c.addChrome(MeshBuilder.createBox(0.072f, 0.030f, 0.042f), chrome, tx = side * 0.95f, ty = 0.85f, tz = 0.58f, rz = -side * 0.18f)
            c.addChrome(MeshBuilder.createTaperedBox(0.145f, 0.072f, 0.090f, 0.82f, 0.80f), chrome, tx = side * 1.03f, ty = 0.88f, tz = 0.56f, ry = side * 0.12f)
        }

        // 4. Sloping Fastback Cabin + Swept Sail Panels
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.78f, yFrontBot = 0.84f, wFrontBot = 0.77f,
                zFrontTop = 0.24f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.61f,
                zRearBot = -1.66f, yRearBot = 0.84f, wRearBot = 0.72f,
                zRearTop = -0.58f, yRearTop = ROOF_Y - 0.015f, wRearTop = 0.58f,
                midRoofZ = -0.22f, midRoofY = ROOF_Y, midRoofW = 0.61f,
                midBeltZ = -0.24f, midBeltY = 0.84f, midBeltW = 0.78f,
                roofCrownY = 0.022f,
                windshieldCrownZ = 0.032f,
                rearGlassCrownZ = 0.018f,
                aPillarWidthZ = 0.046f,
                bPillarZ = -0.34f, bPillarWidthZ = 0.034f,
                cPillarBotWidthZ = 0.26f, cPillarTopWidthZ = 0.14f,
                roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = chrome
            ),
            c
        )
        // Twin wipers
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = -0.14f, ty = 0.855f, tz = 0.76f, rz = 0.06f)
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = 0.22f, ty = 0.855f, tz = 0.76f, rz = 0.06f)

        // 5. Rear Deck Panel + Integrated Fastback Ducktail Lip + Conformal Twin Racing Stripes
        c.addBody(buildRearDeckPanel(), p)
        c.addBody(MeshBuilder.createTaperedBox(1.80f, 0.056f, 0.16f, 0.96f, 0.80f), p, ty = 0.835f, tz = -2.14f, rx = -0.22f)
        for (side in floatArrayOf(-1f, 1f)) {
            val sx0 = min(side * 0.12f, side * 0.30f)
            val sx1 = max(side * 0.12f, side * 0.30f)
            val hoodStripe = ArrayList<List<FloatArray>>()
            for (zi in 0..6) {
                val z = 0.80f + (2.18f - 0.80f) * (zi / 6f)
                val hw = halfWidthAtZ(z) - 0.004f
                hoodStripe.add(
                    listOf(
                        floatArrayOf(sx0, hoodSurfaceY(z, abs(sx0), hw) + 0.007f, z),
                        floatArrayOf(sx1, hoodSurfaceY(z, abs(sx1), hw) + 0.007f, z)
                    )
                )
            }
            c.addBody(MeshBuilder.createSmoothGrid(hoodStripe, outX = 0f, outY = 0.98f, outZ = 0.16f), s)
            val roofStripe = listOf(
                listOf(floatArrayOf(sx0, ROOF_Y + 0.022f, 0.22f), floatArrayOf(sx1, ROOF_Y + 0.022f, 0.22f)),
                listOf(floatArrayOf(sx0, ROOF_Y + 0.026f, -0.22f), floatArrayOf(sx1, ROOF_Y + 0.026f, -0.22f)),
                listOf(floatArrayOf(sx0, ROOF_Y + 0.014f, -0.56f), floatArrayOf(sx1, ROOF_Y + 0.014f, -0.56f))
            )
            c.addBody(MeshBuilder.createSmoothGrid(roofStripe, outX = 0f, outY = 1f, outZ = 0f), s)
            val rearStripe = listOf(
                listOf(floatArrayOf(sx0, 0.842f, -1.68f), floatArrayOf(sx1, 0.842f, -1.68f)),
                listOf(floatArrayOf(sx0, 0.798f, -2.18f), floatArrayOf(sx1, 0.798f, -2.18f))
            )
            c.addBody(MeshBuilder.createSmoothGrid(rearStripe, outX = 0f, outY = 0.98f, outZ = -0.18f), s)
        }

        // 6. Front Fascia: Recessed Honeycomb Grille, Chrome Halo Headlights w/ Clear Lenses & Separate Chrome Bumper!
        c.addBody(buildFrontFasciaPanel(), p)
        // Lower front chin valance + separate wraparound chamfered chrome bumper
        c.addBody(MeshBuilder.createTaperedBox(1.80f, 0.12f, 0.16f, 0.94f, 0.90f), p, ty = 0.28f, tz = 2.18f)
        addSeparateChromeBumper(c, chrome, darkTrim, zPos = 2.26f, yPos = 0.39f, isFront = true)
        // Recessed dark Mustang honeycomb grille + chrome coral surround & pony center bar
        c.addTrim(MeshBuilder.createTaperedBox(1.06f, 0.22f, 0.08f, 0.92f, 0.96f), grilleDark, ty = 0.58f, tz = 2.21f)
        c.addChrome(MeshBuilder.createBox(1.10f, 0.024f, 0.09f), chrome, ty = 0.69f, tz = 2.218f)
        c.addChrome(MeshBuilder.createBox(1.10f, 0.024f, 0.09f), chrome, ty = 0.47f, tz = 2.218f)
        c.addChrome(MeshBuilder.createBox(0.32f, 0.028f, 0.09f), chrome, ty = 0.58f, tz = 2.23f)
        // Front license plate
        c.addTrim(MeshBuilder.createBox(0.40f, 0.125f, 0.03f), darkTrim, ty = 0.31f, tz = 2.29f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.36f, 0.11f), ty = 0.31f, tz = 2.31f))
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createTaperedBox(0.29f, 0.20f, 0.08f, 0.90f, 0.94f), grilleDark, tx = side * 0.72f, ty = 0.585f, tz = 2.205f, ry = side * 0.06f)
            c.addChrome(MeshBuilder.createTorus(0.082f, 0.014f, 8, 16), chrome, tx = side * 0.72f, ty = 0.595f, tz = 2.238f, ry = side * 0.06f)
            c.addHead(MeshBuilder.createTorus(0.070f, 0.009f, 6, 14), 0xFFFFFBEB.toInt(), tx = side * 0.72f, ty = 0.595f, tz = 2.245f, ry = side * 0.06f)
            c.addHead(MeshBuilder.createCylinder(0.044f, 0.044f, 0.032f, 12), 0xFFFFFFFF.toInt(), tx = side * 0.72f, ty = 0.595f, tz = 2.238f, rx = PI.toFloat() * 0.5f, ry = side * 0.06f)
            c.addAmber(MeshBuilder.createBox(0.14f, 0.028f, 0.03f), amber, tx = side * 0.72f, ty = 0.515f, tz = 2.24f, ry = side * 0.06f)
            c.addClearLens(MeshBuilder.createBox(0.27f, 0.185f, 0.026f), 0xFFE6F3FF.toInt(), tx = side * 0.72f, ty = 0.585f, tz = 2.258f, ry = side * 0.06f)
        }

        // 7. Rear Fascia: Iconic Triple-Bar Taillights, Separate Chrome Bumper & Dual Exhausts!
        c.addTrim(MeshBuilder.createBox(1.82f, 0.24f, 0.06f), grilleDark, ty = 0.62f, tz = -2.19f)
        addSeparateChromeBumper(c, chrome, darkTrim, zPos = -2.25f, yPos = 0.39f, isFront = false)
        for (side in floatArrayOf(-1f, 1f)) {
            for (bar in -1..1) {
                c.addChrome(MeshBuilder.createBox(0.105f, 0.19f, 0.06f), chrome, tx = side * (0.64f + bar * 0.13f), ty = 0.62f, tz = -2.20f)
                c.addTail(MeshBuilder.createBox(0.072f, 0.155f, 0.05f), redTail, tx = side * (0.64f + bar * 0.13f), ty = 0.62f, tz = -2.225f)
            }
            // Dual chrome exhaust pipes beneath rear valance
            c.addChrome(MeshBuilder.createCylinder(0.040f, 0.040f, 0.22f, 12), chrome, tx = side * 0.56f, ty = 0.26f, tz = -2.23f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.028f, 0.028f, 0.235f, 10), 0xFF06080C.toInt(), tx = side * 0.56f, ty = 0.26f, tz = -2.235f, rx = PI.toFloat() * 0.5f)
        }
        // Classic centered Mustang gas cap badge & rear plate
        c.addChrome(MeshBuilder.createCylinder(0.068f, 0.068f, 0.04f, 14), chrome, ty = 0.62f, tz = -2.215f, rx = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createBox(0.42f, 0.13f, 0.03f), darkTrim, ty = 0.49f, tz = -2.22f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.38f, 0.115f), ty = 0.49f, tz = -2.242f, ry = PI.toFloat()))

        return CarBlueprint(
            style = CarBodyStyle.MUSTANG60,
            wheelStyle = WheelStyle.DEEP_DISH,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.82f,
            lengthZ = 4.46f
        )
    }

    private fun addSeparateChromeBumper(c: CarMeshCollector, chrome: Int, darkTrim: Int, zPos: Float, yPos: Float, isFront: Boolean) {
        val dir = if (isFront) 1f else -1f
        // Main chamfered center blade
        c.addChrome(MeshBuilder.createTaperedBox(1.94f, 0.105f, 0.14f, 0.96f, 0.90f), chrome, ty = yPos, tz = zPos)
        for (side in floatArrayOf(-1f, 1f)) {
            // Swept corner wraparounds hugging the fenders
            c.addChrome(MeshBuilder.createTaperedBox(0.14f, 0.098f, 0.24f, 0.92f, 0.86f), chrome, tx = side * 0.94f, ty = yPos, tz = zPos - dir * 0.12f, ry = side * dir * 0.12f)
            // Classic bumperette overriders
            c.addChrome(MeshBuilder.createBox(0.068f, 0.165f, 0.10f), chrome, tx = side * 0.44f, ty = yPos, tz = zPos + dir * 0.055f)
            c.addTrim(MeshBuilder.createBox(0.050f, 0.14f, 0.04f), darkTrim, tx = side * 0.44f, ty = yPos, tz = zPos + dir * 0.105f)
        }
    }

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.78f -> 0.84f - 0.13f * ((z - 0.78f) / (2.18f - 0.78f)).coerceIn(0f, 1f)
            else -> 0.84f - 0.04f * ((-z + 0.78f) / 2.98f).coerceIn(0f, 1f)
        }
        val frontArchR = WHEEL_RADIUS + 0.044f
        val dzF = abs(z - FRONT_AXLE_Z)
        val frontClear = if (dzF < frontArchR) WHEEL_RADIUS + sqrt((frontArchR * frontArchR - dzF * dzF).coerceAtLeast(0f)) + 0.026f else 0f
        val rearArchR = WHEEL_RADIUS + 0.052f
        val dzR = abs(z - REAR_AXLE_Z)
        val rearClear = if (dzR < rearArchR) WHEEL_RADIUS + sqrt((rearArchR * rearArchR - dzR * dzR).coerceAtLeast(0f)) + 0.026f else 0f
        return max(base, max(frontClear, rearClear))
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.66f -> 0.97f - 0.054f * ((z - 1.66f) / 0.54f).coerceIn(0f, 1f)
        z <= -1.66f -> 0.97f - 0.052f * ((-1.66f - z) / 0.54f).coerceIn(0f, 1f)
        z < -0.50f -> 0.97f + 0.014f * ((-0.50f - z) / 1.16f).coerceIn(0f, 1f)
        else -> 0.97f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.78f) / (2.18f - 0.78f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.84f - 0.13f * u
        val crown = (1f - xFrac.pow(1.8f)) * 0.026f
        val base = baseBelt + crown
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 7
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.78f + (2.18f - 0.78f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.8f) * 0.05f)
            })
        }
        val hwNose = halfWidthAtZ(2.20f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.20f, abs(x), hwNose) - 0.045f, 2.22f - abs(xn).pow(1.8f) * 0.05f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.94f, outZ = 0.30f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.30f, 0.52f, 0.70f)
        val grid = ys.map { y ->
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, y, 2.20f - abs(xn).pow(1.8f) * 0.05f) }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.044f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.18f to 0.30f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.28f))
        }
        stations.add(0.32f to 0.27f)
        stations.add(-0.32f to 0.27f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.008f)) to (WHEEL_RADIUS + sin(ang) * (archR + 0.008f)).coerceAtLeast(0.28f))
        }
        stations.add(-2.18f to 0.32f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.050f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.006f), botY + span * 0.22f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.026f), botY + span * 0.46f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.030f), botY + span * 0.70f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.008f), botY + span * 0.89f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.024f), beltY, z))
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
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.28f)
            val oz = cz + cos(ang) * (archR + 0.052f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.052f)).coerceAtLeast(0.28f)
            val hw = halfWidthAtZ(z) + 0.015f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.008f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearDeckPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.32f, -2.18f + abs(xn).pow(1.8f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.58f, -2.20f + abs(xn).pow(1.8f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.93f, 0.78f, -2.18f + abs(xn).pow(1.8f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.91f, 0.84f, -1.66f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.38f, outZ = -0.92f, creaseRow = 2)
    }
}
