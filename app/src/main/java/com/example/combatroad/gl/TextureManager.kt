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
    val tunnelHazardTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createTunnelHazardBitmap(), repeat = true) }
    val rioGantrySignTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createRioGantrySignBitmap(), repeat = false) }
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
    val woodBridgeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createWoodBridgeBitmap(), repeat = true) }
    val gravelFadeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(applyVerticalFadeMask(createGravelRoadBitmap(), seed = 1011, strength = 0.24f), repeat = false) }
    val mudFadeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(applyVerticalFadeMask(createMudPuddleBitmap(), seed = 1022, strength = 0.30f), repeat = false) }
    val woodBridgeFadeTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(applyVerticalFadeMask(createWoodBridgeBitmap(), seed = 1033, strength = 0.16f), repeat = false) }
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
    val ogroHoodTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createOgroHoodBitmap(), repeat = false) }
    val ogroDoorTexId: Int by lazy(LazyThreadSafetyMode.NONE) { uploadBitmap(createOgroDoorBitmap(), repeat = false) }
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
    private val trackPickupTexIds = mutableMapOf<PowerUpType, Int>()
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

    fun getTrackPickupTexId(type: PowerUpType): Int =
        trackPickupTexIds.getOrPut(type) { uploadBitmap(createTrackPickupGlyphBitmap(type), repeat = false) }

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
        val pixels = IntArray(size * size)
        val rng = Random(42)

        // Precompute subtle lane shading profile (crown + darker rubber tire tracks)
        val laneR = IntArray(size)
        val laneG = IntArray(size)
        val laneB = IntArray(size)
        for (x in 0 until size) {
            val u = x.toFloat() / size.toFloat()
            val trackL = kotlin.math.exp(-((u - 0.25f) * (u - 0.25f)) / 0.011f)
            val trackR = kotlin.math.exp(-((u - 0.75f) * (u - 0.75f)) / 0.011f)
            val edgeWear = kotlin.math.exp(-((u - 0.06f) * (u - 0.06f)) / 0.008f) +
                kotlin.math.exp(-((u - 0.94f) * (u - 0.94f)) / 0.008f)
            val wear = (trackL + trackR).coerceIn(0f, 1f)
            val base = 52f - wear * 15f + edgeWear * 6f
            laneR[x] = base.toInt().coerceIn(22, 74)
            laneG[x] = (base + 2f).toInt().coerceIn(24, 76)
            laneB[x] = (base + 5f).toInt().coerceIn(28, 82)
        }

        // Base multi-scale matte asphalt mineral aggregate (per-pixel fine grit)
        for (y in 0 until size) {
            val rowOff = y * size
            val bandWave = sin(y * (2.0 * PI / size)).toFloat() * 2.2f
            for (x in 0 until size) {
                val n1 = rng.nextInt(-18, 19)
                val n2 = if (rng.nextInt(9) == 0) rng.nextInt(-22, 27) else 0
                val delta = n1 + n2 + bandWave.toInt()
                val r = (laneR[x] + delta).coerceIn(14, 118)
                val g = (laneG[x] + delta).coerceIn(16, 120)
                val b = (laneB[x] + delta).coerceIn(19, 126)
                pixels[rowOff + x] = Color.rgb(r, g, b)
            }
        }

        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        val c = Canvas(bmp)
        val p = Paint()

        // Coarse crushed-stone aggregate chips (wrapped seamlessly across top/bottom)
        for (i in 0 until 9500) {
            val tone = rng.nextInt(28, 98)
            val alpha = rng.nextInt(60, 128)
            p.color = Color.argb(alpha, tone, tone + 2, tone + 4)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val sz = when {
                i % 13 == 0 -> 3.6f
                i % 4 == 0 -> 2.6f
                else -> 1.8f
            }
            c.drawRect(x, y, x + sz, y + sz, p)
            if (y + sz > size) c.drawRect(x, y - size, x + sz, y - size + sz, p)
        }

        // Subtle patched asphalt variation (matte tonal patches for road realism)
        for (k in 0 until 10) {
            val px = rng.nextFloat() * (size - 80f) + 20f
            val py = rng.nextFloat() * size
            val pw = 24f + rng.nextFloat() * 54f
            val ph = 30f + rng.nextFloat() * 88f
            val dark = k % 2 == 0
            p.color = if (dark) Color.argb(26, 20, 22, 26) else Color.argb(20, 82, 86, 94)
            c.drawRect(px, py, px + pw, py + ph, p)
            if (py + ph > size) c.drawRect(px, py - size, px + pw, py - size + ph, p)
        }

        // Longitudinal rubber tire marbling & subtle tar joint seams
        for (k in 0 until 20) {
            val lx = 36f + rng.nextFloat() * (size - 72f)
            val lw = 1.2f + rng.nextFloat() * 4.2f
            p.color = Color.argb(rng.nextInt(22, 48), 16, 18, 22)
            c.drawRect(lx, 0f, lx + lw, size.toFloat(), p)
        }
        // Subtle weathered tar hairline cracks
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.6f
        p.color = Color.argb(95, 14, 16, 20)
        for (k in 0 until 5) {
            val crack = Path()
            var cx = 56f + rng.nextFloat() * (size - 112f)
            var cy = rng.nextFloat() * size
            crack.moveTo(cx, cy)
            for (s in 0 until 7) {
                cx += rng.nextFloat() * 18f - 9f
                cy += 10f + rng.nextFloat() * 20f
                crack.lineTo(cx, cy)
            }
            c.drawPath(crack, p)
            c.save()
            c.translate(0f, -size.toFloat())
            c.drawPath(crack, p)
            c.restore()
        }
        p.style = Paint.Style.FILL

        // Crisp white edge lines with subtle dark gutter border
        p.color = Color.argb(82, 12, 14, 18)
        c.drawRect(6f, 0f, 24f, size.toFloat(), p)
        c.drawRect(size - 24f, 0f, size - 6f, size.toFloat(), p)
        p.color = Color.argb(230, 244, 246, 248)
        c.drawRect(8f, 0f, 21f, size.toFloat(), p)
        c.drawRect(size - 21f, 0f, size - 8f, size.toFloat(), p)
        // Amber dashed center line
        p.color = Color.argb(232, 244, 198, 24)
        c.drawRect(size * 0.5f - 6f, 28f, size * 0.5f + 6f, 212f, p)
        c.drawRect(size * 0.5f - 6f, 284f, size * 0.5f + 6f, 468f, p)

        // Very faint asphalt speckle over painted lines so markings blend naturally onto the surface
        for (i in 0 until 320) {
            p.color = Color.argb(rng.nextInt(26, 65), 34, 36, 42)
            val lx = when (i % 3) {
                0 -> 8f + rng.nextFloat() * 13f
                1 -> size - 21f + rng.nextFloat() * 13f
                else -> size * 0.5f - 6f + rng.nextFloat() * 12f
            }
            val ly = rng.nextFloat() * size
            c.drawRect(lx, ly, lx + 2.2f, ly + 2.2f, p)
        }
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
        // Grounded soft ambient penumbra around the car footprint
        p.shader = RadialGradient(
            w * 0.5f, h * 0.5f, h * 0.495f,
            intArrayOf(Color.argb(228, 3, 5, 10), Color.argb(185, 3, 5, 10), Color.argb(72, 4, 7, 14), Color.TRANSPARENT),
            floatArrayOf(0f, 0.58f, 0.84f, 1f),
            Shader.TileMode.CLAMP
        )
        c.save()
        c.scale(0.56f, 1f, w * 0.5f, h * 0.5f)
        c.drawCircle(w * 0.5f, h * 0.5f, h * 0.495f, p)
        c.restore()
        // Crisp dark rectangular underbody occlusion core hugging both bumpers & rocker panels
        p.shader = RadialGradient(
            w * 0.5f, h * 0.5f, h * 0.44f,
            intArrayOf(Color.argb(246, 0, 0, 0), Color.argb(224, 0, 0, 0), Color.argb(110, 0, 0, 0), Color.argb(0, 0, 0, 0)),
            floatArrayOf(0f, 0.60f, 0.86f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(12f, 18f, w - 12f, h - 18f), 26f, 34f, p)
        // Dense tight contact-patch shadows directly underneath all 4 tires
        val wheelSpots = arrayOf(
            23f to 60f,
            (w - 23f) to 60f,
            23f to (h - 60f),
            (w - 23f) to (h - 60f)
        )
        for ((wx, wy) in wheelSpots) {
            p.shader = RadialGradient(
                wx, wy, 24f,
                intArrayOf(Color.argb(252, 0, 0, 0), Color.argb(185, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
            c.save()
            c.scale(0.86f, 1.25f, wx, wy)
            c.drawCircle(wx, wy, 24f, p)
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

    private fun powerUpPalette(type: PowerUpType): Triple<Int, Int, Int> = when (type) {
        PowerUpType.NITRO -> Triple(Color.rgb(34, 255, 136), Color.rgb(198, 255, 224), Color.rgb(0, 200, 96))       // Verde Neon LED
        PowerUpType.BOLT -> Triple(Color.rgb(196, 132, 252), Color.rgb(245, 232, 255), Color.rgb(147, 51, 234))     // Roxo Neon LED
        PowerUpType.SHUNT -> Triple(Color.rgb(255, 59, 92), Color.rgb(255, 206, 214), Color.rgb(225, 29, 72))       // Vermelho Neon LED (Descarga)
        PowerUpType.SNOWBALL -> Triple(Color.rgb(92, 225, 255), Color.rgb(224, 248, 255), Color.rgb(14, 165, 233))  // Azul Gelo Neon LED
        PowerUpType.BARGE -> Triple(Color.rgb(179, 102, 255), Color.rgb(238, 220, 255), Color.rgb(126, 34, 206))    // Violeta Neon LED (Shellshock)
        PowerUpType.MINE -> Triple(Color.rgb(255, 140, 43), Color.rgb(255, 232, 204), Color.rgb(234, 88, 12))       // Laranja Neon LED (Mina)
        PowerUpType.SHIELD -> Triple(Color.rgb(226, 238, 252), Color.rgb(255, 255, 255), Color.rgb(148, 184, 218))  // Branco Prata Neon LED (Escudo)
        PowerUpType.REPAIR -> Triple(Color.rgb(255, 230, 41), Color.rgb(255, 252, 204), Color.rgb(234, 179, 8))     // Amarelo Ouro Neon LED (Reparo)
    }

    /**
     * Track pickup icon — pure glowing faceted LED neon glyph with NO square border frame,
     * high-contrast luminous glass body & bright white-hot core matching image_cd0b338b.png!
     */
    private fun createTrackPickupGlyphBitmap(type: PowerUpType): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val (neon, core, glow) = powerUpPalette(type)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Intense ambient colored aura right behind the bare neon tube glyph so it pops in daylight
        p.shader = RadialGradient(
            128f, 128f, 122f,
            intArrayOf(
                Color.argb(175, Color.red(neon), Color.green(neon), Color.blue(neon)),
                Color.argb(92, Color.red(glow), Color.green(glow), Color.blue(glow)),
                Color.argb(26, Color.red(glow), Color.green(glow), Color.blue(glow)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.0f, 0.40f, 0.72f, 1.0f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(128f, 128f, 122f, p)
        p.shader = null
        drawNeonLedGlyph(c, type, 128f, 128f, 1.24f, neon, core, glow, vividTrackFill = true)
        return bmp
    }

    private fun createPowerUpBadgeBitmap(type: PowerUpType): Bitmap = createBlurBagTileBitmap(type)

    /**
     * Floating HUD/Bag slot — futuristic double-tube neon LED rounded-square frame
     * with corner mechanical brackets & bolts matching image_d28e6724.png!
     */
    private fun createBlurBagTileBitmap(type: PowerUpType): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val (neon, core, glow) = powerUpPalette(type)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        val outerFrame = RectF(22f, 22f, 234f, 234f)
        val innerFrame = RectF(34f, 34f, 222f, 222f)
        val corner = 34f

        // Dark smoked translucent glass interior (keeps neon tube ultra-crisp against bright Rio daylight!)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, 24f, 0f, 232f,
            intArrayOf(
                Color.argb(155, 10, 16, 26),
                Color.argb(198, 14, 22, 34),
                Color.argb(175, Color.red(glow) / 3, Color.green(glow) / 3, Color.blue(glow) / 3)
            ),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(outerFrame, corner, corner, p)
        p.shader = null

        // Subtle glass sheen across upper quarter
        p.shader = LinearGradient(0f, 34f, 0f, 108f, Color.argb(56, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(36f, 36f, 220f, 110f), corner - 10f, corner - 10f, p)
        p.shader = null

        // Multi-pass LED tube frame (outer soft bloom -> vibrant neon tube -> crisp bright white core)
        p.style = Paint.Style.STROKE
        p.strokeJoin = Paint.Join.ROUND
        p.strokeCap = Paint.Cap.ROUND

        // 1. Wide outer bloom
        p.strokeWidth = 22f
        p.color = Color.argb(56, Color.red(neon), Color.green(neon), Color.blue(neon))
        c.drawRoundRect(outerFrame, corner, corner, p)
        // 2. Medium neon glow
        p.strokeWidth = 12f
        p.color = Color.argb(136, Color.red(neon), Color.green(neon), Color.blue(neon))
        c.drawRoundRect(outerFrame, corner, corner, p)
        // 3. Outer LED tube
        p.strokeWidth = 6.5f
        p.color = neon
        c.drawRoundRect(outerFrame, corner, corner, p)
        // 4. Outer white-hot LED filament
        p.strokeWidth = 2.6f
        p.color = core
        c.drawRoundRect(outerFrame, corner, corner, p)

        // Inner parallel LED tube line
        p.strokeWidth = 4.2f
        p.color = Color.argb(205, Color.red(neon), Color.green(neon), Color.blue(neon))
        c.drawRoundRect(innerFrame, corner - 8f, corner - 8f, p)
        p.strokeWidth = 1.8f
        p.color = Color.argb(238, Color.red(core), Color.green(core), Color.blue(core))
        c.drawRoundRect(innerFrame, corner - 8f, corner - 8f, p)

        // Corner mechanical bracket clamps (just like the neon sign mountings in image_d28e6724.png!)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sy in floatArrayOf(-1f, 1f)) {
                c.save()
                c.translate(128f, 128f)
                c.scale(sx, sy)
                val bRect = Path().apply {
                    moveTo(-108f, -66f)
                    lineTo(-116f, -74f)
                    lineTo(-116f, -92f)
                    quadTo(-116f, -116f, -92f, -116f)
                    lineTo(-74f, -116f)
                    lineTo(-66f, -108f)
                }
                p.strokeWidth = 10f
                p.color = Color.argb(72, Color.red(neon), Color.green(neon), Color.blue(neon))
                c.drawPath(bRect, p)
                p.strokeWidth = 5f
                p.color = neon
                c.drawPath(bRect, p)
                p.strokeWidth = 2f
                p.color = core
                c.drawPath(bRect, p)
                // Tiny mount screw rivets
                p.style = Paint.Style.FILL
                p.color = Color.argb(190, 20, 28, 38)
                c.drawCircle(-101f, -62f, 4.5f, p)
                c.drawCircle(-62f, -101f, 4.5f, p)
                p.color = core
                c.drawCircle(-101f, -62f, 1.8f, p)
                c.drawCircle(-62f, -101f, 1.8f, p)
                p.style = Paint.Style.STROKE
                c.restore()
            }
        }

        // Center glowing LED icon glyph
        drawNeonLedGlyph(c, type, 128f, 128f, 0.90f, neon, core, glow, vividTrackFill = false)
        return bmp
    }

    private fun createEmptyBlurBagTileBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tileRect = RectF(28f, 28f, 228f, 228f)
        val corner = 34f
        p.style = Paint.Style.FILL
        p.color = Color.argb(38, 12, 22, 34)
        c.drawRoundRect(tileRect, corner, corner, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5.5f
        p.color = Color.argb(155, 92, 225, 255)
        p.pathEffect = DashPathEffect(floatArrayOf(22f, 14f), 0f)
        c.drawRoundRect(tileRect, corner, corner, p)
        return bmp
    }

    /**
     * Multi-pass neon LED stroke helper (draws wide bloom + saturated halo + bright neon tube + white-hot filament).
     */
    private fun drawLedStrokePath(c: Canvas, path: Path, neon: Int, core: Int, baseW: Float, intense: Boolean = false) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        if (intense) {
            p.strokeWidth = baseW * 4.4f
            p.color = Color.argb(72, Color.red(neon), Color.green(neon), Color.blue(neon))
            c.drawPath(path, p)
            p.strokeWidth = baseW * 2.8f
            p.color = Color.argb(165, Color.red(neon), Color.green(neon), Color.blue(neon))
            c.drawPath(path, p)
            p.strokeWidth = baseW * 1.45f
            p.color = neon
            c.drawPath(path, p)
            p.strokeWidth = (baseW * 0.85f).coerceAtLeast(4.2f)
            p.color = core
            c.drawPath(path, p)
            p.strokeWidth = (baseW * 0.44f).coerceAtLeast(2.8f)
            p.color = Color.WHITE
            c.drawPath(path, p)
        } else {
            p.strokeWidth = baseW * 3.1f
            p.color = Color.argb(58, Color.red(neon), Color.green(neon), Color.blue(neon))
            c.drawPath(path, p)
            p.strokeWidth = baseW * 1.9f
            p.color = Color.argb(145, Color.red(neon), Color.green(neon), Color.blue(neon))
            c.drawPath(path, p)
            p.strokeWidth = baseW * 1.0f
            p.color = neon
            c.drawPath(path, p)
            p.strokeWidth = (baseW * 0.44f).coerceAtLeast(2.2f)
            p.color = core
            c.drawPath(path, p)
        }
    }

    /**
     * Fills a closed power-up silhouette with vibrant crystalline translucent glass + diagonal facet sheen
     * so track power-ups pop dramatically in bright daylight (matching image_cd0b338b.png!).
     */
    private fun drawFacetedGlassFill(c: Canvas, path: Path, neon: Int, core: Int, glow: Int, vivid: Boolean) {
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        if (!vivid) {
            fillP.color = Color.argb(66, Color.red(neon), Color.green(neon), Color.blue(neon))
            c.drawPath(path, fillP)
            return
        }
        c.save()
        c.clipPath(path)
        fillP.shader = LinearGradient(
            70f, 52f, 188f, 210f,
            intArrayOf(
                Color.argb(232, Color.red(core), Color.green(core), Color.blue(core)),
                Color.argb(214, Color.red(neon), Color.green(neon), Color.blue(neon)),
                Color.argb(200, Color.red(glow), Color.green(glow), Color.blue(glow))
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, 256f, 256f, fillP)
        fillP.shader = null
        // Crystalline angular facet planes catching sky reflections
        val f1 = Path().apply { moveTo(48f, 40f); lineTo(186f, 40f); lineTo(118f, 146f); close() }
        fillP.color = Color.argb(92, 255, 255, 255)
        c.drawPath(f1, fillP)
        val f2 = Path().apply { moveTo(118f, 146f); lineTo(208f, 108f); lineTo(164f, 218f); close() }
        fillP.color = Color.argb(62, Color.red(core), Color.green(core), Color.blue(core))
        c.drawPath(f2, fillP)
        val f3 = Path().apply { moveTo(60f, 165f); lineTo(126f, 128f); lineTo(106f, 224f); close() }
        fillP.color = Color.argb(56, 8, 18, 32)
        c.drawPath(f3, fillP)
        c.restore()
    }

    private fun drawNeonLedGlyph(
        c: Canvas,
        type: PowerUpType,
        cx: Float,
        cy: Float,
        scale: Float,
        neon: Int,
        core: Int,
        glow: Int,
        vividTrackFill: Boolean = false
    ) {
        c.save()
        c.translate(cx, cy)
        c.scale(scale, scale)
        c.translate(-cx, -cy)
        val strokeW = if (vividTrackFill) 8.4f else 7.2f

        when (type) {
            PowerUpType.NITRO -> {
                // Iconic bold luminous faceted lightning bolt
                val bolt = Path().apply {
                    moveTo(cx + 14f, 52f)
                    lineTo(cx - 46f, 134f)
                    lineTo(cx - 2f, 134f)
                    lineTo(cx - 20f, 206f)
                    lineTo(cx + 48f, 114f)
                    lineTo(cx + 4f, 114f)
                    close()
                }
                drawFacetedGlassFill(c, bolt, neon, core, glow, vividTrackFill)
                drawLedStrokePath(c, bolt, neon, core, strokeW, intense = vividTrackFill)
            }
            PowerUpType.BOLT -> {
                // Triple diagonal neon purple missiles/bolts
                for ((ox, oy, sc) in listOf(
                    Triple(10f, -8f, 1.05f),
                    Triple(-38f, -24f, 0.72f),
                    Triple(36f, 28f, 0.72f)
                )) {
                    c.save()
                    c.translate(cx + ox, cy + oy)
                    c.rotate(42f)
                    c.scale(sc, sc)
                    val m = Path().apply {
                        moveTo(0f, -44f)
                        quadTo(16f, -18f, 12f, 24f)
                        lineTo(22f, 36f)
                        lineTo(8f, 32f)
                        lineTo(0f, 44f)
                        lineTo(-8f, 32f)
                        lineTo(-22f, 36f)
                        lineTo(-12f, 24f)
                        quadTo(-16f, -18f, 0f, -44f)
                        close()
                    }
                    val trails = Path().apply {
                        moveTo(-4f, 48f); lineTo(-10f, 70f)
                        moveTo(4f, 48f); lineTo(10f, 68f)
                    }
                    drawFacetedGlassFill(c, m, neon, core, glow, vividTrackFill)
                    drawLedStrokePath(c, m, neon, core, strokeW * 0.78f, intense = vividTrackFill)
                    drawLedStrokePath(c, trails, neon, core, strokeW * 0.65f, intense = vividTrackFill)
                    c.restore()
                }
            }
            PowerUpType.SHUNT -> {
                // Angled glowing red/coral LED rocket/missile with flame exhaust trails!
                c.save()
                c.translate(cx, cy)
                c.rotate(42f)
                val body = Path().apply {
                    moveTo(0f, -72f)
                    quadTo(28f, -34f, 22f, 26f)
                    lineTo(40f, 52f)
                    lineTo(20f, 44f)
                    lineTo(14f, 56f)
                    lineTo(-14f, 56f)
                    lineTo(-20f, 44f)
                    lineTo(-40f, 52f)
                    lineTo(-22f, 26f)
                    quadTo(-28f, -34f, 0f, -72f)
                    close()
                }
                val details = Path().apply {
                    moveTo(-18f, -26f); lineTo(18f, -26f)
                    moveTo(-10f, 64f); lineTo(-14f, 90f)
                    moveTo(0f, 64f); lineTo(0f, 96f)
                    moveTo(10f, 64f); lineTo(14f, 90f)
                }
                drawFacetedGlassFill(c, body, neon, core, glow, vividTrackFill)
                drawLedStrokePath(c, body, neon, core, strokeW * 0.88f, intense = vividTrackFill)
                drawLedStrokePath(c, details, neon, core, strokeW * 0.70f, intense = vividTrackFill)
                c.restore()
            }
            PowerUpType.SNOWBALL -> {
                // Crisp 6-branch ice-blue LED snowflake with glowing core crystal on track!
                if (vividTrackFill) {
                    val coreHex = Path().apply {
                        for (i in 0 until 6) {
                            val a = i * (PI.toFloat() / 3f)
                            val px = cx + cos(a) * 34f
                            val py = cy + sin(a) * 34f
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawFacetedGlassFill(c, coreHex, neon, core, glow, vivid = true)
                }
                val snow = Path()
                for (i in 0 until 6) {
                    val ang = i * (PI.toFloat() / 3f)
                    val dx = cos(ang); val dy = sin(ang)
                    snow.moveTo(cx, cy)
                    snow.lineTo(cx + dx * 68f, cy + dy * 68f)
                    val bx = cx + dx * 46f; val by = cy + dy * 46f
                    snow.moveTo(bx + cos(ang + 0.85f) * 20f, by + sin(ang + 0.85f) * 20f)
                    snow.lineTo(bx, by)
                    snow.lineTo(bx + cos(ang - 0.85f) * 20f, by + sin(ang - 0.85f) * 20f)
                    val ix = cx + dx * 28f; val iy = cy + dy * 28f
                    snow.moveTo(ix + cos(ang + 0.85f) * 14f, iy + sin(ang + 0.85f) * 14f)
                    snow.lineTo(ix, iy)
                    snow.lineTo(ix + cos(ang - 0.85f) * 14f, iy + sin(ang - 0.85f) * 14f)
                }
                drawLedStrokePath(c, snow, neon, core, strokeW * 0.72f, intense = vividTrackFill)
            }
            PowerUpType.BARGE -> {
                // Shellshock: glowing central crystalline orb + triple concentric shockwave arcs!
                val orb = Path().apply { addCircle(cx, cy, if (vividTrackFill) 22f else 12f, Path.Direction.CW) }
                drawFacetedGlassFill(c, orb, neon, core, glow, vividTrackFill)
                val waves = Path()
                for (r in floatArrayOf(30f, 50f, 70f)) {
                    val oval = RectF(cx - r, cy - r, cx + r, cy + r)
                    waves.addArc(oval, -42f, 84f)
                    waves.addArc(oval, 138f, 84f)
                }
                waves.addCircle(cx, cy, 12f, Path.Direction.CW)
                drawLedStrokePath(c, waves, neon, core, strokeW * 0.82f, intense = vividTrackFill)
            }
            PowerUpType.MINE -> {
                // Spiked neon orange sea-mine with inner core circle
                val mine = Path()
                val pts = 8
                for (i in 0 until pts * 2) {
                    val r = if (i % 2 == 0) 74f else 48f
                    val ang = i * (PI.toFloat() / pts) - PI.toFloat() * 0.5f
                    val px = cx + cos(ang) * r
                    val py = cy + sin(ang) * r
                    if (i == 0) mine.moveTo(px, py) else mine.lineTo(px, py)
                }
                mine.close()
                drawFacetedGlassFill(c, mine, neon, core, glow, vividTrackFill)
                mine.addCircle(cx, cy, 24f, Path.Direction.CW)
                drawLedStrokePath(c, mine, neon, core, strokeW * 0.82f, intense = vividTrackFill)
            }
            PowerUpType.SHIELD -> {
                // Crisp double-rimmed crystalline white/silver shield
                val outer = Path().apply {
                    moveTo(cx, 54f)
                    quadTo(cx + 34f, 68f, cx + 62f, 70f)
                    lineTo(cx + 56f, 134f)
                    quadTo(cx + 46f, 178f, cx, 206f)
                    quadTo(cx - 46f, 178f, cx - 56f, 134f)
                    lineTo(cx - 62f, 70f)
                    quadTo(cx - 34f, 68f, cx, 54f)
                    close()
                }
                val inner = Path().apply {
                    moveTo(cx, 74f)
                    quadTo(cx + 26f, 84f, cx + 44f, 86f)
                    lineTo(cx + 40f, 132f)
                    quadTo(cx + 32f, 162f, cx, 184f)
                    quadTo(cx - 32f, 162f, cx - 40f, 132f)
                    lineTo(cx - 44f, 86f)
                    quadTo(cx - 26f, 84f, cx, 74f)
                    close()
                }
                drawFacetedGlassFill(c, outer, neon, core, glow, vivid = true)
                drawLedStrokePath(c, outer, neon, core, strokeW * 0.90f, intense = vividTrackFill)
                drawLedStrokePath(c, inner, neon, core, strokeW * 0.52f, intense = vividTrackFill)
            }
            PowerUpType.REPAIR -> {
                // Iconic angled open-end golden-yellow LED wrench
                c.save()
                c.translate(cx, cy)
                c.rotate(-44f)
                val w = Path().apply {
                    moveTo(-14f, 64f)
                    quadTo(-14f, 78f, 0f, 78f)
                    quadTo(14f, 78f, 14f, 64f)
                    lineTo(14f, -18f)
                    quadTo(38f, -26f, 34f, -58f)
                    lineTo(16f, -38f)
                    lineTo(-2f, -44f)
                    lineTo(-6f, -66f)
                    quadTo(-38f, -58f, -14f, -18f)
                    close()
                }
                drawFacetedGlassFill(c, w, neon, core, glow, vividTrackFill)
                drawLedStrokePath(c, w, neon, core, strokeW * 0.85f, intense = vividTrackFill)
                c.restore()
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
     * Drippy neon-green graffiti "OGRO" hood decal (transparent background) matching the Rat Rod Baja Fusca reference.
     */
    private fun createOgroHoodBitmap(): Bitmap {
        val w = 512
        val h = 384
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(4207)

        // Subtle spray-paint green halo mist
        p.color = Color.argb(56, 34, 197, 94)
        c.drawOval(RectF(26f, 88f, w - 26f, 260f), p)

        // Graffiti drip streaks running downward toward the front nose
        val dripXs = floatArrayOf(78f, 116f, 152f, 206f, 248f, 294f, 336f, 392f, 428f)
        for (i in dripXs.indices) {
            val dx = dripXs[i]
            val startY = 205f + rng.nextFloat() * 18f
            val len = 34f + rng.nextFloat() * 98f
            val sw = 5f + rng.nextFloat() * 8f
            p.color = Color.argb(235, 22, 163, 74)
            p.strokeWidth = sw
            p.strokeCap = Paint.Cap.ROUND
            c.drawLine(dx, startY, dx + (rng.nextFloat() - 0.5f) * 8f, startY + len, p)
            p.color = Color.argb(245, 74, 222, 128)
            p.strokeWidth = sw * 0.45f
            c.drawLine(dx - 1f, startY, dx - 1f + (rng.nextFloat() - 0.5f) * 5f, startY + len * 0.85f, p)
            c.drawCircle(dx, startY + len, sw * 0.52f, p)
        }

        // Bold skewed street-art "OGRO" lettering with dark outline and bright toxic-green fill
        c.save()
        c.translate(w * 0.5f, 190f)
        c.rotate(-6f)
        c.skew(-0.18f, 0f)
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 152f

        p.style = Paint.Style.STROKE
        p.strokeWidth = 22f
        p.strokeJoin = Paint.Join.ROUND
        p.color = Color.argb(235, 16, 42, 22)
        c.drawText("OGRO", 0f, 38f, p)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, -86f, 0f, 52f,
            intArrayOf(Color.rgb(134, 239, 172), Color.rgb(34, 197, 94), Color.rgb(21, 128, 61)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawText("OGRO", 0f, 38f, p)
        p.shader = null
        c.restore()

        // Fine weathered speckles & rust chips across lettering for patina integration
        p.style = Paint.Style.FILL
        for (i in 0 until 130) {
            val sx = 35f + rng.nextFloat() * (w - 70f)
            val sy = 80f + rng.nextFloat() * 185f
            val r = 2f + rng.nextFloat() * 6f
            p.color = Color.argb(rng.nextInt(30, 95), 112, 62, 34)
            c.drawCircle(sx, sy, r, p)
        }
        return bmp
    }

    /**
     * Weathered faded-white painted door circle patch matching the Rat Rod Baja Fusca reference.
     */
    private fun createOgroDoorBitmap(): Bitmap {
        val size = 384
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = size * 0.5f
        val cy = size * 0.5f
        val rng = Random(7741)

        // Base off-white distressed circle
        p.color = Color.argb(232, 224, 214, 198)
        c.drawCircle(cx, cy, size * 0.42f, p)

        // Inner grime / chipped patina ring
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.argb(115, 130, 92, 62)
        c.drawCircle(cx, cy, size * 0.41f, p)

        // Heavy rust scuffs & vertical rain streaks peeking through the white circle
        p.style = Paint.Style.FILL
        for (i in 0 until 180) {
            val ang = rng.nextFloat() * 2f * Math.PI.toFloat()
            val dist = sqrt(rng.nextFloat()) * size * 0.41f
            val rx = cx + cos(ang) * dist
            val ry = cy + sin(ang) * dist
            val rr = 3f + rng.nextFloat() * 16f
            p.color = if (rng.nextFloat() < 0.68f) {
                Color.argb(rng.nextInt(45, 145), 124, 72, 38)
            } else {
                Color.argb(rng.nextInt(30, 95), 78, 46, 26)
            }
            c.drawCircle(rx, ry, rr, p)
        }
        for (i in 0 until 18) {
            val sx = cx - size * 0.34f + rng.nextFloat() * size * 0.68f
            val sy = cy - size * 0.32f + rng.nextFloat() * size * 0.42f
            p.color = Color.argb(rng.nextInt(40, 110), 116, 66, 36)
            c.drawRect(sx, sy, sx + 4f + rng.nextFloat() * 10f, sy + 24f + rng.nextFloat() * 72f, p)
        }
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
        // Warm sunlit reddish-terracotta dirt road with darker wheel ruts & golden-tan grassy shoulders
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(122, 108, 60),
                Color.rgb(168, 122, 74),
                Color.rgb(184, 126, 78),
                Color.rgb(138, 86, 52),
                Color.rgb(176, 118, 72),
                Color.rgb(186, 130, 82),
                Color.rgb(176, 118, 72),
                Color.rgb(138, 86, 52),
                Color.rgb(184, 126, 78),
                Color.rgb(168, 122, 74),
                Color.rgb(122, 108, 60)
            ),
            floatArrayOf(0f, 0.06f, 0.14f, 0.27f, 0.39f, 0.50f, 0.61f, 0.73f, 0.86f, 0.94f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        val rng = Random(902)
        // Broad smooth packed clay streaks
        for (i in 0 until 44) {
            val sx = rng.nextFloat() * size
            val sw = 8f + rng.nextFloat() * 24f
            p.color = if (i % 2 == 0) Color.argb(26, 108, 62, 34) else Color.argb(24, 212, 162, 108)
            c.drawRect(sx, 0f, sx + sw, size.toFloat(), p)
        }
        // Fine warm ochre soil & reddish dust speckle
        for (i in 0 until 5200) {
            val dark = rng.nextBoolean()
            val a = rng.nextInt(28, 78)
            p.color = if (dark) Color.argb(a, 104, 62, 34) else Color.argb(a, 212, 158, 102)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val s = if (i % 7 == 0) 4.4f else 2.2f
            c.drawRect(x, y, x + s, y + s * 1.35f, p)
        }
        // Defined longitudinal tire ruts along left & right tracks
        p.color = Color.argb(56, 88, 52, 28)
        for (k in 0 until 24) {
            val lx = if (k < 12) 108f + rng.nextFloat() * 68f else 336f + rng.nextFloat() * 68f
            c.drawRect(lx, 0f, lx + 2.6f + rng.nextFloat() * 3.5f, size.toFloat(), p)
        }
        // Scattered pebbles & dusty sunlit edge stones
        for (i in 0 until 340) {
            val v = rng.nextInt(152, 214)
            p.color = Color.argb(160, v, (v * 0.85f).toInt(), (v * 0.65f).toInt())
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 1.4f + rng.nextFloat() * 2.4f, p)
        }
        return bmp
    }

    private fun createGravelRoadBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Crisp light-grey/warm-tan crushed stone (cascalho) clearly contrasting against reddish dirt
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(138, 128, 108),
                Color.rgb(168, 160, 145),
                Color.rgb(138, 130, 118),
                Color.rgb(174, 166, 152),
                Color.rgb(138, 130, 118),
                Color.rgb(168, 160, 145),
                Color.rgb(138, 128, 108)
            ),
            floatArrayOf(0f, 0.12f, 0.28f, 0.50f, 0.72f, 0.88f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        val rng = Random(917)
        for (i in 0 until 6600) {
            val base = rng.nextInt(94, 218)
            val warm = rng.nextInt(-6, 16)
            p.color = Color.argb(200, (base + warm).coerceIn(0, 255), base.coerceIn(0, 255), (base - 10).coerceIn(0, 255))
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val w = 2.2f + rng.nextFloat() * 4.8f
            val h = 1.9f + rng.nextFloat() * 4.0f
            c.drawRect(x, y, x + w, y + h, p)
        }
        // Crisp dark stone crevices for unmistakable pebble crunch
        for (i in 0 until 1500) {
            p.color = Color.argb(120, 62, 54, 46)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 3.2f, y + 3.2f, p)
        }
        return bmp
    }

    private fun createMudPuddleBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 40, 22))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(944)
        // Transition edges blending into warm dirt road
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(154, 108, 66), Color.rgb(74, 46, 24),
                Color.rgb(52, 32, 16), Color.rgb(74, 46, 24),
                Color.rgb(154, 108, 66)
            ),
            floatArrayOf(0f, 0.14f, 0.50f, 0.86f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        // Thick churned wet mud swirls
        for (i in 0 until 54) {
            val cx = 56f + rng.nextFloat() * (size - 112f)
            val cy = rng.nextFloat() * size
            val rx = 38f + rng.nextFloat() * 94f
            val ry = 26f + rng.nextFloat() * 78f
            p.color = if (i % 3 == 0) Color.argb(165, 36, 22, 12) else Color.argb(135, 88, 56, 28)
            c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
        }
        // Deep glossy standing mud-water pools reflecting warm sunset sky
        for (i in 0 until 24) {
            val cx = 92f + rng.nextFloat() * (size - 184f)
            val cy = rng.nextFloat() * size
            val rx = 44f + rng.nextFloat() * 92f
            val ry = 36f + rng.nextFloat() * 72f
            p.shader = RadialGradient(
                cx, cy, max(rx, ry),
                intArrayOf(Color.argb(228, 32, 24, 18), Color.argb(200, 56, 38, 24), Color.argb(0, 56, 36, 18)),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
            p.shader = null
            // Warm golden-amber sunset reflection glint on slick mud puddles
            p.color = Color.argb(68, 248, 192, 128)
            c.drawOval(RectF(cx - rx * 0.56f, cy - ry * 0.24f, cx + rx * 0.56f, cy + ry * 0.14f), p)
        }
        // Heavy carved wet tire tracks through the mud bog
        p.color = Color.argb(150, 28, 16, 8)
        for (rx in floatArrayOf(136f, 376f)) {
            c.drawRect(rx - 30f, 0f, rx + 30f, size.toFloat(), p)
        }
        return bmp
    }

    private fun createWoodBridgeBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(92, 58, 32))
        val rng = Random(977)
        val plankCount = 14
        val plankH = size.toFloat() / plankCount
        for (i in 0 until plankCount) {
            val y0 = i * plankH
            val tone = rng.nextInt(-18, 22)
            val r = (138 + tone).coerceIn(72, 184)
            val g = (92 + (tone * 0.72f).toInt()).coerceIn(48, 134)
            val b = (54 + (tone * 0.48f).toInt()).coerceIn(28, 86)
            p.color = Color.rgb(r, g, b)
            c.drawRect(0f, y0 + 2f, size.toFloat(), y0 + plankH - 2f, p)
            // Wood grain fibers across each plank
            for (gIdx in 0 until 14) {
                val gy = y0 + 3f + rng.nextFloat() * (plankH - 6f)
                p.color = if (gIdx % 2 == 0) Color.argb(38, 62, 34, 16) else Color.argb(28, 188, 140, 92)
                c.drawRect(0f, gy, size.toFloat(), gy + 1.8f, p)
            }
            // Dark plank gap seam
            p.color = Color.rgb(42, 24, 12)
            c.drawRect(0f, y0, size.toFloat(), y0 + 3.2f, p)
            // Iron bolts/nails near both outer edges
            p.color = Color.rgb(48, 44, 40)
            for (nx in floatArrayOf(28f, 64f, size - 64f, size - 28f)) {
                c.drawCircle(nx, y0 + plankH * 0.5f, 3.8f, p)
            }
        }
        // Subtle longitudinal worn rubber/dust tire track strips along wooden deck
        p.color = Color.argb(46, 52, 32, 18)
        for (rx in floatArrayOf(132f, 380f)) {
            c.drawRect(rx - 42f, 0f, rx + 42f, size.toFloat(), p)
        }
        // Heavy timber curb runner planks along both deck edges
        p.color = Color.rgb(86, 54, 28)
        c.drawRect(0f, 0f, 20f, size.toFloat(), p)
        c.drawRect(size - 20f, 0f, size.toFloat(), size.toFloat(), p)
        return bmp
    }

    /**
     * Converts a tileable surface bitmap into a smooth organic degradê fade strip:
     * y = 0 (v = 0) stays 100% opaque to meet the surface seamlessly, fading with wavy
     * natural tire/dust tongues down to fully transparent at y = height (v = 1).
     */
    private fun applyVerticalFadeMask(src: Bitmap, seed: Int, strength: Float): Bitmap {
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        src.recycle()

        val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        val rng = Random(seed)
        val p1 = rng.nextFloat() * 6.283f
        val p2 = rng.nextFloat() * 6.283f
        val p3 = rng.nextFloat() * 6.283f
        for (x in 0 until w) {
            val u = x.toFloat() / w
            // Tire tracks reach slightly further out for realistic organic blending
            val rutBonus = exp(-((u - 0.27f) / 0.10f).pow(2)) * 0.16f +
                exp(-((u - 0.73f) / 0.10f).pow(2)) * 0.16f
            val wave = (sin(u * 12.566f + p1) * 0.45f +
                sin(u * 25.132f + p2) * 0.35f +
                cos(u * 43.98f + p3) * 0.20f) * strength
            val fadeEnd = (0.86f + wave + rutBonus).coerceIn(0.45f, 0.99f)
            val fadeStart = (fadeEnd * 0.12f).coerceIn(0.02f, 0.20f)
            for (y in 0 until h) {
                val fy = y.toFloat() / (h - 1)
                val t = ((fy - fadeStart) / (fadeEnd - fadeStart)).coerceIn(0f, 1f)
                // Smoothstep curve for buttery degradê with zero harsh cutoff line
                val alpha = ((1f - t * t * (3f - 2f * t)) * 255f).toInt().coerceIn(0, 255)
                pixels[y * w + x] = (alpha shl 24) or 0x00FFFFFF
            }
        }
        mask.setPixels(pixels, 0, w, 0, 0, w, h)
        val maskPaint = Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        c.drawBitmap(mask, 0f, 0f, maskPaint)
        mask.recycle()
        return out
    }

    private fun createRioAsphaltBitmap(): Bitmap {
        val size = 512
        val pixels = IntArray(size * size)
        val rng = Random(303)

        // Textured coastal slate-grey asphalt with subtle lane wear
        val laneBase = IntArray(size)
        for (x in 0 until size) {
            val u = x.toFloat() / size.toFloat()
            val wear = (
                kotlin.math.exp(-((u - 0.16f) * (u - 0.16f)) / 0.008f) +
                kotlin.math.exp(-((u - 0.50f) * (u - 0.50f)) / 0.010f) +
                kotlin.math.exp(-((u - 0.84f) * (u - 0.84f)) / 0.008f)
            ).coerceIn(0f, 1f)
            laneBase[x] = (74f - wear * 16f).toInt().coerceIn(44, 84)
        }
        for (y in 0 until size) {
            val rowOff = y * size
            for (x in 0 until size) {
                val n1 = rng.nextInt(-15, 16)
                val n2 = if (rng.nextInt(10) == 0) rng.nextInt(-18, 22) else 0
                val d = n1 + n2
                val base = laneBase[x]
                pixels[rowOff + x] = Color.rgb(
                    (base + d).coerceIn(30, 128),
                    (base + 5 + d).coerceIn(34, 134),
                    (base + 11 + d).coerceIn(40, 142)
                )
            }
        }

        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        val c = Canvas(bmp)
        val p = Paint()

        // Crushed granite/quartz aggregate chips for authentic coastal road grain
        for (i in 0 until 7200) {
            val v = rng.nextInt(42, 114)
            p.color = Color.argb(rng.nextInt(54, 110), v, v + 4, v + 8)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val sz = if (i % 6 == 0) 3.0f else 1.9f
            c.drawRect(x, y, x + sz, y + sz, p)
            if (y + sz > size) c.drawRect(x, y - size, x + sz, y - size + sz, p)
        }
        // Subtle matte tire wear tracks
        p.color = Color.argb(38, 28, 32, 38)
        for (lx in floatArrayOf(102f, 128f, 232f, 258f, 366f, 392f)) {
            c.drawRect(lx, 0f, lx + 11f, size.toFloat(), p)
        }
        // Razor-crisp solid white edge lines
        p.color = Color.argb(242, 246, 248, 252)
        c.drawRect(9f, 0f, 20f, size.toFloat(), p)
        c.drawRect(size - 20f, 0f, size - 9f, size.toFloat(), p)
        // White dashed lane dividers (u=0 is RIGHT -s.rx, u=1 is LEFT +s.rx)
        for (dx in floatArrayOf(size * 0.17f, size * 0.68f, size * 0.84f)) {
            c.drawRect(dx - 4f, 22f, dx + 4f, 180f, p)
            c.drawRect(dx - 4f, 278f, dx + 4f, 436f, p)
        }
        // Vibrant double yellow divider lines just RIGHT of center (u = 0.38f)
        p.color = Color.rgb(244, 198, 28)
        val yx = size * 0.38f
        c.drawRect(yx - 10f, 0f, yx - 3f, size.toFloat(), p)
        c.drawRect(yx + 3f, 0f, yx + 10f, size.toFloat(), p)
        // Light road grain wear across lane paint
        for (i in 0 until 260) {
            p.color = Color.argb(rng.nextInt(24, 58), 58, 62, 70)
            val lx = if (i % 2 == 0) yx - 10f + rng.nextFloat() * 20f else 9f + rng.nextFloat() * 11f
            val ly = rng.nextFloat() * size
            c.drawRect(lx, ly, lx + 2.0f, ly + 2.0f, p)
        }
        return bmp
    }

    private fun createRioBuildingFacadeBitmap(): Bitmap {
        val w = 256
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(240, 236, 226))
        val p = Paint()
        for (row in 0 until 16) {
            val slabY = row * 32f
            p.color = Color.rgb(214, 208, 196)
            c.drawRect(0f, slabY + 24f, w.toFloat(), slabY + 32f, p)
            p.color = Color.rgb(252, 250, 246)
            c.drawRect(0f, slabY + 21f, w.toFloat(), slabY + 24f, p)
        }
        val rng = Random(707)
        for (row in 0 until 16) {
            val y = row * 32f + 4f
            for (col in 0 until 5) {
                val x = 14f + col * 48f
                val shade = rng.nextFloat()
                p.color = when {
                    shade < 0.30f -> Color.rgb(96, 146, 188)
                    shade < 0.62f -> Color.rgb(68, 110, 148)
                    shade < 0.84f -> Color.rgb(52, 84, 118)
                    else -> Color.rgb(128, 178, 214)
                }
                c.drawRect(x, y, x + 32f, y + 17f, p)
                p.color = Color.argb(72, 242, 250, 255)
                c.drawRect(x + 3f, y + 2f, x + 12f, y + 15f, p)
                p.color = Color.argb(128, 30, 41, 59)
                c.drawRect(x + 15f, y, x + 17f, y + 17f, p)
            }
        }
        return bmp
    }

    private fun createRioOceanBitmap(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(12, 166, 224))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, sz.toFloat(), sz.toFloat(),
            intArrayOf(Color.rgb(6, 148, 204), Color.rgb(18, 186, 232), Color.rgb(10, 140, 200), Color.rgb(24, 194, 234)),
            floatArrayOf(0f, 0.35f, 0.68f, 1f),
            Shader.TileMode.MIRROR
        )
        c.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), p)
        p.shader = null
        val rng = Random(512)
        p.style = Paint.Style.STROKE
        for (i in 0 until 52) {
            val wy = rng.nextFloat() * sz
            val wx = rng.nextFloat() * sz
            val wl = 36f + rng.nextFloat() * 84f
            p.strokeWidth = 2.6f + rng.nextFloat() * 3.2f
            p.color = Color.argb(rng.nextInt(105, 195), 232, 252, 255)
            c.drawLine(wx, wy, wx + wl, wy + (rng.nextFloat() - 0.5f) * 8f, p)
        }
        p.style = Paint.Style.FILL
        for (i in 0 until 32) {
            val wx = rng.nextFloat() * sz
            val wy = rng.nextFloat() * sz
            p.color = Color.argb(48, 2, 102, 158)
            c.drawOval(RectF(wx, wy, wx + 48f + rng.nextFloat() * 54f, wy + 8f + rng.nextFloat() * 8f), p)
        }
        return bmp
    }

    private fun createTunnelHazardBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(248, 204, 28)) // vibrant yellow safety stripe base
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 28, 34) }
        // Bold diagonal black chevron stripes matching image_611663bc.png & image_f8d07b02.png
        val step = 64f
        var x = -sz.toFloat()
        while (x < sz * 2f) {
            val path = Path().apply {
                moveTo(x, 0f)
                lineTo(x + 32f, 0f)
                lineTo(x + 32f + sz * 0.45f, sz.toFloat())
                lineTo(x + sz * 0.45f, sz.toFloat())
                close()
            }
            c.drawPath(path, p)
            x += step
        }
        return bmp
    }

    private fun createRioGantrySignBitmap(): Bitmap {
        val w = 512
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(16, 128, 68)) // Brazilian highway green sign
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 7f
        p.color = Color.WHITE
        c.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 14f, 14f, p)
        // Divider between left & right destinations
        p.strokeWidth = 4f
        c.drawLine(w * 0.5f, 16f, w * 0.5f, h - 16f, p)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = 34f
        c.drawText("TÚNEL REBOUÇAS", w * 0.25f, 70f, p)
        c.drawText("ARCOS DA LAPA", w * 0.75f, 70f, p)
        p.textSize = 26f
        p.color = Color.rgb(250, 232, 120)
        c.drawText("⬇  CENTRO", w * 0.25f, 122f, p)
        c.drawText("SÃO CONRADO  ⬇", w * 0.75f, 122f, p)
        return bmp
    }

    fun dispose() {
        if (allTextures.isNotEmpty()) {
            GLES30.glDeleteTextures(allTextures.size, allTextures.toIntArray(), 0)
            allTextures.clear()
        }
    }
}
