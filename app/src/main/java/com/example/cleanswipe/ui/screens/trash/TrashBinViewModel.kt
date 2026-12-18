package com.example.cleanswipe.ui.screens.trash

import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.data.repository.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

data class TrashBinUiState(
    val isLoading: Boolean = true,
    val trashedMedia: List<MediaItem> = emptyList(),
    val selectedUris: Set<Uri> = emptySet(),
    val totalSizeBytes: Long = 0L,
    val errorMessage: String? = null
) {
    val selectedMedia: List<MediaItem>
        get() = trashedMedia.filter { it.uri in selectedUris }

    val selectedSizeBytes: Long
        get() = selectedMedia.sumOf { it.size }

    val isAllSelected: Boolean
        get() = trashedMedia.isNotEmpty() && selectedUris.size == trashedMedia.size

    fun itemsExceedingReminder(
        retentionDays: Int,
        nowEpochSec: Long = Instant.now().epochSecond
    ): List<MediaItem> {
        return trashedMedia.filter { item ->
            val ageDays = item.estimatedTrashAgeDays(nowEpochSec) ?: return@filter false
            ageDays >= retentionDays
        }
    }
}

class TrashBinViewModel(
    private val repository: MediaRepository,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrashBinUiState())
    val uiState: StateFlow<TrashBinUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var hasLoadedOnce: Boolean = false

    fun ensureLoaded() {
        if (!hasLoadedOnce) {
            loadTrashedMedia(showLoading = true)
        }
    }

    fun loadTrashedMedia(showLoading: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (showLoading || _uiState.value.trashedMedia.isEmpty()) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            } else {
                _uiState.update { it.copy(errorMessage = null) }
            }
            try {
                val list = repository.getTrashedMedia()
                val (totalSize, validUris) = withContext(computeDispatcher) {
                    list.sumOf { it.size } to list.map { it.uri }.toSet()
                }
                hasLoadedOnce = true
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        trashedMedia = list,
                        selectedUris = state.selectedUris.intersect(validUris),
                        totalSizeBytes = totalSize,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Gagal memuat folder sampah"
                    )
                }
            }
        }
    }

    fun toggleSelection(uri: Uri) {
        _uiState.update {
            val newSelected = it.selectedUris.toMutableSet()
            if (!newSelected.add(uri)) {
                newSelected.remove(uri)
            }
            it.copy(selectedUris = newSelected)
        }
    }

    fun toggleSelectAll() {
        _uiState.update {
            if (it.isAllSelected) {
                it.copy(selectedUris = emptySet())
            } else {
                it.copy(selectedUris = it.trashedMedia.map { m -> m.uri }.toSet())
            }
        }
    }

    fun createRestoreRequest(uris: List<Uri>): Result<IntentSenderRequest> {
        return repository.createTrashRequest(uris, isTrash = false)
    }

    fun createEmptyTrashRequest(uris: List<Uri>): Result<IntentSenderRequest> {
        return repository.createDeleteRequest(uris)
    }

    companion object {
        fun provideFactory(repository: MediaRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TrashBinViewModel(repository) as T
                }
            }
    }
}
