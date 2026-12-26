package com.example.combatroad.firebase

import android.content.Context
import com.example.R
import com.example.combatroad.model.CareerMedal
import com.example.combatroad.model.CareerRecords
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa estar conectado com o Google antes de acessar a nuvem.")
    }

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80).ifBlank { "default" }
    }

    fun observeProfile(userId: String): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado mudou; leitura cancelada." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CloudUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTrackRecords(userId: String): Flow<List<CloudTrackRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado mudou; leitura cancelada." }
        val path = "users/$uid/records"
        emitAll(
            db.collection("users").document(uid).collection("records")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudTrackRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.trackId }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getProfileOnce(userId: String): Result<CloudUserProfile?> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Usuário autenticado mudou." }
            val snap = db.collection("users").document(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun getTrackRecordsOnce(userId: String): Result<List<CloudTrackRecord>> {
        val path = "users/$userId/records"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Usuário autenticado mudou." }
            val snap = db.collection("users").document(uid).collection("records").get().await()
            val list = snap.toObjects(
                CloudTrackRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertUserProfile(
        displayName: String,
        career: CareerRecords
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().take(60).ifBlank { "Piloto" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val unlockedCars = career.unlockedCarIds.map { it.take(80) }.distinct().take(150)
            val revealedCars = career.revealedCarIds.map { it.take(80) }.distinct().take(150)
            val cheats = career.unlockedCheats.map { it.take(80) }.distinct().take(50)
            val bundles = career.purchasedBundleIds.map { it.take(80) }.distinct().take(50)
            val starsMap = career.bestStarsByTrack.entries.take(60).associate { (k, v) ->
                sanitizeId(k) to v.coerceIn(0, 3).toLong()
            }
            val medalsMap = career.careerMedalsByTrack.entries.take(60).associate { (k, v) ->
                sanitizeId(k) to v.id
            }
            val palettesMap = career.selectedPalettesByCar.entries.take(150).associate { (k, v) ->
                k.take(80) to v.take(80)
            }

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "totalRaces" to career.totalRaces.coerceIn(0, 1_000_000).toLong(),
                    "totalWins" to career.totalWins.coerceIn(0, 1_000_000).toLong(),
                    "careerPoints" to career.careerPoints.coerceIn(0, 10_000_000).toLong(),
                    "cashBalance" to career.cashBalance.coerceIn(0, 100_000_000).toLong(),
                    "cheatPassPurchased" to career.cheatPassPurchased,
                    "unlockedCarIds" to unlockedCars,
                    "revealedCarIds" to revealedCars,
                    "unlockedCheats" to cheats,
                    "purchasedBundleIds" to bundles,
                    "bestStarsByTrack" to starsMap,
                    "careerMedalsByTrack" to medalsMap,
                    "selectedPalettesByCar" to palettesMap,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "totalRaces" to career.totalRaces.coerceIn(0, 1_000_000).toLong(),
                    "totalWins" to career.totalWins.coerceIn(0, 1_000_000).toLong(),
                    "careerPoints" to career.careerPoints.coerceIn(0, 10_000_000).toLong(),
                    "cashBalance" to career.cashBalance.coerceIn(0, 100_000_000).toLong(),
                    "cheatPassPurchased" to career.cheatPassPurchased,
                    "unlockedCarIds" to unlockedCars,
                    "revealedCarIds" to revealedCars,
                    "unlockedCheats" to cheats,
                    "purchasedBundleIds" to bundles,
                    "bestStarsByTrack" to starsMap,
                    "careerMedalsByTrack" to medalsMap,
                    "selectedPalettesByCar" to palettesMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertTrackRecord(
        trackId: String,
        timeSec: Float,
        carName: String,
        stars: Int,
        medal: CareerMedal
    ): Result<Unit> {
        val safeTrackId = sanitizeId(trackId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/records/$safeTrackId"
        return try {
            val uid = requireUserId()
            require(timeSec > 0f && timeSec <= 3600f) { "Tempo de volta inválido." }
            val safeCarName = carName.trim().take(80).ifBlank { "Desconhecido" }
            val safeStars = stars.coerceIn(0, 3).toLong()
            val safeMedal = medal.id
            val docRef = db.collection("users").document(uid).collection("records").document(safeTrackId)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "trackId" to safeTrackId,
                    "timeSec" to timeSec.toDouble(),
                    "carName" to safeCarName,
                    "stars" to safeStars,
                    "medal" to safeMedal,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "timeSec" to timeSec.toDouble(),
                    "carName" to safeCarName,
                    "stars" to safeStars,
                    "medal" to safeMedal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncFullCareer(
        displayName: String,
        localCareer: CareerRecords
    ): Result<CloudSyncSummary> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cloudProfile = getProfileOnce(uid).getOrElse { return Result.failure(it) }
        val cloudRecords = getTrackRecordsOnce(uid).getOrElse { return Result.failure(it) }

        val merged = mergeCloudAndLocalCareer(localCareer, cloudProfile, cloudRecords)

        upsertUserProfile(displayName, merged).getOrElse { return Result.failure(it) }

        var uploadedCount = 0
        merged.bestLapsByTrack.forEach { (trackId, lap) ->
            if (lap.timeSec <= 0f || lap.timeSec > 3600f) return@forEach
            val existingCloud = cloudRecords.firstOrNull { it.trackId == sanitizeId(trackId) }
            val mergedStars = merged.bestStarsByTrack[trackId] ?: 0
            val mergedMedal = merged.careerMedalsByTrack[trackId] ?: CareerMedal.NONE
            val shouldUpload = existingCloud == null ||
                lap.timeSec.toDouble() < existingCloud.timeSec - 0.001 ||
                mergedStars.toLong() > existingCloud.stars ||
                mergedMedal.rank > (CareerMedal.entries.firstOrNull { it.id == existingCloud.medal }?.rank ?: 0)
            if (shouldUpload) {
                upsertTrackRecord(
                    trackId = trackId,
                    timeSec = lap.timeSec,
                    carName = lap.carName,
                    stars = mergedStars,
                    medal = mergedMedal
                ).getOrElse { return Result.failure(it) }
                uploadedCount++
            }
        }

        return Result.success(
            CloudSyncSummary(
                uploadedRecords = uploadedCount,
                downloadedRecords = cloudRecords.size,
                mergedCareer = merged,
                syncedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteTrackRecord(trackId: String): Result<Unit> {
        val safeTrackId = sanitizeId(trackId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/records/$safeTrackId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("records").document(safeTrackId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
