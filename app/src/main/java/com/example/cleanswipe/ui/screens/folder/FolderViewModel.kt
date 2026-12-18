package com.example.cleanswipe.ui.screens.folder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cleanswipe.data.model.MediaAlbum
import com.example.cleanswipe.data.model.MediaFilter
import com.example.cleanswipe.data.repository.MediaRepository
import com.example.cleanswipe.ui.screens.gallery.GalleryGridMode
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

data class FolderUiState(
    val isLoading: Boolean = true,
    val pinnedAlbums: List<MediaAlbum> = emptyList(),
    val regularAlbums: List<MediaAlbum> = emptyList(),
    val selectedAlbum: MediaAlbum? = null,
    val albumGridMode: GalleryGridMode = GalleryGridMode.DAILY,
    val errorMessage: String? = null
)

class FolderViewModel(
    private val repository: MediaRepository,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow(FolderUiState())
    val uiState: StateFlow<FolderUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var hasLoadedOnce: Boolean = false

    fun ensureLoaded() {
        if (!hasLoadedOnce) {
            loadFolders(showLoading = true)
        }
    }

    fun loadFolders(showLoading: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (showLoading || (_uiState.value.pinnedAlbums.isEmpty() && _uiState.value.regularAlbums.isEmpty())) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            } else {
                _uiState.update { it.copy(errorMessage = null) }
            }
            try {
                val allMedia = repository.getActiveMedia(MediaFilter.ALL)
                val (pinned, albums) = withContext(computeDispatcher) {
                    val allPhotosAlbum = MediaAlbum(
                        id = "pinned_all",
                        name = "All photos",
                        itemCount = allMedia.size,
                        coverUri = allMedia.firstOrNull()?.uri,
                        isPinned = true,
                        mediaItems = allMedia
                    )

                    val cameraItems = allMedia.filter {
                        it.bucketName?.contains("Camera", ignoreCase = true) == true
                    }
                    val cameraAlbum = MediaAlbum(
                        id = "pinned_camera",
                        name = "Camera",
                        itemCount = cameraItems.size,
                        coverUri = cameraItems.firstOrNull()?.uri,
                        isPinned = true,
                        mediaItems = cameraItems
                    )

                    val screenshotItems = allMedia.filter { it.isScreenshot }
                    val screenshotAlbum = MediaAlbum(
                        id = "pinned_screenshots",
                        name = "Screenshots",
                        itemCount = screenshotItems.size,
                        coverUri = screenshotItems.firstOrNull()?.uri,
                        isPinned = true,
                        mediaItems = screenshotItems
                    )

                    val videoItems = allMedia.filter { it.isVideo }
                    val videoAlbum = MediaAlbum(
                        id = "pinned_videos",
                        name = "Videos",
                        itemCount = videoItems.size,
                        coverUri = videoItems.firstOrNull()?.uri,
                        isPinned = true,
                        mediaItems = videoItems
                    )

                    val pinnedList = listOf(allPhotosAlbum, cameraAlbum, screenshotAlbum, videoAlbum)
                    val regularList = allMedia
                        .groupBy { it.bucketName ?: "Lainnya" }
                        .map { (bucketName, items) ->
                            MediaAlbum(
                                id = "album_$bucketName",
                                name = bucketName,
                                itemCount = items.size,
                                coverUri = items.firstOrNull()?.uri,
                                isPinned = false,
                                mediaItems = items
                            )
                        }
                        .sortedByDescending { it.itemCount }

                    pinnedList to regularList
                }

                hasLoadedOnce = true
                _uiState.update { state ->
                    // Sinkronkan ulang album yang sedang dibuka agar item yang baru dihapus langsung hilang
                    val syncedSelected = state.selectedAlbum?.let { current ->
                        (pinned + albums).firstOrNull { it.id == current.id }
                    }
                    state.copy(
                        isLoading = false,
                        pinnedAlbums = pinned,
                        regularAlbums = albums,
                        selectedAlbum = syncedSelected,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Gagal memuat daftar folder"
                    )
                }
            }
        }
    }

    fun selectAlbum(album: MediaAlbum?) {
        _uiState.update { it.copy(selectedAlbum = album) }
    }

    fun toggleAlbumGridMode() {
        val nextMode = if (_uiState.value.albumGridMode == GalleryGridMode.DAILY) {
            GalleryGridMode.MONTHLY
        } else {
            GalleryGridMode.DAILY
        }
        _uiState.update { it.copy(albumGridMode = nextMode) }
    }

    fun setAlbumGridMode(mode: GalleryGridMode) {
        if (_uiState.value.albumGridMode == mode) return
        _uiState.update { it.copy(albumGridMode = mode) }
    }

    companion object {
        fun provideFactory(repository: MediaRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FolderViewModel(repository) as T
                }
            }
    }
}
