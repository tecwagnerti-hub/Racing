package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.combatroad.game.CareerMissions
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.CheatCodeId
import com.example.combatroad.model.*
import com.example.combatroad.util.GitHubUpdater
import com.example.combatroad.util.UpdateState
import com.example.ui.hud.CareerMedalBadge
import com.example.ui.hud.formatRaceTime
import com.example.ui.theme.AaaCardShape
import com.example.ui.theme.AaaCompactShape
import com.example.ui.theme.CombatColors
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.combatroad.viewmodel.MenuGamepadAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class OptionsTab(val label: String, val icon: ImageVector) {
    GRAPHICS("GRÁFICOS", Icons.Filled.Tune),
    SOUND("SOM", Icons.AutoMirrored.Filled.VolumeUp),
    CONTROLS("CONTROLES", Icons.Filled.SportsEsports),
    RECORDS("RECORDES", Icons.Filled.EmojiEvents),
    UPDATES("ATUALIZAÇÕES", Icons.Filled.SystemUpdate),
    CREDITS("CRÉDITOS", Icons.Filled.Favorite),
    CODES("CÓDIGOS", Icons.Filled.Key)
}

private val OptionSlantShape = RoundedCornerShape(2.dp)

@Composable
fun OptionsMenuOverlay(
    graphicsSettings: GraphicsSettings,
    maxSupportedMsaa: Int,
    currentFps: Int,
    musicVolume: Float,
    sfxVolume: Float,
    muted: Boolean,
    musicMuted: Boolean,
    audioSettings: AudioSettings,
    touchMode: TouchControlMode,
    autoAccelerate: Boolean,
    rearviewEnabled: Boolean,
    controlSettings: ControlSettings = ControlSettings(),
    career: CareerRecords,
    codesUnlocked: Boolean,
    cheatNotice: String?,
    onOrbitShowcase: (dx: Float, dy: Float) -> Unit,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onSelectAntiAliasing: (AntiAliasingMode) -> Unit,
    onToggleShowFps: () -> Unit,
    onTogglePortraitMode: () -> Unit = {},
    onMusicVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onToggleMusicMute: () -> Unit,
    onToggleMute: () -> Unit,
    onSelectMenuMusic: (MenuMusicTrack) -> Unit,
    onSelectPowerUpPack: (PowerUpSfxPack) -> Unit,
    onSelectCollisionPack: (CollisionSfxPack) -> Unit,
    onPreviewPowerUp: (PowerUpType) -> Unit,
    onPreviewPickup: () -> Unit,
    onPreviewCollision: (String) -> Unit,
    onCycleTouchMode: () -> Unit,
    onSelectTouchMode: (TouchControlMode) -> Unit = { onCycleTouchMode() },
    onToggleAutoAccelerate: () -> Unit,
    onToggleRearview: () -> Unit,
    onSetTiltSensitivity: (Float) -> Unit = {},
    onSetTiltDeadzone: (Float) -> Unit = {},
    onToggleTiltInvert: () -> Unit = {},
    onSelectTiltLayout: (ControlsSideLayout) -> Unit = {},
    onToggleShowPowerUpControls: () -> Unit = {},
    onToggleShowBrakeControl: () -> Unit = {},
    onToggleShowDriftControl: () -> Unit = {},
    onToggleVibration: () -> Unit = {},
    onSetVibrationStrength: (Float) -> Unit = {},
    onPreviewVibration: () -> Unit = {},
    onCreditsCompleted: () -> Unit,
    onApplyCheatCode: (String) -> Boolean,
    onClearDataKeepProgress: () -> String,
    onBack: () -> Unit,
    menuGamepadActions: SharedFlow<MenuGamepadAction>? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var activeTab by remember { mutableStateOf(OptionsTab.GRAPHICS) }
    val initialTabFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80L)
        runCatching { initialTabFocus.requestFocus() }
    }
    LaunchedEffect(menuGamepadActions, codesUnlocked) {
        menuGamepadActions?.collect { action ->
            val tabs = if (codesUnlocked) OptionsTab.entries else OptionsTab.entries.filter { it != OptionsTab.CODES }
            val idx = tabs.indexOf(activeTab).coerceAtLeast(0)
            when (action) {
                MenuGamepadAction.TAB_PREV -> activeTab = tabs[(idx - 1 + tabs.size) % tabs.size]
                MenuGamepadAction.TAB_NEXT -> activeTab = tabs[(idx + 1) % tabs.size]
                else -> {}
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("options_menu_overlay")
    ) {
        // Free drag area behind panel to keep garage alive
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xEB05080F),
                            Color(0xC4060A12),
                            Color(0x6E05080F),
                            Color(0x3805080F)
                        )
                    )
                )
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onOrbitShowcase(dragAmount.x, dragAmount.y)
                    }
                }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            val isCompactLayout = maxWidth < 660.dp || maxHeight > maxWidth

            val detailPaneContent: @Composable () -> Unit = {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enterOffset = if (forward) 1 else -1
                        (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { enterOffset * it / 8 })
                            .togetherWith(
                                fadeOut(tween(170)) +
                                    slideOutHorizontally(tween(200)) { -enterOffset * it / 10 }
                            )
                    },
                    label = "options_tab_slide"
                ) { tab ->
                    when (tab) {
                        OptionsTab.GRAPHICS -> GraphicsOptionsPane(
                            settings = graphicsSettings,
                            maxSupportedMsaa = maxSupportedMsaa,
                            currentFps = currentFps,
                            onSelectQuality = onSelectQuality,
                            onSelectAntiAliasing = onSelectAntiAliasing,
                            onToggleShowFps = onToggleShowFps,
                            onTogglePortraitMode = onTogglePortraitMode
                        )
                        OptionsTab.SOUND -> SoundOptionsPane(
                            musicVolume = musicVolume,
                            sfxVolume = sfxVolume,
                            muted = muted,
                            musicMuted = musicMuted,
                            audioSettings = audioSettings,
                            onMusicVolumeChange = onMusicVolumeChange,
                            onSfxVolumeChange = onSfxVolumeChange,
                            onToggleMusicMute = onToggleMusicMute,
                            onToggleMute = onToggleMute,
                            onSelectMenuMusic = onSelectMenuMusic,
                            onSelectPowerUpPack = onSelectPowerUpPack,
                            onSelectCollisionPack = onSelectCollisionPack,
                            onPreviewPowerUp = onPreviewPowerUp,
                            onPreviewPickup = onPreviewPickup,
                            onPreviewCollision = onPreviewCollision
                        )
                        OptionsTab.CONTROLS -> ControlsOptionsPane(
                            touchMode = touchMode,
                            autoAccelerate = autoAccelerate,
                            rearviewEnabled = rearviewEnabled,
                            controlSettings = controlSettings,
                            audioSettings = audioSettings,
                            onCycleTouchMode = onCycleTouchMode,
                            onSelectTouchMode = onSelectTouchMode,
                            onToggleAutoAccelerate = onToggleAutoAccelerate,
                            onToggleRearview = onToggleRearview,
                            onSetTiltSensitivity = onSetTiltSensitivity,
                            onSetTiltDeadzone = onSetTiltDeadzone,
                            onToggleTiltInvert = onToggleTiltInvert,
                            onSelectTiltLayout = onSelectTiltLayout,
                            onToggleShowPowerUpControls = onToggleShowPowerUpControls,
                            onToggleShowBrakeControl = onToggleShowBrakeControl,
                            onToggleShowDriftControl = onToggleShowDriftControl,
                            onToggleVibration = onToggleVibration,
                            onSetVibrationStrength = onSetVibrationStrength,
                            onPreviewVibration = onPreviewVibration,
                            onClearDataKeepProgress = onClearDataKeepProgress
                        )
                        OptionsTab.RECORDS -> RecordsOptionsPane(career = career)
                        OptionsTab.UPDATES -> UpdatesOptionsPane()
                        OptionsTab.CREDITS -> CreditsOptionsPane(
                            alreadyUnlocked = codesUnlocked,
                            onReachedEnd = onCreditsCompleted
                        )
                        OptionsTab.CODES -> CodesOptionsPane(
                            career = career,
                            cheatNotice = cheatNotice,
                            onApplyCheatCode = onApplyCheatCode
                        )
                    }
                }
            }

            if (isCompactLayout) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .background(CombatColors.AmberGold)
                            )
                            Column {
                                Text(
                                    text = "OPÇÕES",
                                    color = Color(0xFFF8FAFC),
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    letterSpacing = 3.sp
                                )
                                Text(
                                    text = "CONFIGURAÇÕES DO JOGO",
                                    color = Color(0xFF94A3B8),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 7.sp,
                                    letterSpacing = 1.4.sp
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val quickCtx = LocalContext.current
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .background(Color(0x88070B12), RoundedCornerShape(2.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                                    .clickable {
                                        activeTab = OptionsTab.UPDATES
                                        GitHubUpdater.checkForUpdates(quickCtx, forceManual = true)
                                    }
                                    .padding(horizontal = 12.dp)
                                    .testTag("options_quick_update_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = "Procurar atualizações",
                                    tint = CombatColors.AmberGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "ATUALIZAR",
                                    color = Color(0xFFF8FAFC),
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 1.2.sp
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .background(Color(0x99070B12), RoundedCornerShape(2.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                                    .clickable(onClick = onBack)
                                    .padding(horizontal = 14.dp)
                                    .testTag("options_back_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "VOLTAR",
                                    color = Color(0xFFF8FAFC),
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.4.sp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val visibleTabs = if (codesUnlocked) OptionsTab.entries else OptionsTab.entries.filter { it != OptionsTab.CODES }
                        visibleTabs.forEach { tab ->
                            val selected = activeTab == tab
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .background(
                                        if (selected) Color(0xFFF1F5F9) else Color(0x66090E17),
                                        RoundedCornerShape(2.dp)
                                    )
                                    .clickable { activeTab = tab }
                                    .testTag("options_tab_${tab.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 3.dp else 0.dp)
                                        .fillMaxHeight()
                                        .background(CombatColors.AmberGold)
                                )
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) Color(0xFF070B11) else Color(0xFFCBD5E1),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        letterSpacing = 1.2.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xD9070B12), Color(0xA60A1019))
                                ),
                                RoundedCornerShape(2.dp)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                            .padding(14.dp)
                    ) {
                        detailPaneContent()
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Left Need for Speed Most Wanted-style vertical selector
                    Column(
                        modifier = Modifier
                            .widthIn(min = 210.dp, max = 250.dp)
                            .fillMaxHeight()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .background(CombatColors.AmberGold)
                            )
                            Column {
                                Text(
                                    text = "OPÇÕES",
                                    color = Color(0xFFF8FAFC),
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 28.sp,
                                    letterSpacing = 3.2.sp
                                )
                                Text(
                                    text = "CONFIGURAÇÕES",
                                    color = Color(0xFF94A3B8),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 7.5.sp,
                                    letterSpacing = 1.6.sp
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 10.dp)
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.04f))
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OptionRowItem(
                                tab = OptionsTab.GRAPHICS,
                                selected = activeTab == OptionsTab.GRAPHICS,
                                modifier = Modifier.focusRequester(initialTabFocus)
                            ) { activeTab = OptionsTab.GRAPHICS }
                            OptionRowItem(OptionsTab.SOUND, activeTab == OptionsTab.SOUND) {
                                activeTab = OptionsTab.SOUND
                            }
                            OptionRowItem(OptionsTab.CONTROLS, activeTab == OptionsTab.CONTROLS) {
                                activeTab = OptionsTab.CONTROLS
                            }
                            OptionRowItem(OptionsTab.RECORDS, activeTab == OptionsTab.RECORDS) {
                                activeTab = OptionsTab.RECORDS
                            }
                            OptionRowItem(OptionsTab.UPDATES, activeTab == OptionsTab.UPDATES) {
                                activeTab = OptionsTab.UPDATES
                            }
                            OptionRowItem(OptionsTab.CREDITS, activeTab == OptionsTab.CREDITS) {
                                activeTab = OptionsTab.CREDITS
                            }
                            if (codesUnlocked) {
                                OptionRowItem(
                                    tab = OptionsTab.CODES,
                                    selected = activeTab == OptionsTab.CODES,
                                    accent = CombatColors.AmberGold
                                ) { activeTab = OptionsTab.CODES }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val sideCtx = LocalContext.current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                                .clickable {
                                    activeTab = OptionsTab.UPDATES
                                    GitHubUpdater.checkForUpdates(sideCtx, forceManual = true)
                                }
                                .testTag("options_sidebar_update_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(CombatColors.AmberGold.copy(alpha = 0.7f))
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = "Procurar atualizações",
                                    tint = CombatColors.AmberGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "PROCURAR ATUALIZAÇÕES",
                                    color = Color(0xFFF8FAFC),
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 1.2.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        var backFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .onFocusChanged { backFocused = it.isFocused }
                                .background(
                                    if (backFocused) Color(0xFFF1F5F9) else Color(0x88090E17),
                                    RoundedCornerShape(2.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (backFocused) Color.White else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(2.dp)
                                )
                                .clickable(onClick = onBack)
                                .testTag("options_back_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (backFocused) 4.dp else 2.dp)
                                    .fillMaxHeight()
                                    .background(if (backFocused) CombatColors.AmberGold else Color.White.copy(alpha = 0.35f))
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = if (backFocused) Color(0xFF070B11) else Color(0xFFF8FAFC),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "VOLTAR",
                                    color = if (backFocused) Color(0xFF070B11) else Color(0xFFF8FAFC),
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    letterSpacing = 1.8.sp
                                )
                            }
                        }
                        Text(
                            text = "L1/R1 ABAS · ▲▼◄► AJUSTAR · B VOLTAR",
                            color = Color(0xFF64748B),
                            fontFamily = OrbitronFamily,
                            fontSize = 7.sp,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    // Right sleek GRID 2 detail pane
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xD9070B12), Color(0xA60A1019))
                                ),
                                RoundedCornerShape(2.dp)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                            .padding(18.dp)
                    ) {
                        detailPaneContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRowItem(
    tab: OptionsTab,
    selected: Boolean,
    accent: Color = CombatColors.AmberGold,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val active = focused || selected
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .onFocusChanged { fs ->
                focused = fs.isFocused
                if (fs.isFocused && !selected) {
                    onClick()
                }
            }
            .background(
                when {
                    selected -> if (focused) Color.White else Color(0xFFF1F5F9)
                    focused -> Color(0xB81E293B)
                    else -> Color(0x66090E17)
                },
                RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onClick)
            .testTag("options_tab_${tab.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (active) 4.dp else 2.dp)
                .fillMaxHeight()
                .background(if (active) accent else Color.White.copy(alpha = 0.28f))
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = if (selected) Color(0xFF070B11) else Color(0xFFCBD5E1),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = tab.label,
                color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                letterSpacing = 1.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaneHeader(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                color = Color(0xFFF8FAFC),
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.8.sp
            )
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(2.dp)
                    .background(CombatColors.AmberGold)
            )
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = Color(0xFF94A3B8),
                fontFamily = InterFamily,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun GraphicsOptionsPane(
    settings: GraphicsSettings,
    maxSupportedMsaa: Int,
    currentFps: Int,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onSelectAntiAliasing: (AntiAliasingMode) -> Unit,
    onToggleShowFps: () -> Unit,
    onTogglePortraitMode: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PaneHeader("GRÁFICOS", "Ajuste o equilíbrio entre nitidez e desempenho")
            if (currentFps > 0) {
                Text(
                    text = "$currentFps FPS",
                    color = CombatColors.EmeraldGo,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "QUALIDADE GERAL",
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = OrbitronFamily,
                fontSize = 9.sp,
                letterSpacing = 1.2.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GraphicsQuality.entries.forEach { q ->
                    val active = settings.quality == q
                    var focused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown) {
                                    val items = GraphicsQuality.entries
                                    val cur = items.indexOf(settings.quality).coerceAtLeast(0)
                                    when (ev.key) {
                                        Key.DirectionLeft -> {
                                            if (cur > 0) onSelectQuality(items[cur - 1])
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            if (cur < items.lastIndex) onSelectQuality(items[cur + 1])
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                            .background(
                                when {
                                    active -> if (focused) Color.White else Color(0xFFF1F5F9)
                                    focused -> Color(0xB81E293B)
                                    else -> Color(0x66090E17)
                                },
                                RoundedCornerShape(2.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    focused -> Color.White
                                    active -> CombatColors.AmberGold
                                    else -> Color.White.copy(alpha = 0.12f)
                                },
                                shape = RoundedCornerShape(2.dp)
                            )
                            .clickable { onSelectQuality(q) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = q.label.uppercase(),
                            color = if (active) Color(0xFF070B11) else Color(0xFFF8FAFC),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 1.2.sp
                        )
                    }
                }
            }
            Text(
                text = settings.quality.subtitle,
                color = CombatColors.SlateMuted,
                fontFamily = InterFamily,
                fontSize = 11.sp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "ANTI-SERRILHADO",
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = OrbitronFamily,
                fontSize = 9.sp,
                letterSpacing = 1.2.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val supportedAa = AntiAliasingMode.entries.filter {
                    it.msaaSamples == 0 || maxSupportedMsaa == 0 || maxSupportedMsaa >= it.msaaSamples
                }
                AntiAliasingMode.entries.forEach { aa ->
                    val supported = aa.msaaSamples == 0 || maxSupportedMsaa == 0 || maxSupportedMsaa >= aa.msaaSamples
                    val active = settings.antiAliasing == aa
                    var focused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && supportedAa.isNotEmpty()) {
                                    val cur = supportedAa.indexOf(settings.antiAliasing).coerceAtLeast(0)
                                    when (ev.key) {
                                        Key.DirectionLeft -> {
                                            if (cur > 0) onSelectAntiAliasing(supportedAa[cur - 1])
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            if (cur < supportedAa.lastIndex) onSelectAntiAliasing(supportedAa[cur + 1])
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                            .background(
                                when {
                                    active -> if (focused) Color.White else Color(0xFFF1F5F9)
                                    focused -> Color(0xB81E293B)
                                    supported -> Color(0x66090E17)
                                    else -> Color(0x33090E17)
                                },
                                RoundedCornerShape(2.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    focused -> Color.White
                                    active -> CombatColors.AmberGold
                                    supported -> Color.White.copy(alpha = 0.12f)
                                    else -> Color.White.copy(alpha = 0.05f)
                                },
                                shape = RoundedCornerShape(2.dp)
                            )
                            .clickable(enabled = supported) { onSelectAntiAliasing(aa) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = aa.label.uppercase(),
                            color = when {
                                active -> Color(0xFF070B11)
                                supported -> Color(0xFFF8FAFC)
                                else -> Color(0xFF64748B).copy(alpha = 0.5f)
                            },
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        OptionToggleRow(
            label = "Mostrar contador de FPS",
            checked = settings.showFps,
            onToggle = onToggleShowFps,
            tag = "options_fps_toggle"
        )

        OptionToggleRow(
            label = "Modo Retrato (Tela em Pé)",
            checked = settings.portraitMode,
            onToggle = onTogglePortraitMode,
            tag = "options_portrait_mode_toggle"
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoundOptionsPane(
    musicVolume: Float,
    sfxVolume: Float,
    muted: Boolean,
    musicMuted: Boolean,
    audioSettings: AudioSettings,
    onMusicVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onToggleMusicMute: () -> Unit,
    onToggleMute: () -> Unit,
    onSelectMenuMusic: (MenuMusicTrack) -> Unit,
    onSelectPowerUpPack: (PowerUpSfxPack) -> Unit,
    onSelectCollisionPack: (CollisionSfxPack) -> Unit,
    onPreviewPowerUp: (PowerUpType) -> Unit,
    onPreviewPickup: () -> Unit,
    onPreviewCollision: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PaneHeader("SOM", "Escolha a música do menu e os estilos de efeitos")

        // Flat hairline volume sliders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onToggleMusicMute) {
                        Icon(
                            imageVector = if (musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                            contentDescription = "Alternar Música",
                            tint = if (musicMuted) Color(0xFF64748B) else CombatColors.AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "MÚSICA",
                        color = Color(0xFFF8FAFC),
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 1.4.sp
                    )
                }
                Text(
                    text = if (musicMuted) "MUDO" else "${(musicVolume * 100f).roundToInt()}%",
                    color = CombatColors.AmberGold,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            }
            var musicSliderFocused by remember { mutableStateOf(false) }
            Slider(
                value = if (musicMuted) 0f else musicVolume,
                onValueChange = onMusicVolumeChange,
                valueRange = 0f..1.2f,
                track = { sliderState ->
                    val frac = ((sliderState.value - sliderState.valueRange.start) /
                        (sliderState.valueRange.endInclusive - sliderState.valueRange.start)).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .background(if (musicMuted) Color(0xFF64748B) else CombatColors.AmberGold)
                        )
                    }
                },
                thumb = {
                    Box(
                        modifier = Modifier
                            .width(if (musicSliderFocused) 6.dp else 4.dp)
                            .height(14.dp)
                            .background(if (musicSliderFocused) Color.White else if (musicMuted) Color(0xFF64748B) else CombatColors.AmberGold)
                    )
                },
                modifier = Modifier
                    .onFocusChanged { musicSliderFocused = it.isFocused }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            when (ev.key) {
                                Key.DirectionLeft -> {
                                    onMusicVolumeChange((musicVolume - 0.05f).coerceIn(0f, 1.2f))
                                    true
                                }
                                Key.DirectionRight -> {
                                    onMusicVolumeChange((musicVolume + 0.05f).coerceIn(0f, 1.2f))
                                    true
                                }
                                else -> false
                            }
                        } else false
                    }
                    .padding(horizontal = 4.dp)
                    .testTag("options_music_slider")
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Alternar Efeitos",
                            tint = if (muted) CombatColors.RoseAlert else Color(0xFFF8FAFC),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "EFEITOS & MOTOR",
                        color = Color(0xFFF8FAFC),
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 1.4.sp
                    )
                }
                Text(
                    text = if (muted) "MUDO" else "${(sfxVolume * 100f).roundToInt()}%",
                    color = Color(0xFFF8FAFC),
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            }
            var sfxSliderFocused by remember { mutableStateOf(false) }
            Slider(
                value = if (muted) 0f else sfxVolume,
                onValueChange = onSfxVolumeChange,
                valueRange = 0f..1.2f,
                track = { sliderState ->
                    val frac = ((sliderState.value - sliderState.valueRange.start) /
                        (sliderState.valueRange.endInclusive - sliderState.valueRange.start)).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .background(if (muted) Color(0xFF64748B) else Color(0xFFF8FAFC))
                        )
                    }
                },
                thumb = {
                    Box(
                        modifier = Modifier
                            .width(if (sfxSliderFocused) 6.dp else 4.dp)
                            .height(14.dp)
                            .background(if (sfxSliderFocused) CombatColors.AmberGold else if (muted) Color(0xFF64748B) else Color(0xFFF8FAFC))
                    )
                },
                modifier = Modifier
                    .onFocusChanged { sfxSliderFocused = it.isFocused }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            when (ev.key) {
                                Key.DirectionLeft -> {
                                    onSfxVolumeChange((sfxVolume - 0.05f).coerceIn(0f, 1.2f))
                                    true
                                }
                                Key.DirectionRight -> {
                                    onSfxVolumeChange((sfxVolume + 0.05f).coerceIn(0f, 1.2f))
                                    true
                                }
                                else -> false
                            }
                        } else false
                    }
                    .padding(horizontal = 4.dp)
                    .testTag("options_sfx_slider")
            )
        }

        // Section 1: Menu Music Selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MÚSICA DO MENU",
                    color = CombatColors.AmberGold,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "TOQUE PARA OUVIR",
                    color = CombatColors.SlateMuted,
                    fontFamily = InterFamily,
                    fontSize = 10.sp
                )
            }

            val musicTracks = MenuMusicTrack.entries
            musicTracks.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { track ->
                        val selected = audioSettings.menuMusic == track
                        AudioChoiceCard(
                            title = track.label,
                            subtitle = track.subtitle,
                            selected = selected,
                            accent = CombatColors.AmberGold,
                            icon = if (track == MenuMusicTrack.OFF) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                            badge = if (selected) (if (track == MenuMusicTrack.OFF) "OFF" else "ATIVA") else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("options_menu_music_${track.key}"),
                            onClick = { onSelectMenuMusic(track) }
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Section 2: Power-Up SFX Pack Selector + Live Preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "EFEITOS DE POWER-UPS",
                color = CombatColors.CyanNeon,
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.4.sp
            )
            Text(
                text = audioSettings.powerUpSfxPack.subtitle,
                color = CombatColors.SlateMuted,
                fontFamily = InterFamily,
                fontSize = 11.sp
            )

            PowerUpSfxPack.entries.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { pack ->
                        AudioPackChip(
                            label = pack.label,
                            selected = audioSettings.powerUpSfxPack == pack,
                            accent = CombatColors.CyanNeon,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("options_pu_pack_${pack.id}"),
                            onClick = { onSelectPowerUpPack(pack) }
                        )
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (audioSettings.powerUpSfxPack != PowerUpSfxPack.OFF) {
                Text(
                    text = "TESTAR SOM",
                    color = CombatColors.SlateText,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                val previewItems = listOf(
                    Triple("Nitro", Icons.Filled.Bolt) { onPreviewPowerUp(PowerUpType.NITRO) },
                    Triple("Descarga", Icons.Filled.Whatshot) { onPreviewPowerUp(PowerUpType.SHUNT) },
                    Triple("Mina", Icons.Filled.Brightness7) { onPreviewPowerUp(PowerUpType.MINE) },
                    Triple("Choque", Icons.Filled.WifiTethering) { onPreviewPowerUp(PowerUpType.BARGE) },
                    Triple("Neve", Icons.Filled.AcUnit) { onPreviewPowerUp(PowerUpType.SNOWBALL) },
                    Triple("Coleta", Icons.Filled.AutoAwesome) { onPreviewPickup() }
                )
                previewItems.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { (label, icon, action) ->
                            AudioPreviewButton(
                                label = label,
                                icon = icon,
                                accent = CombatColors.CyanNeon,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("options_preview_pu_${label.lowercase()}"),
                                onClick = action
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Collision & Impact SFX Pack Selector + Live Preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "COLISÕES & IMPACTOS",
                color = CombatColors.RoseAlert,
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.4.sp
            )
            Text(
                text = audioSettings.collisionSfxPack.subtitle,
                color = CombatColors.SlateMuted,
                fontFamily = InterFamily,
                fontSize = 11.sp
            )

            CollisionSfxPack.entries.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { pack ->
                        AudioPackChip(
                            label = pack.label,
                            selected = audioSettings.collisionSfxPack == pack,
                            accent = CombatColors.RoseAlert,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("options_col_pack_${pack.id}"),
                            onClick = { onSelectCollisionPack(pack) }
                        )
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (audioSettings.collisionSfxPack != CollisionSfxPack.OFF) {
                Text(
                    text = "TESTAR IMPACTO",
                    color = CombatColors.SlateText,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AudioPreviewButton(
                        label = "Leve",
                        icon = Icons.Filled.CarCrash,
                        accent = CombatColors.RoseAlert,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("options_preview_col_light"),
                        onClick = { onPreviewCollision("light") }
                    )
                    AudioPreviewButton(
                        label = "Pesada",
                        icon = Icons.Filled.LocalFireDepartment,
                        accent = CombatColors.RoseAlert,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("options_preview_col_heavy"),
                        onClick = { onPreviewCollision("heavy") }
                    )
                    AudioPreviewButton(
                        label = "Raspão",
                        icon = Icons.Filled.Waves,
                        accent = CombatColors.RoseAlert,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("options_preview_col_scrape"),
                        onClick = { onPreviewCollision("scrape") }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun AudioChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    icon: ImageVector,
    badge: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .background(
                when {
                    selected -> if (focused) Color.White else Color(0xFFF1F5F9)
                    focused -> Color(0xB81E293B)
                    else -> Color(0x66090E17)
                },
                RoundedCornerShape(2.dp)
            )
            .border(
                width = 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> accent
                    else -> Color.White.copy(alpha = 0.10f)
                },
                shape = RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (selected) 3.dp else 2.dp)
                .fillMaxHeight()
                .background(if (selected) accent else Color.White.copy(alpha = 0.16f))
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) Color(0xFF070B11) else Color(0xFF94A3B8),
                modifier = Modifier.size(15.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title.uppercase(),
                    color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = if (selected) Color(0xFF475569) else Color(0xFF94A3B8),
                    fontFamily = InterFamily,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badge != null) {
                Text(
                    text = badge,
                    color = Color(0xFF070B11),
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    modifier = Modifier
                        .background(accent, RoundedCornerShape(1.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun AudioPackChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .background(
                when {
                    selected -> if (focused) Color.White else Color(0xFFF1F5F9)
                    focused -> Color(0xB81E293B)
                    else -> Color(0x66090E17)
                },
                RoundedCornerShape(2.dp)
            )
            .border(
                width = 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> accent
                    else -> Color.White.copy(alpha = 0.12f)
                },
                shape = RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AudioPreviewButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .background(
                if (focused) Color(0xB81E293B) else Color(0x66090E17),
                RoundedCornerShape(2.dp)
            )
            .border(
                width = 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Testar $label",
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label.uppercase(),
            color = Color(0xFFF8FAFC),
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            letterSpacing = 0.9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ControlsOptionsPane(
    touchMode: TouchControlMode,
    autoAccelerate: Boolean,
    rearviewEnabled: Boolean,
    controlSettings: ControlSettings,
    audioSettings: AudioSettings,
    onCycleTouchMode: () -> Unit,
    onSelectTouchMode: (TouchControlMode) -> Unit,
    onToggleAutoAccelerate: () -> Unit,
    onToggleRearview: () -> Unit,
    onSetTiltSensitivity: (Float) -> Unit,
    onSetTiltDeadzone: (Float) -> Unit,
    onToggleTiltInvert: () -> Unit,
    onSelectTiltLayout: (ControlsSideLayout) -> Unit,
    onToggleShowPowerUpControls: () -> Unit,
    onToggleShowBrakeControl: () -> Unit,
    onToggleShowDriftControl: () -> Unit,
    onToggleVibration: () -> Unit,
    onSetVibrationStrength: (Float) -> Unit,
    onPreviewVibration: () -> Unit,
    onClearDataKeepProgress: () -> String
) {
    var showConfirmReset by remember { mutableStateOf(false) }
    var resetMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PaneHeader("CONTROLES", "Direção virtual, sensor de movimento, botões na tela e vibração")

        Text(
            text = "MODO DE DIREÇÃO",
            color = CombatColors.CyanNeon,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TouchControlMode.entries.forEach { mode ->
                val selected = touchMode == mode
                val icon = when (mode) {
                    TouchControlMode.TOUCH -> Icons.Filled.TouchApp
                    TouchControlMode.JOYSTICK -> Icons.Filled.SportsEsports
                    TouchControlMode.TILT -> Icons.Filled.ScreenRotation
                }
                var cardFocused by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .onFocusChanged { cardFocused = it.isFocused }
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown &&
                                (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)
                            ) {
                                onCycleTouchMode()
                                true
                            } else false
                        }
                        .background(
                            when {
                                selected -> if (cardFocused) Color.White else Color(0xFFF1F5F9)
                                cardFocused -> Color(0xB81E293B)
                                else -> Color(0x66090E17)
                            },
                            RoundedCornerShape(2.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = when {
                                cardFocused -> Color.White
                                selected -> CombatColors.AmberGold
                                else -> Color.White.copy(alpha = 0.10f)
                            },
                            shape = RoundedCornerShape(2.dp)
                        )
                        .clickable { onSelectTouchMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("options_touch_mode_${mode.id}"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(
                                if (selected) Color(0xFF070B11).copy(alpha = 0.10f) else Color.White.copy(alpha = 0.06f),
                                RoundedCornerShape(2.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = if (selected) Color(0xFF070B11) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label.uppercase(),
                            color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            letterSpacing = 1.2.sp
                        )
                        if (mode.subtitle.isNotBlank()) {
                            Text(
                                text = mode.subtitle,
                                color = if (selected) Color(0xFF475569) else Color(0xFF94A3B8),
                                fontFamily = InterFamily,
                                fontSize = 10.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Selecionado",
                            tint = CombatColors.AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (touchMode == TouchControlMode.TILT) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .aaaCarbonGlassPanel(
                        accent = CombatColors.CyanNeon,
                        shape = AaaCompactShape,
                        baseAlpha = 0.86f,
                        borderWidth = 1.2.dp,
                        showTopAccentBar = true,
                        showCornerTicks = true
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SENSOR DE MOVIMENTO (GIROSCÓPIO + GESTOS)",
                    color = CombatColors.CyanNeon,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
                Text(
                    text = "Gestos na tela: ▲ Frente • ▼ Trás • ◄► Trocar Power-Up • Segurar Direita = Pedal de Freio • Segurar Esquerda = Pedal de Drift",
                    color = CombatColors.SlateText.copy(alpha = 0.9f),
                    fontFamily = InterFamily,
                    fontSize = 10.5.sp
                )
                OptionSliderRow(
                    label = "Sensibilidade",
                    valueText = String.format(java.util.Locale.US, "%.1fx", controlSettings.tiltSensitivity),
                    value = controlSettings.tiltSensitivity,
                    valueRange = 0.5f..2.2f,
                    step = 0.1f,
                    accent = CombatColors.CyanNeon,
                    tag = "options_tilt_sens_slider",
                    onValueChange = onSetTiltSensitivity
                )
                OptionSliderRow(
                    label = "Zona morta",
                    valueText = "${(controlSettings.tiltDeadzone * 100f).roundToInt()}%",
                    value = controlSettings.tiltDeadzone,
                    valueRange = 0f..0.18f,
                    step = 0.01f,
                    accent = CombatColors.AmberGold,
                    tag = "options_tilt_deadzone_slider",
                    onValueChange = onSetTiltDeadzone
                )
                OptionToggleRow(
                    label = "Inverter direção",
                    checked = controlSettings.tiltInvert,
                    onToggle = onToggleTiltInvert,
                    tag = "options_tilt_invert_toggle"
                )
                Text(
                    text = "Posição dos botões na tela",
                    color = CombatColors.SlateText,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ControlsSideLayout.entries.forEach { layout ->
                        val active = controlSettings.tiltLayout == layout
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .background(
                                    if (active) Color(0xFFF1F5F9) else Color(0x66090E17),
                                    RoundedCornerShape(2.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) CombatColors.AmberGold else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(2.dp)
                                )
                                .clickable { onSelectTiltLayout(layout) }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("options_tilt_layout_${layout.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = layout.label.uppercase(),
                                color = if (active) Color(0xFF070B11) else Color(0xFFF8FAFC),
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        Text(
            text = "BOTÕES NA TELA",
            color = CombatColors.AmberGold,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )

        OptionToggleRow(
            label = "Controles de Power-Ups",
            checked = controlSettings.showPowerUpControls,
            onToggle = onToggleShowPowerUpControls,
            tag = "options_show_powerups_toggle"
        )
        OptionToggleRow(
            label = "Botão de Freio",
            checked = controlSettings.showBrakeControl,
            onToggle = onToggleShowBrakeControl,
            tag = "options_show_brake_toggle"
        )
        OptionToggleRow(
            label = "Botão de Drift",
            checked = controlSettings.showDriftControl,
            onToggle = onToggleShowDriftControl,
            tag = "options_show_drift_toggle"
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        Text(
            text = "ASSISTÊNCIAS",
            color = CombatColors.EmeraldGo,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )

        OptionToggleRow(
            label = "Aceleração automática",
            checked = autoAccelerate,
            onToggle = onToggleAutoAccelerate,
            tag = "options_auto_accel_toggle"
        )

        OptionToggleRow(
            label = "Espelho retrovisor",
            checked = rearviewEnabled,
            onToggle = onToggleRearview,
            tag = "options_rearview_toggle"
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        Text(
            text = "VIBRAÇÃO (CELULAR E JOYSTICK)",
            color = CombatColors.AmberGold,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OptionToggleRow(
                label = "Feedback vibratório",
                checked = audioSettings.vibrationEnabled,
                onToggle = onToggleVibration,
                tag = "options_vibration_toggle"
            )
            OptionSliderRow(
                label = "Intensidade",
                valueText = if (audioSettings.vibrationEnabled) {
                    "${(audioSettings.vibrationStrength * 100f).roundToInt()}%"
                } else {
                    "OFF"
                },
                value = if (audioSettings.vibrationEnabled) audioSettings.vibrationStrength else 0f,
                valueRange = 0f..1f,
                step = 0.05f,
                accent = CombatColors.AmberGold,
                tag = "options_vibration_slider",
                onValueChange = onSetVibrationStrength
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .background(Color(0x99070B12), RoundedCornerShape(2.dp))
                    .border(1.dp, if (audioSettings.vibrationEnabled) CombatColors.AmberGold.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(2.dp))
                    .clickable(enabled = audioSettings.vibrationEnabled, onClick = onPreviewVibration)
                    .padding(horizontal = 14.dp)
                    .testTag("options_vibration_test_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Vibration,
                    contentDescription = "Testar vibração",
                    tint = if (audioSettings.vibrationEnabled) CombatColors.AmberGold else Color(0xFF64748B),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "TESTAR VIBRAÇÃO",
                    color = if (audioSettings.vibrationEnabled) Color(0xFFF8FAFC) else Color(0xFF64748B),
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.4.sp
                )
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        var clearFocused by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .onFocusChanged { clearFocused = it.isFocused }
                .background(
                    if (clearFocused) CombatColors.RoseAlert.copy(alpha = 0.24f) else Color(0x66090E17),
                    RoundedCornerShape(2.dp)
                )
                .border(
                    width = 1.dp,
                    color = if (clearFocused) Color.White else CombatColors.RoseAlert.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(2.dp)
                )
                .clickable { showConfirmReset = true }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("options_clear_data_keep_progress"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LIMPAR DADOS E CACHE (MANTER PROGRESSO)",
                    color = CombatColors.RoseAlert,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Corrige bugs de controle ou rede sem apagar pontos, cash, carros ou troféus",
                    color = CombatColors.SlateText,
                    fontFamily = InterFamily,
                    fontSize = 10.sp
                )
            }
            Icon(
                imageVector = Icons.Filled.CleaningServices,
                contentDescription = "Limpar dados mantendo progresso",
                tint = CombatColors.RoseAlert,
                modifier = Modifier.size(20.dp)
            )
        }

        resetMessage?.let { msg ->
            Text(
                text = msg,
                color = CombatColors.EmeraldGo,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CombatColors.EmeraldGo.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                    .border(1.dp, CombatColors.EmeraldGo.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            title = { Text("Limpar dados e cache?") },
            text = {
                Text(
                    "Isso restaura controles, áudio, gráficos, cache e sessão de rede local para corrigir travamentos. Seus pontos, Cash, carros desbloqueados, estrelas, medalhas, troféus e pacotes ficam 100% salvos."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmReset = false
                        resetMessage = onClearDataKeepProgress()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CombatColors.RoseAlert, contentColor = Color.White),
                    modifier = Modifier.testTag("options_confirm_clear_data")
                ) {
                    Text("LIMPAR AGORA", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReset = false }) {
                    Text("CANCELAR")
                }
            }
        )
    }
}

@Composable
private fun OptionToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    tag: String
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown &&
                    (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)
                ) {
                    onToggle()
                    true
                } else false
            }
            .background(
                if (focused) Color.White.copy(alpha = 0.12f) else Color(0x55090E17),
                RoundedCornerShape(2.dp)
            )
            .border(
                width = 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            color = if (focused) Color.White else Color(0xFFCBD5E1),
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            letterSpacing = 1.3.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (checked) "ON" else "OFF",
            color = if (checked) CombatColors.AmberGold else Color(0xFF64748B),
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 1.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    accent: Color,
    tag: String,
    onValueChange: (Float) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                color = Color(0xFFCBD5E1),
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = 1.2.sp
            )
            Text(
                text = valueText,
                color = accent,
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            track = { sliderState ->
                val frac = ((sliderState.value - sliderState.valueRange.start) /
                    (sliderState.valueRange.endInclusive - sliderState.valueRange.start)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .fillMaxHeight()
                            .background(accent)
                    )
                }
            },
            thumb = {
                Box(
                    modifier = Modifier
                        .width(if (focused) 6.dp else 4.dp)
                        .height(14.dp)
                        .background(if (focused) Color.White else accent)
                )
            },
            modifier = Modifier
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown) {
                        when (ev.key) {
                            Key.DirectionLeft -> {
                                onValueChange((value - step).coerceIn(valueRange.start, valueRange.endInclusive))
                                true
                            }
                            Key.DirectionRight -> {
                                onValueChange((value + step).coerceIn(valueRange.start, valueRange.endInclusive))
                                true
                            }
                            else -> false
                        }
                    } else false
                }
                .padding(horizontal = 4.dp)
                .testTag(tag)
        )
    }
}

@Composable
private fun RecordsOptionsPane(career: CareerRecords) {
    val passedCount = CareerMissions.getCareerPassedCount(career)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PaneHeader("RECORDES", "Melhores voltas e progresso da carreira")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecordMetricBox("PONTOS", "${career.careerPoints}", CombatColors.AmberGold, Modifier.weight(1f))
            RecordMetricBox("VITÓRIAS", "${career.totalWins}/${career.totalRaces}", CombatColors.EmeraldGo, Modifier.weight(1f))
            RecordMetricBox("PISTAS", "$passedCount/${CareerMissions.CAREER_TRACK_ORDER.size}", CombatColors.CyanNeon, Modifier.weight(1f))
            RecordMetricBox("TROFÉUS", "${career.trophies.size}", CombatColors.PurpleCareer, Modifier.weight(1f))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(Catalog.TRACKS_CATALOG, key = { it.id }) { trk ->
                val rec = career.bestLapsByTrack[trk.id]
                val medal = career.careerMedalsByTrack[trk.id] ?: CareerMedal.NONE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x55090E17), RoundedCornerShape(2.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(2.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = trk.name,
                                color = Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp
                            )
                            if (medal != CareerMedal.NONE) {
                                CareerMedalBadge(medal = medal, compact = true)
                            }
                        }
                        Text(
                            text = rec?.carName ?: trk.location,
                            color = CombatColors.SlateMuted,
                            fontFamily = InterFamily,
                            fontSize = 10.sp
                        )
                    }
                    Text(
                        text = rec?.let { formatRaceTime(it.timeSec) } ?: "--:--.-",
                        color = if (rec != null) CombatColors.AmberLight else CombatColors.SlateMuted,
                        fontFamily = OrbitronFamily,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordMetricBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0x66090E17), RoundedCornerShape(2.dp))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.dp)
                .background(accent)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = Color(0xFFF8FAFC),
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1
        )
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontFamily = OrbitronFamily,
            fontSize = 7.sp,
            letterSpacing = 0.9.sp
        )
    }
}

@Composable
private fun CreditsOptionsPane(
    alreadyUnlocked: Boolean,
    onReachedEnd: () -> Unit
) {
    val scrollState = rememberScrollState()
    var triggeredUnlock by remember { mutableStateOf(alreadyUnlocked) }

    LaunchedEffect(scrollState.value, scrollState.maxValue) {
        if (!triggeredUnlock && scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - 16) {
            triggeredUnlock = true
            onReachedEnd()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 8.dp)
            .testTag("options_credits_scroll"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "COMBAT ROAD",
            color = Color.White,
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            letterSpacing = 4.sp
        )
        Text(
            text = APP_VERSION_LABEL,
            color = CombatColors.AmberGold,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 2.sp
        )

        Box(
            modifier = Modifier
                .width(80.dp)
                .height(2.dp)
                .background(CombatColors.AmberGold.copy(alpha = 0.7f))
        )

        Text(
            text = "Somos um projeto independente criado com paixão por corridas arcade, física divertida e disputas intensas em cada curva.",
            color = Color(0xFFE2E8F0),
            fontFamily = InterFamily,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )

        Text(
            text = "DEDICATÓRIA & INSPIRAÇÃO",
            color = CombatColors.CyanNeon,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 1.6.sp
        )

        Text(
            text = "Este jogo presta homenagem aos clássicos que marcaram gerações e inspiraram nossa visão de velocidade e combate:",
            color = CombatColors.SlateMuted,
            fontFamily = InterFamily,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )

        val inspirations = listOf(
            "Blur (Vitality)",
            "Horizon Chase",
            "Top Gear",
            "Need for Speed",
            "Asphalt"
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            inspirations.forEach { title ->
                Text(
                    text = title.uppercase(),
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 2.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Obrigado por jogar a fase Beta.\nCada corrida, feedback e derrapada ajuda a construir a próxima atualização.",
            color = CombatColors.SlateMuted,
            fontFamily = InterFamily,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "TRILHA SONORA (CC0 · OPENGAMEART)",
            color = CombatColors.CyanNeon,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            com.example.combatroad.game.AudioSynthesizer.SOUNDTRACK_CREDITS.forEach { line ->
                Text(
                    text = line,
                    color = CombatColors.SlateMuted,
                    fontFamily = InterFamily,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = if (triggeredUnlock) {
                "ACESSO LIBERADO · OPÇÃO CÓDIGOS DISPONÍVEL"
            } else {
                "Role até o fim para concluir os créditos"
            },
            color = if (triggeredUnlock) CombatColors.AmberGold else CombatColors.SlateMuted.copy(alpha = 0.65f),
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            textAlign = TextAlign.Center
        )

        // Explicit bottom sentinel button ensures unlock works even on large tablet displays where scroll maxValue == 0
        if (!triggeredUnlock) {
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = {
                    triggeredUnlock = true
                    onReachedEnd()
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("credits_finish_button")
            ) {
                Text(
                    text = "FIM DOS CRÉDITOS",
                    color = CombatColors.AmberGold,
                    fontFamily = OrbitronFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.2.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun CodesOptionsPane(
    career: CareerRecords,
    cheatNotice: String?,
    onApplyCheatCode: (String) -> Boolean
) {
    var codeInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackOk by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PaneHeader("CÓDIGOS SECRETOS", "Digite um código para ativar bônus especiais")

        if (!career.cheatPassPurchased) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CombatColors.AmberGold.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                    .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(18.dp))
                Text(
                    text = "Ative o Passe de Códigos Secretos na Loja do Menu Principal para liberar o uso dos códigos.",
                    color = CombatColors.AmberLight,
                    fontFamily = InterFamily,
                    fontSize = 11.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it.uppercase() },
                enabled = career.cheatPassPurchased,
                placeholder = { Text("Ex.: UNLEASH", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("options_cheat_input")
            )
            Button(
                onClick = {
                    val ok = onApplyCheatCode(codeInput)
                    feedbackOk = ok
                    feedback = if (ok) "Código ativado!" else "Código inválido ou passe inativo."
                    if (ok) codeInput = ""
                },
                enabled = career.cheatPassPurchased,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFF1F5F9),
                    contentColor = Color(0xFF070B11)
                ),
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("options_cheat_apply_button")
            ) {
                Text(
                    text = "ATIVAR",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.4.sp
                )
            }
        }

        val status = feedback ?: cheatNotice
        if (status != null) {
            Text(
                text = status,
                color = if (feedbackOk || feedback == null) CombatColors.EmeraldGo else CombatColors.RoseAlert,
                fontFamily = OrbitronFamily,
                fontSize = 10.sp
            )
        }

        Text(
            text = "CÓDIGOS ATIVOS",
            color = Color.White.copy(alpha = 0.72f),
            fontFamily = OrbitronFamily,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp
        )

        if (career.unlockedCheats.isEmpty()) {
            Text(
                text = "Nenhum código ativado ainda.",
                color = CombatColors.SlateMuted,
                fontFamily = InterFamily,
                fontSize = 11.5.sp
            )
        } else {
            CheatCodeId.entries
                .filter { career.unlockedCheats.contains(it.code) }
                .forEach { cheat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cheat.title,
                                color = Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp
                            )
                            Text(
                                text = cheat.description,
                                color = CombatColors.SlateMuted,
                                fontFamily = InterFamily,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = cheat.code,
                            color = CombatColors.AmberGold,
                            fontFamily = OrbitronFamily,
                            fontSize = 9.5.sp
                        )
                    }
                }
        }
    }
}

@Composable
private fun UpdatesOptionsPane() {
    val context = LocalContext.current
    val updateState by GitHubUpdater.state.collectAsStateWithLifecycle()
    val isBusy = updateState is UpdateState.Checking || updateState is UpdateState.Downloading

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PaneHeader(
            title = "ATUALIZAÇÕES",
            subtitle = "Verifica automaticamente ao abrir o jogo e baixa/instala pelo próprio app (tecwagnerti-hub/Racing)"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "VERSÃO INSTALADA",
                    color = Color(0xFF94A3B8),
                    fontFamily = OrbitronFamily,
                    fontSize = 8.5.sp,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = GitHubUpdater.getInstalledBuildLabel(context),
                    color = Color(0xFFF8FAFC),
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            }
            Text(
                text = "CHECK AUTO ON",
                color = CombatColors.EmeraldGo,
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 8.5.sp,
                modifier = Modifier
                    .background(CombatColors.EmeraldGo.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                    .border(1.dp, CombatColors.EmeraldGo.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        val statusBoxColor = when (updateState) {
            is UpdateState.UpToDate -> CombatColors.EmeraldGo
            is UpdateState.ReadyToInstall -> CombatColors.AmberGold
            is UpdateState.Downloading, is UpdateState.Checking -> CombatColors.CyanNeon
            is UpdateState.Error -> CombatColors.RoseAlert
            is UpdateState.Available -> CombatColors.AmberGold
            is UpdateState.Idle -> CombatColors.SlateMuted
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                .border(1.dp, statusBoxColor.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (val s = updateState) {
                is UpdateState.Idle -> {
                    Text(
                        text = "Verificação automática ativa ao abrir o jogo. Toque abaixo para checar agora.",
                        color = CombatColors.SlateMuted,
                        fontFamily = InterFamily,
                        fontSize = 12.sp
                    )
                }
                is UpdateState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = CombatColors.CyanNeon,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Pesquisando nova versão no GitHub...",
                            color = Color.White,
                            fontFamily = InterFamily,
                            fontSize = 12.sp
                        )
                    }
                }
                is UpdateState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Atualizado",
                            tint = CombatColors.EmeraldGo,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = s.message,
                            color = CombatColors.EmeraldGo,
                            fontFamily = InterFamily,
                            fontSize = 12.sp
                        )
                    }
                    s.latestRelease?.let { latest ->
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Text(
                            text = "Última release no GitHub: ${latest.releaseName} (${latest.versionTag})",
                            color = CombatColors.SlateMuted,
                            fontFamily = InterFamily,
                            fontSize = 11.sp
                        )
                        if (latest.apkDownloadUrl != null) {
                            OutlinedButton(
                                onClick = { GitHubUpdater.startDownloadAndInstall(context, latest) },
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CombatColors.AmberGold.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("options_update_redownload_button")
                            ) {
                                Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "BAIXAR E INSTALAR ESTA BUILD",
                                    color = CombatColors.AmberGold,
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
                is UpdateState.Available -> {
                    val hasApk = s.release.apkDownloadUrl != null
                    Text(
                        text = "ATUALIZAÇÃO DISPONÍVEL: ${s.release.releaseName}",
                        color = CombatColors.AmberGold,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp
                    )
                    Text(
                        text = "Tag: ${s.release.versionTag}",
                        color = CombatColors.CyanNeon,
                        fontFamily = InterFamily,
                        fontSize = 11.sp
                    )
                    if (s.release.notes.isNotBlank()) {
                        Text(
                            text = s.release.notes,
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = InterFamily,
                            fontSize = 11.5.sp,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            if (hasApk) {
                                GitHubUpdater.startDownloadAndInstall(context, s.release)
                            } else {
                                GitHubUpdater.openReleaseInBrowser(context, s.release.htmlUrl)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CombatColors.AmberGold,
                            contentColor = Color(0xFF06080C)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("options_update_download_button")
                    ) {
                        Icon(
                            imageVector = if (hasApk) Icons.Filled.Download else Icons.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasApk) "BAIXAR E ATUALIZAR" else "ABRIR NO GITHUB",
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                is UpdateState.Downloading -> {
                    val pct = (s.progress * 100f).roundToInt().coerceIn(0, 100)
                    val dlMb = s.downloadedBytes / (1024f * 1024f)
                    val totMb = if (s.totalBytes > 0L) s.totalBytes / (1024f * 1024f) else -1f
                    Text(
                        text = "Baixando ${s.release.releaseName} ($pct%)...",
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    LinearProgressIndicator(
                        progress = { s.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = CombatColors.CyanNeon,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                    Text(
                        text = if (totMb > 0f) "%.1f MB de %.1f MB · Abrirá o instalador ao concluir".format(dlMb, totMb)
                        else "%.1f MB baixados · Abrirá o instalador ao concluir".format(dlMb),
                        color = CombatColors.SlateMuted,
                        fontFamily = InterFamily,
                        fontSize = 11.sp
                    )
                }
                is UpdateState.ReadyToInstall -> {
                    Text(
                        text = "ATUALIZAÇÃO PRONTA: ${s.release.releaseName}",
                        color = CombatColors.AmberGold,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp
                    )
                    if (GitHubUpdater.needsInstallPermission(context)) {
                        Text(
                            text = "O Android pedirá permissão para instalar atualizações deste app. Ao retornar, o instalador abre sozinho.",
                            color = CombatColors.AmberLight,
                            fontFamily = InterFamily,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { GitHubUpdater.launchApkInstaller(context, s.apkFile) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CombatColors.AmberGold,
                            contentColor = Color(0xFF06080C)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("options_update_install_button")
                    ) {
                        Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "INSTALAR AGORA",
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
                is UpdateState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Erro",
                            tint = CombatColors.RoseAlert,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.message,
                            color = CombatColors.RoseAlert,
                            fontFamily = InterFamily,
                            fontSize = 12.sp
                        )
                    }
                    s.release?.let { retryRel ->
                        Button(
                            onClick = { GitHubUpdater.startDownloadAndInstall(context, retryRel) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CombatColors.AmberGold,
                                contentColor = Color(0xFF06080C)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("TENTAR NOVAMENTE", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { GitHubUpdater.checkForUpdates(context, forceManual = true) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CombatColors.CyanNeon,
                    contentColor = Color(0xFF06080C)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("options_update_check_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (updateState is UpdateState.Checking) "PROCURANDO..." else "PROCURAR ATUALIZAÇÕES",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { GitHubUpdater.openReleaseInBrowser(context, GitHubUpdater.getReleasesPageUrl()) },
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("options_update_releases_button")
            ) {
                Icon(Icons.Filled.OpenInNew, contentDescription = "Releases", tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "RELEASES",
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                )
            }
        }

        Text(
            text = "Por segurança, o download é validado (HTTPS + tamanho + formato APK + SHA-256 quando disponível) e a instalação usa o instalador oficial do Android.",
            color = CombatColors.SlateMuted.copy(alpha = 0.78f),
            fontFamily = InterFamily,
            fontSize = 10.5.sp,
            lineHeight = 14.sp
        )
    }
}

