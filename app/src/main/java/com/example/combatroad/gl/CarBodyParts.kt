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
    val rearWheelWidth: Float = wheelWidth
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

        val radialSegs = 32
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
                addChrome(MeshBuilder.createCylinder(0.056f, 0.056f, 0.22f, 12), chrome, tx = ex, ty = y, tz = z, rx = PI.toFloat() * 0.5f)
                addTrim(MeshBuilder.createCylinder(0.039f, 0.039f, 0.232f, 10), 0xFF07090D.toInt(), tx = ex, ty = y, tz = z - 0.004f, rx = PI.toFloat() * 0.5f)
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
                addTrim(MeshBuilder.createBox(0.014f, 0.36f, 0.012f), 0xFF0B0E14.toInt(), tx = side * (halfX - 0.002f), ty = yMid, tz = zFrontShut)
                addTrim(MeshBuilder.createBox(0.014f, 0.36f, 0.012f), 0xFF0B0E14.toInt(), tx = side * (halfX - 0.002f), ty = yMid, tz = zRearShut)
                if (useChromeHandles) {
                    addChrome(MeshBuilder.createBox(0.024f, 0.024f, 0.13f), chrome, tx = side * (halfX + 0.004f), ty = handleY, tz = handleZ)
                } else {
                    addTrim(MeshBuilder.createBox(0.022f, 0.024f, 0.13f), darkTrim, tx = side * (halfX + 0.004f), ty = handleY, tz = handleZ)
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
                addTrim(MeshBuilder.createBox(0.055f, 0.048f, 0.055f), darkTrim, tx = side * (wHalf - 0.01f), ty = y - 0.025f, tz = z + 0.01f, rz = -side * 0.25f)
                addBody(MeshBuilder.createTaperedBox(0.165f, 0.086f, 0.12f, 0.78f, 0.76f), col, tx = side * (wHalf + 0.068f), ty = y, tz = z, ry = side * 0.12f)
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

            CarBodyStyle.BEETLE -> {
                if (spec.id.startsWith("vw-fusca-br")) {
                    FuscaGeometry.assemble(
                        spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                        extraDecals, glassParts, clearLensParts
                    )
                } else {
                val isRat = beetleSkin == BeetleSkin.RAT_ROD
                val brightCol = if (isRat) darkTrim else chrome

                // 1. Lower Beetle Body Tub + Waterfall Hood (Rat-Rod cuts the rear decklid open!)
                val fuscaLowerRibs = if (isRat) {
                    // Seat lower tub cleanly onto CabinSpec (yFrontBot=0.925, midBeltY=0.892, yRearBot=1.015)
                    // while keeping the cut-off rear decklid behind z=-1.16f for the exposed boxer engine!
                    listOf(
                        MeshBuilder.FuselageRib(-1.16f, 0.40f, 0.88f, 1.01f, 0.55f, 0.63f, 0.58f),
                        MeshBuilder.FuselageRib(-1.08f, 0.28f, 0.90f, 1.02f, 0.58f, 0.67f, 0.59f),
                        MeshBuilder.FuselageRib(-0.88f, 0.25f, 0.90f, 0.93f, 0.60f, 0.68f, 0.61f),
                        MeshBuilder.FuselageRib(-0.34f, 0.25f, 0.88f, 0.90f, 0.60f, 0.68f, 0.62f),
                        MeshBuilder.FuselageRib(0.36f, 0.25f, 0.88f, 0.91f, 0.59f, 0.67f, 0.60f),
                        MeshBuilder.FuselageRib(0.58f, 0.26f, 0.87f, 0.94f, 0.58f, 0.65f, 0.59f),
                        MeshBuilder.FuselageRib(0.74f, 0.26f, 0.86f, 0.94f, 0.56f, 0.63f, 0.51f),
                        MeshBuilder.FuselageRib(1.02f, 0.26f, 0.80f, 0.89f, 0.52f, 0.59f, 0.45f),
                        MeshBuilder.FuselageRib(1.38f, 0.27f, 0.68f, 0.77f, 0.46f, 0.53f, 0.38f),
                        MeshBuilder.FuselageRib(1.70f, 0.29f, 0.54f, 0.61f, 0.38f, 0.44f, 0.28f),
                        MeshBuilder.FuselageRib(1.90f, 0.32f, 0.42f, 0.47f, 0.30f, 0.34f, 0.20f)
                    )
                } else {
                    listOf(
                        MeshBuilder.FuselageRib(-1.90f, 0.30f, 0.54f, 0.60f, 0.40f, 0.48f, 0.36f),
                        MeshBuilder.FuselageRib(-1.72f, 0.28f, 0.72f, 0.85f, 0.50f, 0.60f, 0.48f),
                        MeshBuilder.FuselageRib(-1.40f, 0.26f, 0.82f, 1.05f, 0.56f, 0.65f, 0.51f),
                        MeshBuilder.FuselageRib(-1.14f, 0.26f, 0.96f, 1.12f, 0.58f, 0.67f, 0.50f),
                        MeshBuilder.FuselageRib(-0.88f, 0.25f, 0.91f, 0.93f, 0.60f, 0.68f, 0.54f),
                        MeshBuilder.FuselageRib(-0.34f, 0.25f, 0.88f, 0.88f, 0.60f, 0.68f, 0.55f),
                        MeshBuilder.FuselageRib(0.36f, 0.25f, 0.88f, 0.88f, 0.59f, 0.67f, 0.54f),
                        MeshBuilder.FuselageRib(0.58f, 0.26f, 0.87f, 0.94f, 0.58f, 0.65f, 0.53f),
                        MeshBuilder.FuselageRib(0.74f, 0.26f, 0.86f, 0.945f, 0.56f, 0.63f, 0.51f),
                        MeshBuilder.FuselageRib(1.02f, 0.26f, 0.80f, 0.90f, 0.52f, 0.59f, 0.45f),
                        MeshBuilder.FuselageRib(1.38f, 0.27f, 0.68f, 0.78f, 0.46f, 0.53f, 0.38f),
                        MeshBuilder.FuselageRib(1.70f, 0.29f, 0.54f, 0.62f, 0.38f, 0.44f, 0.28f),
                        MeshBuilder.FuselageRib(1.90f, 0.32f, 0.42f, 0.47f, 0.30f, 0.34f, 0.20f)
                    )
                }
                addBody(MeshBuilder.createLoftedRibs(fuscaLowerRibs), p)

                // Police white door contrasting panels
                if (beetleSkin == BeetleSkin.POLICE) {
                    addBody(MeshBuilder.createBox(1.37f, 0.50f, 0.92f), 0xFFF1F5F9.toInt(), ty = 0.61f, tz = 0.04f)
                }

                // 2. Watertight Rounded Beetle Greenhouse + Arched Roof + Symmetrical A, B, C Pillars + Quebra-Vento
                val collector = CarMeshCollector(
                    bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
                    p, darkTrim, brightCol, glassParts = glassParts
                )
                CabinBuilder.assembleCabin(
                    CabinSpec(
                        zFrontBot = 0.58f, yFrontBot = 0.925f, wFrontBot = 0.590f,
                        zFrontTop = 0.32f, yFrontTop = 1.385f, wFrontTop = 0.485f,
                        zRearBot = -1.10f, yRearBot = 1.015f, wRearBot = 0.575f,
                        zRearTop = -0.78f, yRearTop = 1.365f, wRearTop = 0.480f,
                        midRoofZ = -0.18f, midRoofY = 1.445f, midRoofW = 0.505f,
                        midBeltZ = -0.76f, midBeltY = 0.892f, midBeltW = 0.625f,
                        roofCrownY = 0.060f,
                        windshieldCrownZ = 0.042f,
                        rearGlassCrownZ = 0.032f,
                        aPillarWidthZ = 0.048f,
                        bPillarZ = -0.20f,
                        bPillarWidthZ = 0.064f,
                        cPillarBotWidthZ = 0.145f,
                        cPillarTopWidthZ = 0.115f,
                        ventPostZ = 0.16f,
                        roofColor = p,
                        pillarColor = p,
                        bPillarColor = p,
                        trimColor = darkTrim,
                        chromeColor = brightCol,
                        useChromeBeltTrim = !isRat
                    ),
                    collector
                )

                // Windshield wipers tucked cleanly above cowl
                for (wx in floatArrayOf(-0.22f, 0.16f)) {
                    addChrome(MeshBuilder.createBox(0.26f, 0.016f, 0.020f), brightCol, tx = wx, ty = 0.96f, tz = 0.59f, rz = 0.12f)
                }

                // Crisp door front/rear shut-lines, beltline spear & door handle
                for (side in floatArrayOf(-1f, 1f)) {
                    addTrim(MeshBuilder.createBox(0.020f, 0.46f, 0.014f), darkTrim, tx = side * 0.635f, ty = 0.60f, tz = 0.44f, rz = -side * 0.11f)
                    addTrim(MeshBuilder.createBox(0.020f, 0.46f, 0.014f), darkTrim, tx = side * 0.658f, ty = 0.60f, tz = -0.28f, rz = -side * 0.11f)
                    if (!isRat) {
                        addChrome(MeshBuilder.createBox(0.030f, 0.026f, 1.54f), brightCol, tx = side * 0.668f, ty = 0.855f, tz = -0.06f)
                    } else {
                        // Subtle weathered door sill & patina rub strip
                        addTrim(MeshBuilder.createBox(0.022f, 0.022f, 1.38f), darkTrim, tx = side * 0.665f, ty = 0.855f, tz = -0.14f)
                    }
                    addChrome(MeshBuilder.createBox(0.042f, 0.030f, 0.14f), brightCol, tx = side * 0.688f, ty = 0.79f, tz = -0.14f)
                }

                // Left & right classic round chrome wing mirrors on angled stalks
                for (side in floatArrayOf(-1f, 1f)) {
                    addChrome(MeshBuilder.createCylinder(0.015f, 0.015f, 0.16f, 8), brightCol, tx = side * 0.69f, ty = 0.94f, tz = 0.42f, rz = -side * 0.72f)
                    addChrome(MeshBuilder.createCylinder(0.072f, 0.072f, 0.044f, 14), brightCol, tx = side * 0.77f, ty = 0.99f, tz = 0.42f, rx = PI.toFloat() * 0.5f)
                }

                if (isRat) {
                    // =========================================================================
                    // RAT ROD BAJA FUSCA: Fenderless Open-Wheel + Exposed Rear Boxer + Roof Rack
                    // =========================================================================
                    val rustMetal = 0xFF4B3022.toInt()
                    val steelDark = 0xFF1F242D.toInt()
                    val alloySilver = 0xFFB8C4D4.toInt()
                    val exhaustWrap = 0xFFD6CEC2.toInt()
                    val redPulley = 0xFFDC2626.toInt()

                    // A. Exposed Front VW Beam Axle, Steering Linkage, Coilovers & Open Fender Frame
                    addTrim(MeshBuilder.createCylinder(0.042f, 0.042f, 1.36f, 10), steelDark, ty = 0.34f, tz = 1.24f, rz = PI.toFloat() * 0.5f)
                    addTrim(MeshBuilder.createCylinder(0.022f, 0.022f, 1.48f, 8), rustMetal, ty = 0.44f, tz = 1.19f, rz = PI.toFloat() * 0.5f)
                    for (side in floatArrayOf(-1f, 1f)) {
                        // Upper & lower tubular suspension control arms reaching wheel hubs
                        addTrim(MeshBuilder.createCylinder(0.024f, 0.024f, 0.48f, 8), steelDark, tx = side * 0.62f, ty = 0.33f, tz = 1.22f, rz = PI.toFloat() * 0.5f)
                        addTrim(MeshBuilder.createCylinder(0.018f, 0.018f, 0.46f, 8), steelDark, tx = side * 0.60f, ty = 0.42f, tz = 1.28f, rz = PI.toFloat() * 0.5f, ry = side * 0.24f)
                        // Coilover shock absorber tower (amber/rust coil + damper shaft)
                        addTrim(MeshBuilder.createCylinder(0.024f, 0.024f, 0.36f, 8), steelDark, tx = side * 0.54f, ty = 0.50f, tz = 1.22f, rz = side * 0.22f)
                        addTrim(MeshBuilder.createCylinder(0.036f, 0.036f, 0.16f, 10), 0xFFB45309.toInt(), tx = side * 0.53f, ty = 0.52f, tz = 1.22f, rz = side * 0.22f)
                        // Skeleton tubular fender brace arch anchored cleanly into nose/cowl
                        addTrim(MeshBuilder.createCylinder(0.014f, 0.014f, 0.52f, 8), rustMetal, tx = side * 0.54f, ty = 0.72f, tz = 1.24f, rx = 1.15f)
                        addTrim(MeshBuilder.createCylinder(0.014f, 0.014f, 0.44f, 8), rustMetal, tx = side * 0.55f, ty = 0.80f, tz = 0.94f, rx = 1.44f)
                        // Rear swing-axle tubes reaching wide staggered rear tires
                        addTrim(MeshBuilder.createCylinder(0.044f, 0.044f, 0.56f, 10), steelDark, tx = side * 0.60f, ty = 0.36f, tz = -1.22f, rz = PI.toFloat() * 0.5f)
                        addTrim(MeshBuilder.createCylinder(0.026f, 0.026f, 0.38f, 8), 0xFFB45309.toInt(), tx = side * 0.58f, ty = 0.54f, tz = -1.24f, rz = side * 0.20f)
                    }

                    // B. Front Hood Welded Spine & Studs Ridge (hugging curved hood from cowl z=0.74 to nose z=1.82)
                    addTrim(MeshBuilder.createBox(0.028f, 0.026f, 1.10f), steelDark, ty = 0.755f, tz = 1.32f, rx = 0.39f)
                    for (si in 0 until 8) {
                        val sz = 0.86f + si * 0.130f
                        val sy = 0.92f - si * 0.052f
                        addTrim(
                            MeshBuilder.createBox(0.018f, 0.058f, 0.022f),
                            rustMetal,
                            ty = sy, tz = sz, rx = 0.39f
                        )
                    }

                    // C. Low-Bracket Mounted Weathered Round Headlights Beside Nose (anchored into lower front apron)
                    for (side in floatArrayOf(-1f, 1f)) {
                        addTrim(MeshBuilder.createCylinder(0.018f, 0.018f, 0.24f, 8), steelDark, tx = side * 0.42f, ty = 0.54f, tz = 1.56f, rz = PI.toFloat() * 0.5f)
                        addTrim(MeshBuilder.createCylinder(0.118f, 0.105f, 0.13f, 14), rustMetal, tx = side * 0.52f, ty = 0.55f, tz = 1.62f, rx = PI.toFloat() * 0.5f - 0.10f)
                        addChrome(MeshBuilder.createTorus(0.114f, 0.014f, 6, 16), alloySilver, tx = side * 0.52f, ty = 0.555f, tz = 1.685f, rx = -0.10f)
                        addHead(MeshBuilder.createCylinder(0.100f, 0.100f, 0.04f, 14), 0xFFFFF4CC.toInt(), tx = side * 0.52f, ty = 0.555f, tz = 1.685f, rx = PI.toFloat() * 0.5f - 0.10f)
                    }

                    // D. Rear Window Horizontal Venetian Louvers (Veneziana) + Cooling Louvers + "TWP-24-90" Plate
                    val louverSlats = listOf(
                        -0.84f to 1.305f,
                        -0.89f to 1.245f,
                        -0.94f to 1.185f,
                        -0.99f to 1.125f,
                        -1.04f to 1.065f
                    )
                    for ((lz, ly) in louverSlats) {
                        addTrim(MeshBuilder.createBox(0.84f, 0.014f, 0.056f), steelDark, ty = ly, tz = lz, rx = -0.32f)
                    }
                    // Rear air-intake vent slots below window & recessed dark engine firewall
                    addTrim(MeshBuilder.createBox(0.74f, 0.045f, 0.03f), steelDark, ty = 0.99f, tz = -1.125f)
                    addTrim(MeshBuilder.createBox(1.18f, 0.58f, 0.12f), 0xFF0A0D12.toInt(), ty = 0.62f, tz = -1.21f)
                    // "TWP-24-90" vintage plate mounted directly above exposed fan shroud
                    extraDecals.add(
                        17 to MeshBuilder.transformMesh(
                            MeshBuilder.createPlaneXY(0.46f, 0.15f),
                            ty = 0.92f, tz = -1.23f, ry = PI.toFloat(), rx = -0.18f
                        )
                    )

                    // E. Full Exposed Rear Air-Cooled Flat-4 VW Boxer Engine + Curved Dual Exhaust Headers & Megaphones
                    // Lower aluminum crankcase + sump + top alternator stand
                    addTrim(MeshBuilder.createBox(0.46f, 0.34f, 0.44f), steelDark, ty = 0.44f, tz = -1.46f)
                    addChrome(MeshBuilder.createCylinder(0.095f, 0.095f, 0.24f, 12), alloySilver, ty = 0.66f, tz = -1.52f, rx = PI.toFloat() * 0.5f)
                    // Iconic VW Doghouse Cooling Fan Shroud
                    addChrome(MeshBuilder.createCylinder(0.24f, 0.24f, 0.18f, 18), alloySilver, ty = 0.72f, tz = -1.42f, rx = PI.toFloat() * 0.5f)
                    addTrim(MeshBuilder.createCylinder(0.18f, 0.18f, 0.19f, 14), 0xFF0A0D12.toInt(), ty = 0.72f, tz = -1.43f, rx = PI.toFloat() * 0.5f)
                    // Red anodized alternator & crank pulleys + drive belt ribs
                    addBody(MeshBuilder.createCylinder(0.088f, 0.088f, 0.065f, 14), redPulley, ty = 0.66f, tz = -1.66f, rx = PI.toFloat() * 0.5f)
                    addBody(MeshBuilder.createCylinder(0.062f, 0.062f, 0.055f, 12), steelDark, ty = 0.44f, tz = -1.70f, rx = PI.toFloat() * 0.5f)
                    addTrim(MeshBuilder.createBox(0.026f, 0.26f, 0.022f), 0xFF07090D.toInt(), ty = 0.55f, tz = -1.675f, rx = -0.14f)
                    // Twin opposed cylinder banks, finned heads, alloy valve covers & carb intake stacks
                    for (side in floatArrayOf(-1f, 1f)) {
                        addTrim(MeshBuilder.createBox(0.28f, 0.20f, 0.34f), steelDark, tx = side * 0.36f, ty = 0.50f, tz = -1.48f)
                        addChrome(MeshBuilder.createBox(0.08f, 0.14f, 0.32f), alloySilver, tx = side * 0.52f, ty = 0.50f, tz = -1.48f)
                        // Finned air-cooled cooling ribs
                        for (fz in floatArrayOf(-1.38f, -1.45f, -1.52f, -1.59f)) {
                            addChrome(MeshBuilder.createBox(0.24f, 0.22f, 0.018f), alloySilver, tx = side * 0.36f, ty = 0.51f, tz = fz)
                        }
                        // Intake manifold runner + air filter stack
                        addChrome(MeshBuilder.createCylinder(0.032f, 0.032f, 0.24f, 10), alloySilver, tx = side * 0.28f, ty = 0.72f, tz = -1.48f, rz = side * 0.28f)
                        addTrim(MeshBuilder.createCylinder(0.068f, 0.055f, 0.095f, 12), 0xFF141820.toInt(), tx = side * 0.32f, ty = 0.86f, tz = -1.48f)
                        // Compact Rat-Rod oval red/amber taillights tucked beside cylinder heads
                        addTrim(MeshBuilder.createBox(0.095f, 0.075f, 0.06f), steelDark, tx = side * 0.56f, ty = 0.68f, tz = -1.24f)
                        addTail(MeshBuilder.createCylinder(0.036f, 0.036f, 0.04f, 10), 0xFFEF4444.toInt(), tx = side * 0.56f, ty = 0.68f, tz = -1.27f, rx = PI.toFloat() * 0.5f)
                        // Curved heat-wrapped dual exhaust headers + angled megaphone exhaust mufflers
                        addTrim(MeshBuilder.createCylinder(0.036f, 0.036f, 0.42f, 10), exhaustWrap, tx = side * 0.26f, ty = 0.34f, tz = -1.66f, rx = 1.25f, ry = side * 0.42f)
                        addTrim(MeshBuilder.createCylinder(0.038f, 0.038f, 0.36f, 10), exhaustWrap, tx = side * 0.16f, ty = 0.27f, tz = -1.78f, rz = PI.toFloat() * 0.5f - side * 0.22f)
                        addChrome(MeshBuilder.createCylinder(0.052f, 0.038f, 0.34f, 12), 0xFF475569.toInt(), tx = side * 0.34f, ty = 0.28f, tz = -1.94f, rx = PI.toFloat() * 0.5f, ry = side * 0.18f)
                        addTrim(MeshBuilder.createCylinder(0.038f, 0.038f, 0.35f, 10), 0xFF07090D.toInt(), tx = side * 0.34f, ty = 0.28f, tz = -1.945f, rx = PI.toFloat() * 0.5f, ry = side * 0.18f)
                    }

                    // F. Vintage Tubular Steel Roof Rack + Strapped Off-Road Spare Wheel
                    val rackY = 1.49f
                    for (side in floatArrayOf(-1f, 1f)) {
                        // Perimeter side rails + upper guard rail
                        addTrim(MeshBuilder.createCylinder(0.015f, 0.015f, 1.04f, 8), steelDark, tx = side * 0.44f, ty = rackY + 0.045f, tz = -0.24f, rx = PI.toFloat() * 0.5f)
                        addTrim(MeshBuilder.createCylinder(0.013f, 0.013f, 0.96f, 8), steelDark, tx = side * 0.44f, ty = rackY + 0.105f, tz = -0.24f, rx = PI.toFloat() * 0.5f)
                        // Gutter clamp stanchions extending firmly down onto the arched roof gutters (~y=1.39m)
                        for (rzPos in floatArrayOf(0.14f, -0.62f)) {
                            addTrim(MeshBuilder.createBox(0.030f, 0.16f, 0.038f), steelDark, tx = side * 0.47f, ty = rackY - 0.04f, tz = rzPos, rz = side * 0.18f)
                        }
                    }
                    // Front/rear hoop rails & 5 crossbars
                    for (rzBar in floatArrayOf(0.24f, 0.02f, -0.20f, -0.44f, -0.68f)) {
                        addTrim(MeshBuilder.createCylinder(0.013f, 0.013f, 0.88f, 8), steelDark, ty = rackY + 0.04f, tz = rzBar, rz = PI.toFloat() * 0.5f)
                    }
                    addTrim(MeshBuilder.createCylinder(0.014f, 0.014f, 0.88f, 8), steelDark, ty = rackY + 0.105f, tz = 0.24f, rz = PI.toFloat() * 0.5f)
                    addTrim(MeshBuilder.createCylinder(0.014f, 0.014f, 0.88f, 8), steelDark, ty = rackY + 0.105f, tz = -0.70f, rz = PI.toFloat() * 0.5f)

                    // Chunky off-road spare tire strapped onto roof rack
                    val spareY = rackY + 0.13f
                    val spareZ = -0.34f
                    val spareTilt = -0.14f
                    addTrim(MeshBuilder.createTorus(0.23f, 0.105f, 12, 20), 0xFF13161C.toInt(), ty = spareY, tz = spareZ, rx = PI.toFloat() * 0.5f + spareTilt)
                    addTrim(MeshBuilder.createCylinder(0.155f, 0.155f, 0.14f, 16), steelDark, ty = spareY, tz = spareZ, rx = spareTilt)
                    addChrome(MeshBuilder.createCylinder(0.055f, 0.055f, 0.155f, 10), 0xFF64748B.toInt(), ty = spareY, tz = spareZ, rx = spareTilt)
                    // Spare tire tie-down strap
                    addTrim(MeshBuilder.createBox(0.052f, 0.21f, 0.68f), 0xFF78350F.toInt(), ty = spareY + 0.01f, tz = spareZ, rx = spareTilt)

                    // Underbody floor pan
                    addTrim(MeshBuilder.createBox(0.96f, 0.08f, 2.32f), wheelWellDark, ty = 0.28f, tz = -0.06f)
                } else {
                    // =========================================================================
                    // CLASSIC / BUMBLEBEE / HERBIE / POLICE / TUNED FUSCA (Anatomical Pontoon Fenders)
                    // =========================================================================
                    val sortedTubRibs = fuscaLowerRibs.sortedBy { it.z }
                    val tubWidthAtZ: (Float) -> Float = { qz ->
                        when {
                            qz <= sortedTubRibs.first().z -> sortedTubRibs.first().hwBelt
                            qz >= sortedTubRibs.last().z -> sortedTubRibs.last().hwBelt
                            else -> {
                                var w = sortedTubRibs.first().hwBelt
                                for (ri in 0 until sortedTubRibs.size - 1) {
                                    val r0 = sortedTubRibs[ri]
                                    val r1 = sortedTubRibs[ri + 1]
                                    if (qz >= r0.z && qz <= r1.z) {
                                        val f = (qz - r0.z) / max(0.001f, r1.z - r0.z)
                                        w = r0.hwBelt + (r1.hwBelt - r0.hwBelt) * f
                                        break
                                    }
                                }
                                w
                            }
                        }
                    }
                    for (side in floatArrayOf(-1f, 1f)) {
                        addBody(
                            MeshBuilder.createBeetlePontoonFender(
                                sideSign = side, isFront = true,
                                centerZ = 1.22f, wheelY = 0.35f, archRadius = 0.415f,
                                tubWidthAtZ = tubWidthAtZ, segs = 26
                            ), p
                        )
                        addBody(
                            MeshBuilder.createBeetlePontoonFender(
                                sideSign = side, isFront = false,
                                centerZ = -1.22f, wheelY = 0.35f, archRadius = 0.415f,
                                tubWidthAtZ = tubWidthAtZ, segs = 26
                            ), p
                        )
                        // Recessed dark inner wheel-well backing strictly inside fenders (no poking cylinders)
                        for (wz in floatArrayOf(1.22f, -1.22f)) {
                            addTrim(
                                MeshBuilder.createCylinder(0.39f, 0.39f, 0.14f, 16),
                                0xFF0A0D12.toInt(), tx = side * 0.56f, ty = 0.35f, tz = wz, rz = PI.toFloat() * 0.5f
                            )
                        }
                        // Running boards (estribos) + chrome outer rocker trim meeting fender ends flush
                        addTrim(MeshBuilder.createBox(0.34f, 0.068f, 1.72f), darkTrim, tx = side * 0.72f, ty = 0.27f, tz = 0f)
                        addChrome(MeshBuilder.createBox(0.03f, 0.032f, 1.70f), brightCol, tx = side * 0.895f, ty = 0.28f, tz = 0f)
                    }
                    // Inner dark underbody tub sculpted cleanly beneath sloped Beetle hood/deck (zero protrusion!)
                    addTrim(
                        MeshBuilder.createSlopedUnderbodyTub(
                            width = 1.02f, yBottom = 0.28f,
                            zRear = -1.66f, yRearTop = 0.54f, zRearTop = -1.10f,
                            yBeltMid = 0.64f, zCowl = 0.58f, yCowlTop = 0.62f,
                            zFront = 1.66f, yFrontTop = 0.42f, topTaperX = 0.16f
                        ),
                        wheelWellDark
                    )

                    // Front hood center chrome spear + vertical hood latch handle
                    addChrome(MeshBuilder.createBox(0.030f, 0.020f, 0.74f), brightCol, ty = 0.82f, tz = 1.24f, rx = 0.28f)
                    addChrome(MeshBuilder.createBox(0.040f, 0.070f, 0.085f), brightCol, ty = 0.61f, tz = 1.74f, rx = 0.48f)

                    // Rear engine lid louver vents + decklid chrome T-handle
                    for (louverZ in floatArrayOf(-1.26f, -1.32f, -1.38f)) {
                        addTrim(MeshBuilder.createBox(0.52f, 0.020f, 0.024f), darkTrim, ty = 1.07f - (louverZ + 1.26f) * 0.56f, tz = louverZ)
                    }
                    addChrome(MeshBuilder.createBox(0.045f, 0.055f, 0.08f), brightCol, ty = 0.74f, tz = -1.80f)

                    // 5. Authentic Tubular Chrome Double Bumpers w/ Overriders (Front & Rear, swept cleanly around fenders!)
                    for (endSign in floatArrayOf(1f, -1f)) {
                        val bz = endSign * 1.99f
                        addChrome(MeshBuilder.createBox(1.52f, 0.11f, 0.08f), brightCol, ty = 0.36f, tz = bz)
                        for (side in floatArrayOf(-1f, 1f)) {
                            addChrome(
                                MeshBuilder.createBox(0.26f, 0.105f, 0.075f),
                                brightCol,
                                tx = side * 0.870f,
                                ty = 0.36f,
                                tz = bz - endSign * 0.052f,
                                ry = side * endSign * 0.42f
                            )
                            addChrome(MeshBuilder.createCapsule(0.042f, 0.22f), brightCol, tx = side * 0.42f, ty = 0.41f, tz = bz + endSign * 0.025f)
                            addChrome(MeshBuilder.createCylinder(0.020f, 0.020f, 0.18f, 8), brightCol, tx = side * 0.82f, ty = 0.45f, tz = bz - endSign * 0.01f)
                        }
                        addChrome(MeshBuilder.createCylinder(0.022f, 0.022f, 1.66f, 10), brightCol, ty = 0.535f, tz = bz + endSign * 0.025f, rz = PI.toFloat() * 0.5f)
                    }

                    // 6. Front Fender "Olho de Boi" Round Chrome Headlights w/ Clear Glass Lens + Top-Fender Bullet Amber Signals + Rear Taillights
                    val headCol = if (beetleSkin == BeetleSkin.TUNED_XENON) 0xFF7DD3FC.toInt() else 0xFFFFF8DC.toInt()
                    for (side in floatArrayOf(-1f, 1f)) {
                        addTrim(MeshBuilder.createCylinder(0.142f, 0.142f, 0.14f, 16), grilleDark, tx = side * 0.72f, ty = 0.625f, tz = 1.71f, rx = PI.toFloat() * 0.5f - 0.24f)
                        addChrome(MeshBuilder.createCylinder(0.158f, 0.158f, 0.16f, 18), brightCol, tx = side * 0.72f, ty = 0.625f, tz = 1.70f, rx = PI.toFloat() * 0.5f - 0.24f)
                        addHead(MeshBuilder.createCylinder(0.128f, 0.128f, 0.06f, 18), headCol, tx = side * 0.72f, ty = 0.635f, tz = 1.775f, rx = PI.toFloat() * 0.5f - 0.24f)
                        addClearLens(MeshBuilder.createCylinder(0.136f, 0.136f, 0.032f, 18), 0xFFE6F3FF.toInt(), tx = side * 0.72f, ty = 0.640f, tz = 1.805f, rx = PI.toFloat() * 0.5f - 0.24f)

                        // Bullet amber turn signal seated squarely on top of front fender arch
                        addChrome(MeshBuilder.createCylinder(0.044f, 0.058f, 0.14f, 10), brightCol, tx = side * 0.73f, ty = 0.875f, tz = 1.38f, rx = PI.toFloat() * 0.5f)
                        addAmber(MeshBuilder.createSphere(0.048f, 10, 8), 0xFFF59E0B.toInt(), tx = side * 0.73f, ty = 0.88f, tz = 1.45f)

                        // Rear taillight housing nested cleanly into curved rear fender slope
                        addChrome(MeshBuilder.createBox(0.13f, 0.24f, 0.10f), brightCol, tx = side * 0.73f, ty = 0.59f, tz = -1.75f)
                        addTail(MeshBuilder.createBox(0.10f, 0.14f, 0.08f), 0xFFEF4444.toInt(), tx = side * 0.73f, ty = 0.55f, tz = -1.79f)
                        addAmber(MeshBuilder.createBox(0.10f, 0.07f, 0.08f), 0xFFF59E0B.toInt(), tx = side * 0.73f, ty = 0.65f, tz = -1.79f)
                    }

                    // Dual VW pea-shooter chrome exhaust tailpipes w/ dark inner bores
                    addChrome(MeshBuilder.createCylinder(0.038f, 0.038f, 0.24f, 12), brightCol, tx = -0.32f, ty = 0.26f, tz = -1.96f, rx = PI.toFloat() * 0.5f)
                    addChrome(MeshBuilder.createCylinder(0.038f, 0.038f, 0.24f, 12), brightCol, tx = 0.32f, ty = 0.26f, tz = -1.96f, rx = PI.toFloat() * 0.5f)
                    addTrim(MeshBuilder.createCylinder(0.024f, 0.024f, 0.25f, 10), 0xFF07090D.toInt(), tx = -0.32f, ty = 0.26f, tz = -1.964f, rx = PI.toFloat() * 0.5f)
                    addTrim(MeshBuilder.createCylinder(0.024f, 0.024f, 0.25f, 10), 0xFF07090D.toInt(), tx = 0.32f, ty = 0.26f, tz = -1.964f, rx = PI.toFloat() * 0.5f)

                    // 6. Skin-specific accessories (Taxi roof sign, Tuned Xenon whale tail, Bumblebee Autobot emblem)
                    if (beetleSkin == BeetleSkin.TAXI) {
                        addHead(MeshBuilder.createBox(0.44f, 0.16f, 0.22f), gold, ty = 1.56f, tz = 0.04f)
                    } else if (beetleSkin == BeetleSkin.TUNED_XENON) {
                        addRearWing(1.48f, 1.06f, -1.72f, wingCol = s)
                    } else if (beetleSkin == BeetleSkin.BUMBLEBEE) {
                        // Iconic Autobot Crest on front hood slope + clean front door badges
                        val hoodBadge = MeshBuilder.transformMesh(
                            MeshBuilder.createPlaneXY(0.24f, 0.24f),
                            ty = 0.715f, tz = 1.56f, rx = -1.08f
                        )
                        val leftDoorBadge = MeshBuilder.transformMesh(
                            MeshBuilder.createPlaneXY(0.15f, 0.15f),
                            tx = -0.646f, ty = 0.74f, tz = 0.34f, ry = -PI.toFloat() * 0.5f, rz = 0.18f
                        )
                        val rightDoorBadge = MeshBuilder.transformMesh(
                            MeshBuilder.createPlaneXY(0.15f, 0.15f),
                            tx = 0.646f, ty = 0.74f, tz = 0.34f, ry = PI.toFloat() * 0.5f, rz = -0.18f
                        )
                        extraDecals.add(16 to MeshBuilder.merge(listOf(hoodBadge, leftDoorBadge, rightDoorBadge)))
                    }

                    // 7. Mercosul Brazilian License Plate ("RLS1A20") below front bumper + on rear decklid
                    val frontPlate = MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.46f, 0.15f), ty = 0.27f, tz = 2.025f)
                    val rearPlate = MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.42f, 0.14f), ty = 0.65f, tz = -1.84f, ry = PI.toFloat(), rx = -0.34f)
                    extraDecals.add(5 to MeshBuilder.merge(listOf(frontPlate, rearPlate)))
                }

                // 8. Conformal Herbie #53 Hood Racing Stripes & Both Door Roundels (ZERO flat floating box!)
                if (beetleSkin == BeetleSkin.HERBIE) {
                    // Build curved hood decal conforming strictly to ribs 8..12 (+0.015m surface offset)
                    val hoodSlices = listOf(
                        Triple(0.68f, 0.975f, 0.48f),
                        Triple(0.86f, 0.948f, 0.45f),
                        Triple(1.04f, 0.916f, 0.42f),
                        Triple(1.22f, 0.862f, 0.39f),
                        Triple(1.40f, 0.794f, 0.36f),
                        Triple(1.58f, 0.712f, 0.32f),
                        Triple(1.74f, 0.625f, 0.28f),
                        Triple(1.86f, 0.545f, 0.23f)
                    )
                    val hv = ArrayList<Float>()
                    val hi = ArrayList<Int>()
                    val maxHalfU = 0.46f
                    for (si in hoodSlices.indices) {
                        val (hz, hy, hw) = hoodSlices[si]
                        val vTex = si.toFloat() / (hoodSlices.size - 1)
                        val sideY = hy - 0.032f
                        // Left edge, left-crown, center, right-crown, right edge
                        val xs = floatArrayOf(-hw, -hw * 0.5f, 0f, hw * 0.5f, hw)
                        val ys = floatArrayOf(sideY, hy - 0.008f, hy, hy - 0.008f, sideY)
                        for (c in 0 until 5) {
                            val uTex = 0.5f + (xs[c] / (2f * maxHalfU))
                            hv.addAll(listOf(xs[c], ys[c], hz, 0f, 0.92f, 0.39f, uTex.coerceIn(0f, 1f), vTex))
                        }
                        if (si < hoodSlices.size - 1) {
                            val row0 = si * 5; val row1 = (si + 1) * 5
                            for (c in 0 until 4) {
                                hi.addAll(listOf(row0 + c, row1 + c, row1 + c + 1, row0 + c, row1 + c + 1, row0 + c + 1))
                            }
                        }
                    }
                    extraDecals.add(1 to MeshData(hv.toFloatArray(), hi.toIntArray()))

                    // Left & Right Door #53 roundels hugging exact door tumblehome angle
                    fun makeDoorRoundel(side: Float): MeshData {
                        val xBot = side * 0.634f; val xTop = side * 0.688f
                        val yBot = 0.36f; val yTop = 0.84f
                        val zBack = -0.22f; val zFront = 0.28f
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
                    extraDecals.add(4 to MeshBuilder.merge(listOf(makeDoorRoundel(-1f), makeDoorRoundel(1f))))
                }

                val wStyle = when (beetleSkin) {
                    BeetleSkin.HERBIE, BeetleSkin.CLASSIC, BeetleSkin.AZUL, BeetleSkin.POLICE, BeetleSkin.TAXI -> WheelStyle.BABY_MOON
                    BeetleSkin.RAT_ROD -> WheelStyle.RAT_LUG
                    BeetleSkin.TUNED_XENON, BeetleSkin.BUMBLEBEE -> WheelStyle.FORGED_SPOKE
                }
                if (isRat) {
                    CarBlueprint(
                        style = spec.bodyStyle,
                        wheelStyle = wStyle,
                        wheelRadius = 0.368f,
                        wheelWidth = 0.25f,
                        wheelTrackX = 0.87f,
                        frontAxleZ = 1.22f,
                        rearAxleZ = -1.22f,
                        roofY = 1.50f,
                        hoodY = 0.92f,
                        lengthZ = 3.92f,
                        rearWheelWidth = 0.38f
                    )
                } else {
                    CarBlueprint(spec.bodyStyle, wStyle, 0.35f, 0.26f, 0.80f, 1.22f, -1.22f, 1.50f, 0.94f, 3.88f)
                }
                }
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
