package com.example.data.model

object ExportPresets {

    val ORIGINAL = VideoExportPreset(
        id = "original",
        name = "Original",
        platformLabel = "Source Match",
        aspectLabel = "Auto",
        width = 0,
        height = 0,
        bitrateMbps = 8.0f,
        frameRate = 30,
        fitMode = AspectFitMode.FIT,
        isOriginal = true,
    )

    val REELS_TIKTOK = VideoExportPreset(
        id = "reels_tiktok",
        name = "Reels / TikTok",
        platformLabel = "Shorts & Vertical",
        aspectLabel = "9:16",
        width = 1080,
        height = 1920,
        bitrateMbps = 10.0f,
        frameRate = 30,
        fitMode = AspectFitMode.FIT,
    )

    val YOUTUBE_1080P = VideoExportPreset(
        id = "youtube_1080p",
        name = "YouTube HD",
        platformLabel = "Landscape Full HD",
        aspectLabel = "16:9",
        width = 1920,
        height = 1080,
        bitrateMbps = 8.0f,
        frameRate = 30,
        fitMode = AspectFitMode.FIT,
    )

    val YOUTUBE_4K = VideoExportPreset(
        id = "youtube_4k",
        name = "YouTube 4K",
        platformLabel = "Ultra HD Export",
        aspectLabel = "16:9",
        width = 3840,
        height = 2160,
        bitrateMbps = 24.0f,
        frameRate = 30,
        fitMode = AspectFitMode.FIT,
    )

    val INSTAGRAM_SQUARE = VideoExportPreset(
        id = "ig_square",
        name = "Instagram Feed",
        platformLabel = "Square Post",
        aspectLabel = "1:1",
        width = 1080,
        height = 1080,
        bitrateMbps = 6.0f,
        frameRate = 30,
        fitMode = AspectFitMode.CROP,
    )

    val INSTAGRAM_PORTRAIT = VideoExportPreset(
        id = "ig_portrait",
        name = "Instagram 4:5",
        platformLabel = "Tall Feed Post",
        aspectLabel = "4:5",
        width = 1080,
        height = 1350,
        bitrateMbps = 7.0f,
        frameRate = 30,
        fitMode = AspectFitMode.CROP,
    )

    val WHATSAPP_COMPACT = VideoExportPreset(
        id = "whatsapp_720p",
        name = "WhatsApp Status",
        platformLabel = "Compact Fast Share",
        aspectLabel = "9:16",
        width = 720,
        height = 1280,
        bitrateMbps = 2.5f,
        frameRate = 24,
        fitMode = AspectFitMode.FIT,
    )

    val X_STANDARD = VideoExportPreset(
        id = "x_720p",
        name = "X / Messenger",
        platformLabel = "Mobile Standard",
        aspectLabel = "16:9",
        width = 1280,
        height = 720,
        bitrateMbps = 4.0f,
        frameRate = 30,
        fitMode = AspectFitMode.FIT,
    )

    val CUSTOM = VideoExportPreset(
        id = "custom",
        name = "Custom",
        platformLabel = "Manual Controls",
        aspectLabel = "Custom",
        width = 1080,
        height = 1920,
        bitrateMbps = 8.0f,
        frameRate = 30,
        fitMode = AspectFitMode.FIT,
        isCustom = true,
    )

    val videoPresets: List<VideoExportPreset> = listOf(
        REELS_TIKTOK,
        YOUTUBE_1080P,
        INSTAGRAM_SQUARE,
        INSTAGRAM_PORTRAIT,
        WHATSAPP_COMPACT,
        YOUTUBE_4K,
        X_STANDARD,
        ORIGINAL,
        CUSTOM,
    )

    fun findVideoPreset(id: String): VideoExportPreset =
        videoPresets.firstOrNull { it.id == id } ?: REELS_TIKTOK

    val PHOTO_ORIGINAL = PhotoExportPreset(
        id = "photo_original",
        name = "Original",
        aspectLabel = "Auto",
        width = 0,
        height = 0,
        isOriginal = true,
    )

    val PHOTO_IG_SQUARE = PhotoExportPreset(
        id = "photo_ig_square",
        name = "IG Square",
        aspectLabel = "1:1",
        width = 1080,
        height = 1080,
    )

    val PHOTO_IG_PORTRAIT = PhotoExportPreset(
        id = "photo_ig_portrait",
        name = "IG Portrait",
        aspectLabel = "4:5",
        width = 1080,
        height = 1350,
    )

    val PHOTO_STORY = PhotoExportPreset(
        id = "photo_story",
        name = "Story / Cover",
        aspectLabel = "9:16",
        width = 1080,
        height = 1920,
    )

    val PHOTO_YT_THUMB = PhotoExportPreset(
        id = "photo_yt_thumb",
        name = "YT Thumbnail",
        aspectLabel = "16:9",
        width = 1280,
        height = 720,
    )

    val PHOTO_WEB_HD = PhotoExportPreset(
        id = "photo_web_hd",
        name = "HD Share",
        aspectLabel = "16:9",
        width = 1920,
        height = 1080,
    )

    val photoPresets: List<PhotoExportPreset> = listOf(
        PHOTO_ORIGINAL,
        PHOTO_IG_SQUARE,
        PHOTO_IG_PORTRAIT,
        PHOTO_STORY,
        PHOTO_YT_THUMB,
        PHOTO_WEB_HD,
    )

    fun findPhotoPreset(id: String): PhotoExportPreset =
        photoPresets.firstOrNull { it.id == id } ?: PHOTO_ORIGINAL

    fun estimateVideoSizeBytes(
        durationMs: Long,
        videoBitrateMbps: Float,
        includeAudio: Boolean,
    ): Long {
        if (durationMs <= 0L) return 0L
        val audioBps = if (includeAudio) 128_000.0 else 0.0
        val totalBps = videoBitrateMbps * 1_000_000.0 + audioBps
        val seconds = durationMs / 1000.0
        return ((totalBps / 8.0) * seconds).toLong().coerceAtLeast(1024L)
    }

    val overlayColorPalette: List<Int> = listOf(
        0xFFFFFFFF.toInt(), // White
        0xFF0B1A33.toInt(), // Deep Navy
        0xFF0066FF.toInt(), // Electric Blue
        0xFFFACC15.toInt(), // Yellow
        0xFFEF4444.toInt(), // Red
        0xFF10B981.toInt(), // Emerald
        0xFF38BDF8.toInt(), // Sky
        0xFFF97316.toInt(), // Orange
    )
}
