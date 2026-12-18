package com.example.cleanswipe.ui.screens.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cleanswipe.ui.components.CleanMemoryBanner
import com.example.cleanswipe.ui.components.EmptyStateView
import com.example.cleanswipe.ui.components.ErrorStateView
import com.example.cleanswipe.ui.components.FilterBar
import com.example.cleanswipe.ui.components.MediaTimelineGrid
import com.example.cleanswipe.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onStartSwipeReview: (initialIndex: Int) -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isPartialAccess: Boolean = false,
    bottomBarPadding: Dp = 100.dp,
    onRequestMoreMedia: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "CleanSwipe",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.totalCount} Media • ${Formatters.formatFileSize(state.totalSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleGridMode() }) {
                        Icon(
                            imageVector = if (state.gridMode == GalleryGridMode.DAILY) {
                                Icons.Rounded.GridView
                            } else {
                                Icons.Rounded.ViewModule
                            },
                            contentDescription = if (state.gridMode == GalleryGridMode.DAILY) {
                                "Ubah ke 6 Kolom (Bulanan)"
                            } else {
                                "Ubah ke 4 Kolom (Harian)"
                            }
                        )
                    }

                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat Ulang"
                        )
                    }

                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Pengaturan"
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
            if (isPartialAccess) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Akses terbatas aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRequestMoreMedia) {
                            Text(text = "Kelola")
                        }
                    }
                }
            }

            CleanMemoryBanner(
                title = "Mulai Bersihkan Memori",
                subtitle = "Geser kartu: Kanan simpan, Kiri sampah",
                onStartClick = { onStartSwipeReview(0) }
            )

            FilterBar(
                selectedFilter = state.selectedFilter,
                onFilterSelected = { viewModel.setFilter(it) }
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    state.errorMessage != null && state.allMedia.isEmpty() -> {
                        ErrorStateView(
                            title = "Gagal Memuat Galeri",
                            message = state.errorMessage.orEmpty(),
                            onRetry = { viewModel.refresh(showLoading = true) },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    state.allMedia.isEmpty() -> {
                        EmptyStateView(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = "Tidak Ada Media",
                            description = "Tidak ditemukan media untuk filter \"${state.selectedFilter.label}\".",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        MediaTimelineGrid(
                            groupedMedia = state.currentGroupedMedia,
                            allItems = state.allMedia,
                            gridMode = state.gridMode,
                            bottomContentPadding = bottomBarPadding,
                            headerKeyPrefix = "gallery_header",
                            onSetGridMode = { viewModel.setGridMode(it) },
                            onItemClick = onStartSwipeReview
                        )
                    }
                }
            }
        }
    }
}
