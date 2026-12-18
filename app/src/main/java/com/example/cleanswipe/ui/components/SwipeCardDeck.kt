package com.example.cleanswipe.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.ui.theme.CardBackdrop
import com.example.cleanswipe.ui.theme.KeepGreen
import com.example.cleanswipe.ui.theme.TrashRed
import com.example.cleanswipe.util.MediaStoreThumbnailFetcher
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SwipeDirection {
    LEFT,
    RIGHT
}

private const val MAX_FULL_PREVIEW_DIMENSION_PX = 2048

@Composable
fun SwipeCardDeck(
    currentMedia: MediaItem?,
    nextMedia: MediaItem?,
    onSwiped: (SwipeDirection) -> Unit,
    modifier: Modifier = Modifier,
    isInteractionEnabled: Boolean = true,
    programmaticSwipeTrigger: SwipeDirection? = null,
    onProgrammaticSwipeHandled: () -> Unit = {}
) {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val screenWidthPx = windowInfo.containerSize.width.toFloat().coerceAtLeast(1f)
    val thresholdPx = screenWidthPx * 0.15f
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val currentOnSwiped by rememberUpdatedState(onSwiped)
    val currentOnProgrammaticHandled by rememberUpdatedState(onProgrammaticSwipeHandled)
    val currentInteractionEnabled by rememberUpdatedState(isInteractionEnabled)

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var hasTriggeredHaptic by remember { mutableStateOf(false) }
    var isAnimatingOut by remember { mutableStateOf(false) }

    LaunchedEffect(currentMedia?.uri) {
        offsetX.snapTo(0f)
        offsetY.snapTo(0f)
        isAnimatingOut = false
        hasTriggeredHaptic = false
    }

    LaunchedEffect(programmaticSwipeTrigger) {
        val direction = programmaticSwipeTrigger ?: return@LaunchedEffect
        if (!currentInteractionEnabled || isAnimatingOut || currentMedia == null) {
            currentOnProgrammaticHandled()
            return@LaunchedEffect
        }
        isAnimatingOut = true
        val targetX = if (direction == SwipeDirection.RIGHT) screenWidthPx * 1.5f else -screenWidthPx * 1.5f
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        offsetX.animateTo(
            targetValue = targetX,
            animationSpec = tween(durationMillis = 150)
        )
        currentOnSwiped(direction)
        currentOnProgrammaticHandled()
    }

    val dragProgress by remember {
        derivedStateOf { (abs(offsetX.value) / thresholdPx).coerceIn(0f, 1f) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (nextMedia != null) {
            key(nextMedia.uri) {
                val bgScale = 0.93f + (0.07f * dragProgress)
                val bgOffsetY = with(density) { (20.dp.toPx() * (1f - dragProgress)).toDp() }

                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 28.dp)
                        .offset(y = bgOffsetY)
                        .scale(bgScale),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 4.dp
                ) {
                    MediaCardContent(
                        media = nextMedia,
                        isTopCard = false
                    )
                }
            }
        }

        if (currentMedia != null) {
            key(currentMedia.uri) {
                val rotationZ = (offsetX.value / thresholdPx).coerceIn(-2.5f, 2.5f) * 4.5f

                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 28.dp)
                        .offset {
                            IntOffset(
                                x = offsetX.value.roundToInt(),
                                y = offsetY.value.roundToInt()
                            )
                        }
                        .graphicsLayer {
                            this.rotationZ = rotationZ
                        }
                        .pointerInput(currentMedia.uri) {
                            val velocityTracker = VelocityTracker()
                            detectDragGestures(
                                onDragStart = {
                                    if (!currentInteractionEnabled || isAnimatingOut) return@detectDragGestures
                                    hasTriggeredHaptic = false
                                    velocityTracker.resetTracking()
                                },
                                onDrag = { change, dragAmount ->
                                    if (!currentInteractionEnabled || isAnimatingOut) return@detectDragGestures
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    coroutineScope.launch {
                                        offsetX.snapTo(offsetX.value + dragAmount.x)
                                        offsetY.snapTo(offsetY.value + dragAmount.y * 0.35f)

                                        if (!hasTriggeredHaptic && abs(offsetX.value) >= thresholdPx) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            hasTriggeredHaptic = true
                                        } else if (hasTriggeredHaptic && abs(offsetX.value) < thresholdPx) {
                                            hasTriggeredHaptic = false
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (!currentInteractionEnabled || isAnimatingOut) return@detectDragGestures
                                    val currentX = offsetX.value
                                    val velocityX = velocityTracker.calculateVelocity().x

                                    val flingMinVelocity = 280f
                                    val flingMinDistance = 15f
                                    val isSwipeRight = currentX > 0 &&
                                        (currentX >= thresholdPx || (velocityX > flingMinVelocity && currentX > flingMinDistance))
                                    val isSwipeLeft = currentX < 0 &&
                                        (currentX <= -thresholdPx || (velocityX < -flingMinVelocity && currentX < -flingMinDistance))

                                    coroutineScope.launch {
                                        when {
                                            isSwipeRight -> {
                                                isAnimatingOut = true
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                offsetX.animateTo(
                                                    targetValue = screenWidthPx * 1.5f,
                                                    animationSpec = tween(150)
                                                )
                                                currentOnSwiped(SwipeDirection.RIGHT)
                                            }
                                            isSwipeLeft -> {
                                                isAnimatingOut = true
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                offsetX.animateTo(
                                                    targetValue = -screenWidthPx * 1.5f,
                                                    animationSpec = tween(150)
                                                )
                                                currentOnSwiped(SwipeDirection.LEFT)
                                            }
                                            else -> {
                                                launch {
                                                    offsetX.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                                launch {
                                                    offsetY.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    if (isAnimatingOut) return@detectDragGestures
                                    coroutineScope.launch {
                                        offsetX.animateTo(0f, spring())
                                        offsetY.animateTo(0f, spring())
                                    }
                                }
                            )
                        },
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 8.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MediaCardContent(
                            media = currentMedia,
                            isTopCard = true
                        )

                        val keepProgress = (offsetX.value / thresholdPx).coerceIn(0f, 1.25f)
                        val keepAlpha = keepProgress.coerceIn(0f, 1f)
                        if (keepAlpha > 0.05f) {
                            SwipeStampOverlay(
                                text = "SIMPAN",
                                icon = Icons.Rounded.CheckCircle,
                                color = KeepGreen,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(24.dp)
                                    .rotate(-14f)
                                    .graphicsLayer { alpha = keepAlpha },
                                isConfirmed = offsetX.value >= thresholdPx
                            )
                        }

                        val trashProgress = (-offsetX.value / thresholdPx).coerceIn(0f, 1.25f)
                        val trashAlpha = trashProgress.coerceIn(0f, 1f)
                        if (trashAlpha > 0.05f) {
                            SwipeStampOverlay(
                                text = "HAPUS",
                                icon = Icons.Rounded.Delete,
                                color = TrashRed,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(24.dp)
                                    .rotate(14f)
                                    .graphicsLayer { alpha = trashAlpha },
                                isConfirmed = -offsetX.value >= thresholdPx
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaCardContent(
    media: MediaItem,
    isTopCard: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBackdrop)
    ) {
        if (media.isVideo && isTopCard) {
            VideoPlayerView(
                videoUri = media.uri,
                isTopCard = true,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Batasi dimensi decode sesuai ukuran kartu (maks 2048px) agar foto 50-200 MP tidak memicu OOM
            val targetWidthPx = with(density) { maxWidth.roundToPx() }
                .coerceIn(512, MAX_FULL_PREVIEW_DIMENSION_PX)
            val targetHeightPx = with(density) { maxHeight.roundToPx() }
                .coerceIn(512, MAX_FULL_PREVIEW_DIMENSION_PX)

            val request = remember(media.uri, media.isVideo, targetWidthPx, targetHeightPx) {
                ImageRequest.Builder(context)
                    .data(media.uri)
                    .size(targetWidthPx, targetHeightPx)
                    .setParameter(MediaStoreThumbnailFetcher.PARAM_FULL_RESOLUTION, true)
                    .allowRgb565(false)
                    .apply {
                        if (media.isVideo) {
                            videoFrameMillis(500)
                        }
                    }
                    .crossfade(true)
                    .build()
            }

            AsyncImage(
                model = request,
                contentDescription = media.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SwipeStampOverlay(
    text: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    isConfirmed: Boolean = false
) {
    val scale = if (isConfirmed) 1.08f else 1f
    val borderWidth = if (isConfirmed) 3.5.dp else 2.5.dp
    val bgAlpha = if (isConfirmed) 0.35f else 0.18f

    Box(
        modifier = modifier
            .scale(scale)
            .border(width = borderWidth, color = color, shape = RoundedCornerShape(12.dp))
            .background(color.copy(alpha = bgAlpha), shape = RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                color = color,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = 1.sp
            )
        }
    }
}
