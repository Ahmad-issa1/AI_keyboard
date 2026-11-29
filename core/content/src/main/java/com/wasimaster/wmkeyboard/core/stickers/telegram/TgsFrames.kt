package com.wasimaster.wmkeyboard.core.stickers.telegram

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieDrawable
import kotlin.math.ceil

/**
 * The frames of a Telegram animated sticker.
 *
 * A `.tgs` file is a Lottie animation (After Effects exported as JSON),
 * gzipped. Nothing on Android plays one and no other app takes one as a
 * sticker, so it is drawn here frame by frame with Lottie, and [StickerImage]
 * turns the frames into an animated WebP the same way it turns an animated
 * PNG into one.
 *
 * Lottie animations run at 60 frames a second, which is twice what a sticker
 * needs and twice the encoding, so frames are taken at [MAX_FPS] at most.
 *
 * [com.wasimaster.wmkeyboard.core.stickers.StickerImage]
 */
object TgsFrames {

    private const val MAX_FPS = 30f

    /**
     * Telegram's own limit is 64 KB gzipped. Unpacked, the JSON is a few
     * hundred KB; this is far past that and still small enough to hold.
     */
    private const val MAX_JSON_BYTES = 8 * 1024 * 1024
    private const val MS_PER_SECOND = 1000f
    private const val GZIP_MAGIC_0 = 0x1F
    private const val GZIP_MAGIC_1 = 0x8B
    private const val BYTE = 0xFF

    /** True when [bytes] are gzipped, which among sticker formats only a `.tgs` is. */
    fun isTgs(bytes: ByteArray): Boolean =
        bytes.size > 2 && (bytes[0].toInt() and BYTE) == GZIP_MAGIC_0 && (bytes[1].toInt() and BYTE) == GZIP_MAGIC_1

    /** A parsed animation, for [drawable]. Parse it off the main thread. */
    class Animation internal constructor(internal val composition: LottieComposition) {
        /**
         * A drawable that plays the animation over and over. Main thread only:
         * it is driven by the display's frame clock. Stop it (it is an
         * `Animatable`) when the view it is in goes away.
         */
        fun drawable(): Drawable = LottieDrawable().apply {
            // Qualified: a bare `composition` here is the drawable's own, still null.
            setComposition(this@Animation.composition)
            repeatCount = LottieDrawable.INFINITE
            playAnimation()
        }
    }

    /** The animation in [bytes], or null when they are not a `.tgs` Lottie can read. Blocking. */
    fun load(bytes: ByteArray): Animation? = composition(bytes)?.let(::Animation)

    /**
     * Calls [onFrame] with each frame of [bytes], drawn on a transparent
     * [size] by [size] canvas, and how long it shows. The bitmap is reused for
     * the next frame. Returns the number of frames delivered, 0 when the file
     * could not be read.
     *
     * Frames are spaced out further when the animation would otherwise come
     * to more than [maxFrames]. Blocking, and not for the main thread.
     */
    fun forEach(bytes: ByteArray, size: Int, maxFrames: Int, onFrame: (frame: Bitmap, durationMs: Int) -> Unit): Int {
        return 0
    }

    private fun composition(bytes: ByteArray): LottieComposition? {
        return null
    }

    /** [bytes] unpacked, or null past [MAX_JSON_BYTES]: a small file can unpack to a great deal. */
}
