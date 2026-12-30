package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Porsche geometry generators:
 * 1) Porsche 911 GT3 / GTS (992) matching user reference photos (images 12 & 13):
 *    - Smooth iconic fastback coupe silhouette, sloping frunk hood & raised rounded fender haunches
 *    - Authentic angled-oval 4-point matrix LED headlights under crystal-clear glass covers
 *    - Aggressive multi-slat lower front bumper intakes, swan-neck rear wing
 *    - Full-width glowing red LED rear lightbar & dual large center-exit round chrome exhausts
 * 2) Porsche 919 Hybrid LMP1 Prototype ("hyperion-x"):
 *    - Le Mans sculpted pontoon fenders, vertical 4-LED matrix headlamp pods w/ clear covers
 *    - Teardrop endurance cockpit canopy, towering dorsal shark fin, full-width LMP1 wing & lightbar
 */
object PorscheGeometry {

    fun assemblePorsche911(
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
        val frontAxleZ = 1.32f
        val rearAxleZ = -1.28f
        val wheelR = 0.365f
        val trackX = 0.96f
        val roofY = 1.28f

        val p = spec.primaryHex
        val s = spec.secondaryHex
        val darkTrim = 0xFF11151D.toInt()
        val wheelWellDark = 0xFF070A0F.toInt()
        val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFF0F9FF.toInt()
        val redTail = 0xFFEF4444.toInt()
        val amber = 0xFFF59E0B.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        fun archBump(z: Float): Float =
            if (z >= 0.72f) 0.118f * exp(-((z - frontAxleZ) / 0.40f).pow(2f)) else 0f

        fun beltY(z: Float): Float = when {
            z >= 0.72f -> (0.81f - 0.25f * ((z - 0.72f) / (2.06f - 0.72f)).coerceIn(0f, 1f)) + archBump(z)
            else -> 0.81f + 0.09f * ((-z + 0.72f) / 2.86f).coerceIn(0f, 1f)
        }

        fun hwAtZ(z: Float): Float = when {
            z >= 1.56f -> 0.96f - 0.068f * ((z - 1.56f) / 0.56f).coerceIn(0f, 1f)
            z <= -1.52f -> 0.98f - 0.048f * ((-1.52f - z) / 0.62f).coerceIn(0f, 1f)
            z < -0.44f -> 0.96f + 0.025f * ((-0.44f - z) / 1.08f).coerceIn(0f, 1f)
            else -> 0.96f
        }

        // Underbody + wheelhouse arch liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.56f, yBottom = 0.22f,
                zRear = -2.06f, yRearTop = 0.82f, zRearTop = -1.62f,
                yBeltMid = 0.80f, zCowl = 0.72f, yCowlTop = 0.79f,
                zFront = 2.02f, yFrontTop = 0.52f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(frontAxleZ, rearAxleZ)) {
                c.addTrim(MeshBuilder.createCylinder(0.38f, 0.38f, 0.18f, 14), wheelWellDark, tx = side * 0.66f, ty = wheelR, tz = wz, rz = PI.toFloat() * 0.5f)
            }
        }

        // Iconic sloping Porsche 992 frunk hood (lower in center between raised rounded fender haunches!)
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val hoodGrid = ArrayList<List<FloatArray>>()
        for (zi in 0..9) {
            val z = 0.72f + (2.06f - 0.72f) * (zi / 9f)
            val hw = hwAtZ(z) - 0.004f
            val u = (zi / 9f)
            val baseB = 0.81f - 0.25f * u
            val ab = archBump(z)
            hoodGrid.add(xsNorm.map { xn ->
                val x = xn * hw
                val xf = abs(xn)
                val y = baseB + ab * xf.pow(1.25f) + (1f - xf.pow(1.8f)) * 0.018f - 0.025f * u * u
                floatArrayOf(x, y, z - xf.pow(1.6f) * 0.085f)
            })
        }
        val hwNose = hwAtZ(2.08f) - 0.004f
        hoodGrid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, 0.51f + archBump(2.08f) * abs(xn).pow(1.25f), 2.11f - abs(xn).pow(1.6f) * 0.095f)
        })
        c.addBody(MeshBuilder.createSmoothGrid(hoodGrid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = 9), p)

        // Smooth 6-row sculpted sides with circular wheel arches & rounded haunches
        val archR = wheelR + 0.045f
        for (side in floatArrayOf(-1f, 1f)) {
            val stations = ArrayList<Pair<Float, Float>>()
            stations.add(2.06f to 0.23f)
            for (k in 0..10) {
                val ang = PI.toFloat() * (k / 10f)
                stations.add((frontAxleZ + cos(ang) * archR) to (wheelR + sin(ang) * archR).coerceAtLeast(0.22f))
            }
            stations.add(0.26f to 0.21f)
            stations.add(-0.26f to 0.21f)
            for (k in 0..10) {
                val ang = PI.toFloat() * (k / 10f)
                stations.add((rearAxleZ + cos(ang) * (archR + 0.012f)) to (wheelR + sin(ang) * (archR + 0.012f)).coerceAtLeast(0.22f))
            }
            stations.add(-2.10f to 0.27f)
            val ordered = stations.sortedByDescending { it.first }
            val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
            for ((z, botYRaw) in ordered) {
                val by = beltY(z)
                val botY = botYRaw.coerceAtMost(by - 0.025f)
                val hw = hwAtZ(z)
                val span = (by - botY).coerceAtLeast(0.025f)
                grid[0].add(floatArrayOf(side * (hw - 0.052f), botY, z))
                grid[1].add(floatArrayOf(side * (hw - 0.008f), botY + span * 0.20f, z))
                grid[2].add(floatArrayOf(side * (hw + 0.024f), botY + span * 0.44f, z))
                grid[3].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.68f, z))
                grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
                grid[5].add(floatArrayOf(side * (hw - 0.022f), by, z))
            }
            c.addBody(MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1), p)

            // Smooth 13-point arch lips
            for (isFront in listOf(true, false)) {
                val cz = if (isFront) frontAxleZ else rearAxleZ
                val ar = wheelR + if (isFront) 0.045f else 0.057f
                val lg = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
                for (k in 0..12) {
                    val ang = PI.toFloat() * (k / 12f)
                    val lz = cz + cos(ang) * ar
                    val ly = (wheelR + sin(ang) * ar).coerceAtLeast(0.23f)
                    val oz = cz + cos(ang) * (ar + 0.054f)
                    val oy = (wheelR + sin(ang) * (ar + 0.054f)).coerceAtLeast(0.23f)
                    val hw = hwAtZ(lz) + 0.016f
                    lg[0].add(floatArrayOf(side * hw, ly, lz))
                    lg[1].add(floatArrayOf(side * (hw + if (isFront) 0.062f else 0.075f), (ly + oy) * 0.5f, (lz + oz) * 0.5f))
                    lg[2].add(floatArrayOf(side * (hw + 0.010f), oy, oz))
                }
                c.addBody(MeshBuilder.createSmoothGrid(lg, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1), p)
            }

            // Crisp rocker skirt, recessed door handle & mirrors w/ reflective glass face
            c.addTrim(MeshBuilder.createBox(0.11f, 0.052f, 1.82f), darkTrim, tx = side * 0.96f, ty = 0.195f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.042f, 0.155f), 0xFF090C11.toInt(), tx = side * 0.966f, ty = 0.72f, tz = -0.22f)
            c.addBody(MeshBuilder.createTaperedBox(0.026f, 0.024f, 0.135f, 0.86f, 0.90f), p, tx = side * 0.978f, ty = 0.72f, tz = -0.22f)
            c.addTrim(MeshBuilder.createTaperedBox(0.055f, 0.055f, 0.050f, 0.78f, 0.86f), darkTrim, tx = side * 0.91f, ty = 0.84f, tz = 0.46f, rz = -side * 0.22f)
            c.addBody(MeshBuilder.createTaperedBox(0.175f, 0.088f, 0.12f, 0.80f, 0.78f), p, tx = side * 1.005f, ty = 0.875f, tz = 0.44f, ry = side * 0.12f)
            c.addChrome(MeshBuilder.createBox(0.132f, 0.058f, 0.010f), 0xFF9FB4CC.toInt(), tx = side * 1.005f, ty = 0.877f, tz = 0.382f, ry = side * 0.12f)
        }

        // Iconic smooth curving Porsche 992 fastback cabin + black sunroof glass! (images 12 & 13)
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.76f, yFrontBot = 0.81f, wFrontBot = 0.76f,
                zFrontTop = 0.08f, yFrontTop = roofY - 0.02f, wFrontTop = 0.60f,
                zRearBot = -1.58f, yRearBot = 0.90f, wRearBot = 0.74f,
                zRearTop = -0.78f, yRearTop = roofY - 0.05f, wRearTop = 0.56f,
                midRoofZ = -0.26f, midRoofY = roofY, midRoofW = 0.60f,
                midBeltZ = -0.22f, midBeltY = 0.855f, midBeltW = 0.78f,
                roofCrownY = 0.026f, windshieldCrownZ = 0.036f, rearGlassCrownZ = 0.032f,
                aPillarWidthZ = 0.050f, bPillarZ = -0.32f, bPillarWidthZ = 0.048f,
                cPillarBotWidthZ = 0.14f, cPillarTopWidthZ = 0.11f,
                roofColor = darkTrim, pillarColor = p, bPillarColor = darkTrim, trimColor = darkTrim
            ),
            c
        )

        // Front Fascia + Iconic 992 Vertical-Slat Air Intakes + Angled-Oval 4-Point Matrix LED Headlights! (image 12)
        val fxNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(0.21f, 0.36f, 0.52f).map { y -> fxNorm.map { xn -> floatArrayOf(xn * 0.90f, y, 2.11f - abs(xn).pow(1.7f) * 0.11f) } },
                outX = 0f, outY = 0.05f, outZ = 1f
            ), p
        )
        c.addTrim(MeshBuilder.createBox(1.86f, 0.045f, 0.24f), darkTrim, ty = 0.195f, tz = 2.08f)
        c.addTrim(MeshBuilder.createBox(1.66f, 0.18f, 0.10f), grilleDark, ty = 0.31f, tz = 2.10f)
        // Signature 992 GTS vertical active aero shutter vanes inside front intakes (image 12!)
        for (vx in floatArrayOf(-0.74f, -0.62f, -0.50f, 0.50f, 0.62f, 0.74f)) {
            c.addTrim(MeshBuilder.createBox(0.022f, 0.17f, 0.12f), 0xFF1F2735.toInt(), tx = vx, ty = 0.31f, tz = 2.125f)
        }
        c.addTrim(MeshBuilder.createBox(0.46f, 0.145f, 0.04f), darkTrim, ty = 0.42f, tz = 2.12f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.42f, 0.13f), ty = 0.42f, tz = 2.148f))

        // Authentic Porsche 992 oval/frog-eye 4-point matrix LED headlights recessed into sloped fenders!
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.16f
            c.addTrim(MeshBuilder.createCylinder(0.142f, 0.132f, 0.16f, 18), grilleDark, tx = side * 0.68f, ty = 0.64f, tz = 1.88f, rx = PI.toFloat() * 0.5f - 0.58f, ry = yaw)
            // Signature Porsche 4-point LED DRL surround dots around central projector!
            for ((dx, dy) in listOf(-0.048f to 0.048f, 0.048f to 0.048f, -0.048f to -0.048f, 0.048f to -0.048f)) {
                c.addHead(MeshBuilder.createBox(0.032f, 0.022f, 0.05f), ledWhite, tx = side * 0.68f + dx, ty = 0.665f + dy * 0.75f, tz = 1.94f - dy * 0.55f, rx = -0.58f, ry = yaw)
            }
            c.addHead(MeshBuilder.createCylinder(0.036f, 0.036f, 0.06f, 12), ledWhite, tx = side * 0.68f, ty = 0.665f, tz = 1.945f, rx = PI.toFloat() * 0.5f - 0.58f, ry = yaw)
            // Smooth curved crystal-clear glass lens dome flush over headlamp pod
            c.addClearLens(MeshBuilder.createCylinder(0.146f, 0.136f, 0.048f, 18), 0xFFE6F3FF.toInt(), tx = side * 0.68f, ty = 0.675f, tz = 1.955f, rx = PI.toFloat() * 0.5f - 0.58f, ry = yaw)
            // Slim amber/white bumper DRL bar under headlight (image 12)
            c.addAmber(MeshBuilder.createBox(0.18f, 0.022f, 0.06f), amber, tx = side * 0.72f, ty = 0.45f, tz = 2.04f, ry = yaw)
        }

        // Rear Deck + Full-Width Continuous Red LED Lightbar + Swan-Neck Wing + Dual Center Exhausts! (image 13)
        val rearGrid = listOf(
            fxNorm.map { xn -> floatArrayOf(xn * 0.93f, 0.30f, -2.08f + abs(xn).pow(1.7f) * 0.08f) },
            fxNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.58f, -2.12f + abs(xn).pow(1.7f) * 0.08f) },
            fxNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.80f, -2.10f + abs(xn).pow(1.7f) * 0.08f) },
            fxNorm.map { xn -> floatArrayOf(xn * 0.91f, 0.90f, -2.00f + abs(xn).pow(1.7f) * 0.08f) },
            fxNorm.map { xn -> floatArrayOf(xn * 0.88f, 0.90f, -1.56f) }
        )
        c.addBody(MeshBuilder.createSmoothGrid(rearGrid, outX = 0f, outY = 0.42f, outZ = -0.90f, creaseRow = 3), p)
        // Full-width recessed dark trim & continuous glowing red 992 LED taillight bar (image 13!)
        c.addTrim(MeshBuilder.createBox(1.82f, 0.095f, 0.08f), grilleDark, ty = 0.785f, tz = -2.10f)
        c.addTail(MeshBuilder.createBox(1.74f, 0.036f, 0.065f), redTail, ty = 0.785f, tz = -2.128f)
        c.addClearLens(MeshBuilder.createBox(1.78f, 0.068f, 0.045f), 0xFFE6F3FF.toInt(), ty = 0.785f, tz = -2.15f)
        // Swan-neck Porsche GT3/GTS rear wing + endplates (images 12 & 13!)
        c.addBody(MeshBuilder.createTaperedBox(1.74f, 0.056f, 0.28f, 0.96f, 0.86f), p, ty = 1.15f, tz = -1.96f, rx = -0.06f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.044f, 0.26f, 0.16f), darkTrim, tx = side * 0.48f, ty = 1.02f, tz = -1.90f, rx = -0.14f)
            c.addBody(MeshBuilder.createBox(0.038f, 0.14f, 0.30f), p, tx = side * 0.87f, ty = 1.14f, tz = -1.96f)
        }
        // Sculpted black rear diffuser + signature dual large center-exit round chrome exhaust pipes! (image 13!)
        c.addTrim(MeshBuilder.createBox(1.72f, 0.21f, 0.16f), darkTrim, ty = 0.27f, tz = -2.08f)
        for (fx in floatArrayOf(-0.62f, -0.34f, 0.34f, 0.62f)) {
            c.addTrim(MeshBuilder.createBox(0.028f, 0.20f, 0.18f), darkTrim, tx = fx, ty = 0.27f, tz = -2.12f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createCylinder(0.068f, 0.068f, 0.22f, 18), chrome, tx = side * 0.14f, ty = 0.29f, tz = -2.14f, rx = PI.toFloat() * 0.5f)
            c.addChrome(MeshBuilder.createTorus(0.060f, 0.009f, 6, 18), chrome, tx = side * 0.14f, ty = 0.29f, tz = -2.25f)
            c.addTrim(MeshBuilder.createCylinder(0.052f, 0.052f, 0.232f, 14), 0xFF06080C.toInt(), tx = side * 0.14f, ty = 0.29f, tz = -2.145f, rx = PI.toFloat() * 0.5f)
        }
        c.addTrim(MeshBuilder.createBox(0.46f, 0.14f, 0.04f), darkTrim, ty = 0.52f, tz = -2.12f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.42f, 0.125f), ty = 0.52f, tz = -2.148f, ry = PI.toFloat()))

        return CarBlueprint(
            style = CarBodyStyle.GT,
            wheelStyle = WheelStyle.TWIN_5_MACHINED,
            wheelRadius = wheelR,
            wheelWidth = 0.31f,
            wheelTrackX = trackX,
            frontAxleZ = frontAxleZ,
            rearAxleZ = rearAxleZ,
            roofY = roofY,
            hoodY = 0.78f,
            lengthZ = 4.32f
        )
    }

    fun assemblePorsche919Hybrid(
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
        val frontAxleZ = 1.48f
        val rearAxleZ = -1.44f
        val wheelR = 0.365f
        val trackX = 1.00f
        val roofY = 1.08f

        val p = spec.primaryHex
        val s = spec.secondaryHex
        val a = spec.accentHex
        val darkCarbon = 0xFF0E1219.toInt()
        val wheelWellDark = 0xFF070A0F.toInt()
        val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFE0F2FE.toInt()
        val redTail = 0xFFEF4444.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkCarbon, chrome, defaultTail = redTail,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        fun archBump(z: Float): Float =
            if (z >= 0.72f) 0.185f * exp(-((z - frontAxleZ) / 0.48f).pow(2f)) else 0f

        fun beltY(z: Float): Float {
            val base = when {
                z >= 0.72f -> (0.72f - 0.28f * ((z - 0.72f) / (2.22f - 0.72f)).coerceIn(0f, 1f)) + archBump(z)
                else -> 0.72f + 0.08f * ((-z + 0.72f) / 2.94f).coerceIn(0f, 1f)
            }
            val ar = wheelR + 0.044f
            val dz = abs(z - frontAxleZ)
            val archClear = if (dz < ar) wheelR + sqrt((ar * ar - dz * dz).coerceAtLeast(0f)) + 0.026f else 0f
            return max(base, archClear)
        }

        fun hwAtZ(z: Float): Float = when {
            z >= 1.62f -> 1.00f - 0.068f * ((z - 1.62f) / 0.60f).coerceIn(0f, 1f)
            z <= -1.56f -> 1.01f - 0.045f * ((-1.56f - z) / 0.64f).coerceIn(0f, 1f)
            else -> 1.00f
        }

        // Carbon underbody tub (safely inset) + wheelhouse liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.38f, yBottom = 0.20f,
                zRear = -1.96f, yRearTop = 0.64f, zRearTop = -1.56f,
                yBeltMid = 0.62f, zCowl = 0.70f, yCowlTop = 0.60f,
                zFront = 2.02f, yFrontTop = 0.30f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(frontAxleZ, rearAxleZ)) {
                c.addTrim(MeshBuilder.createCylinder(0.38f, 0.38f, 0.18f, 14), wheelWellDark, tx = side * 0.69f, ty = wheelR, tz = wz, rz = PI.toFloat() * 0.5f)
            }
        }

        // Sculpted LMP1 center nose cone dropping sharply between towering rounded pontoon fenders
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val hoodGrid = ArrayList<List<FloatArray>>()
        for (zi in 0..9) {
            val z = 0.72f + (2.20f - 0.72f) * (zi / 9f)
            val hw = hwAtZ(z) - 0.004f
            val u = zi / 9f
            val baseB = 0.70f - 0.30f * u
            val ab = archBump(z)
            hoodGrid.add(xsNorm.map { xn ->
                val x = xn * hw
                val xf = abs(xn)
                val zEff = z - xf.pow(1.6f) * 0.095f
                val rawY = baseB + ab * xf.pow(1.20f) + (1f - xf.pow(1.6f)) * 0.025f
                val ar = wheelR + 0.044f
                val dz = abs(zEff - frontAxleZ)
                val y = if (xf > 0.72f && dz < ar) {
                    max(rawY, wheelR + sqrt((ar * ar - dz * dz).coerceAtLeast(0f)) + 0.026f)
                } else rawY
                floatArrayOf(x, y, zEff)
            })
        }
        val hwNose = hwAtZ(2.22f) - 0.004f
        hoodGrid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, 0.34f + archBump(2.22f) * abs(xn).pow(1.20f), 2.24f - abs(xn).pow(1.6f) * 0.10f)
        })
        c.addBody(MeshBuilder.createSmoothGrid(hoodGrid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = 9), p)
        // Red/black Porsche 919 Motorsport center nose stripe
        c.addBody(
            MeshBuilder.createSmoothGrid(
                (0..7).map { zi ->
                    val z = 0.74f + (2.18f - 0.74f) * (zi / 7f)
                    val u = zi / 7f
                    val y = 0.70f - 0.30f * u + 0.032f
                    listOf(floatArrayOf(-0.16f, y, z), floatArrayOf(0.16f, y, z))
                },
                outX = 0f, outY = 0.94f, outZ = 0.34f
            ), s
        )

        // Smooth 6-row sculpted LMP1 sides + circular wheel arches + deep carbon aero sidepods
        val archR = wheelR + 0.044f
        for (side in floatArrayOf(-1f, 1f)) {
            val stations = ArrayList<Pair<Float, Float>>()
            stations.add(2.18f to 0.22f)
            for (k in 0..10) {
                val ang = PI.toFloat() * (k / 10f)
                stations.add((frontAxleZ + cos(ang) * archR) to (wheelR + sin(ang) * archR).coerceAtLeast(0.22f))
            }
            stations.add(0.28f to 0.20f)
            stations.add(-0.28f to 0.20f)
            for (k in 0..10) {
                val ang = PI.toFloat() * (k / 10f)
                stations.add((rearAxleZ + cos(ang) * (archR + 0.014f)) to (wheelR + sin(ang) * (archR + 0.014f)).coerceAtLeast(0.22f))
            }
            stations.add(-2.16f to 0.26f)
            val ordered = stations.sortedByDescending { it.first }
            val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
            for ((z, botYRaw) in ordered) {
                val by = beltY(z)
                val botY = botYRaw.coerceAtMost(by - 0.025f)
                val hw = hwAtZ(z)
                val span = (by - botY).coerceAtLeast(0.025f)
                grid[0].add(floatArrayOf(side * (hw - 0.052f), botY, z))
                grid[1].add(floatArrayOf(side * (hw - 0.008f), botY + span * 0.20f, z))
                grid[2].add(floatArrayOf(side * (hw + 0.024f), botY + span * 0.44f, z))
                grid[3].add(floatArrayOf(side * (hw + 0.026f), botY + span * 0.68f, z))
                grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
                grid[5].add(floatArrayOf(side * (hw - 0.022f), by, z))
            }
            c.addBody(MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1), p)

            for (isFront in listOf(true, false)) {
                val cz = if (isFront) frontAxleZ else rearAxleZ
                val ar = wheelR + if (isFront) 0.044f else 0.058f
                val lg = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
                for (k in 0..12) {
                    val ang = PI.toFloat() * (k / 12f)
                    val lz = cz + cos(ang) * ar
                    val ly = (wheelR + sin(ang) * ar).coerceAtLeast(0.23f)
                    val oz = cz + cos(ang) * (ar + 0.055f)
                    val oy = (wheelR + sin(ang) * (ar + 0.055f)).coerceAtLeast(0.23f)
                    val hw = hwAtZ(lz) + 0.016f
                    lg[0].add(floatArrayOf(side * hw, ly, lz))
                    lg[1].add(floatArrayOf(side * (hw + 0.068f), (ly + oy) * 0.5f, (lz + oz) * 0.5f))
                    lg[2].add(floatArrayOf(side * (hw + 0.010f), oy, oz))
                }
                c.addBody(MeshBuilder.createSmoothGrid(lg, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1), p)
            }
            // Flush sidepod LMP1 intake vents + black aero floor skirt
            c.addTrim(MeshBuilder.createBox(0.14f, 0.056f, 1.98f), darkCarbon, tx = side * 0.99f, ty = 0.195f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.036f, 0.22f, 0.38f), grilleDark, tx = side * 0.99f, ty = 0.44f, tz = -0.32f)
            c.addBody(MeshBuilder.createBox(0.018f, 0.075f, 1.44f), s, tx = side * 1.028f, ty = 0.38f, tz = 0.0f)
            // Flush fender-top LMP1 blow-off wheel louvers
            c.addTrim(MeshBuilder.createBox(0.22f, 0.012f, 0.24f), grilleDark, tx = side * 0.72f, ty = 0.768f, tz = 1.46f, rx = 0.08f)
            // Authentic Porsche 919 Hybrid vertical 4-point matrix LED headlamp pods under clear glass!
            c.addTrim(MeshBuilder.createBox(0.22f, 0.18f, 0.26f), grilleDark, tx = side * 0.72f, ty = 0.58f, tz = 2.02f, rx = 0.48f, ry = side * 0.10f)
            for ((dx, dy) in listOf(-0.048f to 0.046f, 0.048f to 0.046f, -0.048f to -0.046f, 0.048f to -0.046f)) {
                c.addHead(MeshBuilder.createBox(0.042f, 0.032f, 0.06f), ledWhite, tx = side * 0.72f + dx, ty = 0.60f + dy * 0.7f, tz = 2.07f - dy * 0.55f, rx = 0.48f, ry = side * 0.10f)
            }
            c.addClearLens(MeshBuilder.createBox(0.22f, 0.18f, 0.026f), 0xFFE6F3FF.toInt(), tx = side * 0.72f, ty = 0.625f, tz = 2.13f, rx = 0.48f, ry = side * 0.10f)
        }

        // Ultra-compact endurance bubble canopy + roof intake + towering dorsal LMP1 shark fin!
        val porscheCabinSpec = CabinSpec(
            zFrontBot = 0.84f, yFrontBot = 0.71f, wFrontBot = 0.62f,
            zFrontTop = 0.14f, yFrontTop = roofY - 0.01f, wFrontTop = 0.44f,
            zRearBot = -0.92f, yRearBot = 0.78f, wRearBot = 0.56f,
            zRearTop = -0.34f, yRearTop = roofY - 0.01f, wRearTop = 0.42f,
            midRoofZ = -0.10f, midRoofY = roofY, midRoofW = 0.45f,
            midBeltZ = -0.08f, midBeltY = 0.74f, midBeltW = 0.64f,
            roofCrownY = 0.028f, windshieldCrownZ = 0.046f, rearGlassCrownZ = 0.026f,
            aPillarWidthZ = 0.042f, bPillarZ = -0.26f, bPillarWidthZ = 0.042f,
            cPillarBotWidthZ = 0.14f, cPillarTopWidthZ = 0.10f,
            roofColor = a, pillarColor = a, bPillarColor = darkCarbon, trimColor = darkCarbon
        )
        CabinBuilder.assembleCabin(porscheCabinSpec, c)
        CabinBuilder.addShoulderDeckBridge(
            porscheCabinSpec, c, p,
            outerHalfWidthAtZ = ::hwAtZ,
            outerBeltYAtZ = ::beltY
        )
        // Iconic towering Le Mans LMP1 dorsal shark fin running straight into rear wing
        c.addBody(MeshBuilder.createTaperedBox(0.042f, 0.40f, 1.56f, 0.90f, 0.96f), p, ty = 0.96f, tz = -1.16f)
        c.addBody(MeshBuilder.createBox(0.048f, 0.06f, 1.48f), s, ty = 1.12f, tz = -1.16f)

        // Front wide carbon LMP1 splitter & dive planes
        c.addTrim(MeshBuilder.createBox(2.04f, 0.044f, 0.34f), darkCarbon, ty = 0.18f, tz = 2.18f)
        c.addTrim(MeshBuilder.createBox(1.24f, 0.16f, 0.10f), grilleDark, ty = 0.28f, tz = 2.20f)

        // Rear deck, colossal LMP1 wing with huge endplates, full-width red LED lightbar & multi-fin diffuser
        val rearGrid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.28f, -2.14f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.97f, 0.54f, -2.18f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.76f, -2.16f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.93f, 0.80f, -2.06f + abs(xn).pow(1.7f) * 0.08f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.90f, 0.80f, -1.00f) }
        )
        c.addBody(MeshBuilder.createSmoothGrid(rearGrid, outX = 0f, outY = 0.40f, outZ = -0.92f, creaseRow = 3), p)
        c.addBody(MeshBuilder.createTaperedBox(1.98f, 0.058f, 0.38f, 0.98f, 0.88f), darkCarbon, ty = 1.12f, tz = -2.06f, rx = -0.08f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.052f, 0.32f, 0.18f), darkCarbon, tx = side * 0.52f, ty = 0.94f, tz = -1.96f)
            c.addBody(MeshBuilder.createBox(0.044f, 0.40f, 0.52f), p, tx = side * 0.99f, ty = 0.96f, tz = -2.06f)
            // Twin high rear exhaust exits tucked inside diffuser shroud
            c.addChrome(MeshBuilder.createCylinder(0.052f, 0.052f, 0.18f, 14), chrome, tx = side * 0.24f, ty = 0.62f, tz = -2.18f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.038f, 0.038f, 0.19f, 12), 0xFF06080C.toInt(), tx = side * 0.24f, ty = 0.62f, tz = -2.185f, rx = PI.toFloat() * 0.5f)
        }
        c.addTrim(MeshBuilder.createBox(1.86f, 0.095f, 0.08f), grilleDark, ty = 0.72f, tz = -2.16f)
        c.addTail(MeshBuilder.createBox(1.78f, 0.040f, 0.065f), redTail, ty = 0.72f, tz = -2.188f)
        c.addTrim(MeshBuilder.createBox(1.82f, 0.24f, 0.20f), darkCarbon, ty = 0.25f, tz = -2.14f)
        for (fx in floatArrayOf(-0.68f, -0.36f, 0f, 0.36f, 0.68f)) {
            c.addTrim(MeshBuilder.createBox(0.030f, 0.24f, 0.22f), darkCarbon, tx = fx, ty = 0.25f, tz = -2.20f)
        }
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.42f, 0.125f), ty = 0.44f, tz = -2.20f, ry = PI.toFloat()))

        return CarBlueprint(
            style = CarBodyStyle.HYPER,
            wheelStyle = WheelStyle.AERO_TURBINE_SPORT,
            wheelRadius = wheelR,
            wheelWidth = 0.31f,
            wheelTrackX = trackX,
            frontAxleZ = frontAxleZ,
            rearAxleZ = rearAxleZ,
            roofY = roofY,
            hoodY = 0.64f,
            lengthZ = 4.50f
        )
    }
}
