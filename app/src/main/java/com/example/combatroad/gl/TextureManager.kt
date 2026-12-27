package com.example.combatroad.gl

import android.graphics.*
import android.opengl.GLES30
import android.opengl.GLUtils
import com.example.combatroad.model.PowerUpType
import kotlin.math.*
import kotlin.random.Random

class TextureManager {

    val asphaltTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createAsphaltBitmap(), repeat = true) }
    val curbTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCurbBitmap(), repeat = true) }
    val checkerTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCheckerBitmap(), repeat = true) }
    val boostArrowTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createBoostArrowBitmap(), repeat = false) }
    val chevronLeftTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createChevronBitmap(left = true), repeat = false) }
    val chevronRightTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createChevronBitmap(left = false), repeat = false) }
    val buildingFacadeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createBuildingFacadeBitmap(), repeat = true) }
    val rioBuildingFacadeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRioBuildingFacadeBitmap(), repeat = true) }
    val rioAsphaltTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRioAsphaltBitmap(), repeat = true) }
    val rioOceanTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRioOceanBitmap(), repeat = true) }
    val cyberBillboardTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCyberBillboardBitmap(), repeat = false) }
    val cyberBillboardAlt1TexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCyberBillboardAlt1Bitmap(), repeat = false) }
    val cyberBillboardAlt2TexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCyberBillboardAlt2Bitmap(), repeat = false) }
    val copacabanaTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCopacabanaBitmap(), repeat = true) }
    val shadowTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCarUnderbodyShadowBitmap(), repeat = false) }
    val glowDiscTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createSoftRadialBitmap(0xFFFFFFFF.toInt(), 0x00FFFFFF), repeat = false) }
    val headlightPoolTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createHeadlightPoolBitmap(), repeat = false) }
    val waterPuddleTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createWaterPuddleBitmap(), repeat = false) }
    val dirtRoadTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createDirtRoadBitmap(), repeat = true) }
    val gravelRoadTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createGravelRoadBitmap(), repeat = true) }
    val mudPuddleTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createMudPuddleBitmap(), repeat = true) }
    val herbieDecalTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createHerbieBitmap(), repeat = false) }
    val herbieDoorTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createHerbieDoorBitmap(), repeat = false) }
    val fuscaPlateTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createFuscaPlateBitmap(), repeat = false) }
    val racingStripeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRacingStripeBitmap(), repeat = false) }
    val unoGrilleTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createUnoGrilleBitmap(), repeat = false) }
    val unoTailTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createUnoTailBitmap(), repeat = false) }
    val mysteryMachineSideTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createMysteryMachineSideBitmap(), repeat = false) }
    val raceTaxiDoorTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRaceTaxiDoorBitmap(), repeat = false) }
    val astraTribalSideTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createAstraTribalSideBitmap(), repeat = false) }
    val kombosaPlateTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createKombosaPlateBitmap(), repeat = false) }
    val golfNextLevelSideTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createGolfNextLevelSideBitmap(), repeat = false) }
    val golfNextLevelHoodTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createGolfNextLevelHoodBitmap(), repeat = false) }
    val golfDarkShineSideTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createGolfDarkShineSideBitmap(), repeat = false) }
    val golfDarkShineHoodTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createGolfDarkShineHoodBitmap(), repeat = false) }
    val celtaRollCageRearTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createCeltaRollCageRearBitmap(), repeat = false) }

    val workshopFloorTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createWorkshopFloorBitmap(), repeat = true) }
    val workshopWallTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createWorkshopWallBitmap(), repeat = true) }
    val turntableDeckTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createTurntableDeckBitmap(), repeat = false) }
    val workshopBannerTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createWorkshopBannerBitmap(), repeat = false) }
    val streetPlateTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createStreetPlateBitmap(), repeat = false) }
    val autobotEmblemTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createAutobotEmblemBitmap(), repeat = false) }
    val ratPlateTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRatPlateBitmap(), repeat = false) }
    val rustPatinaTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRustPatinaBitmap(), repeat = true) }
    val rubberGrainTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRubberGrainBitmap(), repeat = true) }
    val ratRimDirtTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRatRimDirtBitmap(), repeat = true) }
    val bmwGtrSideLiveryTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createBmwGtrSideLiveryBitmap(), repeat = false) }
    val bmwGtrHoodLiveryTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createBmwGtrHoodLiveryBitmap(), repeat = false) }
    val subaruWrcSideTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createSubaruWrcSideBitmap(), repeat = false) }
    val skylineR34PlateTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createSkylineR34PlateBitmap(), repeat = false) }
    val audiRingsBadgeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createAudiRingsBadgeBitmap(), repeat = false) }
    val subaruPlateTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createSubaruPlateBitmap(), repeat = false) }
    val nsxTenseiPlateTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createNsxTenseiPlateBitmap(), repeat = false) }

    private val powerUpTexIds = mutableMapOf<PowerUpType, Int>()
    private val blurBagSlotTexIds = mutableMapOf<PowerUpType, Int>()
    val emptyBagSlotTexId: Int by lazy(LazyThreadSafetyMode.NONE) {
        uploadBitmap(createEmptyBlurBagTileBitmap(), repeat = false)
    }
    private val allTextures = mutableListOf<Int>()
    private val maxSupportedAnisotropy: Float by lazy(LazyThreadSafetyMode.NONE) {
        val ext = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        if (ext.contains("GL_EXT_texture_filter_anisotropic")) {
            val buf = FloatArray(1)
            GLES30.glGetFloatv(0x84FF, buf, 0) // GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT
            buf[0].coerceIn(1f, 8f)
        } else {
            1f
        }
    }
    private var activeAnisotropyCap: Float = 4f
    private var activeTrilinear: Boolean = true

    fun applyQuality(anisotropyCap: Float, trilinear: Boolean) {
        val clampedAniso = anisotropyCap.coerceIn(1f, maxSupportedAnisotropy)
        if (clampedAniso == activeAnisotropyCap && trilinear == activeTrilinear) return
        activeAnisotropyCap = clampedAniso
        activeTrilinear = trilinear
        val minFilter = if (trilinear) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR_MIPMAP_NEAREST
        for (i in 0 until allTextures.size) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, allTextures[i])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, minFilter)
            if (maxSupportedAnisotropy > 1.0f) {
                GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, 0x84FE, clampedAniso)
            }
        }
    }

    fun getPowerUpTexId(type: PowerUpType): Int =
        powerUpTexIds.getOrPut(type) { uploadBitmap(createPowerUpBadgeBitmap(type), repeat = false) }

    fun getBlurBagSlotTexId(type: PowerUpType): Int =
        blurBagSlotTexIds.getOrPut(type) { uploadBitmap(createBlurBagTileBitmap(type), repeat = false) }

    private fun uploadBitmap(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val id = ids[0]
        allTextures.add(id)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        val minFilter = if (activeTrilinear) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR_MIPMAP_NEAREST
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, minFilter)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        if (maxSupportedAnisotropy > 1.0f) {
            val aniso = activeAnisotropyCap.coerceIn(1f, maxSupportedAnisotropy)
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, 0x84FE, aniso) // GL_TEXTURE_MAX_ANISOTROPY_EXT
        }
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bitmap.recycle()
        return id
    }

    private fun createWorkshopFloorBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(26, 32, 42))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tiles = 4
        val tileSz = size / tiles.toFloat()
        val rng = Random(701)

        for (ty in 0 until tiles) {
            for (tx in 0 until tiles) {
                val x0 = tx * tileSz
                val y0 = ty * tileSz
                val shade = if ((tx + ty) % 2 == 0) 29 else 24
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(
                    x0, y0, x0 + tileSz, y0 + tileSz,
                    Color.rgb(shade + 4, shade + 9, shade + 17),
                    Color.rgb(shade - 2, shade + 2, shade + 9),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(x0 + 2f, y0 + 2f, x0 + tileSz - 2f, y0 + tileSz - 2f, p)
                p.shader = null

                // Subtle concrete / epoxy flake speckle per tile
                for (k in 0 until 260) {
                    val v = rng.nextInt(18, 62)
                    p.color = Color.argb(46, v, v + 4, v + 10)
                    val sx = x0 + 4f + rng.nextFloat() * (tileSz - 8f)
                    val sy = y0 + 4f + rng.nextFloat() * (tileSz - 8f)
                    c.drawRect(sx, sy, sx + 2.2f, sy + 2.2f, p)
                }

                // Chamfer bevel highlight & dark grout seam
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2f
                p.color = Color.argb(38, 148, 163, 184)
                c.drawRect(x0 + 3f, y0 + 3f, x0 + tileSz - 3f, y0 + tileSz - 3f, p)
                p.strokeWidth = 4f
                p.color = Color.rgb(12, 16, 22)
                c.drawRect(x0, y0, x0 + tileSz, y0 + tileSz, p)
            }
        }
        return bmp
    }

    private fun createWorkshopWallBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(24, 31, 44))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val panels = 4
        val pw = size / panels.toFloat()

        // Vertical ribbed acoustic/steel architectural wall panels
        for (i in 0 until panels) {
            val x0 = i * pw
            p.shader = LinearGradient(
                x0, 0f, x0 + pw, 0f,
                intArrayOf(
                    Color.rgb(17, 23, 34),
                    Color.rgb(31, 40, 56),
                    Color.rgb(36, 46, 64),
                    Color.rgb(26, 34, 48),
                    Color.rgb(15, 20, 30)
                ),
                floatArrayOf(0f, 0.14f, 0.50f, 0.86f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(x0, 0f, x0 + pw, size.toFloat(), p)
            p.shader = null

            // Subtle micro-ribs inside panel
            p.color = Color.argb(42, 10, 14, 22)
            for (r in 1..3) {
                val rx = x0 + r * (pw * 0.25f)
                c.drawRect(rx - 2f, 0f, rx + 2f, size.toFloat(), p)
            }
            // Edge highlight & dark seam
            p.color = Color.argb(45, 148, 163, 184)
            c.drawRect(x0 + 3f, 0f, x0 + 5f, size.toFloat(), p)
            p.color = Color.rgb(10, 14, 22)
            c.drawRect(x0, 0f, x0 + 2.5f, size.toFloat(), p)
        }
        // Horizontal panel seam + fastener rivets
        p.color = Color.rgb(11, 15, 24)
        c.drawRect(0f, 254f, size.toFloat(), 258f, p)
        p.color = Color.argb(70, 148, 163, 184)
        for (i in 0 until panels) {
            val x0 = i * pw
            for (ry in floatArrayOf(18f, 240f, 272f, 494f)) {
                c.drawCircle(x0 + 14f, ry, 2.5f, p)
                c.drawCircle(x0 + pw - 14f, ry, 2.5f, p)
            }
        }
        return bmp
    }

    private fun createTurntableDeckBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size * 0.5f
        val cy = size * 0.5f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Deep brushed carbon-slate turntable deck
        p.shader = RadialGradient(
            cx, cy, cx,
            intArrayOf(Color.rgb(30, 38, 50), Color.rgb(20, 26, 36), Color.rgb(13, 17, 25)),
            floatArrayOf(0f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null

        // Subtle brushed concentric rings
        p.style = Paint.Style.STROKE
        for (r in 24 until 246 step 6) {
            p.strokeWidth = 1.4f
            p.color = if ((r / 6) % 2 == 0) Color.argb(26, 148, 163, 184) else Color.argb(28, 4, 7, 14)
            c.drawCircle(cx, cy, r.toFloat(), p)
        }

        // Machined alloy trim rings & degree ticks near perimeter
        p.strokeWidth = 3f
        p.color = Color.argb(95, 148, 163, 184)
        c.drawCircle(cx, cy, 236f, p)
        p.strokeWidth = 2f
        p.color = Color.argb(70, 245, 158, 11)
        c.drawCircle(cx, cy, 214f, p)

        for (deg in 0 until 360 step 10) {
            val rad = deg * PI.toFloat() / 180f
            val rIn = if (deg % 30 == 0) 217f else 224f
            val rOut = 233f
            p.strokeWidth = if (deg % 30 == 0) 3.2f else 1.6f
            p.color = if (deg % 90 == 0) Color.argb(180, 245, 158, 11) else Color.argb(115, 148, 163, 184)
            c.drawLine(cx + cos(rad) * rIn, cy + sin(rad) * rIn, cx + cos(rad) * rOut, cy + sin(rad) * rOut, p)
        }

        // Twin anti-slip diamond-tread tire alignment runners
        p.style = Paint.Style.FILL
        for (rx in floatArrayOf(cx - 72f, cx + 72f)) {
            p.color = Color.argb(150, 12, 16, 24)
            c.drawRoundRect(RectF(rx - 26f, cy - 170f, rx + 26f, cy + 170f), 8f, 8f, p)
            p.color = Color.argb(65, 148, 163, 184)
            for (yOff in -152..152 step 16) {
                c.drawRect(rx - 18f, cy + yOff - 2f, rx + 18f, cy + yOff + 2f, p)
            }
            p.color = Color.argb(175, 245, 158, 11)
            c.drawRect(rx - 26f, cy - 165f, rx - 22f, cy + 165f, p)
            c.drawRect(rx + 22f, cy - 165f, rx + 26f, cy + 165f, p)
        }
        return bmp
    }

    private fun createWorkshopBannerBitmap(): Bitmap {
        val w = 512
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(17, 23, 35), Color.rgb(10, 14, 22), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Subtle checkered motorsport accent corner on left
        val cell = 16f
        for (row in 0 until 16) {
            for (col in 0 until 5) {
                if (row + col < 15) {
                    p.color = if ((row + col) % 2 == 0) Color.argb(40, 248, 250, 252) else Color.argb(22, 15, 23, 42)
                    c.drawRect(12f + col * cell, 12f + row * cell, 12f + (col + 1) * cell, 12f + (row + 1) * cell, p)
                }
            }
        }

        // Amber / metallic architectural frame
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.rgb(51, 65, 85)
        c.drawRect(8f, 8f, w - 8f, h - 8f, p)
        p.strokeWidth = 3f
        p.color = Color.rgb(217, 119, 6)
        c.drawRect(18f, 18f, w - 18f, h - 18f, p)

        // Motorsport title typography
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        p.color = Color.rgb(241, 245, 249)
        p.textSize = 54f
        p.letterSpacing = 0.08f
        c.drawText("APEX GARAGE", w * 0.5f, 112f, p)

        p.color = Color.rgb(245, 158, 11)
        c.drawRect(110f, 134f, w - 110f, 139f, p)

        p.color = Color.rgb(148, 163, 184)
        p.textSize = 22f
        p.letterSpacing = 0.14f
        c.drawText("TUNING  •  PERFORMANCE  •  MOTORSPORT", w * 0.5f, 178f, p)

        p.color = Color.rgb(56, 189, 248)
        p.textSize = 16f
        p.letterSpacing = 0.22f
        c.drawText("DIVISION 01  //  DYNO & CHASSIS BAY", w * 0.5f, 214f, p)
        return bmp
    }

    private fun createAsphaltBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 38, 46))
        val p = Paint()
        // Tire wear dark racing grooves across left and right lanes
        p.shader = LinearGradient(0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(44, 48, 58), Color.rgb(25, 28, 35), Color.rgb(40, 44, 54),
                Color.rgb(40, 44, 54), Color.rgb(25, 28, 35), Color.rgb(44, 48, 58)
            ),
            floatArrayOf(0f, 0.24f, 0.44f, 0.56f, 0.76f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null

        val rng = Random(42)
        // Fine aggregate mineral grain
        for (i in 0 until 6200) {
            val v = rng.nextInt(24, 86)
            p.color = Color.argb(85, v, v + 2, v + 6)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val sz = if (i % 5 == 0) 2.6f else 1.8f
            c.drawRect(x, y, x + sz, y + sz, p)
        }
        // Subtle longitudinal rubber marbling & hairline tar seam
        p.color = Color.argb(38, 12, 14, 20)
        for (k in 0 until 14) {
            val lx = 48f + rng.nextFloat() * (size - 96f)
            c.drawRect(lx, 0f, lx + rng.nextFloat() * 3.5f + 1f, size.toFloat(), p)
        }
        // Crisp white edge lines with slight inner shadow border
        p.color = Color.argb(75, 10, 14, 22)
        c.drawRect(6f, 0f, 24f, size.toFloat(), p)
        c.drawRect(size - 24f, 0f, size - 6f, size.toFloat(), p)
        p.color = Color.argb(235, 248, 250, 252)
        c.drawRect(8f, 0f, 21f, size.toFloat(), p)
        c.drawRect(size - 21f, 0f, size - 8f, size.toFloat(), p)
        // Amber dashed center line
        p.color = Color.argb(240, 250, 204, 21)
        c.drawRect(size * 0.5f - 6f, 28f, size * 0.5f + 6f, 212f, p)
        c.drawRect(size * 0.5f - 6f, 284f, size * 0.5f + 6f, 468f, p)
        return bmp
    }

    private fun createCurbBitmap(): Bitmap {
        val w = 128
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.rgb(245, 248, 252)
        c.drawRect(0f, 0f, w.toFloat(), h * 0.5f, p)
        p.color = Color.rgb(220, 32, 68)
        c.drawRect(0f, h * 0.5f, w.toFloat(), h.toFloat(), p)

        // Concrete aggregate + subtle rubber scuff streaks
        val rng = Random(77)
        for (i in 0 until 450) {
            p.color = Color.argb(32, 15, 23, 42)
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            c.drawRect(x, y, x + 2.5f, y + 2.5f, p)
        }
        p.color = Color.argb(36, 17, 24, 39)
        c.drawRect(18f, 24f, 42f, 230f, p)

        // Chamfered block joint & edge bevel shading
        p.color = Color.argb(72, 15, 23, 42)
        c.drawRect(0f, 0f, 12f, h.toFloat(), p)
        c.drawRect(w - 12f, 0f, w.toFloat(), h.toFloat(), p)
        p.color = Color.argb(90, 15, 23, 42)
        c.drawRect(0f, h * 0.5f - 2f, w.toFloat(), h * 0.5f + 2f, p)
        c.drawRect(0f, 0f, w.toFloat(), 3f, p)
        return bmp
    }

    private fun createCheckerBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val cell = size / 8f
        for (row in 0 until 8) {
            for (col in 0 until 8) {
                p.color = if ((row + col) % 2 == 0) Color.rgb(248, 250, 252) else Color.rgb(15, 23, 42)
                c.drawRect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell, p)
            }
        }
        // Top/bottom metallic gantry trim band
        p.color = Color.rgb(245, 158, 11)
        c.drawRect(0f, 0f, size.toFloat(), 10f, p)
        c.drawRect(0f, size - 10f, size.toFloat(), size.toFloat(), p)
        return bmp
    }

    private fun createCopacabanaBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(244, 245, 247))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(30, 34, 42)
        // Bold iconic Copacabana wavy Portuguese mosaic sweeping ALONG the avenue (y/V axis = road forward!)
        val bandSpacing = size / 3f
        val bandWidth = bandSpacing * 0.46f
        for (band in -1..4) {
            val baseX = band * bandSpacing
            val path = Path()
            for (y in 0..size step 8) {
                val x = baseX + sin(y / size.toFloat() * PI.toFloat() * 2f) * 34f
                if (y == 0) path.moveTo(x, y.toFloat()) else path.lineTo(x, y.toFloat())
            }
            for (y in size downTo 0 step 8) {
                val x = baseX + bandWidth + sin(y / size.toFloat() * PI.toFloat() * 2f) * 34f
                path.lineTo(x, y.toFloat())
            }
            path.close()
            c.drawPath(path, p)
        }
        // Subtle light mortar cobble joints for crisp low-poly stone readability
        p.color = Color.argb(30, 148, 163, 184)
        p.strokeWidth = 1.4f
        val step = 16f
        var row = 0
        var y = 0f
        while (y < size) {
            c.drawLine(0f, y, size.toFloat(), y, p)
            val xOff = if (row % 2 == 0) 0f else step * 0.5f
            var x = xOff
            while (x < size) {
                c.drawLine(x, y, x, min(size.toFloat(), y + step), p)
                x += step
            }
            row++
            y += step
        }
        // Crisp slate curb edge borders on sidewalk sides
        p.color = Color.rgb(44, 52, 64)
        c.drawRect(0f, 0f, 10f, size.toFloat(), p)
        c.drawRect(size - 10f, 0f, size.toFloat(), size.toFloat(), p)
        return bmp
    }

    private fun createBoostArrowBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Subtle glowing cyan energy pad backing with soft outer vignette
        p.shader = LinearGradient(
            0f, 0f, sz.toFloat(), 0f,
            intArrayOf(
                Color.argb(0, 14, 165, 233),
                Color.argb(90, 6, 182, 212),
                Color.argb(38, 14, 116, 144),
                Color.argb(90, 6, 182, 212),
                Color.argb(0, 14, 165, 233)
            ),
            floatArrayOf(0f, 0.14f, 0.50f, 0.86f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(8f, 10f, sz - 8f, sz - 10f, p)
        p.shader = null

        // Bright neon side rail borders framing the speed strip
        for (rx in floatArrayOf(20f, sz - 28f)) {
            p.color = Color.argb(120, 56, 189, 248)
            c.drawRoundRect(rx - 6f, 14f, rx + 14f, sz - 14f, 6f, 6f, p)
            p.color = Color.argb(245, 224, 242, 254)
            c.drawRoundRect(rx, 18f, rx + 8f, sz - 18f, 4f, 4f, p)
        }

        // 3 razor-sharp glowing chevrons pointing toward +y (v = 1.0 = +Z FORWARD on track!)
        val tipColors = intArrayOf(
            Color.rgb(56, 189, 248),
            Color.rgb(34, 211, 238),
            Color.rgb(254, 240, 138)
        )
        val glowColors = intArrayOf(
            Color.argb(135, 14, 165, 233),
            Color.argb(165, 34, 211, 238),
            Color.argb(185, 250, 204, 21)
        )
        for (k in 0 until 3) {
            val yBase = 24f + k * 68f
            val tipY = yBase + 72f
            val chevron = Path().apply {
                moveTo(38f, yBase + 18f)
                lineTo(128f, tipY)
                lineTo(218f, yBase + 18f)
                lineTo(192f, yBase)
                lineTo(128f, tipY - 30f)
                lineTo(64f, yBase)
                close()
            }
            // Outer additive glow pass
            p.style = Paint.Style.STROKE
            p.strokeWidth = 14f
            p.color = glowColors[k]
            c.drawPath(chevron, p)

            // Crisp neon body fill
            p.style = Paint.Style.FILL
            p.color = tipColors[k]
            c.drawPath(chevron, p)

            // Hot white-cyan leading edge highlight
            val core = Path().apply {
                moveTo(62f, yBase + 16f)
                lineTo(128f, tipY - 10f)
                lineTo(194f, yBase + 16f)
                lineTo(182f, yBase + 8f)
                lineTo(128f, tipY - 22f)
                lineTo(74f, yBase + 8f)
                close()
            }
            p.color = Color.argb(235, 255, 255, 255)
            c.drawPath(core, p)
        }
        return bmp
    }

    private fun createChevronBitmap(left: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(18, 22, 32))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Outer metallic sign frame
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10f
        p.color = Color.rgb(71, 85, 105)
        c.drawRect(6f, 6f, 250f, 250f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(250, 204, 21)
        val path = Path()
        if (left) {
            path.moveTo(192f, 36f); path.lineTo(72f, 128f); path.lineTo(192f, 220f)
            path.lineTo(148f, 220f); path.lineTo(36f, 128f); path.lineTo(148f, 36f); path.close()
        } else {
            path.moveTo(64f, 36f); path.lineTo(184f, 128f); path.lineTo(64f, 220f)
            path.lineTo(108f, 220f); path.lineTo(220f, 128f); path.lineTo(108f, 36f); path.close()
        }
        c.drawPath(path, p)
        return bmp
    }

    private fun createBuildingFacadeBitmap(): Bitmap {
        val w = 256
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(11, 18, 34))
        val p = Paint()
        // Sleek dark steel curtain-wall mullions
        p.color = Color.rgb(22, 34, 56)
        for (row in 0 until 20) {
            val slabY = 8f + row * 25f
            c.drawRect(0f, slabY + 18f, w.toFloat(), slabY + 23f, p)
        }
        // Subtle vertical neon edge accent strips
        p.color = Color.argb(120, 34, 211, 238)
        c.drawRect(2f, 0f, 6f, h.toFloat(), p)
        p.color = Color.argb(105, 236, 72, 153)
        c.drawRect(w - 6f, 0f, w - 2f, h.toFloat(), p)

        val rng = Random(137)
        for (row in 0 until 20) {
            val isSkyLobby = row == 6 || row == 13
            if (isSkyLobby) {
                p.color = Color.argb(210, 14, 165, 233)
                c.drawRect(8f, 10f + row * 25f, w - 8f, 22f + row * 25f, p)
                continue
            }
            for (col in 0 until 8) {
                val r = rng.nextFloat()
                val x = 10f + col * 30f
                val y = 9f + row * 25f
                p.color = Color.rgb(8, 12, 22)
                c.drawRect(x - 1f, y - 1f, x + 24f, y + 17f, p)
                p.color = when {
                    r < 0.16f -> Color.rgb(34, 211, 238)
                    r < 0.25f -> Color.rgb(244, 114, 182)
                    r < 0.50f -> Color.rgb(252, 211, 92)
                    r < 0.60f -> Color.rgb(167, 139, 250)
                    else -> Color.rgb(12, 20, 36)
                }
                c.drawRect(x, y, x + 23f, y + 16f, p)
                p.color = Color.argb(55, 255, 255, 255)
                c.drawRect(x, y + 14f, x + 23f, y + 16f, p)
            }
        }
        return bmp
    }

    private fun createCyberBillboardBitmap(): Bitmap {
        val w = 512
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.rgb(6, 182, 212), Color.rgb(217, 70, 239), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = Color.argb(232, 7, 10, 24)
        c.drawRect(14f, 14f, w - 14f, h - 14f, p)
        p.color = Color.argb(42, 34, 211, 238)
        for (sy in 20 until h - 20 step 7) c.drawRect(18f, sy.toFloat(), w - 18f, sy + 2f, p)
        // Cyber corner brackets
        p.color = Color.rgb(34, 211, 238)
        c.drawRect(22f, 22f, 92f, 28f, p); c.drawRect(22f, 22f, 28f, 68f, p)
        c.drawRect(w - 92f, h - 28f, w - 22f, h - 22f, p); c.drawRect(w - 28f, h - 68f, w - 22f, h - 22f, p)
        p.textSize = 66f; p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER
        p.color = Color.rgb(34, 211, 238)
        c.drawText("NEO-SHANGHAI", w * 0.5f, 114f, p)
        p.color = Color.rgb(244, 114, 182); p.textSize = 36f
        c.drawText("PUDONG CYBER GP · 2099", w * 0.5f, 174f, p)
        p.color = Color.rgb(250, 204, 21); p.textSize = 24f
        c.drawText("HYPER-DRIVE SECTOR 08", w * 0.5f, 214f, p)
        return bmp
    }

    private fun createCyberBillboardAlt1Bitmap(): Bitmap {
        val w = 512
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.rgb(236, 72, 153), Color.rgb(249, 115, 22), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = Color.argb(232, 18, 6, 26)
        c.drawRect(14f, 14f, w - 14f, h - 14f, p)
        // Glowing tech pulse bars
        p.color = Color.rgb(244, 63, 94)
        for (i in 0 until 8) {
            val bx = 38f + i * 24f
            val bh = 30f + ((i * 37) % 60)
            c.drawRect(bx, h - 32f - bh, bx + 14f, h - 32f, p)
        }
        p.color = Color.rgb(253, 224, 71); p.textSize = 62f; p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.RIGHT
        c.drawText("APEX DRIFT", w - 34f, 108f, p)
        p.color = Color.rgb(56, 189, 248); p.textSize = 36f
        c.drawText("NITRO TECH EXPO", w - 34f, 162f, p)
        p.color = Color.rgb(244, 114, 182); p.textSize = 26f
        c.drawText("LIVE SKYWAY ARENA", w - 34f, 206f, p)
        return bmp
    }

    private fun createCyberBillboardAlt2Bitmap(): Bitmap {
        val w = 512
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(16, 185, 129), Color.rgb(56, 189, 248), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = Color.argb(232, 6, 16, 28)
        c.drawRect(14f, 14f, w - 14f, h - 14f, p)
        // Holographic target circle motif
        p.style = Paint.Style.STROKE; p.strokeWidth = 6f; p.color = Color.rgb(52, 211, 153)
        c.drawCircle(96f, 128f, 64f, p)
        p.strokeWidth = 3f; p.color = Color.rgb(34, 211, 238)
        c.drawCircle(96f, 128f, 42f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(248, 250, 252); p.textSize = 58f; p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.LEFT
        c.drawText("TURBO-X", 184f, 110f, p)
        p.color = Color.rgb(52, 211, 153); p.textSize = 36f
        c.drawText("ZERO GRAVITY", 184f, 162f, p)
        p.color = Color.rgb(34, 211, 238); p.textSize = 26f
        c.drawText("NEO-SEOUL 8 · OPEN", 184f, 206f, p)
        return bmp
    }

    private fun createCarUnderbodyShadowBitmap(): Bitmap {
        val w = 128
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Wide soft ambient penumbra around the car footprint
        p.shader = RadialGradient(
            w * 0.5f, h * 0.5f, h * 0.49f,
            intArrayOf(Color.argb(175, 4, 7, 14), Color.argb(115, 4, 7, 14), Color.argb(32, 4, 7, 14), Color.TRANSPARENT),
            floatArrayOf(0f, 0.48f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.save()
        c.scale(0.52f, 1f, w * 0.5f, h * 0.5f)
        c.drawCircle(w * 0.5f, h * 0.5f, h * 0.49f, p)
        c.restore()
        // Smooth rectangular underbody occlusion core fading naturally at bumper/rocker edges
        p.shader = RadialGradient(
            w * 0.5f, h * 0.5f, h * 0.37f,
            intArrayOf(Color.argb(210, 0, 0, 0), Color.argb(145, 0, 0, 0), Color.argb(0, 0, 0, 0)),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(20f, 26f, w - 20f, h - 26f), 28f, 36f, p)
        // Soft diffused wheel contact shadows
        val wheelSpots = arrayOf(
            26f to 62f,
            (w - 26f) to 62f,
            26f to (h - 62f),
            (w - 26f) to (h - 62f)
        )
        for ((wx, wy) in wheelSpots) {
            p.shader = RadialGradient(
                wx, wy, 22f,
                intArrayOf(Color.argb(195, 0, 0, 0), Color.argb(90, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            c.save()
            c.scale(0.82f, 1.15f, wx, wy)
            c.drawCircle(wx, wy, 22f, p)
            c.restore()
        }
        p.shader = null
        return bmp
    }

    private fun createSoftRadialBitmap(innerColor: Int, outerColor: Int): Bitmap {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(64f, 64f, 62f, innerColor, outerColor, Shader.TileMode.CLAMP)
        c.drawCircle(64f, 64f, 62f, p)
        return bmp
    }

    private fun createWaterPuddleBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(64f, 64f, 58f,
            intArrayOf(Color.argb(215, 224, 242, 254), Color.argb(175, 56, 189, 248), Color.argb(0, 2, 132, 199)),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(64f, 64f, 58f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.argb(180, 240, 249, 255)
        c.drawCircle(64f, 64f, 44f, p)
        c.drawCircle(52f, 52f, 20f, p)
        return bmp
    }

    private fun createHeadlightPoolBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (xOrigin in floatArrayOf(sz * 0.41f, sz * 0.59f)) {
            val spread = sz * 0.38f
            val path = Path().apply {
                moveTo(xOrigin - 10f, sz - 4f)
                lineTo(xOrigin + 10f, sz - 4f)
                lineTo((xOrigin + spread).coerceAtMost(sz - 2f), 4f)
                lineTo((xOrigin - spread).coerceAtLeast(2f), 4f)
                close()
            }
            p.shader = LinearGradient(
                xOrigin, sz - 4f, xOrigin, 4f,
                intArrayOf(
                    Color.argb(235, 255, 252, 224),
                    Color.argb(140, 240, 248, 255),
                    Color.argb(0, 224, 242, 254)
                ),
                floatArrayOf(0f, 0.46f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(path, p)
        }
        p.shader = null
        return bmp
    }

    private fun createHerbieBitmap(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Iconic offset red-white-blue racing stripes running full hood length
        p.color = Color.rgb(210, 32, 39)
        c.drawRect(204f, 0f, 228f, sz.toFloat(), p)
        p.color = Color.rgb(245, 247, 250)
        c.drawRect(228f, 0f, 256f, sz.toFloat(), p)
        p.color = Color.rgb(29, 53, 138)
        c.drawRect(256f, 0f, 304f, sz.toFloat(), p)

        // Centered white roundel with crisp black outline & slanted bold "53"
        val cx = 256f
        val cy = 232f
        val r = 112f
        p.color = Color.rgb(246, 248, 251)
        c.drawCircle(cx, cy, r, p)
        p.color = Color.rgb(18, 20, 26)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10f
        c.drawCircle(cx, cy, r - 4f, p)

        c.save()
        c.skew(-0.14f, 0f)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(14, 16, 22)
        p.textSize = 136f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        c.drawText("53", cx + 28f, cy + 46f, p)
        c.restore()
        return bmp
    }

    private fun createHerbieDoorBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(246, 248, 251)
        c.drawCircle(128f, 128f, 108f, p)
        p.color = Color.rgb(18, 20, 26)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 9f
        c.drawCircle(128f, 128f, 104f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(14, 16, 22)
        p.textSize = 124f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        c.drawText("53", 128f, 172f, p)
        return bmp
    }

    private fun createFuscaPlateBitmap(): Bitmap {
        val w = 512
        val h = 176
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // White Mercosul plate base
        p.color = Color.rgb(241, 245, 249)
        c.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 14f, 14f, p)
        // Top Mercosul royal blue bar
        p.color = Color.rgb(22, 58, 138)
        c.drawRoundRect(RectF(4f, 4f, w - 4f, 48f), 14f, 14f, p)
        c.drawRect(4f, 24f, w - 4f, 50f, p)
        // BRASIL label & mini flag
        p.color = Color.WHITE
        p.textSize = 26f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        c.drawText("BRASIL", w * 0.5f, 36f, p)
        p.color = Color.rgb(22, 163, 74)
        c.drawRect(w - 64f, 12f, w - 20f, 40f, p)
        p.color = Color.rgb(250, 204, 21)
        c.drawCircle(w - 42f, 26f, 9f, p)
        // Outer dark border & mounting bolts
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.rgb(30, 41, 59)
        c.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 12f, 12f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(100, 116, 139)
        c.drawCircle(32f, 66f, 6f, p)
        c.drawCircle(w - 32f, 66f, 6f, p)
        // Plate registration number
        p.color = Color.rgb(15, 23, 42)
        p.textSize = 86f
        p.letterSpacing = 0.06f
        c.drawText("RLS1A20", w * 0.5f + 6f, 138f, p)
        return bmp
    }

    private fun createRacingStripeBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint()
        p.color = Color.argb(242, 248, 250, 252)
        c.drawRect(88f, 0f, 116f, sz.toFloat(), p)
        c.drawRect(140f, 0f, 168f, sz.toFloat(), p)
        // Subtle pinstripe borders
        p.color = Color.argb(180, 226, 232, 240)
        c.drawRect(80f, 0f, 84f, sz.toFloat(), p)
        c.drawRect(172f, 0f, 176f, sz.toFloat(), p)
        return bmp
    }

    private fun createUnoGrilleBitmap(): Bitmap {
        val w = 256
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(22, 24, 29))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(11, 16, 26)
        for (row in 0 until 5) {
            c.drawRect(10f, 16f + row * 21f, w - 10f, 27f + row * 21f, p)
        }
        // Classic 5 slanted Fiat/Uno silver bars
        p.color = Color.rgb(226, 232, 240)
        p.strokeWidth = 8.5f
        for (i in 0 until 5) {
            val x = 72f + i * 26f
            c.drawLine(x - 12f, 100f, x + 12f, 28f, p)
        }
        return bmp
    }

    private fun createUnoTailBitmap(): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.rgb(239, 68, 68); c.drawRect(0f, 0f, sz.toFloat(), 44f, p)
        p.color = Color.rgb(245, 158, 11); c.drawRect(0f, 44f, sz.toFloat(), 88f, p)
        p.color = Color.rgb(241, 245, 249); c.drawRect(0f, 88f, sz.toFloat(), sz.toFloat(), p)
        p.color = Color.argb(65, 15, 23, 42)
        for (ry in 12 until sz step 14) c.drawRect(0f, ry.toFloat(), sz.toFloat(), ry + 3f, p)
        p.color = Color.rgb(24, 24, 27); p.style = Paint.Style.STROKE; p.strokeWidth = 5f
        c.drawRect(2.5f, 2.5f, sz - 2.5f, sz - 2.5f, p)
        return bmp
    }

    private fun createMysteryMachineSideBitmap(): Bitmap {
        val w = 512
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Turquoise base
        c.drawColor(Color.rgb(6, 182, 212))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Wavy lime-green Mystery Machine band across the side
        val wave = Path().apply {
            moveTo(0f, 16f)
            lineTo(w.toFloat(), 16f)
            lineTo(w.toFloat(), 96f)
            cubicTo(w * 0.78f, 54f, w * 0.68f, 148f, w * 0.50f, 148f)
            cubicTo(w * 0.30f, 148f, w * 0.22f, 56f, 0f, 82f)
            close()
        }
        p.color = Color.rgb(132, 204, 22)
        c.drawPath(wave, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.color = Color.rgb(15, 23, 42)
        c.drawPath(wave, p)

        // Orange 5-petal hippie flowers at front & rear quarters
        fun drawFlower(fx: Float, fy: Float, r: Float) {
            p.style = Paint.Style.FILL
            p.color = Color.rgb(249, 115, 22)
            for (k in 0 until 5) {
                val ang = k * PI.toFloat() * 0.4f - 0.3f
                val px = fx + cos(ang) * r * 0.78f
                val py = fy + sin(ang) * r * 0.78f
                c.drawCircle(px, py, r * 0.56f, p)
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f
            p.color = Color.rgb(15, 23, 42)
            c.drawCircle(fx, fy, r * 0.22f, p)
            p.style = Paint.Style.FILL
            p.color = Color.rgb(132, 204, 22)
            c.drawCircle(fx, fy, r * 0.22f, p)
        }
        drawFlower(78f, 68f, 24f)
        drawFlower(432f, 78f, 26f)

        // Stylized "THE MYSTERY MACHINE" badge text in center
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        p.color = Color.rgb(15, 23, 42)
        p.textSize = 26f
        c.drawText("THE MYSTERY", w * 0.5f + 2f, 76f, p)
        c.drawText("MACHINE", w * 0.5f + 2f, 108f, p)
        p.color = Color.rgb(249, 115, 22)
        c.drawText("THE MYSTERY", w * 0.5f, 74f, p)
        c.drawText("MACHINE", w * 0.5f, 106f, p)
        return bmp
    }

    private fun createRaceTaxiDoorBitmap(): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(248, 250, 252)
        c.drawCircle(64f, 64f, 54f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4.5f
        p.color = Color.rgb(17, 24, 39)
        c.drawCircle(64f, 64f, 51f, p)
        c.save()
        c.skew(-0.12f, 0f)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(17, 24, 39)
        p.textSize = 72f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        c.drawText("5", 72f, 90f, p)
        c.restore()
        return bmp
    }

    private fun createAstraTribalSideBitmap(): Bitmap {
        val w = 512
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, Color.rgb(29, 78, 216), Color.rgb(56, 189, 248), Shader.TileMode.CLAMP)
        val blades = listOf(
            Path().apply {
                moveTo(30f, 96f); quadTo(180f, 44f, 470f, 52f); quadTo(270f, 78f, 440f, 118f); quadTo(210f, 96f, 64f, 124f); close()
            },
            Path().apply {
                moveTo(110f, 54f); quadTo(250f, 18f, 488f, 24f); quadTo(340f, 48f, 420f, 66f); quadTo(250f, 52f, 110f, 54f); close()
            },
            Path().apply {
                moveTo(80f, 134f); quadTo(220f, 112f, 385f, 136f); quadTo(255f, 146f, 120f, 148f); close()
            }
        )
        for (path in blades) c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f
        p.color = Color.rgb(15, 23, 42)
        for (path in blades) c.drawPath(path, p)
        return bmp
    }

    private fun createKombosaPlateBitmap(): Bitmap {
        val w = 512
        val h = 176
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(250, 204, 21)
        c.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 14f, 14f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 7f
        p.color = Color.rgb(24, 24, 27)
        c.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 12f, 12f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(15, 18, 24)
        p.textSize = 84f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        p.letterSpacing = 0.05f
        c.drawText("KOMBOSA", w * 0.5f, 120f, p)
        return bmp
    }

    private fun createStreetPlateBitmap(): Bitmap {
        val w = 512
        val h = 176
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(241, 245, 249)
        c.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 14f, 14f, p)
        p.color = Color.rgb(22, 58, 138)
        c.drawRoundRect(RectF(4f, 4f, w - 4f, 46f), 14f, 14f, p)
        c.drawRect(4f, 24f, w - 4f, 48f, p)
        p.color = Color.WHITE
        p.textSize = 24f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        c.drawText("BRASIL", w * 0.5f, 34f, p)
        p.color = Color.rgb(22, 163, 74)
        c.drawRect(w - 62f, 12f, w - 20f, 38f, p)
        p.color = Color.rgb(250, 204, 21)
        c.drawCircle(w - 41f, 25f, 8.5f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.rgb(30, 41, 59)
        c.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 12f, 12f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(15, 23, 42)
        p.textSize = 84f
        p.letterSpacing = 0.06f
        c.drawText("APX2E26", w * 0.5f + 4f, 138f, p)
        return bmp
    }

    private fun createGolfNextLevelSideBitmap(): Bitmap {
        val w = 512
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Left of texture = front (+Z), Right of texture = rear (-Z): chevrons point forward (left)
        val chevrons = listOf(
            Pair(90f, Color.rgb(100, 116, 139)),
            Pair(185f, Color.rgb(24, 28, 36)),
            Pair(280f, Color.rgb(20, 24, 30))
        )
        for ((xStart, fillCol) in chevrons) {
            val path = Path().apply {
                moveTo(xStart + 58f, 10f)
                lineTo(xStart, 80f)
                lineTo(xStart + 58f, 150f)
                lineTo(xStart + 106f, 150f)
                lineTo(xStart + 48f, 80f)
                lineTo(xStart + 106f, 10f)
                close()
            }
            p.style = Paint.Style.FILL
            p.color = fillCol
            c.drawPath(path, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 4f
            p.color = Color.rgb(220, 38, 38)
            c.drawLine(xStart + 58f, 10f, xStart, 80f, p)
            c.drawLine(xStart, 80f, xStart + 58f, 150f, p)
        }
        // Solid gloss-black rear quarter wrap matching Next Level 2018 photo
        p.style = Paint.Style.FILL
        p.color = Color.rgb(17, 20, 26)
        val rearWrap = Path().apply {
            moveTo(410f, 0f)
            lineTo(w.toFloat(), 0f)
            lineTo(w.toFloat(), h.toFloat())
            lineTo(356f, h.toFloat())
            close()
        }
        c.drawPath(rearWrap, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4.5f
        p.color = Color.rgb(220, 38, 38)
        c.drawLine(410f, 0f, 356f, h.toFloat(), p)
        return bmp
    }

    private fun createGolfNextLevelHoodBitmap(): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint()
        p.color = Color.rgb(71, 85, 105)
        c.drawRect(56f, 0f, 70f, sz.toFloat(), p)
        p.color = Color.rgb(220, 38, 38)
        c.drawRect(71f, 0f, 76f, sz.toFloat(), p)
        return bmp
    }

    private fun createGolfDarkShineSideBitmap(): Bitmap {
        val w = 512
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val neonYellow = Color.rgb(234, 212, 24)
        p.color = neonYellow
        // Slanted diagonal stripe across door + rear quarter wrap (photo 4)
        val stripe1 = Path().apply {
            moveTo(190f, 16f)
            lineTo(234f, 16f)
            lineTo(314f, h.toFloat())
            lineTo(266f, h.toFloat())
            close()
        }
        c.drawPath(stripe1, p)
        val rearQuarter = Path().apply {
            moveTo(310f, 0f)
            lineTo(w.toFloat(), 0f)
            lineTo(w.toFloat(), h.toFloat())
            lineTo(382f, h.toFloat())
            close()
        }
        c.drawPath(rearQuarter, p)
        // Thin horizontal yellow beltline dash + rocker trim
        c.drawRect(70f, 44f, 340f, 54f, p)
        c.drawRect(130f, 134f, 390f, 148f, p)
        return bmp
    }

    private fun createGolfDarkShineHoodBitmap(): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint()
        p.color = Color.rgb(234, 212, 24)
        c.drawRect(44f, 0f, 58f, sz.toFloat(), p)
        c.drawRect(66f, 0f, 78f, sz.toFloat(), p)
        return bmp
    }

    private fun createCeltaRollCageRearBitmap(): Bitmap {
        val w = 256
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Yellow tubular X-brace + top hoop visible inside rear Celta hatch window (photo 5)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 11f
        p.strokeCap = Paint.Cap.ROUND
        p.color = Color.argb(215, 250, 204, 21)
        c.drawLine(46f, 18f, 210f, 114f, p)
        c.drawLine(210f, 18f, 46f, 114f, p)
        p.strokeWidth = 10f
        c.drawLine(36f, 18f, 220f, 18f, p)
        c.drawLine(38f, 18f, 30f, 116f, p)
        c.drawLine(218f, 18f, 226f, 116f, p)
        return bmp
    }

    private fun createPowerUpBadgeBitmap(type: PowerUpType): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        c.scale(0.5f, 0.5f)
        val cx = 128f
        val cy = 128f

        val (coreColor, rimColor, glowColor) = powerUpPalette(type)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Outer radial halo
        p.shader = RadialGradient(cx, cy, cx * 0.96f,
            intArrayOf(Color.argb(235, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)), Color.argb(180, Color.red(coreColor), Color.green(coreColor), Color.blue(coreColor)), Color.TRANSPARENT),
            floatArrayOf(0.55f, 0.80f, 1.0f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, cx * 0.96f, p)
        p.shader = null

        // Clean circular Blur-style medallion body
        p.shader = RadialGradient(cx, cy - 18f, cx * 0.72f, coreColor, Color.rgb(10, 15, 28), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, cx * 0.72f, p)
        p.shader = null

        // Crisp neon medallion border
        p.style = Paint.Style.STROKE
        p.strokeWidth = 9f
        p.color = rimColor
        c.drawCircle(cx, cy, cx * 0.72f, p)
        p.strokeWidth = 3f
        p.color = Color.argb(140, 255, 255, 255)
        c.drawCircle(cx, cy, cx * 0.62f, p)

        // Custom Vector Glyph per PowerUp (zero ASCII text!)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        when (type) {
            PowerUpType.NITRO -> {
                // Twin-chevron jet flames
                val f1 = Path().apply {
                    moveTo(cx, 54f); lineTo(180f, 114f); lineTo(156f, 134f); lineTo(cx, 88f); lineTo(100f, 134f); lineTo(76f, 114f); close()
                }
                val f2 = Path().apply {
                    moveTo(cx, 108f); lineTo(184f, 172f); lineTo(158f, 192f); lineTo(cx, 144f); lineTo(98f, 192f); lineTo(72f, 172f); close()
                }
                c.drawPath(f1, p)
                p.color = Color.rgb(254, 240, 138)
                c.drawPath(f2, p)
            }
            PowerUpType.SHUNT -> {
                // Hadouken energy discharge orb + sweeping heat wave rings
                p.shader = RadialGradient(cx, cy, 48f, Color.WHITE, Color.rgb(255, 80, 55), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, 46f, p)
                p.shader = null
                p.style = Paint.Style.STROKE; p.strokeWidth = 9f; p.strokeCap = Paint.Cap.ROUND
                p.color = Color.rgb(254, 226, 226)
                c.drawArc(RectF(cx - 72f, cy - 72f, cx + 72f, cy + 72f), -135f, 95f, false, p)
                c.drawArc(RectF(cx - 72f, cy - 72f, cx + 72f, cy + 72f), 45f, 95f, false, p)
                p.strokeWidth = 6f; p.color = Color.WHITE
                c.drawCircle(cx, cy, 24f, p)
            }
            PowerUpType.BARGE -> {
                // Dark purple expanding heat-wave energy field ripples
                p.style = Paint.Style.FILL
                p.shader = RadialGradient(cx, cy, 52f, Color.argb(230, 192, 132, 252), Color.argb(40, 88, 28, 135), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, 46f, p)
                p.shader = null
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = 7f
                p.color = Color.argb(235, 233, 213, 255)
                c.drawCircle(cx, cy, 24f, p)
                p.strokeWidth = 6f
                p.color = Color.argb(190, 192, 132, 252)
                c.drawCircle(cx, cy, 46f, p)
                p.strokeWidth = 5f
                p.color = Color.argb(145, 168, 85, 247)
                c.drawCircle(cx, cy, 66f, p)
                p.style = Paint.Style.FILL
                p.color = Color.WHITE
                c.drawCircle(cx, cy, 10f, p)
            }
            PowerUpType.SHIELD -> {
                // Crest buckler shield + inner cross glint
                val shield = Path().apply {
                    moveTo(cx, 58f); lineTo(186f, 84f); lineTo(176f, 152f); lineTo(cx, 204f); lineTo(80f, 152f); lineTo(70f, 84f); close()
                }
                c.drawPath(shield, p)
                p.color = Color.rgb(59, 130, 246)
                c.drawRect(cx - 8f, 92f, cx + 8f, 166f, p)
                c.drawRect(94f, 118f, 162f, 134f, p)
            }
            PowerUpType.BOLT -> {
                // Triple lightning prongs
                for (offsetX in floatArrayOf(-38f, 0f, 38f)) {
                    val s = if (offsetX == 0f) 1f else 0.78f
                    val bx = cx + offsetX
                    val bolt = Path().apply {
                        moveTo(bx + 14f * s, 56f + (1f - s) * 35f)
                        lineTo(bx - 18f * s, 124f)
                        lineTo(bx + 4f * s, 124f)
                        lineTo(bx - 14f * s, 198f - (1f - s) * 35f)
                        lineTo(bx + 22f * s, 116f)
                        lineTo(bx - 2f * s, 116f)
                        close()
                    }
                    c.drawPath(bolt, p)
                }
            }
            PowerUpType.MINE -> {
                // Cosmic glowing miniature Sun with solar corona rays
                val sunPath = Path()
                for (i in 0 until 20) {
                    val r = if (i % 2 == 0) 76f else 44f
                    val ang = (i * PI.toFloat() / 10f) - PI.toFloat() * 0.5f
                    val px = cx + cos(ang) * r; val py = cy + sin(ang) * r
                    if (i == 0) sunPath.moveTo(px, py) else sunPath.lineTo(px, py)
                }
                sunPath.close()
                p.color = Color.rgb(255, 224, 130)
                c.drawPath(sunPath, p)
                p.shader = RadialGradient(cx, cy, 46f, Color.WHITE, Color.rgb(255, 107, 0), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, 44f, p)
                p.shader = null
            }
            PowerUpType.REPAIR -> {
                // Bold rounded medical repair cross
                c.drawRoundRect(RectF(cx - 20f, 68f, cx + 20f, 188f), 10f, 10f, p)
                c.drawRoundRect(RectF(68f, cy - 20f, 188f, cy + 20f), 10f, 10f, p)
            }
            PowerUpType.SNOWBALL -> {
                // Crisp 6-branch crystalline snowflake
                p.style = Paint.Style.STROKE; p.strokeWidth = 10f; p.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 3) {
                    val ang = i * PI.toFloat() / 3f
                    val dx = cos(ang) * 64f; val dy = sin(ang) * 64f
                    c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p)
                }
                p.strokeWidth = 7f
                for (i in 0 until 6) {
                    val ang = i * PI.toFloat() / 3f
                    val tx = cx + cos(ang) * 44f; val ty = cy + sin(ang) * 44f
                    c.drawLine(tx, ty, tx + cos(ang + 0.7f) * 20f, ty + sin(ang + 0.7f) * 20f, p)
                    c.drawLine(tx, ty, tx + cos(ang - 0.7f) * 20f, ty + sin(ang - 0.7f) * 20f, p)
                }
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, 14f, p)
            }
        }
        return bmp
    }

    private fun powerUpPalette(type: PowerUpType): Triple<Int, Int, Int> = when (type) {
        PowerUpType.NITRO -> Triple(Color.rgb(34, 197, 94), Color.rgb(134, 239, 172), Color.rgb(20, 83, 45))       // Verde
        PowerUpType.SHUNT -> Triple(Color.rgb(239, 68, 68), Color.rgb(252, 165, 165), Color.rgb(127, 29, 29))      // Vermelho (Descarga)
        PowerUpType.BARGE -> Triple(Color.rgb(88, 28, 135), Color.rgb(168, 85, 247), Color.rgb(59, 7, 100))       // Roxo escuro (Choque)
        PowerUpType.SHIELD -> Triple(Color.rgb(203, 213, 225), Color.rgb(248, 250, 252), Color.rgb(100, 116, 139)) // Branco cinzento
        PowerUpType.BOLT -> Triple(Color.rgb(192, 132, 252), Color.rgb(233, 213, 255), Color.rgb(107, 33, 168))    // Roxinho clarinho
        PowerUpType.MINE -> Triple(Color.rgb(255, 107, 0), Color.rgb(253, 186, 116), Color.rgb(154, 52, 18))       // Laranja forte (Mina Solar)
        PowerUpType.REPAIR -> Triple(Color.rgb(254, 240, 138), Color.rgb(254, 249, 195), Color.rgb(161, 98, 7))    // Amarelo clarinho
        PowerUpType.SNOWBALL -> Triple(Color.rgb(125, 211, 252), Color.rgb(224, 242, 254), Color.rgb(14, 116, 144)) // Azul claro
    }

    /**
     * Translucent rounded-square neon glass slot matching the reference Blur rear-bumper HUD.
     */
    private fun createBlurBagTileBitmap(type: PowerUpType): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        c.scale(0.5f, 0.5f)
        val cx = 128f
        val cy = 128f
        val (coreColor, rimColor, glowColor) = powerUpPalette(type)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val outerGlowRect = RectF(6f, 6f, 250f, 250f)
        val tileRect = RectF(16f, 16f, 240f, 240f)
        val innerRect = RectF(24f, 24f, 232f, 232f)
        val corner = 46f

        // Soft outer neon bloom halo
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx, cy, 127f,
            intArrayOf(
                Color.argb(160, Color.red(coreColor), Color.green(coreColor), Color.blue(coreColor)),
                Color.argb(78, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.58f, 0.82f, 1.0f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(outerGlowRect, corner + 8f, corner + 8f, p)
        p.shader = null

        // Frosted translucent neon glass body (bright bottom edge glow like Blur reference!)
        p.shader = LinearGradient(
            cx, 16f, cx, 240f,
            intArrayOf(
                Color.argb(122, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                Color.argb(185, Color.red(coreColor), Color.green(coreColor), Color.blue(coreColor)),
                Color.argb(225, Color.red(rimColor), Color.green(rimColor), Color.blue(rimColor))
            ),
            floatArrayOf(0.0f, 0.62f, 1.0f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(tileRect, corner, corner, p)
        p.shader = null

        // Upper specular glass sheen
        p.shader = LinearGradient(cx, 20f, cx, 114f, Color.argb(115, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(26f, 22f, 230f, 114f), corner - 8f, corner - 8f, p)
        p.shader = null

        // Outer bright rounded-square neon rim + thin inner white glass highlight
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10f
        p.color = rimColor
        c.drawRoundRect(tileRect, corner, corner, p)
        p.strokeWidth = 3.5f
        p.color = Color.argb(175, 255, 255, 255)
        c.drawRoundRect(innerRect, corner - 8f, corner - 8f, p)

        // Centered crisp glowing white power-up silhouette (enlarged to fill glass tile)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        drawPowerUpGlyphScaled(c, p, type, cx, cy, 1.06f)
        return bmp
    }

    private fun createEmptyBlurBagTileBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        c.scale(0.5f, 0.5f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tileRect = RectF(22f, 22f, 234f, 234f)
        val corner = 46f
        p.style = Paint.Style.FILL
        p.color = Color.argb(44, 226, 232, 240)
        c.drawRoundRect(tileRect, corner, corner, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.argb(135, 226, 232, 240)
        c.drawRoundRect(tileRect, corner, corner, p)
        return bmp
    }

    private fun drawPowerUpGlyphScaled(c: Canvas, p: Paint, type: PowerUpType, cx: Float, cy: Float, scale: Float) {
        c.save()
        c.translate(cx, cy)
        c.scale(scale, scale)
        c.translate(-cx, -cy)
        when (type) {
            PowerUpType.NITRO -> {
                val f1 = Path().apply {
                    moveTo(cx, 54f); lineTo(182f, 114f); lineTo(156f, 134f); lineTo(cx, 88f); lineTo(100f, 134f); lineTo(74f, 114f); close()
                }
                val f2 = Path().apply {
                    moveTo(cx, 108f); lineTo(184f, 174f); lineTo(158f, 194f); lineTo(cx, 144f); lineTo(98f, 194f); lineTo(72f, 174f); close()
                }
                c.drawPath(f1, p); c.drawPath(f2, p)
            }
            PowerUpType.SHUNT -> {
                c.drawCircle(cx, cy, 42f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 10f; p.strokeCap = Paint.Cap.ROUND
                c.drawArc(RectF(cx - 68f, cy - 68f, cx + 68f, cy + 68f), -135f, 95f, false, p)
                c.drawArc(RectF(cx - 68f, cy - 68f, cx + 68f, cy + 68f), 45f, 95f, false, p)
                p.style = Paint.Style.FILL
            }
            PowerUpType.BARGE -> {
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = 9f; c.drawCircle(cx, cy, 24f, p)
                p.strokeWidth = 8f; c.drawCircle(cx, cy, 48f, p)
                p.strokeWidth = 6f; c.drawCircle(cx, cy, 70f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, 10f, p)
            }
            PowerUpType.SHIELD -> {
                val shield = Path().apply {
                    moveTo(cx, 58f); lineTo(186f, 84f); lineTo(176f, 152f); lineTo(cx, 204f); lineTo(80f, 152f); lineTo(70f, 84f); close()
                }
                c.drawPath(shield, p)
            }
            PowerUpType.BOLT -> {
                for (offsetX in floatArrayOf(-38f, 0f, 38f)) {
                    val s = if (offsetX == 0f) 1f else 0.78f
                    val bx = cx + offsetX
                    val bolt = Path().apply {
                        moveTo(bx + 14f * s, 56f + (1f - s) * 35f)
                        lineTo(bx - 18f * s, 124f)
                        lineTo(bx + 4f * s, 124f)
                        lineTo(bx - 14f * s, 198f - (1f - s) * 35f)
                        lineTo(bx + 22f * s, 116f)
                        lineTo(bx - 2f * s, 116f)
                        close()
                    }
                    c.drawPath(bolt, p)
                }
            }
            PowerUpType.MINE -> {
                val sunPath = Path()
                for (i in 0 until 20) {
                    val r = if (i % 2 == 0) 76f else 44f
                    val ang = (i * PI.toFloat() / 10f) - PI.toFloat() * 0.5f
                    val px = cx + cos(ang) * r; val py = cy + sin(ang) * r
                    if (i == 0) sunPath.moveTo(px, py) else sunPath.lineTo(px, py)
                }
                sunPath.close(); c.drawPath(sunPath, p)
            }
            PowerUpType.REPAIR -> {
                c.drawRoundRect(RectF(cx - 20f, 68f, cx + 20f, 188f), 10f, 10f, p)
                c.drawRoundRect(RectF(68f, cy - 20f, 188f, cy + 20f), 10f, 10f, p)
            }
            PowerUpType.SNOWBALL -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = 10f; p.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 3) {
                    val ang = i * PI.toFloat() / 3f
                    val dx = cos(ang) * 64f; val dy = sin(ang) * 64f
                    c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p)
                }
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, 16f, p)
            }
        }
        c.restore()
    }

    private fun createAutobotEmblemBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = sz * 0.5f

        // Outer Autobot shield silhouette
        val shield = Path().apply {
            moveTo(22f, 24f)
            lineTo(74f, 34f)
            quadTo(cx, 10f, 182f, 34f)
            lineTo(234f, 24f)
            lineTo(212f, 128f)
            lineTo(202f, 134f)
            lineTo(206f, 200f)
            lineTo(170f, 238f)
            lineTo(86f, 238f)
            lineTo(50f, 200f)
            lineTo(54f, 134f)
            lineTo(44f, 128f)
            close()
        }

        // Red inner shield gradient
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, 16f, 0f, 240f,
            intArrayOf(Color.rgb(225, 29, 36), Color.rgb(185, 16, 24), Color.rgb(132, 10, 18)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(shield, p)
        p.shader = null

        // Brushed metallic gold shader for crest border & face plates
        val goldShader = LinearGradient(
            24f, 20f, 232f, 238f,
            intArrayOf(Color.rgb(252, 229, 136), Color.rgb(229, 181, 64), Color.rgb(248, 222, 122), Color.rgb(176, 128, 30)),
            floatArrayOf(0f, 0.35f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        p.style = Paint.Style.STROKE
        p.strokeWidth = 9f
        p.strokeJoin = Paint.Join.MITER
        p.shader = goldShader
        c.drawPath(shield, p)

        p.style = Paint.Style.FILL
        // Upper crown chevron plate
        val crown = Path().apply {
            moveTo(64f, 44f)
            quadTo(cx, 24f, 192f, 44f)
            lineTo(cx, 94f)
            close()
        }
        c.drawPath(crown, p)
        // Red cutout inside crown triangle
        p.shader = null
        p.color = Color.rgb(190, 18, 26)
        val crownCut = Path().apply {
            moveTo(92f, 52f)
            quadTo(cx, 39f, 164f, 52f)
            lineTo(cx, 78f)
            close()
        }
        c.drawPath(crownCut, p)

        // Symmetrical brow & temple wing plates + angry eyes
        p.shader = goldShader
        fun drawWingAndCheek(sign: Float) {
            fun px(offsetFromCenter: Float) = cx + sign * offsetFromCenter
            // Upper brow/wing plate
            val wing = Path().apply {
                moveTo(px(94f), 42f)
                lineTo(px(46f), 64f)
                lineTo(px(42f), 84f)
                lineTo(px(74f), 74f)
                lineTo(px(40f), 92f)
                lineTo(px(34f), 116f)
                lineTo(px(86f), 104f)
                close()
            }
            c.drawPath(wing, p)

            // Red eye trapezoid notch inside brow/cheek boundary
            p.shader = null
            p.color = Color.rgb(185, 16, 24)
            val eyeCut = Path().apply {
                moveTo(px(26f), 108f)
                lineTo(px(74f), 106f)
                lineTo(px(64f), 120f)
                lineTo(px(26f), 118f)
                close()
            }
            c.drawPath(eyeCut, p)

            // Cheek & jaw vertical armor plates
            p.shader = goldShader
            val cheek = Path().apply {
                moveTo(px(88f), 122f)
                lineTo(px(76f), 126f)
                lineTo(px(72f), 204f)
                lineTo(px(50f), 220f)
                lineTo(px(46f), 188f)
                lineTo(px(82f), 120f)
                close()
            }
            // Outer cheek slab
            val outerCheek = Path().apply {
                moveTo(px(86f), 120f)
                lineTo(px(64f), 130f)
                lineTo(px(60f), 212f)
                lineTo(px(40f), 228f)
                lineTo(px(78f), 224f)
                lineTo(px(84f), 192f)
                close()
            }
            c.drawPath(outerCheek, p)

            // Inner vertical cheek pillar flanking nose
            val innerPillar = Path().apply {
                moveTo(px(18f), 126f)
                lineTo(px(50f), 132f)
                lineTo(px(48f), 196f)
                lineTo(px(18f), 196f)
                close()
            }
            c.drawPath(innerPillar, p)
        }
        drawWingAndCheek(-1f)
        drawWingAndCheek(1f)

        // Central nose bridge T-bar
        val nose = Path().apply {
            moveTo(cx - 22f, 88f)
            lineTo(cx, 104f)
            lineTo(cx + 22f, 88f)
            lineTo(cx + 12f, 176f)
            lineTo(cx - 12f, 176f)
            close()
        }
        c.drawPath(nose, p)

        // Lower mouthplate & chin trapezoid
        val chin = Path().apply {
            moveTo(cx - 34f, 198f)
            lineTo(cx + 34f, 198f)
            lineTo(cx + 42f, 228f)
            lineTo(cx - 42f, 228f)
            close()
        }
        c.drawPath(chin, p)

        // Subtle recessed dark-gold panel grooves for 3D embossed relief
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.6f
        p.color = Color.argb(145, 118, 76, 12)
        c.drawLine(cx, 106f, cx, 174f, p)
        c.drawLine(cx - 28f, 212f, cx + 28f, 212f, p)
        c.drawLine(cx, 212f, cx, 228f, p)
        return bmp
    }

    private fun createRatPlateBitmap(): Bitmap {
        val w = 512
        val h = 176
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Weathered dark-navy / aged steel vintage license plate ("TWP-24-90")
        p.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            Color.rgb(22, 32, 48), Color.rgb(12, 18, 28),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 12f, 12f, p)
        p.shader = null

        // Subtle rust & grime patina blotches around corners
        val rng = Random(2490)
        for (i in 0 until 140) {
            val rx = rng.nextFloat() * w
            val ry = rng.nextFloat() * h
            val rr = 4f + rng.nextFloat() * 14f
            p.color = if (rng.nextFloat() < 0.65f) {
                Color.argb(rng.nextInt(25, 70), 108, 60, 32)
            } else {
                Color.argb(rng.nextInt(20, 50), 15, 18, 24)
            }
            c.drawCircle(rx, ry, rr, p)
        }

        // Left mini Euro-style vertical accent stripe
        p.color = Color.rgb(30, 58, 138)
        c.drawRect(12f, 12f, 52f, h - 12f, p)
        p.color = Color.rgb(203, 213, 225)
        p.textSize = 24f
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        c.drawText("BR", 32f, 146f, p)

        // Worn outer stamped border
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.rgb(148, 163, 184)
        c.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 10f, 10f, p)

        // Stamped faded cream-silver characters
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.textSize = 84f
        p.letterSpacing = 0.04f
        p.color = Color.argb(200, 12, 16, 22)
        c.drawText("TWP-24-90", w * 0.54f + 3f, 121f, p)
        p.color = Color.rgb(214, 221, 232)
        c.drawText("TWP-24-90", w * 0.54f, 118f, p)
        return bmp
    }

    /**
     * Seamless oxidized rust patina texture (designed to multiply against brown-rust vertex color
     * so base stays bright enough while adding vivid orange-oxide blotches, dark pits & rain streaks).
     */
    private fun createRustPatinaBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(212, 198, 186))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(4417)

        fun drawWrappedCircle(cx: Float, cy: Float, r: Float, color: Int) {
            p.color = color
            for (ox in floatArrayOf(-size.toFloat(), 0f, size.toFloat())) {
                for (oy in floatArrayOf(-size.toFloat(), 0f, size.toFloat())) {
                    val x = cx + ox
                    val y = cy + oy
                    if (x + r >= 0f && x - r <= size && y + r >= 0f && y - r <= size) {
                        c.drawCircle(x, y, r, p)
                    }
                }
            }
        }

        // Broad weathered oxide patches & raw bare-steel highlights
        for (i in 0 until 210) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val r = 14f + rng.nextFloat() * 44f
            val roll = rng.nextFloat()
            val col = when {
                roll < 0.38f -> Color.argb(rng.nextInt(42, 95), 210, 108, 42)  // warm orange iron oxide
                roll < 0.68f -> Color.argb(rng.nextInt(38, 86), 88, 52, 34)    // dark flaky corrosion
                roll < 0.86f -> Color.argb(rng.nextInt(28, 68), 165, 168, 174) // worn bare steel peeking through
                else -> Color.argb(rng.nextInt(35, 76), 54, 34, 24)            // deep pitted soot/rust
            }
            drawWrappedCircle(x, y, r, col)
        }

        // Medium irregular rust clusters & water-runoff drip streaks
        for (i in 0 until 120) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val w = 3f + rng.nextFloat() * 8f
            val h = 24f + rng.nextFloat() * 82f
            p.color = if (rng.nextFloat() < 0.55f) {
                Color.argb(rng.nextInt(28, 68), 148, 68, 28)
            } else {
                Color.argb(rng.nextInt(22, 54), 58, 38, 28)
            }
            for (oy in floatArrayOf(-size.toFloat(), 0f, size.toFloat())) {
                c.drawRoundRect(RectF(x - w * 0.5f, y + oy, x + w * 0.5f, y + oy + h), w * 0.5f, w * 0.5f, p)
            }
        }

        // Fine pitted corrosion speckles & grit across the metal surface
        for (i in 0 until 3200) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val r = 0.8f + rng.nextFloat() * 2.6f
            val roll = rng.nextFloat()
            p.color = when {
                roll < 0.45f -> Color.argb(rng.nextInt(36, 92), 62, 32, 20)
                roll < 0.78f -> Color.argb(rng.nextInt(32, 84), 228, 126, 48)
                else -> Color.argb(rng.nextInt(24, 62), 196, 198, 204)
            }
            c.drawCircle(x, y, r, p)
        }
        return bmp
    }

    /**
     * Seamless fine vulcanized matte rubber grain texture for tires.
     */
    private fun createRubberGrainBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 220, 226))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(9132)

        // Faint dusty tire-wall banding & rubber mold scuffs
        for (i in 0 until 85) {
            val y = rng.nextFloat() * size
            p.strokeWidth = 1.5f + rng.nextFloat() * 3.5f
            p.color = if (rng.nextFloat() < 0.55f) {
                Color.argb(rng.nextInt(14, 34), 130, 128, 124)
            } else {
                Color.argb(rng.nextInt(14, 30), 242, 244, 248)
            }
            c.drawLine(0f, y, size.toFloat(), y, p)
        }
        // Subtle road-dust smudges
        p.style = Paint.Style.FILL
        for (i in 0 until 95) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val r = 6f + rng.nextFloat() * 22f
            p.color = if (rng.nextFloat() < 0.5f) {
                Color.argb(rng.nextInt(16, 36), 156, 148, 138)
            } else {
                Color.argb(rng.nextInt(14, 30), 178, 180, 188)
            }
            c.drawCircle(x, y, r, p)
        }
        // Fine vulcanized rubber micro-stipple
        for (i in 0 until 2600) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val r = 0.7f + rng.nextFloat() * 1.4f
            p.color = if (rng.nextFloat() < 0.5f) {
                Color.argb(rng.nextInt(28, 66), 120, 122, 128)
            } else {
                Color.argb(rng.nextInt(20, 48), 248, 248, 252)
            }
            c.drawCircle(x, y, r, p)
        }
        return bmp
    }

    /**
     * Seamless light grime, brake-dust & subtle rust-spot texture for Rat Rod steelie rims.
     */
    private fun createRatRimDirtBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(232, 228, 222))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(7741)

        // Organic dust/mud smudges & light oxidized flecks
        for (i in 0 until 130) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val r = 6f + rng.nextFloat() * 24f
            val roll = rng.nextFloat()
            p.color = when {
                roll < 0.48f -> Color.argb(rng.nextInt(26, 62), 128, 92, 62)   // brown road mud/rust smudge
                roll < 0.80f -> Color.argb(rng.nextInt(24, 58), 96, 88, 82)    // brake dust soot
                else -> Color.argb(rng.nextInt(22, 46), 192, 118, 64)          // light orange rust speck
            }
            c.drawCircle(x, y, r, p)
        }
        // Fine grime flecks
        for (i in 0 until 1200) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val r = 0.7f + rng.nextFloat() * 2.0f
            p.color = if (rng.nextFloat() < 0.6f) {
                Color.argb(rng.nextInt(32, 74), 98, 64, 40)
            } else {
                Color.argb(rng.nextInt(24, 54), 198, 128, 72)
            }
            c.drawCircle(x, y, r, p)
        }
        return bmp
    }

    private fun createBmwGtrSideLiveryBitmap(): Bitmap {
        val w = 512; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val blueDark = Color.rgb(16, 48, 128)
        val blueMid = Color.rgb(26, 78, 178)
        val blueBright = Color.rgb(42, 108, 214)

        // Rear lower/upper sweeping metallic royal blue wedge behind front fender
        val rear = Path().apply {
            moveTo(w * 0.56f, 0f)
            lineTo(w.toFloat(), 0f)
            lineTo(w.toFloat(), h.toFloat())
            lineTo(w * 0.24f, h.toFloat())
            close()
        }
        p.shader = LinearGradient(w * 0.3f, 0f, w.toFloat(), h.toFloat(), blueBright, blueDark, Shader.TileMode.CLAMP)
        c.drawPath(rear, p)

        // Signature crisp white diagonal lightning slash cutting across the door
        p.shader = null
        p.color = Color.argb(235, 226, 232, 240)
        val slash1 = Path().apply {
            moveTo(w * 0.62f, 0f)
            lineTo(w * 0.72f, 0f)
            lineTo(w * 0.39f, h.toFloat())
            lineTo(w * 0.28f, h.toFloat())
            close()
        }
        c.drawPath(slash1, p)

        // Narrower outer diagonal racing accent stripe
        p.color = blueMid
        val slash2 = Path().apply {
            moveTo(w * 0.50f, 0f)
            lineTo(w * 0.57f, 0f)
            lineTo(w * 0.21f, h.toFloat())
            lineTo(w * 0.14f, h.toFloat())
            close()
        }
        c.drawPath(slash2, p)

        // Front wheel-arch leading blue edge block
        p.color = blueDark
        val frontBlock = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.13f, 0f)
            lineTo(w * 0.08f, h.toFloat())
            lineTo(0f, h.toFloat())
            close()
        }
        c.drawPath(frontBlock, p)

        // Subtle dark lower sill shadow trim
        p.color = Color.argb(210, 12, 16, 24)
        c.drawRect(0f, h * 0.88f, w.toFloat(), h.toFloat(), p)

        // Crisp silver/blue border pinstripes
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.rgb(190, 214, 244)
        c.drawLine(w * 0.62f, 0f, w * 0.28f, h.toFloat(), p)
        c.drawLine(w * 0.72f, 0f, w * 0.39f, h.toFloat(), p)
        return bmp
    }

    private fun createBmwGtrHoodLiveryBitmap(): Bitmap {
        val w = 256; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(20, 62, 152), Color.rgb(14, 42, 118), Shader.TileMode.CLAMP)
        val main = Path().apply {
            moveTo(w * 0.24f, 0f)
            lineTo(w * 0.76f, 0f)
            lineTo(w * 0.88f, h.toFloat())
            lineTo(w * 0.12f, h.toFloat())
            close()
        }
        c.drawPath(main, p)
        p.shader = null
        // Flanking crisp silver pinstripes along hood power dome edges
        p.color = Color.argb(235, 226, 232, 240)
        p.strokeWidth = 6f
        p.style = Paint.Style.STROKE
        c.drawLine(w * 0.28f, 0f, w * 0.17f, h.toFloat(), p)
        c.drawLine(w * 0.72f, 0f, w * 0.83f, h.toFloat(), p)
        return bmp
    }

    private fun createSubaruWrcSideBitmap(): Bitmap {
        val w = 512; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val yellow = Color.rgb(250, 204, 21)
        val goldDark = Color.rgb(234, 179, 8)

        // Iconic WRC sweeping jagged yellow lightning bolts across blue flank
        p.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, goldDark, yellow, Shader.TileMode.CLAMP)
        val topBolt = Path().apply {
            moveTo(w * 0.08f, h * 0.34f)
            lineTo(w * 0.76f, h * 0.16f)
            lineTo(w * 0.52f, h * 0.34f)
            lineTo(w * 0.94f, h * 0.24f)
            lineTo(w * 0.36f, h * 0.50f)
            close()
        }
        c.drawPath(topBolt, p)
        val midBolt = Path().apply {
            moveTo(w * 0.14f, h * 0.52f)
            lineTo(w * 0.92f, h * 0.38f)
            lineTo(w * 0.56f, h * 0.58f)
            lineTo(w * 0.98f, h * 0.54f)
            lineTo(w * 0.28f, h * 0.74f)
            close()
        }
        c.drawPath(midBolt, p)
        val lowBolt = Path().apply {
            moveTo(w * 0.22f, h * 0.74f)
            lineTo(w * 0.84f, h * 0.66f)
            lineTo(w * 0.62f, h * 0.84f)
            lineTo(w * 0.16f, h * 0.86f)
            close()
        }
        c.drawPath(lowBolt, p)
        p.shader = null

        // Crisp "SUBARU" door wordmark & tiny yellow crest
        p.color = Color.rgb(254, 240, 138)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 36f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        c.drawText("SUBARU", w * 0.48f, h * 0.93f, p)
        p.color = Color.rgb(18, 24, 38)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        c.drawText("SUBARU", w * 0.48f, h * 0.93f, p)
        return bmp
    }

    private fun createSkylineR34PlateBitmap(): Bitmap {
        val w = 256; val h = 112
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(236, 238, 242))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        p.color = Color.rgb(22, 66, 48)
        c.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 8f, 8f, p)

        p.style = Paint.Style.FILL
        p.color = Color.rgb(18, 72, 46)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 24f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("JPN 303", w * 0.5f, 36f, p)
        p.textSize = 54f
        c.drawText("48-50", w * 0.54f, 90f, p)
        p.textSize = 22f
        c.drawText("せ", w * 0.14f, 76f, p)
        return bmp
    }

    private fun createAudiRingsBadgeBitmap(): Bitmap {
        val w = 256; val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
        }
        val r = 28f
        val cy = h * 0.5f
        val step = 42f
        val startX = w * 0.5f - step * 1.5f
        // Subtle dark drop shadow
        p.color = Color.argb(140, 12, 16, 24)
        for (i in 0..3) c.drawCircle(startX + i * step, cy + 2f, r, p)
        // Bright chrome rings
        p.strokeWidth = 7.5f
        p.shader = LinearGradient(0f, cy - r, 0f, cy + r, Color.rgb(248, 250, 252), Color.rgb(148, 163, 184), Shader.TileMode.CLAMP)
        for (i in 0..3) c.drawCircle(startX + i * step, cy, r, p)
        return bmp
    }

    private fun createSubaruPlateBitmap(): Bitmap {
        val w = 256; val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(232, 236, 242))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(29, 78, 216)
        c.drawRect(0f, 0f, w.toFloat(), 22f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.color = Color.rgb(18, 24, 38)
        c.drawRect(3f, 3f, w - 3f, h - 3f, p)
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.color = Color.WHITE
        p.textSize = 15f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("WRX STI RALLY", w * 0.5f, 17f, p)
        p.color = Color.rgb(15, 23, 42)
        p.textSize = 44f
        c.drawText("TYPR 555", w * 0.5f, 72f, p)
        return bmp
    }

    private fun createNsxTenseiPlateBitmap(): Bitmap {
        val w = 256; val h = 84
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(24, 28, 36))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.color = Color.rgb(148, 163, 184)
        c.drawRect(3f, 3f, w - 3f, h - 3f, p)
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.color = Color.rgb(226, 232, 240)
        p.textSize = 42f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("TENSEI", w * 0.5f, 57f, p)
        return bmp
    }

    private fun createDirtRoadBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Packed red-ochre Brazilian farm dirt with darker compacted tire ruts
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(112, 82, 46),
                Color.rgb(154, 102, 58),
                Color.rgb(106, 67, 36),
                Color.rgb(162, 110, 62),
                Color.rgb(162, 110, 62),
                Color.rgb(106, 67, 36),
                Color.rgb(154, 102, 58),
                Color.rgb(112, 82, 46)
            ),
            floatArrayOf(0f, 0.12f, 0.27f, 0.44f, 0.56f, 0.73f, 0.88f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        val rng = Random(902)
        // Earthy soil & fine clay variation
        for (i in 0 until 4500) {
            val dark = rng.nextBoolean()
            val a = rng.nextInt(32, 92)
            p.color = if (dark) Color.argb(a, 78, 48, 24) else Color.argb(a, 188, 134, 80)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val s = if (i % 6 == 0) 4.2f else 2.4f
            c.drawRect(x, y, x + s, y + s * 1.4f, p)
        }
        // Subtle longitudinal tire tread streaks in the ruts
        p.color = Color.argb(50, 66, 40, 20)
        for (k in 0 until 20) {
            val lx = if (k < 10) 104f + rng.nextFloat() * 72f else 334f + rng.nextFloat() * 72f
            c.drawRect(lx, 0f, lx + 2.6f + rng.nextFloat() * 3f, size.toFloat(), p)
        }
        // Scattered small farm stones & dusty shoulder edges
        for (i in 0 until 260) {
            val v = rng.nextInt(135, 195)
            p.color = Color.argb(140, v, (v * 0.86f).toInt(), (v * 0.68f).toInt())
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 1.5f + rng.nextFloat() * 2.2f, p)
        }
        return bmp
    }

    private fun createGravelRoadBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Coarse crushed stone base (cascalho) with slightly clearer swept tracks
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(122, 114, 102),
                Color.rgb(138, 130, 116),
                Color.rgb(112, 104, 92),
                Color.rgb(142, 134, 120),
                Color.rgb(112, 104, 92),
                Color.rgb(138, 130, 116),
                Color.rgb(122, 114, 102)
            ),
            floatArrayOf(0f, 0.12f, 0.28f, 0.50f, 0.72f, 0.88f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        val rng = Random(917)
        for (i in 0 until 5800) {
            val base = rng.nextInt(78, 196)
            val warm = rng.nextInt(-8, 18)
            p.color = Color.argb(185, (base + warm).coerceIn(0, 255), base.coerceIn(0, 255), (base - 12).coerceIn(0, 255))
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val w = 2.0f + rng.nextFloat() * 4.2f
            val h = 1.8f + rng.nextFloat() * 3.8f
            c.drawRect(x, y, x + w, y + h, p)
        }
        // Subtle darker gravel shadow flecks for depth
        for (i in 0 until 1200) {
            p.color = Color.argb(110, 56, 48, 40)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 3f, y + 3f, p)
        }
        return bmp
    }

    private fun createMudPuddleBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(58, 36, 18))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(944)
        // Outer damp thick mud swirls
        for (i in 0 until 42) {
            val cx = 64f + rng.nextFloat() * (size - 128f)
            val cy = rng.nextFloat() * size
            val rx = 38f + rng.nextFloat() * 90f
            val ry = 28f + rng.nextFloat() * 76f
            p.color = if (i % 3 == 0) Color.argb(140, 40, 24, 12) else Color.argb(120, 82, 52, 26)
            c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
        }
        // Glossy wet standing water pools in center of mud bog
        for (i in 0 until 18) {
            val cx = 110f + rng.nextFloat() * (size - 220f)
            val cy = rng.nextFloat() * size
            val rx = 44f + rng.nextFloat() * 88f
            val ry = 36f + rng.nextFloat() * 68f
            p.shader = RadialGradient(
                cx, cy, max(rx, ry),
                intArrayOf(Color.argb(215, 36, 28, 22), Color.argb(190, 56, 40, 26), Color.argb(0, 56, 36, 18)),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
            p.shader = null
            // Sky-tinted slick sheen on wet mud puddles
            p.color = Color.argb(46, 210, 170, 130)
            c.drawOval(RectF(cx - rx * 0.55f, cy - ry * 0.25f, cx + rx * 0.55f, cy + ry * 0.15f), p)
        }
        // Splashed dark mud droplets & muddy tire ruts
        p.color = Color.argb(120, 34, 20, 10)
        for (rx in floatArrayOf(138f, 374f)) {
            c.drawRect(rx - 26f, 0f, rx + 26f, size.toFloat(), p)
        }
        return bmp
    }

    private fun createRioAsphaltBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 74, 86))
        val p = Paint()
        // Smooth slate-charcoal lane shading (bright clean arcade asphalt matching reference)
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(74, 82, 94), Color.rgb(58, 65, 76), Color.rgb(70, 78, 90),
                Color.rgb(56, 63, 74), Color.rgb(70, 78, 90), Color.rgb(58, 65, 76), Color.rgb(74, 82, 94)
            ),
            floatArrayOf(0f, 0.16f, 0.34f, 0.50f, 0.66f, 0.84f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null

        val rng = Random(303)
        // Very fine subtle asphalt grain (stays clean and crisp, not noisy)
        for (i in 0 until 2600) {
            val v = rng.nextInt(54, 96)
            p.color = Color.argb(42, v, v + 4, v + 8)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 2.0f, y + 2.0f, p)
        }
        // Subtle racing line rubber skid streaks
        p.color = Color.argb(36, 26, 30, 38)
        for (lx in floatArrayOf(110f, 134f, 240f, 264f, 368f, 392f)) {
            c.drawRect(lx, 0f, lx + 8f, size.toFloat(), p)
        }
        // Crisp solid white edge lines
        p.color = Color.argb(248, 248, 250, 252)
        c.drawRect(10f, 0f, 20f, size.toFloat(), p)
        c.drawRect(size - 20f, 0f, size - 10f, size.toFloat(), p)
        // Crisp white dashed lane markings (note: u=0 is RIGHT -s.rx, u=1 is LEFT +s.rx!)
        for (dx in floatArrayOf(size * 0.17f, size * 0.68f)) {
            c.drawRect(dx - 4f, 24f, dx + 4f, 184f, p)
            c.drawRect(dx - 4f, 280f, dx + 4f, 440f, p)
        }
        // Crisp double yellow divider lines just RIGHT of center (u = 0.38f), matching reference image!
        p.color = Color.rgb(250, 204, 21)
        val yx = size * 0.38f
        c.drawRect(yx - 9f, 0f, yx - 3f, size.toFloat(), p)
        c.drawRect(yx + 3f, 0f, yx + 9f, size.toFloat(), p)
        return bmp
    }

    private fun createRioBuildingFacadeBitmap(): Bitmap {
        val w = 256
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Bright sunlit cream/warm-white coastal Rio facade
        c.drawColor(Color.rgb(236, 232, 222))
        val p = Paint()
        // Horizontal concrete balcony slab bands
        for (row in 0 until 16) {
            val slabY = row * 32f
            p.color = Color.rgb(212, 206, 194)
            c.drawRect(0f, slabY + 24f, w.toFloat(), slabY + 32f, p)
            p.color = Color.rgb(248, 246, 240)
            c.drawRect(0f, slabY + 22f, w.toFloat(), slabY + 25f, p)
        }
        val rng = Random(707)
        for (row in 0 until 16) {
            val y = row * 32f + 5f
            for (col in 0 until 5) {
                val x = 14f + col * 48f
                val shade = rng.nextFloat()
                // Crisp sunlit sky-reflecting blue-slate apartment windows
                p.color = when {
                    shade < 0.28f -> Color.rgb(92, 138, 178)
                    shade < 0.62f -> Color.rgb(66, 102, 138)
                    shade < 0.85f -> Color.rgb(48, 76, 108)
                    else -> Color.rgb(122, 168, 204)
                }
                c.drawRect(x, y, x + 32f, y + 16f, p)
                // Bright crisp diagonal glass highlight stripe
                p.color = Color.argb(65, 240, 249, 255)
                c.drawRect(x + 3f, y + 2f, x + 12f, y + 14f, p)
                // Dark thin window frame
                p.color = Color.argb(120, 30, 41, 59)
                c.drawRect(x + 15f, y, x + 17f, y + 16f, p)
            }
        }
        return bmp
    }

    private fun createRioOceanBitmap(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(14, 158, 214))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Bright turquoise-cerulean layered water bands
        p.shader = LinearGradient(
            0f, 0f, sz.toFloat(), sz.toFloat(),
            intArrayOf(Color.rgb(8, 145, 198), Color.rgb(18, 178, 224), Color.rgb(12, 136, 196), Color.rgb(22, 186, 226)),
            floatArrayOf(0f, 0.35f, 0.68f, 1f),
            Shader.TileMode.MIRROR
        )
        c.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), p)
        p.shader = null
        val rng = Random(512)
        // Crisp stylized white foam wave crests
        p.style = Paint.Style.STROKE
        for (i in 0 until 44) {
            val wy = rng.nextFloat() * sz
            val wx = rng.nextFloat() * sz
            val wl = 34f + rng.nextFloat() * 78f
            p.strokeWidth = 2.5f + rng.nextFloat() * 3.0f
            p.color = Color.argb(rng.nextInt(95, 175), 224, 248, 255)
            c.drawLine(wx, wy, wx + wl, wy + (rng.nextFloat() - 0.5f) * 8f, p)
        }
        // Subtle darker cerulean ripple facets
        p.style = Paint.Style.FILL
        for (i in 0 until 28) {
            val wx = rng.nextFloat() * sz
            val wy = rng.nextFloat() * sz
            p.color = Color.argb(45, 2, 102, 158)
            c.drawOval(RectF(wx, wy, wx + 46f + rng.nextFloat() * 50f, wy + 8f + rng.nextFloat() * 8f), p)
        }
        return bmp
    }

    fun dispose() {
        if (allTextures.isNotEmpty()) {
            GLES30.glDeleteTextures(allTextures.size, allTextures.toIntArray(), 0)
            allTextures.clear()
        }
    }
}
