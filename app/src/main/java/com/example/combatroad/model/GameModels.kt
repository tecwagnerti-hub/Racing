package com.example.combatroad.model

import androidx.compose.runtime.Immutable

enum class CarCategoryId(
    val id: String,
    val title: String,
    val subtitle: String,
    val speedTierKmh: Int,
    val accentHex: Int
) {
    D(
        "D",
        "Classe D · Rua & Populares",
        "Clássicos populares, compactos de rua, hatches GSi/GTI e picape leve.",
        218,
        0xFF06B6D4.toInt()
    ),
    C(
        "C",
        "Classe C · Muscle, Rat & 4x4",
        "Muscle V8, hot rods, sleepers turbo, esportivos retrô e utilitários 4x4.",
        268,
        0xFFF59E0B.toInt()
    ),
    B(
        "B",
        "Classe B · GT, Rally & JDM",
        "Ícones de rali WRC, turismo DTM, cupês JDM, peruas V8 biturbo e superesportivos.",
        325,
        0xFFEF4444.toInt()
    ),
    A(
        "A",
        "Classe A · Hyper & Protótipos",
        "Protótipos Le Mans, monopostos de Fórmula e hipercarros de recorde.",
        445,
        0xFFA855F7.toInt()
    ),
    BRAZUKA(
        "Brazuka",
        "Brazuka · Racha de Rua (até 2.0)",
        "Clássicos brasileiros de 1980 a 2005 (1.0 a 1.8) e Saveiro Paredão.",
        204,
        0xFF10B981.toInt()
    );

    companion object {
        fun fromId(id: String): CarCategoryId = entries.firstOrNull { it.id == id } ?: D
    }
}

enum class CarBodyStyle {
    POPULAR, RAT, LOWRIDER, UNO, BEETLE, MUSCLE, PICKUP, SUV, WAGON, OFFROAD,
    GT, RALLY, SPORT, DRIFT, TOURING, HYPER, OPENWHEEL, FUTURE, TRACKCAR, WINGCAR,
    FORDGT, BMWE30, CAMARORAT, MUSTANG60, ASTRAGT, AGERAR, AUDITTS, ASTRA20, CROSSFOX,
    TORO, NSX, KOMBI, GOL99, GOLGL, BRASILIA, VARIANT, CHEVETTE, FIAT147, CORCEL,
    VOYAGE, ELBA, KA_BARATINHA, HATCH_BR, SEDAN_BR, GOL_QUADRADO_BR, CORSA_WIND,
    PALIO_BR, FIESTA_CHORAO, CLIO_BR, PEUGEOT_206, CELTA_BR, PUNTO_BR, PREMIO_BR,
    SAVEIRO_PAREDAO, RANGER_POLICE, OMEGA_V6, TESTAROSSA_SPIDER
}

enum class DifficultyLevel(val id: String, val label: String) {
    AMADOR("amador", "Fácil"),
    PRO("pro", "Médio"),
    LENDA("lenda", "Difícil");

    companion object {
        fun fromId(id: String): DifficultyLevel = entries.firstOrNull { it.id == id } ?: PRO
    }
}

enum class WeatherType(val id: String, val label: String, val shortLabel: String) {
    CLEAR("clear", "Céu Limpo", "Limpo"),
    RAIN("rain", "Chuva Intensa", "Chuva"),
    STORM("storm", "Tempestade", "Tempestade"),
    SNOW("snow", "Nevasca", "Neve"),
    SANDSTORM("sandstorm", "Tempestade de Areia", "Areia"),
    FOG("fog", "Neblina Densa", "Neblina"),
    NIGHT("night", "Noite Estrelada", "Noite");

    companion object {
        fun fromId(id: String): WeatherType = entries.firstOrNull { it.id == id } ?: CLEAR
    }
}

enum class RaceMode(val id: String) {
    QUICK("quick"),
    STREET("street"),
    CAREER("career"),
    TOURNAMENT("tournament"),
    SPLIT("split"),
    LAN("lan")
}

enum class MenuStep {
    LOADING,
    RACE_LOADING,
    TAP_TO_START,
    TITLE,
    HUB,
    STEP_CAR,
    STEP_TRACK,
    SPLIT_SETUP,
    SPLIT_CAR_SELECT,
    LAN_LOBBY,
    RECORDS,
    OPTIONS,
    STORE,
    CLOUD,
    QUICK_RANDOM
}

data class QuickRacePreview(
    val car: CarSpec,
    val paletteId: String?,
    val track: TrackSpec,
    val laps: Int,
    val weather: WeatherType,
    val difficulty: DifficultyLevel,
    val modeTitle: String,
    val modeSubtitle: String,
    val trafficEnabled: Boolean,
    val policeEnabled: Boolean,
    val animalsEnabled: Boolean
)

enum class GamePhase {
    TITLE,
    PLAYING,
    FINISHING,
    PAUSED,
    GAMEOVER
}

enum class CameraMode(val id: String, val label: String) {
    BLUR_CLOSE("blur_close", "Câmera Próxima"),
    BLUR_FAR("blur_far", "Câmera Aberta"),
    BUMPER("bumper", "Capô / Para-choque");

    fun next(): CameraMode = when (this) {
        BLUR_CLOSE -> BLUR_FAR
        BLUR_FAR -> BUMPER
        BUMPER -> BLUR_CLOSE
    }
}

enum class PowerUpType(val id: String) {
    NITRO("nitro"),
    SHUNT("shunt"),
    BARGE("barge"),
    SHIELD("shield"),
    BOLT("bolt"),
    MINE("mine"),
    REPAIR("repair"),
    SNOWBALL("snowball");

    companion object {
        val ALL_STANDARD = listOf(NITRO, SHUNT, BARGE, SHIELD, BOLT, MINE, REPAIR, SNOWBALL)
    }
}

enum class SurfaceType { ASPHALT, CURB, SHOULDER }

enum class TouchControlMode(val id: String, val label: String, val subtitle: String = "") {
    TOUCH("touch", "Toque na Tela", "Botões laterais e painel de power-up à direita"),
    JOYSTICK("joystick", "Analógico Virtual", "Alavanca virtual à esquerda e botões completos à direita"),
    TILT("tilt", "Sensor de Movimento", "Incline o celular para virar com botões configuráveis");

    fun next(): TouchControlMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromId(id: String): TouchControlMode = entries.firstOrNull { it.id == id } ?: TOUCH
    }
}

enum class ControlsSideLayout(val id: String, val label: String) {
    SPLIT("split", "Dividido"),
    RIGHT("right", "Direita"),
    LEFT("left", "Esquerda");

    fun next(): ControlsSideLayout {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromId(id: String): ControlsSideLayout = entries.firstOrNull { it.id == id } ?: SPLIT
    }
}

@Immutable
data class ControlSettings(
    val touchMode: TouchControlMode = TouchControlMode.TOUCH,
    val autoAccelerate: Boolean = true,
    val rearviewEnabled: Boolean = true,
    val tiltSensitivity: Float = 1.15f,
    val tiltDeadzone: Float = 0.05f,
    val tiltInvert: Boolean = false,
    val showPowerUpControls: Boolean = true,
    val showBrakeControl: Boolean = true,
    val showDriftControl: Boolean = true,
    val tiltLayout: ControlsSideLayout = ControlsSideLayout.SPLIT
)

enum class MenuMusicTrack(val key: String, val label: String, val subtitle: String) {
    MARIOISH("project2-marioish", "Project 2 (Menu)", "Arcade · OpenGameArt"),
    FUNKED_UP("funked-up", "Funked Up", "Groove arcade · OpenGameArt"),
    MIDNIGHT_DRIVE("menu", "Midnight Drive", "Pro Sensory · Clássica"),
    MIDNIGHT_CRUISER("midnight-cruiser", "Midnight Cruiser", "Synthwave costeira"),
    CYBERPUNK_MOONLIGHT("cyberpunk-moonlight", "Cyberpunk Moonlight", "Eletrônica noturna"),
    WINNING_RACE("winning-race", "Winning the Race", "Alta energia GP"),
    NIGHT_PROWLER("night-prowler", "Night Prowler", "Urbana e sombria"),
    FINAL_HOUR("final-hour", "Final Hour", "Ritmo acelerado"),
    OFF("off", "Silenciosa", "Sem música no menu");

    companion object {
        fun fromKey(key: String): MenuMusicTrack = entries.firstOrNull { it.key == key } ?: MARIOISH
    }
}

enum class PowerUpSfxPack(val id: String, val label: String, val subtitle: String) {
    USER_WAV("user", "Seus Efeitos", "Sons enviados (.wav) · Padrão"),
    CINEMA("cinema", "Cinema", "Samples originais de estúdio"),
    ARCADE_NEON("arcade", "Arcade Neon", "Futurista sintetizado estilo Blur"),
    HEAVY("heavy", "Pesado", "Graves encorpados e potentes"),
    SOFT("soft", "Suave", "Curto, limpo e discreto"),
    OFF("off", "Off", "Silenciar sons de power-ups");

    fun next(): PowerUpSfxPack {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromId(id: String): PowerUpSfxPack = entries.firstOrNull { it.id == id } ?: USER_WAV
    }
}

enum class CollisionSfxPack(val id: String, val label: String, val subtitle: String) {
    CINEMA("cinema", "Metálico", "Batida original com vidro"),
    MUFFLED("muffled", "Grave Seco", "Impacto abafado sem vidro"),
    ARCADE("arcade", "Arcade", "Pancada curta e direta"),
    SOFT("soft", "Leve", "Batidas e raspões discretos"),
    OFF("off", "Off", "Silenciar sons de colisão");

    fun next(): CollisionSfxPack {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromId(id: String): CollisionSfxPack = entries.firstOrNull { it.id == id } ?: CINEMA
    }
}

data class AudioSettings(
    val menuMusic: MenuMusicTrack = MenuMusicTrack.MARIOISH,
    val powerUpSfxPack: PowerUpSfxPack = PowerUpSfxPack.USER_WAV,
    val collisionSfxPack: CollisionSfxPack = CollisionSfxPack.CINEMA,
    val musicVolume: Float = 0.88f,
    val sfxVolume: Float = 0.96f,
    val musicMuted: Boolean = false,
    val sfxMuted: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val vibrationStrength: Float = 1.0f
)

enum class AntiAliasingMode(val id: String, val label: String, val msaaSamples: Int, val usesFxaa: Boolean) {
    OFF("off", "Off", 0, false),
    FXAA("fxaa", "FXAA", 0, true),
    MSAA_2X("msaa2", "2x", 2, false),
    MSAA_4X("msaa4", "4x", 4, false);

    companion object {
        fun fromId(id: String): AntiAliasingMode = entries.firstOrNull { it.id == id } ?: FXAA
    }
}

enum class GraphicsQuality(
    val id: String,
    val label: String,
    val subtitle: String,
    val resolutionScale: Float,
    val defaultAa: AntiAliasingMode,
    val drawDistScale: Float,
    val mirrorWidth: Int,
    val mirrorHeight: Int,
    val mirrorInterval: Int,
    val maxTunnelLights: Int,
    val maxWeatherFlakes: Int,
    val maxParticles: Int,
    val maxSmoke: Int,
    val maxSkids: Int,
    val anisotropyCap: Float,
    val trilinearMips: Boolean,
    val detailedLighting: Boolean,
    val aiGroundGlows: Boolean,
    val shadowMapSize: Int = 0
) {
    LOW(
        id = "low",
        label = "Leve",
        subtitle = "Celulares antigos · máximo FPS",
        resolutionScale = 0.68f,
        defaultAa = AntiAliasingMode.OFF,
        drawDistScale = 0.58f,
        mirrorWidth = 256,
        mirrorHeight = 80,
        mirrorInterval = 2,
        maxTunnelLights = 2,
        maxWeatherFlakes = 75,
        maxParticles = 120,
        maxSmoke = 75,
        maxSkids = 120,
        anisotropyCap = 1f,
        trilinearMips = false,
        detailedLighting = false,
        aiGroundGlows = false,
        shadowMapSize = 0
    ),
    MEDIUM(
        id = "medium",
        label = "Médio",
        subtitle = "Equilibrado com FXAA",
        resolutionScale = 0.85f,
        defaultAa = AntiAliasingMode.FXAA,
        drawDistScale = 0.80f,
        mirrorWidth = 384,
        mirrorHeight = 120,
        mirrorInterval = 2,
        maxTunnelLights = 3,
        maxWeatherFlakes = 120,
        maxParticles = 180,
        maxSmoke = 110,
        maxSkids = 180,
        anisotropyCap = 2f,
        trilinearMips = true,
        detailedLighting = true,
        aiGroundGlows = true,
        shadowMapSize = 512
    ),
    HIGH(
        id = "high",
        label = "Alto",
        subtitle = "Nativo + FXAA nítido",
        resolutionScale = 1.0f,
        defaultAa = AntiAliasingMode.FXAA,
        drawDistScale = 1.0f,
        mirrorWidth = 448,
        mirrorHeight = 140,
        mirrorInterval = 2,
        maxTunnelLights = 4,
        maxWeatherFlakes = 180,
        maxParticles = 260,
        maxSmoke = 160,
        maxSkids = 260,
        anisotropyCap = 4f,
        trilinearMips = true,
        detailedLighting = true,
        aiGroundGlows = true,
        shadowMapSize = 512
    ),
    ULTRA(
        id = "ultra",
        label = "Ultra",
        subtitle = "4x MSAA + alcance máximo",
        resolutionScale = 1.0f,
        defaultAa = AntiAliasingMode.MSAA_4X,
        drawDistScale = 1.20f,
        mirrorWidth = 512,
        mirrorHeight = 160,
        mirrorInterval = 2,
        maxTunnelLights = 6,
        maxWeatherFlakes = 240,
        maxParticles = 340,
        maxSmoke = 220,
        maxSkids = 340,
        anisotropyCap = 8f,
        trilinearMips = true,
        detailedLighting = true,
        aiGroundGlows = true,
        shadowMapSize = 1024
    );

    companion object {
        fun fromId(id: String): GraphicsQuality = entries.firstOrNull { it.id == id } ?: HIGH
    }
}

@Immutable
data class GraphicsSettings(
    val quality: GraphicsQuality = GraphicsQuality.HIGH,
    val antiAliasing: AntiAliasingMode = AntiAliasingMode.FXAA,
    val showFps: Boolean = false,
    val portraitMode: Boolean = false
)


enum class SplitScreenSubMode(val id: String, val label: String, val subtitle: String) {
    CLASSIC("classic", "Combate Clássico", "Disputa padrão com todos os power-ups."),
    CHAOS("chaos", "Caos Total", "Power-ups acelerados e combate intenso."),
    PURE_RACE("pure_race", "Corrida Pura", "Sem armas — apenas braço e traçado."),
    TIME_ATTACK("time_attack", "Duelo Cronometrado", "Tempo limite com pontuação por posição.")
}

enum class SplitControlScheme(val id: String, val label: String) {
    TOUCH("touch", "Toque na Tela"),
    KB_WASD("kb_wasd", "Teclado WASD"),
    KB_ARROWS("kb_arrows", "Setas"),
    GAMEPAD_0("gamepad_0", "Controle 1"),
    GAMEPAD_1("gamepad_1", "Controle 2"),
    GAMEPAD_2("gamepad_2", "Controle 3"),
    GAMEPAD_3("gamepad_3", "Controle 4")
}

enum class CareerMedal(val id: String, val rank: Int) {
    NONE("none", 0),
    BRONZE("bronze", 1),
    SILVER("silver", 2),
    GOLD("gold", 3)
}

enum class TrackTheme(val id: String) {
    COASTAL("coastal"),
    CANYON("canyon"),
    NEON("neon"),
    INTERLAGOS("interlagos"),
    ALPINE("alpine"),
    FOREST("forest"),
    VIADUCT("viaduct"),
    RIO_COAST("rio_coast"),
    PAULISTA("paulista"),
    SERRA_RASTRO("serra_rastro"),
    NATAL_BRIDGE("natal_bridge"),
    BRASILIA_EIXAO("brasilia_eixao"),
    CYBERPUNK("cyberpunk"),
    FARM("farm"),
    SANTOS_OUTRUN("santos_outrun")
}

enum class CountryCode(val code: String, val label: String) {
    BR("BR", "Brasil"),
    IT("IT", "Itália"),
    JP("JP", "Japão"),
    DE("DE", "Alemanha"),
    GB("GB", "Reino Unido"),
    FR("FR", "França"),
    ES("ES", "Espanha"),
    US("US", "Estados Unidos"),
    AR("AR", "Argentina"),
    SE("SE", "Suécia"),
    FI("FI", "Finlândia"),
    PT("PT", "Portugal")
}

enum class AiTier {
    RIVAL_MAIN,
    RIVAL_ELITE,
    RIVAL_CONTENDER,
    MIDFIELD,
    BACKMARKER
}

enum class PoliceBehavior {
    PARKED,
    PATROL,
    PURSUIT
}

enum class AnimalKind { CAT, DOG, COW, HORSE }

enum class BeetleSkin {
    AZUL, HERBIE, POLICE, TUNED_XENON, BUMBLEBEE, RAT_ROD, TAXI, CLASSIC
}

enum class FordGtEra { GT40_66, GT_05, GT_2021 }

enum class FordGtSkin {
    MK2_GULF_1, MK2_YELLOW_8, MK2_WHITE_66, MK1_CRIMSON_66,
    GT05_MARK4_RED, GT06_GULF_01, GT21_HERITAGE_98, GT21_MIDNIGHT_21
}

enum class Camaro69Skin {
    RAT_BLOWER,
    SS_LEMANS_BLUE,
    SS_GOLD_BLOWER,
    SS_WHITE_HUGGER,
    RS_RESTOMOD_GRAFITE,
    RS_BLACK_BLUE
}

enum class UnoSkin {
    FIRMA_ESCADA,
    PRATA_FROTA,
    VERMELHO_ESCADA,
    TURBO_IE
}

enum class AstraSkin {
    GSI_VERMELHO,
    PRATA_TRIBAL,
    AMARELO_INTERCOOLER,
    PRATA_EURO,
    AZUL_OPC
}

enum class ToroSkin {
    VERMELHO_VOLCANO,
    PRETO_RANCH,
    AZUL_JAZZ,
    PRATA_FREEDOM
}

enum class Impala64Skin {
    AZUL_WHITE_TOP,
    PRETO_SS,
    VINHO_LOWRIDER,
    ROXO_LOWRIDER,
    VERDE_LOWRIDER,
    PEROLA_LOWRIDER
}

enum class KombiSkin {
    CEREJA_TUNER,
    MAQUINA_MISTERIOS,
    KOMBOSA_MATTE,
    RACE_TAXI_5,
    MARTINI_WIDE,
    SAIA_BLUSA_AZUL,
    FUTURISTA_AZUL
}

enum class CrossFoxSkin {
    LARANJA_ATACAMA,
    AMARELO_IMOLA,
    PRATA_SARGAS,
    VERMELHO_TORNADO,
    PRETO_NINJA
}

enum class GolfGtiSkin {
    VERMELHO_TORNADO,
    NEXT_LEVEL_18,
    LIBERTY_WALK,
    DARK_SHINE
}

enum class CeltaTunadoSkin {
    PRATA_WIDEBODY,
    PRATA_MAGENTA,
    PRETO_TRACK,
    VERMELHO_VHC
}

enum class GolQuadradoSkin {
    VERDE_LIMAO_TUNADO,
    PRATA_AP_TURBO,
    BRANCO_GTS,
    VERMELHO_GTI,
    STOCK_PRATA_91
}

enum class Charger70Skin {
    PRETO_DOM,
    VERMELHO_RT,
    PRATA_HEMI,
    AZUL_B5,
    LARANJA_HEMI,
    OFFROAD_FF
}

enum class FerrariF40Skin {
    ROSSO_CORSA,
    GIALLO_MODENA,
    LIBERTY_WALK,
    BLU_TDF,
    NERO_DAYTONA,
    BIANCO_AVUS,
    GRIGIO_TITANIO
}

enum class Rs6Skin {
    HERITAGE_GT,
    AZUL_NOGARO,
    CINZA_NARDO,
    VERDE_SONOMA,
    BORDO_AVANT
}

data class CarColorPalette(
    val id: String,
    val name: String,
    val primaryHex: Int,
    val secondaryHex: Int,
    val accentHex: Int
)

enum class HandlingStyle(val label: String) {
    DRIFT("DERRAPANTE"),
    GRIP("ADERENTE"),
    BALANCED("EQUILIBRADO")
}

enum class GroundClearance {
    LOW,
    NORMAL,
    OFFROAD
}

data class CarStats(
    val speed: Int,
    val acceleration: Int,
    val handling: Int,
    val armor: Int
)

data class CarSpec(
    val id: String,
    val name: String,
    val category: CarCategoryId,
    val categoryLabel: String,
    val bodyStyle: CarBodyStyle,
    val tagline: String,
    val primaryHex: Int,
    val secondaryHex: Int,
    val accentHex: Int,
    val paletteId: String? = null,
    val gearCount: Int? = null,
    val engineTorqueMult: Float = 1f,
    val stats: CarStats,
    val codename: String = ""
)

data class TrackControlPoint(val x: Float, val y: Float, val z: Float)

data class TrackZoneRange(val start: Float, val end: Float)

data class TrackLoopZone(
    val start: Float,
    val end: Float,
    val radius: Float = 45f,
    val anchorSegmentIndex: Int? = null
)

data class TrackSpec(
    val id: String,
    val name: String,
    val location: String,
    val theme: TrackTheme,
    val defaultWeather: WeatherType,
    val description: String,
    val roadWidth: Float,
    val defaultLaps: Int,
    val isPointToPoint: Boolean = false,
    val gripFactor: Float = 1f,
    val windX: Float = 0f,
    val windZ: Float = 0f,
    val skyTopHex: Int,
    val skyHorizonHex: Int,
    val fogHex: Int,
    val groundHex: Int,
    val roadHex: Int,
    val curbPrimaryHex: Int,
    val curbSecondaryHex: Int,
    val accentLightHex: Int,
    val tunnelZones: List<TrackZoneRange> = emptyList(),
    val viaductZones: List<TrackZoneRange> = emptyList(),
    val loopZones: List<TrackLoopZone> = emptyList(),
    val gravelZones: List<TrackZoneRange> = emptyList(),
    val mudZones: List<TrackZoneRange> = emptyList(),
    val jumpZones: List<TrackZoneRange> = emptyList(),
    val disablePowerUps: Boolean = false,
    val extraBoostArrows: Boolean = false,
    val controlPoints: List<TrackControlPoint>
)

data class TrackSample(
    val x: Float,
    val y: Float,
    val z: Float,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val rx: Float,
    val ry: Float,
    val rz: Float,
    val ux: Float,
    val uy: Float,
    val uz: Float,
    val inLoop: Boolean,
    val arcLength: Float,
    val curvature: Float
)

data class GantryPillar(
    val x: Float,
    val y: Float?,
    val z: Float,
    val radius: Float,
    val baseY: Float? = null,
    val topY: Float? = null
)

enum class RoadsideObstacleKind { PILLAR, ROCK, BARRIER }

data class RoadsideObstacle(
    val x: Float,
    val y: Float,
    val z: Float,
    val rotY: Float,
    val radius: Float,
    val kind: RoadsideObstacleKind
)

data class CurveChevronSign(
    val x: Float,
    val y: Float,
    val z: Float,
    val rotY: Float,
    val turnDir: Int
)

enum class KnockedPropKind { PILLAR, ROCK, BARRIER, CHEVRON }

data class KnockedPropState(
    val kind: KnockedPropKind,
    var x: Float,
    var y: Float,
    var z: Float,
    val groundY: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var rotX: Float = 0f,
    var rotY: Float = 0f,
    var rotZ: Float = 0f,
    val spinX: Float = 0f,
    val spinY: Float = 0f,
    val spinZ: Float = 0f,
    val radius: Float = 0.68f,
    val turnDir: Int = 1,
    val accentHex: Int = 0xFFF59E0B.toInt(),
    var life: Float = 4.5f,
    val maxLife: Float = 4.5f
)

data class TrackBoostArrow(
    val id: Int,
    val sampleIndex: Int,
    val progress: Float,
    val laneOffset: Float,
    val isLoopEntry: Boolean = false,
    val widthScale: Float = 1f,
    val x: Float,
    val y: Float,
    val z: Float,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val rotY: Float
)

data class TrackBounds2D(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)

data class BuiltTrack(
    val samples: List<TrackSample>,
    val totalLength: Float,
    val roadWidth: Float,
    val isPointToPoint: Boolean,
    val bounds: TrackBounds2D,
    val gantryPillars: List<GantryPillar>,
    val roadsideObstacles: List<RoadsideObstacle>,
    val curveSigns: List<CurveChevronSign>,
    val boostArrows: List<TrackBoostArrow>,
    val loopZones: List<TrackZoneRange>
)

data class TrackProjection(
    val index: Int,
    val lateralOffset: Float,
    val progress: Float,
    val distanceAlong: Float,
    val nearestX: Float,
    val nearestY: Float,
    val nearestZ: Float,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val rx: Float,
    val ry: Float,
    val rz: Float,
    val ux: Float,
    val uy: Float,
    val uz: Float,
    val inLoop: Boolean
)

data class PhysicsMetrics(
    val maxSpeedUnits: Float,
    val accelUnits: Float,
    val steerRate: Float,
    val grip: Float,
    val maxHp: Float,
    val massKg: Float,
    val peakTorqueNm: Float,
    val zeroToHundredSec: Float,
    val yawStiffness: Float,
    val dragFactor: Float,
    val dragArea: Float
)

data class BagSlotScreenAnchor(
    var visible: Boolean = false,
    var normX: Float = 0f,
    var normY: Float = 0f,
    var hitRadiusPx: Float = 44f
)

data class RacerState(
    val id: String,
    val name: String,
    val countryCode: CountryCode = CountryCode.BR,
    var isPlayer: Boolean,
    val playerIndex: Int = 0,
    var isRemoteLanHuman: Boolean = false,
    var aiReplacedDisconnected: Boolean = false,
    val isRival: Boolean = false,
    val isPolice: Boolean = false,
    var policeTargetId: String? = null,
    var policeBehavior: PoliceBehavior = PoliceBehavior.PATROL,
    val policeRadarCooldowns: MutableMap<String, Float> = mutableMapOf(),
    var policeAnchorIndex: Int = 0,
    var policePatrolDir: Int = 1,
    var policeBoostCooldown: Float = 0f,
    var policeBoosting: Boolean = false,
    var lastDamagerId: String? = null,
    var lastDamagerTime: Float = 0f,
    var pendingAutoNitroTimer: Float = 0f,
    val carSpec: CarSpec,
    val colorHex: Int,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vz: Float = 0f,
    var heading: Float = 0f,
    var speed: Float = 0f,
    var wheelSpin: Float = 0f,
    var inLoop: Boolean = false,
    var loopAlongSpeed: Float = 0f,
    var loopLatSpeed: Float = 0f,
    var loopDist: Float = 0f,
    var loopLat: Float = 0f,
    var loopFalling: Boolean = false,
    var loopFallTimer: Float = 0f,
    var loopFallBaseY: Float = 1.5f,
    var loopFallStartDist: Float = 0f,
    var useBasis3D: Boolean = false,
    var fwdX: Float = 0f,
    var fwdY: Float = 0f,
    var fwdZ: Float = 1f,
    var upX: Float = 0f,
    var upY: Float = 1f,
    var upZ: Float = 0f,
    var steerAngle: Float = 0f,
    var angularVel: Float = 0f,
    var gear: Int = 1,
    var rpmRatio: Float = 0.2f,
    var longitudinalG: Float = 0f,
    var lateralG: Float = 0f,
    var onCurb: Boolean = false,
    var surfaceType: SurfaceType = SurfaceType.ASPHALT,
    var slopeGrade: Float = 0f,
    var inDraft: Boolean = false,
    var massKg: Float = 1200f,
    var drifting: Boolean = false,
    var driftDir: Float = 0f,
    var driftTime: Float = 0f,
    var boostTimer: Float = 0f,
    var shieldTimer: Float = 0f,
    var shieldHitsRemaining: Int = 0,
    var snowSlowTimer: Float = 0f,
    var cleanRunTime: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var hitStunTimer: Float = 0f,
    var fireEffectTimer: Float = 0f,
    var radioactiveTimer: Float = 0f,
    var wreckTimer: Float = 0f,
    var wreckMaxTimer: Float = 2.2f,
    var wreckAttackerName: String? = null,
    var wreckWeapon: PowerUpType? = null,
    var rolloverTimer: Float = 0f,
    var rolloverAngleZ: Float = 0f,
    var rolloverAngleX: Float = 0f,
    var rolloverSpinZ: Float = 0f,
    var rolloverSpinX: Float = 0f,
    var airHeight: Float = 0f,
    var verticalVel: Float = 0f,
    var hopY: Float = 0f,
    var hopVel: Float = 0f,
    var bumpTiltZ: Float = 0f,
    var bumpRollVel: Float = 0f,
    var bumpPitchX: Float = 0f,
    var bumpPitchVel: Float = 0f,
    var bumpCooldown: Float = 0f,
    var suspDip: Float = 0f,
    var suspDipVel: Float = 0f,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var ghostHp: Float = 100f,
    var trackIndex: Int = 0,
    var lap: Int = 1,
    var progress: Float = 0f,
    var totalDistance: Float = 0f,
    var finished: Boolean = false,
    var finishTime: Float = 0f,
    var finishOrder: Int = Int.MAX_VALUE,
    var bestLapTime: Float = 0f,
    var lapStartTime: Float = 0f,
    var rank: Int = 1,
    val slots: Array<PowerUpType?> = arrayOfNulls(3),
    val slotCharges: IntArray = IntArray(3),
    val slotExpireTimers: FloatArray = FloatArray(3),
    var activeSlot: Int = 1,
    var fanScore: Int = 0,
    var kills: Int = 0,
    var wrecks: Int = 0,
    val lapTimes: MutableList<Float> = mutableListOf(),
    var topSpeedKmh: Int = 0,
    var powerUpsUsed: Int = 0,
    var weaponHits: Int = 0,
    var totalDriftTime: Float = 0f,
    var damageTaken: Float = 0f,
    var highSpeedTimeSec: Float = 0f,
    var arrowBoostCooldown: Float = 0f,
    var bumblebeeBotRatio: Float = 0f,
    var beeDashTimer: Float = 0f,
    var headlightFlashTimer: Float = 0f,
    var autopilotTimer: Float = 0f,
    var aiTargetOffset: Float = 0f,
    var aiReactionTimer: Float = 0.4f,
    var aiPaceFactor: Float = 1f,
    var aiMistakeTimer: Float = 0f,
    var aiMistakeOffset: Float = 0f,
    var aiLaunchDelay: Float = 0f,
    var aiTier: AiTier = AiTier.MIDFIELD,
    var aiLearningRate: Float = 0.25f,
    val aiSectorSkills: FloatArray = FloatArray(8),
    var aiCornerLearnBonus: Float = 0f,
    var aiLastSector: Int = -1,
    var aiSectorFaults: Int = 0,
    var aiFilteredSteer: Float = 0f,
    var aiFilteredAvoid: Float = 0f,
    var aiCommittedPassSide: Int = 0,
    var aiPassCommitTimer: Float = 0f,
    var terrainSlowLoss: Float = 0f,
    val bagScreenSlots: Array<BagSlotScreenAnchor> = Array(3) { BagSlotScreenAnchor() },
    // Fixed-timestep & network render-interpolation pose (never alters physics coordinates)
    var hasPrevPose: Boolean = false,
    var prevX: Float = 0f,
    var prevY: Float = 0f,
    var prevZ: Float = 0f,
    var prevHeading: Float = 0f,
    var prevAirHeight: Float = 0f,
    var prevHopY: Float = 0f,
    var prevBumpPitchX: Float = 0f,
    var prevBumpTiltZ: Float = 0f,
    var prevSuspDip: Float = 0f,
    var prevSteerAngle: Float = 0f,
    var prevWheelSpin: Float = 0f,
    var prevFwdX: Float = 0f,
    var prevFwdY: Float = 0f,
    var prevFwdZ: Float = 1f,
    var prevUpX: Float = 0f,
    var prevUpY: Float = 1f,
    var prevUpZ: Float = 0f,
    var hasRenderPose: Boolean = false,
    var renderX: Float = 0f,
    var renderY: Float = 0f,
    var renderZ: Float = 0f,
    var renderHeading: Float = 0f,
    var renderAirHeight: Float = 0f,
    var renderHopY: Float = 0f,
    var renderBumpPitchX: Float = 0f,
    var renderBumpTiltZ: Float = 0f,
    var renderSuspDip: Float = 0f,
    var renderSteerAngle: Float = 0f,
    var renderWheelSpin: Float = 0f,
    var renderFwdX: Float = 0f,
    var renderFwdY: Float = 0f,
    var renderFwdZ: Float = 1f,
    var renderUpX: Float = 0f,
    var renderUpY: Float = 1f,
    var renderUpZ: Float = 0f
) {
    val displayX: Float get() = if (hasRenderPose) renderX else x
    val displayY: Float get() = if (hasRenderPose) renderY else y
    val displayZ: Float get() = if (hasRenderPose) renderZ else z
    val displayHeading: Float get() = if (hasRenderPose) renderHeading else heading
    val displayAirHeight: Float get() = if (hasRenderPose) renderAirHeight else airHeight
    val displayHopY: Float get() = if (hasRenderPose) renderHopY else hopY
    val displayBumpPitchX: Float get() = if (hasRenderPose) renderBumpPitchX else bumpPitchX
    val displayBumpTiltZ: Float get() = if (hasRenderPose) renderBumpTiltZ else bumpTiltZ
    val displaySuspDip: Float get() = if (hasRenderPose) renderSuspDip else suspDip
    val displaySteerAngle: Float get() = if (hasRenderPose) renderSteerAngle else steerAngle
    val displayWheelSpin: Float get() = if (hasRenderPose) renderWheelSpin else wheelSpin
    val displayFwdX: Float get() = if (hasRenderPose) renderFwdX else fwdX
    val displayFwdY: Float get() = if (hasRenderPose) renderFwdY else fwdY
    val displayFwdZ: Float get() = if (hasRenderPose) renderFwdZ else fwdZ
    val displayUpX: Float get() = if (hasRenderPose) renderUpX else upX
    val displayUpY: Float get() = if (hasRenderPose) renderUpY else upY
    val displayUpZ: Float get() = if (hasRenderPose) renderUpZ else upZ

    fun snapshotPrevPose() {
        prevX = x; prevY = y; prevZ = z
        prevHeading = heading
        prevAirHeight = airHeight; prevHopY = hopY
        prevBumpPitchX = bumpPitchX; prevBumpTiltZ = bumpTiltZ
        prevSuspDip = suspDip
        prevSteerAngle = steerAngle; prevWheelSpin = wheelSpin
        prevFwdX = fwdX; prevFwdY = fwdY; prevFwdZ = fwdZ
        prevUpX = upX; prevUpY = upY; prevUpZ = upZ
        hasPrevPose = true
    }

    fun snapRenderPose() {
        snapshotPrevPose()
        renderX = x; renderY = y; renderZ = z
        renderHeading = heading
        renderAirHeight = airHeight; renderHopY = hopY
        renderBumpPitchX = bumpPitchX; renderBumpTiltZ = bumpTiltZ
        renderSuspDip = suspDip
        renderSteerAngle = steerAngle; renderWheelSpin = wheelSpin
        renderFwdX = fwdX; renderFwdY = fwdY; renderFwdZ = fwdZ
        renderUpX = upX; renderUpY = upY; renderUpZ = upZ
        hasRenderPose = true
    }

    fun interpolateRenderPose(alpha: Float) {
        if (!hasPrevPose) {
            snapRenderPose()
            return
        }
        val dx = x - prevX
        val dz = z - prevZ
        // On spawn / respawn / huge jump, snap cleanly instead of streaking across the map
        if (dx * dx + dz * dz > 18f * 18f) {
            snapRenderPose()
            return
        }
        val t = alpha.coerceIn(0f, 1f)
        renderX = prevX + dx * t
        renderY = prevY + (y - prevY) * t
        renderZ = prevZ + dz * t
        var dh = (heading - prevHeading) % (2f * kotlin.math.PI.toFloat())
        if (dh > kotlin.math.PI.toFloat()) dh -= 2f * kotlin.math.PI.toFloat()
        if (dh < -kotlin.math.PI.toFloat()) dh += 2f * kotlin.math.PI.toFloat()
        renderHeading = prevHeading + dh * t
        renderAirHeight = prevAirHeight + (airHeight - prevAirHeight) * t
        renderHopY = prevHopY + (hopY - prevHopY) * t
        renderBumpPitchX = prevBumpPitchX + (bumpPitchX - prevBumpPitchX) * t
        renderBumpTiltZ = prevBumpTiltZ + (bumpTiltZ - prevBumpTiltZ) * t
        renderSuspDip = prevSuspDip + (suspDip - prevSuspDip) * t
        renderSteerAngle = prevSteerAngle + (steerAngle - prevSteerAngle) * t
        var dw = (wheelSpin - prevWheelSpin) % (2f * kotlin.math.PI.toFloat())
        if (dw > kotlin.math.PI.toFloat()) dw -= 2f * kotlin.math.PI.toFloat()
        if (dw < -kotlin.math.PI.toFloat()) dw += 2f * kotlin.math.PI.toFloat()
        renderWheelSpin = prevWheelSpin + dw * t
        renderFwdX = prevFwdX + (fwdX - prevFwdX) * t
        renderFwdY = prevFwdY + (fwdY - prevFwdY) * t
        renderFwdZ = prevFwdZ + (fwdZ - prevFwdZ) * t
        renderUpX = prevUpX + (upX - prevUpX) * t
        renderUpY = prevUpY + (upY - prevUpY) * t
        renderUpZ = prevUpZ + (upZ - prevUpZ) * t
        hasRenderPose = true
    }
}

data class PowerUpPickup(
    val id: Int,
    val type: PowerUpType,
    val trackIndex: Int,
    val arcDist: Float,
    val lane: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    var respawnTimer: Float = 0f,
    var rotPhase: Float = 0f
)

enum class ProjectileKind { SHUNT, BOLT, MINE, SNOWBALL }

data class ProjectileState(
    val id: Int,
    val kind: ProjectileKind,
    val ownerId: String,
    val targetId: String? = null,
    val backward: Boolean = false,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float = 0f,
    var vz: Float = 0f,
    var dirX: Float = 0f,
    var dirZ: Float = 1f,
    var trackIndex: Int = 0,
    var heading: Float = 0f,
    var speed: Float = 65f,
    var targetSpeed: Float = 152f,
    var life: Float = 5f,
    var maxLife: Float = 5f,
    var radius: Float = 1.6f,
    var initialScale: Float = 1f,
    var currentScale: Float = 1f,
    var snowSpeedUnits: Float = 24f,
    var meltAge: Float = 0f,
    var totalDistTraveled: Float = 0f,
    var spawnLap: Int = 1,
    var isPlanted: Boolean = true,
    var launchStartX: Float = 0f,
    var launchStartY: Float = 0f,
    var launchStartZ: Float = 0f,
    var launchTargetX: Float = 0f,
    var launchTargetY: Float = 0f,
    var launchTargetZ: Float = 0f,
    var launchProgress: Float = 1f,
    var targetTrackIndex: Int = 0,
    var fallHeight: Float = 0f,
    var fallVel: Float = 0f,
    var groundY: Float = 0f,
    var alive: Boolean = true
)

data class TrafficPhysicsState(
    val id: Int,
    val spec: CarSpec,
    val colorHex: Int,
    var arcDistance: Float,
    var trackIndex: Int,
    val laneOffset: Float,
    var lateralShift: Float = 0f,
    var lateralVel: Float = 0f,
    val baseSpeed: Float,
    var speed: Float,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vz: Float,
    var heading: Float,
    var slopePitch: Float = 0f,
    var wheelSpin: Float = 0f,
    var spinOffset: Float = 0f,
    var spinVel: Float = 0f,
    var bumpTiltZ: Float = 0f,
    var bumpRollVel: Float = 0f,
    var bumpPitchX: Float = 0f,
    var bumpPitchVel: Float = 0f,
    var stunTimer: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var hitCooldown: Float = 0f,
    var hp: Float,
    val maxHp: Float,
    val massKg: Float,
    var wreckTimer: Float = 0f,
    var rolloverAngleZ: Float = 0f,
    var rolloverAngleX: Float = 0f
)

enum class AnimalMotionState { CROSSING, LAUNCHED, FLEEING }

data class RuralAnimalState(
    val id: Int,
    val kind: AnimalKind,
    val arcDist: Float,
    val trackIndex: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var airY: Float = 0f,
    var tumbleX: Float = 0f,
    var tumbleZ: Float = 0f,
    var tumbleVelX: Float = 0f,
    var tumbleVelZ: Float = 0f,
    var heading: Float = 0f,
    var lat: Float = 0f,
    var dir: Int = 1,
    var speed: Float = 6f,
    var animPhase: Float = 0f,
    var state: AnimalMotionState = AnimalMotionState.CROSSING,
    var intangible: Boolean = false
)

data class CareerRingState(
    val id: Int,
    val arcDist: Float,
    val laneOffset: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val rotY: Float,
    var collected: Boolean = false
)

data class RaceResultEntry(
    val rank: Int,
    val id: String,
    val name: String,
    val countryCode: CountryCode,
    val carName: String,
    val category: CarCategoryId,
    val isPlayer: Boolean,
    val playerIndex: Int = 0,
    val isRival: Boolean = false,
    val finishTime: Float,
    val bestLapTime: Float,
    val fanScore: Int,
    val colorHex: Int,
    val finished: Boolean = true,
    val progressPct: Int = 100,
    val lapTimes: List<Float> = emptyList(),
    val topSpeedKmh: Int = 0,
    val kills: Int = 0,
    val wrecks: Int = 0,
    val weaponHits: Int = 0,
    val powerUpsUsed: Int = 0,
    val totalDriftTime: Float = 0f,
    val damageTaken: Int = 0
)

@Immutable
data class HudPopupEvent(
    val id: Int,
    val label: String,
    val points: Int,
    val tone: String, // cyan | amber | rose | emerald | ice | shield
    val subject: String? = null,
    val iconKind: String? = null
)

@Immutable
data class ActivePowerUpBanner(
    val id: Int,
    val type: PowerUpType,
    val title: String,
    val subtitle: String,
    val colorHex: Int,
    val timer: Float,
    val maxTimer: Float
)

@Immutable
data class CombatFeedEntry(
    val id: Int,
    val text: String,
    val badge: String? = null,
    val subtext: String? = null,
    val tone: String, // hit | wreck | taken | shield | ice | boost | bonus
    val points: Int = 0,
    val iconKind: String? = null,
    val isVictim: Boolean = false
)

@Immutable
data class LockedTargetInfo(
    val name: String,
    val isRival: Boolean,
    val distM: Float,
    val screenX: Float,
    val screenY: Float,
    val visible: Boolean
)

@Immutable
data class BoltSightInfo(
    val screenX: Float,
    val screenY: Float,
    val alignedTarget: Boolean,
    val visible: Boolean
)

@Immutable
data class MissileWarningInfo(
    val eta: Float,
    val distance: Float,
    val type: String
)

@Immutable
data class PoliceAlertInfo(
    val id: String,
    val name: String,
    val hp: Float,
    val maxHp: Float,
    val distM: Float,
    val chasingPlayer: Boolean,
    val targetName: String?,
    val screenX: Float,
    val screenY: Float,
    val visible3d: Boolean
)

@Immutable
data class PlayerNameplateUi(
    val id: String,
    val label: String,
    val normX: Float,
    val normY: Float,
    val colorHex: Int,
    val isHost: Boolean,
    val isLocal: Boolean,
    val distanceM: Int,
    val visible: Boolean
)

@Immutable
data class MinimapRacerDot(
    val x: Float,
    val z: Float,
    val isPlayer: Boolean,
    val playerIndex: Int = 0,
    val isRival: Boolean = false,
    val isPolice: Boolean = false,
    val colorHex: Int
)

enum class CareerMissionType(val id: String) {
    RINGS("rings"),
    WRECK_ENEMIES("wreck_enemies"),
    HIT_POWERUP("hit_powerup"),
    USE_POWERUP("use_powerup"),
    DRIFT_SECONDS("drift_seconds"),
    FINISH_UNDER_TIME("finish_under_time"),
    HOLD_RANK_TIME("hold_rank_time"),
    FINISH_RANK("finish_rank");

    companion object {
        fun fromId(id: String): CareerMissionType =
            entries.firstOrNull { it.id == id } ?: RINGS
    }
}

enum class CareerMissionDifficulty(val id: String, val label: String) {
    FACIL("facil", "Fácil"),
    MEDIA("media", "Média"),
    DIFICIL("dificil", "Difícil")
}

data class CareerMissionSpec(
    val id: String,
    val type: CareerMissionType,
    val missionDifficulty: CareerMissionDifficulty? = null,
    val title: String,
    val description: String,
    val targetValue: Float,
    val powerUpType: PowerUpType? = null,
    val rankThreshold: Int? = null,
    val bonusPoints: Int
)

@Immutable
data class CareerMissionSnapshot(
    val spec: CareerMissionSpec,
    val currentValue: Float,
    val targetValue: Float,
    val completed: Boolean,
    val failed: Boolean,
    val rewardPoints: Int,
    val statusText: String
)

data class SplitPlayerConfig(
    val playerIndex: Int,
    val name: String,
    val carId: String,
    val paletteId: String? = null,
    val controlScheme: SplitControlScheme = SplitControlScheme.TOUCH
)

data class SplitScreenConfig(
    val playerCount: Int = 2,
    val category: CarCategoryId = CarCategoryId.D,
    val subMode: SplitScreenSubMode = SplitScreenSubMode.CLASSIC,
    val trackId: String = "costa-do-sol",
    val laps: Int = 4,
    val difficulty: DifficultyLevel = DifficultyLevel.PRO,
    val aiCount: Int = 8,
    val powerUpsEnabled: Boolean = true,
    val powerUpRespawnRandom: Boolean = true,
    val restrictPowerUps: Boolean = false,
    val restrictedPowerUps: List<PowerUpType> = emptyList(),
    val allowedPowerUps: List<PowerUpType> = PowerUpType.ALL_STANDARD,
    val withAnimals: Boolean = false,
    val timeLimitSec: Int = 0,
    val weather: WeatherType? = null, // null == auto
    val trafficEnabled: Boolean = false,
    val policeEnabled: Boolean = false,
    val mobileTabletopNoGamepad: Boolean = false,
    val players: List<SplitPlayerConfig> = listOf(
        SplitPlayerConfig(0, "Jogador 1", "fusca-1600", "azul-classico", SplitControlScheme.TOUCH),
        SplitPlayerConfig(1, "Jogador 2", "gol-99-tunado", "prata-widebody", SplitControlScheme.TOUCH),
        SplitPlayerConfig(2, "Jogador 3", "vortex-hatch", "vermelho-tornado", SplitControlScheme.TOUCH),
        SplitPlayerConfig(3, "Jogador 4", "opel-astra-gt", "azul-opc", SplitControlScheme.TOUCH)
    )
)

data class TournamentDriverStanding(
    val id: String,
    val name: String,
    val countryCode: CountryCode,
    val carName: String,
    val isPlayer: Boolean,
    val isRival: Boolean = false,
    val colorHex: Int,
    val points: Int,
    val wins: Int,
    val podiums: Int,
    val lastStageRank: Int,
    val lastStagePoints: Int
)

data class TournamentState(
    val id: String,
    val cupName: String,
    val category: CarCategoryId,
    val playerCarId: String,
    val difficulty: DifficultyLevel,
    val stageIndex: Int,
    val trackIds: List<String>,
    val lapsPerStage: Int,
    val standings: List<TournamentDriverStanding>,
    val completed: Boolean = false
)

data class CupTrophyRecord(
    val category: CarCategoryId,
    val cupName: String,
    val difficulty: DifficultyLevel,
    val rank: Int,
    val points: Int,
    val carName: String,
    val dateIso: String
)

data class BestLapRecord(
    val timeSec: Float,
    val carName: String
)

data class RaceBonusBreakdown(
    val earnedStars: Int,
    val starReason: String,
    val baseRankPoints: Int,
    val starBonusPoints: Int,
    val rivalBonusPoints: Int,
    val medalBonusPoints: Int,
    val missionBonusPoints: Int,
    val totalPoints: Int
)

data class AchievementStats(
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val racesEasy: Int = 0,
    val racesMedium: Int = 0,
    val racesHard: Int = 0,
    val racesSplitScreen: Int = 0,
    val racesLan: Int = 0,
    val racesOnline: Int = 0,
    val totalDriftSeconds: Float = 0f,
    val cleanRaces: Int = 0,
    val noPowerUpHardWins: Int = 0,
    val highSpeedSeconds: Float = 0f,
    val timesWrecked: Int = 0,
    val enemiesWrecked: Int = 0,
    val cashPurchased: Int = 0
)

data class CareerRecords(
    val bestLapsByTrack: Map<String, BestLapRecord> = emptyMap(),
    val trophies: List<CupTrophyRecord> = emptyList(),
    val totalRaces: Int = 0,
    val totalWins: Int = 0,
    val careerPoints: Int = 0,
    val selectedPalettesByCar: Map<String, String> = emptyMap(),
    val careerMedalsByTrack: Map<String, CareerMedal> = emptyMap(),
    val careerMissionCompletedByTrack: Map<String, Boolean> = emptyMap(),
    val careerActiveMissionsByTrack: Map<String, CareerMissionSpec> = emptyMap(),
    val unlockedCheats: Set<String> = emptySet(),
    val cashBalance: Int = 0,
    val unlockedCarIds: Set<String> = emptySet(),
    val revealedCarIds: Set<String> = emptySet(),
    val bestStarsByTrack: Map<String, Int> = emptyMap(),
    val purchasedBundleIds: Set<String> = emptySet(),
    val cheatPassPurchased: Boolean = false,
    val achievementStats: AchievementStats = AchievementStats(),
    val unlockedAchievementIds: Set<String> = emptySet()
)

data class PowerUpSlotUi(
    val type: PowerUpType? = null,
    val charges: Int = 0,
    val expireTimer: Float = 0f,
    val normX: Float = 0f,
    val normY: Float = 0f,
    val visible: Boolean = false
)

@Immutable
data class SplitViewportHudSnapshot(
    val playerIndex: Int,
    val name: String,
    val accentHex: Int,
    val controlLabel: String,
    val rank: Int,
    val lap: Int,
    val totalLaps: Int,
    val speedKmh: Int,
    val rpmRatio: Float,
    val gear: Int,
    val gearCount: Int,
    val braking: Boolean,
    val inDraft: Boolean,
    val drifting: Boolean,
    val hp: Float,
    val maxHp: Float,
    val ghostHp: Float,
    val slots: List<PowerUpSlotUi>,
    val activeSlot: Int,
    val boostActive: Boolean,
    val boostRemaining: Float,
    val shieldActive: Boolean,
    val shieldRemaining: Float,
    val wrongWay: Boolean,
    val wrecked: Boolean,
    val finished: Boolean,
    val finishOrder: Int = 0,
    val finishTime: Float = 0f,
    val bestLapTime: Float = 0f,
    val fanScore: Int,
    val routeProgressPct: Int = 0,
    val distanceKmRemaining: Float = 0f,
    val incomingThreat: Boolean = false,
    val missileWarning: MissileWarningInfo? = null,
    val activePowerUpBanner: ActivePowerUpBanner? = null,
    val lockedTarget: LockedTargetInfo? = null,
    val boltSight: BoltSightInfo? = null,
    val popup: HudPopupEvent? = null,
    val cameraMode: CameraMode = CameraMode.BLUR_CLOSE
)

@Immutable
data class HudSnapshot(
    val phase: GamePhase = GamePhase.TITLE,
    val countdown: Int = 3,
    val countdownLabel: String = "",
    val finishCountdown: Int = 0,
    val rank: Int = 1,
    val totalRacers: Int = 12,
    val lap: Int = 1,
    val totalLaps: Int = 3,
    val raceTime: Float = 0f,
    val bestLapTime: Float = 0f,
    val speedKmh: Int = 0,
    val rpmRatio: Float = 0.2f,
    val gear: Int = 1,
    val gearCount: Int = 6,
    val braking: Boolean = false,
    val onCurb: Boolean = false,
    val surfaceType: SurfaceType = SurfaceType.ASPHALT,
    val inDraft: Boolean = false,
    val slopePct: Int = 0,
    val rollingOver: Boolean = false,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val ghostHp: Float = 100f,
    val slots: List<PowerUpSlotUi> = List(3) { PowerUpSlotUi() },
    val activeSlot: Int = 0,
    val boostActive: Boolean = false,
    val boostRemaining: Float = 0f,
    val beetleOverdriveBonusKmh: Int = 0,
    val isPointToPoint: Boolean = false,
    val routeProgressPct: Int = 0,
    val distanceKmRemaining: Float = 0f,
    val policeActive: Boolean = false,
    val policeAlertInfo: PoliceAlertInfo? = null,
    val autoNitroCountdown: Float = 0f,
    val shieldActive: Boolean = false,
    val shieldRemaining: Float = 0f,
    val drifting: Boolean = false,
    val wrongWay: Boolean = false,
    val wrecked: Boolean = false,
    val fanScore: Int = 0,
    val cameraMode: CameraMode = CameraMode.BLUR_CLOSE,
    val weather: WeatherType = WeatherType.CLEAR,
    val incomingThreat: Boolean = false,
    val missileWarning: MissileWarningInfo? = null,
    val activePowerUpBanner: ActivePowerUpBanner? = null,
    val lockedTarget: LockedTargetInfo? = null,
    val boltSight: BoltSightInfo? = null,
    val combatFeed: List<CombatFeedEntry> = emptyList(),
    val popup: HudPopupEvent? = null,
    val careerMission: CareerMissionSnapshot? = null,
    val minimapRacers: List<MinimapRacerDot> = emptyList(),
    val results: List<RaceResultEntry> = emptyList(),
    val isSplitScreen: Boolean = false,
    val splitPlayerCount: Int = 2,
    val splitSubMode: SplitScreenSubMode = SplitScreenSubMode.CLASSIC,
    val splitMobileTabletopNoGamepad: Boolean = false,
    val splitTimeRemainingSec: Int? = null,
    val splitGraceRemainingSec: Int? = null,
    val splitWinnerIndex: Int? = null,
    val splitViewports: List<SplitViewportHudSnapshot> = emptyList(),
    val pausedByName: String? = null,
    val lanStatusBanner: String? = null,
    val playerNameplates: List<PlayerNameplateUi> = emptyList(),
    val wreckAttackerName: String? = null,
    val wreckWeaponName: String? = null,
    val wreckTimerRatio: Float = 0f,
    val localFinished: Boolean = false,
    val localFinishTime: Float = 0f,
    val localLapTimes: List<Float> = emptyList(),
    val localTopSpeedKmh: Int = 0,
    val localKills: Int = 0,
    val localWeaponHits: Int = 0,
    val localPowerUpsUsed: Int = 0,
    val localTotalDriftTime: Float = 0f,
    val localDamageTaken: Int = 0,
    val localWrecks: Int = 0,
    val localHighSpeedTimeSec: Float = 0f
)

data class DriverInput(
    var throttle: Float = 0f,
    var brake: Float = 0f,
    var steer: Float = 0f,
    var drift: Boolean = false
)

data class TouchControlState(
    var steer: Float = 0f,
    var throttle: Boolean = false,
    var brake: Boolean = false,
    var drift: Boolean = false,
    var lookBack: Boolean = false,
    var autoAccelerate: Boolean = true,
    var cameraOrbitYaw: Float = 0f,
    var cameraOrbitPitch: Float = 0f
)

data class ScreenRectPx(
    val left: Float = 0f,
    val top: Float = 0f,
    val width: Float = 0f,
    val height: Float = 0f
)
