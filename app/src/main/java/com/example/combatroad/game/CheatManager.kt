package com.example.combatroad.game

enum class CheatCodeId(
    val code: String,
    val title: String,
    val description: String
) {
    TURBO_ALL("UNLEASH", "Todos os Carros Liberados", "Desbloqueia todas as classes e lendários na garagem."),
    GOD_ARMOR("BLINDADO", "Blindagem Reforçada", "Concede +50% de HP máximo na corrida atual."),
    INSTANT_NITRO("NITROMAX", "Nitro Infinito", "Recarrega continuamente o tanque de nitro do jogador."),
    COP_MAGNET("PROCURADO", "Alerta Policial Máximo", "Força perseguição policial imediata na pista."),
    SNOW_STORM("NEVASCA", "Bola de Neve Gigante", "Preenche o slot ativo com Bola de Neve Congelante.")
}

object CheatManager {
    private val buffer = StringBuilder()

    /** Exact secret hardware volume button sequence: -+--+-++ (Down, Up, Down, Down, Up, Down, Up, Up). */
    const val VOLUME_CURRENCY_SEQUENCE = "-+--+-++"
    const val SECRET_POINTS_REWARD = 5000
    const val SECRET_CASH_REWARD = 1500
    private const val VOLUME_STEP_TIMEOUT_MS = 4500L

    private val volumeBuffer = StringBuilder()
    private var lastVolumePressMs = 0L

    fun feedCharacter(ch: Char): CheatCodeId? {
        if (!ch.isLetter()) return null
        buffer.append(ch.uppercaseChar())
        if (buffer.length > 24) {
            buffer.delete(0, buffer.length - 24)
        }
        val text = buffer.toString()
        for (cheat in CheatCodeId.entries) {
            if (text.endsWith(cheat.code)) {
                buffer.clear()
                return cheat
            }
        }
        return null
    }

    /**
     * Feed a hardware volume key press. Returns true when the exact secret sequence
     * (-+--+-++) is completed within the timeout window.
     */
    fun feedVolumeKey(isVolumeUp: Boolean, nowMs: Long): Boolean {
        if (lastVolumePressMs > 0L && nowMs - lastVolumePressMs > VOLUME_STEP_TIMEOUT_MS) {
            volumeBuffer.clear()
        }
        lastVolumePressMs = nowMs
        volumeBuffer.append(if (isVolumeUp) '+' else '-')
        if (volumeBuffer.length > VOLUME_CURRENCY_SEQUENCE.length) {
            volumeBuffer.delete(0, volumeBuffer.length - VOLUME_CURRENCY_SEQUENCE.length)
        }
        if (volumeBuffer.toString() == VOLUME_CURRENCY_SEQUENCE) {
            volumeBuffer.clear()
            lastVolumePressMs = 0L
            return true
        }
        return false
    }

    fun resetVolumeBuffer() {
        volumeBuffer.clear()
        lastVolumePressMs = 0L
    }

    fun matchExact(rawInput: String): CheatCodeId? {
        val cleaned = rawInput.trim().uppercase()
        return CheatCodeId.entries.firstOrNull { it.code == cleaned }
    }
}
