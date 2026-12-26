package com.example.combatroad.firebase

import androidx.annotation.Keep
import com.example.combatroad.model.BestLapRecord
import com.example.combatroad.model.CareerMedal
import com.example.combatroad.model.CareerRecords
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val totalRaces: Long = 0L,
    val totalWins: Long = 0L,
    val careerPoints: Long = 0L,
    val cashBalance: Long = 0L,
    val cheatPassPurchased: Boolean = false,
    val unlockedCarIds: List<String> = emptyList(),
    val revealedCarIds: List<String> = emptyList(),
    val unlockedCheats: List<String> = emptyList(),
    val purchasedBundleIds: List<String> = emptyList(),
    val bestStarsByTrack: Map<String, Long> = emptyMap(),
    val careerMedalsByTrack: Map<String, String> = emptyMap(),
    val selectedPalettesByCar: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudTrackRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    val timeSec: Double = 0.0,
    val carName: String = "",
    val stars: Long = 0L,
    val medal: String = "none",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

data class CloudSyncSummary(
    val uploadedRecords: Int,
    val downloadedRecords: Int,
    val mergedCareer: CareerRecords,
    val syncedAtMillis: Long
)

fun mergeCloudAndLocalCareer(
    local: CareerRecords,
    cloudProfile: CloudUserProfile?,
    cloudRecords: List<CloudTrackRecord>
): CareerRecords {
    val mergedBestLaps = local.bestLapsByTrack.toMutableMap()
    val mergedStars = local.bestStarsByTrack.toMutableMap()
    val mergedMedals = local.careerMedalsByTrack.toMutableMap()
    val mergedPalettes = local.selectedPalettesByCar.toMutableMap()

    cloudProfile?.bestStarsByTrack?.forEach { (trackId, starsRaw) ->
        val s = starsRaw.toInt().coerceIn(0, 3)
        if (s > (mergedStars[trackId] ?: 0)) {
            mergedStars[trackId] = s
        }
    }

    cloudProfile?.careerMedalsByTrack?.forEach { (trackId, medalId) ->
        val cloudMedal = CareerMedal.entries.firstOrNull { it.id == medalId } ?: CareerMedal.NONE
        val curMedal = mergedMedals[trackId] ?: CareerMedal.NONE
        if (cloudMedal.rank > curMedal.rank) {
            mergedMedals[trackId] = cloudMedal
        }
    }

    cloudProfile?.selectedPalettesByCar?.forEach { (carId, palId) ->
        if (palId.isNotBlank() && !mergedPalettes.containsKey(carId)) {
            mergedPalettes[carId] = palId
        }
    }

    cloudRecords.forEach { rec ->
        if (rec.trackId.isBlank()) return@forEach
        val t = rec.timeSec.toFloat()
        if (t > 0f) {
            val existing = mergedBestLaps[rec.trackId]
            if (existing == null || existing.timeSec <= 0f || t < existing.timeSec) {
                mergedBestLaps[rec.trackId] = BestLapRecord(t, rec.carName)
            }
        }
        val s = rec.stars.toInt().coerceIn(0, 3)
        if (s > (mergedStars[rec.trackId] ?: 0)) {
            mergedStars[rec.trackId] = s
        }
        val m = CareerMedal.entries.firstOrNull { it.id == rec.medal } ?: CareerMedal.NONE
        val curM = mergedMedals[rec.trackId] ?: CareerMedal.NONE
        if (m.rank > curM.rank) {
            mergedMedals[rec.trackId] = m
        }
    }

    return local.copy(
        bestLapsByTrack = mergedBestLaps,
        totalRaces = maxOf(local.totalRaces, (cloudProfile?.totalRaces ?: 0L).toInt().coerceAtLeast(0)),
        totalWins = maxOf(local.totalWins, (cloudProfile?.totalWins ?: 0L).toInt().coerceAtLeast(0)),
        careerPoints = maxOf(local.careerPoints, (cloudProfile?.careerPoints ?: 0L).toInt().coerceAtLeast(0)),
        cashBalance = maxOf(local.cashBalance, (cloudProfile?.cashBalance ?: 0L).toInt().coerceAtLeast(0)),
        cheatPassPurchased = local.cheatPassPurchased || (cloudProfile?.cheatPassPurchased == true),
        unlockedCarIds = local.unlockedCarIds + (cloudProfile?.unlockedCarIds.orEmpty()),
        revealedCarIds = local.revealedCarIds + (cloudProfile?.revealedCarIds.orEmpty()),
        unlockedCheats = local.unlockedCheats + (cloudProfile?.unlockedCheats.orEmpty()),
        purchasedBundleIds = local.purchasedBundleIds + (cloudProfile?.purchasedBundleIds.orEmpty()),
        bestStarsByTrack = mergedStars,
        careerMedalsByTrack = mergedMedals,
        selectedPalettesByCar = mergedPalettes
    )
}
