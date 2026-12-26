package com.example.combatroad.firebase

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.combatroad.model.CareerRecords
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<CloudUiState<CloudUserProfile?>> =
        repository.observeProfile(currentUserId)
            .map<CloudUserProfile?, CloudUiState<CloudUserProfile?>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(CloudUiState.Error(rootError.localizedMessage ?: "Falha ao carregar perfil na nuvem"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudUiState.Loading
            )

    val trackRecordsState: StateFlow<CloudUiState<List<CloudTrackRecord>>> =
        repository.observeTrackRecords(currentUserId)
            .map<List<CloudTrackRecord>, CloudUiState<List<CloudTrackRecord>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing track records", rootError)
                emit(CloudUiState.Error(rootError.localizedMessage ?: "Falha ao carregar recordes na nuvem"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudUiState.Loading
            )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isError = MutableStateFlow(false)
    val isError: StateFlow<Boolean> = _isError.asStateFlow()

    fun syncCareer(
        displayName: String,
        localCareer: CareerRecords,
        onMergedCareer: (CareerRecords) -> Unit
    ) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _isError.value = false
            _statusMessage.value = "Sincronizando progresso com a nuvem..."
            val result = repository.syncFullCareer(displayName, localCareer)
            _isSyncing.value = false
            result.onSuccess { summary ->
                onMergedCareer(summary.mergedCareer)
                _statusMessage.value = "Sincronizado! (${summary.uploadedRecords} enviado(s), ${summary.downloadedRecords} na nuvem)"
            }.onFailure { err ->
                _isError.value = true
                _statusMessage.value = err.localizedMessage ?: "Não foi possível sincronizar agora."
            }
        }
    }

    fun deleteRecord(trackId: String) {
        viewModelScope.launch {
            _isError.value = false
            val res = repository.deleteTrackRecord(trackId)
            res.onSuccess {
                _statusMessage.value = "Recorde removido da nuvem."
            }.onFailure { err ->
                _isError.value = true
                _statusMessage.value = err.localizedMessage ?: "Erro ao remover recorde."
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
        _isError.value = false
    }

    private companion object {
        const val TAG = "CloudSyncVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
