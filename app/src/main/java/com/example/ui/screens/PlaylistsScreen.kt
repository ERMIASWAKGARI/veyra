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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.db.MediaItemEntity
import com.example.data.db.PlaylistSummary
import com.example.ui.VeyraViewModel
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.EmptyLibraryState
import com.example.ui.components.TrackRow
import com.example.ui.components.VeyraTopBar
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.VeyraTheme

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    onBack: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit
) {
    val colors = VeyraTheme.colors
    var showCreate by remember { mutableStateOf(false) }
    var renamingTarget by remember { mutableStateOf<PlaylistSummary?>(null) }
    var deletingTarget by remember { mutableStateOf<PlaylistSummary?>(null) }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreate = false
            }
        )
    }
    renamingTarget?.let { target ->
        CreatePlaylistDialog(
            initialName = target.name,
            title = "Rename Playlist",
            confirmLabel = "Save",
            onDismiss = { renamingTarget = null },
            onConfirm = { newName ->
                onRenamePlaylist(target.id, newName)
                renamingTarget = null
            }
        )
    }
    deletingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingTarget = null },
            containerColor = colors.surfaceElevated,
            title = { Text("Delete Playlist", color = colors.textPrimary) },
            text = {
                Text(
                    "Are you sure you want to delete \"${target.name}\"? Your media files will NOT be deleted.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlaylist(target.id)
                    deletingTarget = null
                }) {
                    Text("Delete", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTarget = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    val hasCustomBg = LocalHasCustomBackground.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hasCustomBg) Modifier else Modifier.background(colors.background))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            VeyraTopBar(
                title = "Playlists",
                subtitle = "${playlists.size} playlist(s)",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showCreate = true },
                        modifier = Modifier.testTag("add_playlist_top_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create playlist", tint = colors.accentLight)
                    }
                }
            )
            if (playlists.isEmpty()) {
                EmptyLibraryState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = "No playlists yet",
                    subtitle = "Create a playlist to organize your favorite audio and video items."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        var menuExpanded by remember { mutableStateOf(false) }
                        Surface(
                            onClick = { onOpenPlaylist(pl.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.accentSubtle),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = null,
                                        tint = colors.accentLight
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        pl.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${pl.itemCount} item(s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuExpanded = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options", tint = colors.textMuted)
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false },
                                        containerColor = colors.surfaceElevated
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename", color = colors.textPrimary) },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = colors.textSecondary) },
                                            onClick = {
                                                menuExpanded = false
                                                renamingTarget = pl
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = colors.error) },
                                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = colors.error) },
                                            onClick = {
                                                menuExpanded = false
                                                deletingTarget = pl
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showCreate = true },
            containerColor = colors.accent,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("create_playlist_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create playlist")
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    viewModel: VeyraViewModel,
    currentMediaId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onBack: () -> Unit,
    onPlayMedia: (MediaItemEntity, List<MediaItemEntity>, Int) -> Unit,
    onShufflePlay: (List<MediaItemEntity>) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit
) {
    val colors = VeyraTheme.colors
    val playlist by remember(playlistId) { viewModel.observePlaylistById(playlistId) }.collectAsState(initial = null)
    val items by remember(playlistId) { viewModel.observePlaylistItems(playlistId) }.collectAsState(initial = emptyList())

    val hasCustomBg = LocalHasCustomBackground.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hasCustomBg) Modifier else Modifier.background(colors.background))
    ) {
        VeyraTopBar(
            title = playlist?.name ?: "Playlist",
            subtitle = "${items.size} item(s)",
            onBack = onBack
        )
        if (items.isEmpty()) {
            EmptyLibraryState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = "Playlist is empty",
                subtitle = "Open the options menu on any song or video to add it to this playlist."
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onPlayMedia(items.first(), items, 0) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play All")
                }
                OutlinedButton(
                    onClick = { onShufflePlay(items) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Shuffle, null, tint = colors.accentLight, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle", color = colors.textPrimary)
                }
            }
            LazyColumn(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                itemsIndexed(items, key = { _, m -> m.id }) { idx, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            TrackRow(
                                track = item,
                                isActive = item.id == currentMediaId,
                                isPlaying = isPlaying,
                                isFavorite = item.id in favoriteIds,
                                onClick = { onPlayMedia(item, items, idx) },
                                onToggleFavorite = { onToggleFavorite(item) }
                            )
                        }
                        IconButton(onClick = { viewModel.removeItemFromPlaylist(playlistId, item.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove from playlist",
                                tint = colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
