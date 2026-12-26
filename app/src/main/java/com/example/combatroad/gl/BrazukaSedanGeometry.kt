package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Authentic procedural low-poly geometry for classic & modern Brazilian 3-box sedans:
 * - PREMIO_BR (1988 Fiat Prêmio 1.3 Sedã): Uno-derived boxy 3-box sedan, slanted 5-bar Fiat grille,
 *   rectangular headlamps, dark plastic wraparound bumpers w/ red pinstripe, squared-off trunk.
 * - VOYAGE (1984 VW Voyage "Quadrado" 1.5 AP): Gol G1 front fascia (horizontal slatted VW grille +
 *   round chrome VW badge + rectangular lamps) merged onto a crisp boxy notchback trunk sedan.
 * - SEDAN_BR (2005 Chevrolet Prisma 1.4 EconoFlex): Celta-derived rounded notchback sedan, split
 *   Chevy grille w/ chrome crossbar & gold bowtie, swept lamps, smooth integrated trunk.
 */
object BrazukaSedanGeometry {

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
            CarBodyStyle.PREMIO_BR -> buildFiatPremio(spec, c, extraDecals)
            CarBodyStyle.VOYAGE -> buildVwVoyage(spec, c, extraDecals)
            CarBodyStyle.OMEGA_V6 -> buildChevyOmegaV6(spec, c, extraDecals)
            else -> buildChevyPrisma(spec, c, extraDecals)
        }
    }

    // -----------------------------------------------------------------------------------------
    // 1988 FIAT PRÊMIO 1.3 SEDÃ — Uno-based boxy 3-box sedan w/ 5-bar Fiat grille
    // -----------------------------------------------------------------------------------------
    private fun buildFiatPremio(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF161A22.toInt(); val plastic = 0xFF1E232C.toInt()
        val grilleDark = 0xFF0A0D13.toInt(); val chrome = 0xFFDCE4EE.toInt(); val amber = 0xFFF59E0B.toInt()
        val hl = 2.08f; val halfW = 0.85f; val wheelR = 0.335f
        val frontAz = 1.32f; val rearAz = -1.26f; val trackX = 0.86f; val roofY = 1.41f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.44f, 0.25f, -hl + 0.08f, 0.86f, -1.32f, 0.86f, 0.78f, 0.86f, hl - 0.08f, 0.68f, 0.08f,
            frontAz, rearAz, wheelR, trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.78f, yCowl = 0.87f, hwCowl = 0.79f,
                zFront = 2.06f, yFront = 0.69f, hwFront = 0.73f,
                crownY = 0.014f, noseDropY = 0.055f, wrapZ = 0.032f
            ), p
        )
        // Signature Fiat Prêmio offset hood vent (Uno lineage!)
        c.addTrim(MeshBuilder.createBox(0.28f, 0.018f, 0.16f), dark, tx = 0.28f, ty = 0.84f, tz = 1.12f, rx = 0.12f)
        // Squared-off extended notchback trunk deck
        c.addBody(
            BrazukaShared.buildFlatDeck(
                zStart = -1.24f, yStart = 0.89f, hwStart = 0.79f,
                zEnd = -2.06f, yEnd = 0.84f, hwEnd = 0.74f,
                crownY = 0.012f, dropY = 0.055f, dirZ = -1f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 2.06f, -2.06f, frontAz, rearAz, wheelR, 0.050f, halfW,
                    0.24f, 0.86f, 0.86f, 0.85f, 0.68f, 0.78f,
                    bulge = 0.016f, noseTaper = 0.048f, tailTaper = 0.048f, creaseRatio = 0.68f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.046f, halfW - 0.006f, 0.034f), plastic)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.046f, halfW - 0.006f, 0.034f), plastic)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, dark, dark, dark, yMirror = 0.90f, zMirror = 0.60f, isFourDoor = true, rubStripCol = plastic, rubStripY = 0.45f)
        BrazukaShared.addWipers(c, 0.88f, 0.77f)

        // Tall upright Uno-derived sedan cabin
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.78f, yFrontBot = 0.87f, wFrontBot = 0.77f,
                zFrontTop = 0.28f, yFrontTop = roofY, wFrontTop = 0.65f,
                zRearBot = -1.24f, yRearBot = 0.89f, wRearBot = 0.75f,
                zRearTop = -0.86f, yRearTop = roofY - 0.01f, wRearTop = 0.63f,
                midRoofZ = -0.29f, midRoofY = roofY + 0.01f, midRoofW = 0.64f,
                midBeltZ = -0.24f, midBeltY = 0.88f, midBeltW = 0.78f,
                roofCrownY = 0.014f, windshieldCrownZ = 0.020f, rearGlassCrownZ = 0.014f,
                aPillarWidthZ = 0.042f, bPillarZ = -0.24f, bPillarWidthZ = 0.046f,
                cPillarBotWidthZ = 0.16f, cPillarTopWidthZ = 0.13f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        c.addBody(MeshBuilder.createBox(1.54f, 0.44f, 0.07f), p, ty = 0.62f, tz = -2.04f)
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.02f, 2.11f, 0.37f, 0.20f, 0.17f, 0.10f, true, rubStripCol = 0xFFDC2626.toInt())
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.02f, -2.10f, 0.38f, 0.20f, 0.17f, 0.10f, false, rubStripCol = 0xFFDC2626.toInt())

        // Slanted 5-bar Fiat grille (classic late-'80s Fiat Brazil identity!)
        c.addTrim(MeshBuilder.createBox(0.84f, 0.18f, 0.06f), grilleDark, ty = 0.59f, tz = 2.06f)
        for (b in -2..2) {
            c.addChrome(MeshBuilder.createBox(0.024f, 0.11f, 0.026f), chrome, tx = b * 0.052f, ty = 0.59f, tz = 2.095f, rz = 0.32f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.32f, 0.175f, 0.07f), grilleDark, tx = side * 0.56f, ty = 0.59f, tz = 2.055f)
            c.addHead(MeshBuilder.createBox(0.24f, 0.13f, 0.048f), 0xFFFFF8DC.toInt(), tx = side * 0.54f, ty = 0.59f, tz = 2.075f)
            c.addAmber(MeshBuilder.createBox(0.068f, 0.13f, 0.05f), amber, tx = side * 0.69f, ty = 0.59f, tz = 2.06f, ry = side * 0.18f)
            c.addClearLens(MeshBuilder.createBox(0.28f, 0.14f, 0.018f), tx = side * 0.56f, ty = 0.59f, tz = 2.098f)

            // Wide horizontal ribbed Fiat Prêmio taillights
            c.addTrim(MeshBuilder.createBox(0.46f, 0.18f, 0.065f), grilleDark, tx = side * 0.50f, ty = 0.62f, tz = -2.06f)
            c.addTail(MeshBuilder.createBox(0.26f, 0.135f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.43f, ty = 0.62f, tz = -2.085f)
            c.addAmber(MeshBuilder.createBox(0.14f, 0.068f, 0.048f), amber, tx = side * 0.64f, ty = 0.65f, tz = -2.085f)
            c.addChrome(MeshBuilder.createBox(0.14f, 0.060f, 0.048f), 0xFFF8FAFC.toInt(), tx = side * 0.64f, ty = 0.585f, tz = -2.085f)
        }
        BrazukaShared.addExhaust(c, -0.44f, 0.24f, -2.18f, 0.040f)
        BrazukaShared.addPlates(c, extraDecals, 2.20f, 0.37f, -2.19f, 0.62f)

        return CarBlueprint(
            CarBodyStyle.PREMIO_BR, WheelStyle.TURBO_UNO_ALLOY,
            wheelR, 0.255f, trackX, frontAz, rearAz, roofY = roofY + 0.01f, hoodY = 0.87f, lengthZ = 4.24f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1984 VW VOYAGE "QUADRADO" 1.5 AP — Gol G1 front fascia + boxy notchback trunk sedan
    // -----------------------------------------------------------------------------------------
    private fun buildVwVoyage(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF141820.toInt(); val grilleDark = 0xFF0A0D12.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val amber = 0xFFF59E0B.toInt()
        val hl = 2.12f; val halfW = 0.855f; val wheelR = 0.34f
        val frontAz = 1.32f; val rearAz = -1.27f; val trackX = 0.865f; val roofY = 1.385f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.44f, 0.24f, -hl + 0.08f, 0.84f, -1.28f, 0.84f, 0.78f, 0.84f, hl - 0.08f, 0.67f, 0.07f,
            frontAz, rearAz, wheelR, trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.78f, yCowl = 0.86f, hwCowl = 0.80f,
                zFront = 2.10f, yFront = 0.68f, hwFront = 0.75f,
                crownY = 0.014f, noseDropY = 0.055f, wrapZ = 0.032f
            ), p
        )
        c.addBody(
            BrazukaShared.buildFlatDeck(
                zStart = -1.22f, yStart = 0.86f, hwStart = 0.80f,
                zEnd = -2.10f, yEnd = 0.80f, hwEnd = 0.75f,
                crownY = 0.012f, dropY = 0.055f, dirZ = -1f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 2.10f, -2.10f, frontAz, rearAz, wheelR, 0.050f, halfW,
                    0.24f, 0.83f, 0.85f, 0.84f, 0.67f, 0.78f,
                    bulge = 0.016f, noseTaper = 0.045f, tailTaper = 0.045f, creaseRatio = 0.70f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.046f, halfW - 0.006f, 0.038f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.046f, halfW - 0.006f, 0.038f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, dark, dark, dark, yMirror = 0.88f, zMirror = 0.60f, isFourDoor = true, rubStripCol = dark, rubStripY = 0.44f)
        BrazukaShared.addWipers(c, 0.87f, 0.77f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.78f, yFrontBot = 0.86f, wFrontBot = 0.78f,
                zFrontTop = 0.28f, yFrontTop = roofY, wFrontTop = 0.64f,
                zRearBot = -1.22f, yRearBot = 0.86f, wRearBot = 0.76f,
                zRearTop = -0.82f, yRearTop = roofY - 0.01f, wRearTop = 0.63f,
                midRoofZ = -0.27f, midRoofY = roofY + 0.01f, midRoofW = 0.64f,
                midBeltZ = -0.22f, midBeltY = 0.86f, midBeltW = 0.79f,
                roofCrownY = 0.014f, windshieldCrownZ = 0.018f, rearGlassCrownZ = 0.014f,
                aPillarWidthZ = 0.044f, bPillarZ = -0.26f, bPillarWidthZ = 0.048f,
                cPillarBotWidthZ = 0.165f, cPillarTopWidthZ = 0.135f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        c.addBody(MeshBuilder.createBox(1.56f, 0.42f, 0.07f), p, ty = 0.60f, tz = -2.08f)
        BrazukaShared.addWraparoundBumper(c, dark, halfW - 0.02f, 2.15f, 0.37f, 0.18f, 0.17f, 0.09f, true, rubStripCol = chrome)
        BrazukaShared.addWraparoundBumper(c, dark, halfW - 0.02f, -2.14f, 0.37f, 0.18f, 0.17f, 0.09f, false, rubStripCol = chrome)

        // Authentic Gol/Voyage Quadrado horizontal slatted black VW grille + round VW chrome badge
        c.addTrim(MeshBuilder.createBox(0.86f, 0.165f, 0.06f), grilleDark, ty = 0.59f, tz = 2.10f)
        for (gy in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.84f, 0.016f, 0.068f), 0xFF334155.toInt(), ty = 0.59f + gy * 0.028f, tz = 2.108f)
        }
        c.addChrome(MeshBuilder.createTorus(0.062f, 0.010f, 6, 14), chrome, ty = 0.59f, tz = 2.142f)
        c.addChrome(MeshBuilder.createBox(0.056f, 0.012f, 0.018f), chrome, ty = 0.59f, tz = 2.142f, rz = 0.85f)
        c.addChrome(MeshBuilder.createBox(0.056f, 0.012f, 0.018f), chrome, ty = 0.59f, tz = 2.142f, rz = -0.85f)

        // Rectangular VW headlamps + amber corner blinkers + horizontal Voyage tail lamps
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.32f, 0.165f, 0.07f), grilleDark, tx = side * 0.57f, ty = 0.59f, tz = 2.095f)
            c.addHead(MeshBuilder.createBox(0.24f, 0.125f, 0.048f), 0xFFFFF8DC.toInt(), tx = side * 0.54f, ty = 0.59f, tz = 2.115f)
            c.addAmber(MeshBuilder.createBox(0.07f, 0.125f, 0.05f), amber, tx = side * 0.70f, ty = 0.59f, tz = 2.10f, ry = side * 0.18f)
            c.addClearLens(MeshBuilder.createBox(0.28f, 0.135f, 0.018f), tx = side * 0.56f, ty = 0.59f, tz = 2.14f)

            c.addTrim(MeshBuilder.createBox(0.50f, 0.165f, 0.065f), grilleDark, tx = side * 0.50f, ty = 0.60f, tz = -2.10f)
            c.addTail(MeshBuilder.createBox(0.32f, 0.125f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.44f, ty = 0.60f, tz = -2.125f)
            c.addAmber(MeshBuilder.createBox(0.12f, 0.07f, 0.048f), amber, tx = side * 0.66f, ty = 0.625f, tz = -2.125f)
            c.addChrome(MeshBuilder.createBox(0.12f, 0.048f, 0.048f), 0xFFF8FAFC.toInt(), tx = side * 0.66f, ty = 0.565f, tz = -2.125f)
        }
        BrazukaShared.addExhaust(c, -0.44f, 0.24f, -2.22f, 0.046f)
        BrazukaShared.addPlates(c, extraDecals, 2.24f, 0.37f, -2.22f, 0.58f)

        return CarBlueprint(
            CarBodyStyle.VOYAGE, WheelStyle.DEEP_DISH,
            wheelR, 0.265f, trackX, frontAz, rearAz, roofY = roofY + 0.01f, hoodY = 0.86f, lengthZ = 4.32f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 2005 CHEVROLET PRISMA 1.4 ECONOFLEX — Celta-derived rounded notchback sedan
    // -----------------------------------------------------------------------------------------
    private fun buildChevyPrisma(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF141820.toInt(); val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val hl = 2.08f; val halfW = 0.875f; val wheelR = 0.34f
        val frontAz = 1.30f; val rearAz = -1.25f; val trackX = 0.88f; val roofY = 1.40f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.48f, 0.24f, -hl + 0.08f, 0.88f, -1.30f, 0.88f, 0.82f, 0.87f, hl - 0.08f, 0.65f, 0.13f,
            frontAz, rearAz, wheelR, trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.82f, yCowl = 0.89f, hwCowl = 0.80f,
                zFront = 2.06f, yFront = 0.66f, hwFront = 0.72f,
                crownY = 0.032f, noseDropY = 0.055f, centerRib = 0.012f, wrapZ = 0.082f
            ), p
        )
        // Smooth rounded notchback trunk deck
        c.addBody(
            BrazukaShared.buildFlatDeck(
                zStart = -1.24f, yStart = 0.92f, hwStart = 0.79f,
                zEnd = -2.06f, yEnd = 0.86f, hwEnd = 0.74f,
                crownY = 0.024f, dropY = 0.06f, dirZ = -1f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 2.06f, -2.06f, frontAz, rearAz, wheelR, 0.054f, halfW,
                    0.24f, 0.89f, 0.89f, 0.86f, 0.65f, 0.82f,
                    bulge = 0.034f, noseTaper = 0.10f, tailTaper = 0.085f, creaseRatio = 0.72f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.050f, halfW - 0.006f, 0.042f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.050f, halfW - 0.006f, 0.042f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, p, dark, p, yMirror = 0.91f, zMirror = 0.64f, isFourDoor = true)
        BrazukaShared.addWipers(c, 0.90f, 0.81f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.82f, yFrontBot = 0.89f, wFrontBot = 0.79f,
                zFrontTop = 0.24f, yFrontTop = roofY, wFrontTop = 0.64f,
                zRearBot = -1.24f, yRearBot = 0.92f, wRearBot = 0.76f,
                zRearTop = -0.82f, yRearTop = roofY - 0.01f, wRearTop = 0.63f,
                midRoofZ = -0.29f, midRoofY = roofY + 0.02f, midRoofW = 0.65f,
                midBeltZ = -0.24f, midBeltY = 0.90f, midBeltW = 0.81f,
                roofCrownY = 0.028f, windshieldCrownZ = 0.040f, rearGlassCrownZ = 0.024f,
                aPillarWidthZ = 0.048f, bPillarZ = -0.24f, bPillarWidthZ = 0.054f,
                cPillarBotWidthZ = 0.165f, cPillarTopWidthZ = 0.125f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        c.addBody(MeshBuilder.createBox(1.56f, 0.44f, 0.07f), p, ty = 0.64f, tz = -2.04f)
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, 2.09f, 0.36f, 0.24f, 0.20f, 0.16f, true)
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, -2.08f, 0.37f, 0.23f, 0.19f, 0.14f, false)
        c.addTrim(MeshBuilder.createBox(0.96f, 0.11f, 0.06f), grilleDark, ty = 0.30f, tz = 2.17f)

        // Signature Chevy Prisma split grille w/ chrome crossbar & gold bowtie
        c.addTrim(MeshBuilder.createBox(0.76f, 0.16f, 0.06f), grilleDark, ty = 0.60f, tz = 2.07f)
        c.addChrome(MeshBuilder.createBox(0.78f, 0.036f, 0.072f), chrome, ty = 0.60f, tz = 2.078f)
        BrazukaShared.addBowtieBadge(c, y = 0.60f, z = 2.11f, scale = 0.96f)
        BrazukaShared.addBowtieBadge(c, y = 0.80f, z = -2.085f, scale = 0.78f, ry = PI.toFloat())

        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.20f
            c.addTrim(MeshBuilder.createTaperedBox(0.36f, 0.15f, 0.08f, 0.86f, 0.90f), grilleDark, tx = side * 0.59f, ty = 0.61f, tz = 2.00f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.052f, 0.052f, 0.05f, 12), 0xFFFFF8DC.toInt(), tx = side * 0.53f, ty = 0.61f, tz = 2.04f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addHead(MeshBuilder.createCylinder(0.038f, 0.038f, 0.045f, 12), 0xFFE0F2FE.toInt(), tx = side * 0.64f, ty = 0.61f, tz = 2.015f, rx = PI.toFloat() * 0.5f, ry = yaw)
            c.addClearLens(MeshBuilder.createTaperedBox(0.35f, 0.14f, 0.02f, 0.88f, 0.90f), tx = side * 0.59f, ty = 0.61f, tz = 2.05f, ry = yaw)

            // Wide wraparound ruby Prisma taillights
            c.addTrim(MeshBuilder.createBox(0.46f, 0.17f, 0.07f), 0xFF450A0A.toInt(), tx = side * 0.54f, ty = 0.69f, tz = -2.045f, ry = -side * 0.14f)
            c.addTail(MeshBuilder.createBox(0.40f, 0.125f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.54f, ty = 0.69f, tz = -2.07f, ry = -side * 0.14f)
            c.addChrome(MeshBuilder.createBox(0.16f, 0.042f, 0.048f), 0xFFF8FAFC.toInt(), tx = side * 0.46f, ty = 0.67f, tz = -2.082f, ry = -side * 0.14f)
        }
        BrazukaShared.addExhaust(c, -0.44f, 0.24f, -2.16f, 0.042f)
        BrazukaShared.addPlates(c, extraDecals, 2.18f, 0.36f, -2.17f, 0.66f)

        return CarBlueprint(
            CarBodyStyle.SEDAN_BR, WheelStyle.MULTI_SPOKE_EURO,
            wheelR, 0.265f, trackX, frontAz, rearAz, roofY = roofY + 0.02f, hoodY = 0.89f, lengthZ = 4.26f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1995 CHEVROLET OMEGA CD 3.8 V6 — Long low executive RWD sedan, classic Brazilian icon
    // -----------------------------------------------------------------------------------------
    private fun buildChevyOmegaV6(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex
        val dark = 0xFF12161E.toInt()
        val grilleDark = 0xFF0A0D12.toInt()
        val chrome = 0xFFE2E8F0.toInt()
        val amber = 0xFFF59E0B.toInt()

        val hl = 2.34f
        val halfW = 0.895f
        val wheelR = 0.355f
        val frontAz = 1.44f
        val rearAz = -1.36f
        val trackX = 0.90f
        val roofY = 1.355f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.54f, 0.23f, -hl + 0.10f, 0.88f, -1.36f, 0.86f, 0.82f, 0.85f, hl - 0.10f, 0.63f, 0.11f,
            frontAz, rearAz, wheelR, trackX
        )

        // Long sleek executive hood with subtle power-dome center rib
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.82f, yCowl = 0.87f, hwCowl = 0.82f,
                zFront = 2.30f, yFront = 0.635f, hwFront = 0.74f,
                crownY = 0.026f, noseDropY = 0.055f, centerRib = 0.014f, wrapZ = 0.072f
            ), p
        )
        // Long squared-off executive trunk deck
        c.addBody(
            BrazukaShared.buildFlatDeck(
                zStart = -1.28f, yStart = 0.91f, hwStart = 0.81f,
                zEnd = -2.30f, yEnd = 0.85f, hwEnd = 0.75f,
                crownY = 0.020f, dropY = 0.055f, dirZ = -1f
            ), p
        )

        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 2.30f, -2.30f, frontAz, rearAz, wheelR, 0.052f, halfW,
                    0.23f, 0.89f, 0.875f, 0.855f, 0.63f, 0.82f,
                    bulge = 0.030f, noseTaper = 0.088f, tailTaper = 0.068f, creaseRatio = 0.69f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.048f, halfW - 0.006f, 0.040f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.048f, halfW - 0.006f, 0.040f), p)
            // Classic CD chrome side rub-strip accent
            c.addChrome(
                MeshBuilder.createBox(0.016f, 0.014f, 2.18f), chrome,
                tx = side * (halfW + 0.024f), ty = 0.48f, tz = 0.04f
            )
        }

        // Body-colored mirrors, 4-door handles, dark rub-strips, wipers
        BrazukaShared.addMirrorsAndDoors(
            c, halfW, p, dark, p,
            yMirror = 0.90f, zMirror = 0.64f,
            isFourDoor = true, rubStripCol = dark, rubStripY = 0.46f
        )
        BrazukaShared.addWipers(c, 0.88f, 0.81f)

        // Wide, low 4-door executive greenhouse (Opel Omega / Cadillac Catera proportions)
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.82f, yFrontBot = 0.87f, wFrontBot = 0.81f,
                zFrontTop = 0.22f, yFrontTop = roofY, wFrontTop = 0.67f,
                zRearBot = -1.28f, yRearBot = 0.91f, wRearBot = 0.78f,
                zRearTop = -0.84f, yRearTop = roofY - 0.005f, wRearTop = 0.66f,
                midRoofZ = -0.31f, midRoofY = roofY + 0.016f, midRoofW = 0.675f,
                midBeltZ = -0.25f, midBeltY = 0.89f, midBeltW = 0.825f,
                roofCrownY = 0.022f, windshieldCrownZ = 0.036f, rearGlassCrownZ = 0.022f,
                aPillarWidthZ = 0.048f, bPillarZ = -0.25f, bPillarWidthZ = 0.056f,
                cPillarBotWidthZ = 0.175f, cPillarTopWidthZ = 0.135f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )

        // Rear transom panel + subtle integrated decklid lip spoiler
        c.addBody(MeshBuilder.createBox(1.58f, 0.42f, 0.07f), p, ty = 0.63f, tz = -2.28f)
        c.addBody(MeshBuilder.createBox(1.48f, 0.036f, 0.105f), p, ty = 0.865f, tz = -2.275f, rx = -0.10f)

        // Wrap-around body-colored executive bumpers with dark protective trim & chrome molding
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, 2.32f, 0.35f, 0.22f, 0.20f, 0.15f, true, rubStripCol = dark)
        BrazukaShared.addWraparoundBumper(c, p, halfW - 0.02f, -2.31f, 0.36f, 0.22f, 0.20f, 0.14f, false, rubStripCol = dark)
        c.addChrome(MeshBuilder.createBox(1.54f, 0.014f, 0.03f), chrome, ty = 0.44f, tz = 2.42f)
        c.addChrome(MeshBuilder.createBox(1.54f, 0.014f, 0.03f), chrome, ty = 0.45f, tz = -2.41f)
        // Lower air dam & front fog lamps
        c.addTrim(MeshBuilder.createBox(1.06f, 0.095f, 0.06f), grilleDark, ty = 0.29f, tz = 2.39f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.20f, 0.08f, 0.05f), grilleDark, tx = side * 0.64f, ty = 0.29f, tz = 2.38f, ry = side * 0.16f)
            c.addHead(MeshBuilder.createBox(0.15f, 0.052f, 0.042f), 0xFFFFF8DC.toInt(), tx = side * 0.64f, ty = 0.29f, tz = 2.395f, ry = side * 0.16f)
        }

        // Signature Omega CD chrome-framed dark grille with horizontal split bar & gold Chevrolet bowtie
        c.addChrome(MeshBuilder.createBox(0.76f, 0.165f, 0.055f), chrome, ty = 0.565f, tz = 2.295f)
        c.addTrim(MeshBuilder.createBox(0.70f, 0.125f, 0.060f), grilleDark, ty = 0.565f, tz = 2.302f)
        c.addChrome(MeshBuilder.createBox(0.71f, 0.024f, 0.068f), chrome, ty = 0.565f, tz = 2.310f)
        BrazukaShared.addBowtieBadge(c, y = 0.565f, z = 2.348f, scale = 0.96f)
        BrazukaShared.addBowtieBadge(c, y = 0.785f, z = -2.325f, scale = 0.80f, ry = PI.toFloat())

        // Wide recessed glass headlamps + amber corner lenses & classic smoked tricolor wrap-around taillights
        for (side in floatArrayOf(-1f, 1f)) {
            val fYaw = side * 0.14f
            c.addTrim(MeshBuilder.createBox(0.39f, 0.145f, 0.075f), grilleDark, tx = side * 0.57f, ty = 0.565f, tz = 2.26f, ry = fYaw)
            c.addHead(MeshBuilder.createBox(0.29f, 0.105f, 0.048f), 0xFFFFF8DC.toInt(), tx = side * 0.54f, ty = 0.565f, tz = 2.285f, ry = fYaw)
            c.addAmber(MeshBuilder.createBox(0.085f, 0.105f, 0.050f), amber, tx = side * 0.74f, ty = 0.565f, tz = 2.242f, ry = side * 0.28f)
            c.addClearLens(MeshBuilder.createBox(0.34f, 0.12f, 0.02f), tx = side * 0.56f, ty = 0.565f, tz = 2.312f, ry = fYaw)

            // Wide smoked tricolor executive taillight strip
            val rYaw = -side * 0.10f
            c.addTrim(MeshBuilder.createBox(0.56f, 0.185f, 0.07f), 0xFF1A0808.toInt(), tx = side * 0.53f, ty = 0.655f, tz = -2.285f, ry = rYaw)
            c.addTail(MeshBuilder.createBox(0.34f, 0.128f, 0.048f), 0xFFDC2626.toInt(), tx = side * 0.48f, ty = 0.655f, tz = -2.312f, ry = rYaw)
            c.addAmber(MeshBuilder.createBox(0.16f, 0.068f, 0.048f), amber, tx = side * 0.70f, ty = 0.682f, tz = -2.295f, ry = rYaw)
            c.addChrome(MeshBuilder.createBox(0.16f, 0.054f, 0.048f), 0xFFF1F5F9.toInt(), tx = side * 0.70f, ty = 0.618f, tz = -2.295f, ry = rYaw)
        }
        // Dark smoked center rear trunk garnish between taillights
        c.addTrim(MeshBuilder.createBox(0.60f, 0.11f, 0.055f), 0xFF1E0B0E.toInt(), ty = 0.655f, tz = -2.302f)

        // Dual left chrome executive V6 exhaust tips
        BrazukaShared.addExhaust(c, -0.52f, 0.23f, -2.41f, 0.038f)
        BrazukaShared.addExhaust(c, -0.41f, 0.23f, -2.41f, 0.038f)
        BrazukaShared.addPlates(c, extraDecals, 2.43f, 0.35f, -2.34f, 0.655f)

        return CarBlueprint(
            CarBodyStyle.OMEGA_V6, WheelStyle.TWIN_5_MACHINED,
            wheelR, 0.265f, trackX, frontAz, rearAz, roofY = roofY + 0.016f, hoodY = 0.87f, lengthZ = 4.68f
        )
    }
}
