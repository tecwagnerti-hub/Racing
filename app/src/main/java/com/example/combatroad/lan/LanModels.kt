package com.example.combatroad.lan

import com.example.combatroad.model.CarCategoryId
import com.example.combatroad.model.DifficultyLevel
import com.example.combatroad.model.GamePhase
import com.example.combatroad.model.PowerUpType
import com.example.combatroad.model.WeatherType

enum class LanRole { NONE, HOST, CLIENT }

enum class LanPhase { BROWSER, LOBBY, RACING, PAUSED, FINISHED }

enum class NetworkTransportMode { LOCAL_WIFI, INTERNET_P2P }

data class LanRoomConfig(
    val trackId: String = "costa-do-sol",
    val category: CarCategoryId = CarCategoryId.D,
    val laps: Int = 3,
    val difficulty: DifficultyLevel = DifficultyLevel.PRO,
    val weather: WeatherType? = null,
    val aiCount: Int = 6,
    val trafficEnabled: Boolean = false,
    val policeEnabled: Boolean = false,
    val animalsEnabled: Boolean = false,
    val powerUpsEnabled: Boolean = true
)

data class LanPlayerSlot(
    val slotIndex: Int,
    val name: String,
    val carId: String,
    val paletteId: String? = null,
    val isHost: Boolean = false,
    val isReady: Boolean = false,
    val isAiControlled: Boolean = false,
    val connected: Boolean = true,
    val wins: Int = 0
)

data class LanDiscoveredRoom(
    val roomId: String,
    val roomCode: String = "",
    val roomName: String,
    val hostName: String,
    val hostIp: String,
    val tcpPort: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val hasPassword: Boolean,
    val category: CarCategoryId,
    val trackId: String,
    val lastSeenMs: Long,
    val isOnlineRoom: Boolean = false,
    val hostUid: String = ""
)

data class LanUiState(
    val role: LanRole = LanRole.NONE,
    val phase: LanPhase = LanPhase.BROWSER,
    val transportMode: NetworkTransportMode = NetworkTransportMode.LOCAL_WIFI,
    val localPlayerIndex: Int = 0,
    val localIp: String = "",
    val playerName: String = "Piloto",
    val roomId: String = "",
    val roomCode: String = "",
    val publicEndpoint: String = "",
    val roomName: String = "",
    val hasPassword: Boolean = false,
    val players: List<LanPlayerSlot> = emptyList(),
    val config: LanRoomConfig = LanRoomConfig(),
    val discoveredRooms: List<LanDiscoveredRoom> = emptyList(),
    val isScanning: Boolean = false,
    val requiresGoogleSignIn: Boolean = false,
    val pausedByName: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val canReconnect: Boolean = false,
    val isReconnecting: Boolean = false,
    val reconnectHostIp: String = "",
    val reconnectTcpPort: Int = LanSecurity.TCP_GAME_PORT,
    val reconnectError: String? = null,
    val pingMs: Int = -1
) {
    val isInternetMode: Boolean get() = transportMode == NetworkTransportMode.INTERNET_P2P
    val isHost: Boolean get() = role == LanRole.HOST
    val localSlot: LanPlayerSlot? get() = players.firstOrNull { it.slotIndex == localPlayerIndex }
    val allClientsReady: Boolean
        get() = players.filter { !it.isHost && it.connected && !it.isAiControlled }.all { it.isReady }
    val hasActivePeers: Boolean
        get() = players.any { !it.isHost && it.connected && !it.isAiControlled }
    val isConnectedToPeers: Boolean
        get() = when (role) {
            LanRole.CLIENT -> true
            LanRole.HOST -> hasActivePeers
            LanRole.NONE -> false
        }
}

data class LanInputFrame(
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val steer: Float = 0f,
    val drift: Boolean = false,
    val activeSlot: Int = 0,
    val triggerPowerUp: Boolean = false,
    val triggerBackward: Boolean? = null,
    val dropPowerUp: Boolean = false,
    val cycleCamera: Boolean = false
)

data class LanProjectileSnapshot(
    val id: String,
    val type: PowerUpType,
    val ownerId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val heading: Float,
    val life: Float,
    val armed: Boolean
)

data class LanTrafficSnapshot(
    val id: String,
    val model: String,
    val colorHex: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val heading: Float,
    val speed: Float,
    val isPolice: Boolean,
    val sirenPhase: Float
)

data class LanAnimalSnapshot(
    val id: String,
    val species: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val heading: Float,
    val speed: Float,
    val spooked: Boolean
)

data class LanFeedEvent(
    val id: Long,
    val text: String,
    val attackerId: String,
    val victimId: String,
    val kind: String // "HIT", "WRECK", "INFO"
)

data class LanRacerSnapshot(
    val id: String,
    val name: String,
    val isPlayer: Boolean,
    val playerIndex: Int,
    val isRemoteLanHuman: Boolean,
    val aiReplacedDisconnected: Boolean,
    val carId: String,
    val paletteId: String?,
    val colorHex: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float = 0f,
    val vz: Float = 0f,
    val heading: Float,
    val pitch: Float,
    val roll: Float,
    val speed: Float,
    val steerVisual: Float,
    val airHeight: Float,
    val drifting: Boolean,
    val driftDir: Float,
    val boostTimer: Float,
    val shieldTimer: Float,
    val hp: Float,
    val maxHp: Float,
    val lap: Int,
    val rank: Int,
    val progress: Float,
    val totalDistance: Float,
    val finished: Boolean,
    val finishTime: Float,
    val bestLapTime: Float,
    val wreckTimer: Float,
    val wreckAttackerName: String? = null,
    val wreckWeapon: PowerUpType? = null,
    val fanScore: Int,
    val rpmRatio: Float,
    val gear: Int,
    val onCurb: Boolean,
    val inDraft: Boolean,
    val activeSlot: Int,
    val slots: List<PowerUpType?>,
    val slotCharges: List<Int>,
    val lapTimes: List<Float> = emptyList(),
    val topSpeedKmh: Int = 0,
    val kills: Int = 0,
    val wrecks: Int = 0,
    val weaponHits: Int = 0,
    val powerUpsUsed: Int = 0,
    val totalDriftTime: Float = 0f,
    val damageTaken: Float = 0f
)

data class LanRaceSnapshot(
    val seq: Long = 0L,
    val phase: GamePhase,
    val raceTime: Float,
    val countdownStep: Int,
    val countdownLabel: String,
    val finishCountdown: Float,
    val pausedByName: String?,
    val statusBanner: String?,
    val activePickupMask: List<Boolean>,
    val racers: List<LanRacerSnapshot>,
    val projectiles: List<LanProjectileSnapshot> = emptyList(),
    val traffic: List<LanTrafficSnapshot> = emptyList(),
    val animals: List<LanAnimalSnapshot> = emptyList(),
    val feedEvents: List<LanFeedEvent> = emptyList(),
    val includeWorld: Boolean = true
)
