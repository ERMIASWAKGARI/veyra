package com.example.data.preferences

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppFontPreference
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.veyraDataStore: DataStore<Preferences> by preferencesDataStore(name = "veyra_settings")

data class UserSettings(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val fontPreference: AppFontPreference = AppFontPreference.SYSTEM,
    val autoplayNext: Boolean = true,
    val resumePlayback: Boolean = true,
    val backgroundImagePath: String? = null,
    val backgroundOpacity: Float = 0.18f
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val FONT = stringPreferencesKey("font_preference")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val BACKGROUND_IMAGE_PATH = stringPreferencesKey("background_image_path")
        val BACKGROUND_OPACITY = floatPreferencesKey("background_opacity")
    }

    val settings: Flow<UserSettings> = context.veyraDataStore.data.map { prefs ->
        val savedPath = prefs[Keys.BACKGROUND_IMAGE_PATH]?.takeIf { path ->
            path.isNotBlank() && File(path).exists()
        }
        UserSettings(
            themePreference = ThemePreference.fromString(prefs[Keys.THEME]),
            fontPreference = AppFontPreference.fromString(prefs[Keys.FONT]),
            autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
            backgroundImagePath = savedPath,
            backgroundOpacity = (prefs[Keys.BACKGROUND_OPACITY] ?: 0.18f).coerceIn(0.05f, 0.45f)
        )
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.veyraDataStore.edit { prefs ->
            prefs[Keys.THEME] = preference.name.lowercase()
        }
    }

    suspend fun setFontPreference(preference: AppFontPreference) {
        context.veyraDataStore.edit { prefs ->
            prefs[Keys.FONT] = preference.name.lowercase()
        }
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        context.veyraDataStore.edit { prefs ->
            prefs[Keys.AUTOPLAY_NEXT] = enabled
        }
    }

    suspend fun setResumePlayback(enabled: Boolean) {
        context.veyraDataStore.edit { prefs ->
            prefs[Keys.RESUME_PLAYBACK] = enabled
        }
    }

    suspend fun setBackgroundImageFromUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val destFile = File(context.filesDir, "custom_bg_${System.currentTimeMillis()}.img")
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false

            if (!copied || destFile.length() == 0L) {
                destFile.delete()
                return@withContext false
            }

            context.veyraDataStore.edit { prefs ->
                val oldPath = prefs[Keys.BACKGROUND_IMAGE_PATH]
                if (!oldPath.isNullOrBlank() && oldPath != destFile.absolutePath) {
                    File(oldPath).delete()
                }
                prefs[Keys.BACKGROUND_IMAGE_PATH] = destFile.absolutePath
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun clearBackgroundImage() = withContext(Dispatchers.IO) {
        context.veyraDataStore.edit { prefs ->
            val oldPath = prefs[Keys.BACKGROUND_IMAGE_PATH]
            if (!oldPath.isNullOrBlank()) {
                File(oldPath).delete()
            }
            prefs.remove(Keys.BACKGROUND_IMAGE_PATH)
        }
    }

    suspend fun setBackgroundOpacity(opacity: Float) {
        context.veyraDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_OPACITY] = opacity.coerceIn(0.05f, 0.45f)
        }
    }
}
