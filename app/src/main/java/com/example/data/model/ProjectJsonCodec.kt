package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

object ProjectJsonCodec {

    fun encodeVideoPayload(payload: VideoProjectPayload): String {
        val root = JSONObject()
        val clipsArr = JSONArray()
        payload.clips.forEach { clip ->
            clipsArr.put(
                JSONObject().apply {
                    put("id", clip.id)
                    put("uriString", clip.uriString)
                    put("displayName", clip.displayName)
                    put("durationMs", clip.durationMs)
                    put("width", clip.width)
                    put("height", clip.height)
                    put("sizeBytes", clip.sizeBytes)
                    put("mimeType", clip.mimeType)
                    put("trimStartMs", clip.trimStartMs)
                    put("trimEndMs", clip.trimEndMs)
                }
            )
        }
        root.put("clips", clipsArr)
        root.put("removeOriginalAudio", payload.removeOriginalAudio)
        root.put("originalAudioVolume", payload.originalAudioVolume.toDouble())
        root.put(
            "addedAudio",
            JSONObject().apply {
                put("uriString", payload.addedAudio.uriString ?: JSONObject.NULL)
                put("displayName", payload.addedAudio.displayName)
                put("durationMs", payload.addedAudio.durationMs)
                put("volume", payload.addedAudio.volume.toDouble())
                put("loopToMatchVideo", payload.addedAudio.loopToMatchVideo)
            }
        )
        val overlaysArr = JSONArray()
        payload.textOverlays.forEach { overlay ->
            overlaysArr.put(
                JSONObject().apply {
                    put("id", overlay.id)
                    put("text", overlay.text)
                    put("fontSizeSp", overlay.fontSizeSp.toDouble())
                    put("colorArgb", overlay.colorArgb)
                    put("hasBackgroundPill", overlay.hasBackgroundPill)
                    put("normalizedX", overlay.normalizedX.toDouble())
                    put("normalizedY", overlay.normalizedY.toDouble())
                    put("startMs", overlay.startMs)
                    put("endMs", overlay.endMs)
                }
            )
        }
        root.put("textOverlays", overlaysArr)
        root.put("selectedPresetId", payload.selectedPresetId)
        root.put("customWidth", payload.customWidth)
        root.put("customHeight", payload.customHeight)
        root.put("customBitrateMbps", payload.customBitrateMbps.toDouble())
        root.put("customFitMode", payload.customFitMode.name)
        return root.toString()
    }

    fun decodeVideoPayload(json: String): VideoProjectPayload {
        if (json.isBlank()) return VideoProjectPayload()
        return runCatching {
            val root = JSONObject(json)
            val clips = mutableListOf<VideoClip>()
            val clipsArr = root.optJSONArray("clips") ?: JSONArray()
            for (i in 0 until clipsArr.length()) {
                val obj = clipsArr.getJSONObject(i)
                val dur = obj.optLong("durationMs", 0L)
                clips.add(
                    VideoClip(
                        id = obj.optString("id"),
                        uriString = obj.optString("uriString"),
                        displayName = obj.optString("displayName", "Clip ${i + 1}"),
                        durationMs = dur,
                        width = obj.optInt("width", 0),
                        height = obj.optInt("height", 0),
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        mimeType = obj.optString("mimeType", "video/mp4"),
                        trimStartMs = obj.optLong("trimStartMs", 0L).coerceAtLeast(0L),
                        trimEndMs = obj.optLong("trimEndMs", dur).coerceAtLeast(0L),
                    )
                )
            }
            val audioObj = root.optJSONObject("addedAudio")
            val addedAudio = if (audioObj != null) {
                val rawUri = if (audioObj.isNull("uriString")) null else audioObj.optString("uriString")
                AudioTrackConfig(
                    uriString = rawUri?.takeIf { it.isNotBlank() },
                    displayName = audioObj.optString("displayName", ""),
                    durationMs = audioObj.optLong("durationMs", 0L),
                    volume = audioObj.optDouble("volume", 1.0).toFloat(),
                    loopToMatchVideo = audioObj.optBoolean("loopToMatchVideo", true),
                )
            } else {
                AudioTrackConfig()
            }
            val overlays = mutableListOf<TextOverlayConfig>()
            val overlaysArr = root.optJSONArray("textOverlays") ?: JSONArray()
            for (i in 0 until overlaysArr.length()) {
                val obj = overlaysArr.getJSONObject(i)
                overlays.add(
                    TextOverlayConfig(
                        id = obj.optString("id"),
                        text = obj.optString("text", ""),
                        fontSizeSp = obj.optDouble("fontSizeSp", 28.0).toFloat(),
                        colorArgb = obj.optInt("colorArgb", 0xFFFFFFFF.toInt()),
                        hasBackgroundPill = obj.optBoolean("hasBackgroundPill", true),
                        normalizedX = obj.optDouble("normalizedX", 0.5).toFloat(),
                        normalizedY = obj.optDouble("normalizedY", 0.8).toFloat(),
                        startMs = obj.optLong("startMs", 0L),
                        endMs = obj.optLong("endMs", 5000L),
                    )
                )
            }
            val fitName = root.optString("customFitMode", AspectFitMode.FIT.name)
            VideoProjectPayload(
                clips = clips,
                removeOriginalAudio = root.optBoolean("removeOriginalAudio", false),
                originalAudioVolume = root.optDouble("originalAudioVolume", 1.0).toFloat(),
                addedAudio = addedAudio,
                textOverlays = overlays,
                selectedPresetId = root.optString("selectedPresetId", ExportPresets.REELS_TIKTOK.id),
                customWidth = root.optInt("customWidth", 1080),
                customHeight = root.optInt("customHeight", 1920),
                customBitrateMbps = root.optDouble("customBitrateMbps", 8.0).toFloat(),
                customFitMode = AspectFitMode.entries.firstOrNull { it.name == fitName } ?: AspectFitMode.FIT,
            )
        }.getOrDefault(VideoProjectPayload())
    }

    fun encodePhotoPayload(state: PhotoEditState): String {
        val root = JSONObject().apply {
            put("sourceUriString", state.sourceUriString ?: JSONObject.NULL)
            put("displayName", state.displayName)
            put("originalWidth", state.originalWidth)
            put("originalHeight", state.originalHeight)
            put("cropLeft", state.cropLeft.toDouble())
            put("cropTop", state.cropTop.toDouble())
            put("cropRight", state.cropRight.toDouble())
            put("cropBottom", state.cropBottom.toDouble())
            put("cropAspectLabel", state.cropAspectLabel)
            put("rotationDegrees", state.rotationDegrees)
            put("flipHorizontal", state.flipHorizontal)
            put("flipVertical", state.flipVertical)
            put("brightness", state.brightness.toDouble())
            put("contrast", state.contrast.toDouble())
            put("targetWidth", state.targetWidth)
            put("targetHeight", state.targetHeight)
            put("lockAspectRatio", state.lockAspectRatio)
            put("outputFormat", state.outputFormat.name)
            put("jpgQuality", state.jpgQuality)
            put("selectedPresetId", state.selectedPresetId)
            put(
                "textOverlay",
                JSONObject().apply {
                    put("enabled", state.textOverlay.enabled)
                    put("text", state.textOverlay.text)
                    put("fontSizeSp", state.textOverlay.fontSizeSp.toDouble())
                    put("colorArgb", state.textOverlay.colorArgb)
                    put("hasBackgroundPill", state.textOverlay.hasBackgroundPill)
                    put("normalizedX", state.textOverlay.normalizedX.toDouble())
                    put("normalizedY", state.textOverlay.normalizedY.toDouble())
                }
            )
        }
        return root.toString()
    }

    fun decodePhotoPayload(json: String): PhotoEditState {
        if (json.isBlank()) return PhotoEditState()
        return runCatching {
            val root = JSONObject(json)
            val tObj = root.optJSONObject("textOverlay")
            val textOverlay = if (tObj != null) {
                PhotoTextOverlay(
                    enabled = tObj.optBoolean("enabled", false),
                    text = tObj.optString("text", ""),
                    fontSizeSp = tObj.optDouble("fontSizeSp", 36.0).toFloat(),
                    colorArgb = tObj.optInt("colorArgb", 0xFFFFFFFF.toInt()),
                    hasBackgroundPill = tObj.optBoolean("hasBackgroundPill", true),
                    normalizedX = tObj.optDouble("normalizedX", 0.5).toFloat(),
                    normalizedY = tObj.optDouble("normalizedY", 0.82).toFloat(),
                )
            } else {
                PhotoTextOverlay()
            }
            val fmtName = root.optString("outputFormat", ImageOutputFormat.JPG.name)
            val rawUri = if (root.isNull("sourceUriString")) null else root.optString("sourceUriString")
            PhotoEditState(
                sourceUriString = rawUri?.takeIf { it.isNotBlank() },
                displayName = root.optString("displayName", ""),
                originalWidth = root.optInt("originalWidth", 0),
                originalHeight = root.optInt("originalHeight", 0),
                cropLeft = root.optDouble("cropLeft", 0.0).toFloat(),
                cropTop = root.optDouble("cropTop", 0.0).toFloat(),
                cropRight = root.optDouble("cropRight", 1.0).toFloat(),
                cropBottom = root.optDouble("cropBottom", 1.0).toFloat(),
                cropAspectLabel = root.optString("cropAspectLabel", "Free"),
                rotationDegrees = root.optInt("rotationDegrees", 0),
                flipHorizontal = root.optBoolean("flipHorizontal", false),
                flipVertical = root.optBoolean("flipVertical", false),
                brightness = root.optDouble("brightness", 0.0).toFloat(),
                contrast = root.optDouble("contrast", 0.0).toFloat(),
                targetWidth = root.optInt("targetWidth", 0),
                targetHeight = root.optInt("targetHeight", 0),
                lockAspectRatio = root.optBoolean("lockAspectRatio", true),
                textOverlay = textOverlay,
                outputFormat = ImageOutputFormat.entries.firstOrNull { it.name == fmtName } ?: ImageOutputFormat.JPG,
                jpgQuality = root.optInt("jpgQuality", 92),
                selectedPresetId = root.optString("selectedPresetId", ExportPresets.PHOTO_ORIGINAL.id),
            )
        }.getOrDefault(PhotoEditState())
    }
}
