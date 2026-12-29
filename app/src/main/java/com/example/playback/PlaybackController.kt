package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.db.MediaItemEntity
import com.example.data.repository.VeyraRepository
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RepeatMode {
    OFF, ALL, ONE;

    fun toMedia3(): Int = when (this) {
        OFF -> Player.REPEAT_MODE_OFF
        ALL -> Player.REPEAT_MODE_ALL
        ONE -> Player.REPEAT_MODE_ONE
    }

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromMedia3(mode: Int): RepeatMode = when (mode) {
            Player.REPEAT_MODE_ALL -> ALL
            Player.REPEAT_MODE_ONE -> ONE
            else -> OFF
        }
    }
}

data class SubtitleTrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class PlaybackUiState(
    val currentMedia: MediaItemEntity? = null,
    val queue: List<MediaItemEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val speed: Float = 1.0f,
    val sleepTimerEndMs: Long? = null,
    val error: String? = null,
    val subtitleTracks: List<SubtitleTrackOption> = emptyList()
) {
    val sleepTimerActive: Boolean get() = sleepTimerEndMs != null && sleepTimerEndMs > System.currentTimeMillis()
}

class PlaybackController(
    private val context: Context,
    private val repository: VeyraRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var lastPersistMs: Long = 0L
    private var currentTracks: Tracks = Tracks.EMPTY

    private val _playerState = MutableStateFlow<Player?>(null)
    val playerState: StateFlow<Player?> = _playerState.asStateFlow()

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val mediaLookup = mutableMapOf<String, MediaItemEntity>()
    private var pendingAction: (() -> Unit)? = null

    init {
        connect()
        observeAutoplaySetting()
    }

    private fun connect() {
        val token = SessionToken(context, ComponentName(context, VeyraMediaService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val mediaController = future.get()
                    controller = mediaController
                    _playerState.value = mediaController
                    mediaController.addListener(playerListener)
                    syncFromPlayer(mediaController)
                    pendingAction?.invoke()
                    pendingAction = null
                    scope.launch {
                        val settings = repository.settings.first()
                        sendAutoplayCommand(settings.autoplayNext)
                        if (_uiState.value.currentMedia == null) {
                            restoreLastMediaIfAvailable()
                        }
                    }
                } catch (e: Exception) {
                    _uiState.update { it.copy(error = e.message ?: "Playback service unavailable") }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun observeAutoplaySetting() {
        scope.launch {
            repository.settings.collect { settings ->
                sendAutoplayCommand(settings.autoplayNext)
            }
        }
    }

    private fun sendAutoplayCommand(enabled: Boolean) {
        val c = controller ?: return
        val args = Bundle().apply {
            putBoolean(VeyraMediaService.EXTRA_AUTOPLAY_NEXT, enabled)
        }
        c.sendCustomCommand(SessionCommand(VeyraMediaService.COMMAND_CONFIGURE, Bundle.EMPTY), args)
    }

    private suspend fun restoreLastMediaIfAvailable() {
        val last = repository.getLastPlayedMedia() ?: return
        mediaLookup[last.id] = last
        val savedState = repository.getPlaybackState(last.id)
        if (_uiState.value.currentMedia == null) {
            _uiState.update {
                it.copy(
                    currentMedia = last,
                    queue = listOf(last),
                    currentIndex = 0,
                    positionMs = savedState?.position ?: 0L,
                    durationMs = savedState?.duration?.takeIf { d -> d > 0 } ?: last.duration,
                    speed = savedState?.speed ?: 1.0f
                )
            }
        }
    }

    private fun runWhenReady(action: (MediaController) -> Unit) {
        val c = controller
        if (c != null) {
            action(c)
        } else {
            pendingAction = {
                controller?.let(action)
            }
        }
    }

    fun playMedia(
        media: MediaItemEntity,
        queue: List<MediaItemEntity> = listOf(media),
        startIndex: Int = -1
    ) {
        val effectiveQueue = if (queue.isEmpty()) listOf(media) else queue
        effectiveQueue.forEach { mediaLookup[it.id] = it }
        mediaLookup[media.id] = media
        val resolvedIndex = if (startIndex in effectiveQueue.indices) {
            startIndex
        } else {
            effectiveQueue.indexOfFirst { it.id == media.id }.coerceAtLeast(0)
        }

        scope.launch {
            val settings = repository.settings.first()
            val savedState = repository.getPlaybackState(media.id)
            val resumePos = if (settings.resumePlayback && (savedState?.position ?: 0L) > 1000L) {
                savedState?.position ?: 0L
            } else {
                0L
            }
            val savedSpeed = savedState?.speed ?: 1.0f

            _uiState.update {
                it.copy(
                    currentMedia = media,
                    queue = effectiveQueue,
                    currentIndex = resolvedIndex,
                    positionMs = resumePos,
                    durationMs = media.duration,
                    speed = savedSpeed,
                    error = null
                )
            }

            runWhenReady { c ->
                val mediaItems = effectiveQueue.map { toMedia3Item(it) }
                c.setMediaItems(mediaItems, resolvedIndex, resumePos)
                c.setPlaybackSpeed(savedSpeed)
                c.prepare()
                c.play()
                startProgressLoop()
            }

            repository.recordPlayHistory(media.id, resumePos, media.duration)
        }
    }

    fun shufflePlay(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        val startIndex = items.indices.random()
        runWhenReady { c ->
            c.shuffleModeEnabled = true
        }
        playMedia(items[startIndex], items, startIndex)
    }

    fun playNext(item: MediaItemEntity) {
        mediaLookup[item.id] = item
        runWhenReady { c ->
            if (c.mediaItemCount == 0) {
                playMedia(item, listOf(item), 0)
            } else {
                val insertAt = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
                c.addMediaItem(insertAt, toMedia3Item(item))
                syncQueueFromPlayer(c)
            }
        }
    }

    fun addToQueue(item: MediaItemEntity) {
        mediaLookup[item.id] = item
        runWhenReady { c ->
            if (c.mediaItemCount == 0) {
                playMedia(item, listOf(item), 0)
            } else {
                c.addMediaItem(toMedia3Item(item))
                syncQueueFromPlayer(c)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        runWhenReady { c ->
            if (index in 0 until c.mediaItemCount) {
                c.seekTo(index, 0L)
                c.prepare()
                c.play()
            }
        }
    }

    fun removeFromQueue(index: Int) {
        runWhenReady { c ->
            if (index in 0 until c.mediaItemCount) {
                c.removeMediaItem(index)
                syncFromPlayer(c)
            }
        }
    }

    fun clearQueue() {
        runWhenReady { c ->
            persistCurrentPosition()
            c.pause()
            c.stop()
            c.clearMediaItems()
            _uiState.update {
                it.copy(
                    currentMedia = null,
                    queue = emptyList(),
                    currentIndex = -1,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 0L
                )
            }
            stopProgressLoop()
        }
    }

    fun togglePlayPause() {
        runWhenReady { c ->
            if (c.mediaItemCount == 0) {
                val fallback = _uiState.value.currentMedia
                if (fallback != null) {
                    playMedia(fallback, _uiState.value.queue.ifEmpty { listOf(fallback) }, _uiState.value.currentIndex.coerceAtLeast(0))
                }
                return@runWhenReady
            }
            if (c.isPlaying) {
                c.pause()
                persistCurrentPosition()
            } else {
                if (c.playbackState == Player.STATE_ENDED) {
                    c.seekTo(0L)
                }
                c.play()
                startProgressLoop()
            }
        }
    }

    fun pause() {
        controller?.pause()
        persistCurrentPosition()
    }

    fun seekTo(positionMs: Long) {
        runWhenReady { c ->
            val clamped = positionMs.coerceIn(0L, c.duration.coerceAtLeast(positionMs))
            c.seekTo(clamped)
            _uiState.update { it.copy(positionMs = clamped) }
            persistCurrentPosition()
        }
    }

    fun seekBy(deltaMs: Long) {
        runWhenReady { c ->
            val duration = c.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: _uiState.value.durationMs
            val target = (c.currentPosition + deltaMs).coerceIn(0L, duration.coerceAtLeast(0L))
            c.seekTo(target)
            _uiState.update { it.copy(positionMs = target) }
        }
    }

    fun skipToNext() {
        runWhenReady { c ->
            persistCurrentPosition()
            if (c.hasNextMediaItem()) {
                c.seekToNextMediaItem()
                c.prepare()
                c.play()
            }
        }
    }

    fun skipToPrevious() {
        runWhenReady { c ->
            persistCurrentPosition()
            if (c.currentPosition > 3000L || !c.hasPreviousMediaItem()) {
                c.seekTo(0L)
            } else {
                c.seekToPreviousMediaItem()
                c.prepare()
                c.play()
            }
        }
    }

    fun toggleShuffle() {
        runWhenReady { c ->
            val next = !c.shuffleModeEnabled
            c.shuffleModeEnabled = next
            _uiState.update { it.copy(shuffleEnabled = next) }
        }
    }

    fun cycleRepeatMode() {
        runWhenReady { c ->
            val next = RepeatMode.fromMedia3(c.repeatMode).next()
            c.repeatMode = next.toMedia3()
            _uiState.update { it.copy(repeatMode = next) }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        runWhenReady { c ->
            c.setPlaybackSpeed(speed)
            _uiState.update { it.copy(speed = speed) }
            persistCurrentPosition()
        }
    }

    fun setSleepTimer(minutes: Int?) {
        val durationMs = if (minutes != null && minutes > 0) minutes * 60_000L else 0L
        runWhenReady { c ->
            val args = Bundle().apply {
                putLong(VeyraMediaService.EXTRA_SLEEP_DURATION_MS, durationMs)
            }
            c.sendCustomCommand(SessionCommand(VeyraMediaService.COMMAND_CONFIGURE, Bundle.EMPTY), args)
        }
        _uiState.update {
            it.copy(
                sleepTimerEndMs = if (durationMs > 0L) System.currentTimeMillis() + durationMs else null
            )
        }
    }

    fun selectSubtitleTrack(option: SubtitleTrackOption?) {
        runWhenReady { c ->
            val paramsBuilder = c.trackSelectionParameters.buildUpon()
            if (option == null) {
                paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                paramsBuilder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            } else {
                val group = currentTracks.groups.getOrNull(option.groupIndex) ?: return@runWhenReady
                paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                paramsBuilder.setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex)
                )
            }
            c.trackSelectionParameters = paramsBuilder.build()
        }
    }

    fun persistCurrentPosition() {
        val c = controller ?: return
        val media = _uiState.value.currentMedia ?: return
        val pos = c.currentPosition.coerceAtLeast(0L)
        val dur = c.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: media.duration
        val speed = c.playbackParameters.speed
        scope.launch {
            repository.savePlaybackState(
                mediaId = media.id,
                positionMs = pos,
                durationMs = dur,
                speed = speed,
                isVideo = media.type == "video"
            )
            if (dur > 0L && dur != media.duration) {
                repository.updateMediaDuration(media.id, dur)
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (true) {
                val c = controller
                if (c != null) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    val dur = c.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _uiState.value.durationMs
                    val timerEnd = _uiState.value.sleepTimerEndMs
                    val expired = timerEnd != null && System.currentTimeMillis() >= timerEnd
                    _uiState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = c.isPlaying,
                            sleepTimerEndMs = if (expired) null else timerEnd
                        )
                    }
                    val now = System.currentTimeMillis()
                    if (c.isPlaying && now - lastPersistMs > 4000L) {
                        lastPersistMs = now
                        persistCurrentPosition()
                    }
                }
                delay(400L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun syncFromPlayer(c: Player) {
        syncQueueFromPlayer(c)
        val currentId = c.currentMediaItem?.mediaId
        val media = currentId?.let { mediaLookup[it] } ?: _uiState.value.currentMedia
        val dur = c.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: media?.duration ?: 0L
        _uiState.update {
            it.copy(
                currentMedia = media,
                currentIndex = c.currentMediaItemIndex,
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = dur,
                shuffleEnabled = c.shuffleModeEnabled,
                repeatMode = RepeatMode.fromMedia3(c.repeatMode),
                speed = c.playbackParameters.speed
            )
        }
        if (c.isPlaying) startProgressLoop() else stopProgressLoop()
    }

    private fun syncQueueFromPlayer(c: Player) {
        val items = mutableListOf<MediaItemEntity>()
        for (i in 0 until c.mediaItemCount) {
            val id = c.getMediaItemAt(i).mediaId
            mediaLookup[id]?.let { items.add(it) }
        }
        if (items.isNotEmpty() || c.mediaItemCount == 0) {
            _uiState.update { it.copy(queue = items, currentIndex = c.currentMediaItemIndex) }
        }
    }

    private fun toMedia3Item(entity: MediaItemEntity): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(entity.title)
            .setArtist(entity.artist)
            .setAlbumTitle(entity.album)
            .setArtworkUri(entity.artworkUri?.let { Uri.parse(it) })
            .build()
        return MediaItem.Builder()
            .setMediaId(entity.id)
            .setUri(Uri.parse(entity.uri))
            .setMediaMetadata(metadata)
            .build()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startProgressLoop()
            } else {
                persistCurrentPosition()
                stopProgressLoop()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val c = controller ?: return
            _uiState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = c.duration.takeIf { d -> d > 0L && d != C.TIME_UNSET } ?: it.durationMs
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                persistCurrentPosition()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val c = controller ?: return
            val id = mediaItem?.mediaId ?: return
            val entity = mediaLookup[id]
            if (entity != null) {
                _uiState.update {
                    it.copy(
                        currentMedia = entity,
                        currentIndex = c.currentMediaItemIndex,
                        positionMs = c.currentPosition.coerceAtLeast(0L),
                        durationMs = c.duration.takeIf { d -> d > 0L && d != C.TIME_UNSET } ?: entity.duration,
                        error = null
                    )
                }
                scope.launch {
                    repository.recordPlayHistory(entity.id, 0L, entity.duration)
                }
            } else {
                scope.launch {
                    repository.getMediaById(id)?.let { found ->
                        mediaLookup[found.id] = found
                        _uiState.update { it.copy(currentMedia = found, currentIndex = c.currentMediaItemIndex) }
                    }
                }
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = RepeatMode.fromMedia3(repeatMode)) }
        }

        override fun onTracksChanged(tracks: Tracks) {
            currentTracks = tracks
            val options = mutableListOf<SubtitleTrackOption>()
            tracks.groups.forEachIndexed { groupIdx, group ->
                if (group.type == C.TRACK_TYPE_TEXT) {
                    for (trackIdx in 0 until group.length) {
                        val format = group.getTrackFormat(trackIdx)
                        val label = format.label
                            ?: format.language?.uppercase()
                            ?: "Track ${options.size + 1}"
                        options.add(
                            SubtitleTrackOption(
                                id = "${groupIdx}_$trackIdx",
                                label = label,
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                isSelected = group.isTrackSelected(trackIdx)
                            )
                        )
                    }
                }
            }
            _uiState.update { it.copy(subtitleTracks = options) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    error = error.localizedMessage ?: "Unable to play this media file"
                )
            }
        }
    }

    fun release() {
        persistCurrentPosition()
        stopProgressLoop()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
    }
}
