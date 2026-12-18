package com.example.cleanswipe.data.model

import android.net.Uri

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val size: Long,
    val dateAdded: Long,
    val dateModified: Long,
    val mimeType: String,
    val durationMs: Long? = null,
    val isVideo: Boolean = false,
    val bucketName: String? = null,
    val isTrashed: Boolean = false,
    val dateTakenMs: Long? = null,
    val dateExpiresSec: Long? = null
) {
    val sortTimestampMs: Long
        get() = dateTakenMs?.takeIf { it > 0L } ?: (dateModified * 1000L)

    val isScreenshot: Boolean
        get() = bucketName?.contains("Screenshots", ignoreCase = true) == true ||
            displayName.contains("Screenshot", ignoreCase = true)

    val isLargeFile: Boolean
        get() = size >= LARGE_FILE_THRESHOLD_BYTES

    fun daysUntilExpiry(nowEpochSec: Long): Int? {
        val expires = dateExpiresSec ?: return null
        val remainingSec = expires - nowEpochSec
        return if (remainingSec <= 0L) {
            0
        } else {
            ((remainingSec + SECONDS_PER_DAY - 1L) / SECONDS_PER_DAY).toInt()
        }
    }

    fun estimatedTrashAgeDays(nowEpochSec: Long): Int? {
        val remainingDays = daysUntilExpiry(nowEpochSec) ?: return null
        return (OS_TRASH_RETENTION_DAYS - remainingDays).coerceAtLeast(0)
    }

    companion object {
        const val LARGE_FILE_THRESHOLD_BYTES = 20L * 1024L * 1024L
        const val OS_TRASH_RETENTION_DAYS = 30
        const val SECONDS_PER_DAY = 86_400L
    }
}

enum class MediaFilter(val label: String) {
    ALL("Semua"),
    SCREENSHOTS("Tangkapan Layar"),
    VIDEOS("Video"),
    LARGE_FILES("File Besar (>20MB)")
}
