package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.FolderSummary
import com.example.data.db.MediaItemEntity
import com.example.data.db.PlaybackStateEntity
import com.example.ui.ScanUiState
import com.example.ui.VeyraViewModel
import com.example.ui.components.EmptyLibraryState
import com.example.ui.components.ScanningBanner
import com.example.ui.components.VeyraTopBar
import com.example.ui.components.VideoCard
import com.example.ui.components.VideoSortDialog
import com.example.ui.components.VideoSortOption
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.VeyraTheme

private enum class VideosTab(val label: String) {
    ALL("All Videos"),
    FOLDERS("Folders"),
    FAVORITES("Favorites"),
    RECENT("Recently Played")
}

private fun sortVideos(
    items: List<MediaItemEntity>,
    sortOption: VideoSortOption,
    ascending: Boolean
): List<MediaItemEntity> {
    val comparator: Comparator<MediaItemEntity> = when (sortOption) {
        VideoSortOption.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        VideoSortOption.DURATION -> compareBy { it.duration }
        VideoSortOption.DATE_ADDED -> compareBy { it.dateAdded }
        VideoSortOption.FOLDER -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.folder }
        VideoSortOption.SIZE -> compareBy { it.size }
    }
    val sorted = items.sortedWith(comparator)
    return if (ascending) sorted else sorted.reversed()
}

@Composable
fun VideosScreen(
    viewModel: VeyraViewModel,
    videos: List<MediaItemEntity>,
    folders: List<FolderSummary>,
    favorites: List<MediaItemEntity>,
    recentlyPlayed: List<MediaItemEntity>,
    favoriteIds: Set<String>,
    playbackStates: Map<String, PlaybackStateEntity>,
    scanState: ScanUiState,
    onBack: () -> Unit,
    onScanVideos: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onPlayVideo: (MediaItemEntity, List<MediaItemEntity>) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onOpenVideoOptions: (MediaItemEntity) -> Unit
) {
    val colors = VeyraTheme.colors
    var activeTab by remember { mutableStateOf(VideosTab.ALL) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(VideoSortOption.DATE_ADDED) }
    var sortAscending by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }

    if (showSortDialog) {
        VideoSortDialog(
            current = sortOption,
            ascending = sortAscending,
            onSelect = { opt ->
                if (opt == sortOption) {
                    sortAscending = !sortAscending
                } else {
                    sortOption = opt
                    sortAscending = when (opt) {
                        VideoSortOption.DATE_ADDED, VideoSortOption.DURATION, VideoSortOption.SIZE -> false
                        else -> true
                    }
                }
            },
            onDismiss = { showSortDialog = false }
        )
    }

    val sortedVideos = remember(videos, sortOption, sortAscending) {
        sortVideos(videos, sortOption, sortAscending)
    }
    val sortedFavorites = remember(favorites, sortOption, sortAscending) {
        sortVideos(favorites, sortOption, sortAscending)
    }
    val sortedRecent = remember(recentlyPlayed, sortOption, sortAscending) {
        sortVideos(recentlyPlayed, sortOption, sortAscending)
    }

    val hasCustomBg = LocalHasCustomBackground.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hasCustomBg) Modifier else Modifier.background(colors.background))
    ) {
        VeyraTopBar(
            title = selectedFolder ?: "Videos",
            subtitle = if (selectedFolder != null) "Folder" else "${videos.size} video(s)",
            onBack = if (selectedFolder != null) ({ selectedFolder = null }) else onBack,
            actions = {
                if (selectedFolder != null || activeTab != VideosTab.FOLDERS) {
                    IconButton(
                        onClick = { showSortDialog = true },
                        modifier = Modifier.testTag("videos_sort_button")
                    ) {
                        Icon(Icons.Rounded.Sort, contentDescription = "Sort videos", tint = colors.textPrimary)
                    }
                }
                IconButton(onClick = onScanVideos, enabled = !scanState.isScanning) {
                    Icon(Icons.Rounded.Sync, contentDescription = "Scan videos", tint = colors.accentLight)
                }
            }
        )

        if (scanState.isScanning) {
            ScanningBanner(scanState.statusMessage)
        }

        val folderName = selectedFolder
        if (folderName != null) {
            val rawFolderVideos by remember(folderName) {
                viewModel.observeMediaByFolder("video", folderName)
            }.collectAsState(initial = emptyList())
            val folderVideos = remember(rawFolderVideos, sortOption, sortAscending) {
                sortVideos(rawFolderVideos, sortOption, sortAscending)
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(folderVideos, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        resumePositionMs = playbackStates[video.id]?.position ?: 0L,
                        isFavorite = video.id in favoriteIds,
                        onClick = { onPlayVideo(video, folderVideos) },
                        onToggleFavorite = { onToggleFavorite(video) },
                        onMoreClick = { onOpenVideoOptions(video) }
                    )
                }
            }
            return@Column
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(VideosTab.entries) { tab ->
                val selected = tab == activeTab
                FilterChip(
                    selected = selected,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accentSubtle,
                        selectedLabelColor = colors.accentLight,
                        labelColor = colors.textSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = colors.border,
                        selectedBorderColor = colors.accent.copy(alpha = 0.5f)
                    )
                )
            }
        }

        when (activeTab) {
            VideosTab.ALL -> {
                if (sortedVideos.isEmpty()) {
                    EmptyLibraryState(
                        icon = Icons.Rounded.VideoLibrary,
                        title = "No videos found",
                        subtitle = "Scan your device or import video files to play offline with resume support.",
                        isScanning = scanState.isScanning,
                        onScanDevice = onScanVideos,
                        onPickFiles = onPickFiles,
                        onPickFolder = onPickFolder
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(sortedVideos, key = { it.id }) { video ->
                            VideoCard(
                                video = video,
                                resumePositionMs = playbackStates[video.id]?.position ?: 0L,
                                isFavorite = video.id in favoriteIds,
                                onClick = { onPlayVideo(video, sortedVideos) },
                                onToggleFavorite = { onToggleFavorite(video) },
                                onMoreClick = { onOpenVideoOptions(video) }
                            )
                        }
                    }
                }
            }

            VideosTab.FOLDERS -> {
                if (folders.isEmpty()) {
                    EmptyLibraryState(Icons.Rounded.Folder, "No video folders", "Scan your device or pick a video folder.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(folders, key = { it.name }) { folder ->
                            Surface(
                                onClick = { selectedFolder = folder.name },
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.accentSubtle),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.accentLight)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            folder.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${folder.mediaCount} video(s)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            VideosTab.FAVORITES -> {
                if (sortedFavorites.isEmpty()) {
                    EmptyLibraryState(Icons.Rounded.Favorite, "No favorite videos", "Tap the heart icon on any video to save it here.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(sortedFavorites, key = { it.id }) { video ->
                            VideoCard(
                                video = video,
                                resumePositionMs = playbackStates[video.id]?.position ?: 0L,
                                isFavorite = true,
                                onClick = { onPlayVideo(video, sortedFavorites) },
                                onToggleFavorite = { onToggleFavorite(video) },
                                onMoreClick = { onOpenVideoOptions(video) }
                            )
                        }
                    }
                }
            }

            VideosTab.RECENT -> {
                if (sortedRecent.isEmpty()) {
                    EmptyLibraryState(Icons.Rounded.History, "No watch history yet", "Videos you watch will appear here for quick resume.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(sortedRecent, key = { it.id }) { video ->
                            VideoCard(
                                video = video,
                                resumePositionMs = playbackStates[video.id]?.position ?: 0L,
                                isFavorite = video.id in favoriteIds,
                                onClick = { onPlayVideo(video, sortedRecent) },
                                onToggleFavorite = { onToggleFavorite(video) },
                                onMoreClick = { onOpenVideoOptions(video) }
                            )
                        }
                    }
                }
            }
        }
    }
}
