package com.example.data.model

import androidx.annotation.ColorInt
import java.util.UUID

enum class ProjectType(val storageValue: String) {
    VIDEO("VIDEO"),
    PHOTO("PHOTO");

    companion object {
        fun fromStorage(value: String): ProjectType =
            entries.firstOrNull { it.storageValue == value } ?: VIDEO
    }
}

enum class AspectFitMode(val label: String) {
    FIT("Fit (Pad)"),
    CROP("Fill (Crop)"),
}

data class VideoExportPreset(
    val id: String,
    val name: String,
    val platformLabel: String,
    val aspectLabel: String,
    val width: Int,
    val height: Int,
    val bitrateMbps: Float,
    val frameRate: Int,
    val fitMode: AspectFitMode = AspectFitMode.FIT,
    val isOriginal: Boolean = false,
    val isCustom: Boolean = false,
) {
    val bitrateBps: Int get() = (bitrateMbps * 1_000_000f).toInt().coerceAtLeast(500_000)

    val resolutionSummary: String
        get() = if (isOriginal) "Source" else "${width}×${height}"
}

data class PhotoExportPreset(
    val id: String,
    val name: String,
    val aspectLabel: String,
    val width: Int,
    val height: Int,
    val isOriginal: Boolean = false,
)

data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val mimeType: String = "video/mp4",
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val isAccessible: Boolean = true,
) {
    val trimmedDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)
}

data class AudioTrackConfig(
    val uriString: String? = null,
    val displayName: String = "",
    val durationMs: Long = 0L,
    val volume: Float = 1.0f, // 0f..2f (0%..200%)
    val loopToMatchVideo: Boolean = true,
    val isAccessible: Boolean = true,
)

data class TextOverlayConfig(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "Sample Text",
    val fontSizeSp: Float = 28f,
    @ColorInt val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val hasBackgroundPill: Boolean = true,
    val normalizedX: Float = 0.5f, // 0f (left) .. 1f (right)
    val normalizedY: Float = 0.80f, // 0f (top) .. 1f (bottom)
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
)

data class VideoProjectPayload(
    val clips: List<VideoClip> = emptyList(),
    val removeOriginalAudio: Boolean = false,
    val originalAudioVolume: Float = 1.0f,
    val addedAudio: AudioTrackConfig = AudioTrackConfig(),
    val textOverlays: List<TextOverlayConfig> = emptyList(),
    val selectedPresetId: String = ExportPresets.REELS_TIKTOK.id,
    val customWidth: Int = 1080,
    val customHeight: Int = 1920,
    val customBitrateMbps: Float = 8.0f,
    val customFitMode: AspectFitMode = AspectFitMode.FIT,
)

data class PhotoTextOverlay(
    val enabled: Boolean = false,
    val text: String = "",
    val fontSizeSp: Float = 36f,
    @ColorInt val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val hasBackgroundPill: Boolean = true,
    val normalizedX: Float = 0.5f,
    val normalizedY: Float = 0.82f,
)

data class PhotoEditState(
    val sourceUriString: String? = null,
    val displayName: String = "",
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val cropAspectLabel: String = "Free",
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f, // -100..100
    val contrast: Float = 0f, // -100..100
    val targetWidth: Int = 0, // 0 means natural cropped size
    val targetHeight: Int = 0,
    val lockAspectRatio: Boolean = true,
    val textOverlay: PhotoTextOverlay = PhotoTextOverlay(),
    val outputFormat: ImageOutputFormat = ImageOutputFormat.JPG,
    val jpgQuality: Int = 92,
    val selectedPresetId: String = ExportPresets.PHOTO_ORIGINAL.id,
)

enum class ImageOutputFormat(val label: String, val extension: String, val mimeType: String) {
    JPG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
}

enum class BatchResizeMode(val label: String) {
    ORIGINAL("Keep Original"),
    MAX_EDGE("Max Edge (px)"),
    SCALE_PERCENT("Scale (%)"),
    PRESET("Platform Preset"),
}

data class BatchPhotoItem(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val originalWidth: Int,
    val originalHeight: Int,
    val sizeBytes: Long,
    val status: BatchItemStatus = BatchItemStatus.PENDING,
    val errorMessage: String? = null,
)

enum class BatchItemStatus {
    PENDING,
    PROCESSING,
    DONE,
    FAILED,
}

data class BatchPhotoSettings(
    val brightness: Float = 0f, // -100..100
    val contrast: Float = 0f, // -100..100
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val resizeMode: BatchResizeMode = BatchResizeMode.MAX_EDGE,
    val maxEdgePx: Int = 1080,
    val scalePercent: Int = 75,
    val presetId: String = ExportPresets.PHOTO_IG_SQUARE.id,
    val outputFormat: ImageOutputFormat = ImageOutputFormat.JPG,
    val jpgQuality: Int = 90,
    val filePrefix: String = "ajmeri_batch_",
)

data class BatchResultSummary(
    val totalCount: Int,
    val succeededCount: Int,
    val failedCount: Int,
    val totalOutputBytes: Long,
    val failedDetails: List<String>,
)

data class VideoExportOutput(
    val displayName: String,
    val savedLocation: String,
    val shareUriString: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val resolutionLabel: String,
    val bitrateMbps: Float,
    val presetName: String,
)
