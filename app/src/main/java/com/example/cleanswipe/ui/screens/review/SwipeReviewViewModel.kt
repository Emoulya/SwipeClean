package com.example.cleanswipe.ui.screens.review

import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.data.repository.MediaRepository
import com.example.cleanswipe.ui.components.SwipeDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SwipeAction(
    val media: MediaItem,
    val direction: SwipeDirection
)

data class SwipeReviewUiState(
    val mediaList: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    val pendingTrashList: List<MediaItem> = emptyList(),
    val keepList: List<MediaItem> = emptyList(),
    val actionHistory: List<SwipeAction> = emptyList(),
    val executedTrashCount: Int = 0,
    val executedTrashSizeBytes: Long = 0L,
    val isBatchExecuting: Boolean = false,
    val isInstantTrashMode: Boolean = false
) {
    val currentMedia: MediaItem?
        get() = mediaList.getOrNull(currentIndex)

    val nextMedia: MediaItem?
        get() = mediaList.getOrNull(currentIndex + 1)

    val totalItems: Int
        get() = mediaList.size

    val isDeckFinished: Boolean
        get() = (mediaList.isNotEmpty() && currentIndex >= mediaList.size) ||
            (mediaList.isEmpty() && executedTrashCount > 0)

    val pendingTrashSizeBytes: Long
        get() = pendingTrashList.sumOf { it.size }
}

class SwipeReviewViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SwipeReviewUiState())
    val uiState: StateFlow<SwipeReviewUiState> = _uiState.asStateFlow()

    fun initialize(media: List<MediaItem>, initialIndex: Int = 0) {
        _uiState.update {
            it.copy(
                mediaList = media,
                currentIndex = initialIndex.coerceIn(0, (media.size - 1).coerceAtLeast(0)),
                pendingTrashList = emptyList(),
                keepList = emptyList(),
                actionHistory = emptyList(),
                executedTrashCount = 0,
                executedTrashSizeBytes = 0L,
                isBatchExecuting = false
            )
        }
    }

    fun handleSwipe(direction: SwipeDirection) {
        _uiState.update { currentState ->
            if (currentState.isBatchExecuting) return@update currentState
            val currentItem = currentState.currentMedia ?: return@update currentState

            val newAction = SwipeAction(currentItem, direction)
            val updatedPendingTrash = if (direction == SwipeDirection.LEFT) {
                currentState.pendingTrashList + currentItem
            } else {
                currentState.pendingTrashList
            }
            val updatedKeep = if (direction == SwipeDirection.RIGHT) {
                currentState.keepList + currentItem
            } else {
                currentState.keepList
            }

            currentState.copy(
                currentIndex = currentState.currentIndex + 1,
                pendingTrashList = updatedPendingTrash,
                keepList = updatedKeep,
                actionHistory = currentState.actionHistory + newAction
            )
        }
    }

    fun undo() {
        _uiState.update { currentState ->
            if (currentState.isBatchExecuting || currentState.actionHistory.isEmpty()) {
                return@update currentState
            }
            val lastAction = currentState.actionHistory.last()
            val remainingHistory = currentState.actionHistory.dropLast(1)
            val targetUri = lastAction.media.uri

            val updatedPendingTrash = if (lastAction.direction == SwipeDirection.LEFT) {
                currentState.pendingTrashList.filterNot { it.uri == targetUri }
            } else {
                currentState.pendingTrashList
            }
            val updatedKeep = if (lastAction.direction == SwipeDirection.RIGHT) {
                currentState.keepList.filterNot { it.uri == targetUri }
            } else {
                currentState.keepList
            }
            val targetIndex = currentState.mediaList.indexOfFirst { it.uri == targetUri }
            val updatedIndex = if (targetIndex >= 0) {
                targetIndex
            } else {
                (currentState.currentIndex - 1).coerceAtLeast(0)
            }

            currentState.copy(
                currentIndex = updatedIndex,
                pendingTrashList = updatedPendingTrash,
                keepList = updatedKeep,
                actionHistory = remainingHistory
            )
        }
    }

    fun toggleInstantTrashMode() {
        _uiState.update {
            if (it.isBatchExecuting) it else it.copy(isInstantTrashMode = !it.isInstantTrashMode)
        }
    }

    fun setBatchExecuting(isExecuting: Boolean) {
        _uiState.update { it.copy(isBatchExecuting = isExecuting) }
    }

    fun createTrashRequest(uris: List<Uri>): Result<IntentSenderRequest> {
        return repository.createTrashRequest(uris, isTrash = true)
    }

    /**
     * Hanya menghapus URI yang benar-benar berhasil dipindahkan OS ke Sampah agar
     * antrean mode Kolektif yang belum dikirim tidak hilang dan tombol Undo tidak
     * mengembalikan kartu yang statusnya sudah IS_TRASHED = 1.
     */
    fun onTrashExecutionSucceeded(succeededUris: List<Uri>) {
        if (succeededUris.isEmpty()) {
            _uiState.update { it.copy(isBatchExecuting = false) }
            return
        }
        val uriSet = succeededUris.toSet()
        _uiState.update { state ->
            val removedItems = state.mediaList.filter { it.uri in uriSet }
            val removedBeforeCursor = state.mediaList
                .take(state.currentIndex)
                .count { it.uri in uriSet }
            val updatedMedia = state.mediaList.filterNot { it.uri in uriSet }
            val updatedIndex = (state.currentIndex - removedBeforeCursor)
                .coerceIn(0, updatedMedia.size)

            state.copy(
                mediaList = updatedMedia,
                currentIndex = updatedIndex,
                pendingTrashList = state.pendingTrashList.filterNot { it.uri in uriSet },
                keepList = state.keepList.filterNot { it.uri in uriSet },
                actionHistory = state.actionHistory.filterNot { it.media.uri in uriSet },
                executedTrashCount = state.executedTrashCount + removedItems.size,
                executedTrashSizeBytes = state.executedTrashSizeBytes + removedItems.sumOf { it.size },
                isBatchExecuting = false
            )
        }
    }

    fun onTrashExecutionCanceled(canceledUris: List<Uri>, revertInstantSwipe: Boolean) {
        _uiState.update { state ->
            if (revertInstantSwipe && canceledUris.size == 1) {
                val targetUri = canceledUris.first()
                val lastAction = state.actionHistory.lastOrNull()
                if (lastAction != null && lastAction.media.uri == targetUri && lastAction.direction == SwipeDirection.LEFT) {
                    val targetIndex = state.mediaList.indexOfFirst { it.uri == targetUri }
                    return@update state.copy(
                        currentIndex = if (targetIndex >= 0) targetIndex else (state.currentIndex - 1).coerceAtLeast(0),
                        pendingTrashList = state.pendingTrashList.filterNot { it.uri == targetUri },
                        actionHistory = state.actionHistory.dropLast(1),
                        isBatchExecuting = false
                    )
                }
            }
            state.copy(isBatchExecuting = false)
        }
    }

    fun discardPendingTrash() {
        _uiState.update {
            it.copy(
                pendingTrashList = emptyList(),
                isBatchExecuting = false
            )
        }
    }

    companion object {
        fun provideFactory(repository: MediaRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SwipeReviewViewModel(repository) as T
                }
            }
    }
}
