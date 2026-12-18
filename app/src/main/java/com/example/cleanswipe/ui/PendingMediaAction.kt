package com.example.cleanswipe.ui

import android.net.Uri
import com.example.cleanswipe.data.datasource.MediaStoreDataSource

enum class MediaActionType {
    TRASH,
    RESTORE,
    PERMANENT_DELETE
}

data class PendingMediaAction(
    val type: MediaActionType,
    val remainingChunks: List<List<Uri>>,
    val activeChunk: List<Uri>,
    val succeededUris: List<Uri> = emptyList(),
    val isInstantReviewSwipe: Boolean = false,
    val onAllFinished: (() -> Unit)? = null
) {
    val totalSucceeded: Int
        get() = succeededUris.size

    fun advanceWithSuccess(): PendingMediaAction? {
        val updatedSucceeded = succeededUris + activeChunk
        if (remainingChunks.isEmpty()) return null
        return copy(
            remainingChunks = remainingChunks.drop(1),
            activeChunk = remainingChunks.first(),
            succeededUris = updatedSucceeded
        )
    }

    companion object {
        fun create(
            type: MediaActionType,
            uris: List<Uri>,
            isInstantReviewSwipe: Boolean = false,
            onAllFinished: (() -> Unit)? = null
        ): PendingMediaAction? {
            val distinctUris = uris.distinct()
            if (distinctUris.isEmpty()) return null
            val chunks = distinctUris.chunked(MediaStoreDataSource.MAX_MEDIASTORE_BATCH_SIZE)
            return PendingMediaAction(
                type = type,
                remainingChunks = chunks.drop(1),
                activeChunk = chunks.first(),
                isInstantReviewSwipe = isInstantReviewSwipe,
                onAllFinished = onAllFinished
            )
        }
    }
}
