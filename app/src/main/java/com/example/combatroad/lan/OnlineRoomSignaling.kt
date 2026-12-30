package com.example.combatroad.lan

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.combatroad.firebase.OperationType
import com.example.combatroad.firebase.firebaseUnavailableReason
import com.example.combatroad.firebase.handleFirestoreError
import com.example.combatroad.firebase.isFirebaseAvailable
import com.example.combatroad.firebase.safeFirebaseAuth
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class OnlineRoomDoc(
    val roomId: String = "",
    val roomCode: String = "",
    val roomName: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val trackId: String = "costa-do-sol",
    val categoryId: String = "D",
    val playerCount: Int = 1,
    val maxPlayers: Int = 4,
    val hasPassword: Boolean = false,
    val status: String = "lobby",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlinePeerDoc(
    val peerUid: String = "",
    val hostUid: String = "",
    val peerName: String = "",
    val offerSdp: String = "",
    val answerSdp: String = "",
    val offerCandidates: List<String> = emptyList(),
    val answerCandidates: List<String> = emptyList(),
    val state: String = "offering",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

class OnlineRoomSignaling(private val context: Context) {

    private fun getDb(): FirebaseFirestore? {
        if (!isFirebaseAvailable(context)) return null
        val databaseId = runCatching { context.getString(R.string.firestore_database_id) }.getOrDefault("")
        return if (databaseId.isBlank()) null else runCatching {
            FirebaseFirestore.getInstance(databaseId)
        }.getOrNull()
    }

    fun currentUserId(): String? = safeFirebaseAuth(context)?.currentUser?.uid?.takeIf { it.isNotBlank() }

    fun unavailableReason(): String? = firebaseUnavailableReason(context)

    fun isReady(): Boolean = getDb() != null && currentUserId() != null

    fun observeOpenRooms(): Flow<List<OnlineRoomDoc>> = callbackFlow {
        val db = getDb()
        val uid = currentUserId()
        if (db == null || uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val query = db.collection(ROOMS_COLLECTION).whereEqualTo("status", "lobby")
        val reg: ListenerRegistration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, ROOMS_COLLECTION)
                close(err)
                return@addSnapshotListener
            }
            val nowSec = System.currentTimeMillis() / 1000L
            val list = snap?.documents.orEmpty().mapNotNull { doc ->
                runCatching { parseRoom(doc) }.getOrNull()
            }.filter { room ->
                room.status == "lobby" && !isRoomStale(room, nowSec)
            }.sortedByDescending { it.updatedAt?.seconds ?: Long.MAX_VALUE }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun findRoomByCode(code: String): Result<OnlineRoomDoc?> {
        val db = getDb() ?: return Result.failure(
            IllegalStateException(unavailableReason() ?: "Firebase indisponível")
        )
        val clean = code.trim().uppercase().filter { it.isLetterOrDigit() }.take(8)
        if (clean.length < 4) return Result.success(null)
        return try {
            // Single-field equality query avoids missing composite index errors in Firestore
            val snap = db.collection(ROOMS_COLLECTION)
                .whereEqualTo("roomCode", clean)
                .get()
                .await()
            val nowSec = System.currentTimeMillis() / 1000L
            val matches = snap.documents.mapNotNull { runCatching { parseRoom(it) }.getOrNull() }
            val room = matches.firstOrNull { it.status == "lobby" && !isRoomStale(it, nowSec) }
                ?: matches.firstOrNull { !isRoomStale(it, nowSec) }
                ?: matches.firstOrNull()
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, ROOMS_COLLECTION)
            Result.failure(e)
        }
    }

    suspend fun publishRoom(
        roomId: String,
        roomCode: String,
        roomName: String,
        hostName: String,
        trackId: String,
        categoryId: String,
        hasPassword: Boolean
    ): Result<Unit> {
        val db = getDb() ?: return Result.failure(IllegalStateException("Firebase indisponível"))
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Conta Google necessária"))
        val payload = hashMapOf<String, Any>(
            "roomId" to roomId,
            "roomCode" to roomCode.uppercase().take(8),
            "roomName" to roomName.trim().ifEmpty { "Sala Online" }.take(40),
            "hostUid" to uid,
            "hostName" to hostName.trim().ifEmpty { "Piloto" }.take(30),
            "trackId" to trackId.take(64),
            "categoryId" to categoryId.take(16),
            "playerCount" to 1,
            "maxPlayers" to 4,
            "hasPassword" to hasPassword,
            "status" to "lobby",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(ROOMS_COLLECTION).document(roomId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$ROOMS_COLLECTION/$roomId")
            Result.failure(e)
        }
    }

    suspend fun updateRoom(
        roomId: String,
        trackId: String? = null,
        categoryId: String? = null,
        playerCount: Int? = null,
        status: String? = null
    ): Result<Unit> {
        val db = getDb() ?: return Result.failure(IllegalStateException("Firebase indisponível"))
        val updates = hashMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (trackId != null) updates["trackId"] = trackId.take(64)
        if (categoryId != null) updates["categoryId"] = categoryId.take(16)
        if (playerCount != null) updates["playerCount"] = playerCount.coerceIn(1, 4)
        if (status != null) updates["status"] = status
        return try {
            db.collection(ROOMS_COLLECTION).document(roomId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$ROOMS_COLLECTION/$roomId")
            Result.failure(e)
        }
    }

    suspend fun touchRoom(roomId: String): Result<Unit> = updateRoom(roomId)

    suspend fun deleteRoom(roomId: String): Result<Unit> {
        val db = getDb() ?: return Result.success(Unit)
        return try {
            db.collection(ROOMS_COLLECTION).document(roomId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$ROOMS_COLLECTION/$roomId")
            Result.failure(e)
        }
    }

    suspend fun writePeerOffer(
        roomId: String,
        hostUid: String,
        peerName: String,
        offerSdp: String,
        offerCandidates: List<String>
    ): Result<Unit> {
        val db = getDb() ?: return Result.failure(IllegalStateException("Firebase indisponível"))
        val peerUid = currentUserId() ?: return Result.failure(IllegalStateException("Conta Google necessária"))
        val payload = hashMapOf<String, Any>(
            "peerUid" to peerUid,
            "hostUid" to hostUid,
            "peerName" to peerName.trim().ifEmpty { "Piloto" }.take(30),
            "offerSdp" to offerSdp.take(32768),
            "offerCandidates" to offerCandidates.take(40),
            "answerCandidates" to emptyList<String>(),
            "state" to "offering",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            val docRef = db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(PEERS_SUBCOLLECTION)
                .document(peerUid)
            // Always recreate the signaling doc so retries never inherit stale answerSdp/answerCandidates
            runCatching { docRef.delete().await() }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$ROOMS_COLLECTION/$roomId/$PEERS_SUBCOLLECTION/$peerUid")
            Result.failure(e)
        }
    }

    suspend fun updatePeerCandidates(
        roomId: String,
        peerUid: String,
        isHost: Boolean,
        candidates: List<String>
    ): Result<Unit> {
        val db = getDb() ?: return Result.success(Unit)
        val field = if (isHost) "answerCandidates" else "offerCandidates"
        val updates = hashMapOf<String, Any>(
            field to candidates.take(40),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(PEERS_SUBCOLLECTION)
                .document(peerUid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$ROOMS_COLLECTION/$roomId/$PEERS_SUBCOLLECTION/$peerUid")
            Result.failure(e)
        }
    }

    suspend fun writeHostAnswer(
        roomId: String,
        peerUid: String,
        answerSdp: String,
        answerCandidates: List<String>
    ): Result<Unit> {
        val db = getDb() ?: return Result.failure(IllegalStateException("Firebase indisponível"))
        val updates = hashMapOf<String, Any>(
            "answerSdp" to answerSdp.take(32768),
            "answerCandidates" to answerCandidates.take(40),
            "state" to "answered",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(PEERS_SUBCOLLECTION)
                .document(peerUid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$ROOMS_COLLECTION/$roomId/$PEERS_SUBCOLLECTION/$peerUid")
            Result.failure(e)
        }
    }

    fun observeHostPeers(roomId: String, hostUid: String): Flow<List<OnlinePeerDoc>> = callbackFlow {
        val db = getDb()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val query = db.collection(ROOMS_COLLECTION)
            .document(roomId)
            .collection(PEERS_SUBCOLLECTION)
            .whereEqualTo("hostUid", hostUid)
        val reg = query.addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "$ROOMS_COLLECTION/$roomId/$PEERS_SUBCOLLECTION")
                close(err)
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { runCatching { parsePeer(it) }.getOrNull() }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observePeerDoc(roomId: String, peerUid: String): Flow<OnlinePeerDoc?> = callbackFlow {
        val db = getDb()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val ref = db.collection(ROOMS_COLLECTION)
            .document(roomId)
            .collection(PEERS_SUBCOLLECTION)
            .document(peerUid)
        val reg = ref.addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.GET, "$ROOMS_COLLECTION/$roomId/$PEERS_SUBCOLLECTION/$peerUid")
                close(err)
                return@addSnapshotListener
            }
            trySend(if (snap != null && snap.exists()) runCatching { parsePeer(snap) }.getOrNull() else null)
        }
        awaitClose { reg.remove() }
    }

    suspend fun deletePeer(roomId: String, peerUid: String): Result<Unit> {
        val db = getDb() ?: return Result.success(Unit)
        return try {
            db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(PEERS_SUBCOLLECTION)
                .document(peerUid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$ROOMS_COLLECTION/$roomId/$PEERS_SUBCOLLECTION/$peerUid")
            Result.failure(e)
        }
    }

    private fun parseRoom(doc: DocumentSnapshot): OnlineRoomDoc {
        val d = doc.data ?: return OnlineRoomDoc(roomId = doc.id)
        return OnlineRoomDoc(
            roomId = (d["roomId"] as? String) ?: doc.id,
            roomCode = (d["roomCode"] as? String) ?: "",
            roomName = (d["roomName"] as? String) ?: "Sala Online",
            hostUid = (d["hostUid"] as? String) ?: "",
            hostName = (d["hostName"] as? String) ?: "Piloto",
            trackId = (d["trackId"] as? String) ?: "costa-do-sol",
            categoryId = (d["categoryId"] as? String) ?: "D",
            playerCount = (d["playerCount"] as? Number)?.toInt() ?: 1,
            maxPlayers = (d["maxPlayers"] as? Number)?.toInt() ?: 4,
            hasPassword = (d["hasPassword"] as? Boolean) ?: false,
            status = (d["status"] as? String) ?: "lobby",
            createdAt = d["createdAt"] as? Timestamp,
            updatedAt = d["updatedAt"] as? Timestamp
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parsePeer(doc: DocumentSnapshot): OnlinePeerDoc {
        val d = doc.data ?: return OnlinePeerDoc(peerUid = doc.id)
        val offerCands = (d["offerCandidates"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val answerCands = (d["answerCandidates"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return OnlinePeerDoc(
            peerUid = (d["peerUid"] as? String) ?: doc.id,
            hostUid = (d["hostUid"] as? String) ?: "",
            peerName = (d["peerName"] as? String) ?: "Piloto",
            offerSdp = (d["offerSdp"] as? String) ?: "",
            answerSdp = (d["answerSdp"] as? String) ?: "",
            offerCandidates = offerCands,
            answerCandidates = answerCands,
            state = (d["state"] as? String) ?: "offering",
            createdAt = d["createdAt"] as? Timestamp,
            updatedAt = d["updatedAt"] as? Timestamp
        )
    }

    private fun isRoomStale(room: OnlineRoomDoc, nowSec: Long): Boolean {
        val updatedSec = room.updatedAt?.seconds ?: return false
        return (nowSec - updatedSec) > STALE_ROOM_TIMEOUT_SEC
    }

    companion object {
        const val ROOMS_COLLECTION = "online_rooms"
        const val PEERS_SUBCOLLECTION = "peers"
        const val STALE_ROOM_TIMEOUT_SEC = 120L
    }
}
