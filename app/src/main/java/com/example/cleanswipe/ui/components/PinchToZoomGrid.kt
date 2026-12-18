package com.example.cleanswipe.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.cleanswipe.ui.screens.gallery.GalleryGridMode
import kotlin.math.hypot

/**
 * Reusable Modifier untuk mendeteksi gestur pinch (cubit masuk) dan spread (rentang keluar)
 * dengan 2 jari pada LazyVerticalGrid, guna mengubah mode layout grid antara DAILY dan MONTHLY.
 */
fun Modifier.pinchToZoomGrid(
    currentMode: GalleryGridMode,
    onModeChanged: (GalleryGridMode) -> Unit,
    onHapticFeedback: () -> Unit
): Modifier = pointerInput(currentMode) {
    val thresholdPx = 20.dp.toPx()
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var initialSpan: Float? = null
        var hasSwitched = false

        do {
            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
            val changes = event.changes
            var pressedCount = 0
            var firstPressedIdx = -1
            var secondPressedIdx = -1

            for (i in 0 until changes.size) {
                if (changes[i].pressed) {
                    pressedCount++
                    if (firstPressedIdx == -1) {
                        firstPressedIdx = i
                    } else if (secondPressedIdx == -1) {
                        secondPressedIdx = i
                    }
                }
            }

            if (pressedCount >= 2 && firstPressedIdx != -1 && secondPressedIdx != -1) {
                // Konsumsi event segera agar parent grid TIDAK melakukan scroll saat ada 2 jari!
                for (i in 0 until changes.size) {
                    changes[i].consume()
                }

                if (!hasSwitched) {
                    val p1 = changes[firstPressedIdx].position
                    val p2 = changes[secondPressedIdx].position
                    val currentSpan = hypot(p1.x - p2.x, p1.y - p2.y)

                    if (initialSpan == null) {
                        initialSpan = currentSpan
                    } else {
                        val deltaSpan = currentSpan - initialSpan

                        // Spread (jari merenggang menjauh / zoom in > thresholdPx): Beralih ke 4 Kolom (Harian)
                        if (deltaSpan > thresholdPx && currentMode == GalleryGridMode.MONTHLY) {
                            onHapticFeedback()
                            onModeChanged(GalleryGridMode.DAILY)
                            hasSwitched = true
                        }
                        // Pinch (jari mencubit merapat / zoom out < -thresholdPx): Beralih ke 6 Kolom (Bulanan)
                        else if (deltaSpan < -thresholdPx && currentMode == GalleryGridMode.DAILY) {
                            onHapticFeedback()
                            onModeChanged(GalleryGridMode.MONTHLY)
                            hasSwitched = true
                        }
                    }
                }
            } else {
                initialSpan = null
                if (pressedCount == 0) {
                    hasSwitched = false
                }
            }
        } while (changes.any { it.pressed })
    }
}
