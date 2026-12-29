package com.example.util

import java.util.Locale

object FormatUtils {
    const val COMPLETION_THRESHOLD_RATIO = 0.9f
    const val SKIP_INTERVAL_MS = 10_000L

    val AUDIO_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val VIDEO_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val SLEEP_TIMER_PRESETS_MIN = listOf(10, 20, 30, 45, 60)

    fun formatTime(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatSpeed(speed: Float): String {
        return if (speed % 1f == 0f) {
            "${speed.toInt()}x"
        } else {
            "${speed.toString().trimEnd('0').trimEnd('.')}x"
        }
    }

    fun cleanTitleFromFileName(fileName: String): String {
        return fileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifEmpty { "Unknown Title" }
    }

    fun videoTitleFromFileName(fileName: String): String {
        val base = fileName
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .trim()
        return base.ifEmpty { fileName.trim() }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
