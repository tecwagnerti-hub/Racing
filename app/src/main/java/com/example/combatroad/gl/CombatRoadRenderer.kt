package com.example.combatroad.gl

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import com.example.combatroad.game.*
import com.example.combatroad.model.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class CombatRoadRenderer(
    private val engine: CombatRoadEngine
) : GLSurfaceView.Renderer {

    private lateinit var litShader: ShaderProgram
    private lateinit var unlitShader: ShaderProgram
    private lateinit var skyShader: ShaderProgram
    private var quadShader: ShaderProgram? = null
    private var presentShader: ShaderProgram? = null
    private var shadowShader: ShaderProgram? = null

    private lateinit var textures: TextureManager
    private lateinit var carBuilder: CarBuilder
    private lateinit var trackBuilder: TrackBuilder
    private var powerUpVisuals: PowerUpVisualBuilder? = null
    private var mirrorFbo: FrameBufferObject? = null
    private var mirrorFboW = 0
    private var mirrorFboH = 0
    private var shadowMap: ShadowMap? = null
    private var shadowMapSize = 0
    private var shadowMapFailedSize = 0
    private var shadowPassActive = false
    private var shadowMapReady = false
    private val savedLightVp = FloatArray(16)
    private var sceneTarget: SceneRenderTarget? = null
    private var screenQuad: ScreenQuad? = null
    private var snapshotFbo: FrameBufferObject? = null
    private var snapshotReadBuf: ByteBuffer? = null
    private var snapshotFlipBuf: ByteArray? = null
    private val snapshotProj = FloatArray(16)
    private val snapshotView = FloatArray(16)
    private val snapshotVp = FloatArray(16)

    private var trackMeshes: BuiltTrackMeshes? = null
    @Volatile private var pendingTrackRebuild: Pair<TrackSpec, BuiltTrack>? = null
    @Volatile private var pendingMenuRelease = false
    @Volatile private var pendingRaceRelease = false
    @Volatile private var suspendWorldRender = false
    @Volatile var graphicsSettings: GraphicsSettings = GraphicsSettings()
    @Volatile var maxSupportedMsaaSamples: Int = 0
        private set
    @Volatile var onFpsUpdated: ((Int) -> Unit)? = null
    @Volatile var onGlCapabilities: ((Int) -> Unit)? = null
    @Volatile var onTrackMeshesReady: (() -> Unit)? = null

    private var screenWidth = 1280
    private var screenHeight = 720
    private var lastFrameNs = 0L
    private var frameCounter = 0
    private var fpsAccumNs = 0L
    private var fpsFrames = 0
    // Progressive GL init avoids blocking eglSwapBuffers() past Android's 1000ms SurfaceSyncGroup timeout.
    private var initStage = 0
    @Volatile private var surfaceSyncFrames = 2

    companion object {
        private const val READY_STAGE = 14
    }

    // Zero-allocation per-frame scratch buffers
    private val scratchCamPos = FloatArray(3)
    private val scratchCamRight = FloatArray(3)
    private val scratchCamUp = FloatArray(3)
    private val scratchTrafficRacers = HashMap<Int, RacerState>(24)
    private val scratchShowcaseRacers = HashMap<String, RacerState>(8)
    private val scratchLightDists = FloatArray(6)
    private val scratchLightPtrs = arrayOfNulls<FloatArray>(6)
    private val scratchLightProj = FloatArray(16)
    private val scratchLightView = FloatArray(16)
    private val scratchLightVp = FloatArray(16)

    fun requestTrackMeshesRebuild(spec: TrackSpec, track: BuiltTrack) {
        pendingTrackRebuild = spec to track
    }

    fun requestPrepareForRace(spec: TrackSpec, track: BuiltTrack) {
        suspendWorldRender = true
        pendingRaceRelease = false
        pendingMenuRelease = true
        pendingTrackRebuild = spec to track
    }

    fun requestReleaseRaceAssets() {
        suspendWorldRender = false
        pendingTrackRebuild = null
        pendingMenuRelease = false
        pendingRaceRelease = true
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        val maxSampBuf = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_MAX_SAMPLES, maxSampBuf, 0)
        maxSupportedMsaaSamples = maxSampBuf[0].coerceAtLeast(0)
        onGlCapabilities?.invoke(maxSupportedMsaaSamples)

        // Reset stage so a fast initial clear+swap completes immediately (and handles EGL context loss cleanly).
        initStage = 0
        surfaceSyncFrames = 2
        quadShader = null
        presentShader = null
        shadowShader = null
        mirrorFbo = null
        mirrorFboW = 0
        mirrorFboH = 0
        shadowMap = null
        shadowMapSize = 0
        shadowMapFailedSize = 0
        shadowPassActive = false
        shadowMapReady = false
        sceneTarget = null
        screenQuad = null
        snapshotFbo = null
        snapshotReadBuf = null
        snapshotFlipBuf = null
        powerUpVisuals = null
        trackMeshes = null
        lastFrameNs = SystemClock.elapsedRealtimeNanos()
        fpsAccumNs = 0L
        fpsFrames = 0
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenWidth = width.coerceAtLeast(1)
        screenHeight = height.coerceAtLeast(1)
        engine.surfaceWidthPx = screenWidth
        engine.surfaceHeightPx = screenHeight
        GLES30.glViewport(0, 0, screenWidth, screenHeight)
        // Yield heavy GL work on the next couple frames so SurfaceSyncGroup finishes immediately after resize/rotation.
        surfaceSyncFrames = 2
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glClearColor(0.04f, 0.06f, 0.1f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val deferHeavyWork = surfaceSyncFrames > 0
        if (deferHeavyWork) {
            surfaceSyncFrames--
        }

        if (initStage < READY_STAGE) {
            // During launch, immersive-mode, or rotation SurfaceSyncGroup syncs, swap an instant clear frame.
            if (deferHeavyWork) {
                return
            }
            when (initStage) {
                0 -> {
                    // Swap an immediate dark frame so SurfaceSyncGroup finishes in <16ms on launch.
                    initStage = 1
                }
                1 -> {
                    litShader = ShaderProgram(Shaders.LIT_VERTEX, Shaders.LIT_FRAGMENT, "Lit")
                    initStage = 2
                }
                2 -> {
                    unlitShader = ShaderProgram(Shaders.UNLIT_VERTEX, Shaders.UNLIT_FRAGMENT, "Unlit")
                    initStage = 3
                }
                3 -> {
                    skyShader = ShaderProgram(Shaders.SKY_VERTEX, Shaders.SKY_FRAGMENT, "Sky")
                    initStage = 4
                }
                4 -> {
                    presentShader = ShaderProgram(Shaders.PRESENT_VERTEX, Shaders.PRESENT_FRAGMENT, "Present")
                    initStage = 5
                }
                5 -> {
                    shadowShader = runCatching {
                        ShaderProgram(Shaders.SHADOW_VERTEX, Shaders.SHADOW_FRAGMENT, "Shadow")
                    }.getOrNull()
                    initStage = 6
                }
                6 -> {
                    textures = TextureManager()
                    val q = graphicsSettings.quality
                    textures.applyQuality(q.anisotropyCap, q.trilinearMips)
                    initStage = 7
                }
                7 -> {
                    carBuilder = CarBuilder(textures)
                    initStage = 8
                }
                8 -> {
                    trackBuilder = TrackBuilder(textures)
                    initStage = 9
                }
                9 -> {
                    if (!engine.showcaseMode) {
                        powerUpVisuals = PowerUpVisualBuilder(textures)
                        trackMeshes = trackBuilder.buildTrackMeshes(engine.currentTrackSpec, engine.builtTrack)
                        lastFrameNs = SystemClock.elapsedRealtimeNanos()
                        initStage = READY_STAGE
                    } else {
                        textures.workshopFloorTexId
                        initStage = 10
                    }
                }
                10 -> {
                    textures.workshopWallTexId
                    initStage = 11
                }
                11 -> {
                    textures.turntableDeckTexId
                    initStage = 12
                }
                12 -> {
                    textures.workshopBannerTexId
                    initStage = 13
                }
                13 -> {
                    textures.shadowTexId
                    textures.rubberGrainTexId
                    lastFrameNs = SystemClock.elapsedRealtimeNanos()
                    initStage = READY_STAGE
                }
            }
            return
        }

        val nowNs = SystemClock.elapsedRealtimeNanos()
        if (engine.isInBackground) {
            lastFrameNs = nowNs
            engine.stepFrame(0f)
            return
        }
        val rawDtNs = if (lastFrameNs == 0L) 16_000_000L else (nowNs - lastFrameNs).coerceAtLeast(1L)
        val dt = (rawDtNs / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        frameCounter++

        fpsAccumNs += rawDtNs
        fpsFrames++
        if (fpsAccumNs >= 500_000_000L) {
            val fps = ((fpsFrames * 1_000_000_000L) / fpsAccumNs).toInt().coerceIn(1, 240)
            onFpsUpdated?.invoke(fps)
            fpsAccumNs = 0L
            fpsFrames = 0
        }

        val gfx = graphicsSettings
        val quality = gfx.quality
        val aa = gfx.antiAliasing
        textures.applyQuality(quality.anisotropyCap, quality.trilinearMips)

        engine.stepFrame(dt)

        if (pendingRaceRelease) {
            pendingRaceRelease = false
            trackMeshes?.dispose()
            trackMeshes = null
            powerUpVisuals?.dispose()
            powerUpVisuals = null
            mirrorFbo?.dispose()
            mirrorFbo = null
            mirrorFboW = 0
            mirrorFboH = 0
            shadowMap?.dispose()
            shadowMap = null
            shadowMapSize = 0
            shadowMapFailedSize = 0
            shadowPassActive = false
            shadowMapReady = false
            carBuilder.clearTemplateCache()
        }

        if (pendingMenuRelease) {
            pendingMenuRelease = false
            carBuilder.clearTemplateCache()
            trackMeshes?.dispose()
            trackMeshes = null
        }

        val rebuild = if (!deferHeavyWork) pendingTrackRebuild else null
        if (rebuild != null) {
            pendingTrackRebuild = null
            if (powerUpVisuals == null) {
                powerUpVisuals = PowerUpVisualBuilder(textures)
            }
            trackMeshes?.dispose()
            trackMeshes = trackBuilder.buildTrackMeshes(rebuild.first, rebuild.second)
            suspendWorldRender = false
            onTrackMeshesReady?.invoke()
            return
        }

        if (suspendWorldRender) {
            return
        }

        if (!deferHeavyWork && !engine.showcaseMode && engine.builtTrack.samples.isNotEmpty()) {
            if (powerUpVisuals == null) {
                powerUpVisuals = PowerUpVisualBuilder(textures)
            }
            if (trackMeshes == null) {
                trackMeshes = trackBuilder.buildTrackMeshes(engine.currentTrackSpec, engine.builtTrack)
            }
        }

        val effResScale = if (engine.showcaseMode) {
            when (quality) {
                GraphicsQuality.LOW -> minOf(quality.resolutionScale, 0.62f)
                GraphicsQuality.MEDIUM -> minOf(quality.resolutionScale, 0.78f)
                else -> quality.resolutionScale
            }
        } else quality.resolutionScale
        val useOffscreenTarget = effResScale < 0.99f || aa != AntiAliasingMode.OFF
        val targetW = (screenWidth * effResScale).toInt().coerceAtLeast(128)
        val targetH = (screenHeight * effResScale).toInt().coerceAtLeast(128)

        // Bake at most 1 real 3D car studio snapshot per frame and never during surface resize syncs
        if (!deferHeavyWork && CarSnapshotCache.hasPending()) {
            renderPendingCarSnapshots()
        }

        // Real-time shadow map & rearview mirror alternating schedule
        var drawMirror = false
        val mirrorRect = engine.mirrorRectPx
        val p0 = if (engine.raceMode == RaceMode.LAN) {
            engine.racers.firstOrNull { it.playerIndex == engine.localPlayerIndex && !it.isPolice }
                ?: engine.racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }
        } else {
            engine.racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }
        }
        val shadowRequested = !engine.showcaseMode && quality.shadowMapSize > 0 && trackMeshes != null
        val shadowFocusRacer = if (shadowRequested) (p0 ?: engine.racers.firstOrNull { it.isPlayer }) else null

        if (!engine.showcaseMode && engine.raceMode != RaceMode.SPLIT) {
            drawMirror = p0 != null && engine.phase == GamePhase.PLAYING && mirrorRect.width > 12f && mirrorRect.height > 12f
        }

        // Alternating cadence:
        // Even frames: update real-time directional shadow map (if active)
        // Odd frames: update rearview mirror (if active)
        // This guarantees the GPU NEVER renders both secondary FBO passes in the same frame!
        val shouldUpdateShadow = shadowFocusRacer != null && (
            !shadowMapReady || !drawMirror || (frameCounter % 2 == 0) || frameCounter < 4
        )
        if (shouldUpdateShadow && shadowFocusRacer != null) {
            val env = engine.getEnvironmentLighting(shadowFocusRacer)
            val updated = renderShadowPass(shadowFocusRacer, env, quality)
            if (updated) {
                shadowMapReady = true
            }
        }
        shadowPassActive = shadowMapReady && shadowMap?.valid == true

        // Render rearview mirror FBO BEFORE binding sceneTarget so mirror never overwrites sceneTarget
        if (drawMirror && p0 != null) {
            val fbo = ensureMirrorFbo(quality.mirrorWidth, quality.mirrorHeight)
            val shouldUpdateMirror = (!shadowRequested) || (frameCounter % 2 == 1) || frameCounter < 4
            if (shouldUpdateMirror) {
                val env = engine.getEnvironmentLighting(p0)
                fbo.bind()
                GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
                val mAspect = fbo.width.toFloat() / fbo.height.toFloat()
                val mirrorCam = engine.computeRearviewMirrorCamera(p0, mAspect)
                renderWorldPass(mirrorCam, env, activePlayer = p0, isMirrorPass = true, quality = quality)
                GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
                fbo.unbind(screenWidth, screenHeight)
            }
        }

        var usingTarget = false
        val activeW: Int
        val activeH: Int
        if (useOffscreenTarget) {
            val st = sceneTarget ?: SceneRenderTarget().also { sceneTarget = it }
            if (st.ensure(targetW, targetH, aa.msaaSamples)) {
                st.bindForScene()
                GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
                GLES30.glClearColor(0.04f, 0.06f, 0.1f, 1f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
                activeW = st.width
                activeH = st.height
                usingTarget = true
            } else {
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
                GLES30.glViewport(0, 0, screenWidth, screenHeight)
                activeW = screenWidth
                activeH = screenHeight
            }
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, screenWidth, screenHeight)
            activeW = screenWidth
            activeH = screenHeight
        }

        if (engine.showcaseMode) {
            renderShowcaseFrame(activeW, activeH, quality)
        } else if (engine.raceMode == RaceMode.SPLIT) {
            renderSplitScreenFrame(dt, activeW, activeH, quality)
        } else {
            renderSinglePlayerFrame(dt, activeW, activeH, p0, quality)
        }

        if (usingTarget) {
            val st = sceneTarget
            if (st != null) {
                st.resolveIfNeeded()
                val speedBlur = if (!engine.showcaseMode && engine.phase == GamePhase.PLAYING && p0 != null && engine.raceMode != RaceMode.SPLIT) {
                    val baseFrac = ((p0.speed - 42f) / 76f).coerceIn(0f, 1.15f)
                    val curved = (baseFrac * baseFrac) * 0.72f
                    val boostAdd = if (p0.boostTimer > 0f) 0.38f else 0f
                    (curved + boostAdd).coerceIn(0f, 1.0f)
                } else 0f
                presentSceneTexture(st.resolveColorTexId, st.width, st.height, useFxaa = aa.usesFxaa, speedBlur = speedBlur)
            }
        }

        // Composite sharp rearview mirror overlay at native screen resolution after AA/upscale
        if (drawMirror) {
            blitMirrorOverlay(mirrorRect)
        }
    }

    private fun presentSceneTexture(texId: Int, srcW: Int, srcH: Int, useFxaa: Boolean, speedBlur: Float = 0f) {
        val shader = presentShader ?: return
        val qMesh = screenQuad ?: ScreenQuad().also { screenQuad = it }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glViewport(0, 0, screenWidth, screenHeight)
        shader.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        shader.setInt("uTexture", 0)
        shader.setVec2("uTexelSize", 1f / srcW.coerceAtLeast(1), 1f / srcH.coerceAtLeast(1))
        shader.setInt("uUseFxaa", if (useFxaa) 1 else 0)
        shader.setFloat("uSpeedBlur", speedBlur)
        qMesh.draw()
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun renderShowcaseFrame(rtWidth: Int, rtHeight: Int, quality: GraphicsQuality) {
        val cars = engine.showcaseCars.toList()
        if (cars.isEmpty()) return
        val count = if (engine.showcaseSplitMode) cars.size.coerceIn(2, 4) else 1
        val dummyVps = if (count == 1) {
            listOf(SplitScreenHelper.ViewportRect(0, 0f, 0f, 1f, 1f, false))
        } else {
            SplitScreenHelper.buildGlViewports(engine.splitConfig.copy(playerCount = count, mobileTabletopNoGamepad = false))
        }
        val t = SystemClock.uptimeMillis() / 1000f

        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        for (vpIdx in dummyVps.indices) {
            val vp = dummyVps[vpIdx]
            val vx = (vp.normLeft * rtWidth).toInt()
            val vy = (vp.normTop * rtHeight).toInt()
            val vw = (vp.normWidth * rtWidth).toInt().coerceAtLeast(1)
            val vh = (vp.normHeight * rtHeight).toInt().coerceAtLeast(1)
            GLES30.glViewport(vx, vy, vw, vh)
            GLES30.glScissor(vx, vy, vw, vh)
            GLES30.glClearColor(0.032f, 0.044f, 0.068f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

            val aspect = vw.toFloat() / vh.toFloat()
            val cam = engine.computeShowcaseCamera(aspect, vpIdx, count)
            val spec = cars.getOrElse(vpIdx) { cars.first() }
            val env = engine.getEnvironmentLighting(null)
            bindLightingUniforms(env, cam, activePlayer = null, quality = quality)

            // Enclosed studio garage: skip procedural sky shader overdraw and run lightweight lighting on room meshes
            val studioLightCount = if (quality == GraphicsQuality.LOW) 1 else 2
            val turnRad = engine.showcaseTurntableAngle
            litShader.use()
            litShader.setFloat("uStudioMode", 0.0f)
            litShader.setFloat("uSilhouette", 0.0f)
            litShader.setInt("uTunnelLightCount", 0)
            litShader.setInt("uDetailedLighting", 0)
            litShader.setFloat("uAmbientIntensity", env.ambientIntensity * 1.28f)
            trackBuilder.drawStudioGarage(
                litShader,
                cam.viewProjMatrix,
                turnRad,
                if (engine.showcaseSilhouette) 0xFF334155.toInt() else spec.accentHex,
                doorOpenRatio = engine.showcaseDoorOpen
            )

            // Restore showroom reflections & key/rim lights solely for the hero car
            litShader.setFloat("uStudioMode", 1.0f)
            litShader.setInt("uTunnelLightCount", studioLightCount)
            litShader.setInt("uDetailedLighting", if (quality.detailedLighting) 1 else 0)
            litShader.setFloat("uAmbientIntensity", env.ambientIntensity)

            val scKey = "${spec.id}_${spec.primaryHex}"
            val fakeRacer = scratchShowcaseRacers.getOrPut(scKey) {
                RacerState(
                    id = "showcase_$scKey",
                    name = spec.name,
                    isPlayer = true,
                    carSpec = spec,
                    colorHex = spec.primaryHex,
                    y = 0.15f
                )
            }
            fakeRacer.x = if (count == 1) engine.showcaseCarX else 0f
            fakeRacer.y = 0.15f
            fakeRacer.z = if (count == 1) engine.showcaseCarZ else 0f
            fakeRacer.heading = if (count == 1) engine.showcaseCarHeading else turnRad
            fakeRacer.bumblebeeBotRatio = 0f

            var beeFlash = 0f
            if (Catalog.getBeetleSkin(spec) == BeetleSkin.BUMBLEBEE) {
                val cyc = engine.showcaseTime % 20.0f
                fakeRacer.bumblebeeBotRatio = when {
                    cyc < 12.6f -> 0f
                    cyc < 14.0f -> smoothstep01((cyc - 12.6f) / 1.4f)
                    cyc < 17.6f -> 1f
                    cyc < 18.85f -> 1f - smoothstep01((cyc - 17.6f) / 1.25f)
                    else -> 0f
                }
                beeFlash = when {
                    cyc in 19.00f..19.24f -> sin(((cyc - 19.00f) / 0.24f) * kotlin.math.PI.toFloat())
                    cyc in 19.40f..19.64f -> sin(((cyc - 19.40f) / 0.24f) * kotlin.math.PI.toFloat())
                    else -> 0f
                }
            }
            val drawSil = engine.showcaseSilhouette && count == 1
            litShader.setFloat("uSilhouette", if (drawSil) 1.0f else 0.0f)
            carBuilder.drawCar(
                litShader, unlitShader, fakeRacer,
                cam.viewProjMatrix, engine.showcaseBrake > 0.05f, engine.showcaseWheelSpin, 0.16f, t,
                bumblebeeRatio = if (drawSil) 0f else fakeRacer.bumblebeeBotRatio,
                isInTunnelOrNight = false,
                isBumblebeeDashing = false,
                headlightFlash = if (drawSil) 0f else beeFlash,
                drawGroundGlowPools = false
            )
            litShader.setFloat("uSilhouette", 0.0f)
        }
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
    }

    private fun renderSinglePlayerFrame(dt: Float, rtWidth: Int, rtHeight: Int, p0: RacerState?, quality: GraphicsQuality) {
        val env = engine.getEnvironmentLighting(p0)
        GLES30.glViewport(0, 0, rtWidth, rtHeight)
        val aspect = rtWidth.toFloat() / rtHeight.toFloat()
        val mainCam = engine.computeViewportCamera(0, aspect, flipped180 = false, dt = dt)
        renderWorldPass(mainCam, env, activePlayer = p0, isMirrorPass = false, quality = quality)
    }

    private fun renderSplitScreenFrame(dt: Float, rtWidth: Int, rtHeight: Int, quality: GraphicsQuality) {
        val glVps = SplitScreenHelper.buildGlViewports(engine.splitConfig)
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        for (vp in glVps) {
            val player = engine.racers.firstOrNull { it.isPlayer && it.playerIndex == vp.playerIndex }
            val env = engine.getEnvironmentLighting(player)
            val vx = (vp.normLeft * rtWidth).toInt()
            val vy = (vp.normTop * rtHeight).toInt()
            val vw = (vp.normWidth * rtWidth).toInt().coerceAtLeast(1)
            val vh = (vp.normHeight * rtHeight).toInt().coerceAtLeast(1)
            GLES30.glViewport(vx, vy, vw, vh)
            GLES30.glScissor(vx, vy, vw, vh)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

            val aspect = vw.toFloat() / vh.toFloat()
            val cam = engine.computeViewportCamera(vp.playerIndex, aspect, vp.flipped180, dt)
            renderWorldPass(cam, env, activePlayer = player, isMirrorPass = false, quality = quality)
        }
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
    }

    private fun renderWorldPass(
        cam: CameraTransform,
        env: EnvironmentLighting,
        activePlayer: RacerState?,
        isMirrorPass: Boolean,
        quality: GraphicsQuality
    ) {
        bindLightingUniforms(env, cam, activePlayer, quality, isMirrorPass = isMirrorPass)

        val theme = engine.currentTrackSpec.theme
        trackBuilder.drawSky(
            skyShader, cam.viewProjMatrix,
            cam.posX, cam.posY, cam.posZ,
            env.skyTopHex, env.skyHorizonHex,
            env.sunDirX, env.sunDirY, env.sunDirZ,
            env.sunColorHex, env.sunIntensity, env.nightFactor,
            unlitShader = unlitShader,
            showLowPolyClouds = theme in listOf(
                TrackTheme.RIO_COAST, TrackTheme.FARM, TrackTheme.COASTAL, TrackTheme.INTERLAGOS,
                TrackTheme.CANYON, TrackTheme.ALPINE, TrackTheme.FOREST, TrackTheme.SERRA_RASTRO,
                TrackTheme.NATAL_BRIDGE, TrackTheme.BRASILIA_EIXAO, TrackTheme.SANTOS_OUTRUN
            ),
            showRioHorizon = theme == TrackTheme.RIO_COAST,
            horizonTheme = theme
        )

        val baseDrawDist = when {
            isMirrorPass -> 380f
            engine.currentWeather == WeatherType.FOG -> 360f
            engine.currentWeather == WeatherType.SANDSTORM || engine.currentWeather == WeatherType.STORM -> 440f
            theme == TrackTheme.CYBERPUNK || theme == TrackTheme.SANTOS_OUTRUN -> 1120f
            theme == TrackTheme.RIO_COAST -> 1360f
            theme == TrackTheme.FARM -> 980f
            theme in listOf(TrackTheme.COASTAL, TrackTheme.NATAL_BRIDGE, TrackTheme.BRASILIA_EIXAO, TrackTheme.NEON, TrackTheme.PAULISTA) -> 960f
            else -> 860f
        }
        val maxDrawDist = (baseDrawDist * quality.drawDistScale).coerceIn(220f, 1550f)

        trackMeshes?.let { tm ->
            trackBuilder.drawTrack(
                litShader, unlitShader, tm, cam.viewProjMatrix,
                engine.countdownStep, engine.countdownLabel, engine.raceTime,
                camX = cam.posX, camY = cam.posY, camZ = cam.posZ,
                fwdX = cam.fwdX, fwdY = cam.fwdY, fwdZ = cam.fwdZ,
                maxDrawDist = maxDrawDist, hasCamFilter = true,
                brokenObstacles = engine.brokenObstacleIndices,
                brokenSigns = engine.brokenSignIndices,
                knockedProps = engine.knockedProps
            )
        }

        scratchCamPos[0] = cam.posX; scratchCamPos[1] = cam.posY; scratchCamPos[2] = cam.posZ
        scratchCamRight[0] = cam.rightX; scratchCamRight[1] = cam.rightY; scratchCamRight[2] = cam.rightZ
        scratchCamUp[0] = cam.upX; scratchCamUp[1] = cam.upY; scratchCamUp[2] = cam.upZ

        val puv = powerUpVisuals
        puv?.drawPickups(litShader, unlitShader, engine.pickups, cam.viewProjMatrix, scratchCamPos, engine.raceTime)
        puv?.drawCareerRings(litShader, engine.careerRings, cam.viewProjMatrix, engine.raceTime)
        puv?.drawRuralAnimals(litShader, engine.ruralAnimals, cam.viewProjMatrix)

        val darkRoad = env.headlightStrength > 0.25f
        val maxCarDistSq = maxDrawDist * maxDrawDist
        val traffic = engine.trafficCars
        for (i in 0 until traffic.size) {
            val tc = traffic[i]
            val dx = tc.x - cam.posX; val dz = tc.z - cam.posZ
            if (dx * dx + dz * dz > maxCarDistSq) continue
            val fake = scratchTrafficRacers.getOrPut(tc.id) {
                RacerState(
                    id = "tc_${tc.id}",
                    name = "",
                    isPlayer = false,
                    carSpec = tc.spec,
                    colorHex = tc.colorHex
                )
            }
            fake.x = tc.x; fake.y = tc.y; fake.z = tc.z
            fake.heading = tc.heading
            fake.wheelSpin = tc.wheelSpin
            fake.bumpTiltZ = tc.bumpTiltZ
            fake.bumpPitchX = tc.bumpPitchX
            fake.hitFlashTimer = tc.hitFlashTimer
            fake.wreckTimer = tc.wreckTimer
            fake.rolloverAngleZ = tc.rolloverAngleZ
            fake.rolloverAngleX = tc.rolloverAngleX
            carBuilder.drawCar(
                litShader, unlitShader, fake, cam.viewProjMatrix, false,
                tc.wheelSpin, 0f, engine.raceTime,
                isInTunnelOrNight = darkRoad && tc.wreckTimer <= 0f,
                drawGroundGlowPools = quality.aiGroundGlows && !isMirrorPass,
                sunDirX = env.sunDirX,
                sunDirZ = env.sunDirZ,
                sunShadowShift = (1f - env.nightFactor).coerceIn(0f, 1f)
            )
        }

        val racers = engine.racers
        for (i in 0 until racers.size) {
            val r = racers[i]
            if (isMirrorPass && activePlayer != null && r.id == activePlayer.id) continue
            val camSlotIdx = if (engine.raceMode == RaceMode.LAN) 0 else activePlayer?.playerIndex?.coerceIn(0, 3) ?: 0
            if (!isMirrorPass && activePlayer != null && r.id == activePlayer.id &&
                engine.cameraModes[camSlotIdx] == CameraMode.BUMPER
            ) continue
            val dx = r.displayX - cam.posX; val dz = r.displayZ - cam.posZ
            if (dx * dx + dz * dz > maxCarDistSq) continue
            val pTouchIdx = r.playerIndex.coerceIn(0, 3)
            val braking = r.isPlayer && (engine.touchStates[pTouchIdx].brake || engine.splitTouchButtons[pTouchIdx].brake)
            val isBee = Catalog.getBeetleSkin(r.carSpec) == BeetleSkin.BUMBLEBEE
            val isBeeDashing = isBee && r.beeDashTimer > 0f && r.wreckTimer <= 0f
            val beeFlash = if (isBee && r.headlightFlashTimer > 0f) {
                val elapsed = (0.85f - r.headlightFlashTimer).coerceIn(0f, 0.85f)
                when {
                    elapsed in 0.08f..0.32f -> sin(((elapsed - 0.08f) / 0.24f) * kotlin.math.PI.toFloat())
                    elapsed in 0.46f..0.70f -> sin(((elapsed - 0.46f) / 0.24f) * kotlin.math.PI.toFloat())
                    else -> 0f
                }
            } else 0f
            carBuilder.drawCar(
                litShader, unlitShader, r, cam.viewProjMatrix, braking,
                r.displayWheelSpin, r.displaySteerAngle, engine.raceTime, r.bumblebeeBotRatio,
                isInTunnelOrNight = darkRoad && r.wreckTimer <= 0f,
                isBumblebeeDashing = isBeeDashing,
                headlightFlash = beeFlash,
                drawGroundGlowPools = r.isPlayer || (quality.aiGroundGlows && !isMirrorPass),
                sunDirX = env.sunDirX,
                sunDirZ = env.sunDirZ,
                sunShadowShift = (1f - env.nightFactor).coerceIn(0f, 1f)
            )
        }

        puv?.let { visual ->
            for (i in 0 until racers.size) {
                val r = racers[i]
                if (r.radioactiveTimer > 0f || r.fireEffectTimer > 0f) {
                    val dx = r.displayX - cam.posX; val dz = r.displayZ - cam.posZ
                    if (dx * dx + dz * dz <= maxCarDistSq) {
                        visual.drawRadioactiveCarAura(litShader, r, cam.viewProjMatrix, engine.raceTime)
                    }
                }
            }
        }

        puv?.drawProjectiles(litShader, unlitShader, engine.projectiles, cam.viewProjMatrix, engine.raceTime)

        if (!isMirrorPass && activePlayer != null && engine.phase == GamePhase.PLAYING && puv != null) {
            val target = engine.getTargetForPlayer(activePlayer)
            val activeSlotType = activePlayer.slots[activePlayer.activeSlot]
            if (activeSlotType == PowerUpType.BOLT) {
                puv.drawBoltGuideBeam(
                    activePlayer, target, cam.viewProjMatrix, unlitShader,
                    cam.rightX, cam.rightY, cam.rightZ
                )
            }
            puv.drawBlur3DBag(
                unlitShader, activePlayer, cam.viewProjMatrix,
                scratchCamPos, scratchCamRight, scratchCamUp, engine.raceTime,
                updateScreenAnchors = true
            )
        }

        puv?.drawShockwaves(litShader, engine.shockwaves, cam.viewProjMatrix)
        puv?.drawLightningBolts(unlitShader, engine.lightningBolts, cam.viewProjMatrix)
        puv?.drawParticlesSmokeAndSkids(
            engine.particles, engine.smokeParticles, engine.skidMarks,
            scratchCamRight, scratchCamUp, unlitShader, cam.viewProjMatrix,
            maxParticles = quality.maxParticles,
            maxSmoke = quality.maxSmoke,
            maxSkids = quality.maxSkids
        )
        if (!isMirrorPass || quality != GraphicsQuality.LOW) {
            puv?.drawWeatherFlakes(
                engine.currentWeather, engine.weatherFlakes,
                scratchCamPos, scratchCamRight, scratchCamUp, unlitShader, cam.viewProjMatrix,
                maxFlakes = if (isMirrorPass) quality.maxWeatherFlakes / 2 else quality.maxWeatherFlakes
            )
        }
    }

    private fun smoothstep01(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun ensureMirrorFbo(reqW: Int, reqH: Int): FrameBufferObject {
        val existing = mirrorFbo
        if (existing != null && mirrorFboW == reqW && mirrorFboH == reqH) return existing
        existing?.dispose()
        mirrorFboW = reqW
        mirrorFboH = reqH
        return FrameBufferObject(reqW, reqH).also { mirrorFbo = it }
    }

    private fun ensureShadowMap(reqSize: Int): ShadowMap? {
        if (shadowMapFailedSize == reqSize) return null
        val existing = shadowMap
        if (existing != null && shadowMapSize == reqSize && existing.valid) return existing
        existing?.dispose()
        shadowMap = null
        shadowMapSize = reqSize
        val created = runCatching { ShadowMap(reqSize) }.getOrNull()
        if (created == null || !created.valid) {
            created?.dispose()
            shadowMapFailedSize = reqSize
            return null
        }
        shadowMap = created
        return created
    }

    private fun renderShadowPass(
        focusRacer: RacerState,
        env: EnvironmentLighting,
        quality: GraphicsQuality
    ): Boolean {
        val sShader = shadowShader ?: return false
        val tm = trackMeshes ?: return false
        val mapSize = quality.shadowMapSize
        if (mapSize <= 0) return false
        val sm = ensureShadowMap(mapSize) ?: return false

        val halfExtent = when (quality) {
            GraphicsQuality.ULTRA -> 50f
            GraphicsQuality.HIGH -> 43f
            else -> 36f
        }
        val forwardBias = if (engine.raceMode == RaceMode.SPLIT) 14f else 22f
        val fwdX = if (focusRacer.useBasis3D) focusRacer.displayFwdX else sin(focusRacer.displayHeading)
        val fwdZ = if (focusRacer.useBasis3D) focusRacer.displayFwdZ else cos(focusRacer.displayHeading)
        val centerX = focusRacer.displayX + fwdX * forwardBias
        val centerY = focusRacer.displayY
        val centerZ = focusRacer.displayZ + fwdZ * forwardBias

        val sunLen = kotlin.math.sqrt(
            env.sunDirX * env.sunDirX + env.sunDirY * env.sunDirY + env.sunDirZ * env.sunDirZ
        ).coerceAtLeast(0.001f)
        val lx = env.sunDirX / sunLen
        val ly = (env.sunDirY / sunLen).coerceAtLeast(0.28f)
        val lz = env.sunDirZ / sunLen
        val lNorm = kotlin.math.sqrt(lx * lx + ly * ly + lz * lz).coerceAtLeast(0.001f)
        val dlx = lx / lNorm; val dly = ly / lNorm; val dlz = lz / lNorm

        val lightDist = halfExtent * 1.9f
        Matrix.orthoM(scratchLightProj, 0, -halfExtent, halfExtent, -halfExtent, halfExtent, 1f, lightDist * 2.4f)
        Matrix.setLookAtM(
            scratchLightView, 0,
            centerX + dlx * lightDist, centerY + dly * lightDist, centerZ + dlz * lightDist,
            centerX, centerY, centerZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(scratchLightVp, 0, scratchLightProj, 0, scratchLightView, 0)

        // Texel-snap the projection origin to eliminate shadow edge shimmering while driving
        val tx = scratchLightVp[12]
        val ty = scratchLightVp[13]
        val halfTex = mapSize * 0.5f
        val snapX = kotlin.math.round(tx * halfTex) / halfTex
        val snapY = kotlin.math.round(ty * halfTex) / halfTex
        scratchLightVp[12] = snapX
        scratchLightVp[13] = snapY
        System.arraycopy(scratchLightVp, 0, savedLightVp, 0, 16)

        return try {
            sm.bind()
            sShader.use()
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glCullFace(GLES30.GL_BACK)
            GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glPolygonOffset(1.3f, 1.8f)

            val shadowRadius = halfExtent * 1.45f
            val shadowRadiusSq = shadowRadius * shadowRadius
            trackBuilder.drawTrackShadows(
                sShader, tm, scratchLightVp,
                centerX, centerZ, shadowRadius,
                brokenObstacles = engine.brokenObstacleIndices,
                brokenSigns = engine.brokenSignIndices
            )

            val racers = engine.racers
            for (i in 0 until racers.size) {
                val r = racers[i]
                val dx = r.x - centerX; val dz = r.z - centerZ
                if (dx * dx + dz * dz > shadowRadiusSq) continue
                carBuilder.drawCarShadow(sShader, r, scratchLightVp)
            }
            val traffic = engine.trafficCars
            for (i in 0 until traffic.size) {
                val tc = traffic[i]
                val dx = tc.x - centerX; val dz = tc.z - centerZ
                if (dx * dx + dz * dz > shadowRadiusSq) continue
                val fake = scratchTrafficRacers.getOrPut(tc.id) {
                    RacerState(
                        id = "tc_${tc.id}",
                        name = "",
                        isPlayer = false,
                        carSpec = tc.spec,
                        colorHex = tc.colorHex
                    )
                }
                fake.x = tc.x; fake.y = tc.y; fake.z = tc.z
                fake.heading = tc.heading
                fake.bumpTiltZ = tc.bumpTiltZ
                fake.bumpPitchX = tc.bumpPitchX
                fake.rolloverAngleZ = tc.rolloverAngleZ
                fake.rolloverAngleX = tc.rolloverAngleX
                carBuilder.drawCarShadow(sShader, fake, scratchLightVp)
            }
            true
        } catch (_: Throwable) {
            shadowMapFailedSize = mapSize
            false
        } finally {
            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
            sm.unbind()
            GLES30.glViewport(0, 0, screenWidth, screenHeight)
        }
    }

    private fun blitMirrorOverlay(rect: ScreenRectPx) {
        val fbo = mirrorFbo ?: return
        val qShader = quadShader ?: ShaderProgram(Shaders.QUAD_VERTEX, Shaders.QUAD_FRAGMENT, "Quad").also { quadShader = it }
        val qMesh = screenQuad ?: ScreenQuad().also { screenQuad = it }

        val vx = rect.left.toInt().coerceIn(0, screenWidth - 1)
        val vy = (screenHeight - rect.top - rect.height).toInt().coerceIn(0, screenHeight - 1)
        val vw = rect.width.toInt().coerceIn(1, screenWidth - vx)
        val vh = rect.height.toInt().coerceIn(1, screenHeight - vy)

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        GLES30.glScissor(vx, vy, vw, vh)
        GLES30.glViewport(vx, vy, vw, vh)
        qShader.use()
        qShader.setInt("uMirrorX", 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbo.colorTextureId)
        qShader.setInt("uTexture", 0)
        qMesh.draw()
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glViewport(0, 0, screenWidth, screenHeight)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun bindLightingUniforms(
        env: EnvironmentLighting,
        cam: CameraTransform,
        activePlayer: RacerState? = null,
        quality: GraphicsQuality = graphicsSettings.quality,
        isMirrorPass: Boolean = false
    ) {
        litShader.use()
        litShader.setVec3("uSunDir", env.sunDirX, env.sunDirY, env.sunDirZ)
        litShader.setVec3Color("uSunColor", env.sunColorHex, env.sunIntensity)
        litShader.setVec3Color("uHemiSkyColor", env.hemiSkyHex)
        litShader.setVec3Color("uHemiGroundColor", env.hemiGroundHex)
        litShader.setVec3Color("uSkyTopColor", env.skyTopHex)
        litShader.setVec3Color("uSkyHorizonColor", env.skyHorizonHex)
        litShader.setFloat("uAmbientIntensity", env.ambientIntensity)
        litShader.setVec3("uCameraPos", cam.posX, cam.posY, cam.posZ)
        litShader.setVec3Color("uFogColor", env.fogHex)
        litShader.setFloat("uFogNear", env.fogNear)
        litShader.setFloat("uFogFar", env.fogFar)
        litShader.setFloat("uFogExpDensity", env.fogExpDensity)
        litShader.setInt("uDetailedLighting", if (quality.detailedLighting) 1 else 0)
        litShader.setFloat("uCarPaintBoost", 0f)

        val wetness = if (engine.showcaseMode) {
            0f
        } else {
            when {
                engine.currentWeather == WeatherType.RAIN || engine.currentWeather == WeatherType.STORM -> 0.56f
                engine.currentTrackSpec.theme == TrackTheme.NEON || engine.currentTrackSpec.theme == TrackTheme.CYBERPUNK -> 0.30f
                env.nightFactor > 0.5f -> 0.16f
                else -> 0f
            }
        }
        litShader.setFloat("uWetness", wetness)

        val sm = shadowMap
        if (shadowPassActive && !engine.showcaseMode && !isMirrorPass && sm != null && sm.valid) {
            litShader.setInt("uShadowEnabled", 1)
            litShader.setMat4("uLightSpaceMatrix", savedLightVp)
            litShader.setFloat("uShadowTexelSize", 1f / sm.size.toFloat())
            val shStrength = (0.74f - env.nightFactor * 0.24f - (if (engine.currentWeather == WeatherType.STORM) 0.18f else 0f))
                .coerceIn(0.32f, 0.78f)
            litShader.setFloat("uShadowStrength", shStrength)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sm.depthTextureId)
            litShader.setInt("uShadowMap", 1)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        } else {
            litShader.setInt("uShadowEnabled", 0)
            litShader.setFloat("uShadowStrength", 0f)
        }

        val pLight = activePlayer ?: if (engine.raceMode == RaceMode.LAN) {
            engine.racers.firstOrNull { it.playerIndex == engine.localPlayerIndex && !it.isPolice }
        } else {
            engine.racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }
        }
        if (pLight != null && env.headlightStrength > 0.01f) {
            val fx = if (pLight.useBasis3D) pLight.displayFwdX else sin(pLight.displayHeading)
            val fy = if (pLight.useBasis3D) (pLight.displayFwdY - 0.03f) else -0.055f
            val fz = if (pLight.useBasis3D) pLight.displayFwdZ else cos(pLight.displayHeading)
            val ux = if (pLight.useBasis3D) pLight.displayUpX else 0f
            val uy = if (pLight.useBasis3D) pLight.displayUpY else 1f
            val uz = if (pLight.useBasis3D) pLight.displayUpZ else 0f
            litShader.setVec3(
                "uHeadlightPos",
                pLight.displayX + fx * 1.9f + ux * 0.85f,
                pLight.displayY + fy * 1.9f + uy * 0.85f,
                pLight.displayZ + fz * 1.9f + uz * 0.85f
            )
            litShader.setVec3("uHeadlightDir", fx, fy, fz)
            litShader.setFloat("uHeadlightStrength", env.headlightStrength)
        } else {
            litShader.setFloat("uHeadlightStrength", 0f)
        }

        litShader.setFloat("uStudioMode", if (engine.showcaseMode) 1.0f else 0.0f)
        litShader.setFloat("uSilhouette", 0.0f)

        if (engine.showcaseMode) {
            if (quality == GraphicsQuality.LOW) {
                litShader.setInt("uTunnelLightCount", 1)
                litShader.setVec3("uTunnelLightColor", 0.36f, 0.36f, 0.38f)
                litShader.setVec3("uTunnelLights[0]", 2.8f, 6.2f, 4.4f)
            } else {
                litShader.setInt("uTunnelLightCount", 2)
                litShader.setVec3("uTunnelLightColor", 0.28f, 0.30f, 0.35f)
                litShader.setVec3("uTunnelLights[0]", 3.4f, 6.4f, 4.8f)
                litShader.setVec3("uTunnelLights[1]", -4.6f, 3.4f, -4.6f)
            }
        } else {
            val maxLights = quality.maxTunnelLights.coerceIn(0, 6)
            val tunLights = trackMeshes?.tunnelLightPositions.orEmpty()
            val streetLights = if (env.nightFactor > 0.25f || env.headlightStrength > 0.75f) {
                trackMeshes?.streetLightPositions.orEmpty()
            } else {
                emptyList()
            }
            if (maxLights > 0 && (tunLights.isNotEmpty() || streetLights.isNotEmpty())) {
                val focusX = cam.posX + cam.fwdX * 26f
                val focusY = cam.posY + cam.fwdY * 26f
                val focusZ = cam.posZ + cam.fwdZ * 26f
                val maxDistSq = 78f * 78f
                var chosenCount = 0

                fun consider(lp: FloatArray) {
                    val dx = lp[0] - focusX; val dy = lp[1] - focusY; val dz = lp[2] - focusZ
                    val d2 = dx * dx + dy * dy + dz * dz
                    if (d2 > maxDistSq) return
                    if (chosenCount < maxLights) {
                        var pos = chosenCount
                        while (pos > 0 && scratchLightDists[pos - 1] > d2) {
                            scratchLightDists[pos] = scratchLightDists[pos - 1]
                            scratchLightPtrs[pos] = scratchLightPtrs[pos - 1]
                            pos--
                        }
                        scratchLightDists[pos] = d2
                        scratchLightPtrs[pos] = lp
                        chosenCount++
                    } else if (d2 < scratchLightDists[maxLights - 1]) {
                        var pos = maxLights - 1
                        while (pos > 0 && scratchLightDists[pos - 1] > d2) {
                            scratchLightDists[pos] = scratchLightDists[pos - 1]
                            scratchLightPtrs[pos] = scratchLightPtrs[pos - 1]
                            pos--
                        }
                        scratchLightDists[pos] = d2
                        scratchLightPtrs[pos] = lp
                    }
                }
                for (i in 0 until tunLights.size) consider(tunLights[i])
                for (i in 0 until streetLights.size) consider(streetLights[i])

                litShader.setInt("uTunnelLightCount", chosenCount)
                if (chosenCount > 0) {
                    val theme = engine.currentTrackSpec.theme
                    if (theme == TrackTheme.CYBERPUNK || theme == TrackTheme.NEON) {
                        val ac = engine.currentTrackSpec.accentLightHex
                        val ar = ((ac ushr 16) and 0xFF) / 255f
                        val ag = ((ac ushr 8) and 0xFF) / 255f
                        val ab = (ac and 0xFF) / 255f
                        litShader.setVec3("uTunnelLightColor", 0.50f + ar * 0.50f, 0.50f + ag * 0.50f, 0.55f + ab * 0.45f)
                    } else {
                        litShader.setVec3("uTunnelLightColor", 1.0f, 0.94f, 0.80f)
                    }
                    for (i in 0 until chosenCount) {
                        val lp = scratchLightPtrs[i] ?: continue
                        litShader.setVec3("uTunnelLights[$i]", lp[0], lp[1], lp[2])
                    }
                }
            } else {
                litShader.setInt("uTunnelLightCount", 0)
            }
        }
    }

    private fun renderPendingCarSnapshots() {
        val batch = CarSnapshotCache.pollBatch(maxCount = 1)
        if (batch.isEmpty()) return

        val snapW = 384
        val snapH = 216
        val fbo = snapshotFbo ?: FrameBufferObject(snapW, snapH).also { snapshotFbo = it }
        val rowBytes = snapW * 4
        val totalBytes = rowBytes * snapH
        val readBuf = snapshotReadBuf?.takeIf { it.capacity() >= totalBytes }
            ?: ByteBuffer.allocateDirect(totalBytes).order(ByteOrder.nativeOrder()).also { snapshotReadBuf = it }
        val flipBytes = snapshotFlipBuf?.takeIf { it.size >= totalBytes }
            ?: ByteArray(totalBytes).also { snapshotFlipBuf = it }

        val aspect = snapW.toFloat() / snapH.toFloat()
        Matrix.perspectiveM(snapshotProj, 0, 32f, aspect, 0.5f, 60f)

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFuncSeparate(
            GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA,
            GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA
        )

        fbo.bind()
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)

        for (req in batch) {
            try {
                val spec = req.carSpec
                val distMult = when (spec.bodyStyle) {
                    CarBodyStyle.KOMBI, CarBodyStyle.SUV, CarBodyStyle.PICKUP,
                    CarBodyStyle.OFFROAD, CarBodyStyle.RANGER_POLICE -> 1.14f
                    CarBodyStyle.OPENWHEEL, CarBodyStyle.HYPER, CarBodyStyle.WINGCAR -> 1.06f
                    CarBodyStyle.BEETLE, CarBodyStyle.BRASILIA, CarBodyStyle.POPULAR -> 0.94f
                    else -> 1.02f
                }
                val yawRad = Math.toRadians(req.angleDeg.toDouble())
                val dist = 6.25f * distMult
                val targetY = if (spec.bodyStyle == CarBodyStyle.KOMBI) 0.90f
                else if (spec.bodyStyle == CarBodyStyle.SUV || spec.bodyStyle == CarBodyStyle.OFFROAD || spec.bodyStyle == CarBodyStyle.PICKUP || spec.bodyStyle == CarBodyStyle.RANGER_POLICE) 0.80f
                else 0.62f
                val camX = (sin(yawRad) * dist).toFloat()
                val camZ = (cos(yawRad) * dist).toFloat()
                val camY = targetY + 1.18f * distMult

                Matrix.setLookAtM(
                    snapshotView, 0,
                    camX, camY, camZ,
                    0f, targetY, 0.08f,
                    0f, 1f, 0f
                )
                Matrix.multiplyMM(snapshotVp, 0, snapshotProj, 0, snapshotView, 0)

                GLES30.glClearColor(0f, 0f, 0f, 0f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

                // Bright crisp three-point showroom studio lighting matching live garage
                litShader.use()
                litShader.setVec3("uSunDir", 0.52f, 0.70f, 0.50f)
                litShader.setVec3Color("uSunColor", 0xFFFFFAF0.toInt(), 1.48f)
                litShader.setVec3Color("uHemiSkyColor", 0xFFC2DCFC.toInt())
                litShader.setVec3Color("uHemiGroundColor", 0xFF1F2838.toInt())
                litShader.setVec3Color("uSkyTopColor", 0xFF0A1424.toInt())
                litShader.setVec3Color("uSkyHorizonColor", 0xFF233552.toInt())
                litShader.setFloat("uAmbientIntensity", 0.72f)
                litShader.setFloat("uWetness", 0f)
                litShader.setInt("uShadowEnabled", 0)
                litShader.setFloat("uShadowStrength", 0f)
                litShader.setFloat("uCarPaintBoost", 0f)
                litShader.setVec3("uCameraPos", camX, camY, camZ)
                litShader.setVec3Color("uFogColor", 0xFF0A1221.toInt())
                litShader.setFloat("uFogNear", 400f)
                litShader.setFloat("uFogFar", 800f)
                litShader.setFloat("uFogExpDensity", 0f)
                litShader.setFloat("uHeadlightStrength", 0f)
                litShader.setFloat("uStudioMode", 1.0f)
                litShader.setFloat("uSilhouette", 0.0f)
                litShader.setInt("uDetailedLighting", 1)
                litShader.setInt("uTunnelLightCount", 2)
                litShader.setVec3("uTunnelLightColor", 0.36f, 0.39f, 0.46f)
                litShader.setVec3("uTunnelLights[0]", 4.0f, 5.2f, 4.6f)
                litShader.setVec3("uTunnelLights[1]", -4.6f, 3.2f, -4.2f)

                val fakeRacer = RacerState(
                    id = "snap_${req.key}",
                    name = spec.name,
                    isPlayer = true,
                    carSpec = spec,
                    colorHex = spec.primaryHex,
                    y = 0f,
                    airHeight = 0f
                )
                carBuilder.drawCar(
                    litShader, unlitShader, fakeRacer,
                    snapshotVp,
                    isBraking = false,
                    wheelSpin = 0f,
                    steerAngle = 0.20f,
                    raceTime = 0f,
                    bumblebeeRatio = 0f,
                    isInTunnelOrNight = false,
                    isBumblebeeDashing = false,
                    headlightFlash = 0.35f,
                    drawGroundGlowPools = false,
                    sunShadowShift = 0.2f
                )

                readBuf.clear()
                GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
                GLES30.glReadPixels(0, 0, snapW, snapH, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, readBuf)
                readBuf.rewind()

                // Flip vertically from OpenGL bottom-up origin to Android top-down Bitmap
                for (y in 0 until snapH) {
                    val dstRow = (snapH - 1 - y) * rowBytes
                    readBuf.get(flipBytes, dstRow, rowBytes)
                }

                val bmp = Bitmap.createBitmap(snapW, snapH, Bitmap.Config.ARGB_8888)
                val packed = ByteBuffer.wrap(flipBytes)
                packed.rewind()
                bmp.copyPixelsFromBuffer(packed)
                CarSnapshotCache.complete(req.key, bmp)
            } catch (_: Throwable) {
                CarSnapshotCache.complete(req.key, null)
            }
        }

        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        fbo.unbind(screenWidth, screenHeight)
    }

    fun dispose() {
        trackMeshes?.dispose()
        trackMeshes = null
        if (::carBuilder.isInitialized) carBuilder.dispose()
        if (::trackBuilder.isInitialized) trackBuilder.dispose()
        powerUpVisuals?.dispose()
        powerUpVisuals = null
        if (::textures.isInitialized) textures.dispose()
        mirrorFbo?.dispose()
        mirrorFbo = null
        mirrorFboW = 0
        mirrorFboH = 0
        shadowMap?.dispose()
        shadowMap = null
        shadowMapSize = 0
        shadowMapFailedSize = 0
        shadowPassActive = false
        shadowMapReady = false
        sceneTarget?.dispose()
        sceneTarget = null
        snapshotFbo?.dispose()
        snapshotFbo = null
        snapshotReadBuf = null
        snapshotFlipBuf = null
        screenQuad?.dispose()
        screenQuad = null
        if (::litShader.isInitialized) litShader.dispose()
        if (::unlitShader.isInitialized) unlitShader.dispose()
        if (::skyShader.isInitialized) skyShader.dispose()
        quadShader?.dispose()
        quadShader = null
        presentShader?.dispose()
        presentShader = null
        shadowShader?.dispose()
        shadowShader = null
        initStage = 0
    }
}
