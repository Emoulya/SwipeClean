package com.example.cleanswipe.ui.screens.review

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.ui.components.SwipeCardDeck
import com.example.cleanswipe.ui.components.SwipeDirection
import com.example.cleanswipe.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeReviewScreen(
    viewModel: SwipeReviewViewModel,
    onNavigateBack: () -> Unit,
    onExecuteTrash: (uris: List<Uri>, isInstantSwipe: Boolean, onSuccess: (() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var programmaticSwipeTrigger by remember { mutableStateOf<SwipeDirection?>(null) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    val controlsEnabled = !state.isBatchExecuting && programmaticSwipeTrigger == null

    BackHandler(enabled = true) {
        if (state.isBatchExecuting) return@BackHandler
        if (state.pendingTrashList.isNotEmpty()) {
            showExitDialog = true
        } else {
            onNavigateBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val currentNumber = if (state.totalItems > 0) {
                        (state.currentIndex + 1).coerceAtMost(state.totalItems)
                    } else {
                        0
                    }
                    Column {
                        Text(
                            text = "Sortir Cepat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$currentNumber dari ${state.totalItems} Media",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        enabled = !state.isBatchExecuting,
                        onClick = {
                            if (state.pendingTrashList.isNotEmpty()) {
                                showExitDialog = true
                            } else {
                                onNavigateBack()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    FilterChip(
                        selected = state.isInstantTrashMode,
                        enabled = !state.isBatchExecuting,
                        onClick = { viewModel.toggleInstantTrashMode() },
                        label = {
                            Text(
                                text = if (state.isInstantTrashMode) "Langsung" else "Kolektif",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (state.isInstantTrashMode) Icons.Rounded.FlashOn else Icons.Rounded.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )

                    IconButton(
                        onClick = { showInfoDialog = true },
                        enabled = state.currentMedia != null
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Detail Info Media"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (state.pendingTrashList.isNotEmpty()) {
                    Button(
                        enabled = !state.isBatchExecuting,
                        onClick = {
                            val uris = state.pendingTrashList.map { it.uri }
                            onExecuteTrash(uris, false, null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pindahkan ke Sampah (${state.pendingTrashList.size} media • ${Formatters.formatFileSize(state.pendingTrashSizeBytes)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = { programmaticSwipeTrigger = SwipeDirection.LEFT },
                        enabled = state.currentMedia != null && controlsEnabled,
                        modifier = Modifier.size(56.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Hapus (Swipe Kiri)",
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    FilledIconButton(
                        onClick = { viewModel.undo() },
                        enabled = state.actionHistory.isNotEmpty() && controlsEnabled,
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Batalkan (Undo)",
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    FilledIconButton(
                        onClick = { programmaticSwipeTrigger = SwipeDirection.RIGHT },
                        enabled = state.currentMedia != null && controlsEnabled,
                        modifier = Modifier.size(56.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0xFF10B981).copy(alpha = 0.2f),
                            contentColor = Color(0xFF10B981)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Simpan (Swipe Kanan)",
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isDeckFinished) {
                DeckFinishedView(
                    savedCount = state.keepList.size,
                    pendingTrashCount = state.pendingTrashList.size,
                    executedTrashCount = state.executedTrashCount,
                    totalTrashSize = state.pendingTrashSizeBytes + state.executedTrashSizeBytes,
                    onApplyTrash = {
                        val uris = state.pendingTrashList.map { it.uri }
                        onExecuteTrash(uris, false) {
                            onNavigateBack()
                        }
                    },
                    onBackToGallery = onNavigateBack,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                SwipeCardDeck(
                    currentMedia = state.currentMedia,
                    nextMedia = state.nextMedia,
                    isInteractionEnabled = !state.isBatchExecuting,
                    onSwiped = { direction ->
                        val itemSwiped = state.currentMedia
                        val isInstant = state.isInstantTrashMode
                        viewModel.handleSwipe(direction)
                        if (direction == SwipeDirection.LEFT && isInstant && itemSwiped != null) {
                            onExecuteTrash(listOf(itemSwiped.uri), true, null)
                        }
                    },
                    programmaticSwipeTrigger = programmaticSwipeTrigger,
                    onProgrammaticSwipeHandled = {
                        programmaticSwipeTrigger = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    val activeMedia = state.currentMedia
    if (showInfoDialog && activeMedia != null) {
        MediaInfoDialog(
            media = activeMedia,
            onDismiss = { showInfoDialog = false }
        )
    }

    if (showExitDialog && state.pendingTrashList.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Pindahkan ke Sampah?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Anda telah menandai ${state.pendingTrashList.size} media (${Formatters.formatFileSize(state.pendingTrashSizeBytes)}) untuk dihapus. Apakah Anda ingin memindahkannya ke folder Sampah sistem sekarang?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitDialog = false
                        val uris = state.pendingTrashList.map { it.uri }
                        onExecuteTrash(uris, false) {
                            onNavigateBack()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Pindahkan Sekarang")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showExitDialog = false
                            viewModel.discardPendingTrash()
                            onNavigateBack()
                        }
                    ) {
                        Text("Buang Antrean")
                    }
                    TextButton(onClick = { showExitDialog = false }) {
                        Text("Batal")
                    }
                }
            }
        )
    }
}

@Composable
private fun DeckFinishedView(
    savedCount: Int,
    pendingTrashCount: Int,
    executedTrashCount: Int,
    totalTrashSize: Long,
    onApplyTrash: () -> Unit,
    onBackToGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalTrashCount = pendingTrashCount + executedTrashCount
    Surface(
        modifier = modifier.padding(28.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoneAll,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Semua Media Ditinjau!",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$savedCount disimpan • $totalTrashCount ditandai/dipindahkan ke sampah (${Formatters.formatFileSize(totalTrashSize)})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (pendingTrashCount > 0) {
                Button(
                    onClick = onApplyTrash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(text = "Pindahkan ke Sampah Sekarang ($pendingTrashCount)")
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            TextButton(
                onClick = onBackToGallery,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Kembali ke Galeri")
            }
        }
    }
}

@Composable
private fun MediaInfoDialog(
    media: MediaItem,
    onDismiss: () -> Unit
) {
    val dateStr = remember(media.sortTimestampMs) {
        Formatters.formatFullDateTime(media.sortTimestampMs)
    }
    val typeLabel = remember(media.isVideo, media.durationMs, media.mimeType) {
        if (media.isVideo) {
            val durationText = Formatters.formatDuration(media.durationMs)
            if (durationText.isNotEmpty()) "Video ($durationText)" else "Video (${media.mimeType})"
        } else {
            "Foto (${media.mimeType})"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Rincian Media",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(label = "Nama", value = media.displayName)
                InfoRow(label = "Tipe", value = typeLabel)
                InfoRow(label = "Ukuran", value = Formatters.formatFileSize(media.size))
                InfoRow(label = "Album", value = media.bucketName ?: "Penyimpanan Internal")
                InfoRow(label = "Tanggal", value = dateStr)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
