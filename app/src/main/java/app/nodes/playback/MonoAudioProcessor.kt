/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Folds the stereo mix to mono and writes the same sum into both channels.
 *
 * Some listeners use a single earbud, and a stereo mix then plays only half
 * the music. Averaging left and right and duplicating the result keeps the
 * whole song audible on either side. Keeping the format at two channels means
 * the sink never has to reconfigure when the toggle changes mid-song: the
 * very next buffer simply follows the new state.
 *
 * Only 16-bit PCM is handled, which is what every stream this app resolves
 * delivers. Any other encoding passes through untouched rather than being
 * silently mangled, so an unusual source is never made worse by the setting.
 */
@OptIn(UnstableApi::class)
class MonoAudioProcessor : AudioProcessor {

    /**
     * Whether folding is currently applied. Read on the audio thread for every
     * buffer, written from the main thread when the preference changes.
     */
    @Volatile
    var enabled: Boolean = false

    private var pendingOutput: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputFormat: AudioProcessor.AudioFormat = AudioProcessor.AudioFormat.NOT_SET
    private var outputFormat: AudioProcessor.AudioFormat = AudioProcessor.AudioFormat.NOT_SET
    private var active = false
    private var endOfStream = false
    private var hasPendingOutput = false

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        inputFormat = inputAudioFormat
        active = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount == 2
        // The channel layout stays stereo on purpose; see the class comment.
        outputFormat = inputAudioFormat
        return outputFormat
    }

    override fun isActive(): Boolean = active

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!active || !enabled) {
            // Passthrough: hand the input straight through untouched.
            pendingOutput = inputBuffer
            hasPendingOutput = inputBuffer.remaining() > 0
            return
        }
        val frames = inputBuffer.remaining() / BYTES_PER_STEREO_FRAME
        if (frames == 0) {
            pendingOutput = AudioProcessor.EMPTY_BUFFER
            hasPendingOutput = false
            return
        }
        val out = ByteBuffer.allocate(frames * BYTES_PER_STEREO_FRAME)
            .order(ByteOrder.nativeOrder())
        val samples = inputBuffer.order(ByteOrder.nativeOrder()).asShortBuffer()
        while (samples.remaining() >= 2) {
            val left = samples.get().toInt()
            val right = samples.get().toInt()
            // Averaging rather than picking a side keeps a hard-panned
            // instrument audible instead of dropping it to silence. The sum is
            // written to both channels so either earbud hears the full mix.
            val mono = ((left + right) / 2).toShort()
            out.putShort(mono)
            out.putShort(mono)
        }
        inputBuffer.position(inputBuffer.limit())
        out.flip()
        pendingOutput = out
        hasPendingOutput = out.remaining() > 0
    }

    override fun queueEndOfStream() {
        endOfStream = true
    }

    override fun getOutput(): ByteBuffer {
        val output = pendingOutput
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        hasPendingOutput = false
        return output
    }

    override fun isEnded(): Boolean = endOfStream && !hasPendingOutput

    override fun flush() {
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        hasPendingOutput = false
        endOfStream = false
    }

    override fun reset() {
        flush()
        active = false
        inputFormat = AudioProcessor.AudioFormat.NOT_SET
        outputFormat = AudioProcessor.AudioFormat.NOT_SET
    }

    private companion object {
        /** One 16-bit sample per channel, two channels, in and out. */
        const val BYTES_PER_STEREO_FRAME = 4
    }
}
