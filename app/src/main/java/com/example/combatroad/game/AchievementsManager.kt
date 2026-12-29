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
            id = "races_25",
            title = "Estrada Aberta",
            description = "Complete 25 corridas em qualquer modo.",
            targetValue = 25f,
            unitLabel = "corridas",
            rewardPoints = 1200
        ),
        AchievementSpec(
            id = "win_streak_5",
            title = "Embalado",
            description = "Chegue em 1º lugar 5 vezes seguidas.",
            targetValue = 5f,
            unitLabel = "vitórias",
            rewardPoints = 1500
        ),
        AchievementSpec(
            id = "win_streak_10",
            title = "Imbatível",
            description = "Chegue em 1º lugar 10 vezes seguidas.",
            targetValue = 10f,
            unitLabel = "vitórias",
            rewardPoints = 3000,
            rewardCash = 200
        ),
        AchievementSpec(
            id = "all_difficulties",
            title = "Versátil",
            description = "Complete 5 corridas no Fácil, 5 no Médio e 5 no Difícil.",
            targetValue = 15f,
            unitLabel = "corridas",
            rewardPoints = 2000
        ),
        AchievementSpec(
            id = "split_screen_10",
            title = "Rei da Tela Dividida",
            description = "Complete 10 corridas no modo Tela Dividida.",
            targetValue = 10f,
            unitLabel = "corridas",
            rewardPoints = 1000,
            rewardCarId = "vortex-hatch" // VW Golf GTI (Classe D)
        ),
        AchievementSpec(
            id = "lan_online_15",
            title = "Mestre da Rede",
            description = "Complete 15 corridas em Rede Local (LAN) ou Online.",
            targetValue = 15f,
            unitLabel = "corridas",
            rewardPoints = 2000,
            rewardCarId = "titan-v8" // Dodge Charger R/T '70 (Classe C)
        ),
        AchievementSpec(
            id = "drift_10_min",
            title = "Lenda do Drift",
            description = "Acumule 10 minutos (600s) em derrapagem ativa.",
            targetValue = 600f,
            unitLabel = "s",
            rewardPoints = 1800
        ),
        AchievementSpec(
            id = "clean_races_15",
            title = "Piloto Limpo",
            description = "Complete 15 corridas sem sofrer nenhum dano.",
            targetValue = 15f,
            unitLabel = "corridas",
            rewardPoints = 3000,
            rewardCarId = "sakura-drift" // Nissan Skyline GT-R R34 (Classe B)
        ),
        AchievementSpec(
            id = "no_pu_hard_wins_25",
            title = "Purista da Velocidade",
            description = "Vença 25 corridas no Difícil (LENDA) sem usar Power-Ups.",
            targetValue = 25f,
            unitLabel = "vitórias",
            rewardPoints = 5000,
            rewardCarId = "mirage-f1" // McLaren Senna (entrada da Classe A)
        ),
        AchievementSpec(
            id = "high_speed_60s",
            title = "Quebra de Barreira",
            description = "Mantenha 220 km/h ou mais por 60 segundos acumulados.",
            targetValue = 60f,
            unitLabel = "s",
            rewardPoints = 1500
        ),
        AchievementSpec(
            id = "wrecked_15",
            title = "Fênix do Asfalto",
            description = "Seja destruído 15 vezes e continue correndo.",
            targetValue = 15f,
            unitLabel = "vezes",
            rewardPoints = 1000
        ),
        AchievementSpec(
            id = "wreck_enemies_30",
            title = "Demolidor",
            description = "Destrua 30 carros adversários na pista.",
            targetValue = 30f,
            unitLabel = "rivais",
            rewardPoints = 2500,
            rewardCash = 150
        ),
        AchievementSpec(
            id = "buy_cash_1000",
            title = "Patrocinador",
            description = "Compre um total de 1.000 Cash na Loja.",
            targetValue = 1000f,
            unitLabel = "Cash",
            rewardPoints = 2000
        )
    )

    fun findAchievementForCar(carId: String): AchievementSpec? {
        val baseId = carId.substringBefore("_rival_")
        return ALL_ACHIEVEMENTS.firstOrNull { it.rewardCarId == baseId }
    }

    fun getCurrentValue(spec: AchievementSpec, records: CareerRecords): Float {
        val s = records.achievementStats
        return when (spec.id) {
            "races_25" -> records.totalRaces.toFloat()
            "win_streak_5", "win_streak_10" -> s.bestWinStreak.toFloat()
            "all_difficulties" -> (min(5, s.racesEasy) + min(5, s.racesMedium) + min(5, s.racesHard)).toFloat()
            "split_screen_10" -> s.racesSplitScreen.toFloat()
            "lan_online_15" -> (s.racesLan + s.racesOnline).toFloat()
            "drift_10_min" -> s.totalDriftSeconds
            "clean_races_15" -> s.cleanRaces.toFloat()
            "no_pu_hard_wins_25" -> s.noPowerUpHardWins.toFloat()
            "high_speed_60s" -> s.highSpeedSeconds
            "wrecked_15" -> s.timesWrecked.toFloat()
            "wreck_enemies_30" -> s.enemiesWrecked.toFloat()
            "buy_cash_1000" -> s.cashPurchased.toFloat()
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
