package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.BeetleSkin
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Complete from-scratch rebuild of the VW Fusca (for ALL `CarBodyStyle.BEETLE` entries:
 * `fusca-1600` and `vw-fusca-br`), supporting all 8 Beetle skins while strictly honoring
 * the user's reference sheets:
 * - Bumblebee car (`image_bc642838.png`): glossy yellow body, twin conformal matte-black
 *   racing stripes flowing seamlessly from front hood -> arched roof -> rear louvered decklid,
 *   matte-black curved tubular bumpers w/ vertical overriders, black running boards/mirrors/trim,
 *   round chrome-ringed headlights, fender-top amber blinkers, 10-spoke alloys, twin pea-shooters.
 * - OGRO Rat Rod Baja (`image_22d6b454.png`): fenderless rusty patina body w/ cut-off rear
 *   decklid, drippy green "OGRO" graffiti hood decal, weathered white door circles, exposed VW
 *   front beam axle & coilovers, chunky wide open-wheel tires, HUGE exposed rear boxer turbo
 *   engine w/ red pulleys & belt, twin angled upward megaphone exhausts, tubular front/rear
 *   Baja bumper frames, internal rollcage bars, and tall matte-black GT rear wing.
 * - Classic skins (Azul, Cereja, Herbie #53, Polícia Civil, Táxi da Usina, Tunado Xenon).
 */
object FuscaGeometry {

    private const val FRONT_AXLE_Z = 1.22f
    private const val REAR_AXLE_Z = -1.22f

    private const val CHROME = 0xFFE2E8F0.toInt()
    private const val DARK_TRIM = 0xFF161A22.toInt()
    private const val STRIPE_BLACK = 0xFF14161A.toInt()
    private const val WELL_DARK = 0xFF0A0D12.toInt()
    private const val GLASS_SMOKE = 0xFF16202C.toInt()
    private const val HEAD_WHITE = 0xFFFFF8DC.toInt()
    private const val HEAD_XENON = 0xFFD9F3FF.toInt()
    private const val HEAD_AMBER = 0xFFF59E0B.toInt()
    private const val TAIL_RED = 0xFFD92626.toInt()
    private const val STEEL_RAW = 0xFF94A3B8.toInt()
    private const val STEEL_DARK = 0xFF3F4650.toInt()
    private const val ENGINE_ALU = 0xFFB0BAC6.toInt()
    private const val RUST_IRON = 0xFF5A3825.toInt()
    private const val RUST_FRAME = 0xFF4A2E1E.toInt()
    private const val PULLEY_RED = 0xFFDC2626.toInt()
    private const val POLICE_WHITE = 0xFFF1F5F9.toInt()
    private const val TAXI_BLUE = 0xFF1D4ED8.toInt()

    // Exact domed greenhouse dimensions shared between CabinBuilder and conformal stripes
    private const val CAB_Z_FBOT = 0.58f
    private const val CAB_Y_FBOT = 0.920f
    private const val CAB_W_FBOT = 0.586f
    private const val CAB_Z_FTOP = 0.30f
    private const val CAB_Y_FTOP = 1.380f
    private const val CAB_W_FTOP = 0.482f
    private const val CAB_Z_RBOT = -1.10f
    private const val CAB_Y_RBOT = 1.010f
    private const val CAB_W_RBOT = 0.570f
    private const val CAB_Z_RTOP = -0.76f
    private const val CAB_Y_RTOP = 1.360f
    private const val CAB_W_RTOP = 0.476f
    private const val CAB_MID_ROOF_Z = -0.18f
    private const val CAB_MID_ROOF_Y = 1.445f
    private const val CAB_MID_ROOF_W = 0.500f
    private const val CAB_ROOF_CROWN_Y = 0.062f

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
        val skin = Catalog.getBeetleSkin(spec)
        val isRat = skin == BeetleSkin.RAT_ROD
        val isBee = skin == BeetleSkin.BUMBLEBEE
        val isXenon = skin == BeetleSkin.TUNED_XENON
        val isHerbie = skin == BeetleSkin.HERBIE
        val isPolice = skin == BeetleSkin.POLICE
        val isTaxi = skin == BeetleSkin.TAXI

        val p = spec.primaryHex
        val hardwareMetal = when {
            isRat -> RUST_FRAME
            isBee -> DARK_TRIM
            else -> CHROME
        }
        val useChromeTrim = !isRat && !isBee && !isXenon
        val headCol = if (isXenon) HEAD_XENON else HEAD_WHITE

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, DARK_TRIM, hardwareMetal,
            defaultTail = TAIL_RED, defaultAmber = HEAD_AMBER,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sculpted rounded central Beetle tub (Rat Rod Baja cuts off the rear decklid behind z=-1.16!)
        val lowerRibs = if (isRat) {
            listOf(
                MeshBuilder.FuselageRib(-1.16f, 0.36f, 0.88f, 1.00f, 0.55f, 0.62f, 0.54f),
                MeshBuilder.FuselageRib(-1.04f, 0.27f, 0.90f, 1.02f, 0.58f, 0.65f, 0.54f),
                MeshBuilder.FuselageRib(-0.82f, 0.25f, 0.90f, 0.93f, 0.60f, 0.67f, 0.54f),
                MeshBuilder.FuselageRib(-0.34f, 0.25f, 0.88f, 0.88f, 0.60f, 0.67f, 0.55f),
                MeshBuilder.FuselageRib(0.36f, 0.25f, 0.88f, 0.88f, 0.59f, 0.66f, 0.54f),
                MeshBuilder.FuselageRib(0.58f, 0.26f, 0.87f, 0.94f, 0.58f, 0.64f, 0.53f),
                MeshBuilder.FuselageRib(0.76f, 0.26f, 0.86f, 0.945f, 0.56f, 0.62f, 0.51f),
                MeshBuilder.FuselageRib(1.04f, 0.26f, 0.80f, 0.895f, 0.52f, 0.58f, 0.45f),
                MeshBuilder.FuselageRib(1.38f, 0.27f, 0.68f, 0.775f, 0.46f, 0.52f, 0.37f),
                MeshBuilder.FuselageRib(1.68f, 0.29f, 0.54f, 0.615f, 0.38f, 0.43f, 0.28f),
                MeshBuilder.FuselageRib(1.88f, 0.32f, 0.42f, 0.47f, 0.30f, 0.34f, 0.20f)
            )
        } else {
            listOf(
                MeshBuilder.FuselageRib(-1.86f, 0.30f, 0.54f, 0.60f, 0.39f, 0.47f, 0.35f),
                MeshBuilder.FuselageRib(-1.68f, 0.28f, 0.72f, 0.85f, 0.49f, 0.59f, 0.47f),
                MeshBuilder.FuselageRib(-1.38f, 0.26f, 0.83f, 1.05f, 0.56f, 0.64f, 0.50f),
                MeshBuilder.FuselageRib(-1.12f, 0.26f, 0.96f, 1.12f, 0.58f, 0.66f, 0.50f),
                MeshBuilder.FuselageRib(-0.86f, 0.25f, 0.91f, 0.93f, 0.60f, 0.67f, 0.54f),
                MeshBuilder.FuselageRib(-0.34f, 0.25f, 0.88f, 0.88f, 0.60f, 0.67f, 0.55f),
                MeshBuilder.FuselageRib(0.36f, 0.25f, 0.88f, 0.88f, 0.59f, 0.66f, 0.54f),
                MeshBuilder.FuselageRib(0.58f, 0.26f, 0.87f, 0.94f, 0.58f, 0.64f, 0.53f),
                MeshBuilder.FuselageRib(0.76f, 0.26f, 0.86f, 0.945f, 0.56f, 0.62f, 0.51f),
                MeshBuilder.FuselageRib(1.04f, 0.26f, 0.80f, 0.895f, 0.52f, 0.58f, 0.45f),
                MeshBuilder.FuselageRib(1.38f, 0.27f, 0.68f, 0.775f, 0.46f, 0.52f, 0.37f),
                MeshBuilder.FuselageRib(1.68f, 0.29f, 0.54f, 0.615f, 0.38f, 0.43f, 0.28f),
                MeshBuilder.FuselageRib(1.88f, 0.32f, 0.42f, 0.47f, 0.30f, 0.34f, 0.20f)
            )
        }
        c.addBody(MeshBuilder.createLoftedRibs(lowerRibs), p)

        // Solid dark underbody floor so no light ever leaks underneath
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 0.98f, yBottom = 0.27f,
                zRear = if (isRat) -1.14f else -1.64f, yRearTop = 0.54f, zRearTop = -1.06f,
                yBeltMid = 0.64f, zCowl = 0.58f, yCowlTop = 0.62f,
                zFront = 1.64f, yFrontTop = 0.42f, topTaperX = 0.16f
            ),
            WELL_DARK
        )

        // Police white door contrasting panels (classic Polícia Civil livery)
        if (isPolice) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addBody(
                    MeshBuilder.createBox(0.022f, 0.49f, 0.88f),
                    POLICE_WHITE,
                    tx = side * 0.662f, ty = 0.605f, tz = 0.05f, rz = -side * 0.10f
                )
            }
        }
        // Taxi blue accent waist stripe
        if (isTaxi) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addBody(MeshBuilder.createBox(0.024f, 0.068f, 1.48f), TAXI_BLUE, tx = side * 0.664f, ty = 0.65f, tz = -0.05f)
            }
        }

        // 2. Domed rounded Fusca greenhouse with opaque smoked glass (plus optional rollcage peeking inside Rat Rod!)
        addDomedCabin(c, p, useChromeTrim, isRat)

        // 3. Fenders vs. Fenderless Baja Rat Rod Chassis & Engine
        val sortedRibs = lowerRibs.sortedBy { it.z }
        val tubWidthAtZ: (Float) -> Float = { qz -> sampleTubBeltWidth(sortedRibs, qz) }

        if (isRat) {
            addRatRodBajaAssembly(c, sortedRibs, extraDecals)
        } else {
            addClassicFendersAndRunningBoards(c, p, tubWidthAtZ, useChromeTrim, isBee, isXenon)
            addStreetExteriorDetails(c, hardwareMetal, useChromeTrim, isBee, isXenon, isHerbie, isTaxi, headCol, sortedRibs, extraDecals)
        }

        // 4. Windshield wipers tucked cleanly at cowl base
        for (wx in floatArrayOf(-0.20f, 0.16f)) {
            c.addTrim(MeshBuilder.createBox(0.26f, 0.014f, 0.018f), DARK_TRIM, tx = wx, ty = 0.945f, tz = 0.585f, rz = 0.12f)
        }

        // 5. Door shut-lines, handles & side wing mirrors
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.018f, 0.46f, 0.012f), DARK_TRIM, tx = side * 0.630f, ty = 0.59f, tz = 0.44f, rz = -side * 0.11f)
            c.addTrim(MeshBuilder.createBox(0.018f, 0.46f, 0.012f), DARK_TRIM, tx = side * 0.650f, ty = 0.59f, tz = -0.28f, rz = -side * 0.11f)
            if (isRat) {
                // Weathered bare-metal door handle & rugged dark rectangular Baja side mirrors
                c.addTrim(MeshBuilder.createBox(0.036f, 0.026f, 0.13f), STEEL_RAW, tx = side * 0.678f, ty = 0.785f, tz = -0.14f)
                c.addTrim(MeshBuilder.createBox(0.032f, 0.032f, 1.38f), RUST_FRAME, tx = side * 0.668f, ty = 0.278f, tz = -0.06f)
                c.addTrim(MeshBuilder.createCylinder(0.013f, 0.013f, 0.15f, 8), DARK_TRIM, tx = side * 0.68f, ty = 0.935f, tz = 0.42f, rz = -side * 0.78f)
                c.addTrim(MeshBuilder.createBox(0.11f, 0.075f, 0.036f), DARK_TRIM, tx = side * 0.76f, ty = 0.975f, tz = 0.42f)
            } else {
                // Clean side belt molding spear (black for Bumblebee/Xenon, chrome for classic)
                val beltMatCol = if (useChromeTrim) CHROME else DARK_TRIM
                val handleCol = if (useChromeTrim) CHROME else DARK_TRIM
                val addTrimOrChrome: (MeshData, Int, Float, Float, Float, Float, Float, Float) -> Unit =
                    if (useChromeTrim) { m, col, tx, ty, tz, rx, ry, rz -> c.addChrome(m, col, tx, ty, tz, rx, ry, rz) }
                    else { m, col, tx, ty, tz, rx, ry, rz -> c.addTrim(m, col, tx, ty, tz, rx, ry, rz) }
                addTrimOrChrome(MeshBuilder.createBox(0.024f, 0.020f, 1.52f), beltMatCol, side * 0.658f, 0.850f, -0.06f, 0f, 0f, 0f)
                addTrimOrChrome(MeshBuilder.createBox(0.040f, 0.026f, 0.135f), handleCol, side * 0.678f, 0.785f, -0.14f, 0f, 0f, 0f)
                // Side wing mirrors (round classic chrome or compact black sporty mirror for Bumblebee/Xenon)
                addTrimOrChrome(MeshBuilder.createCylinder(0.013f, 0.013f, 0.15f, 8), handleCol, side * 0.68f, 0.935f, 0.42f, 0f, 0f, -side * 0.72f)
                addTrimOrChrome(MeshBuilder.createCylinder(0.064f, 0.064f, 0.038f, 14), handleCol, side * 0.75f, 0.985f, 0.42f, PI.toFloat() * 0.5f, 0f, 0f)
            }
        }

        // 6. Skin-specific continuous Bumblebee racing stripes (hood -> domed roof -> rear louvered decklid)
        if (isBee) {
            addBumblebeeRacingStripes(c, sortedRibs, extraDecals)
        }

        // 7. Return CarBlueprint tailored per skin
        return when {
            isRat -> CarBlueprint(
                style = CarBodyStyle.BEETLE,
                wheelStyle = WheelStyle.RAT_LUG,
                wheelRadius = 0.368f,
                wheelWidth = 0.245f,
                wheelTrackX = 0.875f,
                frontAxleZ = FRONT_AXLE_Z,
                rearAxleZ = REAR_AXLE_Z,
                roofY = 1.50f,
                hoodY = 0.94f,
                lengthZ = 3.92f,
                rearWheelWidth = 0.390f
            )
            isBee || isXenon -> CarBlueprint(
                style = CarBodyStyle.BEETLE,
                wheelStyle = WheelStyle.FORGED_SPOKE,
                wheelRadius = 0.345f,
                wheelWidth = 0.255f,
                wheelTrackX = 0.800f,
                frontAxleZ = FRONT_AXLE_Z,
                rearAxleZ = REAR_AXLE_Z,
                roofY = 1.49f,
                hoodY = 0.94f,
                lengthZ = 3.88f
            )
            else -> CarBlueprint(
                style = CarBodyStyle.BEETLE,
                wheelStyle = WheelStyle.BABY_MOON,
                wheelRadius = 0.340f,
                wheelWidth = 0.240f,
                wheelTrackX = 0.790f,
                frontAxleZ = FRONT_AXLE_Z,
                rearAxleZ = REAR_AXLE_Z,
                roofY = 1.49f,
                hoodY = 0.94f,
                lengthZ = 3.86f
            )
        }
    }

    private fun addDomedCabin(c: CarMeshCollector, bodyCol: Int, useChromeTrim: Boolean, isRat: Boolean) {
        // Solid dark opaque inner core so zero light or gaps ever peek through smoked glass
        c.addTrim(MeshBuilder.createBox(0.84f, 0.40f, 0.92f), WELL_DARK, ty = 1.12f, tz = -0.22f)

        // Subtle interior rollcage bars peeking just behind the glass on Rat Rod Baja (`image_22d6b454.png`)
        if (isRat) {
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createCylinder(0.020f, 0.020f, 0.52f, 8), STEEL_DARK, tx = side * 0.43f, ty = 1.16f, tz = -0.24f, rz = side * 0.14f)
                c.addTrim(MeshBuilder.createCylinder(0.018f, 0.018f, 0.62f, 8), STEEL_DARK, tx = side * 0.41f, ty = 1.16f, tz = -0.58f, rx = 0.72f)
            }
            c.addTrim(MeshBuilder.createCylinder(0.020f, 0.020f, 0.84f, 8), STEEL_DARK, ty = 1.35f, tz = -0.26f, rz = PI.toFloat() * 0.5f)
        }

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = CAB_Z_FBOT, yFrontBot = CAB_Y_FBOT, wFrontBot = CAB_W_FBOT,
                zFrontTop = CAB_Z_FTOP, yFrontTop = CAB_Y_FTOP, wFrontTop = CAB_W_FTOP,
                zRearBot = CAB_Z_RBOT, yRearBot = CAB_Y_RBOT, wRearBot = CAB_W_RBOT,
                zRearTop = CAB_Z_RTOP, yRearTop = CAB_Y_RTOP, wRearTop = CAB_W_RTOP,
                midRoofZ = CAB_MID_ROOF_Z, midRoofY = CAB_MID_ROOF_Y, midRoofW = CAB_MID_ROOF_W,
                midBeltZ = -0.74f, midBeltY = 0.892f, midBeltW = 0.620f,
                roofCrownY = CAB_ROOF_CROWN_Y,
                windshieldCrownZ = 0.044f,
                rearGlassCrownZ = 0.036f,
                aPillarWidthZ = 0.046f,
                bPillarZ = -0.20f,
                bPillarWidthZ = 0.062f,
                cPillarBotWidthZ = 0.145f,
                cPillarTopWidthZ = 0.115f,
                ventPostZ = 0.16f,
                roofColor = bodyCol,
                pillarColor = bodyCol,
                bPillarColor = bodyCol,
                trimColor = DARK_TRIM,
                chromeColor = if (useChromeTrim) CHROME else DARK_TRIM,
                glassColor = GLASS_SMOKE,
                useChromeBeltTrim = useChromeTrim
            ),
            c
        )
    }

    private fun addClassicFendersAndRunningBoards(
        c: CarMeshCollector,
        bodyCol: Int,
        tubWidthAtZ: (Float) -> Float,
        useChromeTrim: Boolean,
        isBee: Boolean,
        isXenon: Boolean
    ) {
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                MeshBuilder.createBeetlePontoonFender(
                    sideSign = side, isFront = true,
                    centerZ = FRONT_AXLE_Z, wheelY = 0.340f, archRadius = 0.408f,
                    tubWidthAtZ = tubWidthAtZ, segs = 28
                ), bodyCol
            )
            c.addBody(
                MeshBuilder.createBeetlePontoonFender(
                    sideSign = side, isFront = false,
                    centerZ = REAR_AXLE_Z, wheelY = 0.340f, archRadius = 0.408f,
                    tubWidthAtZ = tubWidthAtZ, segs = 28
                ), bodyCol
            )
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.382f, 0.382f, 0.14f, 16),
                    WELL_DARK, tx = side * 0.56f, ty = 0.340f, tz = wz, rz = PI.toFloat() * 0.5f
                )
            }
            // Flat black running boards (estribos) with chrome strip on classics or black/subtle trim on Bumblebee/Xenon
            c.addTrim(MeshBuilder.createBox(0.33f, 0.064f, 1.70f), DARK_TRIM, tx = side * 0.715f, ty = 0.268f, tz = 0f)
            if (useChromeTrim) {
                c.addChrome(MeshBuilder.createBox(0.028f, 0.030f, 1.68f), CHROME, tx = side * 0.882f, ty = 0.278f, tz = 0f)
            } else if (isBee || isXenon) {
                c.addTrim(MeshBuilder.createBox(0.024f, 0.026f, 1.68f), STEEL_DARK, tx = side * 0.880f, ty = 0.276f, tz = 0f)
            }
        }
    }

    private fun addStreetExteriorDetails(
        c: CarMeshCollector,
        hardwareMetal: Int,
        useChromeTrim: Boolean,
        isBee: Boolean,
        isXenon: Boolean,
        isHerbie: Boolean,
        isTaxi: Boolean,
        headCol: Int,
        sortedRibs: List<MeshBuilder.FuselageRib>,
        extraDecals: MutableList<Pair<Int, MeshData>>
    ) {
        val addHw: (MeshData, Int, Float, Float, Float, Float, Float, Float) -> Unit =
            if (useChromeTrim) { m, col, tx, ty, tz, rx, ry, rz -> c.addChrome(m, col, tx, ty, tz, rx, ry, rz) }
            else { m, col, tx, ty, tz, rx, ry, rz -> c.addTrim(m, col, tx, ty, tz, rx, ry, rz) }

        // Hood center spear, emblem badge & latch handle (skip spear on Bumblebee so twin black stripes stay clean!)
        if (!isBee) {
            addHw(MeshBuilder.createBox(0.026f, 0.018f, 0.76f), hardwareMetal, 0f, 0.80f, 1.26f, 0.29f, 0f, 0f)
            addHw(MeshBuilder.createCylinder(0.056f, 0.056f, 0.018f, 16), hardwareMetal, 0f, 0.695f, 1.56f, 0.44f, 0f, 0f)
            c.addTrim(MeshBuilder.createCylinder(0.044f, 0.044f, 0.020f, 14), DARK_TRIM, ty = 0.695f, tz = 1.56f, rx = 0.44f)
        }
        addHw(MeshBuilder.createBox(0.036f, 0.062f, 0.072f), hardwareMetal, 0f, 0.575f, 1.74f, 0.48f, 0f, 0f)

        // Rear louvered engine decklid vents + T-handle
        for (i in 0..5) {
            val lz = -1.21f - i * 0.046f
            val ly = sampleTubTopY(sortedRibs, 0f, lz) + 0.008f
            c.addTrim(MeshBuilder.createBox(0.52f, 0.014f, 0.016f), DARK_TRIM, ty = ly, tz = lz)
        }
        addHw(MeshBuilder.createBox(0.048f, 0.048f, 0.072f), hardwareMetal, 0f, 0.735f, -1.78f, 0f, 0f, 0f)

        // Curved tubular bumpers: MATTE-BLACK w/ vertical overriders on Bumblebee (`image_bc642838.png`), CHROME on classics
        for (endSign in floatArrayOf(1f, -1f)) {
            val bz = endSign * 1.94f
            addHw(MeshBuilder.createBox(1.48f, 0.105f, 0.076f), hardwareMetal, 0f, 0.355f, bz, 0f, 0f, 0f)
            c.addTrim(MeshBuilder.createBox(1.49f, 0.030f, 0.082f), DARK_TRIM, ty = 0.355f, tz = bz)
            for (side in floatArrayOf(-1f, 1f)) {
                addHw(
                    MeshBuilder.createBox(0.24f, 0.100f, 0.072f), hardwareMetal,
                    side * 0.840f, 0.355f, bz - endSign * 0.046f, 0f, side * endSign * 0.42f, 0f
                )
                // Twin vertical bumper overriders + upper guard tube
                addHw(MeshBuilder.createCapsule(0.038f, 0.22f), hardwareMetal, side * 0.41f, 0.420f, bz + endSign * 0.022f, 0f, 0f, 0f)
                addHw(MeshBuilder.createCylinder(0.018f, 0.018f, 0.17f, 8), hardwareMetal, side * 0.80f, 0.445f, bz - endSign * 0.008f, 0f, 0f, 0f)
            }
            addHw(MeshBuilder.createCylinder(0.020f, 0.020f, 1.62f, 10), hardwareMetal, 0f, 0.525f, bz + endSign * 0.022f, 0f, 0f, PI.toFloat() * 0.5f)
        }

        // Upright round chrome-ringed headlights, fender-top amber blinkers & oval rear taillights
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createCylinder(0.138f, 0.138f, 0.13f, 16), DARK_TRIM, tx = side * 0.710f, ty = 0.620f, tz = 1.69f, rx = PI.toFloat() * 0.5f - 0.22f)
            c.addChrome(MeshBuilder.createCylinder(0.154f, 0.154f, 0.15f, 18), CHROME, tx = side * 0.710f, ty = 0.620f, tz = 1.68f, rx = PI.toFloat() * 0.5f - 0.22f)
            c.addHead(MeshBuilder.createCylinder(0.124f, 0.124f, 0.06f, 18), headCol, tx = side * 0.710f, ty = 0.630f, tz = 1.755f, rx = PI.toFloat() * 0.5f - 0.22f)
            c.addClearLens(MeshBuilder.createCylinder(0.132f, 0.132f, 0.030f, 18), 0xFFE6F3FF.toInt(), tx = side * 0.710f, ty = 0.635f, tz = 1.785f, rx = PI.toFloat() * 0.5f - 0.22f)

            // Fender-top bullet amber turn signal
            addHw(MeshBuilder.createCylinder(0.042f, 0.056f, 0.13f, 10), hardwareMetal, side * 0.720f, 0.870f, 1.38f, PI.toFloat() * 0.5f, 0f, 0f)
            c.addAmber(MeshBuilder.createSphere(0.046f, 10, 8), HEAD_AMBER, tx = side * 0.720f, ty = 0.875f, tz = 1.445f)

            // Iconic upright oval Fusca rear taillight ("Fafá")
            addHw(MeshBuilder.createCapsule(0.072f, 0.092f), hardwareMetal, side * 0.718f, 0.590f, -1.72f, 0f, 0f, 0f)
            c.addTail(MeshBuilder.createCapsule(0.058f, 0.070f), TAIL_RED, tx = side * 0.718f, ty = 0.562f, tz = -1.748f)
            c.addAmber(MeshBuilder.createCylinder(0.048f, 0.052f, 0.042f, 12), HEAD_AMBER, tx = side * 0.718f, ty = 0.638f, tz = -1.748f, rx = PI.toFloat() * 0.5f)
            c.addClearLens(MeshBuilder.createCapsule(0.060f, 0.076f), 0xFFFFEEEE.toInt(), tx = side * 0.718f, ty = 0.592f, tz = -1.770f)
        }

        // Twin chrome pea-shooter exhaust pipes
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createCylinder(0.036f, 0.036f, 0.24f, 12), CHROME, tx = side * 0.30f, ty = 0.255f, tz = -1.92f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.022f, 0.022f, 0.25f, 10), WELL_DARK, tx = side * 0.30f, ty = 0.255f, tz = -1.925f, rx = PI.toFloat() * 0.5f)
        }

        // Rear license plate (Mercosul decal 5)
        val rearPlate = MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.38f, 0.12f), ty = 0.635f, tz = -1.825f, ry = PI.toFloat(), rx = -0.32f)
        extraDecals.add(5 to rearPlate)

        // Tuned Xenon low ducktail/whale-tail rear spoiler
        if (isXenon) {
            c.addTrim(MeshBuilder.createBox(0.92f, 0.045f, 0.24f), DARK_TRIM, ty = 1.07f, tz = -1.44f, rx = 0.28f)
            for (side in floatArrayOf(-1f, 1f)) {
                c.addTrim(MeshBuilder.createBox(0.06f, 0.16f, 0.26f), DARK_TRIM, tx = side * 0.44f, ty = 1.01f, tz = -1.40f)
            }
        }

        // Taxi illuminated roof sign
        if (isTaxi) {
            c.addTrim(MeshBuilder.createBox(0.42f, 0.11f, 0.16f), DARK_TRIM, ty = 1.54f, tz = -0.06f)
            c.addHead(MeshBuilder.createBox(0.36f, 0.08f, 0.17f), HEAD_AMBER, ty = 1.54f, tz = -0.06f)
        }

        // Herbie #53 conformal hood stripes & door roundels
        if (isHerbie) {
            addConformalHoodDecal(sortedRibs, extraDecals, texId = 1, zStart = 0.72f, zEnd = 1.80f, halfWidth = 0.42f, lift = 0.014f)
            addDoorRoundels(extraDecals, texId = 4, zBack = -0.22f, zFront = 0.28f, yBot = 0.38f, yTop = 0.84f)
        }
    }

    /**
     * Twin matte-black racing stripes running continuously over the front hood, domed roof,
     * and rear louvered decklid matching `image_bc642838.png`.
     */
    private fun addBumblebeeRacingStripes(
        c: CarMeshCollector,
        sortedRibs: List<MeshBuilder.FuselageRib>,
        extraDecals: MutableList<Pair<Int, MeshData>>
    ) {
        val hoodZs = floatArrayOf(0.58f, 0.68f, 0.80f, 0.94f, 1.10f, 1.26f, 1.42f, 1.58f, 1.72f, 1.82f)
        val deckZs = floatArrayOf(-1.10f, -1.22f, -1.36f, -1.50f, -1.64f, -1.76f, -1.84f)

        for (side in floatArrayOf(-1f, 1f)) {
            val innerX = side * 0.044f
            val outerX = side * 0.178f
            val xL = min(innerX, outerX)
            val xR = max(innerX, outerX)

            // Front hood stripe segment
            c.addTrim(buildTubSurfaceRibbon(sortedRibs, hoodZs, xL, xR, lift = 0.011f), STRIPE_BLACK)
            // Rear decklid stripe segment
            c.addTrim(buildTubSurfaceRibbon(sortedRibs, deckZs, xL, xR, lift = 0.011f), STRIPE_BLACK)

            // Arched domed roof stripe segment (from windshield header z=0.30 to rear glass header z=-0.76)
            val roofSteps = 10
            val roofZs = FloatArray(roofSteps + 1) { i ->
                val t = i.toFloat() / roofSteps
                CAB_Z_RTOP + (CAB_Z_FTOP - CAB_Z_RTOP) * t
            }
            c.addTrim(buildRoofSurfaceRibbon(roofZs, xL, xR, lift = 0.012f), STRIPE_BLACK)

            // Crisp thin matte-black shoulder accent pinstripe along side beltline like `image_bc642838.png`
            c.addTrim(MeshBuilder.createBox(0.012f, 0.016f, 1.54f), STRIPE_BLACK, tx = side * 0.662f, ty = 0.818f, tz = -0.05f)
        }

        // Autobot crest emblem right above the front nose bumper
        val crest = MeshBuilder.transformMesh(
            MeshBuilder.createPlaneXY(0.14f, 0.14f),
            ty = 0.640f, tz = 1.66f, rx = -1.04f
        )
        extraDecals.add(16 to crest)
    }

    /**
     * Fenderless "OGRO" Rat Rod Baja Beetle matching `image_22d6b454.png`:
     * - Exposed VW front beam axle, coilovers & rusty tubular front bumper frame
     * - Rear swing-axle tubes, coilovers & wide open-wheel stance
     * - Huge exposed air-cooled rear boxer turbo engine w/ red pulleys, belt & intake stacks
     * - Twin angled upward megaphone exhaust pipes
     * - Tall matte-black GT rear wing on angled stanchions
     * - Conformal green drippy graffiti "OGRO" hood decal (25) + weathered white door circles (26) + vintage plate (17)
     */
    private fun addRatRodBajaAssembly(
        c: CarMeshCollector,
        sortedRibs: List<MeshBuilder.FuselageRib>,
        extraDecals: MutableList<Pair<Int, MeshData>>
    ) {
        // 1. Conformal green drippy "OGRO" graffiti hood decal & white weathered door circles
        addConformalHoodDecal(sortedRibs, extraDecals, texId = 25, zStart = 0.72f, zEnd = 1.72f, halfWidth = 0.45f, lift = 0.015f)
        addDoorRoundels(extraDecals, texId = 26, zBack = -0.28f, zFront = 0.28f, yBot = 0.36f, yTop = 0.84f)

        // Vintage weathered license plate on lower rear tubular frame
        val rearPlate = MeshBuilder.transformMesh(
            MeshBuilder.createPlaneXY(0.36f, 0.12f),
            ty = 0.48f, tz = -1.84f, ry = PI.toFloat()
        )
        extraDecals.add(17 to rearPlate)

        // 2. Front nose round headlights (tucked tightly into cut-off fenderless nose) + rusty Baja front bumper bar
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createCylinder(0.115f, 0.115f, 0.10f, 14), RUST_IRON, tx = side * 0.42f, ty = 0.56f, tz = 1.78f, rx = PI.toFloat() * 0.5f - 0.16f)
            c.addHead(MeshBuilder.createCylinder(0.095f, 0.095f, 0.04f, 14), HEAD_WHITE, tx = side * 0.42f, ty = 0.566f, tz = 1.82f, rx = PI.toFloat() * 0.5f - 0.16f)
        }
        // Tubular rusty front Baja push bar
        c.addTrim(MeshBuilder.createCylinder(0.026f, 0.026f, 0.96f, 10), RUST_FRAME, ty = 0.33f, tz = 1.98f, rz = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createCylinder(0.022f, 0.022f, 0.84f, 10), RUST_FRAME, ty = 0.47f, tz = 1.95f, rz = PI.toFloat() * 0.5f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createCylinder(0.022f, 0.022f, 0.30f, 8), RUST_FRAME, tx = side * 0.32f, ty = 0.37f, tz = 1.82f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.020f, 0.020f, 0.16f, 8), RUST_FRAME, tx = side * 0.40f, ty = 0.40f, tz = 1.96f)
            c.addTrim(MeshBuilder.createCylinder(0.020f, 0.020f, 0.16f, 8), RUST_FRAME, tx = side * 0.44f, ty = 0.38f, tz = 1.92f, ry = side * 0.5f, rx = 0.5f)
        }

        // 3. Exposed front VW torsion beam axle, steering tie-rods & coilover shocks
        c.addTrim(MeshBuilder.createCylinder(0.048f, 0.048f, 1.56f, 10), STEEL_DARK, ty = 0.34f, tz = FRONT_AXLE_Z, rz = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createCylinder(0.036f, 0.036f, 1.48f, 10), STEEL_DARK, ty = 0.44f, tz = FRONT_AXLE_Z + 0.04f, rz = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createCylinder(0.018f, 0.018f, 1.66f, 8), STEEL_RAW, ty = 0.37f, tz = FRONT_AXLE_Z - 0.10f, rz = PI.toFloat() * 0.5f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Trailing control arm + coilover spring shock angled inward toward nose tub
            c.addTrim(MeshBuilder.createBox(0.048f, 0.042f, 0.36f), STEEL_DARK, tx = side * 0.66f, ty = 0.34f, tz = FRONT_AXLE_Z - 0.06f, ry = side * 0.16f)
            c.addTrim(MeshBuilder.createCylinder(0.026f, 0.026f, 0.44f, 8), STEEL_RAW, tx = side * 0.64f, ty = 0.54f, tz = FRONT_AXLE_Z - 0.04f, rz = side * 0.36f)
            c.addTrim(MeshBuilder.createCylinder(0.042f, 0.042f, 0.24f, 10), DARK_TRIM, tx = side * 0.64f, ty = 0.54f, tz = FRONT_AXLE_Z - 0.04f, rz = side * 0.36f)
            // Brake disc/hub backing peeking behind open-wheel rim
            c.addTrim(MeshBuilder.createCylinder(0.20f, 0.20f, 0.05f, 14), STEEL_DARK, tx = side * 0.78f, ty = 0.368f, tz = FRONT_AXLE_Z, rz = PI.toFloat() * 0.5f)
        }

        // 4. Exposed rear swing-axle tubes, heavy coilovers & open-wheel rear hub frames
        c.addTrim(MeshBuilder.createCylinder(0.055f, 0.055f, 1.54f, 12), STEEL_DARK, ty = 0.37f, tz = REAR_AXLE_Z, rz = PI.toFloat() * 0.5f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createCylinder(0.032f, 0.032f, 0.46f, 10), STEEL_RAW, tx = side * 0.60f, ty = 0.57f, tz = REAR_AXLE_Z - 0.04f, rz = side * 0.28f)
            c.addTrim(MeshBuilder.createCylinder(0.048f, 0.048f, 0.26f, 10), DARK_TRIM, tx = side * 0.60f, ty = 0.57f, tz = REAR_AXLE_Z - 0.04f, rz = side * 0.28f)
            c.addTrim(MeshBuilder.createBox(0.06f, 0.05f, 0.48f), RUST_FRAME, tx = side * 0.58f, ty = 0.38f, tz = REAR_AXLE_Z + 0.16f, ry = -side * 0.22f)
        }

        // 5. Rear engine bay bulkhead vents (slats visible directly under rear window)
        for (i in 0..7) {
            val lx = -0.35f + i * 0.10f
            c.addTrim(MeshBuilder.createBox(0.022f, 0.085f, 0.025f), WELL_DARK, tx = lx, ty = 1.00f, tz = -1.14f, rx = 0.22f)
        }

        // 6. HUGE Exposed Rear Air-Cooled Boxer Turbo Engine (`image_22d6b454.png`)
        // Crankcase block + doghouse cooling shroud
        c.addChrome(MeshBuilder.createBox(0.56f, 0.36f, 0.46f), STEEL_DARK, ty = 0.58f, tz = -1.36f)
        c.addChrome(MeshBuilder.createBox(0.46f, 0.28f, 0.32f), ENGINE_ALU, ty = 0.78f, tz = -1.28f)
        c.addTrim(MeshBuilder.createBox(0.38f, 0.10f, 0.28f), STEEL_DARK, ty = 0.40f, tz = -1.40f)
        // Exposed flat-4 cylinder banks & valve covers jutting left/right
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createBox(0.28f, 0.20f, 0.38f), ENGINE_ALU, tx = side * 0.36f, ty = 0.58f, tz = -1.38f)
            c.addTrim(MeshBuilder.createBox(0.05f, 0.16f, 0.34f), STEEL_DARK, tx = side * 0.51f, ty = 0.58f, tz = -1.38f)
            // Twin upright intake velocity stacks & fuel rail
            for (iz in floatArrayOf(-1.28f, -1.44f)) {
                c.addChrome(MeshBuilder.createCylinder(0.036f, 0.044f, 0.18f, 10), ENGINE_ALU, tx = side * 0.34f, ty = 0.76f, tz = iz)
                c.addTrim(MeshBuilder.createCylinder(0.028f, 0.028f, 0.19f, 8), WELL_DARK, tx = side * 0.34f, ty = 0.765f, tz = iz)
            }
        }
        // Central turbocharger snail housing + curved polished aluminum charge pipe!
        c.addChrome(MeshBuilder.createTorus(0.115f, 0.055f, 10, 16), ENGINE_ALU, tx = 0.08f, ty = 0.86f, tz = -1.48f, ry = PI.toFloat() * 0.5f)
        c.addTrim(MeshBuilder.createCylinder(0.072f, 0.072f, 0.14f, 12), STEEL_DARK, tx = -0.02f, ty = 0.86f, tz = -1.48f, rz = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createCylinder(0.052f, 0.052f, 0.28f, 10), ENGINE_ALU, tx = 0.20f, ty = 0.86f, tz = -1.46f, rz = 0.55f)
        // Exposed rear crank & alternator pulleys with serpentine belt
        c.addChrome(MeshBuilder.createCylinder(0.105f, 0.105f, 0.045f, 14), STEEL_RAW, ty = 0.52f, tz = -1.62f, rx = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createCylinder(0.082f, 0.082f, 0.045f, 14), ENGINE_ALU, ty = 0.74f, tz = -1.60f, rx = PI.toFloat() * 0.5f)
        c.addTail(MeshBuilder.createCylinder(0.052f, 0.052f, 0.052f, 12), PULLEY_RED, ty = 0.52f, tz = -1.63f, rx = PI.toFloat() * 0.5f)
        c.addTail(MeshBuilder.createCylinder(0.040f, 0.040f, 0.052f, 12), PULLEY_RED, ty = 0.74f, tz = -1.61f, rx = PI.toFloat() * 0.5f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.024f, 0.24f, 0.028f), DARK_TRIM, tx = side * 0.078f, ty = 0.63f, tz = -1.61f, rz = -side * 0.12f)
        }

        // 7. Twin dramatic angled upward megaphone exhaust pipes shooting out past the turbo!
        for (side in floatArrayOf(-1f, 1f)) {
            // Swept collector header pipe
            c.addChrome(MeshBuilder.createCylinder(0.044f, 0.044f, 0.42f, 10), STEEL_RAW, tx = side * 0.34f, ty = 0.56f, tz = -1.64f, rx = 0.92f, ry = side * 0.28f)
            // Bold angled upward megaphone tip
            c.addChrome(MeshBuilder.createCylinder(0.056f, 0.038f, 0.54f, 12), CHROME, tx = side * 0.42f, ty = 0.80f, tz = -1.78f, rx = 0.82f, rz = -side * 0.32f)
            c.addTrim(MeshBuilder.createCylinder(0.046f, 0.046f, 0.05f, 10), WELL_DARK, tx = side * 0.50f, ty = 0.99f, tz = -1.96f, rx = 0.82f, rz = -side * 0.32f)
        }

        // 8. Tubular rear Baja bumper frame wrapping around the exposed boxer engine
        c.addChrome(MeshBuilder.createCylinder(0.028f, 0.028f, 0.96f, 10), STEEL_RAW, ty = 0.40f, tz = -1.80f, rz = PI.toFloat() * 0.5f)
        c.addChrome(MeshBuilder.createCylinder(0.024f, 0.024f, 0.82f, 10), STEEL_RAW, ty = 0.56f, tz = -1.78f, rz = PI.toFloat() * 0.5f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createCylinder(0.026f, 0.026f, 0.62f, 10), STEEL_RAW, tx = side * 0.44f, ty = 0.44f, tz = -1.48f, rx = PI.toFloat() * 0.5f)
            c.addChrome(MeshBuilder.createCylinder(0.024f, 0.024f, 0.20f, 8), STEEL_RAW, tx = side * 0.42f, ty = 0.48f, tz = -1.79f)
            // Compact round rear taillights mounted on the tubular engine cage
            c.addTrim(MeshBuilder.createCylinder(0.055f, 0.055f, 0.04f, 12), DARK_TRIM, tx = side * 0.46f, ty = 0.60f, tz = -1.76f, rx = PI.toFloat() * 0.5f)
            c.addTail(MeshBuilder.createCylinder(0.045f, 0.045f, 0.044f, 12), TAIL_RED, tx = side * 0.46f, ty = 0.60f, tz = -1.775f, rx = PI.toFloat() * 0.5f)
        }

        // 9. Tall matte-black GT rear wing on dual angled stanchion struts rising cleanly from rear deck
        c.addTrim(MeshBuilder.createBox(1.52f, 0.046f, 0.28f), DARK_TRIM, ty = 1.44f, tz = -1.68f, rx = 0.14f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Angled wing endplates
            c.addTrim(MeshBuilder.createBox(0.028f, 0.20f, 0.34f), DARK_TRIM, tx = side * 0.76f, ty = 1.45f, tz = -1.68f, rx = 0.14f)
            // Main forward & rear triangulated stanchion struts
            c.addTrim(MeshBuilder.createBox(0.028f, 0.58f, 0.058f), STEEL_DARK, tx = side * 0.36f, ty = 1.18f, tz = -1.44f, rx = -0.62f)
            c.addTrim(MeshBuilder.createBox(0.026f, 0.50f, 0.046f), STEEL_DARK, tx = side * 0.36f, ty = 1.14f, tz = -1.36f, rx = -0.44f)
        }
    }

    // -------------------------------------------------------------------------
    // Exact surface samplers & conformal decal/stripe builders
    // -------------------------------------------------------------------------

    private fun sampleTubBeltWidth(sortedRibs: List<MeshBuilder.FuselageRib>, qz: Float): Float {
        if (qz <= sortedRibs.first().z) return sortedRibs.first().hwBelt
        if (qz >= sortedRibs.last().z) return sortedRibs.last().hwBelt
        for (i in 0 until sortedRibs.size - 1) {
            val r0 = sortedRibs[i]; val r1 = sortedRibs[i + 1]
            if (qz in r0.z..r1.z) {
                val t = (qz - r0.z) / max(0.001f, r1.z - r0.z)
                return r0.hwBelt + (r1.hwBelt - r0.hwBelt) * t
            }
        }
        return sortedRibs.last().hwBelt
    }

    /** Exact top Y on `MeshBuilder.createLoftedRibs` at lateral `x` and longitudinal `qz`. */
    private fun sampleTubTopY(sortedRibs: List<MeshBuilder.FuselageRib>, x: Float, qz: Float): Float {
        var r0 = sortedRibs.first()
        var r1 = sortedRibs.last()
        var t = 0f
        if (qz <= r0.z) {
            r1 = r0; t = 0f
        } else if (qz >= r1.z) {
            r0 = r1; t = 0f
        } else {
            for (i in 0 until sortedRibs.size - 1) {
                val a = sortedRibs[i]; val b = sortedRibs[i + 1]
                if (qz in a.z..b.z) {
                    r0 = a; r1 = b
                    t = (qz - a.z) / max(0.001f, b.z - a.z)
                    break
                }
            }
        }
        val topY = r0.topY + (r1.topY - r0.topY) * t
        val beltY = r0.beltY + (r1.beltY - r0.beltY) * t
        val hwTop = r0.hwTop + (r1.hwTop - r0.hwTop) * t
        val crownX = max(0.01f, hwTop * 0.56f)
        val crownY = topY - (topY - beltY) * 0.07f
        val ax = abs(x)
        return if (ax <= crownX) {
            topY + (crownY - topY) * (ax / crownX)
        } else {
            val shoulderX = hwTop + ((r0.hwBelt + (r1.hwBelt - r0.hwBelt) * t) - hwTop) * 0.42f
            val shoulderY = beltY + (topY - beltY) * 0.62f
            val f = ((ax - crownX) / max(0.01f, shoulderX - crownX)).coerceIn(0f, 1f)
            crownY + (shoulderY - crownY) * f
        }
    }

    /** Exact arched domed roof Y at lateral `x` and longitudinal `qz`. */
    private fun sampleRoofTopY(x: Float, qz: Float): Float {
        val baseTopY: Float
        val halfW: Float
        if (qz >= CAB_MID_ROOF_Z) {
            val u = ((qz - CAB_MID_ROOF_Z) / max(0.001f, CAB_Z_FTOP - CAB_MID_ROOF_Z)).coerceIn(0f, 1f)
            baseTopY = CAB_MID_ROOF_Y + (CAB_Y_FTOP - CAB_MID_ROOF_Y) * u * u
            halfW = CAB_MID_ROOF_W + (CAB_W_FTOP - CAB_MID_ROOF_W) * u
        } else {
            val u = ((CAB_MID_ROOF_Z - qz) / max(0.001f, CAB_MID_ROOF_Z - CAB_Z_RTOP)).coerceIn(0f, 1f)
            baseTopY = CAB_MID_ROOF_Y + (CAB_Y_RTOP - CAB_MID_ROOF_Y) * u * u
            halfW = CAB_MID_ROOF_W + (CAB_W_RTOP - CAB_MID_ROOF_W) * u
        }
        val xn = (abs(x) / max(0.01f, halfW)).coerceIn(0f, 1f)
        return baseTopY + CAB_ROOF_CROWN_Y * (1f - xn * xn)
    }

    private fun buildTubSurfaceRibbon(
        sortedRibs: List<MeshBuilder.FuselageRib>,
        zs: FloatArray,
        xL: Float,
        xR: Float,
        lift: Float
    ): MeshData = buildRibbonMesh(zs, xL, xR, lift) { x, z -> sampleTubTopY(sortedRibs, x, z) }

    private fun buildRoofSurfaceRibbon(
        zs: FloatArray,
        xL: Float,
        xR: Float,
        lift: Float
    ): MeshData = buildRibbonMesh(zs, xL, xR, lift) { x, z -> sampleRoofTopY(x, z) }

    private fun buildRibbonMesh(
        zs: FloatArray,
        xL: Float,
        xR: Float,
        lift: Float,
        heightFn: (Float, Float) -> Float
    ): MeshData {
        val xSteps = 3
        val cols = xSteps + 1
        val verts = ArrayList<Float>()
        val idxs = ArrayList<Int>()
        for (ri in zs.indices) {
            val z = zs[ri]
            val dz = 0.04f
            val slopeZ = (heightFn(0.5f * (xL + xR), z + dz) - heightFn(0.5f * (xL + xR), z - dz)) / (2f * dz)
            var ny = 1f
            var nz = -slopeZ
            val nLen = sqrt(ny * ny + nz * nz).coerceAtLeast(0.001f)
            ny /= nLen; nz /= nLen
            val vTex = ri.toFloat() / max(1, zs.size - 1)
            for (ci in 0..xSteps) {
                val u = ci.toFloat() / xSteps
                val x = xL + (xR - xL) * u
                val y = heightFn(x, z) + lift
                verts.addAll(listOf(x, y, z, 0f, ny, nz, u, vTex))
            }
            if (ri < zs.size - 1) {
                val r0 = ri * cols; val r1 = (ri + 1) * cols
                for (ci in 0 until xSteps) {
                    val a = r0 + ci; val b = r0 + ci + 1
                    val c = r1 + ci; val d = r1 + ci + 1
                    idxs.addAll(listOf(a, c, d, a, d, b))
                }
            }
        }
        return MeshData(verts.toFloatArray(), idxs.toIntArray())
    }

    private fun addConformalHoodDecal(
        sortedRibs: List<MeshBuilder.FuselageRib>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        texId: Int,
        zStart: Float,
        zEnd: Float,
        halfWidth: Float,
        lift: Float
    ) {
        val zSteps = 8
        val xSteps = 4
        val cols = xSteps + 1
        val verts = ArrayList<Float>()
        val idxs = ArrayList<Int>()
        for (ri in 0..zSteps) {
            val vTex = ri.toFloat() / zSteps
            val z = zStart + (zEnd - zStart) * vTex
            val dz = 0.04f
            val slopeZ = (sampleTubTopY(sortedRibs, 0f, z + dz) - sampleTubTopY(sortedRibs, 0f, z - dz)) / (2f * dz)
            var ny = 1f; var nz = -slopeZ
            val nLen = sqrt(ny * ny + nz * nz).coerceAtLeast(0.001f)
            ny /= nLen; nz /= nLen
            for (ci in 0..xSteps) {
                val uTex = ci.toFloat() / xSteps
                val x = -halfWidth + 2f * halfWidth * uTex
                val y = sampleTubTopY(sortedRibs, x, z) + lift
                verts.addAll(listOf(x, y, z, 0f, ny, nz, uTex, vTex))
            }
            if (ri < zSteps) {
                val r0 = ri * cols; val r1 = (ri + 1) * cols
                for (ci in 0 until xSteps) {
                    val a = r0 + ci; val b = r0 + ci + 1
                    val c = r1 + ci; val d = r1 + ci + 1
                    idxs.addAll(listOf(a, c, d, a, d, b))
                }
            }
        }
        extraDecals.add(texId to MeshData(verts.toFloatArray(), idxs.toIntArray()))
    }

    private fun addDoorRoundels(
        extraDecals: MutableList<Pair<Int, MeshData>>,
        texId: Int,
        zBack: Float,
        zFront: Float,
        yBot: Float,
        yTop: Float
    ) {
        fun makeDoor(side: Float): MeshData {
            val xBot = side * 0.628f; val xTop = side * 0.674f
            val nx = side * 0.99f; val ny = -0.09f
            val verts = if (side > 0f) {
                floatArrayOf(
                    xBot, yBot, zFront, nx, ny, 0f, 0f, 1f,
                    xBot, yBot, zBack,  nx, ny, 0f, 1f, 1f,
                    xTop, yTop, zBack,  nx, ny, 0f, 1f, 0f,
                    xTop, yTop, zFront, nx, ny, 0f, 0f, 0f
                )
            } else {
                floatArrayOf(
                    xBot, yBot, zBack,  nx, ny, 0f, 0f, 1f,
                    xBot, yBot, zFront, nx, ny, 0f, 1f, 1f,
                    xTop, yTop, zFront, nx, ny, 0f, 1f, 0f,
                    xTop, yTop, zBack,  nx, ny, 0f, 0f, 0f
                )
            }
            return MeshData(verts, intArrayOf(0, 1, 2, 0, 2, 3))
        }
        extraDecals.add(texId to MeshBuilder.merge(listOf(makeDoor(-1f), makeDoor(1f))))
    }
}
