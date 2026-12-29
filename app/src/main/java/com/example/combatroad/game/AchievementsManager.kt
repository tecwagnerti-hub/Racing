package com.example.combatroad.game

import com.example.combatroad.model.AchievementStats
import com.example.combatroad.model.CareerRecords
import com.example.combatroad.model.DifficultyLevel
import com.example.combatroad.model.RaceMode
import kotlin.math.min

data class AchievementSpec(
    val id: String,
    val title: String,
    val description: String,
    val targetValue: Float,
    val unitLabel: String,
    val rewardPoints: Int,
    val rewardCash: Int = 0,
    val rewardCarId: String? = null
)

data class AchievementProgress(
    val spec: AchievementSpec,
    val currentValue: Float,
    val unlocked: Boolean
) {
    val progressFraction: Float
        get() = (currentValue / spec.targetValue.coerceAtLeast(1f)).coerceIn(0f, 1f)
}

data class AchievementEvaluationResult(
    val nextRecords: CareerRecords,
    val newlyUnlocked: List<AchievementSpec>
)

object AchievementsManager {

    val ALL_ACHIEVEMENTS: List<AchievementSpec> = listOf(
        AchievementSpec(
            id = "races_10",
            title = "Estrada Aberta",
            description = "Complete 10 corridas em qualquer modo.",
            targetValue = 10f,
            unitLabel = "corridas",
            rewardPoints = 500
        ),
        AchievementSpec(
            id = "win_streak_3",
            title = "Embalado",
            description = "Chegue em 1º lugar 3 vezes seguidas.",
            targetValue = 3f,
            unitLabel = "vitórias",
            rewardPoints = 600
        ),
        AchievementSpec(
            id = "win_streak_5",
            title = "Imbatível",
            description = "Chegue em 1º lugar 5 vezes seguidas.",
            targetValue = 5f,
            unitLabel = "vitórias",
            rewardPoints = 1200,
            rewardCash = 150
        ),
        AchievementSpec(
            id = "all_difficulties",
            title = "Versátil",
            description = "Complete 2 corridas no Fácil, 2 no Médio e 2 no Difícil.",
            targetValue = 6f,
            unitLabel = "corridas",
            rewardPoints = 900
        ),
        AchievementSpec(
            id = "split_screen_3",
            title = "Rei da Tela Dividida",
            description = "Complete 3 corridas no modo Tela Dividida.",
            targetValue = 3f,
            unitLabel = "corridas",
            rewardPoints = 500,
            rewardCarId = "vortex-hatch" // VW Golf GTI (Classe D)
        ),
        AchievementSpec(
            id = "lan_online_3",
            title = "Mestre da Rede",
            description = "Complete 3 corridas em Rede Local (LAN) ou Online.",
            targetValue = 3f,
            unitLabel = "corridas",
            rewardPoints = 800,
            rewardCarId = "titan-v8" // Dodge Charger R/T '70 (Classe C)
        ),
        AchievementSpec(
            id = "drift_3_min",
            title = "Lenda do Drift",
            description = "Acumule 3 minutos (180s) em derrapagem ativa.",
            targetValue = 180f,
            unitLabel = "s",
            rewardPoints = 700
        ),
        AchievementSpec(
            id = "clean_races_3",
            title = "Piloto Limpo",
            description = "Complete 3 corridas sem sofrer nenhum dano.",
            targetValue = 3f,
            unitLabel = "corridas",
            rewardPoints = 1000,
            rewardCarId = "sakura-drift" // Nissan Skyline GT-R R34 (Classe B)
        ),
        AchievementSpec(
            id = "no_pu_hard_wins_3",
            title = "Purista da Velocidade",
            description = "Vença 3 corridas no Difícil (LENDA) sem usar Power-Ups.",
            targetValue = 3f,
            unitLabel = "vitórias",
            rewardPoints = 1800,
            rewardCarId = "koenigsegg-agera-r" // Koenigsegg Agera R (Classe A)
        ),
        AchievementSpec(
            id = "high_speed_15s",
            title = "Quebra de Barreira",
            description = "Mantenha 220 km/h ou mais por 15 segundos acumulados.",
            targetValue = 15f,
            unitLabel = "s",
            rewardPoints = 500
        ),
        AchievementSpec(
            id = "wrecked_5",
            title = "Fênix do Asfalto",
            description = "Seja destruído 5 vezes e continue correndo.",
            targetValue = 5f,
            unitLabel = "vezes",
            rewardPoints = 400
        ),
        AchievementSpec(
            id = "wreck_enemies_10",
            title = "Demolidor",
            description = "Destrua 10 carros adversários na pista.",
            targetValue = 10f,
            unitLabel = "rivais",
            rewardPoints = 1100,
            rewardCash = 100
        ),
        AchievementSpec(
            id = "buy_cash_500",
            title = "Patrocinador",
            description = "Compre um total de 500 Cash na Loja.",
            targetValue = 500f,
            unitLabel = "Cash",
            rewardPoints = 1000
        )
    )

    fun findAchievementForCar(carId: String): AchievementSpec? {
        val baseId = carId.substringBefore("_rival_")
        return ALL_ACHIEVEMENTS.firstOrNull { it.rewardCarId == baseId }
    }

    fun getCurrentValue(spec: AchievementSpec, records: CareerRecords): Float {
        val s = records.achievementStats
        return when (spec.id) {
            "races_10" -> records.totalRaces.toFloat()
            "win_streak_3", "win_streak_5" -> s.bestWinStreak.toFloat()
            "all_difficulties" -> (min(2, s.racesEasy) + min(2, s.racesMedium) + min(2, s.racesHard)).toFloat()
            "split_screen_3" -> s.racesSplitScreen.toFloat()
            "lan_online_3" -> (s.racesLan + s.racesOnline).toFloat()
            "drift_3_min" -> s.totalDriftSeconds
            "clean_races_3" -> s.cleanRaces.toFloat()
            "no_pu_hard_wins_3" -> s.noPowerUpHardWins.toFloat()
            "high_speed_15s" -> s.highSpeedSeconds
            "wrecked_5" -> s.timesWrecked.toFloat()
            "wreck_enemies_10" -> s.enemiesWrecked.toFloat()
            "buy_cash_500" -> s.cashPurchased.toFloat()
            else -> 0f
        }
    }

    fun getAllProgress(records: CareerRecords): List<AchievementProgress> =
        ALL_ACHIEVEMENTS.map { spec ->
            val current = getCurrentValue(spec, records)
            val unlocked = records.unlockedAchievementIds.contains(spec.id) || current >= spec.targetValue
            AchievementProgress(spec = spec, currentValue = current, unlocked = unlocked)
        }

    fun evaluateRaceAchievements(
        prev: CareerRecords,
        raceMode: RaceMode,
        difficulty: DifficultyLevel,
        rank: Int,
        driftSec: Float,
        damageTaken: Int,
        powerUpsUsed: Int,
        highSpeedSec: Float,
        timesWrecked: Int,
        enemiesWrecked: Int,
        isOnline: Boolean
    ): AchievementEvaluationResult {
        val s = prev.achievementStats
        val won = rank == 1
        val nextStreak = if (won) s.currentWinStreak + 1 else 0
        val nextBestStreak = maxOf(s.bestWinStreak, nextStreak)
        val isSplit = raceMode == RaceMode.SPLIT
        val isLan = raceMode == RaceMode.LAN && !isOnline
        val isNetOnline = raceMode == RaceMode.LAN && isOnline
        val cleanRace = damageTaken <= 0
        val noPuHardWin = won && difficulty == DifficultyLevel.LENDA && powerUpsUsed == 0

        val updatedStats = s.copy(
            currentWinStreak = nextStreak,
            bestWinStreak = nextBestStreak,
            racesEasy = s.racesEasy + (if (difficulty == DifficultyLevel.AMADOR) 1 else 0),
            racesMedium = s.racesMedium + (if (difficulty == DifficultyLevel.PRO) 1 else 0),
            racesHard = s.racesHard + (if (difficulty == DifficultyLevel.LENDA) 1 else 0),
            racesSplitScreen = s.racesSplitScreen + (if (isSplit) 1 else 0),
            racesLan = s.racesLan + (if (isLan) 1 else 0),
            racesOnline = s.racesOnline + (if (isNetOnline) 1 else 0),
            totalDriftSeconds = s.totalDriftSeconds + driftSec.coerceAtLeast(0f),
            cleanRaces = s.cleanRaces + (if (cleanRace) 1 else 0),
            noPowerUpHardWins = s.noPowerUpHardWins + (if (noPuHardWin) 1 else 0),
            highSpeedSeconds = s.highSpeedSeconds + highSpeedSec.coerceAtLeast(0f),
            timesWrecked = s.timesWrecked + timesWrecked.coerceAtLeast(0),
            enemiesWrecked = s.enemiesWrecked + enemiesWrecked.coerceAtLeast(0)
        )
        return grantEligibleAchievements(prev.copy(achievementStats = updatedStats))
    }

    fun evaluateCashPurchaseAchievements(prev: CareerRecords, addedCash: Int): AchievementEvaluationResult {
        val s = prev.achievementStats
        val updated = prev.copy(
            achievementStats = s.copy(cashPurchased = s.cashPurchased + addedCash.coerceAtLeast(0))
        )
        return grantEligibleAchievements(updated)
    }

    private fun grantEligibleAchievements(records: CareerRecords): AchievementEvaluationResult {
        val newlyUnlocked = mutableListOf<AchievementSpec>()
        var bonusPts = 0
        var bonusCash = 0
        val nextCars = records.unlockedCarIds.toMutableSet()
        val nextUnlockedAch = records.unlockedAchievementIds.toMutableSet()

        for (spec in ALL_ACHIEVEMENTS) {
            if (nextUnlockedAch.contains(spec.id)) continue
            if (getCurrentValue(spec, records) >= spec.targetValue) {
                nextUnlockedAch.add(spec.id)
                newlyUnlocked.add(spec)
                bonusPts += spec.rewardPoints
                bonusCash += spec.rewardCash
                spec.rewardCarId?.let { nextCars.add(it) }
            }
        }
        val nextRecords = records.copy(
            careerPoints = records.careerPoints + bonusPts,
            cashBalance = records.cashBalance + bonusCash,
            unlockedCarIds = nextCars,
            unlockedAchievementIds = nextUnlockedAch
        )
        return AchievementEvaluationResult(nextRecords, newlyUnlocked)
    }

    fun formatRewardSummary(spec: AchievementSpec): String {
        val parts = mutableListOf<String>()
        if (spec.rewardPoints > 0) parts.add("+${spec.rewardPoints} PTS")
        if (spec.rewardCash > 0) parts.add("+${spec.rewardCash} CASH")
        spec.rewardCarId?.let { carId ->
            val carName = Catalog.CARS_CATALOG.firstOrNull { it.id == carId }?.name ?: carId
            parts.add("Carro: $carName")
        }
        return parts.joinToString(" · ")
    }
}
