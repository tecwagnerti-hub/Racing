package com.example.combatroad.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FrameBufferObject(
    val width: Int = 512,
    val height: Int = 160
) {
    val fboId: Int
    val colorTextureId: Int
    private val depthRboId: Int

    init {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbos = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glGenRenderbuffers(1, rbos, 0)

        fboId = fbos[0]
        colorTextureId = texs[0]
        depthRboId = rbos[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, colorTextureId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, depthRboId)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, width, height)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D, colorTextureId, 0
        )
        GLES30.glFramebufferRenderbuffer(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
            GLES30.GL_RENDERBUFFER, depthRboId
        )

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    fun bind() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glScissor(0, 0, width, height)
    }

    fun unbind(screenWidth: Int, screenHeight: Int) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, screenWidth, screenHeight)
    }

    fun dispose() {
        GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
        GLES30.glDeleteTextures(1, intArrayOf(colorTextureId), 0)
        GLES30.glDeleteRenderbuffers(1, intArrayOf(depthRboId), 0)
    }
}

class ScreenQuad {
    private val vaoId: Int
    private val vboId: Int

    init {
        val data = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
             1f,  1f, 1f, 1f,
            -1f, -1f, 0f, 0f,
             1f,  1f, 1f, 1f,
            -1f,  1f, 0f, 1f
        )
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        vaoId = vaos[0]
        vboId = vbos[0]

        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(data)
        buf.position(0)
        GLES30.glBindVertexArray(vaoId)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glBindVertexArray(0)
    }

    fun dispose() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
    }
}

/**
 * Offscreen scene render target supporting dynamic resolution scaling and
 * runtime-switchable hardware MSAA (2x/4x) with automatic fallback when unsupported.
 * Resolves to a standard RGBA8 texture for fast blit or FXAA post-processing.
 */
class SceneRenderTarget {
    var width: Int = 0
        private set
    var height: Int = 0
        private set
    var activeMsaaSamples: Int = 0
        private set
    var maxSupportedSamples: Int = 0
        private set

    private var msaaFboId: Int = 0
    private var msaaColorRboId: Int = 0
    private var msaaDepthRboId: Int = 0

    private var resolveFboId: Int = 0
    var resolveColorTexId: Int = 0
        private set
    private var resolveDepthRboId: Int = 0

    private fun queryMaxSamples(): Int {
        val buf = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_MAX_SAMPLES, buf, 0)
        return buf[0].coerceAtLeast(0)
    }

    fun ensure(targetW: Int, targetH: Int, requestedSamples: Int): Boolean {
        val w = targetW.coerceAtLeast(64)
        val h = targetH.coerceAtLeast(64)
        if (maxSupportedSamples == 0) {
            maxSupportedSamples = queryMaxSamples()
        }
        val effectiveSamples = when {
            requestedSamples <= 1 || maxSupportedSamples < 2 -> 0
            requestedSamples >= 4 && maxSupportedSamples >= 4 -> 4
            else -> 2.coerceAtMost(maxSupportedSamples)
        }

        if (w == width && h == height && effectiveSamples == activeMsaaSamples && resolveFboId != 0) {
            return true
        }

        dispose()
        width = w
        height = h

        // Always create resolve FBO (color texture + optional depth RBO when MSAA is off)
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        resolveFboId = fbos[0]
        resolveColorTexId = texs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, resolveColorTexId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, resolveFboId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D, resolveColorTexId, 0
        )

        var msaaOk = false
        if (effectiveSamples >= 2) {
            val mFbo = IntArray(1)
            val mRbos = IntArray(2)
            GLES30.glGenFramebuffers(1, mFbo, 0)
            GLES30.glGenRenderbuffers(2, mRbos, 0)
            msaaFboId = mFbo[0]
            msaaColorRboId = mRbos[0]
            msaaDepthRboId = mRbos[1]

            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, msaaColorRboId)
            GLES30.glRenderbufferStorageMultisample(
                GLES30.GL_RENDERBUFFER, effectiveSamples, GLES30.GL_RGBA8, w, h
            )
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, msaaDepthRboId)
            GLES30.glRenderbufferStorageMultisample(
                GLES30.GL_RENDERBUFFER, effectiveSamples, GLES30.GL_DEPTH_COMPONENT24, w, h
            )

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, msaaFboId)
            GLES30.glFramebufferRenderbuffer(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_RENDERBUFFER, msaaColorRboId
            )
            GLES30.glFramebufferRenderbuffer(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_RENDERBUFFER, msaaDepthRboId
            )
            msaaOk = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
            if (!msaaOk) {
                GLES30.glDeleteFramebuffers(1, intArrayOf(msaaFboId), 0)
                GLES30.glDeleteRenderbuffers(2, intArrayOf(msaaColorRboId, msaaDepthRboId), 0)
                msaaFboId = 0
                msaaColorRboId = 0
                msaaDepthRboId = 0
            }
        }

        if (!msaaOk) {
            // Attach depth RBO directly to resolve FBO (non-MSAA path)
            val dRbo = IntArray(1)
            GLES30.glGenRenderbuffers(1, dRbo, 0)
            resolveDepthRboId = dRbo[0]
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, resolveDepthRboId)
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, w, h)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, resolveFboId)
            GLES30.glFramebufferRenderbuffer(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_RENDERBUFFER, resolveDepthRboId
            )
            activeMsaaSamples = 0
        } else {
            activeMsaaSamples = effectiveSamples
        }

        val resolveComplete = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return resolveComplete
    }

    fun bindForScene() {
        val target = if (activeMsaaSamples >= 2 && msaaFboId != 0) msaaFboId else resolveFboId
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, target)
        GLES30.glViewport(0, 0, width, height)
    }

    fun resolveIfNeeded() {
        if (activeMsaaSamples >= 2 && msaaFboId != 0 && resolveFboId != 0) {
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
            GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, msaaFboId)
            GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, resolveFboId)
            GLES30.glBlitFramebuffer(
                0, 0, width, height,
                0, 0, width, height,
                GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_NEAREST
            )
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }
    }

    fun dispose() {
        if (msaaFboId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(msaaFboId), 0)
            msaaFboId = 0
        }
        if (msaaColorRboId != 0 || msaaDepthRboId != 0) {
            GLES30.glDeleteRenderbuffers(2, intArrayOf(msaaColorRboId, msaaDepthRboId), 0)
            msaaColorRboId = 0
            msaaDepthRboId = 0
        }
        if (resolveFboId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(resolveFboId), 0)
            resolveFboId = 0
        }
        if (resolveColorTexId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(resolveColorTexId), 0)
            resolveColorTexId = 0
        }
        if (resolveDepthRboId != 0) {
            GLES30.glDeleteRenderbuffers(1, intArrayOf(resolveDepthRboId), 0)
            resolveDepthRboId = 0
        }
        width = 0
        height = 0
        activeMsaaSamples = 0
    }
}

/**
 * Depth-only offscreen shadow map for real-time directional sun shadows (OpenGL ES 3.0).
 * Uses GL_TEXTURE_COMPARE_MODE = NONE so shaders can run fast manual PCF filtering
 * reliably across Adreno, Mali, PowerVR, and emulator GPUs.
 */
class ShadowMap(val size: Int) {
    var fboId: Int = 0
        private set
    var depthTextureId: Int = 0
        private set
    val valid: Boolean

    init {
        while (GLES30.glGetError() != GLES30.GL_NO_ERROR) { /* clear stale GL errors */ }
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        fboId = fbos[0]
        depthTextureId = texs[0]

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthTextureId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            size, size, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_NONE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
            GLES30.GL_TEXTURE_2D, depthTextureId, 0
        )
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)

        var complete = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE &&
            GLES30.glGetError() == GLES30.GL_NO_ERROR
        if (!complete) {
            while (GLES30.glGetError() != GLES30.GL_NO_ERROR) { /* clear 24-bit attempt error */ }
            // Fallback to 16-bit depth for older/stricter mobile GPUs
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthTextureId)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT16,
                size, size, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_SHORT, null
            )
            GLES30.glFramebufferTexture2D(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_TEXTURE_2D, depthTextureId, 0
            )
            complete = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE &&
                GLES30.glGetError() == GLES30.GL_NO_ERROR
        }

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        valid = complete && fboId != 0 && depthTextureId != 0
        if (!valid) {
            dispose()
        }
    }

    fun bind() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, size, size)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glColorMask(false, false, false, false)
        GLES30.glDepthMask(true)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
    }

    fun unbind() {
        GLES30.glColorMask(true, true, true, true)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    fun dispose() {
        if (fboId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
            fboId = 0
        }
        if (depthTextureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(depthTextureId), 0)
            depthTextureId = 0
        }
    }
}
