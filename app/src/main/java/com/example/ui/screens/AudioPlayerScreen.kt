package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.playback.PlaybackUiState
import com.example.playback.RepeatMode
import com.example.ui.components.MediaArtwork
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SpeedDialog
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.VeyraTheme
import com.example.util.FormatUtils

@Composable
fun AudioPlayerScreen(
    state: PlaybackUiState,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    onClearQueue: () -> Unit
) {
    val colors = VeyraTheme.colors
    val media = state.currentMedia
    var showRemaining by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var showQueue by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }

    if (showQueue) {
        QueueBottomSheet(
            queue = state.queue,
            currentIndex = state.currentIndex,
            onDismiss = { showQueue = false },
            onSelectIndex = { idx ->
                onSelectQueueIndex(idx)
                showQueue = false
            },
            onRemoveIndex = onRemoveQueueIndex,
            onClearQueue = onClearQueue
        )
    }
    if (showSpeed) {
        SpeedDialog(
            speeds = FormatUtils.AUDIO_SPEEDS,
            currentSpeed = state.speed,
            onSelect = onSetSpeed,
            onDismiss = { showSpeed = false }
        )
    }
    if (showSleepTimer) {
        SleepTimerDialog(
            active = state.sleepTimerActive,
            onSelectMinutes = onSetSleepTimer,
            onDismiss = { showSleepTimer = false }
        )
    }

    val durationMs = state.durationMs.coerceAtLeast(1L)
    val displayFraction = if (isScrubbing) {
        scrubFraction
    } else {
        (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
    val displayPositionMs = (displayFraction * durationMs).toLong()

    val hasCustomBg = LocalHasCustomBackground.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (hasCustomBg) {
                        listOf(
                            colors.accent.copy(alpha = if (colors.isDark) 0.18f else 0.08f),
                            Color.Transparent,
                            colors.playerBackground.copy(alpha = 0.45f)
                        )
                    } else {
                        listOf(
                            colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.10f),
                            colors.playerBackground,
                            colors.playerBackground
                        )
                    }
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .testTag("audio_player_back")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize player",
                        tint = colors.textPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.textMuted
                    )
                    if (media?.album?.isNotBlank() == true && media.album != "Unknown Album") {
                        Text(
                            text = media.album,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { showQueue = true },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .testTag("audio_player_queue")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Open queue",
                        tint = colors.textPrimary
                    )
                }
            }

            // Artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                MediaArtwork(
                    artworkUri = media?.artworkUri,
                    isVideo = false,
                    cornerRadius = 20,
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .fillMaxWidth(0.86f)
                        .aspectRatio(1f)
                        .shadow(
                            elevation = if (colors.isDark) 24.dp else 14.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = colors.accent.copy(alpha = if (colors.isDark) 1f else 0.35f),
                            spotColor = colors.accent.copy(alpha = if (colors.isDark) 1f else 0.35f)
                        )
                )
            }

            // Metadata + Controls
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!state.error.isNullOrBlank()) {
                    Text(
                        text = state.error,
                        color = colors.error,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                // Title & Favorite
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = media?.title ?: "No Track Loaded",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = media?.artist ?: "Unknown Artist",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        enabled = media != null,
                        modifier = Modifier.testTag("audio_player_favorite")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) colors.accent else colors.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // SeekBar
                Slider(
                    value = displayFraction,
                    onValueChange = {
                        isScrubbing = true
                        scrubFraction = it
                    },
                    onValueChangeFinished = {
                        onSeekTo((scrubFraction * durationMs).toLong())
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_player_seekbar")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = FormatUtils.formatTime(displayPositionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = if (showRemaining) {
                            "-${FormatUtils.formatTime((state.durationMs - displayPositionMs).coerceAtLeast(0L))}"
                        } else {
                            FormatUtils.formatTime(state.durationMs)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.clickable { showRemaining = !showRemaining }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Primary Transport Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("audio_player_shuffle")) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Toggle shuffle",
                            tint = if (state.shuffleEnabled) colors.accent else colors.textMuted
                        )
                    }
                    IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp).testTag("audio_player_prev")) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = colors.accent,
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("audio_player_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isBuffering) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(52.dp).testTag("audio_player_next")) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("audio_player_repeat")) {
                        Icon(
                            imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Cycle repeat mode",
                            tint = if (state.repeatMode != RepeatMode.OFF) colors.accent else colors.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Utility Pills: -10s, Speed, Sleep Timer, +10s
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UtilityPill(
                        icon = Icons.Rounded.Replay10,
                        label = "10s",
                        active = false,
                        onClick = { onSeekBy(-FormatUtils.SKIP_INTERVAL_MS) }
                    )
                    UtilityPill(
                        icon = Icons.Rounded.Speed,
                        label = FormatUtils.formatSpeed(state.speed),
                        active = kotlin.math.abs(state.speed - 1.0f) > 0.01f,
                        onClick = { showSpeed = true }
                    )
                    UtilityPill(
                        icon = Icons.Rounded.Bedtime,
                        label = if (state.sleepTimerActive) "On" else "Timer",
                        active = state.sleepTimerActive,
                        onClick = { showSleepTimer = true }
                    )
                    UtilityPill(
                        icon = Icons.Rounded.Forward10,
                        label = "10s",
                        active = false,
                        onClick = { onSeekBy(FormatUtils.SKIP_INTERVAL_MS) }
                    )
                }
            }
        }
    }
}

@Composable
private fun UtilityPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = VeyraTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) colors.accentSubtle else colors.surfaceElevated,
        border = BorderStroke(1.dp, if (active) colors.accent.copy(alpha = 0.4f) else colors.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) colors.accent else colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) colors.accent else colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
