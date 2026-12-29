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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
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
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xEB05080F),
                        Color(0xC8060A12),
                        Color(0x7A05080F),
                        Color(0x4505080F)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("track_select_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1080.dp)
                .align(Alignment.Center)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xE0070B12), Color(0xB80A1019))
                    ),
                    RoundedCornerShape(2.dp)
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp)),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Flat Grid 2 Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    var backFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { backFocused = it.isFocused }
                            .background(
                                if (backFocused) Color(0xB81E293B) else Color(0x66090E17),
                                RoundedCornerShape(2.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (backFocused) Color.White else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(2.dp)
                            )
                            .testTag("track_select_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar aos Carros",
                            tint = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .background(CombatColors.AmberGold)
                    )
                    Column {
                        Text(
                            text = when (raceMode) {
                                RaceMode.CAREER -> "TRILHA DA CARREIRA"
                                RaceMode.TOURNAMENT -> "COPA HORIZON · 4 ETAPAS"
                                RaceMode.STREET -> "COPA RACHA DE RUA"
                                else -> "CONFIGURAR CORRIDA"
                            },
                            color = CombatColors.AmberGold,
                            fontFamily = OrbitronFamily,
                            fontSize = 8.sp,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "${selectedCar.name.uppercase()} · PISTA E CLIMA",
                            color = Color(0xFFF8FAFC),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            letterSpacing = 2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                // Stark off-white primary CTA strip
                var startFocused by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .onFocusChanged { startFocused = it.isFocused }
                        .background(
                            if (startFocused) Color.White else Color(0xFFF1F5F9),
                            RoundedCornerShape(2.dp)
                        )
                        .clickable(onClick = onStartRace)
                        .testTag("track_start_race_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(CombatColors.AmberGold)
                    )
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (raceMode == RaceMode.TOURNAMENT || raceMode == RaceMode.STREET) "INICIAR COPA" else "INICIAR CORRIDA",
                            color = Color(0xFF070B11),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            letterSpacing = 2.sp
                        )
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF070B11),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

            // Two-Pane Body: Track List (left) + Track Preview & Rules (right)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left: Flat Grid 2 Track list
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(0.45f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(tracks, key = { it.id }) { trk ->
                        val selected = trk.id == selectedTrack.id
                        val accessible = raceMode != RaceMode.CAREER || CareerMissions.isCareerTrackAccessible(trk.id, career)
                        val medal = career.careerMedalsByTrack[trk.id] ?: CareerMedal.NONE
                        var rowFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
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
                                .background(
                                    when {
                                        selected -> if (rowFocused) Color.White else Color(0xFFF1F5F9)
                                        rowFocused -> Color(0xB81E293B)
                                        else -> Color(0x66090E17)
                                    },
                                    RoundedCornerShape(2.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        rowFocused -> Color.White
                                        selected -> CombatColors.AmberGold
                                        else -> Color.White.copy(alpha = 0.08f)
                                    },
                                    shape = RoundedCornerShape(2.dp)
                                )
                                .clickable(enabled = accessible) { onSelectTrack(trk.id) }
                                .testTag("track_item_${trk.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (selected || rowFocused) 4.dp else 2.dp)
                                    .height(52.dp)
                                    .background(
                                        when {
                                            selected -> CombatColors.AmberGold
                                            !accessible -> CombatColors.RoseAlert.copy(alpha = 0.5f)
                                            else -> Color.White.copy(alpha = 0.22f)
                                        }
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = trk.name.uppercase(),
                                        color = when {
                                            selected -> Color(0xFF070B11)
                                            accessible -> Color(0xFFF8FAFC)
                                            else -> Color(0xFF64748B)
                                        },
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        letterSpacing = 1.2.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${trk.location} · ${if (trk.isPointToPoint) "PONTO A PONTO" else "CIRCUITO"}",
                                        color = if (selected) Color(0xFF475569) else Color(0xFF94A3B8),
                                        fontFamily = OrbitronFamily,
                                        fontSize = 7.5.sp,
                                        letterSpacing = 0.8.sp,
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
                                                        tint = if (s <= stars) CombatColors.AmberGold else if (selected) Color(0xFFCBD5E1) else Color.White.copy(alpha = 0.2f),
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
                }

                // Right: Preview + Flat Rules Settings
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                text = selectedTrack.name.uppercase(),
                                color = Color(0xFFF8FAFC),
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = 1.6.sp
                            )
                            Text(
                                text = selectedTrack.description,
                                color = Color(0xFF94A3B8),
                                fontFamily = InterFamily,
                                fontSize = 11.sp,
                                maxLines = 3
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    if (activeMission != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .background(CombatColors.PurpleCareer.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                                .border(1.dp, CombatColors.PurpleCareer.copy(alpha = 0.35f), RoundedCornerShape(2.dp)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(CombatColors.PurpleCareer)
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = null, tint = CombatColors.PurpleCareer, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "MISSÃO SECUNDÁRIA (+${CareerMissions.getScaledMissionPoints(activeMission, difficulty)} PTS)",
                                        color = CombatColors.PurpleCareer,
                                        fontFamily = OrbitronFamily,
                                        fontSize = 7.5.sp,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = "${activeMission.title}: ${activeMission.description}",
                                        color = Color(0xFFF8FAFC),
                                        fontFamily = InterFamily,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    // Difficulty + Laps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "DIFICULDADE DA IA",
                                color = Color(0xFF94A3B8),
                                fontFamily = OrbitronFamily,
                                fontSize = 8.sp,
                                letterSpacing = 1.2.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                DifficultyLevel.entries.forEach { d ->
                                    SelectableChip(
                                        label = d.label.uppercase(),
                                        selected = d == difficulty,
                                        accent = CombatColors.AmberGold,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSetDifficulty(d) }
                                    )
                                }
                            }
                        }

                        if (!selectedTrack.isPointToPoint && raceMode != RaceMode.CAREER && raceMode != RaceMode.STREET) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "VOLTAS (3–9)",
                                    color = Color(0xFF94A3B8),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 8.sp,
                                    letterSpacing = 1.2.sp
                                )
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
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "CLIMA",
                                color = Color(0xFF94A3B8),
                                fontFamily = OrbitronFamily,
                                fontSize = 8.sp,
                                letterSpacing = 1.2.sp
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SelectableChip(
                                    label = "PADRÃO",
                                    selected = selectedWeather == null,
                                    accent = CombatColors.AmberGold,
                                    onClick = { onSetWeather(null) }
                                )
                                WeatherType.entries.forEach { w ->
                                    SelectableChip(
                                        label = w.shortLabel.uppercase(),
                                        selected = selectedWeather == w,
                                        accent = CombatColors.AmberGold,
                                        onClick = { onSetWeather(w) }
                                    )
                                }
                            }
                        }
                    }

                    // Traffic / Police / Animals toggles (Grid 2 key-value rows)
                    if (raceMode == RaceMode.QUICK) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SelectableChip(
                                label = "TRÂNSITO: ${if (trafficEnabled) "ON" else "OFF"}",
                                selected = trafficEnabled,
                                accent = CombatColors.AmberGold,
                                modifier = Modifier.weight(1f),
                                onClick = onToggleTraffic
                            )
                            SelectableChip(
                                label = "POLÍCIA: ${if (policeEnabled) "ON" else "OFF"}",
                                selected = policeEnabled,
                                accent = CombatColors.RoseAlert,
                                modifier = Modifier.weight(1f),
                                onClick = onTogglePolice
                            )
                            SelectableChip(
                                label = "ANIMAIS: ${if (animalsEnabled) "ON" else "OFF"}",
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
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
            maxLines = 1
        )
    }
}
