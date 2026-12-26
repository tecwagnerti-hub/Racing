package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.Charger70Skin
import kotlin.math.*

/**
 * High-fidelity Dodge Charger R/T '70 3D geometry generator:
 * - Smooth sculpted 6-row flanks with iconic scalloped door coves & circular wheel arches
 * - Fastback flying-sail C-pillar buttresses & towering chrome V8 supercharger blower (3 red butterflies)
 * - Full-width chrome loop front grille with recessed twin round headlamps behind clear glass lenses
 * - Full-width recessed Charger taillight bar, chrome bumpers & dual chrome exhaust tips
 * - Fast & Furious OFF-ROAD skin: lifted suspension (+0.24m), oversized knobby beadlock tires w/ red rings,
 *   tubular chrome front bull-bar brush guard, red rear quarter band stripe & twin angled trunk spare tires!
 */
object DodgeCharger70Geometry {

    private const val FRONT_AXLE_Z = 1.44f
    private const val REAR_AXLE_Z = -1.38f

    fun assembleCharger70(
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
        val skin = Catalog.getCharger70Skin(spec)
        val isOffroad = skin == Charger70Skin.OFFROAD_FF
        val liftY = if (isOffroad) 0.24f else 0f
        val wheelR = if (isOffroad) 0.45f else 0.38f
        val wheelW = if (isOffroad) 0.34f else 0.32f
        val trackX = if (isOffroad) 1.05f else 0.99f
        val roofY = 1.30f + liftY

        val p = spec.primaryHex
        val s = spec.secondaryHex
        val darkTrim = 0xFF10141C.toInt()
        val wheelWellDark = 0xFF06080C.toInt()
        val grilleDark = 0xFF090D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val ledWhite = 0xFFFFF8DC.toInt()
        val redTail = 0xFFEF4444.toInt()
        val amber = 0xFFF59E0B.toInt()
        val stripeRed = 0xFFDC2626.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Classic Muscle Underbody + Heavy Off-road Skidplate & Suspension
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.60f, yBottom = 0.28f + liftY,
                zRear = -2.18f, yRearTop = 0.80f + liftY, zRearTop = -1.78f,
                yBeltMid = 0.82f + liftY, zCowl = 0.78f, yCowlTop = 0.84f + liftY,
                zFront = 2.18f, yFrontTop = 0.72f + liftY, topTaperX = 0.12f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(wheelR + 0.02f, wheelR + 0.02f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * (trackX - 0.30f), ty = wheelR, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }
        if (isOffroad) {
            // Visible raised axle tubes, coilover struts & front bash skidplate
            for (az in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(MeshBuilder.createCylinder(0.055f, 0.055f, 1.88f, 10), darkTrim, ty = wheelR, tz = az, rz = PI.toFloat() * 0.5f)
                for (side in floatArrayOf(-1f, 1f)) {
                    c.addChrome(MeshBuilder.createCylinder(0.032f, 0.032f, 0.36f, 8), stripeRed, tx = side * 0.70f, ty = wheelR + 0.16f, tz = az)
                }
            }
            c.addChrome(MeshBuilder.createTaperedBox(0.92f, 0.045f, 0.54f, 0.88f, 0.92f), 0xFF94A3B8.toInt(), ty = 0.38f, tz = 2.04f, rx = 0.36f)
        }

        // 2. Sculpted Long Muscle Hood + Towering Chrome V8 Supercharger Blower!
        c.addBody(buildHoodGrid(liftY, wheelR), p)
        // Twin subtle sculpted hood indentations
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(
                MeshBuilder.createBox(0.18f, 0.016f, 0.62f),
                darkTrim, tx = side * 0.42f, ty = 0.82f + liftY, tz = 1.48f, rx = 0.08f
            )
        }
        if (!isOffroad) {
            // Dom's iconic towering Chrome V8 Supercharger Blower + 3 Red Butterfly Throttle Scoops!
            c.addChrome(MeshBuilder.createBox(0.46f, 0.24f, 0.68f), chrome, ty = 0.96f + liftY, tz = 1.30f)
            // Blower cooling fins
            for (fi in 0..3) {
                c.addTrim(MeshBuilder.createBox(0.48f, 0.018f, 0.045f), darkTrim, ty = 0.98f + liftY, tz = 1.06f + fi * 0.14f)
            }
            // Drive belt & chrome pulleys
            c.addTrim(MeshBuilder.createBox(0.10f, 0.22f, 0.038f), darkTrim, ty = 0.96f + liftY, tz = 1.65f)
            c.addChrome(MeshBuilder.createCylinder(0.056f, 0.056f, 0.042f, 12), chrome, ty = 1.04f + liftY, tz = 1.66f, rx = PI.toFloat() * 0.5f)
            // Overhead injector scoop + 3 signature glowing red butterfly throttle plates!
            c.addChrome(MeshBuilder.createTaperedBox(0.42f, 0.115f, 0.34f, 0.90f, 0.92f), chrome, ty = 1.13f + liftY, tz = 1.44f)
            for (bx in floatArrayOf(-0.125f, 0f, 0.125f)) {
                c.addTrim(MeshBuilder.createCylinder(0.052f, 0.052f, 0.06f, 12), stripeRed, tx = bx, ty = 1.13f + liftY, tz = 1.60f, rx = PI.toFloat() * 0.5f)
            }
        } else {
            // Subtle matte black hood scoop / intake vent for the lifted F&F Off-Road Charger
            c.addTrim(MeshBuilder.createTaperedBox(0.62f, 0.095f, 0.68f, 0.86f, 0.88f), darkTrim, ty = 0.89f + liftY, tz = 1.34f, rx = 0.06f)
            c.addTrim(MeshBuilder.createBox(0.50f, 0.055f, 0.04f), grilleDark, ty = 0.90f + liftY, tz = 1.67f)
        }

        // 3. Smooth 6-Row Muscle Flanks, Circular Wheel Arches, Scalloped Door Coves & Rear Band Stripe
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side, liftY, wheelR), p)
            val archFlare = if (isOffroad) 0.095f else 0.056f
            c.addBody(buildWheelArchLip(side, isFront = true, flare = archFlare, liftY = liftY, wheelR = wheelR), if (isOffroad) darkTrim else p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = archFlare + 0.012f, liftY = liftY, wheelR = wheelR), if (isOffroad) darkTrim else p)

            // Iconic '70 Charger scalloped door cove indent trim
            c.addTrim(MeshBuilder.createBox(0.018f, 0.12f, 0.82f), darkTrim, tx = side * 0.985f, ty = 0.58f + liftY, tz = 0.24f)
            // Door shut lines & classic chrome handles
            c.addTrim(MeshBuilder.createBox(0.014f, 0.52f, 0.012f), darkTrim, tx = side * 0.988f, ty = 0.56f + liftY, tz = 0.64f)
            c.addTrim(MeshBuilder.createBox(0.014f, 0.52f, 0.012f), darkTrim, tx = side * 0.988f, ty = 0.56f + liftY, tz = -0.34f)
            c.addChrome(MeshBuilder.createBox(0.024f, 0.026f, 0.14f), if (isOffroad) darkTrim else chrome, tx = side * 0.996f, ty = 0.74f + liftY, tz = -0.22f)

            // Classic side mirrors
            c.addChrome(MeshBuilder.createBox(0.075f, 0.032f, 0.044f), if (isOffroad) darkTrim else chrome, tx = side * 0.96f, ty = 0.86f + liftY, tz = 0.58f, rz = -side * 0.18f)
            c.addBody(MeshBuilder.createTaperedBox(0.16f, 0.076f, 0.095f, 0.80f, 0.78f), p, tx = side * 1.04f, ty = 0.89f + liftY, tz = 0.56f, ry = side * 0.12f)

            // Rear quarter R/T "Bumblebee" band stripe (red on OFFROAD_FF & Dom's optional accent!)
            if (isOffroad) {
                c.addBody(MeshBuilder.createBox(0.020f, 0.44f, 0.15f), stripeRed, tx = side * 1.005f, ty = 0.62f + liftY, tz = -1.96f)
                c.addBody(MeshBuilder.createBox(0.020f, 0.44f, 0.032f), stripeRed, tx = side * 1.005f, ty = 0.62f + liftY, tz = -2.07f)
            } else if (skin == Charger70Skin.LARANJA_HEMI || skin == Charger70Skin.VERMELHO_RT) {
                c.addBody(MeshBuilder.createBox(0.018f, 0.42f, 0.16f), s, tx = side * 0.995f, ty = 0.60f + liftY, tz = -1.84f)
            }

            // Amber side marker light on rear fender
            c.addAmber(MeshBuilder.createBox(0.022f, 0.036f, 0.09f), redTail, tx = side * 0.992f, ty = 0.48f + liftY, tz = -1.98f)
            c.addAmber(MeshBuilder.createBox(0.022f, 0.036f, 0.09f), amber, tx = side * 0.992f, ty = 0.48f + liftY, tz = 1.98f)
        }

        // 4. Classic Hardtop Cabin with Iconic Fastback Flying-Sail C-Pillar Buttresses!
        val cabinSpec = CabinSpec(
            zFrontBot = 0.78f, yFrontBot = 0.855f + liftY, wFrontBot = 0.78f,
            zFrontTop = 0.24f, yFrontTop = roofY - 0.01f, wFrontTop = 0.62f,
            zRearBot = -1.16f, yRearBot = 0.835f + liftY, wRearBot = 0.76f,
            zRearTop = -0.80f, yRearTop = roofY - 0.015f, wRearTop = 0.60f,
            midRoofZ = -0.26f, midRoofY = roofY, midRoofW = 0.62f,
            midBeltZ = -0.24f, midBeltY = 0.845f + liftY, midBeltW = 0.79f,
            roofCrownY = 0.020f,
            windshieldCrownZ = 0.028f,
            rearGlassCrownZ = 0.016f,
            aPillarWidthZ = 0.048f,
            bPillarZ = -0.34f, bPillarWidthZ = 0.034f,
            cPillarBotWidthZ = 0.25f, cPillarTopWidthZ = 0.17f,
            roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = if (isOffroad) darkTrim else chrome
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = -0.14f, ty = 0.865f + liftY, tz = 0.76f, rz = 0.05f)
        c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = 0.22f, ty = 0.865f + liftY, tz = 0.76f, rz = 0.05f)

        // 5. Rear Trunk Deck + Twin Angled Off-Road Spare Tires (Fast & Furious skin!)
        c.addBody(buildRearDeckPanel(liftY), p)
        if (isOffroad) {
            // Matching red trunk band across decklid
            c.addBody(MeshBuilder.createBox(1.88f, 0.018f, 0.15f), stripeRed, ty = 0.835f + liftY, tz = -1.96f)
            // Heavy tubular steel rear roll cage/tire rack + TWIN full-size knobby beadlock spare tires!
            c.addChrome(MeshBuilder.createCylinder(0.024f, 0.024f, 1.38f, 10), darkTrim, ty = 0.90f + liftY, tz = -1.62f, rz = PI.toFloat() * 0.5f)
            val spareMesh = CarBodyParts.buildSplitWheelMesh(WheelStyle.OFFROAD_BEADLOCK)
            for (side in floatArrayOf(-1f, 1f)) {
                val tx = side * 0.36f
                val ty = 1.06f + liftY
                val tz = -1.72f
                trimParts.add(
                    MeshBuilder.transformMesh(
                        spareMesh.tire,
                        sx = 1.05f, sy = 1.02f, sz = 1.02f,
                        tx = tx, ty = ty, tz = tz,
                        rx = -0.34f, ry = PI.toFloat() * 0.5f
                    )
                )
                trimParts.add(
                    MeshBuilder.transformMesh(
                        spareMesh.rim,
                        sx = 1.05f, sy = 1.02f, sz = 1.02f,
                        tx = tx, ty = ty, tz = tz,
                        rx = -0.34f, ry = PI.toFloat() * 0.5f
                    )
                )
                // Diagonal rack strap bar holding spare
                c.addTrim(MeshBuilder.createBox(0.04f, 0.025f, 0.52f), darkTrim, tx = tx, ty = ty + 0.12f, tz = tz, rx = -0.34f)
            }
        }

        // 6. Front Fascia: Full-Width Chrome Loop Grille, Twin Recessed Round Headlamps + Clear Lenses (and F&F Bull-Bar!)
        c.addBody(buildFrontFasciaPanel(liftY), p)
        // Iconic 1970 Charger full-width recessed dark grille + continuous chrome perimeter loop bumper
        c.addTrim(MeshBuilder.createBox(1.88f, 0.28f, 0.10f), grilleDark, ty = 0.56f + liftY, tz = 2.22f)
        val loopCol = if (isOffroad) darkTrim else chrome
        c.addChrome(MeshBuilder.createBox(1.94f, 0.040f, 0.14f), loopCol, ty = 0.715f + liftY, tz = 2.25f)
        c.addChrome(MeshBuilder.createBox(1.96f, 0.095f, 0.18f), loopCol, ty = 0.39f + liftY, tz = 2.26f)
        c.addChrome(MeshBuilder.createBox(0.042f, 0.29f, 0.12f), loopCol, tx = 0f, ty = 0.56f + liftY, tz = 2.255f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createBox(0.045f, 0.36f, 0.16f), loopCol, tx = side * 0.96f, ty = 0.55f + liftY, tz = 2.25f)
            // Twin round recessed headlamps behind dark housing + clear glass lens per side!
            for (hx in floatArrayOf(0.58f, 0.77f)) {
                c.addChrome(MeshBuilder.createTorus(0.072f, 0.012f, 8, 14), chrome, tx = side * hx, ty = 0.56f + liftY, tz = 2.265f)
                c.addHead(MeshBuilder.createCylinder(0.058f, 0.058f, 0.036f, 14), ledWhite, tx = side * hx, ty = 0.56f + liftY, tz = 2.262f, rx = PI.toFloat() * 0.5f)
            }
            c.addClearLens(MeshBuilder.createBox(0.42f, 0.175f, 0.030f), 0xFFE6F3FF.toInt(), tx = side * 0.675f, ty = 0.56f + liftY, tz = 2.288f)
        }
        // Heavy tubular silver/chrome front bull-bar brush guard (Fast & Furious Off-Road Charger!)
        if (isOffroad) {
            val barCol = 0xFFD4DDE8.toInt()
            // Twin vertical main push uprights
            for (bx in floatArrayOf(-0.44f, 0.44f)) {
                c.addChrome(MeshBuilder.createCylinder(0.034f, 0.034f, 0.64f, 12), barCol, tx = bx, ty = 0.56f + liftY, tz = 2.40f, rx = -0.14f)
            }
            // Horizontal upper & lower brush crossbars
            c.addChrome(MeshBuilder.createCylinder(0.028f, 0.028f, 1.84f, 12), barCol, ty = 0.72f + liftY, tz = 2.38f, rz = PI.toFloat() * 0.5f)
            c.addChrome(MeshBuilder.createCylinder(0.028f, 0.028f, 1.84f, 12), barCol, ty = 0.44f + liftY, tz = 2.42f, rz = PI.toFloat() * 0.5f)
            // Outer wraparound headlamp hoop guards
            for (side in floatArrayOf(-1f, 1f)) {
                c.addChrome(MeshBuilder.createCylinder(0.024f, 0.024f, 0.32f, 10), barCol, tx = side * 0.92f, ty = 0.58f + liftY, tz = 2.36f)
                // Twin round off-road rally flood lamps mounted on bull-bar
                c.addTrim(MeshBuilder.createCylinder(0.075f, 0.075f, 0.06f, 12), darkTrim, tx = side * 0.24f, ty = 0.78f + liftY, tz = 2.40f, rx = PI.toFloat() * 0.5f)
                c.addHead(MeshBuilder.createCylinder(0.062f, 0.062f, 0.04f, 12), 0xFFFFFFFF.toInt(), tx = side * 0.24f, ty = 0.78f + liftY, tz = 2.42f, rx = PI.toFloat() * 0.5f)
            }
        }

        // 7. Rear Fascia: Iconic Full-Width Charger Recessed Taillight Bar + Chrome Bumper + Dual Exhausts!
        c.addTrim(MeshBuilder.createBox(1.88f, 0.24f, 0.10f), grilleDark, ty = 0.62f + liftY, tz = -2.20f)
        c.addChrome(MeshBuilder.createBox(1.94f, 0.024f, 0.10f), loopCol, ty = 0.745f + liftY, tz = -2.22f)
        c.addChrome(MeshBuilder.createBox(1.94f, 0.024f, 0.10f), loopCol, ty = 0.495f + liftY, tz = -2.22f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTail(MeshBuilder.createBox(0.66f, 0.125f, 0.06f), redTail, tx = side * 0.54f, ty = 0.62f + liftY, tz = -2.238f)
            // Classic vertical chrome divider bars inside Charger taillights
            c.addChrome(MeshBuilder.createBox(0.022f, 0.135f, 0.065f), loopCol, tx = side * 0.54f, ty = 0.62f + liftY, tz = -2.244f)
            // Dual chrome exhaust pipes tucked under rear bumper
            c.addChrome(MeshBuilder.createCylinder(0.042f, 0.042f, 0.22f, 12), chrome, tx = side * 0.58f, ty = 0.28f + liftY, tz = -2.24f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.030f, 0.030f, 0.235f, 10), 0xFF06080C.toInt(), tx = side * 0.58f, ty = 0.28f + liftY, tz = -2.246f, rx = PI.toFloat() * 0.5f)
        }
        // Chrome rear bumper + license plate
        c.addChrome(MeshBuilder.createBox(1.98f, 0.13f, 0.16f), loopCol, ty = 0.39f + liftY, tz = -2.25f)
        c.addTrim(MeshBuilder.createBox(0.42f, 0.135f, 0.04f), darkTrim, ty = 0.62f + liftY, tz = -2.24f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.38f, 0.12f),
                ty = 0.62f + liftY, tz = -2.268f, ry = PI.toFloat()
            )
        )

        val wStyle = if (isOffroad) WheelStyle.OFFROAD_BEADLOCK else WheelStyle.DEEP_DISH
        return CarBlueprint(
            style = CarBodyStyle.MUSCLE,
            wheelStyle = wStyle,
            wheelRadius = wheelR,
            wheelWidth = wheelW,
            wheelTrackX = trackX,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = roofY,
            hoodY = 0.84f + liftY,
            lengthZ = 4.50f
        )
    }

    private fun beltYAtZ(z: Float, liftY: Float, wheelR: Float): Float {
        val base = when {
            z >= 0.78f -> (0.86f - 0.14f * ((z - 0.78f) / (2.20f - 0.78f)).coerceIn(0f, 1f)) + liftY
            else -> (0.86f - 0.04f * ((-z + 0.78f) / 3.00f).coerceIn(0f, 1f)) + liftY
        }
        val archR = wheelR + 0.046f
        val dz = abs(z - FRONT_AXLE_Z)
        val archClear = if (dz < archR) wheelR + sqrt((archR * archR - dz * dz).coerceAtLeast(0f)) + 0.026f else 0f
        return max(base, archClear)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.72f -> 0.98f - 0.052f * ((z - 1.72f) / 0.50f).coerceIn(0f, 1f)
        z <= -1.72f -> 0.98f - 0.048f * ((-1.72f - z) / 0.50f).coerceIn(0f, 1f)
        else -> 0.98f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float, liftY: Float, wheelR: Float): Float {
        val u = ((z - 0.78f) / (2.20f - 0.78f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = (0.86f - 0.14f * u) + liftY
        val crown = (1f - xFrac.pow(1.8f)) * 0.024f
        val base = baseBelt + crown
        return if (xFrac > 0.72f) max(base, beltYAtZ(z, liftY, wheelR)) else base
    }

    private fun buildHoodGrid(liftY: Float, wheelR: Float): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 7
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.78f + (2.20f - 0.78f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw, liftY, wheelR), z - abs(xn).pow(2f) * 0.04f)
            })
        }
        val hwNose = halfWidthAtZ(2.22f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.22f, abs(x), hwNose, liftY, wheelR) - 0.045f, 2.24f - abs(xn).pow(2f) * 0.04f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.94f, outZ = 0.30f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(liftY: Float): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.32f + liftY, 0.54f + liftY, 0.72f + liftY)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                floatArrayOf(xn * 0.94f, y, 2.22f - abs(xn).pow(2f) * 0.04f)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float, liftY: Float, wheelR: Float): MeshData {
        val archR = wheelR + 0.046f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.20f to (0.30f + liftY))
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (wheelR + sin(ang) * archR).coerceAtLeast(0.28f + liftY))
        }
        stations.add(0.32f to (0.28f + liftY))
        stations.add(-0.32f to (0.28f + liftY))
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.008f)) to (wheelR + sin(ang) * (archR + 0.008f)).coerceAtLeast(0.28f + liftY))
        }
        stations.add(-2.20f to (0.32f + liftY))
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z, liftY, wheelR)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.052f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.006f), botY + span * 0.22f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.026f), botY + span * 0.46f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.030f), botY + span * 0.70f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.008f), botY + span * 0.89f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.024f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float, liftY: Float, wheelR: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = wheelR + if (isFront) 0.046f else 0.054f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (wheelR + sin(ang) * archR).coerceAtLeast(0.28f + liftY)
            val oz = cz + cos(ang) * (archR + 0.055f)
            val oy = (wheelR + sin(ang) * (archR + 0.055f)).coerceAtLeast(0.28f + liftY)
            val hw = halfWidthAtZ(z) + 0.016f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.008f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearDeckPanel(liftY: Float): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.32f + liftY, -2.20f + abs(xn).pow(2f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.60f + liftY, -2.22f + abs(xn).pow(2f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.80f + liftY, -2.20f + abs(xn).pow(2f) * 0.04f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.92f, 0.83f + liftY, -1.16f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.38f, outZ = -0.92f, creaseRow = 2)
    }
}
