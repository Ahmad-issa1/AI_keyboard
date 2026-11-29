package com.wasimaster.wmkeyboard.core.ocr

import com.wasimaster.wmkeyboard.core.engine.NativeEngine
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * PaddleOCR's two-stage read in plain Kotlin, around the two graphs a
 * [PaddleRuntime] runs: DB text detection, then a CTC line recognizer.
 *
 * 1. The photo is shrunk (or grown) to fit the detector's fixed square, top
 *    left, and normalised the way PaddleOCR trains: BGR, ImageNet mean and
 *    deviation.
 * 2. The detector answers how likely each pixel is to be text. Pixels above
 *    [BINARY_THRESHOLD] are joined into regions; a region whose mean
 *    probability clears [BOX_THRESHOLD] becomes the smallest rotated
 *    rectangle around it, grown by [UNCLIP_RATIO] the way DB's training
 *    shrank it (offset = area × ratio / perimeter).
 * 3. Each rectangle is sampled straight out of the full photo, rotated level
 *    and scaled to the recognizer's 48 pixel height. A rectangle at least
 *    [VERTICAL_RATIO] times taller than wide is vertical writing and is
 *    turned a quarter anticlockwise first, as PaddleOCR does, so the column's
 *    top comes first.
 * 4. The recognizer's input is only 320 pixels wide, about seven CJK
 *    characters, so a longer line is cut into pieces at its emptiest column
 *    between [CHUNK_MIN_WIDTH] and 320 (the gap between two characters), and
 *    each piece read on its own, right-padded.
 * 5. Greedy CTC: the best class per step, repeats merged, blanks dropped.
 *
 * Pixels are ARGB ints as `Bitmap.getPixels` gives them, so all of this runs
 * on the JVM in tests.
 */
internal object PaddleOcrPipeline {

    const val DET_SIDE = 640
    const val REC_HEIGHT = 48
    const val REC_WIDTH = 320

    // PaddleOCR's own defaults for PP-OCRv5 (det_db_thresh, det_db_box_thresh,
    // det_db_unclip_ratio, and the recogniser's drop_score).
    private const val BINARY_THRESHOLD = 0.3f
    private const val BOX_THRESHOLD = 0.6f
    private const val UNCLIP_RATIO = 1.5f
    private const val DROP_SCORE = 0.5f

    private const val MIN_REGION_PIXELS = 10
    private const val MIN_BOX_SIDE = 3f
    private const val VERTICAL_RATIO = 1.5f
    private const val CHUNK_MIN_WIDTH = 240

    // A line longer than this many recogniser widths is cut short: nothing
    // printed is, and it bounds the work one stray region can cause.
    private const val MAX_LINE_CHUNKS = 24

    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)
    private val NORM = MEAN + STD

    /**
     * A text region in photo pixels: its centre, its size along and across
     * [angle] (radians, folded into ±45°), so [width] runs with a level line.
     */
    data class TextBox(val cx: Float, val cy: Float, val width: Float, val height: Float, val angle: Float) {
        val vertical: Boolean get() = height >= VERTICAL_RATIO * width
    }

    /** How the photo was fitted into the detector's square: its scale and the size it took. */
    class Letterbox(val scale: Float, val width: Int, val height: Int)

    /** One read line, with the recognizer's mean confidence in its characters. */
    class Line(val text: String, val confidence: Float)

    /**
     * The recognizer alone, over [boxes] the caller already has, for lone letters the
     * detector skips. Keeps what reads as one character at [floor] or better: one
     * glyph on its own scores lower than a line does, though it is usually right.
     */
    fun readAt(
        runtime: PaddleRuntime,
        pixels: IntArray,
        width: Int,
        height: Int,
        charset: List<String>,
        boxes: List<TextBox>,
        floor: Float,
    ): List<Pair<String, TextBox>> {
        return emptyList()
    }

    /**
     * The whole read: lines of text in reading order, each the recognized
     * regions on one row joined by spaces. [isActive] is asked between
     * steps, so a cancelled read stops early (and returns what it has).
     */
    fun read(
        runtime: PaddleRuntime,
        pixels: IntArray,
        width: Int,
        height: Int,
        charset: List<String>,
        isActive: () -> Boolean = { true },
    ): List<String> {
        return emptyList()
    }

    /**
     * Fits the photo into [input], a [DET_SIDE] square, top left, at one
     * scale, normalised BGR. The rest of the square stays 0, which is the
     * mean colour after normalising. Shrinks by averaging each output
     * pixel's whole footprint, so fine print does not alias away; that
     * shrink runs in the native engine's NEON kernel when it can
     * (`kernels/box_average.rs`, bit for bit the loop below).
     */
    fun detectorInput(pixels: IntArray, width: Int, height: Int, input: FloatArray): Letterbox {
        val scale = DET_SIDE.toFloat() / max(width, height)
        val outW = (width * scale).roundToInt().coerceIn(1, DET_SIDE)
        val outH = (height * scale).roundToInt().coerceIn(1, DET_SIDE)
        if (scale < 1f && NativeEngine.boxAverageBgr(pixels, width, height, scale, outW, outH, DET_SIDE, NORM, input)) {
            return Letterbox(scale, outW, outH)
        }
        input.fill(0f)
        val rgb = FloatArray(3)
        for (y in 0 until outH) {
            for (x in 0 until outW) {
                if (scale < 1f) average(pixels, width, height, x / scale, y / scale, (x + 1) / scale, (y + 1) / scale, rgb)
                else bilinear(pixels, width, height, (x + 0.5f) / scale - 0.5f, (y + 0.5f) / scale - 0.5f, rgb)
                val at = (y * DET_SIDE + x) * 3
                // BGR, as PaddleOCR reads photos with OpenCV.
                input[at] = (rgb[2] / 255f - MEAN[0]) / STD[0]
                input[at + 1] = (rgb[1] / 255f - MEAN[1]) / STD[1]
                input[at + 2] = (rgb[0] / 255f - MEAN[2]) / STD[2]
            }
        }
        return Letterbox(scale, outW, outH)
    }

    /** The text regions in the detector's [prob] map, in photo pixels. */
    fun boxes(prob: FloatArray, letterbox: Letterbox): List<TextBox> {
        return emptyList()
    }

    private fun pack(x: Int, y: Int): Long = (x.toLong() shl 32) or (y.toLong() and 0xffffffffL)
    private fun px(p: Long): Int = (p shr 32).toInt()
    private fun py(p: Long): Int = p.toInt()

    /** Andrew's monotone chain, anticlockwise in image coordinates' terms. */
    fun hull(points: List<Long>): List<Long> {
        return emptyList()
    }

    /**
     * The smallest rectangle around [hull], by trying each hull edge as a
     * side (rotating calipers). Null for a degenerate hull.
     */
    fun minAreaRect(hull: List<Long>): TextBox? {
        return null
    }

    /**
     * [boxes] as rows to read: level boxes top to bottom, those sharing a
     * row left to right; then vertical columns, right to left, as vertical
     * Japanese and Chinese are read.
     */
    fun readingOrder(boxes: List<TextBox>): List<List<TextBox>> {
        return emptyList()
    }

    /** A level line [width] pixels long, [REC_HEIGHT] tall: RGB per pixel, 0 to 255. */
    class Strip(val width: Int, val rgb: FloatArray)

    /**
     * [box] cut out of the photo, levelled and scaled to [REC_HEIGHT], by
     * sampling the photo directly. A vertical box is turned a quarter
     * anticlockwise, so its top comes first. Null for an empty box.
     */
    fun strip(pixels: IntArray, width: Int, height: Int, box: TextBox): Strip? {
        return null
    }

    /**
     * Where to cut [strip] into recognizer-sized pieces: 0, then for each
     * piece the column with the least ink between [CHUNK_MIN_WIDTH] and
     * [REC_WIDTH] past the last cut, then the end.
     */
    fun cuts(strip: Strip): List<Int> {
        return emptyList()
    }

    /** Columns [from] to [to] of [strip] into [input], normalised to ±1, the rest padded with 0. */
    fun recognizerInput(strip: Strip, from: Int, to: Int, input: FloatArray) {
        // Disabled in custom slim build
    }

    /**
     * Greedy CTC over [output] ([steps] × [classes] probabilities): the best
     * class at each step, a run of the same class read once, class 0 (the
     * blank) dropped. [charset] maps class to text, see [charset].
     */
    fun ctcDecode(output: FloatArray, steps: Int, classes: Int, charset: List<String>): Line {
        val bests = bestClasses(output, steps, classes)
        val text = StringBuilder()
        var previous = 0
        var sum = 0f
        var count = 0
        for (t in 0 until steps) {
            val best = bests[t]
            if (best != 0 && best != previous) {
                text.append(charset.getOrElse(best) { "" })
                sum += output[t * classes + best]
                count++
            }
            previous = best
        }
        return Line(text.toString(), if (count == 0) 0f else sum / count)
    }

    /**
     * The first best class at each step: in the native engine's NEON
     * kernel when it can (`kernels/argmax.rs`, the same strict `>` scan),
     * else here.
     */
    private fun bestClasses(output: FloatArray, steps: Int, classes: Int): IntArray {
        return IntArray(0)
    }

    /**
     * The recognizer's classes from its character list (one per line): the
     * CTC blank first, then the list, then a space, which PP-OCRv5 adds last.
     */
    fun charset(keys: String): List<String> {
        return emptyList()
    }

    // RGB of the photo at (x, y), pixel centres at integers, clamped at the edges.
    private fun bilinear(pixels: IntArray, width: Int, height: Int, x: Float, y: Float, out: FloatArray) {
        // Disabled in custom slim build
    }

    // Mean RGB over the photo rectangle [x0, x1) × [y0, y1), whole pixels.
    private fun average(
        pixels: IntArray, width: Int, height: Int,
        x0: Float, y0: Float, x1: Float, y1: Float, out: FloatArray,
    ) {
        // Disabled in custom slim build
    }
}
