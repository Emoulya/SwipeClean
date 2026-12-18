package com.example.cleanswipe.util

import android.content.ContentResolver
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.Dimension
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

/**
 * Custom Coil Fetcher yang memanfaatkan ContentResolver.loadThumbnail() untuk thumbnail
 * berukuran kecil (<= 512px) agar scrolling grid ringan. Request resolusi penuh dikembalikan
 * sebagai null supaya Coil menggunakan decoder standar.
 */
class MediaStoreThumbnailFetcher(
    private val context: Context,
    private val data: Uri,
    private val options: Options
) : Fetcher {

    companion object {
        const val PARAM_FULL_RESOLUTION = "cleanswipe:full_resolution"
        const val MAX_THUMBNAIL_SIZE_PX = 512
    }

    override suspend fun fetch(): FetchResult? {
        return withContext(Dispatchers.IO) {
            val signal = CancellationSignal()
            val completionHandle = coroutineContext.job.invokeOnCompletion { cause ->
                if (cause != null) {
                    signal.cancel()
                }
            }
            try {
                val width = when (val w = options.size.width) {
                    is Dimension.Pixels -> w.px.coerceIn(128, MAX_THUMBNAIL_SIZE_PX)
                    else -> 256
                }
                val height = when (val h = options.size.height) {
                    is Dimension.Pixels -> h.px.coerceIn(128, MAX_THUMBNAIL_SIZE_PX)
                    else -> 256
                }
                val targetSize = Size(width, height)

                val bitmap = context.contentResolver.loadThumbnail(data, targetSize, signal)
                DrawableResult(
                    drawable = BitmapDrawable(context.resources, bitmap),
                    isSampled = true,
                    dataSource = DataSource.DISK
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: OperationCanceledException) {
                throw CancellationException("Pemuatan thumbnail dibatalkan", e)
            } catch (_: Exception) {
                // Jika thumbnail OS gagal, kembalikan null agar Coil fallback ke decoder standar
                null
            } finally {
                completionHandle.dispose()
            }
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (!isMediaStoreUri(data)) return null

            val isFullResolution = options.parameters.value(PARAM_FULL_RESOLUTION) as? Boolean ?: false
            if (isFullResolution) return null

            val isThumbnailWidth = when (val w = options.size.width) {
                is Dimension.Pixels -> w.px <= MAX_THUMBNAIL_SIZE_PX
                else -> false
            }
            val isThumbnailHeight = when (val h = options.size.height) {
                is Dimension.Pixels -> h.px <= MAX_THUMBNAIL_SIZE_PX
                else -> false
            }

            if (!isThumbnailWidth || !isThumbnailHeight) {
                return null
            }

            return MediaStoreThumbnailFetcher(context, data, options)
        }

        private fun isMediaStoreUri(uri: Uri): Boolean {
            return uri.scheme == ContentResolver.SCHEME_CONTENT &&
                uri.authority == MediaStore.AUTHORITY
        }
    }
}
