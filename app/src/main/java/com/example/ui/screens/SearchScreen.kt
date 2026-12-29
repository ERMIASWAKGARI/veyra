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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.MediaItemEntity
import com.example.data.db.PlaybackStateEntity
import com.example.data.repository.SearchResults
import com.example.ui.components.TrackRow
import com.example.ui.components.VideoCard
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.VeyraTheme

@Composable
fun SearchScreen(
    query: String,
    results: SearchResults,
    isSearching: Boolean,
    currentMediaId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    playbackStates: Map<String, PlaybackStateEntity>,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onPlayAudio: (MediaItemEntity, List<MediaItemEntity>, Int) -> Unit,
    onPlayVideo: (MediaItemEntity, List<MediaItemEntity>) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onOpenOptions: (MediaItemEntity) -> Unit
) {
    val colors = VeyraTheme.colors
    val hasCustomBg = LocalHasCustomBackground.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hasCustomBg) Modifier else Modifier.background(colors.background))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search songs, videos, artists, albums...", color = colors.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textMuted) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = colors.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceElevated,
                    unfocusedContainerColor = colors.surfaceElevated,
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input")
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.borderSubtle)
        )

        if (query.isBlank()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Search your offline library", color = colors.textSecondary)
                }
            }
        } else if (results.isEmpty && !isSearching) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No results found for “$query”", color = colors.textMuted)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (results.songs.isNotEmpty()) {
                    item {
                        Text(
                            "SONGS (${results.songs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    itemsIndexed(results.songs, key = { _, s -> "song_${s.id}" }) { idx, track ->
                        TrackRow(
                            track = track,
                            isActive = track.id == currentMediaId,
                            isPlaying = isPlaying,
                            isFavorite = track.id in favoriteIds,
                            onClick = { onPlayAudio(track, results.songs, idx) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onMoreClick = { onOpenOptions(track) }
                        )
                    }
                }
                if (results.videos.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "VIDEOS (${results.videos.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(results.videos, key = { "vid_${it.id}" }) { video ->
                        VideoCard(
                            video = video,
                            resumePositionMs = playbackStates[video.id]?.position ?: 0L,
                            isFavorite = video.id in favoriteIds,
                            onClick = { onPlayVideo(video, results.videos) },
                            onToggleFavorite = { onToggleFavorite(video) },
                            onMoreClick = { onOpenOptions(video) }
                        )
                    }
                }
                if (results.artists.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "ARTISTS (${results.artists.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(results.artists, key = { "art_$it" }) { artist ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Person, null, tint = colors.accentLight)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(artist, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                if (results.albums.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "ALBUMS (${results.albums.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(results.albums, key = { "alb_$it" }) { album ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Album, null, tint = colors.accentLight)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(album, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}
