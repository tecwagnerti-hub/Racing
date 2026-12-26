package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Procedural chamfered low-poly classic station wagon geometry generator (Fiat Elba / VW Variant):
 * - Chamfered 6-row flanks with crisp period shoulder line & carved circular wheel arches
 * - Separate wraparound front & rear bumpers with lower valances & corner return wraps
 * - Estate cabin via CabinBuilder with dark roof rails, D-pillars & solid tailgate
 * - Model-authentic recessed headlamps behind clear glass lenses & framed horizontal taillights
 */
object ClassicWagonGeometry {

    private const val FRONT_AXLE_Z = 1.38f
    private const val REAR_AXLE_Z = -1.36f
    private const val WHEEL_RADIUS = 0.35f
    private const val WHEEL_WIDTH = 0.28f
    private const val WHEEL_TRACK_X = 0.94f
    private const val ROOF_Y = 1.42f

    fun assembleClassicWagon(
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
        val isVariant = spec.bodyStyle == CarBodyStyle.VARIANT
        val p = spec.primaryHex
        val darkTrim = 0xFF141820.toInt()
        val wheelWellDark = 0xFF070A0F.toInt()
        val grilleDark = 0xFF090D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val amber = 0xFFF59E0B.toInt()
        val redTail = 0xFFEF4444.toInt()
        val bumperCol = if (isVariant) chrome else darkTrim

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Wagon Underbody & Dark Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.50f, yBottom = 0.26f,
                zRear = -2.12f, yRearTop = 0.84f, zRearTop = -1.78f,
                yBeltMid = 0.85f, zCowl = 0.88f, yCowlTop = 0.84f,
                zFront = 2.10f, yFrontTop = 0.69f, topTaperX = 0.10f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(WHEEL_RADIUS + 0.02f, WHEEL_RADIUS + 0.02f, 0.17f, 14),
                    wheelWellDark,
                    tx = side * (WHEEL_TRACK_X - 0.28f), ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Beveled Hood Panel with Subtle Period Power Crease
        c.addBody(buildHoodGrid(isVariant), p)
        if (isVariant) {
            c.addChrome(MeshBuilder.createBox(0.024f, 0.012f, 1.06f), chrome, tx = 0f, ty = 0.79f, tz = 1.48f, rx = 0.11f)
        } else {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.18f, 0.014f, 0.08f), darkTrim, tx = side * 0.36f, ty = 0.83f, tz = 1.06f)
            }
        }

        // 3. Chamfered 6-Row Flanks, Carved Wheel Arches, Rub Strips & Side Mirrors
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side, isVariant), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.044f), if (isVariant) p else darkTrim)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.048f), if (isVariant) p else darkTrim)

            // Period side protective rub strip & door handles
            c.addTrim(MeshBuilder.createBox(0.020f, 0.044f, 1.94f), if (isVariant) chrome else darkTrim, tx = side * 0.945f, ty = 0.48f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.014f, 0.54f, 0.012f), darkTrim, tx = side * 0.950f, ty = 0.56f, tz = 0.68f)
            c.addTrim(MeshBuilder.createBox(0.014f, 0.54f, 0.012f), darkTrim, tx = side * 0.950f, ty = 0.56f, tz = -0.22f)
            c.addTrim(MeshBuilder.createBox(0.024f, 0.026f, 0.14f), if (isVariant) chrome else darkTrim, tx = side * 0.958f, ty = 0.74f, tz = 0.08f)
            c.addTrim(MeshBuilder.createBox(0.024f, 0.026f, 0.14f), if (isVariant) chrome else darkTrim, tx = side * 0.958f, ty = 0.75f, tz = -0.68f)

            // Classic side mirrors
            c.addTrim(MeshBuilder.createBox(0.072f, 0.030f, 0.040f), darkTrim, tx = side * 0.91f, ty = 0.87f, tz = 0.62f, rz = -side * 0.18f)
            c.addTrim(MeshBuilder.createTaperedBox(0.15f, 0.078f, 0.095f, 0.82f, 0.80f), if (isVariant) chrome else darkTrim, tx = side * 1.00f, ty = 0.90f, tz = 0.60f, ry = side * 0.10f)
        }

        // 4. Full Estate Cabin + Roof Rails
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.92f, yFrontBot = 0.855f, wFrontBot = 0.78f,
                zFrontTop = 0.34f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.64f,
                zRearBot = -2.06f, yRearBot = 0.87f, wRearBot = 0.74f,
                zRearTop = -1.78f, yRearTop = ROOF_Y - 0.015f, wRearTop = 0.62f,
                midRoofZ = -0.72f, midRoofY = ROOF_Y, midRoofW = 0.63f,
                midBeltZ = -0.62f, midBeltY = 0.86f, midBeltW = 0.79f,
                roofCrownY = 0.018f,
                windshieldCrownZ = 0.028f,
                rearGlassCrownZ = 0.014f,
                aPillarWidthZ = 0.046f,
                bPillarZ = -0.18f, bPillarWidthZ = 0.044f,
                cPillarBotWidthZ = 0.16f, cPillarTopWidthZ = 0.13f,
                roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = if (isVariant) chrome else darkTrim
            ),
            c
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.036f, 0.042f, 1.88f), if (isVariant) chrome else darkTrim, tx = side * 0.57f, ty = ROOF_Y + 0.036f, tz = -0.72f)
        }
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = -0.16f, ty = 0.87f, tz = 0.89f, rz = 0.06f)
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = 0.20f, ty = 0.87f, tz = 0.89f, rz = 0.06f)

        // 5. Front Fascia: Separate Wraparound Bumper, Grille, Badges & Clear-Lens Headlamps
        c.addBody(buildFrontFasciaPanel(), p)
        addSeparateWraparoundBumper(c, bumperCol, darkTrim, zPos = 2.19f, yPos = 0.36f, isFront = true)
        c.addTrim(MeshBuilder.createBox(0.92f, 0.17f, 0.07f), grilleDark, ty = 0.57f, tz = 2.14f)
        if (isVariant) {
            for (gy in floatArrayOf(0.53f, 0.61f)) {
                c.addChrome(MeshBuilder.createBox(0.88f, 0.016f, 0.078f), chrome, ty = gy, tz = 2.145f)
            }
            // Iconic VW chrome nose badge
            c.addChrome(MeshBuilder.createTorus(0.062f, 0.010f, 6, 14), chrome, ty = 0.57f, tz = 2.19f)
            c.addChrome(MeshBuilder.createBox(0.056f, 0.012f, 0.018f), chrome, ty = 0.57f, tz = 2.19f, rz = 0.85f)
            c.addChrome(MeshBuilder.createBox(0.056f, 0.012f, 0.018f), chrome, ty = 0.57f, tz = 2.19f, rz = -0.85f)
            // Boxer air-cooling louvers on rear quarter behind C-pillar!
            for (side in floatArrayOf(-1f, 1f)) {
                for (lv in 0..4) {
                    c.addTrim(MeshBuilder.createBox(0.024f, 0.16f, 0.022f), grilleDark, tx = side * 0.935f, ty = 0.72f, tz = -1.62f - lv * 0.055f)
                }
            }
        } else {
            // Fiat Elba iconic slanted 5-bar chrome emblem (Uno wagon lineage!)
            for (b in -2..2) {
                c.addChrome(MeshBuilder.createBox(0.024f, 0.105f, 0.024f), chrome, tx = b * 0.050f, ty = 0.57f, tz = 2.182f, rz = 0.32f)
            }
            // Classic Fiat red bumper accent strip
            c.addTrim(MeshBuilder.createBox(1.86f, 0.024f, 0.04f), 0xFFDC2626.toInt(), ty = 0.36f, tz = 2.265f)
        }
        // Front license plate
        c.addTrim(MeshBuilder.createBox(0.40f, 0.125f, 0.03f), darkTrim, ty = 0.36f, tz = 2.26f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.36f, 0.11f), ty = 0.36f, tz = 2.28f))
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = if (isVariant) side * 0.04f else side * 0.06f
            c.addTrim(MeshBuilder.createBox(0.36f, 0.16f, 0.075f), grilleDark, tx = side * 0.64f, ty = 0.58f, tz = 2.14f, ry = yaw)
            if (isVariant) {
                for (hx in floatArrayOf(0.55f, 0.72f)) {
                    c.addChrome(MeshBuilder.createTorus(0.056f, 0.009f, 6, 12), chrome, tx = side * hx, ty = 0.58f, tz = 2.17f, ry = yaw)
                    c.addHead(MeshBuilder.createCylinder(0.042f, 0.042f, 0.03f, 12), 0xFFFFFBEB.toInt(), tx = side * hx, ty = 0.58f, tz = 2.165f, rx = PI.toFloat() * 0.5f, ry = yaw)
                }
            } else {
                c.addHead(MeshBuilder.createBox(0.24f, 0.12f, 0.05f), 0xFFFFFBEB.toInt(), tx = side * 0.60f, ty = 0.58f, tz = 2.165f, ry = yaw)
                c.addAmber(MeshBuilder.createBox(0.08f, 0.12f, 0.05f), amber, tx = side * 0.77f, ty = 0.58f, tz = 2.16f, ry = yaw)
            }
            c.addClearLens(MeshBuilder.createBox(0.35f, 0.148f, 0.024f), 0xFFE6F3FF.toInt(), tx = side * 0.64f, ty = 0.58f, tz = 2.186f, ry = yaw)
        }

        // 6. Rear Fascia: Solid Tailgate, Model-Authentic Taillights, Wraparound Bumper & Exhaust
        c.addBody(buildRearTailgatePanel(), p)
        addSeparateWraparoundBumper(c, bumperCol, darkTrim, zPos = -2.18f, yPos = 0.36f, isFront = false)
        for (side in floatArrayOf(-1f, 1f)) {
            if (isVariant) {
                // Wide horizontal ribbed VW Variant taillights
                c.addTrim(MeshBuilder.createBox(0.46f, 0.16f, 0.07f), grilleDark, tx = side * 0.60f, ty = 0.64f, tz = -2.15f, ry = -side * 0.04f)
                c.addTail(MeshBuilder.createBox(0.28f, 0.12f, 0.055f), redTail, tx = side * 0.55f, ty = 0.64f, tz = -2.175f, ry = -side * 0.04f)
                c.addAmber(MeshBuilder.createBox(0.11f, 0.12f, 0.055f), amber, tx = side * 0.76f, ty = 0.64f, tz = -2.17f, ry = -side * 0.04f)
            } else {
                // Tall vertical Fiat Elba ribbed estate taillights framing tailgate
                c.addTrim(MeshBuilder.createBox(0.18f, 0.38f, 0.07f), grilleDark, tx = side * 0.76f, ty = 0.68f, tz = -2.15f, ry = -side * 0.06f)
                c.addTail(MeshBuilder.createBox(0.14f, 0.24f, 0.055f), redTail, tx = side * 0.76f, ty = 0.65f, tz = -2.175f, ry = -side * 0.06f)
                c.addAmber(MeshBuilder.createBox(0.14f, 0.09f, 0.055f), amber, tx = side * 0.76f, ty = 0.81f, tz = -2.175f, ry = -side * 0.06f)
            }
        }
        // Single chrome exhaust tip (twin pea-shooters for Variant!)
        if (isVariant) {
            for (ex in floatArrayOf(-0.34f, 0.34f)) {
                c.addChrome(MeshBuilder.createCylinder(0.032f, 0.032f, 0.20f, 10), chrome, tx = ex, ty = 0.25f, tz = -2.19f, rx = PI.toFloat() * 0.5f)
            }
        } else {
            c.addChrome(MeshBuilder.createCylinder(0.036f, 0.036f, 0.20f, 10), chrome, tx = -0.52f, ty = 0.25f, tz = -2.18f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.026f, 0.026f, 0.215f, 8), 0xFF06080C.toInt(), tx = -0.52f, ty = 0.25f, tz = -2.185f, rx = PI.toFloat() * 0.5f)
        }
        // Rear license plate
        c.addTrim(MeshBuilder.createBox(0.42f, 0.135f, 0.03f), darkTrim, ty = 0.58f, tz = -2.17f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.38f, 0.115f), ty = 0.58f, tz = -2.192f, ry = PI.toFloat()))

        return CarBlueprint(
            style = spec.bodyStyle,
            wheelStyle = if (isVariant) WheelStyle.BBS_GOLD_MESH else WheelStyle.RACING_ALLOY,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.82f,
            lengthZ = 4.38f
        )
    }

    private fun addSeparateWraparoundBumper(c: CarMeshCollector, col: Int, darkTrim: Int, zPos: Float, yPos: Float, isFront: Boolean) {
        val dir = if (isFront) 1f else -1f
        c.addTrim(MeshBuilder.createTaperedBox(1.88f, 0.13f, 0.15f, 0.94f, 0.88f), col, ty = yPos, tz = zPos)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createTaperedBox(0.14f, 0.12f, 0.26f, 0.92f, 0.88f), col, tx = side * 0.90f, ty = yPos, tz = zPos - dir * 0.12f, ry = side * dir * 0.08f)
            c.addTrim(MeshBuilder.createBox(0.06f, 0.125f, 0.04f), darkTrim, tx = side * 0.50f, ty = yPos, tz = zPos + dir * 0.08f)
        }
    }

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.88f -> 0.85f - 0.14f * ((z - 0.88f) / (2.14f - 0.88f)).coerceIn(0f, 1f)
            else -> 0.85f + 0.02f * ((-z + 0.88f) / 3.02f).coerceIn(0f, 1f)
        }
        val archR = WHEEL_RADIUS + 0.042f
        val dz = abs(z - FRONT_AXLE_Z)
        val archClear = if (dz < archR) WHEEL_RADIUS + sqrt((archR * archR - dz * dz).coerceAtLeast(0f)) + 0.024f else 0f
        return max(base, archClear)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.62f -> 0.93f - 0.052f * ((z - 1.62f) / 0.52f).coerceIn(0f, 1f)
        z <= -1.62f -> 0.93f - 0.042f * ((-1.62f - z) / 0.52f).coerceIn(0f, 1f)
        else -> 0.93f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float, isVariant: Boolean): Float {
        val u = ((z - 0.88f) / (2.14f - 0.88f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.85f - 0.14f * u
        val crown = (1f - xFrac.pow(1.8f)) * if (isVariant) 0.026f else 0.014f
        val base = baseBelt + crown
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(isVariant: Boolean): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 6
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.88f + (2.14f - 0.88f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw, isVariant), z - abs(xn).pow(1.8f) * 0.045f)
            })
        }
        val hwNose = halfWidthAtZ(2.15f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.15f, abs(x), hwNose, isVariant) - 0.04f, 2.16f - abs(xn).pow(1.8f) * 0.045f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.92f, outZ = 0.36f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.28f, 0.50f, 0.69f)
        val grid = ys.map { y ->
            xsNorm.map { xn -> floatArrayOf(xn * 0.89f, y, 2.14f - abs(xn).pow(1.8f) * 0.045f) }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float, isVariant: Boolean): MeshData {
        val archR = WHEEL_RADIUS + 0.042f
        val bulge = if (isVariant) 0.024f else 0.014f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.12f to 0.28f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.26f))
        }
        stations.add(0.32f to 0.26f)
        stations.add(-0.32f to 0.26f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.006f)) to (WHEEL_RADIUS + sin(ang) * (archR + 0.006f)).coerceAtLeast(0.26f))
        }
        stations.add(-2.12f to 0.28f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.040f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.004f), botY + span * 0.22f, z))
            grid[2].add(floatArrayOf(side * (hw + bulge), botY + span * 0.48f, z))
            grid[3].add(floatArrayOf(side * (hw + bulge * 1.1f), botY + span * 0.72f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.004f), botY + span * 0.90f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.022f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + if (isFront) 0.042f else 0.048f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.26f)
            val oz = cz + cos(ang) * (archR + 0.048f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.048f)).coerceAtLeast(0.26f)
            val hw = halfWidthAtZ(z) + 0.014f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.008f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearTailgatePanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.89f, 0.30f, -2.12f + abs(xn).pow(1.8f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.91f, 0.58f, -2.15f + abs(xn).pow(1.8f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.85f, -2.13f + abs(xn).pow(1.8f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.87f, 0.87f, -2.06f + abs(xn).pow(1.8f) * 0.03f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.25f, outZ = -0.96f, creaseRow = 2)
    }
}
