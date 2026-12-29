package com.example.playback

import android.app.PendingIntent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Ported directly from VEYRA's native Jetpack Media3 playback service.
 * Keeps audio playback, audio focus, becoming-noisy handling, notifications,
 * lock-screen controls, and Bluetooth transport active independently of the UI.
 */
@OptIn(UnstableApi::class)
class VeyraMediaService : MediaSessionService() {
    companion object {
        const val COMMAND_CONFIGURE = "com.example.veyra.CONFIGURE"
        const val EXTRA_AUTOPLAY_NEXT = "autoplayNext"
        const val EXTRA_SLEEP_DURATION_MS = "sleepDurationMs"
    }

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val handler = Handler(Looper.getMainLooper())
    private var sleepTimerRunnable: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val builder = MediaSession.Builder(this, player)
            .setCallback(SessionCallback())

        packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.setSessionActivity(pendingIntent)
        }

        mediaSession = builder.build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        sleepTimerRunnable?.let { handler.removeCallbacks(it) }
        mediaSession?.release()
        player.release()
        mediaSession = null
        super.onDestroy()
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
            if (controller.packageName == packageName) {
                commands.add(SessionCommand(COMMAND_CONFIGURE, Bundle.EMPTY))
            }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands.build())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (controller.packageName != packageName || customCommand.customAction != COMMAND_CONFIGURE) {
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
            }

            if (args.containsKey(EXTRA_AUTOPLAY_NEXT)) {
                player.pauseAtEndOfMediaItems = !args.getBoolean(EXTRA_AUTOPLAY_NEXT)
            }

            if (args.containsKey(EXTRA_SLEEP_DURATION_MS)) {
                sleepTimerRunnable?.let { handler.removeCallbacks(it) }
                val durationMs = args.getLong(EXTRA_SLEEP_DURATION_MS)
                sleepTimerRunnable = if (durationMs > 0L) {
                    Runnable {
                        player.pause()
                        sleepTimerRunnable = null
                    }
                } else {
                    null
                }
                sleepTimerRunnable?.let { handler.postDelayed(it, durationMs) }
            }

            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }
}
