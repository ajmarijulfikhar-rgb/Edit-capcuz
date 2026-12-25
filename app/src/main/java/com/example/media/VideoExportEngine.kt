package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.OverlaySettings
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.data.model.AspectFitMode
import com.example.data.model.ExportPresets
import com.example.data.model.TextOverlayConfig
import com.example.data.model.VideoExportOutput
import com.example.data.model.VideoProjectPayload
import java.io.File
import kotlin.math.abs

@OptIn(UnstableApi::class)
class VideoExportEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    fun resolveOutputSpec(payload: VideoProjectPayload): Triple<Int, Int, Float> {
        val preset = ExportPresets.findVideoPreset(payload.selectedPresetId)
        return when {
            preset.isCustom -> Triple(
                ensureEven(payload.customWidth.coerceIn(320, 3840)),
                ensureEven(payload.customHeight.coerceIn(320, 3840)),
                payload.customBitrateMbps.coerceIn(1f, 30f),
            )
            preset.isOriginal -> {
                val first = payload.clips.firstOrNull()
                if (first != null && first.width > 0 && first.height > 0) {
                    val maxEdge = maxOf(first.width, first.height)
                    val scale = if (maxEdge > 1920) 1920f / maxEdge else 1f
                    Triple(
                        ensureEven((first.width * scale).toInt()),
                        ensureEven((first.height * scale).toInt()),
                        preset.bitrateMbps,
                    )
                } else {
                    Triple(0, 0, preset.bitrateMbps)
                }
            }
            else -> Triple(ensureEven(preset.width), ensureEven(preset.height), preset.bitrateMbps)
        }
    }

    fun startExport(
        projectName: String,
        payload: VideoProjectPayload,
        onProgress: (percent: Int) -> Unit,
        onCompleted: (VideoExportOutput) -> Unit,
        onError: (String) -> Unit,
    ) {
        cancel()

        val validClips = payload.clips.filter { MediaUtils.isUriReadable(context, it.uriString) }
        if (validClips.isEmpty()) {
            onError("No accessible video clips found. Please import or relink a video first.")
            return
        }

        val preset = ExportPresets.findVideoPreset(payload.selectedPresetId)
        val (targetW, targetH, bitrateMbps) = resolveOutputSpec(payload)
        val fitMode = if (preset.isCustom) payload.customFitMode else preset.fitMode
        val totalDurationMs = validClips.sumOf { it.trimmedDurationMs }.coerceAtLeast(500L)

        // Build video effects (presentation preset + timed text overlays)
        val videoEffects = mutableListOf<Effect>()
        if (targetW > 0 && targetH > 0) {
            val layout = when (fitMode) {
                AspectFitMode.FIT -> Presentation.LAYOUT_SCALE_TO_FIT
                AspectFitMode.CROP -> Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            }
            videoEffects.add(Presentation.createForWidthAndHeight(targetW, targetH, layout))
        }

        val activeOverlays = payload.textOverlays.filter { it.text.isNotBlank() && it.endMs > it.startMs }
        if (activeOverlays.isNotEmpty()) {
            val textureOverlays = mutableListOf<TextureOverlay>()
            val refHeight = if (targetH > 0) targetH else (validClips.first().height.takeIf { it > 0 } ?: 1080)
            activeOverlays.forEach { overlay ->
                val bmp = renderTextOverlayBitmap(overlay, refHeight)
                val ndcX = (overlay.normalizedX.coerceIn(0f, 1f) * 2f) - 1f
                // Android video NDC y: +1 is top, -1 is bottom
                val ndcY = 1f - (overlay.normalizedY.coerceIn(0f, 1f) * 2f)
                val startUs = overlay.startMs.coerceAtLeast(0L) * 1000L
                val endUs = overlay.endMs.coerceAtLeast(overlay.startMs + 100L) * 1000L

                val visibleSettings = StaticOverlaySettings.Builder()
                    .setBackgroundFrameAnchor(ndcX, ndcY)
                    .setAlphaScale(1f)
                    .build()
                val hiddenSettings = StaticOverlaySettings.Builder()
                    .setBackgroundFrameAnchor(ndcX, ndcY)
                    .setAlphaScale(0f)
                    .build()

                val bitmapOverlay = object : BitmapOverlay() {
                    override fun getBitmap(presentationTimeUs: Long): Bitmap = bmp

                    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                        return if (presentationTimeUs in startUs..endUs) visibleSettings else hiddenSettings
                    }
                }
                textureOverlays.add(bitmapOverlay)
            }
            videoEffects.add(OverlayEffect(textureOverlays))
        }

        // Original audio processor list (when keeping original audio and adjusting volume)
        val shouldRemoveOrigAudio = payload.removeOriginalAudio || payload.originalAudioVolume <= 0.01f
        val videoAudioProcessors = if (!shouldRemoveOrigAudio && abs(payload.originalAudioVolume - 1f) > 0.02f) {
            listOf<AudioProcessor>(VolumeAudioProcessor(payload.originalAudioVolume))
        } else {
            emptyList()
        }

        // Build clip sequence
        val editedVideoItems = validClips.map { clip ->
            val clipping = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(clip.trimStartMs.coerceIn(0L, (clip.durationMs - 100L).coerceAtLeast(0L)))
                .setEndPositionMs(clip.trimEndMs.coerceIn(100L, clip.durationMs.coerceAtLeast(100L)))
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(clip.uriString))
                .setClippingConfiguration(clipping)
                .build()
            EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(shouldRemoveOrigAudio)
                .setEffects(Effects(videoAudioProcessors, emptyList()))
                .build()
        }

        val videoSequence = if (shouldRemoveOrigAudio) {
            EditedMediaItemSequence.withVideoFrom(editedVideoItems)
        } else {
            EditedMediaItemSequence.withAudioAndVideoFrom(editedVideoItems)
        }

        val sequences = mutableListOf(videoSequence)

        // Optional added external background audio track
        val addedAudio = payload.addedAudio
        if (!addedAudio.uriString.isNullOrBlank() &&
            MediaUtils.isUriReadable(context, addedAudio.uriString) &&
            addedAudio.volume > 0.01f
        ) {
            val audioProcessors = if (abs(addedAudio.volume - 1f) > 0.02f) {
                listOf<AudioProcessor>(VolumeAudioProcessor(addedAudio.volume))
            } else {
                emptyList()
            }
            val audioMediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(addedAudio.uriString))
            if (!addedAudio.loopToMatchVideo && addedAudio.durationMs > totalDurationMs) {
                audioMediaItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0L)
                        .setEndPositionMs(totalDurationMs)
                        .build()
                )
            }
            val editedAudio = EditedMediaItem.Builder(audioMediaItemBuilder.build())
                .setEffects(Effects(audioProcessors, emptyList()))
                .build()
            val audioSeq = EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
                .buildUpon()
                .setIsLooping(addedAudio.loopToMatchVideo)
                .build()
            sequences.add(audioSeq)
        }

        val composition = Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val outputFileName = "${MediaUtils.sanitizeFileName(projectName)}_${System.currentTimeMillis()}.mp4"
        val tempOutputFile = File(MediaUtils.getExportsCacheDir(context), outputFileName)
        if (tempOutputFile.exists()) tempOutputFile.delete()

        val videoEncoderSettings = VideoEncoderSettings.Builder()
            .setBitrate((bitrateMbps * 1_000_000f).toInt().coerceAtLeast(500_000))
            .build()
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(videoEncoderSettings)
            .build()

        val resolutionLabel = if (targetW > 0 && targetH > 0) "${targetW}×${targetH}" else "Source"

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                stopPolling()
                activeTransformer = null
                onProgress(100)
                val savedResult = MediaUtils.saveVideoToGallery(context, tempOutputFile, outputFileName)
                savedResult.fold(
                    onSuccess = { (shareUri, location) ->
                        val size = if (tempOutputFile.exists()) tempOutputFile.length() else exportResult.fileSizeBytes
                        onCompleted(
                            VideoExportOutput(
                                displayName = outputFileName,
                                savedLocation = location,
                                shareUriString = shareUri,
                                fileSizeBytes = size.coerceAtLeast(0L),
                                durationMs = exportResult.durationMs.takeIf { it > 0L } ?: totalDurationMs,
                                resolutionLabel = resolutionLabel,
                                bitrateMbps = bitrateMbps,
                                presetName = preset.name,
                            )
                        )
                    },
                    onFailure = { err ->
                        onError("Video rendered but failed to save to Gallery: ${err.message ?: "Unknown error"}")
                    },
                )
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException,
            ) {
                stopPolling()
                activeTransformer = null
                if (tempOutputFile.exists()) tempOutputFile.delete()
                onError(
                    "Export failed (${exportException.errorCodeName}): ${exportException.message ?: "Unsupported format or codec on this device."}"
                )
            }
        }

        try {
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()
            activeTransformer = transformer
            transformer.start(composition, tempOutputFile.absolutePath)
            startPolling(transformer, onProgress)
        } catch (e: Exception) {
            stopPolling()
            activeTransformer = null
            onError("Could not start video export: ${e.message ?: "Unknown error"}")
        }
    }

    fun cancel() {
        stopPolling()
        activeTransformer?.let {
            runCatching { it.cancel() }
        }
        activeTransformer = null
    }

    private fun startPolling(transformer: Transformer, onProgress: (Int) -> Unit) {
        val progressHolder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                val current = activeTransformer ?: return
                val state = current.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun renderTextOverlayBitmap(config: TextOverlayConfig, referenceHeight: Int): Bitmap {
        val scaleFactor = (referenceHeight / 720f).coerceIn(0.8f, 3.5f)
        val textSizePx = (config.fontSizeSp * scaleFactor).coerceIn(22f, 220f)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.colorArgb
            textSize = textSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            if (!config.hasBackgroundPill) {
                setShadowLayer(textSizePx * 0.14f, 0f, textSizePx * 0.05f, 0xCC000000.toInt())
            }
        }

        val lines = config.text.split("\n").ifEmpty { listOf(config.text) }
        val maxLineWidth = lines.maxOf { textPaint.measureText(it) }.coerceAtLeast(16f)
        val fm = textPaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.15f
        val totalTextHeight = lineHeight * lines.size

        val padX = if (config.hasBackgroundPill) textSizePx * 0.65f else textSizePx * 0.25f
        val padY = if (config.hasBackgroundPill) textSizePx * 0.35f else textSizePx * 0.2f

        val bmpWidth = (maxLineWidth + padX * 2f).toInt().coerceIn(8, 2048)
        val bmpHeight = (totalTextHeight + padY * 2f).toInt().coerceIn(8, 1024)

        val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (config.hasBackgroundPill) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB80B1A33.toInt() // Deep navy translucent pill
            }
            val radius = (textSizePx * 0.35f).coerceAtMost(bmpHeight / 2f)
            canvas.drawRoundRect(RectF(0f, 0f, bmpWidth.toFloat(), bmpHeight.toFloat()), radius, radius, bgPaint)
        }

        lines.forEachIndexed { idx, line ->
            val baseline = padY + (idx * lineHeight) - fm.ascent + (lineHeight - (fm.descent - fm.ascent)) * 0.5f
            canvas.drawText(line, bmpWidth / 2f, baseline, textPaint)
        }
        return bitmap
    }

    private fun ensureEven(value: Int): Int {
        val clamped = value.coerceAtLeast(2)
        return if (clamped % 2 == 0) clamped else clamped - 1
    }
}
