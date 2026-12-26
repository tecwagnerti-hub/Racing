package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Authentic procedural low-poly geometry for modern Brazilian compact hatches:
 * - CORSA_WIND (1995 Chevrolet Corsa Wind 1.0): rounded jellybean hatch, oval Chevy grille,
 *   matte-black corner bumpers, almond headlights, high corner taillights.
 * - PALIO_BR (1997 Fiat Palio 1.0 Fiasa): Giugiaro rounded-wedge hatch, wide slender Fiat grille,
 *   big trapezoidal headlamps, tall vertical curved taillights flanking the rear glass.
 * - KA_BARATINHA (1998 Ford Ka "Baratinha" 1.0): iconic New Edge egg/bubble shape, wide dark plastic
 *   bumpers flowing into flared arches, smiling oval Ford grille, round frog-eye lamps, tiny rear.
 * - CELTA_BR (2001 Chevrolet Celta 1.0 VHC): authentic stock G1 compact (distinct from tuned GOL99).
 */
object BrazukaModernHatchGeometry {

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
        val dark = 0xFF141820.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            spec.primaryHex, dark, chrome,
            defaultTail = 0xFFEF4444.toInt(), defaultAmber = 0xFFF59E0B.toInt(),
            glassParts = glassParts, clearLensParts = clearLensParts
        )
        return when (spec.bodyStyle) {
            CarBodyStyle.CORSA_WIND -> buildCorsaWind(spec, c, extraDecals)
            CarBodyStyle.PALIO_BR -> buildPalioG1(spec, c, extraDecals)
            CarBodyStyle.KA_BARATINHA -> buildFordKa(spec, c, extraDecals)
            else -> buildCeltaStock(spec, c, extraDecals)
        }
    }

    // -----------------------------------------------------------------------------------------
    // 1995 CHEVROLET CORSA WIND 1.0 — iconic rounded jellybean compact
    // -----------------------------------------------------------------------------------------
    private fun buildCorsaWind(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex
        val dark = 0xFF171B22.toInt()
        val plastic = 0xFF20252E.toInt()
        val grilleDark = 0xFF0A0E14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val amber = 0xFFF59E0B.toInt()

        val hl = 1.88f; val halfW = 0.855f; val wheelR = 0.33f
        val frontAz = 1.24f; val rearAz = -1.21f; val trackX = 0.86f
        val roofY = 1.41f

        BrazukaShared.addUnderbodyAndLiners(
            c, bodyWidth = 1.44f, yBottom = 0.24f,
            zRear = -hl + 0.08f, yRearTop = 0.86f, zRearTop = -1.56f,
            yBeltMid = 0.86f, zCowl = 0.78f, yCowlTop = 0.86f,
            zFront = hl - 0.08f, yFrontTop = 0.65f, topTaperX = 0.14f,
            frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, trackX = trackX
        )

        // Rounded jellybean hood sloping down into signature oval grille
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.78f, yCowl = 0.88f, hwCowl = 0.79f,
                zFront = 1.86f, yFront = 0.65f, hwFront = 0.68f,
                crownY = 0.048f, noseDropY = 0.06f, wrapZ = 0.095f, creaseAtEdge = false
            ), p
        )
        // Smooth rounded flanks with gentle waist curve & wide plastic arch trim
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side = side, zFront = 1.86f, zRear = -1.86f,
                    frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, archClearance = 0.055f,
                    halfW = halfW, yRocker = 0.24f, yBeltRear = 0.90f, yBeltMid = 0.87f, yBeltFront = 0.86f,
                    yNoseTop = 0.64f, zCowl = 0.78f, bulge = 0.042f, noseTaper = 0.12f, tailTaper = 0.10f,
                    creaseRatio = 0.62f, creaseRow = -1
                ), p
            )
            // Classic Corsa Wind dark plastic rounded arch flares + side rub strip
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.052f, halfW - 0.008f, 0.046f), plastic)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.052f, halfW - 0.008f, 0.046f), plastic)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, p, dark, dark, yMirror = 0.90f, zMirror = 0.62f, rubStripCol = plastic, rubStripY = 0.44f)
        BrazukaShared.addWipers(c, 0.90f, 0.77f)

        // Rounded Corsa bubble greenhouse
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.79f, yFrontBot = 0.88f, wFrontBot = 0.77f,
                zFrontTop = 0.20f, yFrontTop = roofY - 0.01f, wFrontTop = 0.63f,
                zRearBot = -1.78f, yRearBot = 0.92f, wRearBot = 0.74f,
                zRearTop = -1.36f, yRearTop = roofY - 0.02f, wRearTop = 0.61f,
                midRoofZ = -0.58f, midRoofY = roofY + 0.01f, midRoofW = 0.64f,
                midBeltZ = -0.45f, midBeltY = 0.89f, midBeltW = 0.79f,
                roofCrownY = 0.036f, windshieldCrownZ = 0.045f, rearGlassCrownZ = 0.030f,
                aPillarWidthZ = 0.048f, bPillarZ = -0.34f, bPillarWidthZ = 0.055f,
                cPillarBotWidthZ = 0.16f, cPillarTopWidthZ = 0.11f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        // Rear curved hatch panel
        val hatchXs = floatArrayOf(-0.76f, -0.44f, 0f, 0.44f, 0.76f)
        val hatchGrid = listOf(
            hatchXs.map { x -> floatArrayOf(x, 0.38f, -1.86f + x * x * 0.14f) },
            hatchXs.map { x -> floatArrayOf(x * 0.98f, 0.68f, -1.88f + x * x * 0.15f) },
            hatchXs.map { x -> floatArrayOf(x * 0.95f, 0.92f, -1.78f + x * x * 0.14f) }
        )
        c.addBody(MeshBuilder.createSmoothGrid(hatchGrid, outX = 0f, outY = 0.16f, outZ = -1f), p)

        // Separate chunky dark plastic rounded front/rear bumpers (iconic Corsa Wind!)
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.03f, 1.90f, 0.36f, 0.24f, 0.20f, 0.18f, isFront = true)
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.03f, -1.89f, 0.36f, 0.22f, 0.18f, 0.16f, isFront = false)
        // Lower front radiator slot inside bumper
        c.addTrim(MeshBuilder.createBox(0.92f, 0.09f, 0.06f), grilleDark, ty = 0.31f, tz = 1.98f)

        // Signature Corsa oval/rounded-trapezoid grille w/ horizontal bar + gold Chevy bowtie
        c.addTrim(MeshBuilder.createTaperedBox(0.66f, 0.14f, 0.06f, 0.86f, 1.0f), grilleDark, ty = 0.59f, tz = 1.88f)
        c.addTrim(MeshBuilder.createBox(0.64f, 0.026f, 0.072f), plastic, ty = 0.59f, tz = 1.888f)
        BrazukaShared.addBowtieBadge(c, y = 0.59f, z = 1.918f, scale = 0.85f)

        // Rounded almond Corsa headlamps + amber outer turn signals behind clear glass lenses
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.22f
            c.addTrim(MeshBuilder.createTaperedBox(0.32f, 0.155f, 0.075f, 0.84f, 0.90f), grilleDark, tx = side * 0.56f, ty = 0.595f, tz = 1.81f, ry = yaw)
            c.addHead(MeshBuilder.createTaperedBox(0.21f, 0.11f, 0.048f, 0.86f, 0.90f), 0xFFFFF8DC.toInt(), tx = side * 0.525f, ty = 0.595f, tz = 1.842f, ry = yaw)
            c.addAmber(MeshBuilder.createTaperedBox(0.085f, 0.115f, 0.05f, 0.82f, 0.90f), amber, tx = side * 0.675f, ty = 0.595f, tz = 1.795f, ry = side * 0.34f)
            c.addClearLens(MeshBuilder.createTaperedBox(0.31f, 0.145f, 0.020f, 0.85f, 0.90f), tx = side * 0.56f, ty = 0.595f, tz = 1.86f, ry = yaw)

            // Signature Corsa Wind tall rounded corner taillights flanking the hatch glass
            c.addTrim(MeshBuilder.createTaperedBox(0.17f, 0.34f, 0.08f, 0.72f, 0.90f), 0xFF3F0D12.toInt(), tx = side * 0.70f, ty = 0.77f, tz = -1.83f, ry = -side * 0.18f)
            c.addTail(MeshBuilder.createTaperedBox(0.135f, 0.22f, 0.05f, 0.76f, 0.92f), 0xFFEF4444.toInt(), tx = side * 0.70f, ty = 0.73f, tz = -1.855f, ry = -side * 0.18f)
            c.addAmber(MeshBuilder.createBox(0.125f, 0.07f, 0.048f), amber, tx = side * 0.70f, ty = 0.87f, tz = -1.848f, ry = -side * 0.18f)
        }
        BrazukaShared.addBowtieBadge(c, y = 0.80f, z = -1.895f, scale = 0.68f, ry = PI.toFloat())
        BrazukaShared.addExhaust(c, -0.44f, 0.24f, -1.96f, 0.036f)
        BrazukaShared.addPlates(c, extraDecals, 1.985f, 0.39f, -1.97f, 0.44f)

        return CarBlueprint(
            CarBodyStyle.CORSA_WIND, WheelStyle.RACING_ALLOY,
            wheelR, 0.255f, trackX, frontAz, rearAz, roofY = roofY + 0.02f, hoodY = 0.88f, lengthZ = 3.84f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1997 FIAT PALIO 1.0 FIASA — Giugiaro rounded-wedge hatch w/ tall vertical tail lamps
    // -----------------------------------------------------------------------------------------
    private fun buildPalioG1(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex
        val s = spec.secondaryHex
        val dark = 0xFF141820.toInt()
        val grilleDark = 0xFF0A0D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val fiatBlue = 0xFF1E3A8A.toInt()

        val hl = 1.92f; val halfW = 0.88f; val wheelR = 0.34f
        val frontAz = 1.25f; val rearAz = -1.23f; val trackX = 0.88f
        val roofY = 1.43f

        BrazukaShared.addUnderbodyAndLiners(
            c, bodyWidth = 1.48f, yBottom = 0.25f,
            zRear = -hl + 0.08f, yRearTop = 0.90f, zRearTop = -1.62f,
            yBeltMid = 0.89f, zCowl = 0.80f, yCowlTop = 0.89f,
            zFront = hl - 0.08f, yFrontTop = 0.67f, topTaperX = 0.13f,
            frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, trackX = trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.80f, yCowl = 0.91f, hwCowl = 0.81f,
                zFront = 1.90f, yFront = 0.67f, hwFront = 0.72f,
                crownY = 0.038f, noseDropY = 0.06f, centerRib = 0.012f, wrapZ = 0.075f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            // Wedge rising beltline characteristic of Giugiaro's Palio G1
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side = side, zFront = 1.90f, zRear = -1.89f,
                    frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, archClearance = 0.055f,
                    halfW = halfW, yRocker = 0.25f, yBeltRear = 0.96f, yBeltMid = 0.90f, yBeltFront = 0.88f,
                    yNoseTop = 0.66f, zCowl = 0.80f, bulge = 0.036f, noseTaper = 0.105f, tailTaper = 0.082f,
                    creaseRatio = 0.72f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.054f, halfW - 0.006f, 0.042f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.054f, halfW - 0.006f, 0.042f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, p, dark, dark, yMirror = 0.91f, zMirror = 0.62f, isFourDoor = true, rubStripCol = dark, rubStripY = 0.48f)
        BrazukaShared.addWipers(c, 0.92f, 0.79f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.82f, yFrontBot = 0.90f, wFrontBot = 0.79f,
                zFrontTop = 0.22f, yFrontTop = roofY, wFrontTop = 0.65f,
                zRearBot = -1.82f, yRearBot = 0.96f, wRearBot = 0.76f,
                zRearTop = -1.42f, yRearTop = roofY - 0.01f, wRearTop = 0.63f,
                midRoofZ = -0.60f, midRoofY = roofY + 0.02f, midRoofW = 0.66f,
                midBeltZ = -0.45f, midBeltY = 0.92f, midBeltW = 0.81f,
                roofCrownY = 0.030f, windshieldCrownZ = 0.042f, rearGlassCrownZ = 0.024f,
                aPillarWidthZ = 0.048f, bPillarZ = -0.26f, bPillarWidthZ = 0.055f,
                cPillarBotWidthZ = 0.165f, cPillarTopWidthZ = 0.115f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        // Rear hatch panel
        val xs = floatArrayOf(-0.79f, -0.46f, 0f, 0.46f, 0.79f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xs.map { x -> floatArrayOf(x, 0.40f, -1.89f + x * x * 0.12f) },
                    xs.map { x -> floatArrayOf(x * 0.98f, 0.70f, -1.91f + x * x * 0.13f) },
                    xs.map { x -> floatArrayOf(x * 0.95f, 0.96f, -1.82f + x * x * 0.12f) }
                ), outX = 0f, outY = 0.16f, outZ = -1f
            ), p
        )
        // Separate painted bumpers with black rub strips & lower intake slits
        BrazukaShared.addWraparoundBumper(c, s, halfW - 0.02f, 1.94f, 0.37f, 0.25f, 0.20f, 0.16f, isFront = true, rubStripCol = dark)
        BrazukaShared.addWraparoundBumper(c, s, halfW - 0.02f, -1.92f, 0.38f, 0.23f, 0.18f, 0.14f, isFront = false, rubStripCol = dark)
        c.addTrim(MeshBuilder.createBox(1.06f, 0.085f, 0.06f), grilleDark, ty = 0.28f, tz = 2.02f)

        // Palio G1 signature wide slender grille + angled Fiat silver bars emblem
        c.addTrim(MeshBuilder.createBox(0.76f, 0.115f, 0.06f), grilleDark, ty = 0.61f, tz = 1.91f)
        for (b in -2..2) {
            c.addChrome(MeshBuilder.createBox(0.018f, 0.065f, 0.024f), chrome, tx = b * 0.036f, ty = 0.61f, tz = 1.942f, rz = 0.30f)
        }
        // Large Palio trapezoidal headlamps + corner blinkers
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.18f
            c.addTrim(MeshBuilder.createTaperedBox(0.36f, 0.165f, 0.08f, 0.88f, 0.90f), grilleDark, tx = side * 0.59f, ty = 0.615f, tz = 1.855f, ry = yaw)
            c.addHead(MeshBuilder.createTaperedBox(0.26f, 0.12f, 0.05f, 0.90f, 0.92f), 0xFFFFF8DC.toInt(), tx = side * 0.555f, ty = 0.615f, tz = 1.886f, ry = yaw)
            c.addAmber(MeshBuilder.createBox(0.08f, 0.115f, 0.05f), 0xFFF59E0B.toInt(), tx = side * 0.725f, ty = 0.615f, tz = 1.835f, ry = side * 0.30f)
            c.addClearLens(MeshBuilder.createTaperedBox(0.35f, 0.155f, 0.02f, 0.88f, 0.90f), tx = side * 0.59f, ty = 0.615f, tz = 1.906f, ry = yaw)

            // Iconic Palio G1 tall curved vertical corner taillights framing the hatch window
            c.addTrim(MeshBuilder.createTaperedBox(0.15f, 0.42f, 0.07f, 0.76f, 0.90f), 0xFF3F0D12.toInt(), tx = side * 0.71f, ty = 1.13f, tz = -1.67f, rx = 0.71f, ry = -side * 0.12f)
            c.addTail(MeshBuilder.createTaperedBox(0.115f, 0.28f, 0.048f, 0.78f, 0.92f), 0xFFEF4444.toInt(), tx = side * 0.71f, ty = 1.09f, tz = -1.695f, rx = 0.71f, ry = -side * 0.12f)
            c.addChrome(MeshBuilder.createBox(0.105f, 0.068f, 0.048f), 0xFFF8FAFC.toInt(), tx = side * 0.71f, ty = 1.24f, tz = -1.59f, rx = 0.71f, ry = -side * 0.12f)
        }
        // Small round Fiat rear badge
        c.addChrome(MeshBuilder.createCylinder(0.048f, 0.048f, 0.025f, 12), chrome, ty = 0.84f, tz = -1.915f, rx = PI.toFloat() * 0.5f)
        c.addBody(MeshBuilder.createCylinder(0.038f, 0.038f, 0.028f, 12), fiatBlue, ty = 0.84f, tz = -1.919f, rx = PI.toFloat() * 0.5f)
        BrazukaShared.addExhaust(c, -0.45f, 0.25f, -1.99f, 0.040f)
        BrazukaShared.addPlates(c, extraDecals, 2.04f, 0.38f, -1.99f, 0.62f)

        return CarBlueprint(
            CarBodyStyle.PALIO_BR, WheelStyle.RACING_ALLOY,
            wheelR, 0.26f, trackX, frontAz, rearAz, roofY = roofY + 0.02f, hoodY = 0.91f, lengthZ = 3.92f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 1998 FORD KA "BARATINHA" 1.0 — iconic New Edge egg/bubble shape w/ giant plastic bumpers
    // -----------------------------------------------------------------------------------------
    private fun buildFordKa(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex
        val plastic = 0xFF282E3A.toInt() // unmistakable dark grey textured New Edge plastic
        val dark = 0xFF141820.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val fordBlue = 0xFF1D4ED8.toInt()

        val hl = 1.72f; val halfW = 0.86f; val wheelR = 0.33f
        val frontAz = 1.18f; val rearAz = -1.16f; val trackX = 0.87f
        val roofY = 1.42f

        BrazukaShared.addUnderbodyAndLiners(
            c, bodyWidth = 1.42f, yBottom = 0.23f,
            zRear = -hl + 0.06f, yRearTop = 0.86f, zRearTop = -1.44f,
            yBeltMid = 0.88f, zCowl = 0.72f, yCowlTop = 0.88f,
            zFront = hl - 0.06f, yFrontTop = 0.62f, topTaperX = 0.16f,
            frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, trackX = trackX
        )

        // Ultra-short steeply rounded bubbly Ka hood
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.72f, yCowl = 0.88f, hwCowl = 0.79f,
                zFront = 1.70f, yFront = 0.62f, hwFront = 0.65f,
                crownY = 0.056f, noseDropY = 0.08f, wrapZ = 0.14f, creaseAtEdge = false
            ), p
        )
        // Egg-profile bubbly flanks with ultra-wide matte grey plastic corner flares!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side = side, zFront = 1.70f, zRear = -1.68f,
                    frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, archClearance = 0.056f,
                    halfW = halfW, yRocker = 0.23f, yBeltRear = 0.90f, yBeltMid = 0.88f, yBeltFront = 0.86f,
                    yNoseTop = 0.60f, zCowl = 0.72f, bulge = 0.064f, noseTaper = 0.16f, tailTaper = 0.14f,
                    creaseRatio = 0.56f, creaseRow = -1
                ), p
            )
            // Signature Ford Ka thick dark grey plastic wheel arches uniting bumpers
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.050f, halfW - 0.01f, 0.068f), plastic)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.050f, halfW - 0.01f, 0.068f), plastic)
            c.addTrim(MeshBuilder.createBox(0.08f, 0.09f, 1.38f), plastic, tx = side * (halfW - 0.01f), ty = 0.25f, tz = 0f)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW + 0.01f, plastic, dark, dark, yMirror = 0.91f, zMirror = 0.54f)
        BrazukaShared.addWipers(c, 0.90f, 0.71f)

        // Iconic egg dome cabin!
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.74f, yFrontBot = 0.88f, wFrontBot = 0.77f,
                zFrontTop = 0.12f, yFrontTop = roofY - 0.02f, wFrontTop = 0.61f,
                zRearBot = -1.58f, yRearBot = 0.92f, wRearBot = 0.72f,
                zRearTop = -1.16f, yRearTop = roofY - 0.04f, wRearTop = 0.58f,
                midRoofZ = -0.52f, midRoofY = roofY + 0.03f, midRoofW = 0.62f,
                midBeltZ = -0.42f, midBeltY = 0.90f, midBeltW = 0.80f,
                roofCrownY = 0.055f, windshieldCrownZ = 0.065f, rearGlassCrownZ = 0.052f,
                aPillarWidthZ = 0.046f, bPillarZ = -0.28f, bPillarWidthZ = 0.055f,
                cPillarBotWidthZ = 0.18f, cPillarTopWidthZ = 0.12f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        // Steep curved hatch tail
        val xs = floatArrayOf(-0.74f, -0.44f, 0f, 0.44f, 0.74f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xs.map { x -> floatArrayOf(x, 0.36f, -1.68f + x * x * 0.20f) },
                    xs.map { x -> floatArrayOf(x * 0.96f, 0.66f, -1.72f + x * x * 0.20f) },
                    xs.map { x -> floatArrayOf(x * 0.92f, 0.92f, -1.58f + x * x * 0.18f) }
                ), outX = 0f, outY = 0.18f, outZ = -1f
            ), p
        )
        // Giant bulbous New Edge matte-grey corner bumpers
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.02f, 1.72f, 0.39f, 0.30f, 0.24f, 0.24f, isFront = true, cornerReturnLen = 0.56f)
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.02f, -1.70f, 0.40f, 0.28f, 0.22f, 0.22f, isFront = false, cornerReturnLen = 0.54f)

        // Cheeky smiling Ford oval grille + blue Ford emblem
        c.addTrim(MeshBuilder.createCapsule(0.068f, 0.46f), dark, ty = 0.51f, tz = 1.78f, rz = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createSphere(0.065f, 12, 8), chrome, ty = 0.60f, tz = 1.74f, sx = 1.45f, sy = 0.65f, sz = 0.38f)
        c.addBody(MeshBuilder.createSphere(0.056f, 12, 8), fordBlue, ty = 0.60f, tz = 1.75f, sx = 1.40f, sy = 0.58f, sz = 0.38f)

        // Iconic Ford Ka giant rounded teardrop frog-eye headlamps + cute high rear teardrop lamps
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.28f
            c.addTrim(MeshBuilder.createSphere(0.145f, 12, 10), dark, tx = side * 0.52f, ty = 0.61f, tz = 1.62f, sx = 1.25f, sy = 0.85f, sz = 0.55f, ry = yaw)
            c.addHead(MeshBuilder.createSphere(0.115f, 12, 10), 0xFFFFF8DC.toInt(), tx = side * 0.52f, ty = 0.61f, tz = 1.66f, sx = 1.15f, sy = 0.78f, sz = 0.40f, ry = yaw)
            c.addAmber(MeshBuilder.createSphere(0.044f, 8, 8), 0xFFF59E0B.toInt(), tx = side * 0.63f, ty = 0.56f, tz = 1.60f, ry = yaw)
            c.addClearLens(MeshBuilder.createSphere(0.135f, 12, 10), tx = side * 0.52f, ty = 0.61f, tz = 1.69f, sx = 1.20f, sy = 0.82f, sz = 0.28f, ry = yaw)

            // High teardrop taillights nestled into the rear pillars
            c.addTrim(MeshBuilder.createSphere(0.13f, 10, 10), 0xFF3F0D12.toInt(), tx = side * 0.64f, ty = 0.90f, tz = -1.60f, sx = 0.88f, sy = 1.48f, sz = 0.48f, ry = -side * 0.24f)
            c.addTail(MeshBuilder.createSphere(0.105f, 10, 10), 0xFFEF4444.toInt(), tx = side * 0.64f, ty = 0.90f, tz = -1.64f, sx = 0.80f, sy = 1.32f, sz = 0.38f, ry = -side * 0.24f)
        }
        BrazukaShared.addExhaust(c, -0.38f, 0.24f, -1.78f, 0.036f)
        BrazukaShared.addPlates(c, extraDecals, 1.83f, 0.36f, -1.80f, 0.42f)

        return CarBlueprint(
            CarBodyStyle.KA_BARATINHA, WheelStyle.TE37_CONCAVE_BRONZE,
            wheelR, 0.25f, trackX, frontAz, rearAz, roofY = roofY + 0.04f, hoodY = 0.88f, lengthZ = 3.58f
        )
    }

    // -----------------------------------------------------------------------------------------
    // 2001 CHEVROLET CELTA 1.0 VHC — authentic stock G1 compact (distinct from tuned GOL99!)
    // -----------------------------------------------------------------------------------------
    private fun buildCeltaStock(
        spec: CarSpec, c: CarMeshCollector, extraDecals: MutableList<Pair<Int, MeshData>>
    ): CarBlueprint {
        val p = spec.primaryHex
        val dark = 0xFF141820.toInt()
        val plastic = 0xFF1D222B.toInt()
        val grilleDark = 0xFF0A0D14.toInt()

        val hl = 1.86f; val halfW = 0.855f; val wheelR = 0.33f
        val frontAz = 1.21f; val rearAz = -1.21f; val trackX = 0.86f
        val roofY = 1.40f

        BrazukaShared.addUnderbodyAndLiners(
            c, bodyWidth = 1.44f, yBottom = 0.25f,
            zRear = -hl + 0.08f, yRearTop = 0.84f, zRearTop = -1.56f,
            yBeltMid = 0.86f, zCowl = 0.74f, yCowlTop = 0.86f,
            zFront = hl - 0.08f, yFrontTop = 0.64f, topTaperX = 0.13f,
            frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, trackX = trackX
        )
        c.addBody(
            BrazukaShared.buildSculptedHood(
                zCowl = 0.74f, yCowl = 0.88f, hwCowl = 0.79f,
                zFront = 1.85f, yFront = 0.66f, hwFront = 0.71f,
                crownY = 0.026f, noseDropY = 0.055f, wrapZ = 0.06f
            ), p
        )
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                BrazukaShared.buildChamferedFlank(
                    side = side, zFront = 1.85f, zRear = -1.84f,
                    frontAz = frontAz, rearAz = rearAz, wheelR = wheelR, archClearance = 0.054f,
                    halfW = halfW, yRocker = 0.24f, yBeltRear = 0.93f, yBeltMid = 0.88f, yBeltFront = 0.86f,
                    yNoseTop = 0.65f, zCowl = 0.74f, bulge = 0.028f, noseTaper = 0.09f, tailTaper = 0.08f,
                    creaseRatio = 0.74f, creaseRow = 3
                ), p
            )
            c.addBody(BrazukaShared.buildArchLip(side, frontAz, wheelR, 0.052f, halfW - 0.008f, 0.036f), p)
            c.addBody(BrazukaShared.buildArchLip(side, rearAz, wheelR, 0.052f, halfW - 0.008f, 0.036f), p)
        }
        BrazukaShared.addMirrorsAndDoors(c, halfW, plastic, dark, plastic, yMirror = 0.90f, zMirror = 0.58f, rubStripCol = plastic, rubStripY = 0.44f)
        BrazukaShared.addWipers(c, 0.90f, 0.73f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.76f, yFrontBot = 0.88f, wFrontBot = 0.78f,
                zFrontTop = 0.24f, yFrontTop = roofY - 0.01f, wFrontTop = 0.64f,
                zRearBot = -1.72f, yRearBot = 0.94f, wRearBot = 0.74f,
                zRearTop = -1.34f, yRearTop = roofY - 0.02f, wRearTop = 0.62f,
                midRoofZ = -0.54f, midRoofY = roofY + 0.01f, midRoofW = 0.65f,
                midBeltZ = -0.45f, midBeltY = 0.91f, midBeltW = 0.79f,
                roofCrownY = 0.024f, windshieldCrownZ = 0.036f, rearGlassCrownZ = 0.018f,
                aPillarWidthZ = 0.048f, bPillarZ = -0.34f, bPillarWidthZ = 0.062f,
                cPillarBotWidthZ = 0.16f, cPillarTopWidthZ = 0.115f,
                roofColor = p, pillarColor = p, bPillarColor = dark, trimColor = dark
            ), c
        )
        val xs = floatArrayOf(-0.78f, -0.46f, 0f, 0.46f, 0.78f)
        c.addBody(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xs.map { x -> floatArrayOf(x, 0.36f, -1.84f + x * x * 0.08f) },
                    xs.map { x -> floatArrayOf(x * 0.98f, 0.68f, -1.85f + x * x * 0.09f) },
                    xs.map { x -> floatArrayOf(x * 0.96f, 0.94f, -1.72f + x * x * 0.08f) }
                ), outX = 0f, outY = 0.16f, outZ = -1f
            ), p
        )
        // Stock matte-black Celta bumpers (clean factory look)
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.02f, 1.89f, 0.37f, 0.24f, 0.19f, 0.15f, isFront = true)
        BrazukaShared.addWraparoundBumper(c, plastic, halfW - 0.02f, -1.87f, 0.37f, 0.22f, 0.18f, 0.13f, isFront = false)
        c.addTrim(MeshBuilder.createBox(0.84f, 0.095f, 0.06f), grilleDark, ty = 0.31f, tz = 1.97f)

        // Stock twin-port Chevrolet grille + gold bowtie
        c.addTrim(MeshBuilder.createBox(0.72f, 0.145f, 0.06f), grilleDark, ty = 0.61f, tz = 1.86f)
        c.addTrim(MeshBuilder.createBox(0.74f, 0.032f, 0.072f), plastic, ty = 0.61f, tz = 1.868f)
        BrazukaShared.addBowtieBadge(c, y = 0.61f, z = 1.898f, scale = 0.92f)

        // Crisp stock angular Celta headlamps + iconic triangular corner taillights
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = side * 0.20f
            c.addTrim(MeshBuilder.createBox(0.34f, 0.145f, 0.075f), grilleDark, tx = side * 0.57f, ty = 0.61f, tz = 1.80f, ry = yaw)
            c.addHead(MeshBuilder.createBox(0.24f, 0.105f, 0.048f), 0xFFFFF8DC.toInt(), tx = side * 0.54f, ty = 0.61f, tz = 1.832f, ry = yaw)
            c.addAmber(MeshBuilder.createBox(0.068f, 0.10f, 0.048f), 0xFFF59E0B.toInt(), tx = side * 0.69f, ty = 0.61f, tz = 1.78f, ry = side * 0.28f)
            c.addClearLens(MeshBuilder.createBox(0.33f, 0.135f, 0.02f), tx = side * 0.57f, ty = 0.61f, tz = 1.852f, ry = yaw)

            c.addTrim(MeshBuilder.createTaperedBox(0.22f, 0.27f, 0.075f, 0.65f, 0.85f), 0xFF3F0D12.toInt(), tx = side * 0.67f, ty = 0.77f, tz = -1.80f, ry = -side * 0.16f)
            c.addTail(MeshBuilder.createTaperedBox(0.18f, 0.22f, 0.048f, 0.68f, 0.88f), 0xFFEF4444.toInt(), tx = side * 0.67f, ty = 0.77f, tz = -1.825f, ry = -side * 0.16f)
            c.addChrome(MeshBuilder.createCylinder(0.036f, 0.036f, 0.04f, 10), 0xFFF8FAFC.toInt(), tx = side * 0.67f, ty = 0.75f, tz = -1.84f, rx = PI.toFloat() * 0.5f, ry = -side * 0.16f)
        }
        BrazukaShared.addBowtieBadge(c, y = 0.84f, z = -1.86f, scale = 0.72f, ry = PI.toFloat())
        BrazukaShared.addExhaust(c, -0.44f, 0.24f, -1.94f, 0.036f)
        BrazukaShared.addPlates(c, extraDecals, 1.98f, 0.42f, -1.94f, 0.65f)

        return CarBlueprint(
            CarBodyStyle.CELTA_BR, WheelStyle.STEELIE,
            wheelR, 0.25f, trackX, frontAz, rearAz, roofY = roofY + 0.01f, hoodY = 0.87f, lengthZ = 3.80f
        )
    }
}
