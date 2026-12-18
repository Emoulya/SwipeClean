package com.example.cleanswipe.ui.screens.review

import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import com.example.cleanswipe.data.model.MediaFilter
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.data.repository.MediaRepository
import com.example.cleanswipe.ui.components.SwipeDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SwipeReviewViewModelTest {

    private class FakeMediaRepository : MediaRepository {
        override suspend fun getActiveMedia(filter: MediaFilter): List<MediaItem> = emptyList()
        override suspend fun getTrashedMedia(): List<MediaItem> = emptyList()
        override fun createTrashRequest(uris: List<Uri>, isTrash: Boolean): IntentSenderRequest? = null
        override fun createDeleteRequest(uris: List<Uri>): IntentSenderRequest? = null
    }

    private lateinit var viewModel: SwipeReviewViewModel
    private val fakeRepository = FakeMediaRepository()

    private fun createDummyMedia(id: Long, name: String, size: Long = 1024L): MediaItem {
        return MediaItem(
            id = id,
            uri = Uri.parse("content://dummy/$id"),
            displayName = name,
            size = size,
            dateAdded = 1000L,
            dateModified = 2000L,
            mimeType = "image/jpeg"
        )
    }

    @Before
    fun setUp() {
        viewModel = SwipeReviewViewModel(fakeRepository)
    }

    @Test
    fun testInitialize_setsMediaListAndResetsState() {
        val mediaList = listOf(
            createDummyMedia(1L, "photo1.jpg"),
            createDummyMedia(2L, "photo2.jpg")
        )

        viewModel.initialize(mediaList, initialIndex = 0)
        val state = viewModel.uiState.value

        assertEquals(2, state.totalItems)
        assertEquals(0, state.currentIndex)
        assertEquals(1L, state.currentMedia?.id)
        assertEquals(2L, state.nextMedia?.id)
        assertTrue(state.pendingTrashList.isEmpty())
        assertTrue(state.keepList.isEmpty())
        assertFalse(state.isDeckFinished)
    }

    @Test
    fun testSwipeLeft_addsItemToPendingTrash() {
        val item1 = createDummyMedia(1L, "photo1.jpg", size = 5000L)
        val item2 = createDummyMedia(2L, "photo2.jpg", size = 3000L)
        viewModel.initialize(listOf(item1, item2))

        viewModel.handleSwipe(SwipeDirection.LEFT)
        val state = viewModel.uiState.value

        assertEquals(1, state.currentIndex)
        assertEquals(1, state.pendingTrashList.size)
        assertEquals(1L, state.pendingTrashList[0].id)
        assertEquals(5000L, state.pendingTrashSizeBytes)
        assertTrue(state.keepList.isEmpty())
    }

    @Test
    fun testSwipeRight_addsItemToKeepList() {
        val item1 = createDummyMedia(1L, "photo1.jpg")
        val item2 = createDummyMedia(2L, "photo2.jpg")
        viewModel.initialize(listOf(item1, item2))

        viewModel.handleSwipe(SwipeDirection.RIGHT)
        val state = viewModel.uiState.value

        assertEquals(1, state.currentIndex)
        assertTrue(state.pendingTrashList.isEmpty())
        assertEquals(1, state.keepList.size)
        assertEquals(1L, state.keepList[0].id)
    }

    @Test
    fun testUndo_revertsLastSwipeAction() {
        val item1 = createDummyMedia(1L, "photo1.jpg")
        val item2 = createDummyMedia(2L, "photo2.jpg")
        viewModel.initialize(listOf(item1, item2))

        viewModel.handleSwipe(SwipeDirection.LEFT)
        assertEquals(1, viewModel.uiState.value.currentIndex)
        assertEquals(1, viewModel.uiState.value.pendingTrashList.size)

        viewModel.undo()
        val state = viewModel.uiState.value

        assertEquals(0, state.currentIndex)
        assertTrue(state.pendingTrashList.isEmpty())
        assertEquals(1L, state.currentMedia?.id)
    }

    @Test
    fun testClearPendingTrashAfterExecution() {
        val item1 = createDummyMedia(1L, "photo1.jpg")
        viewModel.initialize(listOf(item1))
        viewModel.handleSwipe(SwipeDirection.LEFT)
        assertEquals(1, viewModel.uiState.value.pendingTrashList.size)

        viewModel.clearPendingTrashAfterExecution()
        assertTrue(viewModel.uiState.value.pendingTrashList.isEmpty())
    }

    @Test
    fun testDeckFinished_whenAllItemsSwiped() {
        val item1 = createDummyMedia(1L, "photo1.jpg")
        viewModel.initialize(listOf(item1))
        assertFalse(viewModel.uiState.value.isDeckFinished)

        viewModel.handleSwipe(SwipeDirection.RIGHT)
        assertTrue(viewModel.uiState.value.isDeckFinished)
    }

    @Test
    fun testToggleInstantTrashMode() {
        assertFalse(viewModel.uiState.value.isInstantTrashMode)
        viewModel.toggleInstantTrashMode()
        assertTrue(viewModel.uiState.value.isInstantTrashMode)
        viewModel.toggleInstantTrashMode()
        assertFalse(viewModel.uiState.value.isInstantTrashMode)
    }
}
