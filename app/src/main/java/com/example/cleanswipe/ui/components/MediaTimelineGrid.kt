package com.example.cleanswipe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.ui.screens.gallery.GalleryGridMode
import kotlin.math.hypot

/**
 * Mengaktifkan gestur pinch/spread 2 jari untuk beralih antara grid harian (4 kolom)
 * dan bulanan (6 kolom) sambil memanggil onPinchConsumed agar pelepasan jari tidak
 * memicu klik item secara tidak sengaja.
 */
fun Modifier.pinchGridModeToggle(
    currentMode: GalleryGridMode,
    onSetGridMode: (GalleryGridMode) -> Unit,
    onPinchConsumed: (Boolean) -> Unit = {}
): Modifier = composed {
    val latestMode by rememberUpdatedState(currentMode)
    val latestOnSetMode by rememberUpdatedState(onSetGridMode)
    val latestOnPinchConsumed by rememberUpdatedState(onPinchConsumed)
    val haptic = LocalHapticFeedback.current

    pointerInput(Unit) {
        val thresholdPx = 20.dp.toPx()
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var initialSpan: Float? = null
            var hasSwitched = false
            var sawTwoFingers = false

            do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val changes = event.changes
                var pressedCount = 0
                var firstPressedIdx = -1
                var secondPressedIdx = -1

                for (i in changes.indices) {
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
                    if (!sawTwoFingers) {
                        sawTwoFingers = true
                        latestOnPinchConsumed(true)
                    }
                    // Konsumsi event agar grid tidak scroll dan item tidak ter-klik saat 2 jari aktif
                    for (i in changes.indices) {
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
                            val mode = latestMode

                            if (deltaSpan > thresholdPx && mode == GalleryGridMode.MONTHLY) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnSetMode(GalleryGridMode.DAILY)
                                hasSwitched = true
                            } else if (deltaSpan < -thresholdPx && mode == GalleryGridMode.DAILY) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnSetMode(GalleryGridMode.MONTHLY)
                                hasSwitched = true
                            }
                        }
                    }
                } else {
                    if (sawTwoFingers && pressedCount > 0) {
                        for (i in changes.indices) {
                            changes[i].consume()
                        }
                    }
                    initialSpan = null
                }
            } while (event.changes.any { it.pressed })

            if (sawTwoFingers) {
                latestOnPinchConsumed(false)
            }
        }
    }
}

@Composable
fun CleanMemoryBanner(
    title: String,
    subtitle: String,
    onStartClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Button(
                onClick = onStartClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesomeMotion,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sortir",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun MediaTimelineGrid(
    groupedMedia: Map<String, List<MediaItem>>,
    allItems: List<MediaItem>,
    gridMode: GalleryGridMode,
    bottomContentPadding: Dp,
    headerKeyPrefix: String,
    onSetGridMode: (GalleryGridMode) -> Unit,
    onItemClick: (initialIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompact = gridMode == GalleryGridMode.MONTHLY
    val columnCount = gridMode.columns
    var isPinching by remember { mutableStateOf(false) }

    val indexByUri = remember(allItems) {
        allItems.withIndex().associate { (index, item) -> item.uri to index }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columnCount),
        contentPadding = PaddingValues(
            start = if (isCompact) 6.dp else 10.dp,
            end = if (isCompact) 6.dp else 10.dp,
            bottom = bottomContentPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 5.dp),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 5.dp),
        modifier = modifier
            .fillMaxSize()
            .pinchGridModeToggle(
                currentMode = gridMode,
                onSetGridMode = onSetGridMode,
                onPinchConsumed = { isPinching = it }
            )
    ) {
        groupedMedia.forEach { (dateHeader, itemsInGroup) ->
            item(
                key = "${headerKeyPrefix}_${gridMode}_$dateHeader",
                span = { GridItemSpan(columnCount) },
                contentType = "header"
            ) {
                Text(
                    text = dateHeader,
                    style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(
                        top = if (isCompact) 14.dp else 12.dp,
                        bottom = 6.dp,
                        start = 4.dp
                    )
                )
            }

            items(
                items = itemsInGroup,
                key = { it.uri.toString() },
                contentType = { if (it.isVideo) "video_item" else "image_item" }
            ) { item ->
                MediaGridItem(
                    item = item,
                    isCompact = isCompact,
                    onClick = {
                        if (!isPinching) {
                            onItemClick(indexByUri[item.uri] ?: 0)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ErrorStateView(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text(text = "Coba Lagi")
        }
    }
}
