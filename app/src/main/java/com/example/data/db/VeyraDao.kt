package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VeyraDao {
    // --- Media Items ---
    @Query("SELECT * FROM media_items WHERE type = :type ORDER BY title COLLATE NOCASE ASC")
    fun observeMediaByType(type: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE type = 'audio' ORDER BY dateAdded DESC LIMIT :limit")
    fun observeRecentAudio(limit: Int = 20): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE type = 'video' ORDER BY dateAdded DESC LIMIT :limit")
    fun observeRecentVideos(limit: Int = 20): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: String): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE uri = :uri LIMIT 1")
    suspend fun getMediaByUri(uri: String): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE type = 'audio' AND artist = :artist ORDER BY album COLLATE NOCASE ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeAudioByArtist(artist: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE type = 'audio' AND album = :album ORDER BY discNumber ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeAudioByAlbum(album: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE type = :type AND folder = :folder ORDER BY title COLLATE NOCASE ASC")
    fun observeMediaByFolder(type: String, folder: String): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT artist AS name, COUNT(*) AS trackCount, COUNT(DISTINCT album) AS albumCount, MAX(artworkUri) AS artworkUri
        FROM media_items
        WHERE type = 'audio'
        GROUP BY artist
        ORDER BY artist COLLATE NOCASE ASC
        """
    )
    fun observeArtistsSummary(): Flow<List<ArtistSummary>>

    @Query(
        """
        SELECT album AS title, MAX(artist) AS artist, COUNT(*) AS trackCount, MAX(artworkUri) AS artworkUri
        FROM media_items
        WHERE type = 'audio'
        GROUP BY album
        ORDER BY album COLLATE NOCASE ASC
        """
    )
    fun observeAlbumsSummary(): Flow<List<AlbumSummary>>

    @Query(
        """
        SELECT folder AS name, COUNT(*) AS mediaCount, :type AS type
        FROM media_items
        WHERE type = :type
        GROUP BY folder
        ORDER BY folder COLLATE NOCASE ASC
        """
    )
    fun observeFoldersSummary(type: String): Flow<List<FolderSummary>>

    @Query(
        """
        SELECT * FROM media_items
        WHERE type = :type AND (
            title LIKE '%' || :query || '%' OR
            artist LIKE '%' || :query || '%' OR
            album LIKE '%' || :query || '%' OR
            folder LIKE '%' || :query || '%'
        )
        ORDER BY title COLLATE NOCASE ASC
        LIMIT 50
        """
    )
    suspend fun searchMediaByType(type: String, query: String): List<MediaItemEntity>

    @Query("SELECT uri FROM media_items")
    suspend fun getAllUris(): List<String>

    @Query("SELECT COUNT(*) FROM media_items")
    fun observeTotalMediaCount(): Flow<Int>

    @Upsert
    suspend fun upsertMediaItems(items: List<MediaItemEntity>)

    @Upsert
    suspend fun upsertMediaItem(item: MediaItemEntity)

    @Query("UPDATE media_items SET duration = :durationMs WHERE id = :mediaId")
    suspend fun updateMediaDuration(mediaId: String, durationMs: Long)

    @Query("DELETE FROM media_items")
    suspend fun deleteAllMedia()

    // --- Favorites ---
    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN favorites f ON f.mediaId = m.id
        WHERE m.type = :type
        ORDER BY f.addedAt DESC
        """
    )
    fun observeFavoriteMedia(type: String): Flow<List<MediaItemEntity>>

    @Query("SELECT mediaId FROM favorites")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaId = :mediaId)")
    suspend fun isFavorite(mediaId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaId = :mediaId")
    suspend fun deleteFavorite(mediaId: String)

    // --- Playlists ---
    @Query(
        """
        SELECT p.id, p.name, p.createdAt, p.updatedAt, COUNT(pi.id) AS itemCount
        FROM playlists p
        LEFT JOIN playlist_items pi ON pi.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.updatedAt DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummary>>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    fun observePlaylistById(id: String): Flow<PlaylistEntity?>

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN playlist_items pi ON pi.mediaId = m.id
        WHERE pi.playlistId = :playlistId
        ORDER BY pi.sortOrder ASC
        """
    )
    fun observePlaylistItems(playlistId: String): Flow<List<MediaItemEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId)")
    suspend fun isItemInPlaylist(playlistId: String, mediaId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renamePlaylist(id: String, name: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchPlaylist(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    suspend fun removeItemFromPlaylist(playlistId: String, mediaId: String)

    // --- Play History & Resume State ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayHistory(entry: PlayHistoryEntity)

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN (
            SELECT mediaId, MAX(playedAt) AS lastPlayed
            FROM play_history
            GROUP BY mediaId
        ) h ON h.mediaId = m.id
        WHERE m.type = :type
        ORDER BY h.lastPlayed DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyPlayed(type: String, limit: Int = 20): Flow<List<MediaItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlaybackState(state: PlaybackStateEntity)

    @Query("SELECT * FROM playback_state WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getPlaybackState(mediaId: String): PlaybackStateEntity?

    @Query("SELECT * FROM playback_state")
    fun observeAllPlaybackStates(): Flow<List<PlaybackStateEntity>>

    @Query(
        """
        SELECT m.id, m.uri, m.title, m.duration, m.folder, m.artworkUri, COALESCE(ps.position, 0) AS resumePosition
        FROM media_items m
        INNER JOIN playback_state ps ON ps.mediaId = m.id
        WHERE m.type = 'video' AND ps.position > 1000
        ORDER BY ps.updatedAt DESC
        LIMIT :limit
        """
    )
    fun observeContinueWatching(limit: Int = 10): Flow<List<VideoWithResume>>

    @Query("SELECT m.* FROM media_items m INNER JOIN playback_state ps ON ps.mediaId = m.id ORDER BY ps.updatedAt DESC LIMIT 1")
    suspend fun getLastPlayedMedia(): MediaItemEntity?

    @Query("DELETE FROM play_history")
    suspend fun clearPlayHistory()

    @Query("DELETE FROM playback_state")
    suspend fun clearPlaybackStates()

    @Transaction
    suspend fun clearLibraryCache() {
        clearPlaybackStates()
        clearPlayHistory()
        deleteAllMedia()
    }
}
