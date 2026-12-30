package com.example.combatroad.gl

import com.example.combatroad.game.Catalog
import com.example.combatroad.model.*
import kotlin.math.*

enum class WheelStyle {
    STEELIE, BABY_MOON, WHITEWALL, RAT_LUG, DEEP_DISH,
    TURBO_RALLY, FORGED_SPOKE, F40_STAR, RACING_ALLOY,
    MUSCLE_5SPOKE, MUSCLE_5SPOKE_BRONZE,
    TURBO_UNO_ALLOY, WIRE_LOWRIDER, DIAMOND_SUV, MYSTERY_FLOWER, MULTI_SPOKE_EURO,
    TE37_CONCAVE_BRONZE, BBS_GOLD_MESH, TWIN_5_MACHINED, AERO_TURBINE_SPORT, OZ_RALLY_WHITE,
    OFFROAD_BEADLOCK
}

data class CarBlueprint(
    val style: CarBodyStyle,
    val wheelStyle: WheelStyle,
    val wheelRadius: Float,
    val wheelWidth: Float,
    val wheelTrackX: Float,
    val frontAxleZ: Float,
    val rearAxleZ: Float,
    val roofY: Float,
    val hoodY: Float,
    val lengthZ: Float,
    val rearWheelWidth: Float = wheelWidth,
    val disableCullFace: Boolean = false
)

data class SplitWheelMesh(
    val tire: MeshData,
    val rim: MeshData
)

object CarBodyParts {

    fun buildWheelMesh(style: WheelStyle): MeshData {
        val split = buildSplitWheelMesh(style)
        return MeshBuilder.merge(listOf(split.tire, split.rim), forceColors = true)
    }

    fun buildSplitWheelMesh(style: WheelStyle): SplitWheelMesh {
        val tireParts = mutableListOf<MeshData>()
        val parts = mutableListOf<MeshData>() // metallic rim, barrel, rotor, spokes, hub
        val tireColor = 0xFF13161C.toInt()
        val treadColor = 0xFF1B1F27.toInt()
        val treadGrooveColor = 0xFF0A0C10.toInt()
        val rimSilver = 0xFFDCE4EE.toInt()
        val rimAlloyBright = 0xFFE8EEF5.toInt()
        val rimBronze = 0xFFC08A4B.toInt()
        val rimGold = 0xFFEAB308.toInt()
        val chrome = 0xFFE2EAF4.toInt()
        val darkMetal = 0xFF232C3B.toInt()
        val rotorSteel = 0xFF9AA7B8.toInt()

        val radialSegs = 36
        val rimR = when (style) {
            WheelStyle.DEEP_DISH, WheelStyle.BBS_GOLD_MESH -> 0.252f
            WheelStyle.BABY_MOON, WheelStyle.STEELIE -> 0.216f
            WheelStyle.FORGED_SPOKE, WheelStyle.RACING_ALLOY, WheelStyle.F40_STAR,
            WheelStyle.MULTI_SPOKE_EURO, WheelStyle.DIAMOND_SUV,
            WheelStyle.TE37_CONCAVE_BRONZE, WheelStyle.TWIN_5_MACHINED, WheelStyle.AERO_TURBINE_SPORT -> 0.260f
            WheelStyle.MUSCLE_5SPOKE, WheelStyle.MUSCLE_5SPOKE_BRONZE,
            WheelStyle.TURBO_UNO_ALLOY, WheelStyle.OZ_RALLY_WHITE -> 0.248f
            WheelStyle.WIRE_LOWRIDER, WheelStyle.MYSTERY_FLOWER -> 0.238f
            else -> 0.236f
        }

        // 1. Watertight closed sculpted rubber tire (single smooth lathe loop wrapping bead-to-bead + inner barrel closure)
        val sidewallMidR = (rimR + 0.336f) * 0.5f
        val innerBeadR = (rimR - 0.016f).coerceAtLeast(0.16f)
        tireParts.add(
            MeshBuilder.colorize(
                MeshBuilder.createLatheStripX(
                    listOf(
                        -0.128f to innerBeadR,
                        -0.130f to rimR,
                        -0.139f to (rimR + 0.014f),
                        -0.142f to sidewallMidR,
                        -0.138f to 0.334f,
                        -0.126f to 0.353f,
                        -0.108f to 0.360f,
                        -0.056f to 0.360f,
                        -0.051f to 0.352f,
                        -0.036f to 0.352f,
                        -0.031f to 0.360f,
                        0.031f to 0.360f,
                        0.036f to 0.352f,
                        0.051f to 0.352f,
                        0.056f to 0.360f,
                        0.108f to 0.360f,
                        0.126f to 0.353f,
                        0.138f to 0.334f,
                        0.142f to sidewallMidR,
                        0.139f to (rimR + 0.014f),
                        0.130f to rimR,
                        0.128f to innerBeadR,
                        -0.128f to innerBeadR
                    ),
                    radialSegs = radialSegs,
                    smoothNormals = true
                ),
                tireColor
            )
        )
        // Subtle darker outer tread contact band (flush +0.0005m outside tread ribs only, no groove floating strips)
        tireParts.add(
            MeshBuilder.colorize(
                MeshBuilder.createLatheStripX(
                    listOf(
                        -0.108f to 0.3604f,
                        -0.056f to 0.3604f
                    ),
                    radialSegs = radialSegs,
                    smoothNormals = true
                ),
                treadColor
            )
        )
        tireParts.add(
            MeshBuilder.colorize(
                MeshBuilder.createLatheStripX(
                    listOf(
                        -0.031f to 0.3604f,
                        0.031f to 0.3604f
                    ),
                    radialSegs = radialSegs,
                    smoothNormals = true
                ),
                treadColor
            )
        )
        tireParts.add(
            MeshBuilder.colorize(
                MeshBuilder.createLatheStripX(
                    listOf(
                        0.056f to 0.3604f,
                        0.108f to 0.3604f
                    ),
                    radialSegs = radialSegs,
                    smoothNormals = true
                ),
                treadColor
            )
        )
        // Tire sidewall rim-protector bead (now outward-facing after torus winding fix)
        for (side in floatArrayOf(-1f, 1f)) {
            tireParts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTorus(rimR + 0.005f, 0.007f, 8, radialSegs),
                        tx = side * 0.133f, ry = PI.toFloat() * 0.5f
                    ),
                    tireColor
                )
            )
        }

        // Vintage whitewall / muscle sidewall annular stripe (matte painted rubber)
        if (style == WheelStyle.WHITEWALL || style == WheelStyle.WIRE_LOWRIDER || style == WheelStyle.MUSCLE_5SPOKE) {
            val stripeCol = if (style == WheelStyle.MUSCLE_5SPOKE) 0xFFE2E8F0.toInt() else 0xFFF1F5F9.toInt()
            val rIn = if (style == WheelStyle.MUSCLE_5SPOKE) (rimR + 0.032f) else (rimR + 0.008f)
            val rOut = (rIn + if (style == WheelStyle.MUSCLE_5SPOKE) 0.022f else 0.044f).coerceAtMost(0.325f)
            tireParts.add(
                MeshBuilder.colorize(
                    MeshBuilder.createLatheStripX(listOf(-0.1415f to rIn, -0.1415f to rOut), radialSegs = radialSegs),
                    stripeCol
                )
            )
            tireParts.add(
                MeshBuilder.colorize(
                    MeshBuilder.createLatheStripX(listOf(0.1415f to rOut, 0.1415f to rIn), radialSegs = radialSegs),
                    stripeCol
                )
            )
        } else if (style == WheelStyle.FORGED_SPOKE ||
            style == WheelStyle.TWIN_5_MACHINED ||
            style == WheelStyle.AERO_TURBINE_SPORT ||
            style == WheelStyle.BBS_GOLD_MESH ||
            style == WheelStyle.TE37_CONCAVE_BRONZE ||
            style == WheelStyle.RACING_ALLOY ||
            style == WheelStyle.F40_STAR ||
            style == WheelStyle.MUSCLE_5SPOKE_BRONZE ||
            style == WheelStyle.OZ_RALLY_WHITE ||
            style == WheelStyle.MULTI_SPOKE_EURO
        ) {
            // Subtle crisp motorsport sidewall lettering arcs flush on matte rubber
            val stencilCol = if (style == WheelStyle.BBS_GOLD_MESH || style == WheelStyle.MUSCLE_5SPOKE_BRONZE) {
                0xFFE5C07B.toInt()
            } else {
                0xFFDDE3EC.toInt()
            }
            val letterTick = MeshBuilder.transformMesh(
                MeshBuilder.createBox(0.004f, 0.015f, 0.019f),
                ty = sidewallMidR
            )
            for (arcStart in floatArrayOf(0.32f, 3.46f)) {
                for (j in 0 until 6) {
                    val rxAng = arcStart + j * 0.128f
                    tireParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(letterTick, tx = 0.1418f, rx = rxAng), stencilCol))
                    tireParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(letterTick, tx = -0.1418f, rx = -rxAng, ry = PI.toFloat()), stencilCol))
                }
            }
        }

        // 2. Stepped metallic outer rim lip + deep recessed inner barrel
        val lipCol = when (style) {
            WheelStyle.MYSTERY_FLOWER -> 0xFF84CC16.toInt()
            WheelStyle.STEELIE -> 0xFF64748B.toInt()
            WheelStyle.RAT_LUG -> 0xFF334155.toInt()
            WheelStyle.OFFROAD_BEADLOCK -> 0xFFDC2626.toInt()
            WheelStyle.TE37_CONCAVE_BRONZE -> rimBronze
            WheelStyle.TURBO_RALLY, WheelStyle.TURBO_UNO_ALLOY, WheelStyle.OZ_RALLY_WHITE -> 0xFFF8FAFC.toInt()
            WheelStyle.TWIN_5_MACHINED, WheelStyle.AERO_TURBINE_SPORT -> rimAlloyBright
            else -> chrome
        }
        val barrelInnerCol = when (style) {
            WheelStyle.MYSTERY_FLOWER -> 0xFF06B6D4.toInt()
            WheelStyle.STEELIE -> 0xFF334155.toInt()
            WheelStyle.RAT_LUG, WheelStyle.OFFROAD_BEADLOCK -> 0xFF141820.toInt()
            WheelStyle.TE37_CONCAVE_BRONZE -> 0xFF5C4024.toInt()
            else -> 0xFF161C28.toInt()
        }
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.createLatheStripX(
                    listOf(
                        -0.130f to rimR,
                        -0.140f to (rimR + 0.002f),
                        -0.140f to (rimR * 0.91f),
                        -0.128f to (rimR * 0.89f),
                        -0.118f to (rimR * 0.86f)
                    ),
                    radialSegs = radialSegs
                ),
                lipCol
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.createLatheStripX(
                    listOf(
                        0.118f to (rimR * 0.86f),
                        0.128f to (rimR * 0.89f),
                        0.140f to (rimR * 0.91f),
                        0.140f to (rimR + 0.002f),
                        0.130f to rimR
                    ),
                    radialSegs = radialSegs
                ),
                lipCol
            )
        )
        parts.add(
            MeshBuilder.colorize(
                MeshBuilder.createLatheStripX(
                    listOf(
                        0.118f to (rimR * 0.86f),
                        0.044f to (rimR * 0.82f),
                        -0.044f to (rimR * 0.82f),
                        -0.118f to (rimR * 0.86f)
                    ),
                    radialSegs = radialSegs
                ),
                barrelInnerCol
            )
        )

        // 3. Ventilated slotted brake rotor disc + dark anodized rotor hat (stationary caliper drawn separately)
        if (style != WheelStyle.BABY_MOON && style != WheelStyle.WHITEWALL) {
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(rimR * 0.74f, rimR * 0.74f, 0.086f, 28, capped = true),
                        rz = PI.toFloat() * 0.5f
                    ),
                    rotorSteel
                )
            )
            // Outer machined rotor edge ring + 8 cooling slots across friction surface
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTorus(rimR * 0.73f, 0.006f, 6, 28),
                        ry = PI.toFloat() * 0.5f
                    ),
                    0xFF64748B.toInt()
                )
            )
            val slotBar = MeshBuilder.transformMesh(
                MeshBuilder.createBox(0.090f, rimR * 0.34f, 0.011f),
                ty = rimR * 0.51f, rx = 0.28f
            )
            for (sIdx in 0 until 8) {
                val ang = sIdx * (PI.toFloat() * 2f / 8f)
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(slotBar, rx = ang),
                        0xFF1F2735.toInt()
                    )
                )
            }
            // Dark anodized rotor hat/bell
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.092f, 0.092f, 0.124f, 20, capped = true),
                        rz = PI.toFloat() * 0.5f
                    ),
                    0xFF1E2634.toInt()
                )
            )
            // 8 floating steel rotor bobbins around the hat perimeter
            val bobbin = MeshBuilder.createBox(0.014f, 0.016f, 0.016f)
            for (bIdx in 0 until 8) {
                val ang = bIdx * (PI.toFloat() * 2f / 8f)
                val by = sin(ang) * 0.095f
                val bz = cos(ang) * 0.095f
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(bobbin, tx = 0.048f, ty = by, tz = bz),
                        0xFFD2D9E2.toInt()
                    )
                )
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(bobbin, tx = -0.048f, ty = by, tz = bz),
                        0xFFD2D9E2.toInt()
                    )
                )
            }
        }

        // Helper to place symmetrical left/right 3D wheel face details strictly within +/-0.136m
        fun addBothSides(m: MeshData, col: Int, offsetX: Float, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx = offsetX, rx = rx, ry = ry, rz = rz), col))
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx = -offsetX, rx = -rx, ry = ry + PI.toFloat(), rz = rz), col))
        }

        val spokeX = when (style) {
            WheelStyle.DEEP_DISH, WheelStyle.BBS_GOLD_MESH -> 0.094f
            WheelStyle.TE37_CONCAVE_BRONZE -> 0.102f
            WheelStyle.MUSCLE_5SPOKE, WheelStyle.MUSCLE_5SPOKE_BRONZE -> 0.106f
            WheelStyle.STEELIE, WheelStyle.RAT_LUG, WheelStyle.OFFROAD_BEADLOCK -> 0.098f
            else -> 0.116f
        }

        // Brass/chrome tire inflation valve stem tucked cleanly inside barrel lip
        if (style != WheelStyle.BABY_MOON && style != WheelStyle.WHITEWALL) {
            addBothSides(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.006f, 0.007f, 0.022f, 8),
                    ty = rimR * 0.855f, rz = -0.35f
                ),
                chrome, 0.122f
            )
        }

        // Multi-piece perimeter rim assembly bolts
        if (style == WheelStyle.DEEP_DISH || style == WheelStyle.BBS_GOLD_MESH || style == WheelStyle.F40_STAR ||
            style == WheelStyle.MUSCLE_5SPOKE || style == WheelStyle.MUSCLE_5SPOKE_BRONZE
        ) {
            val boltCol = if (style == WheelStyle.BBS_GOLD_MESH) rimGold else chrome
            val rivet = MeshBuilder.transformMesh(
                MeshBuilder.createCylinder(0.0055f, 0.0055f, 0.010f, 6, capped = true),
                ty = rimR * 0.885f, rz = PI.toFloat() * 0.5f
            )
            for (rIdx in 0 until 16) {
                val ang = rIdx * (PI.toFloat() * 2f / 16f)
                addBothSides(rivet, boltCol, 0.124f, rx = ang)
            }
        }

        // 4. Varied 3D sporty & classic spoked rim faces
        when (style) {
            WheelStyle.BABY_MOON, WheelStyle.WHITEWALL -> {
                val innerBowlCol = if (style == WheelStyle.WHITEWALL) 0xFFDC2626.toInt() else 0xFF334155.toInt()
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createCylinder(rimR * 0.85f, rimR * 0.85f, 0.202f, 28, capped = true),
                            rz = PI.toFloat() * 0.5f
                        ),
                        innerBowlCol
                    )
                )
                for (side in floatArrayOf(-1f, 1f)) {
                    parts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createSphere(0.136f, 20, 14),
                                tx = side * 0.104f, sx = 0.28f
                            ),
                            chrome
                        )
                    )
                    parts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createTorus(rimR * 0.86f, 0.011f, 8, 28),
                                tx = side * 0.122f, ry = PI.toFloat() * 0.5f
                            ),
                            chrome
                        )
                    )
                }
            }

            WheelStyle.STEELIE -> {
                val dishCol = 0xFF475569.toInt()
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createCylinder(rimR * 0.62f, rimR * 0.62f, 0.194f, 24, capped = true),
                            rz = PI.toFloat() * 0.5f
                        ),
                        dishCol
                    )
                )
                val steelRib = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.34f, 0.054f, 0.85f, 1.15f),
                    ty = rimR * 0.72f
                )
                val ventSlot = MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.016f, 0.016f, 0.028f, 10),
                    ty = rimR * 0.72f, rz = PI.toFloat() * 0.5f
                )
                for (k in 0 until 8) {
                    val ang = k * (PI.toFloat() * 2f / 8f)
                    addBothSides(steelRib, dishCol, spokeX, rx = ang)
                    addBothSides(ventSlot, 0xFF0B0E14.toInt(), spokeX + 0.002f, rx = ang + PI.toFloat() / 8f)
                }
                for (side in floatArrayOf(-1f, 1f)) {
                    parts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createTorus(rimR * 0.88f, 0.012f, 8, 28),
                                tx = side * 0.125f, ry = PI.toFloat() * 0.5f
                            ),
                            rimSilver
                        )
                    )
                }
            }

            WheelStyle.RAT_LUG, WheelStyle.OFFROAD_BEADLOCK -> {
                // Deep-dish matte black off-road steelie w/ chunky lugs (OFFROAD_BEADLOCK gets bright red beadlock ring & bolts!)
                val isBeadlock = style == WheelStyle.OFFROAD_BEADLOCK
                val dishBlack = 0xFF1A1F28.toInt()
                val hubSteel = 0xFF475569.toInt()
                parts.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createCylinder(rimR * 0.58f, rimR * 0.58f, 0.180f, 24, capped = true),
                            rz = PI.toFloat() * 0.5f
                        ),
                        dishBlack
                    )
                )
                // Stepped D-window vents + deep barrel dish ribs
                val dishSpoke = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.026f, rimR * 0.36f, 0.056f, 0.84f, 1.18f),
                    ty = rimR * 0.70f
                )
                for (k in 0 until 8) {
                    val ang = k * (PI.toFloat() * 2f / 8f)
                    addBothSides(dishSpoke, dishBlack, 0.094f, rx = ang)
                }
                // Raised gunmetal center grease cap + 5 bright chrome wheel studs
                addBothSides(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.052f, 0.056f, 0.044f, 14, capped = true),
                        rz = PI.toFloat() * 0.5f
                    ),
                    hubSteel, 0.104f
                )
                val lugStud = MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.010f, 0.010f, 0.024f, 6, capped = true),
                    ty = 0.088f, rz = PI.toFloat() * 0.5f
                )
                for (k in 0 until 5) {
                    addBothSides(lugStud, chrome, 0.106f, rx = k * (PI.toFloat() * 2f / 5f))
                }
                // Outer beadlock ring (red + silver bolts for F&F off-road Charger, matte slate for Rat Rod)
                val beadCol = if (isBeadlock) 0xFFDC2626.toInt() else 0xFF475569.toInt()
                for (side in floatArrayOf(-1f, 1f)) {
                    parts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createTorus(rimR * 0.89f, if (isBeadlock) 0.015f else 0.013f, 8, 28),
                                tx = side * if (isBeadlock) 0.125f else 0.128f, ry = PI.toFloat() * 0.5f
                            ),
                            beadCol
                        )
                    )
                }
                if (isBeadlock) {
                    val beadBolt = MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.0065f, 0.0065f, 0.012f, 6, capped = true),
                        ty = rimR * 0.89f, rz = PI.toFloat() * 0.5f
                    )
                    for (bIdx in 0 until 12) {
                        addBothSides(beadBolt, chrome, 0.132f, rx = bIdx * (PI.toFloat() * 2f / 12f))
                    }
                }
                // Cooper-Cobra / Baja white sidewall lettering arc blocks on outer sidewall (belongs to matte tire!)
                val letterTick = MeshBuilder.transformMesh(
                    MeshBuilder.createBox(0.008f, 0.022f, 0.022f),
                    ty = rimR + 0.054f
                )
                for (arcStart in floatArrayOf(0.25f, 3.39f)) {
                    for (j in 0 until 7) {
                        val rxAng = arcStart + j * 0.145f
                        tireParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(letterTick, tx = 0.139f, rx = rxAng), 0xFFD9DEE6.toInt()))
                        tireParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(letterTick, tx = -0.139f, rx = -rxAng, ry = PI.toFloat()), 0xFFD9DEE6.toInt()))
                    }
                }
                // Aggressive staggered knobby off-road tread lugs around tire shoulder & crown (matte rubber!)
                val lugCenter = MeshBuilder.createBox(0.106f, 0.014f, 0.038f)
                val lugShoulderL = MeshBuilder.transformMesh(MeshBuilder.createBox(0.062f, 0.014f, 0.038f), tx = -0.092f, ry = 0.28f)
                val lugShoulderR = MeshBuilder.transformMesh(MeshBuilder.createBox(0.062f, 0.014f, 0.038f), tx = 0.092f, ry = -0.28f)
                for (k in 0 until 18) {
                    val ang = k * (PI.toFloat() * 2f / 18f)
                    val sAng = ang + (PI.toFloat() / 18f)
                    tireParts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(lugCenter, ty = cos(ang) * 0.352f, tz = sin(ang) * 0.352f, rx = ang),
                            treadColor
                        )
                    )
                    tireParts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(lugShoulderL, ty = cos(sAng) * 0.344f, tz = sin(sAng) * 0.344f, rx = sAng),
                            treadGrooveColor
                        )
                    )
                    tireParts.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(lugShoulderR, ty = cos(sAng) * 0.344f, tz = sin(sAng) * 0.344f, rx = sAng),
                            treadGrooveColor
                        )
                    )
                }
            }

            WheelStyle.WIRE_LOWRIDER -> {
                val wireLen = rimR * 0.76f
                val wireBar = MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.0055f, 0.0055f, wireLen, 6),
                    ty = rimR * 0.48f
                )
                for (k in 0 until 14) {
                    val ang = k * (PI.toFloat() * 2f / 14f)
                    addBothSides(MeshBuilder.transformMesh(wireBar, rx = 0.36f), chrome, spokeX + 0.005f, rx = ang)
                    addBothSides(MeshBuilder.transformMesh(wireBar, rx = -0.36f), chrome, spokeX - 0.005f, rx = ang)
                }
                // Classic 2-ear knockoff spinner wing nut
                addBothSides(
                    MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.022f, 0.024f, 0.128f, 0.75f, 0.75f)),
                    chrome, spokeX + 0.016f
                )
            }

            WheelStyle.BBS_GOLD_MESH -> {
                // 16-spoke gold Y-mesh inside deep chrome lip + inner mesh ring
                val meshBranch = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.020f, rimR * 0.78f, 0.019f, 0.85f, 0.72f),
                    ty = rimR * 0.48f
                )
                for (k in 0 until 8) {
                    val baseAng = k * (PI.toFloat() * 2f / 8f)
                    for (branch in floatArrayOf(-0.22f, 0.22f)) {
                        addBothSides(
                            MeshBuilder.transformMesh(meshBranch, tz = branch * 0.042f, rx = branch),
                            rimGold, spokeX + 0.008f, rx = baseAng
                        )
                    }
                }
                addBothSides(
                    MeshBuilder.transformMesh(MeshBuilder.createTorus(rimR * 0.36f, 0.011f, 6, 24), ry = PI.toFloat() * 0.5f),
                    rimGold, spokeX + 0.010f
                )
            }

            WheelStyle.FORGED_SPOKE, WheelStyle.DEEP_DISH -> {
                val spokeCol = if (style == WheelStyle.DEEP_DISH) rimGold else rimAlloyBright
                val yBranch = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.78f, 0.027f, 0.85f, 0.65f),
                    ty = rimR * 0.48f
                )
                for (k in 0 until 6) {
                    val baseAng = k * (PI.toFloat() * 2f / 6f)
                    for (branch in floatArrayOf(-0.22f, 0.22f)) {
                        val bMesh = MeshBuilder.transformMesh(yBranch, tz = branch * 0.055f, rx = branch)
                        addBothSides(bMesh, spokeCol, spokeX, rx = baseAng)
                    }
                }
            }

            WheelStyle.TE37_CONCAVE_BRONZE -> {
                val teSpoke = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.79f, 0.056f, 0.90f, 0.74f),
                    ty = rimR * 0.48f, rz = -0.11f
                )
                val teRidge = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.014f, rimR * 0.76f, 0.022f, 0.92f, 0.78f),
                    ty = rimR * 0.48f, rz = -0.11f
                )
                for (k in 0 until 6) {
                    val ang = k * (PI.toFloat() * 2f / 6f)
                    addBothSides(teSpoke, rimBronze, spokeX - 0.002f, rx = ang)
                    addBothSides(teRidge, 0xFFD9A66C.toInt(), spokeX + 0.007f, rx = ang)
                }
            }

            WheelStyle.TWIN_5_MACHINED -> {
                val darkBlade = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.022f, rimR * 0.78f, 0.026f, 0.92f, 0.78f),
                    ty = rimR * 0.48f
                )
                val brightBlade = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.014f, rimR * 0.77f, 0.016f, 0.92f, 0.80f),
                    ty = rimR * 0.48f
                )
                for (k in 0 until 5) {
                    val baseAng = k * (PI.toFloat() * 2f / 5f)
                    for (offZ in floatArrayOf(-0.028f, 0.028f)) {
                        addBothSides(MeshBuilder.transformMesh(darkBlade, tz = offZ), darkMetal, spokeX - 0.004f, rx = baseAng)
                        addBothSides(MeshBuilder.transformMesh(brightBlade, tz = offZ), rimAlloyBright, spokeX + 0.006f, rx = baseAng)
                    }
                }
            }

            WheelStyle.DIAMOND_SUV -> {
                val darkBase = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.78f, 0.044f, 0.85f, 0.70f),
                    ty = rimR * 0.48f
                )
                val brightFace = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.016f, rimR * 0.76f, 0.024f, 0.85f, 0.75f),
                    ty = rimR * 0.48f
                )
                for (k in 0 until 5) {
                    val baseAng = k * (PI.toFloat() * 2f / 5f)
                    for (branch in floatArrayOf(-0.18f, 0.18f)) {
                        addBothSides(MeshBuilder.transformMesh(darkBase, tz = branch * 0.04f, rx = branch), darkMetal, spokeX - 0.005f, rx = baseAng)
                        addBothSides(MeshBuilder.transformMesh(brightFace, tz = branch * 0.04f, rx = branch), rimAlloyBright, spokeX + 0.006f, rx = baseAng)
                    }
                }
            }

            WheelStyle.AERO_TURBINE_SPORT -> {
                val darkFin = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.022f, rimR * 0.76f, 0.046f, 0.88f, 1.18f),
                    ty = rimR * 0.48f, rx = 0.24f
                )
                val silverEdge = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.014f, rimR * 0.75f, 0.020f, 0.90f, 0.82f),
                    ty = rimR * 0.48f, tz = 0.014f, rx = 0.24f
                )
                for (k in 0 until 10) {
                    val ang = k * (PI.toFloat() * 2f / 10f)
                    addBothSides(darkFin, darkMetal, spokeX - 0.004f, rx = ang)
                    addBothSides(silverEdge, rimAlloyBright, spokeX + 0.006f, rx = ang)
                }
            }

            WheelStyle.OZ_RALLY_WHITE -> {
                val rallySpoke = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.022f, rimR * 0.79f, 0.022f, 0.90f, 0.76f),
                    ty = rimR * 0.48f
                )
                for (k in 0 until 12) {
                    val ang = k * (PI.toFloat() * 2f / 12f)
                    addBothSides(rallySpoke, 0xFFF8FAFC.toInt(), spokeX, rx = ang)
                }
                addBothSides(
                    MeshBuilder.transformMesh(MeshBuilder.createTorus(rimR * 0.56f, 0.013f, 8, 24), ry = PI.toFloat() * 0.5f),
                    0xFFE2E8F0.toInt(), spokeX + 0.003f
                )
            }

            WheelStyle.RACING_ALLOY -> {
                val darkRib = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.79f, 0.044f, 0.88f, 0.66f),
                    ty = rimR * 0.48f
                )
                val brightRib = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.015f, rimR * 0.78f, 0.024f, 0.88f, 0.70f),
                    ty = rimR * 0.48f
                )
                for (k in 0 until 7) {
                    val ang = k * (PI.toFloat() * 2f / 7f)
                    addBothSides(darkRib, darkMetal, spokeX - 0.004f, rx = ang)
                    addBothSides(brightRib, rimAlloyBright, spokeX + 0.006f, rx = ang)
                }
            }

            WheelStyle.MULTI_SPOKE_EURO -> {
                val spoke = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.80f, 0.022f, 0.90f, 0.72f),
                    ty = rimR * 0.47f
                )
                for (k in 0 until 10) {
                    val ang = k * (PI.toFloat() * 2f / 10f)
                    addBothSides(spoke, rimAlloyBright, spokeX, rx = ang)
                }
            }

            WheelStyle.TURBO_UNO_ALLOY, WheelStyle.TURBO_RALLY -> {
                val bladeCol = if (style == WheelStyle.TURBO_UNO_ALLOY) rimAlloyBright else 0xFFF8FAFC.toInt()
                val blade = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.74f, 0.044f, 0.90f, 1.25f),
                    ty = rimR * 0.49f, rx = 0.16f
                )
                for (k in 0 until 8) {
                    val ang = k * (PI.toFloat() * 2f / 8f)
                    addBothSides(blade, bladeCol, spokeX, rx = ang)
                }
            }

            else -> {
                val spokeCol = when (style) {
                    WheelStyle.MUSCLE_5SPOKE -> 0xFF334155.toInt()
                    WheelStyle.MUSCLE_5SPOKE_BRONZE -> rimBronze
                    WheelStyle.MYSTERY_FLOWER -> 0xFFF97316.toInt()
                    else -> rimSilver
                }
                val ridgeCol = when (style) {
                    WheelStyle.MYSTERY_FLOWER -> 0xFFFACC15.toInt()
                    WheelStyle.MUSCLE_5SPOKE_BRONZE -> 0xFFE6BE8A.toInt()
                    else -> rimAlloyBright
                }
                val spokeThickZ = if (style == WheelStyle.MYSTERY_FLOWER) 0.082f else 0.062f
                val spoke = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.024f, rimR * 0.79f, spokeThickZ, 0.85f, 0.62f),
                    ty = rimR * 0.48f, rz = -0.10f
                )
                val ridge = MeshBuilder.transformMesh(
                    MeshBuilder.createTaperedBox(0.014f, rimR * 0.77f, spokeThickZ * 0.45f, 0.85f, 0.68f),
                    ty = rimR * 0.48f, rz = -0.10f
                )
                for (k in 0 until 5) {
                    val ang = k * (PI.toFloat() * 2f / 5f)
                    addBothSides(spoke, spokeCol, spokeX - 0.002f, rx = ang)
                    addBothSides(ridge, ridgeCol, spokeX + 0.007f, rx = ang)
                }
            }
        }

        // 5. Recessed lug bowl + machined center cap collar + 5 hex metallic lug bolts
        if (style != WheelStyle.BABY_MOON && style != WheelStyle.WHITEWALL) {
            val hubCol = when (style) {
                WheelStyle.RAT_LUG -> 0xFFF59E0B.toInt()
                WheelStyle.OFFROAD_BEADLOCK,
                WheelStyle.TURBO_UNO_ALLOY, WheelStyle.F40_STAR,
                WheelStyle.OZ_RALLY_WHITE, WheelStyle.TWIN_5_MACHINED -> 0xFFDC2626.toInt()
                WheelStyle.TE37_CONCAVE_BRONZE -> rimBronze
                WheelStyle.BBS_GOLD_MESH -> rimGold
                WheelStyle.MYSTERY_FLOWER -> 0xFFF97316.toInt()
                WheelStyle.MUSCLE_5SPOKE, WheelStyle.MUSCLE_5SPOKE_BRONZE, WheelStyle.WIRE_LOWRIDER -> chrome
                else -> rimSilver
            }
            val hubWidth = (spokeX + 0.014f) * 2f
            // Dark recessed lug pocket bowl
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.080f, 0.080f, hubWidth - 0.006f, 20, capped = true),
                        rz = PI.toFloat() * 0.5f
                    ),
                    0xFF111827.toInt()
                )
            )
            // Machined center cap collar & emblem dome
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.036f, 0.036f, hubWidth + 0.003f, 16, capped = true),
                        rz = PI.toFloat() * 0.5f
                    ),
                    hubCol
                )
            )
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.020f, 0.020f, hubWidth + 0.006f, 14, capped = true),
                        rz = PI.toFloat() * 0.5f
                    ),
                    if (style == WheelStyle.TURBO_UNO_ALLOY || style == WheelStyle.BBS_GOLD_MESH) 0xFF991B1B.toInt() else darkMetal
                )
            )
            val lugCol = if (style == WheelStyle.RAT_LUG || style == WheelStyle.BBS_GOLD_MESH) 0xFFFACC15.toInt() else chrome
            val lugNut = MeshBuilder.transformMesh(
                MeshBuilder.createCylinder(0.010f, 0.010f, 0.013f, 6, capped = true),
                rz = PI.toFloat() * 0.5f
            )
            for (b in 0 until 5) {
                val ang = b * (PI.toFloat() * 2f / 5f)
                val by = cos(ang) * 0.052f
                val bz = sin(ang) * 0.052f
                addBothSides(MeshBuilder.transformMesh(lugNut, ty = by, tz = bz), lugCol, spokeX + 0.011f)
            }
        }
        return SplitWheelMesh(
            tire = MeshBuilder.merge(tireParts, forceColors = true),
            rim = MeshBuilder.merge(parts, forceColors = true)
        )
    }

    /**
     * Builds procedural chamfered low-poly bodywork, carved wheel arches, separate bumpers,
     * and iconic vehicle accessories per CarSpec.
     */
    fun assembleCarGeometry(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData> = mutableListOf(),
        amberParts: MutableList<MeshData> = mutableListOf(),
        extraDecals: MutableList<Pair<Int, MeshData>> = mutableListOf(),
        tintedGlassParts: MutableList<MeshData> = mutableListOf(),
        glassParts: MutableList<MeshData> = trimParts,
        clearLensParts: MutableList<MeshData> = mutableListOf()
    ): CarBlueprint {
        val p = spec.primaryHex
        val s = spec.secondaryHex
        val a = spec.accentHex
        val glass = 0xFF132032.toInt()
        val darkTrim = 0xFF181C24.toInt()
        val chrome = 0xFFD8E2EC.toInt()
        val gold = 0xFFFACC15.toInt()

        val wheelWellDark = 0xFF0A0D12.toInt()
        val grilleDark = 0xFF0C1016.toInt()

        fun addBody(m: MeshData, col: Int, tx: Float = 0f, ty: Float = 0f, tz: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            bodyParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx, ty, tz, rx, ry, rz), col))
        }
        fun addTrim(m: MeshData, col: Int, tx: Float = 0f, ty: Float = 0f, tz: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            trimParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx, ty, tz, rx, ry, rz), col))
        }
        fun addChrome(m: MeshData, col: Int = chrome, tx: Float = 0f, ty: Float = 0f, tz: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            chromeParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx, ty, tz, rx, ry, rz), col))
        }
        fun addHead(m: MeshData, col: Int, tx: Float = 0f, ty: Float = 0f, tz: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            headParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx, ty, tz, rx, ry, rz), col))
        }
        fun addTail(m: MeshData, col: Int, tx: Float = 0f, ty: Float = 0f, tz: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            tailParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx, ty, tz, rx, ry, rz), col))
        }
        fun addAmber(m: MeshData, col: Int = 0xFFF59E0B.toInt(), tx: Float = 0f, ty: Float = 0f, tz: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            amberParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx, ty, tz, rx, ry, rz), col))
        }
        fun addClearLens(m: MeshData, col: Int = 0xFFDCEEFF.toInt(), tx: Float = 0f, ty: Float = 0f, tz: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
            clearLensParts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx, ty, tz, rx, ry, rz), col))
        }
        fun addSuperSideWithArches(
            frontZ: Float, rearZ: Float, zNose: Float, zTail: Float,
            wheelR: Float, innerHalfX: Float, outerHalfX: Float,
            yBeltFront: Float, yBeltMid: Float, yBeltRear: Float, yNoseTop: Float, yTailTop: Float,
            col: Int = p
        ) {
            val archR = wheelR + 0.042f
            val zList = ArrayList<Float>()
            fun addArc(cz: Float) {
                for (k in 0..10) {
                    val ang = PI.toFloat() * (1f - k / 10f)
                    zList.add(cz + cos(ang) * archR)
                }
            }
            zList.add(zNose)
            zList.add((zNose + frontZ + archR) * 0.5f)
            addArc(frontZ)
            zList.add(frontZ - archR - 0.14f)
            zList.add((frontZ + rearZ) * 0.5f)
            zList.add(rearZ + archR + 0.14f)
            addArc(rearZ)
            zList.add((zTail + rearZ - archR) * 0.5f)
            zList.add(zTail)
            val zs = zList.sortedDescending()
            for (side in floatArrayOf(-1f, 1f)) {
                val grid = Array(5) { ArrayList<FloatArray>(zs.size) }
                for (z in zs) {
                    val yBelt = when {
                        z >= frontZ -> {
                            val u = ((z - frontZ) / max(0.01f, zNose - frontZ)).coerceIn(0f, 1f)
                            yBeltFront + (yNoseTop - yBeltFront) * u
                        }
                        z >= 0f -> {
                            val u = (z / max(0.01f, frontZ)).coerceIn(0f, 1f)
                            yBeltMid + (yBeltFront - yBeltMid) * u
                        }
                        z >= rearZ -> {
                            val u = (-z / max(0.01f, -rearZ)).coerceIn(0f, 1f)
                            yBeltMid + (yBeltRear - yBeltMid) * u
                        }
                        else -> {
                            val u = ((rearZ - z) / max(0.01f, rearZ - zTail)).coerceIn(0f, 1f)
                            yBeltRear + (yTailTop - yBeltRear) * u
                        }
                    }
                    val yBot = when {
                        abs(z - frontZ) < archR - 0.002f -> {
                            val dx = z - frontZ
                            wheelR + sqrt((archR * archR - dx * dx).coerceAtLeast(0f))
                        }
                        abs(z - rearZ) < archR - 0.002f -> {
                            val dx = z - rearZ
                            wheelR + sqrt((archR * archR - dx * dx).coerceAtLeast(0f))
                        }
                        else -> 0.25f
                    }.coerceAtMost(yBelt - 0.03f)
                    val noseTaper = if (z > frontZ + 0.16f) {
                        val u = ((z - (frontZ + 0.16f)) / max(0.01f, zNose - (frontZ + 0.16f))).coerceIn(0f, 1f)
                        1f - 0.09f * u * u
                    } else if (z < rearZ - 0.16f) {
                        val u = ((rearZ - 0.16f - z) / max(0.01f, (rearZ - 0.16f) - zTail)).coerceIn(0f, 1f)
                        1f - 0.06f * u * u
                    } else 1f
                    val hw = outerHalfX * noseTaper
                    val spanY = (yBelt - yBot).coerceAtLeast(0.03f)
                    grid[0].add(floatArrayOf(side * (hw - 0.055f), yBot, z))
                    grid[1].add(floatArrayOf(side * (hw - 0.005f), yBot + spanY * 0.24f, z))
                    grid[2].add(floatArrayOf(side * (hw + 0.018f), yBot + spanY * 0.56f, z))
                    grid[3].add(floatArrayOf(side * (hw - 0.008f), yBot + spanY * 0.84f, z))
                    grid[4].add(floatArrayOf(side * min(innerHalfX, hw - 0.11f), yBelt + 0.004f, z))
                }
                addBody(MeshBuilder.createSmoothGrid(grid.toList(), outX = side, outY = 0.25f, outZ = 0f, creaseRow = -1), col)

                // Smooth rounded circular wheel-arch lips around both openings
                for (cz in floatArrayOf(frontZ, rearZ)) {
                    val lipGrid = listOf(ArrayList<FloatArray>(), ArrayList<FloatArray>(), ArrayList<FloatArray>())
                    for (k in 0..12) {
                        val ang = PI.toFloat() * (1f - k / 12f)
                        val lz = cz + cos(ang) * archR
                        val ly = wheelR + sin(ang) * archR
                        val oz = cz + cos(ang) * (archR + 0.052f)
                        val oy = (wheelR + sin(ang) * (archR + 0.052f)).coerceAtLeast(0.24f)
                        val hw = outerHalfX * if (lz > frontZ + 0.16f) 0.985f else 1f
                        lipGrid[0].add(floatArrayOf(side * (hw - 0.030f), ly, lz))
                        lipGrid[1].add(floatArrayOf(side * (hw + 0.022f), (ly + oy) * 0.5f, (lz + oz) * 0.5f))
                        lipGrid[2].add(floatArrayOf(side * (hw - 0.008f), oy, oz))
                    }
                    addBody(MeshBuilder.createSmoothGrid(lipGrid, outX = side, outY = 0.15f, outZ = 0f, creaseRow = -1), col)
                }
            }
        }

        fun addWheelWellArchTrim(
            frontZ: Float,
            rearZ: Float,
            wheelR: Float,
            trackX: Float,
            bodyW: Float,
            frontMaxY: Float = wheelR * 2f + 0.04f,
            rearMaxY: Float = wheelR * 2f + 0.04f
        ) {
            val linerX = (trackX - 0.27f).coerceAtMost(bodyW * 0.5f - 0.12f).coerceAtLeast(0.40f)
            val frontRad = min(wheelR + 0.02f, (frontMaxY - 0.04f - wheelR).coerceAtLeast(0.24f))
            val rearRad = min(wheelR + 0.02f, (rearMaxY - 0.04f - wheelR).coerceAtLeast(0.24f))
            for (side in floatArrayOf(-1f, 1f)) {
                addTrim(
                    MeshBuilder.createCylinder(frontRad, frontRad, 0.18f, 14),
                    wheelWellDark,
                    tx = side * linerX, ty = wheelR, tz = frontZ,
                    rz = PI.toFloat() * 0.5f
                )
                addTrim(
                    MeshBuilder.createCylinder(rearRad, rearRad, 0.18f, 14),
                    wheelWellDark,
                    tx = side * linerX, ty = wheelR, tz = rearZ,
                    rz = PI.toFloat() * 0.5f
                )
            }
        }

        fun addFramedCabin(
            widthBot: Float,
            widthTop: Float,
            height: Float,
            lenBot: Float,
            lenTop: Float,
            centerY: Float,
            centerZ: Float,
            roofCapCol: Int = p,
            pillarCol: Int = p
        ) {
            val yBot = centerY - height * 0.5f
            val yTop = centerY + height * 0.5f
            val hwBot = widthBot * 0.5f
            val hwTop = widthTop * 0.5f
            val zFB = centerZ + lenBot * 0.5f
            val zFT = centerZ + lenTop * 0.5f
            val zRB = centerZ - lenBot * 0.5f
            val zRT = centerZ - lenTop * 0.5f
            val fc = CarMeshCollector(
                bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                p, darkTrim, chrome, tintedGlassParts = tintedGlassParts, glassParts = glassParts
            )
            CabinBuilder.assembleCabin(
                CabinSpec(
                    zFrontBot = zFB, yFrontBot = yBot, wFrontBot = hwBot,
                    zFrontTop = zFT, yFrontTop = yTop, wFrontTop = hwTop,
                    zRearBot = zRB, yRearBot = yBot, wRearBot = hwBot,
                    zRearTop = zRT, yRearTop = yTop, wRearTop = hwTop,
                    midRoofZ = centerZ, midRoofY = yTop + 0.015f, midRoofW = hwTop + 0.01f,
                    midBeltZ = centerZ, midBeltY = yBot, midBeltW = hwBot + 0.01f,
                    roofCrownY = 0.024f,
                    windshieldCrownZ = 0.026f,
                    rearGlassCrownZ = 0.020f,
                    aPillarWidthZ = 0.048f,
                    bPillarZ = centerZ + 0.04f,
                    bPillarWidthZ = 0.056f,
                    cPillarBotWidthZ = 0.115f,
                    cPillarTopWidthZ = 0.095f,
                    roofColor = roofCapCol,
                    pillarColor = pillarCol,
                    bPillarColor = darkTrim,
                    trimColor = darkTrim
                ),
                fc
            )
        }

        fun addDualExhausts(y: Float, z: Float, spanX: Float, twinPerSide: Boolean = false) {
            val xs = if (twinPerSide) floatArrayOf(-spanX, -spanX + 0.14f, spanX - 0.14f, spanX) else floatArrayOf(-spanX, spanX)
            for (ex in xs) {
                addChrome(MeshBuilder.createCylinder(0.056f, 0.056f, 0.22f, 14), chrome, tx = ex, ty = y, tz = z, rx = PI.toFloat() * 0.5f)
                // Machined rolled chrome tip lip at pipe exit
                addChrome(MeshBuilder.createTorus(0.048f, 0.009f, 6, 14), chrome, tx = ex, ty = y, tz = z - 0.11f)
                addTrim(MeshBuilder.createCylinder(0.039f, 0.039f, 0.232f, 12), 0xFF06080C.toInt(), tx = ex, ty = y, tz = z - 0.004f, rx = PI.toFloat() * 0.5f)
            }
        }

        fun addWipers(y: Float, z: Float, spanX: Float = 0.22f) {
            for (wx in floatArrayOf(-spanX, spanX * 0.65f)) {
                addTrim(MeshBuilder.createBox(0.28f, 0.016f, 0.022f), darkTrim, tx = wx, ty = y, tz = z, rz = 0.12f)
            }
        }

        fun addDoorDetails(
            halfX: Float,
            yMid: Float,
            zFrontShut: Float,
            zRearShut: Float,
            handleY: Float,
            handleZ: Float,
            useChromeHandles: Boolean = false
        ) {
            for (side in floatArrayOf(-1f, 1f)) {
                addTrim(MeshBuilder.createBox(0.009f, 0.38f, 0.008f), 0xFF090C11.toInt(), tx = side * (halfX - 0.001f), ty = yMid, tz = zFrontShut)
                addTrim(MeshBuilder.createBox(0.009f, 0.38f, 0.008f), 0xFF090C11.toInt(), tx = side * (halfX - 0.001f), ty = yMid, tz = zRearShut)
                // Recessed handle backing cup for realistic door shadow depth
                addTrim(MeshBuilder.createBox(0.008f, 0.044f, 0.15f), 0xFF090C11.toInt(), tx = side * (halfX + 0.001f), ty = handleY, tz = handleZ)
                if (useChromeHandles) {
                    addChrome(MeshBuilder.createTaperedBox(0.022f, 0.020f, 0.125f, 0.85f, 0.90f), chrome, tx = side * (halfX + 0.008f), ty = handleY, tz = handleZ)
                } else {
                    addTrim(MeshBuilder.createTaperedBox(0.020f, 0.020f, 0.125f, 0.85f, 0.90f), darkTrim, tx = side * (halfX + 0.008f), ty = handleY, tz = handleZ)
                }
            }
        }

        fun addStreetPlates(frontY: Float?, frontZ: Float?, rearY: Float?, rearZ: Float?, rearRx: Float = 0f) {
            val plates = mutableListOf<MeshData>()
            if (frontY != null && frontZ != null) {
                plates.add(MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.42f, 0.135f), ty = frontY, tz = frontZ))
            }
            if (rearY != null && rearZ != null) {
                plates.add(MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.42f, 0.135f), ty = rearY, tz = rearZ, ry = PI.toFloat(), rx = rearRx))
            }
            if (plates.isNotEmpty()) {
                extraDecals.add(15 to MeshBuilder.merge(plates))
            }
        }

        fun addSideMirrors(wHalf: Float, y: Float, z: Float, col: Int = p) {
            for (side in floatArrayOf(-1f, 1f)) {
                val mx = side * (wHalf + 0.070f)
                // Sleek angled triangular mount stalk + dark lower housing bezel
                addTrim(MeshBuilder.createTaperedBox(0.068f, 0.034f, 0.052f, 0.72f, 0.85f), darkTrim, tx = side * (wHalf - 0.004f), ty = y - 0.024f, tz = z + 0.012f, rz = -side * 0.28f)
                addBody(MeshBuilder.createTaperedBox(0.168f, 0.082f, 0.118f, 0.76f, 0.74f), col, tx = mx, ty = y, tz = z, ry = side * 0.14f)
                addTrim(MeshBuilder.createTaperedBox(0.156f, 0.022f, 0.104f, 0.80f, 0.78f), darkTrim, tx = mx, ty = y - 0.032f, tz = z, ry = side * 0.14f)
                // Reflective rear mirror glass face
                addChrome(MeshBuilder.createBox(0.132f, 0.058f, 0.010f), 0xFF9FB4CC.toInt(), tx = mx, ty = y + 0.002f, tz = z - 0.056f, ry = side * 0.14f)
            }
        }

        fun addRearWing(width: Float, heightY: Float, zPos: Float, wingCol: Int = s, swanNeck: Boolean = false) {
            addBody(MeshBuilder.createTaperedBox(width, 0.075f, 0.36f, 0.96f, 0.88f), wingCol, ty = heightY, tz = zPos, rx = -0.08f)
            // Endplates
            for (side in floatArrayOf(-1f, 1f)) {
                addBody(MeshBuilder.createBox(0.045f, 0.22f, 0.42f), wingCol, tx = side * (width * 0.5f), ty = heightY, tz = zPos)
                val strutY = if (swanNeck) heightY - 0.14f else heightY - 0.16f
                addTrim(MeshBuilder.createBox(0.06f, 0.30f, 0.18f), darkTrim, tx = side * (width * 0.28f), ty = strutY, tz = zPos + 0.02f)
            }
        }

        val beetleSkin = Catalog.getBeetleSkin(spec)

        return when (spec.bodyStyle) {
            CarBodyStyle.OPENWHEEL -> {
                McLarenSennaGeometry.assembleMcLarenSenna(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts, tintedGlassParts
                )
            }

            CarBodyStyle.WINGCAR -> {
                LamborghiniVenenoGeometry.assembleVeneno(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.FORDGT -> {
                FordGtGeometry.assembleFordGt(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.TRACKCAR -> {
                AstonValkyrieGeometry.assembleAstonValkyrie(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.HYPER -> {
                PorscheGeometry.assemblePorsche919Hybrid(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.GT -> {
                PorscheGeometry.assemblePorsche911(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.AGERAR -> {
                KoenigseggAgeraGeometry.assembleAgera(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.FUTURE -> {
                RimacNeveraGeometry.assembleNevera(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.SPORT -> {
                FerrariF40Geometry.assembleFerrariF40(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.TESTAROSSA_SPIDER -> {
                OutRunTestarossaGeometry.assembleTestarossaSpider(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.BEETLE -> {
                FuscaGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.UNO -> {
                UnoGeometry.assembleUno(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.ASTRA20, CarBodyStyle.ASTRAGT -> {
                AstraGeometry.assembleAstra(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.TORO -> {
                ToroGeometry.assembleToro(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.LOWRIDER -> {
                Impala64Geometry.assembleImpala64(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.KOMBI -> {
                KombiGeometry.assembleKombi(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.CROSSFOX -> {
                CrossFoxGeometry.assembleCrossFox(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.POPULAR -> {
                GolfGtiGeometry.assembleGolfGti(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.GOL99 -> {
                CeltaTunadoGeometry.assembleCeltaTunado(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, tintedGlassParts, glassParts
                )
            }

            CarBodyStyle.GOLGL, CarBodyStyle.GOL_QUADRADO_BR -> {
                GolQuadradoGeometry.assembleGolQuadrado(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts
                )
            }

            CarBodyStyle.AUDITTS -> {
                AudiTtsGeometry.assembleAudiTts(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.RALLY -> {
                ImprezaWrxGeometry.assembleImprezaWrx(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.DRIFT -> {
                SkylineR34Geometry.assembleSkylineR34(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.NSX -> {
                NsxTenseiGeometry.assembleNsxTensei(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.TOURING -> {
                BmwM3GtrGeometry.assembleBmwM3Gtr(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.PICKUP, CarBodyStyle.OFFROAD, CarBodyStyle.SUV, CarBodyStyle.RANGER_POLICE -> {
                OffroadAndRatGeometry.assembleOffroadUtility(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, glassParts, clearLensParts
                )
            }

            CarBodyStyle.SAVEIRO_PAREDAO -> {
                SaveiroParedaoGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.CAMARORAT -> {
                Camaro69Geometry.assembleCamaro69(
                    spec = spec,
                    bodyParts = bodyParts,
                    trimParts = trimParts,
                    headParts = headParts,
                    tailParts = tailParts,
                    chromeParts = chromeParts,
                    amberParts = amberParts,
                    glassParts = glassParts
                )
            }

            CarBodyStyle.RAT -> {
                OffroadAndRatGeometry.assembleRatRod(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts, glassParts
                )
            }

            CarBodyStyle.MUSCLE -> {
                DodgeCharger70Geometry.assembleCharger70(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.MUSTANG60 -> {
                Mustang60Geometry.assembleMustang60(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.WAGON -> {
                AudiRs6GtGeometry.assembleAudiRs6(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.ELBA -> {
                ElbaGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.VARIANT -> {
                VariantGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.KA_BARATINHA -> {
                FordKaGeometry.assembleFordKa(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, tintedGlassParts, glassParts, clearLensParts
                )
            }

            CarBodyStyle.CLIO_BR -> {
                ClioGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.PEUGEOT_206 -> {
                Peugeot205Geometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.PALIO_BR -> {
                PalioGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.FIESTA_CHORAO -> {
                FiestaGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.CELTA_BR -> {
                CeltaGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.CORSA_WIND -> {
                CorsaWindGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.PUNTO_BR -> {
                PuntoGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.BRASILIA -> {
                BrasiliaGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.CORCEL -> {
                CorcelIIGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.FIAT147 -> {
                Fiat147Geometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.CHEVETTE -> {
                ChevetteGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.PREMIO_BR -> {
                PremioGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.VOYAGE -> {
                VoyageGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.SEDAN_BR -> {
                PrismaGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            CarBodyStyle.OMEGA_V6 -> {
                BrazukaSedanGeometry.assemble(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }

            else -> {
                StreetClassicGeometry.assembleStreetClassic(
                    spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    extraDecals, glassParts, clearLensParts
                )
            }
        }
    }
}
