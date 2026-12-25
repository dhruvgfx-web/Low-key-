package com.example.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.model.CloudSyncStatus
import com.example.model.CloudTrack
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FolderScanResult(
    val folderLabel: String,
    val tracks: List<CloudTrack>
)

class LocalFolderScanner(private val context: Context) {

    private val audioExtensions = setOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "webm")

    suspend fun scanFolderTree(treeUri: Uri): Result<FolderScanResult> = withContext(Dispatchers.IO) {
        runCatching {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Provider may not support persistable permissions on temporary picks.
            }
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IllegalStateException("Unable to read the selected music folder.")
            val folderName = root.name ?: "Phone Music"
            val audioFiles = mutableListOf<DocumentFile>()
            collectAudioFiles(root, audioFiles, maxCount = 60, depth = 0)
            val tracks = audioFiles.mapNotNull { doc ->
                extractTrack(doc.uri, doc.name ?: "Track", folderName)
            }
            FolderScanResult(folderLabel = folderName, tracks = tracks)
        }
    }

    suspend fun scanPickedFiles(uris: List<Uri>): Result<FolderScanResult> = withContext(Dispatchers.IO) {
        runCatching {
            val tracks = uris.take(50).mapNotNull { uri ->
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                }
                val doc = DocumentFile.fromSingleUri(context, uri)
                extractTrack(uri, doc?.name ?: "Imported Audio", "Picked Files")
            }
            FolderScanResult(folderLabel = "Picked Files", tracks = tracks)
        }
    }

    suspend fun scanMediaStore(limit: Int = 50): Result<FolderScanResult> = withContext(Dispatchers.IO) {
        runCatching {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION
            )
            val tracks = mutableListOf<CloudTrack>()
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (cursor.moveToNext() && tracks.size < limit) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = Uri.withAppendedPath(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId.toString()
                    )
                    tracks.add(
                        CloudTrack(
                            title = cursor.getString(titleCol).orEmpty().ifBlank { "Phone Track" },
                            artist = cursor.getString(artistCol).orEmpty()
                                .takeUnless { it == "<unknown>" }.orEmpty().ifBlank { "Local Artist" },
                            album = cursor.getString(albumCol).orEmpty().ifBlank { "Device Library" },
                            genre = "Local",
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            source = TrackSource.LOCAL.name,
                            streamOrUri = contentUri.toString(),
                            localFolderLabel = "Device Music",
                            cloudSyncStatus = CloudSyncStatus.METADATA_ONLY.name,
                            externalId = "ms_$mediaId"
                        )
                    )
                }
            }
            FolderScanResult(folderLabel = "Device Music", tracks = tracks)
        }
    }

    private fun collectAudioFiles(
        dir: DocumentFile,
        out: MutableList<DocumentFile>,
        maxCount: Int,
        depth: Int
    ) {
        if (out.size >= maxCount || depth > 3) return
        val children = try {
            dir.listFiles()
        } catch (_: Exception) {
            return
        }
        for (file in children) {
            if (out.size >= maxCount) break
            if (file.isDirectory) {
                collectAudioFiles(file, out, maxCount, depth + 1)
            } else {
                val mime = file.type.orEmpty()
                val ext = file.name?.substringAfterLast('.', "").orEmpty().lowercase()
                if (mime.startsWith("audio/") || ext in audioExtensions) {
                    out.add(file)
                }
            }
        }
    }

    private fun extractTrack(uri: Uri, fallbackName: String, folderLabel: String): CloudTrack? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim().takeUnless { it.isNullOrBlank() }
                ?: fallbackName.substringBeforeLast('.').ifBlank { "Local Track" }
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim().takeUnless { it.isNullOrBlank() } ?: "Local Artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim().orEmpty().ifBlank { folderLabel }
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.trim().orEmpty().ifBlank { "Local" }
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            CloudTrack(
                title = title.take(200),
                artist = artist.take(160),
                album = album.take(200),
                genre = genre.take(80),
                durationMs = durationMs.coerceIn(0L, 86400000L),
                source = TrackSource.LOCAL.name,
                streamOrUri = uri.toString(),
                localFolderLabel = folderLabel.take(120),
                cloudSyncStatus = CloudSyncStatus.METADATA_ONLY.name,
                externalId = uri.toString().hashCode().toString()
            )
        } catch (_: Exception) {
            CloudTrack(
                title = fallbackName.substringBeforeLast('.').ifBlank { "Audio File" }.take(200),
                artist = "Local Artist",
                album = folderLabel.take(200),
                genre = "Local",
                durationMs = 0L,
                source = TrackSource.LOCAL.name,
                streamOrUri = uri.toString(),
                localFolderLabel = folderLabel.take(120),
                cloudSyncStatus = CloudSyncStatus.METADATA_ONLY.name,
                externalId = uri.toString().hashCode().toString()
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
