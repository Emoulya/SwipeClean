package com.example.cleanswipe.ui.screens.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cleanswipe.data.model.MediaFilter
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.data.repository.MediaRepository
import com.example.cleanswipe.util.Formatters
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

enum class GalleryGridMode(val columns: Int, val label: String) {
    DAILY(4, "Harian (4 Kolom)"),
    MONTHLY(6, "Bulanan (6 Kolom)")
}

data class GalleryUiState(
    val isLoading: Boolean = true,
    val selectedFilter: MediaFilter = MediaFilter.ALL,
    val gridMode: GalleryGridMode = GalleryGridMode.DAILY,
    val dailyGroupedMedia: Map<String, List<MediaItem>> = emptyMap(),
    val monthlyGroupedMedia: Map<String, List<MediaItem>> = emptyMap(),
    val allMedia: List<MediaItem> = emptyList(),
    val totalCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val errorMessage: String? = null
) {
    val currentGroupedMedia: Map<String, List<MediaItem>>
        get() = if (gridMode == GalleryGridMode.DAILY) dailyGroupedMedia else monthlyGroupedMedia
}

class GalleryViewModel(
    private val repository: MediaRepository,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var hasLoadedOnce: Boolean = false

    fun ensureLoaded() {
        if (!hasLoadedOnce) {
            loadMedia(showLoading = true)
        }
    }

    fun loadMedia(showLoading: Boolean = false) {
        loadJob?.cancel()
        val activeFilter = _uiState.value.selectedFilter
        loadJob = viewModelScope.launch {
            if (showLoading || _uiState.value.allMedia.isEmpty()) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            } else {
                _uiState.update { it.copy(errorMessage = null) }
            }
            try {
                val media = repository.getActiveMedia(activeFilter)
                val (dailyGrouped, monthlyGrouped, totalSize) = withContext(computeDispatcher) {
                    Triple(
                        Formatters.groupMediaDaily(media),
                        Formatters.groupMediaMonthly(media),
                        media.sumOf { it.size }
                    )
                }

                hasLoadedOnce = true
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        allMedia = media,
                        dailyGroupedMedia = dailyGrouped,
                        monthlyGroupedMedia = monthlyGrouped,
                        totalCount = media.size,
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
                        errorMessage = e.message ?: "Gagal memuat galeri media"
                    )
                }
            }
        }
    }

    fun setGridMode(mode: GalleryGridMode) {
        if (_uiState.value.gridMode == mode) return
        _uiState.update { it.copy(gridMode = mode) }
    }

    fun toggleGridMode() {
        val nextMode = if (_uiState.value.gridMode == GalleryGridMode.DAILY) {
            GalleryGridMode.MONTHLY
        } else {
            GalleryGridMode.DAILY
        }
        _uiState.update { it.copy(gridMode = nextMode) }
    }

    fun setFilter(filter: MediaFilter) {
        if (_uiState.value.selectedFilter == filter) return
        _uiState.update { it.copy(selectedFilter = filter) }
        loadMedia(showLoading = true)
    }

    fun refresh(showLoading: Boolean = false) {
        loadMedia(showLoading = showLoading)
    }

    companion object {
        fun provideFactory(repository: MediaRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return GalleryViewModel(repository) as T
                }
            }
    }
}
