package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Unified-hull Mk1 Ford Ka ("Baratinha") 3-door hatchback exterior geometry.
 * Every panel (flanks, arches, hood, bumpers, headlights, taillights, roof & glass)
 * is sampled from the same mathematical envelope so edges meet flush with zero
 * protruding ears, floating arch strips, or detached headlight bezels.
 * Interior is intentionally empty behind glossy opaque smoked ("enfume") glass.
 */
object FordKaGeometry {

    // Compact planted stance matching the 4-view reference
    private const val FRONT_AXLE_Z = 1.18f
    private const val REAR_AXLE_Z = -1.16f
    private const val WHEEL_RADIUS = 0.325f
    private const val WHEEL_WIDTH = 0.215f
    private const val WHEEL_TRACK_X = 0.745f
    private const val ARCH_CLEARANCE = 0.042f
    private const val ARCH_R = WHEEL_RADIUS + ARCH_CLEARANCE // 0.367f

    // Exact arch Z limits — front & rear bumpers terminate strictly AT these boundaries
    private const val Z_FRONT_ARCH_EDGE = FRONT_AXLE_Z + ARCH_R //  1.547f
    private const val Z_REAR_ARCH_EDGE = REAR_AXLE_Z - ARCH_R   // -1.527f

    // Outer body envelope
    private const val HALF_W = 0.855f
    private const val Z_FRONT = 1.76f
    private const val Z_REAR = -1.72f
    private const val Z_COWL = 0.70f
    private const val Z_MID_BELT = -0.32f
    private const val Y_ROCKER = 0.215f
    private const val Y_NOSE_TOP = 0.545f
    private const val Y_BELT_FRONT = 0.835f
    private const val Y_BELT_MID = 0.875f
    private const val Y_BELT_REAR = 0.965f

    // Wider, sleeker, planted greenhouse matching Front & Rear reference views
    private const val Z_FRONT_BOT = 0.70f
    private const val Y_FRONT_BOT = 0.835f
    private const val W_FRONT_BOT = 0.785f

    private const val Z_FRONT_TOP = 0.08f
    private const val Y_FRONT_TOP = 1.320f
    private const val W_FRONT_TOP = 0.640f

    private const val Z_MID_ROOF = -0.40f
    private const val Y_MID_ROOF = 1.368f
    private const val W_MID_ROOF = 0.658f

    private const val Z_REAR_TOP = -1.16f
    private const val Y_REAR_TOP = 1.295f
    private const val W_REAR_TOP = 0.610f

    private const val Z_REAR_BOT = -1.54f
    private const val Y_REAR_BOT = 0.965f
    private const val W_REAR_BOT = 0.720f

    private const val ROOF_CROWN_Y = 0.042f
    private const val WS_CROWN_Z = 0.056f
    private const val RG_CROWN_Z = 0.048f

    // --- Unified exterior math functions (single source of truth) ---

    private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

    private fun smoothstep01(t: Float): Float {
        val u = clamp01(t)
        return u * u * (3f - 2f * u)
    }

    /** Exact horizontal planform half-width at any longitudinal Z coordinate. */
    private fun planformHalfW(z: Float): Float {
        return when {
            z > Z_FRONT_ARCH_EDGE -> {
                val t = clamp01((z - Z_FRONT_ARCH_EDGE) / (Z_FRONT - Z_FRONT_ARCH_EDGE))
                // Smooth rounded taper from front arch corner (0.810m) to nose edge (0.640m)
                0.810f - 0.170f * t * t
            }
            z < Z_REAR_ARCH_EDGE -> {
                val t = clamp01((Z_REAR_ARCH_EDGE - z) / (Z_REAR_ARCH_EDGE - Z_REAR))
                // Smooth rounded taper from rear arch corner (0.816m) to tail edge (0.675m)
                0.816f - 0.141f * t * t
            }
            else -> {
                val u = clamp01((z - Z_REAR_ARCH_EDGE) / (Z_FRONT_ARCH_EDGE - Z_REAR_ARCH_EDGE))
                val belly = sin(u * PI.toFloat()) * 0.032f
                val rearHip = if (z in -1.50f..-0.52f) {
                    0.016f * sin(clamp01((z + 1.50f) / 0.98f) * PI.toFloat())
                } else 0f
                0.810f + belly + rearHip + 0.012f * (1f - u)
            }
        }
    }

    /** Exact beltline / hood top height along the outer flank. */
    private fun beltYAtZ(z: Float): Float = when {
        z >= Z_COWL -> {
            // Reach front bumper top seam (0.525m) exactly at Z_FRONT_ARCH_EDGE with generous arch dome
            val u = clamp01((z - Z_COWL) / max(0.05f, Z_FRONT_ARCH_EDGE - Z_COWL))
            val ease = u * u * u
            Y_BELT_FRONT + (0.525f - Y_BELT_FRONT) * ease
        }
        z >= Z_MID_BELT -> {
            val t = clamp01((z - Z_MID_BELT) / max(0.05f, Z_COWL - Z_MID_BELT))
            Y_BELT_MID + (Y_BELT_FRONT - Y_BELT_MID) * t
        }
        else -> {
            val t = clamp01((Z_MID_BELT - z) / max(0.05f, Z_MID_BELT - Z_REAR))
            Y_BELT_MID + (Y_BELT_REAR - Y_BELT_MID) * (t * 0.80f + t * t * 0.20f)
        }
    }

    /** Exact outer X coordinate of the curved flank at (z, y). */
    private fun flankBulgeAt(y: Float, yBot: Float, yTop: Float): Float {
        val span = (yTop - yBot).coerceAtLeast(0.05f)
        val fy = clamp01((y - yBot) / span)
        // Smooth rounded egg cross-section peaking at mid-door height (+0.036m), tucking neatly at sill & belt
        return sin(fy * PI.toFloat()) * 0.036f - (1f - fy) * (1f - fy) * 0.022f - fy * fy * 0.034f
    }

    /**
     * Exact front nose/bumper Z curve for xNorm in [-1, 1].
     * Guaranteed to stay STRICTLY >= Z_FRONT_ARCH_EDGE (1.547f) at |xNorm| = 1 so bumper
     * corners NEVER swing backwards across the front wheel opening.
     */
    private fun frontBumperZ(xNorm: Float, dzCenter: Float): Float {
        val ax = abs(xNorm).coerceIn(0f, 1f)
        val zCenter = Z_FRONT + dzCenter
        val drop = (zCenter - Z_FRONT_ARCH_EDGE)
        return zCenter - drop * ax.pow(2.35f)
    }

    /**
     * Exact rear bumper Z curve for xNorm in [-1, 1].
     * Guaranteed to stay STRICTLY <= Z_REAR_ARCH_EDGE (-1.527f) at |xNorm| = 1 so bumper
     * corners NEVER swing forward across the rear wheel opening.
     */
    private fun rearBumperZ(xNorm: Float, dzBack: Float): Float {
        val ax = abs(xNorm).coerceIn(0f, 1f)
        val zCenter = Z_REAR - dzBack
        val pullForward = (Z_REAR_ARCH_EDGE - zCenter)
        return zCenter + pullForward * ax.pow(2.35f)
    }

    /**
     * Exact hood/fender-top surface point for normalized lateral xn in [-1, 1] and forward t in [0, 1].
     * At |xn|=1, edge X and Y match buildFlank() top edge (planformHalfW(z) - 0.034, beltYAtZ(z))
     * continuously from cowl (0.70) all the way to the front bumper corner (Z_FRONT_ARCH_EDGE = 1.547).
     * At t=1, front Z matches frontBumperZ(xn, 0f) seamlessly across the entire nose.
     */
    private fun hoodSurfacePoint(xn: Float, t: Float): FloatArray {
        val ax = abs(xn).coerceIn(0f, 1f)
        val zFrontEdge = frontBumperZ(xn, 0f)
        val z = Z_COWL + (zFrontEdge - Z_COWL) * t
        // Exact lateral flank-top half-width at this Z so hood meets upper fender with zero step
        val hw = planformHalfW(z) - 0.034f
        val x = xn * hw
        // Blend outer edge height strictly from beltYAtZ(z) to nose crown height at center front
        val yEdge = beltYAtZ(z)
        val centerT = clamp01((z - Z_COWL) / max(0.05f, Z_FRONT - Z_COWL))
        val yCenterBase = Y_BELT_FRONT + (Y_NOSE_TOP - Y_BELT_FRONT) * (centerT * centerT * 0.58f + centerT * 0.42f)
        val bow = 1f - ax * ax
        val yBase = yEdge + (yCenterBase - yEdge) * bow
        val crown = 0.038f * (1f - 0.42f * t) * bow
        val centerFullness = (1f - min(1f, ax * 1.45f)).pow(2f) * 0.012f * sin(t * PI.toFloat())
        return floatArrayOf(x, yBase + crown + centerFullness, z)
    }

    private fun roofWAtZ(z: Float): Float = if (z >= Z_MID_ROOF) {
        val u = smoothstep01((z - Z_MID_ROOF) / max(0.01f, Z_FRONT_TOP - Z_MID_ROOF))
        W_MID_ROOF + (W_FRONT_TOP - W_MID_ROOF) * u
    } else {
        val u = smoothstep01((Z_MID_ROOF - z) / max(0.01f, Z_MID_ROOF - Z_REAR_TOP))
        W_MID_ROOF + (W_REAR_TOP - W_MID_ROOF) * u
    }

    private fun roofEdgeYAtZ(z: Float): Float = if (z >= Z_MID_ROOF) {
        val u = clamp01((z - Z_MID_ROOF) / max(0.01f, Z_FRONT_TOP - Z_MID_ROOF))
        Y_MID_ROOF + (Y_FRONT_TOP - Y_MID_ROOF) * u * u
    } else {
        val u = clamp01((Z_MID_ROOF - z) / max(0.01f, Z_MID_ROOF - Z_REAR_TOP))
        Y_MID_ROOF + (Y_REAR_TOP - Y_MID_ROOF) * u * u
    }

    private fun beltWAtZ(z: Float): Float = if (z >= Z_MID_BELT) {
        val u = clamp01((z - Z_MID_BELT) / max(0.01f, Z_FRONT_BOT - Z_MID_BELT))
        0.808f + (W_FRONT_BOT - 0.808f) * u
    } else {
        val u = clamp01((Z_MID_BELT - z) / max(0.01f, Z_MID_BELT - Z_REAR_BOT))
        0.808f + (W_REAR_BOT - 0.808f) * u
    }

    fun assembleFordKa(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        @Suppress("UNUSED_PARAMETER") tintedGlassParts: MutableList<MeshData>,
        glassParts: MutableList<MeshData>,
        clearLensParts: MutableList<MeshData>
    ): CarBlueprint {
        val p = spec.primaryHex
        val darkTrim = 0xFF181C24.toInt()
        val rubberDark = 0xFF101319.toInt()
        val wellDark = 0xFF0A0D12.toInt()
        val grilleDark = 0xFF0B0F15.toInt()
        val chrome = 0xFFE2E8F0.toInt()
        // Glossy dark smoked ("enfume") glass completely concealing the empty cabin
        val glassSmoke = 0xFF16202C.toInt()
        val mirrorGlass = 0xFF283444.toInt()
        val headCream = 0xFFF9F1CC.toInt()
        val headAmber = 0xFFF59E0B.toInt()
        val tailRed = 0xFFD92626.toInt()
        val tailBezel = 0xFF3A0A0D.toInt()
        val revClear = 0xFFEDF2F7.toInt()

        val c = CarMeshCollector(
            bodyParts = bodyParts,
            trimParts = trimParts,
            headParts = headParts,
            tailParts = tailParts,
            chromeParts = chromeParts,
            amberParts = amberParts,
            defaultBody = p,
            defaultTrim = darkTrim,
            defaultChrome = chrome,
            defaultHead = headCream,
            defaultTail = tailRed,
            defaultAmber = headAmber,
            tintedGlassParts = mutableListOf(),
            defaultGlass = glassSmoke,
            glassParts = glassParts,
            clearLensParts = clearLensParts
        )

        // 1. Sealed dark floorpan & inner wheelhouse tubs (no cabin interior)
        addSealedUnderbodyAndWheelWells(c, wellDark)

        // 2. Smooth unified side flanks + tight contour-matched arches + rocker sills + exterior trims
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(buildFlank(side), p)
            c.addBody(buildMatchedArchLip(side, FRONT_AXLE_Z, flare = 0.018f, lipWidth = 0.036f, isFront = true), p)
            c.addBody(buildMatchedArchLip(side, REAR_AXLE_Z, flare = 0.022f, lipWidth = 0.040f, isFront = false), p)
            c.addTrim(buildArchInnerLiner(side, FRONT_AXLE_Z), wellDark)
            c.addTrim(buildArchInnerLiner(side, REAR_AXLE_Z), wellDark)

            // Crisp tucked under-sill shadow strip between wheels
            c.addTrim(
                MeshBuilder.createBox(0.07f, 0.026f, 1.54f),
                rubberDark,
                tx = side * (planformHalfW(0f) - 0.092f),
                ty = Y_ROCKER - 0.008f,
                tz = (FRONT_AXLE_Z + REAR_AXLE_Z) * 0.5f
            )

            addExteriorDoorDetails(c, side, p, darkTrim, rubberDark)
            addSculptedSideMirror(c, side, p, darkTrim, rubberDark, mirrorGlass)
        }

        // 3. Smooth steeply sloped hood + cowl + dual windshield wipers
        c.addBody(buildHoodAndFenderBridge(), p)
        addHoodSeamsCowlAndWipers(c, rubberDark)

        // 4. Tightly matched wraparound front bumper + smiling upper/lower grilles + flush teardrop headlights
        c.addBody(buildFrontBumper(), p)
        addFrontGrilles(c, grilleDark, darkTrim)
        addFlushTeardropHeadlights(c, grilleDark, headCream, headAmber)

        // 5. Rounded curved rear hatch + tightly matched rear bumper + flush wraparound brake taillights
        c.addBody(buildRearHatchPanel(), p)
        c.addBody(buildRearBumper(), p)
        addRearDetails(
            c, darkTrim, rubberDark, grilleDark, chrome,
            tailRed, tailBezel, headAmber, revClear, extraDecals
        )

        // 6. Sleek domed roof + bold painted A/C pillars + dark B-pillar + glossy smoked enfume glass
        addSmokedGreenhouseGlass(c, glassSmoke, rubberDark)
        addRoofAndPillars(c, p, darkTrim, rubberDark)

        return CarBlueprint(
            style = CarBodyStyle.KA_BARATINHA,
            wheelStyle = WheelStyle.FORGED_SPOKE,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = Y_MID_ROOF + ROOF_CROWN_Y,
            hoodY = 0.84f,
            lengthZ = 3.58f
        )
    }

    private fun addSealedUnderbodyAndWheelWells(c: CarMeshCollector, wellDark: Int) {
        // Closed inner floor & engine/cargo core blocking light from below or wheel openings
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.18f,
                yBottom = Y_ROCKER - 0.008f,
                zRear = -1.50f,
                yRearTop = 0.72f,
                zRearTop = -1.30f,
                yBeltMid = 0.72f,
                zCowl = 0.62f,
                yCowlTop = 0.70f,
                zFront = 1.50f,
                yFrontTop = 0.45f,
                topTaperX = 0.14f
            ),
            wellDark
        )
        // Rear axle beam tucked underneath bumper
        c.addTrim(
            MeshBuilder.createCylinder(0.030f, 0.030f, 1.24f, 10),
            wellDark,
            tx = 0f,
            ty = WHEEL_RADIUS - 0.06f,
            tz = REAR_AXLE_Z,
            rz = PI.toFloat() * 0.5f
        )
        // Inner cylindrical wheelhouse wells hugging directly behind each tire
        for (side in floatArrayOf(-1f, 1f)) {
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(ARCH_R + 0.010f, ARCH_R + 0.010f, 0.28f, 20),
                    wellDark,
                    tx = side * (WHEEL_TRACK_X - 0.17f),
                    ty = WHEEL_RADIUS + 0.008f,
                    tz = wz,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }
    }

    /** Continuous side flank spanning strictly between Z_REAR_ARCH_EDGE and Z_FRONT_ARCH_EDGE. */
    private fun buildFlank(side: Float): MeshData {
        val zList = ArrayList<Float>()
        fun addArc(cz: Float) {
            for (k in 0..14) {
                val ang = PI.toFloat() * (1f - k / 14f)
                zList.add(cz + cos(ang) * ARCH_R)
            }
        }
        addArc(FRONT_AXLE_Z)
        zList.add(FRONT_AXLE_Z - ARCH_R - 0.08f)
        zList.add(0.56f)
        zList.add(0.26f)
        zList.add(-0.04f)
        zList.add(-0.34f)
        zList.add(-0.64f)
        zList.add(REAR_AXLE_Z + ARCH_R + 0.08f)
        addArc(REAR_AXLE_Z)
        val sortedZ = zList.distinct().sortedDescending()

        val grid = ArrayList<List<FloatArray>>(sortedZ.size)
        for (z in sortedZ) {
            val yTop = beltYAtZ(z)
            val yBot = when {
                abs(z - FRONT_AXLE_Z) < ARCH_R - 0.002f -> {
                    val dz = z - FRONT_AXLE_Z
                    WHEEL_RADIUS + sqrt((ARCH_R * ARCH_R - dz * dz).coerceAtLeast(0f))
                }
                abs(z - REAR_AXLE_Z) < ARCH_R - 0.002f -> {
                    val dz = z - REAR_AXLE_Z
                    WHEEL_RADIUS + sqrt((ARCH_R * ARCH_R - dz * dz).coerceAtLeast(0f))
                }
                else -> Y_ROCKER
            }
            val baseW = planformHalfW(z)
            val span = (yTop - yBot).coerceAtLeast(0.05f)
            val rows = ArrayList<FloatArray>(7)
            val fracs = floatArrayOf(0f, 0.16f, 0.36f, 0.56f, 0.76f, 0.90f, 1.0f)
            // Under-sill tuck row
            rows.add(floatArrayOf(side * (baseW - 0.068f), (yBot - 0.010f).coerceAtLeast(Y_ROCKER - 0.008f), z))
            for (fy in fracs) {
                val y = yBot + span * fy
                val x = baseW + flankBulgeAt(y, yBot, yTop)
                rows.add(floatArrayOf(side * x, y, z))
            }
            // Inner hood/belt shoulder cap edge sealing cleanly against hood & window sill
            rows.add(floatArrayOf(side * (baseW - 0.095f), yTop - 0.010f, z))
            grid.add(rows)
        }

        val main = MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.08f, outZ = 0f, creaseRow = -1)
        // Front & rear fender end caps closing seamlessly into the bumper returns
        val frontPts = grid.first()
        val rearPts = grid.last()
        val frontIn = frontPts.map { pt -> floatArrayOf(pt[0] - side * 0.14f, pt[1], pt[2] - 0.02f) }
        val rearIn = rearPts.map { pt -> floatArrayOf(pt[0] - side * 0.14f, pt[1], pt[2] + 0.02f) }
        val fCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(frontIn, frontPts) else listOf(frontPts, frontIn),
            outX = 0f, outY = 0f, outZ = 1f
        )
        val rCap = MeshBuilder.createSmoothGrid(
            if (side > 0f) listOf(rearPts, rearIn) else listOf(rearIn, rearPts),
            outX = 0f, outY = 0f, outZ = -1f
        )
        return MeshBuilder.merge(listOf(main, fCap, rCap))
    }

    /**
     * Contour-matched wheel arch flare that FOLLOWS planformHalfW(z) instead of a fixed constant X,
     * and clamps cleanly inside the bumper arch boundaries so tips never poke out past the fenders.
     */
    private fun buildMatchedArchLip(
        side: Float,
        cz: Float,
        flare: Float,
        lipWidth: Float,
        isFront: Boolean
    ): MeshData {
        val rIn = ARCH_R - 0.003f
        val rOut = rIn + lipWidth
        val segs = 22
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val ca = cos(a)
            val sa = sin(a)
            fun clampArchZ(z: Float): Float =
                if (isFront) z.coerceAtMost(Z_FRONT_ARCH_EDGE) else z.coerceAtLeast(Z_REAR_ARCH_EDGE)

            val zIn = clampArchZ(cz + ca * rIn)
            val yIn = (WHEEL_RADIUS + sa * rIn).coerceAtLeast(Y_ROCKER)
            val zMid = clampArchZ(cz + ca * (rIn + lipWidth * 0.45f))
            val yMid = (WHEEL_RADIUS + sa * (rIn + lipWidth * 0.45f)).coerceAtLeast(Y_ROCKER)
            val zOut = clampArchZ(cz + ca * rOut)
            val yOut = (WHEEL_RADIUS + sa * rOut).coerceAtLeast(Y_ROCKER)

            val baseWIn = planformHalfW(zIn)
            val baseWMid = planformHalfW(zMid)
            val baseWOut = planformHalfW(zOut)
            val topIn = beltYAtZ(zIn)
            val topMid = beltYAtZ(zMid)
            val topOut = beltYAtZ(zOut)
            val xFlankOut = baseWOut + flankBulgeAt(yOut.coerceAtMost(topOut), yIn, topOut)
            val xFlankMid = baseWMid + flankBulgeAt(yMid.coerceAtMost(topMid), yIn, topMid)
            val xFlankIn = baseWIn + flankBulgeAt(yIn.coerceAtMost(topIn), yIn, topIn)

            // Smoothly fade flare down to zero at arch bottom tips so it blends into bumper & sill
            val env = sin(a).pow(0.85f)
            val boost = flare * env
            grid.add(
                listOf(
                    floatArrayOf(side * (xFlankIn - 0.022f), yIn, zIn),
                    floatArrayOf(side * (xFlankMid + boost), yMid.coerceAtMost(topMid - 0.004f), zMid),
                    floatArrayOf(side * (xFlankOut + 0.001f), yOut.coerceAtMost(topOut - 0.002f), zOut)
                )
            )
        }
        return MeshBuilder.createSmoothGrid(grid, outX = side, outY = 0.25f, outZ = 0f, creaseRow = 1)
    }

    private fun buildArchInnerLiner(side: Float, cz: Float): MeshData {
        val r = ARCH_R - 0.004f
        val segs = 18
        val grid = ArrayList<List<FloatArray>>(segs + 1)
        for (i in 0..segs) {
            val a = PI.toFloat() * (i.toFloat() / segs)
            val z = cz + cos(a) * r
            val y = (WHEEL_RADIUS + sin(a) * r).coerceAtLeast(Y_ROCKER)
            val baseW = planformHalfW(z) - 0.015f
            grid.add(
                listOf(
                    floatArrayOf(side * (baseW - 0.14f), y, z),
                    floatArrayOf(side * baseW, y, z)
                )
            )
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = -0.6f, outZ = 0f)
    }

    private fun addExteriorDoorDetails(
        c: CarMeshCollector,
        side: Float,
        bodyCol: Int,
        darkTrim: Int,
        rubberDark: Int
    ) {
        fun doorXAt(z: Float, y: Float): Float {
            return planformHalfW(z) + flankBulgeAt(y, Y_ROCKER, beltYAtZ(z)) + 0.004f
        }

        // Front vertical door seam
        val fSeamGrid = listOf(
            listOf(0.30f to 0.625f, 0.48f to 0.614f, 0.66f to 0.596f, 0.82f to 0.576f).map { (y, z) ->
                floatArrayOf(side * doorXAt(z, y), y, z)
            },
            listOf(0.30f to 0.616f, 0.48f to 0.605f, 0.66f to 0.587f, 0.82f to 0.567f).map { (y, z) ->
                floatArrayOf(side * doorXAt(z, y), y, z)
            }
        )
        c.addTrim(
            MeshBuilder.createSmoothGrid(if (side > 0f) fSeamGrid else fSeamGrid.map { it.reversed() }, outX = side, outY = 0f, outZ = 0f),
            rubberDark
        )

        // Rear vertical door seam aligned directly under B-pillar
        val rZ = -0.35f
        val rSeamGrid = listOf(
            listOf(0.30f, 0.48f, 0.66f, 0.86f).map { y -> floatArrayOf(side * doorXAt(rZ, y), y, rZ + 0.0045f) },
            listOf(0.30f, 0.48f, 0.66f, 0.86f).map { y -> floatArrayOf(side * doorXAt(rZ, y), y, rZ - 0.0045f) }
        )
        c.addTrim(
            MeshBuilder.createSmoothGrid(if (side > 0f) rSeamGrid else rSeamGrid.map { it.reversed() }, outX = side, outY = 0f, outZ = 0f),
            rubberDark
        )

        // Subtle lower horizontal door shut line
        val lSeamZs = floatArrayOf(-0.35f, -0.05f, 0.25f, 0.62f)
        val lSeamGrid = listOf(
            lSeamZs.map { z -> floatArrayOf(side * doorXAt(z, 0.30f), 0.296f, z) },
            lSeamZs.map { z -> floatArrayOf(side * doorXAt(z, 0.31f), 0.306f, z) }
        )
        c.addTrim(
            MeshBuilder.createSmoothGrid(if (side > 0f) lSeamGrid else lSeamGrid.map { it.reversed() }, outX = side, outY = 0f, outZ = 0f),
            rubberDark
        )

        // Signature compact black oval door handle
        val hx = side * (doorXAt(-0.22f, 0.72f) + 0.008f)
        c.addTrim(
            MeshBuilder.createCapsule(0.017f, 0.098f),
            darkTrim,
            tx = hx,
            ty = 0.725f,
            tz = -0.22f,
            rx = PI.toFloat() * 0.5f,
            sz = 0.58f
        )
        c.addTrim(
            MeshBuilder.createCylinder(0.009f, 0.009f, 0.012f, 8),
            rubberDark,
            tx = hx + side * 0.002f,
            ty = 0.692f,
            tz = -0.255f,
            rz = PI.toFloat() * 0.5f
        )

        // Flush round fuel door seam on right rear quarter
        if (side > 0f) {
            val fx = doorXAt(-1.12f, 0.78f)
            c.addTrim(
                MeshBuilder.createCylinder(0.048f, 0.048f, 0.009f, 16),
                rubberDark,
                tx = side * fx,
                ty = 0.78f,
                tz = -1.12f,
                rz = PI.toFloat() * 0.5f
            )
            c.addBody(
                MeshBuilder.createCylinder(0.042f, 0.042f, 0.012f, 16),
                bodyCol,
                tx = side * (fx + 0.001f),
                ty = 0.78f,
                tz = -1.12f,
                rz = PI.toFloat() * 0.5f
            )
        }
    }

    private fun addSculptedSideMirror(
        c: CarMeshCollector,
        side: Float,
        bodyCol: Int,
        darkTrim: Int,
        rubberDark: Int,
        mirrorGlass: Int
    ) {
        c.addTrim(
            MeshBuilder.createTaperedBox(0.050f, 0.088f, 0.118f, 0.50f, 0.80f),
            rubberDark,
            tx = side * (W_FRONT_BOT - 0.012f),
            ty = 0.892f,
            tz = 0.54f,
            ry = side * 0.22f
        )
        c.addTrim(
            MeshBuilder.createBox(0.086f, 0.028f, 0.042f),
            darkTrim,
            tx = side * (W_FRONT_BOT + 0.046f),
            ty = 0.892f,
            tz = 0.53f,
            rz = side * 0.12f
        )
        c.addBody(
            MeshBuilder.createSphere(0.070f, 16, 12),
            bodyCol,
            tx = side * (HALF_W + 0.086f),
            ty = 0.908f,
            tz = 0.515f,
            sx = 1.26f,
            sy = 0.68f,
            sz = 0.86f,
            ry = side * 0.20f
        )
        c.addTrim(
            MeshBuilder.createSphere(0.064f, 12, 10),
            darkTrim,
            tx = side * (HALF_W + 0.086f),
            ty = 0.908f,
            tz = 0.474f,
            sx = 1.18f,
            sy = 0.62f,
            sz = 0.24f,
            ry = side * 0.20f
        )
        c.addOpaqueGlass(
            MeshBuilder.createSphere(0.054f, 12, 8),
            mirrorGlass,
            tx = side * (HALF_W + 0.086f),
            ty = 0.908f,
            tz = 0.464f,
            sx = 1.12f,
            sy = 0.56f,
            sz = 0.16f,
            ry = side * 0.20f
        )
    }

    /** Continuous rounded hood & front fender corner shoulders joining seamlessly to front bumper. */
    private fun buildHoodAndFenderBridge(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.82f, -0.60f, -0.34f, 0f, 0.34f, 0.60f, 0.82f, 1f)
        val rows = 10
        val grid = ArrayList<List<FloatArray>>(rows + 2)
        for (ri in 0..rows) {
            val t = ri.toFloat() / rows
            grid.add(xsNorm.map { xn -> hoodSurfacePoint(xn, t) })
        }
        val wArch = planformHalfW(Z_FRONT_ARCH_EDGE)
        val topEdgeX = wArch + flankBulgeAt(0.525f, Y_ROCKER, beltYAtZ(Z_FRONT_ARCH_EDGE))
        // Smooth rounded nose brow curving straight down into the bumper upper seam (identical edgeX!)
        grid.add(
            xsNorm.map { xn ->
                val x = xn * topEdgeX
                val bow = 1f - xn * xn
                floatArrayOf(x, 0.525f + bow * 0.006f, frontBumperZ(xn, 0.008f))
            }
        )

        val parts = ArrayList<MeshData>(3)
        parts.add(MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.86f, outZ = 0.50f, creaseRow = -1))

        // Inner tucked return strip sealing hood outer edge down behind the flank top edge
        for (side in floatArrayOf(-1f, 1f)) {
            val topEdge = (0..rows).map { ri -> if (side > 0f) grid[ri].last() else grid[ri].first() }
            val botEdge = topEdge.map { pt ->
                floatArrayOf(pt[0] - side * 0.024f, pt[1] - 0.060f, pt[2])
            }
            parts.add(
                MeshBuilder.createSmoothGrid(
                    if (side > 0f) listOf(botEdge, topEdge) else listOf(topEdge, botEdge),
                    outX = side, outY = 0.25f, outZ = 0f
                )
            )
        }
        return MeshBuilder.merge(parts)
    }

    private fun addHoodSeamsCowlAndWipers(c: CarMeshCollector, rubberDark: Int) {
        // Dark contoured cowl tray at windshield base
        val cowlXs = floatArrayOf(-0.74f, -0.45f, -0.15f, 0.15f, 0.45f, 0.74f)
        val cowlGrid = listOf(
            cowlXs.map { x ->
                val bow = 1f - (x / 0.74f).pow(2)
                floatArrayOf(x, Y_BELT_FRONT + 0.010f + bow * 0.024f, Z_COWL + 0.028f + bow * 0.032f)
            },
            cowlXs.map { x ->
                val bow = 1f - (x / 0.74f).pow(2)
                floatArrayOf(x, Y_BELT_FRONT + 0.026f + bow * 0.024f, Z_COWL - 0.068f + bow * 0.032f)
            }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(cowlGrid, outX = 0f, outY = 0.90f, outZ = 0.35f), rubberDark)

        // Subtle hood shut lines sampled directly along hoodSurfacePoint
        for (side in floatArrayOf(-1f, 1f)) {
            val seamPts = (0..7).map { i ->
                val t = 0.04f + 0.80f * (i / 7f)
                val xn = side * (0.86f - 0.34f * (i / 7f))
                val pt = hoodSurfacePoint(xn, t)
                floatArrayOf(pt[0], pt[1] + 0.004f, pt[2] + 0.002f)
            }
            val sGrid = listOf(
                seamPts.map { pt -> floatArrayOf(pt[0] - side * 0.004f, pt[1], pt[2]) },
                seamPts.map { pt -> floatArrayOf(pt[0] + side * 0.004f, pt[1], pt[2]) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sGrid else sGrid.map { it.reversed() }, outX = 0f, outY = 0.88f, outZ = 0.45f),
                rubberDark
            )
        }

        // Sleek dual wipers resting on lower windshield
        c.addTrim(MeshBuilder.createBox(0.40f, 0.014f, 0.016f), rubberDark, tx = -0.22f, ty = 0.875f, tz = 0.695f, rz = 0.05f, ry = 0.08f)
        c.addTrim(MeshBuilder.createBox(0.38f, 0.014f, 0.016f), rubberDark, tx = 0.20f, ty = 0.875f, tz = 0.695f, rz = 0.04f, ry = -0.06f)
    }

    /**
     * Smooth wraparound front bumper terminating EXACTLY at Z_FRONT_ARCH_EDGE (1.547f)
     * and matching the front fender width cleanly — ZERO backward wing ears!
     */
    private fun buildFrontBumper(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.84f, -0.66f, -0.44f, -0.20f, 0f, 0.20f, 0.44f, 0.66f, 0.84f, 1f)
        // Cross-section from tucked lower chin -> plump rounded belly -> crisp upper bumper seam
        val prof = listOf(
            0.215f to -0.045f,
            0.255f to 0.022f,
            0.325f to 0.056f,
            0.395f to 0.062f,
            0.445f to 0.050f,
            0.485f to 0.028f,
            0.525f to 0.008f
        )
        val wArch = planformHalfW(Z_FRONT_ARCH_EDGE) // 0.810f
        val grid = prof.map { (y, dz) ->
            val edgeX = wArch + flankBulgeAt(y, Y_ROCKER, beltYAtZ(Z_FRONT_ARCH_EDGE))
            xsNorm.map { xn ->
                floatArrayOf(xn * edgeX, y, frontBumperZ(xn, dz))
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.06f, outZ = 1f, creaseRow = 4)
    }

    private fun addFrontGrilles(c: CarMeshCollector, grilleDark: Int, darkTrim: Int) {
        val wArch = planformHalfW(Z_FRONT_ARCH_EDGE)
        // 1. Signature slim smiling upper oval grille nestled between the inner headlight points
        val uXs = floatArrayOf(-0.26f, -0.18f, -0.09f, 0f, 0.09f, 0.18f, 0.26f)
        val upperGrid = listOf(
            uXs.map { x ->
                val xn = (x / wArch).coerceIn(-1f, 1f)
                val h = 0.024f * sqrt((1f - (x / 0.27f).pow(2)).coerceAtLeast(0.08f))
                floatArrayOf(x, 0.490f - h, frontBumperZ(xn, 0.042f))
            },
            uXs.map { x ->
                val xn = (x / wArch).coerceIn(-1f, 1f)
                val h = 0.026f * sqrt((1f - (x / 0.27f).pow(2)).coerceAtLeast(0.08f))
                floatArrayOf(x, 0.490f + h, frontBumperZ(xn, 0.036f))
            }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(upperGrid, outX = 0f, outY = 0.1f, outZ = 1f), grilleDark)
        for (sy in floatArrayOf(0.484f, 0.498f)) {
            val slat = listOf(
                uXs.map { x ->
                    val xs = x * 0.92f
                    floatArrayOf(xs, sy - 0.003f, frontBumperZ((xs / wArch).coerceIn(-1f, 1f), 0.046f))
                },
                uXs.map { x ->
                    val xs = x * 0.92f
                    floatArrayOf(xs, sy + 0.003f, frontBumperZ((xs / wArch).coerceIn(-1f, 1f), 0.046f))
                }
            )
            c.addTrim(MeshBuilder.createSmoothGrid(slat, outX = 0f, outY = 0.1f, outZ = 1f), darkTrim)
        }

        // 2. Wide smiling lower bumper intake contoured precisely to the rounded front bumper
        val lXs = floatArrayOf(-0.46f, -0.32f, -0.16f, 0f, 0.16f, 0.32f, 0.46f)
        val lowerGrid = listOf(
            lXs.map { x ->
                val t = abs(x) / 0.46f
                val xs = x * 0.90f
                floatArrayOf(xs, 0.252f + t * t * 0.014f, frontBumperZ((xs / wArch).coerceIn(-1f, 1f), 0.032f))
            },
            lXs.map { x ->
                val t = abs(x) / 0.46f
                floatArrayOf(x, 0.296f + t * t * 0.004f, frontBumperZ((x / wArch).coerceIn(-1f, 1f), 0.056f))
            },
            lXs.map { x ->
                val t = abs(x) / 0.46f
                val xs = x * 0.97f
                floatArrayOf(xs, 0.338f - t * t * 0.010f, frontBumperZ((xs / wArch).coerceIn(-1f, 1f), 0.064f))
            }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(lowerGrid, outX = 0f, outY = 0.04f, outZ = 1f), grilleDark)
        for (sy in floatArrayOf(0.272f, 0.296f, 0.320f)) {
            val sGrid = listOf(
                lXs.map { x ->
                    val xs = x * 0.92f
                    floatArrayOf(xs, sy - 0.004f, frontBumperZ((xs / wArch).coerceIn(-1f, 1f), 0.067f))
                },
                lXs.map { x ->
                    val xs = x * 0.92f
                    floatArrayOf(xs, sy + 0.004f, frontBumperZ((xs / wArch).coerceIn(-1f, 1f), 0.067f))
                }
            )
            c.addTrim(MeshBuilder.createSmoothGrid(sGrid, outX = 0f, outY = 0.04f, outZ = 1f), darkTrim)
        }
    }

    /**
     * Flush teardrop headlights sampled DIRECTLY from hoodSurfacePoint(xn, t) so they
     * hug the rounded front corners like painted-on glass lenses — zero floating eyebrows!
     */
    private fun addFlushTeardropHeadlights(
        c: CarMeshCollector,
        grilleDark: Int,
        headCream: Int,
        headAmber: Int
    ) {
        fun lampPoint(
            side: Float,
            u: Float, // 0 = inner tip beside upper grille, 1 = outer fender wrap edge
            v: Float, // 0 = lower lip facing bumper, 1 = upper arched brow along hood
            scale: Float,
            liftY: Float,
            liftZ: Float
        ): FloatArray {
            val cu = ((u - 0.5f) * scale + 0.5f).coerceIn(0f, 1f)
            val cv = ((v - 0.5f) * scale + 0.5f).coerceIn(0f, 1f)
            // Classic rounded Ka teardrop silhouette nested neatly on the front corner of hoodSurfacePoint
            val xnAbs = 0.46f + 0.52f * cu
            // Lower edge hugs the nose front (t≈0.985); upper edge arches gracefully back along the sloped hood
            val archT = 0.27f * sin(cu.pow(0.76f) * PI.toFloat()).coerceAtLeast(0.06f)
            val tFront = 0.985f - 0.025f * cu
            val t = tFront - archT * cv
            val base = hoodSurfacePoint(side * xnAbs, t)
            // Subtle smooth lens dome over the exact hood surface
            val dome = sin(cu * PI.toFloat()) * sin(cv * PI.toFloat()) * 0.011f
            return floatArrayOf(
                base[0],
                base[1] + liftY + dome * 0.65f,
                base[2] + liftZ + dome * 0.85f
            )
        }

        fun buildPatch(
            side: Float,
            u0: Float, u1: Float,
            v0: Float, v1: Float,
            uSteps: Int, vSteps: Int,
            scale: Float,
            liftY: Float,
            liftZ: Float
        ): MeshData {
            val g = ArrayList<List<FloatArray>>(vSteps + 1)
            for (vi in 0..vSteps) {
                val v = v0 + (v1 - v0) * (vi.toFloat() / vSteps)
                val row = ArrayList<FloatArray>(uSteps + 1)
                for (ui in 0..uSteps) {
                    val u = u0 + (u1 - u0) * (ui.toFloat() / uSteps)
                    row.add(lampPoint(side, u, v, scale, liftY, liftZ))
                }
                g.add(if (side > 0f) row else row.reversed())
            }
            return MeshBuilder.createSmoothGrid(g, outX = side * 0.35f, outY = 0.65f, outZ = 0.68f)
        }

        for (side in floatArrayOf(-1f, 1f)) {
            // 1. Thin dark flush perimeter gasket (no thick eyebrows!)
            c.addTrim(buildPatch(side, 0f, 1f, 0f, 1f, 10, 5, scale = 1.045f, liftY = 0.002f, liftZ = 0.003f), grilleDark)
            // 2. Main warm cream reflector occupying upper/inner ~75% of the teardrop
            c.addHead(buildPatch(side, 0.02f, 0.96f, 0.24f, 0.97f, 10, 5, scale = 0.99f, liftY = 0.006f, liftZ = 0.007f), headCream)
            // 3. Lower-outer amber turn-signal band clearly visible from Front & 3/4 views
            c.addAmber(buildPatch(side, 0.08f, 0.98f, 0.02f, 0.28f, 10, 3, scale = 0.99f, liftY = 0.007f, liftZ = 0.009f), headAmber)
            // 4. Glossy curved clear outer lens cover
            c.addClearLens(buildPatch(side, 0f, 1f, 0f, 1f, 10, 5, scale = 1.00f, liftY = 0.011f, liftZ = 0.014f), 0xFFEEF6FF.toInt())
        }
    }

    /** Convex rounded rear hatch panel meeting rear bumper and C-pillars cleanly. */
    private fun buildRearHatchPanel(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.78f, -0.50f, -0.22f, 0f, 0.22f, 0.50f, 0.78f, 1f)
        val prof = listOf(
            0.475f to 0.032f,
            0.555f to 0.072f,
            0.665f to 0.088f,
            0.780f to 0.078f,
            0.885f to 0.028f,
            0.965f to -0.052f
        )
        val wArch = planformHalfW(Z_REAR_ARCH_EDGE)
        val grid = prof.map { (y, dzBack) ->
            val hw = wArch - ((y - 0.475f) / 0.49f) * 0.092f
            xsNorm.map { xn ->
                val x = xn * hw
                val indentPush = if (abs(xn) < 0.48f && y in 0.56f..0.78f) 0.018f else 0f
                floatArrayOf(x, y, rearBumperZ(xn, dzBack) + indentPush)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.18f, outZ = -1f, creaseRow = 2)
    }

    /**
     * Smooth wraparound rear bumper terminating EXACTLY at Z_REAR_ARCH_EDGE (-1.527f)
     * with sculpted trapezoidal license plate recess — ZERO protruding corners!
     */
    private fun buildRearBumper(): MeshData {
        val xsNorm = floatArrayOf(-1f, -0.84f, -0.66f, -0.44f, -0.20f, 0f, 0.20f, 0.44f, 0.66f, 0.84f, 1f)
        val prof = listOf(
            0.215f to -0.045f,
            0.260f to 0.038f,
            0.340f to 0.076f,
            0.425f to 0.078f,
            0.482f to 0.045f,
            0.502f to 0.012f
        )
        val wArch = planformHalfW(Z_REAR_ARCH_EDGE) // 0.816f
        val grid = prof.map { (y, dzBack) ->
            val edgeX = wArch + flankBulgeAt(y, Y_ROCKER, beltYAtZ(Z_REAR_ARCH_EDGE))
            xsNorm.map { xn ->
                val ax = abs(xn)
                val inTrap = (ax < (0.36f - (y - 0.26f) * 0.40f) && y in 0.26f..0.42f)
                val pocketPush = if (inTrap) 0.026f else 0f
                floatArrayOf(xn * edgeX, y, rearBumperZ(xn, dzBack) + pocketPush)
            }
        }
        return MeshBuilder.createSmoothGrid(grid, outX = 0f, outY = 0.08f, outZ = -1f, creaseRow = 3)
    }

    private fun addRearDetails(
        c: CarMeshCollector,
        darkTrim: Int,
        rubberDark: Int,
        grilleDark: Int,
        chrome: Int,
        tailRed: Int,
        tailBezel: Int,
        amber: Int,
        revClear: Int,
        extraDecals: MutableList<Pair<Int, MeshData>>
    ) {
        val wArch = planformHalfW(Z_REAR_ARCH_EDGE)

        // Horizontal hatch-to-bumper seam & upper liftgate crease
        val hSeamXs = floatArrayOf(-0.62f, -0.34f, 0f, 0.34f, 0.62f)
        val lowerHatchSeam = listOf(
            hSeamXs.map { x -> floatArrayOf(x, 0.495f, rearBumperZ((x / wArch).coerceIn(-1f, 1f), 0.046f)) },
            hSeamXs.map { x -> floatArrayOf(x, 0.505f, rearBumperZ((x / wArch).coerceIn(-1f, 1f), 0.046f)) }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(lowerHatchSeam, outX = 0f, outY = 0.1f, outZ = -1f), rubberDark)

        val upperXs = floatArrayOf(-0.46f, -0.22f, 0f, 0.22f, 0.46f)
        val upperHatchSeam = listOf(
            upperXs.map { x -> floatArrayOf(x, 0.790f, rearBumperZ((x / wArch).coerceIn(-1f, 1f), 0.072f)) },
            upperXs.map { x -> floatArrayOf(x, 0.800f, rearBumperZ((x / wArch).coerceIn(-1f, 1f), 0.072f)) }
        )
        c.addTrim(MeshBuilder.createSmoothGrid(upperHatchSeam, outX = 0f, outY = 0.1f, outZ = -1f), rubberDark)

        // Angled side hatch shut lines connecting below the taillights
        for (side in floatArrayOf(-1f, 1f)) {
            val pts = (0..5).map { i ->
                val t = i / 5f
                val y = 0.50f + t * 0.295f
                val x = side * (0.45f + t * 0.09f)
                floatArrayOf(x, y, rearBumperZ((x / wArch).coerceIn(-1f, 1f), 0.068f))
            }
            val sGrid = listOf(
                pts.map { pt -> floatArrayOf(pt[0] - side * 0.005f, pt[1], pt[2]) },
                pts.map { pt -> floatArrayOf(pt[0] + side * 0.005f, pt[1], pt[2]) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sGrid else sGrid.map { it.reversed() }, outX = 0f, outY = 0.1f, outZ = -1f),
                rubberDark
            )
        }

        // Flush high-mounted wraparound taillights hugging the exact rear hatch/quarter contour
        addFlushWrapAroundTaillights(c, tailBezel, tailRed, amber, revClear)

        // High-mounted compact center 3rd brake light strip tucked cleanly under roof header
        c.addTail(
            MeshBuilder.createBox(0.28f, 0.022f, 0.026f),
            tailRed,
            ty = Y_REAR_TOP - 0.004f,
            tz = Z_REAR_TOP - 0.066f
        )

        // Compact rear wiper resting horizontally at base of rear hatch glass
        c.addTrim(
            MeshBuilder.createBox(0.28f, 0.014f, 0.015f),
            rubberDark,
            tx = -0.05f,
            ty = Y_REAR_BOT + 0.036f,
            tz = Z_REAR_BOT - 0.044f,
            rz = -0.04f
        )

        // Subtle chrome oval Ford badge on upper center of rear hatch
        c.addChrome(
            MeshBuilder.createSphere(0.022f, 10, 8),
            chrome,
            ty = 0.875f,
            tz = rearBumperZ(0f, 0.034f) - 0.006f,
            sx = 1.65f,
            sy = 0.72f,
            sz = 0.30f
        )

        // Compact rear license plate nestled cleanly inside sculpted bumper recess
        c.addTrim(
            MeshBuilder.createBox(0.34f, 0.098f, 0.018f),
            rubberDark,
            ty = 0.340f,
            tz = rearBumperZ(0f, 0.052f) - 0.006f
        )
        extraDecals.add(
            15 to MeshBuilder.transformMesh(
                MeshBuilder.createPlaneXY(0.31f, 0.086f),
                ty = 0.340f,
                tz = rearBumperZ(0f, 0.052f) - 0.018f,
                ry = PI.toFloat()
            )
        )

        // Subtle tucked exhaust tip underneath left rear bumper corner
        c.addChrome(
            MeshBuilder.createCylinder(0.026f, 0.026f, 0.16f, 10),
            darkTrim,
            tx = -0.44f,
            ty = 0.212f,
            tz = Z_REAR - 0.010f,
            rx = PI.toFloat() * 0.5f
        )
        c.addTrim(
            MeshBuilder.createCylinder(0.018f, 0.018f, 0.17f, 8),
            grilleDark,
            tx = -0.44f,
            ty = 0.212f,
            tz = Z_REAR - 0.015f,
            rx = PI.toFloat() * 0.5f
        )
    }

    /**
     * Flush wraparound brake taillights conforming strictly to rearBumperZ + rear quarter slope.
     */
    private fun addFlushWrapAroundTaillights(
        c: CarMeshCollector,
        tailBezel: Int,
        tailRed: Int,
        amber: Int,
        revClear: Int
    ) {
        val wArch = planformHalfW(Z_REAR_ARCH_EDGE)
        fun tailPoint(
            side: Float,
            u: Float, // 0 = inner edge beside hatch seam, 1 = outer rear quarter wrap
            v: Float, // 0 = lower edge, 1 = upper arched edge
            scale: Float,
            outOff: Float
        ): FloatArray {
            val cu = ((u - 0.5f) * scale + 0.5f).coerceIn(0f, 1f)
            val cv = ((v - 0.5f) * scale + 0.5f).coerceIn(0f, 1f)
            val absX = 0.45f + 0.285f * cu
            val xn = (absX / wArch).coerceIn(0f, 1f)
            val yBot = 0.785f - 0.024f * sin(cu * PI.toFloat()) + 0.022f * cu
            val h = 0.115f + 0.125f * sin(cu.pow(0.72f) * PI.toFloat() * 0.88f)
            val y = yBot + h * cv
            val dzBack = 0.072f - ((y - 0.78f) / 0.19f).coerceIn(0f, 1f) * 0.068f
            val dome = sin(cu * PI.toFloat()) * sin(cv * PI.toFloat()) * 0.014f
            val z = rearBumperZ(xn, dzBack) - dome - outOff
            val x = side * (absX + outOff * cu * 0.45f)
            return floatArrayOf(x, y, z)
        }

        fun buildPatch(
            side: Float,
            u0: Float, u1: Float,
            v0: Float, v1: Float,
            uSteps: Int, vSteps: Int,
            scale: Float, outOff: Float
        ): MeshData {
            val g = ArrayList<List<FloatArray>>(vSteps + 1)
            for (vi in 0..vSteps) {
                val v = v0 + (v1 - v0) * (vi.toFloat() / vSteps)
                val row = ArrayList<FloatArray>(uSteps + 1)
                for (ui in 0..uSteps) {
                    val u = u0 + (u1 - u0) * (ui.toFloat() / uSteps)
                    row.add(tailPoint(side, u, v, scale, outOff))
                }
                g.add(if (side > 0f) row.reversed() else row)
            }
            return MeshBuilder.createSmoothGrid(g, outX = side * 0.50f, outY = 0.22f, outZ = -0.84f)
        }

        for (side in floatArrayOf(-1f, 1f)) {
            c.addTrim(buildPatch(side, 0f, 1f, 0f, 1f, 10, 5, scale = 1.045f, outOff = 0.004f), tailBezel)
            c.addTail(buildPatch(side, 0.02f, 0.98f, 0.03f, 0.56f, 10, 4, scale = 0.98f, outOff = 0.010f), tailRed)
            c.addChrome(buildPatch(side, 0.14f, 0.88f, 0.54f, 0.69f, 8, 2, scale = 0.98f, outOff = 0.013f), revClear)
            c.addAmber(buildPatch(side, 0.10f, 0.94f, 0.68f, 0.97f, 8, 3, scale = 0.98f, outOff = 0.012f), amber)
            c.addClearLens(buildPatch(side, 0f, 1f, 0f, 1f, 10, 5, scale = 1.00f, outOff = 0.018f), 0xFFFFE0E0.toInt())
        }
    }

    /** Glossy opaque dark smoked ("enfume") glazing covering windshield, rear hatch & side windows. */
    private fun addSmokedGreenhouseGlass(c: CarMeshCollector, glassSmoke: Int, rubberDark: Int) {
        val xsNorm = floatArrayOf(-1f, -0.72f, -0.40f, 0f, 0.40f, 0.72f, 1f)
        val inset = 0.028f

        // Curved front smoked windshield
        val frontGrid = ArrayList<List<FloatArray>>(5)
        for (ri in 0..4) {
            val t = ri / 4f
            val zBase = Z_FRONT_BOT + (Z_FRONT_TOP - Z_FRONT_BOT) * t - 0.010f
            val yBase = Y_FRONT_BOT + (Y_FRONT_TOP - Y_FRONT_BOT) * t - 0.006f * (1f - t)
            val wBase = (W_FRONT_BOT + (W_FRONT_TOP - W_FRONT_BOT) * t) - inset
            frontGrid.add(
                xsNorm.map { xn ->
                    val bow = 1f - xn * xn
                    floatArrayOf(xn * wBase, yBase + ROOF_CROWN_Y * 0.42f * bow * t, zBase + WS_CROWN_Z * bow)
                }
            )
        }
        c.addOpaqueGlass(MeshBuilder.createSmoothGrid(frontGrid, outX = 0f, outY = 0.62f, outZ = 0.78f), glassSmoke)

        // Curved rear hatch smoked glass matching hatch edge cleanly
        fun rearGlassZ(t: Float, xn: Float): Float {
            val ax = abs(xn).coerceIn(0f, 1f)
            val zCenter = Z_REAR_BOT + (Z_REAR_TOP - Z_REAR_BOT) * t + 0.014f - RG_CROWN_Z
            val pullBot = (Z_REAR_ARCH_EDGE - zCenter).coerceAtLeast(RG_CROWN_Z)
            val pullTop = RG_CROWN_Z + 0.020f
            val pull = pullBot + (pullTop - pullBot) * t
            return zCenter + pull * ax.pow(2.2f)
        }

        val rearGrid = ArrayList<List<FloatArray>>(5)
        for (ri in 0..4) {
            val t = ri / 4f
            val yBase = Y_REAR_BOT + (Y_REAR_TOP - Y_REAR_BOT) * t - 0.006f * (1f - t)
            val wBase = (W_REAR_BOT + (W_REAR_TOP - W_REAR_BOT) * t) - inset - 0.024f
            rearGrid.add(
                xsNorm.map { xn ->
                    val bow = 1f - xn * xn
                    floatArrayOf(xn * wBase, yBase + ROOF_CROWN_Y * 0.36f * bow * t, rearGlassZ(t, xn))
                }
            )
        }
        c.addOpaqueGlass(MeshBuilder.createSmoothGrid(rearGrid, outX = 0f, outY = 0.56f, outZ = -0.82f), glassSmoke)

        val botGasketW = W_REAR_BOT - inset - 0.020f
        c.addTrim(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xsNorm.map { xn -> floatArrayOf(xn * botGasketW, Y_REAR_BOT - 0.008f, rearGlassZ(0f, xn) - 0.004f) },
                    xsNorm.map { xn -> floatArrayOf(xn * botGasketW, Y_REAR_BOT + 0.014f, rearGlassZ(0f, xn) - 0.003f) }
                ),
                outX = 0f, outY = 0.25f, outZ = -1f
            ),
            rubberDark
        )
        val topGasketW = W_REAR_TOP - inset - 0.020f
        c.addTrim(
            MeshBuilder.createSmoothGrid(
                listOf(
                    xsNorm.map { xn ->
                        val bow = 1f - xn * xn
                        floatArrayOf(xn * topGasketW, Y_REAR_TOP - 0.018f + ROOF_CROWN_Y * 0.36f * bow, rearGlassZ(1f, xn) - 0.003f)
                    },
                    xsNorm.map { xn ->
                        val bow = 1f - xn * xn
                        floatArrayOf(xn * topGasketW, Y_REAR_TOP + 0.004f + ROOF_CROWN_Y * 0.36f * bow, rearGlassZ(1f, xn) - 0.004f)
                    }
                ),
                outX = 0f, outY = 0.30f, outZ = -1f
            ),
            rubberDark
        )

        // Sweeping side smoked windows (front door + rounded rear quarter)
        val zSideTopRear = rearGlassZ(1f, 1f) + 0.03f
        val sideZs = listOf(-1.42f, -1.24f, -1.02f, -0.70f, -0.34f, -0.04f, 0.14f, 0.42f, 0.66f)
        for (side in floatArrayOf(-1f, 1f)) {
            val sGrid = ArrayList<List<FloatArray>>(4)
            for (row in 0..3) {
                val fy = row / 3f
                val pts = sideZs.map { z ->
                    val yBot = beltYAtZ(z)
                    val wBot = beltWAtZ(z) - inset
                    val (yTop, wTop) = when {
                        z > Z_FRONT_TOP -> {
                            val u = clamp01((z - Z_FRONT_TOP) / max(0.01f, Z_FRONT_BOT - Z_FRONT_TOP))
                            (Y_FRONT_TOP + (Y_FRONT_BOT - Y_FRONT_TOP) * u) to
                                ((W_FRONT_TOP + (W_FRONT_BOT - W_FRONT_TOP) * u) - inset)
                        }
                        z < zSideTopRear -> {
                            val u = clamp01((zSideTopRear - z) / max(0.01f, zSideTopRear - (-1.42f)))
                            (Y_REAR_TOP + (Y_REAR_BOT - Y_REAR_TOP) * u) to
                                ((W_REAR_TOP + (W_REAR_BOT - W_REAR_TOP) * u) - inset)
                        }
                        else -> roofEdgeYAtZ(z) to (roofWAtZ(z) - inset)
                    }
                    val y = yBot + (yTop - yBot) * fy - 0.008f * fy
                    val w = wBot + (wTop - wBot) * fy
                    floatArrayOf(side * w, y, z)
                }
                sGrid.add(pts)
            }
            c.addOpaqueGlass(MeshBuilder.createSmoothGrid(sGrid, outX = side, outY = 0.25f, outZ = 0f), glassSmoke)
        }
    }

    private fun addRoofAndPillars(
        c: CarMeshCollector,
        roofCol: Int,
        darkTrim: Int,
        rubberDark: Int
    ) {
        fun rearGlassZ(t: Float, xn: Float): Float {
            val ax = abs(xn).coerceIn(0f, 1f)
            val zCenter = Z_REAR_BOT + (Z_REAR_TOP - Z_REAR_BOT) * t + 0.014f - RG_CROWN_Z
            val pullBot = (Z_REAR_ARCH_EDGE - zCenter).coerceAtLeast(RG_CROWN_Z)
            val pullTop = RG_CROWN_Z + 0.020f
            val pull = pullBot + (pullTop - pullBot) * t
            return zCenter + pull * ax.pow(2.2f)
        }

        val xsNorm = floatArrayOf(-1f, -0.70f, -0.35f, 0f, 0.35f, 0.70f, 1f)
        val zRoofRearCenter = rearGlassZ(1f, 0f) - 0.004f
        val zRoofRearSide = rearGlassZ(1f, 1f) + 0.012f
        val roofZs = floatArrayOf(Z_REAR_TOP, -0.90f, -0.64f, Z_MID_ROOF, -0.14f, Z_FRONT_TOP + 0.020f)
        val roofGrid = roofZs.mapIndexed { ri, z ->
            val w = roofWAtZ(z) + 0.004f
            val yEdge = roofEdgeYAtZ(z) + 0.010f
            xsNorm.map { xn ->
                val crown = (1f - xn * xn) * ROOF_CROWN_Y
                val zAdj = if (ri == 0) {
                    val ax = abs(xn)
                    zRoofRearCenter + (zRoofRearSide - zRoofRearCenter) * ax.pow(2.2f)
                } else z
                floatArrayOf(xn * w, yEdge + crown, zAdj)
            }
        }
        c.addBody(MeshBuilder.createSmoothGrid(roofGrid, outX = 0f, outY = 1f, outZ = 0f), roofCol)

        // Bold rounded front roof header brow
        val frontRimGrid = listOf(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_FRONT_TOP + 0.006f), Y_FRONT_TOP + 0.010f + bow * ROOF_CROWN_Y, Z_FRONT_TOP + 0.020f + WS_CROWN_Z * 0.72f * bow)
            },
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_FRONT_TOP + 0.002f), Y_FRONT_TOP - 0.024f + bow * ROOF_CROWN_Y, Z_FRONT_TOP + 0.010f + WS_CROWN_Z * 0.72f * bow)
            }
        )
        c.addBody(MeshBuilder.createSmoothGrid(frontRimGrid, outX = 0f, outY = 0.25f, outZ = 1f), roofCol)

        // Rounded rear hatch roof header curving into slim C-pillars
        val rearRimGrid = listOf(
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_REAR_TOP - 0.002f), Y_REAR_TOP + 0.010f + bow * ROOF_CROWN_Y, rearGlassZ(1f, xn) - 0.006f)
            },
            xsNorm.map { xn ->
                val bow = 1f - xn * xn
                floatArrayOf(xn * (W_REAR_TOP - 0.006f), Y_REAR_TOP - 0.020f + bow * ROOF_CROWN_Y, rearGlassZ(1f, xn) - 0.002f)
            }
        )
        c.addBody(MeshBuilder.createSmoothGrid(rearRimGrid, outX = 0f, outY = 0.25f, outZ = -1f), roofCol)

        for (side in floatArrayOf(-1f, 1f)) {
            fun addPillarQuad(
                zB1: Float, yB1: Float, wB1: Float,
                zB2: Float, yB2: Float, wB2: Float,
                zT1: Float, yT1: Float, wT1: Float,
                zT2: Float, yT2: Float, wT2: Float,
                col: Int,
                outX: Float = side,
                outZ: Float = 0f,
                depthOut: Float = 0.012f
            ) {
                val pGrid = listOf(
                    listOf(
                        floatArrayOf(side * (wB1 + depthOut), yB1, zB1),
                        floatArrayOf(side * (wB2 + depthOut), yB2, zB2)
                    ),
                    listOf(
                        floatArrayOf(side * (wT1 + depthOut), yT1, zT1),
                        floatArrayOf(side * (wT2 + depthOut), yT2, zT2)
                    )
                )
                c.addBody(
                    MeshBuilder.createSmoothGrid(
                        if (side > 0f) pGrid else pGrid.map { it.reversed() },
                        outX = outX, outY = 0.22f, outZ = outZ
                    ),
                    col
                )
            }

            // A-pillar outer cheek + front windshield frame face
            val aBot = Z_FRONT_BOT + 0.012f
            val aTop = Z_FRONT_TOP + 0.020f
            addPillarQuad(
                aBot - 0.062f, Y_FRONT_BOT - 0.010f, W_FRONT_BOT - 0.010f,
                aBot + 0.020f, Y_FRONT_BOT - 0.010f, W_FRONT_BOT - 0.018f,
                aTop - 0.056f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP + 0.002f,
                aTop + 0.016f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP - 0.006f,
                roofCol, outX = side, outZ = 0.25f, depthOut = 0.012f
            )
            addPillarQuad(
                aBot + 0.020f, Y_FRONT_BOT - 0.010f, W_FRONT_BOT - 0.010f,
                aBot + 0.020f, Y_FRONT_BOT - 0.010f, W_FRONT_BOT - 0.080f,
                aTop + 0.016f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP + 0.002f,
                aTop + 0.016f, Y_FRONT_TOP + 0.008f, W_FRONT_TOP - 0.066f,
                roofCol, outX = side * 0.22f, outZ = 0.94f, depthOut = 0.006f
            )

            // Slim dark B-pillar dividing front door window & rounded rear quarter glass
            val bZ = -0.34f
            val bGrid = listOf(
                listOf(
                    floatArrayOf(side * (beltWAtZ(bZ - 0.036f) - 0.004f), beltYAtZ(bZ - 0.036f) - 0.004f, bZ - 0.036f),
                    floatArrayOf(side * (beltWAtZ(bZ + 0.034f) - 0.004f), beltYAtZ(bZ + 0.034f) - 0.004f, bZ + 0.034f)
                ),
                listOf(
                    floatArrayOf(side * (roofWAtZ(bZ - 0.030f) + 0.002f), roofEdgeYAtZ(bZ - 0.030f) + 0.006f, bZ - 0.030f),
                    floatArrayOf(side * (roofWAtZ(bZ + 0.028f) + 0.002f), roofEdgeYAtZ(bZ + 0.028f) + 0.006f, bZ + 0.028f)
                )
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) bGrid else bGrid.map { it.reversed() }, outX = side, outY = 0.2f, outZ = 0f),
                darkTrim
            )

            // Single continuous, slim, rounded wrap-around C-pillar hugging the rear glass & hatch corner
            val cRows = (0..5).map { ri ->
                val t = ri / 5f
                val y = (Y_REAR_BOT - 0.008f) + (Y_REAR_TOP + 0.010f - (Y_REAR_BOT - 0.008f)) * t
                val wGlass = (W_REAR_BOT + (W_REAR_TOP - W_REAR_BOT) * t) - 0.052f
                val zGlass = rearGlassZ(t, 1f)
                val wOuter = (W_REAR_BOT + (W_REAR_TOP - W_REAR_BOT) * t) - 0.004f
                val zOuter = zGlass + 0.018f * (1f - 0.25f * t)
                val span = 0.18f + (0.11f - 0.18f) * t
                val zFront = zOuter + span
                val wFrontBase = beltWAtZ(zFront) + (roofWAtZ(zFront) - beltWAtZ(zFront)) * t
                val wFront = (wFrontBase - 0.004f).coerceAtLeast(wOuter - 0.006f)

                val p0 = floatArrayOf(side * (wGlass - 0.002f), y, zGlass - 0.003f)
                val p1 = floatArrayOf(side * (wGlass + (wOuter - wGlass) * 0.54f), y, zGlass + 0.001f)
                val p2 = floatArrayOf(side * wOuter, y, zOuter)
                val p3 = floatArrayOf(side * wFront, y, zFront)
                if (side > 0f) listOf(p3, p2, p1, p0) else listOf(p0, p1, p2, p3)
            }
            c.addBody(
                MeshBuilder.createSmoothGrid(cRows, outX = side * 0.58f, outY = 0.22f, outZ = -0.78f),
                roofCol
            )

            // Crisp dark rubber side window sill trim strip
            val sillZs = listOf(-1.38f, -0.84f, -0.34f, 0.18f, 0.66f)
            val sillGrid = listOf(
                sillZs.map { z -> floatArrayOf(side * (beltWAtZ(z) + 0.001f), beltYAtZ(z) - 0.016f, z) },
                sillZs.map { z -> floatArrayOf(side * (beltWAtZ(z) - 0.010f), beltYAtZ(z) + 0.012f, z) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) sillGrid else sillGrid.map { it.reversed() }, outX = side, outY = 0.3f, outZ = 0f),
                rubberDark
            )

            // Subtle dark roof edge rain channel
            val railStart = zRoofRearSide + 0.02f
            val railZs = listOf(railStart, -0.80f, Z_MID_ROOF, -0.10f, Z_FRONT_TOP - 0.02f)
            val railGrid = listOf(
                railZs.map { z -> floatArrayOf(side * (roofWAtZ(z) + 0.002f), roofEdgeYAtZ(z) + 0.004f, z) },
                railZs.map { z -> floatArrayOf(side * (roofWAtZ(z) + 0.008f), roofEdgeYAtZ(z) + 0.014f, z) }
            )
            c.addTrim(
                MeshBuilder.createSmoothGrid(if (side > 0f) railGrid else railGrid.map { it.reversed() }, outX = side, outY = 0.6f, outZ = 0f),
                rubberDark
            )
        }
    }
}
