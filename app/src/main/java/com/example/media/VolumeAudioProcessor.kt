package com.example.media

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Scales 16-bit PCM audio samples linearly by [volume] (0f = silent, 1f = unity, 2f = +6 dB).
 */
@OptIn(UnstableApi::class)
class VolumeAudioProcessor(
    @Volatile var volume: Float = 1.0f,
) : BaseAudioProcessor() {

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val gain = volume.coerceIn(0f, 2f)
        val outBuffer = replaceOutputBuffer(remaining)
        if (gain == 1f) {
            outBuffer.put(inputBuffer)
        } else {
            while (inputBuffer.remaining() >= 2) {
                val sample = inputBuffer.short.toInt()
                val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuffer.putShort(scaled.toShort())
            }
            while (inputBuffer.hasRemaining()) {
                outBuffer.put(inputBuffer.get())
            }
        }
        outBuffer.flip()
    }
}
