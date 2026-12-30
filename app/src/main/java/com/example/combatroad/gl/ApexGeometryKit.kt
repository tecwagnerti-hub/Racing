package com.example.combatroad.gl

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural flat-faceted 3D geometry primitives ported directly from the APEX // GARAGE
 * engine (Vec3, Color4, VertexMaterial, MeshBuilder), with a lossless adapter that routes
 * triangles into Combat Road's 12-float-stride MeshData sub-meshes (body, trim, glass,
 * chrome, headlights, taillights).
 */
data class ApexVec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: ApexVec3): ApexVec3 = ApexVec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: ApexVec3): ApexVec3 = ApexVec3(x - other.x, y - other.y, z - other.z)
    operator fun times(scalar: Float): ApexVec3 = ApexVec3(x * scalar, y * scalar, z * scalar)
    operator fun unaryMinus(): ApexVec3 = ApexVec3(-x, -y, -z)

    fun dot(other: ApexVec3): Float = x * other.x + y * other.y + z * other.z

    fun cross(other: ApexVec3): ApexVec3 = ApexVec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun normalized(): ApexVec3 {
        val len = length()
        return if (len > 1e-6f && len.isFinite()) ApexVec3(x / len, y / len, z / len) else UP
    }

    fun mirrorX(): ApexVec3 = ApexVec3(-x, y, z)

    fun rotateX(radians: Float): ApexVec3 {
        val c = cos(radians)
        val s = sin(radians)
        return ApexVec3(x, y * c - z * s, y * s + z * c)
    }

    fun rotateY(radians: Float): ApexVec3 {
        val c = cos(radians)
        val s = sin(radians)
        return ApexVec3(x * c + z * s, y, -x * s + z * c)
    }

    fun rotateZ(radians: Float): ApexVec3 {
        val c = cos(radians)
        val s = sin(radians)
        return ApexVec3(x * c - y * s, x * s + y * c, z)
    }

    companion object {
        val ZERO = ApexVec3(0f, 0f, 0f)
        val UP = ApexVec3(0f, 1f, 0f)
        val RIGHT = ApexVec3(1f, 0f, 0f)
        val FORWARD = ApexVec3(0f, 0f, 1f)

        fun lerp(a: ApexVec3, b: ApexVec3, t: Float): ApexVec3 = ApexVec3(
            a.x + (b.x - a.x) * t,
            a.y + (b.y - a.y) * t,
            a.z + (b.z - a.z) * t
        )

        fun computeNormal(a: ApexVec3, b: ApexVec3, c: ApexVec3): ApexVec3 {
            return (b - a).cross(c - a).normalized()
        }
    }
}

data class ApexColor4(val r: Float, val g: Float, val b: Float, val a: Float = 1f) {
    fun brighten(factor: Float): ApexColor4 = ApexColor4(
        (r * factor).coerceIn(0f, 1f),
        (g * factor).coerceIn(0f, 1f),
        (b * factor).coerceIn(0f, 1f),
        a
    )

    fun withAlpha(alpha: Float): ApexColor4 = copy(a = alpha.coerceIn(0f, 1f))

    companion object {
        fun fromHex(hex: Long, alpha: Float = 1f): ApexColor4 = ApexColor4(
            r = ((hex shr 16) and 0xFF) / 255f,
            g = ((hex shr 8) and 0xFF) / 255f,
            b = (hex and 0xFF) / 255f,
            a = alpha
        )

        fun fromArgb(argb: Int, alpha: Float = 1f): ApexColor4 = ApexColor4(
            r = ((argb ushr 16) and 0xFF) / 255f,
            g = ((argb ushr 8) and 0xFF) / 255f,
            b = (argb and 0xFF) / 255f,
            a = alpha
        )
    }
}

data class ApexVertexMaterial(
    val metallic: Float = 0.0f,
    val roughness: Float = 0.5f,
    val emissive: Float = 0.0f,
    val clearCoat: Float = 0.0f
) {
    companion object {
        val MATTE_RUBBER = ApexVertexMaterial(metallic = 0.02f, roughness = 0.88f, emissive = 0f, clearCoat = 0f)
        val CARBON_FIBER = ApexVertexMaterial(metallic = 0.25f, roughness = 0.36f, emissive = 0f, clearCoat = 0.35f)
        val DARK_PLASTIC = ApexVertexMaterial(metallic = 0.08f, roughness = 0.62f, emissive = 0f, clearCoat = 0.05f)
        val ALLOY_METAL = ApexVertexMaterial(metallic = 0.88f, roughness = 0.22f, emissive = 0f, clearCoat = 0.3f)
        val CHROME = ApexVertexMaterial(metallic = 0.96f, roughness = 0.12f, emissive = 0f, clearCoat = 0.5f)
        val BRAKE_DISC = ApexVertexMaterial(metallic = 0.78f, roughness = 0.38f, emissive = 0f, clearCoat = 0f)
        val CALIPER = ApexVertexMaterial(metallic = 0.45f, roughness = 0.28f, emissive = 0f, clearCoat = 0.7f)
        val GLASS = ApexVertexMaterial(metallic = 0.35f, roughness = 0.08f, emissive = 0f, clearCoat = 1.0f)
        val EMISSIVE_STRONG = ApexVertexMaterial(metallic = 0f, roughness = 0.2f, emissive = 1.8f, clearCoat = 0f)
        val EMISSIVE_SOFT = ApexVertexMaterial(metallic = 0f, roughness = 0.2f, emissive = 0.95f, clearCoat = 0f)
        val PAINT_TOOL = ApexVertexMaterial(metallic = 0.45f, roughness = 0.30f, emissive = 0f, clearCoat = 0.65f)
    }
}

private class BucketAccumulator {
    val floats = ArrayList<Float>(4096)
    val indices = ArrayList<Int>(1024)
    private var vertCount = 0

    fun addTri(a: ApexVec3, b: ApexVec3, c: ApexVec3, n: ApexVec3, col: ApexColor4) {
        addVertex(a, n, col)
        addVertex(b, n, col)
        addVertex(c, n, col)
        indices.add(vertCount - 3)
        indices.add(vertCount - 2)
        indices.add(vertCount - 1)
    }

    private fun addVertex(p: ApexVec3, n: ApexVec3, c: ApexColor4) {
        // Combat Road stride = 12 floats: [px, py, pz, nx, ny, nz, u, v, r, g, b, a]
        floats.add(p.x); floats.add(p.y); floats.add(p.z)
        floats.add(n.x); floats.add(n.y); floats.add(n.z)
        floats.add(0f); floats.add(0f)
        floats.add(c.r); floats.add(c.g); floats.add(c.b); floats.add(c.a)
        vertCount++
    }

    fun toMeshDataOrNull(): MeshData? {
        if (indices.isEmpty()) return null
        return MeshData(floats.toFloatArray(), indices.toIntArray(), hasVertexColors = true)
    }
}

/**
 * Emits chamfered, lofted, lathed, extruded, and tubular flat-faceted geometry matching
 * the APEX // GARAGE builders, sorting each triangle directly into Combat Road's shader buckets.
 */
class ApexMeshBuilder {
    private val bodyBucket = BucketAccumulator()
    private val trimBucket = BucketAccumulator()
    private val headBucket = BucketAccumulator()
    private val tailBucket = BucketAccumulator()
    private val chromeBucket = BucketAccumulator()
    private val glassBucket = BucketAccumulator()

    private fun pickBucket(c: ApexColor4, m: ApexVertexMaterial): BucketAccumulator = when {
        m.emissive > 0.5f -> if (c.r > 0.6f && c.g < 0.35f) tailBucket else headBucket
        m.metallic >= 0.85f -> chromeBucket
        m.clearCoat >= 0.95f && c.r < 0.14f && c.g < 0.16f && c.b < 0.18f -> glassBucket
        m.metallic <= 0.28f && m.roughness >= 0.35f && m.clearCoat <= 0.40f -> trimBucket
        else -> bodyBucket
    }

    fun addTri(
        a: ApexVec3,
        b: ApexVec3,
        c: ApexVec3,
        color: ApexColor4,
        material: ApexVertexMaterial,
        customNormal: ApexVec3? = null
    ) {
        val n = customNormal ?: ApexVec3.computeNormal(a, b, c)
        pickBucket(color, material).addTri(a, b, c, n, color)
    }

    fun addQuad(
        a: ApexVec3,
        b: ApexVec3,
        c: ApexVec3,
        d: ApexVec3,
        color: ApexColor4,
        material: ApexVertexMaterial,
        flipDiagonal: Boolean = false
    ) {
        if (!flipDiagonal) {
            addTri(a, b, c, color, material)
            addTri(a, c, d, color, material)
        } else {
            addTri(a, b, d, color, material)
            addTri(b, c, d, color, material)
        }
    }

    fun addMirroredTri(a: ApexVec3, b: ApexVec3, c: ApexVec3, color: ApexColor4, material: ApexVertexMaterial) {
        addTri(a, b, c, color, material)
        addTri(a.mirrorX(), c.mirrorX(), b.mirrorX(), color, material)
    }

    fun addMirroredQuad(a: ApexVec3, b: ApexVec3, c: ApexVec3, d: ApexVec3, color: ApexColor4, material: ApexVertexMaterial) {
        addQuad(a, b, c, d, color, material)
        addQuad(a.mirrorX(), d.mirrorX(), c.mirrorX(), b.mirrorX(), color, material)
    }

    fun addDoubleSidedQuad(a: ApexVec3, b: ApexVec3, c: ApexVec3, d: ApexVec3, color: ApexColor4, material: ApexVertexMaterial) {
        addQuad(a, b, c, d, color, material)
        addQuad(a, d, c, b, color, material)
    }

    fun addLoft(
        rings: List<List<ApexVec3>>,
        color: ApexColor4,
        material: ApexVertexMaterial,
        closedRing: Boolean = false,
        capStart: Boolean = false,
        capEnd: Boolean = false,
        ringColorFn: ((ringIdx: Int, segIdx: Int) -> ApexColor4)? = null
    ) {
        if (rings.size < 2) return
        val n = rings[0].size
        for (i in 0 until rings.size - 1) {
            val r0 = rings[i]
            val r1 = rings[i + 1]
            val limit = if (closedRing) n else n - 1
            for (j in 0 until limit) {
                val jNext = (j + 1) % n
                val col = ringColorFn?.invoke(i, j) ?: color
                // Route dark trim segments cleanly into trimBucket even when overall loft material is glossy paint
                val segMat = if (col != color && col.r < 0.08f && col.g < 0.09f && col.b < 0.11f && material.clearCoat > 0.5f && material.metallic > 0.35f) {
                    if (material.roughness <= 0.08f) material else ApexVertexMaterial.DARK_PLASTIC
                } else {
                    material
                }
                addQuad(r0[j], r1[j], r1[jNext], r0[jNext], col, segMat)
            }
        }
        if (capStart && rings.first().size >= 3) {
            val first = rings.first()
            val center = first.fold(ApexVec3.ZERO) { acc, v -> acc + v } * (1f / first.size)
            for (j in first.indices) {
                val jNext = (j + 1) % first.size
                addTri(center, first[jNext], first[j], color, material)
            }
        }
        if (capEnd && rings.last().size >= 3) {
            val last = rings.last()
            val center = last.fold(ApexVec3.ZERO) { acc, v -> acc + v } * (1f / last.size)
            for (j in last.indices) {
                val jNext = (j + 1) % last.size
                addTri(center, last[j], last[jNext], color, material)
            }
        }
    }

    fun addChamferedPrism(
        center: ApexVec3,
        halfX: Float,
        halfY: Float,
        halfZ: Float,
        bevel: Float,
        color: ApexColor4,
        material: ApexVertexMaterial,
        taperTopX: Float = 1f,
        taperTopZ: Float = 1f,
        rotY: Float = 0f,
        rotX: Float = 0f,
        rotZ: Float = 0f
    ) {
        val bx = bevel.coerceAtMost(halfX * 0.45f)
        val by = bevel.coerceAtMost(halfY * 0.45f)
        val bz = bevel.coerceAtMost(halfZ * 0.45f)

        fun xform(v: ApexVec3): ApexVec3 {
            var p = v
            if (rotX != 0f) p = p.rotateX(rotX)
            if (rotZ != 0f) p = p.rotateZ(rotZ)
            if (rotY != 0f) p = p.rotateY(rotY)
            return p + center
        }

        fun ringAt(y: Float, sx: Float, sz: Float, insetX: Float, insetZ: Float): List<ApexVec3> {
            val hx = (halfX * sx - insetX).coerceAtLeast(0.001f)
            val hz = (halfZ * sz - insetZ).coerceAtLeast(0.001f)
            val cx = (hx - bx * 0.85f).coerceAtLeast(0.0005f)
            val cz = (hz - bz * 0.85f).coerceAtLeast(0.0005f)
            return listOf(
                xform(ApexVec3(-cx, y, hz)),
                xform(ApexVec3(cx, y, hz)),
                xform(ApexVec3(hx, y, cz)),
                xform(ApexVec3(hx, y, -cz)),
                xform(ApexVec3(cx, y, -hz)),
                xform(ApexVec3(-cx, y, -hz)),
                xform(ApexVec3(-hx, y, -cz)),
                xform(ApexVec3(-hx, y, cz))
            )
        }

        val rings = listOf(
            ringAt(-halfY, 1f, 1f, bx * 0.7f, bz * 0.7f),
            ringAt(-halfY + by, 1f, 1f, 0f, 0f),
            ringAt(halfY - by, taperTopX, taperTopZ, 0f, 0f),
            ringAt(halfY, taperTopX, taperTopZ, bx * 0.7f, bz * 0.7f)
        )
        addLoft(rings, color, material, closedRing = true, capStart = true, capEnd = true)
    }

    fun addLatheX(
        center: ApexVec3,
        profileRX: List<Pair<Float, Float>>,
        segments: Int,
        color: ApexColor4,
        material: ApexVertexMaterial,
        capStart: Boolean = false,
        capEnd: Boolean = false,
        colorFn: ((profileIdx: Int, segIdx: Int) -> ApexColor4)? = null
    ) {
        val rings = ArrayList<List<ApexVec3>>(profileRX.size)
        for ((r, xOff) in profileRX) {
            val ring = ArrayList<ApexVec3>(segments)
            for (s in 0 until segments) {
                val angle = (s.toFloat() / segments) * (PI * 2.0).toFloat()
                ring.add(ApexVec3(center.x + xOff, center.y + sin(angle) * r, center.z + cos(angle) * r))
            }
            rings.add(ring)
        }
        addLoft(
            rings = rings,
            color = color,
            material = material,
            closedRing = true,
            capStart = capStart,
            capEnd = capEnd,
            ringColorFn = colorFn
        )
    }

    fun addExtrudedYZ(
        polygonYZ: List<Pair<Float, Float>>,
        x0: Float,
        x1: Float,
        color: ApexColor4,
        material: ApexVertexMaterial,
        bevelScale: Float = 0f,
        mirrorAcrossX: Boolean = false
    ) {
        if (polygonYZ.size < 3) return
        val n = polygonYZ.size
        val cy = polygonYZ.sumOf { it.first.toDouble() }.toFloat() / n
        val cz = polygonYZ.sumOf { it.second.toDouble() }.toFloat() / n

        fun emitOneSide(xa: Float, xb: Float) {
            val r0 = polygonYZ.map { ApexVec3(xa, it.first, it.second) }
            val r1 = polygonYZ.map { ApexVec3(xb, it.first, it.second) }
            if (bevelScale > 0f) {
                val r0b = polygonYZ.map { ApexVec3(xa, cy + (it.first - cy) * bevelScale, cz + (it.second - cz) * bevelScale) }
                val r1b = polygonYZ.map { ApexVec3(xb, cy + (it.first - cy) * bevelScale, cz + (it.second - cz) * bevelScale) }
                val midA = xa + (xb - xa) * 0.16f
                val midB = xa + (xb - xa) * 0.84f
                val m0 = polygonYZ.map { ApexVec3(midA, it.first, it.second) }
                val m1 = polygonYZ.map { ApexVec3(midB, it.first, it.second) }
                addLoft(listOf(r0b, m0, m1, r1b), color, material, closedRing = true, capStart = true, capEnd = true)
            } else {
                addLoft(listOf(r0, r1), color, material, closedRing = true, capStart = true, capEnd = true)
            }
        }

        val low = minOf(x0, x1)
        val high = maxOf(x0, x1)
        emitOneSide(low, high)
        if (mirrorAcrossX) {
            emitOneSide(-high, -low)
        }
    }

    fun addStrut(
        start: ApexVec3,
        end: ApexVec3,
        radius: Float,
        sides: Int = 6,
        color: ApexColor4,
        material: ApexVertexMaterial
    ) {
        val dir = end - start
        if (dir.length() < 1e-5f) return
        val fwd = dir.normalized()
        val ref = if (abs(fwd.y) < 0.9f) ApexVec3.UP else ApexVec3.RIGHT
        val u = fwd.cross(ref).normalized()
        val v = fwd.cross(u).normalized()

        val r0 = ArrayList<ApexVec3>(sides)
        val r1 = ArrayList<ApexVec3>(sides)
        for (i in 0 until sides) {
            val angle = (i.toFloat() / sides) * (PI * 2.0).toFloat()
            val offset = (u * cos(angle) + v * sin(angle)) * radius
            r0.add(start + offset)
            r1.add(end + offset)
        }
        addLoft(listOf(r0, r1), color, material, closedRing = true, capStart = true, capEnd = true)
    }

    fun addPipeZ(
        center: ApexVec3,
        innerR: Float,
        outerR: Float,
        length: Float,
        segments: Int,
        outerColor: ApexColor4,
        innerColor: ApexColor4,
        material: ApexVertexMaterial,
        slantTopZ: Float = 0f
    ) {
        val hz = length * 0.5f
        val outer0 = ArrayList<ApexVec3>(segments)
        val outer1 = ArrayList<ApexVec3>(segments)
        val inner0 = ArrayList<ApexVec3>(segments)
        val inner1 = ArrayList<ApexVec3>(segments)

        for (i in 0 until segments) {
            val a = (i.toFloat() / segments) * (PI * 2.0).toFloat()
            val c = cos(a)
            val s = sin(a)
            val slant = s * slantTopZ
            outer0.add(ApexVec3(center.x + c * outerR, center.y + s * outerR, center.z - hz))
            outer1.add(ApexVec3(center.x + c * outerR, center.y + s * outerR, center.z + hz + slant))
            inner0.add(ApexVec3(center.x + c * innerR, center.y + s * innerR, center.z - hz))
            inner1.add(ApexVec3(center.x + c * innerR, center.y + s * innerR, center.z + hz + slant))
        }
        addLoft(listOf(outer0, outer1), outerColor, material, closedRing = true)
        addLoft(listOf(outer1, inner1), outerColor.brighten(0.85f), material, closedRing = true)
        addLoft(listOf(inner1, inner0), innerColor, ApexVertexMaterial.MATTE_RUBBER, closedRing = true)
    }

    fun addWheelArchFlare(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        innerRadius: Float,
        outerRadius: Float,
        width: Float,
        segments: Int,
        color: ApexColor4,
        material: ApexVertexMaterial
    ) {
        val sign = if (centerX >= 0f) 1f else -1f
        val outerLip = ArrayList<ApexVec3>(segments + 1)
        val innerLip = ArrayList<ApexVec3>(segments + 1)
        val deepLip = ArrayList<ApexVec3>(segments + 1)
        for (i in 0..segments) {
            val t = i.toFloat() / segments
            val angle = (-0.18f + t * 1.36f) * PI.toFloat()
            val cz = cos(angle)
            val sy = sin(angle)
            outerLip.add(ApexVec3(centerX + sign * width * 0.65f, centerY + sy * outerRadius, centerZ + cz * outerRadius))
            innerLip.add(ApexVec3(centerX + sign * width, centerY + sy * innerRadius, centerZ + cz * innerRadius))
            deepLip.add(ApexVec3(centerX - sign * 0.14f, centerY + sy * (innerRadius * 0.98f), centerZ + cz * (innerRadius * 0.98f)))
        }
        if (sign > 0f) {
            addLoft(listOf(outerLip, innerLip), color, material, closedRing = false)
            addLoft(listOf(innerLip, deepLip), ApexColor4.fromHex(0x0B0D12), ApexVertexMaterial.DARK_PLASTIC, closedRing = false)
        } else {
            addLoft(listOf(innerLip, outerLip), color, material, closedRing = false)
            addLoft(listOf(deepLip, innerLip), ApexColor4.fromHex(0x0B0D12), ApexVertexMaterial.DARK_PLASTIC, closedRing = false)
        }
    }

    fun flushToCombatRoad(
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        glassParts: MutableList<MeshData>
    ) {
        bodyBucket.toMeshDataOrNull()?.let { bodyParts.add(it) }
        trimBucket.toMeshDataOrNull()?.let { trimParts.add(it) }
        headBucket.toMeshDataOrNull()?.let { headParts.add(it) }
        tailBucket.toMeshDataOrNull()?.let { tailParts.add(it) }
        chromeBucket.toMeshDataOrNull()?.let { chromeParts.add(it) }
        glassBucket.toMeshDataOrNull()?.let { glassParts.add(it) }
    }
}
