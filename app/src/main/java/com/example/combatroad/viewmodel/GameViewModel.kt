package com.example.combatroad.viewmodel

import android.app.Application
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.combatroad.game.*
import com.example.combatroad.gl.CombatRoadRenderer
import com.example.combatroad.lan.*
import com.example.combatroad.model.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicReference

enum class GamepadNavDirection { UP, DOWN, LEFT, RIGHT }
enum class CarSelectFocusZone { CAR, BUY_POINTS, BUY_CASH }
enum class MenuGamepadAction { TAB_PREV, TAB_NEXT, PRIMARY_ACTION, SECONDARY_ACTION, JUMP_CREATE_ROOM }

data class CareerStageResultInfo(
    val earnedMedal: CareerMedal,
    val medalBonusPoints: Int,
    val missionBonusPoints: Int,
    val missionResult: CareerMissionSnapshot?,
    val trackId: String
)

data class CombatRoadUiState(
    val menuStep: MenuStep = MenuStep.LOADING,
    val raceMode: RaceMode = RaceMode.QUICK,
    val selectedCategory: CarCategoryId = CarCategoryId.BRAZUKA,
    val selectedCarId: String = CareerEconomy.getStarterCarId(),
    val selectedTrackId: String = "costa-do-sol",
    val laps: Int = 4,
    val difficulty: DifficultyLevel = DifficultyLevel.PRO,
    val selectedWeather: WeatherType? = null, // null = automático / pista padrão
    val trafficEnabled: Boolean = false,
    val policeEnabled: Boolean = false,
    val animalsEnabled: Boolean = false,
    val touchMode: TouchControlMode = TouchControlMode.TOUCH,
    val autoAccelerate: Boolean = true,
    val rearviewEnabled: Boolean = true,
    val muted: Boolean = false,
    val musicMuted: Boolean = false,
    val musicVolume: Float = 0.88f,
    val sfxVolume: Float = 0.96f,
    val careerRecords: CareerRecords = CareerRecords(),
    val tournamentState: TournamentState? = null,
    val splitConfig: SplitScreenConfig = SplitScreenConfig(),
    val splitCarFocusPlayerIndex: Int = 0,
    val titleMenuFocusIndex: Int = 0,
    val carSelectFocusZone: CarSelectFocusZone = CarSelectFocusZone.CAR,
    val carUnlockFeedback: String? = null,
    val builtTrack: BuiltTrack = BuiltTrack(
        samples = emptyList(),
        totalLength = 0f,
        roadWidth = 18f,
        isPointToPoint = false,
        bounds = TrackBounds2D(0f, 0f, 0f, 0f),
        gantryPillars = emptyList(),
        roadsideObstacles = emptyList(),
        curveSigns = emptyList(),
        boostArrows = emptyList(),
        loopZones = emptyList()
    ),
    val lastEarnedCareerPoints: Int = 0,
    val newlyUnlockedCarNames: List<String> = emptyList(),
    val pendingRevealCars: List<CarSpec> = emptyList(),
    val lastBonusBreakdown: RaceBonusBreakdown? = null,
    val lastCareerStageResult: CareerStageResultInfo? = null,
    val cheatNotice: String? = null,
    val graphicsSettings: GraphicsSettings = GraphicsSettings(),
    val audioSettings: AudioSettings = AudioSettings(),
    val controlSettings: ControlSettings = ControlSettings(),
    val maxSupportedMsaa: Int = 0,
    val showGraphicsModal: Boolean = false,
    val codesMenuUnlocked: Boolean = false,
    val raceLoadingProgress: Float = 0f,
    val menuShowcaseCar: CarSpec? = null,
    val quickRacePreview: QuickRacePreview? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = CareerStorage(application.applicationContext)
    val audio = AudioSynthesizer(application.applicationContext)
    val haptics = VibrationFeedbackManager(application.applicationContext)
    private val initialAudioSettings = storage.loadAudioSettings()
    private val initialControlSettings = storage.loadControlSettings()

    private val _uiState = MutableStateFlow(
        CombatRoadUiState(
            careerRecords = storage.load(),
            graphicsSettings = storage.loadGraphicsSettings(application.applicationContext),
            audioSettings = initialAudioSettings,
            controlSettings = initialControlSettings,
            touchMode = initialControlSettings.touchMode,
            autoAccelerate = initialControlSettings.autoAccelerate,
            rearviewEnabled = initialControlSettings.rearviewEnabled,
            muted = initialAudioSettings.sfxMuted,
            musicMuted = initialAudioSettings.musicMuted,
            musicVolume = initialAudioSettings.musicVolume,
            sfxVolume = initialAudioSettings.sfxVolume,
            codesMenuUnlocked = storage.loadCodesUnlocked()
        )
    )
    val uiState: StateFlow<CombatRoadUiState> = _uiState.asStateFlow()

    private val _hudSnapshot = MutableStateFlow(HudSnapshot())
    val hudSnapshot: StateFlow<HudSnapshot> = _hudSnapshot.asStateFlow()

    private val _currentFps = MutableStateFlow(0)
    val currentFps: StateFlow<Int> = _currentFps.asStateFlow()

    private val _isUsingGamepad = MutableStateFlow(false)
    val isUsingGamepad: StateFlow<Boolean> = _isUsingGamepad.asStateFlow()
    private val gamepadActiveByPlayer = BooleanArray(4)
    private val userManuallyOverrodeAutoAccel = BooleanArray(4)

    fun setUsingGamepad(active: Boolean, playerIndex: Int = 0) {
        val slot = playerIndex.coerceIn(0, 3)
        if (_isUsingGamepad.value != active) {
            _isUsingGamepad.value = active
        }
        if (active) {
            gamepadActiveByPlayer[slot] = true
            // Default auto-accelerate OFF for any slot actively controlled by a gamepad
            if (!userManuallyOverrodeAutoAccel[slot]) {
                engine.touchStates[slot].autoAccelerate = false
                engine.splitTouchButtons[slot].autoAccelerate = false
                if (slot == 0 && _uiState.value.autoAccelerate) {
                    _uiState.update { it.copy(autoAccelerate = false) }
                }
            }
        }
    }

    fun onGamepadDeviceSeen(deviceId: Int) {
        haptics.setActiveGamepadDeviceId(deviceId)
    }

    private val rendererRef = AtomicReference<CombatRoadRenderer?>(null)
    private val hardwareKeys = mutableSetOf<Int>()
    private var raceLoadJob: Job? = null
    private var lanSyncJob: Job? = null
    @Volatile private var pendingMeshesDeferred: CompletableDeferred<Unit>? = null
    private var lastLanSentInput: LanInputFrame = LanInputFrame()
    private val _gamepadFocusEvents = MutableSharedFlow<GamepadNavDirection>(extraBufferCapacity = 8)
    val gamepadFocusEvents: SharedFlow<GamepadNavDirection> = _gamepadFocusEvents.asSharedFlow()
    private val _menuGamepadActions = MutableSharedFlow<MenuGamepadAction>(extraBufferCapacity = 8)
    val menuGamepadActions: SharedFlow<MenuGamepadAction> = _menuGamepadActions.asSharedFlow()
    private var lastMenuStickMoveMs: Long = 0L
    private var lastMenuStickNeutral: Boolean = true
    @Volatile private var lastCarouselStepMs: Long = 0L
    @Volatile private var lastDpadMenuRepeatMs: Long = 0L
    @Volatile private var lastLeftStickY: Float = 0f
    @Volatile private var digitalR2Down: Boolean = false
    @Volatile private var digitalL2Down: Boolean = false

    private fun canStepCarousel(minGapMs: Long = 120L): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastCarouselStepMs < minGapMs) return false
        lastCarouselStepMs = now
        return true
    }

    fun isGenericGamepadMenu(): Boolean {
        val snap = _hudSnapshot.value
        val st = _uiState.value
        if (st.showGraphicsModal) return true
        if (snap.phase == GamePhase.PAUSED || snap.phase == GamePhase.GAMEOVER) return true
        if (snap.phase != GamePhase.TITLE) return false
        val step = st.menuStep
        return step != MenuStep.TAP_TO_START && step != MenuStep.TITLE &&
            step != MenuStep.QUICK_RANDOM &&
            step != MenuStep.STEP_CAR && step != MenuStep.SPLIT_CAR_SELECT &&
            step != MenuStep.LOADING && step != MenuStep.RACE_LOADING
    }

    fun emitMenuFocusDirection(dir: GamepadNavDirection) {
        _gamepadFocusEvents.tryEmit(dir)
    }

    private fun generatePickupTypesForTrack(trackId: String, weather: WeatherType?): List<PowerUpType> {
        val spec = Catalog.findTrackById(trackId)
        val effWeather = weather ?: spec.defaultWeather
        // Pre-generate generous pool (up to 9 rows * 3 lanes = 27 orbs, 48 buffer for safety)
        return List(48) { VehiclePhysics.pickWeightedPowerUpType(PowerUpType.ALL_STANDARD, effWeather) }
    }

    val lanManager = LanNetworkManager(
        context = application.applicationContext,
        onHostStartRace = { cfg, players ->
            val pickupTypes = generatePickupTypesForTrack(cfg.trackId, cfg.weather)
            viewModelScope.launch(Dispatchers.Main) {
                launchLanRaceOnEngine(cfg, players, localSlot = 0, isClient = false, forcedPickupTypes = pickupTypes)
            }
            pickupTypes
        },
        onClientStartRace = { slot, cfg, players, pickupTypes ->
            viewModelScope.launch(Dispatchers.Main) {
                launchLanRaceOnEngine(cfg, players, localSlot = slot, isClient = true, forcedPickupTypes = pickupTypes)
            }
        },
        onRemoteInput = { slot, input -> engine.setRemoteLanInput(slot, input) },
        onRemotePowerUpAction = { slot, action, pupSlot, backward ->
            engine.applyRemoteLanPowerUpAction(slot, action, pupSlot, backward)
        },
        onRaceSnapshot = { snap -> engine.applyLanRaceSnapshot(snap) },
        onBinaryPose = { pose -> engine.applyLanBinaryPose(pose) },
        onPauseChanged = { paused, byName -> engine.setPausedGlobal(paused, byName) },
        onPlayerLeftToAi = { slot, notice -> engine.convertLanRacerToAi(slot, notice) },
        onPlayerReconnected = { slot, notice -> engine.restoreLanRacerToHuman(slot, notice) },
        onClientConnectionLost = { reason ->
            viewModelScope.launch(Dispatchers.Main) {
                lanSyncJob?.cancel()
                lanSyncJob = null
                if (engine.raceMode == RaceMode.LAN && !engine.showcaseMode) {
                    engine.setPausedGlobal(true, "Conexão perdida")
                    engine.showLanBanner(reason)
                }
            }
        },
        onClientReconnected = { slot, cfg, players, paused, pausedBy, notice, pickupTypes ->
            viewModelScope.launch(Dispatchers.Main) {
                val trackMatches = engine.currentTrackSpec.id == cfg.trackId && !engine.showcaseMode && engine.raceMode == RaceMode.LAN
                if (trackMatches) {
                    engine.resumeLanClientAfterReconnect(slot, paused, pausedBy, notice)
                    startLanSyncLoop(isClient = true)
                } else {
                    launchLanRaceOnEngine(cfg, players, localSlot = slot, isClient = true, forcedPickupTypes = pickupTypes)
                }
            }
        },
        onClientReturnToLobby = {
            viewModelScope.launch(Dispatchers.Main) {
                handleLanReturnedToLobby()
            }
        },
        onHostGetPickupTypes = {
            engine.getCurrentPickupTypes()
        },
        onRoomClosed = { reason ->
            viewModelScope.launch(Dispatchers.Main) {
                lanSyncJob?.cancel()
                lanSyncJob = null
                if (engine.raceMode == RaceMode.LAN && !engine.showcaseMode) {
                    returnToHub()
                    _uiState.update { it.copy(menuStep = MenuStep.LAN_LOBBY, cheatNotice = reason) }
                } else {
                    engine.clearLanRuntimeState()
                    _uiState.update { it.copy(cheatNotice = reason) }
                }
            }
        }
    )
    private val onlineManager = OnlineP2pSessionManager(
        context = application.applicationContext,
        onHostStartRace = { cfg, players ->
            val pickupTypes = generatePickupTypesForTrack(cfg.trackId, cfg.weather)
            viewModelScope.launch(Dispatchers.Main) {
                launchLanRaceOnEngine(cfg, players, localSlot = 0, isClient = false, forcedPickupTypes = pickupTypes)
            }
            pickupTypes
        },
        onClientStartRace = { slot, cfg, players, pickupTypes ->
            viewModelScope.launch(Dispatchers.Main) {
                launchLanRaceOnEngine(cfg, players, localSlot = slot, isClient = true, forcedPickupTypes = pickupTypes)
            }
        },
        onRemoteInput = { slot, input -> engine.setRemoteLanInput(slot, input) },
        onRemotePowerUpAction = { slot, action, pupSlot, backward ->
            engine.applyRemoteLanPowerUpAction(slot, action, pupSlot, backward)
        },
        onRaceSnapshot = { snap -> engine.applyLanRaceSnapshot(snap) },
        onBinaryPose = { pose -> engine.applyLanBinaryPose(pose) },
        onPauseChanged = { paused, byName -> engine.setPausedGlobal(paused, byName) },
        onPlayerLeftToAi = { slot, notice -> engine.convertLanRacerToAi(slot, notice) },
        onClientConnectionLost = { reason ->
            viewModelScope.launch(Dispatchers.Main) {
                lanSyncJob?.cancel()
                lanSyncJob = null
                if (engine.raceMode == RaceMode.LAN && !engine.showcaseMode) {
                    engine.setPausedGlobal(true, "Conexão perdida")
                    engine.showLanBanner(reason)
                }
            }
        },
        onClientReturnToLobby = {
            viewModelScope.launch(Dispatchers.Main) {
                handleLanReturnedToLobby()
            }
        },
        onHostGetPickupTypes = {
            engine.getCurrentPickupTypes()
        },
        onRoomClosed = { reason ->
            viewModelScope.launch(Dispatchers.Main) {
                lanSyncJob?.cancel()
                lanSyncJob = null
                if (engine.raceMode == RaceMode.LAN && !engine.showcaseMode) {
                    returnToHub()
                    _uiState.update { it.copy(menuStep = MenuStep.LAN_LOBBY, cheatNotice = reason) }
                } else {
                    engine.clearLanRuntimeState()
                    _uiState.update { it.copy(cheatNotice = reason) }
                }
            }
        }
    )

    private val _networkTransportMode = MutableStateFlow(NetworkTransportMode.LOCAL_WIFI)
    private val _combinedLanState = MutableStateFlow(lanManager.state.value)
    val lanState: StateFlow<LanUiState> = _combinedLanState.asStateFlow()

    init {
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(
                _networkTransportMode,
                lanManager.state,
                onlineManager.state
            ) { mode, local, online ->
                if (mode == NetworkTransportMode.INTERNET_P2P) {
                    online.copy(
                        transportMode = NetworkTransportMode.INTERNET_P2P,
                        localIp = if (local.localIp.isBlank()) "INTERNET" else local.localIp
                    )
                } else {
                    local.copy(transportMode = NetworkTransportMode.LOCAL_WIFI)
                }
            }.collect { merged ->
                _combinedLanState.value = merged
            }
        }
    }

    val engine: CombatRoadEngine = CombatRoadEngine(
        audio = audio,
        onHudUpdate = { snap ->
            _hudSnapshot.value = snap
        },
        onTrackChanged = { spec, built ->
            if (!engine.showcaseMode) {
                rendererRef.get()?.requestTrackMeshesRebuild(spec, built)
            }
            _uiState.update { it.copy(builtTrack = built) }
        },
        onRecordResult = { p0Entry, bestLap, trackId, carName, medal, missionDone, missionSnap ->
            handleRaceCompleted(p0Entry, bestLap, trackId, carName, medal, missionDone, missionSnap)
        },
        haptics = haptics
    )

    init {
        // Guarantee a clean input/LAN/cache state on every launch without touching saved progress
        storage.cleanTempCache(application.applicationContext)
        engine.clearLanRuntimeState()
        engine.resetTouchInputsInPlace(resetAutoAccel = false)
        for (i in 0 until 4) {
            engine.touchStates[i].autoAccelerate = initialControlSettings.autoAccelerate
            engine.splitTouchButtons[i].autoAccelerate = initialControlSettings.autoAccelerate
        }
        // Stage 1: load only lightweight menu essentials — zero music and zero track mesh generation
        audio.applyAudioSettings(initialAudioSettings)
        haptics.vibrationEnabled = initialAudioSettings.vibrationEnabled
        haptics.vibrationStrength = initialAudioSettings.vibrationStrength
        audio.setMusicSuspended(true)
        rollRandomMenuShowcaseCar()
    }

    fun attachRenderer(renderer: CombatRoadRenderer) {
        rendererRef.set(renderer)
        renderer.graphicsSettings = _uiState.value.graphicsSettings
        renderer.onTrackMeshesReady = {
            pendingMeshesDeferred?.complete(Unit)
        }
        renderer.onFpsUpdated = { fps ->
            _currentFps.value = fps
        }
        renderer.onGlCapabilities = { maxSamples ->
            _uiState.update { st ->
                val adjustedAa = if (st.graphicsSettings.antiAliasing.msaaSamples > 0 &&
                    maxSamples in 0 until st.graphicsSettings.antiAliasing.msaaSamples
                ) {
                    if (maxSamples >= 2) AntiAliasingMode.MSAA_2X else AntiAliasingMode.FXAA
                } else {
                    st.graphicsSettings.antiAliasing
                }
                val nextGfx = st.graphicsSettings.copy(antiAliasing = adjustedAa)
                if (nextGfx != st.graphicsSettings) {
                    renderer.graphicsSettings = nextGfx
                    storage.saveGraphicsSettings(nextGfx)
                }
                st.copy(maxSupportedMsaa = maxSamples, graphicsSettings = nextGfx)
            }
        }
    }

    fun setGraphicsModalVisible(visible: Boolean) {
        _uiState.update { it.copy(showGraphicsModal = visible) }
    }

    fun selectGraphicsQuality(quality: GraphicsQuality) {
        _uiState.update { st ->
            val maxSamples = st.maxSupportedMsaa
            var nextAa = quality.defaultAa
            if (nextAa.msaaSamples > 0 && maxSamples > 0 && maxSamples < nextAa.msaaSamples) {
                nextAa = if (maxSamples >= 2) AntiAliasingMode.MSAA_2X else AntiAliasingMode.FXAA
            }
            val next = st.graphicsSettings.copy(quality = quality, antiAliasing = nextAa)
            rendererRef.get()?.graphicsSettings = next
            storage.saveGraphicsSettings(next)
            st.copy(graphicsSettings = next)
        }
    }

    fun selectAntiAliasing(mode: AntiAliasingMode) {
        _uiState.update { st ->
            val maxSamples = st.maxSupportedMsaa
            if (mode.msaaSamples > 0 && maxSamples > 0 && maxSamples < mode.msaaSamples) {
                return@update st
            }
            val next = st.graphicsSettings.copy(antiAliasing = mode)
            rendererRef.get()?.graphicsSettings = next
            storage.saveGraphicsSettings(next)
            st.copy(graphicsSettings = next)
        }
    }

    fun toggleShowFps() {
        _uiState.update { st ->
            val next = st.graphicsSettings.copy(showFps = !st.graphicsSettings.showFps)
            rendererRef.get()?.graphicsSettings = next
            storage.saveGraphicsSettings(next)
            st.copy(graphicsSettings = next)
        }
    }

    fun togglePortraitMode() {
        _uiState.update { st ->
            val next = st.graphicsSettings.copy(portraitMode = !st.graphicsSettings.portraitMode)
            rendererRef.get()?.graphicsSettings = next
            storage.saveGraphicsSettings(next)
            st.copy(graphicsSettings = next)
        }
    }

    fun onHostResume() {
        engine.setInBackground(false, pauseActiveRace = false)
        audio.resume()
    }

    fun onHostPause() {
        audio.pause()
        haptics.cancel()
        val pauseRace = _uiState.value.raceMode != RaceMode.LAN
        engine.setInBackground(true, pauseActiveRace = pauseRace)
    }

    fun selectedCarSpec(): CarSpec {
        val st = _uiState.value
        val base = Catalog.findCarById(st.selectedCarId)
        val palId = st.careerRecords.selectedPalettesByCar[base.id]
        return Catalog.applyCarColorPalette(base, palId)
    }

    fun selectedTrackSpec(): TrackSpec = Catalog.findTrackById(_uiState.value.selectedTrackId)

    private fun sanitizeUnlockedCarId(carId: String, records: CareerRecords): String =
        if (CareerEconomy.isCarUnlocked(carId, records)) carId else CareerEconomy.getStarterCarId()

    fun isCarUnlocked(carId: String): Boolean =
        CareerEconomy.isCarUnlocked(carId, _uiState.value.careerRecords)

    fun isCarRevealed(carId: String): Boolean =
        CareerEconomy.isCarRevealed(carId, _uiState.value.careerRecords)

    fun dismissRevealCars() {
        _uiState.update { it.copy(pendingRevealCars = emptyList()) }
    }

    fun setTitleMenuFocusIndex(index: Int) {
        val clamped = index.coerceIn(0, 2)
        if (_uiState.value.titleMenuFocusIndex != clamped) {
            _uiState.update { it.copy(titleMenuFocusIndex = clamped) }
        }
    }

    private fun activateTitleMenuIndex(index: Int) {
        when (index) {
            0 -> openQuickRaceRandomizer()
            1 -> openMode(RaceMode.CAREER)
            2 -> openMode(RaceMode.SPLIT)
        }
    }

    fun setMenuStep(step: MenuStep) {
        _uiState.update { st ->
            val safeCarId = if (step == MenuStep.TITLE) sanitizeUnlockedCarId(st.selectedCarId, st.careerRecords) else st.selectedCarId
            val safeCar = Catalog.findCarById(safeCarId)
            st.copy(
                menuStep = step,
                selectedCarId = safeCar.id,
                selectedCategory = safeCar.category,
                titleMenuFocusIndex = if (step == MenuStep.TITLE) 0 else st.titleMenuFocusIndex,
                carSelectFocusZone = CarSelectFocusZone.CAR,
                carUnlockFeedback = null
            )
        }
        if (step == MenuStep.SPLIT_CAR_SELECT) {
            syncShowcaseToSplitPlayers()
        } else if (step == MenuStep.TITLE) {
            rollRandomMenuShowcaseCar()
        } else if (step == MenuStep.QUICK_RANDOM) {
            val preview = _uiState.value.quickRacePreview
            if (preview != null) {
                engine.transitionShowcaseCar(preview.car, silhouette = false)
            } else {
                openQuickRaceRandomizer()
            }
        } else {
            syncShowcaseToSelectedCar()
            if (step == MenuStep.LAN_LOBBY && isInternetMode()) {
                onlineManager.refreshAvailability()
                onlineManager.startScanning()
            }
        }
    }

    fun completeLoading() {
        if (_uiState.value.menuStep == MenuStep.LOADING) {
            _uiState.update { it.copy(menuStep = MenuStep.TAP_TO_START) }
            showCurrentMenuShowcaseCar()
            audio.setMenuMusicTrack(_uiState.value.audioSettings.menuMusic, previewNow = true)
            audio.setMusicSuspended(false)
        }
    }

    fun enterMainMenuFromTap() {
        if (_uiState.value.menuStep == MenuStep.TAP_TO_START) {
            _uiState.update { st ->
                val safeCarId = sanitizeUnlockedCarId(st.selectedCarId, st.careerRecords)
                val safeCar = Catalog.findCarById(safeCarId)
                st.copy(
                    menuStep = MenuStep.TITLE,
                    titleMenuFocusIndex = 0,
                    selectedCarId = safeCar.id,
                    selectedCategory = safeCar.category
                )
            }
            showCurrentMenuShowcaseCar()
        }
    }

    fun unlockCodesMenu() {
        if (!_uiState.value.codesMenuUnlocked) {
            storage.saveCodesUnlocked(true)
            _uiState.update { it.copy(codesMenuUnlocked = true) }
        }
    }

    fun openMode(mode: RaceMode) {
        val cat = if (mode == RaceMode.STREET) CarCategoryId.BRAZUKA else _uiState.value.selectedCategory
        val trackId = when (mode) {
            RaceMode.STREET -> TournamentManager.STREET_TRACK_CATALOG_IDS.first()
            RaceMode.CAREER -> {
                val recs = _uiState.value.careerRecords
                val idx = CareerMissions.getCareerFrontierIndex(recs)
                CareerMissions.CAREER_TRACK_ORDER.getOrElse(idx) { "costa-do-sol" }
            }
            else -> _uiState.value.selectedTrackId
        }
        val track = Catalog.findTrackById(trackId)
        val recs = _uiState.value.careerRecords
        val curCar = Catalog.findCarById(_uiState.value.selectedCarId)
        val nextCar = when {
            mode == RaceMode.STREET && (curCar.category != CarCategoryId.BRAZUKA || !CareerEconomy.isCarUnlocked(curCar.id, recs)) -> {
                Catalog.getCarsByCategory(CarCategoryId.BRAZUKA)
                    .firstOrNull { CareerEconomy.isCarUnlocked(it.id, recs) }
                    ?: Catalog.findCarById(CareerEconomy.getStarterCarId())
            }
            mode != RaceMode.SPLIT && !CareerEconomy.isCarUnlocked(curCar.id, recs) ->
                Catalog.findCarById(CareerEconomy.getStarterCarId())
            else -> curCar
        }

        val nextStep = if (mode == RaceMode.SPLIT) MenuStep.SPLIT_SETUP else MenuStep.STEP_CAR
        val defaultTrackLaps = if (track.isPointToPoint) 1 else track.defaultLaps.coerceIn(3, 9)
        _uiState.update {
            it.copy(
                raceMode = mode,
                selectedCategory = nextCar.category,
                selectedCarId = nextCar.id,
                selectedTrackId = track.id,
                laps = defaultTrackLaps,
                tournamentState = if (mode == RaceMode.STREET || mode == RaceMode.TOURNAMENT) null else it.tournamentState,
                menuStep = nextStep,
                carSelectFocusZone = CarSelectFocusZone.CAR,
                carUnlockFeedback = null,
                trafficEnabled = mode == RaceMode.STREET,
                policeEnabled = mode == RaceMode.STREET
            )
        }
        syncShowcaseToSelectedCar()
    }

    fun selectCategory(cat: CarCategoryId) {
        val cars = Catalog.getCarsByCategory(cat)
        val firstCar = cars.firstOrNull() ?: return
        _uiState.update {
            it.copy(
                selectedCategory = cat,
                selectedCarId = firstCar.id,
                carSelectFocusZone = CarSelectFocusZone.CAR,
                carUnlockFeedback = null
            )
        }
        syncShowcaseToSelectedCar(animate = false)
    }

    fun selectCar(carId: String) {
        val car = Catalog.findCarById(carId)
        _uiState.update {
            it.copy(
                selectedCategory = car.category,
                selectedCarId = car.id,
                carSelectFocusZone = CarSelectFocusZone.CAR,
                carUnlockFeedback = null
            )
        }
        syncShowcaseToSelectedCar(animate = false)
    }

    fun selectCarPalette(carId: String, paletteId: String) {
        if (!CareerEconomy.isCarUnlocked(carId, _uiState.value.careerRecords)) return
        val nextRec = TournamentManager.updateSelectedCarPalette(_uiState.value.careerRecords, carId, paletteId)
        storage.save(nextRec)
        _uiState.update { it.copy(careerRecords = nextRec) }
        syncShowcaseToSelectedCar(animate = false)
    }

    fun applyCloudCareerRecords(merged: CareerRecords) {
        storage.save(merged)
        _uiState.update { it.copy(careerRecords = merged) }
        syncShowcaseToSelectedCar(animate = false)
    }

    fun selectTrack(trackId: String) {
        val spec = Catalog.findTrackById(trackId)
        val built = TrackMath.buildTrackData(
            spec.controlPoints,
            spec.roadWidth,
            320,
            BuildTrackOptions(
                viaductZones = spec.viaductZones,
                tunnelZones = spec.tunnelZones,
                loopZones = spec.loopZones,
                seedKey = spec.id,
                isPointToPoint = spec.isPointToPoint
            )
        )
        var nextRecords = _uiState.value.careerRecords
        val lapsForTrack = if (_uiState.value.raceMode == RaceMode.CAREER) {
            CareerMissions.getCareerStageLaps(spec.id)
        } else spec.defaultLaps

        if (_uiState.value.raceMode == RaceMode.CAREER) {
            nextRecords = CareerMissions.ensureCareerTrackMission(
                nextRecords, spec.id, built.totalLength.toInt(), lapsForTrack
            )
            storage.save(nextRecords)
        }
        _uiState.update { st ->
            val syncedCup = if (st.raceMode == RaceMode.STREET && st.tournamentState != null) {
                val idx = st.tournamentState.trackIds.indexOf(spec.id)
                if (idx >= 0) st.tournamentState.copy(stageIndex = idx, completed = false)
                else st.tournamentState
            } else st.tournamentState
            st.copy(
                selectedTrackId = spec.id,
                laps = if (spec.isPointToPoint) 1 else lapsForTrack,
                builtTrack = built,
                careerRecords = nextRecords,
                tournamentState = syncedCup
            )
        }
    }

    fun setLaps(laps: Int) {
        _uiState.update { it.copy(laps = laps.coerceIn(3, 9)) }
    }

    fun setDifficulty(diff: DifficultyLevel) {
        _uiState.update { it.copy(difficulty = diff) }
    }

    fun setWeather(weather: WeatherType?) {
        _uiState.update { it.copy(selectedWeather = weather) }
    }

    fun toggleTraffic() {
        _uiState.update { it.copy(trafficEnabled = !it.trafficEnabled) }
    }

    fun togglePolice() {
        _uiState.update { it.copy(policeEnabled = !it.policeEnabled) }
    }

    fun toggleAnimals() {
        _uiState.update { it.copy(animalsEnabled = !it.animalsEnabled) }
    }

    fun updateSplitConfig(config: SplitScreenConfig) {
        val trackChanged = config.trackId != _uiState.value.splitConfig.trackId
        _uiState.update { it.copy(splitConfig = config) }
        if (trackChanged) {
            selectTrack(config.trackId)
        }
        if (_uiState.value.menuStep == MenuStep.SPLIT_CAR_SELECT) {
            syncShowcaseToSplitPlayers()
        }
    }

    fun cycleTouchMode() {
        _uiState.update { st ->
            val next = st.touchMode.next()
            val nextCtrl = st.controlSettings.copy(touchMode = next)
            storage.saveControlSettings(nextCtrl)
            st.copy(touchMode = next, controlSettings = nextCtrl)
        }
    }

    fun selectTouchMode(mode: TouchControlMode) {
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(touchMode = mode)
            storage.saveControlSettings(nextCtrl)
            st.copy(touchMode = mode, controlSettings = nextCtrl)
        }
    }

    fun toggleAutoAccelerate() {
        _uiState.update { st ->
            val next = !st.autoAccelerate
            userManuallyOverrodeAutoAccel[0] = true
            for (i in 0 until 4) {
                engine.touchStates[i].autoAccelerate = next
                engine.splitTouchButtons[i].autoAccelerate = next
            }
            val nextCtrl = st.controlSettings.copy(autoAccelerate = next)
            storage.saveControlSettings(nextCtrl)
            st.copy(autoAccelerate = next, controlSettings = nextCtrl)
        }
    }

    fun toggleRearview() {
        _uiState.update { st ->
            val next = !st.rearviewEnabled
            val nextCtrl = st.controlSettings.copy(rearviewEnabled = next)
            storage.saveControlSettings(nextCtrl)
            st.copy(rearviewEnabled = next, controlSettings = nextCtrl)
        }
    }

    fun setTiltSensitivity(sensitivity: Float) {
        val clamped = sensitivity.coerceIn(0.5f, 2.2f)
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(tiltSensitivity = clamped)
            storage.saveControlSettings(nextCtrl)
            st.copy(controlSettings = nextCtrl)
        }
    }

    fun setTiltDeadzone(deadzone: Float) {
        val clamped = deadzone.coerceIn(0f, 0.18f)
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(tiltDeadzone = clamped)
            storage.saveControlSettings(nextCtrl)
            st.copy(controlSettings = nextCtrl)
        }
    }

    fun toggleTiltInvert() {
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(tiltInvert = !st.controlSettings.tiltInvert)
            storage.saveControlSettings(nextCtrl)
            st.copy(controlSettings = nextCtrl)
        }
    }

    fun selectTiltLayout(layout: ControlsSideLayout) {
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(tiltLayout = layout)
            storage.saveControlSettings(nextCtrl)
            st.copy(controlSettings = nextCtrl)
        }
    }

    fun toggleShowPowerUpControls() {
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(showPowerUpControls = !st.controlSettings.showPowerUpControls)
            storage.saveControlSettings(nextCtrl)
            st.copy(controlSettings = nextCtrl)
        }
    }

    fun toggleShowBrakeControl() {
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(showBrakeControl = !st.controlSettings.showBrakeControl)
            storage.saveControlSettings(nextCtrl)
            st.copy(controlSettings = nextCtrl)
        }
    }

    fun toggleShowDriftControl() {
        _uiState.update { st ->
            val nextCtrl = st.controlSettings.copy(showDriftControl = !st.controlSettings.showDriftControl)
            storage.saveControlSettings(nextCtrl)
            st.copy(controlSettings = nextCtrl)
        }
    }

    fun toggleVibration() {
        _uiState.update { st ->
            val next = !st.audioSettings.vibrationEnabled
            val nextAudio = st.audioSettings.copy(vibrationEnabled = next)
            haptics.vibrationEnabled = next
            if (!next) haptics.cancel() else haptics.previewHapticPulse(nextAudio.vibrationStrength)
            storage.saveAudioSettings(nextAudio)
            st.copy(audioSettings = nextAudio)
        }
    }

    fun setVibrationStrength(strength: Float) {
        val clamped = strength.coerceIn(0f, 1.0f)
        haptics.vibrationStrength = clamped
        val autoEnable = clamped > 0.01f
        _uiState.update { st ->
            val nextEnabled = if (autoEnable) true else st.audioSettings.vibrationEnabled
            haptics.vibrationEnabled = nextEnabled
            val nextAudio = st.audioSettings.copy(
                vibrationStrength = clamped,
                vibrationEnabled = nextEnabled
            )
            storage.saveAudioSettings(nextAudio)
            st.copy(audioSettings = nextAudio)
        }
    }

    fun previewVibration() {
        haptics.previewHapticPulse(_uiState.value.audioSettings.vibrationStrength)
    }

    fun clearDataKeepingProgress(): String {
        lanSyncJob?.cancel()
        lanSyncJob = null
        raceLoadJob?.cancel()
        pendingMeshesDeferred?.cancel()
        pendingMeshesDeferred = null
        lanManager.abandonReconnect()
        hardwareKeys.clear()
        haptics.cancel()
        engine.cheatInfiniteNitro = false
        engine.cheatGodMode = false
        engine.cheatOneHitKo = false
        engine.cheatUnlockAll = false
        engine.clearLanRuntimeState()
        engine.resetTouchInputsInPlace(resetAutoAccel = true)

        val preservedRecords = storage.clearSettingsAndCacheKeepProgress(getApplication())
        val defaultAudio = AudioSettings()
        val defaultControl = ControlSettings()
        val defaultGfx = storage.loadGraphicsSettings(getApplication())
        audio.applyAudioSettings(defaultAudio)
        haptics.vibrationEnabled = defaultAudio.vibrationEnabled
        haptics.vibrationStrength = defaultAudio.vibrationStrength
        audio.setMuted(false)
        audio.setMusicMuted(false)
        audio.setMenuMusicTrack(defaultAudio.menuMusic, previewNow = true)
        audio.setMusicSuspended(false)
        rendererRef.get()?.graphicsSettings = defaultGfx

        val notice = "Cache e configurações limpos! Seu progresso foi mantido."
        _uiState.update {
            it.copy(
                careerRecords = preservedRecords,
                graphicsSettings = defaultGfx,
                audioSettings = defaultAudio,
                controlSettings = defaultControl,
                touchMode = TouchControlMode.TOUCH,
                autoAccelerate = true,
                rearviewEnabled = true,
                muted = false,
                musicMuted = false,
                musicVolume = defaultAudio.musicVolume,
                sfxVolume = defaultAudio.sfxVolume,
                codesMenuUnlocked = preservedRecords.cheatPassPurchased,
                cheatNotice = notice
            )
        }
        syncShowcaseToSelectedCar()
        return notice
    }

    fun toggleMute() {
        _uiState.update { st ->
            val next = !st.muted
            val nextAudio = st.audioSettings.copy(sfxMuted = next)
            audio.setMuted(next)
            storage.saveAudioSettings(nextAudio)
            st.copy(muted = next, audioSettings = nextAudio)
        }
    }

    fun toggleMusicMute() {
        _uiState.update { st ->
            val next = !st.musicMuted
            val nextAudio = st.audioSettings.copy(musicMuted = next)
            audio.setMusicMuted(next)
            storage.saveAudioSettings(nextAudio)
            st.copy(musicMuted = next, audioSettings = nextAudio)
        }
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1.2f)
        audio.setMusicVolume(clamped)
        if (clamped > 0.01f && _uiState.value.musicMuted) {
            audio.setMusicMuted(false)
        }
        _uiState.update { st ->
            val nextMuted = if (clamped > 0.01f) false else st.musicMuted
            val nextAudio = st.audioSettings.copy(musicVolume = clamped, musicMuted = nextMuted)
            storage.saveAudioSettings(nextAudio)
            st.copy(musicVolume = clamped, musicMuted = nextMuted, audioSettings = nextAudio)
        }
    }

    fun setSfxVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1.2f)
        audio.setSfxVolume(clamped)
        if (clamped > 0.01f && _uiState.value.muted) {
            audio.setMuted(false)
        }
        _uiState.update { st ->
            val nextMuted = if (clamped > 0.01f) false else st.muted
            val nextAudio = st.audioSettings.copy(sfxVolume = clamped, sfxMuted = nextMuted)
            storage.saveAudioSettings(nextAudio)
            st.copy(sfxVolume = clamped, muted = nextMuted, audioSettings = nextAudio)
        }
    }

    fun selectMenuMusic(track: MenuMusicTrack) {
        _uiState.update { st ->
            val unmute = track != MenuMusicTrack.OFF && st.musicMuted
            val nextAudio = st.audioSettings.copy(
                menuMusic = track,
                musicMuted = if (unmute) false else st.musicMuted
            )
            if (unmute) audio.setMusicMuted(false)
            audio.setMenuMusicTrack(track, previewNow = true)
            audio.setMusicSuspended(false)
            storage.saveAudioSettings(nextAudio)
            st.copy(audioSettings = nextAudio, musicMuted = nextAudio.musicMuted)
        }
    }

    fun selectPowerUpSfxPack(pack: PowerUpSfxPack) {
        _uiState.update { st ->
            val nextAudio = st.audioSettings.copy(powerUpSfxPack = pack)
            audio.setPowerUpSfxPack(pack)
            storage.saveAudioSettings(nextAudio)
            st.copy(audioSettings = nextAudio)
        }
        if (pack != PowerUpSfxPack.OFF) {
            audio.previewPowerUpSfx(PowerUpType.NITRO)
        }
    }

    fun selectCollisionSfxPack(pack: CollisionSfxPack) {
        _uiState.update { st ->
            val nextAudio = st.audioSettings.copy(collisionSfxPack = pack)
            audio.setCollisionSfxPack(pack)
            storage.saveAudioSettings(nextAudio)
            st.copy(audioSettings = nextAudio)
        }
        if (pack != CollisionSfxPack.OFF) {
            audio.previewCollisionSfx("light")
        }
    }

    fun previewPowerUpSfx(type: PowerUpType) {
        audio.previewPowerUpSfx(type)
    }

    fun previewCollisionSfx(kind: String) {
        audio.previewCollisionSfx(kind)
    }

    fun unlockCarWithPoints(carId: String): String? {
        val cost = CareerEconomy.getUnlockCost(carId)
        val st = _uiState.value
        val recs = st.careerRecords
        if (CareerEconomy.isCarUnlocked(carId, recs)) return "Carro já liberado!"
        if (recs.careerPoints < cost.pointsCost) {
            return "Pontos insuficientes (${recs.careerPoints}/${cost.pointsCost} pts)."
        }
        val next = recs.copy(
            careerPoints = (recs.careerPoints - cost.pointsCost).coerceAtLeast(0),
            unlockedCarIds = recs.unlockedCarIds + carId
        )
        storage.save(next)
        _uiState.update { it.copy(careerRecords = next) }
        syncShowcaseToSelectedCar(animate = false)
        audio.playFinishCelebration(1)
        return "Carro liberado com ${cost.pointsCost} pts!"
    }

    fun unlockCarWithCash(carId: String): String? {
        val cost = CareerEconomy.getUnlockCost(carId)
        val st = _uiState.value
        val recs = st.careerRecords
        if (CareerEconomy.isCarUnlocked(carId, recs)) return "Carro já liberado!"
        if (recs.cashBalance < cost.cashCost) {
            return "Cash insuficiente (${recs.cashBalance}/${cost.cashCost} Cash). Visite a Loja no Menu Principal!"
        }
        val next = recs.copy(
            cashBalance = (recs.cashBalance - cost.cashCost).coerceAtLeast(0),
            unlockedCarIds = recs.unlockedCarIds + carId
        )
        storage.save(next)
        _uiState.update { it.copy(careerRecords = next) }
        syncShowcaseToSelectedCar(animate = false)
        audio.playFinishCelebration(1)
        return "Carro liberado com ${cost.cashCost} Cash!"
    }

    fun buyCarBundleWithCash(bundle: StoreCarBundle): Pair<Boolean, String> {
        val recs = _uiState.value.careerRecords
        if (recs.purchasedBundleIds.contains(bundle.id)) {
            return false to "Pacote já adquirido."
        }
        if (recs.cashBalance < bundle.cashCost) {
            return false to "Cash insuficiente (${recs.cashBalance}/${bundle.cashCost} Cash)."
        }
        val next = recs.copy(
            cashBalance = (recs.cashBalance - bundle.cashCost).coerceAtLeast(0),
            unlockedCarIds = recs.unlockedCarIds + bundle.carIds,
            purchasedBundleIds = recs.purchasedBundleIds + bundle.id
        )
        storage.save(next)
        _uiState.update { it.copy(careerRecords = next) }
        audio.playFinishCelebration(1)
        return true to "${bundle.title} desbloqueado!"
    }

    /**
     * Records verified Cash purchased through real billing/store flow and evaluates
     * the corresponding achievement rewards.
     */
    fun recordCashPurchasedForAchievements(addedCash: Int) {
        if (addedCash <= 0) return
        val recs = _uiState.value.careerRecords
        val achResult = AchievementsManager.evaluateCashPurchaseAchievements(recs, addedCash)
        val nextRecords = achResult.nextRecords
        storage.save(nextRecords)
        val achNotice = if (achResult.newlyUnlocked.isNotEmpty()) {
            audio.playFinishCelebration(1)
            achResult.newlyUnlocked.joinToString(" | ") { spec ->
                "Conquista: ${spec.title} (${AchievementsManager.formatRewardSummary(spec)})"
            }
        } else null
        _uiState.update {
            it.copy(
                careerRecords = nextRecords,
                cheatNotice = achNotice ?: it.cheatNotice
            )
        }
    }

    fun buyPointPackWithCash(pack: StorePointPack): Pair<Boolean, String> {
        val recs = _uiState.value.careerRecords
        if (recs.cashBalance < pack.cashCost) {
            return false to "Cash insuficiente (${recs.cashBalance}/${pack.cashCost} Cash)."
        }
        val next = recs.copy(
            cashBalance = (recs.cashBalance - pack.cashCost).coerceAtLeast(0),
            careerPoints = recs.careerPoints + pack.pointsAmount
        )
        storage.save(next)
        _uiState.update { it.copy(careerRecords = next) }
        audio.playPickup()
        return true to "+${pack.pointsAmount} Pontos adicionados!"
    }

    fun buyCheatPassWithCash(): Pair<Boolean, String> {
        val recs = _uiState.value.careerRecords
        if (recs.cheatPassPurchased) return false to "Passe de Códigos já está ativo!"
        if (recs.cashBalance < CareerEconomy.CHEAT_PASS_CASH_COST) {
            return false to "Cash insuficiente (${recs.cashBalance}/${CareerEconomy.CHEAT_PASS_CASH_COST} Cash)."
        }
        val next = recs.copy(
            cashBalance = (recs.cashBalance - CareerEconomy.CHEAT_PASS_CASH_COST).coerceAtLeast(0),
            cheatPassPurchased = true
        )
        storage.save(next)
        storage.saveCodesUnlocked(true)
        _uiState.update { it.copy(careerRecords = next, codesMenuUnlocked = true) }
        audio.playFinishCelebration(1)
        return true to "Passe de Códigos Secretos ativado permanentemente!"
    }

    fun applyCheatCode(rawCode: String): Boolean {
        if (!_uiState.value.careerRecords.cheatPassPurchased) {
            _uiState.update {
                it.copy(cheatNotice = "Ative o Passe de Códigos Secretos na Loja do Menu Principal para usar códigos.")
            }
            return false
        }
        val cheat = CheatManager.matchExact(rawCode) ?: return false
        activateCheat(cheat)
        return true
    }

    private fun activateCheat(cheat: CheatCodeId) {
        val prev = _uiState.value.careerRecords
        if (!prev.cheatPassPurchased) {
            _uiState.update {
                it.copy(cheatNotice = "Passe de Códigos necessário! Adquira na Loja do Menu Principal.")
            }
            return
        }
        val next = prev.copy(unlockedCheats = prev.unlockedCheats + cheat.code)
        storage.save(next)
        when (cheat) {
            CheatCodeId.TURBO_ALL -> engine.cheatUnlockAll = true
            CheatCodeId.GOD_ARMOR -> engine.cheatGodMode = true
            CheatCodeId.INSTANT_NITRO -> engine.cheatInfiniteNitro = true
            CheatCodeId.COP_MAGNET -> _uiState.update { it.copy(policeEnabled = true) }
            CheatCodeId.SNOW_STORM -> engine.cheatOneHitKo = true
        }
        _uiState.update {
            it.copy(
                careerRecords = next,
                cheatNotice = "${cheat.title}: ${cheat.description}"
            )
        }
    }

    fun dismissCheatNotice() {
        _uiState.update { it.copy(cheatNotice = null) }
    }

    /** Secret hardware volume button cheat (-+--+-++): grants points and cash without requiring Cheat Pass. */
    fun grantSecretCurrencyCheat(): String {
        val prev = _uiState.value.careerRecords
        val next = prev.copy(
            careerPoints = prev.careerPoints + CheatManager.SECRET_POINTS_REWARD,
            cashBalance = prev.cashBalance + CheatManager.SECRET_CASH_REWARD
        )
        storage.save(next)
        audio.playFinishCelebration(1)
        val msg = "TRAPAÇA ATIVADA! +${CheatManager.SECRET_POINTS_REWARD} PTS e +${CheatManager.SECRET_CASH_REWARD} CASH!"
        _uiState.update {
            it.copy(
                careerRecords = next,
                cheatNotice = msg
            )
        }
        return msg
    }

    fun startQuickRace() {
        // 100% random Quick Race: random class, random car (+ random paint), and random track (circuit or street)
        val availableCategories = CarCategoryId.entries.filter { cat ->
            Catalog.getCarsByCategory(cat).isNotEmpty()
        }
        val pickedCategory = availableCategories.randomOrNull() ?: CarCategoryId.BRAZUKA
        val categoryCars = Catalog.getCarsByCategory(pickedCategory).ifEmpty { Catalog.CARS_CATALOG }
        val rawCar = categoryCars.random()
        val randomPaletteId = Catalog.getCarColorPalettes(rawCar).randomOrNull()?.id
        val pickedCar = Catalog.applyCarColorPalette(rawCar, randomPaletteId)
        val randomTrack = Catalog.TRACKS_CATALOG.random()
        val randomWeather = WeatherType.entries.random()
        // Weighted toward 4 laps, strictly 3..9 laps for circuits
        val randomLaps = if (randomTrack.isPointToPoint) 1 else listOf(3, 4, 4, 4, 4, 5, 6, 7, 8, 9).random()
        val randomDiff = DifficultyLevel.entries.random()
        val randomTraffic = kotlin.random.Random.nextBoolean()
        val randomPolice = kotlin.random.Random.nextFloat() < 0.45f
        val randomAnimals = if (randomTrack.theme == TrackTheme.FARM || randomTrack.theme == TrackTheme.FOREST) {
            kotlin.random.Random.nextFloat() < 0.7f
        } else {
            kotlin.random.Random.nextFloat() < 0.25f
        }

        _uiState.update {
            it.copy(
                raceMode = RaceMode.QUICK,
                selectedCategory = pickedCategory,
                selectedCarId = pickedCar.id,
                selectedTrackId = randomTrack.id,
                laps = randomLaps,
                difficulty = randomDiff,
                selectedWeather = randomWeather,
                trafficEnabled = randomTraffic,
                policeEnabled = randomPolice,
                animalsEnabled = randomAnimals,
                lastEarnedCareerPoints = 0,
                newlyUnlockedCarNames = emptyList(),
                pendingRevealCars = emptyList(),
                lastBonusBreakdown = null,
                lastCareerStageResult = null,
                tournamentState = null
            )
        }
        launchEngineRace(
            mode = RaceMode.QUICK,
            car = pickedCar,
            trackId = randomTrack.id,
            laps = randomLaps,
            weather = randomWeather,
            diff = randomDiff,
            traffic = randomTraffic,
            police = randomPolice,
            animals = randomAnimals,
            powerUpsOn = true,
            allowedPups = PowerUpType.ALL_STANDARD,
            missionSpec = null,
            splitCfg = null
        )
    }

    private fun buildRandomQuickRacePreview(excludeCarId: String? = null): QuickRacePreview {
        val pool = Catalog.CARS_CATALOG.filter { it.id != excludeCarId }.ifEmpty { Catalog.CARS_CATALOG }
        val rawCar = pool.random()
        val randomPaletteId = Catalog.getCarColorPalettes(rawCar).randomOrNull()?.id
        val pickedCar = Catalog.applyCarColorPalette(rawCar, randomPaletteId)
        val randomTrack = Catalog.TRACKS_CATALOG.random()
        val randomWeather = WeatherType.entries.random()
        val randomLaps = if (randomTrack.isPointToPoint) 1 else listOf(3, 4, 4, 4, 5, 6, 7, 8, 9).random()
        val randomDiff = DifficultyLevel.entries.random()
        val modeRoll = kotlin.random.Random.nextInt(4)
        val (modeTitle, modeSubtitle, traffic, police) = when (modeRoll) {
            0 -> QuadMode("RACHA URBANO", "Trânsito intenso e disputas fechadas", true, false)
            1 -> QuadMode("CAÇADA POLICIAL", "Viaturas na cola e alta adrenalina", true, true)
            2 -> QuadMode("CIRCUITO TURBO", "Pista limpa focada em velocidade", false, false)
            else -> QuadMode("CORRIDA RÁPIDA", "Batalha total com power-ups", kotlin.random.Random.nextBoolean(), kotlin.random.Random.nextFloat() < 0.4f)
        }
        val animals = if (randomTrack.theme == TrackTheme.FARM || randomTrack.theme == TrackTheme.FOREST) {
            kotlin.random.Random.nextFloat() < 0.7f
        } else {
            kotlin.random.Random.nextFloat() < 0.2f
        }
        return QuickRacePreview(
            car = pickedCar,
            paletteId = randomPaletteId,
            track = randomTrack,
            laps = randomLaps,
            weather = randomWeather,
            difficulty = randomDiff,
            modeTitle = modeTitle,
            modeSubtitle = modeSubtitle,
            trafficEnabled = traffic,
            policeEnabled = police,
            animalsEnabled = animals
        )
    }

    private data class QuadMode(
        val title: String,
        val subtitle: String,
        val traffic: Boolean,
        val police: Boolean
    )

    fun openQuickRaceRandomizer() {
        val currentShowcaseId = _uiState.value.menuShowcaseCar?.id
        val preview = buildRandomQuickRacePreview(excludeCarId = currentShowcaseId)
        _uiState.update {
            it.copy(
                quickRacePreview = preview,
                menuStep = MenuStep.QUICK_RANDOM,
                raceMode = RaceMode.QUICK,
                selectedCategory = preview.car.category,
                selectedCarId = preview.car.id,
                selectedTrackId = preview.track.id,
                laps = preview.laps,
                difficulty = preview.difficulty,
                selectedWeather = preview.weather,
                trafficEnabled = preview.trafficEnabled,
                policeEnabled = preview.policeEnabled,
                animalsEnabled = preview.animalsEnabled
            )
        }
        audio.playQuickRaceRoll()
        engine.transitionShowcaseCar(preview.car, silhouette = false)
    }

    fun rerollQuickRace() {
        val currentCarId = _uiState.value.quickRacePreview?.car?.id
        val preview = buildRandomQuickRacePreview(excludeCarId = currentCarId)
        _uiState.update {
            it.copy(
                quickRacePreview = preview,
                selectedCategory = preview.car.category,
                selectedCarId = preview.car.id,
                selectedTrackId = preview.track.id,
                laps = preview.laps,
                difficulty = preview.difficulty,
                selectedWeather = preview.weather,
                trafficEnabled = preview.trafficEnabled,
                policeEnabled = preview.policeEnabled,
                animalsEnabled = preview.animalsEnabled
            )
        }
        audio.playQuickRaceRoll()
        engine.transitionShowcaseCar(preview.car, silhouette = false)
    }

    fun confirmStartQuickRace() {
        val preview = _uiState.value.quickRacePreview ?: return startQuickRace()
        _uiState.update {
            it.copy(
                raceMode = RaceMode.QUICK,
                selectedCategory = preview.car.category,
                selectedCarId = preview.car.id,
                selectedTrackId = preview.track.id,
                laps = preview.laps,
                difficulty = preview.difficulty,
                selectedWeather = preview.weather,
                trafficEnabled = preview.trafficEnabled,
                policeEnabled = preview.policeEnabled,
                animalsEnabled = preview.animalsEnabled,
                lastEarnedCareerPoints = 0,
                newlyUnlockedCarNames = emptyList(),
                pendingRevealCars = emptyList(),
                lastBonusBreakdown = null,
                lastCareerStageResult = null,
                tournamentState = null
            )
        }
        launchEngineRace(
            mode = RaceMode.QUICK,
            car = preview.car,
            trackId = preview.track.id,
            laps = preview.laps,
            weather = preview.weather,
            diff = preview.difficulty,
            traffic = preview.trafficEnabled,
            police = preview.policeEnabled,
            animals = preview.animalsEnabled,
            powerUpsOn = true,
            allowedPups = PowerUpType.ALL_STANDARD,
            missionSpec = null,
            splitCfg = null
        )
    }

    fun startConfiguredRace() {
        val st = _uiState.value
        val safeCarId = if (st.raceMode == RaceMode.SPLIT) st.selectedCarId else sanitizeUnlockedCarId(st.selectedCarId, st.careerRecords)
        val rawCar = Catalog.findCarById(safeCarId)
        val car = Catalog.applyCarColorPalette(rawCar, st.careerRecords.selectedPalettesByCar[rawCar.id])
        when (st.raceMode) {
            RaceMode.TOURNAMENT -> {
                val cup = TournamentManager.createTournamentState(car, st.difficulty, st.laps.coerceIn(3, 9))
                val firstTrackId = cup.trackIds.firstOrNull() ?: st.selectedTrackId
                val track = Catalog.findTrackById(firstTrackId)
                _uiState.update {
                    it.copy(
                        tournamentState = cup,
                        selectedTrackId = track.id,
                        lastEarnedCareerPoints = 0,
                        newlyUnlockedCarNames = emptyList(),
                        pendingRevealCars = emptyList(),
                        lastBonusBreakdown = null,
                        lastCareerStageResult = null
                    )
                }
                launchEngineRace(
                    mode = RaceMode.TOURNAMENT,
                    car = car,
                    trackId = track.id,
                    laps = if (track.isPointToPoint) 1 else cup.lapsPerStage,
                    weather = st.selectedWeather,
                    diff = st.difficulty,
                    traffic = false,
                    police = false,
                    animals = st.animalsEnabled,
                    powerUpsOn = true,
                    allowedPups = PowerUpType.ALL_STANDARD,
                    missionSpec = null,
                    splitCfg = null
                )
            }
            RaceMode.STREET -> {
                // Always honor the exact track chosen by the player (including repeating any track!)
                val chosenTrackId = st.selectedTrackId
                val existingCup = st.tournamentState?.takeIf { !it.completed && it.category == CarCategoryId.BRAZUKA }
                val baseCup = existingCup ?: TournamentManager.createStreetCupTournamentState(car, st.difficulty)
                val chosenIdx = baseCup.trackIds.indexOf(chosenTrackId).takeIf { it >= 0 }
                val cup = if (chosenIdx != null) baseCup.copy(stageIndex = chosenIdx, completed = false) else baseCup
                _uiState.update {
                    it.copy(
                        tournamentState = cup,
                        selectedTrackId = chosenTrackId,
                        lastEarnedCareerPoints = 0,
                        newlyUnlockedCarNames = emptyList(),
                        pendingRevealCars = emptyList(),
                        lastBonusBreakdown = null,
                        lastCareerStageResult = null
                    )
                }
                launchEngineRace(
                    mode = RaceMode.STREET,
                    car = car,
                    trackId = chosenTrackId,
                    laps = 1,
                    weather = st.selectedWeather,
                    diff = st.difficulty,
                    traffic = true,
                    police = true,
                    animals = false,
                    powerUpsOn = true,
                    allowedPups = PowerUpType.ALL_STANDARD,
                    missionSpec = null,
                    splitCfg = null
                )
            }
            RaceMode.CAREER -> {
                val track = selectedTrackSpec()
                val stageLaps = CareerMissions.getCareerStageLaps(track.id)
                val built = TrackMath.buildTrackData(track.controlPoints, track.roadWidth, 240)
                val nextRecords = CareerMissions.ensureCareerTrackMission(
                    st.careerRecords, track.id, built.totalLength.toInt(), stageLaps
                )
                storage.save(nextRecords)
                val activeMission = CareerMissions.getActiveCareerMissionForTrack(nextRecords, track.id)
                _uiState.update {
                    it.copy(
                        careerRecords = nextRecords,
                        tournamentState = null,
                        lastEarnedCareerPoints = 0,
                        newlyUnlockedCarNames = emptyList(),
                        pendingRevealCars = emptyList(),
                        lastBonusBreakdown = null,
                        lastCareerStageResult = null
                    )
                }
                launchEngineRace(
                    mode = RaceMode.CAREER,
                    car = car,
                    trackId = track.id,
                    laps = if (track.isPointToPoint) 1 else stageLaps,
                    weather = st.selectedWeather,
                    diff = st.difficulty,
                    traffic = false,
                    police = false,
                    animals = st.animalsEnabled,
                    powerUpsOn = true,
                    allowedPups = PowerUpType.ALL_STANDARD,
                    missionSpec = activeMission,
                    splitCfg = null
                )
            }
            RaceMode.SPLIT -> startSplitScreenRace()
            RaceMode.LAN -> startLanRace()
            RaceMode.QUICK -> {
                val track = selectedTrackSpec()
                _uiState.update {
                    it.copy(
                        tournamentState = null,
                        lastEarnedCareerPoints = 0,
                        newlyUnlockedCarNames = emptyList(),
                        pendingRevealCars = emptyList(),
                        lastBonusBreakdown = null,
                        lastCareerStageResult = null
                    )
                }
                launchEngineRace(
                    mode = RaceMode.QUICK,
                    car = car,
                    trackId = track.id,
                    laps = if (track.isPointToPoint) 1 else st.laps,
                    weather = st.selectedWeather,
                    diff = st.difficulty,
                    traffic = st.trafficEnabled,
                    police = st.policeEnabled,
                    animals = st.animalsEnabled,
                    powerUpsOn = true,
                    allowedPups = PowerUpType.ALL_STANDARD,
                    missionSpec = null,
                    splitCfg = null
                )
            }
        }
    }

    fun startSplitScreenRace() {
        val st = _uiState.value
        val cfg = st.splitConfig
        val firstPlayerCar = Catalog.findCarById(cfg.players.first().carId)
        val track = Catalog.findTrackById(cfg.trackId)
        _uiState.update {
            it.copy(
                raceMode = RaceMode.SPLIT,
                selectedTrackId = track.id,
                tournamentState = null,
                lastEarnedCareerPoints = 0,
                newlyUnlockedCarNames = emptyList(),
                pendingRevealCars = emptyList(),
                lastBonusBreakdown = null,
                lastCareerStageResult = null
            )
        }
        launchEngineRace(
            mode = RaceMode.SPLIT,
            car = firstPlayerCar,
            trackId = cfg.trackId,
            laps = if (track.isPointToPoint) 1 else cfg.laps,
            weather = cfg.weather,
            diff = cfg.difficulty,
            traffic = cfg.trafficEnabled,
            police = cfg.policeEnabled,
            animals = cfg.withAnimals,
            powerUpsOn = cfg.powerUpsEnabled,
            allowedPups = cfg.allowedPowerUps,
            missionSpec = null,
            splitCfg = cfg
        )
    }

    fun startNextTournamentStage() {
        val st = _uiState.value
        val cup = st.tournamentState ?: return
        if (cup.completed) {
            startConfiguredRace()
            return
        }
        val trackId = cup.trackIds.getOrElse(cup.stageIndex) { st.selectedTrackId }
        val track = Catalog.findTrackById(trackId)
        val car = selectedCarSpec()
        _uiState.update { it.copy(selectedTrackId = track.id) }
        launchEngineRace(
            mode = st.raceMode,
            car = car,
            trackId = track.id,
            laps = if (track.isPointToPoint) 1 else cup.lapsPerStage,
            weather = st.selectedWeather,
            diff = st.difficulty,
            traffic = st.raceMode == RaceMode.STREET,
            police = st.raceMode == RaceMode.STREET,
            animals = st.animalsEnabled,
            powerUpsOn = true,
            allowedPups = PowerUpType.ALL_STANDARD,
            missionSpec = null,
            splitCfg = null
        )
    }

    fun startNextCareerStage() {
        val nextTrack = CareerMissions.getNextCareerTrack(_uiState.value.selectedTrackId) ?: return
        raceLoadJob?.cancel()
        pendingMeshesDeferred?.cancel()
        pendingMeshesDeferred = null
        engine.releaseRaceEntities()
        rendererRef.get()?.requestReleaseRaceAssets()
        val stageLaps = CareerMissions.getCareerStageLaps(nextTrack.id)
        val recs = _uiState.value.careerRecords
        val curCar = Catalog.findCarById(_uiState.value.selectedCarId)
        val safeCar = if (CareerEconomy.isCarUnlocked(curCar.id, recs)) curCar
        else Catalog.findCarById(CareerEconomy.getStarterCarId())
        val built = TrackMath.buildTrackData(
            nextTrack.controlPoints,
            nextTrack.roadWidth,
            320,
            BuildTrackOptions(
                viaductZones = nextTrack.viaductZones,
                tunnelZones = nextTrack.tunnelZones,
                loopZones = nextTrack.loopZones,
                seedKey = nextTrack.id,
                isPointToPoint = nextTrack.isPointToPoint
            )
        )
        _uiState.update {
            it.copy(
                raceMode = RaceMode.CAREER,
                selectedTrackId = nextTrack.id,
                selectedCarId = safeCar.id,
                selectedCategory = safeCar.category,
                laps = if (nextTrack.isPointToPoint) 1 else stageLaps,
                builtTrack = built,
                pendingRevealCars = emptyList(),
                lastBonusBreakdown = null,
                menuStep = MenuStep.STEP_CAR,
                raceLoadingProgress = 0f
            )
        }
        syncShowcaseToSelectedCar()
        audio.setMenuMusicTrack(_uiState.value.audioSettings.menuMusic, previewNow = true)
        audio.setMusicSuspended(false)
    }

    fun restartCurrentRace() {
        val st = _uiState.value
        val car = selectedCarSpec()
        if (st.raceMode == RaceMode.SPLIT) {
            startSplitScreenRace()
            return
        }
        if (st.raceMode == RaceMode.TOURNAMENT && st.tournamentState?.completed == true) {
            startConfiguredRace()
            return
        }
        val track = selectedTrackSpec()
        if (st.raceMode == RaceMode.STREET && st.tournamentState != null) {
            val idx = st.tournamentState.trackIds.indexOf(track.id)
            if (idx >= 0) {
                _uiState.update {
                    it.copy(tournamentState = it.tournamentState?.copy(stageIndex = idx, completed = false))
                }
            }
        }
        val mission = if (st.raceMode == RaceMode.CAREER) {
            CareerMissions.getActiveCareerMissionForTrack(st.careerRecords, track.id)
        } else null
        launchEngineRace(
            mode = st.raceMode,
            car = car,
            trackId = track.id,
            laps = if (track.isPointToPoint) 1 else st.laps,
            weather = st.selectedWeather,
            diff = st.difficulty,
            traffic = st.trafficEnabled || st.raceMode == RaceMode.STREET,
            police = st.policeEnabled || st.raceMode == RaceMode.STREET,
            animals = st.animalsEnabled,
            powerUpsOn = true,
            allowedPups = PowerUpType.ALL_STANDARD,
            missionSpec = mission,
            splitCfg = null
        )
    }

    fun returnToHub() {
        raceLoadJob?.cancel()
        lanSyncJob?.cancel()
        lanSyncJob = null
        pendingMeshesDeferred?.cancel()
        pendingMeshesDeferred = null
        engine.clearLanRuntimeState()
        engine.releaseRaceEntities()
        rendererRef.get()?.requestReleaseRaceAssets()
        val emptyTrack = BuiltTrack(
            samples = emptyList(),
            totalLength = 0f,
            roadWidth = 18f,
            isPointToPoint = false,
            bounds = TrackBounds2D(0f, 0f, 0f, 0f),
            gantryPillars = emptyList(),
            roadsideObstacles = emptyList(),
            curveSigns = emptyList(),
            boostArrows = emptyList(),
            loopZones = emptyList()
        )
        _uiState.update { st ->
            val safeCarId = sanitizeUnlockedCarId(st.selectedCarId, st.careerRecords)
            val safeCar = Catalog.findCarById(safeCarId)
            st.copy(
                menuStep = MenuStep.TITLE,
                titleMenuFocusIndex = 0,
                selectedCarId = safeCar.id,
                selectedCategory = safeCar.category,
                carSelectFocusZone = CarSelectFocusZone.CAR,
                carUnlockFeedback = null,
                builtTrack = emptyTrack,
                pendingRevealCars = emptyList(),
                lastBonusBreakdown = null,
                raceLoadingProgress = 0f
            )
        }
        rollRandomMenuShowcaseCar()
        audio.setMenuMusicTrack(_uiState.value.audioSettings.menuMusic, previewNow = true)
        audio.setMusicSuspended(false)
    }

    private fun launchEngineRace(
        mode: RaceMode,
        car: CarSpec,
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
        splitCfg: SplitScreenConfig?
    ) {
        raceLoadJob?.cancel()
        if (mode != RaceMode.LAN) {
            lanSyncJob?.cancel()
            lanSyncJob = null
            if (lanState.value.role != LanRole.NONE || lanState.value.canReconnect) {
                lanManager.abandonReconnect()
            }
            engine.clearLanRuntimeState()
        }
        pendingMeshesDeferred?.cancel()

        // Stage 2: silence music, drop menu showcase assets, then build only selected track + race components
        audio.setMusicSuspended(true)
        engine.releaseMenuShowcase()
        _uiState.update { it.copy(menuStep = MenuStep.RACE_LOADING, raceLoadingProgress = 0.08f) }

        val recs = _uiState.value.careerRecords
        val cheats = if (recs.cheatPassPurchased) recs.unlockedCheats else emptySet()
        val autoAcc = _uiState.value.autoAccelerate

        raceLoadJob = viewModelScope.launch {
            val spec = Catalog.findTrackById(trackId)
            delay(60L)
            _uiState.update { it.copy(raceLoadingProgress = 0.28f) }

            val builtData = withContext(Dispatchers.Default) {
                TrackMath.buildTrackData(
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
            }
            _uiState.update { it.copy(builtTrack = builtData, raceLoadingProgress = 0.58f) }

            val renderer = rendererRef.get()
            if (renderer != null) {
                val ready = CompletableDeferred<Unit>()
                pendingMeshesDeferred = ready
                renderer.requestPrepareForRace(spec, builtData)
                withTimeoutOrNull(3000L) {
                    ready.await()
                }
                pendingMeshesDeferred = null
            }
            _uiState.update { it.copy(raceLoadingProgress = 0.88f) }

            engine.cheatUnlockAll = cheats.contains(CheatCodeId.TURBO_ALL.code)
            engine.cheatGodMode = cheats.contains(CheatCodeId.GOD_ARMOR.code)
            engine.cheatInfiniteNitro = cheats.contains(CheatCodeId.INSTANT_NITRO.code)
            engine.cheatOneHitKo = cheats.contains(CheatCodeId.SNOW_STORM.code)
            val effectiveCar = if (mode != RaceMode.SPLIT && mode != RaceMode.LAN && !CareerEconomy.isCarUnlocked(car.id, recs)) {
                val starter = Catalog.findCarById(CareerEconomy.getStarterCarId())
                Catalog.applyCarColorPalette(starter, recs.selectedPalettesByCar[starter.id])
            } else car
            val effectiveLaps = if (spec.isPointToPoint) 1 else laps.coerceIn(3, 9)

            if (mode == RaceMode.SPLIT && splitCfg != null) {
                for (i in 0 until 4) {
                    val pCfg = splitCfg.players.getOrNull(i)
                    val isGamepadSlot = (pCfg?.controlScheme?.id?.startsWith("gamepad_") == true) ||
                        gamepadActiveByPlayer[i] ||
                        (i == 0 && _isUsingGamepad.value && pCfg?.controlScheme != SplitControlScheme.TOUCH)
                    val slotAuto = !isGamepadSlot
                    engine.touchStates[i].autoAccelerate = slotAuto
                    engine.splitTouchButtons[i].autoAccelerate = slotAuto
                }
            } else {
                val slotAuto = if (gamepadActiveByPlayer[0] && !userManuallyOverrodeAutoAccel[0]) false else autoAcc
                for (i in 0 until 4) {
                    engine.touchStates[i].autoAccelerate = slotAuto
                    engine.splitTouchButtons[i].autoAccelerate = slotAuto
                }
            }
            engine.startRace(
                mode = mode,
                playerCar = effectiveCar,
                trackId = trackId,
                laps = effectiveLaps,
                weather = weather,
                diff = diff,
                traffic = traffic,
                police = police,
                animals = animals,
                powerUpsOn = powerUpsOn,
                allowedPups = allowedPups,
                missionSpec = missionSpec,
                splitCfg = splitCfg,
                prebuiltSpec = spec,
                prebuiltTrackData = builtData
            )
            _uiState.update { it.copy(raceLoadingProgress = 1f) }
            delay(140L)
            audio.setMusicTheme(trackId)
            audio.setMusicSuspended(false)
        }
    }

    private fun rollRandomMenuShowcaseCar() {
        val prevId = _uiState.value.menuShowcaseCar?.id
        val pool = Catalog.CARS_CATALOG.filter { it.id != prevId }.ifEmpty { Catalog.CARS_CATALOG }
        val base = pool.random()
        val palId = Catalog.getCarColorPalettes(base).randomOrNull()?.id
        val showcaseCar = Catalog.applyCarColorPalette(base, palId)
        _uiState.update { it.copy(menuShowcaseCar = showcaseCar) }
        if (prevId != null) {
            engine.transitionShowcaseCar(showcaseCar, silhouette = false)
        } else {
            engine.enterMenuShowcase(showcaseCar, splitCars = null, silhouette = false)
        }
    }

    private fun showCurrentMenuShowcaseCar() {
        val existing = _uiState.value.menuShowcaseCar
        if (existing != null) {
            engine.enterMenuShowcase(existing, splitCars = null, silhouette = false)
        } else {
            rollRandomMenuShowcaseCar()
        }
    }

    private fun syncShowcaseToSelectedCar(animate: Boolean = true) {
        val st = _uiState.value
        val spec = selectedCarSpec()
        val showSilhouette = !CareerEconomy.isCarRevealed(spec.id, st.careerRecords)
        if (animate) {
            engine.transitionShowcaseCar(spec, silhouette = showSilhouette)
        } else {
            engine.enterMenuShowcase(spec, splitCars = null, silhouette = showSilhouette)
        }
    }

    private fun syncShowcaseToSplitPlayers() {
        val cfg = _uiState.value.splitConfig
        val cars = (0 until cfg.playerCount.coerceIn(2, 4)).map { idx ->
            val p = cfg.players.getOrNull(idx)
            val raw = Catalog.findCarById(p?.carId ?: "fusca-1600")
            Catalog.applyCarColorPalette(raw, p?.paletteId)
        }
        engine.enterMenuShowcase(cars.first(), splitCars = cars)
    }

    private fun handleRaceCompleted(
        p0Entry: RaceResultEntry?,
        bestLap: Float,
        trackId: String,
        carName: String,
        medal: CareerMedal,
        missionDone: Boolean,
        missionSnap: CareerMissionSnapshot?
    ) {
        val st = _uiState.value
        val results = _hudSnapshot.value.results.ifEmpty {
            p0Entry?.let { listOf(it) } ?: emptyList()
        }
        val pRank = p0Entry?.rank ?: 12
        val rivalEntry = results.firstOrNull { it.isRival }
        val beatRival = rivalEntry != null && pRank < rivalEntry.rank
        val isSplit = st.raceMode == RaceMode.SPLIT

        var nextRecords = st.careerRecords
        var stageOutcomeInfo: CareerStageResultInfo? = null
        var medalBonusPts = 0
        var missionBonusPts = 0
        if (st.raceMode == RaceMode.CAREER) {
            val outcome = TournamentManager.recordCareerStageOutcome(
                prev = nextRecords,
                trackId = trackId,
                playerRank = pRank,
                missionSpec = missionSnap?.spec,
                missionCompleted = missionDone,
                difficulty = st.difficulty
            )
            nextRecords = outcome.nextRecords
            medalBonusPts = outcome.medalBonusPoints
            missionBonusPts = outcome.missionBonusPoints
            stageOutcomeInfo = CareerStageResultInfo(
                earnedMedal = outcome.earnedMedal,
                medalBonusPoints = outcome.medalBonusPoints,
                missionBonusPoints = outcome.missionBonusPoints,
                missionResult = missionSnap,
                trackId = trackId
            )
        }

        val awardPoints = st.raceMode == RaceMode.CAREER || st.raceMode == RaceMode.STREET
        val bonusBreakdown = CareerEconomy.computeRaceStarsAndBonus(
            rank = pRank,
            difficulty = st.difficulty,
            beatRival = beatRival,
            missionCompleted = missionDone,
            medalBonusPoints = medalBonusPts,
            missionBonusPoints = missionBonusPts,
            isSplitScreen = isSplit,
            awardPoints = awardPoints
        )

        val coreRacePts = if (awardPoints) {
            bonusBreakdown.baseRankPoints + bonusBreakdown.starBonusPoints + bonusBreakdown.rivalBonusPoints
        } else 0
        nextRecords = TournamentManager.recordRaceOutcome(
            nextRecords,
            trackId = trackId,
            carName = carName,
            playerRank = pRank,
            bestLapTime = bestLap,
            earnedCareerPoints = coreRacePts
        )

        // Persist best stars earned per track only in Career / Street modes
        if (awardPoints) {
            val prevBestStars = nextRecords.bestStarsByTrack[trackId] ?: 0
            if (bonusBreakdown.earnedStars > prevBestStars) {
                nextRecords = nextRecords.copy(
                    bestStarsByTrack = nextRecords.bestStarsByTrack + (trackId to bonusBreakdown.earnedStars)
                )
            }
        }

        var nextCup = st.tournamentState
        if (nextCup != null && (st.raceMode == RaceMode.TOURNAMENT || st.raceMode == RaceMode.STREET)) {
            nextCup = TournamentManager.applyTournamentRaceResult(nextCup, results)
            if (nextCup.completed) {
                nextRecords = TournamentManager.recordCupTrophy(nextRecords, nextCup, carName)
            }
        }

        // Detect newly revealed collectible sticker cars only when earning points in Career/Street modes
        val newlyRevealedCars = if (!awardPoints) emptyList() else CareerEconomy.getNewlyRevealedCars(nextRecords)
        if (newlyRevealedCars.isNotEmpty()) {
            nextRecords = nextRecords.copy(
                revealedCarIds = nextRecords.revealedCarIds + newlyRevealedCars.map { it.id }
            )
        }

        // Evaluate Achievements across ALL race modes (including Split Screen, LAN, Online, Quick, Career)
        val snap = _hudSnapshot.value
        val achResult = AchievementsManager.evaluateRaceAchievements(
            prev = nextRecords,
            raceMode = st.raceMode,
            difficulty = st.difficulty,
            rank = pRank,
            driftSec = snap.localTotalDriftTime,
            damageTaken = snap.localDamageTaken,
            powerUpsUsed = snap.localPowerUpsUsed,
            highSpeedSec = snap.localHighSpeedTimeSec,
            timesWrecked = snap.localWrecks,
            enemiesWrecked = snap.localKills,
            isOnline = lanState.value.isInternetMode
        )
        nextRecords = achResult.nextRecords
        val unlockedAchCarNames = achResult.newlyUnlocked
            .mapNotNull { it.rewardCarId }
            .distinct()
            .mapNotNull { cid -> Catalog.CARS_CATALOG.firstOrNull { it.id == cid }?.name }
        val achievementNotice = if (achResult.newlyUnlocked.isNotEmpty()) {
            audio.playFinishCelebration(1)
            achResult.newlyUnlocked.joinToString(" | ") { spec ->
                "Conquista: ${spec.title} (${AchievementsManager.formatRewardSummary(spec)})"
            }
        } else null

        storage.save(nextRecords)
        if (st.raceMode == RaceMode.LAN && lanState.value.isHost) {
            val winnerEntry = results
                .filter { it.isPlayer || it.id.startsWith("lan_") }
                .minByOrNull { it.rank }
            val winnerSlot = winnerEntry?.playerIndex
                ?: winnerEntry?.id?.removePrefix("lan_")?.toIntOrNull()
                ?: -1
            if (winnerSlot >= 0) {
                lanManager.recordHostRaceWinner(winnerSlot)
            }
            lanManager.notifyHostRaceFinished()
        }
        val combinedNewCarNames = (newlyRevealedCars.map { c -> c.name } + unlockedAchCarNames).distinct()
        _uiState.update {
            it.copy(
                careerRecords = nextRecords,
                tournamentState = nextCup,
                lastEarnedCareerPoints = bonusBreakdown.totalPoints,
                newlyUnlockedCarNames = combinedNewCarNames,
                pendingRevealCars = newlyRevealedCars,
                lastBonusBreakdown = bonusBreakdown,
                lastCareerStageResult = stageOutcomeInfo,
                cheatNotice = achievementNotice ?: it.cheatNotice
            )
        }
    }

    // --- Hardware Keyboard & Gamepad forwarding (Menus + Racing) ---

    private fun cycleCarByGamepad(delta: Int) {
        if (!canStepCarousel()) return
        val st = _uiState.value
        val list = if (st.raceMode == RaceMode.CAREER) {
            CareerEconomy.getCareerGarageCars(st.careerRecords)
        } else {
            Catalog.getCarsByCategory(st.selectedCategory)
        }
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == st.selectedCarId }.coerceAtLeast(0)
        val next = list[(idx + delta + list.size) % list.size]
        selectCar(next.id)
    }

    private fun cyclePaletteByGamepad(delta: Int) {
        if (!canStepCarousel()) return
        val st = _uiState.value
        val car = Catalog.findCarById(st.selectedCarId)
        val palettes = Catalog.getCarColorPalettes(car)
        if (palettes.isEmpty()) return
        val curId = st.careerRecords.selectedPalettesByCar[car.id] ?: palettes.first().id
        val idx = palettes.indexOfFirst { it.id == curId }.coerceAtLeast(0)
        val next = palettes[(idx + delta + palettes.size) % palettes.size]
        selectCarPalette(car.id, next.id)
    }

    private fun cycleCategoryByGamepad(delta: Int) {
        val st = _uiState.value
        if (st.raceMode == RaceMode.CAREER) return
        val cats = CarCategoryId.entries
        val idx = cats.indexOf(st.selectedCategory).coerceAtLeast(0)
        val next = cats[(idx + delta + cats.size) % cats.size]
        selectCategory(next)
    }

    private fun cycleTrackByGamepad(delta: Int) {
        if (!canStepCarousel()) return
        val st = _uiState.value
        val tracks = Catalog.TRACKS_CATALOG
        if (tracks.isEmpty()) return
        val idx = tracks.indexOfFirst { it.id == st.selectedTrackId }.coerceAtLeast(0)
        val next = tracks[(idx + delta + tracks.size) % tracks.size]
        selectTrack(next.id)
    }

    fun onHardwareKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.repeatCount == 0) {
                val triggered = CheatManager.feedVolumeKey(
                    isVolumeUp = keyCode == KeyEvent.KEYCODE_VOLUME_UP,
                    nowMs = android.os.SystemClock.elapsedRealtime()
                )
                if (triggered) {
                    grantSecretCurrencyCheat()
                    return true
                }
            }
            return false
        }

        val snap = _hudSnapshot.value
        val st = _uiState.value

        // Allow secret keyboard cheat entry on title screens
        if (snap.phase == GamePhase.TITLE) {
            val unicode = event.unicodeChar
            if (unicode > 0) {
                val cheat = CheatManager.feedCharacter(unicode.toChar())
                if (cheat != null) {
                    activateCheat(cheat)
                    return true
                }
            }
            // Dedicated zero-touch unified gamepad navigation (PS = Xbox 360 = Nintendo by physical position)
            when (st.menuStep) {
                MenuStep.TAP_TO_START -> when (keyCode) {
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START,
                    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_SPACE,
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        enterMainMenuFromTap()
                        return true
                    }
                    else -> return false
                }
                MenuStep.TITLE -> {
                    val isDpad = keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    if (isDpad && event.repeatCount > 0) {
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - lastDpadMenuRepeatMs < 210L) return true
                        lastDpadMenuRepeatMs = now
                    } else if (isDpad) {
                        lastDpadMenuRepeatMs = android.os.SystemClock.elapsedRealtime()
                    }
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> {
                            val nextIdx = (st.titleMenuFocusIndex - 1 + 3) % 3
                            _uiState.update { it.copy(titleMenuFocusIndex = nextIdx) }
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> {
                            val nextIdx = (st.titleMenuFocusIndex + 1) % 3
                            _uiState.update { it.copy(titleMenuFocusIndex = nextIdx) }
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                            activateTitleMenuIndex(st.titleMenuFocusIndex)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_X -> { cyclePaletteByGamepad(1); return true }
                        KeyEvent.KEYCODE_BUTTON_Y -> { cyclePaletteByGamepad(-1); return true }
                        KeyEvent.KEYCODE_BUTTON_R2 -> { digitalR2Down = true; engine.showcaseThrottle = 1f; return true }
                        KeyEvent.KEYCODE_BUTTON_L2 -> { digitalL2Down = true; engine.showcaseBrake = 1f; return true }
                        else -> return false
                    }
                }
                MenuStep.STEP_CAR -> {
                    val isDpad = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
                        keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    if (isDpad && event.repeatCount > 0) {
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - lastDpadMenuRepeatMs < 240L) return true
                        lastDpadMenuRepeatMs = now
                    } else if (isDpad) {
                        lastDpadMenuRepeatMs = android.os.SystemClock.elapsedRealtime()
                    }
                    val curUnlocked = isCarUnlocked(st.selectedCarId)
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (st.carSelectFocusZone == CarSelectFocusZone.BUY_POINTS || st.carSelectFocusZone == CarSelectFocusZone.BUY_CASH) {
                                _uiState.update { it.copy(carSelectFocusZone = CarSelectFocusZone.BUY_POINTS) }
                            } else {
                                cycleCarByGamepad(-1)
                            }
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (st.carSelectFocusZone == CarSelectFocusZone.BUY_POINTS || st.carSelectFocusZone == CarSelectFocusZone.BUY_CASH) {
                                _uiState.update { it.copy(carSelectFocusZone = CarSelectFocusZone.BUY_CASH) }
                            } else {
                                cycleCarByGamepad(1)
                            }
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            // Never change car color with D-pad Up (reserved for X/Y). Move focus to purchase buttons on locked cars!
                            if (!curUnlocked) {
                                _uiState.update { it.copy(carSelectFocusZone = CarSelectFocusZone.BUY_POINTS) }
                            }
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            _uiState.update { it.copy(carSelectFocusZone = CarSelectFocusZone.CAR) }
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_X -> {
                            if (curUnlocked) cyclePaletteByGamepad(1)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_Y -> {
                            if (curUnlocked) cyclePaletteByGamepad(-1)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_L1 -> { cycleCategoryByGamepad(-1); return true }
                        KeyEvent.KEYCODE_BUTTON_R1 -> { cycleCategoryByGamepad(1); return true }
                        KeyEvent.KEYCODE_BUTTON_R2 -> { digitalR2Down = true; engine.showcaseThrottle = 1f; return true }
                        KeyEvent.KEYCODE_BUTTON_L2 -> { digitalL2Down = true; engine.showcaseBrake = 1f; return true }
                        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                            when (st.carSelectFocusZone) {
                                CarSelectFocusZone.BUY_POINTS -> {
                                    val msg = unlockCarWithPoints(st.selectedCarId)
                                    val nowOpen = isCarUnlocked(st.selectedCarId)
                                    _uiState.update {
                                        it.copy(
                                            carUnlockFeedback = msg,
                                            carSelectFocusZone = if (nowOpen) CarSelectFocusZone.CAR else CarSelectFocusZone.BUY_POINTS
                                        )
                                    }
                                }
                                CarSelectFocusZone.BUY_CASH -> {
                                    val msg = unlockCarWithCash(st.selectedCarId)
                                    val nowOpen = isCarUnlocked(st.selectedCarId)
                                    _uiState.update {
                                        it.copy(
                                            carUnlockFeedback = msg,
                                            carSelectFocusZone = if (nowOpen) CarSelectFocusZone.CAR else CarSelectFocusZone.BUY_CASH
                                        )
                                    }
                                }
                                CarSelectFocusZone.CAR -> {
                                    if (curUnlocked) {
                                        setMenuStep(MenuStep.STEP_TRACK)
                                    } else {
                                        _uiState.update { it.copy(carSelectFocusZone = CarSelectFocusZone.BUY_POINTS) }
                                    }
                                }
                            }
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> { returnToHub(); return true }
                        else -> return false
                    }
                }
                MenuStep.STEP_TRACK -> {
                    when (keyCode) {
                        KeyEvent.KEYCODE_BUTTON_X -> { cyclePaletteByGamepad(1); return true }
                        KeyEvent.KEYCODE_BUTTON_Y -> { cyclePaletteByGamepad(-1); return true }
                        KeyEvent.KEYCODE_BUTTON_R2 -> { digitalR2Down = true; engine.showcaseThrottle = 1f; return true }
                        KeyEvent.KEYCODE_BUTTON_L2 -> { digitalL2Down = true; engine.showcaseBrake = 1f; return true }
                        KeyEvent.KEYCODE_BUTTON_START -> {
                            startConfiguredRace()
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                            _uiState.update { it.copy(menuStep = MenuStep.STEP_CAR) }
                            return true
                        }
                        else -> return false
                    }
                }
                MenuStep.OPTIONS -> {
                    when (keyCode) {
                        KeyEvent.KEYCODE_BUTTON_L1 -> { _menuGamepadActions.tryEmit(MenuGamepadAction.TAB_PREV); return true }
                        KeyEvent.KEYCODE_BUTTON_R1 -> { _menuGamepadActions.tryEmit(MenuGamepadAction.TAB_NEXT); return true }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> { returnToHub(); return true }
                        else -> return false
                    }
                }
                MenuStep.STORE -> {
                    when (keyCode) {
                        KeyEvent.KEYCODE_BUTTON_L1 -> { _menuGamepadActions.tryEmit(MenuGamepadAction.TAB_PREV); return true }
                        KeyEvent.KEYCODE_BUTTON_R1 -> { _menuGamepadActions.tryEmit(MenuGamepadAction.TAB_NEXT); return true }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> { returnToHub(); return true }
                        else -> return false
                    }
                }
                MenuStep.CLOUD -> {
                    when (keyCode) {
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> { setMenuStep(MenuStep.TITLE); return true }
                        else -> return false
                    }
                }
                MenuStep.QUICK_RANDOM -> {
                    when (keyCode) {
                        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                            confirmStartQuickRace()
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y -> {
                            rerollQuickRace()
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                            setMenuStep(MenuStep.TITLE)
                            return true
                        }
                        else -> return false
                    }
                }
                MenuStep.SPLIT_SETUP -> {
                    when (keyCode) {
                        KeyEvent.KEYCODE_BUTTON_L1 -> { cycleSplitCategoryByGamepad(-1); return true }
                        KeyEvent.KEYCODE_BUTTON_R1 -> { cycleSplitCategoryByGamepad(1); return true }
                        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_Y -> {
                            _uiState.update { it.copy(splitCarFocusPlayerIndex = 0, menuStep = MenuStep.SPLIT_CAR_SELECT) }
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> { returnToHub(); return true }
                        else -> return false
                    }
                }
                MenuStep.SPLIT_CAR_SELECT -> {
                    val isDpad = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
                        keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    if (isDpad && event.repeatCount > 0) {
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - lastDpadMenuRepeatMs < 220L) return true
                        lastDpadMenuRepeatMs = now
                    } else if (isDpad) {
                        lastDpadMenuRepeatMs = android.os.SystemClock.elapsedRealtime()
                    }
                    val count = st.splitConfig.playerCount.coerceIn(2, 4)
                    val curIdx = st.splitCarFocusPlayerIndex.coerceIn(0, count - 1)
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> {
                            _uiState.update { it.copy(splitCarFocusPlayerIndex = (curIdx - 1 + count) % count) }
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> {
                            _uiState.update { it.copy(splitCarFocusPlayerIndex = (curIdx + 1) % count) }
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                            cycleSplitCarByGamepad(curIdx, -1)
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                            cycleSplitCarByGamepad(curIdx, 1)
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_X -> { cycleSplitPaletteByGamepad(curIdx, 1); return true }
                        KeyEvent.KEYCODE_BUTTON_Y -> { cycleSplitPaletteByGamepad(curIdx, -1); return true }
                        KeyEvent.KEYCODE_BUTTON_L1 -> { cycleSplitControlSchemeByGamepad(curIdx, -1); return true }
                        KeyEvent.KEYCODE_BUTTON_R1 -> { cycleSplitControlSchemeByGamepad(curIdx, 1); return true }
                        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_A,
                        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                            startSplitScreenRace()
                            return true
                        }
                        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                            setMenuStep(MenuStep.SPLIT_SETUP)
                            return true
                        }
                        else -> return false
                    }
                }
                MenuStep.LAN_LOBBY -> {
                    val lState = lanState.value
                    if (lState.phase == LanPhase.LOBBY) {
                        when (keyCode) {
                            KeyEvent.KEYCODE_BUTTON_L1 -> {
                                if (lState.isHost) cycleLanCategoryByGamepad(-1)
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_R1 -> {
                                if (lState.isHost) cycleLanCategoryByGamepad(1)
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_X -> {
                                cycleLanPaletteByGamepad(1)
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_Y -> {
                                if (lState.isHost) {
                                    if (lState.allClientsReady) startLanRace()
                                } else {
                                    toggleLanReady()
                                }
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                                disbandOrLeaveLanLobby()
                                return true
                            }
                            else -> return false
                        }
                    } else {
                        when (keyCode) {
                            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_START -> {
                                _menuGamepadActions.tryEmit(MenuGamepadAction.JUMP_CREATE_ROOM)
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_X -> {
                                refreshLanRooms()
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_L1 -> {
                                _menuGamepadActions.tryEmit(MenuGamepadAction.TAB_PREV)
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_R1 -> {
                                _menuGamepadActions.tryEmit(MenuGamepadAction.TAB_NEXT)
                                return true
                            }
                            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                                exitLanBrowserToTitle()
                                return true
                            }
                            else -> return false
                        }
                    }
                }
                else -> {
                    when (keyCode) {
                        KeyEvent.KEYCODE_BUTTON_X -> { cyclePaletteByGamepad(1); return true }
                        KeyEvent.KEYCODE_BUTTON_Y -> { cyclePaletteByGamepad(-1); return true }
                        KeyEvent.KEYCODE_BUTTON_R2 -> { digitalR2Down = true; engine.showcaseThrottle = 1f; return true }
                        KeyEvent.KEYCODE_BUTTON_L2 -> { digitalL2Down = true; engine.showcaseBrake = 1f; return true }
                        KeyEvent.KEYCODE_BUTTON_B -> {
                            if (st.menuStep != MenuStep.TITLE) {
                                returnToHub()
                                return true
                            }
                        }
                    }
                    // Let Jetpack Compose handle native D-Pad focus navigation (MainActivity translates BUTTON_A -> DPAD_CENTER)
                    return false
                }
            }
        }

        // Close Graphics Settings modal on Back/B before handling underlying menu/pause actions
        if (st.showGraphicsModal && (keyCode == KeyEvent.KEYCODE_BUTTON_B || keyCode == KeyEvent.KEYCODE_ESCAPE)) {
            setGraphicsModalVisible(false)
            return true
        }
        if (st.showGraphicsModal) {
            return false
        }

        // Global Pause / Resume
        if (keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_P || keyCode == KeyEvent.KEYCODE_BUTTON_START) {
            if (snap.phase == GamePhase.PLAYING || snap.phase == GamePhase.PAUSED) {
                if (st.raceMode == RaceMode.LAN) requestLanPauseToggle() else engine.togglePause()
                return true
            }
        }

        if (snap.phase == GamePhase.PAUSED) {
            when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_B -> {
                    if (st.raceMode == RaceMode.LAN) requestLanPauseToggle() else engine.togglePause()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    engine.cycleCamera(0)
                    return true
                }
            }
            return false
        }

        if (snap.phase == GamePhase.GAMEOVER) {
            when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> {
                    if (st.raceMode == RaceMode.LAN) {
                        if (lanState.value.isHost) returnLanToLobby()
                    } else if (st.raceMode == RaceMode.CAREER) {
                        startNextCareerStage()
                    } else {
                        restartCurrentRace()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                    if (st.raceMode == RaceMode.LAN) leaveLanRaceMidGame() else returnToHub()
                    return true
                }
            }
            return false
        }

        if (snap.phase != GamePhase.PLAYING) return false

        // Unified Race Layout (PS physical position == Xbox 360 == Nintendo):
        // Xis (A) = Use power-up (Left stick UP=forward, DOWN=backward)
        // Bola (B) = Handbrake / Drift
        // Quadrado (X) = Cycle power-up
        // Triângulo (Y) = Drop/delete power-up
        // L1 = Cycle camera | R1 = Look back
        // L2 = Brake | R2 = Accelerate
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_ENTER -> {
                val backward = when {
                    lastLeftStickY > 0.45f ||
                        hardwareKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN) ||
                        hardwareKeys.contains(KeyEvent.KEYCODE_S) -> true
                    lastLeftStickY < -0.45f ||
                        hardwareKeys.contains(KeyEvent.KEYCODE_DPAD_UP) ||
                        hardwareKeys.contains(KeyEvent.KEYCODE_W) -> false
                    else -> null
                }
                queueLanPowerUpTrigger(backward)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B -> {
                engine.touchStates[0].drift = true
                hardwareKeys.add(keyCode)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_R -> {
                queueLanCyclePowerUp()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_DEL -> {
                queueLanDropPowerUp()
                return true
            }
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_BUTTON_L1 -> {
                engine.cycleCamera(0)
                return true
            }
            KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_F -> {
                queueLanPowerUpTrigger(backward = true)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_THUMBR -> {
                engine.touchStates[0].lookBack = true
                hardwareKeys.add(keyCode)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                digitalR2Down = true
                engine.touchStates[0].throttle = true
                hardwareKeys.add(keyCode)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                digitalL2Down = true
                engine.touchStates[0].brake = true
                hardwareKeys.add(keyCode)
                return true
            }
            KeyEvent.KEYCODE_M -> {
                toggleMute()
                return true
            }
        }
        hardwareKeys.add(keyCode)
        engine.pressedKeys = hardwareKeys.toSet()
        return true
    }

    fun onHardwareKeyUp(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_B -> engine.touchStates[0].drift = false
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_THUMBR -> engine.touchStates[0].lookBack = false
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                digitalR2Down = false
                engine.touchStates[0].throttle = false
                engine.showcaseThrottle = 0f
            }
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                digitalL2Down = false
                engine.touchStates[0].brake = false
                engine.showcaseBrake = 0f
            }
        }
        if (hardwareKeys.remove(keyCode)) {
            engine.pressedKeys = hardwareKeys.toSet()
            return true
        }
        return false
    }

    fun shouldTranslateButtonAToConfirm(): Boolean {
        val snap = _hudSnapshot.value
        val st = _uiState.value
        if (st.showGraphicsModal) return true
        if (snap.phase == GamePhase.PAUSED || snap.phase == GamePhase.GAMEOVER) return true
        if (snap.phase != GamePhase.TITLE) return false
        val step = st.menuStep
        return step != MenuStep.TAP_TO_START && step != MenuStep.TITLE &&
            step != MenuStep.QUICK_RANDOM &&
            step != MenuStep.STEP_CAR && step != MenuStep.SPLIT_CAR_SELECT &&
            step != MenuStep.LOADING && step != MenuStep.RACE_LOADING
    }

    private fun cycleSplitCategoryByGamepad(delta: Int) {
        val st = _uiState.value
        val cats = Catalog.ALL_CAR_CATEGORIES
        if (cats.isEmpty()) return
        val idx = cats.indexOf(st.splitConfig.category).coerceAtLeast(0)
        val nextCat = cats[(idx + delta + cats.size) % cats.size]
        val catCars = Catalog.getCarsByCategory(nextCat)
        if (catCars.isEmpty()) return
        val updatedPlayers = st.splitConfig.players.mapIndexed { pIdx, p ->
            val newCar = catCars.getOrElse(pIdx % catCars.size) { catCars.first() }
            p.copy(carId = newCar.id, paletteId = null)
        }
        updateSplitConfig(st.splitConfig.copy(category = nextCat, players = updatedPlayers))
    }

    private fun cycleSplitCarByGamepad(playerIdx: Int, delta: Int) {
        if (!canStepCarousel()) return
        val st = _uiState.value
        val catCars = Catalog.getCarsByCategory(st.splitConfig.category)
        if (catCars.isEmpty()) return
        val curPlayer = st.splitConfig.players.getOrNull(playerIdx) ?: return
        val curIdx = catCars.indexOfFirst { it.id == curPlayer.carId }.coerceAtLeast(0)
        val nextCar = catCars[(curIdx + delta + catCars.size) % catCars.size]
        val updated = st.splitConfig.players.mapIndexed { idx, p ->
            if (idx == playerIdx) p.copy(carId = nextCar.id, paletteId = null) else p
        }
        updateSplitConfig(st.splitConfig.copy(players = updated))
    }

    private fun cycleSplitPaletteByGamepad(playerIdx: Int, delta: Int) {
        if (!canStepCarousel()) return
        val st = _uiState.value
        val curPlayer = st.splitConfig.players.getOrNull(playerIdx) ?: return
        val rawCar = Catalog.findCarById(curPlayer.carId)
        val palettes = Catalog.getCarColorPalettes(rawCar)
        if (palettes.isEmpty()) return
        val curId = curPlayer.paletteId ?: palettes.first().id
        val idx = palettes.indexOfFirst { it.id == curId }.coerceAtLeast(0)
        val nextPal = palettes[(idx + delta + palettes.size) % palettes.size]
        val updated = st.splitConfig.players.mapIndexed { i, p ->
            if (i == playerIdx) p.copy(paletteId = nextPal.id) else p
        }
        updateSplitConfig(st.splitConfig.copy(players = updated))
    }

    private fun cycleSplitControlSchemeByGamepad(playerIdx: Int, delta: Int) {
        val st = _uiState.value
        val schemes = SplitControlScheme.entries
        val curPlayer = st.splitConfig.players.getOrNull(playerIdx) ?: return
        val idx = schemes.indexOf(curPlayer.controlScheme).coerceAtLeast(0)
        val nextScheme = schemes[(idx + delta + schemes.size) % schemes.size]
        val updated = st.splitConfig.players.mapIndexed { i, p ->
            if (i == playerIdx) p.copy(controlScheme = nextScheme) else p
        }
        updateSplitConfig(st.splitConfig.copy(players = updated))
    }

    fun selectSplitCarFocusPlayer(index: Int) {
        val count = _uiState.value.splitConfig.playerCount.coerceIn(2, 4)
        _uiState.update { it.copy(splitCarFocusPlayerIndex = index.coerceIn(0, count - 1)) }
    }

    private fun cycleLanCategoryByGamepad(delta: Int) {
        val lState = lanState.value
        if (!lState.isHost || lState.phase != LanPhase.LOBBY) return
        val cats = Catalog.ALL_CAR_CATEGORIES
        if (cats.isEmpty()) return
        val idx = cats.indexOf(lState.config.category).coerceAtLeast(0)
        val nextCat = cats[(idx + delta + cats.size) % cats.size]
        updateLanConfig(lState.config.copy(category = nextCat))
    }

    fun cycleLanPaletteByGamepad(delta: Int = 1) {
        if (!canStepCarousel()) return
        val lState = lanState.value
        if (lState.phase != LanPhase.LOBBY) return
        val classCars = Catalog.getCarsByCategory(lState.config.category)
        val localSlot = lState.localSlot ?: return
        val curCarId = localSlot.carId.ifBlank { classCars.firstOrNull()?.id ?: return }
        val rawCar = Catalog.findCarById(curCarId)
        val palettes = Catalog.getCarColorPalettes(rawCar)
        if (palettes.isEmpty()) return
        val curPalId = localSlot.paletteId ?: palettes.first().id
        val idx = palettes.indexOfFirst { it.id == curPalId }.coerceAtLeast(0)
        val nextPal = palettes[(idx + delta + palettes.size) % palettes.size]
        selectLanCar(rawCar.id, nextPal.id)
    }

    fun onGamepadAxis(
        steer: Float,
        throttle: Float,
        brake: Float,
        rightX: Float = 0f,
        rightY: Float = 0f,
        hatX: Float = 0f,
        hatY: Float = 0f,
        moveY: Float = 0f
    ) {
        lastLeftStickY = moveY
        val snap = _hudSnapshot.value
        val st = _uiState.value
        val inMenu = snap.phase == GamePhase.TITLE || snap.phase == GamePhase.PAUSED || snap.phase == GamePhase.GAMEOVER
        if (inMenu) {
            engine.showcaseThrottle = if (digitalR2Down) 1f else throttle.coerceIn(0f, 1f)
            engine.showcaseBrake = if (digitalL2Down) 1f else brake.coerceIn(0f, 1f)
            val mx = if (kotlin.math.abs(hatX) > 0.45f) hatX else steer
            val my = if (kotlin.math.abs(hatY) > 0.45f) hatY else moveY
            val absX = kotlin.math.abs(mx)
            val absY = kotlin.math.abs(my)
            if (absX < 0.25f && absY < 0.25f) {
                lastMenuStickNeutral = true
                return
            }
            val now = android.os.SystemClock.elapsedRealtime()
            if (!lastMenuStickNeutral && now - lastMenuStickMoveMs < 230L) {
                return
            }
            val horizDominant = absX >= absY
            if (snap.phase == GamePhase.TITLE && st.menuStep == MenuStep.TAP_TO_START) {
                if (absX > 0.50f || absY > 0.50f) {
                    enterMainMenuFromTap()
                } else return
            } else if (snap.phase == GamePhase.TITLE && st.menuStep == MenuStep.TITLE) {
                if (!horizDominant && absY > 0.50f) {
                    val delta = if (my < 0f) -1 else 1
                    val nextIdx = (st.titleMenuFocusIndex + delta + 7) % 7
                    _uiState.update { it.copy(titleMenuFocusIndex = nextIdx) }
                } else return
            } else if (snap.phase == GamePhase.TITLE && st.menuStep == MenuStep.STEP_CAR) {
                val curUnlocked = isCarUnlocked(st.selectedCarId)
                if (horizDominant && absX > 0.50f) {
                    if (st.carSelectFocusZone == CarSelectFocusZone.BUY_POINTS || st.carSelectFocusZone == CarSelectFocusZone.BUY_CASH) {
                        _uiState.update {
                            it.copy(
                                carSelectFocusZone = if (mx < 0f) CarSelectFocusZone.BUY_POINTS else CarSelectFocusZone.BUY_CASH
                            )
                        }
                    } else {
                        cycleCarByGamepad(if (mx < 0f) -1 else 1)
                    }
                } else if (!horizDominant && absY > 0.50f) {
                    if (my < 0f && !curUnlocked) {
                        _uiState.update { it.copy(carSelectFocusZone = CarSelectFocusZone.BUY_POINTS) }
                    } else if (my > 0f) {
                        _uiState.update { it.copy(carSelectFocusZone = CarSelectFocusZone.CAR) }
                    } else return
                } else return
            } else if (snap.phase == GamePhase.TITLE && st.menuStep == MenuStep.SPLIT_CAR_SELECT) {
                val count = st.splitConfig.playerCount.coerceIn(2, 4)
                val curIdx = st.splitCarFocusPlayerIndex.coerceIn(0, count - 1)
                if (horizDominant && absX > 0.50f) {
                    cycleSplitCarByGamepad(curIdx, if (mx < 0f) -1 else 1)
                } else if (!horizDominant && absY > 0.50f) {
                    val delta = if (my < 0f) -1 else 1
                    _uiState.update { it.copy(splitCarFocusPlayerIndex = (curIdx + delta + count) % count) }
                } else return
            } else {
                val dir = when {
                    horizDominant && mx < -0.50f -> GamepadNavDirection.LEFT
                    horizDominant && mx > 0.50f -> GamepadNavDirection.RIGHT
                    !horizDominant && my < -0.50f -> GamepadNavDirection.UP
                    !horizDominant && my > 0.50f -> GamepadNavDirection.DOWN
                    else -> return
                }
                _gamepadFocusEvents.tryEmit(dir)
            }
            lastMenuStickMoveMs = now
            lastMenuStickNeutral = false
            return
        }
        val combinedSteer = if (kotlin.math.abs(hatX) > 0.5f) hatX else steer
        engine.gamepadSteer[0] = -combinedSteer.coerceIn(-1f, 1f)
        engine.gamepadThrottle[0] = if (digitalR2Down) 1f else throttle.coerceIn(0f, 1f)
        engine.gamepadBrake[0] = if (digitalL2Down) 1f else brake.coerceIn(0f, 1f)
        // Right Analog Stick orbits smoothly around sides & rear of car!
        val ts = engine.touchStates[0]
        val rx = if (kotlin.math.abs(rightX) < 0.14f) 0f else rightX.coerceIn(-1f, 1f)
        val ry = if (kotlin.math.abs(rightY) < 0.14f) 0f else rightY.coerceIn(-1f, 1f)
        if (rx == 0f && ry == 0f) {
            ts.cameraOrbitYaw *= 0.72f
            ts.cameraOrbitPitch *= 0.72f
            if (kotlin.math.abs(ts.cameraOrbitYaw) < 0.02f) ts.cameraOrbitYaw = 0f
            if (kotlin.math.abs(ts.cameraOrbitPitch) < 0.02f) ts.cameraOrbitPitch = 0f
        } else {
            // Up to full +/-180 deg behind/sides
            val targetYaw = rx * kotlin.math.PI.toFloat() * 0.92f
            val targetPitch = -ry * 0.35f
            ts.cameraOrbitYaw += (targetYaw - ts.cameraOrbitYaw) * 0.28f
            ts.cameraOrbitPitch += (targetPitch - ts.cameraOrbitPitch) * 0.28f
        }
    }

    // --- Wi-Fi Local Network (LAN) Multiplayer ---

    private fun isInternetMode(): Boolean = _networkTransportMode.value == NetworkTransportMode.INTERNET_P2P

    fun openLanLocalMode() {
        setNetworkTransportMode(NetworkTransportMode.LOCAL_WIFI)
        openLanMode()
    }

    fun openOnlineMode() {
        setNetworkTransportMode(NetworkTransportMode.INTERNET_P2P)
        openLanMode()
    }

    fun openLanMode() {
        if (isInternetMode()) {
            onlineManager.refreshAvailability()
            onlineManager.startScanning()
        } else {
            lanManager.refreshLocalIp()
            lanManager.startScanning()
        }
        _uiState.update { it.copy(raceMode = RaceMode.LAN, menuStep = MenuStep.LAN_LOBBY) }
    }

    fun setNetworkTransportMode(mode: NetworkTransportMode) {
        if (_networkTransportMode.value == mode) return
        lanSyncJob?.cancel()
        lanSyncJob = null
        if (mode == NetworkTransportMode.INTERNET_P2P) {
            lanManager.stopAllSockets()
            _networkTransportMode.value = NetworkTransportMode.INTERNET_P2P
            onlineManager.refreshAvailability()
            onlineManager.startScanning()
        } else {
            onlineManager.stopAll()
            _networkTransportMode.value = NetworkTransportMode.LOCAL_WIFI
            lanManager.refreshLocalIp()
            lanManager.startScanning()
        }
    }

    fun toggleNetworkTransportMode() {
        val next = if (isInternetMode()) NetworkTransportMode.LOCAL_WIFI else NetworkTransportMode.INTERNET_P2P
        setNetworkTransportMode(next)
    }

    fun refreshLanRooms() {
        if (isInternetMode()) onlineManager.startScanning() else lanManager.startScanning()
    }

    fun createLanRoom(roomName: String, playerName: String, password: String) {
        val car = selectedCarSpec()
        if (isInternetMode()) {
            onlineManager.createRoom(roomName, playerName, password, car.id, car.paletteId)
        } else {
            lanManager.createRoom(roomName, playerName, password, car.id, car.paletteId)
        }
    }

    fun joinLanRoom(hostIp: String, tcpPort: Int, playerName: String, password: String) {
        val car = selectedCarSpec()
        if (isInternetMode()) {
            val room = lanState.value.discoveredRooms.firstOrNull { it.isOnlineRoom && (it.roomId == hostIp || it.hostUid == hostIp) }
                ?: lanState.value.discoveredRooms.firstOrNull { it.isOnlineRoom }
            if (room != null) {
                onlineManager.joinRoomByDiscovered(room, playerName, password, car.id, car.paletteId)
            }
        } else {
            lanManager.joinRoom(hostIp, tcpPort, playerName, password, car.id, car.paletteId)
        }
    }

    fun joinOnlineRoom(room: LanDiscoveredRoom, playerName: String, password: String) {
        val car = selectedCarSpec()
        onlineManager.joinRoomByDiscovered(room, playerName, password, car.id, car.paletteId)
    }

    fun joinLanRoomByCode(code: String, playerName: String, password: String) {
        val car = selectedCarSpec()
        if (isInternetMode()) {
            onlineManager.joinRoomByCode(code, playerName, password, car.id, car.paletteId)
        } else {
            lanManager.joinRoomByCode(code, playerName, password, car.id, car.paletteId)
        }
    }

    fun updateLanConfig(config: LanRoomConfig) {
        if (isInternetMode()) onlineManager.updateHostConfig(config) else lanManager.updateHostConfig(config)
    }

    fun selectLanCar(carId: String, paletteId: String?) {
        if (isInternetMode()) onlineManager.selectLocalCar(carId, paletteId) else lanManager.selectLocalCar(carId, paletteId)
    }

    fun kickLanPlayer(slotIndex: Int) {
        if (isInternetMode()) onlineManager.kickPlayer(slotIndex) else lanManager.kickPlayer(slotIndex)
    }

    fun toggleLanReady() {
        if (isInternetMode()) onlineManager.toggleClientReady() else lanManager.toggleClientReady()
    }

    fun startLanRace() {
        if (isInternetMode()) onlineManager.hostStartRace() else lanManager.hostStartRace()
    }

    fun dismissLanError() {
        if (isInternetMode()) onlineManager.clearError() else lanManager.clearError()
    }

    fun cancelLanConnect() {
        if (isInternetMode()) onlineManager.cancelPendingConnect()
    }

    fun disbandOrLeaveLanLobby() {
        lanSyncJob?.cancel()
        lanSyncJob = null
        if (isInternetMode()) onlineManager.leaveLobbyOrRace() else lanManager.leaveLobbyOrRace()
        _uiState.update { it.copy(menuStep = MenuStep.TITLE) }
        syncShowcaseToSelectedCar()
    }

    fun exitLanBrowserToTitle() {
        lanSyncJob?.cancel()
        lanSyncJob = null
        lanManager.stopAllSockets()
        onlineManager.stopAll()
        _uiState.update { it.copy(menuStep = MenuStep.TITLE) }
        syncShowcaseToSelectedCar()
    }

    fun requestLanPauseToggle() {
        if (isInternetMode()) onlineManager.requestPauseToggle() else lanManager.requestPauseToggle()
    }

    fun leaveLanRaceMidGame() {
        lanSyncJob?.cancel()
        lanSyncJob = null
        if (isInternetMode()) onlineManager.leaveLobbyOrRace() else lanManager.leaveLobbyOrRace()
        engine.clearLanRuntimeState()
        returnToHub()
    }

    fun attemptLanReconnect() {
        if (!isInternetMode()) lanManager.attemptReconnect()
    }

    fun abandonLanReconnectToMenu() {
        lanSyncJob?.cancel()
        lanSyncJob = null
        lanManager.abandonReconnect()
        onlineManager.stopAll()
        engine.clearLanRuntimeState()
        returnToHub()
    }

    fun returnLanToLobby() {
        if (lanState.value.isHost) {
            lanSyncJob?.cancel()
            lanSyncJob = null
            if (isInternetMode()) onlineManager.returnToLobbyFromRace() else lanManager.returnToLobbyFromRace()
            handleLanReturnedToLobby()
        }
    }

    private fun handleLanReturnedToLobby() {
        lanSyncJob?.cancel()
        lanSyncJob = null
        engine.clearLanRuntimeState()
        _uiState.update { it.copy(raceMode = RaceMode.LAN, menuStep = MenuStep.LAN_LOBBY) }
        syncShowcaseToSelectedCar()
        audio.setMusicTheme("menu")
        audio.setMusicSuspended(false)
    }

    fun queueLanSelectSlot(slot: Int) {
        val localIdx = engine.localPlayerIndex
        engine.selectPowerUpSlot(localIdx, slot)
        if (lanState.value.role == LanRole.CLIENT) {
            lanManager.sendClientSlotChange(slot)
        }
    }

    fun queueLanCyclePowerUp(direction: Int = 1) {
        val localIdx = engine.localPlayerIndex
        engine.cyclePowerUp(localIdx, direction)
        if (lanState.value.role == LanRole.CLIENT) {
            val afterSlot = engine.localLanActiveSlot.coerceIn(0, 2)
            lanManager.sendClientSlotChange(afterSlot)
        }
    }

    fun queueLanPowerUpTrigger(backward: Boolean?) {
        if (lanState.value.role == LanRole.CLIENT) {
            val slot = engine.localLanActiveSlot.coerceIn(0, 2)
            if (isInternetMode()) onlineManager.sendClientPowerUpFire(slot, backward)
            else lanManager.sendClientPowerUpFire(slot, backward)
        } else {
            engine.triggerPowerUp(0, backward)
        }
    }

    fun queueLanDropPowerUp() {
        if (lanState.value.role == LanRole.CLIENT) {
            val slot = engine.localLanActiveSlot.coerceIn(0, 2)
            if (isInternetMode()) onlineManager.sendClientPowerUpDrop(slot)
            else lanManager.sendClientPowerUpDrop(slot)
        } else {
            engine.dropPowerUp(0)
        }
    }

    private fun launchLanRaceOnEngine(
        config: LanRoomConfig,
        players: List<LanPlayerSlot>,
        localSlot: Int,
        isClient: Boolean,
        forcedPickupTypes: List<PowerUpType>? = null
    ) {
        lanSyncJob?.cancel()
        raceLoadJob?.cancel()
        pendingMeshesDeferred?.cancel()
        audio.setMusicSuspended(true)
        engine.releaseMenuShowcase()
        _uiState.update {
            it.copy(
                raceMode = RaceMode.LAN,
                menuStep = MenuStep.RACE_LOADING,
                raceLoadingProgress = 0.1f
            )
        }
        raceLoadJob = viewModelScope.launch(Dispatchers.Main) {
            val spec = Catalog.findTrackById(config.trackId)
            val built = withContext(Dispatchers.Default) {
                TrackMath.buildTrackData(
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
            }
            _uiState.update {
                it.copy(
                    raceMode = RaceMode.LAN,
                    selectedTrackId = spec.id,
                    laps = config.laps,
                    difficulty = config.difficulty,
                    selectedWeather = config.weather,
                    builtTrack = built,
                    pendingRevealCars = emptyList(),
                    lastBonusBreakdown = null,
                    raceLoadingProgress = 0.55f
                )
            }
            val renderer = rendererRef.get()
            if (renderer != null) {
                val ready = CompletableDeferred<Unit>()
                pendingMeshesDeferred = ready
                renderer.requestPrepareForRace(spec, built)
                withTimeoutOrNull(3000L) {
                    ready.await()
                }
                pendingMeshesDeferred = null
            }
            _uiState.update { it.copy(raceLoadingProgress = 0.92f) }
            engine.startLanRace(
                config = config,
                players = players,
                localSlot = localSlot,
                isClient = isClient,
                prebuiltSpec = spec,
                prebuiltTrackData = built,
                forcedPickupTypes = forcedPickupTypes
            )
            _uiState.update { it.copy(raceLoadingProgress = 1f) }
            startLanSyncLoop(isClient)
            delay(140L)
            audio.setMusicTheme(spec.id)
            audio.setMusicSuspended(false)
        }
    }

    private fun startLanSyncLoop(isClient: Boolean) {
        lanSyncJob?.cancel()
        lastLanSentInput = LanInputFrame()
        lanSyncJob = viewModelScope.launch(Dispatchers.IO) {
            var idleTick = 0
            var hostTick = 0
            while (isActive && _uiState.value.raceMode == RaceMode.LAN && lanState.value.role != LanRole.NONE) {
                if (engine.raceMode == RaceMode.LAN && !engine.showcaseMode) {
                    if (isClient) {
                        val frame = engine.consumeLocalLanInput()
                        val changed = kotlin.math.abs(frame.steer - lastLanSentInput.steer) > 0.03f ||
                            kotlin.math.abs(frame.throttle - lastLanSentInput.throttle) > 0.03f ||
                            kotlin.math.abs(frame.brake - lastLanSentInput.brake) > 0.03f ||
                            frame.drift != lastLanSentInput.drift ||
                            frame.activeSlot != lastLanSentInput.activeSlot
                        if (changed || idleTick >= 1) {
                            if (isInternetMode()) onlineManager.sendClientInput(frame)
                            else lanManager.sendClientInput(frame)
                            lastLanSentInput = frame
                            idleTick = 0
                        } else {
                            idleTick++
                        }
                    } else if (engine.phase == GamePhase.PLAYING || engine.phase == GamePhase.PAUSED || engine.phase == GamePhase.FINISHING) {
                        val includeWorld = engine.shouldSendLanWorldSnapshot(hostTick)
                        val snap = engine.requestLatestHostLanSnapshot(includeWorld = includeWorld)
                        if (snap != null) {
                            if (isInternetMode()) onlineManager.broadcastRaceSnapshot(snap, includeWorld = includeWorld)
                            else lanManager.broadcastRaceSnapshot(snap, includeWorld = includeWorld)
                        }
                        hostTick++
                    }
                }
                delay(20L) // ~50Hz non-blocking async binary sync
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        lanSyncJob?.cancel()
        lanManager.stopAllSockets()
        onlineManager.stopAll()
        haptics.cancel()
        audio.dispose()
    }
}
