package com.example.combatroad.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.VehiclePhysics
import com.example.combatroad.model.*
import kotlin.math.*

data class ParticleData(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var life: Float, var maxLife: Float,
    var size: Float,
    var r: Float, var g: Float, var b: Float,
    var additive: Boolean = true
)

data class ShockwaveData(
    var x: Float, var y: Float, var z: Float,
    var life: Float, var maxLife: Float,
    var maxRadius: Float,
    var r: Float, var g: Float, var b: Float,
    var isHeatField: Boolean = false
)

data class SkidMarkData(
    var x: Float, var y: Float, var z: Float,
    var heading: Float,
    var life: Float, var maxLife: Float,
    var width: Float = 0.28f
)

data class LightningBoltData(
    val points: FloatArray,
    var life: Float,
    val maxLife: Float
)

data class WeatherFlakeData(
    var ox: Float, var oy: Float, var oz: Float,
    var speedY: Float, var swayPhase: Float, var size: Float
)

class DynamicQuadBatch(private val maxQuads: Int) {
    private val vertices = FloatArray(maxQuads * 6 * 12)
    private val mesh = Mesh(vertices, null, hasVertexColors = true, usage = GLES30.GL_DYNAMIC_DRAW)
    private var quadCount = 0

    fun begin() {
        quadCount = 0
    }

    fun addBillboardQuad(
        wx: Float, wy: Float, wz: Float,
        rightX: Float, rightY: Float, rightZ: Float,
        upX: Float, upY: Float, upZ: Float,
        halfW: Float, halfH: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (quadCount >= maxQuads) return
        val rx = rightX * halfW; val ry = rightY * halfW; val rz = rightZ * halfW
        val ux = upX * halfH; val uy = upY * halfH; val uz = upZ * halfH
        pushQuad(
            wx - rx - ux, wy - ry - uy, wz - rz - uz, 0f, 1f,
            wx + rx - ux, wy + ry - uy, wz + rz - uz, 1f, 1f,
            wx + rx + ux, wy + ry + uy, wz + rz + uz, 1f, 0f,
            wx - rx + ux, wy - ry + uy, wz - rz + uz, 0f, 0f,
            r, g, b, a
        )
    }

    fun addGroundQuad(
        wx: Float, wy: Float, wz: Float,
        fwdX: Float, fwdZ: Float,
        halfW: Float, halfLen: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (quadCount >= maxQuads) return
        val rightX = fwdZ
        val rightZ = -fwdX
        val rx = rightX * halfW; val rz = rightZ * halfW
        val fx = fwdX * halfLen; val fz = fwdZ * halfLen
        pushQuad(
            wx - rx - fx, wy, wz - rz - fz, 0f, 1f,
            wx + rx - fx, wy, wz + rz - fz, 1f, 1f,
            wx + rx + fx, wy, wz + rz + fz, 1f, 0f,
            wx - rx + fx, wy, wz - rz + fz, 0f, 0f,
            r, g, b, a
        )
    }

    private fun pushQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        var o = quadCount * 72
        fun put(x: Float, y: Float, z: Float, u: Float, v: Float) {
            vertices[o++] = x; vertices[o++] = y; vertices[o++] = z
            vertices[o++] = 0f; vertices[o++] = 1f; vertices[o++] = 0f
            vertices[o++] = u; vertices[o++] = v
            vertices[o++] = r; vertices[o++] = g; vertices[o++] = b; vertices[o++] = a
        }
        put(x0, y0, z0, u0, v0); put(x1, y1, z1, u1, v1); put(x2, y2, z2, u2, v2)
        put(x0, y0, z0, u0, v0); put(x2, y2, z2, u2, v2); put(x3, y3, z3, u3, v3)
        quadCount++
    }

    fun flush(unlit: ShaderProgram, viewProj: FloatArray, texId: Int = 0, additive: Boolean = false) {
        if (quadCount == 0) return
        val activeVerts = quadCount * 6
        mesh.updateDynamicVertices(vertices, activeVerts)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        if (additive) {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        } else {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        }
        unlit.use()
        unlit.setMat4("uMvpMatrix", viewProj)
        unlit.setVec2("uUvScale", 1f, 1f)
        unlit.setVec4("uColor", 1f, 1f, 1f, 1f)
        unlit.setInt("uUseVertexColor", 1)
        if (texId != 0) {
            unlit.setInt("uUseTexture", 1)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            unlit.setInt("uTexture", 0)
        } else {
            unlit.setInt("uUseTexture", 0)
        }
        mesh.draw(GLES30.GL_TRIANGLES, activeVerts)
        if (additive) GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
    }

    fun dispose() = mesh.dispose()
}

class PowerUpVisualBuilder(private val textures: TextureManager) {

    // Reusable scratch matrices to eliminate per-frame GC allocations
    private val scratchMat = FloatArray(16)
    private val scratchMvp = FloatArray(16)
    private val scratchNorm3 = FloatArray(9)

    // Bespoke 3D sculptures per PowerUpType
    private val pickupMeshes: Map<PowerUpType, Mesh>
    private val orbRingMesh: Mesh = MeshBuilder.createTorus(1.18f, 0.075f, 8, 26).toMesh()
    private val pickupAuraDiscMesh: Mesh = MeshBuilder.createPlaneXZ(3.2f, 3.2f).toMesh()
    private val badgeQuadMesh: Mesh = MeshBuilder.createPlaneXY(1.42f, 1.42f).toMesh()

    // Bespoke Projectiles
    private val shuntMesh: Mesh
    private val boltMesh: Mesh
    private val mineMesh: Mesh
    private val mineBeaconMesh: Mesh = MeshBuilder.createSphere(0.28f, 12, 10).toMesh()
    private val minePillarMesh: Mesh = MeshBuilder.createCylinder(0.12f, 0.36f, 5.6f, 10, capped = false).toMesh()
    private val snowballMesh: Mesh
    private val puddleMesh: Mesh = MeshBuilder.createPlaneXZ(5.4f, 5.4f).toMesh()

    // Career golden hoop
    private val careerRingOuterMesh: Mesh = MeshBuilder.createTorus(3.2f, 0.24f, 10, 28).toMesh()
    private val careerRingInnerMesh: Mesh = MeshBuilder.createTorus(2.65f, 0.1f, 8, 28).toMesh()

    // Reticle, Shockwaves & 3D Blur rounded-square neon bag tiles
    private val targetReticleMesh: Mesh = MeshBuilder.createTorus(1.92f, 0.10f, 8, 26).toMesh()
    private val targetInnerReticleMesh: Mesh = MeshBuilder.createTorus(1.42f, 0.06f, 8, 24).toMesh()
    private val shockwaveTorusMesh: Mesh = MeshBuilder.transformMesh(MeshBuilder.createTorus(1f, 0.12f, 8, 28), rx = PI.toFloat() * 0.5f).toMesh()
    private val energyCoreSphereMesh: Mesh = MeshBuilder.createSphere(0.72f, 16, 12).toMesh()
    private val heatShellMesh: Mesh = MeshBuilder.createSphere(1.0f, 14, 10).toMesh()
    private val bagTileQuadMesh: Mesh = MeshBuilder.createPlaneXY(0.86f, 0.86f).toMesh()

    // Rural animals (sculpted organic torsos + swinging legs)
    private val animalTorsoCat: Mesh
    private val animalTorsoDog: Mesh
    private val animalTorsoCow: Mesh
    private val animalTorsoHorse: Mesh
    private val animalLegMesh: Mesh = MeshBuilder.colorize(
        MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.085f, 0.07f, 0.68f, 8), ty = -0.34f),
        0xFF334155.toInt()
    ).toMesh()

    val additiveBatch = DynamicQuadBatch(1100)
    val alphaBatch = DynamicQuadBatch(1100)
    private val lightningVerts = FloatArray(16 * 12 * 6)
    private val lightningMesh = Mesh(lightningVerts, null, hasVertexColors = true, usage = GLES30.GL_DYNAMIC_DRAW)

    init {
        val chrome = 0xFFE2E8F0.toInt()
        val dark = 0xFF1E293B.toInt()

        // 1. Bespoke 3D pickup icon sculptures with readable arcade silhouettes
        pickupMeshes = mapOf(
            PowerUpType.NITRO to MeshBuilder.merge(
                listOf(
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.22f, 0.24f, 0.92f, 12), tx = -0.22f, rz = -0.25f), 0xFF22C55E.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.22f, 0.24f, 0.92f, 12), tx = 0.22f, rz = -0.25f), 0xFF22C55E.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.18f, 0.42f, 10), tx = -0.14f, ty = 0.56f, rz = -0.25f), 0xFFBBF7D0.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.18f, 0.42f, 10), tx = 0.30f, ty = 0.56f, rz = -0.25f), 0xFFBBF7D0.toInt()),
                    MeshBuilder.colorize(MeshBuilder.createBox(0.56f, 0.16f, 0.28f), chrome)
                ),
                forceColors = true
            ).toMesh(),

            PowerUpType.SHUNT to MeshBuilder.merge(
                listOf(
                    MeshBuilder.colorize(MeshBuilder.createSphere(0.46f, 12, 10), 0xFFEF4444.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.68f, 0.075f, 8, 22), rx = 0.7f), 0xFFFCA5A5.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.68f, 0.075f, 8, 22), rx = -0.7f, ry = 1.0f), 0xFFFFEDD5.toInt())
                ),
                forceColors = true
            ).toMesh(),

            PowerUpType.BARGE to MeshBuilder.merge(
                listOf(
                    MeshBuilder.colorize(MeshBuilder.createSphere(0.38f, 12, 10), 0xFF581C87.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.68f, 0.065f, 8, 22), rx = 0.45f), 0xFF7E22CE.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.92f, 0.055f, 8, 24), rx = -0.65f, ry = 0.9f), 0xFFA855F7.toInt())
                ),
                forceColors = true
            ).toMesh(),

            PowerUpType.SHIELD to MeshBuilder.merge(
                listOf(
                    MeshBuilder.colorize(MeshBuilder.createCylinder(0.68f, 0.54f, 0.22f, 6), 0xFFCBD5E1.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createOctahedron(0.42f), ty = 0.14f), 0xFFF8FAFC.toInt())
                ),
                forceColors = true
            ).toMesh(),

            PowerUpType.BOLT to MeshBuilder.merge(
                listOf(
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.16f, 1.25f, 8), rx = PI.toFloat() * 0.45f), 0xFFC084FC.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.11f, 0.92f, 8), tx = -0.34f, ty = -0.1f, rx = PI.toFloat() * 0.45f), 0xFFE9D5FF.toInt()),
                    MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.11f, 0.92f, 8), tx = 0.34f, ty = -0.1f, rx = PI.toFloat() * 0.45f), 0xFFE9D5FF.toInt())
                ),
                forceColors = true
            ).toMesh(),

            PowerUpType.MINE to MeshBuilder.merge(
                buildList {
                    add(MeshBuilder.colorize(MeshBuilder.createSphere(0.48f, 14, 10), 0xFFFF6B00.toInt()))
                    add(MeshBuilder.colorize(MeshBuilder.createSphere(0.32f, 10, 8), 0xFFFEF08A.toInt()))
                    for (k in 0 until 8) {
                        val ang = k * PI.toFloat() / 4f
                        add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.12f, 0.42f, 6), tx = sin(ang) * 0.56f, tz = cos(ang) * 0.56f, rx = -cos(ang) * 1.45f, rz = sin(ang) * 1.45f), 0xFFFDBA74.toInt()))
                    }
                },
                forceColors = true
            ).toMesh(),

            PowerUpType.REPAIR to MeshBuilder.merge(
                listOf(
                    MeshBuilder.colorize(MeshBuilder.createBox(0.92f, 0.30f, 0.28f), 0xFFFEF08A.toInt()),
                    MeshBuilder.colorize(MeshBuilder.createBox(0.30f, 0.92f, 0.28f), 0xFFFEF08A.toInt()),
                    MeshBuilder.colorize(MeshBuilder.createTorus(0.76f, 0.07f, 8, 22), 0xFFFEF9C3.toInt())
                ),
                forceColors = true
            ).toMesh(),

            PowerUpType.SNOWBALL to MeshBuilder.merge(
                buildList {
                    add(MeshBuilder.colorize(MeshBuilder.createSphere(0.54f, 12, 10), 0xFFFFFFFF.toInt()))
                    add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.32f, 10, 8), tx = 0.34f, ty = 0.20f, tz = 0.12f), 0xFFF8FAFC.toInt()))
                    add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.28f, 10, 8), tx = -0.30f, ty = -0.14f, tz = 0.22f), 0xFFF1F5F9.toInt()))
                    add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.84f, 0.055f, 8, 22), rx = 0.65f, ry = 0.4f), 0xFFF8FAFC.toInt()))
                    add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.84f, 0.055f, 8, 22), rx = -0.75f, rz = 0.5f), 0xFFE2E8F0.toInt()))
                },
                forceColors = true
            ).toMesh()
        )

        // 2. Pulsing Hadouken Energy Discharge Orb (Descarga)
        shuntMesh = MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.createSphere(0.56f, 14, 12), 0xFFFFF7ED.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.92f, 0.14f, 10, 22), rx = 0.2f), 0xFFEF4444.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.86f, 0.10f, 8, 20), rx = PI.toFloat() * 0.5f, tz = -0.35f), 0xFFF97316.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.62f, 1.8f, 12), rx = -PI.toFloat() * 0.5f, tz = -1.05f), 0xFFDC2626.toInt())
            ),
            forceColors = true
        ).toMesh()

        // 3. Triple-Lance Plasma Bolt Projectile (light purple standard)
        boltMesh = MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.11f, 0.16f, 2.35f, 10), rx = PI.toFloat() * 0.5f), 0xFFF3E8FF.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.07f, 0.09f, 1.65f, 8), rx = PI.toFloat() * 0.5f, tx = -0.32f), 0xFFC084FC.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.07f, 0.09f, 1.65f, 8), rx = PI.toFloat() * 0.5f, tx = 0.32f), 0xFFC084FC.toInt())
            ),
            forceColors = true
        ).toMesh()

        // 4. Cosmic Miniature Sun Solar Mine (Mina Solar)
        mineMesh = MeshBuilder.merge(
            buildList {
                add(MeshBuilder.colorize(MeshBuilder.createSphere(0.76f, 16, 12), 0xFFFF6B00.toInt()))
                add(MeshBuilder.colorize(MeshBuilder.createSphere(0.50f, 12, 10), 0xFFFEF08A.toInt()))
                for (i in 0 until 10) {
                    val ang = i * PI.toFloat() * 0.2f
                    val tilt = if (i % 2 == 0) 0.28f else -0.35f
                    add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createCone(0.20f, 0.88f, 6),
                                tx = sin(ang) * 0.92f, ty = tilt * 0.4f, tz = cos(ang) * 0.92f,
                                rx = cos(ang) * 1.35f, rz = -sin(ang) * 1.35f
                            ),
                            if (i % 2 == 0) 0xFFFFB703.toInt() else 0xFFFF5500.toInt()
                        )
                    )
                }
                add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(1.18f, 0.09f, 8, 22), rx = 0.55f), 0xFFFDBA74.toInt()))
                add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(1.18f, 0.08f, 8, 22), rx = -0.75f, ry = 1.1f), 0xFFFEF08A.toInt()))
            },
            forceColors = true
        ).toMesh()

        // 5. Fluffy Matte White Powder Snowball (overlapping soft low-poly spheres)
        snowballMesh = MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.createSphere(1.22f, 14, 12), 0xFFFFFFFF.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.76f, 10, 8), tx = 0.64f, ty = 0.36f, tz = 0.22f), 0xFFF8FAFC.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.72f, 10, 8), tx = -0.60f, ty = -0.26f, tz = 0.46f), 0xFFF1F5F9.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.68f, 10, 8), tx = 0.14f, ty = -0.46f, tz = -0.66f), 0xFFF8FAFC.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.64f, 10, 8), tx = -0.42f, ty = 0.54f, tz = -0.42f), 0xFFFFFFFF.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.58f, 10, 8), tx = 0.38f, ty = -0.34f, tz = 0.58f), 0xFFE8EEF5.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.56f, 10, 8), tx = -0.28f, ty = 0.26f, tz = 0.66f), 0xFFFFFFFF.toInt())
            ),
            forceColors = true
        ).toMesh()

        // 6. Rounded Rural Animals
        animalTorsoCat = MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.createCapsule(0.19f, 0.46f).let { MeshBuilder.transformMesh(it, rx = PI.toFloat() * 0.5f) }, 0xFFF97316.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.20f, 10, 8), ty = 0.20f, tz = 0.36f), 0xFFFDBA74.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.08f, 0.14f, 6), tx = -0.10f, ty = 0.40f, tz = 0.36f), 0xFFF97316.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCone(0.08f, 0.14f, 6), tx = 0.10f, ty = 0.40f, tz = 0.36f), 0xFFF97316.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.05f, 0.38f), ty = 0.26f, tz = -0.42f, rx = 0.45f), 0xFFF97316.toInt())
            ),
            forceColors = true
        ).toMesh()

        animalTorsoDog = MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.25f, 0.58f), rx = PI.toFloat() * 0.5f), 0xFFA16207.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.32f, 0.30f, 0.36f), ty = 0.26f, tz = 0.50f), 0xFFD97706.toInt())
            ),
            forceColors = true
        ).toMesh()

        animalTorsoCow = MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.50f, 1.15f), rx = PI.toFloat() * 0.5f), 0xFFF8FAFC.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(1.04f, 0.44f, 0.72f), ty = 0.12f, tz = -0.12f), 0xFF18181B.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.58f, 0.54f, 0.62f), ty = 0.44f, tz = 1.12f), 0xFF1E293B.toInt())
            ),
            forceColors = true
        ).toMesh()

        animalTorsoHorse = MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.42f, 1.25f), rx = PI.toFloat() * 0.5f), 0xFF78350F.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.38f, 0.90f, 0.44f), ty = 0.70f, tz = 1.02f, rx = 0.35f), 0xFF78350F.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.32f, 0.32f, 0.60f), ty = 1.06f, tz = 1.38f, rx = 0.2f), 0xFF451A03.toInt())
            ),
            forceColors = true
        ).toMesh()
    }

    fun drawPickups(
        lit: ShaderProgram,
        unlit: ShaderProgram,
        pickups: List<PowerUpPickup>,
        viewProj: FloatArray,
        camPos: FloatArray,
        raceTime: Float
    ) {
        val m = FloatArray(16)
        val mvp = FloatArray(16)
        for (p in pickups) {
            if (p.respawnTimer > 0f) continue
            val dx = p.x - camPos[0]; val dy = p.y - camPos[1]; val dz = p.z - camPos[2]
            if (dx * dx + dy * dy + dz * dz > 42000f) continue

            val meta = Catalog.POWERUP_META[p.type] ?: continue
            val bob = sin(raceTime * 3.6f + p.rotPhase) * 0.24f
            val r = ((meta.colorHex ushr 16) and 0xFF) / 255f
            val g = ((meta.colorHex ushr 8) and 0xFF) / 255f
            val b = (meta.colorHex and 0xFF) / 255f

            // 1. Intense circular plasma ground reticle ring + ambient radial pool + side beacon nodes (matching image_cd0b338b.png!)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            unlit.use()
            val pulse = sin(raceTime * 4.8f + p.rotPhase)
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, p.x, p.y + 0.06f, p.z)
            val auraScale = 1.78f + 0.16f * pulse
            Matrix.scaleM(m, 0, auraScale, 1f, auraScale)
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
            unlit.setMat4("uMvpMatrix", mvp)
            unlit.setVec2("uUvScale", 1f, 1f)
            unlit.setInt("uUseVertexColor", 0)
            unlit.setInt("uUseTexture", 1)
            unlit.setVec4("uColor", r, g, b, 0.78f)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.glowDiscTexId)
            unlit.setInt("uTexture", 0)
            pickupAuraDiscMesh.draw()

            // Outer neon plasma ring on asphalt
            val ringScale = 1.42f + 0.09f * pulse
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, p.x, p.y + 0.09f, p.z)
            Matrix.rotateM(m, 0, 90f, 1f, 0f, 0f)
            Matrix.scaleM(m, 0, ringScale, ringScale, 1f)
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
            unlit.setMat4("uMvpMatrix", mvp)
            unlit.setInt("uUseTexture", 0)
            unlit.setInt("uUseVertexColor", 0)
            unlit.setVec4("uColor", r, g, b, 0.96f)
            orbRingMesh.draw()

            // Pure white-hot inner plasma ring filament directly on top
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, p.x, p.y + 0.105f, p.z)
            Matrix.rotateM(m, 0, 90f, 1f, 0f, 0f)
            Matrix.scaleM(m, 0, ringScale * 0.96f, ringScale * 0.96f, 0.42f)
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
            unlit.setMat4("uMvpMatrix", mvp)
            unlit.setVec4("uColor", 1f, 1f, 1f, 0.92f)
            orbRingMesh.draw()

            // Glowing left/right beacon spark nodes flanking the ground ring
            val toCamYaw = atan2(camPos[0] - p.x, camPos[2] - p.z)
            val rightX = cos(toCamYaw)
            val rightZ = -sin(toCamYaw)
            val nodeDist = ringScale * 1.24f
            unlit.setInt("uUseTexture", 1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.glowDiscTexId)
            for (side in floatArrayOf(-1f, 1f)) {
                Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, p.x + rightX * side * nodeDist, p.y + 0.14f, p.z + rightZ * side * nodeDist)
                Matrix.rotateM(m, 0, toCamYaw * 57.29578f, 0f, 1f, 0f)
                Matrix.scaleM(m, 0, 0.56f, 0.34f, 1f)
                Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
                unlit.setMat4("uMvpMatrix", mvp)
                unlit.setVec4("uColor", 1f, 1f, 1f, 0.90f)
                badgeQuadMesh.draw()
            }

            // 2. Floating BORDERLESS faceted luminous LED glyph billboard (NO square frame on the track!)
            val glyphTexId = textures.getTrackPickupTexId(p.type)
            val glyphScale = 3.18f + 0.16f * sin(raceTime * 5.2f + p.rotPhase * 2.2f)
            val hoverY = p.y + 1.98f + bob

            // Soft rising energy aura linking ground ring to floating icon
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, p.x, p.y + 0.95f, p.z)
            Matrix.rotateM(m, 0, toCamYaw * 57.29578f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, 1.55f, 2.25f, 1f)
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
            unlit.setMat4("uMvpMatrix", mvp)
            unlit.setVec4("uColor", r, g, b, 0.34f)
            badgeQuadMesh.draw()

            // Intense outer additive LED bloom halo directly behind icon
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, p.x, hoverY, p.z)
            Matrix.rotateM(m, 0, toCamYaw * 57.29578f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, glyphScale * 1.48f, glyphScale * 1.48f, 1f)
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
            unlit.setMat4("uMvpMatrix", mvp)
            unlit.setVec4("uColor", r, g, b, 0.62f)
            badgeQuadMesh.draw()

            // Crisp borderless luminous faceted glass-neon icon hovering cleanly over the road
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, p.x, hoverY, p.z)
            Matrix.rotateM(m, 0, toCamYaw * 57.29578f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, glyphScale, glyphScale, 1f)
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
            unlit.setMat4("uMvpMatrix", mvp)
            unlit.setVec4("uColor", 1f, 1f, 1f, 1f)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, glyphTexId)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            bagTileQuadMesh.draw()

            // Additive neon self-illumination pass so it glows vibrantly even against sunny sky/arches!
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            unlit.setVec4("uColor", 1f, 1f, 1f, 0.42f)
            bagTileQuadMesh.draw()
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(true)
        }
    }

    fun drawProjectiles(
        lit: ShaderProgram,
        unlit: ShaderProgram,
        projectiles: List<ProjectileState>,
        viewProj: FloatArray,
        raceTime: Float
    ) {
        val m = FloatArray(16)
        val mvp = FloatArray(16)
        for (p in projectiles) {
            if (!p.alive) continue
            when (p.kind) {
                ProjectileKind.SHUNT -> {
                    // Pulsing Hadouken energy discharge with shimmering heat distortion shells
                    val pulse = 1.0f + 0.22f * sin(raceTime * 22f + p.id)
                    val shimmer = 1.15f + 0.34f * sin(raceTime * 16f + p.id * 1.7f)
                    lit.use()
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, p.x, p.y, p.z)
                    Matrix.rotateM(m, 0, p.heading * 57.29578f, 0f, 1f, 0f)
                    Matrix.scaleM(m, 0, pulse, pulse, pulse * 1.12f)
                    drawLitColored(lit, shuntMesh, m, viewProj, 1f, 1f, 1f, 1.65f, 0.28f, 0.16f, useVertexColors = true)

                    // Spinning crimson plasma corona ring
                    Matrix.rotateM(m, 0, raceTime * 540f, 0f, 0f, 1f)
                    drawLitColored(lit, orbRingMesh, m, viewProj, 1f, 0.28f, 0.12f, 1.85f, 0.32f, 0.10f, 0.92f)

                    // Translucent heat-distortion aura spheres radiating around the orb
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                    GLES30.glDepthMask(false)
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, p.x, p.y, p.z)
                    Matrix.scaleM(m, 0, 1.15f * shimmer, 1.15f * shimmer, 1.45f * shimmer)
                    drawLitColored(lit, heatShellMesh, m, viewProj, 1f, 0.42f, 0.18f, 1.5f, 0.32f, 0.08f, opacity = 0.28f)
                    Matrix.scaleM(m, 0, 1.45f, 1.45f, 1.45f)
                    drawLitColored(lit, heatShellMesh, m, viewProj, 1f, 0.72f, 0.45f, 1.0f, 0.42f, 0.14f, opacity = 0.13f)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                    GLES30.glDepthMask(true)
                }
                ProjectileKind.BOLT -> {
                    lit.use()
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, p.x, p.y, p.z)
                    Matrix.rotateM(m, 0, p.heading * 57.29578f, 0f, 1f, 0f)
                    drawLitColored(lit, boltMesh, m, viewProj, 1f, 1f, 1f, 1.0f, 0.58f, 1.45f, useVertexColors = true)
                }
                ProjectileKind.MINE -> {
                    // Radiant cosmic miniature orange Sun pulsing like a star!
                    val pulse = 1.0f + 0.14f * sin(raceTime * 11f + p.id)
                    val flare = 1.0f + 0.28f * sin(raceTime * 18f + p.id * 2.1f)
                    val hoverY = p.y + sin(raceTime * 4.5f + p.id) * 0.14f

                    // Blazing solar ground pool glow
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                    GLES30.glDepthMask(false)
                    unlit.use()
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, p.x, hoverY - 0.62f, p.z)
                    Matrix.scaleM(m, 0, 1.65f * pulse, 1f, 1.65f * pulse)
                    Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
                    unlit.setMat4("uMvpMatrix", mvp)
                    unlit.setVec2("uUvScale", 1f, 1f)
                    unlit.setInt("uUseVertexColor", 0)
                    unlit.setInt("uUseTexture", 1)
                    unlit.setVec4("uColor", 1f, 0.45f, 0.04f, 0.85f)
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.glowDiscTexId)
                    unlit.setInt("uTexture", 0)
                    pickupAuraDiscMesh.draw()
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                    GLES30.glDepthMask(true)

                    // Solid cosmic solar orb core + rotating flare spikes
                    val spinRate = if (p.isPlanted) 130f else 480f
                    lit.use()
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, p.x, hoverY, p.z)
                    Matrix.rotateM(m, 0, raceTime * spinRate, if (p.isPlanted) 0.35f else 0.1f, 1f, if (p.isPlanted) 0.25f else 0.4f)
                    Matrix.scaleM(m, 0, pulse, pulse, pulse)
                    drawLitColored(lit, mineMesh, m, viewProj, 1f, 1f, 1f, 1.75f, 0.68f, 0.08f, useVertexColors = true)

                    // Additive solar corona shells & vertical cosmic beacon pillar (only once planted)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                    GLES30.glDepthMask(false)
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, p.x, hoverY, p.z)
                    Matrix.scaleM(m, 0, 1.38f * flare, 1.38f * flare, 1.38f * flare)
                    drawLitColored(lit, heatShellMesh, m, viewProj, 1f, 0.56f, 0.05f, 1.85f, 0.72f, 0.08f, opacity = 0.34f)
                    Matrix.scaleM(m, 0, 1.35f, 1.35f, 1.35f)
                    drawLitColored(lit, heatShellMesh, m, viewProj, 1f, 0.85f, 0.22f, 1.35f, 0.58f, 0.05f, opacity = 0.16f)

                    if (p.isPlanted) {
                        Matrix.setIdentityM(m, 0)
                        Matrix.translateM(m, 0, p.x, hoverY + 2.2f, p.z)
                        drawLitColored(lit, minePillarMesh, m, viewProj, 1f, 0.50f, 0.06f, 1.55f, 0.58f, 0.06f, opacity = 0.24f * (0.6f + 0.4f * sin(raceTime * 10f)))
                    }
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                    GLES30.glDepthMask(true)
                }
                ProjectileKind.SNOWBALL -> {
                    val melt = VehiclePhysics.computeSnowballMeltState(p.life)
                    val baseGroundY = p.groundY
                    // Landing zone / ground shadow disc beneath falling or rolling giant snowball
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glDepthMask(false)
                    unlit.use()
                    if (p.fallHeight > 0.1f) {
                        val dropFrac = (1f - (p.fallHeight / 42f).coerceIn(0f, 1f))
                        val warnScale = p.currentScale * (0.65f + 1.05f * dropFrac)
                        Matrix.setIdentityM(m, 0)
                        Matrix.translateM(m, 0, p.x, baseGroundY + 0.08f, p.z)
                        Matrix.scaleM(m, 0, warnScale, 1f, warnScale)
                        Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
                        unlit.setMat4("uMvpMatrix", mvp)
                        unlit.setVec2("uUvScale", 1f, 1f)
                        unlit.setInt("uUseVertexColor", 0)
                        unlit.setInt("uUseTexture", 1)
                        unlit.setVec4("uColor", 0.90f, 0.92f, 0.95f, 0.34f + 0.40f * dropFrac)
                        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.glowDiscTexId)
                        unlit.setInt("uTexture", 0)
                        pickupAuraDiscMesh.draw()
                    }
                    if (melt.puddleOpacity > 0.02f) {
                        Matrix.setIdentityM(m, 0)
                        Matrix.translateM(m, 0, p.x, baseGroundY + 0.07f, p.z)
                        Matrix.scaleM(m, 0, melt.puddleScale * p.currentScale * 0.85f, 1f, melt.puddleScale * p.currentScale * 0.85f)
                        Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)
                        unlit.setMat4("uMvpMatrix", mvp)
                        unlit.setVec2("uUvScale", 1f, 1f)
                        unlit.setInt("uUseVertexColor", 0)
                        unlit.setInt("uUseTexture", 1)
                        unlit.setVec4("uColor", 0.94f, 0.95f, 0.97f, melt.puddleOpacity)
                        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.waterPuddleTexId)
                        unlit.setInt("uTexture", 0)
                        puddleMesh.draw()
                    }
                    GLES30.glDepthMask(true)
                    if (!melt.isWarning || melt.blinkVisible) {
                        lit.use()
                        Matrix.setIdentityM(m, 0)
                        Matrix.translateM(m, 0, p.x, p.y + melt.iceSinkY * p.currentScale, p.z)
                        Matrix.rotateM(m, 0, raceTime * (if (p.fallHeight > 0.1f) 180f else 58f) + p.id * 37f, 0.4f, 1f, 0.2f)
                        Matrix.scaleM(m, 0, p.currentScale * melt.snowScaleXZ, p.currentScale * melt.snowScaleY, p.currentScale * melt.snowScaleXZ)
                        val snowEm = 0.09f + melt.blinkPulse * 0.22f
                        drawLitColored(
                            lit, snowballMesh, m, viewProj,
                            1f, 1f, 1f,
                            snowEm * 0.96f, snowEm * 0.97f, snowEm,
                            useVertexColors = true,
                            roughness = 0.94f,
                            metalness = 0.0f
                        )
                    }
                }
            }
        }
    }

    fun drawCareerRings(lit: ShaderProgram, rings: List<CareerRingState>, viewProj: FloatArray, raceTime: Float) {
        if (rings.isEmpty()) return
        lit.use()
        val m = FloatArray(16)
        for (ring in rings) {
            if (ring.collected) continue
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, ring.x, ring.y, ring.z)
            Matrix.rotateM(m, 0, ring.rotY * 57.29578f, 0f, 1f, 0f)
            val pulse = 1f + 0.06f * sin(raceTime * 6f + ring.id)
            Matrix.scaleM(m, 0, pulse, pulse, pulse)
            drawLitColored(lit, careerRingOuterMesh, m, viewProj, 0.98f, 0.78f, 0.14f, 0.95f, 0.65f, 0.08f)
            Matrix.rotateM(m, 0, raceTime * 110f, 0f, 0f, 1f)
            drawLitColored(lit, careerRingInnerMesh, m, viewProj, 1f, 0.95f, 0.5f, 1.2f, 1.0f, 0.25f)
        }
    }

    fun drawRuralAnimals(lit: ShaderProgram, animals: List<RuralAnimalState>, viewProj: FloatArray) {
        if (animals.isEmpty()) return
        lit.use()
        val m = FloatArray(16)
        for (a in animals) {
            val scale = when (a.kind) {
                AnimalKind.CAT, AnimalKind.DOG -> 1.15f
                else -> 1.0f
            }
            val legOffsetY = when (a.kind) {
                AnimalKind.CAT -> 0.42f
                AnimalKind.DOG -> 0.52f
                AnimalKind.COW -> 0.95f
                AnimalKind.HORSE -> 1.1f
            }
            val legSpanX = when (a.kind) {
                AnimalKind.CAT -> 0.14f
                AnimalKind.DOG -> 0.18f
                AnimalKind.COW -> 0.4f
                AnimalKind.HORSE -> 0.34f
            }
            val legSpanZ = when (a.kind) {
                AnimalKind.CAT -> 0.26f
                AnimalKind.DOG -> 0.36f
                AnimalKind.COW -> 0.78f
                AnimalKind.HORSE -> 0.85f
            }
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, a.x, a.y + a.airY + legOffsetY, a.z)
            Matrix.rotateM(m, 0, a.heading * 57.29578f, 0f, 1f, 0f)
            if (a.tumbleX != 0f) Matrix.rotateM(m, 0, a.tumbleX * 57.29578f, 1f, 0f, 0f)
            if (a.tumbleZ != 0f) Matrix.rotateM(m, 0, a.tumbleZ * 57.29578f, 0f, 0f, 1f)
            Matrix.scaleM(m, 0, scale, scale, scale)

            val torso = when (a.kind) {
                AnimalKind.CAT -> animalTorsoCat
                AnimalKind.DOG -> animalTorsoDog
                AnimalKind.COW -> animalTorsoCow
                AnimalKind.HORSE -> animalTorsoHorse
            }
            drawLitColored(lit, torso, m, viewProj, 1f, 1f, 1f, useVertexColors = true)

            val swing = sin(a.animPhase) * 32f
            val legScaleY = legOffsetY / 0.68f
            val legs = arrayOf(
                floatArrayOf(-legSpanX, legSpanZ, swing),
                floatArrayOf(legSpanX, legSpanZ, -swing),
                floatArrayOf(-legSpanX, -legSpanZ, -swing),
                floatArrayOf(legSpanX, -legSpanZ, swing)
            )
            for (lg in legs) {
                val lm = FloatArray(16)
                Matrix.setIdentityM(lm, 0)
                Matrix.multiplyMM(lm, 0, m, 0, FloatArray(16).apply { Matrix.setIdentityM(this, 0) }, 0)
                Matrix.translateM(lm, 0, lg[0], -0.25f, lg[1])
                Matrix.rotateM(lm, 0, lg[2], 1f, 0f, 0f)
                Matrix.scaleM(lm, 0, 1f, legScaleY, 1f)
                drawLitColored(lit, animalLegMesh, lm, viewProj, 1f, 1f, 1f, useVertexColors = true)
            }
        }
    }

    fun drawTargetReticle(lit: ShaderProgram, target: RacerState, viewProj: FloatArray, raceTime: Float) {
        lit.use()
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, target.x, target.y + 1.05f, target.z)
        val pulse = 1.0f + 0.14f * sin(raceTime * 10f)
        Matrix.rotateM(m, 0, raceTime * 145f, 0f, 1f, 0f)
        Matrix.scaleM(m, 0, pulse, pulse, pulse)
        val er = if (target.isRival) 1.38f else 1.18f
        val eg = if (target.isRival) 0.32f else 0.78f
        drawLitColored(lit, targetReticleMesh, m, viewProj, er, eg, 0.2f, er, eg, 0.15f)
        Matrix.rotateM(m, 0, -raceTime * 290f, 0f, 1f, 0f)
        drawLitColored(lit, targetInnerReticleMesh, m, viewProj, 1f, 0.9f, 0.35f, 1.3f, 0.9f, 0.2f)
    }

    private val scratchBagMat = FloatArray(16)
    private val scratchBagMvp = FloatArray(16)
    private val scratchBagClip = FloatArray(4)
    private val scratchBagVec = FloatArray(4)
    private val scratchBagEmptyOffsets = floatArrayOf(-0.33f, 0.0f, 0.33f)
    private val scratchBagLoadedOffsets = floatArrayOf(-0.50f, 0.0f, 0.50f)
    private val scratchBagDrawOrder = IntArray(3)
    private val bagSmoothFwdX = FloatArray(4) { 0f }
    private val bagSmoothFwdY = FloatArray(4) { 0f }
    private val bagSmoothFwdZ = FloatArray(4) { 1f }
    private val bagSmoothDist = FloatArray(4) { 2.40f }
    private val bagLastRaceTime = FloatArray(4) { -1f }
    private val bagLastRacerId = arrayOfNulls<String>(4)

    /**
     * Renders 3 floating translucent rounded-square neon glass power-up slots behind the rear bumper,
     * faithfully matching the Blur HUD reference (active slot enlarged & glowing brightly; secondary smaller; empty faint outline).
     * Anchored strictly to the racer's INTERPOLATED display pose while trailing gracefully along corners
     * so it glides softly with zero jitter and zero bolted stiffness.
     */
    fun drawBlur3DBag(
        unlit: ShaderProgram,
        racer: RacerState,
        viewProj: FloatArray,
        camPos: FloatArray,
        camRight: FloatArray,
        camUp: FloatArray,
        raceTime: Float,
        updateScreenAnchors: Boolean
    ) {
        val targetFwdX: Float; val targetFwdY: Float; val targetFwdZ: Float
        val upX: Float; val upY: Float; val upZ: Float
        if (racer.useBasis3D) {
            targetFwdX = racer.displayFwdX; targetFwdY = racer.displayFwdY; targetFwdZ = racer.displayFwdZ
            upX = racer.displayUpX; upY = racer.displayUpY; upZ = racer.displayUpZ
        } else {
            targetFwdX = sin(racer.displayHeading); targetFwdY = 0f; targetFwdZ = cos(racer.displayHeading)
            upX = 0f; upY = 1f; upZ = 0f
        }

        val pIdx = racer.playerIndex.coerceIn(0, 3)
        val dtBag = if (bagLastRaceTime[pIdx] < 0f || raceTime < bagLastRaceTime[pIdx] || bagLastRacerId[pIdx] != racer.id) {
            bagSmoothFwdX[pIdx] = targetFwdX
            bagSmoothFwdY[pIdx] = targetFwdY
            bagSmoothFwdZ[pIdx] = targetFwdZ
            bagSmoothDist[pIdx] = 2.40f
            0f
        } else {
            (raceTime - bagLastRaceTime[pIdx]).coerceIn(0f, 0.05f)
        }
        bagLastRaceTime[pIdx] = raceTime
        bagLastRacerId[pIdx] = racer.id

        if (dtBag > 0f) {
            val yawAlpha = 1f - exp(-(if (racer.drifting) 5.2f else 7.2f) * dtBag)
            val nfx = bagSmoothFwdX[pIdx] + (targetFwdX - bagSmoothFwdX[pIdx]) * yawAlpha
            val nfy = bagSmoothFwdY[pIdx] + (targetFwdY - bagSmoothFwdY[pIdx]) * yawAlpha
            val nfz = bagSmoothFwdZ[pIdx] + (targetFwdZ - bagSmoothFwdZ[pIdx]) * yawAlpha
            val fLen = sqrt(nfx * nfx + nfy * nfy + nfz * nfz).coerceAtLeast(0.001f)
            bagSmoothFwdX[pIdx] = nfx / fLen; bagSmoothFwdY[pIdx] = nfy / fLen; bagSmoothFwdZ[pIdx] = nfz / fLen

            val targetDist = 2.38f + (if (racer.boostTimer > 0f) 0.24f else 0f)
            bagSmoothDist[pIdx] += (targetDist - bagSmoothDist[pIdx]) * (1f - exp(-4.8f * dtBag))
        }

        val m = scratchBagMat
        val mvp = scratchBagMvp
        val clip = scratchBagClip
        val vec = scratchBagVec
        val activeSlot = racer.activeSlot.coerceIn(0, 2)

        val bagIsEmpty = racer.slots[0] == null && racer.slots[1] == null && racer.slots[2] == null

        // Anchor strictly to interpolated car pose behind the rear bumper along smoothed trailing heading
        val lift = racer.displayAirHeight + racer.displayHopY
        val rearX = racer.displayX + upX * (lift + 0.58f) - bagSmoothFwdX[pIdx] * bagSmoothDist[pIdx]
        val rearY = racer.displayY + upY * (lift + 0.58f) - bagSmoothFwdY[pIdx] * bagSmoothDist[pIdx]
        val rearZ = racer.displayZ + upZ * (lift + 0.58f) - bagSmoothFwdZ[pIdx] * bagSmoothDist[pIdx]
        val pullT = 0.18f
        val baseX = rearX + (camPos[0] - rearX) * pullT
        val baseY = rearY + (camPos[1] - rearY) * pullT * 0.30f
        val baseZ = rearZ + (camPos[2] - rearZ) * pullT

        // Fixed left-to-right order [0, 1, 2]; tighter cluster when bag is empty
        val slotOffsets = if (bagIsEmpty) scratchBagEmptyOffsets else scratchBagLoadedOffsets
        // camRight x camUp points from the tile straight back toward the camera (right-handed +Z)
        val camNormX = camRight[1] * camUp[2] - camRight[2] * camUp[1]
        val camNormY = camRight[2] * camUp[0] - camRight[0] * camUp[2]
        val camNormZ = camRight[0] * camUp[1] - camRight[1] * camUp[0]

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        unlit.use()

        // Render inactive slots first so the selected enlarged slot renders cleanly on top (no allocations)
        var outIdx = 0
        for (i in 0..2) {
            if (i != activeSlot) scratchBagDrawOrder[outIdx++] = i
        }
        scratchBagDrawOrder[2] = activeSlot

        for (oi in 0..2) {
            val slotIdx = scratchBagDrawOrder[oi]
            val type = racer.slots[slotIdx]
            val isActive = slotIdx == activeSlot
            val bob = sin(raceTime * 2.5f + slotIdx * 0.85f) * (if (!bagIsEmpty && isActive) 0.022f else 0.014f)
            val horizOff = slotOffsets[slotIdx]
            val vertOff = (if (!bagIsEmpty && isActive) 0.055f else if (!bagIsEmpty) -0.015f else 0f) + bob
            val wx = baseX + camRight[0] * horizOff + camUp[0] * vertOff
            val wy = baseY + camRight[1] * horizOff + camUp[1] * vertOff
            val wz = baseZ + camRight[2] * horizOff + camUp[2] * vertOff

            if (updateScreenAnchors) {
                vec[0] = wx; vec[1] = wy; vec[2] = wz; vec[3] = 1f
                Matrix.multiplyMV(clip, 0, viewProj, 0, vec, 0)
                if (clip[3] > 0.1f && type != null) {
                    val ndcX = clip[0] / clip[3]
                    val ndcY = clip[1] / clip[3]
                    racer.bagScreenSlots[slotIdx].visible = ndcX in -1.1f..1.1f && ndcY in -1.1f..1.1f
                    racer.bagScreenSlots[slotIdx].normX = (ndcX + 1f) * 0.5f
                    racer.bagScreenSlots[slotIdx].normY = (1f - ndcY) * 0.5f
                } else {
                    racer.bagScreenSlots[slotIdx].visible = false
                }
            }

            // Equal compact size when bag is completely empty; pleasant gentle breathing when loaded
            val baseSc = when {
                bagIsEmpty -> 0.34f
                isActive && type != null -> 0.70f
                isActive -> 0.44f
                type != null -> 0.48f
                else -> 0.36f
            }
            val sc = baseSc * (if (!bagIsEmpty && isActive && type != null) 1.0f + 0.022f * sin(raceTime * 3.2f) else 1.0f)

            // True right-handed camera-aligned billboard matrix (no yaw skew or mirroring)
            m[0] = camRight[0] * sc; m[1] = camRight[1] * sc; m[2] = camRight[2] * sc; m[3] = 0f
            m[4] = camUp[0] * sc;    m[5] = camUp[1] * sc;    m[6] = camUp[2] * sc;    m[7] = 0f
            m[8] = camNormX;         m[9] = camNormY;         m[10] = camNormZ;        m[11] = 0f
            m[12] = wx;              m[13] = wy;              m[14] = wz;              m[15] = 1f
            Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0)

            val texId = if (type != null) textures.getBlurBagSlotTexId(type) else textures.emptyBagSlotTexId
            val alpha = when {
                bagIsEmpty -> 0.36f
                type != null && isActive -> 0.98f
                type != null -> 0.78f
                isActive -> 0.50f
                else -> 0.34f
            }

            unlit.setMat4("uMvpMatrix", mvp)
            unlit.setVec2("uUvScale", 1f, 1f)
            unlit.setInt("uUseVertexColor", 0)
            unlit.setInt("uUseTexture", 1)
            unlit.setVec4("uColor", 1f, 1f, 1f, alpha)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            unlit.setInt("uTexture", 0)
            bagTileQuadMesh.draw()
        }

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
    }

    /**
     * Renders radioactive scarlet heat rays, pulsing energy rings & burning glow around vehicles hit by Descarga / Mina Solar.
     */
    fun drawRadioactiveCarAura(
        lit: ShaderProgram,
        racer: RacerState,
        viewProj: FloatArray,
        raceTime: Float
    ) {
        if (racer.radioactiveTimer <= 0f && racer.fireEffectTimer <= 0f) return
        val intensity = max(racer.radioactiveTimer / 4.4f, racer.fireEffectTimer / 4.2f).coerceIn(0f, 1f)
        val pulse = 1.0f + 0.16f * sin(raceTime * 19f)
        val m = scratchMat
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        lit.use()

        // Scarlet radioactive outer heat distortion shell
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, racer.displayX, racer.displayY + racer.displayAirHeight + racer.displayHopY + 0.95f, racer.displayZ)
        Matrix.scaleM(m, 0, 1.85f * pulse, 1.25f * pulse, 2.85f * pulse)
        drawLitColored(lit, heatShellMesh, m, viewProj, 1f, 0.16f, 0.08f, 1.45f, 0.18f, 0.06f, opacity = 0.22f * intensity)

        // Counter-rotating radioactive crimson heat rings
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, racer.x, racer.y + racer.airHeight + 0.85f, racer.z)
        Matrix.rotateM(m, 0, raceTime * 210f, 0f, 1f, 0.22f)
        Matrix.scaleM(m, 0, 1.85f, 1.85f, 1.85f)
        drawLitColored(lit, orbRingMesh, m, viewProj, 1f, 0.22f, 0.08f, 1.6f, 0.25f, 0.08f, opacity = 0.65f * intensity)

        Matrix.rotateM(m, 0, -raceTime * 320f, 0.35f, 1f, 0f)
        Matrix.scaleM(m, 0, 0.82f, 0.82f, 0.82f)
        drawLitColored(lit, orbRingMesh, m, viewProj, 1f, 0.55f, 0.12f, 1.5f, 0.55f, 0.12f, opacity = 0.55f * intensity)

        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(true)
    }

    fun drawBoltGuideBeam(
        player: RacerState,
        target: RacerState?,
        viewProj: FloatArray,
        unlit: ShaderProgram,
        rightX: Float, rightY: Float, rightZ: Float
    ) {
        val fx = sin(player.heading); val fz = cos(player.heading)
        val endX = target?.x ?: (player.x + fx * 65f)
        val endY = (target?.y ?: player.y) + 0.95f
        val endZ = target?.z ?: (player.z + fz * 65f)
        val startX = player.x + fx * 2.1f
        val startY = player.y + 0.95f
        val startZ = player.z + fz * 2.1f
        val midX = (startX + endX) * 0.5f
        val midY = (startY + endY) * 0.5f
        val midZ = (startZ + endZ) * 0.5f
        val dist = hypot(endX - startX, endZ - startZ).coerceAtLeast(1f)
        val dirX = (endX - startX) / dist
        val dirZ = (endZ - startZ) / dist

        additiveBatch.begin()
        additiveBatch.addGroundQuad(
            midX, midY, midZ,
            dirX, dirZ,
            if (target != null) 0.28f else 0.16f, dist * 0.5f,
            0.9f, 0.35f, 1f, if (target != null) 0.78f else 0.38f
        )
        additiveBatch.flush(unlit, viewProj, textures.glowDiscTexId, additive = true)
    }

    fun drawShockwaves(lit: ShaderProgram, waves: List<ShockwaveData>, viewProj: FloatArray) {
        if (waves.isEmpty()) return
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)
        lit.use()
        val m = scratchMat
        for (w in waves) {
            val t = (1f - w.life / w.maxLife).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - t) * (1f - t)
            val radius = 0.8f + easeOut * w.maxRadius
            if (w.isHeatField) {
                // Nearly invisible dark-purple expanding heat-wave energy sphere & subtle ground ripple
                val fade = (1f - t).pow(1.25f)
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, w.x, w.y + 0.65f, w.z)
                Matrix.scaleM(m, 0, radius, radius * 0.56f, radius)
                drawLitColored(lit, heatShellMesh, m, viewProj, w.r, w.g, w.b, w.r * 1.15f, w.g * 0.7f, w.b * 1.35f, opacity = 0.16f * fade)

                if (radius > 2.2f) {
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, w.x, w.y + 0.55f, w.z)
                    Matrix.scaleM(m, 0, radius * 0.82f, radius * 0.44f, radius * 0.82f)
                    drawLitColored(lit, heatShellMesh, m, viewProj, 0.55f, 0.18f, 0.85f, 0.58f, 0.18f, 0.88f, opacity = 0.10f * fade)
                }

                // Crisp faint dark-purple leading edge shock ring
                Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, w.x, w.y + 0.35f, w.z)
                Matrix.scaleM(m, 0, radius, 1f, radius)
                drawLitColored(lit, shockwaveTorusMesh, m, viewProj, w.r, w.g, w.b, w.r * 1.5f, w.g * 0.9f, w.b * 1.65f, opacity = 0.48f * fade)
                if (radius > 2.6f) {
                    Matrix.scaleM(m, 0, 0.74f, 1f, 0.74f)
                    drawLitColored(lit, shockwaveTorusMesh, m, viewProj, 0.68f, 0.28f, 0.96f, 0.68f, 0.28f, 0.96f, opacity = 0.28f * fade)
                }
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            } else {
                val alpha = (1f - t) * 0.85f
                Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, w.x, w.y + 0.35f, w.z)
                Matrix.scaleM(m, 0, radius, 1f, radius)
                drawLitColored(lit, shockwaveTorusMesh, m, viewProj, w.r, w.g, w.b, w.r * 1.4f, w.g * 1.4f, w.b * 1.4f, opacity = alpha)
                if (radius > 2.0f) {
                    Matrix.scaleM(m, 0, 0.65f, 1f, 0.65f)
                    drawLitColored(lit, shockwaveTorusMesh, m, viewProj, 1f, 1f, 1f, w.r * 1.6f, w.g * 1.6f, w.b * 1.6f, opacity = alpha * 0.6f)
                }
            }
        }
        GLES30.glDepthMask(true)
    }

    fun drawLightningBolts(unlit: ShaderProgram, bolts: List<LightningBoltData>, viewProj: FloatArray) {
        if (bolts.isEmpty()) return
        var vCount = 0
        for (b in bolts) {
            val alpha = (b.life / b.maxLife).coerceIn(0f, 1f)
            val pts = b.points
            val segs = pts.size / 3 - 1
            for (s in 0 until segs) {
                val i0 = s * 3
                val i1 = (s + 1) * 3
                if (vCount + 2 >= lightningVerts.size / 12) break
                var o = vCount * 12
                lightningVerts[o++] = pts[i0]; lightningVerts[o++] = pts[i0 + 1]; lightningVerts[o++] = pts[i0 + 2]
                lightningVerts[o++] = 0f; lightningVerts[o++] = 1f; lightningVerts[o++] = 0f; lightningVerts[o++] = 0f; lightningVerts[o++] = 0f
                lightningVerts[o++] = 0.85f; lightningVerts[o++] = 0.95f; lightningVerts[o++] = 1f; lightningVerts[o++] = alpha
                lightningVerts[o++] = pts[i1]; lightningVerts[o++] = pts[i1 + 1]; lightningVerts[o++] = pts[i1 + 2]
                lightningVerts[o++] = 0f; lightningVerts[o++] = 1f; lightningVerts[o++] = 0f; lightningVerts[o++] = 1f; lightningVerts[o++] = 1f
                lightningVerts[o++] = 0.72f; lightningVerts[o++] = 0.88f; lightningVerts[o++] = 1f; lightningVerts[o] = alpha
                vCount += 2
            }
        }
        if (vCount > 0) {
            lightningMesh.updateDynamicVertices(lightningVerts, vCount)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glLineWidth(4.0f)
            unlit.use()
            unlit.setMat4("uMvpMatrix", viewProj)
            unlit.setVec2("uUvScale", 1f, 1f)
            unlit.setVec4("uColor", 1f, 1f, 1f, 1f)
            unlit.setInt("uUseVertexColor", 1)
            unlit.setInt("uUseTexture", 0)
            lightningMesh.draw(GLES30.GL_LINES, vCount)
        }
    }

    fun drawWeatherFlakes(
        weather: WeatherType,
        flakes: List<WeatherFlakeData>,
        camPos: FloatArray,
        camRight: FloatArray,
        camUp: FloatArray,
        unlit: ShaderProgram,
        viewProj: FloatArray,
        maxFlakes: Int = flakes.size
    ) {
        if (weather == WeatherType.CLEAR || weather == WeatherType.NIGHT || weather == WeatherType.FOG || flakes.isEmpty()) return
        alphaBatch.begin()
        val isRain = weather == WeatherType.RAIN || weather == WeatherType.STORM
        val isSnow = weather == WeatherType.SNOW
        val w = if (isRain) 0.048f else if (isSnow) 0.15f else 0.26f
        val h = if (isRain) 1.05f else if (isSnow) 0.15f else 0.18f
        val r = if (isRain) 0.74f else if (isSnow) 0.96f else 0.88f
        val g = if (isRain) 0.88f else if (isSnow) 0.98f else 0.68f
        val b = if (isRain) 1.0f else if (isSnow) 1.0f else 0.42f
        val a = if (isRain) 0.52f else if (isSnow) 0.82f else 0.38f
        val limit = minOf(flakes.size, maxFlakes)
        for (i in 0 until limit) {
            val f = flakes[i]
            alphaBatch.addBillboardQuad(
                camPos[0] + f.ox, camPos[1] + f.oy, camPos[2] + f.oz,
                camRight[0], camRight[1], camRight[2],
                camUp[0], camUp[1], camUp[2],
                w * f.size, h * f.size,
                r, g, b, a
            )
        }
        alphaBatch.flush(unlit, viewProj, texId = if (isRain) 0 else textures.glowDiscTexId, additive = false)
    }

    fun drawParticlesSmokeAndSkids(
        particles: List<ParticleData>,
        smoke: List<ParticleData>,
        skids: List<SkidMarkData>,
        camRight: FloatArray,
        camUp: FloatArray,
        unlit: ShaderProgram,
        viewProj: FloatArray,
        maxParticles: Int = particles.size,
        maxSmoke: Int = smoke.size,
        maxSkids: Int = skids.size
    ) {
        if (skids.isNotEmpty()) {
            alphaBatch.begin()
            val start = (skids.size - maxSkids).coerceAtLeast(0)
            for (i in start until skids.size) {
                val s = skids[i]
                val a = (s.life / s.maxLife).coerceIn(0f, 1f) * 0.55f
                alphaBatch.addGroundQuad(
                    s.x, s.y + 0.045f, s.z,
                    sin(s.heading), cos(s.heading),
                    s.width, 0.55f,
                    0.07f, 0.07f, 0.08f, a
                )
            }
            alphaBatch.flush(unlit, viewProj, texId = 0, additive = false)
        }

        if (smoke.isNotEmpty()) {
            alphaBatch.begin()
            val start = (smoke.size - maxSmoke).coerceAtLeast(0)
            for (i in start until smoke.size) {
                val p = smoke[i]
                val t = 1f - (p.life / p.maxLife).coerceIn(0f, 1f)
                val sz = p.size * (0.88f + t * 2.05f)
                val a = (1f - t) * 0.56f
                alphaBatch.addBillboardQuad(
                    p.x, p.y, p.z,
                    camRight[0], camRight[1], camRight[2],
                    camUp[0], camUp[1], camUp[2],
                    sz, sz,
                    (p.r * 0.55f + 0.45f).coerceIn(0f, 1f),
                    (p.g * 0.55f + 0.45f).coerceIn(0f, 1f),
                    (p.b * 0.55f + 0.46f).coerceIn(0f, 1f),
                    a
                )
            }
            alphaBatch.flush(unlit, viewProj, texId = textures.glowDiscTexId, additive = false)
        }

        if (particles.isNotEmpty()) {
            additiveBatch.begin()
            val start = (particles.size - maxParticles).coerceAtLeast(0)
            for (i in start until particles.size) {
                val p = particles[i]
                val t = (p.life / p.maxLife).coerceIn(0f, 1f)
                val sz = p.size * (0.35f + 0.65f * t)
                additiveBatch.addBillboardQuad(
                    p.x, p.y, p.z,
                    camRight[0], camRight[1], camRight[2],
                    camUp[0], camUp[1], camUp[2],
                    sz, sz,
                    p.r, p.g, p.b, t
                )
            }
            additiveBatch.flush(unlit, viewProj, texId = textures.glowDiscTexId, additive = true)
        }
    }

    private fun drawLitColored(
        lit: ShaderProgram,
        mesh: Mesh,
        modelMat: FloatArray,
        viewProj: FloatArray,
        baseR: Float,
        baseG: Float,
        baseB: Float,
        emissiveX: Float = 0f,
        emissiveY: Float = 0f,
        emissiveZ: Float = 0f,
        opacity: Float = 1f,
        useVertexColors: Boolean = false,
        roughness: Float = 0.25f,
        metalness: Float = 0.35f
    ) {
        Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, modelMat, 0)
        lit.setMat4("uMvpMatrix", scratchMvp)
        lit.setMat4("uModelMatrix", modelMat)
        scratchNorm3[0] = modelMat[0]; scratchNorm3[1] = modelMat[1]; scratchNorm3[2] = modelMat[2]
        scratchNorm3[3] = modelMat[4]; scratchNorm3[4] = modelMat[5]; scratchNorm3[5] = modelMat[6]
        scratchNorm3[6] = modelMat[8]; scratchNorm3[7] = modelMat[9]; scratchNorm3[8] = modelMat[10]
        lit.setMat3("uNormalMatrix", scratchNorm3)
        lit.setVec2("uUvScale", 1f, 1f)
        lit.setInt("uUseTexture", 0)
        lit.setInt("uUseVertexColor", if (useVertexColors && mesh.hasVertexColors) 1 else 0)
        lit.setVec4("uBaseColor", baseR, baseG, baseB, 1f)
        lit.setVec3("uEmissiveColor", emissiveX, emissiveY, emissiveZ)
        lit.setFloat("uRoughness", roughness)
        lit.setFloat("uMetalness", metalness)
        lit.setFloat("uHitFlash", 0f)
        lit.setFloat("uOpacity", opacity)
        mesh.draw()
    }

    fun dispose() {
        pickupMeshes.values.forEach { it.dispose() }
        orbRingMesh.dispose()
        pickupAuraDiscMesh.dispose()
        badgeQuadMesh.dispose()
        shuntMesh.dispose()
        boltMesh.dispose()
        mineMesh.dispose()
        mineBeaconMesh.dispose()
        minePillarMesh.dispose()
        snowballMesh.dispose()
        puddleMesh.dispose()
        careerRingOuterMesh.dispose()
        careerRingInnerMesh.dispose()
        targetReticleMesh.dispose()
        targetInnerReticleMesh.dispose()
        shockwaveTorusMesh.dispose()
        energyCoreSphereMesh.dispose()
        heatShellMesh.dispose()
        bagTileQuadMesh.dispose()
        animalTorsoCat.dispose()
        animalTorsoDog.dispose()
        animalTorsoCow.dispose()
        animalTorsoHorse.dispose()
        animalLegMesh.dispose()
        additiveBatch.dispose()
        alphaBatch.dispose()
        lightningMesh.dispose()
    }
}
