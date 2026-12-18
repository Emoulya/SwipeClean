package com.example.cleanswipe

import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.ui.screens.trash.TrashBinViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class TrashBinViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun selectionByUri_isRetainedAcrossRefreshForExistingItems() = runTest(mainDispatcherRule.testDispatcher) {
        val nowSec = 1_700_000_000L
        val item1 = testMediaItem(1, size = 100, dateExpiresSec = nowSec + 20L * MediaItem.SECONDS_PER_DAY)
        val item2 = testMediaItem(2, size = 200, dateExpiresSec = nowSec + 28L * MediaItem.SECONDS_PER_DAY)
        var currentTrash = listOf(item1, item2)

        val repo = FakeMediaRepository(trashedMediaProvider = { currentTrash })
        val vm = TrashBinViewModel(repo, mainDispatcherRule.testDispatcher)

        vm.ensureLoaded()
        advanceUntilIdle()

        vm.toggleSelectAll()
        assertTrue(vm.uiState.value.isAllSelected)
        assertEquals(300L, vm.uiState.value.selectedSizeBytes)

        // Item1 hilang dari OS, item2 harus tetap terpilih setelah refresh
        currentTrash = listOf(item2)
        vm.loadTrashedMedia()
        advanceUntilIdle()

        assertEquals(setOf(item2.uri), vm.uiState.value.selectedUris)
        assertEquals(200L, vm.uiState.value.totalSizeBytes)
        assertEquals(listOf(item2.id), vm.uiState.value.selectedMedia.map { it.id })
    }

    @Test
    fun itemsExceedingReminder_respectsRetentionThreshold() = runTest(mainDispatcherRule.testDispatcher) {
        val nowSec = 1_700_000_000L
        val oldItem = testMediaItem(1, dateExpiresSec = nowSec + 20L * MediaItem.SECONDS_PER_DAY) // age 10 hari
        val freshItem = testMediaItem(2, dateExpiresSec = nowSec + 28L * MediaItem.SECONDS_PER_DAY) // age 2 hari

        val repo = FakeMediaRepository(trashedMediaProvider = { listOf(oldItem, freshItem) })
        val vm = TrashBinViewModel(repo, mainDispatcherRule.testDispatcher)
        vm.ensureLoaded()
        advanceUntilIdle()

        val exceeding7 = vm.uiState.value.itemsExceedingReminder(retentionDays = 7, nowEpochSec = nowSec)
        val exceeding14 = vm.uiState.value.itemsExceedingReminder(retentionDays = 14, nowEpochSec = nowSec)
        assertEquals(listOf(1L), exceeding7.map { it.id })
        assertTrue(exceeding14.isEmpty())
    }

    @Test
    fun restoreAndDelete_delegateToRepository_andErrorsSurface() = runTest(mainDispatcherRule.testDispatcher) {
        val item = testMediaItem(5)
        val repo = FakeMediaRepository(
            trashedMediaProvider = { throw RuntimeException("Gagal baca sampah") }
        )
        val vm = TrashBinViewModel(repo, mainDispatcherRule.testDispatcher)

        vm.loadTrashedMedia(showLoading = true)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("Gagal baca sampah", vm.uiState.value.errorMessage)

        vm.createRestoreRequest(listOf(item.uri))
        vm.createEmptyTrashRequest(listOf(item.uri))
        assertEquals(listOf(listOf(item.uri) to false), repo.requestedTrashCalls)
        assertEquals(listOf(listOf(item.uri)), repo.requestedDeleteCalls)
    }
}
