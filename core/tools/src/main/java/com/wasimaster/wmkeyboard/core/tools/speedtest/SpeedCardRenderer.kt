package com.wasimaster.wmkeyboard.core.tools.speedtest

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws the result card. Everything is laid out in a thousand units across,
 * whatever the pixel size, and the canvas is scaled to fit: so a new
 * [SpeedCardSize] is one enum entry, and a preview is the same picture drawn
 * small ([render]'s `scale`). Plain [Canvas] and [Paint], no Compose, so it
 * runs on any thread and under Robolectric.
 *
 * The words come in as [SpeedCardLabels]; this has no resources of its own.
 */
object SpeedCardRenderer {

    private const val W = 1000f
    private const val MARGIN = 70f

    /**
     * The card for [result]. [theme] is the palette [SpeedCardStyle.THEME]
     * draws with; with none the dark palette stands in. [previous] gives the
     * footer its "vs last run" note. [scale] below 1 draws a preview.
     */
    fun render(
        result: SpeedTestResult,
        spec: SpeedCardSpec,
        labels: SpeedCardLabels = SpeedCardLabels(),
        theme: SpeedCardPalette? = null,
        previous: SpeedTestResult? = null,
        locale: Locale = Locale.getDefault(),
        scale: Float = 1f,
    ): Bitmap {
        val palette = SpeedCardPalette.fixed(spec.style) ?: theme ?: SpeedCardPalette.DARK
        val width = (spec.size.width * scale).roundToInt().coerceAtLeast(1)
        val height = (spec.size.height * scale).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = width / W
        canvas.scale(s, s)
        val board = Board(
            height = height / s,
            palette = palette,
            labels = labels,
            locale = locale,
            spec = spec,
            result = result,
            previous = previous,
        )
        board.background(canvas)
        when (spec.layout) {
            SpeedCardLayout.FULL -> board.full(canvas)
            SpeedCardLayout.GAUGE -> board.gauge(canvas)
            SpeedCardLayout.COMPACT -> board.compact(canvas)
            SpeedCardLayout.MINIMAL -> board.minimal(canvas)
        }
        return bitmap
    }

    /** One card being drawn: the geometry and the paints, in units. */
    private class Board(
        val height: Float,
        val palette: SpeedCardPalette,
        val labels: SpeedCardLabels,
        val locale: Locale,
        val spec: SpeedCardSpec,
        val result: SpeedTestResult,
        val previous: SpeedTestResult?,
    ) {
        /** A card wider than it is tall: the numbers go left, the graph right. */
        val wide: Boolean get() = height < 800f

        /** Taller than 4:5: the content floats in the middle rather than hugging the top. */
        val tall: Boolean get() = height > 1300f

        private val bold: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        private val regular: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        private val unit = SpeedTestMath.unitLabel(spec.unit)

        private fun paint(size: Float, color: Int, heavy: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (heavy) bold else regular
                textAlign = align
            }

        private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

        private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        private fun alpha(color: Int, a: Int): Int = (color and 0x00FFFFFF) or (a shl 24)

        private fun speed(mbps: Double): String = SpeedTestMath.formatSpeed(mbps, spec.unit, locale)
        private fun ms(value: Double): String = SpeedTestMath.formatMs(value, locale)
        private fun date(): String = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(result.at))

        /** [text] cut to [maxWidth] with an ellipsis, as [p] draws it. */
        fun background(canvas: Canvas) {
        // Disabled in custom slim build
    }

        // ---- shared pieces ----

        /** The wordmark on the left and the date on the right, on one line at [y]. */
        /** The network, the server, and how this run compares with the last, on the bottom line. */
        /**
         * A speed with its unit set small after it, the baseline shared.
         * Returns the width drawn. [align] CENTER centres the pair on [x].
         */
        /** A small caption over a number. */
        /** The download phase as a filled line in [area]. */
        /** A rounded panel of the surface colour. */
        // ---- layouts ----

        fun full(canvas: Canvas) {
        // Disabled in custom slim build
    }

        fun gauge(canvas: Canvas) {
        // Disabled in custom slim build
    }

        fun compact(canvas: Canvas) {
        // Disabled in custom slim build
    }

        fun minimal(canvas: Canvas) {
        // Disabled in custom slim build
    }
    }

    /** A theme palette from four colours of the keyboard, ARGB. */
    fun themePalette(background: Int, key: Int, accent: Int, text: Int, muted: Int): SpeedCardPalette {
        // A near-transparent board (a photo theme) would leave the card see-through; make it solid.
        val solidBackground = if (Color.alpha(background) < 0xF0) {
            Color.rgb(Color.red(background), Color.green(background), Color.blue(background))
        } else {
            background
        }
        return SpeedCardPalette(
            background = solidBackground,
            surface = if (Color.alpha(key) < 0x40) blend(solidBackground, text, 0.08f) else key,
            accent = accent,
            text = text,
            muted = if (Color.alpha(muted) < 0x80) blend(text, solidBackground, 0.45f) else muted,
            gradientEnd = blend(solidBackground, accent, 0.35f),
        )
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        return 0
    }
}
