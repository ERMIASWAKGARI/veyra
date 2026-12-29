package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.MediaItemEntity
import com.example.data.db.VideoWithResume
import com.example.ui.ScanUiState
import com.example.ui.components.EmptyLibraryState
import com.example.ui.components.MediaArtwork
import com.example.ui.components.ScanningBanner
import com.example.ui.components.VeyraWordmark
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.VeyraTheme
import com.example.util.FormatUtils

@Composable
fun HomeScreen(
    continueWatching: List<VideoWithResume>,
    allVideos: List<MediaItemEntity>,
    recentlyPlayedAudio: List<MediaItemEntity>,
    recentAudio: List<MediaItemEntity>,
    scanState: ScanUiState,
    onScanDevice: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayAudio: (MediaItemEntity, List<MediaItemEntity>, Int) -> Unit,
    onPlayVideoById: (String) -> Unit,
    onPlayVideo: (MediaItemEntity) -> Unit
) {
    val colors = VeyraTheme.colors
    val tracksToDisplay = recentlyPlayedAudio.ifEmpty { recentAudio }
    val musicSectionTitle = if (recentlyPlayedAudio.isNotEmpty()) "Recently Played" else "Recently Added"
    val isLibraryEmpty = allVideos.isEmpty() && recentAudio.isEmpty() && recentlyPlayedAudio.isEmpty()

    val hasCustomBg = LocalHasCustomBackground.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hasCustomBg) Modifier else Modifier.background(colors.background))
    ) {
        // Brand Header (mirrors app/index.jsx)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.veyra_logo),
                    contentDescription = "Veyra logo",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                VeyraWordmark(fontSize = 23.sp)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = onScanDevice,
                    enabled = !scanState.isScanning,
                    shape = RoundedCornerShape(20.dp),
                    color = colors.accentSubtle,
                    modifier = Modifier.testTag("home_scan_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Scan media",
                            tint = colors.accentLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (scanState.isScanning) "Scanning" else "Scan",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accentLight
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = colors.textSecondary
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.borderSubtle)
        )

        if (scanState.isScanning) {
            ScanningBanner(scanState.statusMessage)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Quick Access Grid (Music, Videos, Playlists, Search)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickTile("Music", Icons.Rounded.MusicNote, onOpenMusic, Modifier.weight(1f), "quick_tile_music")
                    QuickTile("Videos", Icons.Rounded.VideoLibrary, onOpenVideos, Modifier.weight(1f), "quick_tile_videos")
                    QuickTile("Playlists", Icons.AutoMirrored.Rounded.QueueMusic, onOpenPlaylists, Modifier.weight(1f), "quick_tile_playlists")
                    QuickTile("Search", Icons.Rounded.Search, onOpenSearch, Modifier.weight(1f), "quick_tile_search")
                }
            }

            if (isLibraryEmpty) {
                item {
                    EmptyLibraryState(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "Your library is empty",
                        subtitle = "Scan your device for offline audio and video files, or pick files and folders directly.",
                        tip = "Tip: If Android blocks a folder (e.g. Downloads) for privacy, use Pick Files to select audio or video files directly.",
                        isScanning = scanState.isScanning,
                        onScanDevice = onScanDevice,
                        onPickFiles = onPickFiles,
                        onPickFolder = onPickFolder
                    )
                }
            } else {
                // Continue Watching / Videos Horizontal Rail
                if (continueWatching.isNotEmpty() || allVideos.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = if (continueWatching.isNotEmpty()) "Continue Watching" else "Videos",
                            onSeeAll = onOpenVideos
                        )
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (continueWatching.isNotEmpty()) {
                                items(continueWatching, key = { it.id }) { item ->
                                    ContinueWatchingCard(
                                        title = item.title,
                                        artworkUri = item.artworkUri,
                                        positionMs = item.resumePosition,
                                        durationMs = item.duration,
                                        onClick = { onPlayVideoById(item.id) }
                                    )
                                }
                            } else {
                                items(allVideos.take(10), key = { it.id }) { video ->
                                    ContinueWatchingCard(
                                        title = video.title,
                                        artworkUri = video.artworkUri,
                                        positionMs = 0L,
                                        durationMs = video.duration,
                                        onClick = { onPlayVideo(video) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Music Tracks Section
                if (tracksToDisplay.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(22.dp))
                        SectionHeader(
                            title = musicSectionTitle,
                            onSeeAll = onOpenMusic
                        )
                    }
                    itemsIndexed(tracksToDisplay.take(12), key = { _, t -> t.id }) { idx, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayAudio(track, tracksToDisplay, idx) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MediaArtwork(
                                artworkUri = track.artworkUri,
                                isVideo = false,
                                modifier = Modifier.size(46.dp),
                                cornerRadius = 8
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play ${track.title}",
                                    tint = colors.accentLight,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 74.dp, end = 16.dp)
                                .height(1.dp)
                                .background(colors.borderSubtle)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val colors = VeyraTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.accentSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colors.accentLight,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, onSeeAll: () -> Unit) {
    val colors = VeyraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSeeAll)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "See all $title",
            tint = colors.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    title: String,
    artworkUri: String?,
    positionMs: Long,
    durationMs: Long,
    onClick: () -> Unit
) {
    val colors = VeyraTheme.colors
    val progress = if (durationMs > 0L && positionMs > 1000L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        onClick = onClick,
        modifier = Modifier.width(204.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .background(colors.surfaceHighlight)
            ) {
                MediaArtwork(
                    artworkUri = artworkUri,
                    isVideo = true,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0
                )
                if (durationMs > 0L || positionMs > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (positionMs > 1000L && durationMs > 0L) {
                                "${FormatUtils.formatTime(positionMs)} / ${FormatUtils.formatTime(durationMs)}"
                            } else {
                                FormatUtils.formatTime(durationMs)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White
                        )
                    }
                }
                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (positionMs > 1000L) "Resume playback" else "Play video",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}
