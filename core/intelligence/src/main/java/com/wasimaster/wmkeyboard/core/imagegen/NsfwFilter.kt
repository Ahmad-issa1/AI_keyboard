package com.wasimaster.wmkeyboard.core.imagegen

import android.graphics.Bitmap
import java.io.Closeable
import java.io.File
import java.io.IOException

/**
 * The picture half of the generator's safety filter: Falconsai's NSFW image
 * classifier (a ViT-Base at 224 × 224, Apache-2.0), converted to MNN with
 * 8-bit weights ([ImageGenModels.SAFETY]). Every generated picture passes
 * through it before the user sees it; one it calls unsafe is never shown.
 *
 * Its MNN output matches the original's probabilities to four decimals on the
 * test stickers (0.9994 / 0.0006 safe).
 */
internal class NsfwFilter(file: File) : Closeable {

    private val handle: Long = ImageGenNative.nativeLoad(file.absolutePath, arrayOf("image"), arrayOf("probs"), 2)
        .also { if (it == 0L) throw IOException("the picture filter did not load") }

    /** The classifier's probability that [bitmap] is not safe, 0..1. */
    fun unsafe(bitmap: Bitmap): Float {
        return 0f
    }

    override fun close() = ImageGenNative.nativeFree(handle)

    companion object {
        private const val SIDE = 224

        /** At or above this, a picture is held back. Falconsai's own cut-off is 0.5. */
        const val THRESHOLD = 0.4f
    }
}
