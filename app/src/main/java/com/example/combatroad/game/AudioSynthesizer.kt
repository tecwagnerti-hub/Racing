package com.example.combatroad.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.R
import com.example.combatroad.model.AudioSettings
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.CollisionSfxPack
import com.example.combatroad.model.MenuMusicTrack
import com.example.combatroad.model.PowerUpSfxPack
import com.example.combatroad.model.PowerUpType
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/**
 * Real-sample Android audio engine powered by hardware-decoded MediaPlayer (full-length stereo OGG
 * CC0 studio music tracks) and SoundPool (zero-latency real recorded cinema SFX & car engine loops).
 *
 * Zero MIDI, zero 8-bit synthesis, zero main-thread locks or frame hitches.
 */
class AudioSynthesizer(private val appContext: Context? = null) {

    data class TrackInfo(val key: String, val title: String, val artist: String, val resId: Int)

    companion object {
        private val MUSIC_TRACKS: Map<String, TrackInfo> = mapOf(
            "project2-marioish" to TrackInfo(
                "project2-marioish",
                "Project 2 (Menu)",
                "OpenGameArt",
                R.raw.music_project2_marioish
            ),
            "funked-up" to TrackInfo(
                "funked-up",
                "Funked Up",
                "OpenGameArt",
                R.raw.music_funked_up
            ),
            "menu" to TrackInfo(
                "menu",
                "Midnight Drive",
                "Pro Sensory",
                R.raw.music_menu
            ),
            "midnight-cruiser" to TrackInfo(
                "midnight-cruiser",
                "Midnight Cruiser",
                "Ragnar Random",
                R.raw.music_midnight_cruiser
            ),
            "cyberpunk-moonlight" to TrackInfo(
                "cyberpunk-moonlight",
                "Cyberpunk Moonlight Sonata",
                "withthelove",
                R.raw.music_cyberpunk_moonlight
            ),
            "winning-race" to TrackInfo(
                "winning-race",
                "Winning the Race",
                "Tozan",
                R.raw.music_winning_race
            ),
            "night-prowler" to TrackInfo(
                "night-prowler",
                "Night Prowler",
                "Snabisch",
                R.raw.music_night_prowler
            ),
            "final-hour" to TrackInfo(
                "final-hour",
                "Final Hour",
                "isaiah658 / binaryboy",
                R.raw.music_final_hour
            )
        )

        val SOUNDTRACK_CREDITS: List<String> = MUSIC_TRACKS.values.map {
            "${it.title} — ${it.artist} (CC0)"
        }
    }

    @Volatile var isMuted = false
        private set
    @Volatile var isMusicMuted = false
        private set
    @Volatile var isMusicSuspended = false
        private set
    @Volatile var masterVolume = 0.88f
        private set
    @Volatile var musicVolume = 0.72f
        private set
    @Volatile var sfxVolume = 0.92f
        private set
    @Volatile var menuMusicTrack: MenuMusicTrack = MenuMusicTrack.MARIOISH
        private set
    @Volatile var powerUpSfxPack: PowerUpSfxPack = PowerUpSfxPack.USER_WAV
        private set
    @Volatile var collisionSfxPack: CollisionSfxPack = CollisionSfxPack.CINEMA
        private set

    private var activeThemeKey = MenuMusicTrack.MARIOISH.key
    private var mediaPlayer: MediaPlayer? = null
    private var currentTrackResId = 0
    private var pausedByLifecycle = false
    @Volatile private var altSfx: ProceduralSfxBank.AltSoundIds = ProceduralSfxBank.AltSoundIds()

    // Real SoundPool SFX bank
    private var soundPool: SoundPool? = null
    private val loadedIds = mutableSetOf<Int>()

    private var sfxEngine0 = 0
    private var sfxEngine1 = 0
    private var sfxEngine2 = 0
    private var sfxEngine3 = 0
    private var sfxEngineBoxerRally = 0
    private var sfxEngineI5Quattro = 0
    private var sfxEngineI6Jdm = 0
    private var sfxEngineV6Vtec = 0
    private var sfxEngineV8Euro = 0
    private var sfxEngineV8Dtm = 0
    private var sfxEngineFlat6Gt3 = 0
    private var sfxEngineV12Scream = 0
    private var sfxEngineLmp1Hybrid = 0
    private var sfxEvLoop = 0
    private var sfxCrashCar = 0
    private var sfxCrashHeavy = 0
    private var sfxMetalHit = 0
    private var sfxLandThump = 0
    private var sfxGlassBreak = 0
    private var sfxExplosion = 0
    private var sfxBargeBlast = 0
    private var sfxNitro = 0
    private var sfxNitroLoop = 0
    private var sfxShuntLaunch = 0
    private var sfxShieldOn = 0
    private var sfxShieldBlock = 0
    private var sfxBoltZap = 0
    private var sfxSnowball = 0
    private var sfxPickup = 0
    private var sfxRepair = 0
    private var sfxCountdown = 0
    private var sfxFinish = 0
    private var sfxMineDrop = 0
    private var sfxLockWarn = 0
    private var sfxHitConfirm = 0
    private var sfxSirenLoop = 0
    private var sfxDriftLoop = 0
    private var sfxBrakeLoop = 0
    private var sfxGravelLoop = 0
    private var sfxCurbLoop = 0
    private var sfxTurboLoop = 0
    private var sfxUserFlaunch = 0
    private var sfxUserIceball = 0
    private var sfxUserRlaunch = 0
    private var sfxUserSlimeball = 0

    // Continuous looping stream IDs (real recorded loops + seamless motorsport layers via SoundPool!)
    private var engineStreamId = 0
    private var activeEngineSoundId = 0
    private var currentEngineProfile: EngineSoundProfile = EngineSoundProfiles.forCar(null)
    private var engineBaseRate = 0.90f
    private var lastEngineVol = -1f
    private var lastEngineRate = -1f

    private var engineLayerStreamId = 0
    private var activeEngineLayerId = 0
    private var lastLayerVol = -1f
    private var lastLayerRate = -1f

    private var turboStreamId = 0
    private var lastTurboVol = -1f
    private var lastTurboRate = -1f

    private var driftStreamId = 0
    private var lastDriftVol = -1f
    private var lastDriftRate = -1f

    private var brakeStreamId = 0
    private var lastBrakeVol = -1f
    private var lastBrakeRate = -1f

    private var gravelStreamId = 0
    private var lastGravelVol = -1f
    private var lastGravelRate = -1f

    private var curbStreamId = 0
    private var lastCurbVol = -1f
    private var lastCurbRate = -1f

    private var windStreamId = 0
    private var lastWindVol = -1f
    private var lastWindRate = -1f

    private var nitroStreamId = 0
    private var lastNitroVol = -1f
    private var lastNitroRate = -1f

    private var sirenStreamId = 0
    private var lastSirenVol = -1f

    private var smoothEngineVol = 0f
    private var smoothEngineRate = 0.8f
    private var smoothLayerVol = 0f
    private var smoothLayerRate = 0.8f
    private var smoothTurboVol = 0f
    private var smoothTurboRate = 0.8f
    private var smoothDriftVol = 0f
    private var smoothBrakeVol = 0f
    private var smoothGravelVol = 0f
    private var smoothCurbVol = 0f
    private var smoothWindVol = 0f
    private var smoothNitroVol = 0f

    // Rate limiters so simultaneous events stay crisp & cinematic
    private var lastImpactMs = 0L
    private var lastScrapeMs = 0L
    private var lastMissileWarnMs = 0L
    private var lastGearShiftMs = 0L
    private var lastAbsPulseMs = 0L
    private var lastPopMs = 0L
    private var lastRevLimiterMs = 0L
    private var lastFlybyMs = 0L
    private var prevThrottleForPop = 0f
    private var lastRpmForPop = 0f

    init {
        initSoundPool()
    }

    private fun initSoundPool() {
        val ctx = appContext ?: return
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(28)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    synchronized(loadedIds) { loadedIds.add(sampleId) }
                }
            }
            soundPool = pool

            sfxEngine0 = pool.load(ctx, R.raw.sfx_engine_0, 1)
            sfxEngine1 = pool.load(ctx, R.raw.sfx_engine_1, 1)
            sfxEngine2 = pool.load(ctx, R.raw.sfx_engine_2, 1)
            sfxEngine3 = pool.load(ctx, R.raw.sfx_engine_3, 1)
            sfxEngineBoxerRally = pool.load(ctx, R.raw.sfx_engine_boxer_rally, 1)
            sfxEngineI5Quattro = pool.load(ctx, R.raw.sfx_engine_i5_quattro, 1)
            sfxEngineI6Jdm = pool.load(ctx, R.raw.sfx_engine_i6_jdm, 1)
            sfxEngineV6Vtec = pool.load(ctx, R.raw.sfx_engine_v6_vtec, 1)
            sfxEngineV8Euro = pool.load(ctx, R.raw.sfx_engine_v8_euro, 1)
            sfxEngineV8Dtm = pool.load(ctx, R.raw.sfx_engine_v8_dtm, 1)
            sfxEngineFlat6Gt3 = pool.load(ctx, R.raw.sfx_engine_flat6_gt3, 1)
            sfxEngineV12Scream = pool.load(ctx, R.raw.sfx_engine_v12_scream, 1)
            sfxEngineLmp1Hybrid = pool.load(ctx, R.raw.sfx_engine_lmp1_hybrid, 1)
            sfxEvLoop = pool.load(ctx, R.raw.sfx_ev_loop, 1)

            sfxCrashCar = pool.load(ctx, R.raw.sfx_crash_car, 1)
            sfxCrashHeavy = pool.load(ctx, R.raw.sfx_crash_heavy, 1)
            sfxMetalHit = pool.load(ctx, R.raw.sfx_metal_hit, 1)
            sfxLandThump = pool.load(ctx, R.raw.sfx_land_thump, 1)
            sfxGlassBreak = pool.load(ctx, R.raw.sfx_glass_break, 1)
            sfxExplosion = pool.load(ctx, R.raw.sfx_explosion, 1)
            sfxBargeBlast = pool.load(ctx, R.raw.sfx_barge_blast, 1)

            sfxNitro = pool.load(ctx, R.raw.sfx_nitro, 1)
            sfxNitroLoop = pool.load(ctx, R.raw.sfx_nitro_loop, 1)
            sfxShuntLaunch = pool.load(ctx, R.raw.sfx_shunt_launch, 1)
            sfxShieldOn = pool.load(ctx, R.raw.sfx_shield_on, 1)
            sfxShieldBlock = pool.load(ctx, R.raw.sfx_shield_block, 1)
            sfxBoltZap = pool.load(ctx, R.raw.sfx_bolt_zap, 1)
            sfxSnowball = pool.load(ctx, R.raw.sfx_snowball, 1)
            sfxPickup = pool.load(ctx, R.raw.sfx_pickup, 1)
            sfxRepair = pool.load(ctx, R.raw.sfx_repair, 1)
            sfxCountdown = pool.load(ctx, R.raw.sfx_countdown, 1)
            sfxFinish = pool.load(ctx, R.raw.sfx_finish, 1)
            sfxMineDrop = pool.load(ctx, R.raw.sfx_mine_drop, 1)
            sfxLockWarn = pool.load(ctx, R.raw.sfx_lock_warn, 1)
            sfxHitConfirm = pool.load(ctx, R.raw.sfx_hit_confirm, 1)

            sfxSirenLoop = pool.load(ctx, R.raw.sfx_siren_loop, 1)
            sfxDriftLoop = pool.load(ctx, R.raw.sfx_drift_loop, 1)
            sfxBrakeLoop = pool.load(ctx, R.raw.sfx_brake_loop, 1)
            sfxGravelLoop = pool.load(ctx, R.raw.sfx_gravel_loop, 1)
            sfxCurbLoop = pool.load(ctx, R.raw.sfx_curb_loop, 1)
            sfxTurboLoop = pool.load(ctx, R.raw.sfx_turbo_loop, 1)

            sfxUserFlaunch = pool.load(ctx, R.raw.sfx_user_flaunch, 1)
            sfxUserIceball = pool.load(ctx, R.raw.sfx_user_iceball, 1)
            sfxUserRlaunch = pool.load(ctx, R.raw.sfx_user_rlaunch, 1)
            sfxUserSlimeball = pool.load(ctx, R.raw.sfx_user_slimeball, 1)

            // Generate & load alternative synthesized SFX packs & seamless motorsport loops off the main thread
            Thread({
                val loadedAlt = ProceduralSfxBank.loadInto(ctx, pool)
                altSfx = loadedAlt
                updateActiveLayerId()
            }, "sfx-alt-bank-loader").apply { isDaemon = true; start() }
        } catch (_: Throwable) {
            soundPool = null
        }
    }

    private fun isLoaded(id: Int): Boolean {
        if (id == 0) return false
        return synchronized(loadedIds) { loadedIds.contains(id) }
    }

    private fun playSample(
        soundId: Int,
        volume: Float,
        rate: Float = 1f,
        pan: Float = 0f,
        priority: Int = 1
    ) {
        if (isMuted || sfxVolume <= 0.001f || masterVolume <= 0.001f) return
        val pool = soundPool ?: return
        if (!isLoaded(soundId)) return
        val gain = (volume * sfxVolume * masterVolume).coerceIn(0f, 1f)
        if (gain <= 0.005f) return
        val clampedPan = pan.coerceIn(-0.85f, 0.85f)
        val volL = (gain * (1f - clampedPan.coerceAtLeast(0f) * 0.7f)).coerceIn(0f, 1f)
        val volR = (gain * (1f + clampedPan.coerceAtMost(0f) * 0.7f)).coerceIn(0f, 1f)
        try {
            pool.play(soundId, volL, volR, priority, 0, rate.coerceIn(0.5f, 2.0f))
        } catch (_: Throwable) { }
    }

    private fun jitter(spread: Float = 0.07f): Float = 1f + (Random.nextFloat() * 2f - 1f) * spread

    // --- Lifecycle ---

    fun start() {
        pausedByLifecycle = false
        syncMusicPlayback()
    }

    fun pause() {
        pausedByLifecycle = true
        try {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
        } catch (_: Throwable) { }
        stopContinuousLoops()
    }

    fun resume() {
        pausedByLifecycle = false
        syncMusicPlayback()
    }

    fun dispose() {
        pausedByLifecycle = true
        stopContinuousLoops()
        releaseMediaPlayer()
        try {
            soundPool?.release()
        } catch (_: Throwable) { }
        soundPool = null
        synchronized(loadedIds) { loadedIds.clear() }
    }

    private fun stopContinuousLoops() {
        val pool = soundPool ?: return
        if (engineStreamId != 0) {
            try { pool.stop(engineStreamId) } catch (_: Throwable) { }
            engineStreamId = 0
            lastEngineVol = -1f
            smoothEngineVol = 0f
        }
        if (engineLayerStreamId != 0) {
            try { pool.stop(engineLayerStreamId) } catch (_: Throwable) { }
            engineLayerStreamId = 0
            lastLayerVol = -1f
            smoothLayerVol = 0f
        }
        if (turboStreamId != 0) {
            try { pool.stop(turboStreamId) } catch (_: Throwable) { }
            turboStreamId = 0
            lastTurboVol = -1f
            smoothTurboVol = 0f
        }
        if (driftStreamId != 0) {
            try { pool.stop(driftStreamId) } catch (_: Throwable) { }
            driftStreamId = 0
            lastDriftVol = -1f
            smoothDriftVol = 0f
        }
        if (brakeStreamId != 0) {
            try { pool.stop(brakeStreamId) } catch (_: Throwable) { }
            brakeStreamId = 0
            lastBrakeVol = -1f
            smoothBrakeVol = 0f
        }
        if (gravelStreamId != 0) {
            try { pool.stop(gravelStreamId) } catch (_: Throwable) { }
            gravelStreamId = 0
            lastGravelVol = -1f
            smoothGravelVol = 0f
        }
        if (curbStreamId != 0) {
            try { pool.stop(curbStreamId) } catch (_: Throwable) { }
            curbStreamId = 0
            lastCurbVol = -1f
            smoothCurbVol = 0f
        }
        if (windStreamId != 0) {
            try { pool.stop(windStreamId) } catch (_: Throwable) { }
            windStreamId = 0
            lastWindVol = -1f
            smoothWindVol = 0f
        }
        if (nitroStreamId != 0) {
            try { pool.stop(nitroStreamId) } catch (_: Throwable) { }
            nitroStreamId = 0
            lastNitroVol = -1f
            smoothNitroVol = 0f
        }
        if (sirenStreamId != 0) {
            try { pool.stop(sirenStreamId) } catch (_: Throwable) { }
            sirenStreamId = 0
            lastSirenVol = -1f
        }
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) { }
        try {
            mediaPlayer?.release()
        } catch (_: Throwable) { }
        mediaPlayer = null
        currentTrackResId = 0
    }

    private fun effectiveMusicGain(): Float {
        if (isMuted || isMusicMuted || isMusicSuspended) return 0f
        // Balanced arcade-racer mix (Blur/NFS style): soundtrack stays full & punchy alongside distinct engines
        val isRacingMusic = activeThemeKey != menuMusicTrack.key && activeThemeKey != "menu"
        val duck = when {
            activeThemeKey == MenuMusicTrack.MARIOISH.key -> 0.95f // menu mp3 is mastered quietly (-25.4 dB)
            isRacingMusic -> 0.52f
            else -> 0.72f
        }
        return (musicVolume * masterVolume * duck).coerceIn(0f, 1f)
    }

    private fun syncMusicPlayback() {
        val ctx = appContext ?: return
        if (pausedByLifecycle || isMusicSuspended || isMuted || isMusicMuted || activeThemeKey == MenuMusicTrack.OFF.key) {
            try {
                if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
            } catch (_: Throwable) { }
            return
        }

        val info = MUSIC_TRACKS[activeThemeKey] ?: MUSIC_TRACKS["project2-marioish"]!!
        val gain = effectiveMusicGain()

        try {
            if (mediaPlayer != null && currentTrackResId == info.resId) {
                mediaPlayer?.setVolume(gain, gain)
                if (mediaPlayer?.isPlaying != true) {
                    mediaPlayer?.start()
                }
                return
            }

            releaseMediaPlayer()
            val musicAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(musicAttrs)
                val afd = ctx.resources.openRawResourceFd(info.resId) ?: run {
                    mp.release()
                    return
                }
                afd.use {
                    mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                mp.isLooping = true
                mp.prepare()
                mp.setVolume(gain, gain)
                mp.start()
                mediaPlayer = mp
                currentTrackResId = info.resId
            } catch (t: Throwable) {
                try { mp.release() } catch (_: Throwable) { }
                throw t
            }
        } catch (_: Throwable) {
            releaseMediaPlayer()
        }
    }

    // --- Public Settings API ---

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) stopContinuousLoops()
        syncMusicPlayback()
    }

    fun setMusicMuted(muted: Boolean) {
        isMusicMuted = muted
        syncMusicPlayback()
    }

    fun setMusicSuspended(suspended: Boolean) {
        isMusicSuspended = suspended
        syncMusicPlayback()
    }

    fun setMasterVolume(vol: Float) {
        masterVolume = vol.coerceIn(0f, 1.25f)
        val g = effectiveMusicGain()
        try { mediaPlayer?.setVolume(g, g) } catch (_: Throwable) { }
    }

    fun setMusicVolume(vol: Float) {
        musicVolume = vol.coerceIn(0f, 1.25f)
        val g = effectiveMusicGain()
        try { mediaPlayer?.setVolume(g, g) } catch (_: Throwable) { }
    }

    fun setSfxVolume(vol: Float) {
        sfxVolume = vol.coerceIn(0f, 1.25f)
    }

    fun applyAudioSettings(settings: AudioSettings) {
        menuMusicTrack = settings.menuMusic
        powerUpSfxPack = settings.powerUpSfxPack
        collisionSfxPack = settings.collisionSfxPack
        musicVolume = settings.musicVolume.coerceIn(0f, 1.25f)
        sfxVolume = settings.sfxVolume.coerceIn(0f, 1.25f)
        isMusicMuted = settings.musicMuted
        isMuted = settings.sfxMuted
        val g = effectiveMusicGain()
        try { mediaPlayer?.setVolume(g, g) } catch (_: Throwable) { }
    }

    fun setMenuMusicTrack(track: MenuMusicTrack, previewNow: Boolean = true) {
        menuMusicTrack = track
        if (previewNow) {
            activeThemeKey = track.key
            syncMusicPlayback()
        }
    }

    fun setPowerUpSfxPack(pack: PowerUpSfxPack) {
        powerUpSfxPack = pack
    }

    fun setCollisionSfxPack(pack: CollisionSfxPack) {
        collisionSfxPack = pack
    }

    private fun resolveTrackKey(trackId: String): String {
        if (trackId == "menu") return menuMusicTrack.key
        if (trackId == MenuMusicTrack.OFF.key) return MenuMusicTrack.OFF.key
        if (MUSIC_TRACKS.containsKey(trackId)) return trackId
        return when (trackId) {
            // Funked Up — OpenGameArt (Upbeat groove for coastal Rio & Natal street races)
            "rio-copacabana", "rio-atlantica", "rio-orla", "rn-ponte-navarro", "natal-ponte" ->
                "funked-up"
            // Midnight Cruiser — Ragnar Random (Sunny coastal synthwave)
            "costa-do-sol" ->
                "midnight-cruiser"
            // Cyberpunk Moonlight Sonata — withthelove (Dark electronic night/cyber)
            "metropole-neon", "neo-seul-cyberpunk", "sp-paulista-minhocao", "paulista-avenida" ->
                "cyberpunk-moonlight"
            // Winning the Race — Tozan (High-energy GP/circuit racing)
            "interlagos", "df-eixao-jk", "brasilia-eixao", "viaduto-tunel" ->
                "winning-race"
            // Night Prowler — Snabisch (Nocturnal canyon/endurance street vibe)
            "canion-dourado", "fazenda-nordschleife", "floresta-esmeralda" ->
                "night-prowler"
            // Final Hour — isaiah658 / binaryboy (High-octane alpine/mountain sprint)
            "pico-glacial", "sc-serra-rastro", "serra-rio-rastro" ->
                "final-hour"
            else -> "midnight-cruiser"
        }
    }

    fun setMusicTheme(trackId: String) {
        val nextKey = resolveTrackKey(trackId)
        if (activeThemeKey != nextKey) {
            activeThemeKey = nextKey
            syncMusicPlayback()
        } else if (!isMusicSuspended && !pausedByLifecycle && nextKey != MenuMusicTrack.OFF.key && mediaPlayer?.isPlaying != true) {
            syncMusicPlayback()
        }
    }

    fun getMusicCompositionTitle(): String {
        if (activeThemeKey == MenuMusicTrack.OFF.key) return "Silenciosa"
        val t = MUSIC_TRACKS[activeThemeKey] ?: MUSIC_TRACKS["project2-marioish"]!!
        return "${t.title} — ${t.artist}"
    }

    private fun updateActiveLayerId() {
        val nextLayerId = when (currentEngineProfile.layerKind) {
            EngineLayerKind.I4_STREET -> altSfx.engineI4
            EngineLayerKind.BOXER_CHUG -> altSfx.engineBoxer
            EngineLayerKind.V8_RUMBLE -> altSfx.engineV8
            EngineLayerKind.HIGH_REV_HOWL -> altSfx.engineV12
            EngineLayerKind.EV_HARMONIC -> altSfx.engineEv
            EngineLayerKind.NONE -> 0
        }
        if (activeEngineLayerId != nextLayerId) {
            if (engineLayerStreamId != 0) {
                try { soundPool?.stop(engineLayerStreamId) } catch (_: Throwable) { }
                engineLayerStreamId = 0
                lastLayerVol = -1f
            }
            activeEngineLayerId = nextLayerId
        }
    }

    /** Matches each car's real cylinder architecture to its own dedicated recorded .ogg loop & pitch curve. */
    fun setPlayerCar(spec: CarSpec?) {
        val profile = EngineSoundProfiles.forCar(spec)
        currentEngineProfile = profile
        val (soundId, baseRate) = when (profile.arch) {
            EngineArchitecture.EV_HYPERCAR -> sfxEvLoop to 0.74f
            EngineArchitecture.V8_CLASSIC_MUSCLE -> sfxEngine2 to 0.72f
            EngineArchitecture.V8_TRUCK_SUV -> sfxEngine2 to 0.80f
            EngineArchitecture.BOXER_AIRCOOLED -> sfxEngine0 to 0.80f
            EngineArchitecture.I4_ECONOMY -> sfxEngine0 to 0.88f
            EngineArchitecture.BOXER_TURBO_RALLY -> sfxEngineBoxerRally to 0.78f
            EngineArchitecture.I4_TURBO_STREET -> sfxEngine1 to 0.90f
            EngineArchitecture.I5_QUATTRO_TURBO -> sfxEngineI5Quattro to 0.84f
            EngineArchitecture.I6_JDM_TWIN_TURBO -> sfxEngineI6Jdm to 0.86f
            EngineArchitecture.V6_EXECUTIVE -> sfxEngineI6Jdm to 0.80f
            EngineArchitecture.V6_VTEC_HIGH_REV -> sfxEngineV6Vtec to 0.86f
            EngineArchitecture.V8_EXOTIC_EURO -> sfxEngineV8Euro to 0.84f
            EngineArchitecture.V8_FLATPLANE_DTM -> sfxEngineV8Dtm to 0.88f
            EngineArchitecture.FLAT6_GT3 -> sfxEngineFlat6Gt3 to 0.88f
            EngineArchitecture.V12_EXOTIC_SCREAM -> sfxEngineV12Scream to 0.92f
            EngineArchitecture.HYBRID_LMP1 -> sfxEngineLmp1Hybrid to 0.88f
        }
        val nextRate = (baseRate * profile.pitchJitter).coerceIn(0.68f, 1.24f)
        if (activeEngineSoundId != soundId) {
            if (engineStreamId != 0) {
                try { soundPool?.stop(engineStreamId) } catch (_: Throwable) { }
                engineStreamId = 0
                lastEngineVol = -1f
            }
            activeEngineSoundId = soundId
        }
        engineBaseRate = nextRate
        updateActiveLayerId()
        if (turboStreamId != 0) {
            try { soundPool?.stop(turboStreamId) } catch (_: Throwable) { }
            turboStreamId = 0
            lastTurboVol = -1f
        }
    }

    // --- Real Recorded Continuous Loops + Power-Scaled Motorsport Layers ---

    fun updateEngine(
        active: Boolean,
        rpmNorm: Float,
        boosting: Boolean,
        throttleNorm: Float = 0.7f,
        brakingNorm: Float = 0f,
        speedNorm: Float = 0.5f,
        onGridCountdown: Boolean = false
    ) {
        val pool = soundPool ?: return
        if (!active || isMuted || pausedByLifecycle || sfxVolume <= 0.001f || masterVolume <= 0.001f) {
            if (engineStreamId != 0) {
                try { pool.stop(engineStreamId) } catch (_: Throwable) { }
                engineStreamId = 0
                lastEngineVol = -1f
                smoothEngineVol = 0f
            }
            if (engineLayerStreamId != 0) {
                try { pool.stop(engineLayerStreamId) } catch (_: Throwable) { }
                engineLayerStreamId = 0
                lastLayerVol = -1f
                smoothLayerVol = 0f
            }
            if (turboStreamId != 0) {
                try { pool.stop(turboStreamId) } catch (_: Throwable) { }
                turboStreamId = 0
                lastTurboVol = -1f
                smoothTurboVol = 0f
            }
            if (windStreamId != 0) {
                try { pool.stop(windStreamId) } catch (_: Throwable) { }
                windStreamId = 0
                lastWindVol = -1f
                smoothWindVol = 0f
            }
            updateNitroLoop(false, rpmNorm)
            return
        }
        val soundId = if (activeEngineSoundId != 0) activeEngineSoundId else sfxEngine1
        if (!isLoaded(soundId)) return

        val profile = currentEngineProfile
        val pwr = profile.powerNorm
        val thr = throttleNorm.coerceIn(0f, 1f)
        val brk = brakingNorm.coerceIn(0f, 1f)

        // Allow realistic free-revving on the starting grid during countdown!
        val effectiveRpm = if (onGridCountdown) {
            (0.16f + thr * (0.72f + pwr * 0.22f)).coerceIn(0.14f, 1.08f)
        } else {
            rpmNorm.coerceIn(0f, 1.38f)
        }

        // Perceptual speaker trim so Class D/C/B low-end engines punch just as clearly as high-rev Class A engines
        val archGainTrim = when (profile.arch) {
            EngineArchitecture.I4_ECONOMY, EngineArchitecture.BOXER_AIRCOOLED -> 1.12f
            EngineArchitecture.V8_CLASSIC_MUSCLE, EngineArchitecture.V8_TRUCK_SUV -> 1.10f
            EngineArchitecture.I4_TURBO_STREET, EngineArchitecture.BOXER_TURBO_RALLY, EngineArchitecture.I5_QUATTRO_TURBO -> 1.08f
            EngineArchitecture.I6_JDM_TWIN_TURBO, EngineArchitecture.V6_EXECUTIVE, EngineArchitecture.V8_EXOTIC_EURO, EngineArchitecture.V8_FLATPLANE_DTM, EngineArchitecture.FLAT6_GT3 -> 1.04f
            EngineArchitecture.V6_VTEC_HIGH_REV, EngineArchitecture.V12_EXOTIC_SCREAM, EngineArchitecture.HYBRID_LMP1, EngineArchitecture.EV_HYPERCAR -> 0.96f
        }
        val loadBoost = if (thr > 0.12f) thr * 0.16f else -0.04f
        val engineBrakeBite = if (!onGridCountdown && brk > 0.2f && effectiveRpm > 0.35f) 0.08f else 0f
        val rpmSpan = when (profile.arch) {
            EngineArchitecture.V8_CLASSIC_MUSCLE, EngineArchitecture.V8_TRUCK_SUV -> 0.72f
            EngineArchitecture.I4_ECONOMY, EngineArchitecture.BOXER_AIRCOOLED -> 0.76f
            EngineArchitecture.BOXER_TURBO_RALLY, EngineArchitecture.V6_EXECUTIVE -> 0.84f
            EngineArchitecture.V6_VTEC_HIGH_REV, EngineArchitecture.FLAT6_GT3 -> 0.98f
            EngineArchitecture.V12_EXOTIC_SCREAM -> 1.06f
            else -> 0.90f
        }
        val targetRate = (engineBaseRate * (0.68f + effectiveRpm * rpmSpan) +
            (if (boosting) 0.14f else 0f) +
            (if (profile.hasVtecCamSwitch && effectiveRpm > 0.66f) 0.10f else 0f)).coerceIn(0.60f, 1.98f)
        val targetVol = ((0.30f + effectiveRpm * 0.25f + loadBoost + engineBrakeBite + if (boosting) 0.08f else 0f) *
            archGainTrim * sfxVolume * masterVolume).coerceIn(0f, 0.68f)

        smoothEngineRate += (targetRate - smoothEngineRate) * if (onGridCountdown) 0.22f else 0.30f
        smoothEngineVol += (targetVol - smoothEngineVol) * 0.26f

        try {
            if (engineStreamId == 0) {
                smoothEngineRate = targetRate
                smoothEngineVol = targetVol
                engineStreamId = pool.play(soundId, smoothEngineVol, smoothEngineVol, 3, -1, smoothEngineRate)
                lastEngineVol = smoothEngineVol
                lastEngineRate = smoothEngineRate
            } else {
                if (abs(smoothEngineVol - lastEngineVol) > 0.010f) {
                    pool.setVolume(engineStreamId, smoothEngineVol, smoothEngineVol)
                    lastEngineVol = smoothEngineVol
                }
                if (abs(smoothEngineRate - lastEngineRate) > 0.008f) {
                    pool.setRate(engineStreamId, smoothEngineRate)
                    lastEngineRate = smoothEngineRate
                }
            }
        } catch (_: Throwable) {
            engineStreamId = 0
        }

        // Layer 2: Architecture-authentic cylinder body loop (V8 rumble / Boxer chug / V12 scream / I4 rasp / EV chord)
        updateEngineLayerLoop(profile, effectiveRpm, thr, boosting)
        // Layer 3: Centrifugal turbo spool / supercharger whine / ERS / EV inverter rush
        updateTurboSpoolLoop(profile, effectiveRpm, thr, boosting)
        // Layer 4: High-speed cockpit/chassis aerodynamic wind rush
        updateWindAeroLoop(profile, if (onGridCountdown) 0f else speedNorm, boosting)
        // Continuous nitro flame loop
        updateNitroLoop(boosting && !onGridCountdown, effectiveRpm)

        // Dynamic throttle lift-off exhaust pops & turbo BOV flutter!
        if (!profile.isElectric && prevThrottleForPop > 0.58f && thr < 0.20f && lastRpmForPop > 0.52f) {
            val now = System.currentTimeMillis()
            if (now - lastPopMs > 280L) {
                lastPopMs = now
                if (profile.hasBovFlutter && isLoaded(altSfx.bovFlutter)) {
                    playSample(
                        altSfx.bovFlutter,
                        (0.32f + pwr * 0.26f).coerceIn(0.2f, 0.62f),
                        rate = (0.94f + lastRpmForPop * 0.22f) * jitter(0.05f),
                        priority = 2
                    )
                }
                if (profile.exhaustPopGain > 0.14f) {
                    val heavy = pwr > 0.55f || profile.arch == EngineArchitecture.V8_CLASSIC_MUSCLE
                    val popId = if (heavy && isLoaded(altSfx.exhaustPop1)) altSfx.exhaustPop1 else altSfx.exhaustPop0
                    if (isLoaded(popId)) {
                        playSample(
                            popId,
                            (profile.exhaustPopGain * (0.55f + lastRpmForPop * 0.35f)).coerceIn(0.14f, 0.72f),
                            rate = (0.90f + pwr * 0.16f) * jitter(0.09f),
                            priority = 1
                        )
                    }
                }
            }
        }

        // Subtle redline fuel-cut rev-limiter bounce
        if (!profile.isElectric && !onGridCountdown && effectiveRpm > 1.03f && thr > 0.75f && !boosting) {
            val now = System.currentTimeMillis()
            if (now - lastRevLimiterMs > 120L) {
                lastRevLimiterMs = now
                if (isLoaded(altSfx.exhaustPop0)) {
                    playSample(
                        altSfx.exhaustPop0,
                        (0.20f + profile.exhaustPopGain * 0.36f).coerceIn(0.14f, 0.50f),
                        rate = 1.24f * jitter(0.08f),
                        priority = 0
                    )
                }
            }
        }

        prevThrottleForPop = thr
        lastRpmForPop = effectiveRpm
    }

    private fun updateEngineLayerLoop(
        profile: EngineSoundProfile,
        rpmNorm: Float,
        throttle: Float,
        boosting: Boolean
    ) {
        val pool = soundPool ?: return
        val layerId = activeEngineLayerId
        if (layerId == 0 || profile.layerGain <= 0.005f || !isLoaded(layerId)) {
            if (engineLayerStreamId != 0) {
                try { pool.stop(engineLayerStreamId) } catch (_: Throwable) { }
                engineLayerStreamId = 0
                lastLayerVol = -1f
                smoothLayerVol = 0f
            }
            return
        }

        val baseLayerRate = when (profile.layerKind) {
            EngineLayerKind.I4_STREET -> 0.62f + profile.powerNorm * 0.16f
            EngineLayerKind.BOXER_CHUG -> 0.58f + profile.powerNorm * 0.18f
            EngineLayerKind.V8_RUMBLE -> 0.56f + profile.powerNorm * 0.14f
            EngineLayerKind.HIGH_REV_HOWL -> 0.66f + profile.powerNorm * 0.28f
            EngineLayerKind.EV_HARMONIC -> 0.55f + profile.powerNorm * 0.18f
            EngineLayerKind.NONE -> 0.8f
        }
        val targetRate = (baseLayerRate * (0.64f + rpmNorm * 1.12f) + if (boosting) 0.14f else 0f)
            .coerceIn(0.50f, 2.0f)
        val camSwitchLift = if (profile.hasVtecCamSwitch && rpmNorm > 0.66f) 0.08f else 0f
        val targetVol = (profile.layerGain * (0.35f + rpmNorm * 0.45f + throttle * 0.20f + camSwitchLift) *
            sfxVolume * masterVolume).coerceIn(0f, 0.18f)

        smoothLayerRate += (targetRate - smoothLayerRate) * 0.30f
        smoothLayerVol += (targetVol - smoothLayerVol) * 0.24f

        try {
            if (engineLayerStreamId == 0) {
                smoothLayerRate = targetRate
                smoothLayerVol = targetVol
                engineLayerStreamId = pool.play(layerId, smoothLayerVol, smoothLayerVol, 3, -1, smoothLayerRate)
                lastLayerVol = smoothLayerVol
                lastLayerRate = smoothLayerRate
            } else {
                if (abs(smoothLayerVol - lastLayerVol) > 0.012f) {
                    pool.setVolume(engineLayerStreamId, smoothLayerVol, smoothLayerVol)
                    lastLayerVol = smoothLayerVol
                }
                if (abs(smoothLayerRate - lastLayerRate) > 0.010f) {
                    pool.setRate(engineLayerStreamId, smoothLayerRate)
                    lastLayerRate = smoothLayerRate
                }
            }
        } catch (_: Throwable) {
            engineLayerStreamId = 0
        }
    }

    private fun updateTurboSpoolLoop(
        profile: EngineSoundProfile,
        rpmNorm: Float,
        throttle: Float,
        boosting: Boolean
    ) {
        val pool = soundPool ?: return
        val turboId = if (isLoaded(sfxTurboLoop)) sfxTurboLoop else altSfx.turboSpool
        val activeSpool = profile.turboWhistleGain > 0.015f && (rpmNorm > 0.28f || profile.isElectric)
        val targetVol = if (activeSpool && isLoaded(turboId)) {
            val spoolRamp = if (profile.isElectric) {
                (rpmNorm * 0.95f).coerceIn(0f, 1.1f)
            } else {
                ((rpmNorm - 0.28f) / 0.72f).coerceIn(0f, 1.25f) * (0.40f + throttle * 0.60f)
            }
            val boostMult = if (boosting) 1.25f else 1.0f
            (profile.turboWhistleGain * spoolRamp * boostMult * sfxVolume * masterVolume).coerceIn(0f, 0.20f)
        } else 0f

        smoothTurboVol += (targetVol - smoothTurboVol) * if (targetVol > smoothTurboVol) 0.20f else 0.16f
        if (smoothTurboVol < 0.010f) {
            if (turboStreamId != 0) {
                try { pool.stop(turboStreamId) } catch (_: Throwable) { }
                turboStreamId = 0
                lastTurboVol = -1f
            }
            return
        }
        if (!isLoaded(turboId)) return
        val basePitch = if (profile.hasSupercharger) 0.68f else if (profile.isElectric) 0.62f else 0.80f
        val targetRate = (basePitch + rpmNorm * 0.92f + if (boosting) 0.18f else 0f).coerceIn(0.55f, 2.0f)
        smoothTurboRate += (targetRate - smoothTurboRate) * 0.22f
        try {
            if (turboStreamId == 0) {
                turboStreamId = pool.play(turboId, smoothTurboVol, smoothTurboVol, 2, -1, smoothTurboRate)
                lastTurboVol = smoothTurboVol
                lastTurboRate = smoothTurboRate
            } else {
                if (abs(smoothTurboVol - lastTurboVol) > 0.012f) {
                    pool.setVolume(turboStreamId, smoothTurboVol, smoothTurboVol)
                    lastTurboVol = smoothTurboVol
                }
                if (abs(smoothTurboRate - lastTurboRate) > 0.014f) {
                    pool.setRate(turboStreamId, smoothTurboRate)
                    lastTurboRate = smoothTurboRate
                }
            }
        } catch (_: Throwable) {
            turboStreamId = 0
        }
    }

    private fun updateWindAeroLoop(
        profile: EngineSoundProfile,
        speedNorm: Float,
        boosting: Boolean
    ) {
        val pool = soundPool ?: return
        val windId = altSfx.windAero
        val speedFactor = ((speedNorm - 0.34f) / 0.85f).coerceIn(0f, 1.35f)
        val targetVol = if (speedFactor > 0.01f && isLoaded(windId)) {
            (speedFactor * speedFactor * profile.windRushGain * (if (boosting) 1.20f else 1.0f) *
                sfxVolume * masterVolume).coerceIn(0f, 0.18f)
        } else 0f

        smoothWindVol += (targetVol - smoothWindVol) * 0.16f
        if (smoothWindVol < 0.010f) {
            if (windStreamId != 0) {
                try { pool.stop(windStreamId) } catch (_: Throwable) { }
                windStreamId = 0
                lastWindVol = -1f
            }
            return
        }
        if (!isLoaded(windId)) return
        val rate = (0.72f + speedNorm.coerceIn(0f, 1.4f) * 0.65f + if (boosting) 0.12f else 0f).coerceIn(0.65f, 1.85f)
        try {
            if (windStreamId == 0) {
                windStreamId = pool.play(windId, smoothWindVol, smoothWindVol, 1, -1, rate)
                lastWindVol = smoothWindVol
                lastWindRate = rate
            } else {
                if (abs(smoothWindVol - lastWindVol) > 0.012f) {
                    pool.setVolume(windStreamId, smoothWindVol, smoothWindVol)
                    lastWindVol = smoothWindVol
                }
                if (abs(rate - lastWindRate) > 0.025f) {
                    pool.setRate(windStreamId, rate)
                    lastWindRate = rate
                }
            }
        } catch (_: Throwable) {
            windStreamId = 0
        }
    }

    private fun updateNitroLoop(boosting: Boolean, rpmNorm: Float) {
        val pool = soundPool ?: return
        val targetVol = if (boosting && !isMuted && !pausedByLifecycle && sfxVolume > 0.001f && powerUpSfxPack != PowerUpSfxPack.OFF) {
            val packMult = if (powerUpSfxPack == PowerUpSfxPack.SOFT) 0.45f else 1.0f
            (0.46f * packMult * sfxVolume * masterVolume).coerceIn(0f, 0.54f)
        } else 0f
        smoothNitroVol += (targetVol - smoothNitroVol) * if (boosting) 0.28f else 0.14f
        if (smoothNitroVol < 0.015f) {
            if (nitroStreamId != 0) {
                try { pool.stop(nitroStreamId) } catch (_: Throwable) { }
                nitroStreamId = 0
                lastNitroVol = -1f
            }
            return
        }
        val loopId = if (isLoaded(sfxNitroLoop)) sfxNitroLoop else sfxNitro
        if (!isLoaded(loopId)) return
        // Turbine pitches smoothly up with speed/RPM while staying rich & non-fatiguing
        val rate = (0.86f + rpmNorm.coerceIn(0f, 1.35f) * 0.42f).coerceIn(0.80f, 1.56f)
        try {
            if (nitroStreamId == 0) {
                nitroStreamId = pool.play(loopId, smoothNitroVol, smoothNitroVol, 3, -1, rate)
                lastNitroVol = smoothNitroVol
                lastNitroRate = rate
            } else {
                if (abs(smoothNitroVol - lastNitroVol) > 0.012f) {
                    pool.setVolume(nitroStreamId, smoothNitroVol, smoothNitroVol)
                    lastNitroVol = smoothNitroVol
                }
                if (abs(rate - lastNitroRate) > 0.018f) {
                    pool.setRate(nitroStreamId, rate)
                    lastNitroRate = rate
                }
            }
        } catch (_: Throwable) {
            nitroStreamId = 0
        }
    }

    fun updateDriftAudio(
        active: Boolean,
        drifting: Boolean,
        lateralG: Float,
        speedNorm: Float,
        onCurb: Boolean,
        offroad: Boolean,
        airborne: Boolean,
        pan: Float = 0f,
        brakingNorm: Float = 0f,
        inGravel: Boolean = false
    ) {
        val pool = soundPool ?: return
        val mutedOrOff = !active || airborne || speedNorm < 0.08f || isMuted || pausedByLifecycle || sfxVolume <= 0.001f
        if (mutedOrOff) {
            if (driftStreamId != 0) {
                try { pool.stop(driftStreamId) } catch (_: Throwable) { }
                driftStreamId = 0
                lastDriftVol = -1f
                smoothDriftVol = 0f
            }
            if (brakeStreamId != 0) {
                try { pool.stop(brakeStreamId) } catch (_: Throwable) { }
                brakeStreamId = 0
                lastBrakeVol = -1f
                smoothBrakeVol = 0f
            }
            if (gravelStreamId != 0) {
                try { pool.stop(gravelStreamId) } catch (_: Throwable) { }
                gravelStreamId = 0
                lastGravelVol = -1f
                smoothGravelVol = 0f
            }
            if (curbStreamId != 0) {
                try { pool.stop(curbStreamId) } catch (_: Throwable) { }
                curbStreamId = 0
                lastCurbVol = -1f
                smoothCurbVol = 0f
            }
            return
        }

        val isDirt = offroad || inGravel

        // 1) Asphalt tire squeal & drift slip (cleanly replaced by gravel crunch when off-road!)
        if (!isDirt && isLoaded(sfxDriftLoop)) {
            val slip = if (drifting) {
                (0.58f + min(0.56f, abs(lateralG) * 0.38f)) * speedNorm.coerceIn(0.28f, 1.18f)
            } else {
                ((abs(lateralG) - 0.80f) / 1.0f).coerceIn(0f, 0.44f) * speedNorm
            }
            val targetVol = (slip * 0.56f * sfxVolume * masterVolume).coerceIn(0f, 0.68f)
            smoothDriftVol += (targetVol - smoothDriftVol) * if (targetVol > smoothDriftVol) 0.36f else 0.18f
            if (smoothDriftVol < 0.02f) {
                if (driftStreamId != 0) {
                    try { pool.stop(driftStreamId) } catch (_: Throwable) { }
                    driftStreamId = 0
                    lastDriftVol = -1f
                }
            } else {
                val rate = (0.90f + speedNorm.coerceIn(0f, 1.2f) * 0.42f + abs(lateralG).coerceAtMost(2f) * 0.06f)
                    .coerceIn(0.65f, 1.72f)
                val clampedPan = pan.coerceIn(-0.6f, 0.6f)
                val vL = (smoothDriftVol * (1f - clampedPan.coerceAtLeast(0f) * 0.48f)).coerceIn(0f, 1f)
                val vR = (smoothDriftVol * (1f + clampedPan.coerceAtMost(0f) * 0.48f)).coerceIn(0f, 1f)
                try {
                    if (driftStreamId == 0) {
                        driftStreamId = pool.play(sfxDriftLoop, vL, vR, 2, -1, rate)
                        lastDriftVol = smoothDriftVol
                        lastDriftRate = rate
                    } else {
                        if (abs(smoothDriftVol - lastDriftVol) > 0.015f) {
                            pool.setVolume(driftStreamId, vL, vR)
                            lastDriftVol = smoothDriftVol
                        }
                        if (abs(rate - lastDriftRate) > 0.022f) {
                            pool.setRate(driftStreamId, rate)
                            lastDriftRate = rate
                        }
                    }
                } catch (_: Throwable) {
                    driftStreamId = 0
                }
            }
        } else if (driftStreamId != 0) {
            try { pool.stop(driftStreamId) } catch (_: Throwable) { }
            driftStreamId = 0
            lastDriftVol = -1f
            smoothDriftVol = 0f
        }

        // 2) Authentic Braking: rotor squeal + rubber scrub + ABS emergency pulse!
        val brk = brakingNorm.coerceIn(0f, 1f)
        val brakeId = if (isLoaded(sfxBrakeLoop)) sfxBrakeLoop else altSfx.brakeSqueal
        val brakeActive = brk > 0.12f && speedNorm > 0.10f && isLoaded(brakeId)
        val brakeTargetVol = if (brakeActive) {
            val bite = (0.42f + brk * 0.58f) * speedNorm.coerceIn(0.18f, 1.25f)
            val surfaceScale = if (isDirt) 0.48f else 1.0f
            (bite * 0.58f * surfaceScale * sfxVolume * masterVolume).coerceIn(0f, 0.64f)
        } else 0f
        smoothBrakeVol += (brakeTargetVol - smoothBrakeVol) * if (brakeTargetVol > smoothBrakeVol) 0.42f else 0.22f
        if (smoothBrakeVol < 0.015f) {
            if (brakeStreamId != 0) {
                try { pool.stop(brakeStreamId) } catch (_: Throwable) { }
                brakeStreamId = 0
                lastBrakeVol = -1f
            }
        } else if (isLoaded(brakeId)) {
            val brakeRate = (currentEngineProfile.brakeSquealChar * (0.76f + speedNorm * 0.36f + brk * 0.08f))
                .coerceIn(0.68f, 1.62f)
            try {
                if (brakeStreamId == 0) {
                    brakeStreamId = pool.play(brakeId, smoothBrakeVol, smoothBrakeVol, 3, -1, brakeRate)
                    lastBrakeVol = smoothBrakeVol
                    lastBrakeRate = brakeRate
                } else {
                    if (abs(smoothBrakeVol - lastBrakeVol) > 0.014f) {
                        pool.setVolume(brakeStreamId, smoothBrakeVol, smoothBrakeVol)
                        lastBrakeVol = smoothBrakeVol
                    }
                    if (abs(brakeRate - lastBrakeRate) > 0.022f) {
                        pool.setRate(brakeStreamId, brakeRate)
                        lastBrakeRate = brakeRate
                    }
                }
            } catch (_: Throwable) {
                brakeStreamId = 0
            }
        }
        // Subtle ABS hydraulic chirp/pulse when slamming brakes at high speed on asphalt
        if (brk > 0.72f && speedNorm > 0.30f && !isDirt && isLoaded(altSfx.brakeAbsPulse)) {
            val now = System.currentTimeMillis()
            val interval = (155L - (speedNorm * 35f).toLong()).coerceIn(110L, 175L)
            if (now - lastAbsPulseMs > interval) {
                lastAbsPulseMs = now
                playSample(
                    altSfx.brakeAbsPulse,
                    (0.24f + speedNorm * 0.20f).coerceIn(0.18f, 0.44f),
                    rate = (0.92f + speedNorm * 0.20f) * jitter(0.05f),
                    priority = 2
                )
            }
        }

        // 3) Off-road loose gravel / dirt / grass rolling crunch
        val gravelId = if (isLoaded(sfxGravelLoop)) sfxGravelLoop else altSfx.gravelLoop
        val gravelTargetVol = if (isDirt && isLoaded(gravelId)) {
            val gritBoost = if (drifting || brk > 0.2f) 1.32f else 1.0f
            (0.46f * speedNorm.coerceIn(0.18f, 1.15f) * gritBoost * sfxVolume * masterVolume).coerceIn(0f, 0.62f)
        } else 0f
        smoothGravelVol += (gravelTargetVol - smoothGravelVol) * if (gravelTargetVol > smoothGravelVol) 0.35f else 0.18f
        if (smoothGravelVol < 0.015f) {
            if (gravelStreamId != 0) {
                try { pool.stop(gravelStreamId) } catch (_: Throwable) { }
                gravelStreamId = 0
                lastGravelVol = -1f
            }
        } else if (isLoaded(gravelId)) {
            val gRate = (0.72f + speedNorm.coerceIn(0f, 1.2f) * 0.56f).coerceIn(0.65f, 1.55f)
            try {
                if (gravelStreamId == 0) {
                    gravelStreamId = pool.play(gravelId, smoothGravelVol, smoothGravelVol, 2, -1, gRate)
                    lastGravelVol = smoothGravelVol
                    lastGravelRate = gRate
                } else {
                    if (abs(smoothGravelVol - lastGravelVol) > 0.014f) {
                        pool.setVolume(gravelStreamId, smoothGravelVol, smoothGravelVol)
                        lastGravelVol = smoothGravelVol
                    }
                    if (abs(gRate - lastGravelRate) > 0.025f) {
                        pool.setRate(gravelStreamId, gRate)
                        lastGravelRate = gRate
                    }
                }
            } catch (_: Throwable) {
                gravelStreamId = 0
            }
        }

        // 4) Rhythmic red/white zebra curb rumble strips!
        val curbId = if (isLoaded(sfxCurbLoop)) sfxCurbLoop else altSfx.curbRumble
        val curbTargetVol = if (onCurb && isLoaded(curbId)) {
            (0.52f * speedNorm.coerceIn(0.22f, 1.15f) * sfxVolume * masterVolume).coerceIn(0f, 0.58f)
        } else 0f
        smoothCurbVol += (curbTargetVol - smoothCurbVol) * if (curbTargetVol > smoothCurbVol) 0.45f else 0.25f
        if (smoothCurbVol < 0.015f) {
            if (curbStreamId != 0) {
                try { pool.stop(curbStreamId) } catch (_: Throwable) { }
                curbStreamId = 0
                lastCurbVol = -1f
            }
        } else if (isLoaded(curbId)) {
            val cRate = (0.68f + speedNorm.coerceIn(0f, 1.25f) * 0.90f).coerceIn(0.60f, 1.92f)
            try {
                if (curbStreamId == 0) {
                    curbStreamId = pool.play(curbId, smoothCurbVol, smoothCurbVol, 2, -1, cRate)
                    lastCurbVol = smoothCurbVol
                    lastCurbRate = cRate
                } else {
                    if (abs(smoothCurbVol - lastCurbVol) > 0.015f) {
                        pool.setVolume(curbStreamId, smoothCurbVol, smoothCurbVol)
                        lastCurbVol = smoothCurbVol
                    }
                    if (abs(cRate - lastCurbRate) > 0.03f) {
                        pool.setRate(curbStreamId, cRate)
                        lastCurbRate = cRate
                    }
                }
            } catch (_: Throwable) {
                curbStreamId = 0
            }
        }
    }

    fun updatePoliceSiren(distanceM: Float, active: Boolean, pan: Float = 0f) {
        val pool = soundPool ?: return
        if (!active || distanceM > 92f || isMuted || pausedByLifecycle || sfxVolume <= 0.001f) {
            if (sirenStreamId != 0) {
                try { pool.stop(sirenStreamId) } catch (_: Throwable) { }
                sirenStreamId = 0
                lastSirenVol = -1f
            }
            return
        }
        if (!isLoaded(sfxSirenLoop)) return

        val atten = (1f - distanceM / 92f).coerceIn(0f, 1f)
        val vol = (atten * atten * 0.34f * sfxVolume * masterVolume).coerceIn(0f, 0.40f)
        val clampedPan = pan.coerceIn(-0.8f, 0.8f)
        val vL = (vol * (1f - clampedPan.coerceAtLeast(0f) * 0.65f)).coerceIn(0f, 1f)
        val vR = (vol * (1f + clampedPan.coerceAtMost(0f) * 0.65f)).coerceIn(0f, 1f)

        try {
            if (sirenStreamId == 0) {
                sirenStreamId = pool.play(sfxSirenLoop, vL, vR, 1, -1, 1.0f)
                lastSirenVol = vol
            } else if (abs(vol - lastSirenVol) > 0.015f) {
                pool.setVolume(sirenStreamId, vL, vR)
                lastSirenVol = vol
            }
        } catch (_: Throwable) {
            sirenStreamId = 0
        }
    }

    // --- Real Cinema & Game SFX One-Shots ---

    fun playCountdownBeep(finalGo: Boolean) {
        if (finalGo) {
            playSample(sfxCountdown, 0.85f, rate = 1.48f, priority = 3)
        } else {
            playSample(sfxCountdown, 0.72f, rate = 0.92f, priority = 3)
        }
    }

    fun playPickup(volScale: Float = 1f, pan: Float = 0f) {
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.02f) return
        when (powerUpSfxPack) {
            PowerUpSfxPack.OFF -> return
            PowerUpSfxPack.USER_WAV -> playSample(sfxPickup, 0.82f * vs, rate = jitter(0.04f), pan = pan, priority = 2)
            PowerUpSfxPack.ARCADE_NEON -> {
                val id = altSfx.pickup
                if (isLoaded(id)) playSample(id, 0.85f * vs, rate = jitter(0.04f), pan = pan, priority = 2)
                else playSample(sfxPickup, 0.82f * vs, rate = 1.24f, pan = pan, priority = 2)
            }
            PowerUpSfxPack.HEAVY -> playSample(sfxPickup, 0.90f * vs, rate = 0.78f * jitter(0.03f), pan = pan, priority = 2)
            PowerUpSfxPack.SOFT -> playSample(sfxPickup, 0.42f * vs, rate = 1.18f, pan = pan, priority = 2)
            PowerUpSfxPack.CINEMA -> playSample(sfxPickup, 0.82f * vs, rate = jitter(0.04f), pan = pan, priority = 2)
        }
    }

    fun playGearShift(upshift: Boolean, boostActive: Boolean, hardBraking: Boolean = false) {
        val now = System.currentTimeMillis()
        if (now - lastGearShiftMs < 150L) return
        lastGearShiftMs = now
        val profile = currentEngineProfile
        if (profile.isElectric) return

        val pwr = profile.powerNorm
        if (upshift) {
            // Classic turbo BOV "stututu" flutter on turbocharged engines
            if (profile.hasBovFlutter && isLoaded(altSfx.bovFlutter)) {
                playSample(
                    altSfx.bovFlutter,
                    (if (boostActive) 0.56f else 0.36f) * (0.75f + pwr * 0.40f),
                    rate = (if (boostActive) 1.18f else 0.98f) * jitter(0.05f),
                    priority = 2
                )
            }
            // Crisp exhaust upshift crack / DSG fart scaled by car power
            val popId = if (pwr > 0.58f && isLoaded(altSfx.exhaustPop1)) altSfx.exhaustPop1 else altSfx.exhaustPop0
            if (profile.crackleOnShift && isLoaded(popId)) {
                playSample(
                    popId,
                    (profile.shiftBarkGain * (if (boostActive) 1.10f else 0.85f)).coerceIn(0.18f, 0.78f),
                    rate = (0.94f + pwr * 0.16f) * jitter(0.07f),
                    priority = 2
                )
            } else {
                playSample(sfxLandThump, (0.18f + pwr * 0.16f), rate = 1.38f + pwr * 0.12f, priority = 1)
            }
        } else {
            // Aggressive downshift rev-match bark + overrun pop under braking!
            if (isLoaded(altSfx.downshiftBlip)) {
                playSample(
                    altSfx.downshiftBlip,
                    (0.28f + profile.shiftBarkGain * 0.58f + if (hardBraking) 0.16f else 0f).coerceIn(0.22f, 0.82f),
                    rate = (0.86f + pwr * 0.28f) * jitter(0.05f),
                    priority = 2
                )
            }
            if ((profile.exhaustPopGain > 0.20f || hardBraking) && isLoaded(altSfx.exhaustPop0)) {
                playSample(
                    if (pwr > 0.62f && isLoaded(altSfx.exhaustPop1)) altSfx.exhaustPop1 else altSfx.exhaustPop0,
                    (0.18f + profile.exhaustPopGain * 0.56f).coerceIn(0.16f, 0.68f),
                    rate = (0.86f + pwr * 0.16f) * jitter(0.08f),
                    priority = 1
                )
            }
        }
    }

    fun playRivalFlyby(pan: Float, volScale: Float, rivalPowerNorm: Float = 0.6f) {
        val now = System.currentTimeMillis()
        if (now - lastFlybyMs < 480L) return
        lastFlybyMs = now
        val id = altSfx.rivalFlyby
        if (!isLoaded(id)) return
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.08f) return
        playSample(
            id,
            (vs * (0.42f + rivalPowerNorm * 0.36f)).coerceIn(0f, 0.68f),
            rate = (0.86f + rivalPowerNorm * 0.26f) * jitter(0.05f),
            pan = pan,
            priority = 1
        )
    }

    fun previewPowerUpSfx(type: PowerUpType) {
        playPowerUpUse(type)
    }

    fun previewCollisionSfx(kind: String) {
        lastImpactMs = 0L
        lastScrapeMs = 0L
        when (kind) {
            "heavy" -> playImpact(heavy = true, intensity = 1.0f)
            "scrape" -> playWallScrape(intensity = 0.85f)
            else -> playImpact(heavy = false, intensity = 0.95f)
        }
    }

    fun playPowerUpUse(type: PowerUpType, volScale: Float = 1f, pan: Float = 0f) {
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.02f) return
        when (powerUpSfxPack) {
            PowerUpSfxPack.OFF -> return
            PowerUpSfxPack.USER_WAV -> {
                when (type) {
                    PowerUpType.NITRO -> {
                        playSample(sfxNitro, 0.96f * vs, rate = jitter(0.03f), pan = pan, priority = 3)
                        playSample(sfxUserFlaunch, 0.36f * vs, rate = 0.94f * jitter(0.04f), pan = pan, priority = 2)
                    }
                    PowerUpType.SHUNT -> playSample(sfxUserRlaunch, 0.94f * vs, rate = jitter(0.04f), pan = pan, priority = 3)
                    PowerUpType.MINE -> playSample(sfxUserSlimeball, 0.94f * vs, rate = jitter(0.04f), pan = pan, priority = 3)
                    PowerUpType.SNOWBALL -> playSample(sfxUserIceball, 0.94f * vs, rate = jitter(0.04f), pan = pan, priority = 3)
                    PowerUpType.BOLT -> playSample(sfxUserIceball, 0.88f * vs, rate = 1.28f * jitter(0.04f), pan = pan, priority = 3)
                    PowerUpType.BARGE -> {
                        playSample(sfxUserSlimeball, 0.86f * vs, rate = 0.78f * jitter(0.03f), pan = pan, priority = 3)
                        playSample(sfxBargeBlast, 0.45f * vs, rate = jitter(0.04f), pan = pan, priority = 2)
                    }
                    PowerUpType.SHIELD -> playSample(sfxUserIceball, 0.74f * vs, rate = 0.86f * jitter(0.03f), pan = pan, priority = 3)
                    PowerUpType.REPAIR -> playSample(sfxRepair, 0.88f * vs, rate = 1.0f, pan = pan, priority = 2)
                }
            }
            PowerUpSfxPack.ARCADE_NEON -> {
                val (altId, fallbackId) = when (type) {
                    PowerUpType.NITRO -> altSfx.nitro to sfxNitro
                    PowerUpType.SHUNT -> altSfx.shunt to sfxShuntLaunch
                    PowerUpType.BARGE -> altSfx.barge to sfxBargeBlast
                    PowerUpType.SHIELD -> altSfx.shieldOn to sfxShieldOn
                    PowerUpType.BOLT -> altSfx.bolt to sfxBoltZap
                    PowerUpType.MINE -> altSfx.mine to sfxMineDrop
                    PowerUpType.REPAIR -> altSfx.repair to sfxRepair
                    PowerUpType.SNOWBALL -> altSfx.snowball to sfxSnowball
                }
                val id = if (isLoaded(altId)) altId else fallbackId
                playSample(id, 0.90f * vs, rate = jitter(0.03f), pan = pan, priority = 3)
            }
            PowerUpSfxPack.HEAVY -> {
                val (sample, vol, pitch) = when (type) {
                    PowerUpType.NITRO -> Triple(sfxNitro, 0.98f, 0.78f)
                    PowerUpType.SHUNT -> Triple(sfxShuntLaunch, 1.0f, 0.72f)
                    PowerUpType.BARGE -> Triple(sfxBargeBlast, 1.0f, 0.68f)
                    PowerUpType.SHIELD -> Triple(sfxShieldOn, 0.92f, 0.76f)
                    PowerUpType.BOLT -> Triple(sfxBoltZap, 0.95f, 0.74f)
                    PowerUpType.MINE -> Triple(sfxMineDrop, 0.95f, 0.70f)
                    PowerUpType.REPAIR -> Triple(sfxRepair, 0.90f, 0.84f)
                    PowerUpType.SNOWBALL -> Triple(sfxSnowball, 0.96f, 0.76f)
                }
                playSample(sample, vol * vs, rate = pitch * jitter(0.03f), pan = pan, priority = 3)
                if (type == PowerUpType.SHUNT || type == PowerUpType.BARGE) {
                    playSample(sfxLandThump, 0.58f * vs, rate = 0.72f, pan = pan, priority = 2)
                }
            }
            PowerUpSfxPack.SOFT -> {
                val (sample, pitch) = when (type) {
                    PowerUpType.NITRO -> sfxNitro to 1.24f
                    PowerUpType.SHUNT -> sfxShuntLaunch to 1.28f
                    PowerUpType.BARGE -> sfxBargeBlast to 1.22f
                    PowerUpType.SHIELD -> sfxShieldOn to 1.18f
                    PowerUpType.BOLT -> sfxBoltZap to 1.32f
                    PowerUpType.MINE -> sfxMineDrop to 1.25f
                    PowerUpType.REPAIR -> sfxRepair to 1.16f
                    PowerUpType.SNOWBALL -> sfxSnowball to 1.22f
                }
                playSample(sample, 0.42f * vs, rate = pitch, pan = pan, priority = 2)
            }
            PowerUpSfxPack.CINEMA -> {
                when (type) {
                    PowerUpType.NITRO -> playSample(sfxNitro, 0.94f * vs, rate = jitter(0.04f), pan = pan, priority = 3)
                    PowerUpType.SHUNT -> playSample(sfxShuntLaunch, 0.92f * vs, rate = jitter(0.04f), pan = pan, priority = 3)
                    PowerUpType.BARGE -> playSample(sfxBargeBlast, 0.95f * vs, rate = jitter(0.04f), pan = pan, priority = 3)
                    PowerUpType.SHIELD -> playSample(sfxShieldOn, 0.88f * vs, rate = jitter(0.03f), pan = pan, priority = 3)
                    PowerUpType.BOLT -> playSample(sfxBoltZap, 0.90f * vs, rate = jitter(0.06f), pan = pan, priority = 3)
                    PowerUpType.MINE -> playSample(sfxMineDrop, 0.85f * vs, rate = jitter(0.05f), pan = pan, priority = 2)
                    PowerUpType.REPAIR -> playSample(sfxRepair, 0.88f * vs, rate = 1.0f, pan = pan, priority = 2)
                    PowerUpType.SNOWBALL -> playSample(sfxSnowball, 0.90f * vs, rate = jitter(0.05f), pan = pan, priority = 3)
                }
            }
        }
    }

    fun playExplosion(pan: Float = 0f, volScale: Float = 1f) {
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.02f) return
        when (powerUpSfxPack) {
            PowerUpSfxPack.OFF -> return
            PowerUpSfxPack.USER_WAV -> {
                playSample(sfxExplosion, 0.90f * vs, rate = jitter(0.05f), pan = pan, priority = 4)
                playSample(sfxUserRlaunch, 0.42f * vs, rate = 0.80f * jitter(0.04f), pan = pan, priority = 3)
            }
            PowerUpSfxPack.ARCADE_NEON -> {
                val id = if (isLoaded(altSfx.explosion)) altSfx.explosion else sfxExplosion
                playSample(id, 0.96f * vs, rate = jitter(0.05f), pan = pan, priority = 4)
            }
            PowerUpSfxPack.HEAVY -> {
                playSample(sfxExplosion, 1.0f * vs, rate = 0.72f * jitter(0.04f), pan = pan, priority = 4)
                playSample(sfxLandThump, 0.72f * vs, rate = 0.68f, pan = pan, priority = 3)
            }
            PowerUpSfxPack.SOFT -> playSample(sfxExplosion, 0.44f * vs, rate = 1.18f, pan = pan, priority = 3)
            PowerUpSfxPack.CINEMA -> playSample(sfxExplosion, 1.0f * vs, rate = jitter(0.06f), pan = pan, priority = 4)
        }
    }

    fun playDriftBoost(tier: Int = 1, volScale: Float = 1f, pan: Float = 0f) {
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.02f || powerUpSfxPack == PowerUpSfxPack.OFF) return
        val baseRate = if (tier >= 2) 1.28f else 1.08f
        when (powerUpSfxPack) {
            PowerUpSfxPack.USER_WAV -> playSample(sfxUserFlaunch, 0.56f * vs, rate = baseRate, pan = pan, priority = 2)
            PowerUpSfxPack.ARCADE_NEON -> {
                val id = if (isLoaded(altSfx.nitro)) altSfx.nitro else sfxNitro
                playSample(id, 0.54f * vs, rate = baseRate, pan = pan, priority = 2)
            }
            PowerUpSfxPack.HEAVY -> playSample(sfxNitro, 0.68f * vs, rate = baseRate * 0.80f, pan = pan, priority = 2)
            PowerUpSfxPack.SOFT -> playSample(sfxNitro, 0.30f * vs, rate = baseRate * 1.12f, pan = pan, priority = 1)
            else -> playSample(sfxNitro, 0.56f * vs, rate = baseRate, pan = pan, priority = 2)
        }
    }

    fun playDriftRelease(durationSec: Float) {
        playDriftBoost(if (durationSec >= 1.8f) 2 else 1)
    }

    fun playImpact(heavy: Boolean = false, intensity: Float = 1f, pan: Float = 0f, volScale: Float = 1f) {
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.02f || collisionSfxPack == CollisionSfxPack.OFF) return
        val now = System.currentTimeMillis()
        if (now - lastImpactMs < if (heavy) 80L else 110L) return
        lastImpactMs = now

        val scale = intensity.coerceIn(0.45f, 1.25f) * vs
        when (collisionSfxPack) {
            CollisionSfxPack.OFF -> return
            CollisionSfxPack.ARCADE -> {
                val id = if (heavy) altSfx.crashHeavy else altSfx.crashLight
                val fallback = if (heavy) sfxCrashHeavy else sfxCrashCar
                playSample(if (isLoaded(id)) id else fallback, (if (heavy) 0.94f else 0.82f) * scale, rate = jitter(0.06f), pan = pan, priority = 4)
            }
            CollisionSfxPack.MUFFLED -> {
                // Deep body thump without sharp glass shatter or metallic screech
                playSample(sfxLandThump, (if (heavy) 1.0f else 0.82f) * scale, rate = if (heavy) 0.66f else 0.82f, pan = pan, priority = 4)
                if (heavy) {
                    playSample(sfxCrashHeavy, 0.42f * scale, rate = 0.62f, pan = pan, priority = 3)
                }
            }
            CollisionSfxPack.SOFT -> {
                playSample(sfxLandThump, (if (heavy) 0.48f else 0.34f) * scale, rate = if (heavy) 0.95f else 1.15f, pan = pan, priority = 2)
            }
            CollisionSfxPack.CINEMA -> {
                if (heavy) {
                    playSample(sfxCrashHeavy, 0.95f * scale, rate = jitter(0.07f), pan = pan, priority = 4)
                    playSample(sfxCrashCar, 0.72f * scale, rate = jitter(0.08f), pan = pan, priority = 3)
                    if (Random.nextFloat() < 0.65f) {
                        playSample(sfxGlassBreak, 0.55f * scale, rate = jitter(0.08f), pan = pan, priority = 2)
                    }
                } else {
                    playSample(sfxCrashCar, 0.78f * scale, rate = jitter(0.09f), pan = pan, priority = 3)
                    playSample(sfxMetalHit, 0.45f * scale, rate = jitter(0.10f), pan = pan, priority = 1)
                }
            }
        }
    }

    fun playWallScrape(intensity: Float = 0.7f, pan: Float = 0f, volScale: Float = 1f) {
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.02f || collisionSfxPack == CollisionSfxPack.OFF) return
        val now = System.currentTimeMillis()
        if (now - lastScrapeMs < 130L) return
        lastScrapeMs = now
        val k = intensity.coerceIn(0.35f, 1.0f) * vs
        when (collisionSfxPack) {
            CollisionSfxPack.OFF -> return
            CollisionSfxPack.ARCADE -> {
                val id = if (isLoaded(altSfx.scrape)) altSfx.scrape else sfxMetalHit
                playSample(id, 0.58f * k, rate = jitter(0.10f), pan = pan, priority = 1)
            }
            CollisionSfxPack.MUFFLED -> playSample(sfxLandThump, 0.36f * k, rate = 0.78f * jitter(0.08f), pan = pan, priority = 1)
            CollisionSfxPack.SOFT -> playSample(sfxMetalHit, 0.22f * k, rate = 0.92f, pan = pan, priority = 1)
            CollisionSfxPack.CINEMA -> playSample(sfxMetalHit, 0.52f * k, rate = jitter(0.14f), pan = pan, priority = 1)
        }
    }

    fun playLandingThump(intensity: Float = 0.8f) {
        if (collisionSfxPack == CollisionSfxPack.OFF) return
        val vol = when (collisionSfxPack) {
            CollisionSfxPack.SOFT -> 0.44f
            CollisionSfxPack.MUFFLED -> 1.05f
            else -> 0.98f
        }
        val pitch = (0.84f + Random.nextFloat() * 0.12f)
        playSample(sfxLandThump, (vol * intensity.coerceIn(0.45f, 1.25f)).coerceAtMost(1.0f), rate = pitch, priority = 2)
    }

    fun playShieldBlock(volScale: Float = 1f, pan: Float = 0f) {
        val vs = volScale.coerceIn(0f, 1f)
        if (vs <= 0.02f) return
        when (powerUpSfxPack) {
            PowerUpSfxPack.OFF -> return
            PowerUpSfxPack.USER_WAV -> playSample(sfxUserIceball, 0.78f * vs, rate = 1.12f * jitter(0.04f), pan = pan, priority = 3)
            PowerUpSfxPack.ARCADE_NEON -> {
                val id = if (isLoaded(altSfx.shieldBlock)) altSfx.shieldBlock else sfxShieldBlock
                playSample(id, 0.88f * vs, rate = jitter(0.04f), pan = pan, priority = 3)
            }
            PowerUpSfxPack.HEAVY -> playSample(sfxShieldBlock, 0.96f * vs, rate = 0.74f, pan = pan, priority = 3)
            PowerUpSfxPack.SOFT -> playSample(sfxShieldBlock, 0.42f * vs, rate = 1.18f, pan = pan, priority = 2)
            PowerUpSfxPack.CINEMA -> playSample(sfxShieldBlock, 0.88f * vs, rate = jitter(0.05f), pan = pan, priority = 3)
        }
    }

    fun playWeaponHitConfirm(wrecked: Boolean) {
        if (powerUpSfxPack == PowerUpSfxPack.OFF) return
        val mult = if (powerUpSfxPack == PowerUpSfxPack.SOFT) 0.48f else 1.0f
        if (wrecked) {
            if (collisionSfxPack != CollisionSfxPack.OFF) {
                playSample(sfxCrashHeavy, 0.78f * mult, rate = if (powerUpSfxPack == PowerUpSfxPack.HEAVY) 0.70f else 0.88f, priority = 3)
            }
            playSample(sfxFinish, 0.52f * mult, rate = 1.18f, priority = 2)
        } else {
            playSample(sfxHitConfirm, 0.72f * mult, rate = jitter(0.04f), priority = 2)
        }
    }

    fun playMissileLockWarning(etaSec: Float) {
        if (powerUpSfxPack == PowerUpSfxPack.OFF) return
        val now = System.currentTimeMillis()
        val intervalMs = (etaSec * 160f).toLong().coerceIn(140L, 500L)
        if (now - lastMissileWarnMs < intervalMs) return
        lastMissileWarnMs = now
        val rate = (1.0f + (1f - (etaSec / 3f).coerceIn(0f, 1f)) * 0.45f).coerceIn(0.9f, 1.6f)
        val vol = if (powerUpSfxPack == PowerUpSfxPack.SOFT) 0.34f else 0.65f
        playSample(sfxLockWarn, vol, rate = rate, priority = 2)
    }

    fun playCounterInterception() {
        if (powerUpSfxPack == PowerUpSfxPack.OFF) return
        playSample(sfxShieldBlock, if (powerUpSfxPack == PowerUpSfxPack.SOFT) 0.38f else 0.75f, rate = 1.28f, priority = 2)
    }

    fun playFinishCelebration(rank: Int) {
        playSample(sfxFinish, 0.90f, rate = if (rank <= 3) 1.05f else 0.85f, priority = 4)
    }

    /** Soft pneumatic hydraulic brake / turntable deceleration cue when the showroom pauses. */
    fun playShowcaseStop() {
        val id = if (isLoaded(sfxShieldOn)) sfxShieldOn else sfxLandThump
        playSample(id, 0.28f, rate = 0.72f, priority = 2)
        if (isLoaded(sfxBrakeLoop)) {
            playSample(sfxBrakeLoop, 0.16f, rate = 0.88f, priority = 1)
        }
    }

    /** Outgoing car rev + door-roll departure sound when leaving the showroom turntable. */
    fun playShowcaseCarExit() {
        if (isLoaded(altSfx.downshiftBlip)) {
            playSample(altSfx.downshiftBlip, 0.56f, rate = 1.04f, priority = 3)
        } else if (isLoaded(sfxEngine1)) {
            playSample(sfxEngine1, 0.44f, rate = 1.12f, priority = 3)
        }
        if (isLoaded(altSfx.rivalFlyby)) {
            playSample(altSfx.rivalFlyby, 0.48f, rate = 0.94f, pan = 0.18f, priority = 2)
        }
        if (isLoaded(altSfx.exhaustPop0)) {
            playSample(altSfx.exhaustPop0, 0.30f, rate = 0.96f, priority = 1)
        }
    }

    /** Approaching car roll-in + soft turntable brake stop when entering the showroom. */
    fun playShowcaseCarEnter() {
        if (isLoaded(altSfx.rivalFlyby)) {
            playSample(altSfx.rivalFlyby, 0.40f, rate = 0.82f, pan = -0.15f, priority = 2)
        } else if (isLoaded(sfxEngine0)) {
            playSample(sfxEngine0, 0.32f, rate = 0.88f, priority = 2)
        }
        if (isLoaded(sfxLandThump)) {
            playSample(sfxLandThump, 0.22f, rate = 1.24f, priority = 1)
        }
    }

    /** Crisp mechanical roulette tick when randomizing Quick Race options. */
    fun playQuickRaceRoll() {
        if (isLoaded(sfxPickup)) {
            playSample(sfxPickup, 0.42f, rate = jitter(0.10f) * 1.12f, priority = 2)
        } else if (isLoaded(sfxCountdown)) {
            playSample(sfxCountdown, 0.34f, rate = 1.32f, priority = 2)
        }
    }

    fun renderDebugPcmFrames(frames: Int): ShortArray = ShortArray(frames * 2)
}
