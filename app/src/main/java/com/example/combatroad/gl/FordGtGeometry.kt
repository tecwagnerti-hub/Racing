package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.FordGtSkin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-fidelity 2017 Ford GT ported faithfully from the APEX // GARAGE FordGt2017Builder
 * using ApexMeshBuilder flat-faceted procedural geometry:
 * - 15-station pinched teardrop fuselage with separate muscular rear fender haunch pods
 * - Real hollow flying buttresses bridging roof to flared rear haunches
 * - Continuous twin racing stripes (nose → hood → roof → active dual-pylon wing)
 * - Deep sculpted hood air-exit tunnels with fairing lips & louver dividers
 * - Teardrop stacked 3-blade LED headlights & opaque glossy teardrop canopy
 * - 16-segment hollow circular ring LED taillights, twin high center exhausts & 4-fin diffuser
 */
object FordGtGeometry {

    private const val FRONT_AXLE_Z = 1.355f
    private const val REAR_AXLE_Z = -1.355f
    private const val WHEEL_RADIUS = 0.36f
    private const val WHEEL_WIDTH = 0.30f
    private const val REAR_WHEEL_WIDTH = 0.36f
    private const val WHEEL_TRACK_X = 0.98f

    private data class Station(
        val z: Float,
        val bottomY: Float,
        val hwBottom: Float,
        val sillY: Float,
        val hwSill: Float,
        val midY: Float,
        val hwMid: Float,
        val fenderY: Float,
        val hwFender: Float,
        val hoodEdgeY: Float,
        val hwHood: Float,
        val centerY: Float
    )

    @Suppress("UNUSED_PARAMETER")
    fun assembleFordGt(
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
        val skin = Catalog.getFordGtSkin(spec)
        val mb = ApexMeshBuilder()
        val paint = ApexColor4.fromArgb(spec.primaryHex)
        val paintMat = ApexVertexMaterial(
            metallic = 0.48f,
            roughness = 0.22f,
            emissive = 0f,
            clearCoat = 1.0f
        )
        val stripeHex: Int = when (skin) {
            FordGtSkin.MK2_GULF_1, FordGtSkin.GT06_GULF_01, FordGtSkin.GT21_HERITAGE_98 -> spec.secondaryHex
            FordGtSkin.MK2_WHITE_66 -> 0xFF1D4ED8.toInt()
            FordGtSkin.GT05_MARK4_RED -> 0xFFF8FAFC.toInt()
            FordGtSkin.MK2_YELLOW_8, FordGtSkin.MK1_CRIMSON_66, FordGtSkin.GT21_MIDNIGHT_21 -> 0xFF0E1117.toInt()
        }
        val stripeCol = ApexColor4.fromArgb(stripeHex)
        val stripeMat = ApexVertexMaterial(metallic = 0.35f, roughness = 0.16f, emissive = 0f, clearCoat = 1.0f)
        val carbon = ApexColor4.fromHex(0x161A21)
        val darkTrim = ApexColor4.fromHex(0x0B0E14)
        val chrome = ApexColor4.fromHex(0xC6D0DB)
        val titanium = ApexColor4.fromHex(0x5B6675)
        val glassCol = ApexColor4.fromHex(0x090D14, 1.0f)
        val glassMat = ApexVertexMaterial(metallic = 0.52f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)
        val ledWhite = ApexColor4.fromHex(0xF6FBFF)
        val tailRed = ApexColor4.fromHex(0xFF1F30)

        val zFront = FRONT_AXLE_Z
        val zRear = REAR_AXLE_Z
        val rWheel = WHEEL_RADIUS
        val trackX = WHEEL_TRACK_X

        // 1. Sculpted 15-station teardrop fuselage (dramatically pinched rear waist for flying buttresses)
        val stations = listOf(
            Station(2.36f, 0.15f, 0.50f, 0.21f, 0.64f, 0.27f, 0.72f, 0.34f, 0.72f, 0.38f, 0.52f, 0.38f),
            Station(2.20f, 0.14f, 0.72f, 0.23f, 0.84f, 0.32f, 0.91f, 0.45f, 0.90f, 0.46f, 0.64f, 0.43f),
            Station(1.90f, 0.14f, 0.84f, 0.29f, 0.96f, 0.43f, 1.00f, 0.60f, 0.96f, 0.56f, 0.65f, 0.52f),
            Station(1.58f, 0.15f, 0.84f, 0.38f, 0.97f, 0.54f, 1.03f, 0.69f, 0.99f, 0.64f, 0.66f, 0.59f),
            Station(zFront, 0.15f, 0.76f, 0.45f, 0.92f, 0.59f, 1.04f, 0.72f, 1.00f, 0.67f, 0.67f, 0.63f),
            Station(1.02f, 0.14f, 0.86f, 0.32f, 0.95f, 0.47f, 1.00f, 0.71f, 0.96f, 0.70f, 0.66f, 0.69f),
            Station(0.64f, 0.13f, 0.88f, 0.24f, 0.92f, 0.39f, 0.92f, 0.69f, 0.88f, 0.72f, 0.64f, 0.72f),
            Station(0.16f, 0.13f, 0.86f, 0.24f, 0.88f, 0.39f, 0.86f, 0.68f, 0.82f, 0.73f, 0.60f, 0.73f),
            Station(-0.34f, 0.14f, 0.74f, 0.25f, 0.75f, 0.40f, 0.72f, 0.68f, 0.68f, 0.74f, 0.52f, 0.74f),
            Station(-0.84f, 0.15f, 0.66f, 0.28f, 0.68f, 0.44f, 0.66f, 0.70f, 0.62f, 0.76f, 0.50f, 0.76f),
            Station(-1.26f, 0.16f, 0.68f, 0.33f, 0.72f, 0.48f, 0.72f, 0.72f, 0.70f, 0.75f, 0.54f, 0.75f),
            Station(-1.68f, 0.18f, 0.78f, 0.32f, 0.88f, 0.47f, 0.94f, 0.72f, 0.94f, 0.74f, 0.62f, 0.73f),
            Station(-2.00f, 0.22f, 0.76f, 0.33f, 0.88f, 0.46f, 0.93f, 0.68f, 0.91f, 0.72f, 0.60f, 0.71f),
            Station(-2.22f, 0.27f, 0.70f, 0.37f, 0.82f, 0.48f, 0.86f, 0.65f, 0.83f, 0.69f, 0.55f, 0.68f),
            Station(-2.34f, 0.32f, 0.62f, 0.40f, 0.72f, 0.49f, 0.75f, 0.62f, 0.73f, 0.66f, 0.49f, 0.66f)
        )

        val rings = stations.map { st ->
            listOf(
                ApexVec3(0f, st.bottomY, st.z),
                ApexVec3(st.hwBottom, st.bottomY, st.z),
                ApexVec3(st.hwSill, st.sillY, st.z),
                ApexVec3(st.hwMid, st.midY, st.z),
                ApexVec3(st.hwFender, st.fenderY, st.z),
                ApexVec3(st.hwHood, st.hoodEdgeY, st.z),
                ApexVec3(st.hwHood * 0.42f, st.centerY + 0.008f, st.z),
                ApexVec3(0f, st.centerY, st.z),
                ApexVec3(-st.hwHood * 0.42f, st.centerY + 0.008f, st.z),
                ApexVec3(-st.hwHood, st.hoodEdgeY, st.z),
                ApexVec3(-st.hwFender, st.fenderY, st.z),
                ApexVec3(-st.hwMid, st.midY, st.z),
                ApexVec3(-st.hwSill, st.sillY, st.z),
                ApexVec3(-st.hwBottom, st.bottomY, st.z)
            )
        }

        mb.addLoft(
            rings = rings,
            color = paint,
            material = paintMat,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { rIdx, segIdx ->
                when {
                    segIdx == 0 || segIdx == 13 -> darkTrim
                    segIdx == 1 || segIdx == 12 -> darkTrim
                    rIdx == 0 && segIdx in 2..11 -> darkTrim
                    rIdx == rings.size - 2 && segIdx in 2..11 -> darkTrim
                    else -> paint
                }
            }
        )

        // 2. Muscular rear fender haunch pods (separate from pinched cabin for real air tunnels)
        for (sign in listOf(-1f, 1f)) {
            val haunchStations = listOf(
                Triple(-0.66f, 0.80f, 0.14f),
                Triple(-0.98f, 0.96f, 0.19f),
                Triple(zRear, 1.01f, 0.21f),
                Triple(-1.72f, 0.94f, 0.20f),
                Triple(-2.08f, 0.84f, 0.16f)
            )
            val hRings = haunchStations.mapIndexed { idx, (z, outerX, widthX) ->
                val inX = outerX - widthX
                val yBot = when (idx) {
                    0 -> 0.24f
                    2 -> 0.48f
                    else -> 0.22f
                }
                val yMid = if (idx == 2) 0.68f else 0.56f
                val yTop = when (idx) {
                    0 -> 0.68f
                    1 -> 0.77f
                    2 -> 0.79f
                    3 -> 0.76f
                    else -> 0.70f
                }
                if (sign > 0f) {
                    listOf(
                        ApexVec3(inX, yBot, z),
                        ApexVec3(outerX, yBot + 0.04f, z),
                        ApexVec3(outerX + 0.03f, yMid, z),
                        ApexVec3(outerX - 0.04f, yTop, z),
                        ApexVec3(inX - 0.02f, yTop - 0.02f, z)
                    )
                } else {
                    listOf(
                        ApexVec3(-inX, yBot, z),
                        ApexVec3(-inX + 0.02f, yTop - 0.02f, z),
                        ApexVec3(-outerX + 0.04f, yTop, z),
                        ApexVec3(-outerX - 0.03f, yMid, z),
                        ApexVec3(-outerX, yBot + 0.04f, z)
                    )
                }
            }
            mb.addLoft(hRings, paint, paintMat, closedRing = true, capStart = true, capEnd = true)

            mb.addExtrudedYZ(
                polygonYZ = listOf(0.26f to -0.66f, 0.65f to -0.66f, 0.62f to -0.82f, 0.24f to -0.80f),
                x0 = sign * 0.64f, x1 = sign * 0.78f,
                color = darkTrim, material = ApexVertexMaterial.DARK_PLASTIC
            )
        }

        // 3. Smooth 18-segment flared wheel arches
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX - 0.01f), rWheel, zFront, rWheel + 0.022f, rWheel + 0.072f, 0.11f, 18, paint.brighten(1.04f), paintMat)
            mb.addWheelArchFlare(sign * (trackX + 0.01f), rWheel, zRear, rWheel + 0.022f, rWheel + 0.078f, 0.13f, 18, paint.brighten(1.04f), paintMat)
        }

        // 4. Continuous twin racing stripes (nose → hood → roof → rear deck)
        val stripeOffsetInner = 0.032f
        val stripeOffsetOuter = 0.155f
        for (sign in listOf(-1f, 1f)) {
            val lo = minOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            val hi = maxOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            for (i in 0..4) {
                val a = stations[i]
                val b = stations[i + 1]
                mb.addQuad(
                    ApexVec3(lo, a.centerY + 0.014f, a.z),
                    ApexVec3(hi, a.centerY + 0.014f, a.z),
                    ApexVec3(hi, b.centerY + 0.014f, b.z),
                    ApexVec3(lo, b.centerY + 0.014f, b.z),
                    stripeCol, stripeMat
                )
            }
            for (i in 8..13) {
                val a = stations[i]
                val b = stations[i + 1]
                mb.addQuad(
                    ApexVec3(lo, a.centerY + 0.012f, a.z),
                    ApexVec3(hi, a.centerY + 0.012f, a.z),
                    ApexVec3(hi, b.centerY + 0.012f, b.z),
                    ApexVec3(lo, b.centerY + 0.012f, b.z),
                    stripeCol, stripeMat
                )
            }
        }
        // Iconic blue oval nose badge tucked between twin stripes
        mb.addChamferedPrism(ApexVec3(0f, 0.415f, 2.31f), 0.048f, 0.010f, 0.022f, 0.004f, ApexColor4.fromHex(0x0B3C7A), ApexVertexMaterial.CHROME, rotX = 0.25f)

        // 5. Twin deep sculpted hood air-exit tunnels
        for (sign in listOf(-1f, 1f)) {
            mb.addQuad(
                ApexVec3(sign * 0.19f, 0.582f, 1.72f),
                ApexVec3(sign * 0.45f, 0.602f, 1.74f),
                ApexVec3(sign * 0.47f, 0.654f, 1.44f),
                ApexVec3(sign * 0.20f, 0.642f, 1.42f),
                darkTrim, ApexVertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 0.33f, 0.658f, 1.38f),
                0.145f, 0.018f, 0.10f, 0.009f,
                paint.brighten(1.03f), paintMat, taperTopX = 0.85f, rotX = 0.18f
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 0.32f, 0.625f, 1.58f),
                0.115f, 0.008f, 0.024f, 0.003f,
                carbon, ApexVertexMaterial.CARBON_FIBER, rotX = 0.22f
            )
        }

        // 6. Flush front carbon chin & outer intake cheeks
        mb.addChamferedPrism(
            ApexVec3(0f, 0.135f, 2.24f),
            0.78f, 0.016f, 0.12f, 0.010f,
            carbon, ApexVertexMaterial.CARBON_FIBER, taperTopX = 0.96f
        )
        for (sign in listOf(-1f, 1f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.14f to 2.31f, 0.36f to 2.22f, 0.36f to 2.04f, 0.14f to 2.02f),
                x0 = sign * 0.72f, x1 = sign * 0.80f,
                color = carbon, material = ApexVertexMaterial.CARBON_FIBER, bevelScale = 0.85f
            )
        }

        // 7. Dark opaque teardrop greenhouse canopy + painted roof + continuous stripes
        val canopyStations = listOf(
            Triple(0.98f, 0.68f, 0.63f),
            Triple(0.68f, 0.89f, 0.57f),
            Triple(0.36f, 1.055f, 0.52f),
            Triple(0.08f, 1.105f, 0.49f),
            Triple(-0.28f, 1.10f, 0.48f),
            Triple(-0.66f, 1.01f, 0.46f),
            Triple(-1.12f, 0.88f, 0.43f),
            Triple(-1.58f, 0.76f, 0.38f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = when (idx) {
                0, canopyStations.lastIndex -> yTop - 0.02f
                else -> (yTop - 0.35f).coerceAtLeast(0.70f)
            }
            val bw = hw + if (idx in 1..5) 0.14f else 0.08f
            listOf(
                ApexVec3(bw, yBase, z),
                ApexVec3(hw * 0.96f, yTop - 0.05f, z),
                ApexVec3(hw * 0.50f, yTop + 0.01f, z),
                ApexVec3(0f, yTop + 0.025f, z),
                ApexVec3(-hw * 0.50f, yTop + 0.01f, z),
                ApexVec3(-hw * 0.96f, yTop - 0.05f, z),
                ApexVec3(-bw, yBase, z)
            )
        }
        mb.addLoft(
            rings = cRings,
            color = glassCol,
            material = glassMat,
            closedRing = false,
            capStart = false,
            capEnd = false,
            ringColorFn = { rIdx, segIdx ->
                if (rIdx in 2..4 && segIdx in 1..4) paint else glassCol
            }
        )
        for (sign in listOf(-1f, 1f)) {
            val lo = minOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            val hi = maxOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            for (rIdx in 2..4) {
                val (z0, y0, _) = canopyStations[rIdx]
                val (z1, y1, _) = canopyStations[rIdx + 1]
                mb.addQuad(
                    ApexVec3(lo, y0 + 0.032f, z0),
                    ApexVec3(hi, y0 + 0.032f, z0),
                    ApexVec3(hi, y1 + 0.032f, z1),
                    ApexVec3(lo, y1 + 0.032f, z1),
                    stripeCol, stripeMat
                )
            }
        }
        for (sign in listOf(-1f, 1f)) {
            mb.addStrut(
                ApexVec3(sign * 0.72f, 0.69f, 0.96f),
                ApexVec3(sign * 0.52f, 1.05f, 0.36f),
                radius = 0.025f, sides = 6, color = paint, material = paintMat
            )
            mb.addStrut(
                ApexVec3(sign * 0.52f, 1.05f, 0.36f),
                ApexVec3(sign * 0.48f, 1.09f, -0.28f),
                radius = 0.024f, sides = 6, color = paint, material = paintMat
            )
        }
        mb.addStrut(ApexVec3(0.08f, 0.71f, 0.95f), ApexVec3(-0.18f, 0.86f, 0.72f), 0.010f, 4, darkTrim, ApexVertexMaterial.DARK_PLASTIC)

        // 8. Real hollow flying buttresses bridging roof to rear fenders + stalked mirrors
        for (sign in listOf(-1f, 1f)) {
            val buttressStations = listOf(
                Pair(ApexVec3(sign * 0.46f, 1.07f, -0.26f), ApexVec3(sign * 0.57f, 1.01f, -0.26f)),
                Pair(ApexVec3(sign * 0.58f, 0.99f, -0.58f), ApexVec3(sign * 0.74f, 0.91f, -0.58f)),
                Pair(ApexVec3(sign * 0.70f, 0.88f, -0.94f), ApexVec3(sign * 0.89f, 0.80f, -0.94f)),
                Pair(ApexVec3(sign * 0.74f, 0.78f, -1.28f), ApexVec3(sign * 0.95f, 0.72f, -1.28f))
            )
            val bRings = buttressStations.map { (inP, outP) ->
                val thick = 0.055f
                if (sign > 0f) {
                    listOf(
                        inP - ApexVec3(0f, thick, 0f),
                        outP - ApexVec3(0f, thick, 0f),
                        outP + ApexVec3(0f, thick * 0.55f, 0f),
                        inP + ApexVec3(0f, thick * 0.65f, 0f)
                    )
                } else {
                    listOf(
                        inP - ApexVec3(0f, thick, 0f),
                        inP + ApexVec3(0f, thick * 0.65f, 0f),
                        outP + ApexVec3(0f, thick * 0.55f, 0f),
                        outP - ApexVec3(0f, thick, 0f)
                    )
                }
            }
            mb.addLoft(bRings, paint, paintMat, closedRing = true, capStart = true, capEnd = true)

            mb.addStrut(
                ApexVec3(sign * 0.82f, 0.70f, 0.56f),
                ApexVec3(sign * 1.02f, 0.83f, 0.48f),
                radius = 0.015f, sides = 5, color = darkTrim, material = ApexVertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 1.06f, 0.84f, 0.47f),
                0.088f, 0.036f, 0.055f, 0.018f,
                paint, paintMat, taperTopX = 0.82f, taperTopZ = 0.76f
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 1.06f, 0.84f, 0.42f),
                0.068f, 0.025f, 0.008f, 0.003f,
                chrome, ApexVertexMaterial.CHROME
            )
        }

        // 9. Teardrop stacked 3-blade LED headlights
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(
                ApexVec3(sign * 0.69f, 0.545f, 1.94f),
                0.145f, 0.038f, 0.21f, 0.018f,
                darkTrim, ApexVertexMaterial.DARK_PLASTIC, rotX = 0.34f, rotY = sign * -0.18f
            )
            for (s in 0..2) {
                mb.addChamferedPrism(
                    ApexVec3(sign * 0.69f, 0.515f + s * 0.036f, 2.02f - s * 0.08f),
                    0.092f, 0.012f, 0.034f, 0.005f,
                    ledWhite, ApexVertexMaterial.EMISSIVE_STRONG, rotX = 0.34f, rotY = sign * -0.18f
                )
            }
        }

        // 10. 16-segment hollow circular ring LED taillights & twin high center exhausts
        for (sign in listOf(-1f, 1f)) {
            val centerTL = ApexVec3(sign * 0.54f, 0.60f, -2.356f)
            val segs = 16
            val rIn = 0.062f
            val rOut = 0.094f
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
                mb.addQuad(
                    centerTL + ApexVec3(cos(a0) * rIn, sin(a0) * rIn, 0f),
                    centerTL + ApexVec3(cos(a1) * rIn, sin(a1) * rIn, 0f),
                    centerTL + ApexVec3(cos(a1) * rOut, sin(a1) * rOut, 0f),
                    centerTL + ApexVec3(cos(a0) * rOut, sin(a0) * rOut, 0f),
                    tailRed, ApexVertexMaterial.EMISSIVE_STRONG
                )
                mb.addTri(
                    centerTL + ApexVec3(0f, 0f, 0.004f),
                    centerTL + ApexVec3(cos(a1) * rIn, sin(a1) * rIn, 0.004f),
                    centerTL + ApexVec3(cos(a0) * rIn, sin(a0) * rIn, 0.004f),
                    darkTrim, ApexVertexMaterial.DARK_PLASTIC
                )
            }
        }
        mb.addPipeZ(ApexVec3(-0.11f, 0.56f, -2.28f), 0.052f, 0.070f, 0.24f, 16, titanium, darkTrim, ApexVertexMaterial.CHROME, -0.01f)
        mb.addPipeZ(ApexVec3(0.11f, 0.56f, -2.28f), 0.052f, 0.070f, 0.24f, 16, titanium, darkTrim, ApexVertexMaterial.CHROME, -0.01f)

        // Tucked 4-fin rear diffuser
        mb.addChamferedPrism(ApexVec3(0f, 0.27f, -2.26f), 0.62f, 0.06f, 0.14f, 0.018f, carbon, ApexVertexMaterial.CARBON_FIBER, rotX = 0.18f)
        for (fx in listOf(-0.46f, -0.18f, 0.18f, 0.46f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.18f to -2.38f, 0.34f to -2.34f, 0.34f to -2.14f, 0.18f to -2.14f),
                x0 = fx - 0.012f, x1 = fx + 0.012f,
                color = darkTrim, material = ApexVertexMaterial.CARBON_FIBER
            )
        }

        // 11. Active painted dual-pylon rear wing with continuous stripes
        val wy = 0.99f
        val wz = -2.14f
        mb.addChamferedPrism(
            ApexVec3(0f, wy, wz), 0.78f, 0.020f, 0.145f, 0.010f,
            paint, paintMat, taperTopX = 0.97f, taperTopZ = 0.85f, rotX = -0.10f
        )
        for (sign in listOf(-1f, 1f)) {
            val lo = minOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            val hi = maxOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            mb.addQuad(
                ApexVec3(lo, wy + 0.023f, wz + 0.13f),
                ApexVec3(hi, wy + 0.023f, wz + 0.13f),
                ApexVec3(hi, wy - 0.005f, wz - 0.13f),
                ApexVec3(lo, wy - 0.005f, wz - 0.13f),
                stripeCol, stripeMat
            )
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.68f to -2.02f, wy to -2.08f, wy to -2.20f, 0.68f to -2.14f),
                x0 = sign * 0.24f - 0.016f, x1 = sign * 0.24f + 0.016f,
                color = darkTrim, material = ApexVertexMaterial.DARK_PLASTIC
            )
        }

        mb.flushToCombatRoad(bodyParts, trimParts, headParts, tailParts, chromeParts, glassParts)

        val wStyle = when (skin) {
            FordGtSkin.GT05_MARK4_RED, FordGtSkin.GT06_GULF_01 -> WheelStyle.FORGED_SPOKE
            FordGtSkin.MK2_WHITE_66 -> WheelStyle.BBS_GOLD_MESH
            else -> WheelStyle.TWIN_5_MACHINED
        }

        return CarBlueprint(
            style = CarBodyStyle.FORDGT,
            wheelStyle = wStyle,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = 1.105f,
            hoodY = 0.67f,
            lengthZ = 4.70f,
            rearWheelWidth = REAR_WHEEL_WIDTH,
            disableCullFace = true
        )
    }
}
