package com.example.cleanswipe

import com.example.cleanswipe.data.model.MediaFilter
import com.example.cleanswipe.ui.screens.gallery.GalleryGridMode
import com.example.cleanswipe.ui.screens.gallery.GalleryViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class GalleryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun setFilter_cancelsPreviousInFlightLoad_preventsStaleStateOverwrite() = runTest(mainDispatcherRule.testDispatcher) {
        val allItems = listOf(testMediaItem(1, size = 100), testMediaItem(2, size = 200))
        val videoItems = listOf(testMediaItem(99, isVideo = true, size = 5_000))
        val repo = FakeMediaRepository(
            activeMediaProvider = { filter ->
                when (filter) {
                    MediaFilter.ALL -> delayedItems(500, allItems)
                    MediaFilter.VIDEOS -> delayedItems(50, videoItems)
                    else -> emptyList()
                }
            }
        )

        val vm = GalleryViewModel(repo, mainDispatcherRule.testDispatcher)
        vm.loadMedia(showLoading = true)
        advanceTimeBy(10)
        vm.setFilter(MediaFilter.VIDEOS)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(MediaFilter.VIDEOS, state.selectedFilter)
        assertEquals(listOf(99L), state.allMedia.map { it.id })
        assertEquals(5_000L, state.totalSizeBytes)
    }

    @Test
    fun loadMedia_onError_exposesErrorMessage() = runTest(mainDispatcherRule.testDispatcher) {
        val repo = FakeMediaRepository(
            activeMediaProvider = { throw SecurityException("Izin dicabut") }
        )
        val vm = GalleryViewModel(repo, mainDispatcherRule.testDispatcher)

        vm.ensureLoaded()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("Izin dicabut", vm.uiState.value.errorMessage)
    }

    @Test
    fun toggleGridMode_switchesBetweenDailyAndMonthly() {
        val vm = GalleryViewModel(FakeMediaRepository())
        assertEquals(GalleryGridMode.DAILY, vm.uiState.value.gridMode)
        vm.toggleGridMode()
        assertEquals(GalleryGridMode.MONTHLY, vm.uiState.value.gridMode)
        vm.toggleGridMode()
        assertEquals(GalleryGridMode.DAILY, vm.uiState.value.gridMode)
    }
}
