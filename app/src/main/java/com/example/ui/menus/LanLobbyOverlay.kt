package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.lan.LanDiscoveredRoom
import com.example.combatroad.lan.LanPhase
import com.example.combatroad.lan.LanPlayerSlot
import com.example.combatroad.lan.LanRoomConfig
import com.example.combatroad.lan.LanUiState
import com.example.combatroad.model.CarCategoryId
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.DifficultyLevel
import com.example.combatroad.viewmodel.MenuGamepadAction
import com.example.ui.theme.CombatColors
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow

@Composable
fun LanLobbyOverlay(
    lanState: LanUiState,
    onCreateRoom: (roomName: String, playerName: String, password: String) -> Unit,
    onJoinRoom: (hostIp: String, tcpPort: Int, playerName: String, password: String) -> Unit,
    onJoinByCode: (code: String, playerName: String, password: String) -> Unit = { _, _, _ -> },
    onRefreshScan: () -> Unit,
    onUpdateConfig: (LanRoomConfig) -> Unit,
    onSelectCar: (carId: String, paletteId: String?) -> Unit,
    onKickPlayer: (slotIndex: Int) -> Unit,
    onToggleReady: () -> Unit,
    onStartRace: () -> Unit,
    onDisbandOrLeave: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    menuGamepadActions: SharedFlow<MenuGamepadAction>? = null,
    modifier: Modifier = Modifier
) {
    BackHandler {
        if (lanState.phase == LanPhase.LOBBY) onDisbandOrLeave() else onBack()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xF0040812),
                        Color(0xF4060B16),
                        Color(0xF604070E)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("lan_lobby_overlay"),
        contentAlignment = Alignment.Center
    ) {
        if (lanState.phase == LanPhase.LOBBY) {
            LanRoomLobbyView(
                lanState = lanState,
                onUpdateConfig = onUpdateConfig,
                onSelectCar = onSelectCar,
                onKickPlayer = onKickPlayer,
                onToggleReady = onToggleReady,
                onStartRace = onStartRace,
                onDisbandOrLeave = onDisbandOrLeave
            )
        } else {
            LanBrowserView(
                lanState = lanState,
                menuGamepadActions = menuGamepadActions,
                onCreateRoom = onCreateRoom,
                onJoinRoom = onJoinRoom,
                onJoinByCode = onJoinByCode,
                onRefreshScan = onRefreshScan,
                onDismissError = onDismissError,
                onBack = onBack
            )
        }
    }
}

@Composable
private fun LanBrowserView(
    lanState: LanUiState,
    menuGamepadActions: SharedFlow<MenuGamepadAction>?,
    onCreateRoom: (roomName: String, playerName: String, password: String) -> Unit,
    onJoinRoom: (hostIp: String, tcpPort: Int, playerName: String, password: String) -> Unit,
    onJoinByCode: (code: String, playerName: String, password: String) -> Unit,
    onRefreshScan: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    var playerName by remember(lanState.playerName) { mutableStateOf(lanState.playerName) }
    var roomName by remember(lanState.playerName) { mutableStateOf("Sala ${lanState.playerName}") }
    var usePassword by remember { mutableStateOf(false) }
    var hostPassword by remember { mutableStateOf("") }
    var manualIp by remember { mutableStateOf("") }
    var joinTarget by remember { mutableStateOf<LanDiscoveredRoom?>(null) }
    var joinPassword by remember { mutableStateOf("") }
    var manualPassDialog by remember { mutableStateOf(false) }

    val createBtnFocus = remember { FocusRequester() }
    val manualIpFocus = remember { FocusRequester() }
    val createScroll = rememberScrollState()
    var pendingScrollCreate by remember { mutableStateOf(false) }

    LaunchedEffect(pendingScrollCreate) {
        if (pendingScrollCreate) {
            createScroll.animateScrollTo(createScroll.maxValue)
            runCatching { createBtnFocus.requestFocus() }
            pendingScrollCreate = false
        }
    }

    LaunchedEffect(Unit) {
        delay(90L)
        runCatching { createBtnFocus.requestFocus() }
    }

    LaunchedEffect(menuGamepadActions) {
        menuGamepadActions?.collect { action ->
            when (action) {
                MenuGamepadAction.JUMP_CREATE_ROOM -> {
                    pendingScrollCreate = true
                }
                MenuGamepadAction.TAB_PREV -> {
                    pendingScrollCreate = true
                }
                MenuGamepadAction.TAB_NEXT -> {
                    runCatching { manualIpFocus.requestFocus() }
                }
                else -> {}
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1080.dp)
            .background(Color(0xE6080E1A), RoundedCornerShape(18.dp))
            .border(1.5.dp, CombatColors.CyanNeon.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header with prominent quick "CRIAR SALA" shortcut button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                var backFocused by remember { mutableStateOf(false) }
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .onFocusChanged { backFocused = it.isFocused }
                        .background(if (backFocused) CombatColors.CyanNeon else CombatColors.PanelCard, RoundedCornerShape(10.dp))
                        .border(
                            width = if (backFocused) 2.5.dp else 1.dp,
                            color = if (backFocused) Color.White else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .testTag("lan_browser_back")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = if (backFocused) CombatColors.DeepSpace else CombatColors.CyanNeon
                    )
                }
                Column {
                    Text(
                        "MULTIPLAYER WI-FI · ATÉ 4 JOGADORES",
                        color = CombatColors.CyanNeon,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.5.sp,
                        letterSpacing = 1.sp
                    )
                    Text(
                        "REDE LOCAL",
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 23.sp,
                        letterSpacing = 1.8.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Quick jump / instant create shortcut button
                var quickCreateFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = { pendingScrollCreate = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (quickCreateFocused) Color(0xFFFFD54F) else CombatColors.AmberGold,
                        contentColor = CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .onFocusChanged { quickCreateFocused = it.isFocused }
                        .then(
                            if (quickCreateFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .testTag("lan_jump_create_button")
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CRIAR SALA [Y]", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .background(CombatColors.EmeraldGo.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        .border(1.dp, CombatColors.EmeraldGo.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = CombatColors.EmeraldGo, modifier = Modifier.size(15.dp))
                    Text(lanState.localIp.ifBlank { "WI-FI" }, color = Color.White, fontFamily = OrbitronFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }

                var refreshFocused by remember { mutableStateOf(false) }
                IconButton(
                    onClick = onRefreshScan,
                    modifier = Modifier
                        .size(48.dp)
                        .onFocusChanged { refreshFocused = it.isFocused }
                        .background(if (refreshFocused) CombatColors.CyanNeon else CombatColors.PanelCard, RoundedCornerShape(10.dp))
                        .border(
                            width = if (refreshFocused) 2.5.dp else 1.dp,
                            color = if (refreshFocused) Color.White else CombatColors.CyanNeon.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .testTag("lan_refresh_button")
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Atualizar salas",
                        tint = if (refreshFocused) CombatColors.DeepSpace else CombatColors.CyanNeon
                    )
                }
            }
        }

        lanState.errorMessage?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CombatColors.RoseAlert.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                    .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismissError)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(err, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("OK", color = CombatColors.AmberGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left: Create Room Panel
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
                    .verticalScroll(createScroll)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF101929), Color(0xFF0A111D))),
                        RoundedCornerShape(14.dp)
                    )
                    .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.AddRoad, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(18.dp))
                    Text(
                        "CRIAR SALA (LÍDER)",
                        color = CombatColors.AmberGold,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = 1.sp
                    )
                }

                OutlinedTextField(
                    value = playerName,
                    onValueChange = { playerName = it.take(18) },
                    label = { Text("Seu apelido") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("lan_player_name_input")
                )

                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it.take(22) },
                    label = { Text("Nome da sala") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("lan_room_name_input")
                )

                var passRowFocused by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .onFocusChanged { passRowFocused = it.isFocused }
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (passRowFocused) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                        .border(
                            width = if (passRowFocused) 2.dp else 0.dp,
                            color = if (passRowFocused) CombatColors.AmberGold else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { usePassword = !usePassword }
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (usePassword) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            tint = if (usePassword) CombatColors.AmberGold else CombatColors.SlateMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Colocar senha na sala", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Switch(
                        checked = usePassword,
                        onCheckedChange = { usePassword = it },
                        modifier = Modifier.testTag("lan_password_toggle")
                    )
                }

                if (usePassword) {
                    OutlinedTextField(
                        value = hostPassword,
                        onValueChange = { hostPassword = it.take(16) },
                        label = { Text("Senha da sala") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("lan_host_password_input")
                    )
                }

                Spacer(Modifier.weight(1f))

                var createFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = { onCreateRoom(roomName, playerName, if (usePassword) hostPassword else "") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (createFocused) Color(0xFFFFD54F) else CombatColors.AmberGold,
                        contentColor = CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .focusRequester(createBtnFocus)
                        .onFocusChanged { createFocused = it.isFocused }
                        .then(
                            if (createFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .testTag("lan_create_room_button")
                ) {
                    Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ABRIR SALA AGORA", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            }

            // Right: Discovered Rooms List + Manual IP/Code
            Column(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF0E1726), Color(0xFF0A101B))),
                        RoundedCornerShape(14.dp)
                    )
                    .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SALAS NO MESMO WI-FI",
                        color = CombatColors.CyanNeon,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if (lanState.isScanning) "Procurando..." else "${lanState.discoveredRooms.size} encontrada(s)",
                        color = CombatColors.SlateMuted,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.5.sp
                    )
                }

                if (lanState.discoveredRooms.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.WifiFind, contentDescription = null, tint = CombatColors.CyanNeon.copy(alpha = 0.7f), modifier = Modifier.size(34.dp))
                            Text("Nenhuma sala encontrada ainda.", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Crie sua sala ao lado ou digite o código/IP abaixo.", color = CombatColors.SlateMuted, fontSize = 11.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(lanState.discoveredRooms, key = { it.roomId }) { room ->
                            val trk = Catalog.findTrackById(room.trackId)
                            var joinFocused by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CombatColors.CockpitBg, RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (joinFocused) 2.dp else 1.dp,
                                        color = if (joinFocused) CombatColors.CyanNeon else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (room.hasPassword) Icons.Filled.Lock else Icons.Filled.Wifi,
                                    contentDescription = if (room.hasPassword) "Com senha" else "Aberta",
                                    tint = if (room.hasPassword) CombatColors.AmberGold else CombatColors.EmeraldGo,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(room.roomName, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (room.roomCode.isNotEmpty()) {
                                            Text(
                                                text = room.roomCode,
                                                color = CombatColors.AmberGold,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 10.sp,
                                                modifier = Modifier
                                                    .background(CombatColors.AmberGold.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                                    .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Líder: ${room.hostName} · ${trk.name} · Classe ${room.category.id}",
                                        color = CombatColors.SlateMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("${room.playerCount}/${room.maxPlayers}", color = CombatColors.CyanNeon, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                Button(
                                    onClick = {
                                        if (room.hasPassword) {
                                            joinPassword = ""
                                            joinTarget = room
                                        } else {
                                            onJoinRoom(room.hostIp, room.tcpPort, playerName, "")
                                        }
                                    },
                                    enabled = room.playerCount < room.maxPlayers,
                                    colors = ButtonDefaults.buttonColors(containerColor = CombatColors.CyanNeon, contentColor = CombatColors.DeepSpace),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .onFocusChanged { joinFocused = it.isFocused }
                                        .then(
                                            if (joinFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(8.dp))
                                            else Modifier
                                        )
                                        .testTag("lan_join_${room.roomId}")
                                ) {
                                    Text("ENTRAR", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Quick 4-char Room Code OR direct IP join
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it.take(21) },
                        label = { Text("Código (AB12) ou IP") },
                        placeholder = { Text("AB12 ou 192.168.0.10") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(manualIpFocus)
                            .testTag("lan_manual_ip_input")
                    )
                    var connectFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = {
                            val trimmed = manualIp.trim()
                            if (trimmed.contains(".")) {
                                manualPassDialog = true
                            } else {
                                val upper = trimmed.uppercase()
                                val match = lanState.discoveredRooms.firstOrNull { it.roomCode.equals(upper, ignoreCase = true) }
                                if (match != null && match.hasPassword) {
                                    joinPassword = ""
                                    joinTarget = match
                                } else {
                                    onJoinByCode(upper, playerName, "")
                                }
                            }
                        },
                        enabled = manualIp.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = CombatColors.EmeraldGo, contentColor = CombatColors.DeepSpace),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .onFocusChanged { connectFocused = it.isFocused }
                            .then(
                                if (connectFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(10.dp))
                                else Modifier
                            )
                            .testTag("lan_manual_join_button")
                    ) {
                        Text("CONECTAR", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }
            }
        }

        // Compact gamepad hint bar
        Text(
            text = "Y/START CRIAR SALA  ·  L1/R1 ALTERNAR PAINEL  ·  X ATUALIZAR  ·  ▲▼◄► NAVEGAR  ·  A OK  ·  B VOLTAR",
            color = CombatColors.SlateMuted.copy(alpha = 0.9f),
            fontFamily = OrbitronFamily,
            fontSize = 8.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    joinTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { joinTarget = null },
            title = { Text("Senha: ${target.roomName}") },
            text = {
                OutlinedTextField(
                    value = joinPassword,
                    onValueChange = { joinPassword = it.take(16) },
                    label = { Text("Digite a senha") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val room = target
                    joinTarget = null
                    onJoinRoom(room.hostIp, room.tcpPort, playerName, joinPassword)
                }) { Text("ENTRAR") }
            },
            dismissButton = {
                TextButton(onClick = { joinTarget = null }) { Text("CANCELAR") }
            }
        )
    }

    if (manualPassDialog) {
        AlertDialog(
            onDismissRequest = { manualPassDialog = false },
            title = { Text("Conectar em $manualIp") },
            text = {
                OutlinedTextField(
                    value = joinPassword,
                    onValueChange = { joinPassword = it.take(16) },
                    label = { Text("Senha (se houver)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    manualPassDialog = false
                    onJoinRoom(manualIp, com.example.combatroad.lan.LanSecurity.TCP_GAME_PORT, playerName, joinPassword)
                }) { Text("CONECTAR") }
            },
            dismissButton = {
                TextButton(onClick = { manualPassDialog = false }) { Text("CANCELAR") }
            }
        )
    }
}

@Composable
private fun LanRoomLobbyView(
    lanState: LanUiState,
    onUpdateConfig: (LanRoomConfig) -> Unit,
    onSelectCar: (carId: String, paletteId: String?) -> Unit,
    onKickPlayer: (slotIndex: Int) -> Unit,
    onToggleReady: () -> Unit,
    onStartRace: () -> Unit,
    onDisbandOrLeave: () -> Unit
) {
    val isHost = lanState.isHost
    val cfg = lanState.config
    val classCars = remember(cfg.category) { Catalog.getCarsByCategory(cfg.category) }
    val localSlot = lanState.localSlot
    val myCarId = localSlot?.carId ?: classCars.firstOrNull()?.id ?: "fusca-1600"
    val myRawCar = remember(myCarId, classCars) {
        classCars.firstOrNull { it.id == myCarId } ?: Catalog.findCarById(myCarId)
    }
    val myPalettes = remember(myRawCar.id) { Catalog.getCarColorPalettes(myRawCar) }
    val myActivePalId = localSlot?.paletteId ?: myPalettes.firstOrNull()?.id
    val myPaintedCar = remember(myRawCar.id, myActivePalId) {
        Catalog.applyCarColorPalette(myRawCar, myActivePalId)
    }

    val tracks = Catalog.TRACKS_CATALOG
    val curTrack = Catalog.findTrackById(cfg.trackId)
    val carListState = rememberLazyListState()
    val primaryActionFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(90L)
        runCatching { primaryActionFocus.requestFocus() }
    }
    LaunchedEffect(myRawCar.id, classCars) {
        val idx = classCars.indexOfFirst { it.id == myRawCar.id }
        if (idx >= 0) carListState.animateScrollToItem(idx)
    }

    val connectedCount = lanState.players.count { it.connected }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1100.dp)
            .background(
                Brush.verticalGradient(listOf(Color(0xEB0A1221), Color(0xF2060B15))),
                RoundedCornerShape(20.dp)
            )
            .border(1.5.dp, CombatColors.CyanNeon.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sleek Motorsport Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x880C1524), RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            (if (lanState.hasPassword) CombatColors.AmberGold else CombatColors.EmeraldGo).copy(alpha = 0.16f),
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            (if (lanState.hasPassword) CombatColors.AmberGold else CombatColors.EmeraldGo).copy(alpha = 0.5f),
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (lanState.hasPassword) Icons.Filled.Lock else Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = if (lanState.hasPassword) CombatColors.AmberGold else CombatColors.EmeraldGo,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            lanState.roomName,
                            color = Color.White,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isHost) "LÍDER" else "CONVIDADO",
                            color = CombatColors.DeepSpace,
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            modifier = Modifier
                                .background(if (isHost) CombatColors.AmberGold else CombatColors.CyanNeon, RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${curTrack.name} · ${if (cfg.category == CarCategoryId.BRAZUKA) "BRAZUKA" else "CLASSE ${cfg.category.id}"} · ${cfg.laps} voltas · IP ${lanState.localIp}",
                        color = CombatColors.SlateMuted,
                        fontFamily = InterFamily,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lanState.roomCode.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .background(CombatColors.AmberGold.copy(alpha = 0.16f), RoundedCornerShape(9.dp))
                            .border(1.5.dp, CombatColors.AmberGold.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("lan_lobby_room_code")
                    ) {
                        Text("CÓDIGO", color = CombatColors.AmberLight, fontFamily = OrbitronFamily, fontSize = 8.sp)
                        Text(lanState.roomCode, color = Color.White, fontFamily = OrbitronFamily, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 1.5.sp)
                    }
                }
                Text(
                    text = "$connectedCount/4",
                    color = Color.White,
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(CombatColors.PurpleCareer.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
                        .border(1.dp, CombatColors.PurpleCareer.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Main Split Area: Left 4-Bay Grid Slots (visual car + name + color!) | Right Garage Picker + Config
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: 4-Slot Visual Player Grid + Scoreboard
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SLOTS DA SALA (4 VAGAS)",
                        color = CombatColors.CyanNeon,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if (lanState.allClientsReady) "TODOS PRONTOS" else "AGUARDANDO",
                        color = if (lanState.allClientsReady) CombatColors.EmeraldGo else CombatColors.AmberLight,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Always show 4 motorsport bay slots in a sleek 2x2 grid
                val slotsByIndex = remember(lanState.players) {
                    (0..3).map { idx -> lanState.players.firstOrNull { it.slotIndex == idx } }
                }
                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        for (colIdx in 0..1) {
                            val bayNumber = rowIdx * 2 + colIdx
                            val slot = slotsByIndex[bayNumber]
                            LanPlayerBayCard(
                                bayNumber = bayNumber,
                                slot = slot,
                                isMe = slot?.slotIndex == lanState.localPlayerIndex,
                                viewerIsHost = isHost,
                                onKick = { slot?.let { onKickPlayer(it.slotIndex) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Victory Scoreboard Card (compact)
                val rankedPlayers = remember(lanState.players) {
                    lanState.players.sortedWith(compareByDescending<LanPlayerSlot> { it.wins }.thenBy { it.slotIndex })
                }
                val topWins = rankedPlayers.firstOrNull()?.wins ?: 0
                if (rankedPlayers.any { it.wins > 0 }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xCC0D1625), RoundedCornerShape(12.dp))
                            .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(8.dp)
                            .testTag("lan_victory_scoreboard"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = "Placar de Vitórias", tint = CombatColors.AmberGold, modifier = Modifier.size(14.dp))
                            Text("PLACAR DA SESSÃO", color = CombatColors.AmberLight, fontFamily = OrbitronFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        }
                        rankedPlayers.forEachIndexed { idx, p ->
                            val isLeader = topWins > 0 && p.wins == topWins
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isLeader) CombatColors.AmberGold.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${idx + 1}°  ${p.name}",
                                    color = if (isLeader) Color.White else CombatColors.SlateText,
                                    fontSize = 11.sp,
                                    fontWeight = if (isLeader) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${p.wins} vit.",
                                    color = if (isLeader) CombatColors.AmberLight else CombatColors.CyanNeon,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }

            // Right: Selected Car Miniature + Color Picker + Car Carousel + Host Race Rules
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF0E1726), Color(0xFF09101C))),
                        RoundedCornerShape(14.dp)
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Hero miniature preview + working color swatches RIGHT beside car selection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(myPaintedCar.primaryHex).copy(alpha = 0.22f),
                                    Color(0xFF09111E)
                                )
                            ),
                            RoundedCornerShape(12.dp)
                        )
                        .border(1.2.dp, Color(myPaintedCar.primaryHex).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Real 3D studio car photograph
                    Box(
                        modifier = Modifier
                            .width(142.dp)
                            .height(80.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(myPaintedCar.primaryHex).copy(alpha = 0.20f),
                                        Color(0xBB050911)
                                    )
                                ),
                                RoundedCornerShape(10.dp)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        CarMiniatureCanvas(
                            carSpec = myRawCar,
                            paletteId = myActivePalId,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                            angleDeg = 38f
                        )
                    }

                    // Car Name + Mini Stats + Live Color Palette Buttons!
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = myRawCar.name,
                                color = Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (cfg.category == CarCategoryId.BRAZUKA) "BR" else cfg.category.id,
                                color = CombatColors.DeepSpace,
                                fontFamily = OrbitronFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp,
                                modifier = Modifier
                                    .background(Color(cfg.category.accentHex), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStatBar("VEL", myRawCar.stats.speed, CombatColors.CyanNeon, Modifier.weight(1f))
                            MiniStatBar("ACE", myRawCar.stats.acceleration, CombatColors.AmberGold, Modifier.weight(1f))
                            MiniStatBar("ADR", myRawCar.stats.handling, CombatColors.EmeraldGo, Modifier.weight(1f))
                        }

                        if (myPalettes.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    "COR [X]",
                                    color = CombatColors.SlateMuted,
                                    fontFamily = OrbitronFamily,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 2.dp)
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    myPalettes.take(8).forEach { pal ->
                                        val isActive = myActivePalId == pal.id
                                        var swatchFocused by remember { mutableStateOf(false) }
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .onFocusChanged { swatchFocused = it.isFocused }
                                                .clip(CircleShape)
                                                .clickable { onSelectCar(myRawCar.id, pal.id) }
                                                .testTag("lan_color_${pal.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(if (isActive || swatchFocused) 24.dp else 19.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(pal.primaryHex))
                                                    .border(
                                                        width = if (swatchFocused) 3.dp else if (isActive) 2.5.dp else 1.2.dp,
                                                        color = if (swatchFocused) CombatColors.AmberGold else if (isActive) Color.White else Color.White.copy(alpha = 0.4f),
                                                        shape = CircleShape
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Car Carousel with mini car thumbnails!
                LazyRow(
                    state = carListState,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(classCars, key = { it.id }) { car ->
                        val selected = car.id == myRawCar.id
                        var cardFocused by remember { mutableStateOf(false) }
                        val cardPalId = if (selected) myActivePalId else null
                        Column(
                            modifier = Modifier
                                .width(116.dp)
                                .defaultMinSize(minHeight = 68.dp)
                                .onFocusChanged { cardFocused = it.isFocused }
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        cardFocused -> Color(0xFF1A2940)
                                        selected -> CombatColors.CockpitBg
                                        else -> Color(0xCC070C15)
                                    }
                                )
                                .border(
                                    width = if (cardFocused || selected) 2.dp else 1.dp,
                                    color = when {
                                        cardFocused -> Color.White
                                        selected -> CombatColors.AmberGold
                                        else -> Color.White.copy(alpha = 0.14f)
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    // Preserve current color index only when re-clicking same car
                                    onSelectCar(car.id, if (selected) myActivePalId else null)
                                }
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                                .testTag("lan_car_${car.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            CarMiniatureCanvas(
                                carSpec = car,
                                paletteId = cardPalId,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                angleDeg = 36f
                            )
                            Text(
                                text = car.name,
                                color = if (selected || cardFocused) Color.White else CombatColors.SlateText,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                // Class Selector with L1 / R1 shortcuts clearly marked
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHost) "CLASSE [L1/R1]" else "CLASSE",
                        color = CombatColors.AmberLight,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    Catalog.ALL_CAR_CATEGORIES.forEach { cat ->
                        val active = cfg.category == cat
                        var catFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .onFocusChanged { catFocused = it.isFocused }
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(cat.accentHex) else CombatColors.CockpitBg)
                                .border(
                                    width = if (catFocused) 2.5.dp else if (active) 1.5.dp else 1.dp,
                                    color = if (catFocused) Color.White else if (active) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = isHost) { onUpdateConfig(cfg.copy(category = cat)) }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (cat == CarCategoryId.BRAZUKA) "BR" else cat.id,
                                color = if (active) CombatColors.DeepSpace else Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Track & Rules Quick Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanSettingPill(
                        label = "PISTA",
                        value = curTrack.name,
                        enabled = isHost,
                        onClick = {
                            val idx = tracks.indexOfFirst { it.id == cfg.trackId }.coerceAtLeast(0)
                            val next = tracks[(idx + 1) % tracks.size]
                            onUpdateConfig(cfg.copy(trackId = next.id))
                        }
                    )
                    LanSettingPill(
                        label = "VOLTAS",
                        value = "${cfg.laps}",
                        enabled = isHost,
                        onClick = {
                            val next = if (cfg.laps >= 5) 1 else cfg.laps + 1
                            onUpdateConfig(cfg.copy(laps = next))
                        }
                    )
                    LanSettingPill(
                        label = "IA",
                        value = "${cfg.aiCount}",
                        enabled = isHost,
                        onClick = {
                            val next = if (cfg.aiCount >= 8) 0 else cfg.aiCount + 2
                            onUpdateConfig(cfg.copy(aiCount = next))
                        }
                    )
                    LanSettingPill(
                        label = "DIFIC.",
                        value = cfg.difficulty.label,
                        enabled = isHost,
                        onClick = {
                            val all = DifficultyLevel.entries
                            val next = all[(cfg.difficulty.ordinal + 1) % all.size]
                            onUpdateConfig(cfg.copy(difficulty = next))
                        }
                    )
                    LanSettingPill(
                        label = "POWER-UPS",
                        value = if (cfg.powerUpsEnabled) "ON" else "OFF",
                        enabled = isHost,
                        onClick = { onUpdateConfig(cfg.copy(powerUpsEnabled = !cfg.powerUpsEnabled)) }
                    )
                    LanSettingPill(
                        label = "TRÂNSITO",
                        value = if (cfg.trafficEnabled) "ON" else "OFF",
                        enabled = isHost,
                        onClick = { onUpdateConfig(cfg.copy(trafficEnabled = !cfg.trafficEnabled)) }
                    )
                    LanSettingPill(
                        label = "POLÍCIA",
                        value = if (cfg.policeEnabled) "ON" else "OFF",
                        enabled = isHost,
                        onClick = { onUpdateConfig(cfg.copy(policeEnabled = !cfg.policeEnabled)) }
                    )
                }
            }
        }

        // Bottom Action Bar with explicit gamepad badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            var leaveFocused by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = onDisbandOrLeave,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .onFocusChanged { leaveFocused = it.isFocused }
                    .then(
                        if (leaveFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(10.dp))
                        else Modifier
                    )
                    .testTag("lan_leave_button")
            ) {
                Text(
                    if (isHost) "DESFAZER [B]" else "SAIR [B]",
                    color = CombatColors.RoseAlert,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
            }

            Text(
                text = if (isHost) "L1/R1 CLASSE · X COR · START/Y COMEÇAR" else "X COR · START/Y PRONTO · B SAIR",
                color = CombatColors.SlateMuted,
                fontFamily = OrbitronFamily,
                fontSize = 8.sp,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            if (isHost) {
                var startFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = onStartRace,
                    enabled = lanState.allClientsReady,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (startFocused) Color(0xFFFFD54F) else CombatColors.AmberGold,
                        contentColor = CombatColors.DeepSpace,
                        disabledContainerColor = CombatColors.PanelCard,
                        disabledContentColor = CombatColors.SlateMuted
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .focusRequester(primaryActionFocus)
                        .onFocusChanged { startFocused = it.isFocused }
                        .then(
                            if (startFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .testTag("lan_start_race_button")
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (lanState.allClientsReady) "COMEÇAR [START/Y]" else "AGUARDANDO PRONTOS...",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            } else {
                val ready = localSlot?.isReady == true
                var readyFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = onToggleReady,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (ready) CombatColors.PanelCard else CombatColors.EmeraldGo,
                        contentColor = if (ready) Color.White else CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .focusRequester(primaryActionFocus)
                        .onFocusChanged { readyFocused = it.isFocused }
                        .then(
                            if (readyFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .testTag("lan_ready_button")
                ) {
                    Icon(if (ready) Icons.Filled.Close else Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (ready) "CANCELAR [START/Y]" else "PRONTO! [START/Y]",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun LanPlayerBayCard(
    bayNumber: Int,
    slot: LanPlayerSlot?,
    isMe: Boolean,
    viewerIsHost: Boolean,
    onKick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (slot == null) {
        Column(
            modifier = modifier
                .height(126.dp)
                .background(Color(0x550B111C), RoundedCornerShape(13.dp))
                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(13.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.DirectionsCar,
                contentDescription = "Vaga livre",
                tint = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "VAGA #${bayNumber + 1}",
                color = CombatColors.SlateMuted.copy(alpha = 0.65f),
                fontFamily = OrbitronFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Aguardando piloto...",
                color = CombatColors.SlateMuted.copy(alpha = 0.45f),
                fontFamily = InterFamily,
                fontSize = 9.5.sp
            )
        }
        return
    }

    val rawCar = Catalog.findCarById(slot.carId)
    val paintedCar = remember(slot.carId, slot.paletteId) {
        Catalog.applyCarColorPalette(rawCar, slot.paletteId)
    }
    val carColor = Color(paintedCar.primaryHex)
    val borderColor = when {
        slot.isHost -> CombatColors.AmberGold
        slot.isReady -> CombatColors.EmeraldGo
        isMe -> CombatColors.CyanNeon
        else -> carColor.copy(alpha = 0.55f)
    }

    Column(
        modifier = modifier
            .height(126.dp)
            .background(
                Brush.verticalGradient(
                    listOf(
                        carColor.copy(alpha = 0.18f),
                        Color(0xFF0A111D)
                    )
                ),
                RoundedCornerShape(13.dp)
            )
            .border(if (isMe) 2.dp else 1.2.dp, borderColor, RoundedCornerShape(13.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top row: Player name + status / host kick
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = slot.name,
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isMe) {
                    Text(
                        "VOCÊ",
                        color = CombatColors.DeepSpace,
                        fontFamily = OrbitronFamily,
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .background(CombatColors.CyanNeon, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            if (slot.isHost) {
                Text(
                    "LÍDER",
                    color = CombatColors.DeepSpace,
                    fontFamily = OrbitronFamily,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .background(CombatColors.AmberGold, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            } else {
                Text(
                    text = if (slot.isReady) "PRONTO" else "AGUARD.",
                    color = if (slot.isReady) CombatColors.DeepSpace else CombatColors.AmberLight,
                    fontFamily = OrbitronFamily,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .background(
                            if (slot.isReady) CombatColors.EmeraldGo else CombatColors.AmberGold.copy(alpha = 0.16f),
                            RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Center: Miniature car preview of what this player is choosing!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 2.dp)
                .background(Color(0x66050910), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            CarMiniatureCanvas(
                carSpec = rawCar,
                paletteId = slot.paletteId,
                modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                angleDeg = 36f
            )
            if (viewerIsHost && !slot.isHost) {
                IconButton(
                    onClick = onKick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("lan_kick_${slot.slotIndex}")
                ) {
                    Icon(
                        Icons.Filled.PersonRemove,
                        contentDescription = "Remover ${slot.name}",
                        tint = CombatColors.RoseAlert,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Bottom: Car color dot + car name + wins
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(carColor, CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                )
                Text(
                    text = rawCar.name,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (slot.wins > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = "${slot.wins} vitórias", tint = CombatColors.AmberGold, modifier = Modifier.size(11.dp))
                    Text("${slot.wins}", color = CombatColors.AmberLight, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun MiniStatBar(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = "$label $value",
            color = CombatColors.SlateMuted,
            fontFamily = OrbitronFamily,
            fontSize = 6.5.sp,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((value / 100f).coerceIn(0.08f, 1f))
                    .background(color)
            )
        }
    }
}

@Composable
private fun LanSettingPill(
    label: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 76.dp, minHeight = 48.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) CombatColors.CyanNeon.copy(alpha = 0.24f) else CombatColors.CockpitBg)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    enabled -> CombatColors.CyanNeon.copy(alpha = 0.45f)
                    else -> Color.White.copy(alpha = 0.12f)
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, color = CombatColors.SlateMuted, fontFamily = OrbitronFamily, fontSize = 7.sp, fontWeight = FontWeight.Bold)
        Text(value, color = if (enabled) Color.White else CombatColors.SlateText, fontFamily = RajdhaniFamily, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
fun LanReconnectOverlay(
    lanState: LanUiState,
    onReconnect: () -> Unit,
    onExitToMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onExitToMenu()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xCC040914))
            .safeDrawingPadding()
            .padding(20.dp)
            .testTag("lan_reconnect_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .background(CombatColors.DeepSpace.copy(alpha = 0.98f), RoundedCornerShape(20.dp))
                .border(1.5.dp, CombatColors.AmberGold.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(CombatColors.AmberGold.copy(alpha = 0.16f), CircleShape)
                    .border(1.5.dp, CombatColors.AmberGold.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.WifiOff,
                    contentDescription = "Conexão perdida",
                    tint = CombatColors.AmberGold,
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = "CONEXÃO PERDIDA",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )

            Text(
                text = "A conexão com a sala (${lanState.roomName.ifBlank { lanState.reconnectHostIp }}) caiu. Uma IA assumiu o seu carro temporariamente — reconecte para reassumir o controle!",
                color = CombatColors.SlateText,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )

            lanState.reconnectError?.let { err ->
                Text(
                    text = err,
                    color = CombatColors.RoseAlert,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CombatColors.RoseAlert.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            Button(
                onClick = onReconnect,
                enabled = !lanState.isReconnecting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CombatColors.EmeraldGo,
                    contentColor = CombatColors.DeepSpace
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("lan_reconnect_button")
            ) {
                if (lanState.isReconnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.5.dp,
                        color = CombatColors.DeepSpace
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("RECONECTANDO...", fontWeight = FontWeight.ExtraBold)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("TENTAR RECONECTAR", fontWeight = FontWeight.ExtraBold)
                }
            }

            OutlinedButton(
                onClick = onExitToMenu,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("lan_disconnect_exit_button")
            ) {
                Text("SAIR PARA O MENU", color = CombatColors.RoseAlert, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
