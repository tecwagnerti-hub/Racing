package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec

/**
 * High-fidelity Lamborghini Aventador SVJ ported faithfully from the APEX // GARAGE
 * AventadorSvjBuilder using ApexMeshBuilder flat-faceted procedural geometry:
 * - 15-station razor-sharp stealth-fighter angular wedge fuselage with flared rear haunches
 * - Opaque glossy stealth canopy with painted roof panel & A-pillars
 * - Matte-black C-pillar shoulder cowls & flush angled side intakes with Italian tricolor badge
 * - Black louvered V12 engine deck cover with tiered slats & painted spine ribs
 * - Stealth angular headlights with horizontal Y-shaped DRLs
 * - Triple-chevron LED taillights, high twin titanium exhausts, red framing line & 6-fin diffuser
 * - ALA 2.0 triple-pylon rear wing with sharp carbon airfoil & angled endplates
 */
object LamborghiniVenenoGeometry {

    private const val FRONT_AXLE_Z = 1.35f
    private const val REAR_AXLE_Z = -1.35f
    private const val WHEEL_RADIUS = 0.368f
    private const val WHEEL_WIDTH = 0.32f
    private const val REAR_WHEEL_WIDTH = 0.36f
    private const val WHEEL_TRACK_X = 1.01f

    private data class Station(
        val z: Float,
        val bottomY: Float,
        val hwBottom: Float,
        val sillY: Float,
        val hwSill: Float,
        val midY: Float,
        val hwMid: Float,
        val shoulderY: Float,
        val hwShoulder: Float,
        val hoodEdgeY: Float,
        val hwHood: Float,
        val centerY: Float
    )

    @Suppress("UNUSED_PARAMETER")
    fun assembleVeneno(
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
        val mb = ApexMeshBuilder()
        val paint = ApexColor4.fromArgb(spec.primaryHex)
        val paintMat = ApexVertexMaterial(
            metallic = 0.55f,
            roughness = 0.20f,
            emissive = 0f,
            clearCoat = 1.0f
        )
        val carbon = ApexColor4.fromHex(0x161920)
        val matteBlack = ApexColor4.fromHex(0x0E1117)
        val darkTrim = ApexColor4.fromHex(0x0A0C10)
        val titanium = ApexColor4.fromHex(0x4E5766)
        val chrome = ApexColor4.fromHex(0xC6D0DB)
        val glassCol = ApexColor4.fromHex(0x0A0E14, 1.0f)
        val glassMat = ApexVertexMaterial(metallic = 0.50f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)
        val ledWhite = ApexColor4.fromHex(0xF6FBFF)
        val tailRed = ApexColor4.fromHex(0xFF1A2A)

        val zFront = FRONT_AXLE_Z
        val zRear = REAR_AXLE_Z
        val rWheel = WHEEL_RADIUS
        val trackX = WHEEL_TRACK_X

        // 1. Ultra-sharp 15-station angular wedge silhouette
        val stations = listOf(
            Station(2.40f, 0.14f, 0.56f, 0.21f, 0.72f, 0.28f, 0.80f, 0.35f, 0.79f, 0.38f, 0.60f, 0.36f),
            Station(2.22f, 0.14f, 0.78f, 0.24f, 0.90f, 0.33f, 0.96f, 0.45f, 0.94f, 0.47f, 0.70f, 0.44f),
            Station(1.92f, 0.14f, 0.88f, 0.30f, 0.98f, 0.43f, 1.02f, 0.57f, 0.99f, 0.58f, 0.72f, 0.56f),
            Station(1.60f, 0.15f, 0.86f, 0.38f, 0.98f, 0.53f, 1.05f, 0.66f, 1.02f, 0.66f, 0.73f, 0.64f),
            Station(zFront, 0.15f, 0.78f, 0.45f, 0.94f, 0.59f, 1.06f, 0.71f, 1.03f, 0.70f, 0.74f, 0.68f),
            Station(0.98f, 0.14f, 0.88f, 0.32f, 0.96f, 0.47f, 1.02f, 0.71f, 0.99f, 0.73f, 0.73f, 0.72f),
            Station(0.56f, 0.13f, 0.91f, 0.26f, 0.96f, 0.42f, 0.95f, 0.71f, 0.92f, 0.75f, 0.73f, 0.75f),
            Station(0.06f, 0.13f, 0.92f, 0.25f, 0.95f, 0.41f, 0.93f, 0.72f, 0.92f, 0.78f, 0.74f, 0.78f),
            Station(-0.46f, 0.13f, 0.94f, 0.28f, 1.00f, 0.46f, 1.04f, 0.77f, 1.03f, 0.82f, 0.77f, 0.82f),
            Station(-0.96f, 0.14f, 0.96f, 0.35f, 1.04f, 0.53f, 1.10f, 0.83f, 1.08f, 0.86f, 0.78f, 0.85f),
            Station(zRear, 0.15f, 0.82f, 0.47f, 0.96f, 0.63f, 1.11f, 0.86f, 1.09f, 0.87f, 0.77f, 0.86f),
            Station(-1.72f, 0.18f, 0.90f, 0.37f, 1.00f, 0.54f, 1.07f, 0.84f, 1.05f, 0.85f, 0.75f, 0.83f),
            Station(-2.04f, 0.22f, 0.86f, 0.34f, 0.96f, 0.49f, 1.01f, 0.79f, 0.99f, 0.81f, 0.70f, 0.79f),
            Station(-2.24f, 0.26f, 0.80f, 0.37f, 0.89f, 0.50f, 0.94f, 0.74f, 0.92f, 0.76f, 0.65f, 0.75f),
            Station(-2.36f, 0.31f, 0.72f, 0.40f, 0.80f, 0.51f, 0.84f, 0.70f, 0.83f, 0.72f, 0.60f, 0.71f)
        )

        val rings = stations.map { st ->
            listOf(
                ApexVec3(0f, st.bottomY, st.z),
                ApexVec3(st.hwBottom, st.bottomY, st.z),
                ApexVec3(st.hwSill, st.sillY, st.z),
                ApexVec3(st.hwMid, st.midY, st.z),
                ApexVec3(st.hwShoulder, st.shoulderY, st.z),
                ApexVec3(st.hwHood, st.hoodEdgeY, st.z),
                ApexVec3(st.hwHood * 0.44f, st.centerY + 0.012f, st.z),
                ApexVec3(0f, st.centerY, st.z),
                ApexVec3(-st.hwHood * 0.44f, st.centerY + 0.012f, st.z),
                ApexVec3(-st.hwHood, st.hoodEdgeY, st.z),
                ApexVec3(-st.hwShoulder, st.shoulderY, st.z),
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
                    segIdx == 1 || segIdx == 12 -> matteBlack
                    rIdx == 0 && segIdx in 2..11 -> darkTrim
                    rIdx == rings.size - 2 && segIdx in 2..11 -> darkTrim
                    rIdx in 8..12 && segIdx in 6..7 -> matteBlack
                    else -> paint
                }
            }
        )

        // 2. Smooth 18-segment flared angular wheel arches
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX - 0.01f), rWheel, zFront, rWheel + 0.022f, rWheel + 0.078f, 0.12f, 18, paint.brighten(1.04f), paintMat)
            mb.addWheelArchFlare(sign * (trackX + 0.01f), rWheel, zRear, rWheel + 0.022f, rWheel + 0.088f, 0.14f, 18, paint.brighten(1.04f), paintMat)
        }

        // 3. Flush angular front bumper intakes & Y-splitters
        for (sign in listOf(-1f, 1f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.14f to 2.34f, 0.34f to 2.26f, 0.34f to 2.08f, 0.14f to 2.06f),
                x0 = sign * 0.44f, x1 = sign * 0.50f,
                color = carbon, material = ApexVertexMaterial.CARBON_FIBER, bevelScale = 0.8f
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 0.52f, 0.145f, 2.26f),
                0.28f, 0.014f, 0.10f, 0.008f,
                carbon, ApexVertexMaterial.CARBON_FIBER, rotY = sign * -0.18f
            )
        }

        // 4. Dark opaque angular stealth wedge canopy
        val canopyStations = listOf(
            Triple(1.02f, 0.68f, 0.70f),
            Triple(0.68f, 0.89f, 0.64f),
            Triple(0.32f, 1.07f, 0.58f),
            Triple(-0.08f, 1.125f, 0.55f),
            Triple(-0.48f, 1.10f, 0.56f),
            Triple(-0.92f, 0.99f, 0.60f),
            Triple(-1.42f, 0.87f, 0.58f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = when (idx) {
                0, canopyStations.lastIndex -> yTop - 0.02f
                else -> (yTop - 0.34f).coerceAtLeast(0.72f)
            }
            val bw = hw + if (idx in 1..5) 0.16f else 0.08f
            listOf(
                ApexVec3(bw, yBase, z),
                ApexVec3(hw * 0.94f, yTop - 0.05f, z),
                ApexVec3(hw * 0.48f, yTop + 0.01f, z),
                ApexVec3(0f, yTop + 0.02f, z),
                ApexVec3(-hw * 0.48f, yTop + 0.01f, z),
                ApexVec3(-hw * 0.94f, yTop - 0.05f, z),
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

        // A-pillars, matte-black C-pillar cowls, angled side intakes w/ Italian tricolor & stalked mirrors
        for (sign in listOf(-1f, 1f)) {
            mb.addStrut(
                ApexVec3(sign * 0.78f, 0.70f, 1.00f),
                ApexVec3(sign * 0.58f, 1.06f, 0.32f),
                radius = 0.026f, sides = 5, color = paint, material = paintMat
            )
            mb.addExtrudedYZ(
                polygonYZ = listOf(1.06f to -0.50f, 0.99f to -0.94f, 0.84f to -1.16f, 0.80f to -0.56f),
                x0 = sign * 0.58f, x1 = sign * 0.76f,
                color = carbon, material = ApexVertexMaterial.CARBON_FIBER, bevelScale = 0.82f
            )
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.24f to -0.44f, 0.68f to -0.62f, 0.56f to -0.90f, 0.22f to -0.82f),
                x0 = sign * 0.90f, x1 = sign * 1.08f,
                color = matteBlack, material = ApexVertexMaterial.DARK_PLASTIC, bevelScale = 0.88f
            )
            // Italian tricolor badge inside side intake triangle
            mb.addChamferedPrism(ApexVec3(sign * 1.082f, 0.52f, -0.61f), 0.012f, 0.014f, 0.018f, 0.003f, ApexColor4.fromHex(0x009246), ApexVertexMaterial.PAINT_TOOL)
            mb.addChamferedPrism(ApexVec3(sign * 1.082f, 0.52f, -0.648f), 0.012f, 0.014f, 0.018f, 0.003f, ApexColor4.fromHex(0xF1F2F1), ApexVertexMaterial.PAINT_TOOL)
            mb.addChamferedPrism(ApexVec3(sign * 1.082f, 0.52f, -0.686f), 0.012f, 0.014f, 0.018f, 0.003f, ApexColor4.fromHex(0xCE2B37), ApexVertexMaterial.PAINT_TOOL)

            // Stalked carbon side mirrors with chrome glass face
            mb.addStrut(
                ApexVec3(sign * 0.88f, 0.72f, 0.62f),
                ApexVec3(sign * 1.05f, 0.84f, 0.54f),
                radius = 0.015f, sides = 5, color = matteBlack, material = ApexVertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 1.09f, 0.855f, 0.52f),
                0.088f, 0.036f, 0.056f, 0.016f,
                carbon, ApexVertexMaterial.CARBON_FIBER, taperTopX = 0.84f, taperTopZ = 0.76f
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 1.09f, 0.855f, 0.468f),
                0.068f, 0.025f, 0.008f, 0.003f,
                chrome, ApexVertexMaterial.CHROME
            )
        }
        // Single windshield wiper blade
        mb.addStrut(ApexVec3(0.06f, 0.70f, 0.99f), ApexVec3(-0.20f, 0.86f, 0.76f), 0.010f, 4, darkTrim, ApexVertexMaterial.DARK_PLASTIC)

        // 5. Black louvered V12 engine deck cover with painted center spine ribs
        mb.addChamferedPrism(ApexVec3(0f, 0.865f, -1.24f), 0.56f, 0.016f, 0.58f, 0.010f, darkTrim, ApexVertexMaterial.DARK_PLASTIC)
        for (i in 0..4) {
            val z = -0.78f - i * 0.22f
            val y = 0.950f - i * 0.022f
            val hw = 0.52f - i * 0.018f
            for (sign in listOf(-1f, 1f)) {
                mb.addChamferedPrism(
                    ApexVec3(sign * (hw * 0.54f), y, z),
                    hw * 0.42f, 0.018f, 0.052f, 0.006f,
                    carbon, ApexVertexMaterial.CARBON_FIBER, rotX = -0.18f, rotZ = sign * -0.06f
                )
            }
            mb.addChamferedPrism(
                ApexVec3(0f, y + 0.010f, z - 0.04f),
                0.10f, 0.014f, 0.055f, 0.005f,
                paint, paintMat, rotX = -0.16f
            )
        }

        // 6. Stealth angular headlights with horizontal Y-shaped DRLs
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(
                ApexVec3(sign * 0.68f, 0.535f, 1.98f),
                0.19f, 0.036f, 0.14f, 0.014f,
                darkTrim, ApexVertexMaterial.DARK_PLASTIC, rotY = sign * -0.34f, rotX = 0.26f
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 0.69f, 0.548f, 2.04f),
                0.14f, 0.014f, 0.036f, 0.005f,
                ledWhite, ApexVertexMaterial.EMISSIVE_STRONG, rotY = sign * -0.34f, rotX = 0.26f
            )
            mb.addChamferedPrism(
                ApexVec3(sign * 0.66f, 0.525f, 2.06f),
                0.08f, 0.010f, 0.022f, 0.004f,
                ledWhite, ApexVertexMaterial.EMISSIVE_STRONG, rotY = sign * -0.12f, rotX = 0.26f
            )
        }

        // 7. Rear triple-chevron Y-arrow LED taillights, high twin titanium exhausts & 6-fin diffuser
        mb.addChamferedPrism(ApexVec3(0f, 0.65f, -2.368f), 0.78f, 0.058f, 0.026f, 0.010f, darkTrim, ApexVertexMaterial.DARK_PLASTIC)
        for (sign in listOf(-1f, 1f)) {
            for (c in 0..2) {
                val cx = sign * (0.36f + c * 0.135f)
                mb.addChamferedPrism(
                    ApexVec3(cx, 0.662f, -2.388f + c * 0.008f),
                    0.048f, 0.012f, 0.018f, 0.004f,
                    tailRed, ApexVertexMaterial.EMISSIVE_STRONG, rotZ = sign * -0.36f
                )
                mb.addChamferedPrism(
                    ApexVec3(cx, 0.634f, -2.388f + c * 0.008f),
                    0.048f, 0.012f, 0.018f, 0.004f,
                    tailRed, ApexVertexMaterial.EMISSIVE_STRONG, rotZ = sign * 0.36f
                )
            }
        }
        mb.addPipeZ(ApexVec3(-0.24f, 0.54f, -2.30f), 0.062f, 0.082f, 0.24f, 16, titanium, darkTrim, ApexVertexMaterial.CHROME, -0.015f)
        mb.addPipeZ(ApexVec3(0.24f, 0.54f, -2.30f), 0.062f, 0.082f, 0.24f, 16, titanium, darkTrim, ApexVertexMaterial.CHROME, -0.015f)

        // Sculpted lower bumper framing line surrounding rear grille
        mb.addChamferedPrism(ApexVec3(0f, 0.42f, -2.370f), 0.64f, 0.024f, 0.036f, 0.010f, paint, paintMat)
        for (sign in listOf(-1f, 1f)) {
            mb.addStrut(ApexVec3(sign * 0.58f, 0.42f, -2.36f), ApexVec3(sign * 0.78f, 0.56f, -2.30f), 0.024f, 5, paint, paintMat)
        }

        // Tall 6-fin vertical black rear diffuser
        mb.addChamferedPrism(ApexVec3(0f, 0.27f, -2.28f), 0.74f, 0.07f, 0.14f, 0.018f, matteBlack, ApexVertexMaterial.CARBON_FIBER, rotX = 0.18f)
        for (fx in listOf(-0.62f, -0.38f, -0.14f, 0.14f, 0.38f, 0.62f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.14f to -2.40f, 0.36f to -2.35f, 0.36f to -2.14f, 0.14f to -2.14f),
                x0 = fx - 0.014f, x1 = fx + 0.014f,
                color = carbon, material = ApexVertexMaterial.CARBON_FIBER
            )
        }

        // 8. ALA 2.0 triple-pylon rear wing
        val wy = 0.99f
        val wz = -2.18f
        mb.addChamferedPrism(
            ApexVec3(0f, wy, wz), 0.96f, 0.020f, 0.155f, 0.010f,
            carbon, ApexVertexMaterial.CARBON_FIBER, taperTopX = 0.98f, taperTopZ = 0.85f, rotX = -0.10f
        )
        mb.addExtrudedYZ(
            polygonYZ = listOf(0.70f to -1.94f, wy to -2.06f, wy to -2.22f, 0.70f to -2.14f),
            x0 = -0.14f, x1 = -0.09f, color = paint, material = paintMat
        )
        mb.addExtrudedYZ(
            polygonYZ = listOf(0.70f to -1.94f, wy to -2.06f, wy to -2.22f, 0.70f to -2.14f),
            x0 = 0.09f, x1 = 0.14f, color = paint, material = paintMat
        )
        for (sign in listOf(-1f, 1f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.74f to -2.06f, wy to -2.10f, wy to -2.24f, 0.74f to -2.20f),
                x0 = sign * 0.56f - 0.014f, x1 = sign * 0.56f + 0.014f,
                color = carbon, material = ApexVertexMaterial.CARBON_FIBER
            )
            mb.addExtrudedYZ(
                polygonYZ = listOf(wy - 0.08f to -2.02f, wy + 0.09f to -2.04f, wy + 0.08f to -2.35f, wy - 0.07f to -2.32f),
                x0 = sign * 0.96f - 0.012f, x1 = sign * 0.96f + 0.012f,
                color = carbon, material = ApexVertexMaterial.CARBON_FIBER
            )
        }

        mb.flushToCombatRoad(bodyParts, trimParts, headParts, tailParts, chromeParts, glassParts)

        return CarBlueprint(
            style = CarBodyStyle.WINGCAR,
            wheelStyle = WheelStyle.BBS_GOLD_MESH,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = 1.125f,
            hoodY = 0.68f,
            lengthZ = 4.76f,
            rearWheelWidth = REAR_WHEEL_WIDTH,
            disableCullFace = true
        )
    }
}
