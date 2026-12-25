package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.model.ImageOutputFormat
import com.example.data.model.VideoClip
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AudioMeta(
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
)

data class ImageMeta(
    val displayName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
)

data class StorageStats(
    val deviceFreeBytes: Long,
    val deviceTotalBytes: Long,
    val appCacheBytes: Long,
    val tempExportsBytes: Long,
    val appFilesBytes: Long,
)

object MediaUtils {

    private val SUPPORTED_VIDEO_MIME_PREFIXES = listOf("video/")
    private val SUPPORTED_AUDIO_MIME_PREFIXES = listOf("audio/")
    private val SUPPORTED_IMAGE_MIME_PREFIXES = listOf("image/")

    fun tryTakePersistableReadPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    fun isUriReadable(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val path = uri.path ?: return false
                File(path).let { it.exists() && it.canRead() }
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
    }

    fun queryDisplayName(context: Context, uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: fallback
    }

    fun queryFileSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) cursor.getLong(idx) else 0L
                } else {
                    0L
                }
            } ?: 0L
        }.getOrDefault(0L)
    }

    fun inspectVideo(context: Context, uri: Uri): Result<VideoClip> {
        return runCatching {
            val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
            if (SUPPORTED_VIDEO_MIME_PREFIXES.none { mimeType.startsWith(it, ignoreCase = true) } &&
                mimeType != "application/octet-stream"
            ) {
                throw IllegalArgumentException("Unsupported video format: $mimeType")
            }

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val rawWidth = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull() ?: 0
                val rawHeight = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
                )?.toIntOrNull() ?: 0
                val width = if (rotation == 90 || rotation == 270) rawHeight else rawWidth
                val height = if (rotation == 90 || rotation == 270) rawWidth else rawHeight
                if (durationMs <= 0L) {
                    throw IllegalArgumentException("Unable to read video duration. File may be corrupted or unsupported.")
                }
                val name = queryDisplayName(context, uri, "video.mp4")
                val size = queryFileSize(context, uri)
                VideoClip(
                    uriString = uri.toString(),
                    displayName = name,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    sizeBytes = size,
                    mimeType = mimeType,
                    trimStartMs = 0L,
                    trimEndMs = durationMs,
                    isAccessible = true,
                )
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    fun inspectAudio(context: Context, uri: Uri): Result<AudioMeta> {
        return runCatching {
            val mimeType = context.contentResolver.getType(uri) ?: "audio/mpeg"
            if (SUPPORTED_AUDIO_MIME_PREFIXES.none { mimeType.startsWith(it, ignoreCase = true) } &&
                mimeType != "application/octet-stream"
            ) {
                throw IllegalArgumentException("Unsupported audio format: $mimeType")
            }
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                if (durationMs <= 0L) {
                    throw IllegalArgumentException("Unable to read audio track duration.")
                }
                AudioMeta(
                    displayName = queryDisplayName(context, uri, "audio_track.mp3"),
                    durationMs = durationMs,
                    sizeBytes = queryFileSize(context, uri),
                )
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    fun inspectImage(context: Context, uri: Uri): Result<ImageMeta> {
        return runCatching {
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (SUPPORTED_IMAGE_MIME_PREFIXES.none { mimeType.startsWith(it, ignoreCase = true) } &&
                mimeType != "application/octet-stream"
            ) {
                throw IllegalArgumentException("Unsupported image format: $mimeType")
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: throw IllegalArgumentException("Unable to open image file.")

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IllegalArgumentException("Image could not be decoded. Format may be unsupported.")
            }
            ImageMeta(
                displayName = queryDisplayName(context, uri, "photo.jpg"),
                width = bounds.outWidth,
                height = bounds.outHeight,
                sizeBytes = queryFileSize(context, uri),
            )
        }
    }

    fun getExportsCacheDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun saveVideoToGallery(
        context: Context,
        sourceFile: File,
        displayName: String,
    ): Result<Pair<String, String>> {
        return runCatching {
            val safeName = sanitizeFileName(displayName).let {
                if (it.endsWith(".mp4", ignoreCase = true)) it else "$it.mp4"
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/AjmeriEditor",
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create MediaStore entry for exported video.")
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not open output stream for video export.")
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                Pair(itemUri.toString(), "Movies/AjmeriEditor/$safeName")
            } else {
                val providerUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    sourceFile,
                )
                Pair(providerUri.toString(), "App Cache/exports/$safeName")
            }
        }
    }

    fun saveImageBytesToGallery(
        context: Context,
        bytes: ByteArray,
        displayName: String,
        format: ImageOutputFormat,
    ): Result<Pair<String, String>> {
        return runCatching {
            val baseName = sanitizeFileName(displayName)
            val safeName = if (baseName.endsWith(".${format.extension}", ignoreCase = true)) {
                baseName
            } else {
                "$baseName.${format.extension}"
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/AjmeriEditor",
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create MediaStore entry for image.")
                resolver.openOutputStream(itemUri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw IllegalStateException("Could not open output stream for image.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                Pair(itemUri.toString(), "Pictures/AjmeriEditor/$safeName")
            } else {
                val exportFile = File(getExportsCacheDir(context), safeName)
                exportFile.writeBytes(bytes)
                val providerUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    exportFile,
                )
                Pair(providerUri.toString(), "App Cache/exports/$safeName")
            }
        }
    }

    fun shareMedia(context: Context, uriString: String, mimeType: String, title: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun computeStorageStats(context: Context): StorageStats {
        val statFs = StatFs(context.filesDir.absolutePath)
        val freeBytes = statFs.availableBytes
        val totalBytes = statFs.totalBytes
        val cacheBytes = dirSizeBytes(context.cacheDir)
        val tempExportsBytes = dirSizeBytes(File(context.cacheDir, "exports"))
        val filesBytes = dirSizeBytes(context.filesDir)
        return StorageStats(
            deviceFreeBytes = freeBytes,
            deviceTotalBytes = totalBytes,
            appCacheBytes = cacheBytes,
            tempExportsBytes = tempExportsBytes,
            appFilesBytes = filesBytes,
        )
    }

    fun clearTemporaryCache(context: Context): Long {
        val before = dirSizeBytes(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        val after = dirSizeBytes(context.cacheDir)
        return (before - after).coerceAtLeast(0L)
    }

    private fun dirSizeBytes(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSizeBytes(it) } ?: 0L
    }

    fun formatDurationMs(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val minutes = totalSec / 60L
        val seconds = totalSec % 60L
        val tenths = (ms.coerceAtLeast(0L) % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }

    fun formatShortDurationMs(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatDate(timestampMs: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return fmt.format(Date(timestampMs))
    }

    fun sanitizeFileName(raw: String): String {
        val trimmed = raw.trim().ifEmpty { "ajmeri_export" }
        return trimmed.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}
