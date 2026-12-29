package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.preferences.UserSettings
import com.example.ui.ScanUiState
import com.example.ui.components.ScanningBanner
import com.example.ui.components.VeyraTopBar
import com.example.ui.components.VeyraWordmark
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AppFontPreference
import com.example.ui.theme.LocalHasCustomBackground
import com.example.ui.theme.ThemePreference
import com.example.ui.theme.VeyraTheme
import java.io.File
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: UserSettings,
    totalMediaCount: Int,
    scanState: ScanUiState,
    onBack: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onFontChange: (AppFontPreference) -> Unit,
    onPickBackgroundImage: () -> Unit,
    onClearBackgroundImage: () -> Unit,
    onBackgroundOpacityChange: (Float) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onResumeChange: (Boolean) -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onRescanDevice: () -> Unit,
    onClearCache: () -> Unit
) {
    val colors = VeyraTheme.colors
    var showThemeDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Select Theme", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        ThemePreference.DARK to "Dark theme",
                        ThemePreference.LIGHT to "Light theme",
                        ThemePreference.SYSTEM to "System default"
                    ).forEach { (pref, label) ->
                        val selected = settings.themePreference == pref
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.accentSubtle else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable {
                                    onThemeChange(pref)
                                    showThemeDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                color = if (selected) colors.accentLight else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentLight)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close", color = colors.textSecondary) }
            }
        )
    }

    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Select Font Style", color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppFontPreference.entries.forEach { fontPref ->
                        val selected = settings.fontPreference == fontPref
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) colors.accentSubtle else Color.Transparent,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) colors.accent else colors.borderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onFontChange(fontPref)
                                    showFontDialog = false
                                }
                                .testTag("font_option_${fontPref.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = fontPref.displayName,
                                        fontFamily = fontPref.fontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (selected) colors.accentLight else colors.textPrimary
                                    )
                                    Text(
                                        text = "Veyra — Play your way • 03:42",
                                        fontFamily = fontPref.fontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = fontPref.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                                if (selected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected font",
                                        tint = colors.accentLight
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showFontDialog = false },
                    modifier = Modifier.testTag("font_dialog_close")
                ) {
                    Text("Close", color = colors.textSecondary)
                }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Clear Library Index & Cache", color = colors.textPrimary) },
            text = {
                Text(
                    "This clears indexed metadata and resume positions. Your actual audio and video files on device will NOT be deleted.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearCache()
                    showClearDialog = false
                }) {
                    Text("Clear", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    val hasCustomBg = LocalHasCustomBackground.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hasCustomBg) Modifier else Modifier.background(colors.background))
    ) {
        VeyraTopBar(title = "Settings", onBack = onBack)
        if (scanState.isScanning) {
            ScanningBanner(scanState.statusMessage)
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Appearance
            item {
                SettingsSection("APPEARANCE") {
                    SettingsRow(
                        icon = when (settings.themePreference) {
                            ThemePreference.DARK -> Icons.Rounded.DarkMode
                            ThemePreference.LIGHT -> Icons.Rounded.LightMode
                            ThemePreference.SYSTEM -> Icons.Rounded.Laptop
                        },
                        title = "Theme",
                        subtitle = when (settings.themePreference) {
                            ThemePreference.DARK -> "Dark theme"
                            ThemePreference.LIGHT -> "Light theme"
                            ThemePreference.SYSTEM -> "System default"
                        },
                        onClick = { showThemeDialog = true },
                        testTag = "settings_theme_row"
                    )
                    HorizontalDivider(color = colors.borderSubtle)
                    SettingsRow(
                        icon = Icons.Rounded.TextFields,
                        title = "Font Style",
                        subtitle = "${settings.fontPreference.displayName} • ${settings.fontPreference.description}",
                        onClick = { showFontDialog = true },
                        testTag = "settings_font_row"
                    )
                    HorizontalDivider(color = colors.borderSubtle)
                    val bgPath = settings.backgroundImagePath
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onPickBackgroundImage)
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                            .testTag("settings_bg_photo_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!bgPath.isNullOrBlank()) {
                            AsyncImage(
                                model = File(bgPath),
                                contentDescription = "Selected background preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.accentSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Wallpaper,
                                    contentDescription = null,
                                    tint = colors.accentLight,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background Photo",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (!bgPath.isNullOrBlank()) {
                                    "Custom photo active • Tap to change"
                                } else {
                                    "Choose a personal image for the app background"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        if (!bgPath.isNullOrBlank()) {
                            IconButton(
                                onClick = onClearBackgroundImage,
                                modifier = Modifier.testTag("settings_bg_photo_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove background photo",
                                    tint = colors.textMuted
                                )
                            }
                        }
                    }
                    if (!bgPath.isNullOrBlank()) {
                        HorizontalDivider(color = colors.borderSubtle)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Opacity,
                                        contentDescription = null,
                                        tint = colors.accentLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Background Visibility",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary
                                    )
                                }
                                Text(
                                    text = "${(settings.backgroundOpacity * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentLight,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Slider(
                                value = settings.backgroundOpacity,
                                onValueChange = onBackgroundOpacityChange,
                                valueRange = 0.05f..0.45f,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.accent,
                                    activeTrackColor = colors.accent,
                                    inactiveTrackColor = colors.border
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_bg_opacity_slider")
                            )
                        }
                    }
                }
            }

            // Playback
            item {
                SettingsSection("PLAYBACK") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.SkipNext,
                        title = "Autoplay Next",
                        subtitle = "Automatically advance to next track in queue",
                        checked = settings.autoplayNext,
                        onCheckedChange = onAutoplayChange
                    )
                    HorizontalDivider(color = colors.borderSubtle)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Resume Playback",
                        subtitle = "Restore position when reopening videos and tracks",
                        checked = settings.resumePlayback,
                        onCheckedChange = onResumeChange
                    )
                }
            }

            // Library & Storage
            item {
                SettingsSection("LIBRARY & STORAGE") {
                    SettingsRow(
                        icon = Icons.Rounded.FileOpen,
                        title = "Import Media Files",
                        subtitle = "Pick audio or video files from any folder (including Downloads)",
                        onClick = onPickFiles,
                        enabled = !scanState.isScanning
                    )
                    HorizontalDivider(color = colors.borderSubtle)
                    SettingsRow(
                        icon = Icons.Rounded.CreateNewFolder,
                        title = "Import Folder",
                        subtitle = "Grant access to a specific music or video directory",
                        onClick = onPickFolder,
                        enabled = !scanState.isScanning
                    )
                    HorizontalDivider(color = colors.borderSubtle)
                    SettingsRow(
                        icon = Icons.Rounded.Sync,
                        title = "Rescan Device Media",
                        subtitle = "$totalMediaCount indexed item(s)",
                        onClick = onRescanDevice,
                        enabled = !scanState.isScanning
                    )
                    HorizontalDivider(color = colors.borderSubtle)
                    SettingsRow(
                        icon = Icons.Rounded.DeleteOutline,
                        title = "Clear Library Index",
                        subtitle = "Reset metadata cache without deleting files",
                        onClick = { showClearDialog = true },
                        destructive = true
                    )
                }
            }

            // About
            item {
                SettingsSection("ABOUT") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.veyra_logo),
                            contentDescription = "Veyra logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            VeyraWordmark(fontSize = 18.sp)
                            Text(
                                text = "Version 1.0.0 • Jetpack Media3 unified playback engine",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = VeyraTheme.colors
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = colors.textMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
    testTag: String? = null
) {
    val colors = VeyraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (destructive) colors.errorSubtle else colors.accentSubtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (destructive) colors.error else colors.accentLight,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (destructive) colors.error else colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = VeyraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.accentSubtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentLight,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                checkedTrackColor = colors.accent
            )
        )
    }
}
