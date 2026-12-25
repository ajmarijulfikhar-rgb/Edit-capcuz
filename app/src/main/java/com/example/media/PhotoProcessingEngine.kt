package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchPhotoItem
import com.example.data.model.BatchPhotoSettings
import com.example.data.model.BatchResizeMode
import com.example.data.model.BatchResultSummary
import com.example.data.model.ExportPresets
import com.example.data.model.ImageOutputFormat
import com.example.data.model.PhotoEditState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PhotoExportResult(
    val displayName: String,
    val savedLocation: String,
    val shareUriString: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val format: ImageOutputFormat,
)

class PhotoProcessingEngine(private val context: Context) {

    /**
     * Loads a memory-safe bitmap with EXIF orientation normalized.
     */
    fun decodeSampledBitmap(uri: Uri, maxDimension: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: throw IllegalArgumentException("Could not open image stream.")

        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) {
            throw IllegalArgumentException("Unsupported or corrupted image file.")
        }

        var inSampleSize = 1
        while (max(srcW / inSampleSize, srcH / inSampleSize) > maxDimension * 1.5f) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalArgumentException("Failed to decode image.")

        val exifRotation = readExifRotation(uri)
        if (exifRotation == 0) return decoded

        val matrix = Matrix().apply { postRotate(exifRotation.toFloat()) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    private fun readExifRotation(uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    fun renderPreview(state: PhotoEditState, maxEdge: Int = 1080): Bitmap? {
        val uriString = state.sourceUriString ?: return null
        return runCatching {
            val base = decodeSampledBitmap(Uri.parse(uriString), maxEdge)
            val result = applyEdits(base, state, allowFullResize = false, maxPreviewEdge = maxEdge)
            if (result !== base) base.recycle()
            result
        }.getOrNull()
    }

    fun exportPhoto(state: PhotoEditState, fileName: String): Result<PhotoExportResult> {
        val uriString = state.sourceUriString
            ?: return Result.failure(IllegalArgumentException("No photo selected."))
        return runCatching {
            val maxDecode = maxOf(
                2400,
                state.targetWidth.coerceAtMost(4096),
                state.targetHeight.coerceAtMost(4096),
            )
            val base = decodeSampledBitmap(Uri.parse(uriString), maxDecode)
            val processed = applyEdits(base, state, allowFullResize = true, maxPreviewEdge = 4096)
            if (processed !== base) base.recycle()

            val outW = processed.width
            val outH = processed.height
            val bytes = compressBitmap(processed, state.outputFormat, state.jpgQuality)
            processed.recycle()

            val saved = MediaUtils.saveImageBytesToGallery(
                context = context,
                bytes = bytes,
                displayName = fileName,
                format = state.outputFormat,
            ).getOrThrow()

            PhotoExportResult(
                displayName = "${MediaUtils.sanitizeFileName(fileName)}.${state.outputFormat.extension}",
                savedLocation = saved.second,
                shareUriString = saved.first,
                width = outW,
                height = outH,
                sizeBytes = bytes.size.toLong(),
                format = state.outputFormat,
            )
        }
    }

    fun renderBatchPreview(uriString: String, settings: BatchPhotoSettings, maxEdge: Int = 900): Bitmap? {
        return runCatching {
            val base = decodeSampledBitmap(Uri.parse(uriString), maxEdge)
            val transformed = applyTransform(
                source = base,
                rotationDegrees = settings.rotationDegrees,
                flipH = settings.flipHorizontal,
                flipV = settings.flipVertical,
            )
            if (transformed !== base) base.recycle()

            val resized = applyBatchResize(transformed, settings, capForPreview = true, maxPreviewEdge = maxEdge)
            if (resized !== transformed) transformed.recycle()

            val adjusted = applyColorAdjustments(resized, settings.brightness, settings.contrast)
            if (adjusted !== resized) resized.recycle()
            adjusted
        }.getOrNull()
    }

    suspend fun processBatch(
        items: List<BatchPhotoItem>,
        settings: BatchPhotoSettings,
        isCancelled: () -> Boolean,
        onItemUpdate: (index: Int, status: BatchItemStatus, error: String?) -> Unit,
    ): BatchResultSummary = withContext(Dispatchers.IO) {
        var succeeded = 0
        var failed = 0
        var totalBytes = 0L
        val errors = mutableListOf<String>()

        items.forEachIndexed { index, item ->
            if (isCancelled()) return@forEachIndexed
            onItemUpdate(index, BatchItemStatus.PROCESSING, null)
            try {
                val base = decodeSampledBitmap(Uri.parse(item.uriString), 3200)
                val transformed = applyTransform(
                    source = base,
                    rotationDegrees = settings.rotationDegrees,
                    flipH = settings.flipHorizontal,
                    flipV = settings.flipVertical,
                )
                if (transformed !== base) base.recycle()

                val resized = applyBatchResize(transformed, settings, capForPreview = false, maxPreviewEdge = 4096)
                if (resized !== transformed) transformed.recycle()

                val adjusted = applyColorAdjustments(resized, settings.brightness, settings.contrast)
                if (adjusted !== resized) resized.recycle()

                val bytes = compressBitmap(adjusted, settings.outputFormat, settings.jpgQuality)
                adjusted.recycle()

                val baseFileName = item.displayName.substringBeforeLast('.')
                val outName = "${settings.filePrefix.trim()}${baseFileName}_${index + 1}"
                MediaUtils.saveImageBytesToGallery(
                    context = context,
                    bytes = bytes,
                    displayName = outName,
                    format = settings.outputFormat,
                ).getOrThrow()

                totalBytes += bytes.size.toLong()
                succeeded++
                onItemUpdate(index, BatchItemStatus.DONE, null)
            } catch (e: Exception) {
                failed++
                val msg = "${item.displayName}: ${e.message ?: "Processing error"}"
                errors.add(msg)
                onItemUpdate(index, BatchItemStatus.FAILED, e.message ?: "Failed")
            }
        }

        BatchResultSummary(
            totalCount = items.size,
            succeededCount = succeeded,
            failedCount = failed,
            totalOutputBytes = totalBytes,
            failedDetails = errors,
        )
    }

    private fun applyEdits(
        source: Bitmap,
        state: PhotoEditState,
        allowFullResize: Boolean,
        maxPreviewEdge: Int,
    ): Bitmap {
        // 1. Transform (rotate & flip) first so crop aligns naturally with what user sees
        val transformed = applyTransform(
            source = source,
            rotationDegrees = state.rotationDegrees,
            flipH = state.flipHorizontal,
            flipV = state.flipVertical,
        )

        // 2. Crop normalized rect
        val l = (state.cropLeft.coerceIn(0f, 0.95f) * transformed.width).roundToInt()
        val t = (state.cropTop.coerceIn(0f, 0.95f) * transformed.height).roundToInt()
        val r = (state.cropRight.coerceIn(state.cropLeft + 0.05f, 1f) * transformed.width).roundToInt()
        val b = (state.cropBottom.coerceIn(state.cropTop + 0.05f, 1f) * transformed.height).roundToInt()
        val cropW = (r - l).coerceAtLeast(16).coerceAtMost(transformed.width - l)
        val cropH = (b - t).coerceAtLeast(16).coerceAtMost(transformed.height - t)
        val cropped = if (l == 0 && t == 0 && cropW == transformed.width && cropH == transformed.height) {
            transformed
        } else {
            val c = Bitmap.createBitmap(transformed, l, t, cropW, cropH)
            if (transformed !== source) transformed.recycle()
            c
        }

        // 3. Resize
        val resized = if (allowFullResize && state.targetWidth > 0 && state.targetHeight > 0) {
            val scaled = Bitmap.createScaledBitmap(
                cropped,
                state.targetWidth.coerceIn(16, 4096),
                state.targetHeight.coerceIn(16, 4096),
                true,
            )
            if (cropped !== source && cropped !== scaled) cropped.recycle()
            scaled
        } else if (max(cropped.width, cropped.height) > maxPreviewEdge) {
            val ratio = maxPreviewEdge.toFloat() / max(cropped.width, cropped.height)
            val scaled = Bitmap.createScaledBitmap(
                cropped,
                (cropped.width * ratio).roundToInt().coerceAtLeast(16),
                (cropped.height * ratio).roundToInt().coerceAtLeast(16),
                true,
            )
            if (cropped !== source && cropped !== scaled) cropped.recycle()
            scaled
        } else {
            cropped
        }

        // 4. Brightness & contrast
        val adjusted = applyColorAdjustments(resized, state.brightness, state.contrast)
        if (resized !== source && resized !== adjusted) resized.recycle()

        // 5. Text overlay
        if (state.textOverlay.enabled && state.textOverlay.text.isNotBlank()) {
            val mutable = if (adjusted.isMutable) adjusted else adjusted.copy(Bitmap.Config.ARGB_8888, true)
            if (mutable !== adjusted && adjusted !== source) adjusted.recycle()
            drawPhotoTextOverlay(mutable, state)
            return mutable
        }

        return adjusted
    }

    private fun applyTransform(
        source: Bitmap,
        rotationDegrees: Int,
        flipH: Boolean,
        flipV: Boolean,
    ): Bitmap {
        val normRot = ((rotationDegrees % 360) + 360) % 360
        if (normRot == 0 && !flipH && !flipV) return source
        val matrix = Matrix().apply {
            if (normRot != 0) postRotate(normRot.toFloat())
            val sx = if (flipH) -1f else 1f
            val sy = if (flipV) -1f else 1f
            if (sx != 1f || sy != 1f) postScale(sx, sy)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun applyBatchResize(
        source: Bitmap,
        settings: BatchPhotoSettings,
        capForPreview: Boolean,
        maxPreviewEdge: Int,
    ): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val target = when (settings.resizeMode) {
            BatchResizeMode.ORIGINAL -> source
            BatchResizeMode.MAX_EDGE -> {
                val edge = settings.maxEdgePx.coerceIn(240, 4096)
                val maxSrc = max(srcW, srcH)
                if (maxSrc <= edge) {
                    source
                } else {
                    val ratio = edge.toFloat() / maxSrc
                    Bitmap.createScaledBitmap(
                        source,
                        (srcW * ratio).roundToInt().coerceAtLeast(16),
                        (srcH * ratio).roundToInt().coerceAtLeast(16),
                        true,
                    )
                }
            }
            BatchResizeMode.SCALE_PERCENT -> {
                val pct = settings.scalePercent.coerceIn(10, 100) / 100f
                if (pct >= 0.99f) source
                else Bitmap.createScaledBitmap(
                    source,
                    (srcW * pct).roundToInt().coerceAtLeast(16),
                    (srcH * pct).roundToInt().coerceAtLeast(16),
                    true,
                )
            }
            BatchResizeMode.PRESET -> {
                val preset = ExportPresets.findPhotoPreset(settings.presetId)
                if (preset.isOriginal) {
                    source
                } else {
                    centerCropAndScale(source, preset.width, preset.height)
                }
            }
        }
        if (capForPreview && max(target.width, target.height) > maxPreviewEdge) {
            val ratio = maxPreviewEdge.toFloat() / max(target.width, target.height)
            val previewScaled = Bitmap.createScaledBitmap(
                target,
                (target.width * ratio).roundToInt().coerceAtLeast(16),
                (target.height * ratio).roundToInt().coerceAtLeast(16),
                true,
            )
            if (target !== source && target !== previewScaled) target.recycle()
            return previewScaled
        }
        return target
    }

    private fun centerCropAndScale(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val srcRatio = source.width.toFloat() / source.height.toFloat()
        val dstRatio = targetW.toFloat() / targetH.toFloat()
        val srcRect = if (srcRatio > dstRatio) {
            val newW = (source.height * dstRatio).roundToInt()
            val left = (source.width - newW) / 2
            Rect(left, 0, left + newW, source.height)
        } else {
            val newH = (source.width / dstRatio).roundToInt()
            val top = (source.height - newH) / 2
            Rect(0, top, source.width, top + newH)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, srcRect, Rect(0, 0, targetW, targetH), paint)
        return output
    }

    private fun applyColorAdjustments(source: Bitmap, brightness: Float, contrast: Float): Bitmap {
        if (brightness == 0f && contrast == 0f) return source
        // Contrast factor: -100..+100 -> 0.25..2.0
        val c = ((contrast.coerceIn(-100f, 100f) + 100f) / 100f).coerceIn(0.2f, 2.2f)
        // Brightness offset: -100..+100 -> -180..+180
        val b = (brightness.coerceIn(-100f, 100f) / 100f) * 160f
        val translate = (-0.5f * c + 0.5f) * 255f + b

        val cm = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun drawPhotoTextOverlay(canvasBitmap: Bitmap, state: PhotoEditState) {
        val overlay = state.textOverlay
        val canvas = Canvas(canvasBitmap)
        val refScale = (min(canvasBitmap.width, canvasBitmap.height) / 540f).coerceIn(0.5f, 5f)
        val textSizePx = (overlay.fontSizeSp * refScale).coerceIn(18f, 320f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = overlay.colorArgb
            textSize = textSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            if (!overlay.hasBackgroundPill) {
                setShadowLayer(textSizePx * 0.14f, 0f, textSizePx * 0.05f, 0xCC000000.toInt())
            }
        }
        val lines = overlay.text.split("\n").ifEmpty { listOf(overlay.text) }
        val maxW = lines.maxOf { paint.measureText(it) }
        val fm = paint.fontMetrics
        val lineH = (fm.descent - fm.ascent) * 1.15f
        val totalH = lineH * lines.size

        val cx = overlay.normalizedX.coerceIn(0.05f, 0.95f) * canvasBitmap.width
        val cy = overlay.normalizedY.coerceIn(0.05f, 0.95f) * canvasBitmap.height

        if (overlay.hasBackgroundPill) {
            val padX = textSizePx * 0.6f
            val padY = textSizePx * 0.3f
            val rect = RectF(
                cx - maxW / 2f - padX,
                cy - totalH / 2f - padY,
                cx + maxW / 2f + padX,
                cy + totalH / 2f + padY,
            )
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB80B1A33.toInt()
            }
            canvas.drawRoundRect(rect, textSizePx * 0.35f, textSizePx * 0.35f, bgPaint)
        }

        val startTop = cy - totalH / 2f
        lines.forEachIndexed { i, line ->
            val baseline = startTop + (i * lineH) - fm.ascent + (lineH - (fm.descent - fm.ascent)) * 0.5f
            canvas.drawText(line, cx, baseline, paint)
        }
    }

    private fun compressBitmap(bitmap: Bitmap, format: ImageOutputFormat, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        val compressFormat = when (format) {
            ImageOutputFormat.JPG -> Bitmap.CompressFormat.JPEG
            ImageOutputFormat.PNG -> Bitmap.CompressFormat.PNG
        }
        val safeQuality = if (format == ImageOutputFormat.PNG) 100 else quality.coerceIn(50, 100)
        bitmap.compress(compressFormat, safeQuality, stream)
        return stream.toByteArray()
    }
}
