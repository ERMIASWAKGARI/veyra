package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import java.io.File
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.db.MediaItemEntity
import com.example.ui.components.MediaOptionsSheet
import com.example.ui.components.MiniPlayer
import com.example.ui.components.PlaylistSelectDialog
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.VeyraTheme

object Routes {
    const val HOME = "home"
    const val MUSIC = "music"
    const val VIDEOS = "videos"
    const val PLAYLISTS = "playlists"
    const val PLAYLIST_DETAIL = "playlists/{playlistId}"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val AUDIO_PLAYER = "player/audio"
    const val VIDEO_PLAYER = "player/video"

    fun playlistDetail(id: String) = "playlists/${Uri.encode(id)}"
}

@Composable
fun VeyraApp(
    viewModel: VeyraViewModel,
    externalMediaUri: Uri? = null,
    onExternalUriConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val player by viewModel.playback.playerState.collectAsStateWithLifecycle()
    val totalMediaCount by viewModel.totalMediaCount.collectAsStateWithLifecycle()
    val allAudio by viewModel.allAudio.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val recentAudio by viewModel.recentAudio.collectAsStateWithLifecycle()
    val recentlyPlayedAudio by viewModel.recentlyPlayedAudio.collectAsStateWithLifecycle()
    val recentlyPlayedVideos by viewModel.recentlyPlayedVideos.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val audioFolders by viewModel.audioFolders.collectAsStateWithLifecycle()
    val videoFolders by viewModel.videoFolders.collectAsStateWithLifecycle()
    val favoriteAudio by viewModel.favoriteAudio.collectAsStateWithLifecycle()
    val favoriteVideos by viewModel.favoriteVideos.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val playbackStates by viewModel.playbackStatesMap.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var optionsMedia by remember { mutableStateOf<MediaItemEntity?>(null) }
    var playlistTargetMedia by remember { mutableStateOf<MediaItemEntity?>(null) }
    var pendingScanAudio by remember { mutableStateOf(true) }
    var pendingScanVideo by remember { mutableStateOf(true) }

    // Runtime media permission launcher
    val mediaPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val hasMediaAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            grants[Manifest.permission.READ_MEDIA_AUDIO] == true ||
                grants[Manifest.permission.READ_MEDIA_VIDEO] == true
        } else {
            grants[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        if (hasMediaAccess) {
            viewModel.scanDeviceMedia(scanAudio = pendingScanAudio, scanVideo = pendingScanVideo)
        } else {
            viewModel.showToast("Permission denied. You can still use Pick Files or Folder.")
        }
    }

    val requestScan: (Boolean, Boolean) -> Unit = { scanAudio, scanVideo ->
        pendingScanAudio = scanAudio
        pendingScanVideo = scanVideo
        val alreadyGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val audioOk = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
            val videoOk = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            (scanAudio && audioOk) || (scanVideo && videoOk)
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        if (alreadyGranted) {
            viewModel.scanDeviceMedia(scanAudio = scanAudio, scanVideo = scanVideo)
        } else {
            permissionLauncher.launch(mediaPermissions)
        }
    }

    // Zero-permission SAF Pick Files launcher
    val pickFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importPickedFiles(uris)
    }
    val launchPickFiles = { pickFilesLauncher.launch(arrayOf("audio/*", "video/*")) }

    // Zero-permission SAF Pick Folder launcher
    val pickFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.importFolder(uri)
    }
    val launchPickFolder = { pickFolderLauncher.launch(null) }

    // Zero-permission Android Photo Picker for custom subtle app background
    val pickBackgroundLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.setBackgroundImage(uri)
    }
    val launchPickBackground = {
        pickBackgroundLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    LaunchedEffect(externalMediaUri) {
        val uri = externalMediaUri ?: return@LaunchedEffect
        viewModel.handleExternalMediaIntent(uri) { isVideo ->
            navController.navigate(if (isVideo) Routes.VIDEO_PLAYER else Routes.AUDIO_PLAYER)
        }
        onExternalUriConsumed()
    }

    // Shared Options & Playlist Modals
    optionsMedia?.let { media ->
        MediaOptionsSheet(
            media = media,
            isFavorite = media.id in favoriteIds,
            onDismiss = { optionsMedia = null },
            onPlay = {
                viewModel.playback.playMedia(media, listOf(media), 0)
                navController.navigate(if (media.type == "video") Routes.VIDEO_PLAYER else Routes.AUDIO_PLAYER)
            },
            onPlayNext = {
                viewModel.playback.playNext(media)
                viewModel.showToast("Will play next")
            },
            onAddToQueue = {
                viewModel.playback.addToQueue(media)
                viewModel.showToast("Added to queue")
            },
            onAddToPlaylist = {
                playlistTargetMedia = media
            },
            onToggleFavorite = { viewModel.toggleFavorite(media) }
        )
    }

    playlistTargetMedia?.let { media ->
        PlaylistSelectDialog(
            media = media,
            playlists = playlists,
            onDismiss = { playlistTargetMedia = null },
            onSelectPlaylist = { pl ->
                viewModel.addItemToPlaylist(pl.id, pl.name, media)
            },
            onCreatePlaylist = { newName ->
                viewModel.createPlaylist(newName)
            }
        )
    }

    val isPlayerRoute = currentRoute == Routes.AUDIO_PLAYER || currentRoute == Routes.VIDEO_PLAYER
    val colors = VeyraTheme.colors
    val bgPath = settings.backgroundImagePath
    val hasCustomBg = !bgPath.isNullOrBlank() && currentRoute != Routes.VIDEO_PLAYER

    CompositionLocalProvider(LocalHasCustomBackground provides hasCustomBg) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = when (currentRoute) {
            Routes.VIDEO_PLAYER -> androidx.compose.ui.graphics.Color.Black
            Routes.AUDIO_PLAYER -> colors.playerBackground
            else -> colors.background
        },
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!isPlayerRoute) {
                MiniPlayer(
                    state = playbackState,
                    onOpenPlayer = { navController.navigate(Routes.AUDIO_PLAYER) },
                    onPrevious = { viewModel.playback.skipToPrevious() },
                    onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                    onNext = { viewModel.playback.skipToNext() },
                    onClose = { viewModel.playback.clearQueue() }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (hasCustomBg && bgPath != null) {
                AsyncImage(
                    model = File(bgPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = settings.backgroundOpacity }
                )
            }
            Column(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            continueWatching = continueWatching,
                            allVideos = allVideos,
                            recentlyPlayedAudio = recentlyPlayedAudio,
                            recentAudio = recentAudio,
                            scanState = scanState,
                            onScanDevice = { requestScan(true, true) },
                            onPickFiles = launchPickFiles,
                            onPickFolder = launchPickFolder,
                            onOpenMusic = { navController.navigate(Routes.MUSIC) },
                            onOpenVideos = { navController.navigate(Routes.VIDEOS) },
                            onOpenPlaylists = { navController.navigate(Routes.PLAYLISTS) },
                            onOpenSearch = { navController.navigate(Routes.SEARCH) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onPlayAudio = { track, queue, idx ->
                                viewModel.playback.playMedia(track, queue, idx)
                                navController.navigate(Routes.AUDIO_PLAYER)
                            },
                            onPlayVideoById = { id ->
                                val video = allVideos.find { it.id == id }
                                if (video != null) {
                                    viewModel.playback.playMedia(video, allVideos, allVideos.indexOf(video))
                                    navController.navigate(Routes.VIDEO_PLAYER)
                                }
                            },
                            onPlayVideo = { video ->
                                viewModel.playback.playMedia(video, allVideos, allVideos.indexOf(video))
                                navController.navigate(Routes.VIDEO_PLAYER)
                            }
                        )
                    }

                    composable(Routes.MUSIC) {
                        MusicScreen(
                            viewModel = viewModel,
                            songs = allAudio,
                            artists = artists,
                            albums = albums,
                            folders = audioFolders,
                            favorites = favoriteAudio,
                            favoriteIds = favoriteIds,
                            currentMediaId = playbackState.currentMedia?.id,
                            isPlaying = playbackState.isPlaying,
                            scanState = scanState,
                            onBack = { navController.popBackStack() },
                            onScanAudio = { requestScan(true, false) },
                            onPickFiles = launchPickFiles,
                            onPickFolder = launchPickFolder,
                            onPlayTrack = { track, queue, idx ->
                                viewModel.playback.playMedia(track, queue, idx)
                                navController.navigate(Routes.AUDIO_PLAYER)
                            },
                            onShufflePlay = { list ->
                                viewModel.playback.shufflePlay(list)
                                navController.navigate(Routes.AUDIO_PLAYER)
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onOpenTrackOptions = { optionsMedia = it }
                        )
                    }

                    composable(Routes.VIDEOS) {
                        VideosScreen(
                            viewModel = viewModel,
                            videos = allVideos,
                            folders = videoFolders,
                            favorites = favoriteVideos,
                            recentlyPlayed = recentlyPlayedVideos,
                            favoriteIds = favoriteIds,
                            playbackStates = playbackStates,
                            scanState = scanState,
                            onBack = { navController.popBackStack() },
                            onScanVideos = { requestScan(false, true) },
                            onPickFiles = launchPickFiles,
                            onPickFolder = launchPickFolder,
                            onPlayVideo = { video, list ->
                                viewModel.playback.playMedia(video, list, list.indexOf(video))
                                navController.navigate(Routes.VIDEO_PLAYER)
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onOpenVideoOptions = { optionsMedia = it }
                        )
                    }

                    composable(Routes.PLAYLISTS) {
                        PlaylistsScreen(
                            playlists = playlists,
                            onBack = { navController.popBackStack() },
                            onCreatePlaylist = { viewModel.createPlaylist(it) },
                            onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                            onDeletePlaylist = { viewModel.deletePlaylist(it) },
                            onOpenPlaylist = { id -> navController.navigate(Routes.playlistDetail(id)) }
                        )
                    }

                    composable(
                        route = Routes.PLAYLIST_DETAIL,
                        arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                    ) { entry ->
                        val playlistId = Uri.decode(entry.arguments?.getString("playlistId") ?: "")
                        PlaylistDetailScreen(
                            playlistId = playlistId,
                            viewModel = viewModel,
                            currentMediaId = playbackState.currentMedia?.id,
                            isPlaying = playbackState.isPlaying,
                            favoriteIds = favoriteIds,
                            onBack = { navController.popBackStack() },
                            onPlayMedia = { media, queue, idx ->
                                viewModel.playback.playMedia(media, queue, idx)
                                navController.navigate(if (media.type == "video") Routes.VIDEO_PLAYER else Routes.AUDIO_PLAYER)
                            },
                            onShufflePlay = { list ->
                                viewModel.playback.shufflePlay(list)
                                val firstIsVideo = viewModel.playbackState.value.currentMedia?.type == "video"
                                navController.navigate(if (firstIsVideo) Routes.VIDEO_PLAYER else Routes.AUDIO_PLAYER)
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) }
                        )
                    }

                    composable(Routes.SEARCH) {
                        SearchScreen(
                            query = searchQuery,
                            results = searchResults,
                            isSearching = isSearching,
                            currentMediaId = playbackState.currentMedia?.id,
                            isPlaying = playbackState.isPlaying,
                            favoriteIds = favoriteIds,
                            playbackStates = playbackStates,
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            onBack = { navController.popBackStack() },
                            onPlayAudio = { track, queue, idx ->
                                viewModel.playback.playMedia(track, queue, idx)
                                navController.navigate(Routes.AUDIO_PLAYER)
                            },
                            onPlayVideo = { video, list ->
                                viewModel.playback.playMedia(video, list, list.indexOf(video))
                                navController.navigate(Routes.VIDEO_PLAYER)
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onOpenOptions = { optionsMedia = it }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            totalMediaCount = totalMediaCount,
                            scanState = scanState,
                            onBack = { navController.popBackStack() },
                            onThemeChange = { viewModel.setThemePreference(it) },
                            onFontChange = { viewModel.setFontPreference(it) },
                            onPickBackgroundImage = launchPickBackground,
                            onClearBackgroundImage = { viewModel.clearBackgroundImage() },
                            onBackgroundOpacityChange = { viewModel.setBackgroundOpacity(it) },
                            onAutoplayChange = { viewModel.setAutoplayNext(it) },
                            onResumeChange = { viewModel.setResumePlayback(it) },
                            onPickFiles = launchPickFiles,
                            onPickFolder = launchPickFolder,
                            onRescanDevice = { requestScan(true, true) },
                            onClearCache = { viewModel.clearLibraryCache() }
                        )
                    }

                    composable(Routes.AUDIO_PLAYER) {
                        val isFav = playbackState.currentMedia?.id?.let { it in favoriteIds } == true
                        AudioPlayerScreen(
                            state = playbackState,
                            isFavorite = isFav,
                            onBack = { navController.popBackStack() },
                            onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                            onSeekTo = { viewModel.playback.seekTo(it) },
                            onSeekBy = { viewModel.playback.seekBy(it) },
                            onNext = { viewModel.playback.skipToNext() },
                            onPrevious = { viewModel.playback.skipToPrevious() },
                            onToggleShuffle = { viewModel.playback.toggleShuffle() },
                            onCycleRepeat = { viewModel.playback.cycleRepeatMode() },
                            onSetSpeed = { viewModel.playback.setPlaybackSpeed(it) },
                            onSetSleepTimer = { viewModel.playback.setSleepTimer(it) },
                            onToggleFavorite = { playbackState.currentMedia?.let { viewModel.toggleFavorite(it) } },
                            onSelectQueueIndex = { viewModel.playback.jumpToQueueIndex(it) },
                            onRemoveQueueIndex = { viewModel.playback.removeFromQueue(it) },
                            onClearQueue = { viewModel.playback.clearQueue() }
                        )
                    }

                    composable(Routes.VIDEO_PLAYER) {
                        VideoPlayerScreen(
                            player = player,
                            state = playbackState,
                            onBack = {
                                viewModel.playback.persistCurrentPosition()
                                navController.popBackStack()
                            },
                            onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                            onSeekTo = { viewModel.playback.seekTo(it) },
                            onSeekBy = { viewModel.playback.seekBy(it) },
                            onNext = { viewModel.playback.skipToNext() },
                            onPrevious = { viewModel.playback.skipToPrevious() },
                            onSetSpeed = { viewModel.playback.setPlaybackSpeed(it) },
                            onSelectSubtitle = { viewModel.selectSubtitleTrack(it) }
                        )
                    }
                }
            }
        }
    }
    }
}
