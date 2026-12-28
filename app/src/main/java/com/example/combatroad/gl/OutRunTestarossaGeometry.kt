package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity Ferrari Testarossa Spider '86 ("Out Run") 3D geometry generator:
 * - Ultra-low widebody Italian wedge spyder with sculpted 6-row flanks & circular wheel arches
 * - Iconic full-length 5-strake side air-intake fins ("cheese grater") sweeping into wide rear haunches
 * - Flush pop-up headlight lids, low black air dam & recessed quad driving/fog lamps
 * - Silver-framed raked open-top windshield with twin chrome side mirrors & wipers
 * - Tan leather open cockpit with dashboard, sport steering wheel, center console & shift knob
 * - Stylized retro driver & blonde passenger silhouettes + twin red speedster headrest humps
 * - Full-width black slatted rear louver fascia concealing quad glowing red taillights
 * - Sculpted rear diffuser, quad chrome exhaust tips & 5-spoke star wheels (F40_STAR)
 */
object OutRunTestarossaGeometry {

    private const val FRONT_AXLE_Z = 1.40f
    private const val REAR_AXLE_Z = -1.38f
    private const val WHEEL_RADIUS = 0.345f
    private const val WHEEL_WIDTH = 0.30f
    private const val WHEEL_TRACK_X = 1.00f
    private const val WINDSHIELD_TOP_Y = 1.09f

    fun assembleTestarossaSpider(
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
        val darkTrim = 0xFF101319.toInt()
        val wheelWellDark = 0xFF06080C.toInt()
        val grilleDark = 0xFF080B10.toInt()
        val chrome = 0xFFE2E8F0.toInt()
        val tanLeather = 0xFFC58A4B.toInt()
        val tanDark = 0xFF9C6631.toInt()
        val dashDark = 0xFF1A1E26.toInt()
        val skinTone = 0xFFF1C29B.toInt()
        val driverShirt = 0xFFF8FAFC.toInt()
        val passengerTop = 0xFFEC4899.toInt()
        val blondeHair = 0xFFFACC15.toInt()
        val driverHair = 0xFF452C1E.toInt()
        val sunglasses = 0xFF0F172A.toInt()
        val ledWhite = 0xFFFFFBEB.toInt()
        val redTail = 0xFFFF1E36.toInt()
        val amber = 0xFFF59E0B.toInt()
        val badgeYellow = 0xFFFACC15.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = amber,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Low Sloped Underbody Tub & Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.48f, yBottom = 0.20f,
                zRear = -1.96f, yRearTop = 0.66f, zRearTop = -1.56f,
                yBeltMid = 0.60f, zCowl = 0.72f, yCowlTop = 0.62f,
                zFront = 1.98f, yFrontTop = 0.34f, topTaperX = 0.14f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.365f, 0.365f, 0.18f, 14),
                    wheelWellDark,
                    tx = side * 0.69f, ty = WHEEL_RADIUS, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted Wedge Front Hood + Iconic Pop-Up Headlight Lids + Subtle Center Crease
        c.addBody(buildHoodGrid(), p)
        for (side in floatArrayOf(-1f, 1f)) {
            // Subtle dark seam for pop-up headlights
            c.addTrim(
                MeshBuilder.createBox(0.31f, 0.015f, 0.28f),
                darkTrim, tx = side * 0.66f, ty = 0.568f, tz = 1.72f, rx = 0.24f, ry = side * 0.06f
            )
            c.addBody(
                MeshBuilder.createBox(0.285f, 0.019f, 0.255f),
                p, tx = side * 0.66f, ty = 0.574f, tz = 1.72f, rx = 0.24f, ry = side * 0.06f
            )
            // Classic front hood cooling slots near windshield cowl
            c.addTrim(
                MeshBuilder.createBox(0.26f, 0.016f, 0.09f),
                grilleDark, tx = side * 0.34f, ty = 0.695f, tz = 0.96f, rx = 0.18f
            )
        }
        // Iconic Cavallino yellow nose badge
        c.addBody(MeshBuilder.createBox(0.055f, 0.014f, 0.072f), badgeYellow, tx = 0f, ty = 0.495f, tz = 2.02f, rx = 0.26f)

        // 3. Sculpted Widebody 6-Row Flanks, Circular Arches & Iconic 5-Strake Testarossa Side Fins!
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.058f), p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.092f), p)

            // Deep dark recessed air-intake tunnel behind front door stretching into rear haunch
            c.addTrim(
                MeshBuilder.createTaperedBox(0.095f, 0.31f, 1.38f, 0.72f, 0.96f),
                grilleDark, tx = side * 0.945f, ty = 0.525f, tz = -0.34f, ry = side * 0.045f
            )
            // The iconic 5 horizontal body-color Testarossa strake fins ("cheese grater")!
            for (fi in 0..4) {
                val fy = 0.395f + fi * 0.064f
                val fLen = 1.18f + fi * 0.055f
                val fZ = -0.32f - fi * 0.028f
                c.addBody(
                    MeshBuilder.createTaperedBox(0.062f, 0.024f, fLen, 0.85f, 0.94f),
                    p, tx = side * 1.005f, ty = fy, tz = fZ, ry = side * 0.055f
                )
            }
            // Black lower rocker skirt between wheels
            c.addTrim(
                MeshBuilder.createBox(0.065f, 0.068f, 1.96f),
                darkTrim, tx = side * 0.975f, ty = 0.215f, tz = 0.01f
            )
            // Classic Scuderia fender badge
            c.addBody(
                MeshBuilder.createBox(0.016f, 0.054f, 0.042f),
                badgeYellow, tx = side * 1.00f, ty = 0.605f, tz = 0.84f
            )
            // Iconic Testarossa side wing mirrors (sleek chrome-accented housing on swept stalks)
            c.addTrim(
                MeshBuilder.createBox(0.095f, 0.032f, 0.045f),
                darkTrim, tx = side * 0.91f, ty = 0.785f, tz = 0.56f, rz = -side * 0.22f
            )
            c.addBody(
                MeshBuilder.createTaperedBox(0.175f, 0.072f, 0.11f, 0.78f, 0.75f),
                p, tx = side * 1.025f, ty = 0.815f, tz = 0.54f, ry = side * 0.12f
            )
            c.addChrome(
                MeshBuilder.createBox(0.12f, 0.052f, 0.014f),
                chrome, tx = side * 1.035f, ty = 0.815f, tz = 0.482f, ry = side * 0.12f
            )
        }

        // 4. Open-Top Spyder Windshield Frame (Raked Silver Trim + Clear Tinted Glass + Wipers)
        val wsBotZ = 0.80f; val wsBotY = 0.715f
        val wsTopZ = 0.16f; val wsTopY = WINDSHIELD_TOP_Y
        val wsMidZ = (wsBotZ + wsTopZ) * 0.5f
        val wsMidY = (wsBotY + wsTopY) * 0.5f
        val wsLen = hypot(wsBotZ - wsTopZ, wsTopY - wsBotY)
        val wsPitch = -atan2(wsBotZ - wsTopZ, wsTopY - wsBotY) // tilt rearward toward cabin
        // Raked windshield glass panel
        c.addGlass(
            MeshBuilder.createBox(1.36f, wsLen, 0.026f),
            0xFF5DA3C8.toInt(),
            tx = 0f, ty = wsMidY, tz = wsMidZ, rx = wsPitch
        )
        // Silver-chrome windshield frame rails (A-pillars + top header + cowl rail)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(
                MeshBuilder.createBox(0.058f, wsLen + 0.03f, 0.064f),
                chrome,
                tx = side * 0.71f, ty = wsMidY, tz = wsMidZ, rx = wsPitch, rz = -side * 0.16f
            )
            // Small quarter vent window wing beside A-pillar
            c.addGlass(
                MeshBuilder.createBox(0.022f, 0.24f, 0.28f),
                0xFF5DA3C8.toInt(),
                tx = side * 0.77f, ty = 0.83f, tz = 0.42f, ry = side * 0.05f
            )
        }
        c.addChrome(MeshBuilder.createBox(1.32f, 0.050f, 0.062f), chrome, tx = 0f, ty = wsTopY + 0.01f, tz = wsTopZ)
        c.addTrim(MeshBuilder.createBox(1.50f, 0.042f, 0.072f), darkTrim, tx = 0f, ty = wsBotY + 0.01f, tz = wsBotZ)
        // Rear-view mirror hanging cleanly from top header
        c.addTrim(MeshBuilder.createBox(0.18f, 0.052f, 0.042f), darkTrim, tx = 0f, ty = wsTopY - 0.11f, tz = wsTopZ + 0.08f)
        // Twin wipers resting on cowl
        for (wx in floatArrayOf(-0.28f, 0.22f)) {
            c.addTrim(MeshBuilder.createBox(0.32f, 0.016f, 0.020f), darkTrim, tx = wx, ty = wsBotY + 0.036f, tz = wsBotZ + 0.02f, rz = 0.05f)
        }

        // 5. Open Tan-Leather Cockpit: Floor, Tunnel, Dash, Steering Wheel, Seats & Retro Occupants!
        c.addBody(buildCockpitPerimeterTub(), tanDark)
        // Center tunnel / console with gated shifter
        c.addBody(MeshBuilder.createBox(0.28f, 0.28f, 1.18f), tanLeather, tx = 0f, ty = 0.48f, tz = 0.02f)
        c.addChrome(MeshBuilder.createBox(0.12f, 0.02f, 0.14f), chrome, tx = 0f, ty = 0.625f, tz = 0.18f)
        c.addTrim(MeshBuilder.createCylinder(0.012f, 0.012f, 0.14f, 6), chrome, tx = 0f, ty = 0.69f, tz = 0.18f)
        c.addTrim(MeshBuilder.createSphere(0.028f, 8, 6), darkTrim, tx = 0f, ty = 0.76f, tz = 0.18f)

        // Dashboard cowl across cockpit front
        c.addTrim(MeshBuilder.createBox(1.48f, 0.26f, 0.34f), dashDark, tx = 0f, ty = 0.66f, tz = 0.56f)
        c.addBody(MeshBuilder.createBox(1.46f, 0.06f, 0.26f), tanLeather, tx = 0f, ty = 0.52f, tz = 0.56f)
        // Left-side driver instrument binnacle & classic 3-spoke steering wheel
        c.addTrim(MeshBuilder.createBox(0.36f, 0.12f, 0.20f), dashDark, tx = 0.36f, ty = 0.80f, tz = 0.49f)
        c.addTrim(MeshBuilder.createTorus(0.155f, 0.019f, 12, 8), darkTrim, tx = 0.36f, ty = 0.74f, tz = 0.32f, rx = 0.42f)
        c.addChrome(MeshBuilder.createBox(0.28f, 0.024f, 0.016f), chrome, tx = 0.36f, ty = 0.74f, tz = 0.32f, rx = 0.42f)

        // Twin Tan Leather Bucket Seats
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * 0.38f
            c.addBody(MeshBuilder.createBox(0.46f, 0.11f, 0.48f), tanLeather, tx = sx, ty = 0.44f, tz = -0.10f)
            c.addBody(MeshBuilder.createBox(0.44f, 0.50f, 0.13f), tanLeather, tx = sx, ty = 0.68f, tz = -0.34f, rx = -0.18f)
            c.addBody(MeshBuilder.createTaperedBox(0.24f, 0.16f, 0.11f, 0.82f, 0.88f), tanDark, tx = sx, ty = 0.96f, tz = -0.40f, rx = -0.12f)
        }

        // Driver Silhouette (Left Seat: +X, crisp white tee + aviator sunglasses + dark hair)
        c.addBody(MeshBuilder.createTaperedBox(0.34f, 0.36f, 0.22f, 0.88f, 0.82f), driverShirt, tx = 0.38f, ty = 0.72f, tz = -0.16f, rx = -0.10f)
        c.addBody(MeshBuilder.createBox(0.09f, 0.28f, 0.09f), driverShirt, tx = 0.52f, ty = 0.74f, tz = 0.05f, rx = 1.12f, ry = -0.15f)
        c.addBody(MeshBuilder.createBox(0.09f, 0.28f, 0.09f), driverShirt, tx = 0.24f, ty = 0.74f, tz = 0.05f, rx = 1.12f, ry = 0.15f)
        c.addBody(MeshBuilder.createSphere(0.115f, 10, 8), skinTone, tx = 0.38f, ty = 1.00f, tz = -0.19f)
        c.addBody(MeshBuilder.createSphere(0.122f, 10, 7), driverHair, tx = 0.38f, ty = 1.045f, tz = -0.22f, sx = 1.02f, sy = 0.72f, sz = 1.08f)
        c.addTrim(MeshBuilder.createBox(0.14f, 0.036f, 0.04f), sunglasses, tx = 0.38f, ty = 1.00f, tz = -0.09f)

        // Iconic Out Run Blonde Passenger Silhouette (Right Seat: -X, magenta top + flowing golden hair!)
        c.addBody(MeshBuilder.createTaperedBox(0.30f, 0.34f, 0.20f, 0.86f, 0.80f), passengerTop, tx = -0.38f, ty = 0.70f, tz = -0.18f, rx = -0.14f)
        c.addBody(MeshBuilder.createSphere(0.108f, 10, 8), skinTone, tx = -0.38f, ty = 0.97f, tz = -0.22f)
        // Flowing retro blonde hair swept back slightly by the ocean breeze
        c.addBody(MeshBuilder.createSphere(0.122f, 10, 8), blondeHair, tx = -0.38f, ty = 1.015f, tz = -0.26f, sx = 1.08f, sy = 0.82f, sz = 1.24f)
        c.addBody(MeshBuilder.createTaperedBox(0.24f, 0.20f, 0.22f, 0.74f, 0.72f), blondeHair, tx = -0.38f, ty = 0.90f, tz = -0.34f, rx = 0.28f)
        c.addTrim(MeshBuilder.createBox(0.13f, 0.034f, 0.04f), sunglasses, tx = -0.38f, ty = 0.97f, tz = -0.12f)

        // 6. Twin Red Speedster Headrest Humps & Sculpted Flat-12 Rear Deck Lid
        c.addBody(buildRearDeckPanel(), p)
        // Raised tonneau bulkhead ridge behind cockpit
        c.addBody(MeshBuilder.createBox(1.88f, 0.09f, 0.22f), p, tx = 0f, ty = 0.835f, tz = -0.49f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Iconic Testarossa Spider twin aerodynamic headrest fairings sweeping back to engine deck!
            c.addBody(
                MeshBuilder.createTaperedBox(0.38f, 0.20f, 0.98f, 0.52f, 0.70f),
                p, tx = side * 0.38f, ty = 0.93f, tz = -0.98f, rx = 0.14f
            )
            // Subtle dark leather headrest pad facing forward
            c.addBody(
                MeshBuilder.createBox(0.26f, 0.11f, 0.06f),
                tanDark, tx = side * 0.38f, ty = 0.955f, tz = -0.49f
            )
            // Twin flat-12 side engine bay vent grilles flanking deck
            for (gi in 0..3) {
                c.addTrim(
                    MeshBuilder.createBox(0.22f, 0.022f, 0.055f),
                    grilleDark, tx = side * 0.62f, ty = 0.845f - gi * 0.008f, tz = -1.24f - gi * 0.14f
                )
            }
        }
        // Central louvered Flat-12 cooling deck
        c.addTrim(MeshBuilder.createTaperedBox(0.68f, 0.032f, 0.84f, 0.94f, 0.96f), 0xFF141822.toInt(), ty = 0.842f, tz = -1.56f, rx = 0.04f)
        for (li in 0..5) {
            c.addTrim(
                MeshBuilder.createBox(0.62f, 0.018f, 0.05f),
                darkTrim, ty = 0.862f - li * 0.008f, tz = -1.24f - li * 0.13f, rx = -0.10f
            )
        }
        // Subtle Ferrari Testarossa rear lip spoiler
        c.addBody(MeshBuilder.createTaperedBox(1.86f, 0.048f, 0.18f, 0.92f, 0.88f), p, ty = 0.845f, tz = -2.08f, rx = -0.06f)

        // 7. Front Fascia: Iconic Low Black Air Dam, Quad Driving/Fog Lamps & Turn Signals
        c.addBody(buildFrontFasciaPanel(), p)
        // Lower black front lip spoiler / air dam
        c.addTrim(MeshBuilder.createBox(1.94f, 0.062f, 0.24f), darkTrim, ty = 0.195f, tz = 2.13f)
        // Wide black lower grille mouth
        c.addTrim(MeshBuilder.createTaperedBox(1.62f, 0.17f, 0.12f, 0.96f, 0.94f), grilleDark, ty = 0.305f, tz = 2.16f)
        // Horizontal chrome grille crossbar
        c.addChrome(MeshBuilder.createBox(1.54f, 0.020f, 0.04f), chrome, ty = 0.305f, tz = 2.21f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Signature low driving lamps + amber corner turn lamps under clear covers
            c.addTrim(MeshBuilder.createBox(0.36f, 0.105f, 0.10f), grilleDark, tx = side * 0.67f, ty = 0.32f, tz = 2.14f, ry = side * 0.11f)
            c.addHead(MeshBuilder.createBox(0.18f, 0.066f, 0.06f), ledWhite, tx = side * 0.59f, ty = 0.32f, tz = 2.17f, ry = side * 0.11f)
            c.addAmber(MeshBuilder.createBox(0.12f, 0.066f, 0.06f), amber, tx = side * 0.77f, ty = 0.32f, tz = 2.15f, ry = side * 0.11f)
            c.addClearLens(MeshBuilder.createBox(0.37f, 0.112f, 0.036f), 0xFFE6F3FF.toInt(), tx = side * 0.67f, ty = 0.32f, tz = 2.195f, ry = side * 0.11f)
        }
        // Iconic front bumper chrome accent
        c.addTrim(MeshBuilder.createBox(0.42f, 0.12f, 0.04f), darkTrim, ty = 0.25f, tz = 2.21f)

        // 8. Rear Fascia: Iconic Full-Width Black Slatted Louver Tail + Quad Glowing Red Tail Lamps + Quad Exhausts!
        c.addTrim(MeshBuilder.createBox(1.94f, 0.29f, 0.11f), grilleDark, ty = 0.625f, tz = -2.14f)
        // Bright quad glowing red taillights recessed behind horizontal slats (signature Out Run rear glow!)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTail(MeshBuilder.createBox(0.24f, 0.16f, 0.055f), redTail, tx = side * 0.78f, ty = 0.625f, tz = -2.165f)
            c.addTail(MeshBuilder.createBox(0.20f, 0.16f, 0.055f), redTail, tx = side * 0.52f, ty = 0.625f, tz = -2.165f)
            c.addAmber(MeshBuilder.createBox(0.09f, 0.065f, 0.058f), amber, tx = side * 0.85f, ty = 0.625f, tz = -2.17f)
        }
        // Full-width horizontal black louver bars wrapping cleanly over the rear light panel
        for (si in 0..4) {
            val sy = 0.515f + si * 0.055f
            c.addTrim(
                MeshBuilder.createBox(1.96f, 0.019f, 0.045f),
                darkTrim, tx = 0f, ty = sy, tz = -2.192f
            )
        }
        // Painted mid bumper band & rear diffuser
        c.addBody(MeshBuilder.createBox(1.98f, 0.085f, 0.11f), p, ty = 0.425f, tz = -2.15f)
        c.addTrim(MeshBuilder.createBox(1.88f, 0.18f, 0.18f), darkTrim, ty = 0.255f, tz = -2.10f)
        for (fx in floatArrayOf(-0.76f, -0.32f, 0f, 0.32f, 0.76f)) {
            c.addTrim(MeshBuilder.createBox(0.026f, 0.16f, 0.22f), darkTrim, tx = fx, ty = 0.245f, tz = -2.15f)
        }
        // Signature twin-pair (quad) chrome Testarossa exhaust tips!
        for (exX in floatArrayOf(-0.62f, -0.50f, 0.50f, 0.62f)) {
            c.addChrome(
                MeshBuilder.createCylinder(0.042f, 0.042f, 0.18f, 14),
                chrome, tx = exX, ty = 0.245f, tz = -2.185f, rx = PI.toFloat() * 0.5f
            )
            c.addTrim(
                MeshBuilder.createCylinder(0.030f, 0.030f, 0.195f, 12),
                0xFF05070B.toInt(), tx = exX, ty = 0.245f, tz = -2.19f, rx = PI.toFloat() * 0.5f
            )
        }
        // Rear license plate recess
        c.addTrim(MeshBuilder.createBox(0.46f, 0.145f, 0.042f), darkTrim, ty = 0.425f, tz = -2.19f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.42f, 0.13f),
                ty = 0.425f, tz = -2.216f, ry = PI.toFloat()
            )
        )
        // Rear Prancing Horse emblem on top of louver center
        c.addChrome(MeshBuilder.createBox(0.055f, 0.068f, 0.02f), chrome, ty = 0.625f, tz = -2.218f)

        return CarBlueprint(
            style = CarBodyStyle.TESTAROSSA_SPIDER,
            wheelStyle = WheelStyle.F40_STAR,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = WINDSHIELD_TOP_Y,
            hoodY = 0.66f,
            lengthZ = 4.44f
        )
    }

    private fun fenderArchBumpAtZ(z: Float): Float =
        if (z >= 0.72f) 0.128f * exp(-((z - FRONT_AXLE_Z) / 0.46f).pow(2f)) else 0f

    private fun beltYAtZ(z: Float): Float {
        val base = when {
            z >= 0.74f -> (0.725f - 0.295f * ((z - 0.74f) / (2.14f - 0.74f)).coerceIn(0f, 1f)) + fenderArchBumpAtZ(z)
            else -> 0.725f + 0.105f * ((0.74f - z) / 2.88f).coerceIn(0f, 1f)
        }
        val frontArchR = WHEEL_RADIUS + 0.044f
        val dzF = abs(z - FRONT_AXLE_Z)
        val frontClear = if (dzF < frontArchR) WHEEL_RADIUS + sqrt((frontArchR * frontArchR - dzF * dzF).coerceAtLeast(0f)) + 0.024f else 0f
        val rearArchR = WHEEL_RADIUS + 0.058f
        val dzR = abs(z - REAR_AXLE_Z)
        val rearClear = if (dzR < rearArchR) WHEEL_RADIUS + sqrt((rearArchR * rearArchR - dzR * dzR).coerceAtLeast(0f)) + 0.024f else 0f
        return max(base, max(frontClear, rearClear))
    }

    // Iconic wide hips on Testarossa (~2.0m wide at front, flaring to ~2.12m across rear haunches!)
    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.56f -> 0.96f - 0.072f * ((z - 1.56f) / 0.58f).coerceIn(0f, 1f)
        z >= 0.40f -> 0.96f
        z >= -0.85f -> 0.96f + 0.085f * ((0.40f - z) / 1.25f).coerceIn(0f, 1f)
        z >= -1.70f -> 1.045f
        else -> 1.045f - 0.065f * ((-1.70f - z) / 0.44f).coerceIn(0f, 1f)
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.74f) / (2.14f - 0.74f)).coerceIn(0f, 1f)
        val xFrac = (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val baseBelt = 0.725f - 0.295f * u
        val haunch = fenderArchBumpAtZ(z) * xFrac.pow(1.38f)
        val crown = (1f - xFrac.pow(1.9f)) * 0.015f
        val base = baseBelt + haunch + crown - 0.016f * u * u
        return if (xFrac > 0.72f) max(base, beltYAtZ(z)) else base
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.44f, 0f, 0.44f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val z = 0.74f + (2.14f - 0.74f) * (zi.toFloat() / zSteps)
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn).pow(1.65f) * 0.095f)
            })
        }
        val hwNose = halfWidthAtZ(2.16f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.16f, abs(x), hwNose) - 0.055f, 2.19f - abs(xn).pow(1.65f) * 0.10f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.88f, outZ = 0.46f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.36f, 0f, 0.36f, 0.72f, 1f)
        val ys = floatArrayOf(0.19f, 0.32f, 0.44f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.75f) * 0.10f
                floatArrayOf(xn * 0.90f, y, 2.185f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.04f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.044f
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.09f to 0.21f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((FRONT_AXLE_Z + cos(ang) * archR) to (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.21f))
        }
        stations.add(0.32f to 0.20f)
        stations.add(-0.32f to 0.20f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            stations.add((REAR_AXLE_Z + cos(ang) * (archR + 0.014f)) to (WHEEL_RADIUS + sin(ang) * (archR + 0.014f)).coerceAtLeast(0.21f))
        }
        stations.add(-2.14f to 0.25f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.024f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.024f)
            grid[0].add(floatArrayOf(side * (hw - 0.055f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.008f), botY + span * 0.22f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.024f), botY + span * 0.45f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.028f), botY + span * 0.68f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.006f), botY + span * 0.88f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.024f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + if (isFront) 0.044f else 0.058f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.22f)
            val oz = cz + cos(ang) * (archR + 0.052f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.052f)).coerceAtLeast(0.22f)
            val hw = halfWidthAtZ(z) + 0.016f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.010f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.14f, outZ = 0f, creaseRow = -1)
    }

    private fun buildCockpitPerimeterTub(): MeshData {
        // Inner dark tan cockpit well floor so open-top view looks sculpted & solid
        return MeshBuilder.transformMesh(
            MeshBuilder.createBox(1.56f, 0.16f, 1.32f),
            tx = 0f, ty = 0.34f, tz = 0.06f
        )
    }

    private fun buildRearDeckPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.68f, -0.34f, 0f, 0.34f, 0.68f, 1f)
        val grid = listOf(
            xsNorm.map { xn -> floatArrayOf(xn * 0.96f, 0.27f, -2.12f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.98f, 0.50f, -2.15f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.97f, 0.74f, -2.14f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.95f, 0.825f, -2.06f + abs(xn).pow(1.7f) * 0.07f) },
            xsNorm.map { xn -> floatArrayOf(xn * 0.94f, 0.840f, -0.52f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.42f, outZ = -0.90f, creaseRow = 3)
    }
}
