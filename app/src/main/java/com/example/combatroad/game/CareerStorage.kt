package com.example.combatroad.game

import android.app.ActivityManager
import android.content.Context
import com.example.combatroad.model.*
import org.json.JSONArray
import org.json.JSONObject

class CareerStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CareerRecords {
        val raw = prefs.getString(KEY_DATA, null) ?: return CareerRecords()
        return try {
            val json = JSONObject(raw)

            val bestLaps = mutableMapOf<String, BestLapRecord>()
            json.optJSONObject("bestLapsByTrack")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val rec = obj.optJSONObject(k)
                    if (rec != null) {
                        val t = rec.optDouble("timeSec", 0.0).toFloat()
                        val c = rec.optString("carName", "")
                        if (t > 0f) bestLaps[k] = BestLapRecord(t, c)
                    }
                }
            }

            val trophies = mutableListOf<CupTrophyRecord>()
            json.optJSONArray("trophies")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val t = arr.optJSONObject(i) ?: continue
                    trophies.add(
                        CupTrophyRecord(
                            category = CarCategoryId.fromId(t.optString("category", "D")),
                            cupName = t.optString("cupName", "Copa"),
                            difficulty = DifficultyLevel.fromId(t.optString("difficulty", "pro")),
                            rank = t.optInt("rank", 1),
                            points = t.optInt("points", 0),
                            carName = t.optString("carName", ""),
                            dateIso = t.optString("dateIso", "")
                        )
                    )
                }
            }

            val palettes = mutableMapOf<String, String>()
            json.optJSONObject("selectedPalettesByCar")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    palettes[k] = obj.optString(k, "")
                }
            }

            val medals = mutableMapOf<String, CareerMedal>()
            json.optJSONObject("careerMedalsByTrack")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val m = CareerMedal.entries.firstOrNull { it.id == obj.optString(k, "none") }
                        ?: CareerMedal.NONE
                    medals[k] = m
                }
            }

            val completedMissions = mutableMapOf<String, Boolean>()
            json.optJSONObject("careerMissionCompletedByTrack")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    completedMissions[k] = obj.optBoolean(k, false)
                }
            }

            val activeMissions = mutableMapOf<String, CareerMissionSpec>()
            json.optJSONObject("careerActiveMissionsByTrack")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val m = obj.optJSONObject(k) ?: continue
                    val mDiffStr = m.optString("missionDifficulty", "")
                    val mDiff = CareerMissionDifficulty.entries.firstOrNull { it.id == mDiffStr }
                    val pwStr = m.optString("powerUpType", "")
                    val pw = PowerUpType.entries.firstOrNull { it.id == pwStr }
                    activeMissions[k] = CareerMissionSpec(
                        id = m.optString("id", ""),
                        type = CareerMissionType.fromId(m.optString("type", "rings")),
                        missionDifficulty = mDiff,
                        title = m.optString("title", ""),
                        description = m.optString("description", ""),
                        targetValue = m.optDouble("targetValue", 1.0).toFloat(),
                        powerUpType = pw,
                        rankThreshold = if (m.has("rankThreshold")) m.optInt("rankThreshold") else null,
                        bonusPoints = m.optInt("bonusPoints", 100)
                    )
                }
            }

            val cheats = mutableSetOf<String>()
            json.optJSONArray("unlockedCheats")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotEmpty()) cheats.add(s)
                }
            }

            val unlockedCars = mutableSetOf<String>()
            json.optJSONArray("unlockedCarIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotEmpty()) unlockedCars.add(s)
                }
            }

            val revealedCars = mutableSetOf<String>()
            json.optJSONArray("revealedCarIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotEmpty()) revealedCars.add(s)
                }
            }

            val bestStars = mutableMapOf<String, Int>()
            json.optJSONObject("bestStarsByTrack")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optInt(k, 0).coerceIn(0, 3)
                    if (v > 0) bestStars[k] = v
                }
            }

            val bundles = mutableSetOf<String>()
            json.optJSONArray("purchasedBundleIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotEmpty()) bundles.add(s)
                }
            }

            val unlockedAchs = mutableSetOf<String>()
            json.optJSONArray("unlockedAchievementIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotEmpty()) unlockedAchs.add(s)
                }
            }

            val achStats = json.optJSONObject("achievementStats")?.let { obj ->
                AchievementStats(
                    currentWinStreak = obj.optInt("currentWinStreak", 0),
                    bestWinStreak = obj.optInt("bestWinStreak", 0),
                    racesEasy = obj.optInt("racesEasy", 0),
                    racesMedium = obj.optInt("racesMedium", 0),
                    racesHard = obj.optInt("racesHard", 0),
                    racesSplitScreen = obj.optInt("racesSplitScreen", 0),
                    racesLan = obj.optInt("racesLan", 0),
                    racesOnline = obj.optInt("racesOnline", 0),
                    totalDriftSeconds = obj.optDouble("totalDriftSeconds", 0.0).toFloat(),
                    cleanRaces = obj.optInt("cleanRaces", 0),
                    noPowerUpHardWins = obj.optInt("noPowerUpHardWins", 0),
                    highSpeedSeconds = obj.optDouble("highSpeedSeconds", 0.0).toFloat(),
                    timesWrecked = obj.optInt("timesWrecked", 0),
                    enemiesWrecked = obj.optInt("enemiesWrecked", 0),
                    cashPurchased = obj.optInt("cashPurchased", 0)
                )
            } ?: AchievementStats()

            CareerRecords(
                bestLapsByTrack = bestLaps,
                trophies = trophies,
                totalRaces = json.optInt("totalRaces", 0),
                totalWins = json.optInt("totalWins", 0),
                careerPoints = json.optInt("careerPoints", 0),
                selectedPalettesByCar = palettes,
                careerMedalsByTrack = medals,
                careerMissionCompletedByTrack = completedMissions,
                careerActiveMissionsByTrack = activeMissions,
                unlockedCheats = cheats,
                cashBalance = json.optInt("cashBalance", 0).coerceAtLeast(0),
                unlockedCarIds = unlockedCars,
                revealedCarIds = revealedCars,
                bestStarsByTrack = bestStars,
                purchasedBundleIds = bundles,
                cheatPassPurchased = json.optBoolean("cheatPassPurchased", false),
                achievementStats = achStats,
                unlockedAchievementIds = unlockedAchs
            )
        } catch (_: Exception) {
            CareerRecords()
        }
    }

    fun save(records: CareerRecords) {
        val json = JSONObject().apply {
            put("totalRaces", records.totalRaces)
            put("totalWins", records.totalWins)
            put("careerPoints", records.careerPoints)

            val bestObj = JSONObject()
            records.bestLapsByTrack.forEach { (k, v) ->
                bestObj.put(k, JSONObject().apply {
                    put("timeSec", v.timeSec.toDouble())
                    put("carName", v.carName)
                })
            }
            put("bestLapsByTrack", bestObj)

            val trophiesArr = JSONArray()
            records.trophies.forEach { t ->
                trophiesArr.put(JSONObject().apply {
                    put("category", t.category.id)
                    put("cupName", t.cupName)
                    put("difficulty", t.difficulty.id)
                    put("rank", t.rank)
                    put("points", t.points)
                    put("carName", t.carName)
                    put("dateIso", t.dateIso)
                })
            }
            put("trophies", trophiesArr)

            val palObj = JSONObject()
            records.selectedPalettesByCar.forEach { (k, v) -> palObj.put(k, v) }
            put("selectedPalettesByCar", palObj)

            val medObj = JSONObject()
            records.careerMedalsByTrack.forEach { (k, v) -> medObj.put(k, v.id) }
            put("careerMedalsByTrack", medObj)

            val compObj = JSONObject()
            records.careerMissionCompletedByTrack.forEach { (k, v) -> compObj.put(k, v) }
            put("careerMissionCompletedByTrack", compObj)

            val actObj = JSONObject()
            records.careerActiveMissionsByTrack.forEach { (k, v) ->
                actObj.put(k, JSONObject().apply {
                    put("id", v.id)
                    put("type", v.type.id)
                    v.missionDifficulty?.let { put("missionDifficulty", it.id) }
                    put("title", v.title)
                    put("description", v.description)
                    put("targetValue", v.targetValue.toDouble())
                    v.powerUpType?.let { put("powerUpType", it.id) }
                    v.rankThreshold?.let { put("rankThreshold", it) }
                    put("bonusPoints", v.bonusPoints)
                })
            }
            put("careerActiveMissionsByTrack", actObj)

            val cheatsArr = JSONArray()
            records.unlockedCheats.forEach { cheatsArr.put(it) }
            put("unlockedCheats", cheatsArr)

            put("cashBalance", records.cashBalance.coerceAtLeast(0))

            val unlockedArr = JSONArray()
            records.unlockedCarIds.forEach { unlockedArr.put(it) }
            put("unlockedCarIds", unlockedArr)

            val revealedArr = JSONArray()
            records.revealedCarIds.forEach { revealedArr.put(it) }
            put("revealedCarIds", revealedArr)

            val starsObj = JSONObject()
            records.bestStarsByTrack.forEach { (k, v) -> starsObj.put(k, v.coerceIn(0, 3)) }
            put("bestStarsByTrack", starsObj)

            val bundleArr = JSONArray()
            records.purchasedBundleIds.forEach { bundleArr.put(it) }
            put("purchasedBundleIds", bundleArr)

            put("cheatPassPurchased", records.cheatPassPurchased)

            val s = records.achievementStats
            put("achievementStats", JSONObject().apply {
                put("currentWinStreak", s.currentWinStreak)
                put("bestWinStreak", s.bestWinStreak)
                put("racesEasy", s.racesEasy)
                put("racesMedium", s.racesMedium)
                put("racesHard", s.racesHard)
                put("racesSplitScreen", s.racesSplitScreen)
                put("racesLan", s.racesLan)
                put("racesOnline", s.racesOnline)
                put("totalDriftSeconds", s.totalDriftSeconds.toDouble())
                put("cleanRaces", s.cleanRaces)
                put("noPowerUpHardWins", s.noPowerUpHardWins)
                put("highSpeedSeconds", s.highSpeedSeconds.toDouble())
                put("timesWrecked", s.timesWrecked)
                put("enemiesWrecked", s.enemiesWrecked)
                put("cashPurchased", s.cashPurchased)
            })
            val achArr = JSONArray()
            records.unlockedAchievementIds.forEach { achArr.put(it) }
            put("unlockedAchievementIds", achArr)
        }
        prefs.edit().putString(KEY_DATA, json.toString()).apply()
    }

    fun loadGraphicsSettings(context: Context): GraphicsSettings {
        val savedQuality = prefs.getString(KEY_GFX_QUALITY, null)
        val savedAa = prefs.getString(KEY_GFX_AA, null)
        val showFps = prefs.getBoolean(KEY_GFX_SHOW_FPS, false)
        val portraitMode = prefs.getBoolean(KEY_GFX_PORTRAIT, false)
        val quality = if (savedQuality != null) {
            GraphicsQuality.fromId(savedQuality)
        } else {
            detectRecommendedQuality(context)
        }
        val aa = if (savedAa != null) {
            AntiAliasingMode.fromId(savedAa)
        } else {
            quality.defaultAa
        }
        return GraphicsSettings(quality = quality, antiAliasing = aa, showFps = showFps, portraitMode = portraitMode)
    }

    fun saveGraphicsSettings(settings: GraphicsSettings) {
        prefs.edit()
            .putString(KEY_GFX_QUALITY, settings.quality.id)
            .putString(KEY_GFX_AA, settings.antiAliasing.id)
            .putBoolean(KEY_GFX_SHOW_FPS, settings.showFps)
            .putBoolean(KEY_GFX_PORTRAIT, settings.portraitMode)
            .apply()
    }

    private fun detectRecommendedQuality(context: Context): GraphicsQuality {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val cores = Runtime.getRuntime().availableProcessors()
        val isLowRam = am?.isLowRamDevice == true
        return when {
            isLowRam || totalRamGb < 2.6 || cores <= 4 -> GraphicsQuality.LOW
            totalRamGb < 4.8 -> GraphicsQuality.MEDIUM
            else -> GraphicsQuality.HIGH
        }
    }

    fun loadAudioSettings(): AudioSettings = AudioSettings(
        menuMusic = MenuMusicTrack.fromKey(prefs.getString(KEY_AUDIO_MENU_MUSIC, null) ?: MenuMusicTrack.MARIOISH.key),
        powerUpSfxPack = PowerUpSfxPack.fromId(prefs.getString(KEY_AUDIO_POWERUP_PACK, null) ?: PowerUpSfxPack.USER_WAV.id),
        collisionSfxPack = CollisionSfxPack.fromId(prefs.getString(KEY_AUDIO_COLLISION_PACK, null) ?: CollisionSfxPack.CINEMA.id),
        musicVolume = prefs.getFloat(KEY_AUDIO_MUSIC_VOL, 0.88f).coerceIn(0f, 1.2f),
        sfxVolume = prefs.getFloat(KEY_AUDIO_SFX_VOL, 0.96f).coerceIn(0f, 1.2f),
        musicMuted = prefs.getBoolean(KEY_AUDIO_MUSIC_MUTED, false),
        sfxMuted = prefs.getBoolean(KEY_AUDIO_SFX_MUTED, false),
        vibrationEnabled = prefs.getBoolean(KEY_VIBRATION_ENABLED, true),
        vibrationStrength = prefs.getFloat(KEY_VIBRATION_STRENGTH, 1.0f).coerceIn(0f, 1.0f)
    )

    fun saveAudioSettings(settings: AudioSettings) {
        prefs.edit()
            .putString(KEY_AUDIO_MENU_MUSIC, settings.menuMusic.key)
            .putString(KEY_AUDIO_POWERUP_PACK, settings.powerUpSfxPack.id)
            .putString(KEY_AUDIO_COLLISION_PACK, settings.collisionSfxPack.id)
            .putFloat(KEY_AUDIO_MUSIC_VOL, settings.musicVolume.coerceIn(0f, 1.2f))
            .putFloat(KEY_AUDIO_SFX_VOL, settings.sfxVolume.coerceIn(0f, 1.2f))
            .putBoolean(KEY_AUDIO_MUSIC_MUTED, settings.musicMuted)
            .putBoolean(KEY_AUDIO_SFX_MUTED, settings.sfxMuted)
            .putBoolean(KEY_VIBRATION_ENABLED, settings.vibrationEnabled)
            .putFloat(KEY_VIBRATION_STRENGTH, settings.vibrationStrength.coerceIn(0f, 1.0f))
            .apply()
    }

    fun loadControlSettings(): ControlSettings = ControlSettings(
        touchMode = TouchControlMode.fromId(prefs.getString(KEY_CTRL_TOUCH_MODE, null) ?: TouchControlMode.TOUCH.id),
        autoAccelerate = prefs.getBoolean(KEY_CTRL_AUTO_ACCEL, true),
        rearviewEnabled = prefs.getBoolean(KEY_CTRL_REARVIEW, true),
        tiltSensitivity = prefs.getFloat(KEY_CTRL_TILT_SENS, 1.15f).coerceIn(0.5f, 2.2f),
        tiltDeadzone = prefs.getFloat(KEY_CTRL_TILT_DEADZONE, 0.05f).coerceIn(0f, 0.18f),
        tiltInvert = prefs.getBoolean(KEY_CTRL_TILT_INVERT, false),
        showPowerUpControls = prefs.getBoolean(KEY_CTRL_SHOW_POWERUPS, true),
        showBrakeControl = prefs.getBoolean(KEY_CTRL_SHOW_BRAKE, true),
        showDriftControl = prefs.getBoolean(KEY_CTRL_SHOW_DRIFT, true),
        tiltLayout = ControlsSideLayout.fromId(prefs.getString(KEY_CTRL_TILT_LAYOUT, null) ?: ControlsSideLayout.SPLIT.id)
    )

    fun saveControlSettings(settings: ControlSettings) {
        prefs.edit()
            .putString(KEY_CTRL_TOUCH_MODE, settings.touchMode.id)
            .putBoolean(KEY_CTRL_AUTO_ACCEL, settings.autoAccelerate)
            .putBoolean(KEY_CTRL_REARVIEW, settings.rearviewEnabled)
            .putFloat(KEY_CTRL_TILT_SENS, settings.tiltSensitivity.coerceIn(0.5f, 2.2f))
            .putFloat(KEY_CTRL_TILT_DEADZONE, settings.tiltDeadzone.coerceIn(0f, 0.18f))
            .putBoolean(KEY_CTRL_TILT_INVERT, settings.tiltInvert)
            .putBoolean(KEY_CTRL_SHOW_POWERUPS, settings.showPowerUpControls)
            .putBoolean(KEY_CTRL_SHOW_BRAKE, settings.showBrakeControl)
            .putBoolean(KEY_CTRL_SHOW_DRIFT, settings.showDriftControl)
            .putString(KEY_CTRL_TILT_LAYOUT, settings.tiltLayout.id)
            .apply()
    }

    fun loadCodesUnlocked(): Boolean = prefs.getBoolean(KEY_CODES_UNLOCKED, false)

    fun saveCodesUnlocked(unlocked: Boolean) {
        prefs.edit().putBoolean(KEY_CODES_UNLOCKED, unlocked).apply()
    }

    fun clearSettingsAndCacheKeepProgress(context: Context): CareerRecords {
        val savedRecordsJson = prefs.getString(KEY_DATA, null)
        val savedRecords = load()
        val keepCodes = savedRecords.cheatPassPurchased
        prefs.edit().apply {
            clear()
            if (savedRecordsJson != null) {
                putString(KEY_DATA, savedRecordsJson)
            }
            if (keepCodes) {
                putBoolean(KEY_CODES_UNLOCKED, true)
            }
        }.commit()
        cleanTempCache(context)
        return savedRecords
    }

    fun cleanTempCache(context: Context) {
        runCatching {
            context.cacheDir?.listFiles()?.forEach { file ->
                runCatching { file.deleteRecursively() }
            }
        }
        runCatching {
            context.codeCacheDir?.listFiles()?.forEach { file ->
                runCatching { file.deleteRecursively() }
            }
        }
    }

    fun reset() {
        prefs.edit().remove(KEY_DATA).apply()
    }

    companion object {
        private const val PREFS_NAME = "apex_blur_horizon_career_v1"
        private const val KEY_DATA = "records_json"
        private const val KEY_GFX_QUALITY = "gfx_quality_v1"
        private const val KEY_GFX_AA = "gfx_aa_v1"
        private const val KEY_GFX_SHOW_FPS = "gfx_show_fps_v1"
        private const val KEY_GFX_PORTRAIT = "gfx_portrait_v1"
        private const val KEY_CODES_UNLOCKED = "credits_codes_unlocked_v1"
        private const val KEY_AUDIO_MENU_MUSIC = "audio_menu_music_v2"
        private const val KEY_AUDIO_POWERUP_PACK = "audio_powerup_pack_v2"
        private const val KEY_AUDIO_COLLISION_PACK = "audio_collision_pack_v1"
        private const val KEY_AUDIO_MUSIC_VOL = "audio_music_vol_v1"
        private const val KEY_AUDIO_SFX_VOL = "audio_sfx_vol_v1"
        private const val KEY_AUDIO_MUSIC_MUTED = "audio_music_muted_v1"
        private const val KEY_AUDIO_SFX_MUTED = "audio_sfx_muted_v1"
        private const val KEY_VIBRATION_ENABLED = "audio_vibration_enabled_v1"
        private const val KEY_VIBRATION_STRENGTH = "audio_vibration_strength_v1"
        private const val KEY_CTRL_TOUCH_MODE = "ctrl_touch_mode_v1"
        private const val KEY_CTRL_AUTO_ACCEL = "ctrl_auto_accel_v1"
        private const val KEY_CTRL_REARVIEW = "ctrl_rearview_v1"
        private const val KEY_CTRL_TILT_SENS = "ctrl_tilt_sens_v1"
        private const val KEY_CTRL_TILT_DEADZONE = "ctrl_tilt_deadzone_v1"
        private const val KEY_CTRL_TILT_INVERT = "ctrl_tilt_invert_v1"
        private const val KEY_CTRL_SHOW_POWERUPS = "ctrl_show_powerups_v1"
        private const val KEY_CTRL_SHOW_BRAKE = "ctrl_show_brake_v1"
        private const val KEY_CTRL_SHOW_DRIFT = "ctrl_show_drift_v1"
        private const val KEY_CTRL_TILT_LAYOUT = "ctrl_tilt_layout_v1"
    }
}
