package com.example

import com.example.data.model.AspectFitMode
import com.example.data.model.AudioTrackConfig
import com.example.data.model.ExportPresets
import com.example.data.model.ImageOutputFormat
import com.example.data.model.PhotoEditState
import com.example.data.model.PhotoTextOverlay
import com.example.data.model.ProjectJsonCodec
import com.example.data.model.TextOverlayConfig
import com.example.data.model.VideoClip
import com.example.data.model.VideoProjectPayload
import com.example.media.MediaUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AjmeriEditorUnitTest {

    @Test
    fun exportPresets_preconfigurePlatformResolutionsAndBitrates() {
        val reels = ExportPresets.findVideoPreset("reels_tiktok")
        assertEquals(1080, reels.width)
        assertEquals(1920, reels.height)
        assertEquals("9:16", reels.aspectLabel)
        assertTrue(reels.bitrateMbps >= 8f)

        val yt4k = ExportPresets.findVideoPreset("youtube_4k")
        assertEquals(3840, yt4k.width)
        assertEquals(2160, yt4k.height)
        assertEquals("16:9", yt4k.aspectLabel)

        val igSq = ExportPresets.findVideoPreset("ig_square")
        assertEquals(1080, igSq.width)
        assertEquals(1080, igSq.height)
        assertEquals(AspectFitMode.CROP, igSq.fitMode)

        val estBytes = ExportPresets.estimateVideoSizeBytes(10_000L, 8.0f, includeAudio = true)
        assertTrue("Expected ~10MB for 10s at 8Mbps", estBytes in 9_500_000L..11_000_000L)
    }

    @Test
    fun projectJsonCodec_roundTripsVideoPayload() {
        val original = VideoProjectPayload(
            clips = listOf(
                VideoClip(
                    id = "clip-1",
                    uriString = "content://media/video/1",
                    displayName = "intro.mp4",
                    durationMs = 15_000L,
                    width = 1080,
                    height = 1920,
                    sizeBytes = 12_345L,
                    trimStartMs = 2_000L,
                    trimEndMs = 10_000L,
                )
            ),
            removeOriginalAudio = true,
            originalAudioVolume = 0.4f,
            addedAudio = AudioTrackConfig(
                uriString = "content://media/audio/9",
                displayName = "bg.mp3",
                durationMs = 30_000L,
                volume = 0.75f,
                loopToMatchVideo = false,
            ),
            textOverlays = listOf(
                TextOverlayConfig(
                    id = "txt-1",
                    text = "Hello World",
                    fontSizeSp = 32f,
                    colorArgb = 0xFFFACC15.toInt(),
                    hasBackgroundPill = false,
                    normalizedX = 0.5f,
                    normalizedY = 0.25f,
                    startMs = 1_000L,
                    endMs = 6_000L,
                )
            ),
            selectedPresetId = ExportPresets.YOUTUBE_1080P.id,
            customWidth = 1280,
            customHeight = 720,
            customBitrateMbps = 5.5f,
            customFitMode = AspectFitMode.CROP,
        )

        val encoded = ProjectJsonCodec.encodeVideoPayload(original)
        val decoded = ProjectJsonCodec.decodeVideoPayload(encoded)

        assertEquals(1, decoded.clips.size)
        assertEquals("intro.mp4", decoded.clips.first().displayName)
        assertEquals(8_000L, decoded.clips.first().trimmedDurationMs)
        assertTrue(decoded.removeOriginalAudio)
        assertEquals("bg.mp3", decoded.addedAudio.displayName)
        assertEquals(1, decoded.textOverlays.size)
        assertEquals("Hello World", decoded.textOverlays.first().text)
        assertEquals(ExportPresets.YOUTUBE_1080P.id, decoded.selectedPresetId)
        assertEquals(AspectFitMode.CROP, decoded.customFitMode)
    }

    @Test
    fun projectJsonCodec_roundTripsPhotoPayload() {
        val original = PhotoEditState(
            sourceUriString = "content://media/image/42",
            displayName = "portrait.jpg",
            originalWidth = 4000,
            originalHeight = 3000,
            cropLeft = 0.1f,
            cropTop = 0.05f,
            cropRight = 0.9f,
            cropBottom = 0.95f,
            rotationDegrees = 90,
            flipHorizontal = true,
            brightness = 18f,
            contrast = -12f,
            targetWidth = 1080,
            targetHeight = 1350,
            outputFormat = ImageOutputFormat.PNG,
            jpgQuality = 88,
            selectedPresetId = ExportPresets.PHOTO_IG_PORTRAIT.id,
            textOverlay = PhotoTextOverlay(
                enabled = true,
                text = "AJMERI",
                fontSizeSp = 40f,
                hasBackgroundPill = true,
            ),
        )

        val decoded = ProjectJsonCodec.decodePhotoPayload(ProjectJsonCodec.encodePhotoPayload(original))

        assertEquals("portrait.jpg", decoded.displayName)
        assertEquals(90, decoded.rotationDegrees)
        assertTrue(decoded.flipHorizontal)
        assertEquals(18f, decoded.brightness, 0.01f)
        assertEquals(-12f, decoded.contrast, 0.01f)
        assertEquals(ImageOutputFormat.PNG, decoded.outputFormat)
        assertEquals("AJMERI", decoded.textOverlay.text)
    }

    @Test
    fun mediaUtils_formatsAndSanitizesProperly() {
        assertEquals("01:05.3", MediaUtils.formatDurationMs(65_340L))
        assertEquals("2.0 MB", MediaUtils.formatBytes(2L * 1024L * 1024L))
        assertEquals("my_clip_1_.mp4", MediaUtils.sanitizeFileName("my clip(1).mp4"))
    }
}
