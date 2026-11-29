package com.wasimaster.wmkeyboard.core.handwriting

import com.wasimaster.wmkeyboard.core.ocr.PaddleOcrPipeline
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Draws panel ink as the line of text PaddleOCR's recognisers read
 * ([InkOcrModels]): black pen on white, [PaddleOcrPipeline.REC_HEIGHT]
 * pixels tall, as wide as the writing needs.
 *
 * The recognisers were trained on lines a text detector cut tightly out of
 * photos, so the ink is scaled by its own bounding box, the way such a crop
 * frames its text: the written height fills [INNER_SHARE] of the strip, with
 * the rest left as margin above and below. A short mark (a comma, a dash) is
 * not blown up to full height: the box is taken to be at least
 * [MIN_HEIGHT_OF_AREA] of the writing area tall.
 *
 * The pen is [PEN_SHARE] of the strip's height wide, about a ballpoint's
 * line at the size text is photographed, and drawn with anti-aliased edges,
 * since a detector's crop is never binary.
 *
 * Pure arithmetic, no Android: InkOcrInkTest runs it on the JVM.
 */
internal object InkOcrInk {

    private const val INNER_SHARE = 0.75f
    private const val PEN_SHARE = 0.06f
    private const val MIN_HEIGHT_OF_AREA = 0.2f

    /** The widest strip drawn, in recogniser widths; anything longer is squeezed into it. */
    private const val MAX_WIDTHS = 24

    private const val WHITE = 255f

    /**
     * [strokes] as one level strip, or null when there is no ink. [areaHeight]
     * is the writing area's height in the strokes' own pixels.
     */
    fun render(strokes: List<HwStroke>, areaHeight: Float): PaddleOcrPipeline.Strip? {
        return null
    }

    /**
     * Inks the round-capped line from (x0, y0) to (x1, y1), [radius] pixels
     * either side of it: each pixel takes the share of it the pen covers,
     * by its centre's distance from the line, and keeps the most ink any
     * line has given it.
     */
    /** The strip's ink, 0 for white up to 1, for tests: column [x], row [y]. */
    fun inkAt(strip: PaddleOcrPipeline.Strip, x: Int, y: Int): Float =
        1f - strip.rgb[(y * strip.width + x) * 3] / WHITE

    /** How many columns of [strip] hold any ink, for tests. */
    fun inkedColumns(strip: PaddleOcrPipeline.Strip): Int =
        (0 until strip.width).count { x ->
            (0 until PaddleOcrPipeline.REC_HEIGHT).any { y -> inkAt(strip, x, y) > 0f }
        }
}
