package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Procedural chamfered low-poly geometry builder for street classics & Brazuka compacts/sedans:
 * - Computed chamfered 6-row flanks (crisp minimal bevel on boxy classics, rounder on modern compacts)
 * - Carved circular wheel-arch cutouts with flared wheel arch lips & dark wheelhouse liners
 * - Separate sculpted wraparound front & rear bumpers with lower valances & return corners
 * - Sloping hood & solid trunk/tailgate panels, CabinBuilder greenhouse & dual mirrors
 * - Model-authentic recessed headlamps behind clear glass lenses (incl. BMW E30 twin kidneys + halos)
 */
object StreetClassicGeometry {

    fun assembleStreetClassic(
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
        val style = spec.bodyStyle
        val isBmw = style == CarBodyStyle.BMWE30 || style == CarBodyStyle.TOURING
        val isBoxyBrazuka = style in setOf(
            CarBodyStyle.FIAT147, CarBodyStyle.CHEVETTE, CarBodyStyle.VOYAGE,
            CarBodyStyle.PREMIO_BR, CarBodyStyle.CORCEL, CarBodyStyle.BMWE30,
            CarBodyStyle.BRASILIA
        )
        val isCompact = style in setOf(
            CarBodyStyle.FIAT147, CarBodyStyle.CELTA_BR, CarBodyStyle.KA_BARATINHA,
            CarBodyStyle.CORSA_WIND, CarBodyStyle.PALIO_BR, CarBodyStyle.HATCH_BR,
            CarBodyStyle.PEUGEOT_206, CarBodyStyle.CLIO_BR, CarBodyStyle.FIESTA_CHORAO,
            CarBodyStyle.PUNTO_BR, CarBodyStyle.BRASILIA
        )
        val isSedan = !isCompact

        val len = if (isCompact) 3.94f else 4.28f
        val hl = len * 0.5f
        val roofY = if (isCompact) 1.42f else 1.35f
        val wheelR = if (isCompact) 0.34f else 0.36f
        val wheelW = if (isCompact) 0.27f else 0.29f
        val trackX = if (isCompact) 0.90f else 0.95f
        val frontAz = hl * 0.66f
        val rearAz = -hl * 0.66f
        val halfW = if (isCompact) 0.90f else 0.94f
        val beltMidY = if (isCompact) 0.84f else 0.83f
        val noseTopY = if (isCompact) 0.68f else 0.70f
        val hoodStartZ = if (isCompact) hl * 0.44f else hl * 0.38f
        val trunkStartZ = if (isCompact) -hl * 0.86f else -hl * 0.60f
        val bulge = if (isBoxyBrazuka) 0.015f else 0.028f
        val hoodCrown = if (isBoxyBrazuka) 0.014f else 0.028f

        val p = spec.primaryHex
        val s = spec.secondaryHex
        val a = spec.accentHex
        val darkTrim = 0xFF141820.toInt()
        val wheelWellDark = 0xFF070A0F.toInt()
        val grilleDark = 0xFF090D14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val amber = 0xFFF59E0B.toInt()
        val redTail = 0xFFEF4444.toInt()
        val bumperCol = if (isBoxyBrazuka) darkTrim else s

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Underbody Tub & Recessed Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = halfW * 1.62f, yBottom = 0.25f,
                zRear = -hl + 0.06f, yRearTop = beltMidY - 0.02f, zRearTop = trunkStartZ,
                yBeltMid = beltMidY - 0.01f, zCowl = hoodStartZ, yCowlTop = beltMidY - 0.02f,
                zFront = hl - 0.06f, yFrontTop = noseTopY - 0.01f, topTaperX = if (isBoxyBrazuka) 0.08f else 0.13f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(frontAz, rearAz)) {
                c.addTrim(
                    MeshBuilder.createCylinder(wheelR + 0.02f, wheelR + 0.02f, 0.17f, 14),
                    wheelWellDark,
                    tx = side * (trackX - 0.28f), ty = wheelR, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Chamfered Sloping Hood Panel
        c.addBody(
            buildHoodGrid(hl, hoodStartZ, halfW, beltMidY, noseTopY, hoodCrown, frontAz, wheelR),
            p
        )
        // Subtle hood crease rib for extra sporty low-poly definition
        if (!isBoxyBrazuka || isBmw) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addBody(
                    MeshBuilder.createBox(0.022f, 0.012f, (hl - hoodStartZ) * 0.78f),
                    p, tx = side * (halfW * 0.42f), ty = (beltMidY + noseTopY) * 0.5f + hoodCrown * 0.7f,
                    tz = (hl + hoodStartZ) * 0.5f, rx = 0.13f
                )
            }
        }

        // 3. Chamfered 6-Row Sculpted Flanks, Carved Circular Wheel Arches & Trim Details
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                buildSideBodyGrid(side, hl, halfW, beltMidY, noseTopY, hoodStartZ, frontAz, rearAz, wheelR, bulge),
                p
            )
            val archFlare = if (isBmw) 0.064f else if (isBoxyBrazuka) 0.042f else 0.052f
            c.addBody(buildWheelArchLip(side, isFront = true, flare = archFlare, hl = hl, halfW = halfW, frontAz = frontAz, rearAz = rearAz, wheelR = wheelR), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = archFlare + 0.008f, hl = hl, halfW = halfW, frontAz = frontAz, rearAz = rearAz, wheelR = wheelR), p)

            // Side protective rub molding / accent stripe & crisp slim door shut lines
            c.addTrim(MeshBuilder.createTaperedBox(0.020f, 0.040f, len * 0.48f, 0.98f, 0.92f), if (isBoxyBrazuka) darkTrim else a, tx = side * (halfW + bulge * 0.6f), ty = 0.44f, tz = 0f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.48f, 0.008f), darkTrim, tx = side * (halfW + bulge * 0.8f), ty = 0.56f, tz = hoodStartZ - 0.18f)
            c.addTrim(MeshBuilder.createBox(0.010f, 0.48f, 0.008f), darkTrim, tx = side * (halfW + bulge * 0.8f), ty = 0.56f, tz = -0.34f)
            c.addTrim(MeshBuilder.createBox(0.009f, 0.042f, 0.150f), 0xFF090C11.toInt(), tx = side * (halfW + bulge * 0.82f), ty = 0.72f, tz = -0.18f)
            c.addTrim(MeshBuilder.createTaperedBox(0.022f, 0.022f, 0.130f, 0.86f, 0.90f), darkTrim, tx = side * (halfW + bulge * 0.92f), ty = 0.72f, tz = -0.18f)

            // Dual aerodynamic side mirrors w/ reflective glass face
            val mirrorCol = if (isBoxyBrazuka) darkTrim else p
            val mx = side * (halfW + 0.075f)
            c.addTrim(MeshBuilder.createTaperedBox(0.068f, 0.028f, 0.038f, 0.78f, 0.85f), darkTrim, tx = side * (halfW - 0.02f), ty = beltMidY + 0.02f, tz = hoodStartZ - 0.24f, rz = -side * 0.18f)
            c.addBody(MeshBuilder.createTaperedBox(0.15f, 0.075f, 0.092f, 0.80f, 0.78f), mirrorCol, tx = mx, ty = beltMidY + 0.05f, tz = hoodStartZ - 0.26f, ry = side * 0.12f)
            c.addChrome(MeshBuilder.createBox(0.118f, 0.050f, 0.010f), 0xFF9FB4CC.toInt(), tx = mx, ty = beltMidY + 0.052f, tz = hoodStartZ - 0.304f, ry = side * 0.12f)
        }

        // 4. Sculpted Greenhouse Cabin via CabinBuilder
        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = hoodStartZ + 0.04f, yFrontBot = beltMidY, wFrontBot = halfW * 0.84f,
                zFrontTop = 0.22f, yFrontTop = roofY - 0.01f, wFrontTop = halfW * 0.68f,
                zRearBot = if (isCompact) -hl + 0.14f else trunkStartZ - 0.06f,
                yRearBot = beltMidY - 0.01f, wRearBot = halfW * 0.80f,
                zRearTop = if (isCompact) -hl * 0.72f else -hl * 0.38f,
                yRearTop = roofY - 0.02f, wRearTop = halfW * 0.66f,
                midRoofZ = if (isCompact) -0.44f else -0.24f, midRoofY = roofY, midRoofW = halfW * 0.67f,
                midBeltZ = if (isCompact) -0.34f else -0.22f, midBeltY = beltMidY, midBeltW = halfW * 0.85f,
                roofCrownY = if (isBoxyBrazuka) 0.016f else 0.024f,
                windshieldCrownZ = if (isBoxyBrazuka) 0.024f else 0.038f,
                rearGlassCrownZ = 0.016f,
                aPillarWidthZ = 0.046f,
                bPillarZ = -0.26f, bPillarWidthZ = 0.042f,
                cPillarBotWidthZ = if (isCompact) 0.16f else 0.20f,
                cPillarTopWidthZ = if (isCompact) 0.12f else 0.14f,
                roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = darkTrim
            ),
            c
        )
        c.addTrim(MeshBuilder.createBox(0.30f, 0.016f, 0.020f), darkTrim, tx = -0.14f, ty = beltMidY + 0.015f, tz = hoodStartZ + 0.01f, rz = 0.06f)
        c.addTrim(MeshBuilder.createBox(0.30f, 0.016f, 0.020f), darkTrim, tx = 0.18f, ty = beltMidY + 0.015f, tz = hoodStartZ + 0.01f, rz = 0.06f)

        // 5. Rear Deck / Solid Tailgate + Optional Sporty Rear Wing (BMW E30 / Touring)
        c.addBody(buildRearPanel(hl, trunkStartZ, halfW, beltMidY, isCompact), p)
        if (isBmw) {
            // Iconic DTM / Group A BMW E30 box rear wing on sculpted uprights
            c.addBody(MeshBuilder.createTaperedBox(halfW * 1.82f, 0.048f, 0.24f, 0.96f, 0.86f), s, ty = 1.07f, tz = -hl + 0.18f, rx = -0.06f)
            for (side in floatArrayOf(-1f, 1f)) {
                c.addBody(MeshBuilder.createTaperedBox(0.042f, 0.24f, 0.22f, 0.88f, 0.80f), p, tx = side * (halfW * 0.68f), ty = 0.94f, tz = -hl + 0.20f)
            }
        }

        // 6. Front Fascia: Separate Sculpted Wraparound Bumper, Grille & Clear-Lens Headlamps!
        c.addBody(buildFrontFasciaPanel(hl, halfW, noseTopY, isBoxyBrazuka), p)
        addSeparateWraparoundBumper(c, bumperCol, darkTrim, halfW, zPos = hl + 0.045f, yPos = 0.34f, isFront = true)
        c.addTrim(MeshBuilder.createBox(halfW * 0.92f, 0.16f, 0.07f), grilleDark, ty = 0.54f, tz = hl - 0.005f)
        // Front license plate
        c.addTrim(MeshBuilder.createBox(0.38f, 0.12f, 0.03f), darkTrim, ty = 0.34f, tz = hl + 0.115f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.34f, 0.105f), ty = 0.34f, tz = hl + 0.135f))

        if (isBmw) {
            // Iconic BMW E30 twin chrome kidney grilles + quad recessed angel-eye halo lamps behind clear glass lens!
            for (kx in floatArrayOf(-0.10f, 0.10f)) {
                c.addChrome(MeshBuilder.createBox(0.14f, 0.17f, 0.08f), chrome, tx = kx, ty = 0.55f, tz = hl + 0.005f)
                c.addTrim(MeshBuilder.createBox(0.10f, 0.13f, 0.09f), grilleDark, tx = kx, ty = 0.55f, tz = hl + 0.012f)
            }
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.40f, 0.165f, 0.075f), grilleDark, tx = side * 0.62f, ty = 0.56f, tz = hl)
                for (hx in floatArrayOf(0.51f, 0.72f)) {
                    c.addHead(MeshBuilder.createTorus(0.058f, 0.010f, 6, 14), 0xFFFFF8DC.toInt(), tx = side * hx, ty = 0.56f, tz = hl + 0.034f)
                    c.addHead(MeshBuilder.createCylinder(0.032f, 0.032f, 0.034f, 10), 0xFFFFFFFF.toInt(), tx = side * hx, ty = 0.56f, tz = hl + 0.028f, rx = PI.toFloat() * 0.5f)
                }
                c.addClearLens(MeshBuilder.createBox(0.38f, 0.148f, 0.024f), 0xFFE6F3FF.toInt(), tx = side * 0.62f, ty = 0.56f, tz = hl + 0.048f)
            }
        } else {
            for (side in floatArrayOf(-1f, 1f)) {
                val yaw = if (isBoxyBrazuka) 0f else side * 0.10f
                val hx = halfW * 0.68f
                c.addTrim(MeshBuilder.createBox(0.35f, 0.155f, 0.075f), grilleDark, tx = side * hx, ty = 0.55f, tz = hl - 0.004f, ry = yaw)
                c.addHead(MeshBuilder.createBox(0.24f, 0.112f, 0.055f), 0xFFFFFBEB.toInt(), tx = side * (hx - 0.035f) + sin(yaw) * 0.02f, ty = 0.55f, tz = hl + 0.018f, ry = yaw)
                c.addAmber(MeshBuilder.createBox(0.075f, 0.112f, 0.055f), amber, tx = side * (hx + 0.12f), ty = 0.55f, tz = hl + 0.014f, ry = yaw)
                c.addClearLens(MeshBuilder.createBox(0.34f, 0.144f, 0.026f), 0xFFE6F3FF.toInt(), tx = side * hx + sin(yaw) * 0.036f, ty = 0.55f, tz = hl + 0.044f, ry = yaw)
            }
        }

        // 7. Rear Fascia: Separate Sculpted Wraparound Bumper, Framed Taillights & Dual/Single Exhaust
        addSeparateWraparoundBumper(c, bumperCol, darkTrim, halfW, zPos = -hl - 0.045f, yPos = 0.34f, isFront = false)
        for (side in floatArrayOf(-1f, 1f)) {
            val tx = side * (halfW * 0.68f)
            c.addTrim(MeshBuilder.createBox(0.40f, 0.18f, 0.07f), grilleDark, tx = tx, ty = 0.63f, tz = -hl - 0.004f)
            c.addTail(MeshBuilder.createBox(0.27f, 0.135f, 0.055f), redTail, tx = side * (halfW * 0.64f), ty = 0.63f, tz = -hl - 0.028f)
            c.addAmber(MeshBuilder.createBox(0.085f, 0.135f, 0.055f), amber, tx = side * (halfW * 0.80f), ty = 0.63f, tz = -hl - 0.024f)
        }
        // Exhaust tip(s)
        val exXs = if (isBmw) floatArrayOf(-0.48f, -0.34f) else floatArrayOf(-0.48f)
        for (exX in exXs) {
            c.addChrome(MeshBuilder.createCylinder(0.036f, 0.036f, 0.20f, 10), chrome, tx = exX, ty = 0.24f, tz = -hl - 0.04f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.025f, 0.025f, 0.215f, 8), 0xFF06080C.toInt(), tx = exX, ty = 0.24f, tz = -hl - 0.046f, rx = PI.toFloat() * 0.5f)
        }
        // Rear license plate
        c.addTrim(MeshBuilder.createBox(0.40f, 0.13f, 0.03f), darkTrim, ty = 0.56f, tz = -hl - 0.015f)
        extraDecals.add(15 to MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.36f, 0.11f), ty = 0.56f, tz = -hl - 0.038f, ry = PI.toFloat()))

        val wStyle = when (style) {
            CarBodyStyle.BMWE30, CarBodyStyle.CHEVETTE -> WheelStyle.BBS_GOLD_MESH
            CarBodyStyle.TOURING, CarBodyStyle.SEDAN_BR -> WheelStyle.MULTI_SPOKE_EURO
            CarBodyStyle.HATCH_BR -> WheelStyle.TWIN_5_MACHINED
            CarBodyStyle.PEUGEOT_206, CarBodyStyle.CLIO_BR -> WheelStyle.OZ_RALLY_WHITE
            CarBodyStyle.CELTA_BR -> WheelStyle.TE37_CONCAVE_BRONZE
            CarBodyStyle.KA_BARATINHA -> WheelStyle.FORGED_SPOKE
            CarBodyStyle.PUNTO_BR, CarBodyStyle.FIESTA_CHORAO -> WheelStyle.AERO_TURBINE_SPORT
            CarBodyStyle.FIAT147, CarBodyStyle.PREMIO_BR -> WheelStyle.TURBO_UNO_ALLOY
            CarBodyStyle.CORCEL, CarBodyStyle.BRASILIA -> WheelStyle.MUSCLE_5SPOKE
            CarBodyStyle.VOYAGE -> WheelStyle.DEEP_DISH
            CarBodyStyle.CORSA_WIND, CarBodyStyle.PALIO_BR -> WheelStyle.RACING_ALLOY
            else -> WheelStyle.FORGED_SPOKE
        }
        return CarBlueprint(
            style = style,
            wheelStyle = wStyle,
            wheelRadius = wheelR,
            wheelWidth = wheelW,
            wheelTrackX = trackX,
            frontAxleZ = frontAz,
            rearAxleZ = rearAz,
            roofY = roofY,
            hoodY = beltMidY,
            lengthZ = len
        )
    }

    private fun addSeparateWraparoundBumper(
        c: CarMeshCollector,
        col: Int,
        darkTrim: Int,
        halfW: Float,
        zPos: Float,
        yPos: Float,
        isFront: Boolean
    ) {
        val dir = if (isFront) 1f else -1f
        val bw = halfW * 1.98f
        c.addTrim(MeshBuilder.createTaperedBox(bw, 0.135f, 0.15f, 0.94f, 0.88f), col, ty = yPos, tz = zPos)
        // Lower recessed intake slot on front bumper
        if (isFront) {
            c.addTrim(MeshBuilder.createBox(bw * 0.56f, 0.055f, 0.06f), 0xFF090D14.toInt(), ty = yPos - 0.025f, tz = zPos + 0.06f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createTaperedBox(0.14f, 0.125f, 0.25f, 0.92f, 0.86f), col, tx = side * (halfW - 0.03f), ty = yPos, tz = zPos - dir * 0.12f, ry = side * dir * 0.08f)
            c.addTrim(MeshBuilder.createBox(0.055f, 0.13f, 0.036f), darkTrim, tx = side * (halfW * 0.52f), ty = yPos, tz = zPos + dir * 0.075f)
        }
    }

    private fun beltYAtZ(z: Float, hl: Float, hoodStartZ: Float, beltMidY: Float, noseTopY: Float, frontAz: Float, wheelR: Float): Float {
        val base = when {
            z >= hoodStartZ -> beltMidY - (beltMidY - noseTopY) * ((z - hoodStartZ) / (hl - hoodStartZ)).coerceIn(0f, 1f)
            else -> beltMidY - 0.03f * ((hoodStartZ - z) / (hl + hoodStartZ)).coerceIn(0f, 1f)
        }
        val archR = wheelR + 0.042f
        val dz = abs(z - frontAz)
        val archClear = if (dz < archR) wheelR + sqrt((archR * archR - dz * dz).coerceAtLeast(0f)) + 0.024f else 0f
        return max(base, archClear)
    }

    private fun halfWidthAtZ(z: Float, hl: Float, halfW: Float): Float = when {
        z >= hl - 0.48f -> halfW - 0.048f * ((z - (hl - 0.48f)) / 0.48f).coerceIn(0f, 1f)
        z <= -hl + 0.48f -> halfW - 0.042f * (((-hl + 0.48f) - z) / 0.48f).coerceIn(0f, 1f)
        else -> halfW
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float, hl: Float, hoodStartZ: Float, beltMidY: Float, noseTopY: Float, hoodCrown: Float, frontAz: Float, wheelR: Float): Float {
        val u = ((z - hoodStartZ) / (hl - hoodStartZ)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = beltMidY - (beltMidY - noseTopY) * u
        val crown = (1f - xFrac.pow(1.8f)) * hoodCrown
        val base = baseBelt + crown
        return if (xFrac > 0.72f) max(base, beltYAtZ(z, hl, hoodStartZ, beltMidY, noseTopY, frontAz, wheelR)) else base
    }

    private fun buildHoodGrid(hl: Float, hoodStartZ: Float, halfW: Float, beltMidY: Float, noseTopY: Float, hoodCrown: Float, frontAz: Float, wheelR: Float): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 6
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = hoodStartZ + (hl - hoodStartZ) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z, hl, halfW) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw, hl, hoodStartZ, beltMidY, noseTopY, hoodCrown, frontAz, wheelR), z - abs(xn).pow(1.8f) * 0.045f)
            })
        }
        val hwNose = halfWidthAtZ(hl, hl, halfW) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(hl, abs(x), hwNose, hl, hoodStartZ, beltMidY, noseTopY, hoodCrown, frontAz, wheelR) - 0.04f, hl + 0.01f - abs(xn).pow(1.8f) * 0.045f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.92f, outZ = 0.36f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(hl: Float, halfW: Float, noseTopY: Float, isBoxy: Boolean): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.28f, 0.48f, noseTopY - 0.01f)
        val wrapDepth = if (isBoxy) 0.028f else 0.055f
        val grid = ys.map { y ->
            xsNorm.map { xn -> floatArrayOf(xn * (halfW - 0.04f), y, hl - abs(xn).pow(1.8f) * wrapDepth) }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float, hl: Float, halfW: Float, beltMidY: Float, noseTopY: Float, hoodStartZ: Float, frontAz: Float, rearAz: Float, wheelR: Float, bulge: Float): MeshData {
        val archR = wheelR + 0.042f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(hl - 0.03f to 0.27f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((frontAz + cos(ang) * archR) to (wheelR + sin(ang) * archR).coerceAtLeast(0.25f))
        }
        stations.add(0.28f to 0.25f)
        stations.add(-0.28f to 0.25f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((rearAz + cos(ang) * (archR + 0.006f)) to (wheelR + sin(ang) * (archR + 0.006f)).coerceAtLeast(0.25f))
        }
        stations.add(-hl + 0.03f to 0.27f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z, hl, hoodStartZ, beltMidY, noseTopY, frontAz, wheelR)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z, hl, halfW)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.042f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.004f), botY + span * 0.22f, z))
            grid[2].add(floatArrayOf(side * (hw + bulge), botY + span * 0.48f, z))
            grid[3].add(floatArrayOf(side * (hw + bulge * 1.1f), botY + span * 0.72f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.90f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.022f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float, hl: Float, halfW: Float, frontAz: Float, rearAz: Float, wheelR: Float): MeshData {
        val cz = if (isFront) frontAz else rearAz
        val archR = wheelR + if (isFront) 0.042f else 0.048f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (wheelR + sin(ang) * archR).coerceAtLeast(0.25f)
            val oz = cz + cos(ang) * (archR + 0.048f)
            val oy = (wheelR + sin(ang) * (archR + 0.048f)).coerceAtLeast(0.25f)
            val hw = halfWidthAtZ(z, hl, halfW) + 0.014f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.008f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearPanel(hl: Float, trunkStartZ: Float, halfW: Float, beltMidY: Float, isCompact: Boolean): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * (halfW - 0.04f), 0.28f, -hl + abs(xn).pow(1.8f) * 0.036f) },
            xsNorm.map { xn -> floatArrayOf(xn * (halfW - 0.02f), 0.56f, -hl - 0.01f + abs(xn).pow(1.8f) * 0.036f) },
            xsNorm.map { xn -> floatArrayOf(xn * (halfW - 0.03f), beltMidY - 0.04f, -hl + 0.01f + abs(xn).pow(1.8f) * 0.036f) },
            xsNorm.map { xn -> floatArrayOf(xn * (halfW - 0.05f), beltMidY - 0.02f, if (isCompact) -hl + 0.14f else trunkStartZ) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.32f, outZ = -0.94f, creaseRow = 2)
    }
}
