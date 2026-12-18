package com.example.cleanswipe.data.datasource

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import com.example.cleanswipe.data.model.MediaFilter
import com.example.cleanswipe.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreDataSource(private val context: Context) {

    private val contentResolver: ContentResolver
        get() = context.contentResolver

    suspend fun queryActiveMedia(filter: MediaFilter = MediaFilter.ALL): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val items = queryMediaFiles(isTrashed = false, filter = filter)
            val filtered = when (filter) {
                MediaFilter.ALL -> items
                MediaFilter.SCREENSHOTS -> items.filter { it.isScreenshot }
                MediaFilter.VIDEOS -> items.filter { it.isVideo }
                MediaFilter.LARGE_FILES -> items.filter { it.isLargeFile }
            }
            filtered.sortedByDescending { it.sortTimestampMs }
        }

    suspend fun queryTrashedMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        queryMediaFiles(isTrashed = true, filter = MediaFilter.ALL)
            .sortedByDescending { it.sortTimestampMs }
    }

    /**
     * Menggunakan tabel terpadu MediaStore.Files agar _ID unik global antara gambar dan video
     * serta mengurangi overhead menjadi satu panggilan IPC ke MediaProvider.
     */
    private fun queryMediaFiles(isTrashed: Boolean, filter: MediaFilter): List<MediaItem> {
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_EXPIRES,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.IS_TRASHED
        )

        val (selection, selectionArgs) = buildSelection(filter)
        val bundle = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putInt(
                MediaStore.QUERY_ARG_MATCH_TRASHED,
                if (isTrashed) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.MediaColumns.DATE_MODIFIED)
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
            )
        }

        val cursor = contentResolver.query(collection, projection, bundle, null)
            ?: throw IllegalStateException("Gagal mengakses penyimpanan media perangkat")

        val items = mutableListOf<MediaItem>()
        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val mediaTypeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val nameCol = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val dateAddedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val dateModifiedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val dateTakenCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val dateExpiresCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
            val mimeTypeCol = c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
            val durationCol = c.getColumnIndex(MediaStore.MediaColumns.DURATION)
            val bucketCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val trashedCol = c.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)

            while (c.moveToNext()) {
                val mediaType = c.getInt(mediaTypeCol)
                val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val id = c.getLong(idCol)
                val defaultName = if (isVideo) "VID_$id" else "IMG_$id"
                val defaultMime = if (isVideo) "video/*" else "image/*"

                items.add(
                    MediaItem(
                        id = id,
                        uri = buildMediaUri(id, isVideo),
                        displayName = c.getStringOrNull(nameCol) ?: defaultName,
                        size = c.getLongOrDefault(sizeCol, 0L),
                        dateAdded = c.getLongOrDefault(dateAddedCol, 0L),
                        dateModified = c.getLongOrDefault(dateModifiedCol, 0L),
                        mimeType = c.getStringOrNull(mimeTypeCol) ?: defaultMime,
                        durationMs = if (isVideo) c.getLongOrNull(durationCol) else null,
                        isVideo = isVideo,
                        bucketName = c.getStringOrNull(bucketCol),
                        isTrashed = c.getLongOrDefault(trashedCol, 0L) == 1L,
                        dateTakenMs = c.getLongOrNull(dateTakenCol)?.takeIf { it > 0L },
                        dateExpiresSec = c.getLongOrNull(dateExpiresCol)?.takeIf { it > 0L }
                    )
                )
            }
        }
        return items
    }

    private fun buildSelection(filter: MediaFilter): Pair<String, Array<String>> {
        val imageType = MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString()
        val videoType = MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        val mediaTypeCol = MediaStore.Files.FileColumns.MEDIA_TYPE
        val sizeCol = MediaStore.MediaColumns.SIZE

        return when (filter) {
            MediaFilter.VIDEOS -> "$mediaTypeCol = ?" to arrayOf(videoType)
            MediaFilter.SCREENSHOTS -> "$mediaTypeCol = ?" to arrayOf(imageType)
            MediaFilter.LARGE_FILES -> "($mediaTypeCol = ? OR $mediaTypeCol = ?) AND $sizeCol >= ?" to arrayOf(
                imageType,
                videoType,
                MediaItem.LARGE_FILE_THRESHOLD_BYTES.toString()
            )
            MediaFilter.ALL -> "($mediaTypeCol = ? OR $mediaTypeCol = ?)" to arrayOf(imageType, videoType)
        }
    }

    private fun buildMediaUri(id: Long, isVideo: Boolean): Uri {
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        return ContentUris.withAppendedId(collection, id)
    }

    fun createTrashRequest(uris: List<Uri>, isTrash: Boolean): Result<IntentSenderRequest> {
        if (uris.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada media yang dipilih"))
        }
        if (uris.size > MAX_MEDIASTORE_BATCH_SIZE) {
            return Result.failure(
                IllegalArgumentException("Ukuran batch melebihi batas aman $MAX_MEDIASTORE_BATCH_SIZE item")
            )
        }
        return runCatching {
            val pendingIntent = MediaStore.createTrashRequest(contentResolver, uris, isTrash)
            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
        }
    }

    fun createDeleteRequest(uris: List<Uri>): Result<IntentSenderRequest> {
        if (uris.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada media yang dipilih"))
        }
        if (uris.size > MAX_MEDIASTORE_BATCH_SIZE) {
            return Result.failure(
                IllegalArgumentException("Ukuran batch melebihi batas aman $MAX_MEDIASTORE_BATCH_SIZE item")
            )
        }
        return runCatching {
            val pendingIntent = MediaStore.createDeleteRequest(contentResolver, uris)
            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
        }
    }

    private fun Cursor.getStringOrNull(columnIndex: Int): String? =
        if (columnIndex >= 0 && !isNull(columnIndex)) getString(columnIndex) else null

    private fun Cursor.getLongOrNull(columnIndex: Int): Long? =
        if (columnIndex >= 0 && !isNull(columnIndex)) getLong(columnIndex) else null

    private fun Cursor.getLongOrDefault(columnIndex: Int, defaultValue: Long): Long =
        getLongOrNull(columnIndex) ?: defaultValue

    companion object {
        // Batas konservatif per transaksi IPC agar aman dari TransactionTooLargeException (limit Binder 1 MB)
        const val MAX_MEDIASTORE_BATCH_SIZE = 150
    }
}
