package com.example.combatroad.game

import android.content.Context
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*
import kotlin.random.Random

/**
 * Generates crisp, genuinely distinct PCM WAV sound effects for alternative SFX packs
 * ("Arcade Neon" power-ups and "Arcade" / "Grave Seco" collision impacts) AND a full suite
 * of seamlessly looped, click-free motorsport audio assets (power-scaled engine layers,
 * turbo spool, BOV flutter, braking squeal/scrub, ABS chatter, curb rumble, gravel crunch,
 * aerodynamic wind rush, exhaust pops/bangs, downshift rev-match blip, and rival fly-by),
 * cached once under cacheDir and loaded straight into SoundPool for zero-latency playback.
 */
object ProceduralSfxBank {

    private const val SAMPLE_RATE = 22050
    private const val DIR_NAME = "sfx_alt_packs_v4"

    data class AltSoundIds(
        val nitro: Int = 0,
        val shunt: Int = 0,
        val barge: Int = 0,
        val shieldOn: Int = 0,
        val shieldBlock: Int = 0,
        val bolt: Int = 0,
        val mine: Int = 0,
        val repair: Int = 0,
        val snowball: Int = 0,
        val pickup: Int = 0,
        val explosion: Int = 0,
        val crashLight: Int = 0,
        val crashHeavy: Int = 0,
        val scrape: Int = 0,
        // Authentic motorsport continuous loops & one-shots
        val engineI4: Int = 0,
        val engineBoxer: Int = 0,
        val engineV8: Int = 0,
        val engineV12: Int = 0,
        val engineEv: Int = 0,
        val turboSpool: Int = 0,
        val brakeSqueal: Int = 0,
        val brakeAbsPulse: Int = 0,
        val gravelLoop: Int = 0,
        val curbRumble: Int = 0,
        val windAero: Int = 0,
        val bovFlutter: Int = 0,
        val exhaustPop0: Int = 0,
        val exhaustPop1: Int = 0,
        val downshiftBlip: Int = 0,
        val rivalFlyby: Int = 0
    )

    fun loadInto(context: Context, pool: SoundPool): AltSoundIds {
        return try {
            val dir = File(context.cacheDir, DIR_NAME)
            if (!dir.exists()) dir.mkdirs()

            fun loadWav(name: String, generator: () -> ShortArray): Int {
                val file = File(dir, "$name.wav")
                if (!file.exists() || file.length() < 44L) {
                    writeWav(file, generator())
                }
                return pool.load(file.absolutePath, 1)
            }

            AltSoundIds(
                nitro = loadWav("arcade_nitro") { genArcadeNitro() },
                shunt = loadWav("arcade_shunt") { genArcadeShunt() },
                barge = loadWav("arcade_barge") { genArcadeBarge() },
                shieldOn = loadWav("arcade_shield_on") { genArcadeShieldOn() },
                shieldBlock = loadWav("arcade_shield_block") { genArcadeShieldBlock() },
                bolt = loadWav("arcade_bolt") { genArcadeBolt() },
                mine = loadWav("arcade_mine") { genArcadeMine() },
                repair = loadWav("arcade_repair") { genArcadeRepair() },
                snowball = loadWav("arcade_snowball") { genArcadeSnowball() },
                pickup = loadWav("arcade_pickup") { genArcadePickup() },
                explosion = loadWav("arcade_explosion") { genArcadeExplosion() },
                crashLight = loadWav("arcade_crash_light") { genArcadeCrashLight() },
                crashHeavy = loadWav("arcade_crash_heavy") { genArcadeCrashHeavy() },
                scrape = loadWav("arcade_scrape") { genArcadeScrape() },
                // Motorsport layers & common driving SFX
                engineI4 = loadWav("eng_layer_i4") { genEngineI4Loop() },
                engineBoxer = loadWav("eng_layer_boxer") { genEngineBoxerLoop() },
                engineV8 = loadWav("eng_layer_v8") { genEngineV8Loop() },
                engineV12 = loadWav("eng_layer_v12") { genEngineV12Loop() },
                engineEv = loadWav("eng_layer_ev") { genEngineEvLoop() },
                turboSpool = loadWav("turbo_spool_loop") { genTurboSpoolLoop() },
                brakeSqueal = loadWav("brake_squeal_loop") { genBrakeSquealLoop() },
                brakeAbsPulse = loadWav("brake_abs_pulse") { genBrakeAbsPulse() },
                gravelLoop = loadWav("gravel_loop") { genGravelLoop() },
                curbRumble = loadWav("curb_rumble_loop") { genCurbRumbleLoop() },
                windAero = loadWav("wind_aero_loop") { genWindAeroLoop() },
                bovFlutter = loadWav("bov_flutter") { genBovFlutter() },
                exhaustPop0 = loadWav("exhaust_pop_0") { genExhaustPop(seed = 201, heavy = false) },
                exhaustPop1 = loadWav("exhaust_pop_1") { genExhaustPop(seed = 307, heavy = true) },
                downshiftBlip = loadWav("downshift_blip") { genDownshiftBlip() },
                rivalFlyby = loadWav("rival_flyby") { genRivalFlyby() }
            )
        } catch (_: Throwable) {
            AltSoundIds()
        }
    }

    private fun samples(durationSec: Float): Int = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)

    private fun clampShort(v: Double): Short = (v.coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()

    /** Equal-power circular crossfade so any noise-bearing buffer loops with zero click/seam. */
    private fun seamlessCrossfade(src: DoubleArray, fadeFrac: Double = 0.14): ShortArray {
        val n = src.size
        val fadeLen = (n * fadeFrac).toInt().coerceIn(64, n / 3)
        val outLen = n - fadeLen
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val s = if (i < fadeLen) {
                val u = i.toDouble() / fadeLen
                val wIn = sin(u * PI * 0.5)
                val wOut = cos(u * PI * 0.5)
                src[i] * wIn + src[outLen + i] * wOut
            } else {
                src[i]
            }
            out[i] = clampShort(s)
        }
        return out
    }

    // --- Seamless Motorsport Engine Character Loops (integer-cycle periodic, click-free!) ---

    /** Raspy inline-4 firing pulse with intake resonance & warm exhaust saturation. */
    private fun genEngineI4Loop(): ShortArray {
        val n = SAMPLE_RATE // 1.000s exact -> any integer k is 100% seamless!
        val out = ShortArray(n)
        val base = 92.0 // 92 Hz combustion fundamental (~2760 rpm @ 1.0x)
        var lp = 0.0
        val rng = Random(401)
        for (i in 0 until n) {
            val p = 2.0 * PI * base * i / SAMPLE_RATE
            val wave = sin(p) * 0.52 +
                sin(p * 2.0 + 0.35) * 0.42 +
                sin(p * 3.0 + 1.1) * 0.18 +
                sin(p * 4.0) * 0.12 +
                sin(p * 0.5) * 0.24 // half-order crank body
            val raspRaw = rng.nextDouble(-1.0, 1.0)
            lp += (raspRaw - lp) * 0.18
            val pulseEnv = 0.72 + 0.28 * sin(p)
            val exhaust = tanh((wave + lp * 0.22 * pulseEnv) * 1.65)
            out[i] = clampShort(exhaust * 0.86)
        }
        return out
    }

    /** Asymmetric flat-4 Boxer unequal-length header rumble (iconic Subie / Fusca pulse). */
    private fun genEngineBoxerLoop(): ShortArray {
        val n = SAMPLE_RATE // 1.000s exact
        val out = ShortArray(n)
        val base = 72.0 // Deep throaty boxer fundamental
        val lope = 12.0 // Asymmetric bank firing offset
        var lp = 0.0
        val rng = Random(409)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = 2.0 * PI * base * t
            val lopeMod = 0.68 + 0.32 * sin(2.0 * PI * lope * t) + 0.14 * cos(2.0 * PI * (lope * 2.0) * t)
            // Odd firing asymmetry gives unmistakable boxer burble
            val cylA = sin(p) * 0.60 + sin(p * 1.5 + 0.4) * 0.40
            val cylB = sin(p * 2.0 + 0.9) * 0.36 + sin(p * 3.0) * 0.28
            val sub = sin(p * 0.5) * 0.48
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * 0.14
            val s = tanh((cylA + cylB + sub + lp * 0.20) * lopeMod * 1.78)
            out[i] = clampShort(s * 0.90)
        }
        return out
    }

    /** Deep chest-pounding cross-plane V8 muscle / truck / exotic rumble with cam lope. */
    private fun genEngineV8Loop(): ShortArray {
        val n = SAMPLE_RATE // 1.000s exact
        val out = ShortArray(n)
        val base = 58.0 // Low thunderous V8 fundamental
        val camLope = 8.0 // Choppy muscle cam pulse
        var lp = 0.0
        val rng = Random(419)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = 2.0 * PI * base * t
            val lope = 0.72 + 0.28 * sin(2.0 * PI * camLope * t) + 0.12 * sin(2.0 * PI * (camLope * 0.5) * t)
            val sub = sin(p) * 0.66 + sin(p * 0.5) * 0.50
            val growl = sin(p * 2.0 + 0.25) * 0.46 + sin(p * 3.0 + 0.7) * 0.28 + sin(p * 4.0) * 0.22
            val roar = sin(p * 6.0) * 0.10
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * 0.12
            val s = tanh((sub + growl + roar + lp * 0.26 * (0.65 + 0.35 * sin(p * 2.0))) * lope * 1.95)
            out[i] = clampShort(s * 0.92)
        }
        return out
    }

    /** Silky, soaring high-order mechanical howl for I6 RB26, V6 VTEC, Flat-6 GT3 & V12 hypercars. */
    private fun genEngineV12Loop(): ShortArray {
        val n = SAMPLE_RATE // 1.000s exact
        val out = ShortArray(n)
        val base = 148.0 // Crisp motorsport pitch base
        var lp = 0.0
        val rng = Random(431)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = 2.0 * PI * base * t
            val wave = sin(p * 0.5) * 0.24 +
                sin(p) * 0.46 +
                sin(p * 1.5 + 0.2) * 0.36 + // Silky 3rd/6th order harmonic
                sin(p * 2.0 + 0.5) * 0.42 +
                sin(p * 3.0 + 1.0) * 0.34 +
                sin(p * 4.0) * 0.18 +
                sin(p * 6.0) * 0.09
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * 0.24
            val s = tanh((wave + lp * 0.14) * 1.52)
            out[i] = clampShort(s * 0.86)
        }
        return out
    }

    /** Futuristic quad-motor electric hypercar harmonic inverter chord. */
    private fun genEngineEvLoop(): ShortArray {
        val n = SAMPLE_RATE // 1.000s exact
        val out = ShortArray(n)
        val f1 = 220.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = 2.0 * PI * f1 * t
            val chord = sin(p) * 0.40 +
                sin(p * 1.5) * 0.26 + // Fifth interval
                sin(p * 2.0) * 0.22 +
                sin(p * 3.0) * 0.10 +
                sin(2.0 * PI * 44.0 * t) * 0.18 // subtle chassis hum
            val shimmer = 0.90 + 0.10 * sin(2.0 * PI * 6.0 * t)
            out[i] = clampShort(chord * shimmer * 0.80)
        }
        return out
    }

    /** Centrifugal turbocharger spool whistle + pressurized compressor air rush. */
    private fun genTurboSpoolLoop(): ShortArray {
        val n = samples(1.20f)
        val raw = DoubleArray(n)
        val rng = Random(503)
        var bp = 0.0
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val whistle = sin(2.0 * PI * 1420.0 * t) * 0.42 +
                sin(2.0 * PI * 2130.0 * t + 0.4) * 0.20 +
                sin(2.0 * PI * 2840.0 * t) * 0.10
            val wNoise = rng.nextDouble(-1.0, 1.0)
            lp += (wNoise - lp) * 0.38
            bp += (lp - bp) * 0.16
            val air = (lp - bp) * 0.55
            raw[i] = (whistle * 0.72 + air * 0.65) * 0.80
        }
        return seamlessCrossfade(raw, 0.18)
    }

    /** Realistic racing brake disc squeal + hard-braking tire rubber scrub! */
    private fun genBrakeSquealLoop(): ShortArray {
        val n = samples(1.30f)
        val raw = DoubleArray(n)
        val rng = Random(521)
        var lp = 0.0
        var bp = 0.0
        var prev = 0.0
        var hp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val noise = rng.nextDouble(-1.0, 1.0)
            // Rubber scrub mid-high grit
            lp += (noise - lp) * 0.42
            bp += (lp - bp) * 0.15
            val scrub = (lp - bp) * 0.62
            // Authentic carbon/steel brake rotor squeal resonance (~1.9–2.6 kHz with natural warble)
            val vib = 1.0 + sin(2.0 * PI * 11.0 * t) * 0.012 + sin(2.0 * PI * 3.7 * t) * 0.008
            val squeal = sin(2.0 * PI * 1860.0 * vib * t) * 0.28 +
                sin(2.0 * PI * 2480.0 * vib * t + 1.2) * 0.20 +
                sin(2.0 * PI * 3140.0 * vib * t) * 0.08
            hp = 0.80 * (hp + noise - prev)
            prev = noise
            val padHiss = hp * 0.24
            // Subtle rhythmic rotor-pulse modulation
            val pulse = 0.78 + 0.22 * sin(2.0 * PI * 18.0 * t)
            raw[i] = tanh((scrub * 0.90 + squeal * pulse + padHiss) * 1.28) * 0.78
        }
        return seamlessCrossfade(raw, 0.18)
    }

    /** Short realistic tire-lockup ABS hydraulic thump-scrub pulse (zero harsh sine beep). */
    private fun genBrakeAbsPulse(): ShortArray {
        val n = samples(0.10f)
        val out = ShortArray(n)
        val rng = Random(547)
        var lp = 0.0
        var bp = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = sin(u * PI).pow(0.75)
            val thump = sin(2.0 * PI * (88.0 - u * 32.0) * (i.toDouble() / SAMPLE_RATE)) * 0.52
            val raw = rng.nextDouble(-1.0, 1.0)
            lp += (raw - lp) * 0.34
            bp += (lp - bp) * 0.14
            val scrub = (lp - bp) * 0.68
            out[i] = clampShort(tanh((thump + scrub) * 1.45) * env * 0.72)
        }
        return out
    }

    /** Off-road loose gravel, dirt, and pebble rolling crunch loop. */
    private fun genGravelLoop(): ShortArray {
        val n = samples(1.45f)
        val raw = DoubleArray(n)
        val rng = Random(601)
        var lp = 0.0
        var pebbleEnv = 0.0
        for (i in 0 until n) {
            val noise = rng.nextDouble(-1.0, 1.0)
            lp += (noise - lp) * 0.28
            // Random tiny stone/pebble ticks hitting wheel wells
            if (rng.nextFloat() < 0.012f) {
                pebbleEnv = 0.65 + rng.nextDouble() * 0.55
            }
            pebbleEnv *= 0.992
            val pebble = noise * pebbleEnv * 0.55
            val rumble = sin(2.0 * PI * 68.0 * (i.toDouble() / SAMPLE_RATE)) * 0.16
            raw[i] = (lp * 0.78 + pebble + rumble) * 0.85
        }
        return seamlessCrossfade(raw, 0.18)
    }

    /** Rhythmic red/white zebra curb ("zebra") rumble strip vibration loop. */
    private fun genCurbRumbleLoop(): ShortArray {
        val n = samples(1.0f) // exact 1.0s
        val out = ShortArray(n)
        val stripHz = 22.0 // 22 bumps/sec at base rate -> scales smoothly with car speed!
        val rng = Random(617)
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val bumpPhase = (t * stripHz) % 1.0
            val bumpEnv = exp(-bumpPhase * 6.5)
            val thud = sin(2.0 * PI * (64.0 + (1.0 - bumpPhase) * 48.0) * t) * bumpEnv * 0.85
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * 0.20
            val grit = lp * bumpEnv * 0.35
            out[i] = clampShort(tanh((thud + grit) * 1.45) * 0.88)
        }
        return out
    }

    /** Smooth rising cockpit/chassis aerodynamic wind rush for high-speed sensation. */
    private fun genWindAeroLoop(): ShortArray {
        val n = samples(1.80f)
        val raw = DoubleArray(n)
        val rng = Random(631)
        var lp1 = 0.0
        var lp2 = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val w = rng.nextDouble(-1.0, 1.0)
            lp1 += (w - lp1) * 0.09 // Deep air buffeting
            lp2 += (w - lp2) * 0.26 // Mid wind rush
            val gust = 0.82 + 0.18 * sin(2.0 * PI * 2.2 * t) + 0.09 * cos(2.0 * PI * 5.0 * t)
            raw[i] = (lp1 * 0.85 + (lp2 - lp1) * 0.55) * gust * 0.90
        }
        return seamlessCrossfade(raw, 0.20)
    }

    /** Classic turbocharged blow-off valve "pssshht-stu-tu-tu" compressor surge flutter. */
    private fun genBovFlutter(): ShortArray {
        val n = samples(0.42f)
        val out = ShortArray(n)
        val rng = Random(701)
        var hp = 0.0
        var prev = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.03) * (1.0 - u).pow(1.45)
            // Classic flutter chops (~18Hz surge modulation)
            val flutter = 0.42 + 0.58 * abs(sin(2.0 * PI * 14.5 * t))
            val nRaw = rng.nextDouble(-1.0, 1.0)
            hp = 0.72 * (hp + nRaw - prev)
            prev = nRaw
            val chirp = sin(2.0 * PI * (1850.0 - u * 620.0) * t) * 0.22
            out[i] = clampShort((hp * 0.72 + chirp) * flutter * env * 0.92)
        }
        return out
    }

    /** Sharp exhaust overrun pop / backfire crackle & bang (tuned/muscle/sport/exotic). */
    private fun genExhaustPop(seed: Int, heavy: Boolean): ShortArray {
        val n = samples(if (heavy) 0.28f else 0.18f)
        val out = ShortArray(n)
        val rng = Random(seed)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / n
            val snap = exp(-t * if (heavy) 22.0 else 36.0)
            val echo = if (heavy && t > 0.075) exp(-(t - 0.075) * 28.0) * 0.52 else 0.0
            val env = snap + echo
            val f = (if (heavy) 165.0 else 210.0) * exp(-u * 2.2) + 42.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            val raw = rng.nextDouble(-1.0, 1.0)
            lp += (raw - lp) * (0.48 - u * 0.28)
            val bang = sin(phase) * 0.75 + lp * 0.85
            out[i] = clampShort(tanh(bang * 2.2) * env * 0.95)
        }
        return out
    }

    /** Aggressive rev-match throttle bark on downshift under hard braking. */
    private fun genDownshiftBlip(): ShortArray {
        val n = samples(0.24f)
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0.0
        val rng = Random(733)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.10) * (1.0 - u).pow(1.4)
            // Quick pitch spike then settle (classic heel-toe blip!)
            val freq = 105.0 + sin(min(1.0, u * 1.45) * PI) * 145.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val wave = sin(phase) * 0.55 + sin(phase * 2.0) * 0.40 + sin(phase * 3.0) * 0.22
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * 0.26
            out[i] = clampShort(tanh((wave + lp * 0.30) * 1.85) * env * 0.88)
        }
        return out
    }

    /** Spatial Doppler-like high-speed whoosh + exhaust roar when a rival car flies past. */
    private fun genRivalFlyby(): ShortArray {
        val n = samples(0.55f)
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0.0
        val rng = Random(757)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            // Peaks right as the car passes the listener
            val env = sin(u * PI).pow(2.1)
            // Authentic Doppler drop from higher approaching pitch to lower receding pitch
            val freq = 155.0 - u * 78.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val eng = sin(phase) * 0.48 + sin(phase * 2.0) * 0.32
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * (0.28 - abs(u - 0.5) * 0.22)
            out[i] = clampShort(tanh((eng * 0.68 + lp * 0.72) * 1.35) * env * 0.82)
        }
        return out
    }

    // --- Arcade Neon (Blur-inspired futuristic synth) Power-Ups ---

    private fun genArcadeNitro(): ShortArray {
        val n = samples(0.72f)
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0.0
        val rng = Random(11)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.06) * (1.0 - u).pow(1.4)
            val freq = 140.0 + u * 640.0 + sin(t * 28.0) * 18.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val noise = rng.nextDouble(-1.0, 1.0)
            val alpha = 0.08 + u * 0.42
            lp += (noise - lp) * alpha
            val turbine = sin(phase) * 0.42 + sin(phase * 2.0) * 0.16
            out[i] = clampShort((turbine + lp * 0.65) * env * 0.92)
        }
        return out
    }

    private fun genArcadeShunt(): ShortArray {
        val n = samples(0.58f)
        val out = ShortArray(n)
        var phase = 0.0
        var sub = 0.0
        val rng = Random(23)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.03) * (1.0 - u).pow(1.25)
            val f = 220.0 + (1.0 - u).pow(0.7) * 760.0 + sin(u * 38.0) * 32.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            sub += 2.0 * PI * (68.0 + (1.0 - u) * 55.0) / SAMPLE_RATE
            val saw = (phase / PI) % 2.0 - 1.0
            val jet = rng.nextDouble(-1.0, 1.0) * (1.0 - u) * 0.25
            out[i] = clampShort((sin(phase) * 0.55 + saw * 0.22 + sin(sub) * 0.40 + jet) * env * 0.85)
        }
        return out
    }

    private fun genArcadeBarge(): ShortArray {
        val n = samples(0.62f)
        val out = ShortArray(n)
        var phase = 0.0
        var p2 = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.025) * (1.0 - u).pow(1.6)
            val f = 185.0 * (0.28.pow(u)) + 34.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            p2 += 2.0 * PI * (f * 1.52) / SAMPLE_RATE
            val pulse = sin(phase) * 0.78 + sin(p2) * 0.30
            out[i] = clampShort(tanh(pulse * 1.8) * env * 0.94)
        }
        return out
    }

    private fun genArcadeShieldOn(): ShortArray {
        val n = samples(0.55f)
        val out = ShortArray(n)
        val freqs = doubleArrayOf(392.0, 493.88, 587.33, 783.99)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.05) * (1.0 - u).pow(1.3)
            var s = 0.0
            for (k in freqs.indices) {
                val f = freqs[k] * (1.0 + u * 0.04)
                s += sin(2.0 * PI * f * t + k * 0.6) * (0.24 - k * 0.03)
            }
            val shimmer = 0.82 + 0.18 * sin(2.0 * PI * 14.0 * t)
            out[i] = clampShort(s * shimmer * env * 1.05)
        }
        return out
    }

    private fun genArcadeShieldBlock(): ShortArray {
        val n = samples(0.32f)
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = (1.0 - u).pow(2.1)
            val f = 920.0 * (0.45.pow(u)) + 260.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            val ring = sin(phase) * 0.62 + sin(phase * 2.41) * 0.28
            out[i] = clampShort(ring * env * 0.88)
        }
        return out
    }

    private fun genArcadeBolt(): ShortArray {
        val n = samples(0.28f)
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.015) * (1.0 - u).pow(1.55)
            val f = 1480.0 * (0.22.pow(u)) + 160.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            val sq = if (sin(phase) >= 0.0) 0.32 else -0.32
            out[i] = clampShort((sin(phase) * 0.62 + sq) * env * 0.84)
        }
        return out
    }

    private fun genArcadeMine(): ShortArray {
        val n = samples(0.40f)
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / n
            val beep1 = if (t < 0.14) sin(2.0 * PI * 420.0 * t) * (1.0 - t / 0.14).pow(1.4) else 0.0
            val beep2 = if (t >= 0.14) sin(2.0 * PI * 640.0 * (t - 0.14)) * (1.0 - (t - 0.14) / 0.26).pow(1.6) else 0.0
            val sub = sin(2.0 * PI * 92.0 * t) * (1.0 - u).pow(2.2) * 0.45
            out[i] = clampShort((beep1 * 0.55 + beep2 * 0.55 + sub) * 0.90)
        }
        return out
    }

    private fun genArcadeRepair(): ShortArray {
        val n = samples(0.56f)
        val out = ShortArray(n)
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var s = 0.0
            for (idx in notes.indices) {
                val start = idx * 0.09
                if (t >= start) {
                    val lt = t - start
                    val e = min(1.0, lt / 0.012) * exp(-lt * 6.5)
                    s += sin(2.0 * PI * notes[idx] * lt) * e * 0.42 +
                        sin(2.0 * PI * notes[idx] * 2.0 * lt) * e * 0.12
                }
            }
            out[i] = clampShort(s * 0.95)
        }
        return out
    }

    private fun genArcadeSnowball(): ShortArray {
        val n = samples(0.45f)
        val out = ShortArray(n)
        var phase = 0.0
        var hp = 0.0
        var prev = 0.0
        val rng = Random(77)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.04) * (1.0 - u).pow(1.6)
            val noise = rng.nextDouble(-1.0, 1.0)
            hp = 0.88 * (hp + noise - prev)
            prev = noise
            val f = 1200.0 + sin(u * 26.0) * 280.0 - u * 450.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            out[i] = clampShort((hp * 0.45 + sin(phase) * 0.35) * env * 0.82)
        }
        return out
    }

    private fun genArcadePickup(): ShortArray {
        val n = samples(0.32f)
        val out = ShortArray(n)
        val notes = doubleArrayOf(659.25, 987.77, 1318.5)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var s = 0.0
            for (idx in notes.indices) {
                val start = idx * 0.055
                if (t >= start) {
                    val lt = t - start
                    val e = min(1.0, lt / 0.008) * exp(-lt * 11.0)
                    s += sin(2.0 * PI * notes[idx] * lt) * e * 0.44
                }
            }
            out[i] = clampShort(s * 0.92)
        }
        return out
    }

    private fun genArcadeExplosion(): ShortArray {
        val n = samples(0.75f)
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0.0
        val rng = Random(99)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.012) * (1.0 - u).pow(1.9)
            val f = 115.0 * (0.24.pow(u)) + 26.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            val nRaw = rng.nextDouble(-1.0, 1.0)
            lp += (nRaw - lp) * (0.30 * (1.0 - u * 0.72))
            val punch = sin(phase) * 0.85 + lp * 0.80
            out[i] = clampShort(tanh(punch * 1.45) * env * 0.95)
        }
        return out
    }

    // --- Arcade Punch Collision Pack ---

    private fun genArcadeCrashLight(): ShortArray {
        val n = samples(0.20f)
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0.0
        val rng = Random(41)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = (1.0 - u).pow(2.8)
            val f = 155.0 * (0.35.pow(u)) + 50.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * 0.18
            out[i] = clampShort((sin(phase) * 0.78 + lp * 0.35) * env * 0.90)
        }
        return out
    }

    private fun genArcadeCrashHeavy(): ShortArray {
        val n = samples(0.38f)
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0.0
        val rng = Random(53)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = min(1.0, u / 0.01) * (1.0 - u).pow(2.2)
            val f = 140.0 * (0.26.pow(u)) + 34.0
            phase += 2.0 * PI * f / SAMPLE_RATE
            lp += (rng.nextDouble(-1.0, 1.0) - lp) * (0.26 * (1.0 - u * 0.6))
            out[i] = clampShort(tanh((sin(phase) * 0.88 + lp * 0.58) * 1.4) * env * 0.95)
        }
        return out
    }

    private fun genArcadeScrape(): ShortArray {
        val n = samples(0.14f)
        val out = ShortArray(n)
        var bp = 0.0
        val rng = Random(67)
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val env = sin(u * PI)
            val raw = rng.nextDouble(-1.0, 1.0)
            bp += (raw - bp) * 0.14
            val rasp = sin(2.0 * PI * 320.0 * (i.toDouble() / SAMPLE_RATE)) * 0.25
            out[i] = clampShort((bp * 0.7 + rasp) * env * 0.55)
        }
        return out
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataSize = pcm.size * 2
        val header = ByteArray(44)
        fun putStr(off: Int, s: String) { for (i in s.indices) header[off + i] = s[i].code.toByte() }
        fun putInt(off: Int, v: Int) {
            header[off] = (v and 0xFF).toByte()
            header[off + 1] = ((v ushr 8) and 0xFF).toByte()
            header[off + 2] = ((v ushr 16) and 0xFF).toByte()
            header[off + 3] = ((v ushr 24) and 0xFF).toByte()
        }
        fun putShort(off: Int, v: Int) {
            header[off] = (v and 0xFF).toByte()
            header[off + 1] = ((v ushr 8) and 0xFF).toByte()
        }
        putStr(0, "RIFF")
        putInt(4, 36 + dataSize)
        putStr(8, "WAVE")
        putStr(12, "fmt ")
        putInt(16, 16)
        putShort(20, 1) // PCM
        putShort(22, 1) // Mono
        putInt(24, SAMPLE_RATE)
        putInt(28, SAMPLE_RATE * 2)
        putShort(32, 2)
        putShort(34, 16)
        putStr(36, "data")
        putInt(40, dataSize)

        val buf = ByteArray(dataSize)
        for (i in pcm.indices) {
            val s = pcm[i].toInt()
            buf[i * 2] = (s and 0xFF).toByte()
            buf[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
        }
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(buf)
        }
    }
}
