package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.db.MediaItemEntity
import com.example.data.repository.VeyraRepository
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class ScanResult(
    val audioCount: Int = 0,
    val videoCount: Int = 0,
    val message: String = ""
) {
    val total: Int get() = audioCount + videoCount
}

class MediaScanner(
    private val context: Context,
    private val repository: VeyraRepository
) {
    private val supportedAudioExtensions = setOf("mp3", "m4a", "aac", "flac", "ogg", "wav", "opus", "wma", "amr")
    private val supportedVideoExtensions = setOf("mp4", "mkv", "webm", "3gp", "mov", "avi", "m4v", "ts")

    suspend fun scanDeviceMedia(
        scanAudio: Boolean = true,
        scanVideo: Boolean = true,
        onStatus: (String) -> Unit = {}
    ): ScanResult = withContext(Dispatchers.IO) {
        val discovered = mutableListOf<MediaItemEntity>()
        var audioCount = 0
        var videoCount = 0

        if (scanAudio) {
            onStatus("Scanning device audio...")
            val audioItems = queryMediaStoreAudio()
            discovered.addAll(audioItems)
            audioCount = audioItems.size
        }
        if (scanVideo) {
            onStatus("Scanning device videos...")
            val videoItems = queryMediaStoreVideos()
            discovered.addAll(videoItems)
            videoCount = videoItems.size
        }

        if (discovered.isNotEmpty()) {
            onStatus("Indexing ${discovered.size} media files...")
            repository.upsertMediaItems(discovered)
        }

        ScanResult(
            audioCount = audioCount,
            videoCount = videoCount,
            message = if (discovered.isEmpty()) "No local media files found" else "Found ${discovered.size} media file(s)"
        )
    }

    suspend fun importPickedUris(
        uris: List<Uri>,
        onStatus: (String) -> Unit = {}
    ): ScanResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext ScanResult(message = "No files selected")
        val items = mutableListOf<MediaItemEntity>()
        var audioCount = 0
        var videoCount = 0

        uris.forEachIndexed { index, uri ->
            onStatus("Importing ${index + 1} of ${uris.size}...")
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Temporary grant still works for current session
            }
            val item = buildEntityFromDocumentUri(uri, folderOverride = "Imported")
            if (item != null) {
                items.add(item)
                if (item.type == "video") videoCount++ else audioCount++
            }
        }

        if (items.isNotEmpty()) {
            repository.upsertMediaItems(items)
        }

        ScanResult(
            audioCount = audioCount,
            videoCount = videoCount,
            message = if (items.isEmpty()) "No supported media selected" else "Imported ${items.size} file(s)"
        )
    }

    suspend fun importFolderTree(
        treeUri: Uri,
        onStatus: (String) -> Unit = {}
    ): ScanResult = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        }

        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ScanResult(message = "Unable to open folder")
        val folderName = root.name ?: "Selected Folder"
        onStatus("Scanning $folderName...")

        val items = mutableListOf<MediaItemEntity>()
        var audioCount = 0
        var videoCount = 0

        fun walk(dir: DocumentFile, currentFolder: String, depth: Int) {
            if (depth > 4) return
            val children = try {
                dir.listFiles()
            } catch (_: Exception) {
                emptyArray()
            }
            for (file in children) {
                if (file.isDirectory) {
                    walk(file, file.name ?: currentFolder, depth + 1)
                } else if (file.isFile) {
                    val name = file.name ?: continue
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val mime = file.type ?: ""
                    val isVideo = mime.startsWith("video/") || ext in supportedVideoExtensions
                    val isAudio = mime.startsWith("audio/") || ext in supportedAudioExtensions
                    if (!isVideo && !isAudio) continue

                    val entity = buildEntityFromDocumentUri(
                        uri = file.uri,
                        folderOverride = currentFolder,
                        knownName = name,
                        knownMime = mime,
                        knownSize = file.length()
                    )
                    if (entity != null) {
                        items.add(entity)
                        if (entity.type == "video") videoCount++ else audioCount++
                    }
                }
            }
        }

        walk(root, folderName, 0)

        if (items.isNotEmpty()) {
            onStatus("Saving ${items.size} media files...")
            repository.upsertMediaItems(items)
        }

        ScanResult(
            audioCount = audioCount,
            videoCount = videoCount,
            message = if (items.isEmpty()) "No media found in $folderName" else "Added ${items.size} item(s) from $folderName"
        )
    }

    suspend fun importSingleExternalUri(uri: Uri): MediaItemEntity? = withContext(Dispatchers.IO) {
        val existing = repository.getMediaByUri(uri.toString())
        if (existing != null) return@withContext existing
        val item = buildEntityFromDocumentUri(uri, folderOverride = "External") ?: return@withContext null
        repository.upsertMediaItem(item)
        item
    }

    private fun queryMediaStoreAudio(): List<MediaItemEntity> {
        val results = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATA
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 1000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val displayName = cursor.getString(nameCol) ?: ""
                    val rawTitle = cursor.getString(titleCol)
                    val title = rawTitle?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: FormatUtils.cleanTitleFromFileName(displayName)
                    val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown Artist"
                    val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown Album"
                    val albumId = cursor.getLong(albumIdCol)
                    val artworkUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        ).toString()
                    } else null
                    val dataPath = cursor.getString(dataCol)
                    val folder = dataPath?.let { File(it).parentFile?.name }?.takeIf { it.isNotBlank() } ?: "Music"
                    val trackNumRaw = cursor.getInt(trackCol)
                    val trackNum = if (trackNumRaw > 0) trackNumRaw % 1000 else null

                    results.add(
                        MediaItemEntity(
                            id = stableId(contentUri.toString()),
                            uri = contentUri.toString(),
                            type = "audio",
                            title = title,
                            artist = artist,
                            album = album,
                            duration = cursor.getLong(durationCol).coerceAtLeast(0L),
                            size = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            mimeType = cursor.getString(mimeCol),
                            year = cursor.getInt(yearCol).takeIf { it > 0 },
                            trackNumber = trackNum,
                            artworkUri = artworkUri,
                            folder = folder,
                            dateAdded = cursor.getLong(addedCol) * 1000L,
                            dateModified = cursor.getLong(modifiedCol) * 1000L
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted; user can still use Pick Files / Pick Folder
        }
        return results
    }

    private fun queryMediaStoreVideos(): List<MediaItemEntity> {
        val results = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATA
        )
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val displayName = cursor.getString(nameCol) ?: ""
                    val rawTitle = cursor.getString(titleCol)
                    val dataPath = cursor.getString(dataCol)
                    val fileName = displayName.takeIf { it.isNotBlank() }
                        ?: dataPath?.let { File(it).name }
                    val title = fileName
                        ?.takeIf { it.isNotBlank() }
                        ?.let { FormatUtils.videoTitleFromFileName(it) }
                        ?: rawTitle?.takeIf { it.isNotBlank() }
                        ?: "Untitled Video"
                    val bucket = cursor.getString(bucketCol)?.takeIf { it.isNotBlank() }
                    val folder = bucket ?: dataPath?.let { File(it).parentFile?.name } ?: "Videos"

                    results.add(
                        MediaItemEntity(
                            id = stableId(contentUri.toString()),
                            uri = contentUri.toString(),
                            type = "video",
                            title = title,
                            artist = folder,
                            album = "Videos",
                            duration = cursor.getLong(durationCol).coerceAtLeast(0L),
                            size = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            mimeType = cursor.getString(mimeCol),
                            artworkUri = contentUri.toString(),
                            folder = folder,
                            dateAdded = cursor.getLong(addedCol) * 1000L,
                            dateModified = cursor.getLong(modifiedCol) * 1000L
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted
        }
        return results
    }

    private fun buildEntityFromDocumentUri(
        uri: Uri,
        folderOverride: String,
        knownName: String? = null,
        knownMime: String? = null,
        knownSize: Long = 0L
    ): MediaItemEntity? {
        var displayName = knownName
        var size = knownSize
        if (displayName.isNullOrBlank() || size <= 0L) {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && displayName.isNullOrBlank()) {
                            displayName = cursor.getString(nameIdx)
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && size <= 0L) {
                            size = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val mime = knownMime?.takeIf { it.isNotBlank() } ?: context.contentResolver.getType(uri) ?: ""
        val ext = displayName?.substringAfterLast('.', "")?.lowercase() ?: ""
        val isVideo = mime.startsWith("video/") || ext in supportedVideoExtensions
        val isAudio = mime.startsWith("audio/") || ext in supportedAudioExtensions
        if (!isVideo && !isAudio && mime.isNotBlank()) return null

        val type = if (isVideo) "video" else "audio"
        val fallbackName = displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
        var title = if (isVideo) {
            fallbackName?.let { FormatUtils.videoTitleFromFileName(it) }?.takeIf { it.isNotBlank() } ?: "Untitled Video"
        } else {
            fallbackName?.let { FormatUtils.cleanTitleFromFileName(it) } ?: "Untitled Media"
        }
        var artist = if (isVideo) folderOverride else "Unknown Artist"
        var album = if (isVideo) "Videos" else "Unknown Album"
        var duration = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            if (!isVideo) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
            } else if (fallbackName.isNullOrBlank()) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { duration = it }
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val now = System.currentTimeMillis()
        return MediaItemEntity(
            id = stableId(uri.toString()),
            uri = uri.toString(),
            type = type,
            title = title,
            artist = artist,
            album = album,
            duration = duration,
            size = size,
            mimeType = mime.ifBlank { null },
            artworkUri = if (isVideo) uri.toString() else null,
            folder = folderOverride,
            dateAdded = now,
            dateModified = now
        )
    }

    private fun stableId(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
