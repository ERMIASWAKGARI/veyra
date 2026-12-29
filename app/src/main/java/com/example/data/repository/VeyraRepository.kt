package com.example.data.repository

import com.example.data.db.AlbumSummary
import com.example.data.db.ArtistSummary
import com.example.data.db.FavoriteEntity
import com.example.data.db.FolderSummary
import com.example.data.db.MediaItemEntity
import com.example.data.db.PlayHistoryEntity
import com.example.data.db.PlaybackStateEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistItemEntity
import com.example.data.db.PlaylistSummary
import com.example.data.db.VeyraDao
import com.example.data.db.VideoWithResume
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserSettings
import com.example.ui.theme.ThemePreference
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class SearchResults(
    val songs: List<MediaItemEntity> = emptyList(),
    val videos: List<MediaItemEntity> = emptyList(),
    val artists: List<String> = emptyList(),
    val albums: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && videos.isEmpty() && artists.isEmpty() && albums.isEmpty()
}

class VeyraRepository(
    private val dao: VeyraDao,
    private val settingsStore: SettingsDataStore
) {
    val settings: Flow<UserSettings> = settingsStore.settings
    val totalMediaCount: Flow<Int> = dao.observeTotalMediaCount()
    val favoriteIds: Flow<Set<String>> = dao.observeFavoriteIds().map { it.toSet() }
    val playbackStatesMap: Flow<Map<String, PlaybackStateEntity>> =
        dao.observeAllPlaybackStates().map { list -> list.associateBy { it.mediaId } }

    fun observeAudioTracks(): Flow<List<MediaItemEntity>> = dao.observeMediaByType("audio")
    fun observeVideos(): Flow<List<MediaItemEntity>> = dao.observeMediaByType("video")
    fun observeRecentAudio(limit: Int = 20): Flow<List<MediaItemEntity>> = dao.observeRecentAudio(limit)
    fun observeRecentVideos(limit: Int = 20): Flow<List<MediaItemEntity>> = dao.observeRecentVideos(limit)
    fun observeRecentlyPlayed(type: String, limit: Int = 20): Flow<List<MediaItemEntity>> =
        dao.observeRecentlyPlayed(type, limit)
    fun observeContinueWatching(limit: Int = 10): Flow<List<VideoWithResume>> =
        dao.observeContinueWatching(limit)

    fun observeArtistsSummary(): Flow<List<ArtistSummary>> = dao.observeArtistsSummary()
    fun observeAlbumsSummary(): Flow<List<AlbumSummary>> = dao.observeAlbumsSummary()
    fun observeFoldersSummary(type: String): Flow<List<FolderSummary>> = dao.observeFoldersSummary(type)

    fun observeAudioByArtist(artist: String): Flow<List<MediaItemEntity>> = dao.observeAudioByArtist(artist)
    fun observeAudioByAlbum(album: String): Flow<List<MediaItemEntity>> = dao.observeAudioByAlbum(album)
    fun observeMediaByFolder(type: String, folder: String): Flow<List<MediaItemEntity>> =
        dao.observeMediaByFolder(type, folder)

    fun observeFavoriteAudio(): Flow<List<MediaItemEntity>> = dao.observeFavoriteMedia("audio")
    fun observeFavoriteVideos(): Flow<List<MediaItemEntity>> = dao.observeFavoriteMedia("video")

    fun observePlaylists(): Flow<List<PlaylistSummary>> = dao.observePlaylists()
    fun observePlaylistById(id: String): Flow<PlaylistEntity?> = dao.observePlaylistById(id)
    fun observePlaylistItems(playlistId: String): Flow<List<MediaItemEntity>> = dao.observePlaylistItems(playlistId)

    suspend fun getMediaById(id: String): MediaItemEntity? = dao.getMediaById(id)
    suspend fun getMediaByUri(uri: String): MediaItemEntity? = dao.getMediaByUri(uri)
    suspend fun getLastPlayedMedia(): MediaItemEntity? = dao.getLastPlayedMedia()
    suspend fun getPlaybackState(mediaId: String): PlaybackStateEntity? = dao.getPlaybackState(mediaId)
    suspend fun isFavorite(mediaId: String): Boolean = dao.isFavorite(mediaId)

    suspend fun upsertMediaItems(items: List<MediaItemEntity>) {
        if (items.isNotEmpty()) dao.upsertMediaItems(items)
    }

    suspend fun upsertMediaItem(item: MediaItemEntity) {
        dao.upsertMediaItem(item)
    }

    suspend fun updateMediaDuration(mediaId: String, durationMs: Long) {
        if (durationMs > 0L) dao.updateMediaDuration(mediaId, durationMs)
    }

    suspend fun toggleFavorite(mediaId: String, type: String): Boolean {
        val currentlyFav = dao.isFavorite(mediaId)
        if (currentlyFav) {
            dao.deleteFavorite(mediaId)
            return false
        } else {
            dao.insertFavorite(FavoriteEntity(mediaId = mediaId, type = type))
            return true
        }
    }

    suspend fun createPlaylist(name: String): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.insertPlaylist(PlaylistEntity(id = id, name = name.trim(), createdAt = now, updatedAt = now))
        return id
    }

    suspend fun renamePlaylist(id: String, name: String) {
        dao.renamePlaylist(id, name.trim())
    }

    suspend fun deletePlaylist(id: String) {
        dao.deletePlaylist(id)
    }

    suspend fun addItemToPlaylist(playlistId: String, mediaId: String): Boolean {
        if (dao.isItemInPlaylist(playlistId, mediaId)) return false
        val nextOrder = dao.getMaxSortOrder(playlistId) + 1
        dao.insertPlaylistItem(
            PlaylistItemEntity(
                id = UUID.randomUUID().toString(),
                playlistId = playlistId,
                mediaId = mediaId,
                sortOrder = nextOrder
            )
        )
        dao.touchPlaylist(playlistId)
        return true
    }

    suspend fun removeItemFromPlaylist(playlistId: String, mediaId: String) {
        dao.removeItemFromPlaylist(playlistId, mediaId)
        dao.touchPlaylist(playlistId)
    }

    suspend fun recordPlayHistory(mediaId: String, positionMs: Long, durationMs: Long) {
        val pct = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        dao.insertPlayHistory(
            PlayHistoryEntity(
                id = mediaId,
                mediaId = mediaId,
                playedAt = System.currentTimeMillis(),
                position = positionMs,
                completionPercentage = pct
            )
        )
    }

    suspend fun savePlaybackState(
        mediaId: String,
        positionMs: Long,
        durationMs: Long,
        speed: Float,
        isVideo: Boolean
    ) {
        val completed = durationMs > 0L && (positionMs.toFloat() / durationMs.toFloat()) >= FormatUtils.COMPLETION_THRESHOLD_RATIO
        val storedPos = if (completed) 0L else positionMs.coerceAtLeast(0L)
        dao.savePlaybackState(
            PlaybackStateEntity(
                mediaId = mediaId,
                position = storedPos,
                duration = durationMs.coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis(),
                speed = speed,
                isVideo = isVideo
            )
        )
    }

    suspend fun search(rawQuery: String): SearchResults {
        val q = rawQuery.trim()
        if (q.isEmpty()) return SearchResults()
        val songs = dao.searchMediaByType("audio", q)
        val videos = dao.searchMediaByType("video", q)
        val artists = songs.map { it.artist }.filter { it.contains(q, ignoreCase = true) }.distinct().sorted()
        val albums = songs.map { it.album }.filter { it.contains(q, ignoreCase = true) }.distinct().sorted()
        return SearchResults(songs = songs, videos = videos, artists = artists, albums = albums)
    }

    suspend fun clearLibraryCache() = dao.clearLibraryCache()

    suspend fun setThemePreference(preference: ThemePreference) = settingsStore.setThemePreference(preference)
    suspend fun setFontPreference(preference: com.example.ui.theme.AppFontPreference) = settingsStore.setFontPreference(preference)
    suspend fun setAutoplayNext(enabled: Boolean) = settingsStore.setAutoplayNext(enabled)
    suspend fun setResumePlayback(enabled: Boolean) = settingsStore.setResumePlayback(enabled)
    suspend fun setBackgroundImageFromUri(uri: android.net.Uri): Boolean = settingsStore.setBackgroundImageFromUri(uri)
    suspend fun clearBackgroundImage() = settingsStore.clearBackgroundImage()
    suspend fun setBackgroundOpacity(opacity: Float) = settingsStore.setBackgroundOpacity(opacity)
}
