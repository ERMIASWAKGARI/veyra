package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.db.AlbumSummary
import com.example.data.db.ArtistSummary
import com.example.data.db.FolderSummary
import com.example.data.db.MediaItemEntity
import com.example.data.db.PlaybackStateEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistSummary
import com.example.data.db.VideoWithResume
import com.example.data.preferences.UserSettings
import com.example.data.repository.SearchResults
import com.example.data.scanner.MediaScanner
import com.example.data.scanner.ScanResult
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import com.example.playback.SubtitleTrackOption
import com.example.ui.theme.AppFontPreference
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TrackSortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DURATION("Duration"),
    DATE_ADDED("Date Added")
}

data class ScanUiState(
    val isScanning: Boolean = false,
    val statusMessage: String = ""
)

@OptIn(FlowPreview::class)
class VeyraViewModel(
    private val container: AppContainer
) : ViewModel() {
    private val repository = container.repository
    private val scanner: MediaScanner = container.mediaScanner
    val playback: PlaybackController = container.playbackController

    val settings: StateFlow<UserSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val playbackState: StateFlow<PlaybackUiState> = playback.uiState

    val totalMediaCount: StateFlow<Int> = repository.totalMediaCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allAudio: StateFlow<List<MediaItemEntity>> = repository.observeAudioTracks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVideos: StateFlow<List<MediaItemEntity>> = repository.observeVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentAudio: StateFlow<List<MediaItemEntity>> = repository.observeRecentAudio(20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentVideos: StateFlow<List<MediaItemEntity>> = repository.observeRecentVideos(20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayedAudio: StateFlow<List<MediaItemEntity>> = repository.observeRecentlyPlayed("audio", 20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayedVideos: StateFlow<List<MediaItemEntity>> = repository.observeRecentlyPlayed("video", 20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueWatching: StateFlow<List<VideoWithResume>> = repository.observeContinueWatching(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistSummary>> = repository.observeArtistsSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = repository.observeAlbumsSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioFolders: StateFlow<List<FolderSummary>> = repository.observeFoldersSummary("audio")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videoFolders: StateFlow<List<FolderSummary>> = repository.observeFoldersSummary("video")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteAudio: StateFlow<List<MediaItemEntity>> = repository.observeFavoriteAudio()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteVideos: StateFlow<List<MediaItemEntity>> = repository.observeFavoriteVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteIds: StateFlow<Set<String>> = repository.favoriteIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val playbackStatesMap: StateFlow<Map<String, PlaybackStateEntity>> = repository.playbackStatesMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val playlists: StateFlow<List<PlaylistSummary>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _scanState = MutableStateFlow(ScanUiState())
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow(SearchResults())
    val searchResults: StateFlow<SearchResults> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    init {
        viewModelScope.launch {
            _searchQuery
                .debounce(180)
                .distinctUntilChanged()
                .collect { q ->
                    if (q.isBlank()) {
                        _searchResults.value = SearchResults()
                        _isSearching.value = false
                    } else {
                        _isSearching.value = true
                        _searchResults.value = repository.search(q)
                        _isSearching.value = false
                    }
                }
        }
    }

    fun observeAudioByArtist(artist: String): Flow<List<MediaItemEntity>> = repository.observeAudioByArtist(artist)
    fun observeAudioByAlbum(album: String): Flow<List<MediaItemEntity>> = repository.observeAudioByAlbum(album)
    fun observeMediaByFolder(type: String, folder: String): Flow<List<MediaItemEntity>> =
        repository.observeMediaByFolder(type, folder)
    fun observePlaylistById(id: String): Flow<PlaylistEntity?> = repository.observePlaylistById(id)
    fun observePlaylistItems(id: String): Flow<List<MediaItemEntity>> = repository.observePlaylistItems(id)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun scanDeviceMedia(scanAudio: Boolean = true, scanVideo: Boolean = true) {
        if (_scanState.value.isScanning) return
        viewModelScope.launch {
            _scanState.value = ScanUiState(isScanning = true, statusMessage = "Scanning device media...")
            val result = try {
                scanner.scanDeviceMedia(scanAudio = scanAudio, scanVideo = scanVideo) { status ->
                    _scanState.update { it.copy(statusMessage = status) }
                }
            } catch (e: Exception) {
                ScanResult(message = e.message ?: "Media scan failed")
            }
            _scanState.value = ScanUiState(isScanning = false, statusMessage = "")
            _toastMessage.value = result.message
        }
    }

    fun importPickedFiles(uris: List<Uri>) {
        if (uris.isEmpty() || _scanState.value.isScanning) return
        viewModelScope.launch {
            _scanState.value = ScanUiState(isScanning = true, statusMessage = "Importing selected files...")
            val result = scanner.importPickedUris(uris) { status ->
                _scanState.update { it.copy(statusMessage = status) }
            }
            _scanState.value = ScanUiState(isScanning = false, statusMessage = "")
            _toastMessage.value = result.message
        }
    }

    fun importFolder(treeUri: Uri) {
        if (_scanState.value.isScanning) return
        viewModelScope.launch {
            _scanState.value = ScanUiState(isScanning = true, statusMessage = "Scanning folder...")
            val result = scanner.importFolderTree(treeUri) { status ->
                _scanState.update { it.copy(statusMessage = status) }
            }
            _scanState.value = ScanUiState(isScanning = false, statusMessage = "")
            _toastMessage.value = result.message
        }
    }

    fun handleExternalMediaIntent(uri: Uri, onOpenPlayer: (isVideo: Boolean) -> Unit) {
        viewModelScope.launch {
            val item = scanner.importSingleExternalUri(uri)
            if (item != null) {
                playback.playMedia(item, listOf(item), 0)
                onOpenPlayer(item.type == "video")
            } else {
                _toastMessage.value = "Unable to open this media file"
            }
        }
    }

    fun toggleFavorite(media: MediaItemEntity) {
        viewModelScope.launch {
            val added = repository.toggleFavorite(media.id, media.type)
            _toastMessage.value = if (added) "Added to Favorites" else "Removed from Favorites"
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name)
            _toastMessage.value = "Created playlist \"$name\""
        }
    }

    fun renamePlaylist(id: String, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.renamePlaylist(id, name)
            _toastMessage.value = "Renamed playlist"
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            repository.deletePlaylist(id)
            _toastMessage.value = "Playlist deleted"
        }
    }

    fun addItemToPlaylist(playlistId: String, playlistName: String, media: MediaItemEntity) {
        viewModelScope.launch {
            val added = repository.addItemToPlaylist(playlistId, media.id)
            _toastMessage.value = if (added) "Added to \"$playlistName\"" else "Already in \"$playlistName\""
        }
    }

    fun removeItemFromPlaylist(playlistId: String, mediaId: String) {
        viewModelScope.launch {
            repository.removeItemFromPlaylist(playlistId, mediaId)
            _toastMessage.value = "Removed from playlist"
        }
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch { repository.setThemePreference(preference) }
    }

    fun setFontPreference(preference: AppFontPreference) {
        viewModelScope.launch { repository.setFontPreference(preference) }
    }

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoplayNext(enabled) }
    }

    fun setResumePlayback(enabled: Boolean) {
        viewModelScope.launch { repository.setResumePlayback(enabled) }
    }

    fun setBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val saved = repository.setBackgroundImageFromUri(uri)
            _toastMessage.value = if (saved) "Background updated" else "Unable to load selected image"
        }
    }

    fun clearBackgroundImage() {
        viewModelScope.launch {
            repository.clearBackgroundImage()
            _toastMessage.value = "Background photo removed"
        }
    }

    fun setBackgroundOpacity(opacity: Float) {
        viewModelScope.launch { repository.setBackgroundOpacity(opacity) }
    }

    fun clearLibraryCache() {
        viewModelScope.launch {
            playback.clearQueue()
            repository.clearLibraryCache()
            _toastMessage.value = "Library index cleared. Tap Scan to rebuild."
        }
    }

    fun selectSubtitleTrack(option: SubtitleTrackOption?) {
        playback.selectSubtitleTrack(option)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VeyraViewModel(container) as T
            }
        }
    }
}
