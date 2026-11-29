package com.wasimaster.wmkeyboard.core.stickers.dynamic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.airbnb.lottie.AsyncUpdates
import com.airbnb.lottie.FontAssetDelegate
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieDrawable
import com.wasimaster.wmkeyboard.core.stickers.dynamic.LottieDoc.obj
import com.wasimaster.wmkeyboard.core.stickers.dynamic.LottieDoc.string
import com.wasimaster.wmkeyboard.core.stickers.dynamic.LottieDoc.with
import com.wasimaster.wmkeyboard.core.stickers.dynamic.LottieDoc.without
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.Closeable
import java.io.File
import kotlin.math.ceil
import kotlin.math.max

/**
 * Draws a template filled with the user's words.
 *
 * [prepare] does the work once per (template, fill): the text is fitted and
 * written in ([DynFiller]), layers whose script Lottie cannot shape are
 * drawn by the platform's text stack into pictures that take their place,
 * photos and the pack's own pictures are decoded, and the document is
 * parsed. The [Prepared] result then draws any frame at any size.
 *
 * Two engines: Lottie, always there, and the exact engine (Skia's player,
 * a download), which draws documents made for it exactly. [exactEngine] is
 * set by the app once that library is installed; [ExactPolicy] says which
 * templates use it.
 *
 * Blocking work throughout; never on the main thread.
 */
class DynRenderer(
    private val store: DynStickerStore,
    private val fonts: DynFonts,
) {

    /** The exact engine, when its library is installed; [installedExact] otherwise. */
    @Volatile
    var exactEngine: ExactEngine? = null

    enum class ExactPolicy { NEVER, IMPORTED, ALWAYS }

    /** Skia's player behind an interface, so this module does not link it. */
    interface ExactEngine {
        /**
         * Loads [json] with [fonts] (family or font name → file) and
         * [images] (asset id → picture); null when it cannot.
         */
        fun load(json: String, fonts: Map<String, File>, images: Map<String, Bitmap>): ExactAnimation?
    }

    interface ExactAnimation : Closeable {
        /** Draws the frame at [progress] (0..1) into [bitmap], cleared first. */
        fun render(progress: Float, bitmap: Bitmap): Boolean
    }

    /** A template ready to draw, with one fill. Close it to free its pictures. */
    abstract class Prepared(val info: LottieDoc.Info, val template: DynTemplate) : Closeable {
        /**
         * Where the still is taken: the template's choice, or its last frame.
         * Never the out point itself: a layer is hidden from its out point on,
         * so progress 1 draws an empty frame.
         */
        val posterProgress: Float
            get() {
                val last = if (info.frames <= 1f) 0f else (info.frames - 1f) / info.frames
                return template.meta.poster.takeIf { it in 0f..1f }?.coerceAtMost(last) ?: last
            }

        val animated: Boolean get() = info.animated && !template.meta.stillOnly

        /** Draws the frame at [progress] into [target] (cleared first), sized to it. */
        abstract fun draw(progress: Float, target: Bitmap)

        /** A new [size]-square bitmap of the frame at [progress]. */
        fun render(progress: Float, size: Int): Bitmap {
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            draw(progress, bitmap)
            return bitmap
        }

        /**
         * Calls [onFrame] with every frame at up to [fps], drawn into one
         * reused [size]-square bitmap, and how long each shows. At most
         * [maxFrames]: a longer animation is sampled more sparsely. [startAt]
         * (0..1) is where the loop is entered; the frames before it come last.
         */
        /** How many frames [forEachFrame] draws at [fps], at most [maxFrames]. */
        fun frameCount(fps: Float, maxFrames: Int): Int =
            minOf(maxFrames, ceil(info.frames / frameStep(fps, maxFrames)).toInt()).coerceAtLeast(1)

        private fun frameStep(fps: Float, maxFrames: Int): Float =
            max(1f, max(info.frameRate.coerceAtLeast(1f) / fps, info.frames / maxFrames))

        fun forEachFrame(size: Int, fps: Float, maxFrames: Int, startAt: Float = 0f, onFrame: (Bitmap, Int) -> Unit): Int {
        return 0
    }

        /** A drawable that plays the animation, for a live preview. Main thread. Null for the exact engine. */
        open fun drawable(): LottieDrawable? = null
    }

    /**
     * [template] filled with [fill]. [photos] maps photo slot ids to
     * pictures the caller decoded; a slot with none shows a placeholder.
     * Null when the template's document cannot be read.
     */
    fun prepare(
        template: DynTemplate,
        fill: DynFill,
        policy: ExactPolicy = ExactPolicy.IMPORTED,
        photos: Map<String, Bitmap> = emptyMap(),
    ): Prepared? {
        return null
    }

    /**
     * [prepare] for a document that is not in the store yet: what the
     * builder previews while a template is being made. [template] carries
     * its slots, photos and pack, for fonts and pictures.
     */
    fun prepareDocument(
        root: JsonObject,
        template: DynTemplate,
        fill: DynFill,
        policy: ExactPolicy = ExactPolicy.IMPORTED,
        photos: Map<String, Bitmap> = emptyMap(),
    ): Prepared? {
        return null
    }

    private fun useExact(template: DynTemplate, policy: ExactPolicy): Boolean = when (template.meta.renderer) {
        RendererHint.LOTTIE -> false
        RendererHint.EXACT -> policy != ExactPolicy.NEVER
        RendererHint.AUTO -> when (policy) {
            ExactPolicy.NEVER -> false
            ExactPolicy.ALWAYS -> true
            ExactPolicy.IMPORTED -> template.source == PackSource.FEED || template.source == PackSource.ADDON
        }
    }

    private inner class LottiePrepared(
        private val composition: LottieComposition,
        info: LottieDoc.Info,
        template: DynTemplate,
        private val images: Map<String, Bitmap>,
        private val packId: String,
    ) : Prepared(info, template) {

        private val drawable: LottieDrawable by lazy { newDrawable() }

        /**
         * Every face the document names. A drawable that is not in a view has
         * no context to look fonts up with, so without this map Lottie skips
         * every text layer. Lottie tries the family, then the name, then
         * "family-style"; a family is keyed only when one font has it, so the
         * bold and regular faces of one family do not collide.
         */
        private fun fontMap(): Map<String, Typeface> {
        return emptyMap()
    }

        private fun newDrawable(): LottieDrawable = LottieDrawable().apply {
            // Progress is set by hand and drawn straight after; an update on
            // Lottie's own thread would race the draw.
            asyncUpdates = AsyncUpdates.DISABLED
            setFontMap(this@LottiePrepared.fontMap())
            setImageAssetDelegate { asset -> images[asset.id] }
            setFontAssetDelegate(object : FontAssetDelegate() {
                override fun fetchFont(fontFamily: String, fontStyle: String, fontName: String): Typeface =
                    fonts.typeface(packId, fontName.ifBlank { fontFamily }, fontStyle)

                override fun fetchFont(fontFamily: String): Typeface = fonts.typeface(packId, fontFamily)
            })
            // Qualified: inside apply, a bare `composition` is the drawable's
            // own (still null), and setComposition(null) draws nothing.
            setComposition(this@LottiePrepared.composition)
        }

        @Synchronized
        override fun draw(progress: Float, target: Bitmap) {
        // Disabled in custom slim build
    }

        override fun drawable(): LottieDrawable = newDrawable().apply {
            repeatCount = LottieDrawable.INFINITE
        }

        override fun close() {
        // Disabled in custom slim build
    }
    }

    // ---- pictures --------------------------------------------------------

    /** The user's pictures for the template's photo slots, fitted to their assets; placeholders for slots without one. */
    /** Pictures the pack carries that the document refers to. */
    /** [source] scaled to cover (or fit inside) a [w] × [h] picture. */
    fun fitInto(source: Bitmap, w: Int, h: Int, fit: PhotoFit): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val scale = if (fit == PhotoFit.COVER) {
            max(w.toFloat() / source.width, h.toFloat() / source.height)
        } else {
            minOf(w.toFloat() / source.width, h.toFloat() / source.height)
        }
        val dw = source.width * scale
        val dh = source.height * scale
        val dst = RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f)
        Canvas(out).drawBitmap(source, Rect(0, 0, source.width, source.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** A grey card with a picture mark, where a photo goes before one is picked. */
    // ---- text the platform shapes ------------------------------------------

    private class Shaped(val bitmap: Bitmap, val width: Float, val height: Float, val left: Float, val top: Float)

    /**
     * [layer]'s text drawn with the platform's text stack (which shapes every
     * script) into a picture the size of its box, at [SHAPED_SCALE] times
     * the document's resolution so it stays sharp at sticker size.
     */
    private fun layout(text: String, paint: TextPaint, width: Int, alignment: Layout.Alignment, spacing: Float): StaticLayout =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .setLineSpacing(0f, spacing)
                .setIncludePad(false)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width, alignment, spacing, 0f, false)
        }

    /**
     * [root] with the text layer [name] turned into an image layer showing
     * [shaped], placed where the text was: same transform, with the anchor
     * moved by where the picture's corner sits in the text layer's space.
     */
    /** An anchor property, static or keyframed, moved by ([dx], [dy]). */
    companion object {
        /**
         * The exact engine once its library is loaded, for every renderer
         * in the process; the settings screen shows its choice only then.
         */
        @Volatile
        var installedExact: ExactEngine? = null

        private const val MS_PER_SECOND = 1000f
        private const val MIN_FRAME_MS = 10
        private const val MAX_ASSET = 2048
        private const val MAX_SHAPED = 4096
        private const val SHAPED_SCALE = 2f
        private const val PAD = 8f
        private const val MIN_SPACING = 0.6f
        private const val MAX_SPACING = 3f
        private const val PLACEHOLDER_BACK = 0xFFE0E0E0.toInt()
        private const val PLACEHOLDER_MARK = 0xFFB0B0B0.toInt()
        private const val MARK_SHARE = 0.22f
        private const val HALF = 0.5f
        private const val THIRD = 0.33f
        private const val SIXTH = 0.17f
    }
}
