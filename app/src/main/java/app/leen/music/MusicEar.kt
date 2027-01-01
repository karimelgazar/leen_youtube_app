package app.leen.music

import android.content.Context
import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import org.tensorflow.lite.Interpreter

/**
 * Listens to a piece of sound and tells how much of it is music. Uses YAMNet, a
 * small model by Google that runs on this device; nothing is sent anywhere.
 * Holds the model in memory until closed.
 */
class MusicEar(context: Context) : AutoCloseable {
    private val model = Interpreter(
        context.assets.openFd(MODEL).use { file ->
            FileInputStream(file.fileDescriptor).channel.use {
                it.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.declaredLength)
            }
        },
        Interpreter.Options().setNumThreads(1),
    )
    private val input = ByteBuffer.allocateDirect(WINDOW * 4).order(ByteOrder.nativeOrder())
    private val output = Array(1) { FloatArray(model.getOutputTensor(0).numElements()) }

    /** From 0 (no music) to 1 (music all the time), or null if there is nothing to hear. */
    fun listen(m4a: ByteArray): Float? {
        var total = 0f
        var windows = 0
        decode(m4a) { window ->
            input.rewind()
            input.asFloatBuffer().put(window)
            model.run(input, output)
            total += output[0][MUSIC]
            windows++
        }
        return if (windows >= MIN_WINDOWS) total / windows else null
    }

    override fun close() = model.close()

    /** Turns the file into mono sound at the model's speed and hands it over window by window. */
    private fun decode(m4a: ByteArray, onWindow: (FloatArray) -> Unit) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(Bytes(m4a))
            val track = (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/")
            }
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
            var resampler: Resampler? = null
            val info = MediaCodec.BufferInfo()
            var allSent = false
            while (true) {
                if (!allSent) {
                    val index = codec.dequeueInputBuffer(10_000)
                    if (index >= 0) {
                        // The download stops in the middle of a sample; that is the end for us.
                        val size = try { extractor.readSampleData(codec.getInputBuffer(index)!!, 0) } catch (e: IOException) { -1 }
                        allSent = size < 0
                        codec.queueInputBuffer(
                            index, 0, size.coerceAtLeast(0), extractor.sampleTime.coerceAtLeast(0),
                            if (allSent) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0,
                        )
                        if (!allSent) extractor.advance()
                    }
                }
                val index = codec.dequeueOutputBuffer(info, 10_000)
                if (index < 0) continue
                val now = codec.outputFormat
                val sound = codec.getOutputBuffer(index)!!.order(ByteOrder.nativeOrder()).asShortBuffer()
                val to = resampler ?: Resampler(
                    now.getInteger(MediaFormat.KEY_SAMPLE_RATE), now.getInteger(MediaFormat.KEY_CHANNEL_COUNT), onWindow,
                ).also { resampler = it }
                if (info.presentationTimeUs >= SKIP_US) to.add(ShortArray(sound.remaining()).also(sound::get))
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        } finally {
            codec?.release()
            extractor.release()
        }
    }

    private class Resampler(rate: Int, private val channels: Int, private val onWindow: (FloatArray) -> Unit) {
        private val step = RATE.toDouble() / rate
        private val window = FloatArray(WINDOW)
        private var filled = 0
        private var position = 0.0
        private var sum = 0f
        private var count = 0

        /** Averages the samples that fall together, which also removes sounds too high for the model. */
        fun add(samples: ShortArray) {
            for (frame in 0 until samples.size / channels) {
                var mono = 0f
                for (channel in 0 until channels) mono += samples[frame * channels + channel]
                sum += mono / channels / 32768f
                count++
                position += step
                if (position < 1) continue
                position -= 1
                window[filled++] = sum / count
                sum = 0f
                count = 0
                if (filled == WINDOW) {
                    onWindow(window)
                    filled = 0
                }
            }
        }
    }

    private class Bytes(private val bytes: ByteArray) : MediaDataSource() {
        override fun getSize() = bytes.size.toLong()

        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position >= bytes.size) return -1
            val length = minOf(size, bytes.size - position.toInt())
            bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + length)
            return length
        }

        override fun close() = Unit
    }

    private companion object {
        const val MODEL = "yamnet.tflite"
        const val RATE = 16_000
        const val WINDOW = 15_600

        /** "Music" in the model's list of 521 sounds. */
        const val MUSIC = 132
        const val MIN_WINDOWS = 5

        /** Channels open with the same jingle, which says nothing about the video. */
        const val SKIP_US = 12_000_000L
    }
}
