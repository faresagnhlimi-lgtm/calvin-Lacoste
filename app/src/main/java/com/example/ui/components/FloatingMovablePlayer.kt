package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlaybackUiState
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.OrchidMagenta
import com.example.ui.theme.VioletBright
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * In-app movable & controllable floating mini player (zero overlay permissions required).
 * Users can drag it freely anywhere on screen, snap it to either edge on release,
 * tap to collapse/expand controls, skip tracks, toggle play/pause, expand full player, or close.
 */
@Composable
fun FloatingMovablePlayer(
    state: PlaybackUiState,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onExpandFullPlayer: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack ?: return
    var expanded by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { 12.dp.toPx() }
        val expandedWidthPx = with(density) { 300.dp.toPx().coerceAtMost(containerW - marginPx * 2) }
        val expandedHeightPx = with(density) { 116.dp.toPx() }
        val compactSizePx = with(density) { 68.dp.toPx() }

        val activeW = if (expanded) expandedWidthPx else compactSizePx
        val activeH = if (expanded) expandedHeightPx else compactSizePx

        val defaultX = (containerW - activeW - marginPx).coerceAtLeast(marginPx)
        val defaultY = (containerH * 0.62f).coerceIn(marginPx, (containerH - activeH - marginPx).coerceAtLeast(marginPx))

        val offsetAnim = remember {
            Animatable(Offset(defaultX, defaultY), Offset.VectorConverter)
        }

        val clampX: (Float) -> Float = { x ->
            val maxX = (containerW - activeW - marginPx).coerceAtLeast(marginPx)
            x.coerceIn(marginPx, maxX)
        }
        val clampY: (Float) -> Float = { y ->
            val topSafe = with(density) { 56.dp.toPx() }
            val bottomSafe = with(density) { 108.dp.toPx() }
            val maxY = (containerH - activeH - bottomSafe).coerceAtLeast(topSafe)
            y.coerceIn(topSafe, maxY)
        }

        val currentOffset = Offset(
            x = clampX(offsetAnim.value.x),
            y = clampY(offsetAnim.value.y)
        )

        Box(
            modifier = Modifier
                .absoluteOffset {
                    IntOffset(
                        x = currentOffset.x.roundToInt(),
                        y = currentOffset.y.roundToInt()
                    )
                }
                .pointerInput(expanded, containerW, containerH) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                offsetAnim.snapTo(
                                    Offset(
                                        x = clampX(offsetAnim.value.x + dragAmount.x),
                                        y = clampY(offsetAnim.value.y + dragAmount.y)
                                    )
                                )
                            }
                        },
                        onDragEnd = {
                            val centerX = offsetAnim.value.x + activeW / 2f
                            val snapTargetX = if (centerX < containerW / 2f) {
                                marginPx
                            } else {
                                (containerW - activeW - marginPx).coerceAtLeast(marginPx)
                            }
                            scope.launch {
                                offsetAnim.animateTo(
                                    targetValue = Offset(snapTargetX, clampY(offsetAnim.value.y)),
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    )
                }
                .testTag("floating_movable_player")
        ) {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "floating_player_mode"
            ) { isExpanded ->
                if (!isExpanded) {
                    // Compact draggable circular bubble
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .shadow(18.dp, CircleShape, spotColor = VioletBright.copy(alpha = 0.7f))
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta)))
                            .clickable { expanded = true }
                            .padding(3.dp)
                            .testTag("floating_player_bubble"),
                        contentAlignment = Alignment.Center
                    ) {
                        AlbumArtwork(
                            artworkUri = track.artworkUriString,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (state.isPlaying) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center
                            ) {
                                AudioWaveIndicator(isPlaying = true, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                } else {
                    // Expanded draggable floating control card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
                        border = BorderStroke(
                            1.2.dp,
                            Brush.horizontalGradient(
                                listOf(
                                    VioletBright.copy(alpha = 0.75f),
                                    OrchidMagenta.copy(alpha = 0.55f)
                                )
                            )
                        ),
                        shadowElevation = 20.dp,
                        modifier = Modifier.width(300.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            // Top row: drag handle + artwork + title + expand + close
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { expanded = false }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = stringResource(R.string.cd_floating_player),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                AlbumArtwork(
                                    artworkUri = track.artworkUriString,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = onExpandFullPlayer,
                                    modifier = Modifier.testTag("floating_expand_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInFull,
                                        contentDescription = stringResource(R.string.cd_expand_player),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier.testTag("floating_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_close_floating),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Bottom row: progress bar + Previous / Play-Pause / Next
                            val progress = if (state.durationMs > 0L) {
                                (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress)
                                        .height(3.dp)
                                        .background(Brush.horizontalGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta)))
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                IconButton(
                                    onClick = onSkipPrevious,
                                    modifier = Modifier.testTag("floating_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = stringResource(R.string.cd_previous),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta)))
                                        .clickable(onClick = onTogglePlayPause)
                                        .testTag("floating_play_pause_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onSkipNext,
                                    modifier = Modifier.testTag("floating_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.cd_next),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
