package com.wasimaster.wmkeyboard.core.stickers

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import com.github.penfeizhou.animation.apng.APNGDrawable
import com.github.penfeizhou.animation.apng.decode.APNGDecoder
import com.github.penfeizhou.animation.loader.ByteBufferLoader
import java.io.File
import java.nio.ByteBuffer

/**
 * The frames of an animated PNG.
 *
 * APNG is what an animated Signal sticker is, and Android does not read it:
 * every decoder on the platform sees the ordinary PNG the format wraps itself
 * in and stops at the first picture. APNG4Android reads the rest.
 *
 * Its public way to a frame, `getFrameBitmap(i)`, draws the animation from the
 * start up to `i` on every call, which is quadratic over a whole sticker and
 * minutes over a whole pack. The decoder's own step (`renderFrame`) is
 * protected rather than private, so [Stepper] walks the frames once with it.
 * Each frame arrives fully composed: the offsets, disposal and blending an
 * APNG frame carries are already applied, and what comes out is the whole
 * canvas as it looks at that moment.
 */
object ApngFrames {

    private val PNG_MAGIC = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private const val CHUNK_HEADER = 8
    private const val CHUNK_CRC = 4
    private const val BYTE = 0xFF

    /** A frame shorter than this is a file that says 0 and means "as fast as you like". */
    private const val MIN_FRAME_MS = 20
    private const val DEFAULT_FRAME_MS = 100
    private const val PARSE_RETRIES = 2

    /**
     * How many frames [bytes] animate through, or 0 when they are not an APNG.
     * Read from the `acTL` chunk, which has to come before the first `IDAT`:
     * a PNG that gets as far as its pixels without one is a still.
     */
    fun frameCount(bytes: ByteArray): Int {
        return 0
    }

    /** True for an APNG with more than one frame; a one-frame APNG is a still. */
    fun isAnimated(bytes: ByteArray): Boolean = frameCount(bytes) > 1

    /**
     * A drawable that plays the animated PNG in [file], for showing one before
     * it has been turned into anything else: the preview of a Signal pack is
     * the files as Signal serves them, and drawn any other way an animated
     * one is its first frame and no hint that there are more.
     *
     * It starts when the view it is set on becomes visible and stops with it,
     * and it decodes at the size it is drawn at rather than the file's own. A
     * plain `Drawable` comes back so that no caller has to know the library.
     */
    fun drawable(file: File): Drawable = APNGDrawable.fromFile(file.path)

    /**
     * Calls [onFrame] with each composed frame of [bytes] and how long it
     * shows, in order. The bitmap is only valid during the call: it is reused
     * for the next frame. Returns the number of frames delivered, 0 when the
     * file could not be read.
     *
     * Blocking, and not for the main thread.
     */
    fun forEach(bytes: ByteArray, onFrame: (frame: Bitmap, durationMs: Int) -> Unit): Int =
        runCatching { Stepper(bytes).run(onFrame) }.getOrDefault(0)

    private class Stepper(bytes: ByteArray) : APNGDecoder(
        object : ByteBufferLoader() {
            override fun getByteBuffer(): ByteBuffer = ByteBuffer.wrap(bytes)
        },
        null,
    ) {
        fun run(onFrame: (Bitmap, Int) -> Unit): Int {
        return 0
    }
    }

    private fun ByteArray.u32At(at: Int): Int =
        ((this[at].toInt() and BYTE) shl 24) or
            ((this[at + 1].toInt() and BYTE) shl 16) or
            ((this[at + 2].toInt() and BYTE) shl 8) or
            (this[at + 3].toInt() and BYTE)
}
