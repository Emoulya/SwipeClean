package com.example.cleanswipe

import com.example.cleanswipe.ui.screens.folder.FolderViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class FolderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadFolders_buildsPinnedAndSortedRegularAlbums_andSyncsSelectedAlbum() = runTest(mainDispatcherRule.testDispatcher) {
        val cam1 = testMediaItem(1, bucketName = "Camera")
        val cam2 = testMediaItem(2, bucketName = "Camera")
        val shot = testMediaItem(3, name = "Screenshot_1.png", bucketName = "Screenshots")
        val vid = testMediaItem(4, isVideo = true, bucketName = "Download")
        var currentMedia = listOf(cam1, cam2, shot, vid)

        val repo = FakeMediaRepository(activeMediaProvider = { currentMedia })
        val vm = FolderViewModel(repo, mainDispatcherRule.testDispatcher)

        vm.ensureLoaded()
        advanceUntilIdle()

        val initialState = vm.uiState.value
        assertEquals(4, initialState.pinnedAlbums.size)
        assertEquals("Camera", initialState.regularAlbums.first().name)
        assertEquals(2, initialState.regularAlbums.first().itemCount)

        // Pilih album Camera, lalu simulasikan cam1 telah dipindahkan ke Sampah
        vm.selectAlbum(initialState.regularAlbums.first())
        currentMedia = listOf(cam2, shot, vid)
        vm.loadFolders()
        advanceUntilIdle()

        val synced = vm.uiState.value.selectedAlbum
        assertNotNull(synced)
        assertEquals(1, synced?.itemCount)
        assertEquals(listOf(2L), synced?.mediaItems?.map { it.id })
    }

    @Test
    fun loadFolders_onError_exposesErrorMessage() = runTest(mainDispatcherRule.testDispatcher) {
        val repo = FakeMediaRepository(
            activeMediaProvider = { throw IllegalStateException("MediaStore error") }
        )
        val vm = FolderViewModel(repo, mainDispatcherRule.testDispatcher)

        vm.loadFolders(showLoading = true)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("MediaStore error", vm.uiState.value.errorMessage)
    }
}
