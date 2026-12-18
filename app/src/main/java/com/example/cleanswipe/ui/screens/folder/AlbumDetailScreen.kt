package com.example.cleanswipe.ui.screens.folder

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cleanswipe.data.model.MediaAlbum
import com.example.cleanswipe.ui.components.MediaGridItem
import com.example.cleanswipe.ui.screens.gallery.GalleryGridMode
import com.example.cleanswipe.util.Formatters
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    album: MediaAlbum,
    gridMode: GalleryGridMode,
    onToggleGridMode: () -> Unit,
    onSetGridMode: (GalleryGridMode) -> Unit,
    onNavigateBack: () -> Unit,
    onStartSwipeReview: (initialIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Intersep tombol kembali Android fisik / gesture
    BackHandler(onBack = onNavigateBack)

    val currentGridMode by rememberUpdatedState(gridMode)
    val currentOnSetGridMode by rememberUpdatedState(onSetGridMode)

    val haptic = LocalHapticFeedback.current
    val isCompact = gridMode == GalleryGridMode.MONTHLY
    val columnCount = gridMode.columns

    val groupedState by produceState(
        initialValue = Triple(emptyMap<String, List<com.example.cleanswipe.data.model.MediaItem>>(), emptyMap<String, List<com.example.cleanswipe.data.model.MediaItem>>(), 0L),
        key1 = album.mediaItems
    ) {
        value = withContext(Dispatchers.Default) {
            Triple(
                Formatters.groupMediaDaily(album.mediaItems),
                Formatters.groupMediaMonthly(album.mediaItems),
                album.mediaItems.sumOf { it.size }
            )
        }
    }
    val (dailyGrouped, monthlyGrouped, totalSizeBytes) = groupedState
    val currentGrouped = if (gridMode == GalleryGridMode.DAILY) dailyGrouped else monthlyGrouped
    val indexByUri = remember(album.mediaItems) {
        album.mediaItems.withIndex().associate { (index, item) -> item.uri to index }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali ke Folder"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = album.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${album.itemCount} Media • ${Formatters.formatFileSize(totalSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleGridMode) {
                        Icon(
                            imageVector = if (gridMode == GalleryGridMode.DAILY) {
                                Icons.Rounded.GridView
                            } else {
                                Icons.Rounded.ViewModule
                            },
                            contentDescription = if (gridMode == GalleryGridMode.DAILY) {
                                "Ubah ke 6 Kolom (Bulanan)"
                            } else {
                                "Ubah ke 4 Kolom (Harian)"
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (album.mediaItems.isNotEmpty()) {
                // Banner "Mulai Bersihkan Memori" untuk album ini
                Surface(
                    modifier = Modifier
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
                                text = "Bersihkan ${album.name}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Geser kartu: Kanan simpan, Kiri sampah",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Button(
                            onClick = { onStartSwipeReview(0) },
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

                // Grid Media Album
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnCount),
                        contentPadding = PaddingValues(
                            start = if (isCompact) 6.dp else 10.dp,
                            end = if (isCompact) 6.dp else 10.dp,
                            bottom = 110.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 5.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 5.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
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
                                                    val mode = currentGridMode

                                                    if (deltaSpan > thresholdPx && mode == GalleryGridMode.MONTHLY) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        currentOnSetGridMode(GalleryGridMode.DAILY)
                                                        hasSwitched = true
                                                    }
                                                    else if (deltaSpan < -thresholdPx && mode == GalleryGridMode.DAILY) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        currentOnSetGridMode(GalleryGridMode.MONTHLY)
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
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    ) {
                        currentGrouped.forEach { (dateHeader, itemsInGroup) ->
                            item(
                                key = "album_header_${gridMode}_$dateHeader",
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
                                        val itemIndex = indexByUri[item.uri] ?: 0
                                        onStartSwipeReview(itemIndex)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Folder Kosong",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tidak ada foto atau video di folder \"${album.name}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
