package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.CareerMissions
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.TournamentManager
import com.example.combatroad.model.*
import com.example.ui.hud.CareerMedalBadge
import com.example.ui.hud.TrackMinimapCanvas
import com.example.ui.theme.CombatColors
import kotlinx.coroutines.delay

@Composable
fun TrackSelectOverlay(
    raceMode: RaceMode,
    selectedCar: CarSpec,
    selectedTrack: TrackSpec,
    builtTrack: BuiltTrack,
    laps: Int,
    difficulty: DifficultyLevel,
    selectedWeather: WeatherType?,
    trafficEnabled: Boolean,
    policeEnabled: Boolean,
    animalsEnabled: Boolean,
    career: CareerRecords,
    onSelectTrack: (String) -> Unit,
    onSetLaps: (Int) -> Unit,
    onSetDifficulty: (DifficultyLevel) -> Unit,
    onSetWeather: (WeatherType?) -> Unit,
    onToggleTraffic: () -> Unit,
    onTogglePolice: () -> Unit,
    onToggleAnimals: () -> Unit,
    onBack: () -> Unit,
    onStartRace: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val tracks = when (raceMode) {
        RaceMode.CAREER -> CareerMissions.getCareerTrackSpecs()
        RaceMode.STREET -> Catalog.TRACKS_CATALOG.filter { TournamentManager.STREET_TRACK_CATALOG_IDS.contains(it.id) }
        else -> Catalog.TRACKS_CATALOG
    }
    val listState = rememberLazyListState()
    val selectedTrackIdx = tracks.indexOfFirst { it.id == selectedTrack.id }
    val initialTrackFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80L)
        runCatching { initialTrackFocus.requestFocus() }
    }
    LaunchedEffect(selectedTrack.id, tracks) {
        if (selectedTrackIdx >= 0) {
            listState.animateScrollToItem(selectedTrackIdx)
        }
    }
    val activeMission = if (raceMode == RaceMode.CAREER) {
        CareerMissions.getActiveCareerMissionForTrack(career, selectedTrack.id)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CombatColors.DeepSpace.copy(alpha = 0.88f))
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("track_select_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1060.dp)
                .align(Alignment.Center)
                .background(CombatColors.DeepSpace.copy(alpha = 0.96f), RoundedCornerShape(20.dp))
                .border(1.5.dp, CombatColors.CyanNeon.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    var backFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { backFocused = it.isFocused }
                            .background(
                                if (backFocused) CombatColors.CyanNeon.copy(alpha = 0.28f) else CombatColors.PanelCard,
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = if (backFocused) 2.5.dp else 1.dp,
                                color = if (backFocused) CombatColors.CyanNeon else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("track_select_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar aos Carros",
                            tint = CombatColors.CyanNeon
                        )
                    }
                    Column {
                        Text(
                            text = when (raceMode) {
                                RaceMode.CAREER -> "TRILHA DA CARREIRA"
                                RaceMode.TOURNAMENT -> "COPA HORIZON · 4 ETAPAS"
                                RaceMode.STREET -> "COPA RACHA DE RUA"
                                else -> "CONFIGURAR CORRIDA"
                            },
                            color = CombatColors.CyanNeon,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "${selectedCar.name} · PISTA E CLIMA",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                var startFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = onStartRace,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (startFocused) Color(0xFFFFD54F) else CombatColors.AmberGold,
                        contentColor = CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .onFocusChanged { startFocused = it.isFocused }
                        .border(
                            width = if (startFocused) 2.5.dp else 0.dp,
                            color = if (startFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .testTag("track_start_race_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (raceMode == RaceMode.TOURNAMENT || raceMode == RaceMode.STREET) "INICIAR COPA" else "INICIAR CORRIDA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Two-Pane Body: Track List (left) + Track Preview & Rules (right)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left: Track list
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(0.46f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(tracks, key = { it.id }) { trk ->
                        val selected = trk.id == selectedTrack.id
                        val accessible = raceMode != RaceMode.CAREER || CareerMissions.isCareerTrackAccessible(trk.id, career)
                        val medal = career.careerMedalsByTrack[trk.id] ?: CareerMedal.NONE
                        var rowFocused by remember { mutableStateOf(false) }
                        val itemMod = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .let { m ->
                                if (trk.id == selectedTrack.id || (selectedTrackIdx < 0 && trk == tracks.firstOrNull())) {
                                    m.focusRequester(initialTrackFocus)
                                } else m
                            }
                            .onFocusChanged { fs ->
                                rowFocused = fs.isFocused
                                if (fs.isFocused && accessible && trk.id != selectedTrack.id) {
                                    onSelectTrack(trk.id)
                                }
                            }
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown &&
                                    (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)
                                ) {
                                    val diffs = DifficultyLevel.entries
                                    val cur = diffs.indexOf(difficulty).coerceAtLeast(0)
                                    val delta = if (ev.key == Key.DirectionRight) 1 else -1
                                    onSetDifficulty(diffs[(cur + delta + diffs.size) % diffs.size])
                                    true
                                } else false
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    rowFocused -> CombatColors.CyanNeon.copy(alpha = 0.24f)
                                    selected -> CombatColors.CockpitBg
                                    else -> CombatColors.PanelDark
                                }
                            )
                            .border(
                                width = if (rowFocused) 2.5.dp else if (selected) 2.dp else 1.dp,
                                color = when {
                                    rowFocused -> Color.White
                                    selected -> CombatColors.CyanNeon
                                    else -> Color.White.copy(alpha = 0.12f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable(enabled = accessible) { onSelectTrack(trk.id) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("track_item_${trk.id}")
                        Row(
                            modifier = itemMod,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = trk.name,
                                    color = if (accessible) Color.White else CombatColors.SlateMuted,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${trk.location} · ${if (trk.isPointToPoint) "Ponto a Ponto" else "Circuito"}",
                                    color = CombatColors.SlateMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!accessible) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Pista Bloqueada",
                                    tint = CombatColors.RoseAlert,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                val stars = career.bestStarsByTrack[trk.id] ?: 0
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (stars > 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                            for (s in 1..3) {
                                                Icon(
                                                    imageVector = Icons.Filled.Star,
                                                    contentDescription = null,
                                                    tint = if (s <= stars) Color(0xFFFACC15) else Color.White.copy(alpha = 0.2f),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (medal != CareerMedal.NONE) {
                                        CareerMedalBadge(medal = medal, compact = true)
                                    }
                                }
                            }
                        }
                    }
                }

                // Right: Preview + Settings
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .background(CombatColors.PanelDark, RoundedCornerShape(14.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackMinimapCanvas(
                            track = builtTrack,
                            racers = emptyList(),
                            accentHex = selectedTrack.accentLightHex,
                            size = 86.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = selectedTrack.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = selectedTrack.description,
                                color = CombatColors.SlateMuted,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 11.sp,
                                maxLines = 3
                            )
                        }
                    }

                    if (activeMission != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CombatColors.PurpleCareer.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                                .border(1.dp, CombatColors.PurpleCareer.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = CombatColors.PurpleCareer, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "MISSÃO SECUNDÁRIA (+${CareerMissions.getScaledMissionPoints(activeMission, difficulty)} PTS)",
                                    color = CombatColors.PurpleCareer,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "${activeMission.title}: ${activeMission.description}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    // Difficulty + Laps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("DIFICULDADE DA IA  (◄ ►)", color = CombatColors.SlateMuted, style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DifficultyLevel.entries.forEach { d ->
                                    val act = d == difficulty
                                    SelectableChip(
                                        label = d.label,
                                        selected = act,
                                        accent = CombatColors.EmeraldGo,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSetDifficulty(d) }
                                    )
                                }
                            }
                        }

                        if (!selectedTrack.isPointToPoint && raceMode != RaceMode.CAREER && raceMode != RaceMode.STREET) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("VOLTAS (3–9)", color = CombatColors.SlateMuted, style = MaterialTheme.typography.labelSmall)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SelectableChip(
                                        label = "−",
                                        selected = false,
                                        accent = CombatColors.AmberGold,
                                        onClick = { onSetLaps((laps - 1).coerceIn(3, 9)) }
                                    )
                                    SelectableChip(
                                        label = "${laps.coerceIn(3, 9)}",
                                        selected = true,
                                        accent = CombatColors.AmberGold,
                                        onClick = {
                                            val next = if (laps >= 9) 3 else laps + 1
                                            onSetLaps(next)
                                        }
                                    )
                                    SelectableChip(
                                        label = "+",
                                        selected = false,
                                        accent = CombatColors.AmberGold,
                                        onClick = { onSetLaps((laps + 1).coerceIn(3, 9)) }
                                    )
                                }
                            }
                        }
                    }

                    // Weather selector
                    if (raceMode != RaceMode.CAREER) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("CLIMA", color = CombatColors.SlateMuted, style = MaterialTheme.typography.labelSmall)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SelectableChip(
                                    label = "Padrão",
                                    selected = selectedWeather == null,
                                    accent = CombatColors.CyanNeon,
                                    onClick = { onSetWeather(null) }
                                )
                                WeatherType.entries.forEach { w ->
                                    SelectableChip(
                                        label = w.shortLabel,
                                        selected = selectedWeather == w,
                                        accent = CombatColors.CyanNeon,
                                        onClick = { onSetWeather(w) }
                                    )
                                }
                            }
                        }
                    }

                    // Traffic / Police / Animals toggles
                    if (raceMode == RaceMode.QUICK) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SelectableChip(
                                label = "Trânsito: ${if (trafficEnabled) "SIM" else "NÃO"}",
                                selected = trafficEnabled,
                                accent = CombatColors.AmberGold,
                                modifier = Modifier.weight(1f),
                                onClick = onToggleTraffic
                            )
                            SelectableChip(
                                label = "Polícia: ${if (policeEnabled) "SIM" else "NÃO"}",
                                selected = policeEnabled,
                                accent = CombatColors.RoseAlert,
                                modifier = Modifier.weight(1f),
                                onClick = onTogglePolice
                            )
                            SelectableChip(
                                label = "Animais: ${if (animalsEnabled) "SIM" else "NÃO"}",
                                selected = animalsEnabled,
                                accent = CombatColors.EmeraldGo,
                                modifier = Modifier.weight(1f),
                                onClick = onToggleAnimals
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    focused -> accent
                    selected -> accent.copy(alpha = 0.25f)
                    else -> CombatColors.PanelCard
                }
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> accent
                    else -> Color.White.copy(alpha = 0.14f)
                },
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                focused -> CombatColors.DeepSpace
                selected -> Color.White
                else -> CombatColors.SlateMuted
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (focused || selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}
