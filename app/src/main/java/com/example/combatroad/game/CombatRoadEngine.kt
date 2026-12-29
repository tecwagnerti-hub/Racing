package com.example.combatroad.game

import android.opengl.Matrix
import com.example.combatroad.gl.*
import com.example.combatroad.lan.*
import com.example.combatroad.model.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.*
import kotlin.random.Random

data class ShowcaseCarState(
    val carSpec: CarSpec,
    val orbitYaw: Float = 0.65f,
    val orbitPitch: Float = 0.24f,
    val autoSpinYaw: Float = 0f,
    val wheelSpin: Float = 0f
)

data class EnvironmentLighting(
    val skyTopHex: Int,
    val skyHorizonHex: Int,
    val fogHex: Int,
    val fogNear: Float,
    val fogFar: Float,
    val fogExpDensity: Float,
    val sunDirX: Float,
    val sunDirY: Float,
    val sunDirZ: Float,
    val sunColorHex: Int,
    val sunIntensity: Float,
    val hemiSkyHex: Int,
    val hemiGroundHex: Int,
    val ambientIntensity: Float,
    val nightFactor: Float,
    val headlightStrength: Float
)

data class CameraTransform(
    val viewMatrix: FloatArray,
    val projMatrix: FloatArray,
    val viewProjMatrix: FloatArray,
    val posX: Float,
    val posY: Float,
    val posZ: Float,
    val fwdX: Float,
    val fwdY: Float,
    val fwdZ: Float,
    val rightX: Float,
    val rightY: Float,
    val rightZ: Float,
    val upX: Float,
    val upY: Float,
    val upZ: Float
)

data class ViewportCameraSmooth(
    var posX: Float = 0f,
    var posY: Float = 5f,
    var posZ: Float = -10f,
    var lookX: Float = 0f,
    var lookY: Float = 1f,
    var lookZ: Float = 0f,
    var fwdX: Float = 0f,
    var fwdY: Float = 0f,
    var fwdZ: Float = 1f,
    var upX: Float = 0f,
    var upY: Float = 1f,
    var upZ: Float = 0f,
    var smoothBackDist: Float = 5.45f,
    var smoothHeight: Float = 2.68f,
    var smoothLookAhead: Float = 15.0f,
    var smoothLatOffset: Float = 0f,
    var smoothVertOffset: Float = 2.68f,
    var smoothLookRelX: Float = 0f,
    var smoothLookRelY: Float = 0.56f,
    var smoothLookRelZ: Float = 15.0f,
    var shake: Float = 0f,
    var camDip: Float = 0f,
    var camDipVel: Float = 0f,
    var smoothBank: Float = 0f,
    var smoothLongG: Float = 0f,
    var currentFov: Float = 62f,
    var initialized: Boolean = false
)

class CombatRoadEngine(
    val audio: AudioSynthesizer,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onTrackChanged: (TrackSpec, BuiltTrack) -> Unit,
    private val onRecordResult: (RaceResultEntry?, Float, String, String, CareerMedal, Boolean, CareerMissionSnapshot?) -> Unit,
    val haptics: VibrationFeedbackManager? = null
) {

    var phase: GamePhase = GamePhase.TITLE
        private set
    var raceMode: RaceMode = RaceMode.QUICK
        private set
    var currentTrackSpec: TrackSpec = Catalog.TRACKS_CATALOG.first()
        private set
    var builtTrack: BuiltTrack = BuiltTrack(
        samples = emptyList(),
        totalLength = 0f,
        roadWidth = currentTrackSpec.roadWidth,
        isPointToPoint = currentTrackSpec.isPointToPoint,
        bounds = TrackBounds2D(0f, 0f, 0f, 0f),
        gantryPillars = emptyList(),
        roadsideObstacles = emptyList(),
        curveSigns = emptyList(),
        boostArrows = emptyList(),
        loopZones = emptyList()
    )
        private set

    var currentWeather: WeatherType = currentTrackSpec.defaultWeather
        private set
    var difficulty: DifficultyLevel = DifficultyLevel.PRO
        private set
    var totalLaps: Int = 3
        private set

    // Local Network (LAN) multiplayer state
    @Volatile var localPlayerIndex: Int = 0
        private set
    @Volatile var isLanClientMode: Boolean = false
        private set
    @Volatile var localLanActiveSlot: Int = 0
        private set
    @Volatile var pausedByName: String? = null
        private set
    @Volatile var isInBackground: Boolean = false
        private set
    @Volatile var lanStatusBanner: String? = null
        private set
    private var lanBannerTimer: Float = 0f
    private val remoteLanInputs = ConcurrentHashMap<Int, LanInputFrame>()
    private val remoteLanInputRefs = ConcurrentHashMap<Int, AtomicReference<LanInputFrame>>()
    private val clientLerpTargets = ConcurrentHashMap<String, LanRacerSnapshot>()
    private val clientSnapshotTimeMs = ConcurrentHashMap<String, Long>()
    private val clientVisualSpeedMap = HashMap<String, Float>()
    @Volatile private var clientLastPoseSeq: Long = 0L
    private var physicsAccumulator: Float = 0f
    private val lanWorldInterpolator = LanWorldInterpolator(LanEntityInterpolationBuffer.DEFAULT_INTERP_DELAY_MS)
    private val scratchInterpPose = LanInterpolatedPose()
    private val incomingBinaryPoses = ConcurrentLinkedQueue<Pair<Long, LanCodec.BinaryPosePacket>>()
    private val incomingRaceSnapshots = ConcurrentLinkedQueue<Pair<Long, LanRaceSnapshot>>()
    private val latestHostLanSnapshot = AtomicReference<LanRaceSnapshot?>(null)
    private val hostSnapshotRequestWorld = AtomicBoolean(false)
    private val hostSnapshotPending = AtomicBoolean(false)
    private var hostSnapshotAccum: Float = 0f
    private var lanSnapshotSeq: Long = 0L
    private var lastSentLanBanner: String? = null
    private var lastSentLanPhase: GamePhase = GamePhase.TITLE
    private var lastSentLanProjCount: Int = 0
    private var clientPrevGear: Int = 1
    private var clientPrevDrifting: Boolean = false
    private var clientPrevDriftTime: Float = 0f
    private var clientPrevAirHeight: Float = 0f
    private var clientPrevBoosting: Boolean = false
    private var clientPrevShield: Boolean = false
    private val clientPrevSlots = arrayOfNulls<PowerUpType>(3)
    private val clientPrevCharges = IntArray(3)
    private var lastAudioThrottle: Float = 0f
    private var lastAudioBrake: Float = 0f
    private var lastAudioInDirt: Boolean = false
    private var lastHapticsInGravel: Boolean = false
    private var lastHapticsInMud: Boolean = false
    private var lastAudioCarId: String? = null
    private var nextLanFeedSeq: Long = 1L
    private val pendingLanFeedEvents = mutableListOf<LanFeedEvent>()
    private val seenLanFeedIds = HashSet<Long>()
    @Volatile private var clientSlotOverride: Int? = null
    @Volatile private var clientSlotOverrideUntilMs: Long = 0L
    private val lastMainCamVp = FloatArray(16)
    @Volatile private var hasLastMainCamVp: Boolean = false
    private val smoothedNameplates = HashMap<String, Pair<Float, Float>>()
    private val lanHostPlayersMap = HashMap<Int, Boolean>()

    // Showcase state
    var showcaseMode: Boolean = true
        private set
    var showcaseSplitMode: Boolean = false
        private set
    @Volatile var showcaseSilhouette: Boolean = false
        private set
    var showcaseCars: MutableList<CarSpec> = mutableListOf(Catalog.findCarById("sakura-drift"))
    @Volatile var showcaseYawOffset: Float = 0.65f
    @Volatile var showcasePitchOffset: Float = 0.24f
    @Volatile var showcaseTurntableAngle: Float = 0f
    @Volatile private var showcaseDragPauseTimer: Float = 0f
    var showcaseTime: Float = 0f
        private set
    @Volatile var showcaseWheelSpin: Float = 0f
    @Volatile var showcaseWheelVel: Float = 0f
    @Volatile var showcaseThrottle: Float = 0f
    @Volatile var showcaseBrake: Float = 0f
    @Volatile var showcaseCarX: Float = 0f
    @Volatile var showcaseCarZ: Float = 0f
    @Volatile var showcaseCarHeading: Float = 0f
    @Volatile var showcaseDoorOpen: Float = 0f
    private enum class ShowcaseTransPhase { IDLE, ALIGNING, EXITING, ENTERING }
    @Volatile private var showcaseTransPhase: ShowcaseTransPhase = ShowcaseTransPhase.IDLE
    private var showcaseTransTimer: Float = 0f
    private var pendingShowcaseCar: CarSpec? = null
    private var pendingShowcaseSilhouette: Boolean = false
    private var showcaseStartAngle: Float = 0f

    // Racers & World Objects
    val racers = mutableListOf<RacerState>()
    val trafficCars = mutableListOf<TrafficPhysicsState>()
    val pickups = mutableListOf<PowerUpPickup>()
    val projectiles = mutableListOf<ProjectileState>()
    val ruralAnimals = mutableListOf<RuralAnimalState>()
    val careerRings = mutableListOf<CareerRingState>()
    val brokenObstacleIndices = HashSet<Int>()
    val brokenSignIndices = HashSet<Int>()
    val knockedProps = mutableListOf<KnockedPropState>()

    // Particles & VFX
    val particles = mutableListOf<ParticleData>()
    val smokeParticles = mutableListOf<ParticleData>()
    val skidMarks = mutableListOf<SkidMarkData>()
    val shockwaves = mutableListOf<ShockwaveData>()
    val lightningBolts = mutableListOf<LightningBoltData>()
    val weatherFlakes = mutableListOf<WeatherFlakeData>()

    // Race Timing & State
    var raceTime: Float = 0f
        private set
    var countdownTimer: Float = 3f
        private set
    var countdownStep: Int = 3
        private set
    var countdownLabel: String = "3"
        private set
    private var finishCountdownTimer: Float = 0f
    private var lanFinishWaitRemaining: Float = -1f
    private var lastLanWaitBeepSec: Int = -1
    private var finishOrderCounter: Int = 0
    private var nextProjectileId = 1
    private var nextDroppedPickupId = 9000
    private var nextFeedId = 1
    private var nextPopupId = 1
    private var nextBannerId = 1

    // Camera per viewport (0..3)
    val cameraModes = Array(4) { CameraMode.BLUR_CLOSE }
    private val camSmooth = Array(4) { ViewportCameraSmooth() }

    // Player HUD transient popups/banners/feed
    private val combatFeed = mutableListOf<CombatFeedEntry>()
    private val combatFeedTimers = mutableListOf<Float>()
    private val viewportPopup = arrayOfNulls<HudPopupEvent>(4)
    private val viewportPopupTimer = FloatArray(4)
    private val viewportBanner = arrayOfNulls<ActivePowerUpBanner>(4)
    private var powerUpBannerLockUntil = 0f

    // Police & Cheats & Career
    private var policeActive = false
    private var trafficEnabled = false
    private var animalsEnabled = false
    private var powerUpsEnabled = true
    private var allowedPowerUps: List<PowerUpType> = PowerUpType.ALL_STANDARD
    private var powerUpRespawnRandom = true
    private var policePursuitStartTime = 0f
    private var lastPoliceRewardBonusTime = -999f
    private var stormLightningTimer = 3.5f
    private var lightningFlashAlpha = 0f
    private var hitstopTimer = 0f
    private var careerMissionSnapshot: CareerMissionSnapshot? = null
    private var careerHoldRankAccum = 0f
    private var careerHoldRankBest = 0f
    private var careerDriftAccum = 0f
    private var careerHitCount = 0f
    private var careerUseCount = 0f
    private var careerWreckCount = 0f
    private var careerRingCount = 0f

    // Split Screen config
    var splitConfig: SplitScreenConfig = SplitScreenConfig()
        private set
    private var splitTimeLimitRemaining = 0f
    private var splitGraceRemaining = -1f
    private var splitWinnerIndex: Int? = null

    // Cheats active for current race
    var cheatInfiniteNitro = false
    var cheatGodMode = false
    var cheatOneHitKo = false
    var cheatUnlockAll = false

    // Thread-safe inputs from UI/Controllers
    val touchStates = Array(4) { TouchControlState() }
    val splitTouchButtons = Array(4) { TouchControlState() }
    @Volatile var pressedKeys: Set<Int> = emptySet()
    val gamepadSteer = FloatArray(4)
    val gamepadThrottle = FloatArray(4)
    val gamepadBrake = FloatArray(4)

    @Volatile var mirrorRectPx: ScreenRectPx = ScreenRectPx()
    @Volatile var surfaceWidthPx: Int = 1280
    @Volatile var surfaceHeightPx: Int = 720

    private val commandQueue = ConcurrentLinkedQueue<() -> Unit>()
    private var hudEmitAccum = 0f
    private var hudDirty = true
    private var resultEmittedForRace = false

    init {
        initWeatherFlakes()
    }

    fun postCommand(block: () -> Unit) {
        commandQueue.add(block)
    }

    private fun initWeatherFlakes() {
        weatherFlakes.clear()
        for (i in 0 until 260) {
            weatherFlakes.add(
                WeatherFlakeData(
                    ox = (Random.nextFloat() - 0.5f) * 56f,
                    oy = Random.nextFloat() * 24f - 4f,
                    oz = (Random.nextFloat() - 0.5f) * 56f,
                    speedY = 8f + Random.nextFloat() * 14f,
                    swayPhase = Random.nextFloat() * 6.28f,
                    size = 0.7f + Random.nextFloat() * 0.8f
                )
            )
        }
    }

    fun rebuildTrack(trackId: String) {
        val spec = Catalog.findTrackById(trackId)
        currentTrackSpec = spec
        builtTrack = TrackMath.buildTrackData(
            spec.controlPoints,
            spec.roadWidth,
            360,
            BuildTrackOptions(
                viaductZones = spec.viaductZones,
                tunnelZones = spec.tunnelZones,
                loopZones = spec.loopZones,
                seedKey = spec.id,
                isPointToPoint = spec.isPointToPoint,
                includeStrategicBoostArrows = true,
                extraBoostArrows = spec.extraBoostArrows
            )
        )
        currentWeather = spec.defaultWeather
        onTrackChanged(currentTrackSpec, builtTrack)
    }

    fun resetTouchInputsInPlace(resetAutoAccel: Boolean = false) {
        for (i in 0 until 4) {
            touchStates[i].steer = 0f
            touchStates[i].throttle = false
            touchStates[i].brake = false
            touchStates[i].drift = false
            touchStates[i].lookBack = false
            splitTouchButtons[i].steer = 0f
            splitTouchButtons[i].throttle = false
            splitTouchButtons[i].brake = false
            splitTouchButtons[i].drift = false
            splitTouchButtons[i].lookBack = false
            if (resetAutoAccel) {
                touchStates[i].autoAccelerate = true
                splitTouchButtons[i].autoAccelerate = true
            }
            gamepadSteer[i] = 0f
            gamepadThrottle[i] = 0f
            gamepadBrake[i] = 0f
        }
        pressedKeys = emptySet()
    }

    fun clearLanRuntimeState() {
        isLanClientMode = false
        localPlayerIndex = 0
        localLanActiveSlot = 0
        pausedByName = null
        lanStatusBanner = null
        lanBannerTimer = 0f
        remoteLanInputs.clear()
        remoteLanInputRefs.clear()
        clientLerpTargets.clear()
        clientSnapshotTimeMs.clear()
        clientVisualSpeedMap.clear()
        clientLastPoseSeq = 0L
        physicsAccumulator = 0f
        lanWorldInterpolator.clear()
        incomingBinaryPoses.clear()
        incomingRaceSnapshots.clear()
        latestHostLanSnapshot.set(null)
        hostSnapshotRequestWorld.set(false)
        hostSnapshotPending.set(false)
        hostSnapshotAccum = 0f
        lastSentLanBanner = null
        lastSentLanPhase = GamePhase.TITLE
        lastSentLanProjCount = 0
        clientPrevGear = 1
        clientPrevDrifting = false
        clientPrevDriftTime = 0f
        clientPrevAirHeight = 0f
        clientPrevBoosting = false
        clientPrevShield = false
        for (i in 0 until 3) { clientPrevSlots[i] = null; clientPrevCharges[i] = 0 }
        pendingLanFeedEvents.clear()
        seenLanFeedIds.clear()
        clientSlotOverride = null
        clientSlotOverrideUntilMs = 0L
        smoothedNameplates.clear()
        lanHostPlayersMap.clear()
        hasLastMainCamVp = false
        lanFinishWaitRemaining = -1f
        lastLanWaitBeepSec = -1
    }

    private fun isLocalPrimaryRacer(r: RacerState): Boolean {
        if (!r.isPlayer) return false
        return when (raceMode) {
            RaceMode.LAN -> r.playerIndex == localPlayerIndex
            RaceMode.SPLIT -> true
            else -> r.playerIndex == 0
        }
    }

    private fun localAudioListener(refX: Float, refZ: Float): RacerState? {
        return when (raceMode) {
            RaceMode.LAN -> racers.firstOrNull { it.isPlayer && it.playerIndex == localPlayerIndex }
                ?: racers.firstOrNull { it.playerIndex == localPlayerIndex && !it.isPolice }
            RaceMode.SPLIT -> racers.filter { it.isPlayer }
                .minByOrNull { hypot(it.x - refX, it.z - refZ) }
            else -> racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }
        }
    }

    /** Returns (gain, pan) with strict hard cutoff beyond maxDist so distant opponents are completely silent. */
    private fun spatialGainAndPan(wx: Float, wz: Float, maxDist: Float): Pair<Float, Float> {
        val listener = localAudioListener(wx, wz) ?: return 0f to 0f
        val dx = wx - listener.x
        val dz = wz - listener.z
        val dist = hypot(dx, dz)
        if (dist >= maxDist) return 0f to 0f
        val t = (1f - dist / maxDist).coerceIn(0f, 1f)
        val gain = t * t
        val rx = cos(listener.heading)
        val rz = -sin(listener.heading)
        val pan = ((dx * rx + dz * rz) / max(8f, maxDist * 0.65f)).coerceIn(-0.8f, 0.8f)
        return gain to pan
    }

    fun shouldSendLanWorldSnapshot(hostTick: Int): Boolean {
        val hasFeed = synchronized(pendingLanFeedEvents) { pendingLanFeedEvents.isNotEmpty() }
        val phaseChanged = phase != lastSentLanPhase
        val bannerChanged = lanStatusBanner != lastSentLanBanner
        val projCount = projectiles.size
        val hasWorldActors = projCount > 0 || lastSentLanProjCount > 0 || trafficCars.isNotEmpty() || ruralAnimals.isNotEmpty()
        val send = phaseChanged || bannerChanged || hasFeed ||
            (hasWorldActors && hostTick % 6 == 0) ||
            (hostTick % 18 == 0)
        if (send) {
            lastSentLanPhase = phase
            lastSentLanBanner = lanStatusBanner
            lastSentLanProjCount = projCount
        }
        return send
    }

    fun enterMenuShowcase(carSpec: CarSpec, splitCars: List<CarSpec>? = null, silhouette: Boolean = false) {
        clearLanRuntimeState()
        postCommand {
            val prevFirst = showcaseCars.firstOrNull()
            val carChanged = !showcaseMode || prevFirst?.id != carSpec.id || prevFirst.paletteId != carSpec.paletteId || showcaseSilhouette != silhouette
            phase = GamePhase.TITLE
            showcaseMode = true
            showcaseSplitMode = splitCars != null
            showcaseSilhouette = silhouette && splitCars == null
            showcaseCars = (splitCars ?: listOf(carSpec)).toMutableList()
            showcaseTransPhase = ShowcaseTransPhase.IDLE
            showcaseTransTimer = 0f
            pendingShowcaseCar = null
            showcaseCarX = 0f
            showcaseCarZ = 0f
            showcaseDoorOpen = 0f
            showcaseCarHeading = showcaseTurntableAngle
            if (carChanged) {
                showcaseTime = 0f
            }
            finishCountdownTimer = 0f
            countdownTimer = 0f
            countdownLabel = ""
            resultEmittedForRace = false
            splitGraceRemaining = -1f
            clearLanRuntimeState()
            audio.updateEngine(false, 0f, false)
            audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
            audio.updatePoliceSiren(999f, false)
            hudDirty = true
        }
    }

    /**
     * Smooth showroom car swap: turntable stops & aligns nose toward the South garage door (+Z),
     * rolling door lifts, current car drives out, then the new car rolls in onto the turntable.
     */
    fun transitionShowcaseCar(carSpec: CarSpec, silhouette: Boolean = false) {
        clearLanRuntimeState()
        postCommand {
            val prevFirst = showcaseCars.firstOrNull()
            val alreadyIdleSameCar = showcaseMode &&
                !showcaseSplitMode &&
                showcaseTransPhase == ShowcaseTransPhase.IDLE &&
                prevFirst?.id == carSpec.id &&
                prevFirst.paletteId == carSpec.paletteId &&
                showcaseSilhouette == silhouette
            if (alreadyIdleSameCar) return@postCommand

            phase = GamePhase.TITLE
            showcaseMode = true
            showcaseSplitMode = false
            pendingShowcaseCar = carSpec
            pendingShowcaseSilhouette = silhouette

            if (prevFirst == null || showcaseCars.isEmpty()) {
                showcaseCars = mutableListOf(carSpec)
                showcaseSilhouette = silhouette
                showcaseTime = 0f
                showcaseTransPhase = ShowcaseTransPhase.ENTERING
                showcaseTransTimer = 0f
                showcaseCarX = 14.4f
                showcaseCarZ = 0f
                showcaseCarHeading = -PI.toFloat() * 0.5f
                showcaseTurntableAngle = -PI.toFloat() * 0.5f
                showcaseDoorOpen = 1f
                audio.playShowcaseCarEnter()
            } else {
                // If already exiting/entering, update the incoming target smoothly without restarting
                if (showcaseTransPhase == ShowcaseTransPhase.IDLE) {
                    showcaseStartAngle = showcaseTurntableAngle
                    showcaseTransPhase = ShowcaseTransPhase.ALIGNING
                    showcaseTransTimer = 0f
                    audio.playShowcaseStop()
                }
            }
            finishCountdownTimer = 0f
            countdownTimer = 0f
            countdownLabel = ""
            resultEmittedForRace = false
            splitGraceRemaining = -1f
            audio.updateEngine(false, 0f, false)
            audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
            audio.updatePoliceSiren(999f, false)
            hudDirty = true
        }
    }

    fun releaseMenuShowcase() {
        clearLanRuntimeState()
        postCommand {
            showcaseCars.clear()
            showcaseSplitMode = false
            showcaseSilhouette = false
            racers.clear()
            trafficCars.clear()
            pickups.clear()
            projectiles.clear()
            ruralAnimals.clear()
            careerRings.clear()
            brokenObstacleIndices.clear()
            brokenSignIndices.clear()
            knockedProps.clear()
            particles.clear()
            smokeParticles.clear()
            skidMarks.clear()
            shockwaves.clear()
            lightningBolts.clear()
            combatFeed.clear()
            combatFeedTimers.clear()
            phase = GamePhase.TITLE
            showcaseMode = true
            clearLanRuntimeState()
            audio.updateEngine(false, 0f, false)
            audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
            audio.updatePoliceSiren(999f, false)
            hudDirty = true
        }
    }

    fun releaseRaceEntities() {
        clearLanRuntimeState()
        postCommand {
            racers.clear()
            trafficCars.clear()
            pickups.clear()
            projectiles.clear()
            ruralAnimals.clear()
            careerRings.clear()
            brokenObstacleIndices.clear()
            brokenSignIndices.clear()
            knockedProps.clear()
            particles.clear()
            smokeParticles.clear()
            skidMarks.clear()
            shockwaves.clear()
            lightningBolts.clear()
            combatFeed.clear()
            combatFeedTimers.clear()
            builtTrack = BuiltTrack(
                samples = emptyList(),
                totalLength = 0f,
                roadWidth = currentTrackSpec.roadWidth,
                isPointToPoint = currentTrackSpec.isPointToPoint,
                bounds = TrackBounds2D(0f, 0f, 0f, 0f),
                gantryPillars = emptyList(),
                roadsideObstacles = emptyList(),
                curveSigns = emptyList(),
                boostArrows = emptyList(),
                loopZones = emptyList()
            )
            phase = GamePhase.TITLE
            showcaseMode = true
            clearLanRuntimeState()
            hudDirty = true
        }
    }

    fun rotateShowcase(deltaYaw: Float, deltaPitch: Float) {
        showcaseYawOffset += deltaYaw
        showcasePitchOffset = (showcasePitchOffset + deltaPitch).coerceIn(0.08f, 0.50f)
        showcaseDragPauseTimer = 2.0f
    }

    fun startRace(
        mode: RaceMode,
        playerCar: CarSpec,
        trackId: String,
        laps: Int,
        weather: WeatherType?,
        diff: DifficultyLevel,
        traffic: Boolean,
        police: Boolean,
        animals: Boolean,
        powerUpsOn: Boolean,
        allowedPups: List<PowerUpType>,
        missionSpec: CareerMissionSpec?,
        splitCfg: SplitScreenConfig? = null,
        prebuiltSpec: TrackSpec? = null,
        prebuiltTrackData: BuiltTrack? = null
    ) {
        clearLanRuntimeState()
        postCommand {
            // Strictly guarantee no leftover LAN multiplayer flags bleed into solo/split modes
            clearLanRuntimeState()
            if (prebuiltSpec != null && prebuiltTrackData != null) {
                currentTrackSpec = prebuiltSpec
                builtTrack = prebuiltTrackData
            } else if (currentTrackSpec.id != trackId || builtTrack.samples.isEmpty()) {
                showcaseMode = false
                rebuildTrack(trackId)
            }
            raceMode = mode
            difficulty = diff
            totalLaps = if (builtTrack.isPointToPoint) 1 else laps.coerceIn(3, 9)
            currentWeather = weather ?: if (mode == RaceMode.CAREER) {
                CareerMissions.pickRandomCareerWeather(currentTrackSpec)
            } else currentTrackSpec.defaultWeather

            showcaseMode = false
            showcaseSplitMode = false
            phase = GamePhase.PLAYING
            raceTime = 0f
            countdownTimer = 3.2f
            countdownStep = 3
            countdownLabel = "3"
            finishCountdownTimer = 0f
            finishOrderCounter = 0
            resultEmittedForRace = false

            trafficEnabled = traffic || mode == RaceMode.STREET
            policeEnabledFlags(police || mode == RaceMode.STREET)
            animalsEnabled = animals || currentTrackSpec.theme == TrackTheme.SERRA_RASTRO
            powerUpsEnabled = powerUpsOn
            allowedPowerUps = if (allowedPups.isEmpty()) PowerUpType.ALL_STANDARD else allowedPups
            powerUpRespawnRandom = splitCfg?.powerUpRespawnRandom ?: true
            if (splitCfg != null) {
                splitConfig = splitCfg
                splitTimeLimitRemaining = if (splitCfg.subMode == SplitScreenSubMode.TIME_ATTACK) {
                    (splitCfg.timeLimitSec.takeIf { it > 0 } ?: 120).toFloat()
                } else 0f
                splitGraceRemaining = -1f
                splitWinnerIndex = null
            }

            racers.clear()
            trafficCars.clear()
            pickups.clear()
            projectiles.clear()
            ruralAnimals.clear()
            careerRings.clear()
            brokenObstacleIndices.clear()
            brokenSignIndices.clear()
            knockedProps.clear()
            particles.clear()
            smokeParticles.clear()
            skidMarks.clear()
            shockwaves.clear()
            lightningBolts.clear()
            combatFeed.clear()
            combatFeedTimers.clear()
            for (i in 0 until 4) {
                viewportPopup[i] = null
                viewportPopupTimer[i] = 0f
                viewportBanner[i] = null
                camSmooth[i] = ViewportCameraSmooth()
                cameraModes[i] = CameraMode.BLUR_CLOSE
            }
            resetTouchInputsInPlace(resetAutoAccel = false)
            physicsAccumulator = 0f
            VehiclePhysics.resetPoliceBoostState()

            // Build Grid
            val samples = builtTrack.samples
            val startIdx = if (builtTrack.isPointToPoint) TrackMath.getP2PStartArchIdx(samples.size) else 0
            val roadW = builtTrack.roadWidth
            val gridCols = 2

            if (mode == RaceMode.SPLIT) {
                val pCount = splitConfig.playerCount.coerceIn(2, 4)
                val aiCount = splitConfig.aiCount.coerceIn(0, 10)
                val baseCar = Catalog.findCarById(splitConfig.players.first().carId)
                val oppSpecs = Catalog.buildGridOpponentSpecs(baseCar, max(1, aiCount))
                var slotIdx = 0

                for (p in 0 until pCount) {
                    val pCfg = splitConfig.players.getOrElse(p) { SplitPlayerConfig(p, "Jogador ${p + 1}", baseCar.id) }
                    val rawCar = Catalog.findCarById(pCfg.carId)
                    val paintedCar = Catalog.applyCarColorPalette(rawCar, pCfg.paletteId)
                    val normalized = VehiclePhysics.normalizeSpecForRaceClass(paintedCar, splitConfig.category)
                    racers.add(
                        createGridRacer(
                            id = "player_$p",
                            name = pCfg.name,
                            countryCode = CountryCode.BR,
                            isPlayer = true,
                            playerIndex = p,
                            isRival = false,
                            spec = normalized,
                            gridSlot = slotIdx++,
                            startIdx = startIdx,
                            roadW = roadW,
                            aiIndex = 0
                        )
                    )
                }
                val roster = Catalog.getRacerProfilesForMode(mode == RaceMode.STREET)
                for (a in 0 until aiCount) {
                    val dr = roster[a % roster.size]
                    val oppSpec = VehiclePhysics.normalizeSpecForRaceClass(oppSpecs[a], splitConfig.category)
                    racers.add(
                        createGridRacer(
                            id = "ai_$a",
                            name = dr.name,
                            countryCode = dr.countryCode,
                            isPlayer = false,
                            playerIndex = -1,
                            isRival = a == 0,
                            spec = oppSpec,
                            gridSlot = slotIdx++,
                            startIdx = startIdx,
                            roadW = roadW,
                            aiIndex = a
                        )
                    )
                }
            } else {
                val oppCount = 11
                val oppSpecs = Catalog.buildGridOpponentSpecs(playerCar, oppCount)
                val roster = Catalog.getRacerProfilesForMode(mode == RaceMode.STREET)
                for (a in 0 until oppCount) {
                    val dr = roster[a % roster.size]
                    racers.add(
                        createGridRacer(
                            id = "ai_$a",
                            name = dr.name,
                            countryCode = dr.countryCode,
                            isPlayer = false,
                            playerIndex = -1,
                            isRival = a == 0,
                            spec = oppSpecs[a],
                            gridSlot = a,
                            startIdx = startIdx,
                            roadW = roadW,
                            aiIndex = a
                        )
                    )
                }
                // Player starts P12 (last grid slot) or P8 for dramatic overtakes
                racers.add(
                    createGridRacer(
                        id = "player_0",
                        name = "Você",
                        countryCode = CountryCode.BR,
                        isPlayer = true,
                        playerIndex = 0,
                        isRival = false,
                        spec = playerCar,
                        gridSlot = oppCount,
                        startIdx = startIdx,
                        roadW = roadW,
                        aiIndex = 0
                    )
                )
            }

            if (powerUpsEnabled && !currentTrackSpec.disablePowerUps && (mode != RaceMode.SPLIT || splitConfig.subMode != SplitScreenSubMode.PURE_RACE)) {
                spawnTrackPickups()
            }
            if (trafficEnabled) {
                spawnStreetTraffic()
            }
            if (policeActive) {
                spawnPoliceCruisers()
            }
            if (animalsEnabled) {
                spawnRuralAnimals()
            }
            setupCareerMission(missionSpec)

            TrackMath.computeRaceRankings(racers)
            audio.setMusicTheme(currentTrackSpec.id)
            audio.setPlayerCar(racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }?.carSpec)
            audio.playCountdownBeep(finalGo = false)
            hudDirty = true
        }
    }

    private fun policeEnabledFlags(enabled: Boolean) {
        policeActive = enabled
    }

    private fun createGridRacer(
        id: String,
        name: String,
        countryCode: CountryCode,
        isPlayer: Boolean,
        playerIndex: Int,
        isRival: Boolean,
        spec: CarSpec,
        gridSlot: Int,
        startIdx: Int,
        roadW: Float,
        aiIndex: Int
    ): RacerState {
        val samples = builtTrack.samples
        val n = samples.size
        val row = gridSlot / 2
        val col = gridSlot % 2
        val backSteps = (row + 1) * 3
        val idx = if (builtTrack.isPointToPoint) max(0, startIdx - backSteps) else ((startIdx - backSteps) % n + n) % n
        val s = samples[idx]
        val lane = if (col == 0) -roadW * 0.22f else roadW * 0.22f
        val metrics = VehiclePhysics.computeVehicleMetrics(spec.stats, spec.bodyStyle, spec.engineTorqueMult)
        val role = if (!isPlayer) AiController.assignAiGridRole(aiIndex, difficulty) else null

        val r = RacerState(
            id = id,
            name = name,
            countryCode = countryCode,
            isPlayer = isPlayer,
            playerIndex = playerIndex,
            isRival = role?.isRival ?: isRival,
            carSpec = spec,
            colorHex = spec.primaryHex,
            x = s.x + s.rx * lane,
            y = s.y,
            z = s.z + s.rz * lane,
            heading = atan2(s.tx, s.tz),
            massKg = metrics.massKg,
            hp = metrics.maxHp,
            maxHp = metrics.maxHp,
            ghostHp = metrics.maxHp,
            trackIndex = idx,
            progress = idx.toFloat() / max(1, n),
            lap = if (!builtTrack.isPointToPoint && idx > n / 2) 0 else 1,
            aiTier = role?.aiTier ?: AiTier.MIDFIELD,
            aiPaceFactor = role?.aiPaceFactor ?: 1f,
            aiLearningRate = role?.aiLearningRate ?: 0.2f,
            aiLaunchDelay = if (!isPlayer && role?.aiTier == AiTier.BACKMARKER) 0.35f + Random.nextFloat() * 0.4f else 0f
        )
        // Rolling grid initial cruise speed
        r.speed = 18f
        r.vx = sin(r.heading) * r.speed
        r.vz = cos(r.heading) * r.speed
        r.autopilotTimer = if (isPlayer) 3.2f else 0f
        return r
    }

    fun getCurrentPickupTypes(): List<PowerUpType> = pickups.map { it.type }

    private fun spawnTrackPickups(forcedTypes: List<PowerUpType>? = null) {
        val samples = builtTrack.samples
        val n = samples.size
        val lanes = floatArrayOf(-builtTrack.roadWidth * 0.26f, 0f, builtTrack.roadWidth * 0.26f)
        val count = (builtTrack.totalLength / 310f).toInt().coerceIn(5, 9) + 3
        var idGen = 1
        var typeIdx = 0
        for (k in 1..count) {
            val frac = if (builtTrack.isPointToPoint) {
                val t = if (count <= 1) 0.5f else (k - 1).toFloat() / (count - 1).toFloat()
                0.14f + t * (0.87f - 0.14f)
            } else {
                k.toFloat() / (count + 1)
            }
            val idx = ((frac * n).toInt()).coerceIn(0, n - 1)
            val s = samples[idx]
            if (s.inLoop) continue
            for (l in lanes) {
                val pType = forcedTypes?.getOrNull(typeIdx) ?: pickRandomPowerUpType()
                typeIdx++
                pickups.add(
                    PowerUpPickup(
                        id = idGen++,
                        type = pType,
                        trackIndex = idx,
                        arcDist = s.arcLength,
                        lane = l,
                        x = s.x + s.rx * l,
                        y = s.y,
                        z = s.z + s.rz * l,
                        rotPhase = Random.nextFloat() * 6.28f
                    )
                )
            }
        }
    }

    private fun pickRandomPowerUpType(): PowerUpType =
        VehiclePhysics.pickWeightedPowerUpType(allowedPowerUps, currentWeather)

    private fun spawnStreetTraffic() {
        val count = 16
        val samples = builtTrack.samples
        val n = samples.size
        val trafficPool = Catalog.getCarsByCategory(CarCategoryId.BRAZUKA) + Catalog.getCarsByCategory(CarCategoryId.D)
        val halfW = builtTrack.roadWidth * 0.5f
        for (i in 0 until count) {
            val frac = 0.08f + (i.toFloat() / count) * 0.78f
            val idx = (frac * (n - 1)).toInt().coerceIn(0, n - 1)
            val spec = trafficPool[i % trafficPool.size]
            val lane = if (i % 2 == 0) -halfW * 0.45f else halfW * 0.45f
            val baseSpd = 16f + (i % 4) * 3.5f
            trafficCars.add(VehiclePhysics.createTrafficPhysicsState(i + 1, builtTrack, idx, lane, baseSpd, spec, spec.primaryHex))
        }
    }

    private fun spawnPoliceCruisers() {
        val samples = builtTrack.samples
        val n = samples.size
        val policeSpec = Catalog.POLICE_RANGER_SPEC
        val metrics = VehiclePhysics.computeVehicleMetrics(policeSpec.stats, policeSpec.bodyStyle, policeSpec.engineTorqueMult)
        for (p in 0 until 3) {
            val frac = 0.25f + p * 0.25f
            val idx = (frac * (n - 1)).toInt().coerceIn(0, n - 1)
            val s = samples[idx]
            val lane = builtTrack.roadWidth * 0.5f - 1.65f
            val unit = RacerState(
                id = "police_$p",
                name = "Viatura ${p + 1}",
                countryCode = CountryCode.BR,
                isPlayer = false,
                playerIndex = -1,
                isPolice = true,
                policeBehavior = PoliceBehavior.PATROL,
                policeAnchorIndex = idx,
                carSpec = policeSpec,
                colorHex = policeSpec.primaryHex,
                x = s.x + s.rx * lane,
                y = s.y,
                z = s.z + s.rz * lane,
                heading = atan2(s.tx, s.tz),
                massKg = metrics.massKg,
                hp = metrics.maxHp * 1.35f,
                maxHp = metrics.maxHp * 1.35f,
                ghostHp = metrics.maxHp * 1.35f,
                trackIndex = idx,
                progress = idx.toFloat() / max(1, n)
            )
            unit.speed = 11f
            unit.vx = sin(unit.heading) * unit.speed
            unit.vz = cos(unit.heading) * unit.speed
            racers.add(unit)
        }
    }

    private fun spawnRuralAnimals() {
        val samples = builtTrack.samples
        val n = samples.size
        val kinds = AnimalKind.entries
        var idGen = 1
        for (i in 0 until 8) {
            val prog = 0.14f + (i / 8f) * 0.7f
            if (!VehiclePhysics.canSpawnAnimalOnTrack(currentTrackSpec, prog, allowExtra = true)) continue
            val idx = (prog * (n - 1)).toInt().coerceIn(0, n - 1)
            val s = samples[idx]
            val dir = if (i % 2 == 0) 1 else -1
            val startLat = -dir * (builtTrack.roadWidth * 0.5f + 2.4f)
            ruralAnimals.add(
                RuralAnimalState(
                    id = idGen++,
                    kind = kinds[i % kinds.size],
                    arcDist = s.arcLength,
                    trackIndex = idx,
                    x = s.x + s.rx * startLat,
                    y = s.y,
                    z = s.z + s.rz * startLat,
                    heading = atan2(s.rx * dir, s.rz * dir),
                    lat = startLat,
                    dir = dir,
                    speed = 4.8f + (i % 3) * 1.5f
                )
            )
        }
    }

    private fun setupCareerMission(spec: CareerMissionSpec?) {
        careerHoldRankAccum = 0f
        careerHoldRankBest = 0f
        careerDriftAccum = 0f
        careerHitCount = 0f
        careerUseCount = 0f
        careerWreckCount = 0f
        careerRingCount = 0f
        if (raceMode != RaceMode.CAREER || spec == null) {
            careerMissionSnapshot = null
            return
        }
        careerMissionSnapshot = CareerMissions.makeInitialMissionSnapshot(spec, difficulty)
        if (spec.type == CareerMissionType.RINGS) {
            val ringGoal = spec.targetValue.toInt().coerceAtLeast(6)
            val spawnTotal = ringGoal + 4
            val samples = builtTrack.samples
            val n = samples.size
            for (i in 0 until spawnTotal) {
                val frac = 0.1f + (i.toFloat() / spawnTotal) * 0.78f
                val idx = (frac * (n - 1)).toInt().coerceIn(0, n - 1)
                val s = samples[idx]
                if (s.inLoop) continue
                val lane = ((i % 3) - 1) * (builtTrack.roadWidth * 0.24f)
                careerRings.add(
                    CareerRingState(
                        id = i + 1,
                        arcDist = s.arcLength,
                        laneOffset = lane,
                        x = s.x + s.rx * lane,
                        y = s.y + 2.4f,
                        z = s.z + s.rz * lane,
                        rotY = atan2(s.tx, s.tz)
                    )
                )
            }
        }
    }

    fun togglePause() {
        postCommand {
            if (phase == GamePhase.PLAYING) {
                phase = GamePhase.PAUSED
                audio.updateEngine(false, 0f, false)
                audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
                audio.updatePoliceSiren(999f, false)
                haptics?.cancel()
                hudDirty = true
            } else if (phase == GamePhase.PAUSED) {
                phase = GamePhase.PLAYING
                hudDirty = true
            }
        }
    }

    fun setInBackground(inBackground: Boolean, pauseActiveRace: Boolean = true) {
        isInBackground = inBackground
        if (inBackground) {
            postCommand {
                audio.updateEngine(false, 0f, false)
                audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
                audio.updatePoliceSiren(999f, false)
                haptics?.cancel()
                if (pauseActiveRace && phase == GamePhase.PLAYING) {
                    phase = GamePhase.PAUSED
                    pausedByName = null
                    hudDirty = true
                }
            }
        }
    }

    fun setPausedGlobal(paused: Boolean, byName: String?) {
        postCommand {
            if (paused) {
                if (phase == GamePhase.PLAYING || phase == GamePhase.FINISHING) {
                    phase = GamePhase.PAUSED
                    pausedByName = byName
                    audio.updateEngine(false, 0f, false)
                    audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
                    audio.updatePoliceSiren(999f, false)
                    haptics?.cancel()
                    hudDirty = true
                }
            } else {
                if (phase == GamePhase.PAUSED) {
                    phase = GamePhase.PLAYING
                    pausedByName = null
                    hudDirty = true
                }
            }
        }
    }

    fun showLanBanner(text: String) {
        postCommand {
            lanStatusBanner = text
            lanBannerTimer = 4.5f
            hudDirty = true
        }
    }

    fun setRemoteLanInput(slot: Int, input: LanInputFrame) {
        remoteLanInputRefs.getOrPut(slot) { AtomicReference(input) }.set(input)
        remoteLanInputs[slot] = input
    }

    fun applyRemoteLanPowerUpAction(slot: Int, action: String, pupSlot: Int, backward: Boolean?) {
        postCommand {
            val racer = racers.firstOrNull { it.isRemoteLanHuman && it.playerIndex == slot } ?: return@postCommand
            when (action) {
                "slot" -> if (pupSlot in 0..2 && racer.slots[pupSlot] != null) racer.activeSlot = pupSlot
                "fire" -> {
                    if (pupSlot in 0..2 && racer.slots[pupSlot] != null) racer.activeSlot = pupSlot
                    activatePowerUp(racer, backward)
                }
                "drop" -> {
                    if (pupSlot in 0..2 && racer.slots[pupSlot] != null) racer.activeSlot = pupSlot
                    dropPowerUp(slot)
                }
            }
            hudDirty = true
        }
    }

    fun convertLanRacerToAi(slotIndex: Int, notice: String) {
        postCommand {
            val r = racers.firstOrNull { it.playerIndex == slotIndex && it.isRemoteLanHuman }
            if (r != null) {
                r.isRemoteLanHuman = false
                r.isPlayer = false
                r.aiReplacedDisconnected = true
                remoteLanInputs.remove(slotIndex)
            }
            lanStatusBanner = notice
            lanBannerTimer = 5.0f
            hudDirty = true
        }
    }

    fun restoreLanRacerToHuman(slotIndex: Int, notice: String) {
        postCommand {
            val r = racers.firstOrNull { it.playerIndex == slotIndex && !it.isPolice }
            if (r != null && !isLanClientMode && slotIndex != 0) {
                r.isPlayer = true
                r.isRemoteLanHuman = true
                r.aiReplacedDisconnected = false
                remoteLanInputs.remove(slotIndex)
            } else if (r != null && isLanClientMode) {
                r.aiReplacedDisconnected = false
            }
            lanStatusBanner = notice
            lanBannerTimer = 5.0f
            hudDirty = true
        }
    }

    fun resumeLanClientAfterReconnect(
        localSlot: Int,
        paused: Boolean,
        pausedBy: String?,
        notice: String
    ) {
        postCommand {
            raceMode = RaceMode.LAN
            localPlayerIndex = localSlot.coerceIn(0, 3)
            isLanClientMode = true
            showcaseMode = false
            phase = if (paused) GamePhase.PAUSED else GamePhase.PLAYING
            pausedByName = if (paused) pausedBy else null
            lanStatusBanner = notice
            lanBannerTimer = 4.5f
            hudDirty = true
        }
    }

    fun startLanRace(
        config: LanRoomConfig,
        players: List<LanPlayerSlot>,
        localSlot: Int,
        isClient: Boolean,
        prebuiltSpec: TrackSpec? = null,
        prebuiltTrackData: BuiltTrack? = null,
        forcedPickupTypes: List<PowerUpType>? = null
    ) {
        postCommand {
            showcaseMode = false
            showcaseSplitMode = false
            if (prebuiltSpec != null && prebuiltTrackData != null) {
                currentTrackSpec = prebuiltSpec
                builtTrack = prebuiltTrackData
            } else {
                rebuildTrack(config.trackId)
            }
            raceMode = RaceMode.LAN
            difficulty = config.difficulty
            totalLaps = if (builtTrack.isPointToPoint) 1 else config.laps.coerceIn(3, 9)
            currentWeather = config.weather ?: currentTrackSpec.defaultWeather
            localPlayerIndex = localSlot.coerceIn(0, 3)
            localLanActiveSlot = 0
            isLanClientMode = isClient
            pausedByName = null
            lanStatusBanner = null
            lanBannerTimer = 0f
            remoteLanInputs.clear()
            remoteLanInputRefs.clear()
            clientLerpTargets.clear()
            clientSnapshotTimeMs.clear()
            clientVisualSpeedMap.clear()
            clientLastPoseSeq = 0L
            physicsAccumulator = 0f
            lanWorldInterpolator.clear()
            incomingBinaryPoses.clear()
            incomingRaceSnapshots.clear()
            latestHostLanSnapshot.set(null)
            hostSnapshotRequestWorld.set(false)
            hostSnapshotPending.set(false)
            hostSnapshotAccum = 0f
            lastSentLanBanner = null
            lastSentLanPhase = GamePhase.TITLE
            lastSentLanProjCount = 0
            clientPrevGear = 1
            clientPrevDrifting = false
            clientPrevDriftTime = 0f
            clientPrevAirHeight = 0f
            clientPrevBoosting = false
            for (i in 0 until 3) { clientPrevSlots[i] = null; clientPrevCharges[i] = 0 }
            pendingLanFeedEvents.clear()
            seenLanFeedIds.clear()
            clientSlotOverride = null
            clientSlotOverrideUntilMs = 0L
            smoothedNameplates.clear()
            lanHostPlayersMap.clear()
            players.forEach { lanHostPlayersMap[it.slotIndex] = it.isHost }

            phase = GamePhase.PLAYING
            raceTime = 0f
            countdownTimer = 3.2f
            countdownStep = 3
            countdownLabel = "3"
            finishCountdownTimer = 0f
            lanFinishWaitRemaining = -1f
            lastLanWaitBeepSec = -1
            finishOrderCounter = 0
            resultEmittedForRace = false

            trafficEnabled = config.trafficEnabled
            policeEnabledFlags(config.policeEnabled)
            animalsEnabled = config.animalsEnabled
            powerUpsEnabled = config.powerUpsEnabled
            allowedPowerUps = PowerUpType.ALL_STANDARD
            powerUpRespawnRandom = true

            racers.clear()
            trafficCars.clear()
            pickups.clear()
            projectiles.clear()
            ruralAnimals.clear()
            careerRings.clear()
            brokenObstacleIndices.clear()
            brokenSignIndices.clear()
            knockedProps.clear()
            particles.clear()
            smokeParticles.clear()
            skidMarks.clear()
            shockwaves.clear()
            lightningBolts.clear()
            combatFeed.clear()
            combatFeedTimers.clear()
            for (i in 0 until 4) {
                viewportPopup[i] = null
                viewportPopupTimer[i] = 0f
                viewportBanner[i] = null
                camSmooth[i] = ViewportCameraSmooth()
                cameraModes[i] = CameraMode.BLUR_CLOSE
            }
            resetTouchInputsInPlace(resetAutoAccel = false)
            VehiclePhysics.resetPoliceBoostState()

            val samples = builtTrack.samples
            val startIdx = if (builtTrack.isPointToPoint) TrackMath.getP2PStartArchIdx(samples.size) else 0
            val roadW = builtTrack.roadWidth
            val sortedPlayers = players.sortedBy { it.slotIndex }
            val hostCarRef = Catalog.findCarById(sortedPlayers.firstOrNull()?.carId ?: "fusca-1600")
            val aiCount = config.aiCount.coerceIn(0, 8)
            val oppSpecs = Catalog.buildGridOpponentSpecs(hostCarRef, max(1, aiCount))
            val roster = Catalog.getRacerProfilesForMode(config.category == CarCategoryId.BRAZUKA)
            var gridSlot = 0

            for (a in 0 until aiCount) {
                val dr = roster[a % roster.size]
                val normAi = VehiclePhysics.normalizeSpecForRaceClass(oppSpecs[a % oppSpecs.size], config.category)
                racers.add(
                    createGridRacer(
                        id = "ai_$a",
                        name = dr.name,
                        countryCode = dr.countryCode,
                        isPlayer = false,
                        playerIndex = -1,
                        isRival = a == 0,
                        spec = normAi,
                        gridSlot = gridSlot++,
                        startIdx = startIdx,
                        roadW = roadW,
                        aiIndex = a
                    )
                )
            }

            sortedPlayers.forEach { p ->
                val rawCar = Catalog.findCarById(p.carId)
                val painted = Catalog.applyCarColorPalette(rawCar, p.paletteId)
                val normCar = VehiclePhysics.normalizeSpecForRaceClass(painted, config.category)
                val r = createGridRacer(
                    id = "lan_${p.slotIndex}",
                    name = p.name,
                    countryCode = CountryCode.BR,
                    isPlayer = !p.isAiControlled,
                    playerIndex = p.slotIndex,
                    isRival = false,
                    spec = normCar,
                    gridSlot = gridSlot++,
                    startIdx = startIdx,
                    roadW = roadW,
                    aiIndex = p.slotIndex
                )
                r.isRemoteLanHuman = !isClient && p.slotIndex != 0 && !p.isAiControlled
                r.aiReplacedDisconnected = p.isAiControlled
                racers.add(r)
            }

            if (powerUpsEnabled && !currentTrackSpec.disablePowerUps) spawnTrackPickups(forcedPickupTypes)
            if (!isClient) {
                if (trafficEnabled) spawnStreetTraffic()
                if (policeActive) spawnPoliceCruisers()
                if (animalsEnabled) spawnRuralAnimals()
            }

            racers.forEach { it.snapRenderPose() }
            TrackMath.computeRaceRankings(racers)
            audio.setMusicTheme(currentTrackSpec.id)
            audio.setPlayerCar(racers.firstOrNull { it.playerIndex == localPlayerIndex && !it.isPolice }?.carSpec)
            audio.playCountdownBeep(finalGo = false)
            hudDirty = true
        }
    }

    fun consumeLocalLanInput(): LanInputFrame {
        val ts = touchStates[0]
        var throttle = if (ts.autoAccelerate && !ts.brake) 1f else if (ts.throttle) 1f else 0f
        var brake = if (ts.brake) 1f else 0f
        var steer = ts.steer.coerceIn(-1f, 1f)
        var drift = ts.drift

        // Hardware USB / Bluetooth Gamepad (same parity as readHumanInput)
        if (abs(gamepadSteer[0]) > 0.08f) steer = gamepadSteer[0].coerceIn(-1f, 1f)
        if (gamepadThrottle[0] > 0.05f) throttle = max(throttle, gamepadThrottle[0])
        if (gamepadBrake[0] > 0.05f) brake = max(brake, gamepadBrake[0])

        // Hardware Keyboard (WASD / Arrows / Shift)
        val keys = pressedKeys
        if (keys.isNotEmpty()) {
            if (keys.contains(android.view.KeyEvent.KEYCODE_W) || keys.contains(android.view.KeyEvent.KEYCODE_DPAD_UP)) throttle = 1f
            if (keys.contains(android.view.KeyEvent.KEYCODE_S) || keys.contains(android.view.KeyEvent.KEYCODE_DPAD_DOWN)) brake = 1f
            if (keys.contains(android.view.KeyEvent.KEYCODE_A) || keys.contains(android.view.KeyEvent.KEYCODE_DPAD_LEFT)) steer -= 1f
            if (keys.contains(android.view.KeyEvent.KEYCODE_D) || keys.contains(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) steer += 1f
            if (keys.contains(android.view.KeyEvent.KEYCODE_SHIFT_LEFT)) drift = true
        }

        return LanInputFrame(
            throttle = throttle.coerceIn(0f, 1f),
            brake = brake.coerceIn(0f, 1f),
            steer = steer.coerceIn(-1f, 1f),
            drift = drift,
            activeSlot = localLanActiveSlot.coerceIn(0, 2)
        )
    }

    fun requestLanRaceSnapshot(includeWorld: Boolean = true, onBuilt: (LanRaceSnapshot) -> Unit) {
        postCommand {
            if (raceMode == RaceMode.LAN && !isLanClientMode && !showcaseMode) {
                onBuilt(buildLanRaceSnapshot(includeWorld))
            }
        }
    }

    /**
     * Lock-free snapshot handoff for the IO sync coroutine so it never blocks waiting on GLThread.
     */
    fun requestLatestHostLanSnapshot(includeWorld: Boolean): LanRaceSnapshot? {
        if (includeWorld) {
            hostSnapshotRequestWorld.set(true)
        }
        hostSnapshotPending.set(true)
        return latestHostLanSnapshot.getAndSet(null)
    }

    fun buildLanRaceSnapshot(includeWorld: Boolean = true): LanRaceSnapshot {
        val pickupMask = pickups.map { it.respawnTimer <= 0f }
        val rSnaps = racers.map { r ->
            LanRacerSnapshot(
                id = r.id,
                name = r.name,
                isPlayer = r.isPlayer,
                playerIndex = r.playerIndex,
                isRemoteLanHuman = r.isRemoteLanHuman,
                aiReplacedDisconnected = r.aiReplacedDisconnected,
                carId = r.carSpec.id,
                paletteId = r.carSpec.paletteId,
                colorHex = r.colorHex,
                x = r.x, y = r.y, z = r.z,
                vx = r.vx, vz = r.vz,
                heading = r.heading, pitch = r.bumpPitchX, roll = r.bumpTiltZ,
                speed = r.speed, steerVisual = r.steerAngle, airHeight = r.airHeight,
                drifting = r.drifting, driftDir = r.driftDir,
                boostTimer = r.boostTimer, shieldTimer = r.shieldTimer,
                hp = r.hp, maxHp = r.maxHp,
                lap = r.lap, rank = r.rank, progress = r.progress, totalDistance = r.totalDistance,
                finished = r.finished, finishTime = r.finishTime, bestLapTime = r.bestLapTime,
                wreckTimer = r.wreckTimer,
                wreckAttackerName = r.wreckAttackerName,
                wreckWeapon = r.wreckWeapon,
                fanScore = r.fanScore,
                rpmRatio = r.rpmRatio, gear = r.gear,
                onCurb = r.onCurb, inDraft = r.inDraft,
                activeSlot = r.activeSlot,
                slots = (0 until 3).map { r.slots[it] },
                slotCharges = (0 until 3).map { r.slotCharges[it] },
                lapTimes = r.lapTimes.toList(),
                topSpeedKmh = r.topSpeedKmh,
                kills = r.kills,
                wrecks = r.wrecks,
                weaponHits = r.weaponHits,
                powerUpsUsed = r.powerUpsUsed,
                totalDriftTime = r.totalDriftTime,
                damageTaken = r.damageTaken
            )
        }
        val pSnaps = if (includeWorld) {
            projectiles.asSequence().filter { it.alive }.take(40).map { p ->
                val pType = when (p.kind) {
                    ProjectileKind.SHUNT -> PowerUpType.SHUNT
                    ProjectileKind.BOLT -> PowerUpType.BOLT
                    ProjectileKind.MINE -> PowerUpType.MINE
                    ProjectileKind.SNOWBALL -> PowerUpType.SNOWBALL
                }
                LanProjectileSnapshot(
                    id = p.id.toString(),
                    type = pType,
                    ownerId = p.ownerId,
                    x = p.x, y = p.y, z = p.z,
                    vx = p.vx, vy = p.fallVel, vz = p.vz,
                    heading = p.heading,
                    life = p.life,
                    armed = p.isPlanted
                )
            }.toList()
        } else emptyList()
        val tSnaps = if (includeWorld) {
            trafficCars.take(30).map { tc ->
                LanTrafficSnapshot(
                    id = tc.id.toString(),
                    model = tc.spec.id,
                    colorHex = tc.colorHex,
                    x = tc.x, y = tc.y, z = tc.z,
                    heading = tc.heading,
                    speed = tc.speed,
                    isPolice = false,
                    sirenPhase = 0f
                )
            }
        } else emptyList()
        val aSnaps = if (includeWorld) {
            ruralAnimals.take(24).map { a ->
                LanAnimalSnapshot(
                    id = a.id.toString(),
                    species = a.kind.name,
                    x = a.x, y = a.y + a.airY, z = a.z,
                    heading = a.heading,
                    speed = a.speed,
                    spooked = a.state != AnimalMotionState.CROSSING
                )
            }
        } else emptyList()
        val feedOut = if (includeWorld) {
            synchronized(pendingLanFeedEvents) { pendingLanFeedEvents.toList() }
        } else emptyList()
        val effectiveCountdown = if (lanFinishWaitRemaining > 0f) lanFinishWaitRemaining else finishCountdownTimer
        return LanRaceSnapshot(
            seq = ++lanSnapshotSeq,
            phase = phase,
            raceTime = raceTime,
            countdownStep = countdownStep,
            countdownLabel = countdownLabel,
            finishCountdown = effectiveCountdown,
            pausedByName = pausedByName,
            statusBanner = lanStatusBanner,
            activePickupMask = pickupMask,
            racers = rSnaps,
            projectiles = pSnaps,
            traffic = tSnaps,
            animals = aSnaps,
            feedEvents = feedOut,
            includeWorld = includeWorld
        )
    }

    fun applyLanBinaryPose(pose: LanCodec.BinaryPosePacket) {
        if (!isLanClientMode || raceMode != RaceMode.LAN) return
        val nowMs = android.os.SystemClock.elapsedRealtime()
        incomingBinaryPoses.offer(nowMs to pose)
        while (incomingBinaryPoses.size > 48) {
            incomingBinaryPoses.poll()
        }
    }

    private fun processLanBinaryPose(arrivalNowMs: Long, pose: LanCodec.BinaryPosePacket) {
        if (!isLanClientMode || raceMode != RaceMode.LAN) return
        val mappedTimeMs = lanWorldInterpolator.mapServerPacketTimeMs(
            seq = pose.seq,
            serverTimeSec = pose.raceTime,
            arrivalNowMs = arrivalNowMs
        ) ?: return
        clientLastPoseSeq = pose.seq
        var importantChange = false
        if (phase != pose.phase) {
            phase = pose.phase
            importantChange = true
        }
        raceTime = pose.raceTime
        if (countdownStep != pose.countdownStep) {
            val prev = countdownStep
            countdownStep = pose.countdownStep
            countdownLabel = when {
                countdownStep > 0 -> countdownStep.toString()
                prev > 0 -> "VAI!"
                else -> countdownLabel
            }
            importantChange = true
        } else if (countdownStep == 0 && raceTime > 4.2f && countdownLabel == "VAI!") {
            countdownLabel = ""
        }
        val prevSec = ceil(finishCountdownTimer).toInt()
        finishCountdownTimer = pose.finishCountdown
        if (ceil(finishCountdownTimer).toInt() != prevSec && pose.finishCountdown > 0f && pose.finishCountdown <= 30f) {
            importantChange = true
        }
        val pCount = minOf(pickups.size, 64)
        for (i in 0 until pCount) {
            val alive = ((pose.pickupMaskLong ushr i) and 1L) != 0L
            pickups[i].respawnTimer = if (alive) 0f else 6f
        }
        val overrideActive = clientSlotOverride != null && arrivalNowMs < clientSlotOverrideUntilMs
        pose.racers.forEach { bp ->
            val r = racers.firstOrNull { it.id.hashCode() == bp.idHash } ?: return@forEach
            lanWorldInterpolator.pushEntityPose(
                entityId = r.id,
                seq = pose.seq,
                serverTimeSec = pose.raceTime,
                mappedTimeMs = mappedTimeMs,
                x = bp.x, y = bp.y, z = bp.z,
                vx = bp.vx, vz = bp.vz,
                heading = bp.heading, pitch = bp.pitch, roll = bp.roll,
                speed = bp.speed, steerVisual = bp.steerVisual,
                airHeight = bp.airHeight
            )
            r.isPlayer = bp.isPlayer
            r.isRemoteLanHuman = false
            r.aiReplacedDisconnected = bp.aiReplaced
            r.lap = bp.lap
            r.rank = bp.rank
            r.progress = bp.progress
            val wasFinished = r.finished
            r.finished = bp.finished
            if (!wasFinished && r.finished && r.playerIndex == localPlayerIndex) {
                audio.playFinishCelebration(r.rank)
                importantChange = true
            }
            if (bp.wreckTimer > 0f && r.wreckTimer <= 0f) {
                r.wreckMaxTimer = max(1.6f, bp.wreckTimer)
                if (r.playerIndex == localPlayerIndex) importantChange = true
            } else if (bp.wreckTimer <= 0f && r.wreckTimer > 0f && r.playerIndex == localPlayerIndex) {
                importantChange = true
            }
            r.wreckTimer = bp.wreckTimer
            r.gear = bp.gear
            r.rpmRatio = bp.rpmRatio
            r.onCurb = bp.onCurb
            r.inDraft = bp.inDraft
            r.drifting = bp.drifting
            r.vx = bp.vx
            r.vz = bp.vz
            r.hp = bp.hpRatio * r.maxHp
            r.boostTimer = if (bp.boosting) max(r.boostTimer, 0.25f) else 0f
            r.shieldTimer = if (bp.shielded) max(r.shieldTimer, 0.25f) else 0f
            if (!(r.playerIndex == localPlayerIndex && overrideActive)) {
                r.activeSlot = bp.activeSlot.coerceIn(0, 2)
                if (r.playerIndex == localPlayerIndex) {
                    localLanActiveSlot = r.activeSlot
                }
            }
            r.slots[0] = bp.slot0
            r.slots[1] = bp.slot1
            r.slots[2] = bp.slot2
            r.slotCharges[0] = bp.charge0
            r.slotCharges[1] = bp.charge1
            r.slotCharges[2] = bp.charge2
        }
        if (importantChange) {
            hudDirty = true
        }
    }

    fun applyLanRaceSnapshot(snap: LanRaceSnapshot) {
        if (!isLanClientMode || raceMode != RaceMode.LAN) return
        val nowMs = android.os.SystemClock.elapsedRealtime()
        incomingRaceSnapshots.offer(nowMs to snap)
        while (incomingRaceSnapshots.size > 16) {
            incomingRaceSnapshots.poll()
        }
    }

    private fun processLanRaceSnapshot(nowMs: Long, snap: LanRaceSnapshot) {
            if (!isLanClientMode || raceMode != RaceMode.LAN) return
            var importantChange = false
            if (phase != snap.phase) {
                phase = snap.phase
                importantChange = true
            }
            raceTime = snap.raceTime
            if (countdownStep != snap.countdownStep) {
                countdownStep = snap.countdownStep
                importantChange = true
            }
            countdownLabel = snap.countdownLabel
            val prevSec = ceil(finishCountdownTimer).toInt()
            finishCountdownTimer = snap.finishCountdown
            if (ceil(finishCountdownTimer).toInt() != prevSec && snap.finishCountdown > 0f && snap.finishCountdown <= 30f) {
                importantChange = true
            }
            if (pausedByName != snap.pausedByName) {
                pausedByName = snap.pausedByName
                importantChange = true
            }
            if (!snap.statusBanner.isNullOrEmpty() && snap.statusBanner != lanStatusBanner) {
                lanStatusBanner = snap.statusBanner
                lanBannerTimer = 4.5f
                importantChange = true
            } else if (!snap.statusBanner.isNullOrEmpty()) {
                lanBannerTimer = max(lanBannerTimer, 1.5f)
            }
            val mappedSnapTimeMs = lanWorldInterpolator.mapServerPacketTimeMs(
                seq = snap.seq,
                serverTimeSec = snap.raceTime,
                arrivalNowMs = nowMs
            )
            if (mappedSnapTimeMs != null) {
                clientLastPoseSeq = snap.seq
                raceTime = snap.raceTime
                for (i in pickups.indices) {
                    val alive = snap.activePickupMask.getOrNull(i) ?: true
                    pickups[i].respawnTimer = if (alive) 0f else 6f
                }
                val overrideActive = clientSlotOverride != null && nowMs < clientSlotOverrideUntilMs
                snap.racers.forEach { rs ->
                    val r = racers.firstOrNull { it.id == rs.id } ?: return@forEach
                    lanWorldInterpolator.pushEntityPose(
                        entityId = rs.id,
                        seq = snap.seq,
                        serverTimeSec = snap.raceTime,
                        mappedTimeMs = mappedSnapTimeMs,
                        x = rs.x, y = rs.y, z = rs.z,
                        vx = rs.vx, vz = rs.vz,
                        heading = rs.heading, pitch = rs.pitch, roll = rs.roll,
                        speed = rs.speed, steerVisual = rs.steerVisual,
                        airHeight = rs.airHeight
                    )
                    r.isPlayer = rs.isPlayer
                    r.isRemoteLanHuman = false
                    r.aiReplacedDisconnected = rs.aiReplacedDisconnected
                    r.lap = rs.lap; r.rank = rs.rank
                    r.progress = rs.progress; r.totalDistance = rs.totalDistance
                    val wasFinished = r.finished
                    r.finished = rs.finished; r.finishTime = rs.finishTime
                    r.bestLapTime = rs.bestLapTime
                    if (!wasFinished && r.finished && rs.playerIndex == localPlayerIndex) {
                        audio.playFinishCelebration(r.rank)
                        importantChange = true
                    }
                    if (rs.lapTimes.isNotEmpty() && r.lapTimes != rs.lapTimes) {
                        r.lapTimes.clear()
                        r.lapTimes.addAll(rs.lapTimes)
                    }
                    r.topSpeedKmh = max(r.topSpeedKmh, rs.topSpeedKmh)
                    r.kills = rs.kills
                    r.wrecks = rs.wrecks
                    r.weaponHits = rs.weaponHits
                    r.powerUpsUsed = rs.powerUpsUsed
                    r.totalDriftTime = max(r.totalDriftTime, rs.totalDriftTime)
                    r.damageTaken = max(r.damageTaken, rs.damageTaken)
                    if (rs.wreckTimer > 0f && r.wreckTimer <= 0f) {
                        r.wreckMaxTimer = max(1.6f, rs.wreckTimer)
                        if (rs.playerIndex == localPlayerIndex) importantChange = true
                    } else if (rs.wreckTimer <= 0f && r.wreckTimer > 0f && rs.playerIndex == localPlayerIndex) {
                        importantChange = true
                    }
                    r.wreckTimer = rs.wreckTimer
                    r.wreckAttackerName = rs.wreckAttackerName
                    r.wreckWeapon = rs.wreckWeapon
                    r.fanScore = rs.fanScore; r.rpmRatio = rs.rpmRatio; r.gear = rs.gear
                    r.onCurb = rs.onCurb; r.inDraft = rs.inDraft
                    r.hp = rs.hp; r.maxHp = rs.maxHp
                    r.boostTimer = rs.boostTimer; r.shieldTimer = rs.shieldTimer
                    r.drifting = rs.drifting; r.driftDir = rs.driftDir
                    r.vx = rs.vx; r.vz = rs.vz
                    if (!(rs.playerIndex == localPlayerIndex && overrideActive)) {
                        r.activeSlot = rs.activeSlot.coerceIn(0, 2)
                        if (rs.playerIndex == localPlayerIndex) {
                            localLanActiveSlot = r.activeSlot
                        }
                    }
                    for (s in 0 until 3) {
                        r.slots[s] = rs.slots.getOrNull(s)
                        r.slotCharges[s] = rs.slotCharges.getOrNull(s) ?: 0
                    }
                }
            }
            if (snap.includeWorld) {
                // Reconcile Host-authoritative projectiles so guests see mines, missiles & snowballs
                projectiles.clear()
                snap.projectiles.forEach { ps ->
                    val kind = when (ps.type) {
                        PowerUpType.SHUNT -> ProjectileKind.SHUNT
                        PowerUpType.BOLT -> ProjectileKind.BOLT
                        PowerUpType.MINE -> ProjectileKind.MINE
                        PowerUpType.SNOWBALL -> ProjectileKind.SNOWBALL
                        else -> ProjectileKind.MINE
                    }
                    projectiles.add(
                        ProjectileState(
                            id = ps.id.toIntOrNull() ?: ps.id.hashCode(),
                            kind = kind,
                            ownerId = ps.ownerId,
                            x = ps.x, y = ps.y, z = ps.z,
                            vx = ps.vx, vz = ps.vz,
                            heading = ps.heading,
                            life = ps.life, maxLife = max(1f, ps.life),
                            isPlanted = ps.armed,
                            fallVel = ps.vy,
                            groundY = ps.y,
                            alive = true
                        )
                    )
                }
                // Reconcile Host-authoritative traffic cars so guests never hit invisible obstacles
                if (snap.traffic.isEmpty()) {
                    trafficCars.clear()
                } else {
                    val existingById = trafficCars.associateBy { it.id }
                    val nextTraffic = mutableListOf<TrafficPhysicsState>()
                    snap.traffic.forEach { ts ->
                        val idInt = ts.id.toIntOrNull() ?: ts.id.hashCode()
                        val existing = existingById[idInt]
                        if (existing != null) {
                            existing.x += (ts.x - existing.x) * 0.55f
                            existing.y = ts.y
                            existing.z += (ts.z - existing.z) * 0.55f
                            existing.heading = ts.heading
                            existing.speed = ts.speed
                            existing.vx = sin(ts.heading) * ts.speed
                            existing.vz = cos(ts.heading) * ts.speed
                            nextTraffic.add(existing)
                        } else {
                            val spec = Catalog.findCarById(ts.model)
                            nextTraffic.add(
                                TrafficPhysicsState(
                                    id = idInt, spec = spec, colorHex = ts.colorHex,
                                    arcDistance = 0f, trackIndex = 0, laneOffset = 0f,
                                    baseSpeed = ts.speed, speed = ts.speed,
                                    x = ts.x, y = ts.y, z = ts.z,
                                    vx = sin(ts.heading) * ts.speed, vz = cos(ts.heading) * ts.speed,
                                    heading = ts.heading, hp = 100f, maxHp = 100f, massKg = 1200f
                                )
                            )
                        }
                    }
                    trafficCars.clear()
                    trafficCars.addAll(nextTraffic)
                }
                // Reconcile Host-authoritative rural animals
                if (snap.animals.isEmpty()) {
                    ruralAnimals.clear()
                } else {
                    val existingAnimals = ruralAnimals.associateBy { it.id }
                    val nextAnimals = mutableListOf<RuralAnimalState>()
                    snap.animals.forEach { ans ->
                        val idInt = ans.id.toIntOrNull() ?: ans.id.hashCode()
                        val ex = existingAnimals[idInt]
                        if (ex != null) {
                            ex.x += (ans.x - ex.x) * 0.55f
                            ex.y = ans.y
                            ex.z += (ans.z - ex.z) * 0.55f
                            ex.heading = ans.heading
                            ex.speed = ans.speed
                            ex.state = if (ans.spooked) AnimalMotionState.FLEEING else AnimalMotionState.CROSSING
                            nextAnimals.add(ex)
                        } else {
                            val kind = runCatching { AnimalKind.valueOf(ans.species) }.getOrDefault(AnimalKind.COW)
                            nextAnimals.add(
                                RuralAnimalState(
                                    id = idInt, kind = kind, arcDist = 0f, trackIndex = 0,
                                    x = ans.x, y = ans.y, z = ans.z,
                                    heading = ans.heading, speed = ans.speed,
                                    state = if (ans.spooked) AnimalMotionState.FLEEING else AnimalMotionState.CROSSING
                                )
                            )
                        }
                    }
                    ruralAnimals.clear()
                    ruralAnimals.addAll(nextAnimals)
                }
                // Process Blur-style combat feed events strictly personalized for the local guest
                val localId = "lan_$localPlayerIndex"
                snap.feedEvents.sortedBy { it.id }.forEach { fe ->
                    if (seenLanFeedIds.add(fe.id)) {
                        val isAttacker = fe.attackerId == localId
                        val isVictim = fe.victimId == localId
                        // Strictly ignore third-party events (AI vs AI or peer vs peer)
                        if (!isAttacker && !isVictim) return@forEach

                        val parsed = parseLanFeedEvent(fe.text, fe.kind)
                        val iconKind = parsed.iconKind
                        val counterpart = when {
                            isAttacker -> parsed.victimName
                            isVictim -> parsed.attackerName
                            else -> null
                        }?.takeIf { it.isNotBlank() }
                        val (title, tone, points) = when (fe.kind) {
                            "WRECK" -> if (isVictim) Triple("DESTRUÍDO!", "taken", 0) else Triple("NOCAUTE!", "wreck", 180)
                            "HIT" -> if (isVictim) Triple("ATINGIDO!", "taken", 0) else Triple(parsed.hitTitle, "hit", 75)
                            "BLOCK" -> if (isVictim) Triple("ESCUDO BLOQUEOU!", "shield", 50) else Triple("BLOQUEADO!", "shield", 0)
                            else -> Triple(fe.text.uppercase(), "shield", 0)
                        }
                        addFeed(
                            text = title,
                            badge = parsed.weaponLabel,
                            subtext = counterpart,
                            tone = tone,
                            points = points,
                            iconKind = if (fe.kind == "BLOCK" && isVictim) "SHIELD" else iconKind,
                            isVictim = isVictim,
                            ttlSec = if (fe.kind == "WRECK") 3.0f else 2.5f
                        )
                        if (isAttacker && (fe.kind == "WRECK" || fe.kind == "HIT")) {
                            audio.playWeaponHitConfirm(fe.kind == "WRECK")
                            val weaponType = PowerUpType.entries.firstOrNull { it.name.equals(iconKind, ignoreCase = true) } ?: PowerUpType.SHUNT
                            if (fe.kind == "WRECK") haptics?.onPlayerKnockoutRival() else haptics?.onWeaponHitConfirmed(weaponType)
                        } else if (isVictim && (fe.kind == "WRECK" || fe.kind == "HIT")) {
                            val weaponType = PowerUpType.entries.firstOrNull { it.name.equals(iconKind, ignoreCase = true) } ?: PowerUpType.SHUNT
                            haptics?.onPowerUpHitReceived(weaponType, fe.kind == "WRECK")
                        } else if (fe.kind == "BLOCK") {
                            audio.playShieldBlock()
                            if (isVictim) haptics?.onShieldDeflected()
                        }
                        importantChange = true
                    }
                }
                if (seenLanFeedIds.size > 120) {
                    seenLanFeedIds.clear()
                }
            }
            if (importantChange) {
                hudDirty = true
            }
    }

    private fun drainIncomingLanPackets() {
        while (true) {
            val pair = incomingBinaryPoses.poll() ?: break
            processLanBinaryPose(pair.first, pair.second)
        }
        while (true) {
            val pair = incomingRaceSnapshots.poll() ?: break
            processLanRaceSnapshot(pair.first, pair.second)
        }
    }

    fun skipFinishCelebration() {
        postCommand {
            if (phase == GamePhase.FINISHING) {
                finalizeRaceToGameOver()
            }
        }
    }

    fun cycleCamera(playerIndex: Int = 0) {
        postCommand {
            val idx = playerIndex.coerceIn(0, 3)
            cameraModes[idx] = cameraModes[idx].next()
            hudDirty = true
        }
    }

    fun cyclePowerUp(playerIndex: Int = 0, direction: Int = 1) {
        postCommand {
            val targetIdx = if (raceMode == RaceMode.LAN) localPlayerIndex else playerIndex
            val racer = if (raceMode == RaceMode.LAN) {
                racers.firstOrNull { it.playerIndex == targetIdx && !it.isPolice }
            } else {
                racers.firstOrNull { it.isPlayer && it.playerIndex == targetIdx }
            } ?: return@postCommand
            VehiclePhysics.cycleActiveSlot(racer, direction)
            if (raceMode == RaceMode.LAN) {
                localLanActiveSlot = racer.activeSlot.coerceIn(0, 2)
            }
            if (isLanClientMode) {
                clientSlotOverride = racer.activeSlot
                clientSlotOverrideUntilMs = android.os.SystemClock.elapsedRealtime() + 650L
            }
            hudDirty = true
        }
    }

    fun selectPowerUpSlot(playerIndex: Int = 0, slotIdx: Int) {
        postCommand {
            val targetIdx = if (raceMode == RaceMode.LAN) localPlayerIndex else playerIndex
            val racer = if (raceMode == RaceMode.LAN) {
                racers.firstOrNull { it.playerIndex == targetIdx && !it.isPolice }
            } else {
                racers.firstOrNull { it.isPlayer && it.playerIndex == targetIdx }
            } ?: return@postCommand
            if (slotIdx in 0..2 && racer.slots[slotIdx] != null) {
                racer.activeSlot = slotIdx
                if (raceMode == RaceMode.LAN) {
                    localLanActiveSlot = slotIdx
                }
                if (isLanClientMode) {
                    clientSlotOverride = slotIdx
                    clientSlotOverrideUntilMs = android.os.SystemClock.elapsedRealtime() + 650L
                }
                hudDirty = true
            }
        }
    }

    fun handleMirrorOrBagTap(normX: Float, normY: Float, playerIndex: Int = 0) {
        postCommand {
            val racer = racers.firstOrNull { it.isPlayer && it.playerIndex == playerIndex } ?: return@postCommand
            var bestIdx = -1
            var bestDist = Float.MAX_VALUE
            val minDim = min(surfaceWidthPx, surfaceHeightPx).toFloat().coerceAtLeast(1f)
            for (i in 0 until 3) {
                val anchor = racer.bagScreenSlots[i]
                if (!anchor.visible || racer.slots[i] == null) continue
                val dx = (normX - anchor.normX) * surfaceWidthPx
                val dy = (normY - anchor.normY) * surfaceHeightPx
                val dist = hypot(dx, dy)
                val maxRadius = max(anchor.hitRadiusPx * 1.5f, minDim * 0.082f)
                if (dist <= maxRadius && dist < bestDist) {
                    bestDist = dist
                    bestIdx = i
                }
            }
            if (bestIdx >= 0) {
                if (racer.activeSlot == bestIdx) {
                    activatePowerUp(racer, backward = null)
                } else {
                    racer.activeSlot = bestIdx
                }
                hudDirty = true
            }
        }
    }

    fun triggerPowerUp(playerIndex: Int = 0, backward: Boolean? = null) {
        postCommand {
            val racer = racers.firstOrNull { it.isPlayer && it.playerIndex == playerIndex } ?: return@postCommand
            activatePowerUp(racer, backward)
        }
    }

    /**
     * Drops the currently selected power-up directly onto the track behind the car as a collectible pickup.
     */
    fun dropPowerUp(playerIndex: Int = 0) {
        postCommand {
            val racer = racers.firstOrNull { it.isPlayer && it.playerIndex == playerIndex } ?: return@postCommand
            if (phase != GamePhase.PLAYING || countdownTimer > 0f || racer.wreckTimer > 0f) return@postCommand
            val type = VehiclePhysics.consumeActiveSlot(racer) ?: return@postCommand
            val fx = sin(racer.heading); val fz = cos(racer.heading)
            val dx = racer.x - fx * 4.6f
            val dz = racer.z - fz * 4.6f
            val proj = TrackMath.projectPointToTrack(builtTrack, dx, dz, racer.trackIndex, racer.y)
            pickups.add(
                PowerUpPickup(
                    id = nextDroppedPickupId++,
                    type = type,
                    trackIndex = proj.index,
                    arcDist = builtTrack.samples.getOrNull(proj.index)?.arcLength ?: 0f,
                    lane = proj.lateralOffset,
                    x = dx,
                    y = proj.nearestY,
                    z = dz,
                    respawnTimer = 0f,
                    rotPhase = raceTime
                )
            )
            val meta = Catalog.POWERUP_META[type]
            val r = (((meta?.colorHex ?: 0xFFFFFFFF.toInt()) ushr 16) and 0xFF) / 255f
            val g = (((meta?.colorHex ?: 0xFFFFFFFF.toInt()) ushr 8) and 0xFF) / 255f
            val b = ((meta?.colorHex ?: 0xFFFFFFFF.toInt()) and 0xFF) / 255f
            spawnBurstParticles(dx, proj.nearestY + 0.8f, dz, 10, r, g, b)
            if (racer.isPlayer) {
                if (isLocalPrimaryRacer(racer)) {
                    audio.playPickup()
                } else {
                    val (g, p) = spatialGainAndPan(racer.x, racer.z, 18f)
                    if (g > 0.02f) audio.playPickup(g, p)
                }
                awardPlayerPopup(
                    playerIndex = racer.playerIndex,
                    label = "DESCARTOU ${meta?.name?.uppercase() ?: type.name}",
                    points = 0,
                    tone = "cyan",
                    iconKind = type.name
                )
            }
            hudDirty = true
        }
    }

    private fun activatePowerUp(racer: RacerState, backward: Boolean?) {
        if (phase != GamePhase.PLAYING || countdownTimer > 0f || racer.wreckTimer > 0f || racer.finished) return
        val type = VehiclePhysics.consumeActiveSlot(racer) ?: return
        racer.powerUpsUsed++
        val meta = Catalog.POWERUP_META[type]

        if (isLocalPrimaryRacer(racer)) {
            audio.playPowerUpUse(type)
        } else {
            val (g, p) = spatialGainAndPan(racer.x, racer.z, 18f)
            if (g > 0.02f) audio.playPowerUpUse(type, g, p)
        }
        if (racer.isPlayer) {
            if (racer.playerIndex == 0 && meta != null) {
                viewportBanner[0] = ActivePowerUpBanner(
                    id = nextBannerId++,
                    type = type,
                    title = meta.name,
                    subtitle = meta.role,
                    colorHex = meta.colorHex,
                    timer = 2.6f,
                    maxTimer = 2.6f
                )
            }
            if (racer.playerIndex == 0 && raceMode == RaceMode.CAREER) {
                val m = careerMissionSnapshot?.spec
                if (m?.type == CareerMissionType.USE_POWERUP && m.powerUpType == type) {
                    careerUseCount += 1f
                }
            }
        }

        val fx = sin(racer.heading); val fz = cos(racer.heading)
        val lookBack = racer.isPlayer && touchStates[racer.playerIndex.coerceIn(0, 3)].lookBack
        val fireBackward = when {
            backward != null -> backward
            lookBack && meta?.canFireBackward == true -> true
            else -> meta?.defaultBackward ?: false
        }
        when (type) {
            PowerUpType.NITRO -> {
                if (fireBackward) {
                    // Blur signature backward Nitro: Air-Brake / Nitro Rift that pivots hard & blasts tailgaters
                    if (racer.speed > 10f) {
                        racer.vx *= 0.28f
                        racer.vz *= 0.28f
                        racer.speed = hypot(racer.vx, racer.vz)
                    }
                    racer.fanScore += 40
                    val rx = racer.x - fx * 1.4f
                    val rz = racer.z - fz * 1.4f
                    shockwaves.add(ShockwaveData(rx, racer.y + 0.1f, rz, 0.56f, 0.56f, 15.0f, 0.14f, 0.96f, 0.44f))
                    shockwaves.add(ShockwaveData(rx, racer.y + 0.25f, rz, 0.38f, 0.38f, 9.5f, 0.65f, 1.0f, 0.95f))
                    spawnBurstParticles(rx, racer.y + 0.7f, rz, 30, 0.18f, 0.96f, 0.46f)
                    spawnBurstParticles(rx, racer.y + 0.85f, rz, 14, 0.80f, 1.0f, 0.95f)
                    if (racer.isPlayer) {
                        triggerCameraShake(racer.playerIndex, 0.54f)
                        awardPlayerPopup(racer.playerIndex, "NITRO FREIO!", 40, "emerald", iconKind = PowerUpType.NITRO.name)
                        if (isLocalPrimaryRacer(racer)) haptics?.onNitroFired()
                    }
                    for (other in racers) {
                        if (other.id == racer.id || other.wreckTimer > 0f) continue
                        val dx = other.x - racer.x; val dz = other.z - racer.z
                        val dist = hypot(dx, dz)
                        if (dist < 15.0f && abs(other.y - racer.y) < 5.5f) {
                            val invD = 1f / max(0.5f, dist)
                            val dotFwd = (dx * fx + dz * fz) * invD
                            if (dotFwd < 0.35f) {
                                val dmg = VehiclePhysics.applyDamageToRacer(other, if (cheatOneHitKo && racer.isPlayer) 999f else 22f)
                                if (dmg.blockedByShield) {
                                    emitShieldBlockFeedback(racer, other, PowerUpType.NITRO)
                                    if (isLocalPrimaryRacer(racer) || isLocalPrimaryRacer(other)) {
                                        audio.playShieldBlock()
                                    } else {
                                        val (g, p) = spatialGainAndPan(other.x, other.z, 20f)
                                        if (g > 0.02f) audio.playShieldBlock(g, p)
                                    }
                                } else {
                                    VehiclePhysics.applyWeaponImpactToRacer(other, PowerUpType.BARGE, dx * invD, dz * invD, 36f)
                                    if (other.isPlayer) triggerCameraShake(other.playerIndex, 0.44f)
                                    other.lastDamagerId = racer.id
                                    other.lastDamagerTime = raceTime
                                    onWeaponHitSuccess(racer, other, PowerUpType.NITRO, dmg.wrecked)
                                }
                            }
                        }
                    }
                } else {
                    racer.boostTimer = max(racer.boostTimer, 2.65f)
                    if (Catalog.getBeetleSkin(racer.carSpec) == BeetleSkin.BUMBLEBEE) {
                        racer.beeDashTimer = max(racer.beeDashTimer, 2.85f)
                    }
                    // Instant Blur-style Nitro ignition punch
                    val kickCap = max(racer.speed + 10.5f, 78f)
                    if (racer.speed < kickCap) {
                        racer.vx += fx * 10.5f
                        racer.vz += fz * 10.5f
                        racer.speed = hypot(racer.vx, racer.vz)
                    }
                    racer.fanScore += 25
                    val ex = racer.x - fx * 2.2f
                    val ez = racer.z - fz * 2.2f
                    shockwaves.add(ShockwaveData(ex, racer.y + 0.35f, ez, 0.34f, 0.34f, 7.6f, 0.14f, 0.96f, 0.42f))
                    shockwaves.add(ShockwaveData(ex, racer.y + 0.35f, ez, 0.24f, 0.24f, 4.8f, 0.72f, 1.0f, 0.92f))
                    spawnBurstParticles(ex, racer.y + 0.55f, ez, 28, 0.16f, 0.95f, 0.42f)
                    spawnBurstParticles(ex, racer.y + 0.55f, ez, 12, 0.75f, 1.0f, 0.95f)
                    if (racer.isPlayer) {
                        triggerCameraShake(racer.playerIndex, 0.36f)
                        if (isLocalPrimaryRacer(racer)) haptics?.onNitroFired()
                    }
                }
            }
            PowerUpType.SHIELD -> {
                racer.shieldTimer = max(racer.shieldTimer, 7.5f)
                racer.shieldHitsRemaining = 4
                racer.fanScore += 25
                shockwaves.add(ShockwaveData(racer.x, racer.y, racer.z, 0.45f, 0.45f, 6.5f, 0.25f, 0.55f, 1f))
            }
            PowerUpType.REPAIR -> {
                racer.hp = min(racer.maxHp, racer.hp + racer.maxHp * 0.42f)
                racer.fanScore += 20
                spawnBurstParticles(racer.x, racer.y + 1.0f, racer.z, 18, 0.2f, 0.95f, 0.55f)
            }
            PowerUpType.BARGE -> {
                // Choque: nearly invisible dark-purple expanding heat-wave field that pushes enemies & dissipates power-ups
                shockwaves.add(ShockwaveData(racer.x, racer.y, racer.z, 0.72f, 0.72f, 18.5f, 0.36f, 0.08f, 0.56f, isHeatField = true))
                for (i in 0 until 20) {
                    if (smokeParticles.size > 260) smokeParticles.removeAt(0)
                    val ang = i * (2f * PI.toFloat() / 20f)
                    smokeParticles.add(
                        ParticleData(
                            x = racer.x + cos(ang) * 1.4f,
                            y = racer.y + 0.85f,
                            z = racer.z + sin(ang) * 1.4f,
                            vx = cos(ang) * (16f + Random.nextFloat() * 8f),
                            vy = 0.6f + Random.nextFloat() * 1.8f,
                            vz = sin(ang) * (16f + Random.nextFloat() * 8f),
                            life = 0.52f, maxLife = 0.52f,
                            size = 0.95f + Random.nextFloat() * 0.45f,
                            r = 0.38f, g = 0.10f, b = 0.58f,
                            additive = true
                        )
                    )
                }
                if (racer.isPlayer) triggerCameraShake(racer.playerIndex, 0.56f)
                // Dissipates launched or armed power-ups (Mina, Descarga, Bolt, Bola de Neve)
                var intercepted = 0
                for (p in projectiles) {
                    if (!p.alive || p.ownerId == racer.id) continue
                    val dist = hypot(p.x - racer.x, p.z - racer.z)
                    if (dist <= 18.5f && abs(p.y - racer.y) < 6f) {
                        p.alive = false
                        intercepted++
                        spawnBurstParticles(p.x, p.y, p.z, 16, 0.58f, 0.22f, 0.88f)
                        spawnBurstParticles(p.x, p.y, p.z, 8, 0.90f, 0.72f, 1.0f)
                    }
                }
                if (intercepted > 0 && racer.isPlayer) {
                    if (isLocalPrimaryRacer(racer)) audio.playCounterInterception()
                    awardPlayerPopup(
                        playerIndex = racer.playerIndex,
                        label = "DISSIPOU x$intercepted!",
                        points = intercepted * 65,
                        tone = "shield",
                        iconKind = PowerUpType.BARGE.name
                    )
                }
                for (other in racers) {
                    if (other.id == racer.id || other.wreckTimer > 0f) continue
                    val dx = other.x - racer.x; val dz = other.z - racer.z
                    val dist = hypot(dx, dz)
                    if (dist < 16.5f && abs(other.y - racer.y) < 5.5f) {
                        val dmg = VehiclePhysics.applyDamageToRacer(other, if (cheatOneHitKo && racer.isPlayer) 999f else 26f)
                        if (dmg.blockedByShield) {
                            emitShieldBlockFeedback(racer, other, PowerUpType.BARGE)
                            if (isLocalPrimaryRacer(racer) || isLocalPrimaryRacer(other)) {
                                audio.playShieldBlock()
                            } else {
                                val (g, p) = spatialGainAndPan(other.x, other.z, 20f)
                                if (g > 0.02f) audio.playShieldBlock(g, p)
                            }
                        } else {
                            VehiclePhysics.applyWeaponImpactToRacer(other, PowerUpType.BARGE, dx / max(0.5f, dist), dz / max(0.5f, dist), 42f)
                            if (other.isPlayer) triggerCameraShake(other.playerIndex, 0.42f)
                            other.lastDamagerId = racer.id
                            other.lastDamagerTime = raceTime
                            onWeaponHitSuccess(racer, other, PowerUpType.BARGE, dmg.wrecked)
                        }
                    }
                }
            }
            PowerUpType.SHUNT -> {
                // Backward Descarga goes straight without homing; forward Descarga pursues a target
                val target = if (fireBackward) null else VehiclePhysics.selectShuntTarget(racer, racers, builtTrack, backward = false)
                val spdProf = VehiclePhysics.computeShuntSpeedProfile(racer.speed, target?.speed ?: racer.speed)
                val dir = if (fireBackward) -1f else 1f
                projectiles.add(
                    ProjectileState(
                        id = nextProjectileId++,
                        kind = ProjectileKind.SHUNT,
                        ownerId = racer.id,
                        targetId = target?.id,
                        backward = fireBackward,
                        x = racer.x + fx * dir * 2.8f,
                        y = racer.y + 1.15f,
                        z = racer.z + fz * dir * 2.8f,
                        dirX = fx * dir, dirZ = fz * dir,
                        trackIndex = racer.trackIndex,
                        heading = racer.heading + (if (fireBackward) PI.toFloat() else 0f),
                        speed = spdProf.initialSpeed,
                        targetSpeed = spdProf.targetSpeed,
                        life = VehiclePhysics.SHUNT_MAX_LIFE_SEC,
                        maxLife = VehiclePhysics.SHUNT_MAX_LIFE_SEC,
                        radius = 2.25f
                    )
                )
            }
            PowerUpType.BOLT -> {
                val dir = if (fireBackward) -1f else 1f
                val lockedTarget = VehiclePhysics.selectShuntTarget(
                    racer, racers, builtTrack,
                    backward = fireBackward,
                    maxRange = 150f,
                    maxSightDist = 150f
                )
                projectiles.add(
                    ProjectileState(
                        id = nextProjectileId++,
                        kind = ProjectileKind.BOLT,
                        ownerId = racer.id,
                        targetId = lockedTarget?.id,
                        backward = fireBackward,
                        x = racer.x + fx * dir * 2.8f,
                        y = racer.y + 1.0f,
                        z = racer.z + fz * dir * 2.8f,
                        dirX = fx * dir, dirZ = fz * dir,
                        trackIndex = racer.trackIndex,
                        heading = racer.heading + (if (fireBackward) PI.toFloat() else 0f),
                        speed = max(175f, racer.speed + 105f),
                        targetSpeed = 175f,
                        life = 2.0f,
                        maxLife = 2.0f,
                        radius = 1.75f
                    )
                )
            }
            PowerUpType.MINE -> {
                if (fireBackward) {
                    // Drop Cosmic Solar Mine directly behind the car (armed immediately for up to 2 laps)
                    val dropX = racer.x - fx * 4.2f
                    val dropZ = racer.z - fz * 4.2f
                    val dropProj = TrackMath.projectPointToTrack(builtTrack, dropX, dropZ, racer.trackIndex, racer.y)
                    val dropY = dropProj.nearestY + 0.95f
                    projectiles.add(
                        ProjectileState(
                            id = nextProjectileId++,
                            kind = ProjectileKind.MINE,
                            ownerId = racer.id,
                            backward = true,
                            x = dropX,
                            y = dropY,
                            z = dropZ,
                            trackIndex = dropProj.index,
                            targetTrackIndex = dropProj.index,
                            speed = 0f,
                            life = 180f,
                            maxLife = 180f,
                            radius = 2.3f,
                            spawnLap = racer.lap,
                            isPlanted = true,
                            launchProgress = 1f
                        )
                    )
                    shockwaves.add(ShockwaveData(dropX, dropY - 0.5f, dropZ, 0.35f, 0.35f, 4.2f, 1.0f, 0.48f, 0.05f))
                } else {
                    // Shoot Cosmic Solar Mine ultra-fast in a straight line up to 100m ahead (no high arc, hits anything in its path!)
                    val shotSpeed = max(260f, racer.speed + 180f)
                    val startX = racer.x + fx * 2.8f
                    val startZ = racer.z + fz * 2.8f
                    val startProj = TrackMath.projectPointToTrack(builtTrack, startX, startZ, racer.trackIndex, racer.y)
                    val startY = startProj.nearestY + 0.95f
                    projectiles.add(
                        ProjectileState(
                            id = nextProjectileId++,
                            kind = ProjectileKind.MINE,
                            ownerId = racer.id,
                            backward = false,
                            x = startX,
                            y = startY,
                            z = startZ,
                            dirX = fx,
                            dirZ = fz,
                            trackIndex = startProj.index,
                            targetTrackIndex = startProj.index,
                            heading = racer.heading,
                            speed = shotSpeed,
                            targetSpeed = shotSpeed,
                            life = 180f,
                            maxLife = 180f,
                            radius = 2.3f,
                            totalDistTraveled = 0f,
                            spawnLap = racer.lap,
                            isPlanted = false,
                            launchProgress = 0f
                        )
                    )
                    spawnBurstParticles(startX, startY, startZ, 14, 1.0f, 0.56f, 0.08f)
                }
            }
            PowerUpType.SNOWBALL -> {
                // Spawn 3 to 6 giant snowballs scattered randomly ahead (~150m from leader) with clear gaps (last up to 7s)
                val leader = racers.filter { !it.isPolice && it.wreckTimer <= 0f }.minByOrNull { it.rank }
                    ?: racers.firstOrNull { !it.isPolice }
                    ?: racer
                val samples = builtTrack.samples
                val leaderProj = TrackMath.projectPointToTrack(builtTrack, leader.x, leader.z, leader.trackIndex, leader.y)
                val leaderArc = samples.getOrNull(leaderProj.index)?.arcLength ?: 0f
                val totalLen = builtTrack.totalLength.coerceAtLeast(1f)
                val count = 3 + Random.nextInt(4) // 3 to 6 giant snowballs
                val halfRoad = builtTrack.roadWidth * 0.39f
                val placed = ArrayList<Triple<Float, Float, Float>>(count) // (x, z, radius)
                for (i in 0 until count) {
                    val giantScale = 1.25f + Random.nextFloat() * 0.45f
                    val radius = 1.65f * giantScale
                    var chosenPose = VehiclePhysics.sampleTrackAtArcDistance(builtTrack, leaderArc + 150f, leaderProj.index)
                    var sx = chosenPose.x
                    var sz = chosenPose.z
                    var gy = chosenPose.y
                    // Retry placement to prevent snowballs from fusing into a wall
                    for (attempt in 0 until 18) {
                        val arcOffset = 120f + Random.nextFloat() * 95f // 120m..215m ahead (~95m spread)
                        val desiredArc = if (builtTrack.isPointToPoint) {
                            (leaderArc + arcOffset).coerceIn(4f, max(5f, totalLen - 4f))
                        } else {
                            ((leaderArc + arcOffset) % totalLen + totalLen) % totalLen
                        }
                        val pose = VehiclePhysics.sampleTrackAtArcDistance(builtTrack, desiredArc, leaderProj.index)
                        val randLat = (Random.nextFloat() * 2f - 1f) * halfRoad
                        val candX = pose.x + pose.rx * randLat
                        val candZ = pose.z + pose.rz * randLat
                        val overlaps = placed.any { (px, pz, pr) ->
                            val minDist = (radius + pr) * 1.45f + 6.5f
                            val dx = candX - px
                            val dz = candZ - pz
                            dx * dx + dz * dz < minDist * minDist
                        }
                        chosenPose = pose
                        sx = candX
                        sz = candZ
                        gy = pose.y
                        if (!overlaps) break
                    }
                    placed.add(Triple(sx, sz, radius))
                    val startDropH = 26f + Random.nextFloat() * 34f
                    projectiles.add(
                        ProjectileState(
                            id = nextProjectileId++,
                            kind = ProjectileKind.SNOWBALL,
                            ownerId = racer.id,
                            x = sx,
                            y = gy + 1.35f * giantScale + startDropH,
                            z = sz,
                            dirX = chosenPose.tx,
                            dirZ = chosenPose.tz,
                            trackIndex = chosenPose.index,
                            heading = atan2(chosenPose.tx, chosenPose.tz),
                            speed = 0f,
                            snowSpeedUnits = 0f,
                            initialScale = giantScale,
                            currentScale = giantScale,
                            life = VehiclePhysics.SNOWBALL_HAZARD_LIFE_SEC,
                            maxLife = VehiclePhysics.SNOWBALL_HAZARD_LIFE_SEC,
                            radius = radius,
                            fallHeight = startDropH,
                            fallVel = -12f - Random.nextFloat() * 8f,
                            groundY = gy
                        )
                    )
                }
            }
        }
        hudDirty = true
    }

    private fun onWeaponHitSuccess(attacker: RacerState, victim: RacerState, weapon: PowerUpType, wrecked: Boolean) {
        val wName = Catalog.POWERUP_META[weapon]?.name ?: weapon.name
        val localSlot = if (raceMode == RaceMode.LAN) localPlayerIndex else 0
        val attackerIsLocal = attacker.playerIndex == localSlot && attacker.isPlayer
        val victimIsLocal = victim.playerIndex == localSlot && victim.isPlayer
        attacker.weaponHits++
        if (attacker.isPlayer) {
            attacker.fanScore += if (wrecked) 180 else 75
            if (wrecked) attacker.kills++
            if (attackerIsLocal) {
                audio.playWeaponHitConfirm(wrecked)
                triggerCameraShake(attacker.playerIndex, if (wrecked) 0.55f else 0.25f)
                if (wrecked) {
                    haptics?.onPlayerKnockoutRival()
                } else {
                    haptics?.onWeaponHitConfirmed(weapon)
                }
            }
            if (raceMode == RaceMode.SPLIT) {
                val label = if (wrecked) "NOCAUTE!" else "${wName.uppercase()}!"
                awardPlayerPopup(
                    playerIndex = attacker.playerIndex,
                    label = label,
                    points = if (wrecked) 180 else 75,
                    tone = if (wrecked) "wreck" else if (weapon == PowerUpType.SNOWBALL) "ice" else "hit",
                    subject = victim.name,
                    iconKind = weapon.name,
                    pushToFeed = false
                )
            }
            if (raceMode == RaceMode.CAREER) {
                val m = careerMissionSnapshot?.spec
                if (m?.type == CareerMissionType.HIT_POWERUP && m.powerUpType == weapon) careerHitCount += 1f
                if (wrecked && m?.type == CareerMissionType.WRECK_ENEMIES) careerWreckCount += 1f
            }
        }
        if (raceMode == RaceMode.SPLIT && victim.isPlayer) {
            awardPlayerPopup(
                playerIndex = victim.playerIndex,
                label = if (wrecked) "DESTRUÍDO!" else "ATINGIDO!",
                points = 0,
                tone = "taken",
                subject = attacker.name,
                iconKind = weapon.name,
                pushToFeed = false
            )
        }
        val p0 = racers.firstOrNull { it.isPlayer && it.playerIndex == localSlot }
        val pan = if (p0 != null) {
            val rx = cos(p0.heading); val rz = -sin(p0.heading)
            val dx = victim.x - p0.x; val dz = victim.z - p0.z
            ((dx * rx + dz * rz) / 25f).coerceIn(-0.8f, 0.8f)
        } else 0f
        if (wrecked) {
            victim.wrecks++
            victim.wreckMaxTimer = max(1.85f, victim.wreckTimer)
            victim.wreckAttackerName = attacker.name
            victim.wreckWeapon = weapon
            if (attackerIsLocal || victimIsLocal) {
                audio.playExplosion(pan, 1f)
            } else {
                val (g, sp) = spatialGainAndPan(victim.x, victim.z, 36f)
                if (g > 0.02f) audio.playExplosion(sp, g)
            }
            // Multi-layered Blur-style wreck explosion: white-hot core + orange blast + outer crimson shock + smoke plume
            spawnBurstParticles(victim.x, victim.y + 1.1f, victim.z, 38, 1.0f, 0.48f, 0.10f)
            spawnBurstParticles(victim.x, victim.y + 1.35f, victim.z, 22, 1.0f, 0.92f, 0.52f)
            for (k in 0 until 20) {
                if (smokeParticles.size > 260) smokeParticles.removeAt(0)
                val ang = Random.nextFloat() * 6.283f
                val spd = 2.5f + Random.nextFloat() * 11f
                val isFireCloud = k < 8
                smokeParticles.add(
                    ParticleData(
                        x = victim.x + cos(ang) * 0.8f,
                        y = victim.y + 0.9f + Random.nextFloat() * 0.7f,
                        z = victim.z + sin(ang) * 0.8f,
                        vx = cos(ang) * spd,
                        vy = 2.2f + Random.nextFloat() * 4.8f,
                        vz = sin(ang) * spd,
                        life = if (isFireCloud) 0.55f else 1.15f,
                        maxLife = if (isFireCloud) 0.55f else 1.15f,
                        size = if (isFireCloud) 1.35f + Random.nextFloat() * 0.7f else 1.65f + Random.nextFloat() * 0.95f,
                        r = if (isFireCloud) 1.0f else 0.18f,
                        g = if (isFireCloud) 0.42f else 0.17f,
                        b = if (isFireCloud) 0.08f else 0.18f,
                        additive = isFireCloud
                    )
                )
            }
            shockwaves.add(ShockwaveData(victim.x, victim.y + 0.25f, victim.z, 0.36f, 0.36f, 8.5f, 1.0f, 0.92f, 0.55f))
            shockwaves.add(ShockwaveData(victim.x, victim.y + 0.12f, victim.z, 0.62f, 0.62f, 14.0f, 1.0f, 0.42f, 0.08f))
            shockwaves.add(ShockwaveData(victim.x, victim.y + 0.06f, victim.z, 0.82f, 0.82f, 19.0f, 0.92f, 0.14f, 0.06f))
            if (attackerIsLocal || victimIsLocal) {
                if (victimIsLocal) {
                    triggerCameraShake(victim.playerIndex, 0.86f)
                    haptics?.onPlayerWrecked()
                }
                if (attackerIsLocal) triggerCameraShake(attacker.playerIndex, 0.72f)
                if (raceMode != RaceMode.LAN) hitstopTimer = max(hitstopTimer, 0.048f)
                // Strictly player-relevant Blur callout: never show AI vs AI or remote vs remote
                addFeed(
                    text = if (victimIsLocal) "DESTRUÍDO!" else "NOCAUTE!",
                    badge = wName.uppercase(),
                    subtext = if (victimIsLocal) attacker.name else victim.name,
                    tone = if (victimIsLocal) "taken" else "wreck",
                    points = if (victimIsLocal) 0 else 180,
                    iconKind = weapon.name,
                    isVictim = victimIsLocal,
                    ttlSec = 3.0f
                )
            } else if (p0 != null) {
                val distToPlayer = hypot(victim.x - p0.x, victim.z - p0.z)
                if (distToPlayer < 55f) {
                    triggerCameraShake(p0.playerIndex, ((1f - distToPlayer / 55f) * 0.45f).coerceAtLeast(0.12f))
                }
            }
            if (raceMode == RaceMode.LAN && !isLanClientMode && (attacker.isPlayer || victim.isPlayer)) {
                synchronized(pendingLanFeedEvents) {
                    pendingLanFeedEvents.add(
                        LanFeedEvent(
                            id = nextLanFeedSeq++,
                            text = "${attacker.name} destruiu ${victim.name} ($wName)",
                            attackerId = attacker.id,
                            victimId = victim.id,
                            kind = "WRECK"
                        )
                    )
                    while (pendingLanFeedEvents.size > 5) pendingLanFeedEvents.removeAt(0)
                }
            }
        } else {
            if (attackerIsLocal || victimIsLocal) {
                audio.playImpact(heavy = true, intensity = 1.05f, pan = pan, volScale = 1f)
            } else {
                val (g, sp) = spatialGainAndPan(victim.x, victim.z, 26f)
                if (g > 0.02f) audio.playImpact(heavy = true, intensity = 1.0f, pan = sp, volScale = g)
            }
            spawnBurstParticles(victim.x, victim.y + 0.9f, victim.z, 22, 1f, 0.72f, 0.22f)
            shockwaves.add(ShockwaveData(victim.x, victim.y + 0.15f, victim.z, 0.34f, 0.34f, 7.2f, 1.0f, 0.62f, 0.18f))
            if (victimIsLocal) {
                triggerCameraShake(victim.playerIndex, 0.44f)
                haptics?.onPowerUpHitReceived(weapon, false)
            }
            if (attackerIsLocal || victimIsLocal) {
                val hitTone = when {
                    victimIsLocal -> "taken"
                    weapon == PowerUpType.SNOWBALL -> "ice"
                    else -> "hit"
                }
                addFeed(
                    text = if (victimIsLocal) "ATINGIDO!" else "${wName.uppercase()}!",
                    badge = wName.uppercase(),
                    subtext = if (victimIsLocal) attacker.name else victim.name,
                    tone = hitTone,
                    points = if (victimIsLocal) 0 else 75,
                    iconKind = weapon.name,
                    isVictim = victimIsLocal,
                    ttlSec = 2.4f
                )
            }
            if (raceMode == RaceMode.LAN && !isLanClientMode && (attacker.isPlayer || victim.isPlayer)) {
                synchronized(pendingLanFeedEvents) {
                    pendingLanFeedEvents.add(
                        LanFeedEvent(
                            id = nextLanFeedSeq++,
                            text = "${attacker.name} atingiu ${victim.name} ($wName)",
                            attackerId = attacker.id,
                            victimId = victim.id,
                            kind = "HIT"
                        )
                    )
                    while (pendingLanFeedEvents.size > 5) pendingLanFeedEvents.removeAt(0)
                }
            }
        }
    }

    private fun emitShieldBlockFeedback(attacker: RacerState, defender: RacerState, weapon: PowerUpType) {
        val localSlot = if (raceMode == RaceMode.LAN) localPlayerIndex else 0
        val attackerIsLocal = attacker.isPlayer && attacker.playerIndex == localSlot
        val defenderIsLocal = defender.isPlayer && defender.playerIndex == localSlot
        val wName = Catalog.POWERUP_META[weapon]?.name ?: weapon.name
        if (defenderIsLocal) {
            defender.fanScore += 50
            haptics?.onShieldDeflected()
            addFeed(
                text = "ESCUDO BLOQUEOU!",
                badge = wName.uppercase(),
                subtext = attacker.name,
                tone = "shield",
                points = 50,
                iconKind = PowerUpType.SHIELD.name,
                isVictim = false,
                ttlSec = 2.4f
            )
        } else if (attackerIsLocal) {
            addFeed(
                text = "BLOQUEADO!",
                badge = wName.uppercase(),
                subtext = defender.name,
                tone = "shield",
                points = 0,
                iconKind = weapon.name,
                isVictim = false,
                ttlSec = 2.2f
            )
        }
        if (raceMode == RaceMode.SPLIT) {
            if (defender.isPlayer) {
                awardPlayerPopup(defender.playerIndex, "BLOQUEOU!", 50, "shield", subject = attacker.name, iconKind = PowerUpType.SHIELD.name, pushToFeed = false)
            }
            if (attacker.isPlayer) {
                awardPlayerPopup(attacker.playerIndex, "BLOQUEADO!", 0, "shield", subject = defender.name, iconKind = weapon.name, pushToFeed = false)
            }
        }
        if (raceMode == RaceMode.LAN && !isLanClientMode && (attacker.isPlayer || defender.isPlayer)) {
            synchronized(pendingLanFeedEvents) {
                pendingLanFeedEvents.add(
                    LanFeedEvent(
                        id = nextLanFeedSeq++,
                        text = "${defender.name} bloqueou ${attacker.name} ($wName)",
                        attackerId = attacker.id,
                        victimId = defender.id,
                        kind = "BLOCK"
                    )
                )
                while (pendingLanFeedEvents.size > 5) pendingLanFeedEvents.removeAt(0)
            }
        }
    }

    private data class ParsedLanFeed(
        val attackerName: String?,
        val victimName: String?,
        val weaponLabel: String?,
        val iconKind: String?,
        val hitTitle: String
    )

    private fun parseLanFeedEvent(text: String, kind: String): ParsedLanFeed {
        val weaponLabel = Regex("\\(([^)]+)\\)\\s*$").find(text)?.groupValues?.getOrNull(1)?.trim()
        val body = text.replace(Regex("\\s*\\([^)]+\\)\\s*$"), "").trim()
        val parts = when (kind) {
            "WRECK" -> body.split(" destruiu ", limit = 2)
            "BLOCK" -> body.split(" bloqueou ", limit = 2)
            else -> body.split(" atingiu ", limit = 2)
        }
        val first = parts.getOrNull(0)?.trim()
        val second = parts.getOrNull(1)?.trim()
        val wl = weaponLabel?.lowercase().orEmpty()
        val iconKind = when {
            wl.contains("descarga") || wl.contains("shunt") -> PowerUpType.SHUNT.name
            wl.contains("choque") || wl.contains("barge") -> PowerUpType.BARGE.name
            wl.contains("raio") || wl.contains("bolt") -> PowerUpType.BOLT.name
            wl.contains("mina") || wl.contains("mine") -> PowerUpType.MINE.name
            wl.contains("neve") || wl.contains("snow") -> PowerUpType.SNOWBALL.name
            wl.contains("nitro") -> PowerUpType.NITRO.name
            wl.contains("escudo") || wl.contains("shield") -> PowerUpType.SHIELD.name
            wl.contains("reparo") || wl.contains("repair") -> PowerUpType.REPAIR.name
            else -> null
        }
        val hitTitle = if (!weaponLabel.isNullOrBlank()) "${weaponLabel.uppercase()}!" else "IMPACTO!"
        return if (kind == "BLOCK") {
            // Host text is "${defender.name} bloqueou ${attacker.name} ($wName)"
            ParsedLanFeed(attackerName = second, victimName = first, weaponLabel = weaponLabel?.uppercase(), iconKind = iconKind, hitTitle = hitTitle)
        } else {
            ParsedLanFeed(attackerName = first, victimName = second, weaponLabel = weaponLabel?.uppercase(), iconKind = iconKind, hitTitle = hitTitle)
        }
    }

    private fun awardPlayerPopup(
        playerIndex: Int,
        label: String,
        points: Int,
        tone: String,
        subject: String? = null,
        iconKind: String? = null,
        pushToFeed: Boolean = true
    ) {
        if (playerIndex !in 0..3) return
        val localSlot = if (raceMode == RaceMode.LAN) localPlayerIndex else 0
        viewportPopup[playerIndex] = HudPopupEvent(nextPopupId++, label, points, tone, subject, iconKind)
        viewportPopupTimer[playerIndex] = 2.2f
        if (pushToFeed && raceMode != RaceMode.SPLIT && playerIndex == localSlot) {
            val mappedTone = when (tone) {
                "rose" -> "taken"
                "amber" -> "bonus"
                "emerald" -> "boost"
                "cyan" -> "hit"
                else -> tone
            }
            addFeed(
                text = label,
                badge = null,
                subtext = subject,
                tone = mappedTone,
                points = points,
                iconKind = iconKind,
                isVictim = tone == "rose",
                ttlSec = if (points >= 120) 2.8f else 2.2f
            )
        }
    }

    private fun addFeed(
        text: String,
        badge: String?,
        subtext: String?,
        tone: String,
        points: Int = 0,
        iconKind: String? = null,
        isVictim: Boolean = false,
        ttlSec: Float = 2.6f
    ) {
        combatFeed.add(0, CombatFeedEntry(nextFeedId++, text, badge, subtext, tone, points, iconKind, isVictim))
        combatFeedTimers.add(0, ttlSec)
        while (combatFeed.size > 2) {
            combatFeed.removeAt(combatFeed.lastIndex)
            if (combatFeedTimers.size > combatFeed.size) combatFeedTimers.removeAt(combatFeedTimers.lastIndex)
        }
        hudDirty = true
    }

    private fun triggerCameraShake(playerIndex: Int, amount: Float) {
        if (playerIndex in 0..3) {
            camSmooth[playerIndex].shake = max(camSmooth[playerIndex].shake, amount)
        }
    }

    private fun spawnBurstParticles(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float) {
        for (i in 0 until count) {
            if (particles.size > 380) particles.removeAt(0)
            val ang = Random.nextFloat() * 6.283f
            val spd = 3f + Random.nextFloat() * 14f
            particles.add(
                ParticleData(
                    x = x, y = y, z = z,
                    vx = cos(ang) * spd,
                    vy = 2f + Random.nextFloat() * 9f,
                    vz = sin(ang) * spd,
                    life = 0.35f + Random.nextFloat() * 0.45f,
                    maxLife = 0.8f,
                    size = 0.28f + Random.nextFloat() * 0.42f,
                    r = r, g = g, b = b
                )
            )
        }
    }

    private fun spawnSnowPowderBurst(x: Float, y: Float, z: Float, count: Int) {
        for (i in 0 until count) {
            if (smokeParticles.size > 280) smokeParticles.removeAt(0)
            val ang = Random.nextFloat() * 6.283f
            val spd = 2.0f + Random.nextFloat() * 8.5f
            val tint = 0.94f + Random.nextFloat() * 0.06f
            smokeParticles.add(
                ParticleData(
                    x = x + (Random.nextFloat() - 0.5f) * 1.1f,
                    y = y + Random.nextFloat() * 0.8f,
                    z = z + (Random.nextFloat() - 0.5f) * 1.1f,
                    vx = cos(ang) * spd,
                    vy = 1.6f + Random.nextFloat() * 4.5f,
                    vz = sin(ang) * spd,
                    life = 0.55f + Random.nextFloat() * 0.45f,
                    maxLife = 1.0f,
                    size = 0.95f + Random.nextFloat() * 0.75f,
                    r = tint, g = tint, b = 1.0f,
                    additive = false
                )
            )
        }
    }

    /**
     * Called once per OpenGL frame inside GLSurfaceView.Renderer.onDrawFrame
     */
    fun stepFrame(rawDt: Float) {
        while (true) {
            val cmd = commandQueue.poll() ?: break
            cmd()
        }

        if (isInBackground) {
            if (hudDirty) {
                hudDirty = false
                onHudUpdate(buildHudSnapshot())
            }
            return
        }

        val dt = rawDt.coerceIn(0.001f, MAX_FRAME_DT)
        if (showcaseMode) {
            showcaseTime += dt
            when (showcaseTransPhase) {
                ShowcaseTransPhase.IDLE -> {
                    if (showcaseDragPauseTimer > 0f) {
                        showcaseDragPauseTimer = max(0f, showcaseDragPauseTimer - dt)
                    } else {
                        showcaseTurntableAngle = (showcaseTurntableAngle + dt * 0.22f) % (2f * PI.toFloat())
                    }
                    showcaseCarX = 0f
                    showcaseCarZ = 0f
                    showcaseCarHeading = showcaseTurntableAngle
                    showcaseDoorOpen = max(0f, showcaseDoorOpen - dt * 2.4f)
                    if (showcaseBrake > 0.05f) {
                        showcaseWheelVel = max(0f, showcaseWheelVel - 42f * dt)
                    } else if (showcaseThrottle > 0.05f) {
                        val targetVel = showcaseThrottle.coerceIn(0f, 1f) * 26f
                        showcaseWheelVel += (targetVel - showcaseWheelVel) * (1f - exp(-6f * dt))
                    } else {
                        showcaseWheelVel *= exp(-2.2f * dt)
                        if (showcaseWheelVel < 0.02f) showcaseWheelVel = 0f
                    }
                    showcaseWheelSpin = (showcaseWheelSpin + showcaseWheelVel * dt) % (2f * PI.toFloat())
                }
                ShowcaseTransPhase.ALIGNING -> {
                    val dur = 0.36f
                    showcaseTransTimer += dt
                    val p = (showcaseTransTimer / dur).coerceIn(0f, 1f)
                    val ease = 1f - (1f - p) * (1f - p) * (1f - p)
                    // Shortest angular path toward +PI/2 (nose pointing straight at East garage door +X)
                    val twoPi = 2f * PI.toFloat()
                    val targetExitAngle = PI.toFloat() * 0.5f
                    var diff = (targetExitAngle - showcaseStartAngle) % twoPi
                    if (diff > PI.toFloat()) diff -= twoPi
                    if (diff < -PI.toFloat()) diff += twoPi
                    showcaseTurntableAngle = showcaseStartAngle + diff * ease
                    showcaseCarHeading = showcaseTurntableAngle
                    showcaseCarX = 0f
                    showcaseCarZ = 0f
                    showcaseDoorOpen = p.coerceIn(0f, 1f)
                    showcaseWheelVel *= exp(-4f * dt)
                    showcaseWheelSpin = (showcaseWheelSpin + showcaseWheelVel * dt) % twoPi
                    if (p >= 1f) {
                        showcaseTurntableAngle = targetExitAngle
                        showcaseCarHeading = targetExitAngle
                        showcaseDoorOpen = 1f
                        showcaseTransPhase = ShowcaseTransPhase.EXITING
                        showcaseTransTimer = 0f
                        audio.playShowcaseCarExit()
                    }
                }
                ShowcaseTransPhase.EXITING -> {
                    val dur = 0.54f
                    showcaseTransTimer += dt
                    val p = (showcaseTransTimer / dur).coerceIn(0f, 1f)
                    val easeIn = p * p
                    val exitHeading = PI.toFloat() * 0.5f
                    showcaseCarX = easeIn * 15.2f
                    showcaseCarZ = 0f
                    showcaseCarHeading = exitHeading
                    showcaseDoorOpen = 1f
                    showcaseWheelVel = 18f + 16f * p
                    showcaseWheelSpin = (showcaseWheelSpin + showcaseWheelVel * dt) % (2f * PI.toFloat())
                    if (p >= 1f) {
                        val nextCar = pendingShowcaseCar
                        if (nextCar != null) {
                            showcaseCars = mutableListOf(nextCar)
                            showcaseSilhouette = pendingShowcaseSilhouette
                            showcaseTime = 0f
                            pendingShowcaseCar = null
                        }
                        showcaseCarX = 15.2f
                        showcaseCarZ = 0f
                        // Enter heading -X so the camera immediately sees the side profile & front 3/4
                        showcaseCarHeading = -PI.toFloat() * 0.5f
                        showcaseTransPhase = ShowcaseTransPhase.ENTERING
                        showcaseTransTimer = 0f
                        audio.playShowcaseCarEnter()
                    }
                }
                ShowcaseTransPhase.ENTERING -> {
                    val dur = 0.66f
                    showcaseTransTimer += dt
                    val p = (showcaseTransTimer / dur).coerceIn(0f, 1f)
                    val easeOut = 1f - (1f - p) * (1f - p) * (1f - p)
                    val enterHeading = -PI.toFloat() * 0.5f
                    showcaseCarX = 15.2f * (1f - easeOut)
                    showcaseCarZ = 0f
                    showcaseCarHeading = enterHeading
                    // Begin lowering the garage shutter smoothly once the new car clears the doorway
                    showcaseDoorOpen = if (p < 0.62f) 1f else (1f - (p - 0.62f) / 0.38f).coerceIn(0f, 1f)
                    showcaseWheelVel = 22f * (1f - p)
                    showcaseWheelSpin = (showcaseWheelSpin + showcaseWheelVel * dt) % (2f * PI.toFloat())
                    if (p >= 1f) {
                        showcaseCarX = 0f
                        showcaseCarZ = 0f
                        // Parked showing its full side flank; idle +dt rotation sweeps straight to front headlights!
                        showcaseTurntableAngle = enterHeading
                        showcaseCarHeading = enterHeading
                        showcaseDoorOpen = 0f
                        showcaseWheelVel = 0f
                        val chained = pendingShowcaseCar
                        if (chained != null &&
                            (chained.id != showcaseCars.firstOrNull()?.id ||
                                chained.paletteId != showcaseCars.firstOrNull()?.paletteId ||
                                pendingShowcaseSilhouette != showcaseSilhouette)
                        ) {
                            showcaseStartAngle = showcaseTurntableAngle
                            showcaseTransPhase = ShowcaseTransPhase.ALIGNING
                            showcaseTransTimer = 0f
                            audio.playShowcaseStop()
                        } else {
                            pendingShowcaseCar = null
                            showcaseTransPhase = ShowcaseTransPhase.IDLE
                            showcaseTransTimer = 0f
                        }
                    }
                }
            }
            if (hudDirty) {
                hudDirty = false
                onHudUpdate(buildHudSnapshot())
            }
            return
        }

        // Drain incoming Wi-Fi packets before PAUSED check so unpause snapshots take effect immediately
        if (isLanClientMode && raceMode == RaceMode.LAN) {
            drainIncomingLanPackets()
        }

        if (phase == GamePhase.PAUSED || phase == GamePhase.GAMEOVER) {
            if (raceMode == RaceMode.LAN && !isLanClientMode && hostSnapshotPending.getAndSet(false)) {
                val wantWorld = hostSnapshotRequestWorld.getAndSet(false)
                latestHostLanSnapshot.set(buildLanRaceSnapshot(wantWorld))
            }
            if (hudDirty) {
                hudDirty = false
                onHudUpdate(buildHudSnapshot())
            }
            return
        }

        if (lanBannerTimer > 0f) {
            lanBannerTimer = max(0f, lanBannerTimer - dt)
            if (lanBannerTimer == 0f) {
                lanStatusBanner = null
                hudDirty = true
            }
        }

        // Defensive invariant: never stay trapped in LAN client interpolation outside LAN mode
        if (isLanClientMode && raceMode != RaceMode.LAN) {
            clearLanRuntimeState()
        }

        // LAN Client: timestamped 3D entity interpolation buffer (~70ms delay) with mild late-packet extrapolation
        if (isLanClientMode) {
            val nowMs = android.os.SystemClock.elapsedRealtime()
            val wheelAlpha = 1f - exp(-15f * dt)
            racers.forEach { r ->
                if (!lanWorldInterpolator.sampleEntity(r.id, nowMs, scratchInterpPose)) {
                    return@forEach
                }
                r.x = scratchInterpPose.x
                r.y = scratchInterpPose.y
                r.z = scratchInterpPose.z
                r.vx = scratchInterpPose.vx
                r.vz = scratchInterpPose.vz
                r.heading = scratchInterpPose.heading
                r.bumpPitchX = scratchInterpPose.pitch
                r.bumpTiltZ = scratchInterpPose.roll
                r.steerAngle = scratchInterpPose.steerVisual
                r.airHeight = scratchInterpPose.airHeight

                val prevVisSpd = clientVisualSpeedMap[r.id] ?: scratchInterpPose.speed
                val nextVisSpd = prevVisSpd + (scratchInterpPose.speed - prevVisSpd) * wheelAlpha
                clientVisualSpeedMap[r.id] = nextVisSpd
                r.speed = nextVisSpd
                r.wheelSpin = (r.wheelSpin + (nextVisSpd / 0.36f) * dt) % (2f * PI.toFloat())

                r.renderX = r.x
                r.renderY = r.y
                r.renderZ = r.z
                r.renderHeading = r.heading
                r.renderAirHeight = r.airHeight
                r.renderHopY = r.hopY
                r.renderBumpPitchX = r.bumpPitchX
                r.renderBumpTiltZ = r.bumpTiltZ
                r.renderSteerAngle = r.steerAngle
                r.renderWheelSpin = r.wheelSpin
                r.renderFwdX = r.fwdX
                r.renderFwdY = r.fwdY
                r.renderFwdZ = r.fwdZ
                r.renderUpX = r.upX
                r.renderUpY = r.upY
                r.renderUpZ = r.upZ
                r.hasRenderPose = true

                if (scratchInterpPose.snapped && r.playerIndex == localPlayerIndex) {
                    camSmooth[0].initialized = false
                }
            }
            // Extrapolate traffic, projectiles & animals smoothly between snapshots
            trafficCars.forEach { tc ->
                tc.x += tc.vx * dt
                tc.z += tc.vz * dt
            }
            projectiles.forEach { p ->
                if (!p.isPlanted) {
                    p.x += p.vx * dt
                    p.z += p.vz * dt
                }
            }
            pickups.forEach { it.rotPhase += dt }
            val localR = racers.firstOrNull { it.playerIndex == localPlayerIndex && !it.isPolice }
            if (localR != null) {
                if (lastAudioCarId != localR.carSpec.id) {
                    lastAudioCarId = localR.carSpec.id
                    audio.setPlayerCar(localR.carSpec)
                }
                val activeAudio = (phase == GamePhase.PLAYING || countdownTimer > 0f) && localR.wreckTimer <= 0f
                val ts0 = touchStates[0]
                val keys0 = pressedKeys
                var lanThr = if (ts0.autoAccelerate && !ts0.brake) 1f else if (ts0.throttle) 1f else 0f
                var lanBrk = if (ts0.brake) 1f else 0f
                if (gamepadThrottle[0] > 0.05f) lanThr = max(lanThr, gamepadThrottle[0])
                if (gamepadBrake[0] > 0.05f) lanBrk = max(lanBrk, gamepadBrake[0])
                if (keys0.isNotEmpty()) {
                    if (keys0.contains(android.view.KeyEvent.KEYCODE_W) || keys0.contains(android.view.KeyEvent.KEYCODE_DPAD_UP)) lanThr = 1f
                    if (keys0.contains(android.view.KeyEvent.KEYCODE_S) || keys0.contains(android.view.KeyEvent.KEYCODE_DPAD_DOWN)) lanBrk = 1f
                }
                val boostingNow = localR.boostTimer > 0f
                val speedNormLan = (localR.speed / 58f).coerceIn(0f, 1.35f)
                val inGravelZoneLan = currentTrackSpec.gravelZones.isNotEmpty() && TrackMath.isProgressInZones(localR.progress, currentTrackSpec.gravelZones)
                val inMudZoneLan = currentTrackSpec.mudZones.isNotEmpty() && TrackMath.isProgressInZones(localR.progress, currentTrackSpec.mudZones)
                val inGravelLan = inGravelZoneLan || inMudZoneLan
                audio.updateEngine(
                    active = activeAudio,
                    rpmNorm = localR.rpmRatio,
                    boosting = boostingNow,
                    throttleNorm = lanThr,
                    brakingNorm = lanBrk,
                    speedNorm = speedNormLan,
                    onGridCountdown = countdownTimer > 0f
                )
                audio.updateDriftAudio(
                    active = phase == GamePhase.PLAYING && localR.wreckTimer <= 0f,
                    drifting = localR.drifting,
                    lateralG = if (localR.drifting) 1.25f else 0.35f,
                    speedNorm = speedNormLan,
                    onCurb = localR.onCurb,
                    offroad = localR.surfaceType == SurfaceType.SHOULDER,
                    airborne = localR.airHeight > 0.25f,
                    pan = (localR.driftDir * 0.35f).coerceIn(-0.6f, 0.6f),
                    brakingNorm = lanBrk,
                    inGravel = inGravelLan
                )
                if (phase == GamePhase.PLAYING && countdownTimer <= 0f && localR.wreckTimer <= 0f && localR.airHeight < 0.25f) {
                    haptics?.updateTerrainRumble(
                        surfaceType = localR.surfaceType,
                        onCurb = localR.onCurb,
                        inGravel = inGravelZoneLan,
                        inMud = inMudZoneLan,
                        trackTheme = currentTrackSpec.theme,
                        speedNorm = speedNormLan,
                        dt = dt
                    )
                }
                if (phase == GamePhase.PLAYING && countdownTimer <= 0f && localR.wreckTimer <= 0f) {
                    if (localR.gear != clientPrevGear) {
                        audio.playGearShift(localR.gear > clientPrevGear, boostingNow, hardBraking = lanBrk > 0.35f)
                    }
                    if (localR.drifting) {
                        clientPrevDriftTime += dt
                    } else if (clientPrevDrifting && clientPrevDriftTime >= 0.55f) {
                        audio.playDriftRelease(clientPrevDriftTime)
                        clientPrevDriftTime = 0f
                    } else {
                        clientPrevDriftTime = 0f
                    }
                    if (clientPrevAirHeight > 0.28f && localR.airHeight <= 0.08f) {
                        val landInt = (clientPrevAirHeight / 1.9f).coerceIn(0.45f, 1.25f)
                        localR.suspDipVel = -(2.4f + landInt * 3.8f)
                        localR.bumpPitchVel += (2.4f + landInt * 4.2f)
                        localR.bumpRollVel += (Random.nextFloat() - 0.5f) * 2.2f * landInt
                        camSmooth.getOrNull(0)?.let { it.camDipVel -= (2.8f + landInt * 4.6f) }
                        triggerCameraShake(0, 0.26f + landInt * 0.34f)
                        audio.playLandingThump(landInt)
                        haptics?.onLanding(landInt)
                    }
                    if (boostingNow && !clientPrevBoosting) {
                        audio.playPowerUpUse(PowerUpType.NITRO)
                        haptics?.onNitroFired()
                    }
                    var gotPickup = false
                    for (s in 0 until 3) {
                        val curT = localR.slots[s]
                        val curC = localR.slotCharges[s]
                        if ((curT != null && clientPrevSlots[s] == null) || curC > clientPrevCharges[s]) {
                            gotPickup = true
                        }
                        clientPrevSlots[s] = curT
                        clientPrevCharges[s] = curC
                    }
                    if (gotPickup) {
                        audio.playPickup()
                        haptics?.onPickupCollected()
                    }
                } else {
                    for (s in 0 until 3) {
                        clientPrevSlots[s] = localR.slots[s]
                        clientPrevCharges[s] = localR.slotCharges[s]
                    }
                }
                clientPrevGear = localR.gear
                clientPrevDrifting = localR.drifting
                clientPrevAirHeight = localR.airHeight
                clientPrevBoosting = boostingNow
                clientPrevShield = localR.shieldTimer > 0f
            }
            hudEmitAccum += dt
            if (hudDirty || hudEmitAccum >= 0.050f) {
                hudEmitAccum = 0f
                hudDirty = false
                onHudUpdate(buildHudSnapshot())
            }
            return
        }

        // Brief Blur-style impact micro-freeze (hitstop) on heavy wrecks while VFX keep blasting
        if (hitstopTimer > 0f) {
            hitstopTimer = max(0f, hitstopTimer - dt)
            stepVfx(dt)
            return
        }

        // Fixed timestep accumulator (60 Hz physics) decoupled from rendering FPS
        physicsAccumulator = (physicsAccumulator + dt).coerceAtMost(MAX_FRAME_DT * 2f)
        var fixedSteps = 0
        var keepRunning = true
        while (physicsAccumulator >= FIXED_DT && fixedSteps < MAX_FIXED_STEPS) {
            for (r in racers) {
                r.snapshotPrevPose()
            }
            if (!stepFixedPhysics(FIXED_DT)) {
                keepRunning = false
                break
            }
            physicsAccumulator -= FIXED_DT
            fixedSteps++
        }
        if (!keepRunning) {
            return
        }

        // Interpolate 3D render poses between previous and current fixed physics steps
        val renderAlpha = (physicsAccumulator / FIXED_DT).coerceIn(0f, 1f)
        for (r in racers) {
            r.interpolateRenderPose(renderAlpha)
        }

        // Publish latest Host LAN snapshot non-blockingly for the IO sync coroutine
        if (raceMode == RaceMode.LAN && !isLanClientMode) {
            hostSnapshotAccum += dt
            if (hostSnapshotPending.getAndSet(false) || hostSnapshotAccum >= 0.025f) {
                hostSnapshotAccum = 0f
                val wantWorld = hostSnapshotRequestWorld.getAndSet(false)
                latestHostLanSnapshot.set(buildLanRaceSnapshot(wantWorld))
            }
        }

        // VFX run smoothly once per render frame
        stepVfx(dt)

        // Engine + Continuous Tire Drift / Braking / Gravel / Curb / Wind + Rival Fly-by audio
        updateAudioAndHaptics(dt)

        // Emit HUD snapshot ~20Hz (immediate on discrete hudDirty events)
        hudEmitAccum += dt
        if (hudDirty || hudEmitAccum >= 0.050f) {
            hudEmitAccum = 0f
            hudDirty = false
            onHudUpdate(buildHudSnapshot())
        }
    }

    private fun stepFixedPhysics(dt: Float): Boolean {
        // Active race or FINISHING celebration
        raceTime += dt
        stepWeatherAndStorm(dt)

        if (countdownTimer > 0f) {
            val prevStep = countdownStep
            countdownTimer = max(0f, countdownTimer - dt)
            countdownStep = ceil(countdownTimer).toInt().coerceIn(0, 3)
            if (countdownStep != prevStep && countdownStep > 0) {
                audio.playCountdownBeep(finalGo = false)
                countdownLabel = countdownStep.toString()
                hudDirty = true
            }
            if (countdownTimer == 0f) {
                audio.playCountdownBeep(finalGo = true)
                countdownLabel = "VAI!"
                hudDirty = true
            }
        } else if (raceTime > 4.2f && countdownLabel == "VAI!") {
            countdownLabel = ""
        }

        if (phase == GamePhase.FINISHING) {
            finishCountdownTimer = max(0f, finishCountdownTimer - dt)
            if (finishCountdownTimer == 0f) {
                finalizeRaceToGameOver()
                return false
            }
        }

        // LAN 2-minute post-finish wait window with 30-second countdown
        if (raceMode == RaceMode.LAN && phase == GamePhase.PLAYING && lanFinishWaitRemaining > 0f) {
            val prevSec = ceil(lanFinishWaitRemaining).toInt()
            lanFinishWaitRemaining = max(0f, lanFinishWaitRemaining - dt)
            val curSec = ceil(lanFinishWaitRemaining).toInt()
            if (prevSec > 30 && curSec <= 30) {
                lanStatusBanner = "ATENÇÃO: 30s PARA TERMINAR A CORRIDA!"
                lanBannerTimer = 4.5f
                hudDirty = true
            }
            if (curSec in 1..10 && curSec != lastLanWaitBeepSec) {
                lastLanWaitBeepSec = curSec
                audio.playCountdownBeep(finalGo = false)
                hudDirty = true
            }
            val remainingHumans = racers.count { it.isPlayer && !it.finished }
            if (lanFinishWaitRemaining == 0f || remainingHumans == 0) {
                lanFinishWaitRemaining = -1f
                phase = GamePhase.FINISHING
                finishCountdownTimer = 3.5f
                hudDirty = true
            }
        }

        // Check Split Screen Time Attack timer
        if (raceMode == RaceMode.SPLIT && splitConfig.subMode == SplitScreenSubMode.TIME_ATTACK && countdownTimer <= 0f) {
            splitTimeLimitRemaining = max(0f, splitTimeLimitRemaining - dt)
            if (splitTimeLimitRemaining == 0f) {
                finalizeRaceToGameOver()
                return false
            }
        }
        if (splitGraceRemaining > 0f) {
            splitGraceRemaining = max(0f, splitGraceRemaining - dt)
            if (splitGraceRemaining == 0f) {
                finalizeRaceToGameOver()
                return false
            }
        }

        // Pickups respawn
        for (p in pickups) {
            p.rotPhase += dt
            if (p.respawnTimer > 0f) {
                p.respawnTimer = max(0f, p.respawnTimer - dt)
            }
        }

        // Gather AI hazard hints
        val hazards = projectiles.filter { it.alive }.map {
            val pk = when (it.kind) {
                ProjectileKind.SHUNT -> PowerUpType.SHUNT
                ProjectileKind.MINE -> PowerUpType.MINE
                ProjectileKind.SNOWBALL -> PowerUpType.SNOWBALL
                ProjectileKind.BOLT -> PowerUpType.BOLT
            }
            AiHazardPos(pk, it.x, it.z, it.targetId)
        }

        val leaderPlayer = racers.firstOrNull { it.isPlayer }
        val playerDist = leaderPlayer?.totalDistance ?: 0f

        // Update Racers
        for (r in racers) {
            if (cheatGodMode && r.isPlayer) r.hp = r.maxHp
            if (cheatInfiniteNitro && r.isPlayer && countdownTimer <= 0f) r.boostTimer = max(r.boostTimer, 0.25f)

            val expired = VehiclePhysics.tickRacerSlotTimers(r, dt)
            if (expired.isNotEmpty() && r.isPlayer) hudDirty = true

            // Ghost HP smooth catch-up
            r.ghostHp += (r.hp - r.ghostHp) * min(1f, 3.2f * dt)

            // Bumblebee robot morph ratio (transforms on Nitro or Boost Arrow pad into Dash mode)
            r.beeDashTimer = if (r.wreckTimer > 0f || r.rolloverTimer > 0f) 0f else max(0f, r.beeDashTimer - dt)
            r.headlightFlashTimer = max(0f, r.headlightFlashTimer - dt)

            // Pending Auto-Nitro from Police evade reward
            if (r.pendingAutoNitroTimer > 0f) {
                r.pendingAutoNitroTimer = max(0f, r.pendingAutoNitroTimer - dt)
                if (r.pendingAutoNitroTimer == 0f) {
                    r.boostTimer = max(r.boostTimer, 2.3f)
                    if (Catalog.getBeetleSkin(r.carSpec) == BeetleSkin.BUMBLEBEE) {
                        r.beeDashTimer = max(r.beeDashTimer, 2.3f)
                    }
                    if (isLocalPrimaryRacer(r)) {
                        audio.playPowerUpUse(PowerUpType.NITRO)
                    } else {
                        val (g, p) = spatialGainAndPan(r.x, r.z, 18f)
                        if (g > 0.02f) audio.playPowerUpUse(PowerUpType.NITRO, g, p)
                    }
                }
            }

            val isBee = Catalog.getBeetleSkin(r.carSpec) == BeetleSkin.BUMBLEBEE
            val prevBotRatio = r.bumblebeeBotRatio
            val dashActive = isBee && r.beeDashTimer > 0f && r.wreckTimer <= 0f
            val victoryRun = VehiclePhysics.isBumblebeeVictoryRun(r, isBee)
            val targetBot = if (dashActive || victoryRun) 1f else 0f
            val morphRate = if (targetBot > r.bumblebeeBotRatio) 4.8f else 4.2f
            r.bumblebeeBotRatio += (targetBot - r.bumblebeeBotRatio) * min(1f, morphRate * dt)
            if (targetBot == 0f && r.bumblebeeBotRatio < 0.005f) r.bumblebeeBotRatio = 0f
            if (targetBot == 1f && r.bumblebeeBotRatio > 0.995f) r.bumblebeeBotRatio = 1f
            if (isBee && targetBot == 0f && prevBotRatio >= 0.14f && r.bumblebeeBotRatio < 0.14f) {
                r.headlightFlashTimer = 0.85f
            }

            // Compute Input (Rolling Start / Autopilot / Player / Police / AI)
            var input = DriverInput()
            if (countdownTimer > 0f) {
                // Rolling start pace before green light — still capture human throttle for grid free-revving!
                val autoDecision = AiController.computeAiDecision(r, racers, emptyList(), builtTrack, playerDist, DifficultyLevel.PRO, dt)
                input = autoDecision.input.copy(throttle = (autoDecision.input.throttle * 0.42f).coerceIn(0.2f, 0.52f))
                if (isLocalPrimaryRacer(r)) {
                    val human = readHumanInput(r, dt)
                    lastAudioThrottle = human.throttle
                    lastAudioBrake = human.brake
                }
            } else if (r.finished) {
                // Blur-style post-finish behavior: zero throttle, gentle centering, smooth coast-down to a clean halt
                // inside the finish zone (never driving off P2P maps or racing extra AI laps on loop tracks).
                input = computeBlurPostFinishInput(r)
                if (isLocalPrimaryRacer(r)) {
                    lastAudioThrottle = 0f
                    lastAudioBrake = input.brake
                }
            } else if (r.isPlayer) {
                input = readHumanInput(r, dt)
                if (isLocalPrimaryRacer(r)) {
                    lastAudioThrottle = input.throttle
                    lastAudioBrake = input.brake
                }
            } else {
                if (r.isPolice) stepPoliceTarget(r, dt)
                val dec = AiController.computeAiDecision(r, racers, hazards, builtTrack, playerDist, difficulty, dt)
                input = dec.input
                if (dec.firePowerUp.selectSlot in 0..2) {
                    r.activeSlot = dec.firePowerUp.selectSlot
                }
                if (dec.firePowerUp.fire) {
                    activatePowerUp(r, dec.firePowerUp.backward)
                }
                AiController.stepAiSectorLearning(r)
            }

            // Physics step
            val inDraft = computeSlipstream(r)
            r.inDraft = inDraft
            val weatherGrip = when (currentWeather) {
                WeatherType.RAIN -> 0.88f
                WeatherType.STORM -> 0.83f
                WeatherType.SNOW -> 0.76f
                WeatherType.SANDSTORM -> 0.9f
                else -> 1.0f
            }
            val isFarmTrack = currentTrackSpec.theme == TrackTheme.FARM
            val inMudZone = currentTrackSpec.mudZones.isNotEmpty() && TrackMath.isProgressInZones(r.progress, currentTrackSpec.mudZones)
            val inGravelZone = currentTrackSpec.gravelZones.isNotEmpty() && TrackMath.isProgressInZones(r.progress, currentTrackSpec.gravelZones)
            if (isLocalPrimaryRacer(r)) {
                lastAudioInDirt = inMudZone || inGravelZone || r.surfaceType == SurfaceType.SHOULDER
                lastHapticsInGravel = inGravelZone
                lastHapticsInMud = inMudZone
            }
            val clearance = VehiclePhysics.getGroundClearance(r.carSpec.bodyStyle)
            val prevTerrainLoss = r.terrainSlowLoss
            if (isFarmTrack && r.airHeight < 0.25f && (inMudZone || inGravelZone)) {
                val rampRate = if (inMudZone) 0.025f else 0.015f
                val nextLoss = if (prevTerrainLoss < 0.005f) {
                    0.005f
                } else {
                    (prevTerrainLoss + rampRate * dt).coerceIn(0.005f, 0.05f)
                }
                r.terrainSlowLoss = nextLoss
            } else if (prevTerrainLoss > 0f) {
                r.terrainSlowLoss = max(0f, prevTerrainLoss - 0.08f * dt)
            }
            val terrainSpeedMult = if (isFarmTrack) (1f - r.terrainSlowLoss).coerceIn(0.95f, 1f) else 1f
            val surfaceGrip = when {
                inMudZone -> when {
                    isFarmTrack -> when (clearance) {
                        GroundClearance.OFFROAD -> 0.98f
                        GroundClearance.NORMAL -> 0.95f
                        GroundClearance.LOW -> 0.93f
                    }
                    else -> when (clearance) {
                        GroundClearance.OFFROAD -> 0.88f
                        GroundClearance.NORMAL -> 0.78f
                        GroundClearance.LOW -> 0.72f
                    }
                }
                inGravelZone -> when {
                    isFarmTrack -> when (clearance) {
                        GroundClearance.OFFROAD -> 1.00f
                        GroundClearance.NORMAL -> 0.98f
                        GroundClearance.LOW -> 0.97f
                    }
                    else -> when (clearance) {
                        GroundClearance.OFFROAD -> 1.00f
                        GroundClearance.NORMAL -> 0.96f
                        GroundClearance.LOW -> 0.93f
                    }
                }
                else -> 1.0f
            }
            val env = EnvironmentForces(
                windX = currentTrackSpec.windX,
                windZ = currentTrackSpec.windZ,
                inDraft = inDraft,
                trackGripMult = currentTrackSpec.gripFactor * surfaceGrip,
                weatherGripMult = weatherGrip,
                terrainSpeedMult = terrainSpeedMult
            )
            val prevWrecked = r.wreckTimer > 0f
            val prevGear = r.gear
            val wasDrifting = r.drifting
            val prevDriftTime = r.driftTime
            val prevAirHeight = r.airHeight
            val prevProgress = r.progress
            val res = VehiclePhysics.stepRacerPhysics(
                r, input, builtTrack, dt, totalLaps, raceTime, env,
                brokenObstacles = brokenObstacleIndices,
                brokenSigns = brokenSignIndices
            )
            // Apply exact progressive non-compounding 0.5% -> 5.0% speed loss on Fazenda Aurora slow terrains
            if (r.airHeight < 0.25f && r.speed > 12f && r.boostTimer <= 0f) {
                if (isFarmTrack) {
                    if (r.terrainSlowLoss > prevTerrainLoss) {
                        val stepFactor = ((1f - r.terrainSlowLoss) / (1f - prevTerrainLoss)).coerceIn(0.95f, 1f)
                        r.vx *= stepFactor
                        r.vz *= stepFactor
                        r.speed *= stepFactor
                    }
                } else if (inMudZone) {
                    val mudFactor = when (clearance) {
                        GroundClearance.OFFROAD -> 0.12f
                        GroundClearance.NORMAL -> 0.26f
                        GroundClearance.LOW -> 0.42f
                    }
                    val mudDrag = kotlin.math.exp(-mudFactor * dt)
                    r.vx *= mudDrag
                    r.vz *= mudDrag
                    r.speed *= mudDrag
                } else if (inGravelZone && clearance == GroundClearance.OFFROAD && input.throttle > 0.3f) {
                    val boost = 1f + 0.05f * dt
                    r.vx *= boost
                    r.vz *= boost
                    r.speed *= boost
                }
            }
            // Broken wooden bridge launch lip (gravity & touchdown now run unconditionally inside VehiclePhysics)
            if (currentTrackSpec.jumpZones.isNotEmpty() && r.wreckTimer <= 0f && r.rolloverTimer <= 0f && !r.inLoop && !r.loopFalling) {
                val crossedLaunchLip = currentTrackSpec.jumpZones.any { jz ->
                    val hitStart = prevProgress < jz.start && r.progress >= jz.start && (r.progress - prevProgress) < 0.20f
                    val onRampLip = r.progress in (jz.start - 0.004f)..(jz.start + 0.006f) && r.airHeight < 0.18f
                    hitStart || onRampLip
                }
                if (crossedLaunchLip && r.airHeight < 0.35f && r.speed > 9f) {
                    r.verticalVel = (r.speed * 0.24f + 5.2f).coerceIn(10.8f, 16.8f)
                    r.airHeight = max(r.airHeight, 0.30f)
                    if (r.isPlayer && r.playerIndex == 0) {
                        triggerCameraShake(0, 0.18f)
                        awardPlayerPopup(0, "SALTO NA PONTE!", 150, "amber", iconKind = "JUMP")
                    }
                }
            }
            // Gently park finished cars once they finish coasting down (prevents slow creeping)
            if (r.finished && !r.inLoop && !r.loopFalling && r.wreckTimer <= 0f && r.speed < 2.6f) {
                val stopDamp = exp(-10f * dt)
                r.vx *= stopDamp
                r.vz *= stopDamp
                if (hypot(r.vx, r.vz) < 0.22f) {
                    r.vx = 0f; r.vz = 0f
                }
                r.speed = hypot(r.vx, r.vz)
                r.angularVel = 0f
                r.drifting = false
                r.boostTimer = 0f
            }
            val landedImpactStrength = res.landedImpactStrength
            if (landedImpactStrength > 0f) {
                val fxL = sin(r.heading); val fzL = cos(r.heading)
                val rxL = cos(r.heading); val rzL = -sin(r.heading)
                val dustCount = (8 + (landedImpactStrength * 6f).toInt()).coerceIn(8, 16)
                spawnBurstParticles(r.x + fxL * 1.1f + rxL * 0.85f, r.y + 0.16f, r.z + fzL * 1.1f + rzL * 0.85f, dustCount / 2, 0.72f, 0.54f, 0.36f)
                spawnBurstParticles(r.x + fxL * 1.1f - rxL * 0.85f, r.y + 0.16f, r.z + fzL * 1.1f - rzL * 0.85f, dustCount / 2, 0.72f, 0.54f, 0.36f)
                spawnBurstParticles(r.x - fxL * 1.1f + rxL * 0.85f, r.y + 0.18f, r.z - fzL * 1.1f + rzL * 0.85f, dustCount / 2, 0.68f, 0.48f, 0.30f)
                spawnBurstParticles(r.x - fxL * 1.1f - rxL * 0.85f, r.y + 0.18f, r.z - fzL * 1.1f - rzL * 0.85f, dustCount / 2, 0.68f, 0.48f, 0.30f)
                if (landedImpactStrength > 0.65f) {
                    spawnBurstParticles(r.x, r.y + 0.20f, r.z, 8, 1.0f, 0.76f, 0.26f)
                }
                if (r.isPlayer && r.playerIndex in camSmooth.indices) {
                    camSmooth[r.playerIndex].camDipVel -= (2.8f + landedImpactStrength * 4.6f)
                    triggerCameraShake(r.playerIndex, 0.26f + landedImpactStrength * 0.34f)
                }
            }
            if (isLocalPrimaryRacer(r)) {
                if (r.gear != prevGear && countdownTimer <= 0f) {
                    audio.playGearShift(r.gear > prevGear, r.boostTimer > 0f, hardBraking = input.brake > 0.35f)
                }
                if (wasDrifting && !r.drifting && prevDriftTime >= 0.55f) {
                    audio.playDriftRelease(prevDriftTime)
                }
                if (landedImpactStrength > 0f) {
                    audio.playLandingThump(landedImpactStrength)
                    haptics?.onLanding(landedImpactStrength)
                } else if (prevAirHeight > 0.25f && r.airHeight <= 0.05f) {
                    val landInt = (prevAirHeight / 1.9f).coerceIn(0.35f, 1.25f)
                    r.suspDipVel = -(2.4f + landInt * 3.8f)
                    r.bumpPitchVel += (2.4f + landInt * 4.2f)
                    camSmooth.getOrNull(r.playerIndex)?.let { it.camDipVel -= (2.8f + landInt * 4.6f) }
                    triggerCameraShake(r.playerIndex, 0.26f + landInt * 0.34f)
                    audio.playLandingThump(landInt)
                    haptics?.onLanding(landInt)
                }
            }
            // Fiery sparks whenever touching/grazing solid bridge or gantry columns!
            if (res.pillarImpact > 0.3f) {
                val sparkCount = if (res.pillarGrazing) 12 else 18
                spawnBurstParticles(res.pillarContactX, r.y + 0.75f, res.pillarContactZ, sparkCount, 1.0f, 0.72f, 0.16f)
                spawnBurstParticles(res.pillarContactX, r.y + 0.90f, res.pillarContactZ, sparkCount / 2, 1.0f, 0.35f, 0.08f)
            }
            // Spawn tumbling knocked-down roadside obstacles & chevron signs
            if (res.brokenObstacleHits.isNotEmpty()) {
                for (obsIdx in res.brokenObstacleHits) {
                    if (!brokenObstacleIndices.add(obsIdx)) continue
                    val obs = builtTrack.roadsideObstacles.getOrNull(obsIdx) ?: continue
                    val kpKind = when (obs.kind) {
                        RoadsideObstacleKind.PILLAR -> KnockedPropKind.PILLAR
                        RoadsideObstacleKind.BARRIER -> KnockedPropKind.BARRIER
                        RoadsideObstacleKind.ROCK -> KnockedPropKind.ROCK
                    }
                    val spdScale = if (obs.kind == RoadsideObstacleKind.ROCK) 0.72f else 1.05f
                    if (knockedProps.size >= 40) knockedProps.removeAt(0)
                    knockedProps.add(
                        KnockedPropState(
                            kind = kpKind,
                            x = obs.x,
                            y = obs.y + if (obs.kind == RoadsideObstacleKind.PILLAR) 2.2f else 0.5f,
                            z = obs.z,
                            groundY = obs.y,
                            vx = r.vx * spdScale + (Random.nextFloat() - 0.5f) * 6f,
                            vy = (if (obs.kind == RoadsideObstacleKind.ROCK) 5.5f else 8.2f) + min(7f, r.speed * 0.14f),
                            vz = r.vz * spdScale + (Random.nextFloat() - 0.5f) * 6f,
                            rotY = obs.rotY,
                            spinX = (Random.nextFloat() - 0.5f) * 9f,
                            spinY = (Random.nextFloat() - 0.5f) * 6f,
                            spinZ = (Random.nextFloat() - 0.5f) * 9f,
                            radius = obs.radius,
                            accentHex = currentTrackSpec.accentLightHex,
                            life = 4.6f,
                            maxLife = 4.6f
                        )
                    )
                    when (obs.kind) {
                        RoadsideObstacleKind.ROCK -> spawnBurstParticles(obs.x, obs.y + 0.5f, obs.z, 8, 0.55f, 0.58f, 0.62f)
                        RoadsideObstacleKind.BARRIER -> spawnBurstParticles(obs.x, obs.y + 0.6f, obs.z, 10, 0.98f, 0.48f, 0.12f)
                        RoadsideObstacleKind.PILLAR -> spawnBurstParticles(obs.x, obs.y + 1.2f, obs.z, 8, 0.78f, 0.84f, 0.90f)
                    }
                    if (isLocalPrimaryRacer(r)) {
                        audio.playWallScrape(if (obs.kind == RoadsideObstacleKind.ROCK) 0.75f else 0.55f)
                        triggerCameraShake(r.playerIndex, if (obs.kind == RoadsideObstacleKind.ROCK) 0.16f else 0.10f)
                        haptics?.onRoadsideObstacleKnocked(obs.kind)
                    } else {
                        val (g, p) = spatialGainAndPan(obs.x, obs.z, 18f)
                        if (g > 0.02f) audio.playWallScrape(if (obs.kind == RoadsideObstacleKind.ROCK) 0.7f else 0.5f, p, g)
                    }
                }
            }
            if (res.brokenSignHits.isNotEmpty()) {
                for (csIdx in res.brokenSignHits) {
                    if (!brokenSignIndices.add(csIdx)) continue
                    val cs = builtTrack.curveSigns.getOrNull(csIdx) ?: continue
                    if (knockedProps.size >= 40) knockedProps.removeAt(0)
                    knockedProps.add(
                        KnockedPropState(
                            kind = KnockedPropKind.CHEVRON,
                            x = cs.x,
                            y = cs.y + 1.1f,
                            z = cs.z,
                            groundY = cs.y,
                            vx = r.vx * 1.1f + (Random.nextFloat() - 0.5f) * 5f,
                            vy = 7.8f + min(6.5f, r.speed * 0.14f),
                            vz = r.vz * 1.1f + (Random.nextFloat() - 0.5f) * 5f,
                            rotY = cs.rotY,
                            spinX = (Random.nextFloat() - 0.5f) * 10f,
                            spinY = (Random.nextFloat() - 0.5f) * 7f,
                            spinZ = (Random.nextFloat() - 0.5f) * 10f,
                            turnDir = cs.turnDir,
                            life = 4.4f,
                            maxLife = 4.4f
                        )
                    )
                    spawnBurstParticles(cs.x, cs.y + 1.4f, cs.z, 8, 0.98f, 0.82f, 0.22f)
                    if (isLocalPrimaryRacer(r)) {
                        audio.playWallScrape(0.45f)
                        triggerCameraShake(r.playerIndex, 0.08f)
                        haptics?.onChevronSignKnocked()
                    } else {
                        val (g, p) = spatialGainAndPan(cs.x, cs.z, 18f)
                        if (g > 0.02f) audio.playWallScrape(0.45f, p, g)
                    }
                }
            }
            if (isLocalPrimaryRacer(r)) {
                val maxWallOrPillar = max(res.wallImpact, res.pillarImpact)
                if (res.pillarGrazing && res.pillarImpact > 0.3f && res.wallImpact < 4.2f) {
                    audio.playWallScrape((res.pillarImpact / 6.5f).coerceIn(0.45f, 1.0f))
                    triggerCameraShake(r.playerIndex, 0.08f)
                    haptics?.onWallImpact(res.pillarImpact, isPillar = true, isGraze = true)
                } else if (maxWallOrPillar > 4.2f) {
                    val heavyHit = (!res.pillarGrazing && res.pillarImpact > 11f) || res.wallImpact > 14f
                    audio.playImpact(heavy = heavyHit, intensity = (maxWallOrPillar / 13f).coerceIn(0.5f, 1.35f))
                    triggerCameraShake(r.playerIndex, if (heavyHit) 0.30f else 0.16f)
                    haptics?.onWallImpact(maxWallOrPillar, isPillar = res.pillarImpact > res.wallImpact, isGraze = false)
                } else if (res.wallImpact > 1.8f) {
                    audio.playWallScrape((res.wallImpact / 4.5f).coerceIn(0.4f, 1.0f))
                    haptics?.onWallImpact(res.wallImpact, isPillar = false, isGraze = true)
                }
            } else {
                val maxWallOrPillar = max(res.wallImpact, res.pillarImpact)
                if (maxWallOrPillar > 4.2f) {
                    val (g, p) = spatialGainAndPan(r.x, r.z, 22f)
                    if (g > 0.02f) audio.playImpact(heavy = maxWallOrPillar > 14f, intensity = (maxWallOrPillar / 14f).coerceIn(0.5f, 1.1f), pan = p, volScale = g)
                }
            }
            if (!r.isPlayer && (res.wallImpact > 9f || res.pillarImpact > 4f)) {
                AiController.recordAiSectorFault(r, 1)
            }
            if (!prevWrecked && r.wreckTimer > 0f && r.isPolice && r.lastDamagerId != null) {
                val killer = racers.firstOrNull { it.id == r.lastDamagerId }
                if (killer != null && killer.isPlayer) {
                    killer.fanScore += 250
                    killer.kills++
                    awardPlayerPopup(killer.playerIndex, "VIATURA ABATIDA!", 250, "emerald", iconKind = "POLICE")
                }
            }

            // Finish line crossing
            if (r.finished && r.finishOrder == Int.MAX_VALUE) {
                r.finishOrder = ++finishOrderCounter
                if (r.isPlayer) {
                    if (phase == GamePhase.PLAYING) {
                        TrackMath.computeRaceRankings(racers)
                        if (isLocalPrimaryRacer(r)) {
                            audio.playFinishCelebration(r.rank)
                        }
                        if (raceMode == RaceMode.LAN) {
                            val remainingHumans = racers.count { it.isPlayer && !it.finished }
                            if (remainingHumans == 0) {
                                phase = GamePhase.FINISHING
                                finishCountdownTimer = 3.8f
                                lanFinishWaitRemaining = -1f
                            } else if (lanFinishWaitRemaining < 0f) {
                                lanFinishWaitRemaining = 120f
                                lastLanWaitBeepSec = -1
                                lanStatusBanner = "${r.name} VENCEU! 2:00 para os demais terminarem!"
                                lanBannerTimer = 5.5f
                            }
                            hudDirty = true
                        } else if (raceMode != RaceMode.SPLIT || racers.count { it.isPlayer && !it.finished } == 0) {
                            phase = GamePhase.FINISHING
                            finishCountdownTimer = 4.2f
                        } else if (splitGraceRemaining < 0f) {
                            splitGraceRemaining = 12f
                        }
                    }
                }
            }

            // Boost Arrows on road
            if (r.arrowBoostCooldown > 0f) r.arrowBoostCooldown = max(0f, r.arrowBoostCooldown - dt)
            else if (r.wreckTimer <= 0f) {
                for (arrow in builtTrack.boostArrows) {
                    val d = hypot(r.x - arrow.x, r.z - arrow.z)
                    if (d < (if (arrow.isLoopEntry) 6.5f else 3.2f) && abs(r.y - arrow.y) < 3.5f) {
                        r.boostTimer = max(r.boostTimer, 1.55f)
                        if (Catalog.getBeetleSkin(r.carSpec) == BeetleSkin.BUMBLEBEE) {
                            r.beeDashTimer = max(r.beeDashTimer, 1.95f)
                        }
                        val bfx = sin(r.heading); val bfz = cos(r.heading)
                        r.vx += bfx * 7.5f; r.vz += bfz * 7.5f
                        r.speed = hypot(r.vx, r.vz)
                        r.arrowBoostCooldown = 2.0f
                        spawnBurstParticles(r.x, r.y + 0.45f, r.z, 26, 0.18f, 0.96f, 0.72f)
                        shockwaves.add(ShockwaveData(r.x, r.y + 0.2f, r.z, 0.34f, 0.34f, 7.2f, 0.18f, 0.96f, 0.92f))
                        if (r.isPlayer) {
                            if (isLocalPrimaryRacer(r)) {
                                audio.playDriftBoost(2)
                                haptics?.onBoostPad()
                            } else {
                                val (g, p) = spatialGainAndPan(r.x, r.z, 18f)
                                if (g > 0.02f) audio.playDriftBoost(2, g, p)
                            }
                            triggerCameraShake(r.playerIndex, 0.26f)
                            awardPlayerPopup(r.playerIndex, "BOOST PAD!", 45, "cyan", iconKind = "BOOST")
                        }
                        break
                    }
                }
            }

            // Pickup collection
            if (powerUpsEnabled && r.wreckTimer <= 0f && countdownTimer <= 0f) {
                for (p in pickups) {
                    if (p.respawnTimer > 0f) continue
                    if (hypot(r.x - p.x, r.z - p.z) < 2.55f && abs(r.y - p.y) < 3.5f) {
                        if (VehiclePhysics.addPowerUpToSlot(r, p.type)) {
                            p.respawnTimer = if (powerUpRespawnRandom) 10f + Random.nextFloat() * 5f else 12f
                            if (isLocalPrimaryRacer(r)) {
                                audio.playPickup()
                                haptics?.onPickupCollected()
                                hudDirty = true
                            } else {
                                val (g, pan) = spatialGainAndPan(p.x, p.z, 16f)
                                if (g > 0.02f) audio.playPickup(g, pan)
                                if (r.isPlayer) hudDirty = true
                            }
                            break
                        }
                    }
                }
            }

            // Career rings collection & mission tracking
            if (r.isPlayer && r.playerIndex == 0 && raceMode == RaceMode.CAREER) {
                for (ring in careerRings) {
                    if (ring.collected) continue
                    if (hypot(r.x - ring.x, r.z - ring.z) < 4.2f && abs((r.y + 1.5f) - ring.y) < 4.2f) {
                        ring.collected = true
                        careerRingCount += 1f
                        audio.playPickup()
                        awardPlayerPopup(0, "ARGOLA!", 50, "amber", iconKind = "RING")
                    }
                }
                if (r.drifting) careerDriftAccum += dt
                val m = careerMissionSnapshot?.spec
                if (m?.type == CareerMissionType.HOLD_RANK_TIME && countdownTimer <= 0f && r.rank <= (m.rankThreshold ?: 3)) {
                    careerHoldRankAccum += dt
                    careerHoldRankBest = max(careerHoldRankBest, careerHoldRankAccum)
                }
            }

            // Tire Smoke, Nitro particles & Skid Marks
            emitCarParticlesAndSkids(r, dt)
        }

        // Racer vs Racer collisions
        val p0Ref = racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }
        for (i in 0 until racers.size) {
            for (j in i + 1 until racers.size) {
                val res = VehiclePhysics.resolveRacerPairCollision(racers[i], racers[j])
                if (res.collided) {
                    if (res.impactSpeed > 1.2f) {
                        val sparkN = when {
                            res.impactSpeed > 14f -> 24
                            res.impactSpeed > 6f -> 16
                            else -> 8
                        }
                        spawnBurstParticles(res.contactX, racers[i].y + 0.72f, res.contactZ, sparkN, 1f, 0.78f, 0.22f)
                        if (res.impactSpeed > 9f) {
                            spawnBurstParticles(res.contactX, racers[i].y + 0.85f, res.contactZ, 10, 1f, 0.96f, 0.75f)
                        }
                        if (res.impactSpeed > 11.5f) {
                            shockwaves.add(ShockwaveData(res.contactX, racers[i].y + 0.4f, res.contactZ, 0.26f, 0.26f, 5.8f, 1.0f, 0.82f, 0.35f))
                        }
                    }
                    if (res.impactSpeed > 2.8f) {
                        val localInvolved = isLocalPrimaryRacer(racers[i]) || isLocalPrimaryRacer(racers[j])
                        if (localInvolved) {
                            haptics?.onCarCollision(res.impactSpeed, res.impactSpeed > 14f)
                        }
                        if (racers[i].isPlayer || racers[j].isPlayer) {
                            val shakeAmt = (res.impactSpeed / 22f).coerceIn(0.14f, 0.58f)
                            if (racers[i].isPlayer) triggerCameraShake(racers[i].playerIndex, shakeAmt)
                            if (racers[j].isPlayer) triggerCameraShake(racers[j].playerIndex, shakeAmt)
                        }
                        val (gain, pan) = if (localInvolved) {
                            val panLocal = if (p0Ref != null) {
                                val rx = cos(p0Ref.heading); val rz = -sin(p0Ref.heading)
                                (((res.contactX - p0Ref.x) * rx + (res.contactZ - p0Ref.z) * rz) / 2.2f).coerceIn(-0.7f, 0.7f)
                            } else 0f
                            1f to panLocal
                        } else {
                            spatialGainAndPan(res.contactX, res.contactZ, 24f)
                        }
                        if (gain > 0.02f) {
                            if (res.impactSpeed < 8f) {
                                audio.playWallScrape((res.impactSpeed / 8f).coerceIn(0.45f, 0.9f), pan, gain)
                            } else {
                                audio.playImpact(
                                    heavy = res.impactSpeed > 14f,
                                    intensity = (res.impactSpeed / 15f).coerceIn(0.50f, 1.3f),
                                    pan = pan,
                                    volScale = gain
                                )
                            }
                        }
                    }
                }
            }
        }

        // Street Traffic
        if (trafficCars.isNotEmpty()) {
            if (policeActive) VehiclePhysics.applyPoliceTrafficYielding(trafficCars, racers, builtTrack, dt)
            for (tc in trafficCars) {
                VehiclePhysics.stepStreetTrafficUnit(tc, builtTrack, dt)
                for (r in racers) {
                    val cres = VehiclePhysics.resolveTrafficRacerCollision(tc, r)
                    if (cres.collided) {
                        val sparkN = if (cres.trafficWrecked) 28 else 16
                        spawnBurstParticles(cres.contactX, tc.y + 0.72f, cres.contactZ, sparkN, 1f, 0.75f, 0.25f)
                        if (cres.relSpeed > 9f || cres.trafficWrecked) {
                            spawnBurstParticles(cres.contactX, tc.y + 0.88f, cres.contactZ, 10, 1f, 0.95f, 0.68f)
                            shockwaves.add(ShockwaveData(cres.contactX, tc.y + 0.35f, cres.contactZ, 0.32f, 0.32f, if (cres.trafficWrecked) 9.5f else 5.5f, 1f, 0.62f, 0.22f))
                        }
                        if (r.isPlayer) {
                            triggerCameraShake(r.playerIndex, (cres.relSpeed / 18f).coerceIn(0.18f, 0.65f))
                            if (isLocalPrimaryRacer(r)) {
                                audio.playImpact(
                                    heavy = cres.relSpeed > 11f || cres.trafficWrecked,
                                    intensity = (cres.relSpeed / 11f).coerceIn(0.65f, 1.4f)
                                )
                                haptics?.onTrafficCollision(cres.relSpeed, cres.trafficWrecked)
                            } else {
                                val (g, p) = spatialGainAndPan(cres.contactX, cres.contactZ, 24f)
                                if (g > 0.02f) {
                                    audio.playImpact(
                                        heavy = cres.relSpeed > 11f || cres.trafficWrecked,
                                        intensity = (cres.relSpeed / 11f).coerceIn(0.65f, 1.2f),
                                        pan = p,
                                        volScale = g
                                    )
                                }
                            }
                            if (cres.trafficWrecked) {
                                if (raceMode != RaceMode.LAN) hitstopTimer = max(hitstopTimer, 0.040f)
                                if (isLocalPrimaryRacer(r)) {
                                    audio.playExplosion(0f, 1f)
                                } else {
                                    val (g, p) = spatialGainAndPan(cres.contactX, cres.contactZ, 36f)
                                    if (g > 0.02f) audio.playExplosion(p, g)
                                }
                                if (r.isPlayer) {
                                    r.fanScore += 90
                                    awardPlayerPopup(r.playerIndex, "TRÁFEGO NOCAUTE!", 90, "amber", iconKind = "TRAFFIC")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Rural Animals
        stepRuralAnimals(dt)

        // Projectiles
        stepProjectiles(dt)

        // Rankings & Police radar check + Career mission snapshot
        TrackMath.computeRaceRankings(racers)
        updatePoliceRadarAndAudio(dt)
        updateCareerMissionSnapshot()
        return true
    }

    private fun updateAudioAndHaptics(dt: Float) {
        // Engine + Continuous Tire Drift / Braking / Gravel / Curb / Wind + Rival Fly-by audio
        val listenerSlot = if (raceMode == RaceMode.LAN) localPlayerIndex else 0
        val p0 = racers.firstOrNull { it.isPlayer && it.playerIndex == listenerSlot }
        if (p0 != null) {
            if (lastAudioCarId != p0.carSpec.id) {
                lastAudioCarId = p0.carSpec.id
                audio.setPlayerCar(p0.carSpec)
            }
            val activeAudio = (phase == GamePhase.PLAYING || countdownTimer > 0f) && p0.wreckTimer <= 0f
            val speedNormP0 = (p0.speed / 58f).coerceIn(0f, 1.35f)
            audio.updateEngine(
                active = activeAudio,
                rpmNorm = p0.rpmRatio,
                boosting = p0.boostTimer > 0f,
                throttleNorm = lastAudioThrottle,
                brakingNorm = lastAudioBrake,
                speedNorm = speedNormP0,
                onGridCountdown = countdownTimer > 0f
            )
            audio.updateDriftAudio(
                active = phase == GamePhase.PLAYING && p0.wreckTimer <= 0f,
                drifting = p0.drifting,
                lateralG = p0.lateralG,
                speedNorm = speedNormP0,
                onCurb = p0.onCurb,
                offroad = p0.surfaceType == SurfaceType.SHOULDER,
                airborne = p0.airHeight > 0.25f,
                pan = (p0.driftDir * 0.35f).coerceIn(-0.6f, 0.6f),
                brakingNorm = lastAudioBrake,
                inGravel = lastAudioInDirt
            )
            if (phase == GamePhase.PLAYING && countdownTimer <= 0f && p0.wreckTimer <= 0f && p0.airHeight < 0.25f) {
                haptics?.updateTerrainRumble(
                    surfaceType = p0.surfaceType,
                    onCurb = p0.onCurb,
                    inGravel = lastHapticsInGravel,
                    inMud = lastHapticsInMud,
                    trackTheme = currentTrackSpec.theme,
                    speedNorm = speedNormP0,
                    dt = dt
                )
            }
            // Spatial Doppler fly-by when a nearby rival car roars past at high speed!
            if (phase == GamePhase.PLAYING && countdownTimer <= 0f && p0.wreckTimer <= 0f) {
                for (other in racers) {
                    if (other === p0 || other.isPolice || other.wreckTimer > 0f) continue
                    val dx = other.displayX - p0.displayX
                    val dz = other.displayZ - p0.displayZ
                    val distSq = dx * dx + dz * dz
                    if (distSq in 4f..196f) {
                        val relSpeed = abs(other.speed - p0.speed)
                        if (relSpeed > 9.5f || other.speed > 44f) {
                            val dist = kotlin.math.sqrt(distSq)
                            val (gain, pan) = spatialGainAndPan(other.displayX, other.displayZ, 22f)
                            if (gain > 0.18f && dist < 13.5f) {
                                val rivalPower = EngineSoundProfiles.forCar(other.carSpec).powerNorm
                                audio.playRivalFlyby(pan, gain, rivalPower)
                                break
                            }
                        }
                    }
                }
            }
        }
    }

    private fun readHumanInput(racer: RacerState, dt: Float): DriverInput {
        val pIdx = racer.playerIndex.coerceIn(0, 3)
        if (racer.isRemoteLanHuman) {
            val remote = remoteLanInputRefs[pIdx]?.get() ?: remoteLanInputs[pIdx] ?: return DriverInput()
            return DriverInput(
                throttle = remote.throttle.coerceIn(0f, 1f),
                brake = remote.brake.coerceIn(0f, 1f),
                steer = remote.steer.coerceIn(-1f, 1f),
                drift = remote.drift
            )
        }
        val ts = touchStates[pIdx]
        val stb = splitTouchButtons[pIdx]
        var throttle = 0f
        var brake = 0f
        var steer = 0f
        var drift = ts.drift || stb.drift

        // Touch zones / virtual controls
        if (raceMode == RaceMode.SPLIT) {
            val splitBrake = stb.brake || ts.brake
            val splitAuto = (ts.autoAccelerate || stb.autoAccelerate) && !splitBrake
            if (splitAuto || stb.throttle || ts.throttle) throttle = 1f
            if (splitBrake) brake = 1f
            steer = (stb.steer + ts.steer).coerceIn(-1f, 1f)
        } else {
            val touchThrot = if (ts.autoAccelerate && !ts.brake) 1f else if (ts.throttle) 1f else 0f
            throttle = max(throttle, touchThrot)
            if (ts.brake) brake = 1f
            steer = ts.steer.coerceIn(-1f, 1f)
        }

        // Hardware Gamepad
        if (abs(gamepadSteer[pIdx]) > 0.08f) steer = gamepadSteer[pIdx].coerceIn(-1f, 1f)
        if (gamepadThrottle[pIdx] > 0.05f) throttle = max(throttle, gamepadThrottle[pIdx])
        if (gamepadBrake[pIdx] > 0.05f) brake = max(brake, gamepadBrake[pIdx])

        // Hardware Keyboard (WASD or Arrows)
        val keys = pressedKeys
        if (keys.isNotEmpty()) {
            val useArrows = pIdx == 1 || (pIdx == 0 && raceMode != RaceMode.SPLIT)
            val useWasd = pIdx == 0
            if (useWasd) {
                if (keys.contains(android.view.KeyEvent.KEYCODE_W)) throttle = 1f
                if (keys.contains(android.view.KeyEvent.KEYCODE_S)) brake = 1f
                if (keys.contains(android.view.KeyEvent.KEYCODE_A)) steer -= 1f
                if (keys.contains(android.view.KeyEvent.KEYCODE_D)) steer += 1f
                if (keys.contains(android.view.KeyEvent.KEYCODE_SHIFT_LEFT)) drift = true
            }
            if (useArrows) {
                if (keys.contains(android.view.KeyEvent.KEYCODE_DPAD_UP)) throttle = 1f
                if (keys.contains(android.view.KeyEvent.KEYCODE_DPAD_DOWN)) brake = 1f
                if (keys.contains(android.view.KeyEvent.KEYCODE_DPAD_LEFT)) steer -= 1f
                if (keys.contains(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) steer += 1f
            }
        }
        return DriverInput(throttle.coerceIn(0f, 1f), brake.coerceIn(0f, 1f), steer.coerceIn(-1f, 1f), drift)
    }

    private fun computeSlipstream(racer: RacerState): Boolean {
        if (racer.speed < 20f || racer.wreckTimer > 0f) return false
        val fx = sin(racer.heading); val fz = cos(racer.heading)
        for (other in racers) {
            if (other.id == racer.id || other.wreckTimer > 0f) continue
            val dx = other.x - racer.x; val dz = other.z - racer.z
            val distSq = dx * dx + dz * dz
            if (distSq > 900f || distSq < 9f) continue
            val along = dx * fx + dz * fz
            if (along > 3.5f && along < 28f) {
                val lat = abs(dx * cos(racer.heading) - dz * sin(racer.heading))
                if (lat < 2.4f) return true
            }
        }
        return false
    }

    private fun stepPoliceTarget(police: RacerState, dt: Float) {
        var bestTarget: RacerState? = null
        var bestDist = Float.POSITIVE_INFINITY
        for (other in racers) {
            if (other.isPolice || other.wreckTimer > 0f || other.finished) continue
            val spdKmh = other.speed * VehiclePhysics.SPEED_UNITS_TO_KMH
            val d = hypot(other.x - police.x, other.z - police.z)
            if ((spdKmh > 100f || police.policeTargetId == other.id) && d < 185f) {
                if (d < bestDist) {
                    bestDist = d
                    bestTarget = other
                }
            }
        }
        if (bestTarget != null) {
            if (police.policeBehavior != PoliceBehavior.PURSUIT) {
                police.policeBehavior = PoliceBehavior.PURSUIT
                policePursuitStartTime = raceTime
                if (isLocalPrimaryRacer(bestTarget)) {
                    addFeed(
                        text = "PERSEGUIÇÃO!",
                        badge = "POLÍCIA",
                        subtext = police.name,
                        tone = "taken",
                        iconKind = "POLICE",
                        isVictim = true,
                        ttlSec = 2.8f
                    )
                }
            }
            police.policeTargetId = bestTarget.id
            VehiclePhysics.stepPoliceCatchupBoost(police, bestTarget, dt)
        } else {
            police.policeBehavior = PoliceBehavior.PATROL
            police.policeTargetId = null
            VehiclePhysics.stepPoliceCatchupBoost(police, null, dt)
        }
    }

    private fun updatePoliceRadarAndAudio(dt: Float) {
        if (!policeActive) {
            audio.updatePoliceSiren(999f, false)
            return
        }
        val p0 = racers.firstOrNull { it.isPlayer && it.playerIndex == 0 } ?: return
        var closestPolice: RacerState? = null
        var closestDist = Float.POSITIVE_INFINITY
        var anyPursuit = false
        for (u in racers) {
            if (!u.isPolice || u.wreckTimer > 0f) continue
            val d = hypot(u.x - p0.x, u.z - p0.z)
            if (u.policeBehavior == PoliceBehavior.PURSUIT && u.policeTargetId == p0.id) {
                anyPursuit = true
            }
            if (d < closestDist) {
                closestDist = d
                closestPolice = u
            }
        }
        val sirenPan = if (closestPolice != null) {
            val rx = cos(p0.heading); val rz = -sin(p0.heading)
            (((closestPolice.x - p0.x) * rx + (closestPolice.z - p0.z) * rz) / 30f).coerceIn(-0.75f, 0.75f)
        } else 0f
        audio.updatePoliceSiren(closestDist, anyPursuit || closestDist < 92f, sirenPan)
        if (anyPursuit && raceTime - policePursuitStartTime > 12f && closestDist > 165f && raceTime - lastPoliceRewardBonusTime > 15f) {
            lastPoliceRewardBonusTime = raceTime
            p0.fanScore += 150
            p0.pendingAutoNitroTimer = 2.0f
            awardPlayerPopup(0, "FUGA POLICIAL!", 150, "emerald", iconKind = "POLICE")
        }
    }

    private fun stepRuralAnimals(dt: Float) {
        if (ruralAnimals.isEmpty()) return
        val n = builtTrack.samples.size
        val halfW = builtTrack.roadWidth * 0.5f
        for (a in ruralAnimals) {
            a.animPhase += dt * (a.speed * 2.2f)
            val s = builtTrack.samples[a.trackIndex.coerceIn(0, n - 1)]
            if (a.state == AnimalMotionState.CROSSING) {
                val step = a.dir * a.speed * dt
                a.lat += step
                if (abs(a.lat) > halfW + 4.5f) {
                    a.dir = -a.dir
                }
                a.x = s.x + s.rx * a.lat
                a.y = s.y
                a.z = s.z + s.rz * a.lat
                a.heading = atan2(s.rx * a.dir, s.rz * a.dir)

                // Check vehicle collision
                if (!a.intangible) {
                    for (r in racers) {
                        if (r.wreckTimer > 0f || r.airHeight > 1.2f) continue
                        if (hypot(r.x - a.x, r.z - a.z) < 2.2f && abs(r.y - a.y) < 3f) {
                            VehiclePhysics.launchAnimalFromImpact(a, r.vx, r.vz, r.speed)
                            r.vx *= 0.62f; r.vz *= 0.62f; r.speed = hypot(r.vx, r.vz)
                            VehiclePhysics.triggerBump(r, 1f, 0.9f)
                            if (r.isPlayer) {
                                if (isLocalPrimaryRacer(r)) {
                                    audio.playImpact(heavy = true)
                                    haptics?.onAnimalImpact()
                                } else {
                                    val (g, p) = spatialGainAndPan(a.x, a.z, 22f)
                                    if (g > 0.02f) audio.playImpact(heavy = true, pan = p, volScale = g)
                                }
                                awardPlayerPopup(r.playerIndex, "IMPACTO ANIMAL!", 0, "rose", iconKind = "WARNING")
                            }
                            break
                        }
                    }
                }
            } else {
                val proj = TrackMath.projectPointToTrack(builtTrack, a.x, a.z, a.trackIndex, a.y)
                VehiclePhysics.stepLaunchedOrFleeingAnimal(a, proj.nearestY, proj.rx, proj.rz, proj.lateralOffset, dt)
            }
        }
    }

    private fun stepProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (!p.alive) {
                it.remove()
                continue
            }
            p.life = max(0f, p.life - dt)
            if (p.life == 0f) {
                if (p.kind == ProjectileKind.SHUNT) {
                    // Dissipates into fading heat wisps after 30s searching
                    spawnBurstParticles(p.x, p.y, p.z, 18, 1.0f, 0.32f, 0.12f)
                }
                p.alive = false
                it.remove()
                continue
            }
            val owner = racers.firstOrNull { it.id == p.ownerId }
            when (p.kind) {
                ProjectileKind.SHUNT -> {
                    val target = if (p.backward) null else racers.firstOrNull { it.id == p.targetId && it.wreckTimer <= 0f }
                    val refSpeed = target?.speed ?: owner?.speed ?: 30f
                    p.targetSpeed = max(p.speed, refSpeed + VehiclePhysics.SHUNT_TARGET_BONUS_KMH / VehiclePhysics.SPEED_UNITS_TO_KMH)
                    p.speed = VehiclePhysics.stepShuntProgressiveSpeed(p.speed, p.targetSpeed, dt)
                    if (p.backward) {
                        if (VehiclePhysics.stepStraightProjectile(p, builtTrack, dt, hoverHeight = 1.15f)) {
                            spawnBurstParticles(p.x, p.y, p.z, 14, 1.0f, 0.32f, 0.12f)
                            p.alive = false
                            continue
                        }
                    } else {
                        VehiclePhysics.stepTrackFollowingProjectile(p, builtTrack, target, dt)
                    }

                    // Crisp crimson-orange sparks only (smoke trail removed)
                    if (Random.nextFloat() < 0.55f) {
                        if (particles.size > 380) particles.removeAt(0)
                        particles.add(
                            ParticleData(
                                x = p.x - p.dirX * 0.6f, y = p.y, z = p.z - p.dirZ * 0.6f,
                                vx = -p.dirX * 4f + (Random.nextFloat() - 0.5f) * 3.0f,
                                vy = 0.6f + Random.nextFloat() * 2.2f,
                                vz = -p.dirZ * 4f + (Random.nextFloat() - 0.5f) * 3.0f,
                                life = 0.24f, maxLife = 0.24f, size = 0.34f,
                                r = 1.0f, g = 0.22f, b = 0.08f
                            )
                        )
                    }
                }
                ProjectileKind.BOLT -> {
                    val boltTarget = p.targetId?.let { tid -> racers.firstOrNull { it.id == tid && it.wreckTimer <= 0f } }
                    if (VehiclePhysics.stepHomingBoltProjectile(p, builtTrack, boltTarget, dt)) {
                        p.alive = false
                        spawnBurstParticles(p.x, p.y, p.z, 8, 0.75f, 0.52f, 0.99f)
                        continue
                    }
                }
                ProjectileKind.SNOWBALL -> {
                    if (p.fallHeight > 0f) {
                        p.fallVel -= 48f * dt
                        p.fallHeight += p.fallVel * dt
                        if (p.fallHeight <= 0f) {
                            p.fallHeight = 0f
                            p.fallVel = 0f
                            shockwaves.add(ShockwaveData(p.x, p.groundY + 0.12f, p.z, 0.42f, 0.42f, 6.8f, 0.96f, 0.97f, 1.0f))
                            spawnSnowPowderBurst(p.x, p.groundY + 0.7f, p.z, 18)
                        }
                    }
                    p.y = p.groundY + 1.35f * p.currentScale + p.fallHeight
                }
                ProjectileKind.MINE -> {
                    if (!p.isPlanted) {
                        // Fast straight-line shot up to 100m ahead along road height (no parabolic arc!)
                        val stepDist = p.speed * dt
                        val len = hypot(p.dirX, p.dirZ).let { if (it > 1e-4f) it else 1f }
                        val nx = p.dirX / len
                        val nz = p.dirZ / len
                        p.vx = nx * p.speed
                        p.vz = nz * p.speed
                        p.x += p.vx * dt
                        p.z += p.vz * dt
                        p.totalDistTraveled += stepDist
                        val postProj = TrackMath.projectPointToTrack(builtTrack, p.x, p.z, p.trackIndex, p.y)
                        p.trackIndex = postProj.index
                        p.y = postProj.nearestY + 0.95f
                        p.heading = atan2(nx, nz)

                        // Solar streak trail while shooting forward
                        if (Random.nextFloat() < 0.85f) {
                            if (particles.size > 380) particles.removeAt(0)
                            particles.add(
                                ParticleData(
                                    x = p.x - nx * 0.6f, y = p.y, z = p.z - nz * 0.6f,
                                    vx = -nx * 6f + (Random.nextFloat() - 0.5f) * 2.5f,
                                    vy = 0.4f + Random.nextFloat() * 1.4f,
                                    vz = -nz * 6f + (Random.nextFloat() - 0.5f) * 2.5f,
                                    life = 0.24f, maxLife = 0.24f, size = 0.42f,
                                    r = 1.0f, g = 0.55f, b = 0.08f
                                )
                            )
                        }

                        val maxLat = builtTrack.roadWidth * 0.5f + 1.4f
                        val hitWall = abs(postProj.lateralOffset) > maxLat
                        if (hitWall || p.totalDistTraveled >= 100f) {
                            if (hitWall) {
                                val clampedLat = postProj.lateralOffset.coerceIn(-builtTrack.roadWidth * 0.45f, builtTrack.roadWidth * 0.45f)
                                val s = builtTrack.samples.getOrNull(postProj.index)
                                if (s != null) {
                                    p.x = s.x + s.rx * clampedLat
                                    p.z = s.z + s.rz * clampedLat
                                }
                            }
                            p.isPlanted = true
                            p.speed = 0f
                            p.launchProgress = 1f
                            p.targetTrackIndex = postProj.index
                            shockwaves.add(ShockwaveData(p.x, p.y - 0.5f, p.z, 0.35f, 0.35f, 4.5f, 1.0f, 0.48f, 0.05f))
                            spawnBurstParticles(p.x, p.y, p.z, 12, 1.0f, 0.62f, 0.12f)
                        }
                    } else {
                        // Active for up to 2 laps of the owner
                        if (owner != null && owner.lap >= p.spawnLap + 2) {
                            spawnBurstParticles(p.x, p.y, p.z, 12, 1.0f, 0.52f, 0.08f)
                            p.alive = false
                            continue
                        }
                        if (Random.nextFloat() < 0.25f) {
                            if (particles.size > 380) particles.removeAt(0)
                            val ang = Random.nextFloat() * 6.283f
                            particles.add(
                                ParticleData(
                                    x = p.x + cos(ang) * 0.7f, y = p.y, z = p.z + sin(ang) * 0.7f,
                                    vx = cos(ang) * 1.4f, vy = 2.2f + Random.nextFloat() * 2.0f, vz = sin(ang) * 1.4f,
                                    life = 0.35f, maxLife = 0.35f, size = 0.28f,
                                    r = 1.0f, g = 0.58f, b = 0.08f
                                )
                            )
                        }
                    }
                }
            }

            // Mine-vs-Mine explosive collision!
            if (p.kind == ProjectileKind.MINE && p.alive) {
                var explodedWithMine = false
                for (other in projectiles) {
                    if (other === p || !other.alive || other.kind != ProjectileKind.MINE) continue
                    if (hypot(other.x - p.x, other.z - p.z) <= (p.radius + other.radius) * 0.9f && abs(other.y - p.y) < 3.5f) {
                        val mx = (p.x + other.x) * 0.5f; val my = (p.y + other.y) * 0.5f; val mz = (p.z + other.z) * 0.5f
                        p.alive = false
                        other.alive = false
                        shockwaves.add(ShockwaveData(mx, my, mz, 0.6f, 0.6f, 14f, 1.0f, 0.45f, 0.04f))
                        spawnBurstParticles(mx, my, mz, 26, 1.0f, 0.48f, 0.06f)
                        spawnBurstParticles(mx, my + 0.4f, mz, 16, 1.0f, 0.16f, 0.05f)
                        val (mg, mp) = spatialGainAndPan(mx, mz, 36f)
                        if (mg > 0.02f) audio.playExplosion(mp, mg)
                        explodedWithMine = true
                        break
                    }
                }
                if (explodedWithMine) continue
            }

            // Collision with Racers
            var consumed = false
            for (r in racers) {
                if (r.id == p.ownerId && p.kind != ProjectileKind.MINE) continue
                if (r.id == p.ownerId && p.kind == ProjectileKind.MINE) continue
                if (p.kind == ProjectileKind.SNOWBALL && p.fallHeight > 2.6f) continue
                if (r.wreckTimer > 0f || r.airHeight > 2.2f || r.finished) continue
                if (hypot(r.x - p.x, r.z - p.z) <= p.radius + 1.05f && abs(r.y - p.groundY.let { if (p.kind == ProjectileKind.SNOWBALL) it else p.y }) < 3.6f) {
                    val rawDmg = when (p.kind) {
                        ProjectileKind.SHUNT -> 34f
                        ProjectileKind.MINE -> 36f
                        ProjectileKind.BOLT -> VehiclePhysics.BOLT_RACER_DAMAGE.toFloat()
                        ProjectileKind.SNOWBALL -> 10f
                    }
                    val dmgRes = VehiclePhysics.applyDamageToRacer(r, if (cheatOneHitKo && owner?.isPlayer == true) 999f else rawDmg)
                    val pType = when (p.kind) {
                        ProjectileKind.SHUNT -> PowerUpType.SHUNT
                        ProjectileKind.BOLT -> PowerUpType.BOLT
                        ProjectileKind.MINE -> PowerUpType.MINE
                        ProjectileKind.SNOWBALL -> PowerUpType.SNOWBALL
                    }
                    if (p.kind == ProjectileKind.SHUNT || p.kind == ProjectileKind.MINE) {
                        val isMine = p.kind == ProjectileKind.MINE
                        shockwaves.add(ShockwaveData(p.x, p.y, p.z, 0.55f, 0.55f, if (isMine) 12.5f else 10.5f, 1.0f, if (isMine) 0.48f else 0.18f, 0.06f))
                        spawnBurstParticles(p.x, p.y + 0.4f, p.z, 24, 1.0f, if (isMine) 0.52f else 0.22f, 0.06f)
                        spawnBurstParticles(p.x, p.y + 0.6f, p.z, 14, 1.0f, 0.12f, 0.06f)
                    } else if (p.kind == ProjectileKind.SNOWBALL) {
                        shockwaves.add(ShockwaveData(p.x, p.groundY + 0.16f, p.z, 0.45f, 0.45f, 7.2f, 0.96f, 0.97f, 1.0f))
                        spawnSnowPowderBurst(p.x, p.groundY + 0.65f, p.z, 22)
                    }
                    if (dmgRes.blockedByShield) {
                        if (owner != null) {
                            emitShieldBlockFeedback(owner, r, pType)
                        }
                        if (isLocalPrimaryRacer(r) || (owner != null && isLocalPrimaryRacer(owner))) {
                            audio.playShieldBlock()
                        } else {
                            val (g, pan) = spatialGainAndPan(r.x, r.z, 20f)
                            if (g > 0.02f) audio.playShieldBlock(g, pan)
                        }
                    } else if (owner != null) {
                        val impSpd = when {
                            p.kind == ProjectileKind.SHUNT -> p.speed
                            p.kind == ProjectileKind.MINE && !p.isPlanted -> max(52f, p.speed * 0.55f)
                            else -> max(42f, r.speed * 0.9f)
                        }
                        VehiclePhysics.applyWeaponImpactToRacer(r, pType, p.dirX, p.dirZ, impactSpeedUnits = impSpd)
                        r.lastDamagerId = owner.id
                        r.lastDamagerTime = raceTime
                        onWeaponHitSuccess(owner, r, pType, dmgRes.wrecked)
                    }
                    p.alive = false
                    consumed = true
                    break
                }
            }
            if (consumed) continue

            // Collision with Traffic NPC
            for (tc in trafficCars) {
                if (tc.wreckTimer > 0f) continue
                if (hypot(tc.x - p.x, tc.z - p.z) <= p.radius + 1.15f) {
                    tc.hp = max(0f, tc.hp - VehiclePhysics.BOLT_TRAFFIC_DAMAGE)
                    if (tc.hp == 0f) tc.wreckTimer = 1.65f
                    p.alive = false
                    spawnBurstParticles(tc.x, tc.y + 0.8f, tc.z, 12, 1f, 0.6f, 0.2f)
                    break
                }
            }
        }
    }

    private fun emitCarParticlesAndSkids(r: RacerState, dt: Float) {
        val inMud = currentTrackSpec.mudZones.isNotEmpty() && TrackMath.isProgressInZones(r.progress, currentTrackSpec.mudZones)
        val inGravel = currentTrackSpec.gravelZones.isNotEmpty() && TrackMath.isProgressInZones(r.progress, currentTrackSpec.gravelZones)
        val isFarmTrack = currentTrackSpec.theme == TrackTheme.FARM

        // Heavy mud splashes flung outward, backward & upward from tires at high speed inside mud bogs!
        if (inMud && r.speed > 4f && r.airHeight < 0.45f) {
            val rx = cos(r.heading); val rz = -sin(r.heading)
            val fx = sin(r.heading); val fz = cos(r.heading)
            val spdNorm = (r.speed / 28f).coerceIn(0.35f, 1.95f)
            val burstCount = if (r.speed > 42f) 3 else if (r.speed > 20f) 2 else 1
            for (side in floatArrayOf(-0.88f, 0.88f)) {
                for (b in 0 until burstCount) {
                    if (Random.nextFloat() < 0.88f) {
                        if (smokeParticles.size > 340) smokeParticles.removeAt(0)
                        val isClod = (b == 0)
                        val latSpread = side * (2.8f + Random.nextFloat() * 3.6f) * spdNorm
                        val backKick = -(2.6f + Random.nextFloat() * 4.2f) * spdNorm
                        val upSpray = (if (isClod) (2.6f + Random.nextFloat() * 3.4f) else (1.5f + Random.nextFloat() * 2.2f)) * spdNorm
                        val wX = r.x - fx * (if (isClod) 1.32f else 0.95f) + rx * side + (Random.nextFloat() - 0.5f) * 0.34f
                        val wZ = r.z - fz * (if (isClod) 1.32f else 0.95f) + rz * side + (Random.nextFloat() - 0.5f) * 0.34f
                        smokeParticles.add(
                            ParticleData(
                                x = wX,
                                y = r.y + (if (isClod) 0.24f else 0.16f),
                                z = wZ,
                                vx = fx * backKick + rx * latSpread + (Random.nextFloat() - 0.5f) * 1.4f,
                                vy = upSpray,
                                vz = fz * backKick + rz * latSpread + (Random.nextFloat() - 0.5f) * 1.4f,
                                life = if (isClod) 0.58f else 0.72f,
                                maxLife = if (isClod) 0.58f else 0.72f,
                                size = (if (isClod) (0.34f + Random.nextFloat() * 0.32f) else (0.76f + Random.nextFloat() * 0.44f)) * (0.85f + spdNorm * 0.25f),
                                r = if (isClod) 0.22f + Random.nextFloat() * 0.10f else 0.40f + Random.nextFloat() * 0.12f,
                                g = if (isClod) 0.13f + Random.nextFloat() * 0.06f else 0.25f + Random.nextFloat() * 0.08f,
                                b = if (isClod) 0.06f + Random.nextFloat() * 0.04f else 0.12f + Random.nextFloat() * 0.05f,
                                additive = false
                            )
                        )
                    }
                }
                if (Random.nextFloat() < 0.78f) {
                    if (skidMarks.size > 420) skidMarks.removeAt(0)
                    skidMarks.add(
                        SkidMarkData(
                            x = r.x - fx * 1.2f + rx * side,
                            y = r.y,
                            z = r.z - fz * 1.2f + rz * side,
                            heading = r.heading,
                            life = 3.8f,
                            maxLife = 3.8f
                        )
                    )
                }
            }
        } else if ((isFarmTrack || inGravel) && r.speed > 14f && r.airHeight < 0.28f && Random.nextFloat() < (if (r.drifting) 0.80f else 0.42f)) {
            if (smokeParticles.size > 340) smokeParticles.removeAt(0)
            val fx = sin(r.heading); val fz = cos(r.heading)
            val dustR = if (inGravel) 0.70f else 0.74f
            val dustG = if (inGravel) 0.65f else 0.50f
            val dustB = if (inGravel) 0.57f else 0.34f
            smokeParticles.add(
                ParticleData(
                    x = r.x - fx * 1.65f + (Random.nextFloat() - 0.5f) * 1.45f,
                    y = r.y + 0.24f,
                    z = r.z - fz * 1.65f + (Random.nextFloat() - 0.5f) * 1.45f,
                    vx = (Random.nextFloat() - 0.5f) * 2.4f,
                    vy = 0.8f + Random.nextFloat() * 1.6f,
                    vz = (Random.nextFloat() - 0.5f) * 2.4f,
                    life = 0.68f,
                    maxLife = 0.68f,
                    size = if (r.drifting) 0.96f else 0.68f,
                    r = dustR, g = dustG, b = dustB,
                    additive = false
                )
            )
        }

        if ((r.drifting || r.onCurb) && r.speed > 12f && r.airHeight < 0.25f) {
            if (Random.nextFloat() < 0.55f) {
                if (skidMarks.size > 380) skidMarks.removeAt(0)
                val rx = cos(r.heading); val rz = -sin(r.heading)
                val fx = sin(r.heading); val fz = cos(r.heading)
                for (side in floatArrayOf(-0.82f, 0.82f)) {
                    skidMarks.add(
                        SkidMarkData(
                            x = r.x - fx * 1.2f + rx * side,
                            y = r.y,
                            z = r.z - fz * 1.2f + rz * side,
                            heading = r.heading,
                            life = 2.6f,
                            maxLife = 2.6f
                        )
                    )
                }
            }
            if (Random.nextFloat() < 0.45f) {
                if (smokeParticles.size > 240) smokeParticles.removeAt(0)
                val fx = sin(r.heading); val fz = cos(r.heading)
                smokeParticles.add(
                    ParticleData(
                        x = r.x - fx * 1.5f + (Random.nextFloat() - 0.5f) * 0.9f,
                        y = r.y + 0.25f,
                        z = r.z - fz * 1.5f + (Random.nextFloat() - 0.5f) * 0.9f,
                        vx = (Random.nextFloat() - 0.5f) * 1.6f,
                        vy = 0.8f + Random.nextFloat() * 1.5f,
                        vz = (Random.nextFloat() - 0.5f) * 1.6f,
                        life = 0.5f,
                        maxLife = 0.5f,
                        size = 0.55f,
                        r = if (isFarmTrack) 0.72f else 0.82f,
                        g = if (isFarmTrack) 0.54f else 0.84f,
                        b = if (isFarmTrack) 0.36f else 0.88f,
                        additive = false
                    )
                )
            }
        }
        val isBeeDashing = Catalog.getBeetleSkin(r.carSpec) == BeetleSkin.BUMBLEBEE && r.bumblebeeBotRatio > 0.45f && r.beeDashTimer > 0f && r.wreckTimer <= 0f
        if (isBeeDashing && Random.nextFloat() < 0.85f) {
            val fx = sin(r.heading); val fz = cos(r.heading)
            val rx = cos(r.heading); val rz = -sin(r.heading)
            val heights = floatArrayOf(0.36f, 1.44f)
            val latOffsets = floatArrayOf(-0.28f, 0.28f)
            for (hi in heights.indices) {
                val py = r.y + heights[hi]
                val backOff = if (hi == 0) 0.95f else 1.10f
                for (lat in latOffsets) {
                    if (particles.size > 380) particles.removeAt(0)
                    particles.add(
                        ParticleData(
                            x = r.x - fx * backOff + rx * lat + (Random.nextFloat() - 0.5f) * 0.14f,
                            y = py + (Random.nextFloat() - 0.5f) * 0.10f,
                            z = r.z - fz * backOff + rz * lat + (Random.nextFloat() - 0.5f) * 0.14f,
                            vx = -fx * 8.5f, vy = (if (hi == 0) 0.2f else -0.3f), vz = -fz * 8.5f,
                            life = 0.20f, maxLife = 0.20f, size = if (hi == 0) 0.28f else 0.34f,
                            r = 0.22f, g = 0.88f, b = 1f
                        )
                    )
                }
            }
        } else if (r.boostTimer > 0f) {
            // Dual continuous Blur-style neon green + electric cyan/white exhaust jets
            val fx = sin(r.heading); val fz = cos(r.heading)
            val rx = cos(r.heading); val rz = -sin(r.heading)
            for (side in -1..1 step 2) {
                val ex = r.x - fx * 2.28f + rx * (side * 0.56f)
                val ez = r.z - fz * 2.28f + rz * (side * 0.56f)
                if (particles.size > 380) particles.removeAt(0)
                particles.add(
                    ParticleData(
                        x = ex + (Random.nextFloat() - 0.5f) * 0.14f,
                        y = r.y + r.airHeight + 0.42f + (Random.nextFloat() - 0.5f) * 0.10f,
                        z = ez + (Random.nextFloat() - 0.5f) * 0.14f,
                        vx = -fx * (12f + Random.nextFloat() * 7f),
                        vy = 0.15f + Random.nextFloat() * 0.45f,
                        vz = -fz * (12f + Random.nextFloat() * 7f),
                        life = 0.22f, maxLife = 0.22f,
                        size = 0.48f + Random.nextFloat() * 0.18f,
                        r = 0.12f, g = 0.96f, b = 0.42f
                    )
                )
                if (Random.nextFloat() < 0.72f) {
                    if (particles.size > 380) particles.removeAt(0)
                    particles.add(
                        ParticleData(
                            x = ex,
                            y = r.y + r.airHeight + 0.42f,
                            z = ez,
                            vx = -fx * 16f, vy = 0.2f, vz = -fz * 16f,
                            life = 0.14f, maxLife = 0.14f,
                            size = 0.28f,
                            r = 0.76f, g = 1.0f, b = 0.95f
                        )
                    )
                }
            }
        }
        // Scarlet flames & radioactive heat rays emitted from cars hit by Descarga / Mina Solar
        if (r.fireEffectTimer > 0f || r.radioactiveTimer > 0f) {
            if (Random.nextFloat() < 0.72f) {
                if (smokeParticles.size > 260) smokeParticles.removeAt(0)
                val ox = (Random.nextFloat() - 0.5f) * 1.6f
                val oz = (Random.nextFloat() - 0.5f) * 2.8f
                smokeParticles.add(
                    ParticleData(
                        x = r.x + ox, y = r.y + r.airHeight + 0.85f, z = r.z + oz,
                        vx = (Random.nextFloat() - 0.5f) * 2.2f,
                        vy = 2.6f + Random.nextFloat() * 3.4f,
                        vz = (Random.nextFloat() - 0.5f) * 2.2f,
                        life = 0.42f, maxLife = 0.42f,
                        size = 0.65f + Random.nextFloat() * 0.45f,
                        r = 1.0f, g = 0.18f + Random.nextFloat() * 0.25f, b = 0.06f,
                        additive = true
                    )
                )
            }
            if (Random.nextFloat() < 0.55f) {
                if (particles.size > 380) particles.removeAt(0)
                val ang = Random.nextFloat() * 6.283f
                particles.add(
                    ParticleData(
                        x = r.x + cos(ang) * 0.95f, y = r.y + r.airHeight + 0.7f, z = r.z + sin(ang) * 1.2f,
                        vx = cos(ang) * 3.5f, vy = 3.2f + Random.nextFloat() * 3.0f, vz = sin(ang) * 3.5f,
                        life = 0.32f, maxLife = 0.32f, size = 0.32f,
                        r = 1.0f, g = 0.14f, b = 0.05f
                    )
                )
            }
        }
    }

    private fun stepWeatherAndStorm(dt: Float) {
        if (currentWeather == WeatherType.STORM) {
            stormLightningTimer -= dt
            if (stormLightningTimer <= 0f) {
                stormLightningTimer = 3.5f + Random.nextFloat() * 5.5f
                lightningFlashAlpha = 0.9f
                val p0 = racers.firstOrNull { it.isPlayer }
                if (p0 != null) {
                    val baseX = p0.x + (Random.nextFloat() - 0.5f) * 90f
                    val baseZ = p0.z + (Random.nextFloat() - 0.5f) * 90f
                    val pts = FloatArray(7 * 3)
                    for (k in 0 until 7) {
                        val frac = k / 6f
                        pts[k * 3] = baseX + (if (k == 0) 0f else (Random.nextFloat() - 0.5f) * 7f)
                        pts[k * 3 + 1] = p0.y + 52f * (1f - frac)
                        pts[k * 3 + 2] = baseZ + (if (k == 0) 0f else (Random.nextFloat() - 0.5f) * 7f)
                    }
                    lightningBolts.add(LightningBoltData(pts, 0.24f, 0.24f))
                }
            }
        }
        lightningFlashAlpha = max(0f, lightningFlashAlpha - dt * 3.8f)

        val isSand = currentWeather == WeatherType.SANDSTORM
        val isSnow = currentWeather == WeatherType.SNOW
        for (f in weatherFlakes) {
            f.swayPhase += dt * 3f
            f.oy -= (if (isSnow) f.speedY * 0.35f else if (isSand) f.speedY * 0.15f else f.speedY * 1.4f) * dt
            if (isSnow) f.ox += sin(f.swayPhase) * 2.2f * dt
            if (isSand) f.ox += 16f * dt
            if (f.oy < -3f) f.oy += 24f
            if (f.ox > 28f) f.ox -= 56f
            if (f.ox < -28f) f.ox += 56f
        }
    }

    private fun stepVfx(dt: Float) {
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.life -= dt
            if (p.life <= 0f) { pIt.remove(); continue }
            p.vy -= 12f * dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
        }
        val sIt = smokeParticles.iterator()
        while (sIt.hasNext()) {
            val s = sIt.next()
            s.life -= dt
            if (s.life <= 0f) { sIt.remove(); continue }
            s.x += s.vx * dt; s.y += s.vy * dt; s.z += s.vz * dt
        }
        val skIt = skidMarks.iterator()
        while (skIt.hasNext()) {
            val sk = skIt.next()
            sk.life -= dt
            if (sk.life <= 0f) skIt.remove()
        }
        val wIt = shockwaves.iterator()
        while (wIt.hasNext()) {
            val w = wIt.next()
            w.life -= dt
            if (w.life <= 0f) wIt.remove()
        }
        val lIt = lightningBolts.iterator()
        while (lIt.hasNext()) {
            val l = lIt.next()
            l.life -= dt
            if (l.life <= 0f) lIt.remove()
        }
        val kpIt = knockedProps.iterator()
        while (kpIt.hasNext()) {
            val kp = kpIt.next()
            kp.life -= dt
            if (kp.life <= 0f) { kpIt.remove(); continue }
            kp.vy -= 26f * dt
            kp.x += kp.vx * dt
            kp.y += kp.vy * dt
            kp.z += kp.vz * dt
            kp.rotX += kp.spinX * dt
            kp.rotY += kp.spinY * dt
            kp.rotZ += kp.spinZ * dt
            val floorY = kp.groundY + (if (kp.kind == KnockedPropKind.ROCK) kp.radius * 0.42f else 0.40f)
            if (kp.y < floorY) {
                kp.y = floorY
                if (abs(kp.vy) > 1.8f) {
                    kp.vy = -kp.vy * 0.28f
                } else {
                    kp.vy = 0f
                }
                kp.vx *= 0.80f
                kp.vz *= 0.80f
            }
            kp.vx *= (1f - 0.55f * dt).coerceAtLeast(0f)
            kp.vz *= (1f - 0.55f * dt).coerceAtLeast(0f)
        }
        var feedExpired = false
        for (i in combatFeedTimers.lastIndex downTo 0) {
            val nt = combatFeedTimers[i] - dt
            if (nt <= 0f) {
                combatFeedTimers.removeAt(i)
                if (i < combatFeed.size) combatFeed.removeAt(i)
                feedExpired = true
            } else {
                combatFeedTimers[i] = nt
            }
        }
        if (feedExpired) hudDirty = true
        for (i in 0 until 4) {
            if (viewportPopupTimer[i] > 0f) {
                viewportPopupTimer[i] = max(0f, viewportPopupTimer[i] - dt)
                if (viewportPopupTimer[i] == 0f) viewportPopup[i] = null
            }
            val b = viewportBanner[i]
            if (b != null) {
                val nt = max(0f, b.timer - dt)
                viewportBanner[i] = if (nt <= 0f) null else b.copy(timer = nt)
            }
        }
    }

    private fun updateCareerMissionSnapshot() {
        val snap = careerMissionSnapshot ?: return
        if (raceMode != RaceMode.CAREER) return
        val p0 = racers.firstOrNull { it.isPlayer && it.playerIndex == 0 } ?: return
        val spec = snap.spec
        val curVal = when (spec.type) {
            CareerMissionType.RINGS -> careerRingCount
            CareerMissionType.WRECK_ENEMIES -> careerWreckCount
            CareerMissionType.HIT_POWERUP -> careerHitCount
            CareerMissionType.USE_POWERUP -> careerUseCount
            CareerMissionType.DRIFT_SECONDS -> careerDriftAccum
            CareerMissionType.FINISH_UNDER_TIME -> raceTime
            CareerMissionType.HOLD_RANK_TIME -> careerHoldRankBest
            CareerMissionType.FINISH_RANK -> p0.rank.toFloat()
        }
        val done = when (spec.type) {
            CareerMissionType.FINISH_UNDER_TIME -> p0.finished && p0.finishTime <= spec.targetValue
            CareerMissionType.FINISH_RANK -> p0.finished && p0.rank <= (spec.rankThreshold ?: 1)
            else -> curVal >= spec.targetValue
        }
        val failed = when (spec.type) {
            CareerMissionType.FINISH_UNDER_TIME -> !done && ((p0.finished && p0.finishTime > spec.targetValue) || raceTime > spec.targetValue)
            CareerMissionType.FINISH_RANK -> p0.finished && p0.rank > (spec.rankThreshold ?: 1)
            else -> p0.finished && !done
        }
        careerMissionSnapshot = snap.copy(
            currentValue = curVal,
            completed = done,
            failed = failed,
            statusText = CareerMissions.buildMissionStatusText(spec, curVal, done, failed, p0.rank, snap.rewardPoints)
        )
    }

    private fun finalizeRaceToGameOver() {
        if (resultEmittedForRace) return
        resultEmittedForRace = true
        phase = GamePhase.GAMEOVER
        audio.updateEngine(false, 0f, false)
        audio.updateDriftAudio(false, false, 0f, 0f, false, false, false)
        audio.updatePoliceSiren(999f, false)
        haptics?.cancel()

        // Keep unfinished racers marked as finished = false (DNF) rather than fabricating fake finish times
        val sorted = TrackMath.computeRaceRankings(racers)
        if (raceMode == RaceMode.SPLIT) {
            splitWinnerIndex = sorted.firstOrNull { it.isPlayer }?.playerIndex
        }
        updateCareerMissionSnapshot()

        val p0 = racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }
        val p0Rank = p0?.rank ?: 12
        val medal = if (raceMode == RaceMode.CAREER) CareerMissions.getMedalForRank(p0Rank) else CareerMedal.NONE
        val missionDone = careerMissionSnapshot?.completed == true
        val bestLap = racers.filter { it.isPlayer && it.bestLapTime > 0f }.minOfOrNull { it.bestLapTime } ?: 0f
        val p0Entry = p0?.let { buildRaceResultEntry(it) }
        onRecordResult(p0Entry, bestLap, currentTrackSpec.id, p0?.carSpec?.name ?: "", medal, missionDone, careerMissionSnapshot)
        hudDirty = true
        onHudUpdate(buildHudSnapshot())
    }

    fun getEnvironmentLighting(playerRef: RacerState?): EnvironmentLighting {
        if (showcaseMode) {
            return EnvironmentLighting(
                skyTopHex = 0xFF070A10.toInt(), skyHorizonHex = 0xFF121824.toInt(),
                fogHex = 0xFF0D121B.toInt(), fogNear = 18f, fogFar = 54f, fogExpDensity = 0.008f,
                sunDirX = 0.38f, sunDirY = 0.70f, sunDirZ = 0.60f,
                sunColorHex = 0xFFFFF6EB.toInt(), sunIntensity = 0.64f,
                hemiSkyHex = 0xFF8FA4BD.toInt(), hemiGroundHex = 0xFF222F44.toInt(),
                ambientIntensity = 0.56f, nightFactor = 0.30f, headlightStrength = 0f
            )
        }
        // Dynamic late-afternoon North-facing sunset -> twilight -> starry night on Fazenda Aurora GP!
        if (currentTrackSpec.theme == TrackTheme.FARM) {
            fun lerpArgb(a: Int, b: Int, t: Float): Int {
                val u = t.coerceIn(0f, 1f)
                val ar = (a ushr 16) and 0xFF; val ag = (a ushr 8) and 0xFF; val ab = a and 0xFF
                val br = (b ushr 16) and 0xFF; val bg = (b ushr 8) and 0xFF; val bb = b and 0xFF
                return (0xFF shl 24) or
                    (((ar + (br - ar) * u).toInt()) shl 16) or
                    (((ag + (bg - ag) * u).toInt()) shl 8) or
                    (ab + (bb - ab) * u).toInt()
            }
            val dusk = if (currentWeather == WeatherType.NIGHT) 1f else ((raceTime - 8f) / 108f).coerceIn(0f, 1f)
            val skyTop = if (dusk < 0.52f) {
                lerpArgb(0xFF433875.toInt(), 0xFF2D1B54.toInt(), dusk / 0.52f)
            } else {
                lerpArgb(0xFF2D1B54.toInt(), 0xFF060C1E.toInt(), (dusk - 0.52f) / 0.48f)
            }
            val skyHor = if (dusk < 0.52f) {
                lerpArgb(0xFFFFAE54.toInt(), 0xFFD96459.toInt(), dusk / 0.52f)
            } else {
                lerpArgb(0xFFD96459.toInt(), 0xFF162442.toInt(), (dusk - 0.52f) / 0.48f)
            }
            val fogHex = if (dusk < 0.52f) {
                lerpArgb(0xFFEBA56A.toInt(), 0xFF8C4558.toInt(), dusk / 0.52f)
            } else {
                lerpArgb(0xFF8C4558.toInt(), 0xFF101C34.toInt(), (dusk - 0.52f) / 0.48f)
            }
            val sunCol = if (dusk < 0.60f) {
                lerpArgb(0xFFFFD885.toInt(), 0xFFFF7A3B.toInt(), dusk / 0.60f)
            } else {
                lerpArgb(0xFFFF7A3B.toInt(), 0xFFBBD7FF.toInt(), (dusk - 0.60f) / 0.40f)
            }
            val sunY = if (dusk < 0.78f) (0.20f * (1f - dusk / 0.78f) + 0.03f) else 0.38f * ((dusk - 0.78f) / 0.22f) + 0.03f
            val headlights = (((dusk - 0.30f) / 0.45f).coerceIn(0f, 1f) * 0.88f + (if (currentWeather == WeatherType.RAIN) 0.25f else 0f)).coerceAtMost(1.02f)
            return EnvironmentLighting(
                skyTopHex = skyTop,
                skyHorizonHex = skyHor,
                fogHex = fogHex,
                fogNear = 250f,
                fogFar = 990f,
                fogExpDensity = 0.00046f,
                sunDirX = 0.14f, sunDirY = sunY, sunDirZ = -0.96f, // Golden low sun ahead on the horizon!
                sunColorHex = sunCol,
                sunIntensity = (1.08f - dusk * 0.46f) + lightningFlashAlpha * 1.4f,
                hemiSkyHex = skyHor,
                hemiGroundHex = lerpArgb(0xFF7B6B38.toInt(), 0xFF18221A.toInt(), dusk),
                ambientIntensity = (0.78f - dusk * 0.14f) + lightningFlashAlpha * 0.9f,
                nightFactor = ((dusk - 0.30f) / 0.70f).coerceIn(0f, 1f),
                headlightStrength = headlights
            )
        }

        val inTunnel = playerRef?.let {
            TrackMath.isWorldPosInTunnel(builtTrack, currentTrackSpec.tunnelZones, it.x, it.z, it.trackIndex, it.y)
        } ?: false
        val isNight = currentWeather == WeatherType.NIGHT || currentTrackSpec.theme == TrackTheme.NEON || currentTrackSpec.theme == TrackTheme.CYBERPUNK
        val isStorm = currentWeather == WeatherType.STORM
        val isFog = currentWeather == WeatherType.FOG
        val isRain = currentWeather == WeatherType.RAIN
        val isSand = currentWeather == WeatherType.SANDSTORM

        val skyTop = when {
            isNight -> 0xFF050B1A.toInt()
            isStorm -> 0xFF1E293B.toInt()
            isFog -> 0xFF94A3B8.toInt()
            isSand -> 0xFF92400E.toInt()
            else -> currentTrackSpec.skyTopHex
        }
        val skyHor = when {
            isNight -> 0xFF162544.toInt()
            isStorm -> 0xFF334155.toInt()
            isFog -> 0xFFCBD5E1.toInt()
            isSand -> 0xFFD97706.toInt()
            else -> currentTrackSpec.skyHorizonHex
        }
        val isNeonTheme = currentTrackSpec.theme == TrackTheme.NEON || currentTrackSpec.theme == TrackTheme.CYBERPUNK
        // Never plunge the exterior world into black fog when inside a tunnel;
        // keep exterior daylight/weather lighting intact while illuminating the tunnel with lamps & headlights.
        val fogHex = when {
            isFog -> 0xFFCBD5E1.toInt()
            isSand -> 0xFFD97706.toInt()
            isNight && !isNeonTheme -> 0xFF101C34.toInt()
            else -> currentTrackSpec.fogHex
        }
        val isRioBright = currentTrackSpec.theme == TrackTheme.RIO_COAST && !isNight && !isStorm && !isFog && !isSand && !isRain
        val isSantosOutRun = currentTrackSpec.theme == TrackTheme.SANTOS_OUTRUN && !isNight && !isStorm && !isFog && !isSand && !isRain
        val fogNear = if (isFog) 75f else if (isSand) 85f else if (isRioBright) 420f else if (isSantosOutRun) 340f else if (isNight) 280f else 280f
        val fogFar = if (isFog) 360f else if (isSand) 420f else if (isRioBright) 1280f else if (isSantosOutRun) 1180f else if (isNight) 920f else 980f
        val sunInt = (if (isNight) 0.62f else if (isStorm || isRain) 0.56f else if (isRioBright) 1.12f else if (isSantosOutRun) 1.08f else 1.0f) + lightningFlashAlpha * 1.4f
        val ambInt = (if (isNight) 0.68f else if (inTunnel) 0.68f else if (isRioBright) 0.86f else if (isSantosOutRun) 0.84f else 0.78f) + lightningFlashAlpha * 0.9f
        val headStrength = if (inTunnel) 0.92f else if (isNight || isStorm) 0.86f else if (isRain || isFog) 0.40f else if (isSantosOutRun) 0.25f else 0f

        val hemiSky = when {
            isNight -> 0xFF3E5682.toInt()
            isRioBright -> 0xFF9EE0FF.toInt()
            isSantosOutRun -> 0xFFFF8BA7.toInt()
            else -> skyHor
        }
        val hemiGround = if (isNight) 0xFF232C3E.toInt() else if (isRioBright) 0xFFD9C79E.toInt() else if (isSantosOutRun) 0xFF4F3466.toInt() else currentTrackSpec.groundHex

        return EnvironmentLighting(
            skyTopHex = skyTop,
            skyHorizonHex = skyHor,
            fogHex = fogHex,
            fogNear = fogNear,
            fogFar = fogFar,
            fogExpDensity = if (isFog) 0.0028f else if (isSand) 0.0022f else if (isRioBright) 0.00018f else if (isSantosOutRun) 0.00024f else if (isNight) 0.00045f else 0.00048f,
            sunDirX = if (isRioBright) -0.45f else if (isSantosOutRun) -0.78f else 0.54f,
            sunDirY = if (isNight) 0.50f else if (isRioBright) 0.72f else if (isSantosOutRun) 0.26f else 0.58f,
            sunDirZ = if (isRioBright) 0.52f else if (isSantosOutRun) 0.62f else 0.48f,
            sunColorHex = if (isNight) 0xFFC0DCFF.toInt() else if (isRioBright) 0xFFFFF8EB.toInt() else if (isSantosOutRun) 0xFFFFB27E.toInt() else 0xFFFFF4D6.toInt(),
            sunIntensity = sunInt * (if (isNight) 1.0f else 1.12f),
            hemiSkyHex = hemiSky,
            hemiGroundHex = hemiGround,
            ambientIntensity = ambInt * 0.94f,
            nightFactor = if (isNight) 1f else 0f,
            headlightStrength = headStrength
        )
    }

    fun computeShowcaseCamera(aspect: Float, viewportIdx: Int, totalViewports: Int): CameraTransform {
        val dist = if (showcaseSplitMode) 6.0f else 5.6f
        val yaw = showcaseYawOffset
        val pitch = showcasePitchOffset
        val cx = sin(yaw) * cos(pitch) * dist
        val cy = 0.85f + sin(pitch) * dist
        val cz = cos(yaw) * cos(pitch) * dist
        return buildCameraTransform(cx, cy, cz, 0f, 0.72f, 0f, 46f, aspect, flipped180 = false)
    }

    fun computeViewportCamera(viewportIdx: Int, aspect: Float, flipped180: Boolean, dt: Float): CameraTransform {
        val targetSlot = if (raceMode == RaceMode.LAN) localPlayerIndex else viewportIdx
        val target = if (raceMode == RaceMode.LAN) {
            racers.firstOrNull { it.playerIndex == targetSlot && !it.isPolice }
        } else {
            racers.firstOrNull { it.isPlayer && it.playerIndex == targetSlot }
        } ?: racers.firstOrNull { it.isPlayer }
            ?: return buildCameraTransform(0f, 12f, -20f, 0f, 0f, 0f, 65f, aspect, flipped180)

        val smooth = camSmooth[viewportIdx.coerceIn(0, 3)]
        val mode = cameraModes[viewportIdx.coerceIn(0, 3)]

        val safeDt = dt.coerceIn(0.001f, MAX_FRAME_DT)
        val spdNorm = (target.speed / 100f).coerceIn(0f, 1.35f)
        val carFwdX: Float
        val carFwdY: Float
        val carFwdZ: Float
        val tfx: Float
        val tfy: Float
        val tfz: Float
        val tux: Float
        val tuy: Float
        val tuz: Float
        if (target.useBasis3D) {
            val fLen = sqrt(target.displayFwdX * target.displayFwdX + target.displayFwdY * target.displayFwdY + target.displayFwdZ * target.displayFwdZ).coerceAtLeast(0.001f)
            carFwdX = target.displayFwdX / fLen; carFwdY = target.displayFwdY / fLen; carFwdZ = target.displayFwdZ / fLen
            tfx = carFwdX; tfy = carFwdY; tfz = carFwdZ
            val uLen = sqrt(target.displayUpX * target.displayUpX + target.displayUpY * target.displayUpY + target.displayUpZ * target.displayUpZ).coerceAtLeast(0.001f)
            tux = target.displayUpX / uLen; tuy = target.displayUpY / uLen; tuz = target.displayUpZ / uLen
        } else {
            val slopeBias = (target.slopeGrade * 0.50f).coerceIn(-0.30f, 0.30f)
            val rawCarFx = sin(target.displayHeading)
            val rawCarFz = cos(target.displayHeading)
            val carLen = sqrt(rawCarFx * rawCarFx + slopeBias * slopeBias + rawCarFz * rawCarFz).coerceAtLeast(0.001f)
            carFwdX = rawCarFx / carLen; carFwdY = slopeBias / carLen; carFwdZ = rawCarFz / carLen

            // Blend camera travel direction toward actual velocity vector so the car
            // naturally reveals its 3/4 side flanks & rear wheels during corners and drifts
            val velMag = sqrt(target.vx * target.vx + target.vz * target.vz)
            val velBlend = if (velMag > 8f) {
                val baseW = ((velMag - 8f) / 36f).coerceIn(0f, 1f) * 0.58f
                if (target.drifting) (baseW + 0.24f).coerceAtMost(0.82f) else baseW
            } else 0f
            val velFx = if (velMag > 0.1f) target.vx / velMag else rawCarFx
            val velFz = if (velMag > 0.1f) target.vz / velMag else rawCarFz
            val mixFx = rawCarFx * (1f - velBlend) + velFx * velBlend
            val mixFz = rawCarFz * (1f - velBlend) + velFz * velBlend
            val fLen = sqrt(mixFx * mixFx + slopeBias * slopeBias + mixFz * mixFz).coerceAtLeast(0.001f)
            tfx = mixFx / fLen; tfy = slopeBias / fLen; tfz = mixFz / fLen
            tux = 0f; tuy = 1f; tuz = 0f
        }

        if (!smooth.initialized) {
            smooth.fwdX = tfx; smooth.fwdY = tfy; smooth.fwdZ = tfz
            smooth.upX = tux; smooth.upY = tuy; smooth.upZ = tuz
            smooth.smoothBank = 0f
            smooth.smoothLongG = 0f
        } else {
            // Lazy 3D polar boom yaw tracking: car turns FIRST inside the frame so you see
            // true 3D depth and side panels during steering/drifting instead of a flat 2D card
            val basisRate = when {
                target.useBasis3D -> 10.5f
                target.drifting -> 3.0f
                abs(target.displaySteerAngle) > 0.08f -> 4.1f
                else -> 5.4f
            }
            val basisAlpha = 1f - exp(-basisRate * safeDt)
            val nfx = smooth.fwdX + (tfx - smooth.fwdX) * basisAlpha
            val nfy = smooth.fwdY + (tfy - smooth.fwdY) * basisAlpha
            val nfz = smooth.fwdZ + (tfz - smooth.fwdZ) * basisAlpha
            val nfLen = sqrt(nfx * nfx + nfy * nfy + nfz * nfz).coerceAtLeast(0.001f)
            smooth.fwdX = nfx / nfLen; smooth.fwdY = nfy / nfLen; smooth.fwdZ = nfz / nfLen

            val bUx = smooth.upX + (tux - smooth.upX) * (1f - exp(-9.5f * safeDt))
            val bUy = smooth.upY + (tuy - smooth.upY) * (1f - exp(-9.5f * safeDt))
            val bUz = smooth.upZ + (tuz - smooth.upZ) * (1f - exp(-9.5f * safeDt))
            val dotUF = bUx * smooth.fwdX + bUy * smooth.fwdY + bUz * smooth.fwdZ
            val oUx = bUx - dotUF * smooth.fwdX
            val oUy = bUy - dotUF * smooth.fwdY
            val oUz = bUz - dotUF * smooth.fwdZ
            val oLen = sqrt(oUx * oUx + oUy * oUy + oUz * oUz)
            if (oLen > 0.001f) {
                smooth.upX = oUx / oLen; smooth.upY = oUy / oLen; smooth.upZ = oUz / oLen
            } else {
                smooth.upX = tux; smooth.upY = tuy; smooth.upZ = tuz
            }
        }

        val vpIdx = viewportIdx.coerceIn(0, 3)
        val ts = touchStates[vpIdx]
        val lookingBack = ts.lookBack
        val orbitYaw = ts.cameraOrbitYaw.coerceIn(-PI.toFloat(), PI.toFloat())
        val orbitPitch = ts.cameraOrbitPitch.coerceIn(-0.32f, 0.55f)
        val orbiting = abs(orbitYaw) > 0.04f || abs(orbitPitch) > 0.04f
        val baseFwdX = if (lookingBack) -smooth.fwdX else smooth.fwdX
        val baseFwdY = if (lookingBack) -smooth.fwdY else smooth.fwdY
        val baseFwdZ = if (lookingBack) -smooth.fwdZ else smooth.fwdZ
        // Rotate camera forward vector horizontally around up axis for Right-Analog orbit
        val cosY = cos(orbitYaw)
        val sinY = sin(orbitYaw)
        val camFwdX = baseFwdX * cosY + baseFwdZ * sinY
        val camFwdY = baseFwdY
        val camFwdZ = -baseFwdX * sinY + baseFwdZ * cosY
        val camUpX = smooth.upX; val camUpY = smooth.upY; val camUpZ = smooth.upZ

        // Quadratic speed warp creates unmistakable separation between 100, 200, 300, and 400 km/h
        val speedWarp = (spdNorm * spdNorm).coerceIn(0f, 1.65f)
        val boostFov = if (target.boostTimer > 0f) 11.5f else 0f
        val loopFov = if (target.useBasis3D) 4.5f else 0f
        val targetFov = (when (mode) {
            CameraMode.BLUR_CLOSE -> 58f + spdNorm * 9.0f + speedWarp * 14.0f + boostFov + loopFov
            CameraMode.BLUR_FAR -> 62f + spdNorm * 9.0f + speedWarp * 13.5f + boostFov + loopFov
            CameraMode.BUMPER -> 70f + spdNorm * 10.0f + speedWarp * 14.0f + boostFov + loopFov * 0.5f
        }).coerceIn(55f, 108f)
        val fovStiffness = if (target.boostTimer > 0f) 6.2f else 4.6f
        smooth.currentFov += (targetFov - smooth.currentFov) * (1f - exp(-fovStiffness * safeDt))

        // Always anchor camera boom origin to the player's INTERPOLATED 3D pose (zero Z-axis jitter!)
        val lift = target.displayAirHeight + target.displayHopY
        val carX = target.displayX + camUpX * lift
        val carY = target.displayY + camUpY * lift
        val carZ = target.displayZ + camUpZ * lift

        val desiredX: Float
        val desiredY: Float
        val desiredZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        var activeUpX = camUpX
        var activeUpY = camUpY
        var activeUpZ = camUpZ

        val showFinishOrbit = phase == GamePhase.FINISHING || phase == GamePhase.GAMEOVER || target.finished
        if (showFinishOrbit) {
            // Blur-style sleek heroic orbit around the finished car as it glides to a stop inside the finish zone
            val orbit = raceTime * 0.68f + target.playerIndex * 0.7f
            val orbitDist = 7.9f + sin(raceTime * 0.45f) * 0.75f
            desiredX = target.displayX + sin(orbit) * orbitDist
            desiredY = target.displayY + target.displayAirHeight + 2.65f
            desiredZ = target.displayZ + cos(orbit) * orbitDist
            lookX = target.displayX
            lookY = target.displayY + target.displayAirHeight + 0.95f
            lookZ = target.displayZ
            activeUpX = 0f; activeUpY = 1f; activeUpZ = 0f
        } else if (mode == CameraMode.BUMPER && !orbiting) {
            desiredX = carX + camFwdX * 1.15f + camUpX * 1.38f
            desiredY = carY + camFwdY * 1.15f + camUpY * 1.38f
            desiredZ = carZ + camFwdZ * 1.15f + camUpZ * 1.38f
            lookX = carX + camFwdX * (28f + spdNorm * 8f) + camUpX * 1.08f
            lookY = carY + camFwdY * (28f + spdNorm * 8f) + camUpY * 1.08f
            lookZ = carZ + camFwdZ * (28f + spdNorm * 8f) + camUpZ * 1.08f
        } else {
            // Smooth longitudinal G so the car genuinely lunges forward on accel/nitro
            // and tucks gently back on braking (pure scalar boom length -> ZERO Z jitter!)
            val clampedLongG = target.longitudinalG.coerceIn(-1.4f, 1.8f)
            smooth.smoothLongG += (clampedLongG - smooth.smoothLongG) * (1f - exp(-3.4f * safeDt))
            val accelPullBack = if (lookingBack || orbiting) 0f else {
                (smooth.smoothLongG * 0.62f).coerceIn(-0.48f, 1.05f)
            }
            val boostPullBack = if (target.boostTimer > 0f && !lookingBack && !orbiting) 1.35f else 0f
            val baseBackDist = (if (mode == CameraMode.BLUR_CLOSE) 5.65f else 7.10f) +
                spdNorm * (if (mode == CameraMode.BLUR_CLOSE) 0.72f else 0.92f) +
                accelPullBack + boostPullBack
            // Crouch closer to the asphalt at high speed so lane stripes & curbs whip fiercely past the lens
            val speedCrouch = (speedWarp * 0.42f).coerceAtMost(0.58f)
            val baseHeight = (if (mode == CameraMode.BLUR_CLOSE) 2.48f else 3.04f) -
                speedCrouch + orbitPitch * 3.0f
            val targetBackDist = if (target.useBasis3D) baseBackDist * 1.08f else baseBackDist
            val targetHeight = if (target.useBasis3D) baseHeight * 0.96f else baseHeight
            val targetLookAhead = if (orbiting) 0f else if (target.useBasis3D) 11.5f else (13.8f + spdNorm * 4.2f)
            val lookUpLift = if (target.useBasis3D) 1.48f else (0.68f - speedCrouch * 0.25f)

            // Subtle natural arcade camera roll/bank into turns & drifts for effortless 3D sensation
            val targetBank = if (target.useBasis3D || lookingBack || orbiting) {
                0f
            } else {
                val rawBank = target.lateralG * 0.022f + (if (target.drifting) target.driftDir * 0.032f else 0f)
                rawBank.coerceIn(-0.068f, 0.068f)
            }
            smooth.smoothBank += (targetBank - smooth.smoothBank) * (1f - exp(-4.8f * safeDt))

            // Right vector in boom plane for banking & look-through-corner targeting
            val rightX = camFwdY * camUpZ - camFwdZ * camUpY
            val rightY = camFwdZ * camUpX - camFwdX * camUpZ
            val rightZ = camFwdX * camUpY - camFwdY * camUpX

            if (abs(smooth.smoothBank) > 0.0005f) {
                val cosB = cos(smooth.smoothBank)
                val sinB = sin(smooth.smoothBank)
                activeUpX = camUpX * cosB + rightX * sinB
                activeUpY = camUpY * cosB + rightY * sinB
                activeUpZ = camUpZ * cosB + rightZ * sinB
            }

            // Look point blends lazy boom forward with car nose forward so the player sees into turns
            // while the car gracefully swings across the foreground in full 3D perspective
            val aimFwdX = if (lookingBack || orbiting) camFwdX else (camFwdX * 0.62f + carFwdX * 0.38f)
            val aimFwdY = if (lookingBack || orbiting) camFwdY else (camFwdY * 0.62f + carFwdY * 0.38f)
            val aimFwdZ = if (lookingBack || orbiting) camFwdZ else (camFwdZ * 0.62f + carFwdZ * 0.38f)

            if (!smooth.initialized || lookingBack || orbiting) {
                smooth.smoothBackDist = targetBackDist
                smooth.smoothHeight = targetHeight
                smooth.smoothLookAhead = targetLookAhead
                smooth.smoothLatOffset = 0f
                smooth.smoothVertOffset = targetHeight
                smooth.smoothLookRelX = aimFwdX * targetLookAhead + camUpX * lookUpLift
                smooth.smoothLookRelY = aimFwdY * targetLookAhead + camUpY * lookUpLift
                smooth.smoothLookRelZ = aimFwdZ * targetLookAhead + camUpZ * lookUpLift
            } else {
                val distAlpha = 1f - exp(-3.6f * safeDt)
                val vertAlpha = 1f - exp(-5.2f * safeDt)
                val lookAlpha = 1f - exp(-6.8f * safeDt)
                smooth.smoothBackDist += (targetBackDist - smooth.smoothBackDist) * distAlpha
                smooth.smoothHeight += (targetHeight - smooth.smoothHeight) * vertAlpha
                smooth.smoothLookAhead += (targetLookAhead - smooth.smoothLookAhead) * distAlpha
                smooth.smoothVertOffset += (smooth.smoothHeight - smooth.smoothVertOffset) * vertAlpha
                val targetLookRelX = aimFwdX * smooth.smoothLookAhead + camUpX * lookUpLift
                val targetLookRelY = aimFwdY * smooth.smoothLookAhead + camUpY * lookUpLift
                val targetLookRelZ = aimFwdZ * smooth.smoothLookAhead + camUpZ * lookUpLift
                smooth.smoothLookRelX += (targetLookRelX - smooth.smoothLookRelX) * lookAlpha
                smooth.smoothLookRelY += (targetLookRelY - smooth.smoothLookRelY) * lookAlpha
                smooth.smoothLookRelZ += (targetLookRelZ - smooth.smoothLookRelZ) * lookAlpha
            }

            // Pure 3D polar boom behind the lazy trailing velocity vector:
            // ZERO artificial lateral slide, natural 3/4 side view on every corner & drift!
            desiredX = carX - camFwdX * smooth.smoothBackDist + camUpX * smooth.smoothVertOffset
            desiredY = carY - camFwdY * smooth.smoothBackDist + camUpY * smooth.smoothVertOffset
            desiredZ = carZ - camFwdZ * smooth.smoothBackDist + camUpZ * smooth.smoothVertOffset
            lookX = carX + smooth.smoothLookRelX
            lookY = carY + smooth.smoothLookRelY
            lookZ = carZ + smooth.smoothLookRelZ
        }

        if (!smooth.initialized || mode == CameraMode.BUMPER || lookingBack || orbiting) {
            smooth.posX = desiredX; smooth.posY = desiredY; smooth.posZ = desiredZ
            smooth.lookX = lookX; smooth.lookY = lookY; smooth.lookZ = lookZ
            smooth.initialized = true
        } else if (showFinishOrbit) {
            val orbitAlpha = 1f - exp(-4.8f * safeDt)
            smooth.posX += (desiredX - smooth.posX) * orbitAlpha
            smooth.posY += (desiredY - smooth.posY) * orbitAlpha
            smooth.posZ += (desiredZ - smooth.posZ) * orbitAlpha
            smooth.lookX += (lookX - smooth.lookX) * orbitAlpha
            smooth.lookY += (lookY - smooth.lookY) * orbitAlpha
            smooth.lookZ += (lookZ - smooth.lookZ) * orbitAlpha
        } else {
            smooth.posX = desiredX; smooth.posY = desiredY; smooth.posZ = desiredZ
            smooth.lookX = lookX; smooth.lookY = lookY; smooth.lookZ = lookZ
        }

        // Step damped vertical camera plunge spring for heavy jump landing feedback
        if (abs(smooth.camDip) > 0.001f || abs(smooth.camDipVel) > 0.001f) {
            val dipAcc = -105f * smooth.camDip - 11f * smooth.camDipVel
            smooth.camDipVel += dipAcc * safeDt
            smooth.camDip = (smooth.camDip + smooth.camDipVel * safeDt).coerceIn(-0.48f, 0.14f)
        } else {
            smooth.camDip = 0f; smooth.camDipVel = 0f
        }
        smooth.shake = max(0f, smooth.shake - safeDt * 1.9f)
        val impactSx = (Random.nextFloat() - 0.5f) * smooth.shake * 0.62f
        val impactSy = (Random.nextFloat() - 0.5f) * smooth.shake * 0.50f
        // Organic asphalt speed rumble starting above ~145 km/h so 200 vs 300 vs 400 km/h feel raw & distinct
        val highSpeedFrac = ((target.speed - 42f) / 76f).coerceIn(0f, 1.35f)
        val roadRumble = if (phase == GamePhase.PLAYING && target.airHeight < 0.2f) {
            (highSpeedFrac * highSpeedFrac) * 0.026f + (if (target.onCurb) 0.014f else 0f)
        } else 0f
        val boostVib = if (target.boostTimer > 0f && phase == GamePhase.PLAYING) 0.024f else 0f
        val totalVib = roadRumble + boostVib
        val sx = impactSx + totalVib * (sin(raceTime * 38f) * 0.65f + sin(raceTime * 71f) * 0.35f)
        val sy = impactSy + smooth.camDip + totalVib * (cos(raceTime * 31f) * 0.70f + sin(raceTime * 59f) * 0.30f)

        val cam = buildCameraTransform(
            smooth.posX + sx, smooth.posY + sy, smooth.posZ,
            smooth.lookX, smooth.lookY + smooth.camDip * 0.45f, smooth.lookZ,
            smooth.currentFov, aspect, flipped180,
            upX = activeUpX, upY = activeUpY, upZ = activeUpZ
        )
        if (vpIdx == 0) {
            System.arraycopy(cam.viewProjMatrix, 0, lastMainCamVp, 0, 16)
            hasLastMainCamVp = true
        }
        return cam
    }

    fun computeRearviewMirrorCamera(player: RacerState, aspect: Float): CameraTransform {
        val fx: Float; val fy: Float; val fz: Float
        val ux: Float; val uy: Float; val uz: Float
        if (player.useBasis3D) {
            fx = player.displayFwdX; fy = player.displayFwdY; fz = player.displayFwdZ
            ux = player.displayUpX; uy = player.displayUpY; uz = player.displayUpZ
        } else {
            fx = sin(player.displayHeading); fy = 0f; fz = cos(player.displayHeading)
            ux = 0f; uy = 1f; uz = 0f
        }
        val lift = player.displayAirHeight + player.displayHopY
        val px = player.displayX + ux * lift
        val py = player.displayY + uy * lift
        val pz = player.displayZ + uz * lift
        val camX = px - fx * 1.6f + ux * 1.95f
        val camY = py - fy * 1.6f + uy * 1.95f
        val camZ = pz - fz * 1.6f + uz * 1.95f
        val lookX = px - fx * 32f + ux * 1.35f
        val lookY = py - fy * 32f + uy * 1.35f
        val lookZ = pz - fz * 32f + uz * 1.35f
        return buildCameraTransform(
            camX, camY, camZ, lookX, lookY, lookZ, 68f, aspect,
            flipped180 = false, farClip = 420f, upX = ux, upY = uy, upZ = uz
        )
    }

    companion object {
        const val FIXED_DT: Float = 1f / 60f
        const val MAX_FRAME_DT: Float = 0.05f
        const val MAX_FIXED_STEPS: Int = 5
    }

    private fun buildCameraTransform(
        px: Float, py: Float, pz: Float,
        lx: Float, ly: Float, lz: Float,
        fovDeg: Float, aspect: Float, flipped180: Boolean,
        farClip: Float = 1800f,
        upX: Float = 0f, upY: Float = 1f, upZ: Float = 0f
    ): CameraTransform {
        val view = FloatArray(16)
        val proj = FloatArray(16)
        val vp = FloatArray(16)
        val flipSign = if (flipped180) -1f else 1f
        val safeAspect = aspect.coerceAtLeast(0.25f)
        val effectiveFov = if (safeAspect < 1.0f) {
            val baseRad = Math.toRadians((fovDeg * 0.5f).toDouble())
            val widenedRad = kotlin.math.atan(kotlin.math.tan(baseRad) / safeAspect.coerceAtLeast(0.56f)) * 2.0
            Math.toDegrees(widenedRad).toFloat().coerceIn(fovDeg, 102f)
        } else {
            fovDeg
        }
        Matrix.setLookAtM(view, 0, px, py, pz, lx, ly, lz, upX * flipSign, upY * flipSign, upZ * flipSign)
        Matrix.perspectiveM(proj, 0, effectiveFov, safeAspect, 0.35f, farClip)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        val dx = lx - px; val dy = ly - py; val dz = lz - pz
        val dLen = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val fx = dx / dLen; val fy = dy / dLen; val fz = dz / dLen
        // Right vector from view matrix first column
        val rx = view[0]; val ry = view[4]; val rz = view[8]
        val ux = view[1]; val uy = view[5]; val uz = view[9]
        return CameraTransform(view, proj, vp, px, py, pz, fx, fy, fz, rx, ry, rz, ux, uy, uz)
    }

    fun getTargetForPlayer(racer: RacerState): RacerState? {
        val activeSlotItem = racer.slots[racer.activeSlot]
        if (activeSlotItem == PowerUpType.SHUNT) {
            return VehiclePhysics.selectShuntTarget(racer, racers, builtTrack, backward = false, maxRange = 180f)
        }
        if (activeSlotItem == PowerUpType.BOLT) {
            return VehiclePhysics.selectShuntTarget(
                racer, racers, builtTrack,
                backward = false,
                maxRange = 150f,
                maxSightDist = 150f
            )
        }
        return null
    }

    fun buildHudSnapshot(): HudSnapshot {
        val p0 = if (raceMode == RaceMode.LAN) {
            racers.firstOrNull { it.playerIndex == localPlayerIndex && !it.isPolice }
        } else {
            racers.firstOrNull { it.isPlayer && it.playerIndex == 0 }
        }
        val sorted = TrackMath.computeRaceRankings(racers)
        val results = sorted.map { buildRaceResultEntry(it) }

        val minimap = racers.map {
            MinimapRacerDot(it.x, it.z, it.isPlayer, it.playerIndex, it.isRival, it.isPolice, it.colorHex)
        }

        val splitVps = if (raceMode == RaceMode.SPLIT) {
            val pCount = splitConfig.playerCount.coerceIn(2, 4)
            (0 until pCount).mapNotNull { idx ->
                val r = racers.firstOrNull { it.isPlayer && it.playerIndex == idx } ?: return@mapNotNull null
                val cfg = splitConfig.players.getOrNull(idx)
                buildSplitViewportHud(r, cfg?.controlScheme?.label ?: "Toque")
            }
        } else emptyList()

        if (p0 == null) {
            return HudSnapshot(phase = phase, weather = currentWeather, results = results, minimapRacers = minimap)
        }

        val kmRemaining = ((totalLaps * builtTrack.totalLength - p0.totalDistance).coerceAtLeast(0f) / 1000f)
        val incomingMissile = findIncomingMissileWarning(p0)
        val policeAlert = findPoliceAlertInfo(p0)
        val wrongWay = computeWrongWay(p0)
        val slotsUi = (0 until 3).map { s ->
            PowerUpSlotUi(
                type = p0.slots[s],
                charges = p0.slotCharges[s],
                expireTimer = p0.slotExpireTimers[s],
                normX = p0.bagScreenSlots[s].normX,
                normY = p0.bagScreenSlots[s].normY,
                visible = p0.bagScreenSlots[s].visible
            )
        }
        val target = getTargetForPlayer(p0)
        val activeSlotItem = p0.slots[p0.activeSlot]
        val lockedInfo = if (target != null && activeSlotItem == PowerUpType.SHUNT) {
            val proj = projectWorldToMainScreen(target.x, target.y + target.airHeight + 1.05f, target.z)
            LockedTargetInfo(
                name = target.name,
                isRival = target.isRival,
                distM = hypot(target.x - p0.x, target.z - p0.z),
                screenX = proj?.first ?: 0.5f,
                screenY = proj?.second ?: 0.36f,
                visible = proj != null && proj.first in 0.04f..0.96f && proj.second in 0.06f..0.90f
            )
        } else null
        val boltInfo = if (activeSlotItem == PowerUpType.BOLT) {
            val fx = if (p0.useBasis3D) p0.fwdX else sin(p0.heading)
            val fy = if (p0.useBasis3D) p0.fwdY else 0f
            val fz = if (p0.useBasis3D) p0.fwdZ else cos(p0.heading)
            val aimX = target?.x ?: (p0.x + fx * 42f)
            val aimY = if (target != null) (target.y + target.airHeight + 0.95f) else (p0.y + p0.airHeight + fy * 42f + 1.05f)
            val aimZ = target?.z ?: (p0.z + fz * 42f)
            val proj = projectWorldToMainScreen(aimX, aimY, aimZ)
            BoltSightInfo(
                screenX = proj?.first?.coerceIn(0.08f, 0.92f) ?: 0.5f,
                screenY = proj?.second?.coerceIn(0.14f, 0.78f) ?: 0.44f,
                alignedTarget = target != null,
                visible = proj != null
            )
        } else null

        val odKmh = if (p0.carSpec.bodyStyle == CarBodyStyle.BEETLE) {
            VehiclePhysics.computeBeetleOverdriveBonusKmh(p0.cleanRunTime)
        } else 0

        val nameplates = if (hasLastMainCamVp && (raceMode == RaceMode.LAN || raceMode == RaceMode.SPLIT)) {
            buildPlayerNameplates(p0)
        } else emptyList()
        val wreckRatio = if (p0.wreckTimer > 0f) {
            (p0.wreckTimer / p0.wreckMaxTimer.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        } else 0f
        val wreckWeaponLabel = p0.wreckWeapon?.let { Catalog.POWERUP_META[it]?.name ?: it.name }

        return HudSnapshot(
            phase = phase,
            countdown = countdownStep,
            countdownLabel = countdownLabel,
            finishCountdown = ceil(if (lanFinishWaitRemaining > 0f) lanFinishWaitRemaining else finishCountdownTimer).toInt(),
            rank = p0.rank,
            totalRacers = sorted.size,
            lap = p0.lap.coerceIn(1, totalLaps),
            totalLaps = totalLaps,
            raceTime = raceTime,
            bestLapTime = p0.bestLapTime,
            speedKmh = (p0.speed * VehiclePhysics.DISPLAY_SPEED_UNITS_TO_KMH).roundToInt(),
            rpmRatio = p0.rpmRatio,
            gear = p0.gear,
            gearCount = VehiclePhysics.getCarGearCount(p0.carSpec),
            braking = touchStates[0].brake,
            onCurb = p0.onCurb,
            surfaceType = p0.surfaceType,
            inDraft = p0.inDraft,
            slopePct = (p0.slopeGrade * 100f).roundToInt(),
            rollingOver = p0.rolloverTimer > 0f,
            hp = p0.hp,
            maxHp = p0.maxHp,
            ghostHp = p0.ghostHp,
            slots = slotsUi,
            activeSlot = p0.activeSlot,
            boostActive = p0.boostTimer > 0f,
            boostRemaining = p0.boostTimer,
            beetleOverdriveBonusKmh = odKmh,
            isPointToPoint = builtTrack.isPointToPoint,
            routeProgressPct = (p0.progress * 100f).roundToInt().coerceIn(0, 100),
            distanceKmRemaining = kmRemaining,
            policeActive = policeActive,
            policeAlertInfo = policeAlert,
            autoNitroCountdown = p0.pendingAutoNitroTimer,
            shieldActive = p0.shieldTimer > 0f,
            shieldRemaining = p0.shieldTimer,
            drifting = p0.drifting,
            wrongWay = wrongWay,
            wrecked = p0.wreckTimer > 0f,
            fanScore = p0.fanScore,
            cameraMode = cameraModes[0],
            weather = currentWeather,
            incomingThreat = incomingMissile != null,
            missileWarning = incomingMissile,
            activePowerUpBanner = viewportBanner[0],
            lockedTarget = lockedInfo,
            boltSight = boltInfo,
            combatFeed = combatFeed.toList(),
            popup = viewportPopup[0],
            careerMission = careerMissionSnapshot,
            minimapRacers = minimap,
            results = results,
            isSplitScreen = raceMode == RaceMode.SPLIT,
            splitPlayerCount = splitConfig.playerCount,
            splitSubMode = splitConfig.subMode,
            splitMobileTabletopNoGamepad = splitConfig.mobileTabletopNoGamepad,
            splitTimeRemainingSec = if (splitConfig.subMode == SplitScreenSubMode.TIME_ATTACK) ceil(splitTimeLimitRemaining).toInt() else null,
            splitGraceRemainingSec = if (splitGraceRemaining > 0f) ceil(splitGraceRemaining).toInt() else null,
            splitWinnerIndex = splitWinnerIndex,
            splitViewports = splitVps,
            pausedByName = pausedByName,
            lanStatusBanner = lanStatusBanner,
            playerNameplates = nameplates,
            wreckAttackerName = p0.wreckAttackerName,
            wreckWeaponName = wreckWeaponLabel,
            wreckTimerRatio = wreckRatio,
            localFinished = p0.finished,
            localFinishTime = p0.finishTime,
            localLapTimes = p0.lapTimes.toList(),
            localTopSpeedKmh = p0.topSpeedKmh,
            localKills = p0.kills,
            localWeaponHits = p0.weaponHits,
            localPowerUpsUsed = p0.powerUpsUsed,
            localTotalDriftTime = p0.totalDriftTime,
            localDamageTaken = p0.damageTaken.roundToInt(),
            localWrecks = p0.wrecks,
            localHighSpeedTimeSec = p0.highSpeedTimeSec
        )
    }

    private fun projectWorldToMainScreen(wx: Float, wy: Float, wz: Float): Pair<Float, Float>? {
        if (!hasLastMainCamVp) return null
        val m = lastMainCamVp
        val clipX = m[0] * wx + m[4] * wy + m[8] * wz + m[12]
        val clipY = m[1] * wx + m[5] * wy + m[9] * wz + m[13]
        val clipW = m[3] * wx + m[7] * wy + m[11] * wz + m[15]
        if (clipW <= 0.1f) return null
        val ndcX = clipX / clipW
        val ndcY = clipY / clipW
        return (ndcX * 0.5f + 0.5f) to (0.5f - ndcY * 0.5f)
    }

    private fun buildPlayerNameplates(localRacer: RacerState): List<PlayerNameplateUi> {
        val m = lastMainCamVp
        val out = mutableListOf<PlayerNameplateUi>()
        for (r in racers) {
            if (r.id == localRacer.id) continue
            if (!r.isPlayer && !r.isRemoteLanHuman && !r.id.startsWith("lan_")) continue
            val wx = r.x
            val wy = r.y + r.airHeight + 2.45f
            val wz = r.z
            val clipX = m[0] * wx + m[4] * wy + m[8] * wz + m[12]
            val clipY = m[1] * wx + m[5] * wy + m[9] * wz + m[13]
            val clipW = m[3] * wx + m[7] * wy + m[11] * wz + m[15]
            if (clipW <= 0.1f) continue
            val ndcX = clipX / clipW
            val ndcY = clipY / clipW
            val dist = hypot(r.x - localRacer.x, r.z - localRacer.z)
            if (dist > 155f) continue
            val rawX = (ndcX * 0.5f + 0.5f)
            val rawY = (0.5f - ndcY * 0.5f)
            val visible = rawX in 0.04f..0.96f && rawY in 0.05f..0.88f
            if (!visible) continue
            val prev = smoothedNameplates[r.id]
            val sx = if (prev == null || abs(rawX - prev.first) > 0.2f) rawX else prev.first + (rawX - prev.first) * 0.35f
            val sy = if (prev == null || abs(rawY - prev.second) > 0.2f) rawY else prev.second + (rawY - prev.second) * 0.35f
            smoothedNameplates[r.id] = sx to sy
            val isHost = lanHostPlayersMap[r.playerIndex] == true
            val tagLabel = if (r.aiReplacedDisconnected) "${r.name} (IA)" else r.name
            out.add(
                PlayerNameplateUi(
                    id = r.id,
                    label = tagLabel,
                    normX = sx,
                    normY = sy,
                    colorHex = if (r.aiReplacedDisconnected) 0xFF94A3B8.toInt() else 0xFF22D3EE.toInt(),
                    isHost = isHost,
                    isLocal = false,
                    distanceM = dist.roundToInt(),
                    visible = true
                )
            )
        }
        return out
    }

    private fun buildSplitViewportHud(r: RacerState, ctrlLabel: String): SplitViewportHudSnapshot {
        val inc = findIncomingMissileWarning(r)
        val slots = (0 until 3).map { s ->
            PowerUpSlotUi(
                type = r.slots[s], charges = r.slotCharges[s], expireTimer = r.slotExpireTimers[s],
                normX = r.bagScreenSlots[s].normX, normY = r.bagScreenSlots[s].normY, visible = r.bagScreenSlots[s].visible
            )
        }
        val target = getTargetForPlayer(r)
        return SplitViewportHudSnapshot(
            playerIndex = r.playerIndex,
            name = r.name,
            accentHex = SplitScreenHelper.SPLIT_PLAYER_ACCENTS.getOrElse(r.playerIndex) { 0xFF06B6D4.toInt() },
            controlLabel = ctrlLabel,
            rank = r.rank,
            lap = r.lap.coerceIn(1, totalLaps),
            totalLaps = totalLaps,
            speedKmh = (r.speed * VehiclePhysics.DISPLAY_SPEED_UNITS_TO_KMH).roundToInt(),
            rpmRatio = r.rpmRatio,
            gear = r.gear,
            gearCount = VehiclePhysics.getCarGearCount(r.carSpec),
            braking = splitTouchButtons[r.playerIndex].brake || touchStates[r.playerIndex].brake,
            inDraft = r.inDraft,
            drifting = r.drifting,
            hp = r.hp,
            maxHp = r.maxHp,
            ghostHp = r.ghostHp,
            slots = slots,
            activeSlot = r.activeSlot,
            boostActive = r.boostTimer > 0f,
            boostRemaining = r.boostTimer,
            shieldActive = r.shieldTimer > 0f,
            shieldRemaining = r.shieldTimer,
            wrongWay = computeWrongWay(r),
            wrecked = r.wreckTimer > 0f,
            finished = r.finished,
            finishOrder = if (r.finished) r.finishOrder else 0,
            finishTime = r.finishTime,
            bestLapTime = r.bestLapTime,
            fanScore = r.fanScore,
            routeProgressPct = (r.progress * 100f).roundToInt().coerceIn(0, 100),
            distanceKmRemaining = ((totalLaps * builtTrack.totalLength - r.totalDistance).coerceAtLeast(0f) / 1000f),
            incomingThreat = inc != null,
            missileWarning = inc,
            activePowerUpBanner = viewportBanner[r.playerIndex],
            lockedTarget = if (target != null && r.slots[r.activeSlot] == PowerUpType.SHUNT)
                LockedTargetInfo(target.name, target.isRival, hypot(target.x - r.x, target.z - r.z), 0.5f, 0.35f, true) else null,
            boltSight = if (r.slots[r.activeSlot] == PowerUpType.BOLT) BoltSightInfo(0.5f, 0.44f, target != null, true) else null,
            popup = viewportPopup[r.playerIndex],
            cameraMode = cameraModes[r.playerIndex]
        )
    }

    private fun findIncomingMissileWarning(r: RacerState): MissileWarningInfo? {
        for (p in projectiles) {
            if (!p.alive || p.targetId != r.id) continue
            val d = hypot(p.x - r.x, p.z - r.z)
            if (d < 130f) {
                val eta = d / max(20f, p.speed)
                audio.playMissileLockWarning(eta)
                return MissileWarningInfo(eta, d, p.kind.name)
            }
        }
        return null
    }

    private fun findPoliceAlertInfo(p0: RacerState): PoliceAlertInfo? {
        if (!policeActive) return null
        val activeUnit = racers.filter { it.isPolice && it.wreckTimer <= 0f }
            .minByOrNull { hypot(it.x - p0.x, it.z - p0.z) } ?: return null
        val d = hypot(activeUnit.x - p0.x, activeUnit.z - p0.z)
        if (d > 175f && activeUnit.policeBehavior != PoliceBehavior.PURSUIT) return null
        val tgt = racers.firstOrNull { it.id == activeUnit.policeTargetId }
        return PoliceAlertInfo(
            id = activeUnit.id,
            name = activeUnit.name,
            hp = activeUnit.hp,
            maxHp = activeUnit.maxHp,
            distM = d,
            chasingPlayer = activeUnit.policeTargetId == p0.id,
            targetName = tgt?.name,
            screenX = 0.5f,
            screenY = 0.25f,
            visible3d = d < 90f
        )
    }

    private fun buildRaceResultEntry(r: RacerState): RaceResultEntry {
        val totalLen = (totalLaps * builtTrack.totalLength).coerceAtLeast(1f)
        val pct = if (r.finished) 100 else ((r.totalDistance / totalLen) * 100f).roundToInt().coerceIn(0, 99)
        return RaceResultEntry(
            rank = r.rank,
            id = r.id,
            name = r.name,
            countryCode = r.countryCode,
            carName = r.carSpec.name,
            category = r.carSpec.category,
            isPlayer = r.isPlayer,
            playerIndex = r.playerIndex,
            isRival = r.isRival,
            finishTime = if (r.finished) r.finishTime else 0f,
            bestLapTime = r.bestLapTime,
            fanScore = r.fanScore,
            colorHex = r.colorHex,
            finished = r.finished,
            progressPct = pct,
            lapTimes = r.lapTimes.toList(),
            topSpeedKmh = r.topSpeedKmh,
            kills = r.kills,
            wrecks = r.wrecks,
            weaponHits = r.weaponHits,
            powerUpsUsed = r.powerUpsUsed,
            totalDriftTime = r.totalDriftTime,
            damageTaken = r.damageTaken.roundToInt()
        )
    }

    private fun computeBlurPostFinishInput(r: RacerState): DriverInput {
        val proj = TrackMath.projectPointToTrack(builtTrack, r.x, r.z, r.trackIndex, r.y)
        val roadYaw = atan2(proj.tx, proj.tz)
        val centerBias = (-proj.lateralOffset / (builtTrack.roadWidth * 0.5f).coerceAtLeast(4f)).coerceIn(-1f, 1f) * 0.22f
        val targetYaw = TrackMath.normalizeAngle(roadYaw + centerBias)
        val yawErr = TrackMath.normalizeAngle(targetYaw - r.heading)
        val steer = if (r.speed > 1.5f) (yawErr * 1.45f).coerceIn(-0.65f, 0.65f) else 0f
        val brake = when {
            r.speed <= 2.4f -> 0f
            builtTrack.isPointToPoint && r.progress >= 0.935f -> 1.0f
            else -> (r.speed / 40f).coerceIn(0.32f, 0.85f)
        }
        return DriverInput(throttle = 0f, brake = brake, steer = steer, drift = false)
    }

    private fun computeWrongWay(r: RacerState): Boolean {
        if (r.finished || r.speed < 8f || r.wreckTimer > 0f || countdownTimer > 0f) return false
        val s = builtTrack.samples[r.trackIndex.coerceIn(0, builtTrack.samples.size - 1)]
        val dot = if (r.useBasis3D || s.inLoop) {
            r.fwdX * s.tx + r.fwdY * s.ty + r.fwdZ * s.tz
        } else {
            sin(r.heading) * s.tx + cos(r.heading) * s.tz
        }
        return dot < -0.45f
    }
}
