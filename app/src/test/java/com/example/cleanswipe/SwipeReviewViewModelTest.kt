package com.example.cleanswipe

import com.example.cleanswipe.ui.components.SwipeDirection
import com.example.cleanswipe.ui.screens.review.SwipeReviewViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class SwipeReviewViewModelTest {

    private val repository = FakeMediaRepository()

    @Test
    fun initialize_clampsOutOfBoundsIndex() {
        val vm = SwipeReviewViewModel(repository)
        val items = listOf(testMediaItem(1), testMediaItem(2))

        vm.initialize(items, initialIndex = 99)

        assertEquals(1, vm.uiState.value.currentIndex)
        assertEquals(2L, vm.uiState.value.currentMedia?.id)
    }

    @Test
    fun switchingCollectiveToInstant_preservesPendingCollectiveItems() {
        val vm = SwipeReviewViewModel(repository)
        val itemA = testMediaItem(1, size = 100)
        val itemB = testMediaItem(2, size = 200)
        val itemC = testMediaItem(3, size = 300)
        vm.initialize(listOf(itemA, itemB, itemC), initialIndex = 0)

        // Kolektif: swipe kiri A
        vm.handleSwipe(SwipeDirection.LEFT)
        assertEquals(listOf(itemA.uri), vm.uiState.value.pendingTrashList.map { it.uri })

        // Pindah ke mode Langsung: swipe kiri B dan berhasil dieksekusi sendiri
        vm.toggleInstantTrashMode()
        vm.handleSwipe(SwipeDirection.LEFT)
        vm.onTrashExecutionSucceeded(listOf(itemB.uri))

        val state = vm.uiState.value
        assertEquals(listOf(itemA.uri), state.pendingTrashList.map { it.uri })
        assertEquals(listOf(itemA.uri, itemC.uri), state.mediaList.map { it.uri })
        assertEquals(itemC.uri, state.currentMedia?.uri)
        assertEquals(1, state.executedTrashCount)
        assertEquals(200L, state.executedTrashSizeBytes)
    }

    @Test
    fun undo_afterTrashExecutionSucceeded_doesNotRestoreTrashedItem() {
        val vm = SwipeReviewViewModel(repository)
        val itemA = testMediaItem(1)
        val itemB = testMediaItem(2)
        vm.initialize(listOf(itemA, itemB), initialIndex = 0)

        vm.handleSwipe(SwipeDirection.LEFT)
        vm.onTrashExecutionSucceeded(listOf(itemA.uri))
        vm.undo()

        val state = vm.uiState.value
        assertEquals(listOf(itemB.uri), state.mediaList.map { it.uri })
        assertEquals(itemB.uri, state.currentMedia?.uri)
        assertTrue(state.actionHistory.isEmpty())
    }

    @Test
    fun onTrashExecutionCanceled_revertsLastInstantSwipeOnlyWhenRequested() {
        val vm = SwipeReviewViewModel(repository)
        val itemA = testMediaItem(1)
        val itemB = testMediaItem(2)
        vm.initialize(listOf(itemA, itemB), initialIndex = 0)

        vm.toggleInstantTrashMode()
        vm.handleSwipe(SwipeDirection.LEFT)
        vm.setBatchExecuting(true)
        vm.onTrashExecutionCanceled(listOf(itemA.uri), revertInstantSwipe = true)

        val state = vm.uiState.value
        assertFalse(state.isBatchExecuting)
        assertEquals(itemA.uri, state.currentMedia?.uri)
        assertTrue(state.pendingTrashList.isEmpty())
        assertTrue(state.actionHistory.isEmpty())
    }

    @Test
    fun onTrashExecutionSucceeded_whenLastItemRemoved_marksDeckFinished() {
        val vm = SwipeReviewViewModel(repository)
        val onlyItem = testMediaItem(1, size = 500)
        vm.initialize(listOf(onlyItem), initialIndex = 0)

        vm.handleSwipe(SwipeDirection.LEFT)
        vm.onTrashExecutionSucceeded(listOf(onlyItem.uri))

        val state = vm.uiState.value
        assertTrue(state.mediaList.isEmpty())
        assertTrue(state.isDeckFinished)
        assertEquals(1, state.executedTrashCount)
        assertEquals(500L, state.executedTrashSizeBytes)
    }

    @Test
    fun batchExecuting_locksSwipeUndoAndModeToggle() {
        val vm = SwipeReviewViewModel(repository)
        vm.initialize(listOf(testMediaItem(1), testMediaItem(2)), initialIndex = 0)
        vm.handleSwipe(SwipeDirection.RIGHT)
        vm.setBatchExecuting(true)

        vm.handleSwipe(SwipeDirection.LEFT)
        vm.undo()
        vm.toggleInstantTrashMode()

        val state = vm.uiState.value
        assertEquals(1, state.currentIndex)
        assertFalse(state.isInstantTrashMode)
        assertTrue(state.pendingTrashList.isEmpty())
    }

    @Test
    fun discardPendingTrash_clearsQueueAndResetsExecutingFlag() {
        val vm = SwipeReviewViewModel(repository)
        vm.initialize(listOf(testMediaItem(1)), initialIndex = 0)
        vm.handleSwipe(SwipeDirection.LEFT)
        vm.setBatchExecuting(true)

        vm.discardPendingTrash()

        assertTrue(vm.uiState.value.pendingTrashList.isEmpty())
        assertFalse(vm.uiState.value.isBatchExecuting)
    }
}
