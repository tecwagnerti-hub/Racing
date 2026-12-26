package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * High-fidelity BMW M3 E46 GTR (ALMS / NFS Most Wanted) 3D geometry generator:
 * - Extreme boxed DTM/ALMS widebody front & rear fenders w/ vertical extraction louver vents
 * - V8 GTR louvered racing hood w/ twin recessed heat vents & silver hood pins
 * - Classic BMW twin-kidney chrome grilles & quad angel-eye round projector headlights
 * - Aggressive carbon front splitter, dive-plane canards & giant center radiator mouth
 * - Iconic side-exit twin rectangular racing exhausts ahead of rear wheels
 * - Signature royal-blue & silver diagonal racing livery on Motorsport Silver palette
 * - High-mounted GT carbon rear wing on tall uprights, E46 L-shaped taillights & center twin exhausts
 */
object BmwM3GtrGeometry {

    private const val FRONT_AXLE_Z = 1.38f
    private const val REAR_AXLE_Z = -1.34f
    private const val WHEEL_RADIUS = 0.365f
    private const val WHEEL_WIDTH = 0.32f
    private const val WHEEL_TRACK_X = 0.965f
    private const val ROOF_Y = 1.33f

    fun assembleBmwM3Gtr(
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
        val s = spec.secondaryHex
        val isMotorsportSilver = ((p shr 16) and 0xFF) > 0xB8 && ((p shr 8) and 0xFF) > 0xB8 && (p and 0xFF) > 0xB8
        val darkTrim = 0xFF12161E.toInt()
        val carbonDark = 0xFF1A1F29.toInt()
        val wheelWellDark = 0xFF090C11.toInt()
        val grilleDark = 0xFF0B0E14.toInt()
        val chrome = 0xFFDCE4EE.toInt()
        val redTail = 0xFFDC2626.toInt()
        val clearTail = 0xFFE2E8F0.toInt()
        val angelEye = 0xFFF0F9FF.toInt()
        val liveryBlue = if (s != darkTrim) s else 0xFF1D4ED8.toInt()

        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, darkTrim, chrome, defaultTail = redTail, defaultAmber = 0xFFF59E0B.toInt(),
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sloped Underbody Tub + Wheelhouse Liners
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.62f, yBottom = 0.21f,
                zRear = -2.08f, yRearTop = 0.84f, zRearTop = -1.66f,
                yBeltMid = 0.84f, zCowl = 0.72f, yCowlTop = 0.82f,
                zFront = 2.08f, yFrontTop = 0.60f, topTaperX = 0.12f
            ),
            wheelWellDark
        )
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.37f, 0.37f, 0.19f, 14),
                    wheelWellDark,
                    tx = side * 0.66f, ty = WHEEL_RADIUS - 0.01f, tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        // 2. Sculpted GTR V8 Racing Hood + Twin Recessed Heat-Extraction Louver Bays + Hood Pins
        c.addBody(buildHoodGrid(), p)
        c.addTrim(MeshBuilder.createBox(1.36f, 0.022f, 0.10f), grilleDark, ty = 0.855f, tz = 0.72f)
        // Raised central V8 power dome (royal blue on Motorsport Silver livery!)
        c.addBody(MeshBuilder.createTaperedBox(0.56f, 0.036f, 1.02f, 0.76f, 0.90f), if (isMotorsportSilver) liveryBlue else p, ty = 0.825f, tz = 1.30f, rx = 0.105f)
        // Twin dark recessed GTR hood extraction vents flanking power dome (image 14!)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.24f, 0.032f, 0.42f), grilleDark, tx = side * 0.44f, ty = 0.805f, tz = 1.32f, rx = 0.105f)
            for (slat in -1..1) {
                c.addTrim(MeshBuilder.createBox(0.21f, 0.016f, 0.026f), carbonDark, tx = side * 0.44f, ty = 0.818f - slat * 0.008f, tz = 1.32f + slat * 0.10f, rx = 0.22f)
            }
            // Silver racing hood pins
            c.addChrome(MeshBuilder.createCylinder(0.020f, 0.020f, 0.020f, 10), chrome, tx = side * 0.36f, ty = 0.742f, tz = 1.94f)
        }
        // Iconic royal-blue center hood nose extension + conformal roof & trunk stripes (no floating slabs!)
        if (isMotorsportSilver) {
            c.addBody(MeshBuilder.createTaperedBox(0.76f, 0.012f, 0.62f, 0.82f, 0.94f), liveryBlue, ty = 0.742f, tz = 1.78f, rx = 0.12f)
            for (side in floatArrayOf(-1f, 1f)) {
                c.addBody(MeshBuilder.createBox(0.026f, 0.018f, 1.04f), p, tx = side * 0.25f, ty = 0.826f, tz = 1.30f, rx = 0.105f, ry = -side * 0.045f)
            }
            val roofStripe = listOf(
                listOf(floatArrayOf(-0.37f, ROOF_Y + 0.015f, 0.14f), floatArrayOf(0.37f, ROOF_Y + 0.015f, 0.14f)),
                listOf(floatArrayOf(-0.38f, ROOF_Y + 0.028f, -0.34f), floatArrayOf(0.38f, ROOF_Y + 0.028f, -0.34f)),
                listOf(floatArrayOf(-0.36f, ROOF_Y + 0.008f, -0.82f), floatArrayOf(0.36f, ROOF_Y + 0.008f, -0.82f))
            )
            c.addBody(MeshBuilder.createSmoothGrid(roofStripe, outX = 0f, outY = 1f, outZ = 0f), liveryBlue)
            val trunkStripe = listOf(
                listOf(floatArrayOf(-0.36f, 0.919f, -1.44f), floatArrayOf(0.36f, 0.919f, -1.44f)),
                listOf(floatArrayOf(-0.36f, 0.919f, -2.06f), floatArrayOf(0.36f, 0.919f, -2.06f))
            )
            c.addBody(MeshBuilder.createSmoothGrid(trunkStripe, outX = 0f, outY = 1f, outZ = 0f), liveryBlue)
        }

        // 3. Extreme Boxed ALMS Widebody Fenders, Aero Louver Vents & Iconic Side-Exit Exhausts
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildSideBodyGrid(side), p)
            // Dramatic squared widebody fenders matching images 14 & 17
            c.addBody(buildWheelArchLip(side, isFront = true, flare = 0.098f), if (isMotorsportSilver) liveryBlue else p)
            c.addBody(buildWheelArchLip(side, isFront = false, flare = 0.106f), if (isMotorsportSilver) liveryBlue else p)

            // Wide race side skirts
            c.addBody(MeshBuilder.createTaperedBox(0.14f, 0.12f, 1.88f, 0.96f, 0.96f), p, tx = side * 0.965f, ty = 0.22f, tz = 0.02f)
            c.addTrim(MeshBuilder.createBox(0.15f, 0.036f, 1.94f), carbonDark, tx = side * 0.972f, ty = 0.158f, tz = 0.02f)

            // Signature vertical dark aero vent behind front & rear widebody wheels (image 14!)
            c.addTrim(MeshBuilder.createBox(0.068f, 0.38f, 0.11f), grilleDark, tx = side * 0.985f, ty = 0.44f, tz = 0.88f)
            c.addTrim(MeshBuilder.createBox(0.068f, 0.38f, 0.11f), grilleDark, tx = side * 0.985f, ty = 0.46f, tz = -1.80f)

            // Iconic BMW M3 GTR side-exit twin racing exhaust pipes ahead of rear wheel (image 14!)
            c.addTrim(MeshBuilder.createBox(0.06f, 0.095f, 0.24f), grilleDark, tx = side * 0.985f, ty = 0.255f, tz = -0.66f)
            for (ez in floatArrayOf(-0.61f, -0.71f)) {
                c.addChrome(MeshBuilder.createCylinder(0.034f, 0.034f, 0.08f, 12), chrome, tx = side * 1.005f, ty = 0.255f, tz = ez, rz = PI.toFloat() * 0.5f)
                c.addTrim(MeshBuilder.createCylinder(0.024f, 0.024f, 0.09f, 10), 0xFF07090D.toInt(), tx = side * 1.012f, ty = 0.255f, tz = ez, rz = PI.toFloat() * 0.5f)
            }

            // Crisp door shut-lines & handles
            c.addTrim(MeshBuilder.createBox(0.016f, 0.50f, 0.012f), darkTrim, tx = side * 0.928f, ty = 0.56f, tz = 0.66f)
            c.addTrim(MeshBuilder.createBox(0.016f, 0.50f, 0.012f), darkTrim, tx = side * 0.928f, ty = 0.56f, tz = -0.46f)
            c.addBody(MeshBuilder.createBox(0.028f, 0.034f, 0.14f), p, tx = side * 0.935f, ty = 0.77f, tz = -0.32f)

            // E46 oval sculpted aero side mirrors
            c.addTrim(MeshBuilder.createBox(0.055f, 0.052f, 0.06f), darkTrim, tx = side * 0.89f, ty = 0.86f, tz = 0.56f)
            c.addBody(MeshBuilder.createTaperedBox(0.185f, 0.090f, 0.125f, 0.82f, 0.82f), p, tx = side * 0.985f, ty = 0.885f, tz = 0.55f)
        }

        // Conformal iconic BMW M3 E46 GTR royal-blue & silver diagonal side livery (images 14 & 17!)
        if (isMotorsportSilver) {
            fun makeGtrSideDecal(side: Float): MeshData {
                val x = side * 0.946f
                val yB = 0.28f; val yT = 0.83f
                val zF = 0.86f; val zB = -0.88f
                val verts = if (side > 0f) {
                    floatArrayOf(
                        x, yB, zF, side, 0f, 0f, 0f, 1f,
                        x, yB, zB, side, 0f, 0f, 1f, 1f,
                        x, yT, zB, side, 0f, 0f, 1f, 0f,
                        x, yT, zF, side, 0f, 0f, 0f, 0f
                    )
                } else {
                    floatArrayOf(
                        x, yB, zB, side, 0f, 0f, 0f, 1f,
                        x, yB, zF, side, 0f, 0f, 1f, 1f,
                        x, yT, zF, side, 0f, 0f, 1f, 0f,
                        x, yT, zB, side, 0f, 0f, 0f, 0f
                    )
                }
                return MeshData(verts, intArrayOf(0, 1, 2, 0, 2, 3))
            }
            extraDecals.add(18 to MeshBuilder.merge(listOf(makeGtrSideDecal(-1f), makeGtrSideDecal(1f))))
        }

        // 4. E46 Coupe Greenhouse + White Motorsport Windshield Banner
        val cabinSpec = CabinSpec(
            zFrontBot = 0.72f, yFrontBot = 0.85f, wFrontBot = 0.81f,
            zFrontTop = 0.14f, yFrontTop = ROOF_Y - 0.01f, wFrontTop = 0.66f,
            zRearBot = -1.42f, yRearBot = 0.90f, wRearBot = 0.78f,
            zRearTop = -0.82f, yRearTop = ROOF_Y - 0.02f, wRearTop = 0.64f,
            midRoofZ = -0.34f, midRoofY = ROOF_Y, midRoofW = 0.66f,
            midBeltZ = -0.28f, midBeltY = 0.875f, midBeltW = 0.83f,
            roofCrownY = 0.024f,
            windshieldCrownZ = 0.026f,
            rearGlassCrownZ = 0.022f,
            aPillarWidthZ = 0.050f,
            bPillarZ = -0.30f, bPillarWidthZ = 0.052f,
            cPillarBotWidthZ = 0.140f, cPillarTopWidthZ = 0.112f,
            roofColor = p, pillarColor = p, bPillarColor = darkTrim, trimColor = darkTrim
        )
        CabinBuilder.assembleCabin(cabinSpec, c)
        // Roof radio antenna whip base
        c.addTrim(MeshBuilder.createCylinder(0.018f, 0.022f, 0.04f, 8), darkTrim, ty = ROOF_Y + 0.025f, tz = -0.78f)
        c.addTrim(MeshBuilder.createCylinder(0.006f, 0.006f, 0.24f, 6), darkTrim, ty = ROOF_Y + 0.14f, tz = -0.80f, rx = -0.22f)
        // Windshield wipers
        for (wx in floatArrayOf(-0.22f, 0.15f)) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.016f, 0.022f), darkTrim, tx = wx, ty = 0.865f, tz = 0.71f, rz = 0.11f)
        }

        // 5. Front Fascia: Iconic Twin-Kidney Chrome Grilles, Quad Angel-Eye Lamps, Splitter & Canards
        c.addBody(buildFrontFasciaPanel(), p)
        // Massive aggressive carbon front splitter shelf + twin corner dive-plane canards (image 14!)
        c.addTrim(MeshBuilder.createBox(2.02f, 0.052f, 0.34f), carbonDark, ty = 0.185f, tz = 2.15f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.18f, 0.028f, 0.26f), carbonDark, tx = side * 0.96f, ty = 0.30f, tz = 2.08f, ry = side * 0.30f, rz = side * 0.22f)
        }

        // Iconic BMW twin-kidney front grille w/ bright chrome surround & vertical slats
        for (side in floatArrayOf(-1f, 1f)) {
            val kx = side * 0.185f
            c.addChrome(MeshBuilder.createTaperedBox(0.30f, 0.21f, 0.08f, 0.92f, 1.02f), chrome, tx = kx, ty = 0.61f, tz = 2.13f)
            c.addTrim(MeshBuilder.createTaperedBox(0.24f, 0.16f, 0.09f, 0.92f, 1.02f), grilleDark, tx = kx, ty = 0.61f, tz = 2.135f)
            for (vx in floatArrayOf(-0.07f, -0.023f, 0.023f, 0.07f)) {
                c.addTrim(MeshBuilder.createBox(0.012f, 0.15f, 0.095f), 0xFF334155.toInt(), tx = kx + vx, ty = 0.61f, tz = 2.14f)
            }
        }
        // Round BMW nose badge above kidneys
        c.addChrome(MeshBuilder.createCylinder(0.036f, 0.036f, 0.025f, 14), chrome, ty = 0.742f, tz = 2.045f, rx = 0.18f)
        c.addBody(MeshBuilder.createCylinder(0.026f, 0.026f, 0.028f, 14), liveryBlue, ty = 0.742f, tz = 2.045f, rx = 0.18f)

        // Giant central ALMS radiator air mouth + corner brake ducts
        c.addTrim(MeshBuilder.createBox(1.00f, 0.24f, 0.10f), grilleDark, ty = 0.34f, tz = 2.145f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.28f, 0.18f, 0.09f), grilleDark, tx = side * 0.72f, ty = 0.34f, tz = 2.115f, ry = side * 0.12f)

            // Iconic E46 quad angel-eye round projector headlights + clear/amber corner turn lens
            val yaw = side * 0.09f
            c.addTrim(MeshBuilder.createBox(0.46f, 0.165f, 0.10f), grilleDark, tx = side * 0.64f, ty = 0.615f, tz = 2.095f, ry = yaw)
            for (hx in floatArrayOf(0.55f, 0.73f)) {
                c.addChrome(MeshBuilder.createTorus(0.060f, 0.011f, 6, 16), angelEye, tx = side * hx, ty = 0.615f, tz = 2.138f, ry = yaw)
                c.addHead(MeshBuilder.createCylinder(0.044f, 0.044f, 0.045f, 12), angelEye, tx = side * hx, ty = 0.615f, tz = 2.132f, rx = PI.toFloat() * 0.5f, ry = yaw)
            }
            c.addAmber(MeshBuilder.createBox(0.055f, 0.11f, 0.06f), clearTail, tx = side * 0.86f, ty = 0.615f, tz = 2.09f, ry = yaw)
            c.addClearLens(MeshBuilder.createBox(0.45f, 0.162f, 0.055f), 0xFFE6F3FF.toInt(), tx = side * 0.64f, ty = 0.615f, tz = 2.156f, ry = yaw)
        }

        // 6. Rear Fascia: Tall GT Carbon Wing, E46 L-Shaped Taillights, Diffuser & Center Twin Exhausts
        c.addBody(buildRearDeckPanel(), p)

        // MASSIVE iconic ALMS GT rear wing on tall swept black aluminum uprights (images 14 & 17!)
        val wingY = 1.38f
        val wingZ = -2.06f
        c.addBody(MeshBuilder.createTaperedBox(1.94f, 0.056f, 0.36f, 0.98f, 0.94f), if (isMotorsportSilver) 0xFFE2E8F0.toInt() else carbonDark, ty = wingY, tz = wingZ, rx = -0.10f)
        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(MeshBuilder.createBox(0.044f, 0.48f, 0.22f), carbonDark, tx = side * 0.52f, ty = 1.14f, tz = wingZ + 0.04f, rx = -0.14f)
            // Flat square motorsport endplates
            c.addTrim(MeshBuilder.createBox(0.036f, 0.26f, 0.44f), carbonDark, tx = side * 0.97f, ty = wingY - 0.02f, tz = wingZ)
        }

        // Classic E46 L-shaped horizontal red-over-clear-and-amber taillights (images 14 & 17!)
        for (side in floatArrayOf(-1f, 1f)) {
            val yaw = -side * 0.08f
            c.addTrim(MeshBuilder.createBox(0.54f, 0.20f, 0.08f), grilleDark, tx = side * 0.64f, ty = 0.77f, tz = -2.135f, ry = yaw)
            c.addTail(MeshBuilder.createBox(0.49f, 0.115f, 0.07f), redTail, tx = side * 0.64f, ty = 0.735f, tz = -2.155f, ry = yaw)
            // Upper outer clear/white indicator strip + inner amber/red
            c.addChrome(MeshBuilder.createBox(0.30f, 0.068f, 0.072f), clearTail, tx = side * 0.73f, ty = 0.825f, tz = -2.155f, ry = yaw)
            c.addTail(MeshBuilder.createBox(0.18f, 0.068f, 0.072f), redTail, tx = side * 0.49f, ty = 0.825f, tz = -2.155f, ry = yaw)
        }
        // BMW trunk roundel emblem
        c.addChrome(MeshBuilder.createCylinder(0.036f, 0.036f, 0.025f, 14), chrome, ty = 0.845f, tz = -2.13f, rx = PI.toFloat() * 0.5f)
        c.addBody(MeshBuilder.createCylinder(0.026f, 0.026f, 0.028f, 14), liveryBlue, ty = 0.845f, tz = -2.13f, rx = PI.toFloat() * 0.5f)

        // Rear plate recess
        c.addTrim(MeshBuilder.createBox(0.46f, 0.145f, 0.04f), darkTrim, ty = 0.68f, tz = -2.14f)
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.43f, 0.135f),
                ty = 0.68f, tz = -2.165f, ry = PI.toFloat()
            )
        )

        // Extreme widebody rear venturi diffuser w/ 5 strakes + twin center-exit exhausts (image 14!)
        c.addTrim(MeshBuilder.createBox(1.66f, 0.19f, 0.22f), carbonDark, ty = 0.24f, tz = -2.11f)
        for (fx in floatArrayOf(-0.64f, -0.34f, 0f, 0.34f, 0.64f)) {
            c.addTrim(MeshBuilder.createBox(0.032f, 0.20f, 0.24f), carbonDark, tx = fx, ty = 0.23f, tz = -2.15f)
        }
        for (ex in floatArrayOf(-0.105f, 0.105f)) {
            c.addChrome(MeshBuilder.createCylinder(0.056f, 0.056f, 0.22f, 14), chrome, tx = ex, ty = 0.27f, tz = -2.165f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.041f, 0.041f, 0.235f, 12), 0xFF07090D.toInt(), tx = ex, ty = 0.27f, tz = -2.17f, rx = PI.toFloat() * 0.5f)
        }

        return CarBlueprint(
            style = CarBodyStyle.TOURING,
            wheelStyle = WheelStyle.MULTI_SPOKE_EURO,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = ROOF_Y,
            hoodY = 0.85f,
            lengthZ = 4.46f
        )
    }

    private fun beltYAtZ(z: Float): Float = when {
        z >= 0.72f -> 0.85f - 0.165f * ((z - 0.72f) / (2.14f - 0.72f)).coerceIn(0f, 1f)
        else -> 0.85f + 0.062f * ((-z + 0.72f) / 2.86f).coerceIn(0f, 1f)
    }

    private fun halfWidthAtZ(z: Float): Float = when {
        z >= 1.66f -> 0.935f - 0.055f * ((z - 1.66f) / 0.50f).coerceIn(0f, 1f)
        z <= -1.64f -> 0.935f - 0.048f * ((-1.64f - z) / 0.54f).coerceIn(0f, 1f)
        else -> 0.935f
    }

    private fun hoodSurfaceY(z: Float, xAbs: Float, hw: Float): Float {
        val u = ((z - 0.72f) / (2.14f - 0.72f)).coerceIn(0f, 1f)
        val crown = (1f - (xAbs / hw.coerceAtLeast(0.1f)).coerceIn(0f, 1f).pow(2.0f)) * 0.022f
        return beltYAtZ(z) - 0.012f * u.pow(2.0f) + crown
    }

    private fun buildHoodGrid(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.40f, 0f, 0.40f, 0.78f, 1f)
        val zSteps = 8
        val grid = ArrayList<List<FloatArray>>(zSteps + 2)
        for (zi in 0..zSteps) {
            val u = zi.toFloat() / zSteps
            val z = 0.72f + (2.13f - 0.72f) * u
            val hw = halfWidthAtZ(z) - 0.004f
            grid.add(xsNorm.map { xn ->
                val x = xn * hw
                floatArrayOf(x, hoodSurfaceY(z, abs(x), hw), z - abs(xn) * 0.055f)
            })
        }
        val hwNose = halfWidthAtZ(2.14f) - 0.004f
        grid.add(xsNorm.map { xn ->
            val x = xn * hwNose
            floatArrayOf(x, hoodSurfaceY(2.14f, abs(x), hwNose) - 0.058f, 2.16f - abs(xn) * 0.062f)
        })
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.90f, outZ = 0.40f, creaseRow = zSteps)
    }

    private fun buildFrontFasciaPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.70f, -0.35f, 0f, 0.35f, 0.70f, 1f)
        val ys = floatArrayOf(0.22f, 0.48f, 0.69f)
        val grid = ys.map { y ->
            xsNorm.map { xn ->
                val wrap = abs(xn).pow(1.9f) * 0.070f
                floatArrayOf(xn * 0.89f, y, 2.15f - wrap)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.05f, outZ = 1f)
    }

    private fun buildSideBodyGrid(side: Float): MeshData {
        val archR = WHEEL_RADIUS + 0.045f // 0.410f -> peak y = 0.775f!
        val stations = ArrayList<Pair<Float, Float>>()
        stations.add(2.12f to 0.24f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = FRONT_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.23f)
            stations.add(z to y)
        }
        stations.add(0.28f to 0.22f)
        stations.add(-0.26f to 0.22f)
        for (k in 0..10) {
            val ang = PI.toFloat() * (k / 10f)
            val z = REAR_AXLE_Z + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.23f)
            stations.add(z to y)
        }
        stations.add(-2.12f to 0.27f)
        val ordered = stations.sortedByDescending { it.first }
        val grid = Array(6) { ArrayList<FloatArray>(ordered.size) }
        for ((z, botYRaw) in ordered) {
            val beltY = beltYAtZ(z)
            val botY = botYRaw.coerceAtMost(beltY - 0.025f)
            val hw = halfWidthAtZ(z)
            val span = (beltY - botY).coerceAtLeast(0.025f)
            grid[0].add(floatArrayOf(side * (hw - 0.044f), botY, z))
            grid[1].add(floatArrayOf(side * (hw - 0.004f), botY + span * 0.20f, z))
            grid[2].add(floatArrayOf(side * (hw + 0.018f), botY + span * 0.46f, z))
            grid[3].add(floatArrayOf(side * (hw + 0.026f), botY + span * 0.72f, z))
            grid[4].add(floatArrayOf(side * (hw + 0.008f), botY + span * 0.89f, z))
            grid[5].add(floatArrayOf(side * (hw - 0.018f), beltY, z))
        }
        return MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.06f, outZ = 0f, creaseRow = -1)
    }

    private fun buildWheelArchLip(side: Float, isFront: Boolean, flare: Float): MeshData {
        val cz = if (isFront) FRONT_AXLE_Z else REAR_AXLE_Z
        val archR = WHEEL_RADIUS + 0.045f
        val grid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
        for (k in 0..12) {
            val ang = PI.toFloat() * (k / 12f)
            val z = cz + cos(ang) * archR
            val y = (WHEEL_RADIUS + sin(ang) * archR).coerceAtLeast(0.24f)
            val oz = cz + cos(ang) * (archR + 0.062f)
            val oy = (WHEEL_RADIUS + sin(ang) * (archR + 0.062f)).coerceAtLeast(0.24f)
            val hw = halfWidthAtZ(z) + 0.016f
            grid[0].add(floatArrayOf(side * hw, y, z))
            grid[1].add(floatArrayOf(side * (hw + flare), (y + oy) * 0.5f, (z + oz) * 0.5f))
            grid[2].add(floatArrayOf(side * (hw + 0.012f), oy, oz))
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.12f, outZ = 0f, creaseRow = -1)
    }

    private fun buildRearDeckPanel(): MeshData {
        val xs = floatArrayOf(-0.89f, -0.54f, 0f, 0.54f, 0.89f)
        val grid = listOf(
            xs.map { x -> floatArrayOf(x * 0.99f, 0.30f, -2.11f + abs(x) * 0.036f) },
            xs.map { x -> floatArrayOf(x * 0.99f, 0.58f, -2.135f + abs(x) * 0.036f) },
            xs.map { x -> floatArrayOf(x * 0.99f, 0.80f, -2.14f + abs(x) * 0.036f) },
            xs.map { x -> floatArrayOf(x * 0.98f, 0.915f, -2.10f + abs(x) * 0.036f) },
            xs.map { x -> floatArrayOf(x * 0.97f, 0.915f, -1.42f) }
        )
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.42f, outZ = -0.90f, creaseRow = 3)
    }
}
