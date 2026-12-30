package com.example.combatroad.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.combatroad.game.TrackMath
import com.example.combatroad.model.*
import kotlin.math.*

class RoadRibbonChunk(
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val radius: Float,
    val roadMesh: Mesh,
    val leftCurbMesh: Mesh,
    val rightCurbMesh: Mesh,
    val shoulderMesh: Mesh,
    val structureMesh: Mesh?,
    val emissiveMesh: Mesh?,
    val gravelRoadMesh: Mesh? = null,
    val mudRoadMesh: Mesh? = null,
    val tunnelHazardMesh: Mesh? = null,
    val bridgeRoadMesh: Mesh? = null
) {
    fun dispose() {
        roadMesh.dispose()
        leftCurbMesh.dispose()
        rightCurbMesh.dispose()
        shoulderMesh.dispose()
        structureMesh?.dispose()
        emissiveMesh?.dispose()
        gravelRoadMesh?.dispose()
        mudRoadMesh?.dispose()
        tunnelHazardMesh?.dispose()
        bridgeRoadMesh?.dispose()
    }
}

class ObstacleDrawEntry(
    val index: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val rotY: Float,
    val radius: Float,
    val kind: RoadsideObstacleKind,
    val matrix: FloatArray,
    val capMatrix: FloatArray? = null,
    val accentHex: Int = 0xFFF59E0B.toInt()
)

class ChevronDrawEntry(
    val index: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val turnDir: Int,
    val signMatrix: FloatArray,
    val postMatrix: FloatArray
)

class BuiltTrackMeshes(
    val trackSpec: TrackSpec,
    val roadChunks: List<RoadRibbonChunk>,
    val terrainPatches: List<TerrainPatch>,
    val waterPatches: List<TerrainPatch>,
    val sceneryChunks: List<SceneryChunkData>,
    val chevronLeftMatrices: List<FloatArray>,
    val chevronRightMatrices: List<FloatArray>,
    val boostArrowMatrices: List<FloatArray>,
    val gantryCheckerMatrices: List<FloatArray>,
    val countdownLightPositions: List<FloatArray>,
    val billboardMatrices: List<FloatArray>,
    val tunnelLightPositions: List<FloatArray> = emptyList(),
    val streetLightPositions: List<FloatArray> = emptyList(),
    val obstacleDraws: List<ObstacleDrawEntry> = emptyList(),
    val chevronDraws: List<ChevronDrawEntry> = emptyList(),
    val rioGantrySignMatrices: List<FloatArray> = emptyList(),
    val surfaceTransitionStrips: List<SurfaceTransitionStrip> = emptyList()
) {
    fun dispose() {
        roadChunks.forEach { it.dispose() }
        terrainPatches.forEach { it.dispose() }
        waterPatches.forEach { it.dispose() }
        sceneryChunks.forEach { it.dispose() }
        surfaceTransitionStrips.forEach { it.mesh.dispose() }
    }
}

class SurfaceTransitionStrip(
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val radius: Float,
    val kind: Int, // 0 = gravel, 1 = mud, 2 = wood bridge
    val mesh: Mesh
)

class TrackBuilder(private val textures: TextureManager) {

    // Reusable scratch buffers to eliminate per-draw-call GC allocations on mobile
    private val scratchId = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val scratchModel = FloatArray(16)
    private val scratchMvp = FloatArray(16)
    private val scratchNorm3 = FloatArray(9)
    private val scratchBulbMat = FloatArray(16)
    private val scratchPedMat = FloatArray(16)
    private val scratchBbTexIds = IntArray(3)

    // Tight sky dome drawn with GL_DEPTH_TEST disabled so it renders cleanly even at tightened far clips
    val skyDomeMesh: Mesh = MeshBuilder.createSphere(120f, 24, 16).toMesh()
    private val lowPolyCloudRingMesh: Mesh = buildLowPolyCloudRing()
    private val rioHorizonMesh: Mesh = RioWorldBuilder.buildRioHorizonPanorama()
    private val themeHorizonMeshes = mutableMapOf<TrackTheme, Mesh>()

    private fun getOrBuildHorizonMesh(theme: TrackTheme): Mesh? = when (theme) {
        TrackTheme.RIO_COAST -> rioHorizonMesh
        TrackTheme.FARM -> null
        else -> themeHorizonMeshes.getOrPut(theme) {
            when (theme) {
                TrackTheme.COASTAL -> CoastalAndCanyonWorldBuilder.buildMonteCarloHorizonPanorama()
                TrackTheme.CANYON -> CoastalAndCanyonWorldBuilder.buildCanyonHorizonPanorama()
                TrackTheme.NATAL_BRIDGE -> CoastalAndCanyonWorldBuilder.buildNatalHorizonPanorama()
                TrackTheme.INTERLAGOS -> MotorsportWorldBuilder.buildInterlagosHorizonPanorama()
                TrackTheme.FOREST -> MotorsportWorldBuilder.buildMonzaHorizonPanorama()
                TrackTheme.VIADUCT -> MotorsportWorldBuilder.buildSpaHorizonPanorama()
                TrackTheme.NEON -> UrbanAndBrazilWorldBuilder.buildTokyoNeonHorizonPanorama()
                TrackTheme.PAULISTA -> UrbanAndBrazilWorldBuilder.buildPaulistaHorizonPanorama()
                TrackTheme.BRASILIA_EIXAO -> UrbanAndBrazilWorldBuilder.buildBrasiliaHorizonPanorama()
                TrackTheme.ALPINE -> MountainAndSnowWorldBuilder.buildAlpineHorizonPanorama()
                TrackTheme.SERRA_RASTRO -> MountainAndSnowWorldBuilder.buildSerraRastroHorizonPanorama()
                TrackTheme.CYBERPUNK -> CyberShanghaiBuilder.buildCyberHorizonPanorama()
                TrackTheme.SANTOS_OUTRUN -> SantosOutRunWorldBuilder.buildSantosOutRunHorizonPanorama()
                else -> rioHorizonMesh
            }
        }
    }

    private fun buildLowPolyCloudRing(): Mesh {
        val parts = mutableListOf<MeshData>()
        val rng = kotlin.random.Random(2026)
        val cloudWhite = 0xFFFCFEFF.toInt()
        val cloudTop = 0xFFFFFFFF.toInt()
        val cloudShade = 0xFFCBE4FA.toInt()
        val ringCount = 20
        for (i in 0 until ringCount) {
            val az = (i.toFloat() / ringCount) * (kotlin.math.PI.toFloat() * 2f) + (rng.nextFloat() - 0.5f) * 0.14f
            val dist = 86f + rng.nextFloat() * 18f
            val baseY = 14f + (i % 3) * 9f + rng.nextFloat() * 7f
            val scale = 0.85f + rng.nextFloat() * 0.65f
            val cx = kotlin.math.sin(az) * dist
            val cz = kotlin.math.cos(az) * dist
            val yaw = -az
            // Multi-puff faceted polygonal cloud cluster (bright white dome + soft blue flat underside!)
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(18f * scale, 3.0f * scale, 7.5f * scale, 0.82f, 0.88f), tx = cx, ty = baseY, tz = cz, ry = yaw), cloudShade))
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(5.8f * scale, 6, 4), tx = cx, ty = baseY + 3.0f * scale, tz = cz, ry = yaw, sx = 1.25f, sy = 0.82f, sz = 0.78f), cloudTop))
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(4.4f * scale, 6, 4), tx = cx + kotlin.math.cos(az) * 5.8f * scale, ty = baseY + 2.0f * scale, tz = cz - kotlin.math.sin(az) * 5.8f * scale, ry = yaw, sx = 1.15f, sy = 0.75f, sz = 0.75f), cloudWhite))
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(4.1f * scale, 6, 4), tx = cx - kotlin.math.cos(az) * 5.6f * scale, ty = baseY + 1.8f * scale, tz = cz + kotlin.math.sin(az) * 5.6f * scale, ry = yaw, sx = 1.12f, sy = 0.72f, sz = 0.72f), cloudWhite))
        }
        return MeshBuilder.merge(parts, forceColors = true).toMesh()
    }
    val studioGarageMesh: Mesh
    val studioDoorMesh: Mesh
    val studioFloorMesh: Mesh
    val studioWallsMesh: Mesh
    val studioBannerMesh: Mesh
    val studioLightsMesh: Mesh
    val studioPedestalMesh: Mesh
    val studioPedestalTopMesh: Mesh
    val studioPedestalGlowMesh: Mesh
    val chevronSignMesh: Mesh
    val boostArrowQuadMesh: Mesh
    val checkerBannerMesh: Mesh
    val billboardPlaneMesh: Mesh
    val rioGantrySignMesh: Mesh
    val lightBulbMesh: Mesh
    val rockObsMesh: Mesh
    val barrierObsMesh: Mesh
    val poleObsMesh: Mesh
    val poleCapMesh: Mesh
    val signPostMesh: Mesh

    init {
        chevronSignMesh = MeshBuilder.createPlaneXY(2.3f, 2.3f).toMesh()
        boostArrowQuadMesh = MeshBuilder.createPlaneXZ(3.2f, 5.2f).toMesh()
        checkerBannerMesh = MeshBuilder.createPlaneXY(16f, 2.1f).toMesh()
        billboardPlaneMesh = MeshBuilder.createPlaneXY(13f, 6.2f).toMesh()
        rioGantrySignMesh = MeshBuilder.createPlaneXY(15.6f, 4.88f).toMesh()
        lightBulbMesh = MeshBuilder.createSphere(0.36f, 10, 8).toMesh()
        rockObsMesh = MeshBuilder.colorize(MeshBuilder.createSphere(1.0f, 7, 5), 0xFF64748B.toInt()).toMesh()
        barrierObsMesh = MeshBuilder.colorize(MeshBuilder.createBox(1.1f, 0.95f, 2.2f), 0xFFF97316.toInt()).toMesh()
        poleObsMesh = MeshBuilder.colorize(MeshBuilder.createCylinder(0.24f, 0.30f, 4.8f, 8), 0xFF94A3B8.toInt()).toMesh()
        poleCapMesh = MeshBuilder.colorize(MeshBuilder.createBox(0.95f, 0.16f, 0.32f), 0xFFFFFFFF.toInt()).toMesh()
        signPostMesh = MeshBuilder.colorize(MeshBuilder.createCylinder(0.08f, 0.10f, 2.2f, 6), 0xFF64748B.toInt()).toMesh()

        val (workshopMesh, workshopLights, workshopDoor) = buildStudioWorkshopMeshes()
        studioGarageMesh = workshopMesh
        studioLightsMesh = workshopLights
        studioDoorMesh = workshopDoor

        studioFloorMesh = MeshBuilder.transformMesh(MeshBuilder.createPlaneXZ(28.4f, 28.4f), ty = -0.02f).toMesh()
        studioWallsMesh = MeshBuilder.merge(
            listOf(
                MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(28.0f, 6.2f), ty = 5.40f, tz = -13.62f, ry = 0f),
                MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(28.0f, 6.2f), ty = 5.40f, tz = 13.62f, ry = PI.toFloat()),
                MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(28.0f, 6.2f), tx = -13.62f, ty = 5.40f, ry = PI.toFloat() * 0.5f),
                MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(28.0f, 6.2f), tx = 13.62f, ty = 5.40f, ry = -PI.toFloat() * 0.5f)
            )
        ).toMesh()
        studioBannerMesh = MeshBuilder.merge(
            listOf(
                MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(7.4f, 3.6f), ty = 4.60f, tz = -13.48f, ry = 0f),
                MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(5.8f, 2.8f), tx = 0f, ty = 4.60f, tz = 13.48f, ry = PI.toFloat())
            )
        ).toMesh()

        studioPedestalMesh = MeshBuilder.merge(
            listOf(
                // Chamfered outer steel ramp collar
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(3.48f, 3.96f, 0.14f, 48), ty = 0.05f), 0xFF1A2230.toInt()),
                // Machined alloy outer lip bezel
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(3.26f, 3.44f, 0.06f, 48), ty = 0.115f), 0xFF334155.toInt()),
                // Base disc under textured turntable deck
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(3.20f, 3.22f, 0.04f, 48), ty = 0.125f), 0xFF0F172A.toInt())
            ),
            forceColors = true
        ).toMesh()
        studioPedestalTopMesh = MeshBuilder.transformMesh(MeshBuilder.createDiscXZ(3.22f, 48), ty = 0.146f).toMesh()
        val glowRingParts = mutableListOf(
            MeshBuilder.transformMesh(MeshBuilder.createTorus(3.38f, 0.048f, 10, 48), rx = PI.toFloat() * 0.5f, ty = 0.115f)
        )
        // Outer dashed amber/accent radial floor markers framing the turntable (matches industrial showroom floor!)
        val tickCount = 12
        for (ti in 0 until tickCount) {
            val ang = ti * (PI.toFloat() * 2f / tickCount)
            val rad = 4.18f
            val tx = sin(ang) * rad
            val tz = cos(ang) * rad
            glowRingParts.add(
                MeshBuilder.transformMesh(
                    MeshBuilder.createBox(0.92f, 0.016f, 0.068f),
                    tx = tx, ty = 0.004f, tz = tz, ry = ang
                )
            )
        }
        studioPedestalGlowMesh = MeshBuilder.merge(glowRingParts).toMesh()
    }

    private fun buildStudioWorkshopMeshes(): Triple<Mesh, Mesh, Mesh> {
        val parts = mutableListOf<MeshData>()
        val lightParts = mutableListOf<MeshData>()
        val doorParts = mutableListOf<MeshData>()

        fun addBox(w: Float, h: Float, d: Float, x: Float = 0f, y: Float = 0f, z: Float = 0f, hex: Int, rx: Float = 0f, ry: Float = 0f) {
            parts += MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createBox(w, h, d), tx = x, ty = y, tz = z, rx = rx, ry = ry),
                hex
            )
        }

        // 1. Subfloor slab, recessed turntable well & subtle safety bay border (textured floor plane sits at y = -0.02f)
        addBox(28.6f, 0.24f, 28.6f, y = -0.15f, hex = 0xFF141A24.toInt())
        parts += MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(4.32f, 4.42f, 0.025f, 48), ty = -0.015f), 0xFF0B1018.toInt())
        for (sx in floatArrayOf(-5.6f, 5.6f)) {
            addBox(0.11f, 0.012f, 11.2f, x = sx, y = -0.012f, hex = 0xFFD97706.toInt())
        }
        for (sz in floatArrayOf(-5.6f, 5.6f)) {
            addBox(11.32f, 0.012f, 0.11f, y = -0.012f, z = sz, hex = 0xFFD97706.toInt())
        }
        // Anti-fatigue rubber work mats along workbench and lift
        addBox(5.4f, 0.02f, 1.5f, y = -0.008f, z = -10.8f, hex = 0xFF10151E.toInt())
        addBox(4.8f, 0.02f, 2.8f, x = -8.2f, y = -0.008f, z = -8.2f, hex = 0xFF131924.toInt())

        // 2. Architectural dado lower wall, brushed trim stripe, outer backing wall & dark insulated ceiling
        val wallHalf = 13.9f
        addBox(28.4f, 2.18f, 0.5f, y = 1.07f, z = -wallHalf, hex = 0xFF1E2634.toInt())
        addBox(28.2f, 0.08f, 0.55f, y = 2.20f, z = -wallHalf, hex = 0xFFD97706.toInt())
        addBox(28.4f, 6.2f, 0.5f, y = 5.40f, z = -wallHalf, hex = 0xFF151C28.toInt())

        addBox(28.4f, 2.18f, 0.5f, y = 1.07f, z = wallHalf, hex = 0xFF1E2634.toInt())
        addBox(28.2f, 0.08f, 0.55f, y = 2.20f, z = wallHalf, hex = 0xFFD97706.toInt())
        addBox(28.4f, 6.2f, 0.5f, y = 5.40f, z = wallHalf, hex = 0xFF151C28.toInt())

        for (side in floatArrayOf(-1f, 1f)) {
            val wx = side * wallHalf
            addBox(0.5f, 2.18f, 28.4f, x = wx, y = 1.07f, hex = 0xFF1E2634.toInt())
            addBox(0.55f, 0.08f, 28.2f, x = wx, y = 2.20f, hex = 0xFFD97706.toInt())
            addBox(0.5f, 6.2f, 28.4f, x = wx, y = 5.40f, hex = 0xFF151C28.toInt())
        }
        addBox(28.4f, 0.35f, 28.4f, y = 8.55f, hex = 0xFF0A0F18.toInt())

        // Framed backing boards behind wall banners (North & South walls)
        addBox(7.68f, 3.88f, 0.14f, x = 0f, y = 4.60f, z = -13.56f, hex = 0xFF0F172A.toInt())
        addBox(6.04f, 3.04f, 0.14f, x = 0f, y = 4.60f, z = 13.56f, hex = 0xFF0F172A.toInt())

        // Steel I-beam columns & roof trusses (skip middle East wall columns so the garage doorway is unobstructed)
        for (p in floatArrayOf(-13.45f, -6.8f, 0f, 6.8f, 13.45f)) {
            addBox(0.36f, 8.4f, 0.38f, x = p, y = 4.2f, z = -13.45f, hex = 0xFF334155.toInt())
            addBox(0.36f, 8.4f, 0.38f, x = p, y = 4.2f, z = 13.45f, hex = 0xFF334155.toInt())
        }
        for (pz in floatArrayOf(-8.5f, -2.8f, 2.8f, 8.5f)) {
            addBox(0.38f, 8.4f, 0.36f, x = -13.45f, y = 4.2f, z = pz, hex = 0xFF334155.toInt())
            if (abs(pz) > 4.6f) {
                addBox(0.38f, 8.4f, 0.36f, x = 13.45f, y = 4.2f, z = pz, hex = 0xFF334155.toInt())
            }
            addBox(27.2f, 0.34f, 0.28f, y = 7.75f, z = pz, hex = 0xFF1E293B.toInt())
            addBox(27.2f, 0.08f, 0.14f, y = 7.54f, z = pz, hex = 0xFF475569.toInt())
        }

        // Animated corrugated rolling steel garage door on East wall (x = +13.52, visible right of hero car)
        // Dark interior recess behind the door so lifting it reveals an open side bay
        addBox(0.12f, 5.1f, 8.6f, x = 13.68f, y = 2.55f, z = 0f, hex = 0xFF04060A.toInt())
        doorParts += MeshBuilder.colorize(
            MeshBuilder.transformMesh(MeshBuilder.createBox(0.22f, 5.1f, 8.6f), tx = 13.52f, ty = 2.55f, tz = 0f),
            0xFF283446.toInt()
        )
        for (slat in 0 until 8) {
            doorParts += MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createBox(0.28f, 0.13f, 8.2f), tx = 13.44f, ty = 0.45f + slat * 0.62f, tz = 0f),
                0xFF475569.toInt()
            )
        }
        addBox(0.34f, 5.3f, 0.24f, x = 13.42f, y = 2.65f, z = -4.42f, hex = 0xFFD97706.toInt())
        addBox(0.34f, 5.3f, 0.24f, x = 13.42f, y = 2.65f, z = 4.42f, hex = 0xFFD97706.toInt())
        addBox(0.34f, 0.28f, 9.08f, x = 13.42f, y = 5.25f, z = 0f, hex = 0xFFD97706.toInt())

        // Frosted architectural clerestory windows on West wall (East wall keeps space clean for banner)
        for (side in floatArrayOf(-1f, 1f)) {
            val wx = side * 13.50f
            val gx = side * 13.44f
            for (wz in floatArrayOf(-5.6f, 0f, 5.6f)) {
                if (side > 0f && wz < 2f) continue
                addBox(0.16f, 1.9f, 4.3f, x = wx, y = 5.55f, z = wz, hex = 0xFF0F172A.toInt())
                lightParts += MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.06f, 1.64f, 4.04f), tx = gx, ty = 5.55f, tz = wz),
                    0xFF64748B.toInt()
                )
            }
        }

        // 3. Two-post hydraulic car lift (Elevador Automotivo) in back-left bay
        val liftX = -8.2f
        val liftZ = -8.2f
        for (postSide in floatArrayOf(-1.75f, 1.75f)) {
            addBox(0.42f, 4.4f, 0.48f, x = liftX + postSide, y = 2.2f, z = liftZ, hex = 0xFF1E40AF.toInt())
            addBox(0.18f, 3.8f, 0.14f, x = liftX + postSide * 0.88f, y = 2.1f, z = liftZ, hex = 0xFF94A3B8.toInt()) // Hydraulic channel
            addBox(0.76f, 0.08f, 0.88f, x = liftX + postSide, y = 0.02f, z = liftZ, hex = 0xFF0F172A.toInt())
            addBox(0.48f, 0.62f, 0.52f, x = liftX + postSide * 0.90f, y = 1.05f, z = liftZ, hex = 0xFF1E293B.toInt()) // Carriage block
            addBox(0.16f, 0.14f, 1.65f, x = liftX + postSide * 0.65f, y = 1.05f, z = liftZ + 0.72f, hex = 0xFF475569.toInt(), ry = 0.35f * sign(postSide))
            addBox(0.16f, 0.14f, 1.65f, x = liftX + postSide * 0.65f, y = 1.05f, z = liftZ - 0.72f, hex = 0xFF475569.toInt(), ry = -0.35f * sign(postSide))
            addBox(0.24f, 0.08f, 0.24f, x = liftX + postSide * 0.50f, y = 1.15f, z = liftZ + 1.35f, hex = 0xFFD97706.toInt())
            addBox(0.24f, 0.08f, 0.24f, x = liftX + postSide * 0.50f, y = 1.15f, z = liftZ - 1.35f, hex = 0xFFD97706.toInt())
        }
        addBox(3.92f, 0.26f, 0.32f, x = liftX, y = 4.45f, z = liftZ, hex = 0xFF1D4ED8.toInt())
        // Hydraulic pump motor + reservoir tank mounted on right post
        parts += MeshBuilder.colorize(
            MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.16f, 0.16f, 0.72f, 12), tx = liftX + 2.08f, ty = 1.55f, tz = liftZ),
            0xFF334155.toInt()
        )
        addBox(0.26f, 0.42f, 0.28f, x = liftX + 2.08f, y = 2.12f, z = liftZ, hex = 0xFFDC2626.toInt())

        // 4. Heavy-duty workbench + pegboard + rolling red tool chest + floor jack along North wall
        addBox(4.8f, 0.12f, 1.25f, x = 0f, y = 1.08f, z = -12.65f, hex = 0xFF92400E.toInt())
        addBox(4.7f, 0.96f, 1.15f, x = 0f, y = 0.50f, z = -12.68f, hex = 0xFF1E293B.toInt())
        for (bayX in floatArrayOf(-1.5f, 0f, 1.5f)) {
            addBox(1.32f, 0.76f, 0.06f, x = bayX, y = 0.54f, z = -12.08f, hex = 0xFF334155.toInt())
            addBox(1.08f, 0.05f, 0.06f, x = bayX, y = 0.80f, z = -12.03f, hex = 0xFFCBD5E1.toInt())
            addBox(1.08f, 0.05f, 0.06f, x = bayX, y = 0.54f, z = -12.03f, hex = 0xFFCBD5E1.toInt())
            addBox(1.08f, 0.05f, 0.06f, x = bayX, y = 0.28f, z = -12.03f, hex = 0xFFCBD5E1.toInt())
        }
        // Benchtop vise
        addBox(0.26f, 0.22f, 0.34f, x = 1.85f, y = 1.25f, z = -12.22f, hex = 0xFF334155.toInt())
        addBox(0.32f, 0.06f, 0.06f, x = 1.85f, y = 1.22f, z = -12.00f, hex = 0xFFCBD5E1.toInt())
        // Pegboard & organized tools
        addBox(4.5f, 1.65f, 0.08f, x = 0f, y = 2.05f, z = -13.22f, hex = 0xFF151C28.toInt())
        for (px in floatArrayOf(-1.7f, -1.1f, -0.5f, 0.1f, 0.7f, 1.3f)) {
            addBox(0.09f, 0.56f, 0.05f, x = px, y = 2.05f, z = -13.15f, hex = 0xFF94A3B8.toInt())
        }
        // Detailed red rolling tool chest (North-East bay)
        addBox(2.2f, 1.48f, 1.05f, x = 4.4f, y = 0.88f, z = -12.65f, hex = 0xFFB91C1C.toInt())
        addBox(2.26f, 0.08f, 1.10f, x = 4.4f, y = 1.64f, z = -12.65f, hex = 0xFF0F172A.toInt())
        for (dr in 0 until 5) {
            addBox(1.96f, 0.045f, 0.06f, x = 4.4f, y = 0.38f + dr * 0.25f, z = -12.10f, hex = 0xFFE2E8F0.toInt())
        }
        for (cx in floatArrayOf(3.5f, 5.3f)) {
            for (cz in floatArrayOf(-12.25f, -13.05f)) {
                addBox(0.12f, 0.14f, 0.12f, x = cx, y = 0.06f, z = cz, hex = 0xFF0F172A.toInt())
            }
        }
        // Diagnostic ECU scanner cart (North-West bay)
        addBox(1.05f, 1.15f, 0.78f, x = -4.2f, y = 0.60f, z = -12.2f, hex = 0xFF0369A1.toInt())
        addBox(0.95f, 0.68f, 0.14f, x = -4.2f, y = 1.62f, z = -12.3f, hex = 0xFF0F172A.toInt(), rx = -0.22f)
        lightParts += MeshBuilder.colorize(
            MeshBuilder.transformMesh(MeshBuilder.createBox(0.80f, 0.52f, 0.06f), tx = -4.2f, ty = 1.63f, tz = -12.22f, rx = -0.22f),
            0xFF0EA5E9.toInt()
        )

        // Low-profile floor jack + jack stands near front-left bay edge
        addBox(0.36f, 0.10f, 0.86f, x = -5.4f, y = 0.04f, z = -7.6f, hex = 0xFFB91C1C.toInt())
        addBox(0.06f, 0.88f, 0.06f, x = -5.4f, y = 0.46f, z = -8.02f, hex = 0xFFCBD5E1.toInt(), rx = -0.28f)
        for (jx in floatArrayOf(-6.3f, -6.9f)) {
            parts += MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.09f, 0.22f, 0.42f, 8), tx = jx, ty = 0.20f, tz = -6.8f), 0xFFB91C1C.toInt())
            addBox(0.14f, 0.05f, 0.10f, x = jx, y = 0.43f, z = -6.8f, hex = 0xFF334155.toInt())
        }

        // Side workbench & rolling tool chest relocated to South wall to keep East exit bay clear
        addBox(4.2f, 1.02f, 1.2f, x = 0f, y = 0.52f, z = 12.65f, hex = 0xFF1E293B.toInt())
        addBox(4.3f, 0.12f, 1.3f, x = 0f, y = 1.08f, z = 12.65f, hex = 0xFF92400E.toInt())
        addBox(2.1f, 1.48f, 1.05f, x = 3.8f, y = 0.78f, z = 12.65f, hex = 0xFFB91C1C.toInt())

        // 5. Tire racks with mounted spare wheel + tire assemblies (along outer perimeter)
        fun addTireRack(rx: Float, rz: Float, rotY: Float) {
            addBox(0.14f, 2.6f, 0.9f, x = rx - 1.6f * cos(rotY), y = 1.28f, z = rz + 1.6f * sin(rotY), hex = 0xFFD97706.toInt(), ry = rotY)
            addBox(0.14f, 2.6f, 0.9f, x = rx + 1.6f * cos(rotY), y = 1.28f, z = rz - 1.6f * sin(rotY), hex = 0xFFD97706.toInt(), ry = rotY)
            addBox(3.3f, 0.10f, 0.85f, x = rx, y = 0.85f, z = rz, hex = 0xFFD97706.toInt(), ry = rotY)
            addBox(3.3f, 0.10f, 0.85f, x = rx, y = 2.05f, z = rz, hex = 0xFFD97706.toInt(), ry = rotY)
            for (tierY in floatArrayOf(1.22f, 2.42f)) {
                for (slot in -2..2) {
                    val off = slot * 0.56f
                    val tx = rx + off * cos(rotY)
                    val tz = rz - off * sin(rotY)
                    parts += MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createTorus(0.36f, 0.13f, 10, 20),
                            tx = tx, ty = tierY, tz = tz, ry = rotY + PI.toFloat() * 0.5f
                        ),
                        0xFF111827.toInt()
                    )
                    parts += MeshBuilder.colorize(
                        MeshBuilder.transformMesh(
                            MeshBuilder.createCylinder(0.24f, 0.24f, 0.18f, 16),
                            tx = tx, ty = tierY, tz = tz, rx = PI.toFloat() * 0.5f, ry = rotY
                        ),
                        0xFF94A3B8.toInt()
                    )
                }
            }
        }
        addTireRack(12.55f, -8.2f, PI.toFloat() * 0.5f)
        addTireRack(-12.55f, 5.2f, PI.toFloat() * 0.5f)

        // Oil drums in deep corners
        val drumSpecs = listOf(
            Triple(-12.2f, -12.0f, 0xFFB91C1C.toInt()),
            Triple(-11.0f, -12.3f, 0xFF0369A1.toInt()),
            Triple(11.8f, -12.0f, 0xFFD97706.toInt()),
            Triple(12.0f, 9.8f, 0xFF0284C7.toInt())
        )
        for ((dx, dz, col) in drumSpecs) {
            parts += MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.44f, 0.44f, 1.25f, 18), tx = dx, ty = 0.61f, tz = dz),
                col
            )
            parts += MeshBuilder.colorize(
                MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.46f, 0.46f, 0.08f, 18), tx = dx, ty = 0.85f, tz = dz),
                0xFFCBD5E1.toInt()
            )
        }

        // 6. Four suspended architectural ceiling softbox rigs over the central turntable bay
        for (lx in floatArrayOf(-4.2f, 4.2f)) {
            for (lz in floatArrayOf(-4.4f, 4.4f)) {
                addBox(3.4f, 0.16f, 0.84f, x = lx, y = 7.35f, z = lz, hex = 0xFF1E2634.toInt())
                addBox(0.06f, 1.15f, 0.06f, x = lx - 1.3f, y = 7.98f, z = lz, hex = 0xFF475569.toInt())
                addBox(0.06f, 1.15f, 0.06f, x = lx + 1.3f, y = 7.98f, z = lz, hex = 0xFF475569.toInt())
                lightParts += MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(3.12f, 0.05f, 0.62f), tx = lx, ty = 7.25f, tz = lz),
                    0xFFE2E8F0.toInt()
                )
            }
        }

        return Triple(
            MeshBuilder.merge(parts, forceColors = true).toMesh(),
            MeshBuilder.merge(lightParts, forceColors = true).toMesh(),
            MeshBuilder.merge(doorParts, forceColors = true).toMesh()
        )
    }

    fun buildTrackMeshes(spec: TrackSpec, track: BuiltTrack): BuiltTrackMeshes {
        val samples = track.samples
        val n = samples.size
        val halfW = track.roadWidth * 0.5f
        val isOpen = track.isPointToPoint
        val chunkSpan = 22
        val roadChunks = mutableListOf<RoadRibbonChunk>()
        val tunnelLightPositions = mutableListOf<FloatArray>()
        val streetLightPositions = mutableListOf<FloatArray>()
        val rioGantrySignMatrices = mutableListOf<FloatArray>()

        val shoulderColor = when (spec.theme) {
            TrackTheme.COASTAL -> 0xFFFDE68A.toInt()
            TrackTheme.RIO_COAST -> 0xFFBCC4CE.toInt()
            TrackTheme.SANTOS_OUTRUN -> 0xFFE3DFD3.toInt()
            TrackTheme.CANYON -> 0xFFD97706.toInt()
            TrackTheme.ALPINE -> 0xFFE2E8F0.toInt()
            TrackTheme.FARM -> 0xFF938748.toInt()
            TrackTheme.NEON, TrackTheme.CYBERPUNK -> 0xFF1E293B.toInt()
            else -> spec.groundHex
        }
        val shR = ((shoulderColor ushr 16) and 0xFF) / 255f
        val shG = ((shoulderColor ushr 8) and 0xFF) / 255f
        val shB = (shoulderColor and 0xFF) / 255f
        val rCol = when (spec.theme) {
            TrackTheme.NEON, TrackTheme.CYBERPUNK -> 0xFF334155.toInt()
            TrackTheme.RIO_COAST -> 0xFF5D7A6E.toInt() // crisp sage-green metal highway guardrail matching reference
            TrackTheme.SANTOS_OUTRUN -> 0xFFE2E8F0.toInt()
            else -> 0xFFCBD5E1.toInt()
        }
        val cr = ((rCol ushr 16) and 0xFF) / 255f
        val cg = ((rCol ushr 8) and 0xFF) / 255f
        val cb = (rCol and 0xFF) / 255f

        var i0 = 0
        while (i0 < n - (if (isOpen) 1 else 0)) {
            val segs = minOf(chunkSpan, (if (isOpen) n - 1 else n) - i0)
            val vertCount = segs + 1

            val roadV = ArrayList<Float>(vertCount * 2 * 8)
            val roadI = ArrayList<Int>(segs * 6)
            val lcV = ArrayList<Float>(vertCount * 2 * 8)
            val lcI = ArrayList<Int>(segs * 6)
            val rcV = ArrayList<Float>(vertCount * 2 * 8)
            val rcI = ArrayList<Int>(segs * 6)
            val shV = ArrayList<Float>(vertCount * 4 * 12)
            val shI = ArrayList<Int>(segs * 12)

            val chunkStruct = mutableListOf<MeshData>()
            val chunkEmissive = mutableListOf<MeshData>()
            val hazV = ArrayList<Float>()
            val hazI = ArrayList<Int>()

            var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE

            for (k in 0..segs) {
                val idx = (i0 + k) % n
                val s = samples[idx]
                minX = min(minX, s.x); maxX = max(maxX, s.x)
                minY = min(minY, s.y); maxY = max(maxY, s.y)
                minZ = min(minZ, s.z); maxZ = max(maxZ, s.z)

                val vRoad = s.arcLength / 10f
                val vCurb = s.arcLength / 5.5f
                roadV.addAll(listOf(s.x - s.rx * halfW, s.y - s.ry * halfW + 0.02f * s.uy, s.z - s.rz * halfW, s.ux, s.uy, s.uz, 0f, vRoad))
                roadV.addAll(listOf(s.x + s.rx * halfW, s.y + s.ry * halfW + 0.02f * s.uy, s.z + s.rz * halfW, s.ux, s.uy, s.uz, 1f, vRoad))

                val inner = halfW; val outer = halfW + 1.45f
                lcV.addAll(listOf(s.x - s.rx * outer, s.y - s.ry * outer + 0.04f * s.uy, s.z - s.rz * outer, s.ux, s.uy, s.uz, 0f, vCurb))
                lcV.addAll(listOf(s.x - s.rx * inner, s.y - s.ry * inner + 0.04f * s.uy, s.z - s.rz * inner, s.ux, s.uy, s.uz, 1f, vCurb))
                rcV.addAll(listOf(s.x + s.rx * inner, s.y + s.ry * inner + 0.04f * s.uy, s.z + s.rz * inner, s.ux, s.uy, s.uz, 0f, vCurb))
                rcV.addAll(listOf(s.x + s.rx * outer, s.y + s.ry * outer + 0.04f * s.uy, s.z + s.rz * outer, s.ux, s.uy, s.uz, 1f, vCurb))

                // Road shoulders extending out +3.8m on both sides (clean grassy/sandy apron!)
                val shOuter = halfW + 4.1f
                shV.addAll(listOf(s.x - s.rx * shOuter, s.y - s.ry * shOuter - 0.04f * s.uy, s.z - s.rz * shOuter, s.ux, s.uy, s.uz, 0f, vCurb, shR, shG, shB, 1f))
                shV.addAll(listOf(s.x - s.rx * outer, s.y - s.ry * outer + 0.02f * s.uy, s.z - s.rz * outer, s.ux, s.uy, s.uz, 1f, vCurb, shR, shG, shB, 1f))
                shV.addAll(listOf(s.x + s.rx * outer, s.y + s.ry * outer + 0.02f * s.uy, s.z + s.rz * outer, s.ux, s.uy, s.uz, 0f, vCurb, shR, shG, shB, 1f))
                shV.addAll(listOf(s.x + s.rx * shOuter, s.y + s.ry * shOuter - 0.04f * s.uy, s.z + s.rz * shOuter, s.ux, s.uy, s.uz, 1f, vCurb, shR, shG, shB, 1f))
            }

            val gravelRoadI = ArrayList<Int>(segs * 6)
            val mudRoadI = ArrayList<Int>(segs * 6)
            val bridgeRoadI = ArrayList<Int>(segs * 6)
            val hasJump = spec.jumpZones.isNotEmpty()
            val hasGravel = spec.gravelZones.isNotEmpty()
            val hasMud = spec.mudZones.isNotEmpty()
            val hasFarmBridge = spec.theme == TrackTheme.FARM && spec.viaductZones.isNotEmpty()
            for (k in 0 until segs) {
                val idxA = (i0 + k) % n
                val progMid = (idxA + 0.5f) / max(1, n - 1)
                if (hasJump && TrackMath.isProgressInZones(progMid, spec.jumpZones)) continue
                val a = k * 2; val b = a + 1; val c = a + 2; val d = a + 3
                when {
                    hasFarmBridge && TrackMath.isProgressInZones(progMid, spec.viaductZones) -> bridgeRoadI.addAll(listOf(a, c, d, a, d, b))
                    hasMud && TrackMath.isProgressInZones(progMid, spec.mudZones) -> mudRoadI.addAll(listOf(a, c, d, a, d, b))
                    hasGravel && TrackMath.isProgressInZones(progMid, spec.gravelZones) -> gravelRoadI.addAll(listOf(a, c, d, a, d, b))
                    else -> roadI.addAll(listOf(a, c, d, a, d, b))
                }
                if (spec.theme != TrackTheme.FARM) {
                    lcI.addAll(listOf(a, c, d, a, d, b))
                    rcI.addAll(listOf(a, c, d, a, d, b))
                }
                val sa = k * 4
                shI.addAll(listOf(sa, sa + 4, sa + 5, sa, sa + 5, sa + 1))
                shI.addAll(listOf(sa + 2, sa + 6, sa + 7, sa + 2, sa + 7, sa + 3))
            }

            // Guardrails in chunk
            val railDist = halfW + 3.85f
            for (side in floatArrayOf(-1f, 1f)) {
                val rv = ArrayList<Float>(vertCount * 2 * 12)
                val ri = ArrayList<Int>(segs * 6)
                for (k in 0..segs) {
                    val s = samples[(i0 + k) % n]
                    val rxP = s.x + s.rx * side * railDist
                    val ryP = s.y + s.ry * side * railDist
                    val rzP = s.z + s.rz * side * railDist
                    rv.addAll(listOf(rxP, ryP, rzP, -s.rx * side, 0f, -s.rz * side, 0f, 0f, cr, cg, cb, 1f))
                    rv.addAll(listOf(rxP + s.ux * 0.92f, ryP + s.uy * 0.92f, rzP + s.uz * 0.92f, -s.rx * side, 0f, -s.rz * side, 0f, 1f, cr, cg, cb, 1f))
                }
                for (k in 0 until segs) {
                    val idxA = (i0 + k) % n
                    val sA = samples[idxA]; val sB = samples[(i0 + k + 1) % n]
                    if (sA.inLoop || sB.inLoop) continue
                    val progMid = (idxA + 0.5f) / max(1, n - 1)
                    if (hasJump && TrackMath.isProgressInZones(progMid, spec.jumpZones)) continue
                    if (spec.theme == TrackTheme.FARM) continue
                    // On Rio Coast, +s.rx (side > 0f) is LEFT oceanfront -> keep completely open into Copacabana sidewalk!
                    // Keep sage-green metal highway guardrail on RIGHT (-s.rx, side < 0f), except inside tunnel lining.
                    if (spec.theme == TrackTheme.RIO_COAST) {
                        if (side > 0f && !(spec.viaductZones.isNotEmpty() && TrackMath.isProgressInZones(progMid, spec.viaductZones))) continue
                        if (spec.tunnelZones.isNotEmpty() && TrackMath.isProgressInZones(progMid, spec.tunnelZones)) continue
                    }
                    val a = k * 2; val b = a + 1; val c = a + 2; val d = a + 3
                    if (side > 0f) ri.addAll(listOf(a, b, d, a, d, c)) else ri.addAll(listOf(a, d, b, a, c, d))
                }
                if (ri.isNotEmpty()) chunkStruct.add(MeshData(rv.toFloatArray(), ri.toIntArray(), hasVertexColors = true))
            }

            // Continuous 3D Loop Underside Spine + Glowing Neon Side Rails
            run {
                val loopUnderV = ArrayList<Float>()
                val loopUnderI = ArrayList<Int>()
                val loopGlowV = ArrayList<Float>()
                val loopGlowI = ArrayList<Int>()
                val deckHalf = halfW + 1.55f
                val darkR = 0x1E / 255f; val darkG = 0x29 / 255f; val darkB = 0x3B / 255f
                val acR = ((spec.accentLightHex ushr 16) and 0xFF) / 255f
                val acG = ((spec.accentLightHex ushr 8) and 0xFF) / 255f
                val acB = (spec.accentLightHex and 0xFF) / 255f

                for (k in 0 until segs) {
                    val idxA = (i0 + k) % n
                    val idxB = (i0 + k + 1) % n
                    val sA = samples[idxA]
                    val sB = samples[idxB]
                    if (!sA.inLoop && !sB.inLoop) continue

                    // Underside deck hull (bottom + left/right fascia)
                    fun pushDeckQuad(
                        ax: Float, ay: Float, az: Float,
                        bx: Float, by: Float, bz: Float,
                        cx: Float, cy: Float, cz: Float,
                        dx: Float, dy: Float, dz: Float
                    ) {
                        val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
                        val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
                        val nx = e1y * e2z - e1z * e2y
                        val ny = e1z * e2x - e1x * e2z
                        val nz = e1x * e2y - e1y * e2x
                        val nl = sqrt(nx * nx + ny * ny + nz * nz).let { if (it > 1e-5f) it else 1f }
                        val base = loopUnderV.size / 12
                        fun pv(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                            loopUnderV.add(px); loopUnderV.add(py); loopUnderV.add(pz)
                            loopUnderV.add(nx / nl); loopUnderV.add(ny / nl); loopUnderV.add(nz / nl)
                            loopUnderV.add(u); loopUnderV.add(v)
                            loopUnderV.add(darkR); loopUnderV.add(darkG); loopUnderV.add(darkB); loopUnderV.add(1f)
                        }
                        pv(ax, ay, az, 0f, 0f); pv(bx, by, bz, 1f, 0f)
                        pv(cx, cy, cz, 1f, 1f); pv(dx, dy, dz, 0f, 1f)
                        loopUnderI.add(base); loopUnderI.add(base + 1); loopUnderI.add(base + 2)
                        loopUnderI.add(base); loopUnderI.add(base + 2); loopUnderI.add(base + 3)
                    }

                    val aLBx = sA.x - sA.rx * deckHalf - sA.ux * 0.65f
                    val aLBy = sA.y - sA.ry * deckHalf - sA.uy * 0.65f
                    val aLBz = sA.z - sA.rz * deckHalf - sA.uz * 0.65f
                    val aRBx = sA.x + sA.rx * deckHalf - sA.ux * 0.65f
                    val aRBy = sA.y + sA.ry * deckHalf - sA.uy * 0.65f
                    val aRBz = sA.z + sA.rz * deckHalf - sA.uz * 0.65f
                    val bLBx = sB.x - sB.rx * deckHalf - sB.ux * 0.65f
                    val bLBy = sB.y - sB.ry * deckHalf - sB.uy * 0.65f
                    val bLBz = sB.z - sB.rz * deckHalf - sB.uz * 0.65f
                    val bRBx = sB.x + sB.rx * deckHalf - sB.ux * 0.65f
                    val bRBy = sB.y + sB.ry * deckHalf - sB.uy * 0.65f
                    val bRBz = sB.z + sB.rz * deckHalf - sB.uz * 0.65f
                    // Bottom face (outward normal = -u)
                    pushDeckQuad(aRBx, aRBy, aRBz, aLBx, aLBy, aLBz, bLBx, bLBy, bLBz, bRBx, bRBy, bRBz)

                    val aLTx = sA.x - sA.rx * deckHalf + sA.ux * 0.08f
                    val aLTy = sA.y - sA.ry * deckHalf + sA.uy * 0.08f
                    val aLTz = sA.z - sA.rz * deckHalf + sA.uz * 0.08f
                    val aRTx = sA.x + sA.rx * deckHalf + sA.ux * 0.08f
                    val aRTy = sA.y + sA.ry * deckHalf + sA.uy * 0.08f
                    val aRTz = sA.z + sA.rz * deckHalf + sA.uz * 0.08f
                    val bLTx = sB.x - sB.rx * deckHalf + sB.ux * 0.08f
                    val bLTy = sB.y - sB.ry * deckHalf + sB.uy * 0.08f
                    val bLTz = sB.z - sB.rz * deckHalf + sB.uz * 0.08f
                    val bRTx = sB.x + sB.rx * deckHalf + sB.ux * 0.08f
                    val bRTy = sB.y + sB.ry * deckHalf + sB.uy * 0.08f
                    val bRTz = sB.z + sB.rz * deckHalf + sB.uz * 0.08f
                    pushDeckQuad(aLBx, aLBy, aLBz, aLTx, aLTy, aLTz, bLTx, bLTy, bLTz, bLBx, bLBy, bLBz)
                    pushDeckQuad(aRTx, aRTy, aRTz, aRBx, aRBy, aRBz, bRBx, bRBy, bRBz, bRTx, bRTy, bRTz)

                    // Left and right glowing neon rails along loop edges
                    for (side in floatArrayOf(-1f, 1f)) {
                        val railOff = side * (halfW + 1.48f)
                        val a0x = sA.x + sA.rx * railOff; val a0y = sA.y + sA.ry * railOff; val a0z = sA.z + sA.rz * railOff
                        val a1x = a0x + sA.ux * 0.45f; val a1y = a0y + sA.uy * 0.45f; val a1z = a0z + sA.uz * 0.45f
                        val b0x = sB.x + sB.rx * railOff; val b0y = sB.y + sB.ry * railOff; val b0z = sB.z + sB.rz * railOff
                        val b1x = b0x + sB.ux * 0.45f; val b1y = b0y + sB.uy * 0.45f; val b1z = b0z + sB.uz * 0.45f
                        val base = loopGlowV.size / 12
                        val nx = -sA.rx * side; val ny = -sA.ry * side; val nz = -sA.rz * side
                        fun pg(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                            loopGlowV.add(px); loopGlowV.add(py); loopGlowV.add(pz)
                            loopGlowV.add(nx); loopGlowV.add(ny); loopGlowV.add(nz)
                            loopGlowV.add(u); loopGlowV.add(v)
                            loopGlowV.add(acR); loopGlowV.add(acG); loopGlowV.add(acB); loopGlowV.add(1f)
                        }
                        pg(a0x, a0y, a0z, 0f, 0f); pg(a1x, a1y, a1z, 0f, 1f)
                        pg(b1x, b1y, b1z, 1f, 1f); pg(b0x, b0y, b0z, 1f, 0f)
                        if (side > 0f) {
                            loopGlowI.add(base); loopGlowI.add(base + 1); loopGlowI.add(base + 2)
                            loopGlowI.add(base); loopGlowI.add(base + 2); loopGlowI.add(base + 3)
                        } else {
                            loopGlowI.add(base); loopGlowI.add(base + 2); loopGlowI.add(base + 1)
                            loopGlowI.add(base); loopGlowI.add(base + 3); loopGlowI.add(base + 2)
                        }
                    }
                }
                if (loopUnderI.isNotEmpty()) {
                    chunkStruct.add(MeshData(loopUnderV.toFloatArray(), loopUnderI.toIntArray(), hasVertexColors = true))
                }
                if (loopGlowI.isNotEmpty()) {
                    chunkEmissive.add(MeshData(loopGlowV.toFloatArray(), loopGlowI.toIntArray(), hasVertexColors = true))
                }
            }

            // Watertight Lofted Tunnel Lining + Outer Cladding + Portals + Ceiling Lights
            if (spec.tunnelZones.isNotEmpty()) {
                val tunV = ArrayList<Float>()
                val tunI = ArrayList<Int>()
                val isThemeDark = spec.theme == TrackTheme.CYBERPUNK || spec.theme == TrackTheme.NEON
                val isRioTun = spec.theme == TrackTheme.RIO_COAST
                val inHalf = if (isRioTun) halfW + 2.85f else halfW + 3.95f
                val outHalf = if (isRioTun) inHalf + 1.45f else halfW + 5.15f
                val rioSpringY = 2.65f
                val rioArchH = 7.45f
                val rioArchSegs = 12
                val innerProfileLat: FloatArray
                val innerProfileUp: FloatArray
                val outerProfileLat: FloatArray
                val outerProfileUp: FloatArray
                if (isRioTun) {
                    val totalPts = rioArchSegs + 3 // left foot + 11+1 arc points + right foot
                    innerProfileLat = FloatArray(totalPts)
                    innerProfileUp = FloatArray(totalPts)
                    innerProfileLat[0] = -inHalf; innerProfileUp[0] = -0.35f
                    for (p in 0..rioArchSegs) {
                        val ang = PI.toFloat() * (1f - p.toFloat() / rioArchSegs)
                        innerProfileLat[p + 1] = cos(ang) * inHalf
                        innerProfileUp[p + 1] = rioSpringY + sin(ang) * rioArchH
                    }
                    innerProfileLat[totalPts - 1] = inHalf; innerProfileUp[totalPts - 1] = -0.35f
                    outerProfileLat = floatArrayOf(-outHalf, -outHalf, -outHalf * 0.65f, 0f, outHalf * 0.65f, outHalf, outHalf)
                    outerProfileUp = floatArrayOf(-0.6f, 3.6f, 9.2f, 11.4f, 9.2f, 3.6f, -0.6f)
                } else {
                    innerProfileLat = floatArrayOf(
                        -inHalf, -inHalf, -inHalf * 0.88f, -inHalf * 0.48f, 0f,
                        inHalf * 0.48f, inHalf * 0.88f, inHalf, inHalf
                    )
                    innerProfileUp = floatArrayOf(
                        -0.45f, 3.15f, 5.55f, 7.10f, 7.65f,
                        7.10f, 5.55f, 3.15f, -0.45f
                    )
                    outerProfileLat = floatArrayOf(-outHalf, -outHalf, 0f, outHalf, outHalf)
                    outerProfileUp = floatArrayOf(-0.65f, 4.45f, 8.85f, 4.45f, -0.65f)
                }
                val lampArgb = if (isThemeDark) spec.accentLightHex else if (isRioTun) 0xFFFFFCE6.toInt() else 0xFFFFF5DC.toInt()

                fun pushTunQuad(
                    ax: Float, ay: Float, az: Float,
                    bx: Float, by: Float, bz: Float,
                    cx: Float, cy: Float, cz: Float,
                    dx: Float, dy: Float, dz: Float,
                    colArgb: Int
                ) {
                    val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
                    val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
                    val nx = e1y * e2z - e1z * e2y
                    val ny = e1z * e2x - e1x * e2z
                    val nz = e1x * e2y - e1y * e2x
                    val nl = sqrt(nx * nx + ny * ny + nz * nz).let { if (it > 1e-5f) it else 1f }
                    val r = ((colArgb ushr 16) and 0xFF) / 255f
                    val g = ((colArgb ushr 8) and 0xFF) / 255f
                    val b = (colArgb and 0xFF) / 255f
                    val base = tunV.size / 12
                    fun pv(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                        tunV.add(px); tunV.add(py); tunV.add(pz)
                        tunV.add(nx / nl); tunV.add(ny / nl); tunV.add(nz / nl)
                        tunV.add(u); tunV.add(v)
                        tunV.add(r); tunV.add(g); tunV.add(b); tunV.add(1f)
                    }
                    pv(ax, ay, az, 0f, 0f); pv(bx, by, bz, 1f, 0f)
                    pv(cx, cy, cz, 1f, 1f); pv(dx, dy, dz, 0f, 1f)
                    tunI.add(base); tunI.add(base + 1); tunI.add(base + 2)
                    tunI.add(base); tunI.add(base + 2); tunI.add(base + 3)
                }

                fun pushHazardQuad(
                    ax: Float, ay: Float, az: Float, uA: Float, vA: Float,
                    bx: Float, by: Float, bz: Float, uB: Float, vB: Float,
                    cx: Float, cy: Float, cz: Float, uC: Float, vC: Float,
                    dx: Float, dy: Float, dz: Float, uD: Float, vD: Float
                ) {
                    val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
                    val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
                    val nx = e1y * e2z - e1z * e2y
                    val ny = e1z * e2x - e1x * e2z
                    val nz = e1x * e2y - e1y * e2x
                    val nl = sqrt(nx * nx + ny * ny + nz * nz).let { if (it > 1e-5f) it else 1f }
                    val base = hazV.size / 8
                    fun pv(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                        hazV.add(px); hazV.add(py); hazV.add(pz)
                        hazV.add(nx / nl); hazV.add(ny / nl); hazV.add(nz / nl)
                        hazV.add(u); hazV.add(v)
                    }
                    pv(ax, ay, az, uA, vA); pv(bx, by, bz, uB, vB)
                    pv(cx, cy, cz, uC, vC); pv(dx, dy, dz, uD, vD)
                    hazI.add(base); hazI.add(base + 1); hazI.add(base + 2)
                    hazI.add(base); hazI.add(base + 2); hazI.add(base + 3)
                }

                // Helper to emit a solid concrete arched portal headwall with semicircular cutout
                fun emitRioArchPortalFace(
                    sP: TrackSample,
                    centerLat: Float,
                    faceBackOff: Float,
                    depth: Float,
                    archHalfW: Float,
                    topY: Float,
                    sidePadLeft: Float,
                    sidePadRight: Float,
                    addDarkBoreBack: Boolean
                ) {
                    val cx = sP.x + sP.rx * centerLat
                    val cy = sP.y + sP.ry * centerLat
                    val cz = sP.z + sP.rz * centerLat
                    val colFront = 0xFFD4CEC2.toInt()
                    val colRim = 0xFFBEB7AA.toInt()
                    val colCoping = 0xFFE2DDD3.toInt()
                    val colDarkBore = 0xFF1E242D.toInt()
                    val colSpandrel = 0xFFC7C0B3.toInt()
                    val frontZ = faceBackOff
                    val backZ = faceBackOff + depth

                    fun wp(lat: Float, up: Float, fwdOff: Float): FloatArray = floatArrayOf(
                        cx + sP.rx * lat + sP.ux * up + sP.tx * fwdOff,
                        cy + sP.ry * lat + sP.uy * up + sP.ty * fwdOff,
                        cz + sP.rz * lat + sP.uz * up + sP.tz * fwdOff
                    )

                    // Solid left & right flanking jamb piers (from floor to topY)
                    val lOuter = -archHalfW - sidePadLeft
                    val rOuter = archHalfW + sidePadRight
                    val jambL = wp(-archHalfW - sidePadLeft * 0.5f, topY * 0.5f - 0.2f, frontZ + depth * 0.5f)
                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                        MeshBuilder.createBox(sidePadLeft, topY + 0.4f, depth),
                        tx = jambL[0], ty = jambL[1], tz = jambL[2],
                        rx = sP.rx, ry = sP.ry, rz = sP.rz, ux = sP.ux, uy = sP.uy, uz = sP.uz, fx = sP.tx, fy = sP.ty, fz = sP.tz
                    ), colFront))
                    val jambR = wp(archHalfW + sidePadRight * 0.5f, topY * 0.5f - 0.2f, frontZ + depth * 0.5f)
                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                        MeshBuilder.createBox(sidePadRight, topY + 0.4f, depth),
                        tx = jambR[0], ty = jambR[1], tz = jambR[2],
                        rx = sP.rx, ry = sP.ry, rz = sP.rz, ux = sP.ux, uy = sP.uy, uz = sP.uz, fx = sP.tx, fy = sP.ty, fz = sP.tz
                    ), colFront))

                    // Curved arch spandrel wall connecting semicircular arch curve smoothly up to topY
                    for (p in 0 until rioArchSegs) {
                        val a0 = PI.toFloat() * (1f - p.toFloat() / rioArchSegs)
                        val a1 = PI.toFloat() * (1f - (p + 1).toFloat() / rioArchSegs)
                        val x0 = cos(a0) * archHalfW; val y0 = rioSpringY + sin(a0) * rioArchH
                        val x1 = cos(a1) * archHalfW; val y1 = rioSpringY + sin(a1) * rioArchH
                        // Front face (normal facing -t)
                        val f0 = wp(x0, y0, frontZ); val f1 = wp(x1, y1, frontZ)
                        val ft1 = wp(x1, topY, frontZ); val ft0 = wp(x0, topY, frontZ)
                        pushTunQuad(f0[0], f0[1], f0[2], ft0[0], ft0[1], ft0[2], ft1[0], ft1[1], ft1[2], f1[0], f1[1], f1[2], colFront)
                        // Back face (normal facing +t)
                        val b0 = wp(x0, y0, backZ); val b1 = wp(x1, y1, backZ)
                        val bt1 = wp(x1, topY, backZ); val bt0 = wp(x0, topY, backZ)
                        pushTunQuad(b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], bt1[0], bt1[1], bt1[2], bt0[0], bt0[1], bt0[2], colSpandrel)
                        // Inner arch soffit ring bevel framing the portal mouth!
                        pushTunQuad(f0[0], f0[1], f0[2], f1[0], f1[1], f1[2], b1[0], b1[1], b1[2], b0[0], b0[1], b0[2], colRim)
                        // Subtle projecting stone arch voussoir collar ring
                        val mx = (x0 + x1) * 0.5f; val my = (y0 + y1) * 0.5f
                        val segW = hypot(x1 - x0, y1 - y0) + 0.14f
                        val ringAng = atan2(y1 - y0, x1 - x0)
                        val rm = wp(mx, my + 0.22f, frontZ - 0.14f)
                        chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                            MeshBuilder.transformMesh(MeshBuilder.createBox(segW, 0.52f, 0.36f), rz = ringAng),
                            tx = rm[0], ty = rm[1], tz = rm[2],
                            rx = sP.rx, ry = sP.ry, rz = sP.rz, ux = sP.ux, uy = sP.uy, uz = sP.uz, fx = sP.tx, fy = sP.ty, fz = sP.tz
                        ), colRim))
                    }

                    // Thick projecting concrete coping parapet crowning the portal wall
                    val spanW = rOuter - lOuter
                    val midSpan = (lOuter + rOuter) * 0.5f
                    val capP = wp(midSpan, topY + 0.42f, frontZ + depth * 0.42f)
                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                        MeshBuilder.createBox(spanW + 0.8f, 0.92f, depth + 0.72f),
                        tx = capP[0], ty = capP[1], tz = capP[2],
                        rx = sP.rx, ry = sP.ry, rz = sP.rz, ux = sP.ux, uy = sP.uy, uz = sP.uz, fx = sP.tx, fy = sP.ty, fz = sP.tz
                    ), colCoping))

                    // Vertical textured yellow/black hazard chevron jamb panels flanking arch mouth!
                    val zHaz = frontZ - 0.08f
                    for (side in floatArrayOf(-1f, 1f)) {
                        val j0 = side * (archHalfW + 0.05f)
                        val j1 = side * (archHalfW + 1.85f)
                        val xLo = min(j0, j1); val xHi = max(j0, j1)
                        val hBot = 0.04f; val hTop = 4.05f
                        val p0 = wp(xLo, hBot, zHaz); val p1 = wp(xHi, hBot, zHaz)
                        val p2 = wp(xHi, hTop, zHaz); val p3 = wp(xLo, hTop, zHaz)
                        pushHazardQuad(
                            p0[0], p0[1], p0[2], 0f, 0f,
                            p1[0], p1[1], p1[2], 0.75f, 0f,
                            p2[0], p2[1], p2[2], 0.75f, 1.8f,
                            p3[0], p3[1], p3[2], 0f, 1.8f
                        )
                    }

                    // Recessed dark bore interior backdrop for the companion twin-bore tunnel arch
                    if (addDarkBoreBack) {
                        val db = wp(0f, (rioSpringY + rioArchH) * 0.48f, backZ + 0.4f)
                        chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                            MeshBuilder.createBox(archHalfW * 2.15f, rioSpringY + rioArchH + 0.6f, 0.8f),
                            tx = db[0], ty = db[1], tz = db[2],
                            rx = sP.rx, ry = sP.ry, rz = sP.rz, ux = sP.ux, uy = sP.uy, uz = sP.uz, fx = sP.tx, fy = sP.ty, fz = sP.tz
                        ), colDarkBore))
                        // Subtle recessed warm pin-lights arcing inside the dark companion bore
                        for (lp in 1..7) {
                            val la = PI.toFloat() * (0.14f + 0.72f * (lp / 8f))
                            val lx = cos(la) * (archHalfW * 0.78f)
                            val ly = rioSpringY + sin(la) * (rioArchH * 0.78f)
                            val lPos = wp(lx, ly, backZ - 0.1f)
                            chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                MeshBuilder.createBox(0.5f, 0.28f, 0.28f),
                                tx = lPos[0], ty = lPos[1], tz = lPos[2],
                                rx = sP.rx, ry = sP.ry, rz = sP.rz, ux = sP.ux, uy = sP.uy, uz = sP.uz, fx = sP.tx, fy = sP.ty, fz = sP.tz
                            ), 0xFFFFDF8A.toInt()))
                        }
                        // Side retaining wall inside companion bore base
                        val roadStub = wp(0f, 0.08f, backZ * 0.5f + frontZ * 0.5f)
                        chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                            MeshBuilder.createBox(archHalfW * 2.0f, 0.18f, depth + 2.0f),
                            tx = roadStub[0], ty = roadStub[1], tz = roadStub[2],
                            rx = sP.rx, ry = sP.ry, rz = sP.rz, ux = sP.ux, uy = sP.uy, uz = sP.uz, fx = sP.tx, fy = sP.ty, fz = sP.tz
                        ), 0xFF374151.toInt()))
                    }
                }

                for (k in 0 until segs) {
                    val idxA = (i0 + k) % n
                    val idxB = (i0 + k + 1) % n
                    val idxPrev = if (isOpen) max(0, idxA - 1) else (idxA - 1 + n) % n
                    val idxNext = if (isOpen) min(n - 1, idxB + 1) else (idxB + 1) % n
                    val progA = idxA.toFloat() / max(1, n - 1)
                    val progB = idxB.toFloat() / max(1, n - 1)
                    val inA = TrackMath.isProgressInZones(progA, spec.tunnelZones)
                    val inB = TrackMath.isProgressInZones(progB, spec.tunnelZones)
                    if (!inA && !inB) continue

                    val sA = samples[idxA]
                    val sB = samples[idxB]

                    // Continuous inner arch lining
                    val lastSeg = innerProfileLat.size - 2
                    for (j in 0..lastSeg) {
                        val l0 = innerProfileLat[j]; val u0 = innerProfileUp[j]
                        val l1 = innerProfileLat[j + 1]; val u1 = innerProfileUp[j + 1]
                        val ax = sA.x + sA.rx * l0 + sA.ux * u0
                        val ay = sA.y + sA.ry * l0 + sA.uy * u0
                        val az = sA.z + sA.rz * l0 + sA.uz * u0
                        val bx = sA.x + sA.rx * l1 + sA.ux * u1
                        val by = sA.y + sA.ry * l1 + sA.uy * u1
                        val bz = sA.z + sA.rz * l1 + sA.uz * u1
                        val cx = sB.x + sB.rx * l1 + sB.ux * u1
                        val cy = sB.y + sB.ry * l1 + sB.uy * u1
                        val cz = sB.z + sB.rz * l1 + sB.uz * u1
                        val dx = sB.x + sB.rx * l0 + sB.ux * u0
                        val dy = sB.y + sB.ry * l0 + sB.uy * u0
                        val dz = sB.z + sB.rz * l0 + sB.uz * u0
                        val alt = if (idxA % 2 == 0) 0 else 1
                        val wallCol = when {
                            isRioTun && (j == 0 || j == lastSeg) -> if (alt == 0) 0xFFDAD4C8.toInt() else 0xFFD1CBBF.toInt()
                            isRioTun && (j == 1 || j == lastSeg - 1) -> if (alt == 0) 0xFFC7C1B5.toInt() else 0xFFBEB8AC.toInt()
                            isRioTun -> if (alt == 0) 0xFFAEB5BE.toInt() else 0xFFA2AAB4.toInt()
                            j == 0 || j == lastSeg -> if (isThemeDark) 0xFF283548.toInt() else 0xFF475569.toInt()
                            j == 1 || j == lastSeg - 1 -> if (isThemeDark) 0xFF1E293B.toInt() else 0xFF334155.toInt()
                            else -> if (isThemeDark) 0xFF0F172A.toInt() else 0xFF1E293B.toInt()
                        }
                        pushTunQuad(ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, wallCol)
                    }

                    // Continuous outer concrete/rock cladding shell (outward normals)
                    val outerCol = if (isRioTun) 0xFFC8C2B6.toInt() else if (isThemeDark) 0xFF1E293B.toInt() else 0xFF475569.toInt()
                    for (j in 0 until outerProfileLat.size - 1) {
                        val l0 = outerProfileLat[j]; val u0 = outerProfileUp[j]
                        val l1 = outerProfileLat[j + 1]; val u1 = outerProfileUp[j + 1]
                        val ax = sA.x + sA.rx * l0 + sA.ux * u0
                        val ay = sA.y + sA.ry * l0 + sA.uy * u0
                        val az = sA.z + sA.rz * l0 + sA.uz * u0
                        val bx = sA.x + sA.rx * l1 + sA.ux * u1
                        val by = sA.y + sA.ry * l1 + sA.uy * u1
                        val bz = sA.z + sA.rz * l1 + sA.uz * u1
                        val cx = sB.x + sB.rx * l1 + sB.ux * u1
                        val cy = sB.y + sB.ry * l1 + sB.uy * u1
                        val cz = sB.z + sB.rz * l1 + sB.uz * u1
                        val dx = sB.x + sB.rx * l0 + sB.ux * u0
                        val dy = sB.y + sB.ry * l0 + sB.uy * u0
                        val dz = sB.z + sB.rz * l0 + sB.uz * u0
                        pushTunQuad(ax, ay, az, dx, dy, dz, cx, cy, cz, bx, by, bz, outerCol)
                    }

                    // Solid portal ring faces at tunnel entrance/exit boundaries
                    val inPrev = TrackMath.isProgressInZones(idxPrev.toFloat() / max(1, n - 1), spec.tunnelZones)
                    val inNext = TrackMath.isProgressInZones(idxNext.toFloat() / max(1, n - 1), spec.tunnelZones)
                    if (inA && !inPrev) {
                        if (isRioTun) {
                            // Primary highway arched concrete portal
                            emitRioArchPortalFace(
                                sP = sA, centerLat = 0f, faceBackOff = -0.9f, depth = 2.4f,
                                archHalfW = inHalf, topY = 12.2f,
                                sidePadLeft = 4.6f, sidePadRight = 2.6f, addDarkBoreBack = false
                            )
                            // Companion LEFT twin-bore tunnel arch nestled into the cliffside!
                            val compHalfW = inHalf * 0.72f
                            val compCenter = inHalf + 2.6f + compHalfW
                            emitRioArchPortalFace(
                                sP = sA, centerLat = compCenter, faceBackOff = -0.85f, depth = 3.6f,
                                archHalfW = compHalfW, topY = 12.2f,
                                sidePadLeft = 1.2f, sidePadRight = 4.8f, addDarkBoreBack = true
                            )
                            // Rugged layered granite mountain & lush green canopy crowning the twin-bore portal!
                            val rockCols = intArrayOf(0xFF8C7B6B.toInt(), 0xFF736455.toInt(), 0xFF9C8B7A.toInt())
                            val greenCols = intArrayOf(0xFF2FA346.toInt(), 0xFF3FB852.toInt(), 0xFF227E3B.toInt())
                            for (ri in 0..7) {
                                val rLat = -inHalf * 0.7f + ri * (inHalf * 0.62f)
                                val rH = 7.5f + (ri % 3) * 4.2f
                                val rW = 10.5f + (ri % 2) * 3.8f
                                val rFwd = 5.0f + (ri % 2) * 3.0f
                                val rxP = sA.x + sA.rx * rLat + sA.ux * (12.0f + rH * 0.36f) + sA.tx * rFwd
                                val ryP = sA.y + sA.ry * rLat + sA.uy * (12.0f + rH * 0.36f) + sA.ty * rFwd
                                val rzP = sA.z + sA.rz * rLat + sA.uz * (12.0f + rH * 0.36f) + sA.tz * rFwd
                                chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                    MeshBuilder.createTaperedBox(rW, rH, 12f, 0.58f, 0.68f),
                                    tx = rxP, ty = ryP, tz = rzP,
                                    rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                                ), rockCols[ri % rockCols.size]))
                                chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                    MeshBuilder.transformMesh(MeshBuilder.createSphere(rW * 0.64f, 7, 5), sy = 0.62f),
                                    tx = rxP + sA.ux * (rH * 0.55f), ty = ryP + sA.uy * (rH * 0.55f), tz = rzP + sA.uz * (rH * 0.55f),
                                    rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                                ), greenCols[ri % greenCols.size]))
                            }
                            // Steel overhead highway gantry truss + real green Brazilian sign (rioGantrySignTexId)!
                            val gIdx = max(0, idxA - 2)
                            val sG = samples[gIdx]
                            val gSpan = halfW + 4.4f
                            val gY = 8.4f
                            for (side in floatArrayOf(-1f, 1f)) {
                                chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                    MeshBuilder.createCylinder(0.24f, 0.30f, gY + 1.2f, 6),
                                    tx = sG.x + sG.rx * side * gSpan + sG.ux * ((gY + 1.2f) * 0.5f),
                                    ty = sG.y + sG.ry * side * gSpan + sG.uy * ((gY + 1.2f) * 0.5f),
                                    tz = sG.z + sG.rz * side * gSpan + sG.uz * ((gY + 1.2f) * 0.5f),
                                    rx = sG.rx, ry = sG.ry, rz = sG.rz, ux = sG.ux, uy = sG.uy, uz = sG.uz, fx = sG.tx, fy = sG.ty, fz = sG.tz
                                ), 0xFF64748B.toInt()))
                            }
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                MeshBuilder.createBox(gSpan * 2f + 0.6f, 0.65f, 0.65f),
                                tx = sG.x + sG.ux * gY, ty = sG.y + sG.uy * gY, tz = sG.z + sG.uz * gY,
                                rx = sG.rx, ry = sG.ry, rz = sG.rz, ux = sG.ux, uy = sG.uy, uz = sG.uz, fx = sG.tx, fy = sG.ty, fz = sG.tz
                            ), 0xFF475569.toInt()))
                            val gYaw = atan2(sG.tx, sG.tz)
                            val signMat = FloatArray(16)
                            Matrix.setIdentityM(signMat, 0)
                            Matrix.translateM(signMat, 0, sG.x - sG.tx * 0.45f, sG.y + gY + 0.25f, sG.z - sG.tz * 0.45f)
                            Matrix.rotateM(signMat, 0, gYaw * 57.29578f + 180f, 0f, 1f, 0f)
                            rioGantrySignMatrices.add(signMat)
                        } else {
                            val portalCol = 0xFF334155.toInt()
                            val lintelCol = 0xFF1E293B.toInt()
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(1.5f, 9.2f, 1.8f), tx = sA.x - sA.rx * (inHalf + 0.55f) + sA.ux * 4.2f, ty = sA.y - sA.ry * (inHalf + 0.55f) + sA.uy * 4.2f, tz = sA.z - sA.rz * (inHalf + 0.55f) + sA.uz * 4.2f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), portalCol))
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(1.5f, 9.2f, 1.8f), tx = sA.x + sA.rx * (inHalf + 0.55f) + sA.ux * 4.2f, ty = sA.y + sA.ry * (inHalf + 0.55f) + sA.uy * 4.2f, tz = sA.z + sA.rz * (inHalf + 0.55f) + sA.uz * 4.2f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), portalCol))
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(outHalf * 2f + 1.8f, 2.2f, 2.0f), tx = sA.x + sA.ux * 8.4f, ty = sA.y + sA.uy * 8.4f, tz = sA.z + sA.uz * 8.4f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), lintelCol))
                            chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(inHalf * 1.4f, 0.24f, 0.35f), tx = sA.x + sA.ux * 7.35f - sA.tx * 0.65f, ty = sA.y + sA.uy * 7.35f - sA.ty * 0.65f, tz = sA.z + sA.uz * 7.35f - sA.tz * 0.65f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), lampArgb))
                        }
                    }
                    if (inB && !inNext) {
                        if (isRioTun) {
                            // Matching arched concrete exit portal facing Arcos da Lapa (and crisp in rearview mirror!)
                            emitRioArchPortalFace(
                                sP = sB, centerLat = 0f, faceBackOff = -1.4f, depth = 2.4f,
                                archHalfW = inHalf, topY = 12.2f,
                                sidePadLeft = 4.2f, sidePadRight = 4.2f, addDarkBoreBack = false
                            )
                            val greenCols = intArrayOf(0xFF2FA346.toInt(), 0xFF3FB852.toInt(), 0xFF227E3B.toInt())
                            for (gi in -2..2) {
                                val gx = sB.x + sB.rx * (gi * 8.2f) + sB.ux * 14.5f - sB.tx * 4.5f
                                val gy = sB.y + sB.ry * (gi * 8.2f) + sB.uy * 14.5f - sB.ty * 4.5f
                                val gz = sB.z + sB.rz * (gi * 8.2f) + sB.uz * 14.5f - sB.tz * 4.5f
                                chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                    MeshBuilder.transformMesh(MeshBuilder.createSphere(6.8f, 7, 5), sy = 0.62f),
                                    tx = gx, ty = gy, tz = gz,
                                    rx = sB.rx, ry = sB.ry, rz = sB.rz, ux = sB.ux, uy = sB.uy, uz = sB.uz, fx = sB.tx, fy = sB.ty, fz = sB.tz
                                ), greenCols[(gi + 4) % greenCols.size]))
                            }
                        } else {
                            val portalCol = 0xFF334155.toInt()
                            val lintelCol = 0xFF1E293B.toInt()
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(1.5f, 9.2f, 1.8f), tx = sB.x - sB.rx * (inHalf + 0.55f) + sB.ux * 4.2f, ty = sB.y - sB.ry * (inHalf + 0.55f) + sB.uy * 4.2f, tz = sB.z - sB.rz * (inHalf + 0.55f) + sB.uz * 4.2f, rx = sB.rx, ry = sB.ry, rz = sB.rz, ux = sB.ux, uy = sB.uy, uz = sB.uz, fx = sB.tx, fy = sB.ty, fz = sB.tz), portalCol))
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(1.5f, 9.2f, 1.8f), tx = sB.x + sB.rx * (inHalf + 0.55f) + sB.ux * 4.2f, ty = sB.y + sB.ry * (inHalf + 0.55f) + sB.uy * 4.2f, tz = sB.z + sB.rz * (inHalf + 0.55f) + sB.uz * 4.2f, rx = sB.rx, ry = sB.ry, rz = sB.rz, ux = sB.ux, uy = sB.uy, uz = sB.uz, fx = sB.tx, fy = sB.ty, fz = sB.tz), portalCol))
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(outHalf * 2f + 1.8f, 2.2f, 2.0f), tx = sB.x + sB.ux * 8.4f, ty = sB.y + sB.uy * 8.4f, tz = sB.z + sB.uz * 8.4f, rx = sB.rx, ry = sB.ry, rz = sB.rz, ux = sB.ux, uy = sB.uy, uz = sB.uz, fx = sB.tx, fy = sB.ty, fz = sB.tz), lintelCol))
                            chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(inHalf * 1.4f, 0.24f, 0.35f), tx = sB.x + sB.ux * 7.35f + sB.tx * 0.65f, ty = sB.y + sB.uy * 7.35f + sB.ty * 0.65f, tz = sB.z + sB.uz * 7.35f + sB.tz * 0.65f, rx = sB.rx, ry = sB.ry, rz = sB.rz, ux = sB.ux, uy = sB.uy, uz = sB.uz, fx = sB.tx, fy = sB.ty, fz = sB.tz), lampArgb))
                        }
                    }

                    // Continuous diagonal textured yellow/black hazard dado + twin warm-white LED strips inside Rio vault
                    if (inA && isRioTun) {
                        val uA = sA.arcLength / 3.2f
                        val uB = sB.arcLength / 3.2f
                        for (side in floatArrayOf(-1f, 1f)) {
                            val latW = side * (inHalf - 0.08f)
                            val hBot = 0.08f; val hTop = 1.62f
                            pushHazardQuad(
                                sA.x + sA.rx * latW + sA.ux * hBot, sA.y + sA.ry * latW + sA.uy * hBot, sA.z + sA.rz * latW + sA.uz * hBot, uA, 0f,
                                sB.x + sB.rx * latW + sB.ux * hBot, sB.y + sB.ry * latW + sB.uy * hBot, sB.z + sB.rz * latW + sB.uz * hBot, uB, 0f,
                                sB.x + sB.rx * latW + sB.ux * hTop, sB.y + sB.ry * latW + sB.uy * hTop, sB.z + sB.rz * latW + sB.uz * hTop, uB, 1f,
                                sA.x + sA.rx * latW + sA.ux * hTop, sA.y + sA.ry * latW + sA.uy * hTop, sA.z + sA.rz * latW + sA.uz * hTop, uA, 1f
                            )
                        }
                        // Continuous twin LED tube strips along upper arch shoulders (theta = 40° & 140°)
                        val segLen = hypot(sB.x - sA.x, sB.z - sA.z).coerceAtLeast(2f)
                        val midX = (sA.x + sB.x) * 0.5f; val midY = (sA.y + sB.y) * 0.5f; val midZ = (sA.z + sB.z) * 0.5f
                        val ledAng = 42f * (PI.toFloat() / 180f)
                        val ledLatMag = cos(ledAng) * (inHalf - 0.25f)
                        val ledUp = rioSpringY + sin(ledAng) * (rioArchH - 0.22f)
                        for (side in floatArrayOf(-1f, 1f)) {
                            val tilt = -side * (PI.toFloat() * 0.5f - ledAng)
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                MeshBuilder.transformMesh(MeshBuilder.createBox(0.68f, 0.16f, segLen + 0.18f), rz = tilt),
                                tx = midX + sA.rx * side * ledLatMag + sA.ux * (ledUp + 0.08f),
                                ty = midY + sA.ry * side * ledLatMag + sA.uy * (ledUp + 0.08f),
                                tz = midZ + sA.rz * side * ledLatMag + sA.uz * (ledUp + 0.08f),
                                rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                            ), 0xFF334155.toInt()))
                            chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                MeshBuilder.transformMesh(MeshBuilder.createBox(0.38f, 0.11f, segLen + 0.20f), rz = tilt),
                                tx = midX + sA.rx * side * ledLatMag + sA.ux * (ledUp - 0.03f),
                                ty = midY + sA.ry * side * ledLatMag + sA.uy * (ledUp - 0.03f),
                                tz = midZ + sA.rz * side * ledLatMag + sA.uz * (ledUp - 0.03f),
                                rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                            ), 0xFFFFFBE2.toInt()))
                        }
                    }

                    if (inA && idxA % 2 == 0) {
                        if (!isRioTun) {
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(0.55f, 5.4f, 0.75f), tx = sA.x - sA.rx * (inHalf - 0.12f) + sA.ux * 2.6f, ty = sA.y - sA.ry * (inHalf - 0.12f) + sA.uy * 2.6f, tz = sA.z - sA.rz * (inHalf - 0.12f) + sA.uz * 2.6f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), 0xFF0F172A.toInt()))
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(0.55f, 5.4f, 0.75f), tx = sA.x + sA.rx * (inHalf - 0.12f) + sA.ux * 2.6f, ty = sA.y + sA.ry * (inHalf - 0.12f) + sA.uy * 2.6f, tz = sA.z + sA.rz * (inHalf - 0.12f) + sA.uz * 2.6f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), 0xFF0F172A.toInt()))
                            chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(5.6f, 0.28f, 3.0f), tx = sA.x + sA.ux * 7.45f, ty = sA.y + sA.uy * 7.45f, tz = sA.z + sA.uz * 7.45f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), 0xFF0B0F17.toInt()))
                            chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(4.8f, 0.14f, 2.5f), tx = sA.x + sA.ux * 7.28f, ty = sA.y + sA.uy * 7.28f, tz = sA.z + sA.uz * 7.28f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), lampArgb))
                            val sideCol = if (isThemeDark && (idxA / 2) % 2 == 0) 0xFFEC4899.toInt() else spec.accentLightHex
                            for (side in floatArrayOf(-1f, 1f)) {
                                chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(0.16f, if (isThemeDark) 0.42f else 0.24f, 2.8f), tx = sA.x + sA.rx * side * (inHalf - 0.10f) + sA.ux * 2.6f, ty = sA.y + sA.ry * side * (inHalf - 0.10f) + sA.uy * 2.6f, tz = sA.z + sA.rz * side * (inHalf - 0.10f) + sA.uz * 2.6f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), sideCol))
                                if (isThemeDark && idxA % 4 == 0) {
                                    chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(MeshBuilder.createBox(0.14f, 2.2f, 0.35f), tx = sA.x + sA.rx * side * (inHalf - 0.55f) + sA.ux * 5.2f, ty = sA.y + sA.ry * side * (inHalf - 0.55f) + sA.uy * 5.2f, tz = sA.z + sA.rz * side * (inHalf - 0.55f) + sA.uz * 5.2f, rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz), sideCol))
                                }
                            }
                            tunnelLightPositions.add(floatArrayOf(sA.x + sA.ux * 6.85f, sA.y + sA.uy * 6.85f, sA.z + sA.uz * 6.85f))
                        } else {
                            // Subtle architectural vertical wall seam pilasters
                            for (side in floatArrayOf(-1f, 1f)) {
                                chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                    MeshBuilder.createBox(0.18f, 3.0f, 0.28f),
                                    tx = sA.x + sA.rx * side * (inHalf - 0.08f) + sA.ux * 1.55f,
                                    ty = sA.y + sA.ry * side * (inHalf - 0.08f) + sA.uy * 1.55f,
                                    tz = sA.z + sA.rz * side * (inHalf - 0.08f) + sA.uz * 1.55f,
                                    rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                                ), 0xFF9E978B.toInt()))
                            }
                            // Recessed green emergency doors + glowing EXIT signs + twin suspended jet turbine fans every 6 samples
                            if (idxA % 6 == 0) {
                                for (side in floatArrayOf(-1f, 1f)) {
                                    // Concrete doorframe surround + recessed green door + bright green/white EXIT sign
                                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                        MeshBuilder.createBox(0.24f, 2.75f, 1.85f),
                                        tx = sA.x + sA.rx * side * (inHalf - 0.12f) + sA.ux * 1.42f,
                                        ty = sA.y + sA.ry * side * (inHalf - 0.12f) + sA.uy * 1.42f,
                                        tz = sA.z + sA.rz * side * (inHalf - 0.12f) + sA.uz * 1.42f,
                                        rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                                    ), 0xFFB0AAA0.toInt()))
                                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                        MeshBuilder.createBox(0.18f, 2.45f, 1.45f),
                                        tx = sA.x + sA.rx * side * (inHalf - 0.22f) + sA.ux * 1.30f,
                                        ty = sA.y + sA.ry * side * (inHalf - 0.22f) + sA.uy * 1.30f,
                                        tz = sA.z + sA.rz * side * (inHalf - 0.22f) + sA.uz * 1.30f,
                                        rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                                    ), 0xFF15803D.toInt()))
                                    chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                        MeshBuilder.createBox(0.18f, 0.36f, 0.88f),
                                        tx = sA.x + sA.rx * side * (inHalf - 0.24f) + sA.ux * 2.98f,
                                        ty = sA.y + sA.ry * side * (inHalf - 0.24f) + sA.uy * 2.98f,
                                        tz = sA.z + sA.rz * side * (inHalf - 0.24f) + sA.uz * 2.98f,
                                        rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                                    ), 0xFF22FF88.toInt()))

                                    // Twin circular jet-turbine ventilation fan suspended below upper arch shoulder!
                                    val fanLat = side * (inHalf * 0.44f)
                                    val fanUp = rioSpringY + rioArchH * 0.72f
                                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                        MeshBuilder.createCylinder(0.84f, 0.84f, 2.3f, 12),
                                        tx = sA.x + sA.rx * fanLat + sA.ux * fanUp,
                                        ty = sA.y + sA.ry * fanLat + sA.uy * fanUp,
                                        tz = sA.z + sA.rz * fanLat + sA.uz * fanUp,
                                        rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.tx, uy = sA.ty, uz = sA.tz, fx = sA.ux, fy = sA.uy, fz = sA.uz
                                    ), 0xFF475569.toInt()))
                                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                        MeshBuilder.createCylinder(0.66f, 0.66f, 2.38f, 10),
                                        tx = sA.x + sA.rx * fanLat + sA.ux * fanUp,
                                        ty = sA.y + sA.ry * fanLat + sA.uy * fanUp,
                                        tz = sA.z + sA.rz * fanLat + sA.uz * fanUp,
                                        rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.tx, uy = sA.ty, uz = sA.tz, fx = sA.ux, fy = sA.uy, fz = sA.uz
                                    ), 0xFF1F2937.toInt()))
                                    chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMeshBasis(
                                        MeshBuilder.createBox(0.14f, 1.3f, 0.16f),
                                        tx = sA.x + sA.rx * fanLat + sA.ux * (fanUp + 1.0f),
                                        ty = sA.y + sA.ry * fanLat + sA.uy * (fanUp + 1.0f),
                                        tz = sA.z + sA.rz * fanLat + sA.uz * (fanUp + 1.0f),
                                        rx = sA.rx, ry = sA.ry, rz = sA.rz, ux = sA.ux, uy = sA.uy, uz = sA.uz, fx = sA.tx, fy = sA.ty, fz = sA.tz
                                    ), 0xFF334155.toInt()))
                                }
                            }
                            tunnelLightPositions.add(floatArrayOf(sA.x + sA.ux * (rioSpringY + rioArchH * 0.85f), sA.y + sA.uy * (rioSpringY + rioArchH * 0.85f), sA.z + sA.uz * (rioSpringY + rioArchH * 0.85f)))
                        }
                    }
                }
                if (tunI.isNotEmpty()) {
                    chunkStruct.add(MeshData(tunV.toFloatArray(), tunI.toIntArray(), hasVertexColors = true))
                }
            }

            // Viaduct piers & roadside streetlamps inside chunk
            val isDarkTheme = spec.theme == TrackTheme.CYBERPUNK || spec.theme == TrackTheme.NEON
            val streetLampArgb = if (isDarkTheme) spec.accentLightHex else 0xFFFFF6D6.toInt()
            for (k in 0 until segs) {
                val idx = (i0 + k) % n
                val s = samples[idx]
                val yaw = atan2(s.tx, s.tz)
                val prog = idx.toFloat() / max(1, n - 1)
                if (k % 6 == 0 && spec.viaductZones.isNotEmpty() && TrackMath.isProgressInZones(prog, spec.viaductZones) && s.y >= 1.5f) {
                    val inJumpVoid = spec.jumpZones.isNotEmpty() && TrackMath.isProgressInZones(prog, spec.jumpZones)
                    val h = s.y + 5.5f
                    if (spec.theme == TrackTheme.FARM) {
                        if (inJumpVoid) continue
                        val timberDark = 0xFF5C3A21.toInt()
                        val timberMid = 0xFF7B4F2C.toInt()
                        val capW = track.roadWidth + 4.0f
                        // Underside timber deck girders & crosshead cap beam spanning cleanly above the lower road
                        chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(capW, 1.35f, 2.2f), tx = s.x, ty = s.y - 0.85f, tz = s.z, ry = yaw), timberDark))
                        val nearJumpVoid = spec.jumpZones.isNotEmpty() && (-3..3).any { d ->
                            val np = ((idx + d + n) % n).toFloat() / max(1, n - 1)
                            TrackMath.isProgressInZones(np, spec.jumpZones)
                        }
                        if (!nearJumpVoid) {
                            for (gLat in floatArrayOf(-halfW * 0.72f, 0f, halfW * 0.72f)) {
                                chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.95f, 0.95f, 16.0f), tx = s.x + s.rx * gLat, ty = s.y - 0.55f, tz = s.z + s.rz * gLat, ry = yaw), timberMid))
                            }
                        }
                        // Only anchor vertical timber trestle legs when safely clear of the lower crossing road!
                        for (side in floatArrayOf(-1f, 1f)) {
                            val colLat = (halfW + 1.1f) * side
                            val px = s.x + s.rx * colLat
                            val pz = s.z + s.rz * colLat
                            var hitsLowerRoad = false
                            for (j in samples.indices step 3) {
                                if (abs(j - idx) < 28) continue
                                val other = samples[j]
                                if (abs(other.y - s.y) < 3.5f) continue
                                val dx = px - other.x; val dz = pz - other.z
                                if (dx * dx + dz * dz < (halfW + 3.8f) * (halfW + 3.8f)) {
                                    hitsLowerRoad = true; break
                                }
                            }
                            if (!hitsLowerRoad) {
                                chunkStruct.add(
                                    MeshBuilder.colorize(
                                        MeshBuilder.transformMesh(
                                            MeshBuilder.createBox(1.15f, h, 1.15f),
                                            tx = px, ty = s.y - h * 0.5f - 1.1f, tz = pz, ry = yaw
                                        ),
                                        timberDark
                                    )
                                )
                                // Angled timber knee brace supporting the bridge cap beam
                                chunkStruct.add(
                                    MeshBuilder.colorize(
                                        MeshBuilder.transformMesh(
                                            MeshBuilder.createBox(0.55f, 4.6f, 0.55f),
                                            tx = px - s.rx * side * 1.4f, ty = s.y - 2.6f, tz = pz - s.rz * side * 1.4f,
                                            ry = yaw, rz = side * -0.58f
                                        ),
                                        timberMid
                                    )
                                )
                            }
                        }
                    } else {
                        val pierCol = if (isDarkTheme) 0xFF1E293B.toInt() else 0xFF475569.toInt()
                        val capW = track.roadWidth + 3.2f
                        // Crosshead cap-beam + girder deck underside
                        chunkStruct.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(capW, 1.85f, 3.2f), tx = s.x, ty = s.y - 1.05f, tz = s.z, ry = yaw), pierCol))
                        // Twin tapered structural columns anchored solidly down into the city/valley
                        for (side in floatArrayOf(-1f, 1f)) {
                            val colLat = halfW * 0.62f * side
                            chunkStruct.add(
                                MeshBuilder.colorize(
                                    MeshBuilder.transformMesh(
                                        MeshBuilder.createTaperedBox(2.0f, h, 2.2f, 0.85f, 0.85f),
                                        tx = s.x + s.rx * colLat, ty = s.y - h * 0.5f - 1.4f, tz = s.z + s.rz * colLat, ry = yaw
                                    ),
                                    pierCol
                                )
                            )
                        }
                        if (isDarkTheme) {
                            chunkEmissive.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(capW + 0.4f, 0.35f, 3.5f), tx = s.x, ty = s.y - 1.9f, tz = s.z, ry = yaw), spec.accentLightHex))
                        }
                    }
                }
                val inTun = spec.tunnelZones.isNotEmpty() && TrackMath.isProgressInZones(prog, spec.tunnelZones)
                val skipFarmLamp = spec.theme == TrackTheme.FARM && (idx % 24 != 0 || (spec.jumpZones.isNotEmpty() && TrackMath.isProgressInZones(prog, spec.jumpZones)))
                if (idx % 6 == 0 && !s.inLoop && !inTun && !skipFarmLamp) {
                    val side = if ((idx / 6) % 2 == 0) 1f else -1f
                    val poleDist = halfW + 4.35f
                    val px = s.x + s.rx * side * poleDist
                    val py = s.y + s.ry * side * poleDist
                    val pz = s.z + s.rz * side * poleDist
                    val poleH = 6.8f
                    chunkStruct.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createCylinder(0.11f, 0.16f, poleH, 6),
                                tx = px, ty = py + poleH * 0.5f, tz = pz
                            ),
                            0xFF334155.toInt()
                        )
                    )
                    val armReach = 1.75f
                    val armMidX = px - s.rx * side * (armReach * 0.5f)
                    val armMidZ = pz - s.rz * side * (armReach * 0.5f)
                    chunkStruct.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(armReach, 0.14f, 0.14f),
                                tx = armMidX, ty = py + poleH - 0.1f, tz = armMidZ, ry = yaw
                            ),
                            0xFF334155.toInt()
                        )
                    )
                    val headX = px - s.rx * side * armReach
                    val headZ = pz - s.rz * side * armReach
                    chunkStruct.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(0.85f, 0.16f, 0.42f),
                                tx = headX, ty = py + poleH - 0.12f, tz = headZ, ry = yaw
                            ),
                            0xFF1E293B.toInt()
                        )
                    )
                    chunkEmissive.add(
                        MeshBuilder.colorize(
                            MeshBuilder.transformMesh(
                                MeshBuilder.createBox(0.76f, 0.08f, 0.34f),
                                tx = headX, ty = py + poleH - 0.22f, tz = headZ, ry = yaw
                            ),
                            streetLampArgb
                        )
                    )
                    streetLightPositions.add(floatArrayOf(headX, py + poleH - 0.45f, headZ))
                }
            }

            // Dynamic destructible roadside obstacles are stored in obstacleDraws below (not baked statically)

            val cx = (minX + maxX) * 0.5f; val cy = (minY + maxY) * 0.5f; val cz = (minZ + maxZ) * 0.5f
            val rad = (sqrt((maxX - cx) * (maxX - cx) + (maxY - cy) * (maxY - cy) + (maxZ - cz) * (maxZ - cz)) + 25f)
            val gravelMesh = if (gravelRoadI.isNotEmpty()) Mesh(roadV.toFloatArray(), gravelRoadI.toIntArray(), hasVertexColors = false) else null
            val mudMesh = if (mudRoadI.isNotEmpty()) Mesh(roadV.toFloatArray(), mudRoadI.toIntArray(), hasVertexColors = false) else null
            val bridgeMesh = if (bridgeRoadI.isNotEmpty()) Mesh(roadV.toFloatArray(), bridgeRoadI.toIntArray(), hasVertexColors = false) else null
            val hazardMesh = if (hazI.isNotEmpty()) Mesh(hazV.toFloatArray(), hazI.toIntArray(), hasVertexColors = false) else null
            roadChunks.add(
                RoadRibbonChunk(
                    cx, cy, cz, rad,
                    Mesh(roadV.toFloatArray(), roadI.toIntArray(), hasVertexColors = false),
                    Mesh(lcV.toFloatArray(), lcI.toIntArray(), hasVertexColors = false),
                    Mesh(rcV.toFloatArray(), rcI.toIntArray(), hasVertexColors = false),
                    Mesh(shV.toFloatArray(), shI.toIntArray(), hasVertexColors = true),
                    if (chunkStruct.isNotEmpty()) MeshBuilder.merge(chunkStruct, forceColors = true).toMesh() else null,
                    if (chunkEmissive.isNotEmpty()) MeshBuilder.merge(chunkEmissive, forceColors = true).toMesh() else null,
                    gravelMesh,
                    mudMesh,
                    hazardMesh,
                    bridgeMesh
                )
            )
            i0 += segs
        }

        // Start/Finish Gantries + Chevron Signs + Boost Arrows
        val gantryCheckerMatrices = mutableListOf<FloatArray>()
        val countdownLightPositions = mutableListOf<FloatArray>()
        val archStruct = mutableListOf<MeshData>()
        val archIndices = if (isOpen) listOf(TrackMath.getP2PStartArchIdx(n), TrackMath.getP2PFinishArchIdx(n)) else listOf(0)
        for ((aOrder, aIdx) in archIndices.withIndex()) {
            val s = samples[aIdx.coerceIn(0, n - 1)]
            val yaw = atan2(s.tx, s.tz)
            val pillarSpan = halfW + 5.20f
            for (side in floatArrayOf(-1f, 1f)) {
                archStruct.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.48f, 0.58f, 9.2f, 10), tx = s.x + s.rx * side * pillarSpan, ty = s.y + 4.5f, tz = s.z + s.rz * side * pillarSpan), 0xFF334155.toInt()))
            }
            archStruct.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(track.roadWidth + 11.8f, 0.9f, 1.35f), tx = s.x, ty = s.y + 8.9f, tz = s.z, ry = yaw), 0xFF0F172A.toInt()))
            val mBanner = FloatArray(16)
            Matrix.setIdentityM(mBanner, 0)
            Matrix.translateM(mBanner, 0, s.x, s.y + 8.9f, s.z)
            Matrix.rotateM(mBanner, 0, yaw * 57.29578f, 0f, 1f, 0f)
            Matrix.translateM(mBanner, 0, 0f, 0f, -0.72f)
            gantryCheckerMatrices.add(mBanner)
            if (aOrder == 0) {
                for (bx in floatArrayOf(-2.0f, 0f, 2.0f)) {
                    countdownLightPositions.add(floatArrayOf(s.x + s.rx * bx - s.tx * 0.72f, s.y + 7.8f, s.z + s.rz * bx - s.tz * 0.72f))
                }
            }
        }
        val obstacleDraws = ArrayList<ObstacleDrawEntry>(track.roadsideObstacles.size)
        for ((obsIdx, obs) in track.roadsideObstacles.withIndex()) {
            val m = FloatArray(16)
            Matrix.setIdentityM(m, 0)
            var capMat: FloatArray? = null
            when (obs.kind) {
                RoadsideObstacleKind.ROCK -> {
                    val s = obs.radius * 1.12f
                    Matrix.translateM(m, 0, obs.x, obs.y + obs.radius * 0.5f, obs.z)
                    Matrix.rotateM(m, 0, obs.rotY * 57.29578f, 0f, 1f, 0f)
                    Matrix.scaleM(m, 0, s, s * 0.85f, s)
                }
                RoadsideObstacleKind.BARRIER -> {
                    Matrix.translateM(m, 0, obs.x, obs.y + 0.45f, obs.z)
                    Matrix.rotateM(m, 0, obs.rotY * 57.29578f, 0f, 1f, 0f)
                }
                RoadsideObstacleKind.PILLAR -> {
                    Matrix.translateM(m, 0, obs.x, obs.y + 2.4f, obs.z)
                    val cm = FloatArray(16)
                    Matrix.setIdentityM(cm, 0)
                    Matrix.translateM(cm, 0, obs.x, obs.y + 4.7f, obs.z)
                    Matrix.rotateM(cm, 0, obs.rotY * 57.29578f, 0f, 1f, 0f)
                    capMat = cm
                }
            }
            obstacleDraws.add(ObstacleDrawEntry(obsIdx, obs.x, obs.y, obs.z, obs.rotY, obs.radius, obs.kind, m, capMat, spec.accentLightHex))
        }
        val chevL = mutableListOf<FloatArray>()
        val chevR = mutableListOf<FloatArray>()
        val chevronDraws = ArrayList<ChevronDrawEntry>(track.curveSigns.size)
        for ((csIdx, cs) in track.curveSigns.withIndex()) {
            val postMat = FloatArray(16)
            Matrix.setIdentityM(postMat, 0)
            Matrix.translateM(postMat, 0, cs.x, cs.y + 1.1f, cs.z)
            val signMat = FloatArray(16)
            Matrix.setIdentityM(signMat, 0)
            Matrix.translateM(signMat, 0, cs.x, cs.y + 2.45f, cs.z)
            Matrix.rotateM(signMat, 0, cs.rotY * 57.29578f, 0f, 1f, 0f)
            if (cs.turnDir < 0) chevL.add(signMat) else chevR.add(signMat)
            chevronDraws.add(ChevronDrawEntry(csIdx, cs.x, cs.y, cs.z, cs.turnDir, signMat, postMat))
        }
        val sceneryChunks = TrackLandmarks.buildChunkedScenery(spec, track).toMutableList()
        if (archStruct.isNotEmpty()) {
            val s0 = samples[0]
            sceneryChunks.add(
                SceneryChunkData(s0.x, s0.y, s0.z, 9999f, MeshBuilder.merge(archStruct, forceColors = true).toMesh(), null, null, null)
            )
        }

        val billboardMatrices = mutableListOf<FloatArray>()
        if (spec.theme == TrackTheme.CYBERPUNK || spec.theme == TrackTheme.NEON) {
            val isShanghai = spec.theme == TrackTheme.CYBERPUNK
            val stepSize = if (isShanghai) 14 else 22
            for (i in 0 until n step stepSize) {
                val s = samples[i]
                if (s.inLoop) continue
                val sides = if (isShanghai) floatArrayOf(-1f, 1f) else floatArrayOf(1f)
                for (side in sides) {
                    val bm = FloatArray(16)
                    Matrix.setIdentityM(bm, 0)
                    val offset = halfW + if (isShanghai) 14.5f else 11.5f
                    val lift = if (isShanghai) 16f + ((i / stepSize) % 3) * 9f else 12f
                    Matrix.translateM(bm, 0, s.x + s.rx * side * offset, s.y + lift, s.z + s.rz * side * offset)
                    Matrix.rotateM(bm, 0, (atan2(-s.rx * side, -s.rz * side)) * 57.29578f, 0f, 1f, 0f)
                    if (isShanghai) Matrix.scaleM(bm, 0, 1.55f, 1.55f, 1f)
                    billboardMatrices.add(bm)
                }
            }
        }

        val arrowMats = track.boostArrows.map { a ->
            val m = FloatArray(16)
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, a.x, a.y + 0.11f, a.z)
            Matrix.rotateM(m, 0, a.rotY * 57.29578f, 0f, 1f, 0f)
            val pitchDeg = -asin(a.ty.coerceIn(-0.85f, 0.85f)) * 57.29578f
            Matrix.rotateM(m, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.scaleM(m, 0, a.widthScale * 1.15f, 1f, 1.38f)
            m
        }

        val (terrainPatches, waterPatches) = TrackLandmarks.buildTerrainPatches(spec, track)

        // Smooth degradê surface transition strips straddling dirt <-> gravel/mud/wooden-bridge seams!
        val transitionStrips = mutableListOf<SurfaceTransitionStrip>()
        if (spec.theme == TrackTheme.FARM) {
            fun addTransitionZoneSet(zones: List<TrackZoneRange>, kind: Int, spanSegs: Int) {
                for (z in zones) {
                    val startIdx = (z.start * max(1, n - 1)).toInt().coerceIn(0, n - 1)
                    val endIdx = (z.end * max(1, n - 1)).toInt().coerceIn(0, n - 1)
                    // Fade IN (outside startIdx -> entering startIdx) and Fade OUT (leaving endIdx -> dirt)
                    val boundaries = listOf(
                        Triple(startIdx - spanSegs, startIdx, true),
                        Triple(endIdx, endIdx + spanSegs, false)
                    )
                    for ((rawA, rawB, entering) in boundaries) {
                        val count = (rawB - rawA).coerceAtLeast(1)
                        val vArr = ArrayList<Float>((count + 1) * 2 * 8)
                        val iArr = ArrayList<Int>(count * 6)
                        var sumX = 0f; var sumY = 0f; var sumZ = 0f
                        for (t in 0..count) {
                            val idx = (rawA + t + n * 4) % n
                            val s = samples[idx]
                            val frac = t.toFloat() / count
                            // v = 0 is opaque special surface; v = 1 is transparent dirt edge
                            val vCoord = if (entering) (1f - frac) else frac
                            val lift = 0.036f * s.uy
                            vArr.addAll(listOf(s.x - s.rx * halfW, s.y - s.ry * halfW + lift, s.z - s.rz * halfW, s.ux, s.uy, s.uz, 0f, vCoord))
                            vArr.addAll(listOf(s.x + s.rx * halfW, s.y + s.ry * halfW + lift, s.z + s.rz * halfW, s.ux, s.uy, s.uz, 1f, vCoord))
                            sumX += s.x; sumY += s.y; sumZ += s.z
                        }
                        for (t in 0 until count) {
                            val a = t * 2; val b = a + 1; val c = a + 2; val d = a + 3
                            iArr.addAll(listOf(a, c, d, a, d, b))
                        }
                        val inv = 1f / (count + 1)
                        transitionStrips.add(
                            SurfaceTransitionStrip(
                                sumX * inv, sumY * inv, sumZ * inv, 48f, kind,
                                Mesh(vArr.toFloatArray(), iArr.toIntArray(), hasVertexColors = false)
                            )
                        )
                    }
                }
            }
            addTransitionZoneSet(spec.gravelZones, kind = 0, spanSegs = 4)
            addTransitionZoneSet(spec.mudZones, kind = 1, spanSegs = 4)
            addTransitionZoneSet(spec.viaductZones, kind = 2, spanSegs = 3)
        }

        return BuiltTrackMeshes(
            trackSpec = spec,
            roadChunks = roadChunks,
            terrainPatches = terrainPatches,
            waterPatches = waterPatches,
            sceneryChunks = sceneryChunks,
            chevronLeftMatrices = chevL,
            chevronRightMatrices = chevR,
            boostArrowMatrices = arrowMats,
            gantryCheckerMatrices = gantryCheckerMatrices,
            countdownLightPositions = countdownLightPositions,
            billboardMatrices = billboardMatrices,
            tunnelLightPositions = tunnelLightPositions,
            streetLightPositions = streetLightPositions,
            obstacleDraws = obstacleDraws,
            chevronDraws = chevronDraws,
            rioGantrySignMatrices = rioGantrySignMatrices,
            surfaceTransitionStrips = transitionStrips
        )
    }

    fun drawSky(
        skyShader: ShaderProgram,
        viewProj: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        topColor: Int, horizonColor: Int,
        sunDirX: Float, sunDirY: Float, sunDirZ: Float,
        sunColor: Int, sunIntensity: Float, nightFactor: Float,
        unlitShader: ShaderProgram? = null,
        showLowPolyClouds: Boolean = false,
        showRioHorizon: Boolean = false,
        horizonTheme: TrackTheme = TrackTheme.RIO_COAST
    ) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        skyShader.use()
        Matrix.setIdentityM(scratchModel, 0)
        Matrix.translateM(scratchModel, 0, camX, camY, camZ)
        Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, scratchModel, 0)
        skyShader.setMat4("uMvpMatrix", scratchMvp)
        skyShader.setVec3Color("uSkyTopColor", topColor)
        skyShader.setVec3Color("uSkyHorizonColor", horizonColor)
        skyShader.setVec3("uSunDir", sunDirX, sunDirY, sunDirZ)
        skyShader.setVec3Color("uSunColor", sunColor)
        skyShader.setFloat("uSunIntensity", sunIntensity)
        skyShader.setFloat("uNightFactor", nightFactor)
        skyDomeMesh.draw()
        // Crisp 3D faceted low-poly clouds: bright white on Rio daylight, warm peach/salmon/gold at sunset on Fazenda Aurora GP!
        if (showLowPolyClouds && unlitShader != null && (showRioHorizon && nightFactor < 0.25f && sunDirY > 0.35f || !showRioHorizon)) {
            unlitShader.use()
            unlitShader.setMat4("uMvpMatrix", scratchMvp)
            unlitShader.setInt("uUseTexture", 0)
            unlitShader.setInt("uUseVertexColor", 1)
            unlitShader.setVec2("uUvScale", 1f, 1f)
            if (showRioHorizon) {
                unlitShader.setVec4("uColor", 1f, 1f, 1f, 0.98f)
            } else {
                // Blend warm sunset clouds (peachy-coral/gold) smoothly into dim slate-indigo night clouds
                val nf = nightFactor.coerceIn(0f, 1f)
                val cr = 1.00f * (1f - nf) + 0.16f * nf
                val cg = 0.72f * (1f - nf) + 0.20f * nf
                val cb = 0.56f * (1f - nf) + 0.32f * nf
                val ca = 0.92f * (1f - nf) + 0.42f * nf
                unlitShader.setVec4("uColor", cr, cg, cb, ca)
            }
            lowPolyCloudRingMesh.draw()
        }
        // Closed 360° camera-centered far-horizon panorama unique to each track theme (Rio/Farm untouched)
        val activeHorizon = if (showRioHorizon) rioHorizonMesh else getOrBuildHorizonMesh(horizonTheme)
        if (activeHorizon != null && unlitShader != null) {
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glDepthMask(true)
            unlitShader.use()
            unlitShader.setMat4("uMvpMatrix", scratchMvp)
            unlitShader.setInt("uUseTexture", 0)
            unlitShader.setInt("uUseVertexColor", 1)
            unlitShader.setVec2("uUvScale", 1f, 1f)
            val tint = when {
                showRioHorizon -> if (nightFactor > 0.4f) 0.42f else 1f
                nightFactor > 0.4f -> 0.58f
                else -> 1f
            }
            unlitShader.setVec4("uColor", tint, tint, (tint + (if (nightFactor > 0.4f) 0.12f else 0f)).coerceAtMost(1f), 1f)
            activeHorizon.draw()
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        }
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    fun drawStudioGarage(
        lit: ShaderProgram,
        viewProj: FloatArray,
        turntableRad: Float,
        accentHex: Int,
        doorOpenRatio: Float = 0f
    ) {
        lit.use()
        val id = scratchId
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        // Textured epoxy tile floor
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.workshopFloorTexId)
        drawLit(
            lit, studioFloorMesh, id, viewProj,
            useTexture = true, useVertexColor = false,
            uvScaleX = 7f, uvScaleY = 7f,
            roughness = 0.20f, metalness = 0.34f
        )

        // Textured upper architectural steel wall panels
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.workshopWallTexId)
        drawLit(
            lit, studioWallsMesh, id, viewProj,
            useTexture = true, useVertexColor = false,
            uvScaleX = 6f, uvScaleY = 1.5f,
            roughness = 0.66f, metalness = 0.25f
        )

        // Framed motorsport workshop signage
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.workshopBannerTexId)
        drawLit(
            lit, studioBannerMesh, id, viewProj,
            useTexture = true, useVertexColor = false,
            roughness = 0.38f, metalness = 0.15f,
            emissiveX = 0.04f, emissiveY = 0.04f, emissiveZ = 0.05f
        )

        // Matte structural props, lifts, benches, tool chests & tire racks
        drawLit(lit, studioGarageMesh, id, viewProj, roughness = 0.64f, metalness = 0.22f)

        // Calm diffused studio softboxes & diagnostic screen (no blown-out glare)
        drawLit(
            lit, studioLightsMesh, id, viewProj,
            emissiveX = 0.50f, emissiveY = 0.53f, emissiveZ = 0.58f,
            roughness = 0.25f, metalness = 0.05f
        )

        // Rolling corrugated steel garage door (lifts up cleanly during car transitions)
        val doorMat = scratchPedMat
        Matrix.setIdentityM(doorMat, 0)
        Matrix.translateM(doorMat, 0, 0f, doorOpenRatio.coerceIn(0f, 1f) * 4.55f, 0f)
        drawLit(lit, studioDoorMesh, doorMat, viewProj, roughness = 0.50f, metalness = 0.58f)

        // Rotating turntable collar + brushed deck top + subtle recessed LED accent ring
        val ped = scratchPedMat
        Matrix.setIdentityM(ped, 0)
        Matrix.rotateM(ped, 0, turntableRad * 57.29578f, 0f, 1f, 0f)
        drawLit(lit, studioPedestalMesh, ped, viewProj, roughness = 0.32f, metalness = 0.62f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.turntableDeckTexId)
        drawLit(
            lit, studioPedestalTopMesh, ped, viewProj,
            useTexture = true, useVertexColor = false,
            roughness = 0.30f, metalness = 0.45f
        )
        val r = ((accentHex ushr 16) and 0xFF) / 255f
        val g = ((accentHex ushr 8) and 0xFF) / 255f
        val b = (accentHex and 0xFF) / 255f
        drawLit(
            lit, studioPedestalGlowMesh, ped, viewProj,
            useVertexColor = false, baseR = r, baseG = g, baseB = b,
            emissiveX = r * 0.72f, emissiveY = g * 0.72f, emissiveZ = b * 0.72f
        )
    }

    private fun isVisible(
        cx: Float, cy: Float, cz: Float, rad: Float,
        camX: Float, camY: Float, camZ: Float,
        fwdX: Float, fwdY: Float, fwdZ: Float,
        maxDist: Float
    ): Boolean {
        val dx = cx - camX; val dy = cy - camY; val dz = cz - camZ
        val maxR = maxDist + rad
        val d2 = dx * dx + dy * dy + dz * dz
        if (d2 > maxR * maxR) return false
        val along = dx * fwdX + dy * fwdY + dz * fwdZ
        return along >= -rad * 1.35f
    }

    fun drawTrack(
        lit: ShaderProgram,
        unlit: ShaderProgram,
        meshes: BuiltTrackMeshes,
        viewProj: FloatArray,
        countdownStep: Int,
        countdownLabel: String,
        raceTime: Float,
        camX: Float = 0f, camY: Float = 0f, camZ: Float = 0f,
        fwdX: Float = 0f, fwdY: Float = 0f, fwdZ: Float = 1f,
        maxDrawDist: Float = 360f,
        hasCamFilter: Boolean = false,
        brokenObstacles: Set<Int> = emptySet(),
        brokenSigns: Set<Int> = emptySet(),
        knockedProps: List<KnockedPropState> = emptyList()
    ) {
        val id = scratchId
        lit.use()

        // 1. Culled Local Terrain & Coastal Water Patches
        for (tp in meshes.terrainPatches) {
            if (!hasCamFilter || isVisible(tp.cx, tp.cy, tp.cz, tp.radius, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) {
                drawLit(lit, tp.mesh, id, viewProj, roughness = 0.90f, metalness = 0.04f)
            }
        }
        val isRio = meshes.trackSpec.theme == TrackTheme.RIO_COAST
        for (wp in meshes.waterPatches) {
            if (!hasCamFilter || isVisible(wp.cx, wp.cy, wp.cz, wp.radius, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) {
                if (isRio) {
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rioOceanTexId)
                    drawLit(lit, wp.mesh, id, viewProj, useTexture = true, useVertexColor = false, uvScaleX = 3f, uvScaleY = 3f, roughness = 0.24f, metalness = 0.22f)
                } else {
                    drawLit(lit, wp.mesh, id, viewProj, roughness = 0.06f, metalness = 0.85f)
                }
            }
        }

        // 2. Distance- & Frustum-Culled RoadChunks (Road + Curbs + Shoulders + Barriers/Tunnels)
        val roadTint = meshes.trackSpec.roadHex
        val rr = (((roadTint ushr 16) and 0xFF) / 255f * 2.2f).coerceIn(0.45f, 1.15f)
        val rg = (((roadTint ushr 8) and 0xFF) / 255f * 2.2f).coerceIn(0.45f, 1.15f)
        val rb = ((roadTint and 0xFF) / 255f * 2.2f).coerceIn(0.45f, 1.15f)

        val isFarm = meshes.trackSpec.theme == TrackTheme.FARM
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        for (rc in meshes.roadChunks) {
            if (hasCamFilter && !isVisible(rc.cx, rc.cy, rc.cz, rc.radius, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) continue

            GLES30.glBindTexture(
                GLES30.GL_TEXTURE_2D,
                when {
                    isFarm -> textures.dirtRoadTexId
                    isRio -> textures.rioAsphaltTexId
                    else -> textures.asphaltTexId
                }
            )
            drawLit(
                lit, rc.roadMesh, id, viewProj,
                useTexture = true, useVertexColor = false,
                baseR = if (isFarm || isRio) 1f else rr, baseG = if (isFarm || isRio) 1f else rg, baseB = if (isFarm || isRio) 1f else rb,
                roughness = if (isFarm) 0.94f else if (isRio) 0.88f else 0.86f,
                metalness = if (isFarm) 0.02f else if (isRio) 0.02f else 0.03f
            )

            rc.gravelRoadMesh?.let { gm ->
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.gravelRoadTexId)
                drawLit(lit, gm, id, viewProj, useTexture = true, useVertexColor = false, roughness = 0.88f, metalness = 0.06f)
            }
            rc.mudRoadMesh?.let { mm ->
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.mudPuddleTexId)
                drawLit(lit, mm, id, viewProj, useTexture = true, useVertexColor = false, roughness = 0.08f, metalness = 0.72f)
            }
            rc.bridgeRoadMesh?.let { bm ->
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.woodBridgeTexId)
                drawLit(lit, bm, id, viewProj, useTexture = true, useVertexColor = false, roughness = 0.82f, metalness = 0.06f)
            }

            if (!isFarm) {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.curbTexId)
                drawLit(lit, rc.leftCurbMesh, id, viewProj, useTexture = true, useVertexColor = false, roughness = 0.78f, metalness = 0.03f)
                drawLit(lit, rc.rightCurbMesh, id, viewProj, useTexture = true, useVertexColor = false, roughness = 0.78f, metalness = 0.03f)
            }

            drawLit(lit, rc.shoulderMesh, id, viewProj, roughness = 0.85f, metalness = 0.04f)
            rc.structureMesh?.let { drawLit(lit, it, id, viewProj, roughness = if (isRio) 0.72f else 0.56f, metalness = if (isRio) 0.08f else 0.25f) }
            rc.tunnelHazardMesh?.let { hm ->
                GLES30.glDisable(GLES30.GL_CULL_FACE)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.tunnelHazardTexId)
                drawLit(lit, hm, id, viewProj, useTexture = true, useVertexColor = false, roughness = 0.42f, metalness = 0.12f, emissiveX = 0.08f, emissiveY = 0.07f, emissiveZ = 0.01f)
                GLES30.glEnable(GLES30.GL_CULL_FACE)
            }
            rc.emissiveMesh?.let { drawLit(lit, it, id, viewProj, emissiveX = if (isRio) 0.78f else 0.45f, emissiveY = if (isRio) 0.78f else 0.45f, emissiveZ = if (isRio) 0.72f else 0.52f) }
        }

        // 2b. Alpha-blended degradê surface transitions (dirt <-> gravel/mud/wooden bridge)
        if (meshes.surfaceTransitionStrips.isNotEmpty()) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            for (ts in meshes.surfaceTransitionStrips) {
                if (hasCamFilter && !isVisible(ts.cx, ts.cy, ts.cz, ts.radius, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) continue
                val texId = when (ts.kind) {
                    0 -> textures.gravelFadeTexId
                    1 -> textures.mudFadeTexId
                    else -> textures.woodBridgeFadeTexId
                }
                val rough = if (ts.kind == 1) 0.14f else 0.86f
                val metal = if (ts.kind == 1) 0.65f else 0.05f
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
                drawLit(lit, ts.mesh, id, viewProj, useTexture = true, useVertexColor = false, roughness = rough, metalness = metal)
            }
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        // 3. Culled Scenery & Hero Landmark Chunks
        for (sc in meshes.sceneryChunks) {
            if (hasCamFilter && sc.radius < 2000f && !isVisible(sc.cx, sc.cy, sc.cz, sc.radius, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) continue
            sc.structMesh?.let { drawLit(lit, it, id, viewProj, roughness = if (isRio) 0.78f else 0.62f, metalness = if (isRio) 0.05f else 0.18f) }
            sc.emissiveMesh?.let { drawLit(lit, it, id, viewProj, emissiveX = 0.95f, emissiveY = 0.88f, emissiveZ = 1.0f) }
            sc.buildingMesh?.let { bm ->
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (isRio) textures.rioBuildingFacadeTexId else textures.buildingFacadeTexId)
                drawLit(
                    lit, bm, id, viewProj,
                    useTexture = true, useVertexColor = false,
                    uvScaleX = if (isRio) 1f else 2f, uvScaleY = if (isRio) 1.5f else 3f,
                    roughness = if (isRio) 0.62f else 0.28f, metalness = if (isRio) 0.12f else 0.50f
                )
            }
            sc.copacabanaMesh?.let { cm ->
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.copacabanaTexId)
                drawLit(lit, cm, id, viewProj, useTexture = true, useVertexColor = false, uvScaleX = 1f, uvScaleY = 1f, roughness = 0.78f, metalness = 0.03f)
            }
            sc.oceanMesh?.let { om ->
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rioOceanTexId)
                drawLit(lit, om, id, viewProj, useTexture = true, useVertexColor = false, uvScaleX = 1f, uvScaleY = 1f, roughness = 0.24f, metalness = 0.16f)
            }
        }

        // 4. Signs, Checker Banners & Boost Arrows (culled to maxDrawDist)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.checkerTexId)
        for (bm in meshes.gantryCheckerMatrices) {
            drawLit(lit, checkerBannerMesh, bm, viewProj, useTexture = true, useVertexColor = false, roughness = 0.4f)
        }
        if (meshes.rioGantrySignMatrices.isNotEmpty()) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rioGantrySignTexId)
            for (gm in meshes.rioGantrySignMatrices) {
                if (!hasCamFilter || isVisible(gm[12], gm[13], gm[14], 28f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) {
                    drawLit(lit, rioGantrySignMesh, gm, viewProj, useTexture = true, useVertexColor = false, roughness = 0.35f, metalness = 0.05f, emissiveX = 0.14f, emissiveY = 0.16f, emissiveZ = 0.14f)
                }
            }
        }

        if (meshes.billboardMatrices.isNotEmpty()) {
            scratchBbTexIds[0] = textures.cyberBillboardTexId
            scratchBbTexIds[1] = textures.cyberBillboardAlt1TexId
            scratchBbTexIds[2] = textures.cyberBillboardAlt2TexId
            for (idx in 0 until meshes.billboardMatrices.size) {
                val bm = meshes.billboardMatrices[idx]
                if (!hasCamFilter || isVisible(bm[12], bm[13], bm[14], 24f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, scratchBbTexIds[idx % 3])
                    drawLit(lit, billboardPlaneMesh, bm, viewProj, useTexture = true, useVertexColor = false, emissiveX = 0.55f, emissiveY = 0.58f, emissiveZ = 0.72f)
                }
            }
        }

        // Dynamic intact roadside obstacles (poles, barriers, small rocks)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        for (od in meshes.obstacleDraws) {
            if (od.index in brokenObstacles) continue
            if (hasCamFilter && !isVisible(od.x, od.y, od.z, 10f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) continue
            when (od.kind) {
                RoadsideObstacleKind.ROCK -> drawLit(lit, rockObsMesh, od.matrix, viewProj, roughness = 0.88f, metalness = 0.04f)
                RoadsideObstacleKind.BARRIER -> drawLit(lit, barrierObsMesh, od.matrix, viewProj, roughness = 0.62f, metalness = 0.12f)
                RoadsideObstacleKind.PILLAR -> {
                    drawLit(lit, poleObsMesh, od.matrix, viewProj, roughness = 0.45f, metalness = 0.55f)
                    od.capMatrix?.let { cm ->
                        val ar = ((od.accentHex ushr 16) and 0xFF) / 255f
                        val ag = ((od.accentHex ushr 8) and 0xFF) / 255f
                        val ab = (od.accentHex and 0xFF) / 255f
                        drawLit(
                            lit, poleCapMesh, cm, viewProj,
                            useVertexColor = false, baseR = ar, baseG = ag, baseB = ab,
                            emissiveX = ar * 0.65f, emissiveY = ag * 0.65f, emissiveZ = ab * 0.65f
                        )
                    }
                }
            }
        }

        // Dynamic intact chevron curve signs & posts
        for (cd in meshes.chevronDraws) {
            if (cd.index in brokenSigns) continue
            if (hasCamFilter && !isVisible(cd.x, cd.y, cd.z, 8f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) continue
            drawLit(lit, signPostMesh, cd.postMatrix, viewProj, roughness = 0.52f, metalness = 0.45f)
        }
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.chevronLeftTexId)
        for (cd in meshes.chevronDraws) {
            if (cd.turnDir >= 0 || cd.index in brokenSigns) continue
            if (!hasCamFilter || isVisible(cd.x, cd.y, cd.z, 8f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) {
                drawLit(lit, chevronSignMesh, cd.signMatrix, viewProj, useTexture = true, useVertexColor = false, emissiveX = 0.38f, emissiveY = 0.35f, emissiveZ = 0.10f)
            }
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.chevronRightTexId)
        for (cd in meshes.chevronDraws) {
            if (cd.turnDir < 0 || cd.index in brokenSigns) continue
            if (!hasCamFilter || isVisible(cd.x, cd.y, cd.z, 8f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) {
                drawLit(lit, chevronSignMesh, cd.signMatrix, viewProj, useTexture = true, useVertexColor = false, emissiveX = 0.38f, emissiveY = 0.35f, emissiveZ = 0.10f)
            }
        }

        // Tumbling knocked-down props (signs, poles, barriers, small rocks)
        if (knockedProps.isNotEmpty()) {
            val km = scratchModel
            for (kp in knockedProps) {
                if (hasCamFilter && !isVisible(kp.x, kp.y, kp.z, 10f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) continue
                Matrix.setIdentityM(km, 0)
                Matrix.translateM(km, 0, kp.x, kp.y, kp.z)
                Matrix.rotateM(km, 0, kp.rotY * 57.29578f, 0f, 1f, 0f)
                Matrix.rotateM(km, 0, kp.rotX * 57.29578f, 1f, 0f, 0f)
                Matrix.rotateM(km, 0, kp.rotZ * 57.29578f, 0f, 0f, 1f)
                val fadeScale = (kp.life / 0.7f).coerceIn(0f, 1f)
                when (kp.kind) {
                    KnockedPropKind.ROCK -> {
                        val s = kp.radius * 1.12f * fadeScale
                        Matrix.scaleM(km, 0, s, s * 0.85f, s)
                        drawLit(lit, rockObsMesh, km, viewProj, roughness = 0.88f, metalness = 0.04f)
                    }
                    KnockedPropKind.BARRIER -> {
                        Matrix.scaleM(km, 0, fadeScale, fadeScale, fadeScale)
                        drawLit(lit, barrierObsMesh, km, viewProj, roughness = 0.62f, metalness = 0.12f)
                    }
                    KnockedPropKind.PILLAR -> {
                        Matrix.scaleM(km, 0, fadeScale, fadeScale, fadeScale)
                        drawLit(lit, poleObsMesh, km, viewProj, roughness = 0.45f, metalness = 0.55f)
                        Matrix.translateM(km, 0, 0f, 2.3f, 0f)
                        val ar = ((kp.accentHex ushr 16) and 0xFF) / 255f
                        val ag = ((kp.accentHex ushr 8) and 0xFF) / 255f
                        val ab = (kp.accentHex and 0xFF) / 255f
                        drawLit(
                            lit, poleCapMesh, km, viewProj,
                            useVertexColor = false, baseR = ar, baseG = ag, baseB = ab,
                            emissiveX = ar * 0.45f, emissiveY = ag * 0.45f, emissiveZ = ab * 0.45f
                        )
                    }
                    KnockedPropKind.CHEVRON -> {
                        Matrix.scaleM(km, 0, fadeScale, fadeScale, fadeScale)
                        drawLit(lit, signPostMesh, km, viewProj, roughness = 0.52f, metalness = 0.45f)
                        Matrix.translateM(km, 0, 0f, 1.35f, 0f)
                        GLES30.glBindTexture(
                            GLES30.GL_TEXTURE_2D,
                            if (kp.turnDir < 0) textures.chevronLeftTexId else textures.chevronRightTexId
                        )
                        drawLit(lit, chevronSignMesh, km, viewProj, useTexture = true, useVertexColor = false, emissiveX = 0.25f, emissiveY = 0.22f, emissiveZ = 0.08f)
                    }
                }
            }
        }

        if (meshes.boostArrowMatrices.isNotEmpty()) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            unlit.use()
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.boostArrowTexId)
            unlit.setInt("uUseTexture", 1)
            unlit.setInt("uUseVertexColor", 0)
            unlit.setInt("uTexture", 0)
            unlit.setVec2("uUvScale", 1f, 1f)

            val pulse = 0.80f + 0.20f * sin(raceTime * 10f)
            val sweepPhase = (raceTime * 2.1f) % 1.0f
            val sweepOffsetZ = (sweepPhase - 0.5f) * 2.2f
            val sweepAlpha = (1f - kotlin.math.abs(sweepPhase * 2f - 1f)) * 0.92f
            val sweepMat = scratchBulbMat

            for (am in meshes.boostArrowMatrices) {
                if (hasCamFilter && !isVisible(am[12], am[13], am[14], 12f, camX, camY, camZ, fwdX, fwdY, fwdZ, maxDrawDist)) continue
                // Pass 1: Vivid additive base neon pad
                unlit.setVec4("uColor", 0.90f, 0.98f, 1.0f, pulse)
                Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, am, 0)
                unlit.setMat4("uMvpMatrix", scratchMvp)
                boostArrowQuadMesh.draw()

                // Pass 2: Animated forward-sweeping electric chevron surge VFX
                System.arraycopy(am, 0, sweepMat, 0, 16)
                Matrix.translateM(sweepMat, 0, 0f, 0.045f, sweepOffsetZ)
                Matrix.scaleM(sweepMat, 0, 1.06f, 1f, 0.86f)
                unlit.setVec4("uColor", 0.45f, 1.0f, 1.0f, sweepAlpha)
                Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, sweepMat, 0)
                unlit.setMat4("uMvpMatrix", scratchMvp)
                boostArrowQuadMesh.draw()
            }
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(true)
        }

        val goLit = countdownLabel == "VAI!" || countdownStep <= 0
        val bulbColR = if (goLit) 0.12f else 1f
        val bulbColG = if (goLit) 0.95f else 0.18f
        val bulbColB = if (goLit) 0.35f else 0.12f
        val bulbMat = scratchBulbMat
        val mvpBulb = scratchMvp
        unlit.use()
        unlit.setInt("uUseTexture", 0)
        unlit.setInt("uUseVertexColor", 0)
        unlit.setVec2("uUvScale", 1f, 1f)
        for (idx in 0 until meshes.countdownLightPositions.size) {
            val pos = meshes.countdownLightPositions[idx]
            val litUp = goLit || (3 - countdownStep) > idx
            Matrix.setIdentityM(bulbMat, 0)
            Matrix.translateM(bulbMat, 0, pos[0], pos[1], pos[2])
            Matrix.multiplyMM(mvpBulb, 0, viewProj, 0, bulbMat, 0)
            unlit.setMat4("uMvpMatrix", mvpBulb)
            if (litUp) unlit.setVec4("uColor", bulbColR, bulbColG, bulbColB, 1f)
            else unlit.setVec4("uColor", 0.22f, 0.24f, 0.28f, 1f)
            lightBulbMesh.draw()
        }

        // Live animated cyberpunk Shanghai tech events (drones, lasers, holographic sky rings)
        if (meshes.trackSpec.theme == TrackTheme.CYBERPUNK) {
            CyberShanghaiBuilder.drawAnimatedEvents(unlit, viewProj, raceTime)
        } else if (meshes.trackSpec.theme == TrackTheme.FARM) {
            FarmWorldBuilder.drawAnimatedFarmWorld(lit, viewProj, raceTime)
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    fun drawTrackShadows(
        shadowShader: ShaderProgram,
        meshes: BuiltTrackMeshes,
        lightViewProj: FloatArray,
        centerX: Float,
        centerZ: Float,
        radius: Float,
        brokenObstacles: Set<Int> = emptySet(),
        brokenSigns: Set<Int> = emptySet()
    ) {
        val rSq = radius * radius
        val id = scratchId
        Matrix.multiplyMM(scratchMvp, 0, lightViewProj, 0, id, 0)
        shadowShader.setMat4("uLightMvpMatrix", scratchMvp)

        for (rc in meshes.roadChunks) {
            val dx = rc.cx - centerX; val dz = rc.cz - centerZ
            val lim = radius + rc.radius
            if (dx * dx + dz * dz > lim * lim) continue
            rc.structureMesh?.draw()
        }
        for (sc in meshes.sceneryChunks) {
            if (sc.radius >= 2000f) continue
            val dx = sc.cx - centerX; val dz = sc.cz - centerZ
            val lim = radius + sc.radius
            if (dx * dx + dz * dz > lim * lim) continue
            sc.structMesh?.draw()
            sc.buildingMesh?.draw()
        }
        for (od in meshes.obstacleDraws) {
            if (od.index in brokenObstacles) continue
            val dx = od.x - centerX; val dz = od.z - centerZ
            if (dx * dx + dz * dz > rSq) continue
            Matrix.multiplyMM(scratchMvp, 0, lightViewProj, 0, od.matrix, 0)
            shadowShader.setMat4("uLightMvpMatrix", scratchMvp)
            when (od.kind) {
                RoadsideObstacleKind.ROCK -> rockObsMesh.draw()
                RoadsideObstacleKind.BARRIER -> barrierObsMesh.draw()
                RoadsideObstacleKind.PILLAR -> poleObsMesh.draw()
            }
        }
        for (cd in meshes.chevronDraws) {
            if (cd.index in brokenSigns) continue
            val dx = cd.x - centerX; val dz = cd.z - centerZ
            if (dx * dx + dz * dz > rSq) continue
            Matrix.multiplyMM(scratchMvp, 0, lightViewProj, 0, cd.postMatrix, 0)
            shadowShader.setMat4("uLightMvpMatrix", scratchMvp)
            signPostMesh.draw()
        }
    }

    private fun drawLit(
        lit: ShaderProgram,
        mesh: Mesh,
        modelMat: FloatArray,
        viewProj: FloatArray,
        useTexture: Boolean = false,
        useVertexColor: Boolean = true,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f,
        baseR: Float = 1f,
        baseG: Float = 1f,
        baseB: Float = 1f,
        emissiveX: Float = 0f,
        emissiveY: Float = 0f,
        emissiveZ: Float = 0f,
        roughness: Float = 0.45f,
        metalness: Float = 0.2f
    ) {
        Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, modelMat, 0)
        lit.setMat4("uMvpMatrix", scratchMvp)
        lit.setMat4("uModelMatrix", modelMat)
        scratchNorm3[0] = modelMat[0]; scratchNorm3[1] = modelMat[1]; scratchNorm3[2] = modelMat[2]
        scratchNorm3[3] = modelMat[4]; scratchNorm3[4] = modelMat[5]; scratchNorm3[5] = modelMat[6]
        scratchNorm3[6] = modelMat[8]; scratchNorm3[7] = modelMat[9]; scratchNorm3[8] = modelMat[10]
        lit.setMat3("uNormalMatrix", scratchNorm3)
        lit.setVec2("uUvScale", uvScaleX, uvScaleY)
        lit.setInt("uUseTexture", if (useTexture) 1 else 0)
        lit.setInt("uUseVertexColor", if (useVertexColor && mesh.hasVertexColors) 1 else 0)
        lit.setVec4("uBaseColor", baseR, baseG, baseB, 1f)
        lit.setVec3("uEmissiveColor", emissiveX, emissiveY, emissiveZ)
        lit.setFloat("uRoughness", roughness)
        lit.setFloat("uMetalness", metalness)
        lit.setFloat("uHitFlash", 0f)
        lit.setFloat("uOpacity", 1f)
        lit.setFloat("uCarPaintBoost", 0f)
        if (useTexture) lit.setInt("uTexture", 0)
        mesh.draw()
    }

    fun dispose() {
        skyDomeMesh.dispose()
        lowPolyCloudRingMesh.dispose()
        rioHorizonMesh.dispose()
        themeHorizonMeshes.values.forEach { it.dispose() }
        themeHorizonMeshes.clear()
        studioGarageMesh.dispose()
        studioDoorMesh.dispose()
        studioFloorMesh.dispose()
        studioWallsMesh.dispose()
        studioBannerMesh.dispose()
        studioLightsMesh.dispose()
        studioPedestalMesh.dispose()
        studioPedestalTopMesh.dispose()
        studioPedestalGlowMesh.dispose()
        chevronSignMesh.dispose()
        boostArrowQuadMesh.dispose()
        checkerBannerMesh.dispose()
        billboardPlaneMesh.dispose()
        rioGantrySignMesh.dispose()
        lightBulbMesh.dispose()
        rockObsMesh.dispose()
        barrierObsMesh.dispose()
        poleObsMesh.dispose()
        poleCapMesh.dispose()
        signPostMesh.dispose()
        CyberShanghaiBuilder.disposeEventMeshes()
        FarmWorldBuilder.disposeAnimatedMeshes()
    }
}
