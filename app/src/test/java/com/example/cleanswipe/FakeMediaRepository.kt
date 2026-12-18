package com.example.cleanswipe

import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import com.example.cleanswipe.data.model.MediaFilter
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.data.repository.MediaRepository
import kotlinx.coroutines.delay

class FakeMediaRepository(
    var activeMediaProvider: suspend (MediaFilter) -> List<MediaItem> = { emptyList() },
    var trashedMediaProvider: suspend () -> List<MediaItem> = { emptyList() },
    var trashRequestHandler: (List<Uri>, Boolean) -> Result<IntentSenderRequest> = { _, _ ->
        Result.failure(UnsupportedOperationException("Fake trash request"))
    },
    var deleteRequestHandler: (List<Uri>) -> Result<IntentSenderRequest> = { _ ->
        Result.failure(UnsupportedOperationException("Fake delete request"))
    }
) : MediaRepository {

    val requestedTrashCalls = mutableListOf<Pair<List<Uri>, Boolean>>()
    val requestedDeleteCalls = mutableListOf<List<Uri>>()

    override suspend fun getActiveMedia(filter: MediaFilter): List<MediaItem> {
        return activeMediaProvider(filter)
    }

    override suspend fun getTrashedMedia(): List<MediaItem> {
        return trashedMediaProvider()
    }

    override fun createTrashRequest(uris: List<Uri>, isTrash: Boolean): Result<IntentSenderRequest> {
        requestedTrashCalls.add(uris to isTrash)
        return trashRequestHandler(uris, isTrash)
    }

    override fun createDeleteRequest(uris: List<Uri>): Result<IntentSenderRequest> {
        requestedDeleteCalls.add(uris)
        return deleteRequestHandler(uris)
    }
}

fun testMediaItem(
    id: Long,
    name: String = "IMG_$id.jpg",
    size: Long = 1_024L,
    dateModifiedSec: Long = 1_700_000_000L,
    dateTakenMs: Long? = null,
    dateExpiresSec: Long? = null,
    isVideo: Boolean = false,
    bucketName: String? = "Camera",
    isTrashed: Boolean = false
): MediaItem {
    val baseUri = if (isVideo) "content://media/external/video/media/$id" else "content://media/external/images/media/$id"
    return MediaItem(
        id = id,
        uri = Uri.parse(baseUri),
        displayName = name,
        size = size,
        dateAdded = dateModifiedSec,
        dateModified = dateModifiedSec,
        mimeType = if (isVideo) "video/mp4" else "image/jpeg",
        durationMs = if (isVideo) 15_000L else null,
        isVideo = isVideo,
        bucketName = bucketName,
        isTrashed = isTrashed,
        dateTakenMs = dateTakenMs,
        dateExpiresSec = dateExpiresSec
    )
}

suspend fun delayedItems(delayMs: Long, items: List<MediaItem>): List<MediaItem> {
    delay(delayMs)
    return items
}
