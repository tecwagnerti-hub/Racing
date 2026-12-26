package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Authentic procedural low-poly geometry for Euro-styled Brazuka hatches:
 * - CLIO_BR (2001 Renault Clio II 1.0 16V): twin-nostril grille, chrome diamond badge, triangular
 *   swept headlamps, bulbous French rear hatch, vertical stepped corner taillights.
 * - PEUGEOT_206 (2002 Peugeot 206 1.4): sloped lion hood w/ offset black vent, cat-eye swept
 *   headlamps, wide grinning lower bumper mouth, ruby curved teardrop taillights.
 * - FIESTA_CHORAO (1998 Ford Fiesta Mk4 "Chorão" 1.0 Rocam): unmistakable drooping oval lamps,
 *   central oval black grille w/ blue Ford badge, rounded bubbly cabin, tall rear lamps.
 * - PUNTO_BR (2005 Fiat Punto 1.4 Italiano): sweeping Maserati-inspired nose, trapezoidal upper+lower
 *   honeycomb grille, tall swept almond headlamps, C-pillar vertical taillights.
 */
object BrazukaEuroHatchGeometry {

    fun assemble(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        glassParts: MutableList<MeshData>,
        clearLensParts: MutableList<MeshData>
    ): CarBlueprint {
        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            spec.primaryHex, 0xFF141820.toInt(), 0xFFDCE4EE.toInt(),
            defaultTail = 0xFFEF4444.toInt(), defaultAmber = 0xFFF59E0B.toInt(),
            glassParts = glassParts, clearLensParts = clearLensParts
        )
        return when (spec.bodyStyle) {
            CarBodyStyle.CLIO_BR -> buildClio(spec, c, extraDecals)
            CarBodyStyle.PEUGEOT_206 -> buildPeugeot206(spec, c, extraDecals)
            CarBodyStyle.FIESTA_CHORAO -> buildFiestaChorao(spec, c, extraDecals)
            else -> buildPunto(spec, c, extraDecals)
        }
    }

    // -----------------------------------------------------------------------------------------
    // 2001 RENAULT CLIO II 1.0 16V
    // -----------------------------------------------------------------------------------------
    private fun buildClio(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF151921.toInt(); val grilleDark = 0xFF0A0D14.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val s = spec.secondaryHex
        val hl = 1.90f; val halfW = 0.875f; val wheelR = 0.335f
        val frontAz = 1.24f; val rearAz = -1.23f; val trackX = 0.88f; val roofY = 1.42f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.48f, 0.24f, -hl + 0.08f, 0.88f, -1.60f, 0.88f, 0.82f, 0.88f, hl - 0.08f, 0.65f, 0.14f,
            frontAz, rearAz, wheelR, trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.82f, yCowl = 0.90f, hwCowl = 0.80f,
                zFront = 1.88f, yFront = 0.66f, hwFront = 0.70f,
                crownY = 0.044f, noseDropY = 0.06f, wrapZ = 0.095f, creaseAtEdge = false
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 1.88f, -1.87f, frontAz, rearAz, wheelR, 0.055f, halfW,
                    0.24f, 0.92f, 0.89f, 0.88f, 0.65f, 0.82f,
                    bulge = 0.040f, noseTaper = 0.115f, tailTaper = 0.095f, creaseRatio = 0.66f, creaseRow = -1
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.052f, halfW - 0.006f, 0.042f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.052f, halfW - 0.006f, 0.042f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, p, dark, dark, yMirror = 0.91f, zMirror = 0.64f, isFourDoor = true, rubStripCol = dark, rubStripY = 0.45f)
        BrazukaShared.addWipers(c, 0.91f, 0.81f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.83f, yFrontBot = 0.89f, wFrontBot = 0.79f,
                zFrontTop = 0.22f, yFrontTop = roofY, wFrontTop = 0.65f,
                zRearBot = -1.78f, yRearBot = 0.93f, wRearBot = 0.75f,
                zRearTop = -1.32f, yRearTop = roofY - 0.01f, wRearTop = 0.62f,
                midRoofZ = -0.56f, midRoofY = roofY + 0.02f, midRoofW = 0.66f,
                midBeltZ = -0.45f, midBeltY = 0.91f, midBeltW = 0.81f,
                roofCrownY = 0.036f, windshieldCrownZ = 0.050f, rearGlassCrownZ = 0.042f,
                aPillarWidthZ = 0.048f, bPillarZ = -0.28f, bPillarWidthZ = 0.056f,
                cPillarBotWidthZ = 0.165f, cPillarTopWidthZ = 0.12f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        // Curved Clio II bulbous rear tailgate
        val xs = floatArrayOf(-0.77f, -0.46f, 0f, 0.46f, 0.77f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xs.map { x -> floatArrayOf(x, 0.39f, -1.86f + x * x * 0.14f) },
                    xs.map { x -> floatArrayOf(x * 0.99f, 0.68f, -1.92f + x * x * 0.16f) },
                    xs.map { x -> floatArrayOf(x * 0.96f, 0.93f, -1.78f + x * x * 0.14f) }
                ), outX = 0f, outY = 0.18f, outZ = -1f
            ), p
        )
        // Sculpted bumpers with black rub bands & lower fog intake
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, 1.92f, 0.37f, 0.25f, 0.20f, 0.17f, true, rubStripCol = s)
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, -1.90f, 0.38f, 0.23f, 0.18f, 0.15f, false, rubStripCol = s)
        c.addTrim(MeshBuilder.createBox(0.98f, 0.095f, 0.06f), grilleDark, ty = 0.29f, tz = 2.00f)

        // Iconic Renault Clio twin nostril grilles flanking chrome diamond badge
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createTaperedBox(0.28f, 0.105f, 0.06f, 0.85f, 0.90f), grilleDark, tx = side * 0.24f, ty = 0.61f, tz = 1.895f, ry = side * 0.10f)
            c.addTrim(MeshBuilder.createBox(0.24f, 0.018f, 0.065f), 0xFF334155.toInt(), tx = side * 0.24f, ty = 0.61f, tz = 1.902f, ry = side * 0.10f)
            // Corner fog lamps
            c.addTrim(MeshBuilder.createCylinder(0.052f, 0.052f, 0.045f, 10), grilleDark, tx = side * 0.62f, ty = 0.30f, tz = 1.92f, rx = PI.toFloat() * 0.5f, ry = side * 0.20f)
            c.addHead(MeshBuilder.createCylinder(0.036f, 0.036f, 0.05f, 10), 0xFFFFF8DC.toInt(), tx = side * 0.62f, ty = 0.30f, tz = 1.93f, rx = PI.toFloat() * 0.5f, ry = side * 0.20f)
        }
        // Renault diamond emblem (front & rear)
        c.addChrome(MeshBuilder.createBox(0.095f, 0.095f, 0.032f), chrome, ty = 0.615f, tz = 1.935f, rz = PI.toFloat() * 0.25f)
        c.addTrim(MeshBuilder.createBox(0.050f, 0.050f, 0.036f), dark, ty = 0.615f, tz = 1.938f, rz = PI.toFloat() * 0.25f)
        c.addChrome(MeshBuilder.createBox(0.075f, 0.075f, 0.028f), chrome, ty = 0.80f, tz = -1.925f, rz = PI.toFloat() * 0.25f)

        // Big swept triangular Clio II headlamps + stepped vertical corner taillights
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.25f
            c.addTrim(MeshBuilder.createTaperedBox(0.36f, 0.19f, 0.08f, 0.72f, 0.88f), grilleDark, tx = side * 0.59f, ty = 0.635f, tz = 1.81f, rx = 0.14f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.062f, 0.062f, 0.05f, 12), 0xFFFFF8DC.toInt(), tx = side * 0.53f, ty = 0.625f, tz = 1.845f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addAmber(MeshBuilder.createSphere(0.044f, 8, 8), 0xFFF59E0B.toInt(), tx = side * 0.67f, ty = 0.655f, tz = 1.79f)
            c.addClearLens(MeshBuilder.createTaperedBox(0.35f, 0.18f, 0.022f, 0.74f, 0.88f), tx = side * 0.59f, ty = 0.635f, tz = 1.858f, rx = 0.14f, ry = yaw)

            c.addTrim(MeshBuilder.createTaperedBox(0.20f, 0.30f, 0.08f, 0.78f, 0.90f), 0xFF3F0D12.toInt(), tx = side * 0.68f, ty = 0.79f, tz = -1.85f, ry = -side * 0.20f)
            c.addTail(MeshBuilder.createTaperedBox(0.16f, 0.21f, 0.05f, 0.80f, 0.92f), 0xFFEF4444.toInt(), tx = side * 0.68f, ty = 0.76f, tz = -1.875f, ry = -side * 0.20f)
            c.addChrome(MeshBuilder.createBox(0.13f, 0.06f, 0.048f), 0xFFF8FAFC.toInt(), tx = side * 0.68f, ty = 0.89f, tz = -1.868f, ry = -side * 0.20f)
        }
        BrazukaShared.addExhaust(c, -0.44f, 0.24f, -1.97f, 0.040f)
        BrazukaShared.addPlates(c, extraDecals, 2.01f, 0.38f, -1.97f, 0.42f)

        return CarBlueprint(
            CarBodyStyle.CLIO_BR, WheelStyle.OZ_RALLY_WHITE,
            wheelR, 0.26f, trackX, frontAz, rearAz, roofY = roofY + 0.03f, hoodY = 0.90f, lengthZ = 3.88f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 2002 PEUGEOT 206 1.4 — iconic cat-eye headlamps, wide grinning intake & offset hood vent
    // -----------------------------------------------------------------------------------------
    private fun buildPeugeot206(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF141820.toInt(); val grilleDark = 0xFF090D13.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val hl = 1.92f; val halfW = 0.885f; val wheelR = 0.34f
        val frontAz = 1.24f; val rearAz = -1.21f; val trackX = 0.89f; val roofY = 1.38f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.48f, 0.23f, -hl + 0.08f, 0.87f, -1.60f, 0.85f, 0.84f, 0.85f, hl - 0.08f, 0.59f, 0.14f,
            frontAz, rearAz, wheelR, trackX
        )
        // Steeply sloped iconic Peugeot 206 hood + single offset black cooling vent!
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.84f, yCowl = 0.88f, hwCowl = 0.81f,
                zFront = 1.91f, yFront = 0.60f, hwFront = 0.69f,
                crownY = 0.042f, noseDropY = 0.06f, wrapZ = 0.115f
            ), p
        )
        c.addTrim(MeshBuilder.createBox(0.24f, 0.020f, 0.16f), grilleDark, tx = 0.28f, ty = 0.845f, tz = 1.08f, rx = 0.22f)
        for (sIdx in -1..1) {
            c.addTrim(MeshBuilder.createBox(0.22f, 0.024f, 0.018f), 0xFF28303E.toInt(), tx = 0.28f, ty = 0.852f - sIdx * 0.01f, tz = 1.08f + sIdx * 0.045f, rx = 0.22f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 1.91f, -1.86f, frontAz, rearAz, wheelR, 0.056f, halfW,
                    0.23f, 0.90f, 0.86f, 0.84f, 0.59f, 0.84f,
                    bulge = 0.038f, noseTaper = 0.12f, tailTaper = 0.10f, creaseRatio = 0.68f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.052f, halfW - 0.005f, 0.048f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.052f, halfW - 0.005f, 0.048f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, p, dark, dark, yMirror = 0.88f, zMirror = 0.64f, rubStripCol = dark, rubStripY = 0.43f)
        BrazukaShared.addWipers(c, 0.89f, 0.83f)

        // Sleek steeply-raked 206 windshield & fast hatch cabin
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.86f, yFrontBot = 0.87f, wFrontBot = 0.79f,
                zFrontTop = 0.14f, yFrontTop = roofY, wFrontTop = 0.65f,
                zRearBot = -1.78f, yRearBot = 0.92f, wRearBot = 0.74f,
                zRearTop = -1.32f, yRearTop = roofY - 0.02f, wRearTop = 0.62f,
                midRoofZ = -0.58f, midRoofY = roofY + 0.015f, midRoofW = 0.66f,
                midBeltZ = -0.45f, midBeltY = 0.89f, midBeltW = 0.81f,
                roofCrownY = 0.034f, windshieldCrownZ = 0.052f, rearGlassCrownZ = 0.028f,
                aPillarWidthZ = 0.046f, bPillarZ = -0.34f, bPillarWidthZ = 0.058f,
                cPillarBotWidthZ = 0.18f, cPillarTopWidthZ = 0.12f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        // Subtle 206 sporty roof lip spoiler
        c.addBody(MeshBuilder.createTaperedBox(1.26f, 0.045f, 0.16f, 0.92f, 0.86f), p, ty = roofY + 0.01f, tz = -1.38f, rx = -0.10f)
        val xs = floatArrayOf(-0.77f, -0.45f, 0f, 0.45f, 0.77f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xs.map { x -> floatArrayOf(x, 0.36f, -1.86f + x * x * 0.14f) },
                    xs.map { x -> floatArrayOf(x * 0.98f, 0.66f, -1.89f + x * x * 0.15f) },
                    xs.map { x -> floatArrayOf(x * 0.94f, 0.92f, -1.78f + x * x * 0.14f) }
                ), outX = 0f, outY = 0.16f, outZ = -1f
            ), p
        )
        // Painted bumpers + iconic WIDE grinning Peugeot honeycomb mouth
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, 1.94f, 0.34f, 0.24f, 0.22f, 0.18f, true, rubStripCol = dark)
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, -1.89f, 0.36f, 0.22f, 0.19f, 0.15f, false, rubStripCol = dark)
        c.addTrim(MeshBuilder.createTaperedBox(1.18f, 0.16f, 0.09f, 0.86f, 1.0f), grilleDark, ty = 0.30f, tz = 2.01f)
        for (slat in -1..1) {
            c.addTrim(MeshBuilder.createBox(1.08f, 0.014f, 0.04f), 0xFF334155.toInt(), ty = 0.30f + slat * 0.042f, tz = 2.055f)
        }
        // Upper narrow grille slot + chrome Peugeot Lion emblem shield
        c.addTrim(MeshBuilder.createBox(0.62f, 0.085f, 0.06f), grilleDark, ty = 0.56f, tz = 1.91f)
        c.addTrim(MeshBuilder.createBox(0.14f, 0.11f, 0.04f), dark, ty = 0.57f, tz = 1.935f)
        c.addChrome(MeshBuilder.createBox(0.085f, 0.085f, 0.03f), chrome, ty = 0.57f, tz = 1.958f)

        // Swept-back cat-eye Peugeot 206 headlamps & ruby curved teardrop taillights!
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.30f
            c.addTrim(MeshBuilder.createTaperedBox(0.42f, 0.16f, 0.08f, 0.66f, 0.86f), grilleDark, tx = side * 0.58f, ty = 0.61f, tz = 1.79f, rx = 0.20f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.056f, 0.056f, 0.05f, 12), 0xFFE0F2FE.toInt(), tx = side * 0.50f, ty = 0.595f, tz = 1.845f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.044f, 0.044f, 0.045f, 12), 0xFFFFF8DC.toInt(), tx = side * 0.61f, ty = 0.625f, tz = 1.80f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addClearLens(MeshBuilder.createTaperedBox(0.40f, 0.15f, 0.022f, 0.68f, 0.86f), tx = side * 0.58f, ty = 0.61f, tz = 1.838f, rx = 0.20f, ry = yaw)

            // Ruby red curved 206 taillights
            c.addTrim(MeshBuilder.createTaperedBox(0.24f, 0.28f, 0.08f, 0.68f, 0.88f), 0xFF550A14.toInt(), tx = side * 0.68f, ty = 0.78f, tz = -1.83f, ry = -side * 0.22f)
            c.addTail(MeshBuilder.createTaperedBox(0.20f, 0.22f, 0.05f, 0.72f, 0.90f), 0xFFEF4444.toInt(), tx = side * 0.68f, ty = 0.78f, tz = -1.855f, ry = -side * 0.22f)
            c.addChrome(MeshBuilder.createBox(0.11f, 0.042f, 0.048f), 0xFFF8FAFC.toInt(), tx = side * 0.68f, ty = 0.77f, tz = -1.872f, ry = -side * 0.22f)
        }
        BrazukaShared.addExhaust(c, 0.46f, 0.22f, -1.96f, 0.048f)
        BrazukaShared.addPlates(c, extraDecals, 2.04f, 0.36f, -1.97f, 0.62f)

        return CarBlueprint(
            CarBodyStyle.PEUGEOT_206, WheelStyle.OZ_RALLY_WHITE,
            wheelR, 0.265f, trackX, frontAz, rearAz, roofY = roofY + 0.02f, hoodY = 0.88f, lengthZ = 3.90f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1998 FORD FIESTA "CHORÃO" Mk4 1.0 ROCAM — drooping oval headlamps & central oval grille
    // -----------------------------------------------------------------------------------------
    private fun buildFiestaChorao(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF161B23.toInt(); val grilleDark = 0xFF0A0E14.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val fordBlue = 0xFF1D4ED8.toInt()
        val hl = 1.91f; val halfW = 0.875f; val wheelR = 0.335f
        val frontAz = 1.24f; val rearAz = -1.22f; val trackX = 0.88f; val roofY = 1.43f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.46f, 0.24f, -hl + 0.08f, 0.89f, -1.60f, 0.88f, 0.80f, 0.88f, hl - 0.08f, 0.65f, 0.15f,
            frontAz, rearAz, wheelR, trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.80f, yCowl = 0.90f, hwCowl = 0.80f,
                zFront = 1.89f, yFront = 0.64f, hwFront = 0.68f,
                crownY = 0.050f, noseDropY = 0.065f, wrapZ = 0.11f, creaseAtEdge = false
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 1.89f, -1.87f, frontAz, rearAz, wheelR, 0.055f, halfW,
                    0.24f, 0.92f, 0.89f, 0.87f, 0.63f, 0.80f,
                    bulge = 0.048f, noseTaper = 0.13f, tailTaper = 0.105f, creaseRatio = 0.60f, creaseRow = -1
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.052f, halfW - 0.008f, 0.040f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.052f, halfW - 0.008f, 0.040f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, p, dark, dark, yMirror = 0.91f, zMirror = 0.62f, isFourDoor = true, rubStripCol = dark, rubStripY = 0.45f)
        BrazukaShared.addWipers(c, 0.91f, 0.79f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.81f, yFrontBot = 0.89f, wFrontBot = 0.78f,
                zFrontTop = 0.20f, yFrontTop = roofY, wFrontTop = 0.64f,
                zRearBot = -1.78f, yRearBot = 0.93f, wRearBot = 0.75f,
                zRearTop = -1.36f, yRearTop = roofY - 0.01f, wRearTop = 0.61f,
                midRoofZ = -0.58f, midRoofY = roofY + 0.025f, midRoofW = 0.65f,
                midBeltZ = -0.45f, midBeltY = 0.91f, midBeltW = 0.81f,
                roofCrownY = 0.040f, windshieldCrownZ = 0.050f, rearGlassCrownZ = 0.036f,
                aPillarWidthZ = 0.046f, bPillarZ = -0.28f, bPillarWidthZ = 0.054f,
                cPillarBotWidthZ = 0.165f, cPillarTopWidthZ = 0.115f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        val xs = floatArrayOf(-0.77f, -0.45f, 0f, 0.45f, 0.77f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xs.map { x -> floatArrayOf(x, 0.38f, -1.86f + x * x * 0.15f) },
                    xs.map { x -> floatArrayOf(x * 0.98f, 0.68f, -1.90f + x * x * 0.16f) },
                    xs.map { x -> floatArrayOf(x * 0.95f, 0.93f, -1.78f + x * x * 0.14f) }
                ), outX = 0f, outY = 0.18f, outZ = -1f
            ), p
        )
        BrazukaShared.addWraparoundBumper(c, dark, halfW - 0.02f, 1.92f, 0.37f, 0.25f, 0.20f, 0.18f, true)
        BrazukaShared.addWraparoundBumper(c, dark, halfW - 0.02f, -1.90f, 0.38f, 0.23f, 0.19f, 0.16f, false)

        // Unmistakable Fiesta Mk4 "Chorão" central oval black grille w/ chrome surround + blue Ford oval
        c.addChrome(MeshBuilder.createSphere(0.115f, 16, 10), chrome, ty = 0.59f, tz = 1.90f, sx = 2.6f, sy = 0.66f, sz = 0.36f)
        c.addTrim(MeshBuilder.createSphere(0.105f, 16, 10), grilleDark, ty = 0.59f, tz = 1.912f, sx = 2.5f, sy = 0.60f, sz = 0.34f)
        c.addChrome(MeshBuilder.createSphere(0.062f, 12, 8), chrome, ty = 0.59f, tz = 1.95f, sx = 1.45f, sy = 0.65f, sz = 0.36f)
        c.addBody(MeshBuilder.createSphere(0.052f, 12, 8), fordBlue, ty = 0.59f, tz = 1.958f, sx = 1.4f, sy = 0.58f, sz = 0.36f)

        // Signature drooping oval "sad-eye" headlamps (tilted DOWN outboard!) + rounded vertical tail lamps
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.24f
            val droopRz = -side * 0.22f // classic "chorão" drooping angle!
            c.addTrim(MeshBuilder.createSphere(0.125f, 12, 10), grilleDark, tx = side * 0.56f, ty = 0.605f, tz = 1.825f, sx = 1.42f, sy = 0.80f, sz = 0.52f, ry = yaw, rz = droopRz)
            c.addHead(MeshBuilder.createSphere(0.100f, 12, 10), 0xFFFFF8DC.toInt(), tx = side * 0.56f, ty = 0.605f, tz = 1.860f, sx = 1.32f, sy = 0.72f, sz = 0.38f, ry = yaw, rz = droopRz)
            c.addAmber(MeshBuilder.createSphere(0.040f, 8, 8), 0xFFF59E0B.toInt(), tx = side * 0.69f, ty = 0.57f, tz = 1.79f)
            c.addClearLens(MeshBuilder.createSphere(0.118f, 12, 10), tx = side * 0.56f, ty = 0.605f, tz = 1.884f, sx = 1.38f, sy = 0.76f, sz = 0.24f, ry = yaw, rz = droopRz)

            c.addTrim(MeshBuilder.createCapsule(0.095f, 0.22f), 0xFF3F0D12.toInt(), tx = side * 0.69f, ty = 0.78f, tz = -1.84f, ry = -side * 0.20f)
            c.addTail(MeshBuilder.createCapsule(0.078f, 0.17f), 0xFFEF4444.toInt(), tx = side * 0.69f, ty = 0.77f, tz = -1.865f, ry = -side * 0.20f)
            c.addAmber(MeshBuilder.createSphere(0.052f, 8, 8), 0xFFF59E0B.toInt(), tx = side * 0.69f, ty = 0.86f, tz = -1.87f)
        }
        BrazukaShared.addExhaust(c, -0.44f, 0.24f, -1.97f, 0.036f)
        BrazukaShared.addPlates(c, extraDecals, 2.01f, 0.36f, -1.97f, 0.42f)

        return CarBlueprint(
            CarBodyStyle.FIESTA_CHORAO, WheelStyle.AERO_TURBINE_SPORT,
            wheelR, 0.26f, trackX, frontAz, rearAz, roofY = roofY + 0.03f, hoodY = 0.90f, lengthZ = 3.88f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 2005 FIAT PUNTO 1.4 ITALIANO — Giugiaro mini-Maserati face & C-pillar vertical taillights
    // -----------------------------------------------------------------------------------------
    private fun buildPunto(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF141820.toInt(); val grilleDark = 0xFF090D13.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val fiatRed = 0xFFDC2626.toInt()
        val hl = 2.01f; val halfW = 0.90f; val wheelR = 0.35f
        val frontAz = 1.29f; val rearAz = -1.25f; val trackX = 0.90f; val roofY = 1.42f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.52f, 0.24f, -hl + 0.08f, 0.90f, -1.66f, 0.89f, 0.88f, 0.89f, hl - 0.08f, 0.63f, 0.14f,
            frontAz, rearAz, wheelR, trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.88f, yCowl = 0.91f, hwCowl = 0.82f,
                zFront = 2.00f, yFront = 0.64f, hwFront = 0.72f,
                crownY = 0.046f, noseDropY = 0.065f, centerRib = 0.015f, wrapZ = 0.115f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 2.00f, -1.94f, frontAz, rearAz, wheelR, 0.056f, halfW,
                    0.24f, 0.96f, 0.91f, 0.88f, 0.63f, 0.88f,
                    bulge = 0.042f, noseTaper = 0.125f, tailTaper = 0.095f, creaseRatio = 0.72f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.054f, halfW - 0.004f, 0.046f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.054f, halfW - 0.004f, 0.046f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, p, dark, p, yMirror = 0.94f, zMirror = 0.66f, isFourDoor = true)
        BrazukaShared.addWipers(c, 0.92f, 0.87f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.88f, yFrontBot = 0.90f, wFrontBot = 0.81f,
                zFrontTop = 0.20f, yFrontTop = roofY, wFrontTop = 0.66f,
                zRearBot = -1.86f, yRearBot = 0.96f, wRearBot = 0.77f,
                zRearTop = -1.42f, yRearTop = roofY - 0.01f, wRearTop = 0.64f,
                midRoofZ = -0.60f, midRoofY = roofY + 0.025f, midRoofW = 0.67f,
                midBeltZ = -0.45f, midBeltY = 0.93f, midBeltW = 0.83f,
                roofCrownY = 0.036f, windshieldCrownZ = 0.055f, rearGlassCrownZ = 0.030f,
                aPillarWidthZ = 0.050f, bPillarZ = -0.26f, bPillarWidthZ = 0.058f,
                cPillarBotWidthZ = 0.175f, cPillarTopWidthZ = 0.12f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        val xs = floatArrayOf(-0.80f, -0.48f, 0f, 0.48f, 0.80f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xs.map { x -> floatArrayOf(x, 0.40f, -1.94f + x * x * 0.14f) },
                    xs.map { x -> floatArrayOf(x * 0.99f, 0.70f, -1.96f + x * x * 0.14f) },
                    xs.map { x -> floatArrayOf(x * 0.95f, 0.96f, -1.86f + x * x * 0.13f) }
                ), outX = 0f, outY = 0.16f, outZ = -1f
            ), p
        )
        // Sporty painted Punto bumpers + signature Maserati-like stacked trapezoidal grille
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, 2.02f, 0.36f, 0.25f, 0.22f, 0.18f, true)
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, -1.96f, 0.38f, 0.24f, 0.20f, 0.16f, false)
        // Upper + lower honeycomb trapezoidal openings
        c.addTrim(MeshBuilder.createTaperedBox(0.84f, 0.14f, 0.07f, 0.88f, 1.0f), grilleDark, ty = 0.56f, tz = 2.01f)
        c.addTrim(MeshBuilder.createTaperedBox(0.94f, 0.17f, 0.08f, 0.86f, 1.0f), grilleDark, ty = 0.32f, tz = 2.09f)
        c.addChrome(MeshBuilder.createCylinder(0.056f, 0.056f, 0.032f, 14), chrome, ty = 0.65f, tz = 2.02f, rx = PI.toFloat() * 0.5f)
        c.addBody(MeshBuilder.createCylinder(0.044f, 0.044f, 0.036f, 14), fiatRed, ty = 0.65f, tz = 2.024f, rx = PI.toFloat() * 0.5f)

        // High-mounted Maserati-style swept almond headlamps + iconic high vertical C-pillar taillights!
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.26f
            c.addTrim(MeshBuilder.createTaperedBox(0.40f, 0.15f, 0.085f, 0.72f, 0.86f), grilleDark, tx = side * 0.61f, ty = 0.685f, tz = 1.89f, rx = 0.22f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.054f, 0.054f, 0.05f, 12), 0xFFE0F2FE.toInt(), tx = side * 0.54f, ty = 0.675f, tz = 1.94f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.040f, 0.040f, 0.046f, 12), 0xFFFFF8DC.toInt(), tx = side * 0.66f, ty = 0.70f, tz = 1.895f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addClearLens(MeshBuilder.createTaperedBox(0.39f, 0.14f, 0.022f, 0.74f, 0.86f), tx = side * 0.61f, ty = 0.685f, tz = 1.936f, rx = 0.22f, ry = yaw)
            // Corner fog pods
            c.addTrim(MeshBuilder.createCylinder(0.054f, 0.054f, 0.05f, 10), grilleDark, tx = side * 0.66f, ty = 0.30f, tz = 2.02f, rx = PI.toFloat() * 0.5f, ry = side * 0.20f)
            c.addHead(MeshBuilder.createCylinder(0.038f, 0.038f, 0.054f, 10), 0xFFFFF8DC.toInt(), tx = side * 0.66f, ty = 0.30f, tz = 2.03f, rx = PI.toFloat() * 0.5f, ry = side * 0.20f)

            // Signature Punto high vertical taillights flanking the entire rear glass
            c.addTrim(MeshBuilder.createTaperedBox(0.15f, 0.42f, 0.075f, 0.74f, 0.90f), 0xFF450A0A.toInt(), tx = side * 0.715f, ty = 1.13f, tz = -1.69f, rx = 0.77f, ry = -side * 0.14f)
            c.addTail(MeshBuilder.createTaperedBox(0.115f, 0.34f, 0.048f, 0.76f, 0.92f), 0xFFEF4444.toInt(), tx = side * 0.715f, ty = 1.13f, tz = -1.715f, rx = 0.77f, ry = -side * 0.14f)
        }
        c.addChrome(MeshBuilder.createCylinder(0.050f, 0.050f, 0.026f, 12), chrome, ty = 0.84f, tz = -1.965f, rx = PI.toFloat() * 0.5f)
        c.addBody(MeshBuilder.createCylinder(0.038f, 0.038f, 0.030f, 12), fiatRed, ty = 0.84f, tz = -1.969f, rx = PI.toFloat() * 0.5f)
        BrazukaShared.addExhaust(c, -0.48f, 0.24f, -2.04f, 0.048f)
        BrazukaShared.addPlates(c, extraDecals, 2.11f, 0.42f, -2.04f, 0.39f)

        return CarBlueprint(
            CarBodyStyle.PUNTO_BR, WheelStyle.AERO_TURBINE_SPORT,
            wheelR, 0.27f, trackX, frontAz, rearAz, roofY = roofY + 0.03f, hoodY = 0.91f, lengthZ = 4.08f
        )
    }
}
