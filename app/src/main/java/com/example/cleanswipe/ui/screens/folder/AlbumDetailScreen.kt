package com.example.cleanswipe.ui.screens.folder

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cleanswipe.data.model.MediaAlbum
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.ui.components.CleanMemoryBanner
import com.example.cleanswipe.ui.components.EmptyStateView
import com.example.cleanswipe.ui.components.MediaTimelineGrid
import com.example.cleanswipe.ui.screens.gallery.GalleryGridMode
import com.example.cleanswipe.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    album: MediaAlbum,
    gridMode: GalleryGridMode,
    onToggleGridMode: () -> Unit,
    onSetGridMode: (GalleryGridMode) -> Unit,
    onNavigateBack: () -> Unit,
    onStartSwipeReview: (initialIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    bottomBarPadding: Dp = 100.dp
) {
    BackHandler(onBack = onNavigateBack)

    val groupedState by produceState(
        initialValue = Triple(
            emptyMap<String, List<MediaItem>>(),
            emptyMap<String, List<MediaItem>>(),
            0L
        ),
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
                CleanMemoryBanner(
                    title = "Bersihkan ${album.name}",
                    subtitle = "Geser kartu: Kanan simpan, Kiri sampah",
                    onStartClick = { onStartSwipeReview(0) }
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    MediaTimelineGrid(
                        groupedMedia = currentGrouped,
                        allItems = album.mediaItems,
                        gridMode = gridMode,
                        bottomContentPadding = bottomBarPadding,
                        headerKeyPrefix = "album_header_${album.id}",
                        onSetGridMode = onSetGridMode,
                        onItemClick = onStartSwipeReview
                    )
                }
            } else {
                EmptyStateView(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Folder Kosong",
                    description = "Tidak ada foto atau video di folder \"${album.name}\"",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarPadding)
                        .align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}
