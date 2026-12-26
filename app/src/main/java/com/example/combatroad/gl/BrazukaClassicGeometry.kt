package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Authentic procedural low-poly geometry for classic '80s Brazilian icons:
 * - FIAT147 (1982 Fiat 147 1.3 Álcool): tiny boxy pioneer, offset black hood louver scoop,
 *   slanted 5-bar Fiat grille, square headlamps, flat vertical tail w/ horizontal lamps.
 * - CHEVETTE (1984 Chevrolet Chevette 1.4 RWD): long flat hood, split twin grille w/ bowtie,
 *   rectangular chrome-bezel lamps, crisp notchback trunk w/ lip & tri-color tail lamps.
 * - BRASILIA (1980 VW Brasília 1.3 Boxer): wide flat wedge nose, quad round headlamps in aluminum
 *   bezels, tall panoramic greenhouse, rear side boxer cooling louvers, flat vertical rear.
 * - CORCEL (1981 Ford Corcel II 1.4 Cupê): sleek long low 2-door fastback coupe, wide slatted
 *   black grille w/ Ford oval, sloped rear deck & 3-bar tri-color horizontal taillights.
 */
object BrazukaClassicGeometry {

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
            CarBodyStyle.FIAT147 -> buildFiat147(spec, c, extraDecals)
            CarBodyStyle.CHEVETTE -> buildChevette(spec, c, extraDecals)
            CarBodyStyle.BRASILIA -> buildBrasilia(spec, c, extraDecals)
            else -> buildCorcelII(spec, c, extraDecals)
        }
    }

    // -----------------------------------------------------------------------------------------
    // 1982 FIAT 147 1.3 ÁLCOOL — tiny boxy hatch w/ offset hood louver scoop
    // -----------------------------------------------------------------------------------------
    private fun buildFiat147(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF161A22.toInt(); val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val amber = 0xFFF59E0B.toInt()
        val hl = 1.78f; val halfW = 0.80f; val wheelR = 0.315f
        val frontAz = 1.13f; val rearAz = -1.14f; val trackX = 0.80f; val roofY = 1.40f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.36f, 0.24f, -hl + 0.08f, 0.82f, -1.56f, 0.83f, 0.72f, 0.83f, hl - 0.08f, 0.67f, 0.06f,
            frontAz, rearAz, wheelR, trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.72f, yCowl = 0.85f, hwCowl = 0.74f,
                zFront = 1.76f, yFront = 0.68f, hwFront = 0.70f,
                crownY = 0.014f, noseDropY = 0.055f, wrapZ = 0.025f
            ), p
        )
        // Signature Fiat 147 offset hood cooling louver scoop!
        c.addTrim(MeshBuilder.createBox(0.32f, 0.022f, 0.19f), dark, tx = 0.26f, ty = 0.81f, tz = 1.06f, rx = 0.15f)
        for (l in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.026f, 0.016f), 0xFF2B3240.toInt(), tx = 0.26f, ty = 0.816f, tz = 1.06f + l * 0.032f, rx = 0.15f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 1.76f, -1.76f, frontAz, rearAz, wheelR, 0.048f, halfW,
                    0.24f, 0.86f, 0.84f, 0.83f, 0.67f, 0.72f,
                    bulge = 0.014f, noseTaper = 0.042f, tailTaper = 0.035f, creaseRatio = 0.66f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.045f, halfW - 0.008f, 0.032f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.045f, halfW - 0.008f, 0.032f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, chrome, dark, chrome, yMirror = 0.88f, zMirror = 0.56f, rubStripCol = dark, rubStripY = 0.44f)
        BrazukaShared.addWipers(c, 0.86f, 0.71f)

        // Boxy upright tall cabin
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.72f, yFrontBot = 0.85f, wFrontBot = 0.72f,
                zFrontTop = 0.28f, yFrontTop = roofY, wFrontTop = 0.61f,
                zRearBot = -1.72f, yRearBot = 0.87f, wRearBot = 0.70f,
                zRearTop = -1.52f, yRearTop = roofY - 0.01f, wRearTop = 0.60f,
                midRoofZ = -0.62f, midRoofY = roofY + 0.01f, midRoofW = 0.61f,
                midBeltZ = -0.50f, midBeltY = 0.86f, midBeltW = 0.73f,
                roofCrownY = 0.014f, windshieldCrownZ = 0.018f, rearGlassCrownZ = 0.012f,
                aPillarWidthZ = 0.040f, bPillarZ = -0.34f, bPillarWidthZ = 0.042f,
                cPillarBotWidthZ = 0.135f, cPillarTopWidthZ = 0.11f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        // Flat boxy vertical tail
        c.addBody(MeshBuilder.createTaperedBox(1.52f, 0.52f, 0.08f, 0.98f, 0.98f), p, ty = 0.62f, tz = -1.73f)
        BrazukaShared.addWraparoundBumper(c, dark, halfW - 0.02f, 1.80f, 0.36f, 0.16f, 0.14f, 0.08f, true, cornerReturnLen = 0.30f)
        BrazukaShared.addWraparoundBumper(c, dark, halfW - 0.02f, -1.80f, 0.36f, 0.16f, 0.14f, 0.08f, false, cornerReturnLen = 0.30f)

        // Black slatted Fiat 147 grille + diagonal 5-bar chrome emblem
        c.addTrim(MeshBuilder.createBox(1.48f, 0.22f, 0.06f), grilleDark, ty = 0.56f, tz = 1.755f)
        for (slat in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.84f, 0.012f, 0.065f), 0xFF334155.toInt(), ty = 0.56f + slat * 0.036f, tz = 1.762f)
        }
        for (b in -2..2) {
            c.addChrome(MeshBuilder.createBox(0.018f, 0.072f, 0.026f), chrome, tx = b * 0.038f, ty = 0.56f, tz = 1.792f, rz = 0.32f)
        }
        // Square Fiat 147 headlamps + amber side indicators + boxy rear lamps
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createBox(0.24f, 0.165f, 0.05f), chrome, tx = side * 0.56f, ty = 0.56f, tz = 1.775f)
            c.addHead(MeshBuilder.createBox(0.20f, 0.13f, 0.048f), 0xFFFFF8DC.toInt(), tx = side * 0.56f, ty = 0.56f, tz = 1.790f)
            c.addClearLens(MeshBuilder.createBox(0.21f, 0.14f, 0.018f), tx = side * 0.56f, ty = 0.56f, tz = 1.814f)
            c.addAmber(MeshBuilder.createBox(0.085f, 0.052f, 0.05f), amber, tx = side * 0.58f, ty = 0.42f, tz = 1.78f)

            c.addTrim(MeshBuilder.createBox(0.28f, 0.14f, 0.06f), 0xFF3F0D12.toInt(), tx = side * 0.56f, ty = 0.57f, tz = -1.76f)
            c.addTail(MeshBuilder.createBox(0.16f, 0.105f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.52f, ty = 0.57f, tz = -1.782f)
            c.addAmber(MeshBuilder.createBox(0.075f, 0.105f, 0.048f), amber, tx = side * 0.65f, ty = 0.57f, tz = -1.782f)
        }
        BrazukaShared.addExhaust(c, -0.44f, 0.23f, -1.87f, 0.032f)
        BrazukaShared.addPlates(c, extraDecals, 1.87f, 0.36f, -1.87f, 0.56f)

        return CarBlueprint(
            CarBodyStyle.FIAT147, WheelStyle.TURBO_UNO_ALLOY,
            wheelR, 0.235f, trackX, frontAz, rearAz, roofY = roofY + 0.01f, hoodY = 0.85f, lengthZ = 3.66f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1984 CHEVROLET CHEVETTE 1.4 RWD — long boxy hood, split grille, notchback trunk
    // -----------------------------------------------------------------------------------------
    private fun buildChevette(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF141820.toInt(); val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val amber = 0xFFF59E0B.toInt()
        val hl = 2.12f; val halfW = 0.875f; val wheelR = 0.34f
        val frontAz = 1.38f; val rearAz = -1.30f; val trackX = 0.88f; val roofY = 1.33f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.46f, 0.24f, -hl + 0.08f, 0.82f, -1.24f, 0.82f, 0.72f, 0.83f, hl - 0.08f, 0.67f, 0.08f,
            frontAz, rearAz, wheelR, trackX
        )
        // Classic long boxy RWD hood
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.72f, yCowl = 0.84f, hwCowl = 0.81f,
                zFront = 2.10f, yFront = 0.68f, hwFront = 0.76f,
                crownY = 0.018f, noseDropY = 0.055f, centerRib = 0.016f, wrapZ = 0.045f
            ), p
        )
        // Distinct boxy notchback rear deck
        c.addBody(
            BrazukaShared.buildFlatDeck(
                zStart = -1.16f, yStart = 0.84f, hwStart = 0.80f,
                zEnd = -2.10f, yEnd = 0.76f, hwEnd = 0.75f,
                crownY = 0.014f, dropY = 0.055f, dirZ = -1f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 2.10f, -2.10f, frontAz, rearAz, wheelR, 0.052f, halfW,
                    0.24f, 0.79f, 0.83f, 0.83f, 0.68f, 0.72f,
                    bulge = 0.018f, noseTaper = 0.062f, tailTaper = 0.062f, creaseRatio = 0.70f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.048f, halfW - 0.006f, 0.036f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.048f, halfW - 0.006f, 0.036f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, dark, dark, chrome, yMirror = 0.86f, zMirror = 0.56f, rubStripCol = dark, rubStripY = 0.45f)
        BrazukaShared.addWipers(c, 0.85f, 0.71f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.72f, yFrontBot = 0.84f, wFrontBot = 0.78f,
                zFrontTop = 0.24f, yFrontTop = roofY, wFrontTop = 0.64f,
                zRearBot = -1.16f, yRearBot = 0.84f, wRearBot = 0.76f,
                zRearTop = -0.68f, yRearTop = roofY, wRearTop = 0.63f,
                midRoofZ = -0.22f, midRoofY = roofY + 0.012f, midRoofW = 0.64f,
                midBeltZ = -0.22f, midBeltY = 0.84f, midBeltW = 0.79f,
                roofCrownY = 0.018f, windshieldCrownZ = 0.022f, rearGlassCrownZ = 0.020f,
                aPillarWidthZ = 0.042f, bPillarZ = -0.28f, bPillarWidthZ = 0.046f,
                cPillarBotWidthZ = 0.16f, cPillarTopWidthZ = 0.125f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = chrome
            ), c
        )
        // Subtle sporty rear trunk lip
        c.addTrim(MeshBuilder.createBox(1.48f, 0.048f, 0.12f), dark, ty = 0.78f, tz = -2.06f)
        // Separate dark/chrome-trimmed wraparound bumpers
        BrazukaShared.addWraparoundBumper(c, chrome, halfW - 0.02f, 2.15f, 0.36f, 0.14f, 0.16f, 0.08f, true, cornerReturnLen = 0.34f, rubStripCol = dark)
        BrazukaShared.addWraparoundBumper(c, chrome, halfW - 0.02f, -2.14f, 0.36f, 0.14f, 0.16f, 0.08f, false, cornerReturnLen = 0.34f, rubStripCol = dark)

        // Split twin Chevette grille with center divider + gold Chevy bowtie
        c.addTrim(MeshBuilder.createBox(1.58f, 0.22f, 0.07f), grilleDark, ty = 0.56f, tz = 2.09f)
        c.addBody(MeshBuilder.createBox(0.08f, 0.22f, 0.08f), p, ty = 0.56f, tz = 2.10f)
        BrazukaShared.addBowtieBadge(c, y = 0.56f, z = 2.14f, scale = 0.85f)
        // Flat rear fascia panel
        c.addBody(MeshBuilder.createBox(1.56f, 0.38f, 0.06f), p, ty = 0.56f, tz = -2.08f)

        // Rectangular headlamps w/ chrome bezels + classic wide tri-color Chevette taillights
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createBox(0.30f, 0.165f, 0.06f), chrome, tx = side * 0.58f, ty = 0.565f, tz = 2.108f)
            c.addHead(MeshBuilder.createBox(0.24f, 0.125f, 0.048f), 0xFFFFF8DC.toInt(), tx = side * 0.58f, ty = 0.565f, tz = 2.126f)
            c.addClearLens(MeshBuilder.createBox(0.26f, 0.14f, 0.018f), tx = side * 0.58f, ty = 0.565f, tz = 2.15f)
            c.addAmber(MeshBuilder.createBox(0.065f, 0.125f, 0.055f), amber, tx = side * 0.74f, ty = 0.565f, tz = 2.105f, ry = side * 0.22f)

            c.addTrim(MeshBuilder.createBox(0.46f, 0.14f, 0.065f), grilleDark, tx = side * 0.52f, ty = 0.565f, tz = -2.10f)
            c.addTail(MeshBuilder.createBox(0.22f, 0.105f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.44f, ty = 0.565f, tz = -2.125f)
            c.addAmber(MeshBuilder.createBox(0.11f, 0.105f, 0.048f), amber, tx = side * 0.62f, ty = 0.565f, tz = -2.125f)
            c.addChrome(MeshBuilder.createBox(0.08f, 0.105f, 0.048f), 0xFFF8FAFC.toInt(), tx = side * 0.71f, ty = 0.565f, tz = -2.125f)
        }
        BrazukaShared.addExhaust(c, -0.46f, 0.23f, -2.21f, 0.044f)
        BrazukaShared.addPlates(c, extraDecals, 2.23f, 0.35f, -2.22f, 0.35f)

        return CarBlueprint(
            CarBodyStyle.CHEVETTE, WheelStyle.BBS_GOLD_MESH,
            wheelR, 0.265f, trackX, frontAz, rearAz, roofY = roofY + 0.01f, hoodY = 0.84f, lengthZ = 4.30f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1980 VW BRASÍLIA 1.3 BOXER — quad round lamps, wide wedge nose, rear boxer louvers
    // -----------------------------------------------------------------------------------------
    private fun buildBrasilia(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF141820.toInt(); val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val amber = 0xFFF59E0B.toInt()
        val hl = 1.98f; val halfW = 0.875f; val wheelR = 0.335f
        val frontAz = 1.24f; val rearAz = -1.24f; val trackX = 0.88f; val roofY = 1.38f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.48f, 0.24f, -hl + 0.08f, 0.83f, -1.78f, 0.83f, 0.82f, 0.83f, hl - 0.08f, 0.63f, 0.06f,
            frontAz, rearAz, wheelR, trackX
        )
        // Signature wide low flat VW Brasília nose hood
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.82f, yCowl = 0.84f, hwCowl = 0.82f,
                zFront = 1.96f, yFront = 0.64f, hwFront = 0.80f,
                crownY = 0.016f, noseDropY = 0.055f, centerRib = 0.012f, wrapZ = 0.032f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 1.96f, -1.96f, frontAz, rearAz, wheelR, 0.050f, halfW,
                    0.24f, 0.86f, 0.84f, 0.82f, 0.64f, 0.82f,
                    bulge = 0.018f, noseTaper = 0.040f, tailTaper = 0.040f, creaseRatio = 0.68f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.046f, halfW - 0.008f, 0.032f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.046f, halfW - 0.008f, 0.032f), p)
            // Iconic VW Brasília side rear-engine cooling louvers behind C-pillar!
            for (lv in 0..4) {
                c.addTrim(MeshBuilder.createBox(0.025f, 0.16f, 0.022f), grilleDark, tx = side * (halfW + 0.014f), ty = 0.72f, tz = -1.52f - lv * 0.055f)
            }
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, chrome, dark, chrome, yMirror = 0.87f, zMirror = 0.62f, rubStripCol = chrome, rubStripY = 0.44f)
        BrazukaShared.addWipers(c, 0.85f, 0.81f)

        // Wide crisp panoramic Brasília greenhouse
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.82f, yFrontBot = 0.84f, wFrontBot = 0.80f,
                zFrontTop = 0.34f, yFrontTop = roofY, wFrontTop = 0.69f,
                zRearBot = -1.92f, yRearBot = 0.86f, wRearBot = 0.78f,
                zRearTop = -1.72f, yRearTop = roofY - 0.01f, wRearTop = 0.68f,
                midRoofZ = -0.68f, midRoofY = roofY + 0.01f, midRoofW = 0.69f,
                midBeltZ = -0.55f, midBeltY = 0.85f, midBeltW = 0.81f,
                roofCrownY = 0.014f, windshieldCrownZ = 0.018f, rearGlassCrownZ = 0.014f,
                aPillarWidthZ = 0.040f, bPillarZ = -0.34f, bPillarWidthZ = 0.042f,
                cPillarBotWidthZ = 0.14f, cPillarTopWidthZ = 0.115f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = chrome
            ), c
        )
        // Flat boxy vertical tail + rear boxer engine cooling grille
        c.addBody(MeshBuilder.createBox(1.66f, 0.48f, 0.07f), p, ty = 0.62f, tz = -1.94f)
        c.addTrim(MeshBuilder.createBox(1.10f, 0.09f, 0.04f), grilleDark, ty = 0.79f, tz = -1.97f)
        // Thin chrome bumpers w/ classic black rubber overriders
        BrazukaShared.addWraparoundBumper(c, chrome, halfW - 0.02f, 2.00f, 0.35f, 0.12f, 0.13f, 0.05f, true, cornerReturnLen = 0.30f, rubStripCol = dark)
        BrazukaShared.addWraparoundBumper(c, chrome, halfW - 0.02f, -2.00f, 0.35f, 0.12f, 0.13f, 0.05f, false, cornerReturnLen = 0.30f, rubStripCol = dark)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.065f, 0.21f, 0.09f), dark, tx = side * 0.44f, ty = 0.36f, tz = 2.04f)
            c.addTrim(MeshBuilder.createBox(0.065f, 0.21f, 0.09f), dark, tx = side * 0.44f, ty = 0.36f, tz = -2.04f)
        }
        // Unmistakable VW Brasília quad round headlamps in wide bezels + round VW badge
        c.addTrim(MeshBuilder.createBox(1.62f, 0.22f, 0.06f), 0xFFCBD5E1.toInt(), ty = 0.54f, tz = 1.955f)
        c.addTrim(MeshBuilder.createBox(0.62f, 0.18f, 0.068f), grilleDark, ty = 0.54f, tz = 1.96f)
        c.addChrome(MeshBuilder.createTorus(0.062f, 0.010f, 6, 14), chrome, ty = 0.54f, tz = 1.995f)
        for (side in floatArrayOf(-1f, 1f)) {
            for (hx in floatArrayOf(0.46f, 0.68f)) {
                c.addChrome(MeshBuilder.createTorus(0.068f, 0.011f, 6, 14), chrome, tx = side * hx, ty = 0.54f, tz = 1.99f)
                c.addHead(MeshBuilder.createCylinder(0.062f, 0.062f, 0.046f, 14), 0xFFFFF8DC.toInt(), tx = side * hx, ty = 0.54f, tz = 1.988f, rx = PI.toFloat() * 0.5f)
            }
            c.addAmber(MeshBuilder.createBox(0.11f, 0.045f, 0.05f), amber, tx = side * 0.57f, ty = 0.39f, tz = 1.98f)
            // Classic wide ribbed horizontal Brasília taillights
            c.addTrim(MeshBuilder.createBox(0.44f, 0.145f, 0.065f), grilleDark, tx = side * 0.56f, ty = 0.56f, tz = -1.965f)
            c.addTail(MeshBuilder.createBox(0.24f, 0.11f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.48f, ty = 0.56f, tz = -1.99f)
            c.addAmber(MeshBuilder.createBox(0.14f, 0.11f, 0.048f), amber, tx = side * 0.69f, ty = 0.56f, tz = -1.99f)
        }
        // Classic twin VW boxer pea-shooter tailpipes!
        BrazukaShared.addExhaust(c, -0.32f, 0.22f, -2.07f, 0.032f)
        BrazukaShared.addExhaust(c, 0.32f, 0.22f, -2.07f, 0.032f)
        BrazukaShared.addPlates(c, extraDecals, 2.08f, 0.35f, -2.07f, 0.48f)

        return CarBlueprint(
            CarBodyStyle.BRASILIA, WheelStyle.MUSCLE_5SPOKE,
            wheelR, 0.255f, trackX, frontAz, rearAz, roofY = roofY + 0.01f, hoodY = 0.84f, lengthZ = 4.06f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1981 FORD CORCEL II 1.4 CUPÊ — sleek long low 2-door fastback coupe
    // -----------------------------------------------------------------------------------------
    private fun buildCorcelII(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex; val dark = 0xFF141820.toInt(); val grilleDark = 0xFF0A0D13.toInt()
        val chrome = 0xFFDCE4EE.toInt(); val fordBlue = 0xFF1D4ED8.toInt(); val amber = 0xFFF59E0B.toInt()
        val hl = 2.22f; val halfW = 0.91f; val wheelR = 0.345f
        val frontAz = 1.38f; val rearAz = -1.32f; val trackX = 0.91f; val roofY = 1.30f

        BrazukaShared.addUnderbodyAndLiners(
            c, 1.54f, 0.23f, -hl + 0.08f, 0.80f, -1.36f, 0.82f, 0.72f, 0.82f, hl - 0.08f, 0.66f, 0.08f,
            frontAz, rearAz, wheelR, trackX
        )
        // Long sleek flat hood with bold power crease
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.72f, yCowl = 0.83f, hwCowl = 0.84f,
                zFront = 2.20f, yFront = 0.67f, hwFront = 0.79f,
                crownY = 0.018f, noseDropY = 0.055f, centerRib = 0.018f, wrapZ = 0.042f
            ), p
        )
        // Sleek slanted coupe rear deck
        c.addBody(
            BrazukaShared.buildFlatDeck(
                zStart = -1.28f, yStart = 0.82f, hwStart = 0.82f,
                zEnd = -2.20f, yEnd = 0.72f, hwEnd = 0.77f,
                crownY = 0.014f, dropY = 0.06f, dirZ = -1f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side, 2.20f, -2.20f, frontAz, rearAz, wheelR, 0.052f, halfW,
                    0.23f, 0.76f, 0.82f, 0.82f, 0.66f, 0.72f,
                    bulge = 0.022f, noseTaper = 0.06f, tailTaper = 0.065f, creaseRatio = 0.72f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.048f, halfW - 0.006f, 0.036f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.048f, halfW - 0.006f, 0.036f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, dark, dark, chrome, yMirror = 0.85f, zMirror = 0.56f, rubStripCol = dark, rubStripY = 0.44f)
        BrazukaShared.addWipers(c, 0.84f, 0.71f)

        // Low fastback Corcel II greenhouse!
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.72f, yFrontBot = 0.83f, wFrontBot = 0.81f,
                zFrontTop = 0.16f, yFrontTop = roofY, wFrontTop = 0.66f,
                zRearBot = -1.28f, yRearBot = 0.82f, wRearBot = 0.79f,
                zRearTop = -0.72f, yRearTop = roofY, wRearTop = 0.65f,
                midRoofZ = -0.28f, midRoofY = roofY + 0.012f, midRoofW = 0.66f,
                midBeltZ = -0.28f, midBeltY = 0.83f, midBeltW = 0.82f,
                roofCrownY = 0.016f, windshieldCrownZ = 0.024f, rearGlassCrownZ = 0.020f,
                aPillarWidthZ = 0.042f, bPillarZ = -0.34f, bPillarWidthZ = 0.046f,
                cPillarBotWidthZ = 0.22f, cPillarTopWidthZ = 0.14f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = chrome
            ), c
        )
        c.addBody(MeshBuilder.createBox(1.62f, 0.36f, 0.06f), p, ty = 0.54f, tz = -2.18f)
        BrazukaShared.addWraparoundBumper(c, chrome, halfW - 0.02f, 2.24f, 0.35f, 0.14f, 0.15f, 0.07f, true, cornerReturnLen = 0.38f, rubStripCol = dark)
        BrazukaShared.addWraparoundBumper(c, chrome, halfW - 0.02f, -2.24f, 0.35f, 0.14f, 0.15f, 0.07f, false, cornerReturnLen = 0.38f, rubStripCol = dark)

        // Wide horizontal slatted black Corcel II grille w/ blue Ford oval badge
        c.addTrim(MeshBuilder.createBox(1.66f, 0.22f, 0.07f), grilleDark, ty = 0.555f, tz = 2.19f)
        for (gy in -2..2) {
            c.addTrim(MeshBuilder.createBox(0.92f, 0.014f, 0.078f), 0xFF334155.toInt(), ty = 0.555f + gy * 0.036f, tz = 2.198f)
        }
        c.addChrome(MeshBuilder.createSphere(0.058f, 12, 8), chrome, ty = 0.555f, tz = 2.24f, sx = 1.4f, sy = 0.65f, sz = 0.35f)
        c.addBody(MeshBuilder.createSphere(0.048f, 12, 8), fordBlue, ty = 0.555f, tz = 2.246f, sx = 1.35f, sy = 0.58f, sz = 0.35f)

        // Wide rectangular headlamps + iconic 3-bar Corcel II horizontal taillights!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createBox(0.32f, 0.16f, 0.055f), chrome, tx = side * 0.60f, ty = 0.56f, tz = 2.206f)
            c.addHead(MeshBuilder.createBox(0.26f, 0.12f, 0.048f), 0xFFFFF8DC.toInt(), tx = side * 0.60f, ty = 0.56f, tz = 2.222f)
            c.addClearLens(MeshBuilder.createBox(0.28f, 0.135f, 0.018f), tx = side * 0.60f, ty = 0.56f, tz = 2.248f)
            c.addAmber(MeshBuilder.createBox(0.068f, 0.12f, 0.052f), amber, tx = side * 0.77f, ty = 0.56f, tz = 2.20f, ry = side * 0.20f)

            // Signature 3-segment Corcel II rear tail lamp clusters framed in chrome
            c.addChrome(MeshBuilder.createBox(0.54f, 0.155f, 0.062f), chrome, tx = side * 0.52f, ty = 0.555f, tz = -2.20f)
            c.addTail(MeshBuilder.createBox(0.15f, 0.115f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.35f, ty = 0.555f, tz = -2.225f)
            c.addTail(MeshBuilder.createBox(0.15f, 0.115f, 0.048f), 0xFFEF4444.toInt(), tx = side * 0.52f, ty = 0.555f, tz = -2.225f)
            c.addAmber(MeshBuilder.createBox(0.15f, 0.115f, 0.048f), amber, tx = side * 0.69f, ty = 0.555f, tz = -2.225f)
        }
        BrazukaShared.addExhaust(c, -0.48f, 0.22f, -2.31f, 0.044f)
        BrazukaShared.addPlates(c, extraDecals, 2.32f, 0.34f, -2.32f, 0.54f)

        return CarBlueprint(
            CarBodyStyle.CORCEL, WheelStyle.MUSCLE_5SPOKE,
            wheelR, 0.27f, trackX, frontAz, rearAz, roofY = roofY + 0.01f, hoodY = 0.83f, lengthZ = 4.50f
        )
    }
}
