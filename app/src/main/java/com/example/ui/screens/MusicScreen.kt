package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.AlbumSummary
import com.example.data.db.ArtistSummary
import com.example.data.db.FolderSummary
import com.example.data.db.MediaItemEntity
import com.example.ui.ScanUiState
import com.example.ui.TrackSortOption
import com.example.ui.VeyraViewModel
import com.example.ui.components.EmptyLibraryState
import com.example.ui.components.MediaArtwork
import com.example.ui.components.ScanningBanner
import com.example.ui.components.SortDialog
import com.example.ui.components.TrackRow
import com.example.ui.components.VeyraTopBar
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.VeyraTheme

private enum class MusicTab(val label: String) {
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    FOLDERS("Folders"),
    FAVORITES("Favorites")
}

private sealed class MusicDrillDown {
    data class Artist(val name: String) : MusicDrillDown()
    data class Album(val name: String) : MusicDrillDown()
    data class Folder(val name: String) : MusicDrillDown()
}

@Composable
fun MusicScreen(
    viewModel: VeyraViewModel,
    songs: List<MediaItemEntity>,
    artists: List<ArtistSummary>,
    albums: List<AlbumSummary>,
    folders: List<FolderSummary>,
    favorites: List<MediaItemEntity>,
    favoriteIds: Set<String>,
    currentMediaId: String?,
    isPlaying: Boolean,
    scanState: ScanUiState,
    onBack: () -> Unit,
    onScanAudio: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onPlayTrack: (MediaItemEntity, List<MediaItemEntity>, Int) -> Unit,
    onShufflePlay: (List<MediaItemEntity>) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onOpenTrackOptions: (MediaItemEntity) -> Unit
) {
    val colors = VeyraTheme.colors
    var activeTab by remember { mutableStateOf(MusicTab.SONGS) }
    var sortOption by remember { mutableStateOf(TrackSortOption.TITLE) }
    var sortAscending by remember { mutableStateOf(true) }
    var showSortDialog by remember { mutableStateOf(false) }
    var drillDown by remember { mutableStateOf<MusicDrillDown?>(null) }

    val sortedSongs = remember(songs, sortOption, sortAscending) {
        val comparator: Comparator<MediaItemEntity> = when (sortOption) {
            TrackSortOption.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            TrackSortOption.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist }
            TrackSortOption.ALBUM -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            TrackSortOption.DURATION -> compareBy { it.duration }
            TrackSortOption.DATE_ADDED -> compareBy { it.dateAdded }
        }
        val list = songs.sortedWith(comparator)
        if (sortAscending) list else list.reversed()
    }

    if (showSortDialog) {
        SortDialog(
            current = sortOption,
            ascending = sortAscending,
            onSelect = { opt ->
                if (opt == sortOption) sortAscending = !sortAscending else {
                    sortOption = opt
                    sortAscending = opt != TrackSortOption.DATE_ADDED
                }
            },
            onDismiss = { showSortDialog = false }
        )
    }

    val activeDrill = drillDown
    val hasCustomBg = LocalHasCustomBackground.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hasCustomBg) Modifier else Modifier.background(colors.background))
    ) {
        VeyraTopBar(
            title = when (activeDrill) {
                is MusicDrillDown.Artist -> activeDrill.name
                is MusicDrillDown.Album -> activeDrill.name
                is MusicDrillDown.Folder -> activeDrill.name
                null -> "Music"
            },
            subtitle = if (activeDrill == null) "${songs.size} track(s)" else when (activeDrill) {
                is MusicDrillDown.Artist -> "Artist"
                is MusicDrillDown.Album -> "Album"
                is MusicDrillDown.Folder -> "Folder"
            },
            onBack = if (activeDrill != null) ({ drillDown = null }) else onBack,
            actions = {
                if (activeDrill == null && activeTab == MusicTab.SONGS) {
                    IconButton(onClick = { showSortDialog = true }) {
                        Icon(Icons.Rounded.Sort, contentDescription = "Sort tracks", tint = colors.textPrimary)
                    }
                }
                IconButton(onClick = onScanAudio, enabled = !scanState.isScanning) {
                    Icon(Icons.Rounded.Sync, contentDescription = "Scan music", tint = colors.accentLight)
                }
            }
        )

        if (scanState.isScanning) {
            ScanningBanner(scanState.statusMessage)
        }

        if (activeDrill != null) {
            val flow = remember(activeDrill) {
                when (activeDrill) {
                    is MusicDrillDown.Artist -> viewModel.observeAudioByArtist(activeDrill.name)
                    is MusicDrillDown.Album -> viewModel.observeAudioByAlbum(activeDrill.name)
                    is MusicDrillDown.Folder -> viewModel.observeMediaByFolder("audio", activeDrill.name)
                }
            }
            val drillTracks by flow.collectAsState(initial = emptyList())
            PlayShuffleHeader(
                count = drillTracks.size,
                onPlayAll = { if (drillTracks.isNotEmpty()) onPlayTrack(drillTracks.first(), drillTracks, 0) },
                onShuffle = { if (drillTracks.isNotEmpty()) onShufflePlay(drillTracks) }
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                itemsIndexed(drillTracks, key = { _, t -> t.id }) { idx, track ->
                    TrackRow(
                        track = track,
                        isActive = track.id == currentMediaId,
                        isPlaying = isPlaying,
                        isFavorite = track.id in favoriteIds,
                        onClick = { onPlayTrack(track, drillTracks, idx) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onMoreClick = { onOpenTrackOptions(track) }
                    )
                }
            }
            return@Column
        }

        // Category Tabs
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MusicTab.entries) { tab ->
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
            MusicTab.SONGS -> {
                if (sortedSongs.isEmpty()) {
                    EmptyLibraryState(
                        icon = Icons.Rounded.MusicNote,
                        title = "No songs found",
                        subtitle = "Scan your device or import audio files to start listening offline.",
                        isScanning = scanState.isScanning,
                        onScanDevice = onScanAudio,
                        onPickFiles = onPickFiles,
                        onPickFolder = onPickFolder
                    )
                } else {
                    PlayShuffleHeader(
                        count = sortedSongs.size,
                        onPlayAll = { onPlayTrack(sortedSongs.first(), sortedSongs, 0) },
                        onShuffle = { onShufflePlay(sortedSongs) }
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        itemsIndexed(sortedSongs, key = { _, t -> t.id }) { idx, track ->
                            TrackRow(
                                track = track,
                                isActive = track.id == currentMediaId,
                                isPlaying = isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayTrack(track, sortedSongs, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onMoreClick = { onOpenTrackOptions(track) }
                            )
                        }
                    }
                }
            }

            MusicTab.ARTISTS -> {
                if (artists.isEmpty()) {
                    EmptyLibraryState(Icons.Rounded.Person, "No artists yet", "Scan your audio library to group by artist.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(artists, key = { it.name }) { artist ->
                            GroupRowCard(
                                title = artist.name,
                                subtitle = "${artist.trackCount} track(s) • ${artist.albumCount} album(s)",
                                icon = Icons.Rounded.Person,
                                artworkUri = artist.artworkUri,
                                onClick = { drillDown = MusicDrillDown.Artist(artist.name) }
                            )
                        }
                    }
                }
            }

            MusicTab.ALBUMS -> {
                if (albums.isEmpty()) {
                    EmptyLibraryState(Icons.Rounded.Album, "No albums yet", "Scan your audio library to group by album.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(albums, key = { it.title }) { album ->
                            GroupRowCard(
                                title = album.title,
                                subtitle = "${album.artist} • ${album.trackCount} track(s)",
                                icon = Icons.Rounded.Album,
                                artworkUri = album.artworkUri,
                                onClick = { drillDown = MusicDrillDown.Album(album.title) }
                            )
                        }
                    }
                }
            }

            MusicTab.FOLDERS -> {
                if (folders.isEmpty()) {
                    EmptyLibraryState(Icons.Rounded.Folder, "No audio folders", "Scan your device or import a folder.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(folders, key = { it.name }) { folder ->
                            GroupRowCard(
                                title = folder.name,
                                subtitle = "${folder.mediaCount} track(s)",
                                icon = Icons.Rounded.Folder,
                                artworkUri = null,
                                onClick = { drillDown = MusicDrillDown.Folder(folder.name) }
                            )
                        }
                    }
                }
            }

            MusicTab.FAVORITES -> {
                if (favorites.isEmpty()) {
                    EmptyLibraryState(
                        icon = Icons.Rounded.Favorite,
                        title = "No favorite songs",
                        subtitle = "Tap the heart icon on any song to save it here."
                    )
                } else {
                    PlayShuffleHeader(
                        count = favorites.size,
                        onPlayAll = { onPlayTrack(favorites.first(), favorites, 0) },
                        onShuffle = { onShufflePlay(favorites) }
                    )
                    LazyColumn(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        itemsIndexed(favorites, key = { _, t -> t.id }) { idx, track ->
                            TrackRow(
                                track = track,
                                isActive = track.id == currentMediaId,
                                isPlaying = isPlaying,
                                isFavorite = true,
                                onClick = { onPlayTrack(track, favorites, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onMoreClick = { onOpenTrackOptions(track) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayShuffleHeader(
    count: Int,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit
) {
    val colors = VeyraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onPlayAll,
            enabled = count > 0,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("music_play_all_btn")
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Play All")
        }
        OutlinedButton(
            onClick = onShuffle,
            enabled = count > 0,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("music_shuffle_all_btn")
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = colors.accentLight, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Shuffle", color = colors.textPrimary)
        }
    }
}

@Composable
private fun GroupRowCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    artworkUri: String?,
    onClick: () -> Unit
) {
    val colors = VeyraTheme.colors
    Surface(
        onClick = onClick,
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
            if (!artworkUri.isNullOrBlank()) {
                MediaArtwork(artworkUri = artworkUri, isVideo = false, modifier = Modifier.size(46.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.accentSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = colors.accentLight, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textMuted)
        }
    }
}
