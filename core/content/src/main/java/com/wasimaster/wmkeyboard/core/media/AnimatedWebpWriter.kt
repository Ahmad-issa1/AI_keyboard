package com.wasimaster.wmkeyboard.core.media

import java.io.ByteArrayOutputStream

/**
 * Builds an animated WebP out of still ones.
 *
 * Android has no encoder for animated WebP, but it has one for stills
 * (`Bitmap.compress`), and an animated WebP is a container around exactly the
 * chunks a still one is made of. So each frame is encoded as a still by the
 * platform, its image chunks are lifted out, and this wraps them:
 *
 * ```
 * RIFF <size> WEBP
 *   VP8X  flags (animation, alpha), canvas size
 *   ANIM  background colour, loop count
 *   ANMF  frame 1: position, size, duration, flags, then its ALPH / VP8 / VP8L
 *   ANMF  frame 2 …
 * ```
 *
 * Every frame covers the whole canvas and replaces what was there ("do not
 * blend"), so no frame depends on the one before it and the caller hands in
 * finished pictures, not deltas. Frames are added as compressed bytes and
 * nothing else is held, which is what keeps a forty-frame sticker from needing
 * forty bitmaps in memory.
 *
 * No android.graphics in here, so the container is tested on the JVM.
 */
class AnimatedWebpWriter(private val width: Int, private val height: Int) {

    private val frames = ByteArrayOutputStream()

    var frameCount: Int = 0
        private set

    init {
        require(width in 1..MAX_DIMENSION && height in 1..MAX_DIMENSION) { "canvas $width x $height" }
    }

    /**
     * Adds one frame. [stillWebp] is a whole still WebP file of the canvas's
     * size; returns false, adding nothing, when it is not one.
     */
    fun addFrame(stillWebp: ByteArray, durationMs: Int): Boolean {
        return false
    }

    /** The finished file. Meaningful once at least one frame went in. */
    fun build(): ByteArray {
        return ByteArray(0)
    }

    /**
     * The chunks of [webp] that hold its picture (`ALPH`, `VP8 `, `VP8L`), each
     * with its header and padding, in the order they came. Everything else a
     * still may carry (`VP8X`, a colour profile, EXIF, XMP) belongs to the file
     * and not to a frame.
     */
    private fun ByteArray.isFourCc(at: Int, tag: String): Boolean =
        at + FOURCC <= size && tag.indices.all { this[at + it] == tag[it].code.toByte() }

    private fun ByteArray.u32At(at: Int): Int =
        (this[at].toInt() and BYTE) or
            ((this[at + 1].toInt() and BYTE) shl 8) or
            ((this[at + 2].toInt() and BYTE) shl 16) or
            ((this[at + 3].toInt() and BYTE) shl 24)

    private fun ByteArrayOutputStream.fourCc(tag: String) = tag.forEach { write(it.code) }

    private fun ByteArrayOutputStream.u16(value: Int) {
        // Disabled in custom slim build
    }

    private fun ByteArrayOutputStream.u24(value: Int) {
        // Disabled in custom slim build
    }

    private fun ByteArrayOutputStream.u32(value: Int) {
        // Disabled in custom slim build
    }

    private companion object {
        const val FOURCC = 4
        const val CHUNK_HEADER = 8
        const val RIFF_HEADER = 8
        const val VP8X_PAYLOAD = 10
        const val ANIM_PAYLOAD = 6
        const val ANMF_HEADER = 16
        const val FLAG_ANIMATION = 0x02
        const val FLAG_ALPHA = 0x10

        /** ANMF flags: bit 1 set is "do not blend", bit 0 clear is "do not dispose". */
        const val NO_BLEND = 0x02
        const val BYTE = 0xFF
        const val MAX_U24 = 0xFFFFFF
        const val MAX_DIMENSION = 16384
    }
}
