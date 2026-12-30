package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.combatroad.game.CareerMissions
import com.example.combatroad.game.Catalog
import com.example.combatroad.gl.CombatRoadSurfaceView
import com.example.combatroad.model.GamePhase
import com.example.combatroad.model.MenuStep
import com.example.combatroad.model.RaceMode
import com.example.combatroad.util.CrashReporter
import com.example.combatroad.util.GitHubUpdater
import com.example.combatroad.util.UpdateState
import com.example.combatroad.viewmodel.GameViewModel
import com.example.combatroad.viewmodel.GamepadNavDirection
import androidx.credentials.CredentialManager
import com.example.combatroad.firebase.attemptAutoSignIn
import com.example.combatroad.firebase.findActivity
import com.example.combatroad.firebase.safeFirebaseAuth
import com.example.ui.hud.LanNetworkPingBadge
import com.example.ui.hud.RacingHudOverlay
import com.example.ui.hud.SplitScreenHudOverlay
import com.example.ui.menus.*
import com.example.ui.theme.CombatColors
import com.example.ui.theme.CombatRoadTheme
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.google.firebase.auth.FirebaseAuth
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()
    @Volatile private var lastDpadKeyMs: Long = 0L
    @Volatile private var lastDpadMenuEmitMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(applicationContext)
        enableEdgeToEdge()
        configureImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            CombatRoadTheme {
                CombatRoadAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveMode()
        }
    }

    private fun configureImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun normalizeGamepadKeyCode(keyCode: Int, event: KeyEvent): Int {
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (!isGamepad) return keyCode
        val vendorId = event.device?.vendorId ?: 0
        // Nintendo Switch Pro/Joy-Con (vendor 0x057e) report label-mapped A/B and X/Y swapped
        // relative to PlayStation (Xis/Bola/Quadrado/Triângulo) and Xbox 360 physical positions.
        if (vendorId == 0x057e) {
            return when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A // Bottom physical (Xis)
                KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B // Right physical (Bola)
                KeyEvent.KEYCODE_BUTTON_Y -> KeyEvent.KEYCODE_BUTTON_X // Left physical (Quadrado)
                KeyEvent.KEYCODE_BUTTON_X -> KeyEvent.KEYCODE_BUTTON_Y // Top physical (Triângulo)
                else -> keyCode
            }
        }
        // Generic USB PlayStation-style adapters (DragonRise/ShanWan/Twin-USB/PS2-USB):
        // BUTTON_1 = Triângulo (top), BUTTON_2 = Bola (right),
        // BUTTON_3 = Xis (bottom), BUTTON_4 = Quadrado (left).
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_1 -> KeyEvent.KEYCODE_BUTTON_Y
            KeyEvent.KEYCODE_BUTTON_2 -> KeyEvent.KEYCODE_BUTTON_B
            KeyEvent.KEYCODE_BUTTON_3 -> KeyEvent.KEYCODE_BUTTON_A
            KeyEvent.KEYCODE_BUTTON_4 -> KeyEvent.KEYCODE_BUTTON_X
            KeyEvent.KEYCODE_BUTTON_5 -> KeyEvent.KEYCODE_BUTTON_L1
            KeyEvent.KEYCODE_BUTTON_6 -> KeyEvent.KEYCODE_BUTTON_R1
            KeyEvent.KEYCODE_BUTTON_7 -> KeyEvent.KEYCODE_BUTTON_L2
            KeyEvent.KEYCODE_BUTTON_8 -> KeyEvent.KEYCODE_BUTTON_R2
            KeyEvent.KEYCODE_BUTTON_9 -> KeyEvent.KEYCODE_BUTTON_SELECT
            KeyEvent.KEYCODE_BUTTON_10 -> KeyEvent.KEYCODE_BUTTON_START
            else -> keyCode
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            val isTouch = ev.isFromSource(InputDevice.SOURCE_TOUCHSCREEN) ||
                ev.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER ||
                ev.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS
            if (isTouch) {
                viewModel.setUsingGamepad(false)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val normCode = normalizeGamepadKeyCode(event.keyCode, event)
        val isDpad = normCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            normCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
            normCode == KeyEvent.KEYCODE_DPAD_UP ||
            normCode == KeyEvent.KEYCODE_DPAD_DOWN
        val isGamepadKey = isDpad ||
            normCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (isGamepadKey) {
                viewModel.setUsingGamepad(true)
                if (event.deviceId > 0) viewModel.onGamepadDeviceSeen(event.deviceId)
            }
            if (isDpad) {
                val now = SystemClock.elapsedRealtime()
                lastDpadKeyMs = now
                // Throttle key repeats for menus/carousels so holding D-Pad steps cleanly 1-by-1
                if (event.repeatCount > 0 && now - lastDpadMenuEmitMs < 240L) {
                    if (viewModel.isGenericGamepadMenu()) return true
                }
                lastDpadMenuEmitMs = now
            }
            if (event.repeatCount == 0 || isDpad) {
                val handled = viewModel.onHardwareKeyDown(normCode, event)
                if (handled && (normCode == KeyEvent.KEYCODE_VOLUME_UP || normCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
                    viewModel.uiState.value.cheatNotice?.let { msg ->
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                }
                if (handled) return true
            }
            if (normCode == KeyEvent.KEYCODE_BUTTON_A && viewModel.shouldTranslateButtonAToConfirm()) {
                val synthetic = KeyEvent(
                    event.downTime, event.eventTime, KeyEvent.ACTION_DOWN,
                    KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState,
                    event.deviceId, event.scanCode, event.flags, event.source
                )
                return super.dispatchKeyEvent(synthetic)
            }
            if (isDpad && viewModel.isGenericGamepadMenu()) {
                val handled = super.dispatchKeyEvent(event)
                if (!handled) {
                    val dir = when (normCode) {
                        KeyEvent.KEYCODE_DPAD_UP -> GamepadNavDirection.UP
                        KeyEvent.KEYCODE_DPAD_DOWN -> GamepadNavDirection.DOWN
                        KeyEvent.KEYCODE_DPAD_LEFT -> GamepadNavDirection.LEFT
                        else -> GamepadNavDirection.RIGHT
                    }
                    viewModel.emitMenuFocusDirection(dir)
                    return true
                }
                return true
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            if (viewModel.onHardwareKeyUp(normCode)) return true
            if (normCode == KeyEvent.KEYCODE_BUTTON_A && viewModel.shouldTranslateButtonAToConfirm()) {
                val synthetic = KeyEvent(
                    event.downTime, event.eventTime, KeyEvent.ACTION_UP,
                    KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState,
                    event.deviceId, event.scanCode, event.flags, event.source
                )
                return super.dispatchKeyEvent(synthetic)
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val src = event.source
        val isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (src and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
        if (isJoystick && event.action == MotionEvent.ACTION_MOVE) {
            val rawX = event.getAxisValue(MotionEvent.AXIS_X)
            val rawY = event.getAxisValue(MotionEvent.AXIS_Y)
            val steer = if (abs(rawX) < 0.14f) 0f else rawX
            val moveY = if (abs(rawY) < 0.14f) 0f else rawY
            val rt = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
                .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_GAS))
            val lt = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
                .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_BRAKE))
            val zAxis = event.getAxisValue(MotionEvent.AXIS_Z)
            val rzAxis = event.getAxisValue(MotionEvent.AXIS_RZ)
            val rxAxis = event.getAxisValue(MotionEvent.AXIS_RX)
            val ryAxis = event.getAxisValue(MotionEvent.AXIS_RY)
            val rightX = if (abs(zAxis) > 0.05f) zAxis else rxAxis
            val rightY = if (abs(rzAxis) > 0.05f) rzAxis else ryAxis
            val suppressHat = (SystemClock.elapsedRealtime() - lastDpadKeyMs) < 240L
            val hatX = if (suppressHat) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = if (suppressHat) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val hasMeaningfulAxis = abs(steer) > 0f || abs(moveY) > 0f || rt > 0.1f || lt > 0.1f ||
                abs(rightX) > 0.15f || abs(rightY) > 0.15f || abs(hatX) > 0.35f || abs(hatY) > 0.35f
            if (hasMeaningfulAxis) {
                viewModel.setUsingGamepad(true)
                if (event.deviceId > 0) viewModel.onGamepadDeviceSeen(event.deviceId)
            }
            viewModel.onGamepadAxis(steer, rt, lt, rightX, rightY, hatX, hatY, moveY)
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}

@Composable
fun CombatRoadAppRoot(viewModel: GameViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lanState by viewModel.lanState.collectAsStateWithLifecycle()
    val hud by viewModel.hudSnapshot.collectAsStateWithLifecycle()
    val currentFps by viewModel.currentFps.collectAsStateWithLifecycle()
    val isUsingGamepad by viewModel.isUsingGamepad.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var lastCrashReport by remember { mutableStateOf(CrashReporter.consumeLastCrash(context)) }
    var showExitConfirm by remember { mutableStateOf(false) }
    val updateState by GitHubUpdater.state.collectAsStateWithLifecycle()
    val appScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val firebaseAuth = remember(context) { safeFirebaseAuth(context) }
    var currentFirebaseUser by remember { mutableStateOf(firebaseAuth?.currentUser) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentFirebaseUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentFirebaseUser = firebaseAuth?.currentUser },
            onUnauthenticated = {},
            scope = appScope
        )
    }

    LaunchedEffect(Unit) {
        GitHubUpdater.checkOnAppOpen(context)
    }

    val portraitMode = uiState.graphicsSettings.portraitMode
    LaunchedEffect(portraitMode, context) {
        val act = context as? android.app.Activity ?: return@LaunchedEffect
        val targetOrientation = if (act.isInMultiWindowMode) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else if (portraitMode) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        if (act.requestedOrientation != targetOrientation) {
            act.requestedOrientation = targetOrientation
        }
    }

    LaunchedEffect(viewModel, focusManager) {
        viewModel.gamepadFocusEvents.collect { dir ->
            val fd = when (dir) {
                GamepadNavDirection.UP -> FocusDirection.Up
                GamepadNavDirection.DOWN -> FocusDirection.Down
                GamepadNavDirection.LEFT -> FocusDirection.Left
                GamepadNavDirection.RIGHT -> FocusDirection.Right
            }
            val moved = focusManager.moveFocus(fd)
            if (!moved) {
                // Fallback when no element holds focus yet
                focusManager.moveFocus(FocusDirection.Next)
            }
        }
    }

    var surfaceViewRef by remember { mutableStateOf<CombatRoadSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner, surfaceViewRef) {
        var glPaused = false
        val hostActivity = context.findActivity()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hostActivity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    if (glPaused) {
                        surfaceViewRef?.exitBatterySaver()
                        glPaused = false
                    }
                    viewModel.onHostResume()
                    GitHubUpdater.resumePendingInstallIfAllowed(context)
                    GitHubUpdater.checkOnAppOpen(context)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    viewModel.onHostPause()
                    surfaceViewRef?.enterBatterySaver()
                    glPaused = true
                }
                Lifecycle.Event.ON_STOP -> {
                    hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    if (!glPaused) {
                        surfaceViewRef?.enterBatterySaver()
                        glPaused = true
                    }
                    GitHubUpdater.onAppBackgrounded()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    surfaceViewRef?.releaseGl()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val selectedCar = remember(uiState.selectedCarId, uiState.careerRecords.selectedPalettesByCar) {
        viewModel.selectedCarSpec()
    }
    val selectedTrack = remember(uiState.selectedTrackId) {
        Catalog.findTrackById(uiState.selectedTrackId)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Native OpenGL ES 3.0 Renderer View
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                CombatRoadSurfaceView(ctx, viewModel.engine).also { glView ->
                    viewModel.attachRenderer(glView.renderer)
                    surfaceViewRef = glView
                }
            }
        )

        // 2. Compose Overlay Layer (Menus vs Race HUD vs Modals)
        when (hud.phase) {
            GamePhase.TITLE -> {
                AnimatedContent(
                    targetState = uiState.menuStep,
                    transitionSpec = {
                        when {
                            initialState == MenuStep.TAP_TO_START && targetState == MenuStep.TITLE -> {
                                (fadeIn(tween(460, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(460, easing = FastOutSlowInEasing)) { -it / 5 } +
                                    scaleIn(tween(460, easing = FastOutSlowInEasing), initialScale = 0.96f))
                                    .togetherWith(
                                        fadeOut(tween(260)) + scaleOut(tween(280), targetScale = 1.04f)
                                    )
                            }
                            initialState == MenuStep.LOADING && targetState == MenuStep.TAP_TO_START -> {
                                (fadeIn(tween(520)) + scaleIn(tween(520), initialScale = 1.05f))
                                    .togetherWith(fadeOut(tween(340)))
                            }
                            targetState == MenuStep.RACE_LOADING -> {
                                (fadeIn(tween(320)) + scaleIn(tween(360), initialScale = 1.04f))
                                    .togetherWith(fadeOut(tween(240)))
                            }
                            else -> {
                                val backToTitle = targetState == MenuStep.TITLE && initialState != MenuStep.TAP_TO_START
                                val backStep = backToTitle ||
                                    (initialState == MenuStep.STEP_TRACK && targetState == MenuStep.STEP_CAR) ||
                                    (initialState == MenuStep.SPLIT_CAR_SELECT && targetState == MenuStep.SPLIT_SETUP)
                                val dir = if (backStep) -1 else 1
                                (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { dir * it / 6 } +
                                    scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 0.97f))
                                    .togetherWith(
                                        fadeOut(tween(200)) +
                                            slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -dir * it / 8 } +
                                            scaleOut(tween(220), targetScale = 0.985f)
                                    )
                            }
                        }
                    },
                    label = "menu_step_transition"
                ) { step ->
                    when (step) {
                        MenuStep.LOADING -> {
                            LoadingScreenOverlay(
                                onLoadingFinished = { viewModel.completeLoading() }
                            )
                        }
                        MenuStep.RACE_LOADING -> {
                            LoadingScreenOverlay(
                                onLoadingFinished = {},
                                externalProgress = uiState.raceLoadingProgress
                            )
                        }
                        MenuStep.TAP_TO_START -> {
                            TapToStartOverlay(
                                onTapToStart = { viewModel.enterMainMenuFromTap() }
                            )
                        }
                        MenuStep.TITLE -> {
                            val titleCar = uiState.menuShowcaseCar ?: selectedCar
                            TitleMenuOverlay(
                                selectedCar = titleCar,
                                cashBalance = uiState.careerRecords.cashBalance,
                                cheatNotice = uiState.cheatNotice,
                                focusedIndex = uiState.titleMenuFocusIndex,
                                isCarRevealed = if (uiState.menuShowcaseCar != null) true else viewModel.isCarRevealed(selectedCar.id),
                                onFocusedIndexChange = { viewModel.setTitleMenuFocusIndex(it) },
                                onOrbitShowcase = { dx, dy ->
                                    viewModel.engine.rotateShowcase(-dx * 0.008f, dy * 0.005f)
                                },
                                onQuickRace = { viewModel.openQuickRaceRandomizer() },
                                onOpenCareer = { viewModel.openMode(RaceMode.CAREER) },
                                onOpenStreetRace = { viewModel.openMode(RaceMode.STREET) },
                                onOpenMultiplayer = { viewModel.openMode(RaceMode.SPLIT) },
                                onOpenLan = { viewModel.openLanLocalMode() },
                                onOpenOnline = { viewModel.openOnlineMode() },
                                onOpenStore = { viewModel.setMenuStep(MenuStep.STORE) },
                                onOpenOptions = { viewModel.setMenuStep(MenuStep.OPTIONS) },
                                onOpenCloud = { viewModel.setMenuStep(MenuStep.CLOUD) },
                                isCloudSignedIn = currentFirebaseUser != null,
                                onDismissCheat = { viewModel.dismissCheatNotice() }
                            )
                        }
                        MenuStep.STORE -> {
                            StoreOverlay(
                                career = uiState.careerRecords,
                                onOrbitShowcase = { dx, dy ->
                                    viewModel.engine.rotateShowcase(-dx * 0.008f, dy * 0.005f)
                                },
                                onBuyBundle = { bundle -> viewModel.buyCarBundleWithCash(bundle) },
                                onBuyPoints = { pack -> viewModel.buyPointPackWithCash(pack) },
                                onBuyCheatPass = { viewModel.buyCheatPassWithCash() },
                                onBack = { viewModel.setMenuStep(MenuStep.TITLE) },
                                menuGamepadActions = viewModel.menuGamepadActions
                            )
                        }
                        MenuStep.OPTIONS -> {
                            OptionsMenuOverlay(
                                graphicsSettings = uiState.graphicsSettings,
                                maxSupportedMsaa = uiState.maxSupportedMsaa,
                                currentFps = currentFps,
                                musicVolume = uiState.musicVolume,
                                sfxVolume = uiState.sfxVolume,
                                muted = uiState.muted,
                                musicMuted = uiState.musicMuted,
                                audioSettings = uiState.audioSettings,
                                touchMode = uiState.touchMode,
                                autoAccelerate = uiState.autoAccelerate,
                                rearviewEnabled = uiState.rearviewEnabled,
                                controlSettings = uiState.controlSettings,
                                career = uiState.careerRecords,
                                codesUnlocked = uiState.codesMenuUnlocked,
                                cheatNotice = uiState.cheatNotice,
                                onOrbitShowcase = { dx, dy ->
                                    viewModel.engine.rotateShowcase(-dx * 0.008f, dy * 0.005f)
                                },
                                onSelectQuality = { viewModel.selectGraphicsQuality(it) },
                                onSelectAntiAliasing = { viewModel.selectAntiAliasing(it) },
                                onToggleShowFps = { viewModel.toggleShowFps() },
                                onTogglePortraitMode = { viewModel.togglePortraitMode() },
                                onMusicVolumeChange = { viewModel.setMusicVolume(it) },
                                onSfxVolumeChange = { viewModel.setSfxVolume(it) },
                                onToggleMusicMute = { viewModel.toggleMusicMute() },
                                onToggleMute = { viewModel.toggleMute() },
                                onSelectMenuMusic = { viewModel.selectMenuMusic(it) },
                                onSelectPowerUpPack = { viewModel.selectPowerUpSfxPack(it) },
                                onSelectCollisionPack = { viewModel.selectCollisionSfxPack(it) },
                                onPreviewPowerUp = { viewModel.previewPowerUpSfx(it) },
                                onPreviewPickup = { viewModel.audio.playPickup() },
                                onPreviewCollision = { viewModel.previewCollisionSfx(it) },
                                onCycleTouchMode = { viewModel.cycleTouchMode() },
                                onSelectTouchMode = { viewModel.selectTouchMode(it) },
                                onToggleAutoAccelerate = { viewModel.toggleAutoAccelerate() },
                                onToggleRearview = { viewModel.toggleRearview() },
                                onSetTiltSensitivity = { viewModel.setTiltSensitivity(it) },
                                onSetTiltDeadzone = { viewModel.setTiltDeadzone(it) },
                                onToggleTiltInvert = { viewModel.toggleTiltInvert() },
                                onSelectTiltLayout = { viewModel.selectTiltLayout(it) },
                                onToggleShowPowerUpControls = { viewModel.toggleShowPowerUpControls() },
                                onToggleShowBrakeControl = { viewModel.toggleShowBrakeControl() },
                                onToggleShowDriftControl = { viewModel.toggleShowDriftControl() },
                                onToggleVibration = { viewModel.toggleVibration() },
                                onSetVibrationStrength = { viewModel.setVibrationStrength(it) },
                                onPreviewVibration = { viewModel.previewVibration() },
                                onCreditsCompleted = { viewModel.unlockCodesMenu() },
                                onApplyCheatCode = { code -> viewModel.applyCheatCode(code) },
                                onClearDataKeepProgress = { viewModel.clearDataKeepingProgress() },
                                onBack = { viewModel.setMenuStep(MenuStep.TITLE) },
                                menuGamepadActions = viewModel.menuGamepadActions
                            )
                        }
                        MenuStep.HUB -> {
                            ModeHubOverlay(
                                career = uiState.careerRecords,
                                onSelectMode = { mode -> viewModel.openMode(mode) },
                                onOpenRecords = { viewModel.setMenuStep(MenuStep.RECORDS) },
                                onBackToTitle = { viewModel.setMenuStep(MenuStep.TITLE) }
                            )
                        }
                        MenuStep.STEP_CAR -> {
                            CarSelectOverlay(
                                raceMode = uiState.raceMode,
                                selectedCategory = uiState.selectedCategory,
                                selectedCar = selectedCar,
                                careerPoints = uiState.careerRecords.careerPoints,
                                cashBalance = uiState.careerRecords.cashBalance,
                                careerRecords = uiState.careerRecords,
                                focusZone = uiState.carSelectFocusZone,
                                externalFeedback = uiState.carUnlockFeedback,
                                unlockedCheck = { id -> viewModel.isCarUnlocked(id) },
                                revealedCheck = { id -> viewModel.isCarRevealed(id) },
                                onOrbitShowcase = { dx, dy ->
                                    viewModel.engine.rotateShowcase(-dx * 0.008f, dy * 0.005f)
                                },
                                onSelectCategory = { cat -> viewModel.selectCategory(cat) },
                                onSelectCar = { carId -> viewModel.selectCar(carId) },
                                onSelectPalette = { carId, palId -> viewModel.selectCarPalette(carId, palId) },
                                onUnlockWithPoints = { carId -> viewModel.unlockCarWithPoints(carId) },
                                onUnlockWithCash = { carId -> viewModel.unlockCarWithCash(carId) },
                                onBack = { viewModel.setMenuStep(MenuStep.TITLE) },
                                onNext = { viewModel.setMenuStep(MenuStep.STEP_TRACK) }
                            )
                        }
                        MenuStep.STEP_TRACK -> {
                            TrackSelectOverlay(
                                raceMode = uiState.raceMode,
                                selectedCar = selectedCar,
                                selectedTrack = selectedTrack,
                                builtTrack = uiState.builtTrack,
                                laps = uiState.laps,
                                difficulty = uiState.difficulty,
                                selectedWeather = uiState.selectedWeather,
                                trafficEnabled = uiState.trafficEnabled,
                                policeEnabled = uiState.policeEnabled,
                                animalsEnabled = uiState.animalsEnabled,
                                career = uiState.careerRecords,
                                onSelectTrack = { id -> viewModel.selectTrack(id) },
                                onSetLaps = { l -> viewModel.setLaps(l) },
                                onSetDifficulty = { d -> viewModel.setDifficulty(d) },
                                onSetWeather = { w -> viewModel.setWeather(w) },
                                onToggleTraffic = { viewModel.toggleTraffic() },
                                onTogglePolice = { viewModel.togglePolice() },
                                onToggleAnimals = { viewModel.toggleAnimals() },
                                onBack = { viewModel.setMenuStep(MenuStep.STEP_CAR) },
                                onStartRace = { viewModel.startConfiguredRace() }
                            )
                        }
                        MenuStep.SPLIT_SETUP -> {
                            SplitSetupOverlay(
                                config = uiState.splitConfig,
                                builtTrack = uiState.builtTrack,
                                onChangeConfig = { cfg -> viewModel.updateSplitConfig(cfg) },
                                onBack = { viewModel.setMenuStep(MenuStep.TITLE) },
                                onNext = { viewModel.setMenuStep(MenuStep.SPLIT_CAR_SELECT) }
                            )
                        }
                        MenuStep.SPLIT_CAR_SELECT -> {
                            SplitCarSelectOverlay(
                                config = uiState.splitConfig,
                                focusedPlayerIndex = uiState.splitCarFocusPlayerIndex,
                                onFocusPlayer = { idx -> viewModel.selectSplitCarFocusPlayer(idx) },
                                onChangeConfig = { cfg -> viewModel.updateSplitConfig(cfg) },
                                onBackToSetup = { viewModel.setMenuStep(MenuStep.SPLIT_SETUP) },
                                onStartSplitRace = { viewModel.startSplitScreenRace() }
                            )
                        }
                        MenuStep.LAN_LOBBY -> {
                            LanLobbyOverlay(
                                lanState = lanState,
                                onCreateRoom = { rn, pn, pw -> viewModel.createLanRoom(rn, pn, pw) },
                                onJoinRoom = { ip, port, pn, pw -> viewModel.joinLanRoom(ip, port, pn, pw) },
                                onJoinOnlineRoom = { room, pn, pw -> viewModel.joinOnlineRoom(room, pn, pw) },
                                onJoinByCode = { code, pn, pw -> viewModel.joinLanRoomByCode(code, pn, pw) },
                                onRefreshScan = { viewModel.refreshLanRooms() },
                                onToggleTransportMode = { viewModel.toggleNetworkTransportMode() },
                                onOpenCloudSignIn = { viewModel.setMenuStep(MenuStep.CLOUD) },
                                onUpdateConfig = { cfg -> viewModel.updateLanConfig(cfg) },
                                onSelectCar = { cid, pid -> viewModel.selectLanCar(cid, pid) },
                                onKickPlayer = { slot -> viewModel.kickLanPlayer(slot) },
                                onToggleReady = { viewModel.toggleLanReady() },
                                onStartRace = { viewModel.startLanRace() },
                                onDisbandOrLeave = { viewModel.disbandOrLeaveLanLobby() },
                                onCancelConnect = { viewModel.cancelLanConnect() },
                                onDismissError = { viewModel.dismissLanError() },
                                onBack = { viewModel.exitLanBrowserToTitle() },
                                menuGamepadActions = viewModel.menuGamepadActions
                            )
                        }
                        MenuStep.RECORDS -> {
                            RecordsOverlay(
                                career = uiState.careerRecords,
                                cheatNotice = uiState.cheatNotice,
                                onApplyCheatCode = { code -> viewModel.applyCheatCode(code) },
                                onBack = { viewModel.setMenuStep(MenuStep.TITLE) },
                                onQuickStart = { viewModel.openQuickRaceRandomizer() }
                            )
                        }
                        MenuStep.CLOUD -> {
                            CloudSyncOverlay(
                                localCareer = uiState.careerRecords,
                                onApplyMergedCareer = { merged -> viewModel.applyCloudCareerRecords(merged) },
                                onBack = { viewModel.setMenuStep(MenuStep.TITLE) }
                            )
                        }
                        MenuStep.QUICK_RANDOM -> {
                            val preview = uiState.quickRacePreview
                            LaunchedEffect(preview == null) {
                                if (preview == null) viewModel.openQuickRaceRandomizer()
                            }
                            if (preview != null) {
                                QuickRaceOverlay(
                                    preview = preview,
                                    onOrbitShowcase = { dx, dy ->
                                        viewModel.engine.rotateShowcase(-dx * 0.008f, dy * 0.005f)
                                    },
                                    onReroll = { viewModel.rerollQuickRace() },
                                    onStartRace = { viewModel.confirmStartQuickRace() },
                                    onBack = { viewModel.setMenuStep(MenuStep.TITLE) }
                                )
                            }
                        }
                    }
                }
            }

            GamePhase.PLAYING, GamePhase.PAUSED, GamePhase.FINISHING -> {
                if (hud.isSplitScreen) {
                    SplitScreenHudOverlay(
                        hud = hud,
                        builtTrack = uiState.builtTrack,
                        trackSpec = selectedTrack,
                        splitConfig = uiState.splitConfig,
                        touchStates = viewModel.engine.touchStates,
                        isUsingGamepad = isUsingGamepad,
                        onTapBlurBag = { nx, ny, pIdx ->
                            viewModel.engine.handleMirrorOrBagTap(nx, ny, pIdx)
                            true
                        },
                        onCycleCamera = { pIdx -> viewModel.engine.cycleCamera(pIdx) },
                        onTogglePause = { viewModel.engine.togglePause() }
                    )
                } else {
                    RacingHudOverlay(
                        hud = hud,
                        builtTrack = uiState.builtTrack,
                        trackSpec = selectedTrack,
                        touchMode = uiState.touchMode,
                        autoAccelerate = uiState.autoAccelerate,
                        rearviewEnabled = uiState.rearviewEnabled,
                        controlSettings = uiState.controlSettings,
                        touchState = viewModel.engine.touchStates[0],
                        isUsingGamepad = isUsingGamepad,
                        onCalibrateHaptic = { viewModel.previewVibration() },
                        onUpdateMirrorRect = { rect -> viewModel.engine.mirrorRectPx = rect },
                        onTapBlurBag = { nx, ny ->
                            val hit = hud.slots.any { s ->
                                s.visible && s.type != null &&
                                    kotlin.math.hypot((nx - s.normX).toDouble(), (ny - s.normY).toDouble()) < 0.11
                            }
                            if (hit) {
                                viewModel.engine.handleMirrorOrBagTap(nx, ny, 0)
                                true
                            } else false
                        },
                        onSelectPowerUpSlot = { slot -> viewModel.queueLanSelectSlot(slot) },
                        onFirePowerUp = { back -> viewModel.queueLanPowerUpTrigger(back) },
                        onDropPowerUp = { viewModel.queueLanDropPowerUp() },
                        onCycleSlot = { viewModel.queueLanCyclePowerUp() },
                        onCycleSlotDir = { dir -> viewModel.queueLanCyclePowerUp(dir) },
                        onCycleCamera = { viewModel.engine.cycleCamera(0) },
                        onTogglePause = {
                            if (uiState.raceMode == RaceMode.LAN) viewModel.requestLanPauseToggle()
                            else viewModel.engine.togglePause()
                        }
                    )
                }

                // Floating LAN status banner (compact & translucent so it never obscures the view)
                hud.lanStatusBanner?.let { banner ->
                    Text(
                        text = banner,
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 44.dp)
                            .background(Color(0x5A0A1526), RoundedCornerShape(8.dp))
                            .border(0.9.dp, Color(0xFF22D3EE).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                if (uiState.raceMode == RaceMode.LAN && lanState.canReconnect) {
                    LanReconnectOverlay(
                        lanState = lanState,
                        onReconnect = { viewModel.attemptLanReconnect() },
                        onExitToMenu = { viewModel.abandonLanReconnectToMenu() }
                    )
                } else {
                    AnimatedVisibility(
                        visible = hud.phase == GamePhase.PAUSED,
                        enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                            scaleIn(spring(dampingRatio = 0.72f, stiffness = 620f), initialScale = 0.92f),
                        exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.95f)
                    ) {
                        val isLan = uiState.raceMode == RaceMode.LAN
                        PauseModalOverlay(
                            cameraMode = hud.cameraMode,
                            muted = uiState.muted,
                            musicMuted = uiState.musicMuted,
                            musicVolume = uiState.musicVolume,
                            sfxVolume = uiState.sfxVolume,
                            touchMode = uiState.touchMode,
                            autoAccelerate = uiState.autoAccelerate,
                            rearviewEnabled = uiState.rearviewEnabled,
                            vibrationEnabled = uiState.audioSettings.vibrationEnabled,
                            isSplitScreen = hud.isSplitScreen,
                            powerUpSfxPack = uiState.audioSettings.powerUpSfxPack,
                            collisionSfxPack = uiState.audioSettings.collisionSfxPack,
                            onCycleCamera = { viewModel.engine.cycleCamera(0) },
                            onToggleMute = { viewModel.toggleMute() },
                            onToggleMusicMute = { viewModel.toggleMusicMute() },
                            onMusicVolumeChange = { viewModel.setMusicVolume(it) },
                            onSfxVolumeChange = { viewModel.setSfxVolume(it) },
                            onCyclePowerUpPack = {
                                viewModel.selectPowerUpSfxPack(uiState.audioSettings.powerUpSfxPack.next())
                            },
                            onCycleCollisionPack = {
                                viewModel.selectCollisionSfxPack(uiState.audioSettings.collisionSfxPack.next())
                            },
                            onCycleTouchMode = { viewModel.cycleTouchMode() },
                            onToggleAutoAccelerate = { viewModel.toggleAutoAccelerate() },
                            onToggleRearview = { viewModel.toggleRearview() },
                            onToggleVibration = { viewModel.toggleVibration() },
                            graphicsSummary = "${uiState.graphicsSettings.quality.label} · ${uiState.graphicsSettings.antiAliasing.label}",
                            onOpenGraphics = { viewModel.setGraphicsModalVisible(true) },
                            onResume = {
                                if (isLan) viewModel.requestLanPauseToggle()
                                else viewModel.engine.togglePause()
                            },
                            onRestart = { viewModel.restartCurrentRace() },
                            onBackToHub = { viewModel.returnToHub() },
                            isLanMode = isLan,
                            isLanHost = lanState.isHost,
                            pausedByName = hud.pausedByName ?: lanState.pausedByName,
                            onDisbandLanRoom = { viewModel.leaveLanRaceMidGame() },
                            onLeaveLanRace = { viewModel.leaveLanRaceMidGame() }
                        )
                    }
                    if (hud.phase == GamePhase.FINISHING) {
                    FinishCelebrationOverlay(
                        hud = hud,
                        trackName = selectedTrack.name,
                        onSkipToResults = { viewModel.engine.skipFinishCelebration() }
                    )
                    }
                }
            }

            GamePhase.GAMEOVER -> {
                if (uiState.pendingRevealCars.isNotEmpty()) {
                    CarUnlockRevealOverlay(
                        cars = uiState.pendingRevealCars,
                        onComplete = { viewModel.dismissRevealCars() }
                    )
                } else {
                    val nextCareerTrack = if (uiState.raceMode == RaceMode.CAREER) {
                        CareerMissions.getNextCareerTrack(uiState.selectedTrackId)
                    } else null

                    ResultsModalOverlay(
                        hud = hud,
                        trackName = selectedTrack.name,
                        raceMode = uiState.raceMode,
                        earnedCareerPoints = uiState.lastEarnedCareerPoints,
                        newlyUnlockedCarNames = uiState.newlyUnlockedCarNames,
                        careerStageResult = uiState.lastCareerStageResult,
                        nextCareerTrackName = nextCareerTrack?.name,
                        tournament = uiState.tournamentState,
                        bonusBreakdown = uiState.lastBonusBreakdown,
                        onNextCupStage = { viewModel.startNextTournamentStage() },
                        onNextCareerStage = { viewModel.startNextCareerStage() },
                        onRestart = { viewModel.restartCurrentRace() },
                        onBackToHub = { viewModel.returnToHub() },
                        isLanHost = lanState.isHost,
                        onReturnLanToLobby = { viewModel.returnLanToLobby() },
                        onLeaveLanRoom = { viewModel.leaveLanRaceMidGame() }
                    )
                }
            }
        }

        // 3. Optional Live FPS Counter Pill (tiny non-intrusive badge)
        if (uiState.graphicsSettings.showFps && currentFps > 0) {
            val fpsColor = when {
                currentFps >= 52 -> Color(0xFF34D399)
                currentFps >= 30 -> Color(0xFFFBBF24)
                else -> Color(0xFFF87171)
            }
            Text(
                text = "$currentFps FPS · ${uiState.graphicsSettings.quality.label}",
                color = fpsColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 10.dp)
                    .background(Color(0xB8040814), RoundedCornerShape(6.dp))
                    .border(1.dp, fpsColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        // 3b. Live LAN Ping & Signal Bars (active whenever connected to any peer; disappears otherwise)
        val isRacingActive = hud.phase == GamePhase.PLAYING
        LanNetworkPingBadge(
            visible = lanState.isConnectedToPeers,
            pingMs = lanState.pingMs,
            modifier = if (isRacingActive) {
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 80.dp)
            } else {
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp)
            }
        )

        // 4. Graphics Settings Modal Overlay
        if (uiState.showGraphicsModal) {
            GraphicsSettingsModalOverlay(
                settings = uiState.graphicsSettings,
                maxSupportedMsaa = uiState.maxSupportedMsaa,
                currentFps = currentFps,
                onSelectQuality = { viewModel.selectGraphicsQuality(it) },
                onSelectAntiAliasing = { viewModel.selectAntiAliasing(it) },
                onToggleShowFps = { viewModel.toggleShowFps() },
                onTogglePortraitMode = { viewModel.togglePortraitMode() },
                onDismiss = { viewModel.setGraphicsModalVisible(false) }
            )
        }

        // 5. Last crash diagnostic dialog (shown once after an unexpected close)
        lastCrashReport?.let { report ->
            AlertDialog(
                onDismissRequest = { lastCrashReport = null },
                title = { Text("Diagnóstico de Erro") },
                text = {
                    Text(
                        text = report,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        modifier = Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(report))
                        lastCrashReport = null
                    }) {
                        Text("COPIAR E FECHAR")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { lastCrashReport = null }) {
                        Text("FECHAR")
                    }
                }
            )
        }

        // 6. GitHub in-app updater (scans on every app open, notifies immediately, downloads & installs in-app)
        val canShowUpdateUi = hud.phase == GamePhase.TITLE &&
            uiState.menuStep != MenuStep.LOADING &&
            uiState.menuStep != MenuStep.RACE_LOADING &&
            uiState.menuStep != MenuStep.OPTIONS

        if (canShowUpdateUi) {
            when (val s = updateState) {
                is UpdateState.Checking -> {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 12.dp)
                            .background(Color(0x9E08101D), RoundedCornerShape(10.dp))
                            .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            color = CombatColors.CyanNeon,
                            strokeWidth = 1.8.dp
                        )
                        Text(
                            text = "Buscando atualizações...",
                            color = Color.White.copy(alpha = 0.90f),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                    }
                }
                is UpdateState.Available -> {
                    val hasApk = s.release.apkDownloadUrl != null
                    AlertDialog(
                        onDismissRequest = { GitHubUpdater.ignoreRelease(s.release) },
                        containerColor = Color(0xFF0E1522),
                        titleContentColor = CombatColors.AmberGold,
                        textContentColor = Color.White,
                        title = {
                            Text(
                                text = "Atualização Disponível!",
                                fontFamily = OrbitronFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${s.release.releaseName} (${s.release.versionTag}) está disponível para baixar.",
                                    fontFamily = InterFamily,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    text = "Versão atual: ${GitHubUpdater.getInstalledBuildLabel(context)}",
                                    color = CombatColors.SlateMuted,
                                    fontFamily = InterFamily,
                                    fontSize = 11.sp
                                )
                                if (s.release.apkSizeBytes > 0L) {
                                    val sizeMb = s.release.apkSizeBytes / (1024f * 1024f)
                                    Text(
                                        text = "Tamanho do APK: %.1f MB".format(sizeMb),
                                        color = CombatColors.CyanNeon,
                                        fontFamily = InterFamily,
                                        fontSize = 11.sp
                                    )
                                }
                                if (s.release.notes.isNotBlank()) {
                                    Text(
                                        text = s.release.notes,
                                        color = Color.White.copy(alpha = 0.82f),
                                        fontFamily = InterFamily,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .heightIn(max = 120.dp)
                                            .verticalScroll(rememberScrollState())
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    if (hasApk) {
                                        GitHubUpdater.startDownloadAndInstall(context, s.release)
                                    } else {
                                        GitHubUpdater.openReleaseInBrowser(context, s.release.htmlUrl)
                                        GitHubUpdater.ignoreRelease(s.release)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CombatColors.AmberGold,
                                    contentColor = Color(0xFF06080C)
                                ),
                                modifier = Modifier.testTag("update_dialog_accept_button")
                            ) {
                                Text(
                                    text = "ATUALIZAR",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { GitHubUpdater.ignoreRelease(s.release) },
                                modifier = Modifier.testTag("update_dialog_ignore_button")
                            ) {
                                Text("IGNORAR", color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    )
                }
                is UpdateState.Downloading -> {
                    val pct = (s.progress * 100f).roundToInt().coerceIn(0, 100)
                    val dlMb = s.downloadedBytes / (1024f * 1024f)
                    val totMb = if (s.totalBytes > 0L) s.totalBytes / (1024f * 1024f) else -1f
                    if (s.inBackground) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 14.dp, bottom = 12.dp)
                                .background(Color(0xD808101D), RoundedCornerShape(10.dp))
                                .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = CombatColors.CyanNeon,
                                strokeWidth = 2.dp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Baixando ${s.release.versionTag} ($pct%)",
                                    color = Color.White,
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                LinearProgressIndicator(
                                    progress = { s.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(3.dp),
                                    color = CombatColors.CyanNeon,
                                    trackColor = Color.White.copy(alpha = 0.16f)
                                )
                            }
                        }
                    } else {
                        AlertDialog(
                            onDismissRequest = { GitHubUpdater.moveDownloadToBackground() },
                            containerColor = Color(0xFF0E1522),
                            titleContentColor = CombatColors.CyanNeon,
                            textContentColor = Color.White,
                            title = {
                                Text(
                                    text = "Baixando Atualização",
                                    fontFamily = OrbitronFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "${s.release.releaseName} · $pct%",
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    LinearProgressIndicator(
                                        progress = { s.progress.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp),
                                        color = CombatColors.CyanNeon,
                                        trackColor = Color.White.copy(alpha = 0.16f)
                                    )
                                    Text(
                                        text = if (totMb > 0f) "%.1f MB de %.1f MB".format(dlMb, totMb) else "%.1f MB baixados".format(dlMb),
                                        color = CombatColors.SlateMuted,
                                        fontFamily = InterFamily,
                                        fontSize = 11.5.sp
                                    )
                                    Text(
                                        text = "Assim que terminar, o instalador do Android será aberto automaticamente.",
                                        color = CombatColors.SlateMuted.copy(alpha = 0.85f),
                                        fontFamily = InterFamily,
                                        fontSize = 11.sp
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { GitHubUpdater.moveDownloadToBackground() }) {
                                    Text("MINIMIZAR", color = CombatColors.CyanNeon, fontWeight = FontWeight.Bold)
                                }
                            }
                        )
                    }
                }
                is UpdateState.ReadyToInstall -> {
                    AlertDialog(
                        onDismissRequest = { GitHubUpdater.dismissNotice() },
                        containerColor = Color(0xFF0E1522),
                        titleContentColor = CombatColors.AmberGold,
                        textContentColor = Color.White,
                        title = {
                            Text(
                                text = "Pronta para Instalar",
                                fontFamily = OrbitronFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${s.release.releaseName} foi baixada e verificada.",
                                    fontFamily = InterFamily,
                                    fontSize = 12.5.sp
                                )
                                if (GitHubUpdater.needsInstallPermission(context)) {
                                    Text(
                                        text = "Toque abaixo para permitir a instalação por este app. Ao voltar, o instalador abrirá automaticamente.",
                                        color = CombatColors.AmberLight,
                                        fontFamily = InterFamily,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { GitHubUpdater.launchApkInstaller(context, s.apkFile) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CombatColors.AmberGold,
                                    contentColor = Color(0xFF06080C)
                                )
                            ) {
                                Text("INSTALAR AGORA", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { GitHubUpdater.dismissNotice() }) {
                                Text("DEPOIS", color = Color.White.copy(alpha = 0.8f))
                            }
                        }
                    )
                }
                is UpdateState.Error -> {
                    if (s.release != null) {
                        AlertDialog(
                            onDismissRequest = { GitHubUpdater.dismissNotice() },
                            containerColor = Color(0xFF0E1522),
                            titleContentColor = CombatColors.RoseAlert,
                            textContentColor = Color.White,
                            title = {
                                Text(
                                    text = "Erro na Atualização",
                                    fontFamily = OrbitronFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            },
                            text = {
                                Text(
                                    text = s.message,
                                    fontFamily = InterFamily,
                                    fontSize = 12.5.sp
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = { GitHubUpdater.startDownloadAndInstall(context, s.release) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CombatColors.AmberGold,
                                        contentColor = Color(0xFF06080C)
                                    )
                                ) {
                                    Text("TENTAR NOVAMENTE", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { GitHubUpdater.dismissNotice() }) {
                                    Text("FECHAR", color = Color.White.copy(alpha = 0.8f))
                                }
                            }
                        )
                    } else {
                        // Subtle non-blocking notice so auto-check failures (e.g. 404/offline) aren't hidden
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 14.dp, bottom = 12.dp)
                                .widthIn(max = 320.dp)
                                .minimumInteractiveComponentSize()
                                .background(Color(0xD81B0E14), RoundedCornerShape(10.dp))
                                .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable { GitHubUpdater.dismissNotice() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("update_error_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = s.message,
                                color = Color(0xFFFFD6DC),
                                fontFamily = InterFamily,
                                fontSize = 10.5.sp,
                                maxLines = 2
                            )
                        }
                    }
                }
                else -> Unit
            }
        }

        // Pause active race when pressing Back during gameplay
        BackHandler(enabled = hud.phase == GamePhase.PLAYING && !showExitConfirm) {
            if (uiState.raceMode == RaceMode.LAN) viewModel.requestLanPauseToggle()
            else viewModel.engine.togglePause()
        }

        // Confirm before exiting from top-level title/boot screens
        BackHandler(
            enabled = hud.phase == GamePhase.TITLE &&
                (uiState.menuStep == MenuStep.TITLE || uiState.menuStep == MenuStep.TAP_TO_START || uiState.menuStep == MenuStep.LOADING) &&
                !showExitConfirm
        ) {
            showExitConfirm = true
        }

        if (showExitConfirm) {
            AlertDialog(
                onDismissRequest = { showExitConfirm = false },
                containerColor = Color(0xFF0E141F),
                titleContentColor = Color.White,
                textContentColor = Color(0xFFCBD5E1),
                title = {
                    Text(
                        text = "SAIR DO JOGO?",
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 1.sp
                    )
                },
                text = {
                    Text(
                        text = "Tem certeza que deseja sair do Combat Road?",
                        fontFamily = InterFamily,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showExitConfirm = false
                            context.findActivity()?.finish()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CombatColors.RoseAlert,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("exit_confirm_yes_button")
                    ) {
                        Text(
                            text = "SAIR",
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            letterSpacing = 1.sp
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showExitConfirm = false },
                        modifier = Modifier.testTag("exit_confirm_cancel_button")
                    ) {
                        Text(
                            text = "CANCELAR",
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            )
        }
    }
}
