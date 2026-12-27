package com.example.combatroad.gl

import android.opengl.Matrix
import com.example.combatroad.game.TrackMath
import com.example.combatroad.model.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Rebuilt procedural rural sunset farmland world for Fazenda Aurora GP ("fazenda-nordschleife"):
 * - Continuous unbroken 3-rail wooden post-and-rail fences lining both sides of the dirt road
 * - Crisp white/black reflective roadside delineator posts & wild golden grass tufts along fence bases
 * - Sturdy wooden figure-8 bridge ("ponte de madeira") guardrails, timber entrance portals & warm amber lanterns
 * - Classic red wooden barns with white trim, X-braced doors & corrugated metal grain silos
 * - White/cream farmhouses with dark gable roofs & warm glowing sunset windows
 * - Steel-lattice A-frame farm windmills ("moinhos") with animated multi-blade turbine wheels & tail vanes
 * - Prominent row of tall white 3-blade wind-energy turbines ("torres de energia eólica") along sunset ridges
 * - Low-poly faceted deciduous farm trees (olive/moss/forest green), round golden hay bales & grazing cattle herds
 * - Mud-bog warning markers & shimmering eastern horizon river.
 */
object FarmWorldBuilder {

    private data class SpinningRotor(
        val x: Float,
        val y: Float,
        val z: Float,
        val yawDeg: Float,
        val scale: Float,
        val speedDegPerSec: Float,
        val phaseDeg: Float,
        val isWindmill: Boolean
    )

    private var turbineRotorMesh: Mesh? = null
    private var windmillWheelMesh: Mesh? = null
    private val rotors = mutableListOf<SpinningRotor>()

    fun resetSceneState() {
        rotors.clear()
    }

    private fun ensureAnimatedMeshes() {
        if (turbineRotorMesh == null) {
            val parts = mutableListOf<MeshData>()
            val white = 0xFFF4F6F9.toInt()
            val hubShade = 0xFFDDE3EC.toInt()
            val redTip = 0xFFDC2626.toInt()
            // Sleek aerodynamic spinner hub pointing forward (+Z)
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createCone(1.15f, 3.0f, 10), rx = PI.toFloat() * 0.5f, tz = 1.25f),
                    hubShade
                )
            )
            // 3 tall clean tapered blades with subtle red wingtip accents
            for (k in 0 until 3) {
                val ang = k * (2f * PI.toFloat() / 3f)
                val blade = MeshBuilder.createTaperedBox(1.05f, 21.0f, 0.34f, 0.34f, 0.48f)
                val tip = MeshBuilder.createTaperedBox(0.42f, 2.4f, 0.22f, 0.52f, 0.65f)
                parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(blade, ty = 10.6f, rz = ang), white))
                parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(tip, ty = 22.0f, rz = ang), redTip))
            }
            turbineRotorMesh = MeshBuilder.merge(parts, forceColors = true).toMesh()
        }
        if (windmillWheelMesh == null) {
            val parts = mutableListOf<MeshData>()
            val steel = 0xFFA1ACBA.toInt()
            val darkSteel = 0xFF4B5563.toInt()
            val rimCol = 0xFF6B4423.toInt()
            parts.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.44f, 0.50f, 0.9f, 10), rx = PI.toFloat() * 0.5f),
                    darkSteel
                )
            )
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(3.8f, 0.12f, 6, 18)), rimCol))
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(2.2f, 0.08f, 6, 14)), darkSteel))
            for (k in 0 until 14) {
                val ang = k * (2f * PI.toFloat() / 14f)
                val blade = MeshBuilder.createBox(0.56f, 3.2f, 0.08f)
                parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(blade, ty = 2.2f, ry = 0.32f, rz = ang), steel))
            }
            windmillWheelMesh = MeshBuilder.merge(parts, forceColors = true).toMesh()
        }
    }

    fun disposeAnimatedMeshes() {
        turbineRotorMesh?.dispose(); turbineRotorMesh = null
        windmillWheelMesh?.dispose(); windmillWheelMesh = null
        rotors.clear()
    }

    fun appendFarmChunk(
        spec: TrackSpec,
        samples: List<TrackSample>,
        startIdx: Int,
        endIdx: Int,
        halfW: Float,
        rng: Random,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>
    ) {
        val woodDark = 0xFF5A3921.toInt()
        val woodMid = 0xFF7B4F2C.toInt()
        val woodLight = 0xFF9C6B3D.toInt()
        val hay = 0xFFD99A2E.toInt()
        val hayTop = 0xFFE8B44C.toInt()
        val rock = 0xFF6B655D.toInt()
        val delinWhite = 0xFFF1F5F9.toInt()
        val delinBlack = 0xFF1F2937.toInt()
        val grassGold = 0xFF9E8D38.toInt()
        val grassOlive = 0xFF767A34.toInt()

        val n = samples.size
        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i.toFloat() / max(1, n - 1)
            val yaw = atan2(s.tx, s.tz)
            val isBridge = TrackMath.isProgressInZones(prog, spec.viaductZones)
            val isJumpGap = TrackMath.isProgressInZones(prog, spec.jumpZones)
            val isMud = TrackMath.isProgressInZones(prog, spec.mudZones)

            val prevProg = ((i - 1 + n) % n).toFloat() / max(1, n - 1)
            val nextProg = ((i + 1) % n).toFloat() / max(1, n - 1)
            val prevBridge = TrackMath.isProgressInZones(prevProg, spec.viaductZones)
            val nextBridge = TrackMath.isProgressInZones(nextProg, spec.viaductZones)
            val prevJump = TrackMath.isProgressInZones(prevProg, spec.jumpZones)
            val nextJump = TrackMath.isProgressInZones(nextProg, spec.jumpZones)

            // 1. Sturdy wooden bridge ("ponte quebrada de madeira") side railings, posts, portals & dramatic jump break!
            if (isBridge) {
                if (!prevBridge) {
                    buildTimberBridgePortal(structs, emissives, s, halfW)
                }
                if (!nextBridge) {
                    buildTimberBridgePortal(structs, emissives, s, halfW)
                }
                if (isJumpGap) {
                    if (!prevJump) {
                        buildBrokenWoodBridgeLip(structs, emissives, samples, i, s, halfW, isLaunchSide = true)
                    }
                    if (!nextJump) {
                        buildBrokenWoodBridgeLip(structs, emissives, samples, i, s, halfW, isLaunchSide = false)
                    }
                }
                if (!isJumpGap && i % 2 == 0) {
                    val sNext = samples[(i + 2) % n]
                    val next2Jump = TrackMath.isProgressInZones(((i + 2) % n).toFloat() / max(1, n - 1), spec.jumpZones)
                    val railDist = halfW + 1.05f
                    for (side in floatArrayOf(-1f, 1f)) {
                        val px = s.x + s.rx * side * railDist
                        val py = s.y + s.ry * side * railDist
                        val pz = s.z + s.rz * side * railDist
                        // Heavy bridge timber post
                        structs.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createBox(0.36f, 1.95f, 0.36f),
                                    tx = px, ty = py + 0.88f, tz = pz, ry = yaw
                                ),
                                woodDark
                            )
                        )
                        // Subtle warm bridge lantern crowning every 8th sample
                        if (i % 8 == 0) {
                            structs.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.46f, 0.14f, 0.46f), tx = px, ty = py + 1.92f, tz = pz, ry = yaw),
                                    woodDark
                                )
                            )
                            emissives.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.28f, 0.28f, 0.28f), tx = px, ty = py + 1.72f, tz = pz, ry = yaw),
                                    0xFFFFCF70.toInt()
                                )
                            )
                        }
                        // Continuous timber rails connecting cleanly to next bridge post (stop cleanly at the break!)
                        if (!nextJump && !next2Jump && (nextBridge || TrackMath.isProgressInZones(((i + 2) % n).toFloat() / max(1, n - 1), spec.viaductZones))) {
                            val nx = sNext.x + sNext.rx * side * railDist
                            val ny = sNext.y + sNext.ry * side * railDist
                            val nz = sNext.z + sNext.rz * side * railDist
                            addConnectingBeam(structs, px, py + 1.48f, pz, nx, ny + 1.48f, nz, 0.24f, 0.22f, woodMid)
                            addConnectingBeam(structs, px, py + 0.92f, pz, nx, ny + 0.92f, nz, 0.18f, 0.18f, woodLight)
                            addConnectingBeam(structs, px, py + 0.32f, pz, nx, ny + 0.32f, nz, 0.28f, 0.32f, woodDark)
                        }
                    }
                }
            } else {
                // 2. Continuous unbroken 3-rail wooden farm fences lining BOTH sides of the dirt road!
                if (i % 2 == 0) {
                    val fDist = halfW + 4.35f
                    val sNext = samples[(i + 2) % n]
                    val nextIsBridge = TrackMath.isProgressInZones(((i + 2) % n).toFloat() / max(1, n - 1), spec.viaductZones)
                    for (side in floatArrayOf(-1f, 1f)) {
                        val fx = s.x + s.rx * side * fDist
                        val fy = s.y - 0.12f
                        val fz = s.z + s.rz * side * fDist
                        if (isTooCloseToOtherRoad(fx, fz, samples, i, halfW + 2.2f)) continue

                        // Sturdy rustic fence post
                        structs.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createBox(0.24f, 1.52f, 0.24f),
                                    tx = fx, ty = fy + 0.68f, tz = fz, ry = yaw
                                ),
                                woodDark
                            )
                        )
                        // Three horizontal connecting wooden rails (top, middle, bottom) — zero gaps!
                        if (!nextIsBridge) {
                            val nx = sNext.x + sNext.rx * side * fDist
                            val ny = sNext.y - 0.12f
                            val nz = sNext.z + sNext.rz * side * fDist
                            if (!isTooCloseToOtherRoad(nx, nz, samples, (i + 2) % n, halfW + 2.2f) &&
                                hypot(nx - fx, nz - fz) < 28f
                            ) {
                                addConnectingBeam(structs, fx, fy + 1.24f, fz, nx, ny + 1.24f, nz, 0.09f, 0.16f, woodLight)
                                addConnectingBeam(structs, fx, fy + 0.78f, fz, nx, ny + 0.78f, nz, 0.09f, 0.15f, woodMid)
                                addConnectingBeam(structs, fx, fy + 0.34f, fz, nx, ny + 0.34f, nz, 0.09f, 0.14f, woodLight)
                            }
                        }

                        // Wild golden tall grass / wheat tufts hugging the base of the wooden fence
                        if (i % 4 == 0 && rng.nextFloat() < 0.78f) {
                            val gx = fx + s.rx * side * (0.45f + rng.nextFloat() * 0.85f)
                            val gz = fz + s.rz * side * (0.45f + rng.nextFloat() * 0.85f)
                            val gh = 0.72f + rng.nextFloat() * 0.55f
                            structs.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(
                                        MeshBuilder.createTaperedBox(0.92f, gh, 0.42f, 0.38f, 0.45f),
                                        tx = gx, ty = fy + gh * 0.42f, tz = gz,
                                        ry = yaw + (rng.nextFloat() - 0.5f) * 0.9f
                                    ),
                                    if (rng.nextBoolean()) grassGold else grassOlive
                                )
                            )
                        }
                    }
                }

                // 3. Crisp white/black roadside delineator posts ("balizadores") just like the reference image!
                if (i % 8 == 0) {
                    val dDist = halfW + 2.45f
                    for (side in floatArrayOf(-1f, 1f)) {
                        val dx = s.x + s.rx * side * dDist
                        val dy = s.y - 0.04f
                        val dz = s.z + s.rz * side * dDist
                        if (isTooCloseToOtherRoad(dx, dz, samples, i, halfW + 1.6f)) continue
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.16f, 0.96f, 0.10f), tx = dx, ty = dy + 0.46f, tz = dz, ry = yaw), delinWhite))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.175f, 0.22f, 0.115f), tx = dx, ty = dy + 0.76f, tz = dz, ry = yaw), delinBlack))
                        emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.11f, 0.10f, 0.125f), tx = dx, ty = dy + 0.76f, tz = dz, ry = yaw), if (side > 0f) 0xFFFDE68A.toInt() else 0xFFFFFFFF.toInt()))
                    }
                }
            }

            // 4. Mud-bog embankment boulders & amber reflective warning stakes flanking wet mud puddles
            if (isMud && i % 3 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val mx = s.x + s.rx * side * (halfW + 3.4f)
                    val mz = s.z + s.rz * side * (halfW + 3.4f)
                    if (!TrackLandmarks.isPointClearOfRoad(mx, mz, samples, halfW + 2.2f)) continue
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.22f, 1.18f, 0.22f), tx = mx, ty = s.y + 0.56f, tz = mz), woodDark))
                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.26f, 0.22f, 0.26f), tx = mx, ty = s.y + 1.08f, tz = mz), 0xFFF59E0B.toInt()))
                    val rxB = mx + s.rx * side * 2.4f
                    val rzB = mz + s.rz * side * 2.4f
                    if (TrackLandmarks.isPointClearOfRoad(rxB, rzB, samples, halfW + 4.8f)) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.75f + rng.nextFloat() * 0.55f, 6, 4), tx = rxB, ty = s.y + 0.20f, tz = rzB, sy = 0.58f), rock))
                    }
                }
            }

            // 5. Low-poly faceted deciduous farm trees framing pastures & horizon
            if (!isBridge && i % 5 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    if (rng.nextFloat() < 0.34f) continue
                    val dist = halfW + 13f + rng.nextFloat() * 44f
                    val tx = s.x + s.rx * side * dist
                    val tz = s.z + s.rz * side * dist
                    if (isTooCloseToOtherRoad(tx, tz, samples, i, halfW + 10f)) continue
                    val ty = s.y - 0.8f
                    addLowPolyFarmTree(structs, tx, ty, tz, rng.nextInt(3), rng.nextFloat())
                }
            }

            // 6. Golden round hay bales grouped naturally inside fenced pastures
            if (!isBridge && i % 18 == 0) {
                val side = if ((i / 18) % 2 == 0) 1f else -1f
                val bx = s.x + s.rx * side * (halfW + 11f + rng.nextFloat() * 14f)
                val bz = s.z + s.rz * side * (halfW + 11f + rng.nextFloat() * 14f)
                if (!isTooCloseToOtherRoad(bx, bz, samples, i, halfW + 8f)) {
                    for (k in 0..2) {
                        val ox = bx + s.tx * (k * 2.15f) + (rng.nextFloat() - 0.5f) * 0.8f
                        val oz = bz + s.tz * (k * 2.15f) + (rng.nextFloat() - 0.5f) * 0.8f
                        val oy = if (k == 2) s.y + 2.35f else s.y + 0.88f
                        structs.add(
                            MeshBuilder.colorize(
                                MeshBuilder.transformMesh(
                                    MeshBuilder.createCylinder(1.02f, 1.02f, 1.55f, 10),
                                    tx = ox, ty = oy, tz = oz, rz = PI.toFloat() * 0.5f, ry = yaw + k * 0.25f
                                ),
                                if (k % 2 == 0) hay else hayTop
                            )
                        )
                    }
                }
            }

            // 7. Grazing cattle herds in open fields
            if (!isBridge && i % 26 == 0 && !isMud) {
                val side = if ((i / 26) % 2 == 0) -1f else 1f
                val hx = s.x + s.rx * side * (halfW + 28f + rng.nextFloat() * 24f)
                val hz = s.z + s.rz * side * (halfW + 28f + rng.nextFloat() * 24f)
                if (!isTooCloseToOtherRoad(hx, hz, samples, i, halfW + 14f)) {
                    val count = 3 + rng.nextInt(3)
                    for (ci in 0 until count) {
                        val cx = hx + (rng.nextFloat() - 0.5f) * 18f
                        val cz = hz + (rng.nextFloat() - 0.5f) * 18f
                        addCow(structs, cx, s.y - 0.6f, cz, rng.nextFloat() * PI.toFloat() * 2f, (ci + i) % 2 == 0)
                    }
                }
            }
        }

        // Major iconic farm landmarks built once (startIdx == 0)
        if (startIdx == 0) {
            buildFarmLandmarks(samples, halfW, structs, emissives)
        }
    }

    private fun addConnectingBeam(
        structs: MutableList<MeshData>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        thicknessX: Float, heightY: Float, colorHex: Int
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val horiz = hypot(dx, dz)
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.5f)
        val yaw = atan2(dx, dz)
        val pitch = -atan2(dy, horiz.coerceAtLeast(0.01f))
        val mx = (x0 + x1) * 0.5f
        val my = (y0 + y1) * 0.5f
        val mz = (z0 + z1) * 0.5f
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(thicknessX, heightY, len + 0.14f),
                    tx = mx, ty = my, tz = mz, ry = yaw, rx = pitch
                ),
                colorHex
            )
        )
    }

    private fun buildTimberBridgePortal(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        halfW: Float
    ) {
        val yaw = atan2(s.tx, s.tz)
        val woodDark = 0xFF4E2F1A.toInt()
        val woodMid = 0xFF7B4F2C.toInt()
        val span = halfW + 1.15f
        for (side in floatArrayOf(-1f, 1f)) {
            val px = s.x + s.rx * side * span
            val pz = s.z + s.rz * side * span
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.85f, 8.6f, 0.85f), tx = px, ty = s.y + 4.1f, tz = pz, ry = yaw), woodDark))
            // Diagonal wooden truss knee braces
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.45f, 4.2f, 0.45f), tx = px - s.rx * side * 1.4f, ty = s.y + 6.9f, tz = pz - s.rz * side * 1.4f, ry = yaw, rz = side * 0.72f), woodMid))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.36f, 0.36f, 0.36f), tx = px, ty = s.y + 5.6f, tz = pz, ry = yaw), 0xFFFFCF70.toInt()))
        }
        // Overhead rustic timber crossbeam crowning the wooden bridge entrance
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 1.8f, 0.92f, 0.92f), tx = s.x, ty = s.y + 8.3f, tz = s.z, ry = yaw), woodDark))
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(span * 2f + 2.4f, 0.36f, 1.38f), tx = s.x, ty = s.y + 8.9f, tz = s.z, ry = yaw), woodMid))
    }

    private fun isClearOfLowerRoad(
        x: Float,
        z: Float,
        bridgeY: Float,
        samples: List<TrackSample>,
        skipIdx: Int,
        minClear: Float
    ): Boolean {
        val c2 = minClear * minClear
        for (j in samples.indices step 2) {
            if (abs(j - skipIdx) < 28) continue
            val other = samples[j]
            if (abs(other.y - bridgeY) < 3.0f) continue
            val dx = x - other.x
            val dz = z - other.z
            if (dx * dx + dz * dz < c2) return false
        }
        return true
    }

    private fun buildBrokenWoodBridgeLip(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        samples: List<TrackSample>,
        sampleIdx: Int,
        s: TrackSample,
        halfW: Float,
        isLaunchSide: Boolean
    ) {
        val yaw = atan2(s.tx, s.tz)
        // dir = +1 points INTO the broken gap from launch lip; -1 points INTO the gap from landing lip
        val dir = if (isLaunchSide) 1f else -1f
        val woodDark = 0xFF472B17.toInt()
        val woodMid = 0xFF754A28.toInt()
        val woodLight = 0xFF9E6B3B.toInt()
        val woodSplinter = 0xFFB07D4B.toInt()
        val boltSteel = 0xFF334155.toInt()

        // 1. Heavy anchored timber abutment crosshead cap beam seated directly beneath the intact bridge edge
        val edgeBack = -dir * 1.15f
        val capX = s.x + s.tx * edgeBack
        val capY = s.y - 0.85f
        val capZ = s.z + s.tz * edgeBack
        val capWidth = halfW * 2f + 2.8f
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(capWidth, 1.32f, 2.2f),
                    tx = capX, ty = capY, tz = capZ, ry = yaw
                ),
                woodDark
            )
        )

        // Anchor heavy vertical timber pilings + X-bracing down to y = -1.8m wherever safely clear of the lower lane
        val legPositions = mutableListOf<Float>()
        for (side in floatArrayOf(-1f, 1f)) {
            // Try standard outer width first; if slightly close to lower crossing, step slightly farther out
            val baseLat = (halfW + 0.9f) * side
            val px = capX + s.rx * baseLat
            val pz = capZ + s.rz * baseLat
            if (isClearOfLowerRoad(px, pz, s.y, samples, sampleIdx, halfW + 4.2f)) {
                val pilingH = (capY + 1.8f).coerceAtLeast(3.0f)
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(1.18f, pilingH, 1.18f),
                            tx = px, ty = capY - pilingH * 0.5f, tz = pz, ry = yaw
                        ),
                        woodDark
                    )
                )
                // Grounded stone/timber footing collar at base so piling seats solidly into terrain
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(1.75f, 1.1f, 1.75f),
                            tx = px, ty = -0.55f, tz = pz, ry = yaw
                        ),
                        0xFF57534E.toInt()
                    )
                )
                // Angled timber knee brace joining piling up into the underside cap beam
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(0.50f, 3.8f, 0.50f),
                            tx = px - s.rx * side * 1.35f, ty = capY - 1.55f, tz = pz - s.rz * side * 1.35f,
                            ry = yaw, rz = side * -0.62f
                        ),
                        woodMid
                    )
                )
                legPositions.add(side)
            }
        }
        // Subtle timber side fender beams tying the cap beam horizontally along the bridge edge
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(capWidth + 0.6f, 0.34f, 2.48f),
                    tx = capX, ty = capY + 0.52f, tz = capZ, ry = yaw
                ),
                woodMid
            )
        )

        // 2. Solid flush-seated wooden launch / catch ramp (zero floating gaps, backed by solid timber cheek stringers)
        val rampLen = if (isLaunchSide) 11.2f else 8.2f
        val rampSlope = if (isLaunchSide) -0.105f else 0.072f
        val rampRise = abs(sin(rampSlope)) * rampLen * 0.5f
        val rampCenterOff = -dir * (rampLen * 0.5f + 0.25f)
        val rampCenterY = s.y + (if (isLaunchSide) rampRise * 0.72f - 0.14f else rampRise * 0.32f - 0.26f)
        val rxPos = s.x + s.tx * rampCenterOff
        val rzPos = s.z + s.tz * rampCenterOff

        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(halfW * 1.96f, 0.42f, rampLen),
                    tx = rxPos, ty = rampCenterY, tz = rzPos,
                    ry = yaw, rx = rampSlope
                ),
                woodMid
            )
        )
        // Transverse weathered timber plank ribs across the ramp surface for tactile wood look
        val plankCount = if (isLaunchSide) 6 else 4
        for (pi in 0 until plankCount) {
            val t = (pi + 0.5f) / plankCount - 0.5f
            val localZ = t * (rampLen - 0.8f)
            val py = rampCenterY + sin(-rampSlope) * localZ + 0.23f
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(halfW * 1.94f, 0.08f, 0.56f),
                        tx = rxPos + s.tx * localZ, ty = py, tz = rzPos + s.tz * localZ,
                        ry = yaw, rx = rampSlope
                    ),
                    if (pi % 2 == 0) woodLight else woodDark
                )
            )
        }
        // Heavy underside longitudinal stringers bridging ramp straight down onto the cap beam (no gap!)
        for (gLat in floatArrayOf(-halfW * 0.94f, -halfW * 0.45f, 0f, halfW * 0.45f, halfW * 0.94f)) {
            val isEdge = abs(gLat) > halfW * 0.8f
            val strH = if (isEdge) 1.05f else 0.78f
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(if (isEdge) 0.58f else 0.48f, strH, rampLen + 0.8f),
                        tx = rxPos + s.rx * gLat, ty = s.y - 0.34f + (if (isLaunchSide) rampRise * 0.30f else 0f), tz = rzPos + s.rz * gLat,
                        ry = yaw, rx = rampSlope * 0.55f
                    ),
                    woodDark
                )
            )
        }

        // Clean painted yellow takeoff warning plank right on the upper edge of the launch ramp
        if (isLaunchSide) {
            val lipY = rampCenterY + sin(-rampSlope) * (rampLen * 0.46f) + 0.25f
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(halfW * 1.82f, 0.08f, 1.05f),
                        tx = s.x - s.tx * 0.70f, ty = lipY, tz = s.z - s.tz * 0.70f,
                        ry = yaw, rx = rampSlope
                    ),
                    0xFFFACC15.toInt()
                )
            )
        }

        // 3. Splintered wooden plank teeth & snapped heavy beams anchored directly to the cap beam (NEVER floating!)
        val toothAnchorY = if (isLaunchSide) s.y + 0.52f else s.y - 0.16f
        for (xi in -6..6) {
            val lat = xi * (halfW * 0.152f)
            val jagLen = 1.6f + ((xi * 7 + 19).let { abs(it) } % 5) * 0.58f
            val tiltDown = dir * (0.14f + ((xi + 13).let { abs(it) } % 4) * 0.06f)
            val twist = ((xi * 3) % 5 - 2) * 0.032f
            // Rear half starts solidly inside the deck edge, protruding neatly over the open void
            val anchorFwd = dir * (jagLen * 0.32f - 0.45f)
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(1.52f, 0.34f, jagLen),
                        tx = s.x + s.rx * lat + s.tx * anchorFwd,
                        ty = toothAnchorY - abs(tiltDown) * jagLen * 0.28f,
                        tz = s.z + s.rz * lat + s.tz * anchorFwd,
                        ry = yaw + twist, rx = tiltDown, rz = twist * 0.75f
                    ),
                    when {
                        xi % 3 == 0 -> woodSplinter
                        xi % 2 == 0 -> woodLight
                        else -> woodMid
                    }
                )
            )
            // Snapped heavy support stringer firmly hinged at the cap beam, dipping downward at the broken tip
            if (xi % 3 == 0) {
                val beamLen = jagLen + 1.55f
                val beamFwd = dir * (beamLen * 0.24f - 0.65f)
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(0.62f, 0.80f, beamLen),
                            tx = s.x + s.rx * lat + s.tx * beamFwd,
                            ty = capY + 0.02f - beamLen * 0.10f,
                            tz = s.z + s.rz * lat + s.tz * beamFwd,
                            ry = yaw, rx = dir * 0.26f
                        ),
                        woodDark
                    )
                )
                // Steel tie bracket bolting broken beam to the cap beam
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(0.70f, 0.90f, 0.38f),
                            tx = capX + s.rx * lat, ty = capY + 0.08f, tz = capZ + s.rz * lat, ry = yaw
                        ),
                        boltSteel
                    )
                )
            }
        }

        // 4. Timber warning beacon posts firmly mounted on the bridge edge cap beam (bottom buried inside stringer)
        for (side in floatArrayOf(-1f, 1f)) {
            val px = capX + s.rx * side * (halfW + 1.15f)
            val pz = capZ + s.rz * side * (halfW + 1.15f)
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(0.58f, 5.4f, 0.58f),
                        tx = px, ty = capY + 2.5f, tz = pz, ry = yaw
                    ),
                    woodDark
                )
            )
            // Snapped leaning railing plank attached right onto the beacon post
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(0.22f, 0.24f, 3.1f),
                        tx = px + s.tx * dir * 1.15f, ty = capY + 1.72f, tz = pz + s.tz * dir * 1.15f,
                        ry = yaw, rx = dir * 0.28f
                    ),
                    woodMid
                )
            )
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createSphere(0.38f, 8, 6),
                        tx = px, ty = capY + 5.35f, tz = pz
                    ),
                    0xFFEF4444.toInt()
                )
            )
        }

        // 5. Small shattered wooden rubble resting flat on the FAR ground margins (strictly y ≈ 0.08 and clear of ALL lanes!)
        for (side in floatArrayOf(-1f, 1f)) {
            val rxD = s.x + s.rx * side * (halfW + 11.5f) + s.tx * dir * 7.5f
            val rzD = s.z + s.rz * side * (halfW + 11.5f) + s.tz * dir * 7.5f
            if (TrackLandmarks.isPointClearOfRoad(rxD, rzD, samples, halfW + 6.5f)) {
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(2.2f, 0.30f, 5.4f),
                            tx = rxD, ty = 0.08f, tz = rzD,
                            ry = yaw + side * 0.42f, rx = 0.03f, rz = side * 0.05f
                        ),
                        woodDark
                    )
                )
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(1.1f, 0.22f, 3.6f),
                            tx = rxD + s.rx * side * 1.8f, ty = 0.06f, tz = rzD + s.rz * side * 1.8f,
                            ry = yaw - side * 0.68f
                        ),
                        woodMid
                    )
                )
            }
        }
    }

    private fun isTooCloseToOtherRoad(x: Float, z: Float, samples: List<TrackSample>, skipIdx: Int, minClear: Float): Boolean {
        val c2 = minClear * minClear
        for (j in samples.indices step 4) {
            if (abs(j - skipIdx) < 18) continue
            val s = samples[j]
            val dx = x - s.x; val dz = z - s.z
            if (dx * dx + dz * dz < c2) return true
        }
        return false
    }

    private fun addLowPolyFarmTree(structs: MutableList<MeshData>, x: Float, y: Float, z: Float, style: Int, r: Float) {
        val trunk = 0xFF563822.toInt()
        when (style) {
            0 -> {
                // Iconic faceted low-poly olive/moss sunset oak matching reference
                val h = 5.2f + r * 2.6f
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.34f, 0.56f, h, 6), tx = x, ty = y + h * 0.5f, tz = z), trunk))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(3.6f + r * 1.4f, 6, 4), tx = x, ty = y + h + 2.1f, tz = z, sy = 0.86f), 0xFF5E6F30.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(2.4f + r * 0.9f, 5, 4), tx = x + 1.5f, ty = y + h + 2.9f, tz = z - 0.7f, sy = 0.78f), 0xFF7B8539.toInt()))
            }
            1 -> {
                // Tall dark-olive cypress / eucalyptus grouping
                val h = 8.4f + r * 4.4f
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.24f, 0.42f, h, 6), tx = x, ty = y + h * 0.5f, tz = z), trunk))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(2.7f, 6, 4), tx = x, ty = y + h - 0.2f, tz = z, sy = 1.45f), 0xFF3E5629.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(2.1f, 5, 4), tx = x, ty = y + h + 2.8f, tz = z, sy = 1.25f), 0xFF4F6B33.toInt()))
            }
            else -> {
                // Warm golden-amber autumn oak / ipê catching low sunset light
                val h = 4.6f + r * 2.0f
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.30f, 0.48f, h, 6), tx = x, ty = y + h * 0.5f, tz = z), trunk))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(3.2f + r * 1.1f, 6, 4), tx = x, ty = y + h + 1.9f, tz = z, sy = 0.80f), 0xFFC89B2D.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(2.2f + r * 0.7f, 5, 4), tx = x - 1.2f, ty = y + h + 2.5f, tz = z + 0.6f, sy = 0.74f), 0xFF7D8235.toInt()))
            }
        }
    }

    private fun addRedBarnWithSilos(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        bx: Float, by: Float, bz: Float, yaw: Float, scale: Float = 1f
    ) {
        val redBarn = 0xFF9E2B25.toInt()
        val barnTrim = 0xFFF3EFEA.toInt()
        val barnRoof = 0xFF4A4346.toInt()
        val siloSteel = 0xFFCBD2DA.toInt()
        val siloDome = 0xFF6B7280.toInt()
        val windowGlow = 0xFFFFD885.toInt()
        val c = cos(yaw); val s = sin(yaw)
        fun loc(lx: Float, ly: Float, lz: Float, m: MeshData, col: Int, emissive: Boolean = false, rz: Float = 0f) {
            val wx = bx + (lx * c + lz * s) * scale
            val wz = bz + (-lx * s + lz * c) * scale
            val t = MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx = wx, ty = by + ly * scale, tz = wz, ry = yaw, rz = rz, sx = scale, sy = scale, sz = scale), col)
            if (emissive) emissives.add(t) else structs.add(t)
        }
        // Main red wooden barn hull + dark gambrel roof + ridge cupola
        loc(0f, 5.2f, 0f, MeshBuilder.createBox(20f, 10.6f, 28f), redBarn)
        loc(0f, 12.6f, 0f, MeshBuilder.createTaperedBox(22.6f, 5.8f, 29.8f, 0.34f, 0.96f), barnRoof)
        loc(0f, 16.5f, 0f, MeshBuilder.createBox(3.4f, 2.8f, 3.4f), redBarn)
        loc(0f, 18.4f, 0f, MeshBuilder.createCone(2.6f, 2.0f, 4), barnRoof)
        // White barn doors & X-trim framing
        loc(0f, 3.4f, 14.1f, MeshBuilder.createBox(7.2f, 6.6f, 0.25f), barnTrim)
        loc(0f, 3.4f, 14.24f, MeshBuilder.createBox(6.3f, 5.8f, 0.16f), redBarn)
        loc(0f, 3.4f, 14.34f, MeshBuilder.createBox(0.45f, 7.6f, 0.16f), barnTrim, rz = 0.78f)
        loc(0f, 3.4f, 14.34f, MeshBuilder.createBox(0.45f, 7.6f, 0.16f), barnTrim, rz = -0.78f)
        // Warm glowing loft & side windows
        loc(0f, 8.6f, 14.2f, MeshBuilder.createBox(3.2f, 2.4f, 0.25f), windowGlow, emissive = true)
        for (wz in floatArrayOf(-8f, 0f, 8f)) {
            loc(10.12f, 6.4f, wz, MeshBuilder.createBox(0.24f, 2.1f, 2.1f), windowGlow, emissive = true)
            loc(-10.12f, 6.4f, wz, MeshBuilder.createBox(0.24f, 2.1f, 2.1f), windowGlow, emissive = true)
        }
        // Twin galvanized grain silos
        for (sz in floatArrayOf(-6.8f, 3.6f)) {
            loc(-14.5f, 9.2f, sz, MeshBuilder.createCylinder(4.0f, 4.0f, 19.0f, 12), siloSteel)
            loc(-14.5f, 19.0f, sz, MeshBuilder.createSphere(4.05f, 12, 8), siloDome)
        }
    }

    private fun addWhiteFarmhouse(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        hx: Float, hy: Float, hz: Float, yaw: Float
    ) {
        val cream = 0xFFEFECE6.toInt()
        val roofDark = 0xFF474449.toInt()
        val wood = 0xFF6B4423.toInt()
        val glow = 0xFFFFD885.toInt()
        val c = cos(yaw); val s = sin(yaw)
        fun loc(lx: Float, ly: Float, lz: Float, m: MeshData, col: Int, emissive: Boolean = false) {
            val wx = hx + lx * c + lz * s
            val wz = hz - lx * s + lz * c
            val t = MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx = wx, ty = hy + ly, tz = wz, ry = yaw), col)
            if (emissive) emissives.add(t) else structs.add(t)
        }
        loc(0f, 3.8f, 0f, MeshBuilder.createBox(15f, 7.2f, 11f), cream)
        loc(0f, 9.0f, 0f, MeshBuilder.createTaperedBox(16.8f, 3.6f, 12.6f, 0.25f, 0.96f), roofDark)
        // Side wing & porch overhang
        loc(9.5f, 2.7f, -0.5f, MeshBuilder.createBox(6.8f, 5.0f, 8.2f), cream)
        loc(9.5f, 6.2f, -0.5f, MeshBuilder.createTaperedBox(7.8f, 2.4f, 9.2f, 0.28f, 0.95f), roofDark)
        loc(0f, 2.8f, 6.2f, MeshBuilder.createBox(13.5f, 0.35f, 2.2f), wood)
        // Warm sunset lit windows
        for (wx in floatArrayOf(-4.2f, 0f, 4.2f)) {
            loc(wx, 4.4f, 5.62f, MeshBuilder.createBox(1.8f, 1.9f, 0.2f), glow, emissive = true)
            loc(wx, 4.4f, -5.62f, MeshBuilder.createBox(1.8f, 1.9f, 0.2f), glow, emissive = true)
        }
        loc(0f, 1.6f, 5.62f, MeshBuilder.createBox(1.8f, 3.0f, 0.24f), wood)
    }

    private fun addSteelFarmWindmill(
        structs: MutableList<MeshData>,
        wx: Float, wy: Float, wz: Float, yawDeg: Float, scale: Float = 1f
    ) {
        val steelDark = 0xFF4F4640.toInt()
        val steelMid = 0xFF6B5E54.toInt()
        val tailCol = 0xFF8B4535.toInt()
        val rad = yawDeg * (PI.toFloat() / 180f)
        val towerH = 22f * scale
        // 4 tapered steel lattice A-frame legs
        for (lx in floatArrayOf(-1f, 1f)) {
            for (lz in floatArrayOf(-1f, 1f)) {
                structs.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(0.42f * scale, towerH, 0.42f * scale),
                            tx = wx + lx * 2.2f * scale, ty = wy + towerH * 0.48f, tz = wz + lz * 2.2f * scale,
                            rx = -lz * 0.14f, rz = lx * 0.14f
                        ),
                        steelDark
                    )
                )
            }
        }
        // Horizontal lattice brace rings up the tower
        for (tier in floatArrayOf(0.26f, 0.52f, 0.78f)) {
            val wTier = (5.4f - tier * 3.4f) * scale
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(wTier, 0.24f * scale, wTier), tx = wx, ty = wy + towerH * tier, tz = wz), steelMid))
        }
        // Tail vane behind nacelle
        val tailX = wx - sin(rad) * 3.6f * scale
        val tailZ = wz - cos(rad) * 3.6f * scale
        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.22f * scale, 1.9f * scale, 4.4f * scale), tx = tailX, ty = wy + towerH, tz = tailZ, ry = rad), tailCol))
        val hubX = wx + sin(rad) * 1.4f * scale
        val hubZ = wz + cos(rad) * 1.4f * scale
        rotors.add(SpinningRotor(hubX, wy + towerH, hubZ, yawDeg = yawDeg, scale = 1.65f * scale, speedDegPerSec = 50f, phaseDeg = (wx + wz) % 360f, isWindmill = true))
    }

    private fun addCow(structs: MutableList<MeshData>, x: Float, y: Float, z: Float, yaw: Float, isDairy: Boolean) {
        val base = if (isDairy) 0xFFF8FAFC.toInt() else 0xFFF5EFE6.toInt()
        val patch = if (isDairy) 0xFF1E293B.toInt() else 0xFF92400E.toInt()
        val snout = 0xFFD6A89C.toInt()
        val horn = 0xFFCBD5E1.toInt()
        val c = cos(yaw); val s = sin(yaw)
        fun loc(lx: Float, ly: Float, lz: Float, m: MeshData, col: Int, rx: Float = 0f) {
            val wx = x + lx * c + lz * s
            val wz = z - lx * s + lz * c
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(m, tx = wx, ty = y + ly, tz = wz, ry = yaw, rx = rx), col))
        }
        loc(0f, 1.32f, 0f, MeshBuilder.createTaperedBox(0.92f, 0.96f, 2.08f, 0.92f, 0.95f), base)
        loc(0.02f, 1.48f, -0.22f, MeshBuilder.createBox(0.98f, 0.66f, 0.78f), patch)
        loc(-0.02f, 1.36f, 0.56f, MeshBuilder.createBox(0.96f, 0.44f, 0.42f), patch)
        loc(0f, 1.46f, 1.18f, MeshBuilder.createTaperedBox(0.56f, 0.62f, 0.55f, 0.85f, 0.80f), base, rx = 0.25f)
        loc(0f, 1.44f, 1.62f, MeshBuilder.createTaperedBox(0.46f, 0.46f, 0.68f, 0.72f, 0.80f), base, rx = 0.35f)
        loc(0f, 1.28f, 1.94f, MeshBuilder.createBox(0.32f, 0.24f, 0.18f), snout, rx = 0.35f)
        for (side in floatArrayOf(-1f, 1f)) {
            loc(side * 0.26f, 1.66f, 1.52f, MeshBuilder.createCone(0.06f, 0.26f, 5), horn, rx = -0.35f)
            loc(side * 0.30f, 0.48f, 0.74f, MeshBuilder.createBox(0.18f, 0.96f, 0.18f), base)
            loc(side * 0.30f, 0.48f, -0.74f, MeshBuilder.createBox(0.18f, 0.96f, 0.18f), base)
        }
        loc(0f, 1.10f, -1.12f, MeshBuilder.createBox(0.08f, 0.66f, 0.08f), patch, rx = 0.18f)
    }

    private fun buildFarmLandmarks(
        samples: List<TrackSample>,
        halfW: Float,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>
    ) {
        val whiteTower = 0xFFF3F6FA.toInt()

        // 1. Classic Red Wooden Barns + Silos around the circuit
        val barnPlacements = arrayOf(
            floatArrayOf(-68f, -0.5f, -96f, 0.35f, 1.05f),
            floatArrayOf(210f, 1.0f, -630f, -0.25f, 1.12f),
            floatArrayOf(460f, 2.2f, 280f, 2.15f, 0.95f)
        )
        for (b in barnPlacements) {
            if (TrackLandmarks.isPointClearOfRoad(b[0], b[2], samples, halfW + 24f)) {
                addRedBarnWithSilos(structs, emissives, b[0], b[1], b[2], b[3], b[4])
            }
        }

        // 2. Charming White/Cream Farmhouses tucked beside groves
        val housePlacements = arrayOf(
            floatArrayOf(-240f, -0.2f, 55f, 0.9f),
            floatArrayOf(345f, 1.2f, -315f, 2.3f),
            floatArrayOf(-380f, 1.2f, -320f, 0.35f),
            floatArrayOf(615f, 1.8f, -140f, -1.1f)
        )
        for (h in housePlacements) {
            if (TrackLandmarks.isPointClearOfRoad(h[0], h[2], samples, halfW + 18f)) {
                addWhiteFarmhouse(structs, emissives, h[0], h[1], h[2], h[3])
            }
        }

        // 3. Multiple Steel-Lattice A-Frame Farm Windmills ("moinhos")
        val windmillCoords = arrayOf(
            floatArrayOf(-92f, 0.0f, -125f, 195f, 1.0f),
            floatArrayOf(185f, 1.5f, -595f, 182f, 1.15f),
            floatArrayOf(335f, 3.0f, 365f, 205f, 1.10f),
            floatArrayOf(-355f, 1.4f, -292f, 168f, 0.95f)
        )
        for (w in windmillCoords) {
            if (TrackLandmarks.isPointClearOfRoad(w[0], w[2], samples, halfW + 14f)) {
                addSteelFarmWindmill(structs, w[0], w[1], w[2], w[3], w[4])
            }
        }

        // 4. Prominent Horizon Line of Tall White 3-Blade Wind Energy Turbines ("torres de energia eólica")
        val turbineCoords = arrayOf(
            floatArrayOf(-260f, 3f, -430f, 180f),
            floatArrayOf(-135f, 4f, -490f, 184f),
            floatArrayOf(20f, 4f, -525f, 188f),
            floatArrayOf(185f, 5f, -545f, 178f),
            floatArrayOf(360f, 5f, -565f, 192f),
            floatArrayOf(535f, 5f, -345f, 210f),
            floatArrayOf(960f, 4f, -120f, 250f),
            floatArrayOf(950f, 4f, 180f, 260f),
            floatArrayOf(-445f, 4f, -155f, 155f),
            floatArrayOf(-475f, 3f, 285f, 145f)
        )
        turbineCoords.forEachIndexed { idx, t ->
            val tx = t[0]; val ty = t[1]; val tz = t[2]; val yawDeg = t[3]
            if (!TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 14f)) return@forEachIndexed
            val towerH = 68f + (idx % 3) * 10f
            val radYaw = yawDeg * (PI.toFloat() / 180f)
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(1.30f, 2.85f, towerH, 10), tx = tx, ty = ty + towerH * 0.5f - 4f, tz = tz), whiteTower))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(3.0f, 3.0f, 6.6f), tx = tx, ty = ty + towerH - 3.6f, tz = tz, ry = radYaw), whiteTower))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.75f, 8, 6), tx = tx, ty = ty + towerH - 1.4f, tz = tz), 0xFFEF4444.toInt()))
            val hubX = tx + sin(radYaw) * 3.6f
            val hubZ = tz + cos(radYaw) * 3.6f
            rotors.add(
                SpinningRotor(
                    hubX, ty + towerH - 3.6f, hubZ,
                    yawDeg = yawDeg,
                    scale = 1.05f + (idx % 2) * 0.16f,
                    speedDegPerSec = 34f + idx * 3.8f,
                    phaseDeg = idx * 43f,
                    isWindmill = false
                )
            )
        }

        // 5. Shimmering Horizon River curving gently along the eastern pasture edge
        val riverCol = 0xFF1F6E8C.toInt()
        val bankCol = 0xFF7D6B44.toInt()
        for (seg in -6..7) {
            val rz = seg * 85f
            val rx = 640f + sin(seg * 0.55f) * 48f
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createPlaneXZ(135f, 96f), tx = rx, ty = -2.2f, tz = rz, ry = sin(seg * 0.55f) * 0.18f), riverCol))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createPlaneXZ(18f, 96f), tx = rx - 74f, ty = -2.0f, tz = rz, ry = sin(seg * 0.55f) * 0.18f), bankCol))
        }

        // 6. Distant grazing cattle herd across the golden northern meadow
        for (ci in 0 until 8) {
            val cx = -115f + ci * 28f
            val cz = -305f - (ci % 3) * 16f
            if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 10f)) {
                addCow(structs, cx, -0.5f, cz, ci * 0.8f, ci % 2 == 0)
            }
        }
    }

    /**
     * Real-time spinning animation for all wind energy turbines & classic farm windmills!
     */
    fun drawAnimatedFarmWorld(
        lit: ShaderProgram,
        viewProj: FloatArray,
        raceTime: Float
    ) {
        if (rotors.isEmpty()) return
        ensureAnimatedMeshes()
        val m = FloatArray(16)
        val mvp = FloatArray(16)
        val nrm = FloatArray(9)

        lit.use()
        lit.setInt("uUseTexture", 0)
        lit.setInt("uUseVertexColor", 1)
        lit.setVec2("uUvScale", 1f, 1f)
        lit.setVec4("uBaseColor", 1f, 1f, 1f, 1f)
        lit.setVec3("uEmissiveColor", 0f, 0f, 0f)
        lit.setFloat("uRoughness", 0.36f)
        lit.setFloat("uMetalness", 0.25f)
        lit.setFloat("uHitFlash", 0f)
        lit.setFloat("uOpacity", 1f)

        for (rt in rotors) {
            val mesh = (if (rt.isWindmill) windmillWheelMesh else turbineRotorMesh) ?: continue
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, rt.x, rt.y, rt.z)
            Matrix.rotateM(m, 0, rt.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, rt.phaseDeg + raceTime * rt.speedDegPerSec, 0f, 0f, 1f)
            Matrix.scaleM(m, 0, rt.scale, rt.scale, rt.scale)
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
            nrm[0] = m[0]; nrm[1] = m[1]; nrm[2] = m[2]
            nrm[3] = m[4]; nrm[4] = m[5]; nrm[5] = m[6]
            nrm[6] = m[8]; nrm[7] = m[9]; nrm[8] = m[10]
            lit.setMat4("uMvpMatrix", mvp)
            lit.setMat4("uModelMatrix", m)
            lit.setMat3("uNormalMatrix", nrm)
            mesh.draw()
        }
    }
}
