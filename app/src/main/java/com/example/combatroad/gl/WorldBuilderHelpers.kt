package com.example.combatroad.gl

import com.example.combatroad.model.TrackSample
import kotlin.math.*
import kotlin.random.Random

/**
 * Shared low-poly architectural, terrain-ribbon, vegetation, prop, and horizon utilities
 * following the layered Ipanema / RioWorldBuilder visual construction standard.
 *
 * Coordinate convention (verified against TrackMath.kt: rx = htz, rz = -htx):
 *   +s.rx, +s.rz  ==  SCREEN LEFT
 *   -s.rx, -s.rz  ==  SCREEN RIGHT
 */
object WorldBuilderHelpers {

    /**
     * Converts polar skybox azimuth (degrees, 0° = +Z, +90° = +X) to world offset at [dist].
     */
    fun polarX(azDeg: Float, dist: Float): Float = sin(azDeg * (PI.toFloat() / 180f)) * dist
    fun polarZ(azDeg: Float, dist: Float): Float = cos(azDeg * (PI.toFloat() / 180f)) * dist

    fun isInZones(prog: Float, zones: List<com.example.combatroad.model.TrackZoneRange>): Boolean {
        for (z in zones) {
            if (prog in z.start..z.end) return true
        }
        return false
    }

    /**
     * Builds a smooth quad strip running beside the track between two consecutive samples [a] and [b].
     * Keeps sidewalks, beaches, embankments, lawns, retaining walls, and water ribbons flush against
     * the road curb with zero floating seams.
     */
    fun appendLateralQuad(
        a: TrackSample,
        b: TrackSample,
        latStart: Float,
        latEnd: Float,
        yOffStart: Float,
        yOffEnd: Float,
        argb: Int,
        out: MutableList<MeshData>
    ) {
        val ax0 = a.x + a.rx * latStart; val ay0 = a.y + yOffStart; val az0 = a.z + a.rz * latStart
        val ax1 = a.x + a.rx * latEnd;   val ay1 = a.y + yOffEnd;   val az1 = a.z + a.rz * latEnd
        val bx0 = b.x + b.rx * latStart; val by0 = b.y + yOffStart; val bz0 = b.z + b.rz * latStart
        val bx1 = b.x + b.rx * latEnd;   val by1 = b.y + yOffEnd;   val bz1 = b.z + b.rz * latEnd

        val ux = ax1 - ax0; val uy = ay1 - ay0; val uz = az1 - az0
        val vx = bx0 - ax0; val vy = by0 - ay0; val vz = bz0 - az0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val nLen = sqrt(nx * nx + ny * ny + nz * nz)
        if (nLen < 1e-5f) return
        nx /= nLen; ny /= nLen; nz /= nLen
        // Flip winding if needed so normal points generally upward for horizontal strips
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val bl = (argb and 0xFF) / 255f
        val flip = if (abs(yOffEnd - yOffStart) < abs(latEnd - latStart) && ny < 0f) -1f else 1f
        val fx = nx * flip; val fy = ny * flip; val fz = nz * flip

        val segLen = hypot(b.x - a.x, b.z - a.z).coerceAtLeast(0.5f)
        val vTile = segLen * 0.08f
        val verts = floatArrayOf(
            ax0, ay0, az0, fx, fy, fz, 0f, 0f, r, g, bl, 1f,
            ax1, ay1, az1, fx, fy, fz, 1f, 0f, r, g, bl, 1f,
            bx1, by1, bz1, fx, fy, fz, 1f, vTile, r, g, bl, 1f,
            bx0, by0, bz0, fx, fy, fz, 0f, vTile, r, g, bl, 1f
        )
        val idx = if (flip > 0f) {
            intArrayOf(0, 1, 2, 0, 2, 3)
        } else {
            intArrayOf(0, 2, 1, 0, 3, 2)
        }
        out.add(MeshData(verts, idx, hasVertexColors = true))
    }

    /**
     * Multi-part layered Mediterranean / European / Brazilian residential or commercial building.
     * Includes plinth base, main facade body, horizontal floor-slab/cornice bands, recessed window strips,
     * balcony ledges, pitched or stepped roof, and rooftop penthouse/equipment.
     */
    fun addLayeredBuilding(
        out: MutableList<MeshData>,
        emissives: MutableList<MeshData>?,
        cx: Float,
        baseY: Float,
        cz: Float,
        yaw: Float,
        width: Float,
        depth: Float,
        height: Float,
        wallColor: Int,
        trimColor: Int,
        roofColor: Int,
        windowColor: Int,
        floors: Int,
        pitchedRoof: Boolean = false,
        balconies: Boolean = true,
        glowWindows: Boolean = false,
        facingDirX: Float = 0f,
        facingDirZ: Float = 1f
    ) {
        val plinthH = 2.0f
        // Ground-anchored plinth base
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(width + 0.8f, plinthH, depth + 0.8f),
                    tx = cx, ty = baseY + plinthH * 0.5f, tz = cz, ry = yaw
                ),
                trimColor
            )
        )
        // Main facade body
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(width, height, depth),
                    tx = cx, ty = baseY + plinthH + height * 0.5f, tz = cz, ry = yaw
                ),
                wallColor
            )
        )
        // Floor bands / balconies & window ribbons
        val floorH = height / floors.coerceAtLeast(1)
        val useEmissiveWin = glowWindows && emissives != null
        for (fl in 0 until floors) {
            val fy = baseY + plinthH + fl * floorH
            if (fl > 0) {
                val bandExtra = if (balconies) 0.95f else 0.42f
                out.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(width + bandExtra, 0.36f, depth + bandExtra),
                            tx = cx, ty = fy, tz = cz, ry = yaw
                        ),
                        trimColor
                    )
                )
            }
            if (fl % 2 == 0 || floors <= 5) {
                val winTarget = if (useEmissiveWin && fl % 2 == 1) emissives!! else out
                winTarget.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createBox(width + 0.16f, floorH * 0.42f, depth + 0.16f),
                            tx = cx, ty = fy + floorH * 0.54f, tz = cz, ry = yaw
                        ),
                        windowColor
                    )
                )
            }
        }
        val topY = baseY + plinthH + height
        // Roofline cornice
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(width + 1.1f, 0.7f, depth + 1.1f),
                    tx = cx, ty = topY + 0.35f, tz = cz, ry = yaw
                ),
                trimColor
            )
        )
        if (pitchedRoof) {
            val roofH = (min(width, depth) * 0.34f).coerceIn(2.0f, 5.2f)
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(width + 1.5f, roofH, depth + 1.5f, 0.18f, 0.85f),
                        tx = cx, ty = topY + 0.7f + roofH * 0.5f, tz = cz, ry = yaw
                    ),
                    roofColor
                )
            )
        } else {
            // Stepped rooftop penthouse & HVAC
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(width * 0.58f, 2.8f, depth * 0.58f),
                        tx = cx, ty = topY + 2.0f, tz = cz, ry = yaw
                    ),
                    roofColor
                )
            )
            // Subtle warm/accent beacon on tall towers
            if (height > 28f && emissives != null) {
                emissives.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createSphere(0.7f, 6, 5),
                            tx = cx + facingDirX * 0.0f, ty = topY + 4.4f, tz = cz + facingDirZ * 0.0f
                        ),
                        windowColor
                    )
                )
            }
        }
    }

    /**
     * Multi-tier glass office skyscraper (uses textured `buildings` mesh for crisp glass mullions)
     * plus structural fins, setback crown, parapet trim, and spire/helipad detail.
     */
    fun addGlassSkyscraper(
        buildings: MutableList<MeshData>,
        structs: MutableList<MeshData>,
        emissives: MutableList<MeshData>?,
        cx: Float,
        baseY: Float,
        cz: Float,
        yaw: Float,
        w: Float,
        d: Float,
        totalH: Float,
        trimColor: Int,
        accentGlowColor: Int? = null,
        hasSpire: Boolean = false
    ) {
        val podiumH = (totalH * 0.18f).coerceIn(6f, 14f)
        val mainH = totalH * 0.60f
        val crownH = totalH - podiumH - mainH
        // Podium base
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(w + 2.4f, podiumH, d + 2.4f),
                    tx = cx, ty = baseY + podiumH * 0.5f, tz = cz, ry = yaw
                ),
                trimColor
            )
        )
        // Main glass tower shaft
        buildings.add(
            MeshBuilder.transformMesh(
                MeshBuilder.createBox(w, mainH, d),
                tx = cx, ty = baseY + podiumH + mainH * 0.5f, tz = cz, ry = yaw
            )
        )
        // Mid setback trim ledge
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(w + 0.9f, 0.85f, d + 0.9f),
                    tx = cx, ty = baseY + podiumH + mainH, tz = cz, ry = yaw
                ),
                trimColor
            )
        )
        // Tapered crown tier
        buildings.add(
            MeshBuilder.transformMesh(
                MeshBuilder.createTaperedBox(w * 0.78f, crownH, d * 0.78f, 0.78f, 0.78f),
                tx = cx, ty = baseY + podiumH + mainH + crownH * 0.5f, tz = cz, ry = yaw
            )
        )
        val topY = baseY + totalH
        // Rooftop parapet cap
        structs.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(w * 0.66f, 1.2f, d * 0.66f),
                    tx = cx, ty = topY + 0.6f, tz = cz, ry = yaw
                ),
                trimColor
            )
        )
        if (accentGlowColor != null && emissives != null) {
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(w * 0.82f, 0.65f, d * 0.82f),
                        tx = cx, ty = baseY + podiumH + mainH + 0.5f, tz = cz, ry = yaw
                    ),
                    accentGlowColor
                )
            )
        }
        if (hasSpire) {
            val spireH = 14f + (totalH * 0.22f).coerceAtMost(24f)
            structs.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.24f, 0.75f, spireH, 6),
                        tx = cx, ty = topY + spireH * 0.5f, tz = cz
                    ),
                    0xFFCBD5E1.toInt()
                )
            )
            if (accentGlowColor != null && emissives != null) {
                emissives.add(
                    MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createSphere(0.95f, 6, 5),
                            tx = cx, ty = topY + spireH + 0.4f, tz = cz
                        ),
                        accentGlowColor
                    )
                )
            }
        }
    }

    /**
     * Multi-tier motorsport grandstand with stepped spectator bleachers, concrete rear wall,
     * angled support columns, cantilevered roof canopy, and colorful fascia trim.
     */
    fun addGrandstand(
        out: MutableList<MeshData>,
        emissives: MutableList<MeshData>?,
        cx: Float,
        baseY: Float,
        cz: Float,
        yaw: Float,
        length: Float,
        depth: Float,
        tiers: Int,
        seatPrimary: Int,
        seatSecondary: Int,
        roofColor: Int,
        frameColor: Int = 0xFF334155.toInt(),
        faceSign: Float = 1f // +1 faces -localX, -1 faces +localX
    ) {
        val backH = 2.6f + tiers * 1.45f
        // Concrete foundation
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(depth + 1.2f, 1.8f, length + 1.0f),
                    tx = cx, ty = baseY + 0.9f, tz = cz, ry = yaw
                ),
                0xFF475569.toInt()
            )
        )
        // Stepped seating tiers rising away from road
        val cosY = cos(yaw); val sinY = sin(yaw)
        val tierD = depth / tiers.coerceAtLeast(1)
        for (t in 0 until tiers) {
            val localX = faceSign * (-depth * 0.5f + (t + 0.5f) * tierD)
            val th = 1.6f + (t + 1) * 1.25f
            val tx = cx + localX * cosY
            val tz = cz - localX * sinY
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(tierD + 0.15f, th, length),
                        tx = tx, ty = baseY + 1.6f + th * 0.5f, tz = tz, ry = yaw
                    ),
                    if (t % 2 == 0) seatPrimary else seatSecondary
                )
            )
        }
        // Steel roof columns at intervals along the rear spine
        val colCount = max(2, (length / 10f).toInt())
        val rearX = faceSign * (depth * 0.44f)
        val colH = backH + 5.2f
        for (ci in 0..colCount) {
            val localZ = -length * 0.46f + (ci.toFloat() / colCount) * length * 0.92f
            val px = cx + rearX * cosY + localZ * sinY
            val pz = cz - rearX * sinY + localZ * cosY
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.32f, 0.38f, colH, 6),
                        tx = px, ty = baseY + 1.6f + colH * 0.5f, tz = pz
                    ),
                    frameColor
                )
            )
        }
        // Cantilevered canopy roof angled subtly toward track
        val roofY = baseY + 1.6f + colH
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(depth + 3.2f, 0.65f, length + 1.6f),
                    tx = cx, ty = roofY, tz = cz, ry = yaw, rz = faceSign * 0.10f
                ),
                roofColor
            )
        )
        // Bright fascia strip facing track
        val lipX = -faceSign * (depth * 0.5f + 1.4f)
        val lx = cx + lipX * cosY
        val lz = cz - lipX * sinY
        val target = emissives ?: out
        target.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(0.55f, 0.72f, length + 1.5f),
                    tx = lx, ty = roofY - 0.5f, tz = lz, ry = yaw
                ),
                seatSecondary
            )
        )
    }

    /**
     * Multi-bay pit/paddock garage building with glass hospitality terrace above and awnings.
     */
    fun addPitBuilding(
        out: MutableList<MeshData>,
        buildings: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        cx: Float,
        baseY: Float,
        cz: Float,
        yaw: Float,
        length: Float,
        wallColor: Int,
        accentColor: Int
    ) {
        val w = 15f
        // Ground garage block
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(w, 6.2f, length),
                    tx = cx, ty = baseY + 3.1f, tz = cz, ry = yaw
                ),
                wallColor
            )
        )
        // Dark recessed garage door bays along length
        val bays = (length / 8f).toInt().coerceAtLeast(3)
        val cosY = cos(yaw); val sinY = sin(yaw)
        for (bi in 0 until bays) {
            val localZ = -length * 0.42f + (bi.toFloat() / max(1, bays - 1)) * length * 0.84f
            val bx = cx + localZ * sinY
            val bz = cz + localZ * cosY
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(w + 0.35f, 4.0f, 5.2f),
                        tx = bx, ty = baseY + 2.2f, tz = bz, ry = yaw
                    ),
                    0xFF1E293B.toInt()
                )
            )
        }
        // Upper hospitality glass suite
        buildings.add(
            MeshBuilder.transformMesh(
                MeshBuilder.createBox(w - 1.2f, 5.5f, length - 2f),
                tx = cx, ty = baseY + 9.1f, tz = cz, ry = yaw
            )
        )
        // Awning overhang & glowing sponsor band
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(w + 2.2f, 0.75f, length + 1.2f),
                    tx = cx, ty = baseY + 6.4f, tz = cz, ry = yaw
                ),
                accentColor
            )
        )
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(w + 0.4f, 0.65f, length + 0.4f),
                    tx = cx, ty = baseY + 12.1f, tz = cz, ry = yaw
                ),
                accentColor
            )
        )
        // Roof deck cap
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(w + 0.6f, 0.85f, length + 0.8f),
                    tx = cx, ty = baseY + 12.8f, tz = cz, ry = yaw
                ),
                0xFF334155.toInt()
            )
        )
    }

    /**
     * Overhead steel truss gantry arch spanning cleanly across the road.
     */
    fun addArchGantry(
        out: MutableList<MeshData>,
        emissives: MutableList<MeshData>?,
        s: TrackSample,
        halfW: Float,
        height: Float,
        pillarColor: Int,
        beamColor: Int,
        glowColor: Int? = null,
        bannerDepth: Float = 2.2f
    ) {
        val yaw = atan2(s.tx, s.tz)
        val span = halfW + 4.2f
        for (side in floatArrayOf(-1f, 1f)) {
            val px = s.x + s.rx * side * span
            val pz = s.z + s.rz * side * span
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.48f, 0.72f, height, 7),
                        tx = px, ty = s.y + height * 0.5f - 0.5f, tz = pz
                    ),
                    pillarColor
                )
            )
            // Concrete footing block
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(2.2f, 1.5f, 2.2f),
                        tx = px, ty = s.y + 0.25f, tz = pz, ry = yaw
                    ),
                    0xFF64748B.toInt()
                )
            )
        }
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(span * 2f + 2.6f, 1.9f, bannerDepth),
                    tx = s.x, ty = s.y + height - 0.9f, tz = s.z, ry = yaw
                ),
                beamColor
            )
        )
        if (glowColor != null && emissives != null) {
            emissives.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(span * 2f + 1.0f, 0.48f, bannerDepth + 0.28f),
                        tx = s.x, ty = s.y + height - 2.0f, tz = s.z, ry = yaw
                    ),
                    glowColor
                )
            )
        }
    }

    /**
     * Curved coastal / urban streetlamp with cantilevered arm and glowing luminaire.
     */
    fun addStreetLamp(
        out: MutableList<MeshData>,
        emissives: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        inwardX: Float,
        inwardZ: Float,
        height: Float = 8.4f,
        poleColor: Int = 0xFF475569.toInt(),
        bulbColor: Int = 0xFFFEF08A.toInt()
    ) {
        val yaw = atan2(inwardX, inwardZ)
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.14f, 0.24f, height, 6),
                    tx = x, ty = baseY + height * 0.5f, tz = z
                ),
                poleColor
            )
        )
        val armLen = 2.6f
        val ax = x + inwardX * armLen * 0.5f
        val az = z + inwardZ * armLen * 0.5f
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(0.18f, 0.18f, armLen),
                    tx = ax, ty = baseY + height - 0.1f, tz = az, ry = yaw
                ),
                poleColor
            )
        )
        emissives.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(0.65f, 0.28f, 1.0f),
                    tx = x + inwardX * armLen, ty = baseY + height - 0.25f, tz = z + inwardZ * armLen, ry = yaw
                ),
                bulbColor
            )
        )
    }

    /**
     * Lush curved coconut palm tree with segmented trunk & 6 drooping low-poly fronds.
     */
    fun addPalmTree(
        out: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        height: Float,
        leanX: Float,
        leanZ: Float,
        rng: Random
    ) {
        val trunkCol = 0xFF8D5B34.toInt()
        val midX = x + leanX * 0.45f
        val midZ = z + leanZ * 0.45f
        val topX = x + leanX
        val topZ = z + leanZ
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.24f, 0.40f, height * 0.56f, 6),
                    tx = (x + midX) * 0.5f, ty = baseY + height * 0.27f, tz = (z + midZ) * 0.5f,
                    rz = -leanX * 0.08f, rx = leanZ * 0.08f
                ),
                trunkCol
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.18f, 0.26f, height * 0.50f, 6),
                    tx = (midX + topX) * 0.5f, ty = baseY + height * 0.74f, tz = (midZ + topZ) * 0.5f,
                    rz = -leanX * 0.14f, rx = leanZ * 0.14f
                ),
                0xFF7A4D2A.toInt()
            )
        )
        val crownY = baseY + height
        val rotOff = rng.nextFloat() * PI.toFloat() * 2f
        for (f in 0 until 6) {
            val ang = rotOff + f * (PI.toFloat() * 2f / 6f)
            val fCol = if (f % 2 == 0) 0xFF22A845.toInt() else 0xFF34C759.toInt()
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(1.15f, 0.20f, 3.8f, 0.35f, 0.72f),
                        tx = topX + sin(ang) * 1.65f, ty = crownY - 0.1f, tz = topZ + cos(ang) * 1.65f,
                        ry = ang, rx = 0.34f
                    ),
                    fCol
                )
            )
        }
    }

    /**
     * Multi-tier conifer / alpine / spruce pine tree (never a single flat cone).
     */
    fun addPineTree(
        out: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        scale: Float,
        foliageDark: Int,
        foliageLight: Int,
        snowCap: Boolean = false
    ) {
        val trunkH = 2.6f * scale
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.28f * scale, 0.42f * scale, trunkH, 6),
                    tx = x, ty = baseY + trunkH * 0.5f, tz = z
                ),
                0xFF5C4033.toInt()
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCone(2.9f * scale, 4.4f * scale, 7),
                    tx = x, ty = baseY + trunkH + 1.8f * scale, tz = z
                ),
                foliageDark
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCone(2.2f * scale, 3.8f * scale, 7),
                    tx = x, ty = baseY + trunkH + 4.0f * scale, tz = z
                ),
                foliageLight
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCone(1.3f * scale, 3.0f * scale, 7),
                    tx = x, ty = baseY + trunkH + 6.0f * scale, tz = z
                ),
                if (snowCap) 0xFFF1F5F9.toInt() else foliageLight
            )
        )
    }

    /**
     * Iconic Brazilian Araucária tree (candelabra crown characteristic of Serra do Rio do Rastro).
     */
    fun addAraucariaTree(
        out: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        height: Float
    ) {
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.32f, 0.52f, height, 6),
                    tx = x, ty = baseY + height * 0.5f, tz = z
                ),
                0xFF5B4132.toInt()
            )
        )
        val topY = baseY + height
        // Wide flat candelabra saucer crown + secondary lower whorl
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(5.2f, 1.5f, 1.8f, 9),
                    tx = x, ty = topY + 0.6f, tz = z
                ),
                0xFF1A4D2E.toInt()
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(3.8f, 1.2f, 1.4f, 8),
                    tx = x, ty = topY - 1.4f, tz = z
                ),
                0xFF23663B.toInt()
            )
        )
    }

    /**
     * Tall slender Italian Cypress tree (characteristic of Monza / Mediterranean avenues).
     */
    fun addCypressTree(
        out: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        height: Float,
        color: Int = 0xFF1E4D31.toInt()
    ) {
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.22f, 0.30f, 2.0f, 6),
                    tx = x, ty = baseY + 1.0f, tz = z
                ),
                0xFF4F3828.toInt()
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.95f, 1.45f, height * 0.55f, 7),
                    tx = x, ty = baseY + 2.0f + height * 0.27f, tz = z
                ),
                color
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCone(1.05f, height * 0.50f, 7),
                    tx = x, ty = baseY + 2.0f + height * 0.72f, tz = z
                ),
                color
            )
        )
    }

    /**
     * Multi-puff sculpted broadleaf tree for parks, boulevards, and avenues.
     */
    fun addBroadleafTree(
        out: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        scale: Float,
        leafMain: Int,
        leafAlt: Int
    ) {
        val tH = 3.2f * scale
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.28f * scale, 0.44f * scale, tH, 6),
                    tx = x, ty = baseY + tH * 0.5f, tz = z
                ),
                0xFF6B4423.toInt()
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createSphere(2.4f * scale, 7, 5),
                    tx = x, ty = baseY + tH + 1.8f * scale, tz = z, sy = 0.85f
                ),
                leafMain
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createSphere(1.8f * scale, 6, 4),
                    tx = x + 1.3f * scale, ty = baseY + tH + 1.1f * scale, tz = z + 0.6f * scale
                ),
                leafAlt
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createSphere(1.7f * scale, 6, 4),
                    tx = x - 1.2f * scale, ty = baseY + tH + 1.2f * scale, tz = z - 0.5f * scale
                ),
                leafAlt
            )
        )
    }

    /**
     * Stylized yacht / sailboat with tapered hull, deckhouse, mast, and billowing sail.
     */
    fun addYachtOrSailboat(
        out: MutableList<MeshData>,
        x: Float,
        waterY: Float,
        z: Float,
        yaw: Float,
        scale: Float,
        sailColor: Int = 0xFFFFFFFF.toInt(),
        hullColor: Int = 0xFFF8FAFC.toInt(),
        isSuperYacht: Boolean = false
    ) {
        if (isSuperYacht) {
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(6.8f * scale, 2.8f * scale, 22f * scale, 0.45f, 0.90f),
                        tx = x, ty = waterY + 1.1f * scale, tz = z, ry = yaw
                    ),
                    hullColor
                )
            )
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(5.2f * scale, 2.4f * scale, 12f * scale),
                        tx = x, ty = waterY + 3.4f * scale, tz = z, ry = yaw
                    ),
                    0xFFE2E8F0.toInt()
                )
            )
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(3.8f * scale, 1.8f * scale, 7f * scale),
                        tx = x, ty = waterY + 5.2f * scale, tz = z, ry = yaw
                    ),
                    0xFFF8FAFC.toInt()
                )
            )
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createBox(5.4f * scale, 0.7f * scale, 11.4f * scale),
                        tx = x, ty = waterY + 3.6f * scale, tz = z, ry = yaw
                    ),
                    0xFF0F172A.toInt()
                )
            )
        } else {
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(3.0f * scale, 1.3f * scale, 8.2f * scale, 0.40f, 0.88f),
                        tx = x, ty = waterY + 0.5f * scale, tz = z, ry = yaw
                    ),
                    hullColor
                )
            )
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createCylinder(0.11f * scale, 0.14f * scale, 9.5f * scale, 5),
                        tx = x, ty = waterY + 5.5f * scale, tz = z
                    ),
                    0xFFCBD5E1.toInt()
                )
            )
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(0.25f * scale, 7.2f * scale, 4.4f * scale, 0.25f, 0.95f),
                        tx = x, ty = waterY + 5.2f * scale, tz = z, ry = yaw + 0.15f
                    ),
                    sailColor
                )
            )
        }
    }

    /**
     * Beach umbrella + optional reclining lounge base.
     */
    fun addBeachUmbrella(
        out: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        canopyColor: Int
    ) {
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(0.10f, 0.12f, 2.9f, 5),
                    tx = x, ty = baseY + 1.45f, tz = z
                ),
                0xFFF8FAFC.toInt()
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCone(2.15f, 0.82f, 8),
                    tx = x, ty = baseY + 3.05f, tz = z
                ),
                canopyColor
            )
        )
    }

    /**
     * Multi-layer desert / volcanic / basalt stratified rock formation.
     */
    fun addStratifiedMesa(
        out: MutableList<MeshData>,
        x: Float,
        baseY: Float,
        z: Float,
        radius: Float,
        height: Float,
        lowColor: Int,
        midColor: Int,
        capColor: Int,
        yaw: Float
    ) {
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(radius * 0.86f, radius * 1.18f, height * 0.45f, 7),
                    tx = x, ty = baseY + height * 0.22f, tz = z, ry = yaw
                ),
                lowColor
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(radius * 0.72f, radius * 0.88f, height * 0.35f, 7),
                    tx = x, ty = baseY + height * 0.58f, tz = z, ry = yaw + 0.3f
                ),
                midColor
            )
        )
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createCylinder(radius * 0.62f, radius * 0.74f, height * 0.25f, 7),
                    tx = x, ty = baseY + height * 0.86f, tz = z, ry = yaw + 0.6f
                ),
                capColor
            )
        )
    }

    /**
     * Tall vertical stone arch viaduct pier supporting elevated roadways over valleys.
     */
    fun addViaductPier(
        out: MutableList<MeshData>,
        s: TrackSample,
        halfW: Float,
        groundFloorY: Float,
        stoneColor: Int,
        trimColor: Int
    ) {
        val pierH = (s.y - groundFloorY).coerceAtLeast(6f)
        if (pierH < 7f) return
        val yaw = atan2(s.tx, s.tz)
        for (side in floatArrayOf(-1f, 1f)) {
            val px = s.x + s.rx * side * (halfW - 2.6f)
            val pz = s.z + s.rz * side * (halfW - 2.6f)
            out.add(
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(
                        MeshBuilder.createTaperedBox(3.4f, pierH, 3.8f, 0.78f, 1.0f),
                        tx = px, ty = groundFloorY + pierH * 0.5f - 1.2f, tz = pz, ry = yaw
                    ),
                    stoneColor
                )
            )
        }
        // Horizontal tie beam beneath deck
        out.add(
            MeshBuilder.colorize(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(halfW * 2f - 1.8f, 2.2f, 4.4f),
                    tx = s.x, ty = s.y - 2.4f, tz = s.z, ry = yaw
                ),
                trimColor
            )
        )
    }
}
