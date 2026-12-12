package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PreparedVideo(
    val mediaUri: String,
    val thumbnailUri: String?,
    val durationMs: Long
)

class MediaStorageHelper(private val context: Context) {

    private val mediaDir: File
        get() = File(context.filesDir, "media").apply { mkdirs() }

    private val cameraCacheDir: File
        get() = File(context.cacheDir, "camera").apply { mkdirs() }

    fun createCameraImageUri(): Uri {
        val file = File(cameraCacheDir, "cam_photo_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun createCameraVideoUri(): Uri {
        val file = File(cameraCacheDir, "cam_video_${UUID.randomUUID()}.mp4")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun isVideoUri(uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri) ?: ""
        if (mime.startsWith("video/")) return true
        val path = uri.toString().lowercase()
        return path.endsWith(".mp4") || path.endsWith(".mov") || path.endsWith(".mkv") || path.endsWith(".webm")
    }

    suspend fun persistPhoto(sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(mediaDir, "photo_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected photo")
            Uri.fromFile(dest).toString()
        }
    }

    suspend fun persistVideo(sourceUri: Uri): Result<PreparedVideo> = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(mediaDir, "video_${UUID.randomUUID()}.mp4")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected video")

            var durationMs = 0L
            var thumbUri: String? = null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(dest.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val thumbFile = File(mediaDir, "thumb_${UUID.randomUUID()}.jpg")
                    FileOutputStream(thumbFile).use { out ->
                        frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    frame.recycle()
                    thumbUri = Uri.fromFile(thumbFile).toString()
                }
            } catch (_: Exception) {
                // Keep video playable even if thumbnail extraction fails
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            PreparedVideo(
                mediaUri = Uri.fromFile(dest).toString(),
                thumbnailUri = thumbUri,
                durationMs = durationMs
            )
        }
    }

    suspend fun extractDurationMs(sourceUri: Uri): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, sourceUri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }

    fun formatFileSize(uriString: String?): String {
        if (uriString.isNullOrBlank()) return ""
        return try {
            val uri = Uri.parse(uriString)
            val bytes = if (uri.scheme == "file") {
                uri.path?.let { File(it).length() } ?: 0L
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }
            when {
                bytes <= 0L -> ""
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                else -> "%.1f MB".format(bytes / (1024f * 1024f))
            }
        } catch (_: Exception) {
            ""
        }
    }
}
