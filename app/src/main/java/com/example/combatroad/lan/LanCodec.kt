package com.example.combatroad.lan

import com.example.combatroad.model.CarCategoryId
import com.example.combatroad.model.DifficultyLevel
import com.example.combatroad.model.GamePhase
import com.example.combatroad.model.PowerUpType
import com.example.combatroad.model.WeatherType
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import kotlin.math.roundToInt

object LanCodec {

    private const val BIN_MAGIC_0: Byte = 0x43 // 'C'
    private const val BIN_MAGIC_1: Byte = 0x52 // 'R'
    private const val BIN_TYPE_POSE: Byte = 0x50 // 'P'
    private const val BIN_TYPE_INPUT: Byte = 0x49 // 'I'
    private const val BIN_HEADER_SIZE = 26
    private const val BIN_RACER_SIZE = 43
    private const val BIN_INPUT_SIZE = 29

    fun isBinaryPosePacket(data: ByteArray, length: Int): Boolean =
        length >= BIN_HEADER_SIZE && data[0] == BIN_MAGIC_0 && data[1] == BIN_MAGIC_1 && data[2] == BIN_TYPE_POSE

    fun isBinaryInputPacket(data: ByteArray, length: Int): Boolean =
        length >= BIN_INPUT_SIZE && data[0] == BIN_MAGIC_0 && data[1] == BIN_MAGIC_1 && data[2] == BIN_TYPE_INPUT

    private fun normalizeHeadingRad(rad: Float): Float {
        var h = rad % (2f * kotlin.math.PI.toFloat())
        if (h > kotlin.math.PI.toFloat()) h -= 2f * kotlin.math.PI.toFloat()
        if (h < -kotlin.math.PI.toFloat()) h += 2f * kotlin.math.PI.toFloat()
        return h
    }

    private fun hexToBytes16(hex: String): ByteArray {
        val out = ByteArray(16)
        val n = minOf(hex.length / 2, 16)
        for (i in 0 until n) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return ByteArray(16)
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private fun bytes16ToHex(bytes: ByteArray): String {
        val chars = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = chars[v ushr 4]
            out[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(out)
    }

    data class BinaryInputPacket(
        val slot: Int,
        val tokenHex: String,
        val seq: Long,
        val input: LanInputFrame
    )

    fun encodeBinaryInput(slot: Int, tokenHex: String, seq: Long, input: LanInputFrame): ByteArray {
        val buf = ByteBuffer.allocate(BIN_INPUT_SIZE)
        buf.put(BIN_MAGIC_0)
        buf.put(BIN_MAGIC_1)
        buf.put(BIN_TYPE_INPUT)
        buf.put(slot.coerceIn(0, 15).toByte())
        buf.putInt(seq.toInt())
        buf.put((input.throttle.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
        buf.put((input.brake.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
        buf.put((input.steer.coerceIn(-1f, 1f) * 127f).roundToInt().toByte())
        var flags = 0
        if (input.drift) flags = flags or 1
        buf.put(flags.toByte())
        buf.put(input.activeSlot.coerceIn(0, 2).toByte())
        buf.put(hexToBytes16(tokenHex))
        return buf.array()
    }

    fun decodeBinaryInput(data: ByteArray, length: Int): BinaryInputPacket? {
        if (!isBinaryInputPacket(data, length)) return null
        val buf = ByteBuffer.wrap(data, 0, length)
        buf.position(3)
        val slot = buf.get().toInt() and 0xFF
        val seq = buf.int.toLong() and 0xFFFFFFFFL
        val throttle = (buf.get().toInt() and 0xFF) / 255f
        val brake = (buf.get().toInt() and 0xFF) / 255f
        val steer = (buf.get() / 127f).coerceIn(-1f, 1f)
        val flags = buf.get().toInt() and 0xFF
        val activeSlot = (buf.get().toInt() and 0xFF).coerceIn(0, 2)
        val tok = ByteArray(16)
        buf.get(tok)
        return BinaryInputPacket(
            slot = slot,
            tokenHex = bytes16ToHex(tok),
            seq = seq,
            input = LanInputFrame(
                throttle = throttle,
                brake = brake,
                steer = steer,
                drift = (flags and 1) != 0,
                activeSlot = activeSlot
            )
        )
    }

    fun encodeBinaryPose(snap: LanRaceSnapshot): ByteArray {
        val count = snap.racers.size.coerceAtMost(24)
        val buf = ByteBuffer.allocate(BIN_HEADER_SIZE + count * BIN_RACER_SIZE)
        buf.put(BIN_MAGIC_0)
        buf.put(BIN_MAGIC_1)
        buf.put(BIN_TYPE_POSE)
        buf.put(snap.phase.ordinal.toByte())
        buf.putInt(snap.seq.toInt())
        buf.putFloat(snap.raceTime)
        buf.put(snap.countdownStep.coerceIn(0, 127).toByte())
        buf.putFloat(snap.finishCountdown)
        buf.put(count.toByte())
        var mask = 0L
        val mLen = snap.activePickupMask.size.coerceAtMost(64)
        for (i in 0 until mLen) {
            if (snap.activePickupMask[i]) mask = mask or (1L shl i)
        }
        buf.putLong(mask)
        val allTypes = PowerUpType.entries
        for (i in 0 until count) {
            val r = snap.racers[i]
            buf.putInt(r.id.hashCode())
            buf.putFloat(r.x)
            buf.putFloat(r.y)
            buf.putFloat(r.z)
            buf.putShort((r.vx * 20f).roundToInt().coerceIn(-32767, 32767).toShort())
            buf.putShort((r.vz * 20f).roundToInt().coerceIn(-32767, 32767).toShort())
            val normHeading = normalizeHeadingRad(r.heading)
            buf.putShort((normHeading * 10000f).roundToInt().coerceIn(-32767, 32767).toShort())
            buf.put((r.pitch * 50f).roundToInt().coerceIn(-127, 127).toByte())
            buf.put((r.roll * 50f).roundToInt().coerceIn(-127, 127).toByte())
            buf.putShort((r.speed * 20f).roundToInt().coerceIn(-32767, 32767).toShort())
            buf.put((r.steerVisual * 100f).roundToInt().coerceIn(-127, 127).toByte())
            buf.put((r.airHeight * 15f).roundToInt().coerceIn(0, 255).toByte())
            var flags = 0
            if (r.isPlayer) flags = flags or 1
            if (r.drifting) flags = flags or 2
            if (r.finished) flags = flags or 4
            if (r.onCurb) flags = flags or 8
            if (r.inDraft) flags = flags or 16
            if (r.aiReplacedDisconnected) flags = flags or 32
            if (r.boostTimer > 0f) flags = flags or 64
            if (r.shieldTimer > 0f) flags = flags or 128
            buf.put(flags.toByte())
            val hpRatio = if (r.maxHp > 0f) ((r.hp / r.maxHp) * 255f).roundToInt().coerceIn(0, 255) else 255
            buf.put(hpRatio.toByte())
            buf.put(r.lap.coerceIn(0, 255).toByte())
            buf.put(r.rank.coerceIn(0, 255).toByte())
            buf.putShort((r.progress * 65535f).roundToInt().coerceIn(0, 65535).toShort())
            buf.put((r.wreckTimer * 25f).roundToInt().coerceIn(0, 255).toByte())
            val gearNibble = r.gear.coerceIn(0, 15) shl 4
            val rpmNibble = (r.rpmRatio * 15f).roundToInt().coerceIn(0, 15)
            buf.put((gearNibble or rpmNibble).toByte())
            buf.put(r.activeSlot.coerceIn(0, 2).toByte())
            for (s in 0 until 3) {
                val t = r.slots.getOrNull(s)
                buf.put((t?.ordinal ?: -1).toByte())
            }
            for (s in 0 until 3) {
                buf.put((r.slotCharges.getOrNull(s) ?: 0).coerceIn(0, 255).toByte())
            }
        }
        return buf.array()
    }

    data class BinaryPosePacket(
        val seq: Long,
        val phase: GamePhase,
        val raceTime: Float,
        val countdownStep: Int,
        val finishCountdown: Float,
        val pickupMaskLong: Long,
        val racers: List<BinaryRacerPose>
    )

    data class BinaryRacerPose(
        val idHash: Int,
        val x: Float,
        val y: Float,
        val z: Float,
        val vx: Float,
        val vz: Float,
        val heading: Float,
        val pitch: Float,
        val roll: Float,
        val speed: Float,
        val steerVisual: Float,
        val airHeight: Float,
        val isPlayer: Boolean,
        val drifting: Boolean,
        val finished: Boolean,
        val onCurb: Boolean,
        val inDraft: Boolean,
        val aiReplaced: Boolean,
        val boosting: Boolean,
        val shielded: Boolean,
        val hpRatio: Float,
        val lap: Int,
        val rank: Int,
        val progress: Float,
        val wreckTimer: Float,
        val gear: Int,
        val rpmRatio: Float,
        val activeSlot: Int,
        val slot0: PowerUpType?,
        val slot1: PowerUpType?,
        val slot2: PowerUpType?,
        val charge0: Int,
        val charge1: Int,
        val charge2: Int
    )

    fun decodeBinaryPose(data: ByteArray, length: Int): BinaryPosePacket? {
        if (!isBinaryPosePacket(data, length)) return null
        val buf = ByteBuffer.wrap(data, 0, length)
        buf.position(3)
        val phaseOrd = (buf.get().toInt() and 0xFF).coerceIn(0, GamePhase.entries.size - 1)
        val phase = GamePhase.entries[phaseOrd]
        val seq = buf.int.toLong() and 0xFFFFFFFFL
        val raceTime = buf.float
        val countdownStep = buf.get().toInt() and 0xFF
        val finishCountdown = buf.float
        val count = buf.get().toInt() and 0xFF
        if (count > 24 || length < BIN_HEADER_SIZE + count * BIN_RACER_SIZE) return null
        val mask = buf.long
        val allTypes = PowerUpType.entries
        val racers = ArrayList<BinaryRacerPose>(count)
        for (i in 0 until count) {
            val idHash = buf.int
            val x = buf.float
            val y = buf.float
            val z = buf.float
            val vx = buf.short / 20f
            val vz = buf.short / 20f
            val heading = buf.short / 10000f
            val pitch = buf.get() / 50f
            val roll = buf.get() / 50f
            val speed = buf.short / 20f
            val steerVisual = buf.get() / 100f
            val airHeight = (buf.get().toInt() and 0xFF) / 15f
            val flags = buf.get().toInt() and 0xFF
            val hpRatio = (buf.get().toInt() and 0xFF) / 255f
            val lap = buf.get().toInt() and 0xFF
            val rank = buf.get().toInt() and 0xFF
            val progress = (buf.short.toInt() and 0xFFFF) / 65535f
            val wreckTimer = (buf.get().toInt() and 0xFF) / 25f
            val gearRpm = buf.get().toInt() and 0xFF
            val gear = (gearRpm ushr 4).coerceIn(1, 8)
            val rpmRatio = (gearRpm and 0x0F) / 15f
            val activeSlot = (buf.get().toInt() and 0xFF).coerceIn(0, 2)
            fun ordToType(b: Byte): PowerUpType? {
                val o = b.toInt()
                return if (o in allTypes.indices) allTypes[o] else null
            }
            val s0 = ordToType(buf.get())
            val s1 = ordToType(buf.get())
            val s2 = ordToType(buf.get())
            val c0 = buf.get().toInt() and 0xFF
            val c1 = buf.get().toInt() and 0xFF
            val c2 = buf.get().toInt() and 0xFF
            racers.add(
                BinaryRacerPose(
                    idHash = idHash,
                    x = x, y = y, z = z, vx = vx, vz = vz,
                    heading = heading, pitch = pitch, roll = roll,
                    speed = speed, steerVisual = steerVisual, airHeight = airHeight,
                    isPlayer = (flags and 1) != 0,
                    drifting = (flags and 2) != 0,
                    finished = (flags and 4) != 0,
                    onCurb = (flags and 8) != 0,
                    inDraft = (flags and 16) != 0,
                    aiReplaced = (flags and 32) != 0,
                    boosting = (flags and 64) != 0,
                    shielded = (flags and 128) != 0,
                    hpRatio = hpRatio, lap = lap, rank = rank,
                    progress = progress, wreckTimer = wreckTimer,
                    gear = gear, rpmRatio = rpmRatio, activeSlot = activeSlot,
                    slot0 = s0, slot1 = s1, slot2 = s2,
                    charge0 = c0, charge1 = c1, charge2 = c2
                )
            )
        }
        return BinaryPosePacket(seq, phase, raceTime, countdownStep, finishCountdown, mask, racers)
    }

    private fun r2(v: Float): Double = (v.coerceIn(-99999f, 99999f) * 100f).roundToInt() / 100.0
    private fun r3(v: Float): Double = (v.coerceIn(-99999f, 99999f) * 1000f).roundToInt() / 1000.0

    fun encodeConfig(c: LanRoomConfig): JSONObject = JSONObject().apply {
        put("trackId", c.trackId)
        put("category", c.category.id)
        put("laps", c.laps.coerceIn(1, 5))
        put("difficulty", c.difficulty.id)
        if (c.weather != null) put("weather", c.weather.id) else put("weather", JSONObject.NULL)
        put("aiCount", c.aiCount.coerceIn(0, 8))
        put("traffic", c.trafficEnabled)
        put("police", c.policeEnabled)
        put("animals", c.animalsEnabled)
        put("powerUps", c.powerUpsEnabled)
    }

    fun decodeConfig(obj: JSONObject): LanRoomConfig {
        val weatherStr = if (obj.isNull("weather")) "" else obj.optString("weather", "")
        val weather = if (weatherStr.isNotEmpty()) WeatherType.fromId(weatherStr) else null
        return LanRoomConfig(
            trackId = obj.optString("trackId", "costa-do-sol"),
            category = CarCategoryId.fromId(obj.optString("category", CarCategoryId.D.id)),
            laps = obj.optInt("laps", 3).coerceIn(1, 5),
            difficulty = DifficultyLevel.fromId(obj.optString("difficulty", DifficultyLevel.PRO.id)),
            weather = weather,
            aiCount = obj.optInt("aiCount", 6).coerceIn(0, 8),
            trafficEnabled = obj.optBoolean("traffic", false),
            policeEnabled = obj.optBoolean("police", false),
            animalsEnabled = obj.optBoolean("animals", false),
            powerUpsEnabled = obj.optBoolean("powerUps", true)
        )
    }

    fun encodePlayers(players: List<LanPlayerSlot>): JSONArray = JSONArray().apply {
        players.forEach { p ->
            put(JSONObject().apply {
                put("slot", p.slotIndex)
                put("name", p.name)
                put("carId", p.carId)
                if (p.paletteId != null) put("pal", p.paletteId) else put("pal", JSONObject.NULL)
                put("host", p.isHost)
                put("ready", p.isReady)
                put("ai", p.isAiControlled)
                put("conn", p.connected)
                put("w", p.wins.coerceAtLeast(0))
            })
        }
    }

    fun decodePlayers(arr: JSONArray?): List<LanPlayerSlot> {
        if (arr == null) return emptyList()
        val out = mutableListOf<LanPlayerSlot>()
        for (i in 0 until arr.length().coerceAtMost(LanSecurity.MAX_PLAYERS)) {
            val o = arr.optJSONObject(i) ?: continue
            val pal = if (o.isNull("pal")) null else o.optString("pal", "").ifEmpty { null }
            out.add(
                LanPlayerSlot(
                    slotIndex = o.optInt("slot", i).coerceIn(0, LanSecurity.MAX_PLAYERS - 1),
                    name = LanSecurity.sanitizeName(o.optString("name", "Piloto"), "Piloto"),
                    carId = o.optString("carId", "fusca-1600"),
                    paletteId = pal,
                    isHost = o.optBoolean("host", false),
                    isReady = o.optBoolean("ready", false),
                    isAiControlled = o.optBoolean("ai", false),
                    connected = o.optBoolean("conn", true),
                    wins = o.optInt("w", 0).coerceIn(0, 9999)
                )
            )
        }
        return out
    }

    fun encodeInput(input: LanInputFrame): JSONObject = JSONObject().apply {
        put("t", "input")
        put("th", r2(input.throttle.coerceIn(0f, 1f)))
        put("br", r2(input.brake.coerceIn(0f, 1f)))
        put("st", r2(input.steer.coerceIn(-1f, 1f)))
        put("dr", input.drift)
        put("as", input.activeSlot.coerceIn(0, 2))
        if (input.triggerPowerUp) put("tp", true)
        input.triggerBackward?.let { put("tb", it) }
        if (input.dropPowerUp) put("dp", true)
        if (input.cycleCamera) put("cc", true)
    }

    fun decodeInput(obj: JSONObject): LanInputFrame = LanInputFrame(
        throttle = obj.optDouble("th", 0.0).toFloat().coerceIn(0f, 1f),
        brake = obj.optDouble("br", 0.0).toFloat().coerceIn(0f, 1f),
        steer = obj.optDouble("st", 0.0).toFloat().coerceIn(-1f, 1f),
        drift = obj.optBoolean("dr", false),
        activeSlot = obj.optInt("as", 0).coerceIn(0, 2),
        triggerPowerUp = obj.optBoolean("tp", false),
        triggerBackward = if (obj.has("tb")) obj.optBoolean("tb") else null,
        dropPowerUp = obj.optBoolean("dp", false),
        cycleCamera = obj.optBoolean("cc", false)
    )

    fun encodePickupTypes(types: List<PowerUpType>): JSONArray = JSONArray().apply {
        types.take(128).forEach { put(it.id) }
    }

    fun decodePickupTypes(arr: JSONArray?): List<PowerUpType> {
        if (arr == null) return emptyList()
        val out = mutableListOf<PowerUpType>()
        for (i in 0 until arr.length().coerceAtMost(128)) {
            val id = arr.optString(i, "")
            val t = PowerUpType.entries.firstOrNull { it.id == id }
            if (t != null) out.add(t)
        }
        return out
    }

    fun encodeUdpInput(slot: Int, token: String, seq: Long, input: LanInputFrame): JSONObject = JSONObject().apply {
        put("t", "u_in")
        put("sl", slot)
        put("tk", token)
        put("sq", seq)
        put("th", r2(input.throttle.coerceIn(0f, 1f)))
        put("br", r2(input.brake.coerceIn(0f, 1f)))
        put("st", r2(input.steer.coerceIn(-1f, 1f)))
        put("dr", if (input.drift) 1 else 0)
        put("as", input.activeSlot.coerceIn(0, 2))
    }

    fun encodeRaceSnapshot(snap: LanRaceSnapshot, includeWorld: Boolean = true): JSONObject = JSONObject().apply {
        put("t", "state")
        put("sq", snap.seq)
        put("ph", snap.phase.name)
        put("rt", r2(snap.raceTime))
        put("cs", snap.countdownStep)
        put("cl", snap.countdownLabel)
        put("fc", r2(snap.finishCountdown))
        if (snap.pausedByName != null) put("pb", snap.pausedByName) else put("pb", JSONObject.NULL)
        if (snap.statusBanner != null) put("sb", snap.statusBanner) else put("sb", JSONObject.NULL)
        put("uw", includeWorld)

        val mask = StringBuilder(snap.activePickupMask.size)
        snap.activePickupMask.forEach { mask.append(if (it) '1' else '0') }
        put("pm", mask.toString())

        val arr = JSONArray()
        snap.racers.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("n", r.name)
                put("ip", r.isPlayer)
                put("pi", r.playerIndex)
                put("rl", r.isRemoteLanHuman)
                put("ar", r.aiReplacedDisconnected)
                put("c", r.carId)
                if (r.paletteId != null) put("pal", r.paletteId) else put("pal", JSONObject.NULL)
                put("ch", r.colorHex)
                put("x", r2(r.x))
                put("y", r2(r.y))
                put("z", r2(r.z))
                put("vx", r2(r.vx))
                put("vz", r2(r.vz))
                put("h", r3(r.heading))
                put("p", r3(r.pitch))
                put("ro", r3(r.roll))
                put("sp", r2(r.speed))
                put("sv", r2(r.steerVisual))
                put("ah", r2(r.airHeight))
                put("dr", r.drifting)
                put("dd", r2(r.driftDir))
                put("bt", r2(r.boostTimer))
                put("sh", r2(r.shieldTimer))
                put("hp", r2(r.hp))
                put("mh", r2(r.maxHp))
                put("la", r.lap)
                put("rk", r.rank)
                put("pr", r3(r.progress))
                put("td", r2(r.totalDistance))
                put("fi", r.finished)
                put("ft", r2(r.finishTime))
                put("bl", r2(r.bestLapTime))
                put("wt", r2(r.wreckTimer))
                if (r.wreckAttackerName != null) put("wan", r.wreckAttackerName) else put("wan", JSONObject.NULL)
                if (r.wreckWeapon != null) put("ww", r.wreckWeapon.id) else put("ww", JSONObject.NULL)
                put("fs", r.fanScore)
                put("rp", r2(r.rpmRatio))
                put("gr", r.gear)
                put("cb", r.onCurb)
                put("df", r.inDraft)
                put("as", r.activeSlot)
                put("sl", JSONArray().apply { r.slots.forEach { put(it?.id ?: "") } })
                put("sc", JSONArray().apply { r.slotCharges.forEach { put(it) } })
            })
        }
        put("rs", arr)

        if (includeWorld && snap.projectiles.isNotEmpty()) {
            put("pr_l", JSONArray().apply {
                snap.projectiles.take(40).forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("tp", p.type.id)
                        put("ow", p.ownerId)
                        put("x", r2(p.x))
                        put("y", r2(p.y))
                        put("z", r2(p.z))
                        put("vx", r2(p.vx))
                        put("vy", r2(p.vy))
                        put("vz", r2(p.vz))
                        put("h", r3(p.heading))
                        put("lf", r2(p.life))
                        put("am", p.armed)
                    })
                }
            })
        }
        if (includeWorld && snap.traffic.isNotEmpty()) {
            put("tr_l", JSONArray().apply {
                snap.traffic.take(30).forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("m", t.model)
                        put("ch", t.colorHex)
                        put("x", r2(t.x))
                        put("y", r2(t.y))
                        put("z", r2(t.z))
                        put("h", r3(t.heading))
                        put("sp", r2(t.speed))
                        put("po", t.isPolice)
                        put("si", r2(t.sirenPhase))
                    })
                }
            })
        }
        if (includeWorld && snap.animals.isNotEmpty()) {
            put("an_l", JSONArray().apply {
                snap.animals.take(24).forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("s", a.species)
                        put("x", r2(a.x))
                        put("y", r2(a.y))
                        put("z", r2(a.z))
                        put("h", r3(a.heading))
                        put("sp", r2(a.speed))
                        put("sk", a.spooked)
                    })
                }
            })
        }
        if (includeWorld && snap.feedEvents.isNotEmpty()) {
            put("fe_l", JSONArray().apply {
                snap.feedEvents.take(6).forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("tx", f.text.take(96))
                        put("at", f.attackerId.take(32))
                        put("vc", f.victimId.take(32))
                        put("k", f.kind.take(12))
                    })
                }
            })
        }
    }

    fun decodeRaceSnapshot(obj: JSONObject): LanRaceSnapshot {
        val phase = runCatching { GamePhase.valueOf(obj.optString("ph", GamePhase.PLAYING.name)) }
            .getOrDefault(GamePhase.PLAYING)
        val maskStr = obj.optString("pm", "")
        val mask = maskStr.map { it == '1' }
        val rArr = obj.optJSONArray("rs")
        val racers = mutableListOf<LanRacerSnapshot>()
        if (rArr != null) {
            for (i in 0 until rArr.length().coerceAtMost(24)) {
                val o = rArr.optJSONObject(i) ?: continue
                val slArr = o.optJSONArray("sl")
                val slots = (0 until 3).map { s ->
                    val id = slArr?.optString(s, "") ?: ""
                    if (id.isEmpty()) null else PowerUpType.entries.firstOrNull { it.id == id }
                }
                val scArr = o.optJSONArray("sc")
                val charges = (0 until 3).map { s -> scArr?.optInt(s, 0) ?: 0 }
                val pal = if (o.isNull("pal")) null else o.optString("pal", "").ifEmpty { null }
                val wan = if (o.isNull("wan")) null else LanSecurity.sanitizeName(o.optString("wan", ""), "", 22).ifEmpty { null }
                val wwId = if (o.isNull("ww")) "" else o.optString("ww", "")
                val ww = if (wwId.isEmpty()) null else PowerUpType.entries.firstOrNull { it.id == wwId }
                racers.add(
                    LanRacerSnapshot(
                        id = o.optString("id", "r_$i"),
                        name = LanSecurity.sanitizeName(o.optString("n", "Piloto"), "Piloto"),
                        isPlayer = o.optBoolean("ip", false),
                        playerIndex = o.optInt("pi", 0),
                        isRemoteLanHuman = o.optBoolean("rl", false),
                        aiReplacedDisconnected = o.optBoolean("ar", false),
                        carId = o.optString("c", "fusca-1600"),
                        paletteId = pal,
                        colorHex = o.optInt("ch", 0xFF22D3EE.toInt()),
                        x = o.optDouble("x", 0.0).toFloat(),
                        y = o.optDouble("y", 0.0).toFloat(),
                        z = o.optDouble("z", 0.0).toFloat(),
                        vx = o.optDouble("vx", 0.0).toFloat(),
                        vz = o.optDouble("vz", 0.0).toFloat(),
                        heading = o.optDouble("h", 0.0).toFloat(),
                        pitch = o.optDouble("p", 0.0).toFloat(),
                        roll = o.optDouble("ro", 0.0).toFloat(),
                        speed = o.optDouble("sp", 0.0).toFloat(),
                        steerVisual = o.optDouble("sv", 0.0).toFloat(),
                        airHeight = o.optDouble("ah", 0.0).toFloat(),
                        drifting = o.optBoolean("dr", false),
                        driftDir = o.optDouble("dd", 0.0).toFloat(),
                        boostTimer = o.optDouble("bt", 0.0).toFloat(),
                        shieldTimer = o.optDouble("sh", 0.0).toFloat(),
                        hp = o.optDouble("hp", 100.0).toFloat(),
                        maxHp = o.optDouble("mh", 100.0).toFloat(),
                        lap = o.optInt("la", 1),
                        rank = o.optInt("rk", i + 1),
                        progress = o.optDouble("pr", 0.0).toFloat(),
                        totalDistance = o.optDouble("td", 0.0).toFloat(),
                        finished = o.optBoolean("fi", false),
                        finishTime = o.optDouble("ft", 0.0).toFloat(),
                        bestLapTime = o.optDouble("bl", 0.0).toFloat(),
                        wreckTimer = o.optDouble("wt", 0.0).toFloat(),
                        wreckAttackerName = wan,
                        wreckWeapon = ww,
                        fanScore = o.optInt("fs", 0),
                        rpmRatio = o.optDouble("rp", 0.2).toFloat(),
                        gear = o.optInt("gr", 1),
                        onCurb = o.optBoolean("cb", false),
                        inDraft = o.optBoolean("df", false),
                        activeSlot = o.optInt("as", 0).coerceIn(0, 2),
                        slots = slots,
                        slotCharges = charges
                    )
                )
            }
        }
        val projectiles = mutableListOf<LanProjectileSnapshot>()
        val pArr = obj.optJSONArray("pr_l")
        if (pArr != null) {
            for (i in 0 until pArr.length().coerceAtMost(40)) {
                val o = pArr.optJSONObject(i) ?: continue
                val tp = PowerUpType.entries.firstOrNull { it.id == o.optString("tp", "") } ?: continue
                projectiles.add(
                    LanProjectileSnapshot(
                        id = o.optString("id", "p_$i").take(24),
                        type = tp,
                        ownerId = o.optString("ow", "").take(24),
                        x = o.optDouble("x", 0.0).toFloat(),
                        y = o.optDouble("y", 0.0).toFloat(),
                        z = o.optDouble("z", 0.0).toFloat(),
                        vx = o.optDouble("vx", 0.0).toFloat(),
                        vy = o.optDouble("vy", 0.0).toFloat(),
                        vz = o.optDouble("vz", 0.0).toFloat(),
                        heading = o.optDouble("h", 0.0).toFloat(),
                        life = o.optDouble("lf", 0.0).toFloat(),
                        armed = o.optBoolean("am", true)
                    )
                )
            }
        }
        val traffic = mutableListOf<LanTrafficSnapshot>()
        val tArr = obj.optJSONArray("tr_l")
        if (tArr != null) {
            for (i in 0 until tArr.length().coerceAtMost(30)) {
                val o = tArr.optJSONObject(i) ?: continue
                traffic.add(
                    LanTrafficSnapshot(
                        id = o.optString("id", "t_$i").take(24),
                        model = o.optString("m", "SEDAN").take(20),
                        colorHex = o.optInt("ch", 0xFFCBD5E1.toInt()),
                        x = o.optDouble("x", 0.0).toFloat(),
                        y = o.optDouble("y", 0.0).toFloat(),
                        z = o.optDouble("z", 0.0).toFloat(),
                        heading = o.optDouble("h", 0.0).toFloat(),
                        speed = o.optDouble("sp", 0.0).toFloat(),
                        isPolice = o.optBoolean("po", false),
                        sirenPhase = o.optDouble("si", 0.0).toFloat()
                    )
                )
            }
        }
        val animals = mutableListOf<LanAnimalSnapshot>()
        val aArr = obj.optJSONArray("an_l")
        if (aArr != null) {
            for (i in 0 until aArr.length().coerceAtMost(24)) {
                val o = aArr.optJSONObject(i) ?: continue
                animals.add(
                    LanAnimalSnapshot(
                        id = o.optString("id", "a_$i").take(24),
                        species = o.optString("s", "COW").take(16),
                        x = o.optDouble("x", 0.0).toFloat(),
                        y = o.optDouble("y", 0.0).toFloat(),
                        z = o.optDouble("z", 0.0).toFloat(),
                        heading = o.optDouble("h", 0.0).toFloat(),
                        speed = o.optDouble("sp", 0.0).toFloat(),
                        spooked = o.optBoolean("sk", false)
                    )
                )
            }
        }
        val feedEvents = mutableListOf<LanFeedEvent>()
        val fArr = obj.optJSONArray("fe_l")
        if (fArr != null) {
            for (i in 0 until fArr.length().coerceAtMost(6)) {
                val o = fArr.optJSONObject(i) ?: continue
                val tx = o.optString("tx", "").take(96)
                if (tx.isEmpty()) continue
                feedEvents.add(
                    LanFeedEvent(
                        id = o.optLong("id", 0L),
                        text = tx,
                        attackerId = o.optString("at", "").take(32),
                        victimId = o.optString("vc", "").take(32),
                        kind = o.optString("k", "INFO").take(12)
                    )
                )
            }
        }
        return LanRaceSnapshot(
            seq = obj.optLong("sq", 0L),
            phase = phase,
            raceTime = obj.optDouble("rt", 0.0).toFloat(),
            countdownStep = obj.optInt("cs", 0),
            countdownLabel = obj.optString("cl", ""),
            finishCountdown = obj.optDouble("fc", 0.0).toFloat(),
            pausedByName = if (obj.isNull("pb")) null else obj.optString("pb", "").ifEmpty { null },
            statusBanner = if (obj.isNull("sb")) null else obj.optString("sb", "").ifEmpty { null },
            activePickupMask = mask,
            racers = racers,
            projectiles = projectiles,
            traffic = traffic,
            animals = animals,
            feedEvents = feedEvents,
            includeWorld = obj.optBoolean("uw", true)
        )
    }
}
