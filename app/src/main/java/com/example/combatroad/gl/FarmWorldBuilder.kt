package com.example.combatroad.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.combatroad.game.TrackMath
import com.example.combatroad.model.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Procedural rural farm world builder for Fazenda Aurora GP ("fazenda-nordschleife"):
 * - Grazing cattle herds (Nelore & spotted dairy cows) inside split-rail fenced pastures
 * - Classic wooden farm windmill + tall wind-energy turbines with real-time animated rotors
 * - Red timber barn, twin corrugated grain silos, golden hay bales, farm trees (oaks, eucalyptus, golden ipês)
 * - Shimmering horizon river curving along the eastern mud-bog straight
 * - Dramatic broken bridge over the figure-8 crossing with jagged deck ends, exposed girders,
 *   fallen side slabs (clear of the lower road!), warning beacons, and wooden launch ramp.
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
            val white = 0xFFF1F5F9.toInt()
            val redTip = 0xFFDC2626.toInt()
            // Tapered nose cone hub pointing forward (+Z)
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(1.1f, 2.8f, 10), rx = PI.toFloat() * 0.5f, tz = 1.2f), white))
            // 3 long aerodynamic blades + aviation red wingtips
            for (k in 0 until 3) {
                val ang = k * (2f * PI.toFloat() / 3f)
                val blade = MeshBuilder.createTaperedBox(0.95f, 18.5f, 0.34f, 0.38f, 0.45f)
                val tip = MeshBuilder.createTaperedBox(0.46f, 2.6f, 0.24f, 0.55f, 0.65f)
                parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(blade, ty = 9.4f, rz = ang), white))
                parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(tip, ty = 19.6f, rz = ang), redTip))
            }
            turbineRotorMesh = MeshBuilder.merge(parts, forceColors = true).toMesh()
        }
        if (windmillWheelMesh == null) {
            val parts = mutableListOf<MeshData>()
            val steel = 0xFF94A3B8.toInt()
            val darkSteel = 0xFF475569.toInt()
            val rust = 0xFF9A3412.toInt()
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.42f, 0.48f, 0.8f, 10), rx = PI.toFloat() * 0.5f), darkSteel))
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(3.4f, 0.11f, 6, 18)), rust))
            for (k in 0 until 12) {
                val ang = k * (2f * PI.toFloat() / 12f)
                val blade = MeshBuilder.createBox(0.55f, 2.9f, 0.08f)
                parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(blade, ty = 2.0f, ry = 0.28f, rz = ang), steel))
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
        val wood = 0xFF6B4423.toInt()
        val woodLight = 0xFF9A6B3F.toInt()
        val hay = 0xFFD97706.toInt()
        val hayTop = 0xFFF59E0B.toInt()
        val rock = 0xFF64748B.toInt()

        for (i in startIdx until endIdx) {
            val s = samples[i]
            val prog = i.toFloat() / max(1, samples.size - 1)
            val yaw = atan2(s.tx, s.tz)
            val isBridgeZone = TrackMath.isProgressInZones(prog, spec.viaductZones)
            val isJumpGap = TrackMath.isProgressInZones(prog, spec.jumpZones)
            val isMud = TrackMath.isProgressInZones(prog, spec.mudZones)

            // Split-rail wooden farm fences along ground-level stretches
            if (!isBridgeZone && i % 4 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val fDist = halfW + 5.2f
                    val fx = s.x + s.rx * side * fDist
                    val fz = s.z + s.rz * side * fDist
                    val fy = s.y - 0.1f
                    // Fence post
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.24f, 1.35f, 0.24f), tx = fx, ty = fy + 0.62f, tz = fz, ry = yaw), wood))
                    // Two horizontal wooden rails
                    if (i % 8 == 0 && i + 4 < samples.size) {
                        val sNext = samples[(i + 4) % samples.size]
                        val mx = (fx + sNext.x + sNext.rx * side * fDist) * 0.5f
                        val mz = (fz + sNext.z + sNext.rz * side * fDist) * 0.5f
                        val my = (fy + sNext.y - 0.1f) * 0.5f
                        val span = hypot(sNext.x - s.x, sNext.z - s.z).coerceIn(3f, 22f)
                        val rYaw = atan2(sNext.x - s.x, sNext.z - s.z)
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.10f, 0.14f, span), tx = mx, ty = my + 0.96f, tz = mz, ry = rYaw), woodLight))
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.10f, 0.14f, span), tx = mx, ty = my + 0.48f, tz = mz, ry = rYaw), woodLight))
                    }
                }
            }

            // Wooden warning marker posts & mud-bog embankment boulders around the mud puddle
            if (isMud && i % 3 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val mx = s.x + s.rx * side * (halfW + 4.4f)
                    val mz = s.z + s.rz * side * (halfW + 4.4f)
                    if (!TrackLandmarks.isPointClearOfRoad(mx, mz, samples, halfW + 3.2f)) continue
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.28f, 1.25f, 0.28f), tx = mx, ty = s.y + 0.60f, tz = mz), wood))
                    emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.32f, 0.22f, 0.32f), tx = mx, ty = s.y + 1.15f, tz = mz), 0xFFF59E0B.toInt()))
                    val rxB = mx + s.rx * side * 2.2f
                    val rzB = mz + s.rz * side * 2.2f
                    if (TrackLandmarks.isPointClearOfRoad(rxB, rzB, samples, halfW + 5.2f)) {
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.75f + rng.nextFloat() * 0.55f, 7, 5), tx = rxB, ty = s.y + 0.22f, tz = rzB, sy = 0.6f), rock))
                    }
                }
            }

            // Rural trees framing pastures & horizon ridges
            if (!isBridgeZone && i % 5 == 0) {
                for (side in floatArrayOf(-1f, 1f)) {
                    if (rng.nextFloat() < 0.30f) continue
                    val dist = halfW + 14f + rng.nextFloat() * 38f
                    val tx = s.x + s.rx * side * dist
                    val tz = s.z + s.rz * side * dist
                    if (isTooCloseToOtherRoad(tx, tz, samples, i, halfW + 9f)) continue
                    val ty = s.y - 0.8f
                    val treeType = rng.nextInt(3)
                    addFarmTree(structs, tx, ty, tz, treeType, rng.nextFloat())
                }
            }

            // Golden round hay bales scattered along the dirt straight & pastures
            if (!isBridgeZone && i % 22 == 0) {
                val side = if ((i / 22) % 2 == 0) 1f else -1f
                val bx = s.x + s.rx * side * (halfW + 11f + rng.nextFloat() * 10f)
                val bz = s.z + s.rz * side * (halfW + 11f + rng.nextFloat() * 10f)
                if (!isTooCloseToOtherRoad(bx, bz, samples, i, halfW + 7f)) {
                    for (k in 0..1) {
                        val ox = bx + s.tx * k * 2.1f; val oz = bz + s.tz * k * 2.1f
                        structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(1.05f, 1.05f, 1.55f, 10), tx = ox, ty = s.y + 0.88f, tz = oz, rz = PI.toFloat() * 0.5f, ry = yaw + k * 0.4f), if (k == 0) hay else hayTop))
                    }
                }
            }

            // Grazing cattle herds (gado no horizonte) in open fields!
            if (!isBridgeZone && i % 28 == 0 && !isMud) {
                val side = if ((i / 28) % 2 == 0) -1f else 1f
                val hx = s.x + s.rx * side * (halfW + 26f + rng.nextFloat() * 24f)
                val hz = s.z + s.rz * side * (halfW + 26f + rng.nextFloat() * 24f)
                if (!isTooCloseToOtherRoad(hx, hz, samples, i, halfW + 14f)) {
                    val count = 3 + rng.nextInt(3)
                    for (ci in 0 until count) {
                        val cx = hx + (rng.nextFloat() - 0.5f) * 18f
                        val cz = hz + (rng.nextFloat() - 0.5f) * 18f
                        val cyaw = rng.nextFloat() * PI.toFloat() * 2f
                        val isDairy = (ci + i) % 2 == 0
                        addCow(structs, cx, s.y - 0.6f, cz, cyaw, isDairy)
                    }
                }
            }

            // Broken bridge jagged ends, wooden launch ramp, fallen deck slabs & flashing beacons
            if (isJumpGap) {
                val prevProg = ((i - 1 + samples.size) % samples.size).toFloat() / max(1, samples.size - 1)
                val nextProg = ((i + 1) % samples.size).toFloat() / max(1, samples.size - 1)
                val prevGap = TrackMath.isProgressInZones(prevProg, spec.jumpZones)
                val nextGap = TrackMath.isProgressInZones(nextProg, spec.jumpZones)
                if (!prevGap) {
                    buildBrokenBridgeLip(structs, emissives, s, halfW, isLaunchSide = true)
                }
                if (!nextGap) {
                    buildBrokenBridgeLip(structs, emissives, s, halfW, isLaunchSide = false)
                }
            }
        }

        // Major farm landmarks built once (startIdx == 0)
        if (startIdx == 0) {
            buildFarmLandmarks(samples, halfW, structs, emissives)
        }
    }

    private fun isTooCloseToOtherRoad(x: Float, z: Float, samples: List<TrackSample>, skipIdx: Int, minClear: Float): Boolean {
        val c2 = minClear * minClear
        for (j in samples.indices step 4) {
            if (abs(j - skipIdx) < 16) continue
            val s = samples[j]
            val dx = x - s.x; val dz = z - s.z
            if (dx * dx + dz * dz < c2) return true
        }
        return false
    }

    private fun addFarmTree(structs: MutableList<MeshData>, x: Float, y: Float, z: Float, style: Int, r: Float) {
        val trunk = 0xFF5C3A21.toInt()
        when (style) {
            0 -> {
                // Wide lush farm oak
                val h = 4.6f + r * 2.4f
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.36f, 0.54f, h, 7), tx = x, ty = y + h * 0.5f, tz = z), trunk))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(3.4f + r * 1.4f, 8, 6), tx = x, ty = y + h + 1.8f, tz = z, sy = 0.78f), 0xFF2E6F2D.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(2.4f + r * 0.9f, 7, 5), tx = x + 1.4f, ty = y + h + 2.5f, tz = z - 0.8f, sy = 0.75f), 0xFF3F8A3A.toInt()))
            }
            1 -> {
                // Tall Brazilian eucalyptus
                val h = 9.0f + r * 5.0f
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.24f, 0.42f, h, 6), tx = x, ty = y + h * 0.5f, tz = z), 0xFF78716C.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(2.6f, 6.2f, 7), tx = x, ty = y + h - 0.6f, tz = z), 0xFF1F5132.toInt()))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(2.0f, 4.4f, 7), tx = x, ty = y + h + 2.8f, tz = z), 0xFF2C6B42.toInt()))
            }
            else -> {
                // Golden-yellow Brazilian Ipê blossom tree!
                val h = 4.2f + r * 1.8f
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.30f, 0.46f, h, 6), tx = x, ty = y + h * 0.5f, tz = z), trunk))
                structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(3.1f + r * 1.0f, 8, 6), tx = x, ty = y + h + 1.6f, tz = z, sy = 0.72f), 0xFFEAB308.toInt()))
            }
        }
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
        // Sturdy cattle torso & spotted flank patch
        loc(0f, 1.32f, 0f, MeshBuilder.createTaperedBox(0.92f, 0.96f, 2.08f, 0.92f, 0.95f), base)
        loc(0.02f, 1.48f, -0.22f, MeshBuilder.createBox(0.98f, 0.66f, 0.78f), patch)
        loc(-0.02f, 1.36f, 0.56f, MeshBuilder.createBox(0.96f, 0.44f, 0.42f), patch)
        // Neck + head + pink snout + ears/horns
        loc(0f, 1.46f, 1.18f, MeshBuilder.createTaperedBox(0.56f, 0.62f, 0.55f, 0.85f, 0.80f), base, rx = 0.25f)
        loc(0f, 1.44f, 1.62f, MeshBuilder.createTaperedBox(0.46f, 0.46f, 0.68f, 0.72f, 0.80f), base, rx = 0.35f)
        loc(0f, 1.28f, 1.94f, MeshBuilder.createBox(0.32f, 0.24f, 0.18f), snout, rx = 0.35f)
        for (side in floatArrayOf(-1f, 1f)) {
            loc(side * 0.26f, 1.66f, 1.52f, MeshBuilder.createCone(0.06f, 0.26f, 5), horn, rx = -0.35f)
            // 4 legs anchored to pasture ground
            loc(side * 0.30f, 0.48f, 0.74f, MeshBuilder.createBox(0.18f, 0.96f, 0.18f), base)
            loc(side * 0.30f, 0.48f, -0.74f, MeshBuilder.createBox(0.18f, 0.96f, 0.18f), base)
        }
        // Tail
        loc(0f, 1.10f, -1.12f, MeshBuilder.createBox(0.08f, 0.66f, 0.08f), patch, rx = 0.18f)
    }

    private fun buildBrokenBridgeLip(
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        s: TrackSample,
        halfW: Float,
        isLaunchSide: Boolean
    ) {
        val yaw = atan2(s.tx, s.tz)
        val dir = if (isLaunchSide) 1f else -1f
        val concrete = 0xFF64748B.toInt()
        val brokenTimber = 0xFF78350F.toInt()
        val rustyRebar = 0xFF451A03.toInt()

        // Sloped wooden plank launch ramp on approach side (+0.85m lip!)
        if (isLaunchSide) {
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(halfW * 1.92f, 0.42f, 10.5f),
                        tx = s.x - s.tx * 5.0f, ty = s.y + 0.34f, tz = s.z - s.tz * 5.0f,
                        ry = yaw, rx = -0.11f
                    ),
                    brokenTimber
                )
            )
            // Painted yellow chevron warning planks right on the jump edge
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(halfW * 1.72f, 0.16f, 1.4f),
                        tx = s.x - s.tx * 0.6f, ty = s.y + 0.86f, tz = s.z - s.tz * 0.6f,
                        ry = yaw
                    ),
                    0xFFFACC15.toInt()
                )
            )
        }

        // Jagged broken concrete slab teeth + exposed bent girders pointing over the void
        for (xi in -3..3) {
            val lat = xi * (halfW * 0.27f)
            val jag = (1.6f + ((xi * 7 + 13) % 5) * 0.65f)
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(2.3f, 0.95f, jag),
                        tx = s.x + s.rx * lat + s.tx * dir * (jag * 0.45f),
                        ty = s.y - 0.35f,
                        tz = s.z + s.rz * lat + s.tz * dir * (jag * 0.45f),
                        ry = yaw, rx = dir * 0.20f
                    ),
                    concrete
                )
            )
            // Exposed rebar steel rods sticking out of the snap
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.08f, 0.08f, 2.8f, 6),
                        tx = s.x + s.rx * lat + s.tx * dir * (jag + 0.6f),
                        ty = s.y - 0.32f,
                        tz = s.z + s.rz * lat + s.tz * dir * (jag + 0.6f),
                        ry = yaw, rx = PI.toFloat() * 0.5f + dir * 0.28f
                    ),
                    rustyRebar
                )
            )
        }

        // Tall timber hazard beacon pylons flanking the broken bridge edge
        for (side in floatArrayOf(-1f, 1f)) {
            val px = s.x + s.rx * side * (halfW + 1.8f)
            val pz = s.z + s.rz * side * (halfW + 1.8f)
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.55f, 4.8f, 0.55f), tx = px, ty = s.y + 2.2f, tz = pz, ry = yaw), brokenTimber))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.52f, 8, 6), tx = px, ty = s.y + 4.85f, tz = pz), 0xFFEF4444.toInt()))
        }

        // Heavy collapsed bridge piers resting safely on the FAR sides of the crossing (outside lower road!)
        val fallenDist = 17.5f * dir
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(halfW * 1.4f, 1.0f, 7.2f),
                    tx = s.x + s.tx * fallenDist, ty = 2.6f, tz = s.z + s.tz * fallenDist,
                    ry = yaw + 0.14f * dir, rx = dir * 0.42f, rz = 0.08f
                ),
                concrete
            )
        )
    }

    private fun buildFarmLandmarks(
        samples: List<TrackSample>,
        halfW: Float,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>
    ) {
        val redBarn = 0xFF991B1B.toInt()
        val barnTrim = 0xFFF8FAFC.toInt()
        val barnRoof = 0xFF334155.toInt()
        val siloSteel = 0xFFCBD5E1.toInt()
        val siloBand = 0xFF64748B.toInt()
        val whiteTower = 0xFFF1F5F9.toInt()
        val wood = 0xFF6B4423.toInt()
        val windowGlow = 0xFFFDE68A.toInt()

        // 1. Classic Red Farm Barn + Twin Grain Silos near start straight
        val bx = -58f; val bz = -88f
        if (TrackLandmarks.isPointClearOfRoad(bx, bz, samples, halfW + 24f)) {
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(22f, 10.5f, 32f), tx = bx, ty = 4.6f, tz = bz), redBarn))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(24.5f, 6.2f, 33.8f, 0.22f, 0.96f), tx = bx, ty = 12.6f, tz = bz), barnRoof))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.3f, 6.2f, 7.6f), tx = bx + 11.1f, ty = 2.8f, tz = bz), barnTrim))
            for (wz in floatArrayOf(-10f, 0f, 10f)) {
                emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.4f, 2.2f, 2.2f), tx = bx + 11.15f, ty = 7.4f, tz = bz + wz), windowGlow))
            }
            for (sz in floatArrayOf(-21f, -31f)) {
                if (TrackLandmarks.isPointClearOfRoad(bx - 3f, bz + sz, samples, halfW + 10f)) {
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(4.6f, 4.6f, 19.5f, 12), tx = bx - 3f, ty = 9.0f, tz = bz + sz), siloSteel))
                    structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(4.65f, 12, 8), tx = bx - 3f, ty = 18.8f, tz = bz + sz, sy = 0.65f), siloBand))
                }
            }
        }

        // 2. Classic Wooden Farm Windmill ("moinho") overlooking the Karussell hairpin
        val wx = 335f; val wz = 365f; val wy = 3.2f
        if (TrackLandmarks.isPointClearOfRoad(wx, wz, samples, halfW + 14f)) {
            for (lx in floatArrayOf(-1f, 1f)) {
                for (lz in floatArrayOf(-1f, 1f)) {
                    structs.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(0.65f, 22f, 0.65f),
                                tx = wx + lx * 2.2f, ty = wy + 10.5f, tz = wz + lz * 2.2f,
                                rx = -lz * 0.14f, rz = lx * 0.14f
                            ),
                            wood
                        )
                    )
                }
            }
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(3.4f, 0.55f, 3.4f), tx = wx, ty = wy + 14.5f, tz = wz), wood))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.8f, 1.4f, 4.6f), tx = wx, ty = wy + 21.6f, tz = wz - 1.5f), 0xFF9A3412.toInt()))
            rotors.add(SpinningRotor(wx, wy + 21.6f, wz + 1.4f, yawDeg = 205f, scale = 1.65f, speedDegPerSec = 52f, phaseDeg = 12f, isWindmill = true))
        }

        // 3. Tall White Wind-Energy Turbines along northern & western horizon ridges
        val turbineCoords = arrayOf(
            floatArrayOf(-155f, 2f, -390f, 180f),
            floatArrayOf(20f, 3f, -455f, 190f),
            floatArrayOf(235f, 4f, -475f, 175f),
            floatArrayOf(535f, 5f, -345f, 210f),
            floatArrayOf(-445f, 4f, -155f, 155f),
            floatArrayOf(-475f, 3f, 285f, 145f)
        )
        turbineCoords.forEachIndexed { idx, t ->
            val tx = t[0]; val ty = t[1]; val tz = t[2]; val yawDeg = t[3]
            if (!TrackLandmarks.isPointClearOfRoad(tx, tz, samples, halfW + 14f)) return@forEachIndexed
            val towerH = 62f + (idx % 3) * 8f
            val radYaw = yawDeg * (PI.toFloat() / 180f)
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(1.25f, 2.7f, towerH, 10), tx = tx, ty = ty + towerH * 0.5f - 4f, tz = tz), whiteTower))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(2.8f, 2.8f, 6.2f), tx = tx, ty = ty + towerH - 3.6f, tz = tz, ry = radYaw), whiteTower))
            emissives.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.75f, 8, 6), tx = tx, ty = ty + towerH - 1.5f, tz = tz), 0xFFEF4444.toInt()))
            val hubX = tx + sin(radYaw) * 3.4f
            val hubZ = tz + cos(radYaw) * 3.4f
            rotors.add(
                SpinningRotor(
                    hubX, ty + towerH - 3.6f, hubZ,
                    yawDeg = yawDeg,
                    scale = 1.0f + (idx % 2) * 0.14f,
                    speedDegPerSec = 36f + idx * 4.5f,
                    phaseDeg = idx * 47f,
                    isWindmill = false
                )
            )
        }

        // 4. Shimmering Horizon River curving along the eastern side of the farm
        val riverCol = 0xFF0E7490.toInt()
        val bankCol = 0xFF786246.toInt()
        for (seg in -6..7) {
            val rz = seg * 85f
            val rx = 615f + sin(seg * 0.55f) * 48f
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createPlaneXZ(135f, 96f), tx = rx, ty = -2.2f, tz = rz, ry = sin(seg * 0.55f) * 0.18f), riverCol))
            structs.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createPlaneXZ(18f, 96f), tx = rx - 74f, ty = -2.0f, tz = rz, ry = sin(seg * 0.55f) * 0.18f), bankCol))
        }

        // Extra distant grazing herd along the northern meadow near the sunset horizon
        for (ci in 0 until 8) {
            val cx = -120f + ci * 28f
            val cz = -310f - (ci % 3) * 16f
            if (TrackLandmarks.isPointClearOfRoad(cx, cz, samples, halfW + 10f)) {
                addCow(structs, cx, -0.5f, cz, ci * 0.8f, ci % 2 == 0)
            }
        }
    }

    /**
     * Real-time spinning animation for all wind energy turbines & the classic farm windmill!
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
