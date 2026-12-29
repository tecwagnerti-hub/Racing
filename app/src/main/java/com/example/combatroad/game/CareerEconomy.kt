package com.example.combatroad.game

import com.example.combatroad.model.CarCategoryId
import com.example.combatroad.model.CarSpec
import com.example.combatroad.model.CareerRecords
import com.example.combatroad.model.DifficultyLevel
import com.example.combatroad.model.RaceBonusBreakdown
import kotlin.math.max
import kotlin.math.roundToInt

data class CarUnlockCost(
    val pointsCost: Int,
    val cashCost: Int,
    val queuePosition: Int
)

data class StoreCashPack(
    val id: String,
    val title: String,
    val cashAmount: Int,
    val bonusLabel: String?,
    val priceUsdLabel: String,
    val priceUsdCents: Int
)

data class StoreCarBundle(
    val id: String,
    val title: String,
    val subtitle: String,
    val cashCost: Int,
    val carIds: List<String>,
    val accentHex: Int
)

data class StorePointPack(
    val id: String,
    val title: String,
    val pointsAmount: Int,
    val cashCost: Int,
    val badge: String?
)

object CareerEconomy {
    const val PIX_EMAIL = "tecwagnerti@gmail.com"
    const val CHEAT_PASS_CASH_COST = 500
    const val FREE_STARTER_CARS = 2

    val CASH_PACKS: List<StoreCashPack> = listOf(
        StoreCashPack(
            id = "cash_100",
            title = "Pacote Mini",
            cashAmount = 100,
            bonusLabel = null,
            priceUsdLabel = "US$ 0,25",
            priceUsdCents = 25
        ),
        StoreCashPack(
            id = "cash_500",
            title = "Pacote Piloto",
            cashAmount = 500,
            bonusLabel = "+15% BÔNUS",
            priceUsdLabel = "US$ 0,99",
            priceUsdCents = 99
        ),
        StoreCashPack(
            id = "cash_1400",
            title = "Pacote Turbo",
            cashAmount = 1400,
            bonusLabel = "+30% BÔNUS",
            priceUsdLabel = "US$ 2,49",
            priceUsdCents = 249
        ),
        StoreCashPack(
            id = "cash_3500",
            title = "Pacote Pro",
            cashAmount = 3500,
            bonusLabel = "+50% BÔNUS",
            priceUsdLabel = "US$ 4,99",
            priceUsdCents = 499
        ),
        StoreCashPack(
            id = "cash_10000",
            title = "Cofre Apex",
            cashAmount = 10000,
            bonusLabel = "MELHOR VALOR",
            priceUsdLabel = "US$ 9,99",
            priceUsdCents = 999
        )
    )

    val POINT_PACKS: List<StorePointPack> = listOf(
        StorePointPack(
            id = "pts_500",
            title = "+500 Pontos",
            pointsAmount = 500,
            cashCost = 80,
            badge = null
        ),
        StorePointPack(
            id = "pts_1500",
            title = "+1.500 Pontos",
            pointsAmount = 1500,
            cashCost = 200,
            badge = "POPULAR"
        ),
        StorePointPack(
            id = "pts_4000",
            title = "+4.000 Pontos",
            pointsAmount = 4000,
            cashCost = 450,
            badge = "-18%"
        ),
        StorePointPack(
            id = "pts_10000",
            title = "+10.000 Pontos",
            pointsAmount = 10000,
            cashCost = 950,
            badge = "ELITE"
        )
    )

    fun buildCarBundles(): List<StoreCarBundle> {
        val classD = Catalog.getCarsByCategory(CarCategoryId.D).take(5).map { it.id }
        val muscle = Catalog.getCarsByCategory(CarCategoryId.C).take(5).map { it.id }
        val gtRally = Catalog.getCarsByCategory(CarCategoryId.B).take(5).map { it.id }
        val hyper = Catalog.getCarsByCategory(CarCategoryId.A).take(4).map { it.id }
        return listOf(
            StoreCarBundle(
                id = "bundle_brazuka_street",
                title = "Pack Rua Classe D",
                subtitle = "${classD.size} carros de rua da Classe D liberados na Carreira",
                cashCost = 220,
                carIds = classD,
                accentHex = 0xFF10B981.toInt()
            ),
            StoreCarBundle(
                id = "bundle_muscle_v8",
                title = "Pack Força Bruta",
                subtitle = "${muscle.size} muscle cars e 4x4 para dominar as pistas",
                cashCost = 420,
                carIds = muscle,
                accentHex = 0xFFF59E0B.toInt()
            ),
            StoreCarBundle(
                id = "bundle_gt_rally",
                title = "Pack GT & Rally",
                subtitle = "${gtRally.size} ícones JDM, WRC e turismo de alta velocidade",
                cashCost = 720,
                carIds = gtRally,
                accentHex = 0xFFEF4444.toInt()
            ),
            StoreCarBundle(
                id = "bundle_hyper_elite",
                title = "Pack Hyper Apex",
                subtitle = "${hyper.size} protótipos e hipercarros de recorde",
                cashCost = 1200,
                carIds = hyper,
                accentHex = 0xFFA855F7.toInt()
            )
        )
    }

    /** Compute overall car strength for ordering the unified class-free career queue. */
    fun carStrength(car: CarSpec): Float =
        car.stats.speed * 1.15f + car.stats.acceleration * 1.0f + car.stats.handling * 0.9f + car.stats.armor * 0.45f

    /**
     * Unified Career car queue across ALL categories (including Brazuka), strictly ordered from
     * weakest to strongest. Used for stable progression unlock pricing and queue position.
     */
    fun getUnifiedCareerQueue(): List<CarSpec> =
        Catalog.CARS_CATALOG.sortedWith(
            compareBy<CarSpec> { carStrength(it) }
                .thenBy { it.stats.speed }
                .thenBy { it.id }
        )

    /**
     * Class progression tier for Career garage ordering.
     * Brazuka popular Brazilian cars share the same tier as Class D.
     */
    fun careerClassRank(category: CarCategoryId): Int = when (category) {
        CarCategoryId.BRAZUKA, CarCategoryId.D -> 0
        CarCategoryId.C -> 1
        CarCategoryId.B -> 2
        CarCategoryId.A -> 3
    }

    /**
     * Career garage display list: unlocked/purchased cars appear before locked cars,
     * and within each group cars are ordered by class tier (Brazuka shares Class D)
     * and then by power (carStrength).
     */
    fun getCareerGarageCars(records: CareerRecords): List<CarSpec> =
        getCareerGarageCars { carId -> isCarUnlocked(carId, records) }

    fun getCareerGarageCars(isUnlocked: (String) -> Boolean): List<CarSpec> =
        getUnifiedCareerQueue().sortedWith(
            compareBy<CarSpec> { if (isUnlocked(it.id)) 0 else 1 }
                .thenBy { careerClassRank(it.category) }
                .thenBy { carStrength(it) }
                .thenBy { it.stats.speed }
                .thenBy { it.id }
        )

    fun getUnlockCost(carId: String): CarUnlockCost {
        val baseId = carId.substringBefore("_rival_")
        val queue = getUnifiedCareerQueue()
        val idx = queue.indexOfFirst { it.id == baseId }.coerceAtLeast(0)
        val spec = queue.getOrNull(idx)
        // All Brazuka class cars and the special Out Run '86 edition are always free and unlocked from the start
        if (spec?.category == CarCategoryId.BRAZUKA || baseId == "outrun-spider-86" || idx < FREE_STARTER_CARS) {
            return CarUnlockCost(pointsCost = 0, cashCost = 0, queuePosition = idx + 1)
        }
        // Count only paid cars before and total paid cars so free Brazuka/starter cars never skew pricing
        var paidRank = 0
        var totalPaidCars = 0
        for (i in FREE_STARTER_CARS until queue.size) {
            val c = queue[i]
            if (c.category != CarCategoryId.BRAZUKA && c.id != "outrun-spider-86") {
                totalPaidCars++
                if (i <= idx) paidRank++
            }
        }
        paidRank = max(1, paidRank)
        totalPaidCars = max(paidRank, totalPaidCars)
        // Exact 10h nonstop benchmark on PRO (~7,956 PTS/h, ~4.06 min/race):
        // Last paid car (Rimac Nevera EV) = 80,000 PTS (~10h03m saving without spending)
        // Each car below costs 2,400 PTS less (~18 min less gameplay per car)
        val rawPoints = 80_000 - (totalPaidCars - paidRank) * 2_400
        val points = max(1_000, rawPoints)
        // Aligned with Store POINT_PACKS ratio (10,000 PTS = 950 Cash -> 0.095 Cash/PT)
        val cash = max(25, ((points * 0.095f) / 5f).roundToInt() * 5)
        return CarUnlockCost(pointsCost = points, cashCost = cash, queuePosition = idx + 1)
    }

    /** Owned and immediately drivable in Career mode (all Brazuka, starters, purchased cars, or Cheat Pass turbo). */
    fun isCarUnlocked(carId: String, records: CareerRecords): Boolean {
        val baseId = carId.substringBefore("_rival_")
        if (baseId == "outrun-spider-86" || Catalog.CARS_CATALOG.any { it.id == baseId && it.category == CarCategoryId.BRAZUKA }) {
            return true
        }
        if (records.cheatPassPurchased && records.unlockedCheats.contains(CheatCodeId.TURBO_ALL.code)) {
            return true
        }
        if (records.unlockedCarIds.contains(baseId)) return true
        val cost = getUnlockCost(baseId)
        return cost.pointsCost == 0
    }

    /**
     * Revealed (cover removed, collectible card unlocked) when owned, previously revealed, or player
     * holds enough career points to buy it. Still requires purchasing with Points/Cash before racing!
     */
    fun isCarRevealed(carId: String, records: CareerRecords): Boolean {
        val baseId = carId.substringBefore("_rival_")
        if (isCarUnlocked(baseId, records)) return true
        if (records.revealedCarIds.contains(baseId)) return true
        val cost = getUnlockCost(baseId)
        return records.careerPoints >= cost.pointsCost
    }

    /** Cars that just became eligible to purchase (and have NOT had their collectible card shown yet). */
    fun getNewlyRevealedCars(records: CareerRecords): List<CarSpec> =
        getUnifiedCareerQueue().filter { car ->
            val cost = getUnlockCost(car.id)
            cost.pointsCost > 0 &&
                records.careerPoints >= cost.pointsCost &&
                !isCarUnlocked(car.id, records) &&
                !records.revealedCarIds.contains(car.id)
        }

    fun getCarRarityLabel(car: CarSpec): Pair<String, Int> {
        val power = carStrength(car)
        return when {
            power >= 305f -> "LENDÁRIO" to 0xFFA855F7.toInt()
            power >= 265f -> "ÉPICO" to 0xFFEF4444.toInt()
            power >= 230f -> "RARO" to 0xFFF59E0B.toInt()
            power >= 200f -> "ESPECIAL" to 0xFF22D3EE.toInt()
            else -> "BÁSICO" to 0xFF34D399.toInt()
        }
    }

    /** Compute 1–3 race stars and full point bonus breakdown for every finished race. */
    fun computeRaceStarsAndBonus(
        rank: Int,
        difficulty: DifficultyLevel,
        beatRival: Boolean,
        missionCompleted: Boolean,
        medalBonusPoints: Int,
        missionBonusPoints: Int,
        isSplitScreen: Boolean,
        awardPoints: Boolean = !isSplitScreen
    ): RaceBonusBreakdown {
        val earnedStars = when {
            rank == 1 || (rank <= 2 && missionCompleted) -> 3
            rank <= 3 || missionCompleted -> 2
            else -> 1
        }
        val starReason = when {
            rank == 1 -> "1º LUGAR!"
            rank <= 2 && missionCompleted -> "PÓDIO + MISSÃO"
            rank <= 3 -> "PÓDIO CONQUISTADO"
            missionCompleted -> "MISSÃO CUMPRIDA"
            else -> "CORRIDA CONCLUÍDA"
        }
        if (isSplitScreen || !awardPoints) {
            return RaceBonusBreakdown(
                earnedStars = earnedStars,
                starReason = starReason,
                baseRankPoints = 0,
                starBonusPoints = 0,
                rivalBonusPoints = 0,
                medalBonusPoints = 0,
                missionBonusPoints = 0,
                totalPoints = 0
            )
        }
        val diffMult = when (difficulty) {
            DifficultyLevel.LENDA -> 1.35f
            DifficultyLevel.PRO -> 1.15f
            DifficultyLevel.AMADOR -> 1.0f
        }
        val rawRank = if (rank in 1..TournamentManager.CAREER_POINTS_BY_RANK.size) {
            TournamentManager.CAREER_POINTS_BY_RANK[rank - 1]
        } else 15
        val baseRankPoints = (rawRank * diffMult).roundToInt()
        val rawStarBonus = when (earnedStars) {
            3 -> 110
            2 -> 60
            else -> 25
        }
        val starBonusPoints = (rawStarBonus * diffMult).roundToInt()
        val rivalBonusPoints = if (beatRival) 25 else 0
        val total = baseRankPoints + starBonusPoints + rivalBonusPoints + medalBonusPoints + missionBonusPoints
        return RaceBonusBreakdown(
            earnedStars = earnedStars,
            starReason = starReason,
            baseRankPoints = baseRankPoints,
            starBonusPoints = starBonusPoints,
            rivalBonusPoints = rivalBonusPoints,
            medalBonusPoints = medalBonusPoints,
            missionBonusPoints = missionBonusPoints,
            totalPoints = total
        )
    }

    fun getStarterCarId(): String =
        getUnifiedCareerQueue().firstOrNull()?.id ?: "fusca-1600"
}
