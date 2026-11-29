package com.wasimaster.wmkeyboard.core.stickers.telegram

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import java.io.Closeable

/**
 * The frames of a WebM video sticker, decoded, with their transparency.
 *
 * [WebmVideo] takes the file apart; this runs two of the platform's VP9
 * decoders side by side, one over the colour frames and one over the alpha
 * frames the container carries beside them, and puts each pair back together
 * as one ARGB picture. The alpha stream is an ordinary VP9 video whose
 * brightness is the transparency, so its luma plane is the alpha as it is.
 *
 * Software decoders are asked for first. A sticker is 512 pixels and three
 * seconds, which costs a software decoder nothing, and they are the ones that
 * reliably hand frames back as readable YUV planes; two hardware sessions at
 * once is also more than some devices allow.
 */
object WebmFrames {

    private val EBML_MAGIC = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte())

    private const val TIMEOUT_US = 10_000L
    private const val MAX_IDLE_POLLS = 300
    private const val US_PER_FRAME_INDEX = 1_000L
    private const val DEFAULT_FRAME_MS = 33
    private const val MIN_FRAME_MS = 20
    private const val OPAQUE = 0xFF
    private const val BYTE = 0xFF

    /** True when [bytes] start like a Matroska or WebM file. */
    fun isWebm(bytes: ByteArray): Boolean =
        bytes.size > EBML_MAGIC.size && EBML_MAGIC.indices.all { bytes[it] == EBML_MAGIC[it] }

    /**
     * Calls [onFrame] with each frame of the video in [bytes] and how long it
     * shows, in order. The bitmap is only valid during the call: it is reused
     * for the next frame. Returns the number of frames delivered, 0 when the
     * file could not be read, has more than [maxFrames] frames, or this
     * device has no decoder for it.
     *
     * Blocking, and not for the main thread.
     */
    fun forEach(bytes: ByteArray, maxFrames: Int, onFrame: (frame: Bitmap, durationMs: Int) -> Unit): Int =
        runCatching { decode(bytes, maxFrames, onFrame) }.getOrDefault(0)

    @Suppress("ReturnCount")
    private fun decode(bytes: ByteArray, maxFrames: Int, onFrame: (Bitmap, Int) -> Unit): Int {
        return 0
    }

    /**
     * Pairs colour frames with alpha frames as the two decoders hand them
     * back, and passes each finished picture on in order.
     *
     * Decoders return frames in the order they went in, but may keep a few
     * back, and may drop one they could not decode. A frame index lower than
     * the highest one a decoder has returned and still missing from it was
     * dropped, and is skipped, its time added to the frame before it.
     */
    private class Run(
        private val width: Int,
        private val height: Int,
        private val hasAlpha: Boolean,
        private val durations: IntArray,
        private val onFrame: (Bitmap, Int) -> Unit,
    ) {
        private val colors = HashMap<Int, IntArray>()
        private val alphas = HashMap<Int, ByteArray>()
        private var colorHigh = -1
        private var alphaHigh = -1
        private var next = 0
        private var delivered = 0
        private val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        private val pixels = IntArray(width * height)

        /** The picture waiting to go out, held back until the next one says how long it lasts. */
        private var held = false
        private var heldMs = 0

        fun color(index: Int, image: Image) {
        // Disabled in custom slim build
    }

        fun alpha(index: Int, image: Image) {
        // Disabled in custom slim build
    }

        fun emitReady() {
        // Disabled in custom slim build
    }

        /** Hands the held picture on. The bitmap is overwritten straight after. */
        /** Whatever the decoders never returned is dropped; the last picture goes out. */
        fun flush(): Int {
        return 0
    }

        fun recycle() = bitmap.recycle()

        private fun compose(rgb: IntArray, alpha: ByteArray?) {
        // Disabled in custom slim build
    }
    }

    /** One platform decoder, fed frame by frame and drained as it goes. */
    private class Decoder(private val codec: MediaCodec) : Closeable {

        private val info = MediaCodec.BufferInfo()
        private var ended = false

        fun queue(index: Int, data: ByteArray, onImage: (Int, Image) -> Unit) {
        // Disabled in custom slim build
    }

        /** Ends the stream and takes every frame the decoder still holds. */
        fun finish(onImage: (Int, Image) -> Unit) {
        // Disabled in custom slim build
    }

        /** Takes what output there is. True when anything came out. */
        override fun close() {
        // Disabled in custom slim build
    }

        companion object {
            /** A started decoder for [mime], software first, or null when none will start. */
            fun open(mime: String, width: Int, height: Int): Decoder? {
        return null
    }

            private fun decoderNames(mime: String): List<String> =
                MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                    .filter { info -> !info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
                    .sortedBy { if (isSoftware(it)) 0 else 1 }
                    .map { it.name }

            private fun isSoftware(info: MediaCodecInfo): Boolean =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isSoftwareOnly
                } else {
                    info.name.startsWith("OMX.google.") || info.name.startsWith("c2.android.")
                }
        }
    }

    /**
     * The picture in [image] as RGB, BT.601 at video range, which is what
     * VP9 stickers are encoded at. The top byte is left for the alpha.
     * The planes go to the engine's NEON kernel as they are, one call a
     * frame; this loop is what it computes, and runs when it cannot.
     */
    /** The luma plane of [image], byte for byte: for an alpha frame, that is the alpha. */
}
