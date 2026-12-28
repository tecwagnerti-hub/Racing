package com.example.combatroad.game

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarCategoryId
import com.example.combatroad.model.CarSpec
import kotlin.math.abs

/**
 * Distinct real-world engine acoustic architectures so every car class & iconic model
 * has an immediately recognizable, authentic engine voice instead of one generic synth buzz.
 */
enum class EngineArchitecture {
    I4_ECONOMY,         // 1.0–1.4L Brazilian hatches/sedans (Uno, Corsa, Ka, Palio, Celta, Clio, etc.)
    BOXER_AIRCOOLED,    // VW Fusca, Brasília, Variant, Kombi (asymmetric flat-4 chug + fan whirr)
    BOXER_TURBO_RALLY,  // Subaru Impreza WRX STI (unequal-length rumble + loud turbo + BOV flutter)
    I4_TURBO_STREET,    // Gol GL/AP Turbo, Golf GTI, Astra, Toro, Saveiro Paredão
    I5_QUATTRO_TURBO,   // Audi TTS Quattro (distinct 5-cylinder turbo warble)
    V8_CLASSIC_MUSCLE,  // Charger '70, Mustang '60, Camaro '69, Impala '64, Rat Rod '32 (deep cam lope)
    V8_TRUCK_SUV,       // Wrangler, Raptor, Range Rover SVR, Ranger Polícia (heavy torque rumble)
    I6_JDM_TWIN_TURBO,  // Nissan Skyline GT-R R34 (smooth silky RB26 howl + twin-turbo spool)
    V6_EXECUTIVE,       // Chevrolet Omega CD V6 (deep, silky longitudinal V6 torque growl)
    V6_VTEC_HIGH_REV,   // Honda NSX (silky mid-RPM switching to sharp cam-lobe high-RPM scream)
    V8_EXOTIC_EURO,     // RS6 GT, Ferrari F40, Ford GT, Koenigsegg Agera R (muscular Euro V8)
    V8_FLATPLANE_DTM,   // BMW M3 E46 GTR, McLaren Senna (flat-plane race V8 + straight-cut gear whine)
    FLAT6_GT3,          // Porsche 911 GT3 RS (metallic high-RPM boxer-6 mechanical wail)
    V12_EXOTIC_SCREAM,  // Lamborghini Veneno, Aston Martin Valkyrie AMR (soaring F1-like V12)
    HYBRID_LMP1,        // Porsche 919 Hybrid (tight endurance V4 turbo + ERS inverter whine)
    EV_HYPERCAR         // Rimac Nevera EV (zero combustion — futuristic quad-motor electric chord)
}

/** Secondary acoustic body loop layered under/with the recorded engine sample for real character & power. */
enum class EngineLayerKind {
    NONE,
    I4_STREET,
    BOXER_CHUG,
    V8_RUMBLE,
    HIGH_REV_HOWL,
    EV_HARMONIC
}

data class EngineSoundProfile(
    val arch: EngineArchitecture,
    val idleHz: Float,
    val maxHz: Float,
    val subWeight: Float,
    val fundamentalWeight: Float,
    val harm2Weight: Float,
    val harm3Weight: Float,
    val harm4Weight: Float,
    val noiseGrit: Float,
    val driveAmount: Float,
    val baseCutoffHz: Float,
    val maxCutoffHz: Float,
    val exhaustResonance: Float,
    val exhaustFormantHz: Float,
    val lopeFreqHz: Float,        // Idle cam chop (strong on V8 muscle & boxer)
    val lopeDepth: Float,
    val turboWhistleGain: Float,  // Audible spool/whine above mid RPM
    val turboPitchMult: Float,
    val hasBovFlutter: Boolean,   // Classic turbo "stututu" blow-off on gear shift & lift-off
    val hasVtecCamSwitch: Boolean,
    val isElectric: Boolean,
    val crackleOnShift: Boolean,
    val pitchJitter: Float = 1f,  // Subtle per-model tuning offset
    // Power-scaled real-racing acoustic parameters
    val powerNorm: Float = 0.5f,          // 0.0 (50hp popular) .. 1.0 (1900hp hypercar)
    val layerKind: EngineLayerKind = EngineLayerKind.I4_STREET,
    val layerGain: Float = 0.35f,         // How strong the sub/harmonic body layer is
    val exhaustPopGain: Float = 0.25f,    // Backfire / overrun crackle intensity
    val shiftBarkGain: Float = 0.25f,     // Upshift snap / downshift rev-match bark
    val brakeSquealChar: Float = 0.65f,   // Pitch/bite character of brakes (carbon vs steel)
    val windRushGain: Float = 0.35f,      // High-speed aero presence
    val hasSupercharger: Boolean = false
)

object EngineSoundProfiles {

    fun forCar(spec: CarSpec?): EngineSoundProfile {
        if (spec == null) return forArchitecture(EngineArchitecture.I4_TURBO_STREET, 1f, 0.50f)
        val id = spec.id.substringBefore("_rival_").lowercase()
        val arch = when {
            id.contains("solaris") || id.contains("nevera") || spec.bodyStyle == CarBodyStyle.FUTURE ->
                EngineArchitecture.EV_HYPERCAR
            id.contains("hyperion") || id.contains("919") || spec.bodyStyle == CarBodyStyle.HYPER ->
                EngineArchitecture.HYBRID_LMP1
            id.contains("mirage") || id.contains("senna") || id.contains("trovao-dtm") ||
                spec.bodyStyle == CarBodyStyle.OPENWHEEL || spec.bodyStyle == CarBodyStyle.TOURING ->
                EngineArchitecture.V8_FLATPLANE_DTM
            id.contains("spectre") || id.contains("veneno") || id.contains("valkyrie-gtr") ||
                id.contains("outrun") || id.contains("testarossa") ||
                spec.bodyStyle == CarBodyStyle.WINGCAR || spec.bodyStyle == CarBodyStyle.TRACKCAR ||
                spec.bodyStyle == CarBodyStyle.TESTAROSSA_SPIDER ->
                EngineArchitecture.V12_EXOTIC_SCREAM
            id.contains("veloce-gt") || id.contains("911") || spec.bodyStyle == CarBodyStyle.GT ->
                EngineArchitecture.FLAT6_GT3
            id.contains("ford-gt") || id.contains("agera") || id.contains("monza-twin") || id.contains("f40") ||
                id.contains("rs6") || id.contains("valkyrie-wagon") ||
                spec.bodyStyle == CarBodyStyle.FORDGT || spec.bodyStyle == CarBodyStyle.AGERAR ||
                spec.bodyStyle == CarBodyStyle.SPORT || spec.bodyStyle == CarBodyStyle.WAGON ->
                EngineArchitecture.V8_EXOTIC_EURO
            id.contains("audi-tts") || spec.bodyStyle == CarBodyStyle.AUDITTS ->
                EngineArchitecture.I5_QUATTRO_TURBO
            id.contains("omega") || spec.bodyStyle == CarBodyStyle.OMEGA_V6 ->
                EngineArchitecture.V6_EXECUTIVE
            id.contains("nsx") || spec.bodyStyle == CarBodyStyle.NSX ->
                EngineArchitecture.V6_VTEC_HIGH_REV
            id.contains("sakura") || id.contains("skyline") || spec.bodyStyle == CarBodyStyle.DRIFT ->
                EngineArchitecture.I6_JDM_TWIN_TURBO
            id.contains("duna") || id.contains("impreza") || spec.bodyStyle == CarBodyStyle.RALLY ->
                EngineArchitecture.BOXER_TURBO_RALLY
            id.contains("titan-v8") || id.contains("charger") || id.contains("mustang") ||
                id.contains("camaro") || id.contains("rusty-rat") || id.contains("kuroi-low") ||
                id.contains("impala") || spec.bodyStyle == CarBodyStyle.MUSCLE ||
                spec.bodyStyle == CarBodyStyle.MUSTANG60 || spec.bodyStyle == CarBodyStyle.CAMARORAT ||
                spec.bodyStyle == CarBodyStyle.RAT || spec.bodyStyle == CarBodyStyle.LOWRIDER ->
                EngineArchitecture.V8_CLASSIC_MUSCLE
            id.contains("brutus") || id.contains("ranger") || id.contains("atlas") || id.contains("police") ||
                spec.bodyStyle == CarBodyStyle.OFFROAD || spec.bodyStyle == CarBodyStyle.PICKUP ||
                spec.bodyStyle == CarBodyStyle.SUV || spec.bodyStyle == CarBodyStyle.RANGER_POLICE ->
                EngineArchitecture.V8_TRUCK_SUV
            id.contains("fusca") || id.contains("kombi") || id.contains("brasilia") || id.contains("variant") ||
                spec.bodyStyle == CarBodyStyle.BEETLE || spec.bodyStyle == CarBodyStyle.KOMBI ||
                spec.bodyStyle == CarBodyStyle.BRASILIA || spec.bodyStyle == CarBodyStyle.VARIANT ->
                EngineArchitecture.BOXER_AIRCOOLED
            id.contains("gol-gl") || id.contains("golf") || id.contains("vortex") ||
                id.contains("astra") || id.contains("toro") || id.contains("saveiro") || id.contains("crossfox") ||
                id.contains("celta-tunado") || id.contains("gol-99") || id.contains("bmw-m3-e30") ||
                spec.bodyStyle == CarBodyStyle.GOLGL ||
                spec.bodyStyle == CarBodyStyle.POPULAR || spec.bodyStyle == CarBodyStyle.ASTRA20 ||
                spec.bodyStyle == CarBodyStyle.ASTRAGT || spec.bodyStyle == CarBodyStyle.TORO ||
                spec.bodyStyle == CarBodyStyle.SAVEIRO_PAREDAO || spec.bodyStyle == CarBodyStyle.CROSSFOX ||
                spec.bodyStyle == CarBodyStyle.GOL99 || spec.bodyStyle == CarBodyStyle.BMWE30 ->
                EngineArchitecture.I4_TURBO_STREET
            else -> EngineArchitecture.I4_ECONOMY
        }

        // Real power normalization from stats + torque multiplier + category floor/ceiling
        val compositeStats = (spec.stats.speed * 0.46f + spec.stats.acceleration * 0.54f)
        val catBias = when (spec.category) {
            CarCategoryId.D, CarCategoryId.BRAZUKA -> -0.04f
            CarCategoryId.C -> 0.02f
            CarCategoryId.B -> 0.06f
            CarCategoryId.A -> 0.12f
        }
        val torqueBias = ((spec.engineTorqueMult - 1f) * 0.35f).coerceIn(-0.08f, 0.22f)
        val powerNorm = (((compositeStats - 44f) / 52f) + catBias + torqueBias).coerceIn(0f, 1f)

        // Subtle deterministic displacement/exhaust tuning difference per exact car ID
        val hash = abs(id.hashCode() % 100) / 100f
        val jitter = 0.94f + hash * 0.13f
        return forArchitecture(arch, jitter, powerNorm)
    }

    private fun forArchitecture(
        arch: EngineArchitecture,
        jitter: Float,
        powerNorm: Float
    ): EngineSoundProfile {
        val p = powerNorm.coerceIn(0f, 1f)
        return when (arch) {
            EngineArchitecture.I4_ECONOMY -> EngineSoundProfile(
                arch = arch, idleHz = 30f * jitter, maxHz = 128f * jitter,
                subWeight = 0.34f, fundamentalWeight = 0.62f, harm2Weight = 0.34f,
                harm3Weight = 0.14f, harm4Weight = 0.08f, noiseGrit = 0.18f,
                driveAmount = 1.35f, baseCutoffHz = 280f, maxCutoffHz = 1350f,
                exhaustResonance = 1.2f, exhaustFormantHz = 420f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0f, turboPitchMult = 1f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = false, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.05f + p * 0.10f,
                shiftBarkGain = 0.14f + p * 0.12f,
                brakeSquealChar = 0.92f,
                windRushGain = 0.12f + p * 0.08f
            )
            EngineArchitecture.BOXER_AIRCOOLED -> EngineSoundProfile(
                arch = arch, idleHz = 24f * jitter, maxHz = 104f * jitter,
                subWeight = 0.48f, fundamentalWeight = 0.56f, harm2Weight = 0.22f,
                harm3Weight = 0.32f, harm4Weight = 0.12f, noiseGrit = 0.28f,
                driveAmount = 1.55f, baseCutoffHz = 240f, maxCutoffHz = 1150f,
                exhaustResonance = 1.7f, exhaustFormantHz = 360f * jitter,
                lopeFreqHz = 11.5f, lopeDepth = 0.34f,
                turboWhistleGain = 0.03f, turboPitchMult = 11.5f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = false, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.BOXER_CHUG,
                layerGain = 0.16f,
                exhaustPopGain = 0.10f + p * 0.10f,
                shiftBarkGain = 0.18f + p * 0.10f,
                brakeSquealChar = 0.86f,
                windRushGain = 0.12f + p * 0.08f
            )
            EngineArchitecture.BOXER_TURBO_RALLY -> EngineSoundProfile(
                arch = arch, idleHz = 28f * jitter, maxHz = 148f * jitter,
                subWeight = 0.68f, fundamentalWeight = 0.54f, harm2Weight = 0.28f,
                harm3Weight = 0.38f, harm4Weight = 0.18f, noiseGrit = 0.24f,
                driveAmount = 1.85f, baseCutoffHz = 260f, maxCutoffHz = 1750f,
                exhaustResonance = 1.9f, exhaustFormantHz = 390f * jitter,
                lopeFreqHz = 14.0f, lopeDepth = 0.42f,
                turboWhistleGain = 0.11f, turboPitchMult = 13.5f,
                hasBovFlutter = true, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.42f + p * 0.18f,
                shiftBarkGain = 0.38f + p * 0.14f,
                brakeSquealChar = 1.08f,
                windRushGain = 0.16f + p * 0.10f
            )
            EngineArchitecture.I4_TURBO_STREET -> EngineSoundProfile(
                arch = arch, idleHz = 32f * jitter, maxHz = 158f * jitter,
                subWeight = 0.44f, fundamentalWeight = 0.58f, harm2Weight = 0.38f,
                harm3Weight = 0.22f, harm4Weight = 0.14f, noiseGrit = 0.20f,
                driveAmount = 1.70f, baseCutoffHz = 310f, maxCutoffHz = 1880f,
                exhaustResonance = 1.55f, exhaustFormantHz = 490f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0.08f + p * 0.06f, turboPitchMult = 12.2f,
                hasBovFlutter = true, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.24f + p * 0.16f,
                shiftBarkGain = 0.28f + p * 0.14f,
                brakeSquealChar = 1.00f,
                windRushGain = 0.14f + p * 0.08f
            )
            EngineArchitecture.I5_QUATTRO_TURBO -> EngineSoundProfile(
                arch = arch, idleHz = 34f * jitter, maxHz = 178f * jitter,
                subWeight = 0.46f, fundamentalWeight = 0.60f, harm2Weight = 0.36f,
                harm3Weight = 0.44f, harm4Weight = 0.22f, noiseGrit = 0.18f,
                driveAmount = 1.76f, baseCutoffHz = 340f, maxCutoffHz = 2250f,
                exhaustResonance = 1.85f, exhaustFormantHz = 560f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0.10f, turboPitchMult = 13.0f,
                hasBovFlutter = true, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.38f,
                shiftBarkGain = 0.36f,
                brakeSquealChar = 1.08f,
                windRushGain = 0.16f + p * 0.08f
            )
            EngineArchitecture.V8_CLASSIC_MUSCLE -> EngineSoundProfile(
                arch = arch, idleHz = 22f * jitter, maxHz = 132f * jitter,
                subWeight = 0.78f, fundamentalWeight = 0.68f, harm2Weight = 0.42f,
                harm3Weight = 0.20f, harm4Weight = 0.24f, noiseGrit = 0.32f,
                driveAmount = 2.25f, baseCutoffHz = 220f, maxCutoffHz = 1480f,
                exhaustResonance = 1.85f, exhaustFormantHz = 295f * jitter,
                lopeFreqHz = 7.4f, lopeDepth = 0.52f,
                turboWhistleGain = 0.06f + p * 0.05f, turboPitchMult = 8.4f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.V8_RUMBLE,
                layerGain = 0.14f,
                exhaustPopGain = 0.32f + p * 0.16f,
                shiftBarkGain = 0.34f + p * 0.12f,
                brakeSquealChar = 0.88f,
                windRushGain = 0.14f + p * 0.08f,
                hasSupercharger = true
            )
            EngineArchitecture.V8_TRUCK_SUV -> EngineSoundProfile(
                arch = arch, idleHz = 25f * jitter, maxHz = 122f * jitter,
                subWeight = 0.74f, fundamentalWeight = 0.62f, harm2Weight = 0.32f,
                harm3Weight = 0.18f, harm4Weight = 0.14f, noiseGrit = 0.28f,
                driveAmount = 1.90f, baseCutoffHz = 210f, maxCutoffHz = 1280f,
                exhaustResonance = 1.5f, exhaustFormantHz = 270f * jitter,
                lopeFreqHz = 6.2f, lopeDepth = 0.28f,
                turboWhistleGain = 0.05f, turboPitchMult = 10.5f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = false, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.18f,
                shiftBarkGain = 0.26f,
                brakeSquealChar = 0.82f,
                windRushGain = 0.14f + p * 0.08f
            )
            EngineArchitecture.I6_JDM_TWIN_TURBO -> EngineSoundProfile(
                arch = arch, idleHz = 36f * jitter, maxHz = 196f * jitter,
                subWeight = 0.42f, fundamentalWeight = 0.58f, harm2Weight = 0.26f,
                harm3Weight = 0.48f, harm4Weight = 0.24f, noiseGrit = 0.16f,
                driveAmount = 1.85f, baseCutoffHz = 360f, maxCutoffHz = 2450f,
                exhaustResonance = 1.75f, exhaustFormantHz = 620f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0.13f, turboPitchMult = 14.5f,
                hasBovFlutter = true, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.36f,
                shiftBarkGain = 0.38f,
                brakeSquealChar = 1.12f,
                windRushGain = 0.18f + p * 0.08f
            )
            EngineArchitecture.V6_EXECUTIVE -> EngineSoundProfile(
                arch = arch, idleHz = 33f * jitter, maxHz = 186f * jitter,
                subWeight = 0.44f, fundamentalWeight = 0.62f, harm2Weight = 0.42f,
                harm3Weight = 0.36f, harm4Weight = 0.18f, noiseGrit = 0.16f,
                driveAmount = 1.72f, baseCutoffHz = 310f, maxCutoffHz = 2150f,
                exhaustResonance = 1.75f, exhaustFormantHz = 510f * jitter,
                lopeFreqHz = 7.5f, lopeDepth = 0.12f,
                turboWhistleGain = 0f, turboPitchMult = 1f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.V8_RUMBLE,
                layerGain = 0.24f,
                exhaustPopGain = 0.24f,
                shiftBarkGain = 0.32f,
                brakeSquealChar = 0.96f,
                windRushGain = 0.16f + p * 0.08f
            )
            EngineArchitecture.V6_VTEC_HIGH_REV -> EngineSoundProfile(
                arch = arch, idleHz = 38f * jitter, maxHz = 215f * jitter,
                subWeight = 0.32f, fundamentalWeight = 0.56f, harm2Weight = 0.34f,
                harm3Weight = 0.44f, harm4Weight = 0.26f, noiseGrit = 0.13f,
                driveAmount = 1.65f, baseCutoffHz = 340f, maxCutoffHz = 2650f,
                exhaustResonance = 1.65f, exhaustFormantHz = 680f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0f, turboPitchMult = 1f,
                hasBovFlutter = false, hasVtecCamSwitch = true, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.30f,
                shiftBarkGain = 0.38f,
                brakeSquealChar = 1.16f,
                windRushGain = 0.18f + p * 0.08f
            )
            EngineArchitecture.V8_EXOTIC_EURO -> EngineSoundProfile(
                arch = arch, idleHz = 38f * jitter, maxHz = 218f * jitter,
                subWeight = 0.52f, fundamentalWeight = 0.62f, harm2Weight = 0.46f,
                harm3Weight = 0.32f, harm4Weight = 0.34f, noiseGrit = 0.22f,
                driveAmount = 2.05f, baseCutoffHz = 340f, maxCutoffHz = 2580f,
                exhaustResonance = 1.9f, exhaustFormantHz = 560f * jitter,
                lopeFreqHz = 9.5f, lopeDepth = 0.16f,
                turboWhistleGain = 0.09f, turboPitchMult = 13.0f,
                hasBovFlutter = true, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.40f,
                shiftBarkGain = 0.42f,
                brakeSquealChar = 1.18f,
                windRushGain = 0.18f + p * 0.10f
            )
            EngineArchitecture.V8_FLATPLANE_DTM -> EngineSoundProfile(
                arch = arch, idleHz = 42f * jitter, maxHz = 240f * jitter,
                subWeight = 0.40f, fundamentalWeight = 0.58f, harm2Weight = 0.44f,
                harm3Weight = 0.42f, harm4Weight = 0.34f, noiseGrit = 0.20f,
                driveAmount = 2.00f, baseCutoffHz = 410f, maxCutoffHz = 2900f,
                exhaustResonance = 2.1f, exhaustFormantHz = 760f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0.05f, turboPitchMult = 11.5f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.44f,
                shiftBarkGain = 0.48f,
                brakeSquealChar = 1.28f,
                windRushGain = 0.20f + p * 0.08f
            )
            EngineArchitecture.FLAT6_GT3 -> EngineSoundProfile(
                arch = arch, idleHz = 40f * jitter, maxHz = 232f * jitter,
                subWeight = 0.36f, fundamentalWeight = 0.58f, harm2Weight = 0.26f,
                harm3Weight = 0.52f, harm4Weight = 0.32f, noiseGrit = 0.18f,
                driveAmount = 1.92f, baseCutoffHz = 390f, maxCutoffHz = 2850f,
                exhaustResonance = 2.15f, exhaustFormantHz = 740f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0f, turboPitchMult = 12f,
                hasBovFlutter = false, hasVtecCamSwitch = true, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.42f,
                shiftBarkGain = 0.46f,
                brakeSquealChar = 1.24f,
                windRushGain = 0.18f + p * 0.10f
            )
            EngineArchitecture.V12_EXOTIC_SCREAM -> EngineSoundProfile(
                arch = arch, idleHz = 52f * jitter, maxHz = 298f * jitter,
                subWeight = 0.28f, fundamentalWeight = 0.56f, harm2Weight = 0.44f,
                harm3Weight = 0.48f, harm4Weight = 0.42f, noiseGrit = 0.14f,
                driveAmount = 2.10f, baseCutoffHz = 480f, maxCutoffHz = 3400f,
                exhaustResonance = 2.25f, exhaustFormantHz = 940f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0f, turboPitchMult = 6.5f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.46f,
                shiftBarkGain = 0.48f,
                brakeSquealChar = 1.30f,
                windRushGain = 0.20f + p * 0.10f
            )
            EngineArchitecture.HYBRID_LMP1 -> EngineSoundProfile(
                arch = arch, idleHz = 44f * jitter, maxHz = 248f * jitter,
                subWeight = 0.38f, fundamentalWeight = 0.54f, harm2Weight = 0.38f,
                harm3Weight = 0.34f, harm4Weight = 0.28f, noiseGrit = 0.18f,
                driveAmount = 1.80f, baseCutoffHz = 410f, maxCutoffHz = 2900f,
                exhaustResonance = 1.85f, exhaustFormantHz = 690f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0.12f, turboPitchMult = 9.2f,
                hasBovFlutter = true, hasVtecCamSwitch = false, isElectric = false,
                crackleOnShift = true, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0.40f,
                shiftBarkGain = 0.44f,
                brakeSquealChar = 1.34f,
                windRushGain = 0.20f + p * 0.10f
            )
            EngineArchitecture.EV_HYPERCAR -> EngineSoundProfile(
                arch = arch, idleHz = 110f * jitter, maxHz = 760f * jitter,
                subWeight = 0.12f, fundamentalWeight = 0.38f, harm2Weight = 0.28f,
                harm3Weight = 0.16f, harm4Weight = 0.10f, noiseGrit = 0.12f,
                driveAmount = 1.0f, baseCutoffHz = 600f, maxCutoffHz = 3200f,
                exhaustResonance = 1.1f, exhaustFormantHz = 1200f * jitter,
                lopeFreqHz = 0f, lopeDepth = 0f,
                turboWhistleGain = 0.10f, turboPitchMult = 2.0f,
                hasBovFlutter = false, hasVtecCamSwitch = false, isElectric = true,
                crackleOnShift = false, pitchJitter = jitter,
                powerNorm = p, layerKind = EngineLayerKind.NONE,
                layerGain = 0f,
                exhaustPopGain = 0f,
                shiftBarkGain = 0f,
                brakeSquealChar = 1.22f,
                windRushGain = 0.20f + p * 0.10f
            )
        }
    }
}
